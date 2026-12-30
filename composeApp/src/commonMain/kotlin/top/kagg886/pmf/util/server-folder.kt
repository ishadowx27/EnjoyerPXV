package top.kagg886.pmf.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.decodeURLPart
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.ui.route.main.setting.getDownloadRootPath

/** How a server is reached. */
enum class ServerKind(val title: String, val hint: String, val port: Int) {
    SMB("SMB", "Windows shares, NAS, ZimaOS", 445),
    SFTP("SFTP", "Folders over SSH", 22),
    FTP("FTP", "Not encrypted: best kept to your own network", 21),
}

/** A server pictures can be saved to. The password is encrypted with a key that never leaves the phone. */
@Serializable
data class SavedServer(
    val id: String = Uuid.random().toHexString().take(12),
    val name: String,
    val kind: ServerKind,
    val host: String,
    val port: Int,
    val user: String,
    val sealedPassword: String,
    /** The SSH key it showed when it was added. */
    val hostKey: String = "",
)

/** What's in a folder on a server. */
class ServerFolders(val path: String, val folders: List<String>, val hostKey: String)

expect val serversSupported: Boolean

/** The folders in [path], or in the login's own folder when it's null. Throws an error made for reading. */
expect suspend fun browseServer(server: SavedServer, path: String?): ServerFolders
expect suspend fun makeServerFolder(server: SavedServer, path: String)

/** Tries to write in [path]; throws an error made for reading when that isn't possible. */
expect suspend fun checkServerFolder(server: SavedServer, path: String)
expect fun serverFileSystem(server: SavedServer, path: String): FileSystem

expect fun sealPassword(password: String): String
expect fun openPassword(sealed: String): String

/** Android 17 and newer ask before an app may talk to other devices on the network. */
expect val localNetworkAllowed: Boolean
expect suspend fun askForLocalNetwork(): Boolean

/** Android's own page for this app, for a permission that was turned down before. */
expect fun openAppSettings()

/** True when another app than Android's own can pick folders. */
expect val otherFolderApps: Boolean
expect suspend fun pickFolderWithOtherApp(): String?

/** The servers you've added. A folder on one is remembered as server:ID/path. */
object SavedServers {
    private const val START = "server:"

    var all: List<SavedServer> by mutableStateOf(
        runCatching { Json.decodeFromString<List<SavedServer>>(AppConfig.savedServers) }.getOrDefault(emptyList()),
    )
        private set

    private fun store(servers: List<SavedServer>) {
        all = servers
        AppConfig.savedServers = Json.encodeToString(servers)
    }

    /** Adds [server], or replaces the one with its ID. */
    fun save(server: SavedServer) = store(if (all.any { it.id == server.id }) all.map { if (it.id == server.id) server else it } else all + server)

    /** Forgets [server]; folders on it that were being used have to be picked again. */
    fun remove(server: SavedServer) {
        store(all - server)
        if (find(AppConfig.quickSaveUri) == null && isServer(AppConfig.quickSaveUri)) AppConfig.quickSaveUri = ""
        if (find(AppConfig.downloadUri) == null && isServer(AppConfig.downloadUri)) AppConfig.downloadUri = ""
    }

    fun isServer(uri: String) = uri.startsWith(START)
    fun uri(server: SavedServer, path: String) = "$START${server.id}/$path"
    fun path(uri: String) = uri.substringAfter('/', "")
    fun find(uri: String): SavedServer? = uri.takeIf(::isServer)?.removePrefix(START)?.substringBefore('/')?.let { id -> all.find { it.id == id } }
}

/** The files of a save folder, on the phone or on a server. */
fun folderFileSystem(uri: String): FileSystem {
    if (!SavedServers.isServer(uri)) return safFileSystem(uri)
    val server = SavedServers.find(uri) ?: error("That server isn't in the app any more. Pick a save folder again")
    return serverFileSystem(server, SavedServers.path(uri))
}

/** A save folder's name, for showing. */
fun folderLabel(uri: String): String {
    if (uri.isEmpty()) return ""
    if (SavedServers.isServer(uri)) {
        val server = SavedServers.find(uri) ?: return "A server that was removed"
        return "${server.name} › ${SavedServers.path(uri)}"
    }
    // content://…/document/primary%3APictures%2FPixiv
    val folder = runCatching { uri.substringAfterLast('/').decodeURLPart() }.getOrDefault(uri)
    return if (folder.startsWith("primary:")) "This phone › ${folder.removePrefix("primary:").ifEmpty { "top folder" }}" else folder.substringAfter(':')
}

/** Asks where to save: a folder on the phone, one from another app, or one on a server. The dialog is in App. */
object FolderChooser {
    private enum class Picker { PHONE, OTHER_APP }

    var isOpen by mutableStateOf(false)
        private set
    private var answer: CompletableDeferred<Any?>? = null

    /** The folder picked, or null when nothing was. */
    suspend fun choose(): String? {
        if (!serversSupported) return getDownloadRootPath()
        answer?.complete(null)
        val mine = CompletableDeferred<Any?>()
        answer = mine
        isOpen = true
        val picked = try {
            mine.await()
        } finally {
            if (answer === mine) {
                answer = null
                isOpen = false
            }
        }
        return when (picked) {
            Picker.PHONE -> getDownloadRootPath()
            Picker.OTHER_APP -> pickFolderWithOtherApp()
            else -> picked as? String
        }
    }

    fun onPhone() = finish(Picker.PHONE)
    fun withOtherApp() = finish(Picker.OTHER_APP)
    fun use(uri: String) = finish(uri)
    fun cancel() = finish(null)

    private fun finish(result: Any?) {
        answer?.complete(result)
    }
}
