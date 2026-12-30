package top.kagg886.pmf.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import okio.buffer
import top.kagg886.pmf.backend.PlatformEngine
import top.kagg886.pmf.backend.cachePath

/** True when Android lets EnjoyerPXV install updates (Settings > Install unknown apps). */
expect fun canInstallUpdates(): Boolean

/** Opens Android's "Install unknown apps" switch for EnjoyerPXV. */
expect fun openInstallPermissionSettings()

/** Hands the downloaded update to Android's installer, which asks you to tap Install. */
expect fun installUpdate(apk: Path)

/** True on devices that run 64-bit apps; the others need the 32-bit file. */
expect val is64BitDevice: Boolean

/** Downloads a new version inside the app and starts installing it, so nobody has to visit GitHub. */
object AppUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http by lazy {
        HttpClient(PlatformEngine) {
            install(HttpTimeout) {
                connectTimeoutMillis = 20_000
                socketTimeoutMillis = 60_000
            }
        }
    }

    /** Download progress from 0 to 1 while downloading; null otherwise. */
    var progress by mutableStateOf<Float?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val busy get() = progress != null

    fun start(url: String) {
        if (busy) return
        error = null
        if (!canInstallUpdates()) {
            // Android asks once: switch on "Allow from this source", come back and tap Install again.
            openInstallPermissionSettings()
            error = "Allow EnjoyerPXV to install apps, then come back and tap Install again"
            return
        }
        progress = 0f
        scope.launch {
            runCatching { download(url) }
                .onSuccess { installUpdate(it) }
                .onFailure { error = "Couldn't download the update: ${it.message ?: "unknown error"}" }
            progress = null
        }
    }

    private suspend fun download(url: String): Path {
        val dir = cachePath / "update"
        FileSystem.SYSTEM.deleteRecursively(dir)
        FileSystem.SYSTEM.createDirectories(dir)
        val apk = dir / "EnjoyerPXV-update.apk"
        http.prepareGet(url).execute { response ->
            check(response.status.isSuccess()) { "GitHub answered ${response.status.value}" }
            val total = response.contentLength() ?: -1L
            val channel = response.bodyAsChannel()
            val buffer = ByteArray(64 * 1024)
            var done = 0L
            FileSystem.SYSTEM.sink(apk).buffer().use { out ->
                while (true) {
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read == -1) break
                    if (read == 0 && channel.isClosedForRead) break
                    out.write(buffer, 0, read)
                    done += read
                    if (total > 0) progress = (done.toFloat() / total).coerceIn(0f, 1f)
                }
            }
            check(done > 0) { "empty download" }
        }
        return apk
    }
}
