package top.kagg886.pmf.ui.route.main.detail.illust

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
import top.kagg886.pmf.util.SearchWords
import top.kagg886.pmf.util.stringResource

@Serializable
data class IllustSimilarRoute(val id: Long) : NavKey

@Composable
fun IllustSimilarScreen(route: IllustSimilarRoute) {
    val id = route.id
    // Two modes: Similar/Recent (Pixiv's related works) and Timeless (matches from every year).
    var timeless by rememberSaveable { mutableStateOf(false) }
    // Words the posts must have in their tags, title or description, one per line.
    var wanted by rememberSaveable { mutableStateOf("") }
    val words = wanted.lines().filter { it.isNotEmpty() }
    val similarModel = koinViewModel<IllustSimilarViewModel>(key = "similar_illust_${id}_${timeless}_$wanted") {
        parametersOf(id, timeless, SimilarWords(words))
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
            WordFilter(words) { wanted = it.joinToString("\n") }
            Box(Modifier.weight(1f)) {
                key(similarModel) {
                    IllustFetchScreen(
                        model = similarModel,
                        emptyText = if (words.isEmpty()) null else "No similar posts with ${words.joinToString(" and ") { it.replace(", ", " or ") }}",
                    )
                }
            }
        }
    }
}

/** A field to narrow the list down with words of your own, and the words added so far. */
@Composable
private fun WordFilter(words: List<String>, onChange: (List<String>) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val add = {
        val word = SearchWords.show(SearchWords.read(text))
        if (word.isNotEmpty()) {
            if (words.none { it.equals(word, true) }) onChange(words + word)
            text = ""
            keyboard?.hide()
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.replace("\n", " ") },
        placeholder = { Text("Only posts with… (a word or tag)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingText = { Text("Comma: any of them (cat, dog). Add one by one: all of them.") },
        trailingIcon = {
            IconButton(onClick = add, enabled = text.isNotBlank()) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add word")
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { add() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        for (word in words) {
            InputChip(
                selected = true,
                onClick = { onChange(words - word) },
                label = { Text(word) },
                trailingIcon = { Icon(imageVector = Icons.Default.Close, contentDescription = "Remove word") },
            )
        }
    }
}
