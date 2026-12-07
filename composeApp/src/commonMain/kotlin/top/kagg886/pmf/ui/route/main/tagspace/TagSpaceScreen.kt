package top.kagg886.pmf.ui.route.main.tagspace

import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import top.kagg886.pmf.ui.route.main.detail.illust.IllustDetailRoute

/** Space: a row of posts for each tag from the posts you open, starred tags first. */
@Serializable
data object TagSpaceRoute : NavKey

/** Posts loaded for each tag, kept while the app runs; the refresh button clears it for a new set. */
private object SpaceFeedCache {
    val posts = HashMap<String, List<Illust>>()
}

@Composable
fun TagSpaceScreen() {
    var refreshes by remember { mutableIntStateOf(0) }
    NavigationItem.TAG_SPACE.composeWithAppBar(
        actions = {
            IconButton(onClick = {
                SpaceFeedCache.posts.clear()
                refreshes++
            }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        },
    ) {
        val data = SpaceInterests.data
        val sections = remember(data, refreshes) { SpaceInterests.sections(EnjoyerConfig.spaceSections) }
        if (sections.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Open some posts, and their tags will show up here as rows of more posts like them.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@composeWithAppBar
        }
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(sections, key = { it }) { tag ->
                SpaceSection(tag = tag, refreshes = refreshes)
            }
        }
    }
}

@Composable
private fun SpaceSection(tag: String, refreshes: Int) {
    val stack = LocalNavBackStack.current
    val starred = SpaceInterests.isStarred(tag)
    var posts by remember(tag, refreshes) { mutableStateOf(SpaceFeedCache.posts[tag]) }
    var failed by remember(tag, refreshes) { mutableStateOf(false) }

    LaunchedEffect(tag, refreshes) {
        if (posts != null) return@LaunchedEffect
        // Starred tags get more posts on each refresh.
        val wanted = if (SpaceInterests.isStarred(tag)) EnjoyerConfig.spaceStarredItems else EnjoyerConfig.spaceItems
        runCatching { loadPosts(tag, wanted.coerceIn(1, 60)) }
            .onSuccess {
                SpaceFeedCache.posts[tag] = it
                posts = it
            }
            .onFailure { failed = true }
    }

    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(tag, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SpaceInterests.translation(tag)?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Star: keep this tag at the top and show more of it on the next refresh.
            IconButton(onClick = { SpaceInterests.toggleStar(tag) }) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = if (starred) "Unstar" else "Star",
                    tint = if (starred) Color(0xFFFFC107) else MaterialTheme.colorScheme.outline,
                )
            }
            TextButton(onClick = { SpaceInterests.block(tag) }) { Text("Block") }
            // Remove: take it off Space for now.
            IconButton(onClick = { SpaceInterests.remove(tag) }) {
                Icon(Icons.Default.Close, contentDescription = "Remove")
            }
        }
        val list = posts
        when {
            failed -> Text("Couldn't load. Tap refresh to try again", modifier = Modifier.padding(12.dp))

            list == null -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            list.isEmpty() -> Text("Nothing new for this tag", modifier = Modifier.padding(12.dp))

            else -> {
                val ids = list.map { it.id }
                LazyRow(
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(list, key = { _, w -> w.id }) { index, work ->
                        AsyncImage(
                            model = work.imageUrls.content,
                            contentDescription = work.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(120.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { stack += IllustDetailRoute(index, ids) },
                        )
                    }
                }
            }
        }
    }
}

/** The tag's all-time popular posts mixed with its newest, shuffled; posts you already liked are left out. */
private suspend fun loadPosts(tag: String, wanted: Int): List<Illust> = coroutineScope {
    val client = PixivConfig.newAccountFromConfig()
    val popular = async {
        runCatching {
            client.searchIllust(tag) {
                searchTarget = SearchTarget.EXACT_MATCH_FOR_TAGS
                sort = SearchSort.POPULAR_DESC
            }
        }.getOrDefault(emptyList())
    }
    val newest = async {
        client.searchIllust(tag) {
            searchTarget = SearchTarget.EXACT_MATCH_FOR_TAGS
            sort = SearchSort.DATE_DESC
        }
    }
    listOf(popular, newest).awaitAll().flatten()
        .distinctBy { it.id }
        .filterNot { it.isBookMarked }
        .shuffled()
        .take(wanted)
}
