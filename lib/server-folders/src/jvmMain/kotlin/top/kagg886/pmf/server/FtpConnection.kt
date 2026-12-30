package top.kagg886.pmf.server

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Duration
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPReply

/** Plain FTP. */
internal class FtpConnection(address: ServerAddress) : ServerConnection {
    private val ftp = FTPClient()

    override val home: List<String>

    init {
        ftp.controlEncoding = "UTF-8"
        ftp.autodetectUTF8 = true
        ftp.connectTimeout = CONNECT_MILLIS
        ftp.defaultTimeout = 30_000
        ftp.setDataTimeout(Duration.ofSeconds(30))
        try {
            ftp.connect(address.host, address.port)
            if (!FTPReply.isPositiveCompletion(ftp.replyCode)) refused()
            val guest = address.user.isBlank()
            if (!ftp.login(if (guest) "anonymous" else address.user, if (guest) "guest@" else address.password)) throw WrongLogin()
            // The phone opens every connection itself, which works behind routers and firewalls.
            ftp.enterLocalPassiveMode()
            // Lets the server leave out its own address, which is often one the phone can't reach.
            ftp.isUseEPSVwithIPv4 = true
            if (!ftp.setFileType(FTP.BINARY_FILE_TYPE)) refused()
            home = ftp.printWorkingDirectory().orEmpty().split('/').filter { it.isNotEmpty() }
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    private fun refused(): Nothing = throw IOException(ftp.replyString?.trim()?.ifEmpty { null } ?: "The server refused")

    private fun Boolean.orRefused() {
        if (!this) refused()
    }

    private fun name(path: List<String>) = "/" + path.joinToString("/")

    override fun stat(path: List<String>): Entry? {
        // Not every server can describe a single file, but all can go into a folder and list one.
        if (ftp.changeWorkingDirectory(name(path))) return Entry(path.lastOrNull().orEmpty(), true, 0, null)
        if (path.isEmpty() || !ftp.changeWorkingDirectory(name(path.dropLast(1)))) return null
        return listHere().find { it.name == path.last() }
    }

    override fun list(path: List<String>): List<Entry> {
        ftp.changeWorkingDirectory(name(path)).orRefused()
        return listHere()
    }

    private fun listHere(): List<Entry> {
        val files = ftp.listFiles()
        if (!FTPReply.isPositiveCompletion(ftp.replyCode)) refused()
        return files.filterNotNull().filter { it.name != "." && it.name != ".." }.map { file ->
            val isFolder = file.isDirectory || (file.isSymbolicLink && ftp.changeWorkingDirectory(file.name).also { if (it) ftp.changeToParentDirectory() })
            Entry(file.name, isFolder, file.size, file.timestampInstant?.toEpochMilli())
        }
    }

    override fun makeFolder(path: List<String>) = ftp.makeDirectory(name(path)).orRefused()

    override fun delete(path: List<String>, isFolder: Boolean) {
        // Some servers won't remove the folder you're in.
        ftp.changeWorkingDirectory("/")
        (if (isFolder) ftp.removeDirectory(name(path)) else ftp.deleteFile(name(path))).orRefused()
    }

    override fun download(path: List<String>, into: OutputStream) = ftp.retrieveFile(name(path), into).orRefused()

    override fun upload(from: File, path: List<String>) = from.inputStream().use { ftp.storeFile(name(path), it) }.orRefused()

    override fun rename(from: List<String>, to: List<String>) = ftp.rename(name(from), name(to)).orRefused()

    override fun close() {
        runCatching { if (ftp.isConnected) ftp.logout() }
        runCatching { ftp.disconnect() }
    }
}
