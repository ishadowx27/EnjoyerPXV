package top.kagg886.pmf.ui.component

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/** Messages stay up for 1 second; messages with a button (like "Yes") get 3 seconds so there is time to tap it. */
@Composable
fun ShortSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val current = hostState.currentSnackbarData
    LaunchedEffect(current) {
        if (current == null) return@LaunchedEffect
        delay(if (current.visuals.actionLabel == null) 1000L else 3000L)
        current.dismiss()
    }
    SnackbarHost(hostState = hostState, modifier = modifier)
}
