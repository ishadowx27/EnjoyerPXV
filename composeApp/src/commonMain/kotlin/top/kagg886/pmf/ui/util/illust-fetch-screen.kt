package top.kagg886.pmf.ui.util

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.compose.collectAsState
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.component.BackToTopOrRefreshButton
import top.kagg886.pmf.ui.component.ErrorPage
import top.kagg886.pmf.ui.component.FavoriteButton
import top.kagg886.pmf.ui.component.FavoriteState
import top.kagg886.pmf.ui.component.Loading
import top.kagg886.pmf.ui.component.PostActionsDialog
import top.kagg886.pmf.ui.component.RatingFilter
import top.kagg886.pmf.ui.component.RatingFilterBar
import top.kagg886.pmf.ui.component.collapsable.v3.LocalConnectedStateKey
import top.kagg886.pmf.ui.component.collapsable.v3.nestedScrollWorkaround
import top.kagg886.pmf.ui.component.dialog.TagFavoriteDialog
import top.kagg886.pmf.ui.component.icon.Download
import top.kagg886.pmf.ui.component.icon.Robot
import top.kagg886.pmf.ui.component.scroll.VerticalScrollbar
import top.kagg886.pmf.ui.component.scroll.rememberScrollbarAdapter
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.rememberQuickSave
import top.kagg886.pmf.util.stringResource

@Composable
fun IllustFetchScreen(model: IllustFetchViewModel, emptyText: String? = null, header: (@Composable () -> Unit)? = null) {
    val state by model.collectAsState()
    IllustFetchContent0(state, model, emptyText, header)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IllustFetchContent0(state: IllustFetchViewState, model: IllustFetchViewModel, emptyText: String?, header: (@Composable () -> Unit)?) {
    val scope = rememberCoroutineScope()
    val quickSave = rememberQuickSave()
    val data = model.data.collectAsLazyPagingItems()
    when {
        !data.loadState.isIdle && data.itemCount == 0 -> Loading()

        else -> {
            val scroll = state.scrollerState
            var isRefresh by remember { mutableStateOf(false) }

            val controller = remember {
                keyboardScrollerController(scroll) {
                    scroll.layoutInfo.viewportSize.height.toFloat()
                }
            }

            KeyListenerFromGlobalPipe(controller)

            val x = LocalConnectedStateKey.current

            PullToRefreshBox(
                isRefreshing = isRefresh,
                onRefresh = {
                    scope.launch {
                        isRefresh = true
                        model.refresh()
                        data.awaitNextState()
                        isRefresh = false
                    }
                },
                modifier = Modifier.ifThen(x != null) { nestedScrollWorkaround(state.scrollerState, x!!) }
                    .fillMaxSize(),
            ) {
                if (data.itemCount == 0 && data.loadState.isIdle) {
                    ErrorPage(text = emptyText ?: stringResource(Res.string.page_is_empty)) {
                        data.retry()
                    }
                    return@PullToRefreshBox
                }
                val columns = remember {
                    when (val it = AppConfig.galleryOptions) {
                        is AppConfig.Gallery.FixColumnCount -> StaggeredGridCells.Fixed(it.size)
                        is AppConfig.Gallery.FixWidth -> StaggeredGridCells.Adaptive(it.size.dp)
                    }
                }
                LazyVerticalStaggeredGrid(
                    columns = columns,
                    modifier = Modifier.fillMaxSize().padding(end = 8.dp),
                    state = scroll,
                ) {
                    if (header != null) item(span = StaggeredGridItemSpan.FullLine, key = "Header") { header() }
                    // The three color buttons: which ratings to show (green safe, yellow sexy, red R-18).
                    item(span = StaggeredGridItemSpan.FullLine, key = "RatingFilter") {
                        RatingFilterBar()
                    }
                    // fixme(tarsin): support placeholders
                    items(
                        count = data.itemCount,
                        key = { i -> data.peek(i)!!.id },
                    ) { i ->
                        val item = data[i]!!
                        // A post blocked from its menu disappears right away, and so do ratings switched off above.
                        if (BlockList.hides(item) || !RatingFilter.shows(item)) return@items
                        var actions by remember { mutableStateOf(false) }
                        if (actions) PostActionsDialog(item) { actions = false }
                        Box(modifier = Modifier.padding(5.dp)) {
                            Card(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CardDefaults.shape)
                                    // Corner ribbon: green SAFE, yellow SEXY, red R-18; blue play ribbon on animated posts.
                                    .ratingMarks(item, CardDefaults.shape)
                                    .combinedClickable(
                                        onClick = {
                                            val startIndex = (i - 10).coerceAtLeast(0)
                                            val endIndex = (i + 10).coerceAtMost(data.itemCount - 1)
                                            val todos = data.itemSnapshotList.items.subList(startIndex, endIndex + 1)
                                            model.performClick(
                                                item,
                                                i - startIndex,
                                                // endIndex is exclusive, we should include it.
                                                todos,
                                            )
                                        },
                                        // Holding a preview opens its menu (open, artist, like, bookmark, block).
                                        onLongClick = { actions = true },
                                        onClickLabel = "Open post",
                                        onLongClickLabel = "More options",
                                    ),
                            ) {
                                AsyncImage(
                                    model = item.imageUrls.content,
                                    modifier = Modifier.fillMaxWidth()
                                        .aspectRatio(item.width.toFloat() / item.height.toFloat()),
                                    contentDescription = null,
                                )
                            }

                            Row(modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp)) {
                                if (item.isAI) {
                                    Icon(
                                        modifier = Modifier.padding(end = 4.dp),
                                        imageVector = Robot,
                                        contentDescription = null,
                                        tint = Color.Yellow,
                                    )
                                }
                            }

                            var betterFavoriteDialog by remember { mutableStateOf(false) }
                            if (betterFavoriteDialog) {
                                TagFavoriteDialog(
                                    tags = item.tags,
                                    title = { Text(stringResource(Res.string.bookmark_extra_options)) },
                                    confirm = { tags, publicity ->
                                        model.likeIllust(item, publicity, tags).join()
                                        betterFavoriteDialog = false
                                    },
                                    cancel = {
                                        betterFavoriteDialog = false
                                    },
                                )
                            }

                            // One-tap save of the original upload (GIF for ugoira); size, corner and color are in Settings.
                            if (EnjoyerConfig.cardSaveButton) {
                                val size = EnjoyerConfig.cardSaveButtonSize
                                val corner = when (EnjoyerConfig.cardSaveButtonCorner) {
                                    EnjoyerConfig.CORNER_BOTTOM_END -> Alignment.BottomEnd
                                    EnjoyerConfig.CORNER_TOP_START -> Alignment.TopStart
                                    EnjoyerConfig.CORNER_TOP_END -> Alignment.TopEnd
                                    else -> Alignment.BottomStart
                                }
                                val color = EnjoyerConfig.cardSaveButtonColor
                                FilledTonalIconButton(
                                    onClick = { quickSave(item, null) },
                                    modifier = Modifier.align(corner).padding(4.dp).size(size.dp),
                                    colors = if (color == 0L) {
                                        IconButtonDefaults.filledTonalIconButtonColors()
                                    } else {
                                        IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(color.toInt()))
                                    },
                                ) {
                                    Icon(Download, contentDescription = "Save original", modifier = Modifier.size((size * 0.56f).dp))
                                }
                            }

                            FavoriteButton(
                                modifier = Modifier.align(Alignment.BottomEnd),
                                isFavorite = item.isBookMarked,
                                onModify = { target ->
                                    if (target == FavoriteState.Favorite) {
                                        model.likeIllust(item).join()
                                    } else {
                                        model.disLikeIllust(item).join()
                                    }
                                },
                                onDoubleClick = {
                                    betterFavoriteDialog = true
                                },
                            )
                        }
                    }
                    item(span = StaggeredGridItemSpan.FullLine, key = "Footer") {
                        if (!data.loadState.isIdle) {
                            Loading()
                        } else {
                            Text(
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                                text = stringResource(Res.string.no_more_data),
                            )
                        }
                    }
                }

                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scroll),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 4.dp),
                )

                BackToTopOrRefreshButton(
                    isNotInTop = scroll.canScrollBackward,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    onBackToTop = { scroll.animateScrollToItem(0) },
                    onRefresh = {
                        isRefresh = true
                        model.refresh()
                        data.awaitNextState()
                        isRefresh = false
                    },
                )
            }
        }
    }
}
