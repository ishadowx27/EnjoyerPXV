package top.kagg886.pmf.server

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import okio.FileHandle
import okio.FileMetadata
import okio.FileSystem
import okio.ForwardingSink
import okio.ForwardingSource
import okio.Path
import okio.Sink
import okio.Source
import okio.sink
import okio.source

private fun names(path: String): List<String> = path.split('/').filter { it.isNotEmpty() && it != "." }.also {
    if (".." in it) throw IOException("Not a valid folder: $path")
}

/** What's in a folder on a server. */
class ServerListing(val path: String, val folders: List<String>, val hostKey: String)

/** The folders in [path], or in the folder the login starts in when [path] is null. */
fun browseServer(address: ServerAddress, path: String?): ServerListing = ServerPool.of(address).use { server ->
    val here = path?.let { names(it) } ?: server.home
    ServerListing(
        path = here.joinToString("/"),
        folders = server.list(here).filter { it.isFolder && !it.name.startsWith(".") }.map { it.name }.sortedBy { it.lowercase() },
        hostKey = server.hostKey,
    )
}

/** Makes a new folder. */
fun makeServerFolder(address: ServerAddress, path: String) = ServerPool.of(address).use { it.makeFolder(names(path)) }

/** Saves and removes a tiny file, so a folder that can't be written to is noticed when it's picked. Throws a [ServerProblem]. */
fun checkServerFolder(address: ServerAddress, path: String) = ServerPool.of(address).use { server ->
    val test = names(path) + ".enjoyerpxv-test-${System.nanoTime()}"
    val file = File.createTempFile("server", null)
    try {
        file.writeText("test")
        server.upload(file, test)
        server.delete(test, false)
    } finally {
        file.delete()
    }
}

/**
 * The folder [root] on a server, usable like a folder on the phone. Files are written to [temp] first and sent when
 * they're complete; they carry the ending .part until all of it has arrived, so a lost connection never leaves half a
 * picture that looks finished.
 */
class ServerFileSystem(private val address: ServerAddress, root: String, private val temp: File) : FileSystem() {
    private val pool = ServerPool.of(address)
    private val top = names(root)

    private fun full(path: Path) = top + names(path.toString())

    override fun canonicalize(path: Path): Path = path

    override fun metadataOrNull(path: Path): FileMetadata? = pool.use { it.stat(full(path)) }?.let { entry ->
        FileMetadata(
            isRegularFile = !entry.isFolder,
            isDirectory = entry.isFolder,
            size = if (entry.isFolder) null else entry.size,
            lastModifiedAtMillis = entry.modified,
        )
    }

    override fun list(dir: Path): List<Path> = pool.use { it.list(full(dir)) }.map { dir / it.name }

    override fun listOrNull(dir: Path): List<Path>? = if (metadataOrNull(dir)?.isDirectory == true) list(dir) else null

    override fun openReadOnly(file: Path): FileHandle = throw UnsupportedOperationException("Not possible on a server")

    override fun openReadWrite(file: Path, mustCreate: Boolean, mustExist: Boolean): FileHandle = throw UnsupportedOperationException("Not possible on a server")

    override fun source(file: Path): Source {
        val copy = copyOf(file)
        return object : ForwardingSource(copy.source()) {
            override fun close() {
                super.close()
                copy.delete()
            }
        }
    }

    private fun copyOf(file: Path): File {
        val copy = newTemp()
        try {
            pool.use { server -> copy.outputStream().use { server.download(full(file), it) } }
        } catch (e: Throwable) {
            copy.delete()
            throw e
        }
        return copy
    }

    private fun newTemp(): File {
        temp.mkdirs()
        return File.createTempFile("server", null, temp)
    }

    override fun sink(file: Path, mustCreate: Boolean): Sink {
        if (mustCreate && exists(file)) throw IOException("$file already exists")
        return send(newTemp(), file, append = false)
    }

    override fun appendingSink(file: Path, mustExist: Boolean): Sink {
        val there = exists(file)
        if (mustExist && !there) throw FileNotFoundException("$file doesn't exist")
        return send(if (there) copyOf(file) else newTemp(), file, append = true)
    }

    private fun send(copy: File, file: Path, append: Boolean): Sink = object : ForwardingSink(copy.sink(append)) {
        private var closed = false

        override fun close() {
            if (closed) return
            closed = true
            try {
                super.close()
                val target = full(file)
                val part = target.dropLast(1) + "${target.last()}.part"
                pool.use { server ->
                    server.upload(copy, part)
                    if (server.stat(target) != null) server.delete(target, false)
                    server.rename(part, target)
                }
            } finally {
                copy.delete()
            }
        }
    }

    override fun createDirectory(dir: Path, mustCreate: Boolean) {
        val path = full(dir)
        pool.use { server ->
            val there = server.stat(path)
            when {
                there == null -> server.makeFolder(path)
                !there.isFolder -> throw IOException("$dir is a file, not a folder")
                mustCreate -> throw IOException("$dir already exists")
            }
        }
    }

    override fun atomicMove(source: Path, target: Path) = pool.use { it.rename(full(source), full(target)) }

    override fun delete(path: Path, mustExist: Boolean) = pool.use { server ->
        val there = server.stat(full(path))
        if (there != null) {
            server.delete(full(path), there.isFolder)
        } else if (mustExist) {
            throw FileNotFoundException("$path doesn't exist")
        }
    }

    override fun createSymlink(source: Path, target: Path): Unit = throw UnsupportedOperationException("Not possible on a server")
}
