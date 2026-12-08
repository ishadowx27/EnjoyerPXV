package top.kagg886.pmf.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.NavigationItem

/** Jumps straight back to Home, however deep you are, dropping every screen opened on top of it. */
fun NavBackStack<NavKey>.goHome() {
    val home = NavigationItem.RECOMMEND.content
    val index = indexOf(home)
    if (index >= 0) {
        while (size > index + 1) removeAt(lastIndex)
    } else {
        add(home)
        while (size > 1) removeAt(0)
    }
}

/** The little house at the top of every screen below Home. */
@Composable
fun HomeButton(onBeforeGoingHome: () -> Unit = {}) {
    val stack = LocalNavBackStack.current
    if (stack.lastOrNull() == NavigationItem.RECOMMEND.content) return
    IconButton(onClick = {
        onBeforeGoingHome()
        stack.goHome()
    }) {
        Icon(Icons.Default.Home, contentDescription = "Go back home")
    }
}
