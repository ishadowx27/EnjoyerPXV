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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.PictureTextBlock
import top.kagg886.pmf.util.readPictureText
import top.kagg886.pmf.util.translateToEnglish

/** One box over a picture: the text found there, its English, and whether the English is showing. */
class TranslatedBox(val block: PictureTextBlock, val english: String) {
    // Shown in English straight away when "Show English right away" is on.
    var open by mutableStateOf(EnjoyerConfig.pictureTextOpen)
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

    /**
     * Reads the picture's text and translates it. Returns a short message for the snackbar.
     * All bubbles are translated in one request (fewer requests means fewer "too busy" answers);
     * if the pieces don't come back one-to-one, each bubble is translated on its own.
     */
    suspend fun run(bytes: ByteArray): String {
        reading = true
        try {
            // One picture is read at a time; reading is heavy work for the phone.
            val blocks = readLock.withLock { readPictureText(bytes) }
            if (blocks.isEmpty()) {
                boxes = emptyList()
                return "No Japanese, Korean or Chinese text found"
            }
            val joined = runCatching {
                translateToEnglish(blocks.joinToString("\n\n") { it.text }).split(Regex("\\n\\s*\\n")).map { it.trim() }
            }.getOrNull()
            val english = if (joined != null && joined.size == blocks.size) {
                joined
            } else {
                blocks.map { translateToEnglish(it.text) }
            }
            boxes = blocks.zip(english) { b, e -> TranslatedBox(b, e) }
            visible = true
            return "Found ${blocks.size} text box${if (blocks.size == 1) "" else "es"}. Tap one to see the English"
        } finally {
            reading = false
        }
    }
}

/**
 * Draws the boxes over the picture. [bounds] is where the picture is on screen right now (it follows zooming and
 * panning). Boxes are see-through outlines; tapping one covers it with the English, tapping again hides it.
 */
@Composable
fun PictureTextOverlay(translation: PictureTranslation?, bounds: Rect) {
    val boxes = translation?.boxes ?: return
    if (!translation.visible || bounds.isEmpty) return
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        for (box in boxes) {
            val b = box.block
            val left = bounds.left + b.left * bounds.width
            val top = bounds.top + b.top * bounds.height
            val width = ((b.right - b.left) * bounds.width).coerceAtLeast(1f)
            val height = ((b.bottom - b.top) * bounds.height).coerceAtLeast(1f)
            val shape = RoundedCornerShape(4.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(with(density) { width.toDp() }, with(density) { height.toDp() })
                    .background(if (box.open) Color.White.copy(alpha = 0.95f) else Color(0x220096FF), shape)
                    .border(1.5.dp, if (box.open) Color(0xFF7B1FA2) else Color(0xCC0096FF), shape)
                    .clickable { box.open = !box.open },
            ) {
                if (box.open) {
                    BasicText(
                        box.english,
                        style = TextStyle(color = Color.Black, textAlign = TextAlign.Center),
                        autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 18.sp),
                        modifier = Modifier.padding(2.dp),
                    )
                }
            }
        }
    }
}
