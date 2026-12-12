package top.kagg886.pmf.ui.route.main.tagspace

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pixko.module.search.searchIllust
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.NavigationItem
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.composeWithAppBar
import top.kagg886.pmf.ui.component.PostActionsDialog
import top.kagg886.pmf.ui.component.RatingFilter
import top.kagg886.pmf.ui.component.RatingFilterBar
import top.kagg886.pmf.ui.component.thumbnail
import top.kagg886.pmf.ui.route.main.detail.illust.IllustDetailRoute
import top.kagg886.pmf.ui.route.main.search.v2.SearchResultRoute
import top.kagg886.pmf.ui.util.ratingMarks
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.withoutBlocked

/** Space: rows of posts for a random pick of the tags from what you like, open and search. */
@Serializable
data object TagSpaceRoute : NavKey

/**
 * One tag's row: 30 posts mixing the tag's popular and newest works. Tap the tag's name to see all of its posts.
 */
private class SpaceRow(val tag: String) {
    val posts = mutableStateListOf<Illust>()
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var done by mutableStateOf(false)
    private var popularPage = 1
    private var newestPage = 1
    private var popularDone = false
    private var newestDone = false

    suspend fun loadMore() {
        if (loading || done) return
        loading = true
        failed = false
        runCatching {
            val fresh = mutableListOf<Illust>()
            val seen = posts.mapTo(HashSet()) { it.id }
            // Alternate between the tag's popular and newest works until 30 new posts are found.
            while (fresh.size < ROW_SIZE * 2 && !(popularDone && newestDone)) {
                if (!popularDone) {
                    // Popular sorting can be refused for accounts without Premium: then only newest is used.
                    val batch = runCatching { loadPage(tag, SearchSort.POPULAR_DESC, popularPage++) }.getOrDefault(emptyList())
                    if (batch.isEmpty() || popularPage > MAX_PAGES) popularDone = true
                    fresh += batch.filter { seen.add(it.id) }
                }
                if (!newestDone) {
                    val batch = loadPage(tag, SearchSort.DATE_DESC, newestPage++)
                    if (batch.isEmpty() || newestPage > MAX_PAGES) newestDone = true
                    fresh += batch.filter { seen.add(it.id) }
                }
            }
            // Each row holds 30 posts at most.
            done = true
            posts += fresh.filterNot { it.isBookMarked }.withoutBlocked().shuffled().take(ROW_SIZE)
        }.onFailure { failed = true }
        loading = false
    }

    private companion object {
        const val MAX_PAGES = 4
        const val ROW_SIZE = 30
    }
}

/** The current pick of tags and their rows, kept while the app runs; refresh makes a new pick. */
private object SpaceFeedCache {
    var pick: List<String>? = null
    val rows = HashMap<String, SpaceRow>()

    fun row(tag: String) = rows.getOrPut(tag) { SpaceRow(tag) }

    fun clear() {
        pick = null
        rows.clear()
    }
}

@Composable
fun TagSpaceScreen() {
    var refreshes by remember { mutableIntStateOf(0) }
    NavigationItem.TAG_SPACE.composeWithAppBar(
        actions = {
            IconButton(onClick = {
                SpaceFeedCache.clear()
                refreshes++
            }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        },
    ) {
        val blocked = BlockList.tags
        val sections = remember(refreshes) {
            SpaceFeedCache.pick ?: SpaceInterests.pick(EnjoyerConfig.spaceTagCount).also { SpaceFeedCache.pick = it }
        }.filter { SpaceInterests.isInPool(it) && it !in blocked }
        if (sections.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Like, open or search for some posts, and their tags will show up here as rows of more posts like them.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@composeWithAppBar
        }
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "RatingFilter") { RatingFilterBar() }
            items(sections, key = { it }) { tag ->
                SpaceSection(row = remember(tag, refreshes) { SpaceFeedCache.row(tag) })
            }
        }
    }
}

@Composable
private fun SpaceSection(row: SpaceRow) {
    val tag = row.tag
    val stack = LocalNavBackStack.current
    val scope = rememberCoroutineScope()
    val starred = SpaceInterests.isStarred(tag)
    val listState = rememberLazyListState()

    LaunchedEffect(row) { if (row.posts.isEmpty()) row.loadMore() }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp),
        ) {
            // Tap the tag's name to open all of its posts.
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable {
                    stack += SearchResultRoute(
                        keyword = listOf(tag),
                        sort = SearchSort.DATE_DESC,
                        target = SearchTarget.EXACT_MATCH_FOR_TAGS,
                    )
                },
            ) {
                Text(
                    tag,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SpaceInterests.translation(tag)?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Star: this tag is in every refresh, and marked with a star on every post that has it.
            IconButton(onClick = { SpaceInterests.toggleStar(tag) }) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = if (starred) "Unstar" else "Star",
                    tint = if (starred) Color(0xFFFFC107) else MaterialTheme.colorScheme.outline,
                )
            }
            // Block: hidden everywhere in the app.
            TextButton(onClick = { scope.launch { SpaceInterests.block(tag) } }) { Text("Block") }
            // Remove: take it off Space for now.
            IconButton(onClick = { SpaceInterests.remove(tag) }) {
                Icon(Icons.Default.Close, contentDescription = "Remove")
            }
        }
        val blocked = BlockList.tags
        val list = row.posts.filterNot { w -> BlockList.hides(w) || !RatingFilter.shows(w) || w.tags.any { it.name in blocked } }
        when {
            list.isEmpty() && row.failed -> TextButton(
                onClick = { scope.launch { row.loadMore() } },
                modifier = Modifier.padding(4.dp),
            ) { Text("Couldn't load. Tap to try again") }

            list.isEmpty() && (row.loading || !row.done) -> Box(
                Modifier.fillMaxWidth().height(120.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            list.isEmpty() -> Text("Nothing new for this tag", modifier = Modifier.padding(12.dp))

            else -> {
                val ids = list.map { it.id }
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(list, key = { _, w -> w.id }) { index, work ->
                        var actions by remember { mutableStateOf(false) }
                        if (actions) PostActionsDialog(work) { actions = false }
                        AsyncImage(
                            model = work.thumbnail(),
                            contentDescription = work.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(120.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .ratingMarks(work)
                                .combinedClickable(
                                    onClick = { stack += IllustDetailRoute(index, ids) },
                                    onLongClick = { actions = true },
                                    onClickLabel = "Open post",
                                    onLongClickLabel = "More options",
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** One page (30 works) of the tag's search results. */
private suspend fun loadPage(tag: String, sort: SearchSort, page: Int): List<Illust> = PixivConfig.newAccountFromConfig().searchIllust(tag) {
    searchTarget = SearchTarget.EXACT_MATCH_FOR_TAGS
    this.sort = sort
    this.page = page
}
