package top.kagg886.pmf.server

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mserref.NtStatus
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import com.rapid7.client.dcerpc.mssrvs.ServerService
import com.rapid7.client.dcerpc.transport.SMBTransportFactories
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/** Windows shares: SMB 2 and 3. */
internal class SmbConnection(address: ServerAddress) : ServerConnection {
    private val client = SMBClient(SmbConfig.builder().withTimeout(30, TimeUnit.SECONDS).build())
    private val session: Session
    private val shares = HashMap<String, DiskShare>()

    override val home: List<String> = emptyList()

    init {
        try {
            // DOMAIN\user, as Windows writes it.
            val domain = address.user.substringBefore('\\', "").ifEmpty { null }
            val login = if (address.user.isBlank()) {
                AuthenticationContext.guest()
            } else {
                AuthenticationContext(address.user.substringAfter('\\'), address.password.toCharArray(), domain)
            }
            session = client.connect(address.host, address.port).authenticate(login)
        } catch (e: Exception) {
            client.close()
            throw e
        }
    }

    private fun share(path: List<String>): DiskShare = shares.getOrPut(path.first()) {
        session.connectShare(path.first()) as? DiskShare ?: throw IOException("${path.first()} isn't a shared folder")
    }

    private fun inShare(path: List<String>) = path.drop(1).joinToString("\\")

    override fun stat(path: List<String>): Entry? {
        if (path.isEmpty()) return Entry("", true, 0, null)
        return try {
            val share = share(path)
            if (path.size == 1) return Entry(path[0], true, 0, null)
            val info = share.getFileInformation(inShare(path))
            Entry(
                path.last(),
                info.standardInformation.isDirectory,
                info.standardInformation.endOfFile,
                info.basicInformation.lastWriteTime.toEpochMillis(),
            )
        } catch (e: SMBApiException) {
            if (e.status in MISSING) null else throw e
        }
    }

    override fun list(path: List<String>): List<Entry> {
        if (path.isEmpty()) {
            return ServerService(SMBTransportFactories.SRVSVC.getTransport(session)).shares1
                // Type 0 is a folder; the others are printers and such. Names ending in $ are hidden.
                .filter { it.type and 0xFFFF == 0 && !it.netName.trimEnd('\u0000').endsWith("$") }
                .map { Entry(it.netName.trimEnd('\u0000'), true, 0, null) }
        }
        return share(path).list(inShare(path))
            .filter { it.fileName != "." && it.fileName != ".." }
            .map {
                val isFolder = it.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value != 0L
                Entry(it.fileName, isFolder, it.endOfFile, it.lastWriteTime.toEpochMillis())
            }
    }

    override fun makeFolder(path: List<String>) {
        if (path.size < 2) throw IOException("Pick a shared folder first")
        share(path).mkdir(inShare(path))
    }

    override fun delete(path: List<String>, isFolder: Boolean) {
        if (path.size < 2) throw IOException("A whole share can't be deleted")
        if (isFolder) share(path).rmdir(inShare(path), false) else share(path).rm(inShare(path))
    }

    override fun download(path: List<String>, into: OutputStream) {
        val access = EnumSet.of(AccessMask.GENERIC_READ)
        share(path).openFile(inShare(path), access, null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use { file ->
            file.inputStream.use { it.copyTo(into) }
        }
    }

    override fun upload(from: File, path: List<String>) {
        if (path.size < 2) throw IOException("Pick a shared folder first")
        val access = EnumSet.of(AccessMask.GENERIC_WRITE)
        share(path).openFile(inShare(path), access, null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OVERWRITE_IF, null).use { file ->
            file.outputStream.use { out -> from.inputStream().use { it.copyTo(out, 256 * 1024) } }
        }
    }

    override fun rename(from: List<String>, to: List<String>) {
        if (from.first() != to.first()) throw IOException("Files can't be moved between shares")
        val access = EnumSet.of(AccessMask.DELETE, AccessMask.FILE_READ_ATTRIBUTES)
        share(from).open(inShare(from), access, null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use {
            it.rename(inShare(to), false)
        }
    }

    override fun close() = client.close()

    private companion object {
        val MISSING = setOf(
            NtStatus.STATUS_OBJECT_NAME_NOT_FOUND,
            NtStatus.STATUS_OBJECT_PATH_NOT_FOUND,
            NtStatus.STATUS_NO_SUCH_FILE,
            NtStatus.STATUS_BAD_NETWORK_NAME,
            NtStatus.STATUS_DELETE_PENDING,
        )
    }
}
