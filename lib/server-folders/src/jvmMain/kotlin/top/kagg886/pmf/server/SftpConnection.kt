package top.kagg886.pmf.server

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpException
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Base64

/** Folders over SSH. */
internal class SftpConnection(private val address: ServerAddress) : ServerConnection {
    private val session: Session
    private val sftp: ChannelSftp

    override var hostKey = address.hostKey
        private set

    init {
        val jsch = JSch()
        jsch.hostKeyRepository = FirstSeenKey()
        session = jsch.getSession(address.user, address.host, address.port)
        session.setPassword(address.password)
        session.userInfo = Password()
        session.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        session.setConfig("StrictHostKeyChecking", "yes")
        session.serverAliveInterval = 20_000
        try {
            session.connect(CONNECT_MILLIS)
            session.timeout = 30_000
            sftp = session.openChannel("sftp") as ChannelSftp
            sftp.connect(CONNECT_MILLIS)
        } catch (e: Exception) {
            session.disconnect()
            throw e
        }
    }

    override val home: List<String> = sftp.home.split('/').filter { it.isNotEmpty() }

    private fun raw(path: List<String>) = "/" + path.joinToString("/")

    /** JSch reads *, ? and \ in names as wildcards unless they're escaped. */
    private fun name(path: List<String>) = raw(path).replace(Regex("""[\\*?]""")) { "\\" + it.value }

    override fun stat(path: List<String>): Entry? = try {
        val info = sftp.stat(name(path))
        Entry(path.lastOrNull().orEmpty(), info.isDir, info.size, info.mTime * 1000L)
    } catch (e: SftpException) {
        if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) null else throw e
    }

    override fun list(path: List<String>): List<Entry> = sftp.ls(name(path))
        .filter { it.filename != "." && it.filename != ".." }
        .map {
            // A link to a folder counts as the folder.
            val info = if (it.attrs.isLink) runCatching { sftp.stat(name(path + it.filename)) }.getOrDefault(it.attrs) else it.attrs
            Entry(it.filename, info.isDir, info.size, info.mTime * 1000L)
        }

    override fun makeFolder(path: List<String>) = sftp.mkdir(raw(path))

    override fun delete(path: List<String>, isFolder: Boolean) = if (isFolder) sftp.rmdir(name(path)) else sftp.rm(name(path))

    override fun download(path: List<String>, into: OutputStream) = sftp.get(name(path), into)

    override fun upload(from: File, path: List<String>) = from.inputStream().use { sftp.put(it, name(path), ChannelSftp.OVERWRITE) }

    override fun rename(from: List<String>, to: List<String>) = sftp.rename(name(from), name(to))

    override fun close() = session.disconnect()

    /** Trusts a server's key the first time and only that key from then on, so nobody else can pose as the server. */
    private inner class FirstSeenKey : HostKeyRepository {
        override fun check(host: String, key: ByteArray): Int {
            val print = "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(key))
            if (address.hostKey.isNotEmpty() && address.hostKey != print) return HostKeyRepository.CHANGED
            this@SftpConnection.hostKey = print
            return HostKeyRepository.OK
        }

        override fun add(hostkey: HostKey, ui: UserInfo?) = Unit
        override fun remove(host: String, type: String?) = Unit
        override fun remove(host: String, type: String?, key: ByteArray?) = Unit
        override fun getKnownHostsRepositoryID() = "EnjoyerPXV"
        override fun getHostKey(): Array<HostKey> = emptyArray()
        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
    }

    /** Answers servers that ask for the password as a question. */
    private inner class Password : UserInfo, UIKeyboardInteractive {
        private var asked = false

        override fun getPassphrase(): String? = null
        override fun getPassword(): String = address.password
        override fun promptPassword(message: String?) = false
        override fun promptPassphrase(message: String?) = false
        override fun promptYesNo(message: String?) = false
        override fun showMessage(message: String?) = Unit

        override fun promptKeyboardInteractive(
            destination: String?,
            name: String?,
            instruction: String?,
            prompt: Array<String>,
            echo: BooleanArray,
        ): Array<String>? {
            // The same question again means the password was wrong.
            if (prompt.isNotEmpty() && asked) return null
            if (prompt.isNotEmpty()) asked = true
            return Array(prompt.size) { address.password }
        }
    }
}
