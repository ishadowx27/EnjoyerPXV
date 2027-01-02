package top.kagg886.pmf.ui.route.main.recommend

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.ui.route.main.play.DiceRoute
import top.kagg886.pmf.ui.route.main.play.ThisOrThatRoute

/** Above Home's posts: the games that teach it your taste, and how much of Home is your taste instead of pixiv's picks. */
@Composable
fun HomeTasteBar(onShareChange: () -> Unit) {
    val stack = LocalNavBackStack.current
    var open by rememberSaveable { mutableStateOf(false) }
    var share by remember { mutableIntStateOf(EnjoyerConfig.homeTasteShare.coerceIn(0, 100)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { stack += ThisOrThatRoute }, label = { Text("This or That") })
            AssistChip(onClick = { stack += DiceRoute }, label = { Text("Dice") })
            FilterChip(selected = open, onClick = { open = !open }, label = { Text("My taste $share%") })
        }
        AnimatedVisibility(open) {
            Column {
                Slider(
                    value = share.toFloat(),
                    onValueChange = { share = (it / STEP).roundToInt() * STEP },
                    onValueChangeFinished = {
                        if (share != EnjoyerConfig.homeTasteShare) {
                            EnjoyerConfig.homeTasteShare = share
                            onShareChange()
                        }
                    },
                    valueRange = 0f..100f,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pixiv's picks", style = MaterialTheme.typography.bodySmall)
                    Text("My taste", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private const val STEP = 5
