package top.kagg886.pmf.ui.util

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.Safety
import top.kagg886.pmf.util.safety

private val AnimatedColor = Color(0xFF1E88E5)

private fun Safety.label() = when (this) {
    Safety.SAFE -> "SAFE"
    Safety.QUESTIONABLE -> "SEXY"
    Safety.R18 -> "R-18"
    Safety.R18G -> "R-18G"
}

/**
 * The marks on a preview picture (never inside a post or the full-screen view):
 * - a small ribbon across the top-left corner, like a "SOLD" ribbon: green SAFE, yellow SEXY, red R-18
 *   (or a thin colored frame instead, or nothing, as set in Settings > Look & layout);
 * - a blue ribbon with a play button across the top-right corner on animated posts (ugoira).
 */
fun Modifier.ratingMarks(illust: Illust, shape: Shape = RoundedCornerShape(8.dp)): Modifier = composed {
    val marker = EnjoyerConfig.ratingMarker
    val animated = EnjoyerConfig.animatedRibbon && illust.isUgoira
    if (marker == EnjoyerConfig.MARKER_NONE && !animated) return@composed this
    val safety = illust.safety
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val band = with(density) { EnjoyerConfig.ribbonSize.coerceIn(8, 28).dp.toPx() }
    var result: Modifier = this
    if (marker == EnjoyerConfig.MARKER_FRAME) {
        val width = with(density) { EnjoyerConfig.safetyFrameWidth.coerceIn(1, 20).toDp() }
        result = result.border(width, safety.frame, shape)
    }
    result.drawWithContent {
        drawContent()
        clipRect {
            if (marker == EnjoyerConfig.MARKER_RIBBON) {
                drawRibbon(measurer, band, safety.frame, safety.label(), leftCorner = true)
            }
            if (animated) {
                drawRibbon(measurer, band, AnimatedColor, "▶", leftCorner = false)
            }
        }
    }
}

/** A band across one top corner, with its text centered on it. */
private fun DrawScope.drawRibbon(measurer: TextMeasurer, band: Float, color: Color, text: String, leftCorner: Boolean) {
    // The band's middle line crosses the two edges at this distance from the corner.
    val reach = band * 2.6f
    val offset = reach / sqrt(2f)
    val pivot = if (leftCorner) Offset.Zero else Offset(size.width, 0f)
    translate(pivot.x, pivot.y) {
        rotate(if (leftCorner) -45f else 45f, pivot = Offset.Zero) {
            val y = offset
            // Thin dark edge, then the colored band.
            drawRect(
                Color.Black.copy(alpha = 0.35f),
                Offset(-reach * 2, y - band / 2 - 1f),
                Size(reach * 4, band + 2f),
            )
            drawRect(color, Offset(-reach * 2, y - band / 2), Size(reach * 4, band))
            val ink = if (color.luminance() > 0.5f) Color.Black else Color.White
            val layout = measurer.measure(
                text,
                TextStyle(color = ink, fontWeight = FontWeight.Bold, fontSize = (band * 0.55f).toSp()),
            )
            drawText(layout, topLeft = Offset(-layout.size.width / 2f, y - layout.size.height / 2f))
        }
    }
}
