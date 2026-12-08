package top.kagg886.pmf.ui.util

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
import top.kagg886.pmf.util.safety

private val AnimatedColor = Color(0xFF1E88E5)

/**
 * The marks on a preview picture (never inside a post or the full-screen view):
 * - a small plain ribbon across the top-left corner, like a "SOLD" ribbon: green safe, yellow sexy, red R-18
 *   (or a thin colored frame instead, or nothing, as set in Settings > Look & layout);
 * - on animated posts (ugoira), a blue triangle with a play button filling the little corner above that ribbon.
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
                drawRibbon(band, safety.frame)
            }
            if (animated) drawPlayCorner(measurer, band)
        }
    }
}

/** A plain colored band across the top-left corner (no words). */
private fun DrawScope.drawRibbon(band: Float, color: Color) {
    // The band's middle line crosses the two edges at this distance from the corner.
    val reach = band * 2.6f
    val offset = reach / sqrt(2f)
    rotate(-45f, pivot = Offset.Zero) {
        val y = offset
        // Thin dark edge, then the colored band.
        drawRect(
            Color.Black.copy(alpha = 0.35f),
            Offset(-reach * 2, y - band / 2 - 1f),
            Size(reach * 4, band + 2f),
        )
        drawRect(color, Offset(-reach * 2, y - band / 2), Size(reach * 4, band))
    }
}

/** The little top-left triangle between the corner and the ribbon, in blue with ▶, for animated posts. */
private fun DrawScope.drawPlayCorner(measurer: TextMeasurer, band: Float) {
    // Where the ribbon's inner edge meets the top and left edges.
    val leg = band * 2.6f - band / sqrt(2f)
    val triangle = Path().apply {
        moveTo(0f, 0f)
        lineTo(leg, 0f)
        lineTo(0f, leg)
        close()
    }
    drawPath(triangle, AnimatedColor)
    val layout = measurer.measure(
        "▶",
        TextStyle(color = Color.White, fontWeight = FontWeight.Bold, fontSize = (leg * 0.36f).toSp()),
    )
    // The triangle's center is a third of the way along each leg.
    drawText(
        layout,
        topLeft = Offset(leg / 3f - layout.size.width / 2f, leg / 3f - layout.size.height / 2f),
    )
}
