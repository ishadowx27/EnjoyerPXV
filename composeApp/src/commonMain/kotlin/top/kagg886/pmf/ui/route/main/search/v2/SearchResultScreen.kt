package top.kagg886.pmf.ui.route.main.search.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.component.TabContainer
import top.kagg886.pmf.ui.util.AuthorFetchScreen
import top.kagg886.pmf.ui.util.IllustFetchScreen
import top.kagg886.pmf.ui.util.IllustFetchSideEffect
import top.kagg886.pmf.ui.util.NovelFetchScreen
import top.kagg886.pmf.ui.util.removeLastOrNullWorkaround
import top.kagg886.pmf.util.SearchWords
import top.kagg886.pmf.util.stringResource

@Serializable
data class SearchResultRoute(
    val keyword: List<String>,
    val sort: SearchSort,
    val target: SearchTarget,
) : NavKey

@Composable
fun SearchResultScreen(route: SearchResultRoute) {
    val (keyword, sort, target) = route
    val model = koinViewModel<SearchResultViewModel> { parametersOf(keyword, sort, target) }
    val state by model.collectAsState()
    val stack = LocalNavBackStack.current
    val snackbarHostState = LocalSnackBarHost.current

    model.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is SearchResultSideEffect.Toast -> {
                snackbarHostState.showSnackbar(sideEffect.message)
            }

            is SearchResultSideEffect.NavigateBack -> {
                stack.removeLastOrNullWorkaround()
            }
        }
    }

    var editing by remember { mutableStateOf(false) }
    if (editing) {
        EditSearchDialog(
            route = route,
            onDismiss = { editing = false },
            onSearch = { edited ->
                editing = false
                // The edited search takes this one's place, so Back still returns to the post.
                if (edited != route) stack[stack.lastIndex] = edited
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            Res.string.search_result_for,
                            SearchWords.show(state.keyword),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(onClickLabel = "Edit search") { editing = true },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { stack.removeLastOrNullWorkaround() }) {
                        Icon(Icons.AutoMirrored.Default.ArrowBack, null)
                    }
                },
                actions = {
                    // The pencil: add, change or delete the searched tags without starting over.
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit search")
                    }
                    HomeButton()
                },
            )
        },
    ) { paddingValues ->
        val data = buildMap<String, (@Composable () -> Unit)> {
            state.illustRepo?.let { repo ->
                put(
                    stringResource(Res.string.illust),
                    {
                        repo.collectSideEffect { effect ->
                            when (effect) {
                                is IllustFetchSideEffect.Toast -> {
                                    snackbarHostState.showSnackbar(effect.msg)
                                }

                                is IllustFetchSideEffect.NavigateIllustDetail -> {
                                    stack += effect.route
                                }
                            }
                        }
                        IllustFetchScreen(repo)
                    },
                )
            }
            state.novelRepo?.let {
                put(stringResource(Res.string.novel), { NovelFetchScreen(it) })
            }
            state.authorRepo?.let {
                put(stringResource(Res.string.user), { AuthorFetchScreen(it) })
            }
        }

        var tab by rememberSaveable {
            mutableStateOf(
                data.keys.first(),
            )
        }

        TabContainer(
            modifier = Modifier.padding(paddingValues),
            tab = data.keys.toList(),
            tabTitle = { Text(it) },
            current = tab,
            onCurrentChange = { tab = it },
        ) {
            data[it]?.invoke()
        }
    }
}

/** Edit the searched tags as text: a space means all of them, a comma any of them. */
@Composable
private fun EditSearchDialog(route: SearchResultRoute, onDismiss: () -> Unit, onSearch: (SearchResultRoute) -> Unit) {
    val start = SearchWords.show(route.keyword)
    var draft by remember { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    val byTags = route.target == SearchTarget.EXACT_MATCH_FOR_TAGS || route.target == SearchTarget.PARTIAL_MATCH_FOR_TAGS
    var exact by remember { mutableStateOf(route.target == SearchTarget.EXACT_MATCH_FOR_TAGS) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val words = SearchWords.read(draft.text)
    fun search() {
        if (words.isEmpty()) return
        val target = when {
            !byTags -> route.target
            exact -> SearchTarget.EXACT_MATCH_FOR_TAGS
            else -> SearchTarget.PARTIAL_MATCH_FOR_TAGS
        }
        onSearch(route.copy(keyword = words, target = target))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit search") },
        text = {
            Column {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Tags or words") },
                    supportingText = { Text("Space: has all of them. Comma: has any of them.") },
                    trailingIcon = {
                        if (draft.text.isNotEmpty()) {
                            IconButton(onClick = { draft = TextFieldValue() }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (byTags) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().toggleable(exact, role = Role.Checkbox) { exact = it }.padding(top = 8.dp),
                    ) {
                        Checkbox(checked = exact, onCheckedChange = null)
                        Text("Whole tags only", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { search() }, enabled = words.isNotEmpty()) { Text("Search") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
