package top.kagg886.pmf.ui.component

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import top.kagg886.pmf.backend.EnjoyerConfig

/** Messages stay up for 1 second (Settings > EnjoyerPXV); ones with a button (like "Yes") get 2 seconds more to tap it. */
@Composable
fun ShortSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val current = hostState.currentSnackbarData
    LaunchedEffect(current) {
        if (current == null) return@LaunchedEffect
        val base = EnjoyerConfig.messageMillis.toLong()
        delay(if (current.visuals.actionLabel == null) base else base + 2000L)
        current.dismiss()
    }
    SnackbarHost(hostState = hostState, modifier = modifier)
}
