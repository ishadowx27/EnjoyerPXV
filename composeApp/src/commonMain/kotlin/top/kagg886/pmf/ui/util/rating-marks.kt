package top.kagg886.pmf.ui.util

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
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
fun Modifier.ratingMarks(illust: Illust, shape: Shape = RoundedCornerShape(8.dp)): Modifier {
    val marker = EnjoyerConfig.ratingMarker
    val animated = EnjoyerConfig.animatedRibbon && illust.isUgoira
    if (marker == EnjoyerConfig.MARKER_NONE && !animated) return this
    val color = illust.safety.frame
    val ribbon = EnjoyerConfig.ribbonSize.coerceIn(8, 28).dp
    val frame = EnjoyerConfig.safetyFrameWidth.coerceIn(1, 20)
    return drawWithCache {
        val band = ribbon.toPx()
        val outline = if (marker == EnjoyerConfig.MARKER_FRAME) shape.createOutline(size, layoutDirection, this) else null
        val play = if (animated) playCorner(band) else null
        onDrawWithContent {
            drawContent()
            clipRect {
                // Half of the line falls outside the picture, so it's drawn twice as wide.
                outline?.let { drawOutline(it, color, style = Stroke(frame * 2f)) }
                if (marker == EnjoyerConfig.MARKER_RIBBON) drawRibbon(band, color)
                play?.let { (corner, arrow) ->
                    drawPath(corner, AnimatedColor)
                    drawPath(arrow, Color.White)
                }
            }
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

/** The little top-left triangle between the corner and the ribbon, with its play arrow, for animated posts. */
private fun playCorner(band: Float): Pair<Path, Path> {
    // Where the ribbon's inner edge meets the top and left edges.
    val leg = band * 2.6f - band / sqrt(2f)
    val corner = Path().apply {
        moveTo(0f, 0f)
        lineTo(leg, 0f)
        lineTo(0f, leg)
        close()
    }
    // The triangle's center is a third of the way along each leg.
    val center = leg / 3f
    val half = leg * 0.15f
    val arrow = Path().apply {
        moveTo(center - half * 0.7f, center - half)
        lineTo(center + half, center)
        lineTo(center - half * 0.7f, center + half)
        close()
    }
    return corner to arrow
}
