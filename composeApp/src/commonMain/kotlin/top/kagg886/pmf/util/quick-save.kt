package top.kagg886.pmf.util

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.tarsin.gif.encodeGif
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustImagesType
import top.kagg886.pixko.module.illust.get
import top.kagg886.pixko.module.illust.getIllustDetail
import top.kagg886.pixko.module.ugoira.getUgoiraMetadata
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.backend.useTempDir
import top.kagg886.pmf.backend.useTempFile
import top.kagg886.pmf.ui.route.main.setting.getDownloadRootPath

/**
 * One-tap saving of the original upload of a work, straight into a folder that is picked once and then remembered.
 * Pages keep their original format (jpg/png); ugoira are saved as GIF.
 */
object QuickSave : KoinComponent {
    private val net by inject<HttpClient>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    sealed interface Result {
        data class Saved(val saved: Int, val skipped: Int) : Result
        data object NoFolder : Result
        data class Failed(val error: Throwable) : Result
    }

    /** Lets the user pick a new save folder and remembers it. Returns false if they cancelled. */
    suspend fun chooseFolder(): Boolean {
        val uri = getDownloadRootPath() ?: return false
        AppConfig.quickSaveUri = uri
        return true
    }

    private suspend fun folder(): FileSystem? {
        val remembered = AppConfig.quickSaveUri
        if (remembered.isNotEmpty() && !AppConfig.quickSaveAlwaysAsk) {
            val fs = withContext(Dispatchers.IO) {
                runCatching { safFileSystem(remembered).takeIf { it.exists("/".toPath()) } }.getOrNull()
            }
            if (fs != null) return fs
            logger.w("quick save folder is not usable any more, asking again: $remembered")
        }
        if (!chooseFolder()) return null
        return safFileSystem(AppConfig.quickSaveUri)
    }

    /** Saves [page] of [illust] (or every page when [page] is null). Ugoira are always saved whole, as a GIF. */
    suspend fun save(illust: Illust, page: Int? = null): Result {
        val fs = folder() ?: return Result.NoFolder
        return withContext(Dispatchers.IO) {
            runCatching {
                if (illust.isUgoira) saveUgoira(fs, illust) else savePages(fs, illust, page)
            }.getOrElse {
                logger.e(it) { "quick save of ${illust.id} failed" }
                Result.Failed(it)
            }
        }
    }

    private suspend fun savePages(fs: FileSystem, illust: Illust, page: Int?): Result {
        val urls = illust.contentImages[IllustImagesType.ORIGIN]
            ?: PixivConfig.newAccountFromConfig().getIllustDetail(illust.id.toLong()).contentImages[IllustImagesType.ORIGIN]
            ?: error("no original image available")
        val indices = if (page == null) urls.indices else listOf(page.coerceIn(urls.indices))
        var saved = 0
        var skipped = 0
        for (i in indices) {
            val url = urls[i]
            val ext = url.substringBefore('?').substringAfterLast('.', "jpg").lowercase()
            val suffix = if (urls.size > 1) "_p$i" else ""
            val name = "${fileBase(illust)}$suffix.$ext".toPath()
            if (fs.exists(name)) {
                skipped++
                continue
            }
            val bytes = net.get(url).bodyAsBytes()
            fs.sink(name).buffer().use { it.write(bytes) }
            saved++
        }
        return Result.Saved(saved, skipped)
    }

    private suspend fun saveUgoira(fs: FileSystem, illust: Illust): Result {
        val name = "${fileBase(illust)}.gif".toPath()
        if (fs.exists(name)) return Result.Saved(0, 1)
        val meta = PixivConfig.newAccountFromConfig().getUgoiraMetadata(illust)
        val zipBytes = net.get(meta.url.content).bodyAsBytes()
        val gifBytes = useTempFile { zip ->
            zip.writeBytes(zipBytes)
            useTempDir { workDir ->
                zip.unzip(workDir)
                useTempFile { gif ->
                    encodeGif(gif) {
                        for (f in meta.frames) {
                            frame(path = workDir / f.file, delay = f.delay)
                        }
                    }
                    gif.source().buffer().use { it.readByteArray() }
                }
            }
        }
        fs.sink(name).buffer().use { it.write(gifBytes) }
        return Result.Saved(1, 0)
    }

    private fun fileBase(illust: Illust): String {
        // Strip characters that are unsafe in file names, and leading dots so files are never hidden.
        val title = illust.title.replace(Regex("""[\\/:*?"<>|\n\r\t\u0000]"""), "_").trim().trimStart('.').take(60)
        return if (title.isEmpty()) "${illust.id}" else "${title}_${illust.id}"
    }

    /** Starts a save that keeps running even if the screen it came from is closed, and reports the result in [snack]. */
    fun launch(illust: Illust, page: Int?, snack: SnackbarHostState) {
        scope.launch {
            launch { snack.showSnackbar(if (illust.isUgoira) "Saving GIF…" else "Saving original…") }
            val message = when (val result = save(illust, page)) {
                is Result.Saved -> when {
                    result.saved == 0 && result.skipped > 0 -> "Already saved"
                    result.skipped > 0 -> "Saved ${result.saved} (${result.skipped} already saved)"
                    result.saved == 1 -> "Saved"
                    else -> "Saved ${result.saved} files"
                }

                Result.NoFolder -> "No save folder chosen"

                is Result.Failed -> "Save failed: ${result.error.message ?: "unknown error"}"
            }
            snack.currentSnackbarData?.dismiss()
            snack.showSnackbar(message, withDismissAction = true)
        }
    }
}

/** Returns a function that one-tap saves a work (or one of its pages) and shows the result as a snackbar. */
@Composable
fun rememberQuickSave(snack: SnackbarHostState = LocalSnackBarHost.current): (Illust, Int?) -> Unit = remember(snack) {
    { illust, page -> QuickSave.launch(illust, page, snack) }
}
