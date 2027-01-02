package top.kagg886.pmf.util

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import moe.tarsin.gif.encodeGif
import okio.FileSystem
import okio.Path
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

/**
 * One-tap saving of the original upload of a work, straight into a folder that is picked once and then remembered.
 * Pages keep their original format (jpg/png); ugoira are saved as GIF.
 *
 * Files are named postID_title_imageNumber. A whole gallery is saved either as one ZIP or as a folder, both named
 * postID_title_imageCount.
 */
object QuickSave : KoinComponent {
    private val net by inject<HttpClient>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    sealed interface Result {
        data class Saved(val saved: Int, val skipped: Int, val into: String? = null, val failed: Int = 0) : Result
        data object NoFolder : Result
        data class Failed(val error: Throwable) : Result
    }

    /** How a whole multi-page gallery is saved. */
    enum class GalleryMode { ZIP, FOLDER }

    /** A gallery waiting for you to pick ZIP or folder in the download pop-up. */
    class Ask(val illust: Illust, val snack: SnackbarHostState)

    var ask by mutableStateOf<Ask?>(null)

    /** Lets the user pick a new save folder and remembers it. Returns false if they cancelled. */
    suspend fun chooseFolder(): Boolean {
        val uri = FolderChooser.choose() ?: return false
        AppConfig.quickSaveUri = uri
        return true
    }

    private suspend fun folder(): FileSystem? {
        val remembered = AppConfig.quickSaveUri
        if (SavedServers.find(remembered) != null && !AppConfig.quickSaveAlwaysAsk) {
            // A server that's off for a moment is no reason to pick another folder; the error says what's wrong.
            return withContext(Dispatchers.IO) {
                folderFileSystem(remembered).also { check(it.exists("/".toPath())) { "${folderLabel(remembered)} isn't there any more" } }
            }
        }
        if (remembered.isNotEmpty() && !SavedServers.isServer(remembered) && !AppConfig.quickSaveAlwaysAsk) {
            val fs = withContext(Dispatchers.IO) {
                runCatching { safFileSystem(remembered).takeIf { it.exists("/".toPath()) } }.getOrNull()
            }
            if (fs != null) return fs
            logger.w("quick save folder is not usable any more, asking again: $remembered")
        }
        if (!chooseFolder()) return null
        return folderFileSystem(AppConfig.quickSaveUri)
    }

    /** Saves [page] of [illust], or the whole gallery as [mode] when [page] is null. Ugoira are saved as a GIF. */
    suspend fun save(illust: Illust, page: Int? = null, mode: GalleryMode = GalleryMode.FOLDER): Result {
        val fs = try {
            folder() ?: return Result.NoFolder
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(e) { "the save folder can't be used" }
            return Result.Failed(e)
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                when {
                    illust.isUgoira -> saveUgoira(fs, illust)
                    page != null -> savePages(fs, "".toPath(), illust, originals(illust), listOf(page))
                    else -> saveGallery(fs, illust, mode)
                }
            }.getOrElse {
                logger.e(it) { "quick save of ${illust.id} failed" }
                Result.Failed(it)
            }.also { if (it !is Result.Failed) Taste.saved(illust) }
        }
    }

    /** Every page's original URL; the full post is fetched when the list we have is missing pages. */
    private suspend fun originals(illust: Illust): List<String> {
        val known = illust.contentImages[IllustImagesType.ORIGIN].orEmpty()
        if (known.isNotEmpty() && known.size >= illust.pageCount) return known
        return PixivConfig.newAccountFromConfig().getIllustDetail(illust.id.toLong())
            .contentImages[IllustImagesType.ORIGIN]
            ?.takeIf { it.isNotEmpty() }
            ?: known.ifEmpty { error("no original image available") }
    }

    private fun ext(url: String) = url.substringBefore('?').substringAfterLast('.', "jpg").lowercase()

    /** postID_title_n.ext, with n counting from 1. */
    private fun pageName(illust: Illust, index: Int, url: String) = "${fileBase(illust)}_${index + 1}.${ext(url)}"

    private suspend fun saveGallery(fs: FileSystem, illust: Illust, mode: GalleryMode): Result {
        val urls = originals(illust)
        val name = "${fileBase(illust)}_${urls.size}"
        if (urls.size == 1) return savePages(fs, "".toPath(), illust, urls, listOf(0))
        return when (mode) {
            GalleryMode.FOLDER -> {
                val dir = name.toPath()
                fs.createDirectories(dir)
                savePages(fs, dir, illust, urls, urls.indices.toList()).let { it as? Result.Saved }
                    ?.copy(into = name) ?: Result.Failed(IllegalStateException("folder"))
            }

            GalleryMode.ZIP -> {
                val zip = "$name.zip".toPath()
                if (fs.exists(zip)) return Result.Saved(0, 1, "$name.zip")
                try {
                    ZipWriter(fs.sink(zip).buffer()).use { writer ->
                        urls.forEachIndexed { i, url -> writer.add(pageName(illust, i, url), net.get(url).bodyAsBytes()) }
                    }
                } catch (e: Exception) {
                    // Half a ZIP would look finished the next time.
                    runCatching { fs.delete(zip) }
                    throw e
                }
                Result.Saved(urls.size, 0, "$name.zip")
            }
        }
    }

    /**
     * Saves the given pages into [dir]. Pictures download three at a time; each one is retried up to three times,
     * and a picture that still fails doesn't stop the others. Pictures already in the folder are skipped, so tapping
     * Download again fills in whatever is missing.
     */
    private suspend fun savePages(fs: FileSystem, dir: Path, illust: Illust, urls: List<String>, indices: List<Int>): Result = coroutineScope {
        val existing = runCatching { fs.list(dir).mapTo(HashSet()) { it.name } }.getOrDefault(emptySet())
        val downloads = Semaphore(3)
        val writes = Mutex()
        val outcomes = indices.distinct().map { it.coerceIn(urls.indices) }.map { i ->
            async {
                val url = urls[i]
                val fileName = pageName(illust, i, url)
                // Already there (and not an empty leftover from an interrupted save): skip it.
                if (fileName in existing && (runCatching { fs.metadataOrNull(dir / fileName)?.size }.getOrNull() ?: 0L) > 0L) {
                    return@async PageOutcome.SKIPPED
                }
                val ok = (1..3).any { attempt ->
                    runCatching {
                        val bytes = downloads.withPermit { net.get(url).bodyAsBytes() }
                        check(bytes.isNotEmpty()) { "empty download" }
                        writes.withLock { fs.sink(dir / fileName).buffer().use { it.write(bytes) } }
                    }.onFailure { logger.w(it) { "page ${i + 1} of ${illust.id}, attempt $attempt failed" } }.isSuccess
                }
                if (ok) PageOutcome.SAVED else PageOutcome.FAILED
            }
        }.awaitAll()
        Result.Saved(
            saved = outcomes.count { it == PageOutcome.SAVED },
            skipped = outcomes.count { it == PageOutcome.SKIPPED },
            failed = outcomes.count { it == PageOutcome.FAILED },
        )
    }

    private enum class PageOutcome { SAVED, SKIPPED, FAILED }

    private suspend fun saveUgoira(fs: FileSystem, illust: Illust): Result {
        val name = "${fileBase(illust)}_1.gif".toPath()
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

    /** postID_title, with characters that are unsafe in file names removed. */
    private fun fileBase(illust: Illust): String {
        val title = illust.title.replace(Regex("""[\\/:*?"<>|\n\r\t\u0000]"""), "_").trim().trimStart('.').take(60)
        return if (title.isEmpty()) "${illust.id}" else "${illust.id}_$title"
    }

    /**
     * What tapping Download does: one page, a single-page post or an ugoira saves right away; a gallery opens the
     * pop-up to pick ZIP or folder.
     */
    fun request(illust: Illust, page: Int?, snack: SnackbarHostState) {
        if (page == null && !illust.isUgoira && illust.pageCount > 1) {
            ask = Ask(illust, snack)
        } else {
            launch(illust, page, snack)
        }
    }

    private fun partlySaved(r: Result.Saved): String {
        val done = r.saved + r.skipped
        return "Saved $done of ${done + r.failed}. ${r.failed} couldn't be saved: tap Download again to get them"
    }

    /** Starts a save that keeps running even if the screen it came from is closed, and reports the result in [snack]. */
    fun launch(illust: Illust, page: Int?, snack: SnackbarHostState, mode: GalleryMode = GalleryMode.FOLDER) {
        scope.launch {
            launch {
                snack.showSnackbar(
                    when {
                        illust.isUgoira -> "Saving GIF…"
                        page == null && illust.pageCount > 1 -> "Saving ${illust.pageCount} pictures…"
                        else -> "Saving original…"
                    },
                )
            }
            val message = when (val result = save(illust, page, mode)) {
                is Result.Saved -> when {
                    result.failed > 0 -> partlySaved(result)
                    result.into != null && result.saved > 0 -> "Saved ${result.saved} pictures to ${result.into}"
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

/** Returns a function that saves a work (or one of its pages; galleries ask ZIP or folder) with a snackbar. */
@Composable
fun rememberQuickSave(snack: SnackbarHostState = LocalSnackBarHost.current): (Illust, Int?) -> Unit = remember(snack) {
    { illust, page -> QuickSave.request(illust, page, snack) }
}
