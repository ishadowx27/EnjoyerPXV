package top.kagg886.pmf.ui.route.main.detail.illust

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectSideEffect
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.util.IllustFetchScreen
import top.kagg886.pmf.ui.util.IllustFetchSideEffect
import top.kagg886.pmf.ui.util.removeLastOrNullWorkaround
import top.kagg886.pmf.util.stringResource

@Serializable
data class IllustSimilarRoute(val id: Long) : NavKey

@Composable
fun IllustSimilarScreen(route: IllustSimilarRoute) {
    val id = route.id
    // Two modes: Similar/Recent (Pixiv's related works) and Timeless (matches from every year).
    var timeless by rememberSaveable { mutableStateOf(false) }
    val similarModel = koinViewModel<IllustSimilarViewModel>(key = "similar_illust_${id}_$timeless") {
        parametersOf(id, timeless)
    }
    val stack = LocalNavBackStack.current
    val snackbarHostState = LocalSnackBarHost.current
    similarModel.collectSideEffect { effect ->
        when (effect) {
            is IllustFetchSideEffect.Toast -> {
                snackbarHostState.showSnackbar(effect.msg)
            }

            is IllustFetchSideEffect.NavigateIllustDetail -> {
                stack += effect.route
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(Res.string.find_similar_illust))
                },
                navigationIcon = {
                    IconButton(onClick = { stack.removeLastOrNullWorkaround() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
                actions = { HomeButton() },
            )
        },
    ) {
        Column(Modifier.padding(it)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                SegmentedButton(
                    selected = !timeless,
                    onClick = { timeless = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    label = { Text("Similar/Recent") },
                )
                SegmentedButton(
                    selected = timeless,
                    onClick = { timeless = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    label = { Text("Timeless") },
                )
            }
            Box(Modifier.weight(1f)) {
                IllustFetchScreen(similarModel)
            }
        }
    }
}
