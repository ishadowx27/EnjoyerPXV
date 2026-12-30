import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import top.kagg886.pmf.server.ServerAddress
import top.kagg886.pmf.server.ServerFileSystem
import top.kagg886.pmf.server.ServerProblem
import top.kagg886.pmf.server.ServerType
import top.kagg886.pmf.server.browseServer
import top.kagg886.pmf.server.checkServerFolder
import top.kagg886.pmf.server.makeServerFolder

/**
 * Runs against real SMB, SSH and FTP servers on this computer; the "Server folders" workflow sets them up.
 * Without SERVER_TEST_USER in the environment there's nothing to test against and these do nothing.
 */
class ServerFolderTest {
    private val user = System.getenv("SERVER_TEST_USER")
    private val password = System.getenv("SERVER_TEST_PASSWORD").orEmpty()

    private fun each(run: (ServerAddress, String) -> Unit) {
        if (user == null) return
        for (type in ServerType.entries) {
            println("--- $type")
            // On SMB the user's folder is the share "pictures"; the others start in it.
            val address = ServerAddress(type, "127.0.0.1", type.port, user, password)
            run(address, if (type == ServerType.SMB) "pictures" else browseServer(address, null).path)
        }
    }

    @Test
    fun picksAFolder() = each { address, start ->
        if (address.type == ServerType.SMB) assertTrue("pictures" in browseServer(address, null).folders, "share is listed")
        val name = "Neuer Ordner ${Random.nextInt(100_000)} 絵"
        makeServerFolder(address, "$start/$name")
        assertTrue(name in browseServer(address, start).folders, "new folder is listed")
        checkServerFolder(address, "$start/$name")
        assertEquals(emptyList(), ServerFileSystem(address, "$start/$name", temp()).list("/".toPath()), "test file is gone")
        val key = browseServer(address, start).hostKey
        if (address.type == ServerType.SFTP) {
            assertTrue(key.startsWith("SHA256:"))
            assertEquals(key, browseServer(address.copy(hostKey = key), start).hostKey)
            val changed = assertFailsWith<ServerProblem> { browseServer(address.copy(hostKey = "SHA256:other"), start) }
            assertTrue("same SSH key" in changed.message!!, changed.message)
        }
    }

    @Test
    fun savesLikeTheApp() = each { address, start ->
        makeServerFolder(address, "$start/app${address.type}")
        val fs = ServerFileSystem(address, "$start/app${address.type}", temp())
        assertTrue(fs.exists("/".toPath()))

        // A single picture, with the names pixiv titles lead to.
        val picture = Random.nextBytes(3_000_000)
        val file = "152973883_夏の海 [1] & 'test'_1.png".toPath()
        assertFalse(fs.exists(file))
        fs.sink(file).buffer().use { it.write(picture) }
        assertEquals(picture.size.toLong(), fs.metadata(file).size)
        assertContentEquals(picture, fs.source(file).buffer().use { it.readByteArray() })
        // Saving again replaces it.
        fs.sink(file).buffer().use { it.writeUtf8("short") }
        assertEquals("short", fs.source(file).buffer().use { it.readUtf8() })
        fs.appendingSink(file).buffer().use { it.writeUtf8("er") }
        assertEquals("shorter", fs.source(file).buffer().use { it.readUtf8() })

        // A gallery: many pictures at once into a new folder.
        val gallery = "gallery/12_ページ".toPath()
        fs.createDirectories(gallery)
        fs.createDirectories(gallery)
        val pages = List(12) { Random.nextBytes(200_000 + it) }
        val threads = Executors.newFixedThreadPool(12)
        val jobs = pages.mapIndexed { i, page -> threads.submit { fs.sink(gallery / "$i.png").buffer().use { it.write(page) } } }
        jobs.forEach { it.get(60, TimeUnit.SECONDS) }
        threads.shutdown()
        assertEquals(pages.indices.map { "$it.png" }.toSet(), fs.list(gallery).map { it.name }.toSet())
        pages.forEachIndexed { i, page -> assertContentEquals(page, fs.source(gallery / "$i.png").buffer().use { it.readByteArray() }) }

        fs.atomicMove(file, "moved.png".toPath())
        assertFalse(fs.exists(file))
        assertTrue(fs.metadata("moved.png".toPath()).isRegularFile)
        fs.delete("moved.png".toPath())
        fs.deleteRecursively("gallery".toPath())
        assertNull(fs.listOrNull("gallery".toPath()))
        assertEquals(emptyList(), fs.list("/".toPath()))
    }

    @Test
    fun saysWhatsWrong() = each { address, start ->
        fun problem(run: () -> Unit) = assertFailsWith<ServerProblem> { run() }.message!!.also { println(it) }
        assertEquals("Wrong user name or password", problem { browseServer(address.copy(password = "wrong"), start) })
        assertTrue("refused the connection" in problem { browseServer(address.copy(port = 9), start) })
        assertTrue("Can't find" in problem { browseServer(address.copy(host = "no-such-server.invalid"), start) })
        problem { checkServerFolder(address, "$start/not-there") }
        problem { checkServerFolder(address, if (address.type == ServerType.SMB) "readonly" else "/etc") }
    }

    private fun temp() = Files.createTempDirectory("servers").toFile()
}
