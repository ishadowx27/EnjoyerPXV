package top.kagg886.pmf.server

import java.io.Closeable
import java.io.File
import java.io.OutputStream

/** The ways to reach a folder on a server. */
enum class ServerType(val port: Int) {
    SMB(445),
    SFTP(22),
    FTP(21),
}

/** Where a server is and how to log in. A blank [user] logs in as a guest. */
data class ServerAddress(
    val type: ServerType,
    val host: String,
    val port: Int,
    val user: String,
    val password: String,
    /** The fingerprint an SSH server showed the first time; blank to trust whatever it shows now. */
    val hostKey: String = "",
)

internal class Entry(val name: String, val isFolder: Boolean, val size: Long, val modified: Long?)

/**
 * One open connection. Paths are the names from the server's top down; on SMB the first one is the share.
 * Not safe to use from several threads at once; [ServerPool] takes care of that.
 */
internal interface ServerConnection : Closeable {
    /** The folder this login starts in. */
    val home: List<String>

    /** The SSH server's fingerprint, where there is one. */
    val hostKey: String get() = ""

    /** Null when there's nothing at [path]. */
    fun stat(path: List<String>): Entry?
    fun list(path: List<String>): List<Entry>
    fun makeFolder(path: List<String>)
    fun delete(path: List<String>, isFolder: Boolean)
    fun download(path: List<String>, into: OutputStream)

    /** Writes [from] to [path], over whatever is there. */
    fun upload(from: File, path: List<String>)

    /** Renames a file or folder; [to] must not exist. */
    fun rename(from: List<String>, to: List<String>)
}

internal fun connect(address: ServerAddress): ServerConnection = when (address.type) {
    ServerType.SMB -> SmbConnection(address)
    ServerType.SFTP -> SftpConnection(address)
    ServerType.FTP -> FtpConnection(address)
}
