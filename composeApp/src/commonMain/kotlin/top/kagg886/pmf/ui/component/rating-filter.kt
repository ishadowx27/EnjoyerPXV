package top.kagg886.pmf.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.Safety
import top.kagg886.pmf.util.safety

/** Which ratings are shown in lists of posts; shared by every list and kept between app starts. */
object RatingFilter {
    var safe by mutableStateOf(EnjoyerConfig.showSafe)
        private set
    var sexy by mutableStateOf(EnjoyerConfig.showSexy)
        private set
    var r18 by mutableStateOf(EnjoyerConfig.showR18)
        private set

    fun shows(illust: Illust): Boolean = when (illust.safety) {
        Safety.SAFE -> safe
        Safety.QUESTIONABLE -> sexy
        Safety.R18 -> r18
        Safety.R18G -> false
    }

    /** Turns one rating on or off; at least one always stays on. */
    fun toggle(safety: Safety) {
        val next = Triple(
            if (safety == Safety.SAFE) !safe else safe,
            if (safety == Safety.QUESTIONABLE) !sexy else sexy,
            if (safety == Safety.R18) !r18 else r18,
        )
        if (!next.first && !next.second && !next.third) return
        safe = next.first
        sexy = next.second
        r18 = next.third
        EnjoyerConfig.showSafe = safe
        EnjoyerConfig.showSexy = sexy
        EnjoyerConfig.showR18 = r18
    }
}

/**
 * The three color buttons above every list of posts: green safe, yellow sexy, red R-18. A filled button means
 * those posts are shown; tap one to hide or show them everywhere.
 */
@Composable
fun RatingFilterBar(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Show", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
        RatingButton("Safe", Safety.SAFE, RatingFilter.safe)
        RatingButton("Sexy", Safety.QUESTIONABLE, RatingFilter.sexy)
        RatingButton("R-18", Safety.R18, RatingFilter.r18)
    }
}

@Composable
private fun RatingButton(label: String, safety: Safety, on: Boolean) {
    val color = safety.frame
    Surface(
        shape = RoundedCornerShape(50),
        color = if (on) color else Color.Transparent,
        border = BorderStroke(2.dp, color),
        modifier = Modifier
            .semantics {
                contentDescription = "$label posts"
                stateDescription = if (on) "shown" else "hidden"
            }
            .clickable(role = Role.Switch) { RatingFilter.toggle(safety) },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(16.dp).background(if (on) Color.White.copy(alpha = 0.9f) else color, CircleShape)
                    .border(1.dp, color, CircleShape),
            ) {
                if (on) Icon(Icons.Default.Check, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (on) (if (safety == Safety.QUESTIONABLE) Color.Black else Color.White) else color,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}
