package top.kagg886.pmf.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.PlatformContext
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
import top.kagg886.pmf.util.readTextInArea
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
    val ctx = LocalPlatformContext.current
    val translation = remember(key) { PictureTextCache.getOrCreate(key) }
    LaunchedEffect(key, loaded) {
        if (!EnjoyerConfig.autoPictureText) return@LaunchedEffect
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

/** A box being drawn by holding a picture and sliding a finger (in the picture's own screen pixels). */
class AreaSelection {
    var rect by mutableStateOf<Rect?>(null)

    /** On after tapping the Select text button: the next drag draws a box straight away, no hold needed. */
    var armed by mutableStateOf(false)
}

/**
 * Hold, then slide: draws a selection box. Before the hold is recognized, taps, scrolling and swiping work as
 * usual; once it is, the finger only draws the box until it's lifted, then [onDone] gets the box.
 */
fun Modifier.selectArea(selection: AreaSelection, onStart: () -> Unit, onDone: (Rect) -> Unit): Modifier = pointerInput(selection) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val start = down.position
        val armed = selection.armed
        // Armed by the Select text button: take the touch right away so nothing scrolls.
        if (armed) down.consume()
        // Otherwise wait for a still hold; moving, lifting or a second finger means it's something else.
        val stillHeld = armed || withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || event.changes.size > 1) return@withTimeoutOrNull false
                if ((change.position - start).getDistance() > viewConfiguration.touchSlop) {
                    return@withTimeoutOrNull false
                }
            }
            @Suppress("UNREACHABLE_CODE")
            false
        } == null
        if (!stillHeld) return@awaitEachGesture
        if (!armed) onStart()
        var end = start
        selection.rect = Rect(start, start)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            end = change.position
            selection.rect = Rect(
                minOf(start.x, end.x),
                minOf(start.y, end.y),
                maxOf(start.x, end.x),
                maxOf(start.y, end.y),
            )
        }
        val box = selection.rect
        selection.rect = null
        selection.armed = false
        if (box != null && box.width > 24f && box.height > 24f) onDone(box)
    }
}

/** The dashed outline of the box being drawn. */
@Composable
fun AreaSelectionFrame(selection: AreaSelection) {
    if (selection.armed && selection.rect == null) {
        // Waiting for the drag: a soft tint and a hint over the picture.
        Box(Modifier.fillMaxSize().background(Color(0x22FFEB3B)), contentAlignment = Alignment.Center) {
            Text(
                "Drag a box around the text",
                color = Color.Black,
                modifier = Modifier.background(Color(0xEEFFF59D), RoundedCornerShape(8.dp)).padding(8.dp),
            )
        }
    }
    val rect = selection.rect ?: return
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0x33FFEB3B), rect.topLeft, rect.size)
        drawRect(
            Color(0xFFF9A825),
            rect.topLeft,
            rect.size,
            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))),
        )
    }
}

/**
 * Reads the text inside a box drawn over a picture and adds it, translated, as a box of its own.
 * [area] is in screen pixels and [bounds] is where the picture is on screen. Returns a message to show.
 */
suspend fun translateDrawnArea(ctx: PlatformContext, key: String, area: Rect, bounds: Rect): String {
    if (bounds.isEmpty) return "The picture is still loading"
    val l = ((area.left - bounds.left) / bounds.width).coerceIn(0f, 1f)
    val t = ((area.top - bounds.top) / bounds.height).coerceIn(0f, 1f)
    val r = ((area.right - bounds.left) / bounds.width).coerceIn(0f, 1f)
    val b = ((area.bottom - bounds.top) / bounds.height).coerceIn(0f, 1f)
    if (r - l < 0.01f || b - t < 0.01f) return "That box is outside the picture"
    val bytes = withContext(Dispatchers.Default) { ctx.readBytes(key) } ?: return "The picture is still loading"
    val text = runCatching { readLock.withLock { readTextInArea(bytes, l, t, r, b) } }
        .getOrElse { return "Couldn't read that area: ${it.message ?: "unknown error"}" }
    if (text.isBlank()) return "No text found in that box"
    val translation = PictureTextCache.getOrCreate(key)
    val box = TranslatedBox(PictureTextBlock(text, l, t, r, b))
    translation.boxes = (translation.boxes ?: emptyList()) + box
    translation.visible = true
    box.tap()
    return if (box.english != null) "Translated" else "Couldn't translate that box; tap it to try again"
}

/** The Select text button: tap, then drag a box around text to read and translate it. */
@Composable
fun SelectTextButton(selection: AreaSelection, modifier: Modifier = Modifier) {
    FilledTonalIconButton(
        onClick = { selection.armed = !selection.armed },
        colors = if (selection.armed) {
            IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xFFFFEB3B), contentColor = Color.Black)
        } else {
            IconButtonDefaults.filledTonalIconButtonColors()
        },
        modifier = modifier,
    ) {
        Icon(SelectAreaIcon, contentDescription = if (selection.armed) "Cancel selecting" else "Select text to translate")
    }
}

/** A dashed square: "select an area". */
val SelectAreaIcon: ImageVector by lazy {
    ImageVector.Builder("SelectArea", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            // Corners
            moveTo(3f, 3f)
            horizontalLineToRelative(5f)
            verticalLineToRelative(2f)
            horizontalLineTo(5f)
            verticalLineToRelative(3f)
            horizontalLineTo(3f)
            close()
            moveTo(16f, 3f)
            horizontalLineToRelative(5f)
            verticalLineToRelative(5f)
            horizontalLineToRelative(-2f)
            verticalLineTo(5f)
            horizontalLineToRelative(-3f)
            close()
            moveTo(3f, 16f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(3f)
            horizontalLineToRelative(3f)
            verticalLineToRelative(2f)
            horizontalLineTo(3f)
            close()
            moveTo(19f, 16f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(5f)
            horizontalLineToRelative(-5f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(3f)
            close()
            // Dashes between the corners
            moveTo(10f, 3f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-4f)
            close()
            moveTo(10f, 19f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-4f)
            close()
            moveTo(3f, 10f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(4f)
            horizontalLineTo(3f)
            close()
            moveTo(19f, 10f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(4f)
            horizontalLineToRelative(-2f)
            close()
        }
    }.build()
}
