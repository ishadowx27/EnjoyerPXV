package top.kagg886.pmf.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.LocalPlatformContext
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.PictureTextBlock
import top.kagg886.pmf.util.readPictureText
import top.kagg886.pmf.util.translateToEnglish

/**
 * One box over a picture: the text found there. It's translated when you tap it (or straight away when
 * "Show the English right away" is on); tapping again switches between the English and the original.
 */
class TranslatedBox(val block: PictureTextBlock) {
    var english by mutableStateOf<String?>(null)
    var open by mutableStateOf(false)
    var translating by mutableStateOf(false)
    var failed by mutableStateOf(false)

    suspend fun tap() {
        when {
            english != null -> open = !open

            translating -> Unit

            else -> {
                translating = true
                failed = false
                runCatching { translateToEnglish(block.text) }
                    .onSuccess {
                        english = it
                        open = true
                    }
                    .onFailure { failed = true }
                translating = false
            }
        }
    }
}

private val readLock = Mutex()

/** Results kept while the app runs, per picture address, so a picture is read and translated only once. */
object PictureTextCache {
    private val entries = LinkedHashMap<String, PictureTranslation>()

    fun get(key: String): PictureTranslation? = entries[key]

    fun getOrCreate(key: String): PictureTranslation = entries.getOrPut(key) { PictureTranslation() }.also {
        if (entries.size > 60) entries.remove(entries.keys.first())
    }

    fun forget(key: String) {
        entries.remove(key)
    }
}

/**
 * Reads and translates the picture at [key] by itself once it has loaded (when that's turned on in Settings), then
 * draws the boxes over it. [size] is the picture's size on screen.
 */
@Composable
fun AutoPictureText(key: String, loaded: Boolean, size: IntSize) {
    if (!EnjoyerConfig.autoPictureText) return
    val ctx = LocalPlatformContext.current
    val translation = remember(key) { PictureTextCache.getOrCreate(key) }
    LaunchedEffect(key, loaded) {
        if (!loaded || translation.boxes != null || translation.reading) return@LaunchedEffect
        val bytes = withContext(Dispatchers.Default) { ctx.readBytes(key) } ?: return@LaunchedEffect
        runCatching { translation.run(bytes) }.onFailure { PictureTextCache.forget(key) }
    }
    Box(Modifier.fillMaxSize()) {
        PictureTextOverlay(translation, Rect(0f, 0f, size.width.toFloat(), size.height.toFloat()))
        if (translation.reading) {
            // A small spinner while the text is being read and translated.
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp),
            )
        }
    }
}

/** The text found in one picture. */
class PictureTranslation {
    var reading by mutableStateOf(false)
    var boxes by mutableStateOf<List<TranslatedBox>?>(null)
    var visible by mutableStateOf(true)

    /** Reads the picture's text and puts a box over each piece. Returns a short message. */
    suspend fun run(bytes: ByteArray): String {
        reading = true
        try {
            // One picture is read at a time; reading is heavy work for the phone.
            val blocks = readLock.withLock { readPictureText(bytes) }
            boxes = blocks.map { TranslatedBox(it) }
            visible = true
            if (blocks.isEmpty()) return "No Japanese, Korean or Chinese text found"
            if (EnjoyerConfig.pictureTextOpen) translateAll()
            return "Found ${blocks.size} text box${if (blocks.size == 1) "" else "es"}"
        } finally {
            reading = false
        }
    }

    /** Translates every box in one request (fewer requests means fewer "too busy" answers). */
    private suspend fun translateAll() {
        val list = boxes ?: return
        val joined = runCatching {
            translateToEnglish(list.joinToString("\n\n") { it.block.text })
                .split(Regex("\\n\\s*\\n"))
                .map { it.trim() }
        }.getOrNull()
        if (joined != null && joined.size == list.size) {
            list.zip(joined) { box, english ->
                box.english = english
                box.open = true
            }
        }
    }
}

/**
 * Draws the boxes over the picture. [bounds] is where the picture is on screen right now (it follows zooming and
 * panning). Boxes are see-through light yellow; tap one to translate it and show the English, tap again for the
 * original.
 */
@Composable
fun PictureTextOverlay(translation: PictureTranslation?, bounds: Rect) {
    val boxes = translation?.boxes ?: return
    if (!translation.visible || bounds.isEmpty) return
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        for (box in boxes) {
            val b = box.block
            val left = bounds.left + b.left * bounds.width
            val top = bounds.top + b.top * bounds.height
            val width = ((b.right - b.left) * bounds.width).coerceAtLeast(1f)
            val height = ((b.bottom - b.top) * bounds.height).coerceAtLeast(1f)
            val shape = RoundedCornerShape(4.dp)
            val showing = box.open && box.english != null
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(with(density) { width.toDp() }, with(density) { height.toDp() })
                    .background(if (showing) Color(0xF5FFFDE7) else Color(0x55FFEB3B), shape)
                    .border(1.dp, Color(0xCCF9A825), shape)
                    .clickable { scope.launch { box.tap() } },
            ) {
                when {
                    box.translating -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)

                    showing -> BasicText(
                        box.english.orEmpty(),
                        style = TextStyle(color = Color.Black, textAlign = TextAlign.Center),
                        autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 18.sp),
                        modifier = Modifier.padding(2.dp),
                    )

                    box.failed -> BasicText("!", style = TextStyle(color = Color(0xFFD32F2F)))
                }
            }
        }
    }
}
