package top.kagg886.pmf.ui.util

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.safety

/** The slim colored frame around a picture: green safe, orange-yellow questionable, red R-18. */
fun Modifier.safetyFrame(illust: Illust, shape: Shape = RoundedCornerShape(8.dp)): Modifier = composed {
    if (!EnjoyerConfig.safetyFrames) return@composed this
    val width = with(LocalDensity.current) { EnjoyerConfig.safetyFrameWidth.coerceIn(1, 20).toDp() }
    border(width, illust.safety.frame, shape)
}
