package top.kagg886.pmf.ui.route.main.search.v2

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.component.Loading
import top.kagg886.pmf.ui.component.SelectableTagGrid
import top.kagg886.pmf.ui.route.main.search.v2.components.HistoryItem
import top.kagg886.pmf.ui.util.removeLastOrNullWorkaround
import top.kagg886.pmf.util.SearchWords
import top.kagg886.pmf.util.stringResource

@Serializable
data object EmptySearchRoute : NavKey

@Composable
fun EmptySearchScreen() {
    val model = koinViewModel<EmptySearchViewModel>()
    val state by model.collectAsState()
    val stack = LocalNavBackStack.current
    val snackbarHostState = LocalSnackBarHost.current

    model.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is EmptySearchSideEffect.Toast -> {
                snackbarHostState.showSnackbar(sideEffect.message)
            }
        }
    }

    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all searches?") },
            text = { Text("Your whole search history and your most-searched tags will be erased.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    model.clearHistory()
                }) { Text("Clear all") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(Res.string.search))
                },
                navigationIcon = {
                    IconButton(onClick = { stack.removeLastOrNullWorkaround() }) {
                        Icon(Icons.AutoMirrored.Default.ArrowBack, null)
                    }
                },
                actions = {
                    HomeButton()
                    // A clearly labelled "Clear all", with a confirmation so it can't happen by accident.
                    TextButton(onClick = { confirmClear = true }) {
                        Icon(Icons.Default.Delete, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Clear all")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    stack += SearchPanelRoute()
                },
            ) {
                Icon(Icons.Default.Search, null)
            }
        },
    ) { paddingValues ->
        when (state) {
            is EmptySearchState.Loading -> Loading()

            is EmptySearchState.ShowHistoryList -> {
                val historyState = state as EmptySearchState.ShowHistoryList
                val histories by historyState.historyFlow.collectAsState(listOf())

                if (histories.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(paddingValues),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(Res.string.no_history))
                            Text(stringResource(Res.string.click_to_search))
                        }
                    }
                } else {
                    // Your 9 most-searched tags, counted over the whole history.
                    val topTags = remember(histories) {
                        histories.flatMap { SearchWords.words(it.keyword) }
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .groupingBy { it }
                            .eachCount()
                            .entries
                            .sortedByDescending { it.value }
                            .take(9)
                            .map { it.key }
                    }
                    val selected = remember { mutableStateListOf<String>() }
                    LazyColumn(Modifier.padding(paddingValues)) {
                        if (topTags.isNotEmpty()) {
                            item(key = "top_tags") {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Most searched", style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.height(8.dp))
                                    SelectableTagGrid(
                                        tags = topTags,
                                        selected = selected,
                                        onSearch = { tags ->
                                            stack += SearchResultRoute(
                                                keyword = tags,
                                                sort = SearchSort.DATE_DESC,
                                                target = SearchTarget.PARTIAL_MATCH_FOR_TAGS,
                                            )
                                        },
                                    )
                                }
                            }
                            item(key = "history_title") {
                                Text(
                                    "History",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                        }
                        items(histories) { item ->
                            HistoryItem(
                                onHistoryDelete = {
                                    model.deleteHistory(item)
                                },
                                onHistoryClicked = {
                                    stack += SearchPanelRoute(
                                        sort = item.initialSort,
                                        target = item.initialTarget,
                                        keyword = SearchWords.toChips(item.keyword),
                                    )
                                },
                                item = item,
                            )
                        }
                    }
                }
            }
        }
    }
}
