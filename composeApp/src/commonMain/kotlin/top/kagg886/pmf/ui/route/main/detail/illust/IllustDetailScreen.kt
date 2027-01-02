package top.kagg886.pmf.ui.route.main.detail.illust

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter.State
import coil3.compose.LocalPlatformContext
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.toUri
import com.alorma.compose.settings.ui.SettingsMenuLink
import com.dokar.chiptextfield.util.runIf
import kotlin.uuid.Uuid
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import okio.Buffer
import okio.buffer
import okio.use
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import top.kagg886.filepicker.FilePicker
import top.kagg886.filepicker.openFileSaver
import top.kagg886.pixko.Tag
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustImagesType
import top.kagg886.pixko.module.illust.IllustResult
import top.kagg886.pixko.module.illust.get
import top.kagg886.pixko.module.illust.getRelatedIllust
import top.kagg886.pixko.module.illust.getRelatedIllustNext
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pmf.*
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.Platform
import top.kagg886.pmf.backend.currentPlatform
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.backend.useTempFile
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.component.*
import top.kagg886.pmf.ui.component.AreaSelection
import top.kagg886.pmf.ui.component.AreaSelectionFrame
import top.kagg886.pmf.ui.component.AutoPictureText
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.component.PostActionsDialog
import top.kagg886.pmf.ui.component.RatingFilter
import top.kagg886.pmf.ui.component.RatingFilterBar
import top.kagg886.pmf.ui.component.SelectTextButton
import top.kagg886.pmf.ui.component.TagMatchChoice
import top.kagg886.pmf.ui.component.dialog.TagFavoriteDialog
import top.kagg886.pmf.ui.component.icon.Copy
import top.kagg886.pmf.ui.component.icon.Download
import top.kagg886.pmf.ui.component.icon.Save
import top.kagg886.pmf.ui.component.icon.View
import top.kagg886.pmf.ui.component.scroll.VerticalScrollbar
import top.kagg886.pmf.ui.component.scroll.rememberScrollbarAdapter
import top.kagg886.pmf.ui.component.searchFor
import top.kagg886.pmf.ui.component.selectArea
import top.kagg886.pmf.ui.component.thumbnail
import top.kagg886.pmf.ui.component.translateDrawnArea
import top.kagg886.pmf.ui.route.main.download.DownloadScreenModel
import top.kagg886.pmf.ui.route.main.search.v2.SearchResultRoute
import top.kagg886.pmf.ui.route.main.tagspace.SpaceInterests
import top.kagg886.pmf.ui.util.*
import top.kagg886.pmf.ui.util.ratingMarks
import top.kagg886.pmf.util.*
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.TranslateToggle
import top.kagg886.pmf.util.rememberTranslation
import top.kagg886.pmf.util.withoutBlocked

@Serializable
data class IllustDetailRoute(
    val index: Int,
    val todos: List<Int>,
) : NavKey

fun IllustDetailRoute(id: Int) = IllustDetailRoute(0, listOf(id))

@Composable
fun IllustDetailScreen(route: IllustDetailRoute) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val current = route.todos[route.index]
    val todos = route.todos
    HorizontalPager(state = rememberPagerState(initialPage = todos.indexOf(current)) { todos.size }) { index ->
        val illustId = todos[index]
        val model = koinViewModel<IllustDetailViewModel>(key = "$illustId") {
            parametersOf(illustId)
        }
        val state by model.collectAsState()
        val host = LocalSnackBarHost.current
        val nav = LocalNavBackStack.current
        model.collectSideEffect {
            when (it) {
                is IllustDetailSideEffect.Toast -> host.showSnackbar(it.msg)
                is IllustDetailSideEffect.NavigateBack -> nav.removeLastOrNullWorkaround()
            }
        }
        Box(Modifier.width(maxWidth).height(maxHeight)) {
            IllustDetailScreenContent(state, model)
        }
    }
}

@Composable
private fun IllustDetailScreenContent(
    state: IllustDetailViewState,
    model: IllustDetailViewModel,
) {
    when (state) {
        IllustDetailViewState.Error -> {
            ErrorPage(text = stringResource(Res.string.error)) {
                model.load()
            }
        }

        is IllustDetailViewState.Loading -> {
            val text by state.data.collectAsState()
            Loading(text = text)
        }

        is IllustDetailViewState.Success -> {
            if (useWideScreenMode) {
                WideScreenIllustDetail(state, model)
                return
            }
            IllustDetail(state, model)
        }
    }
}

@Composable
private fun IllustTopAppBar(
    illust: Illust,
    inViewLater: Boolean,
    onCommentPanelBtnClick: () -> Unit = {},
    onOriginImageRequest: () -> Unit = {},
    onViewLaterBtnClick: (Boolean) -> Unit = {},
    onBlackRequest: () -> Unit = {},
) {
    val stack = LocalNavBackStack.current
    TopAppBar(
        title = { Text(text = stringResource(Res.string.image_details)) },
        navigationIcon = {
            IconButton(onClick = { stack.removeLastOrNullWorkaround() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
            }
        },
        actions = {
            HomeButton()
            var enabled by remember { mutableStateOf(false) }
            IconButton(
                onClick = { enabled = true },
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Icon(Icons.Default.Menu, null)
            }
            DropdownMenu(
                expanded = enabled,
                onDismissRequest = { enabled = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.open_in_browser)) },
                    onClick = {
                        openBrowser("https://pixiv.net/artworks/${illust.id}")
                        enabled = false
                    },
                )

                if (inViewLater) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.remove_watch_later)) },
                        onClick = {
                            onViewLaterBtnClick(false)
                            enabled = false
                        },
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.add_watch_later)) },
                        onClick = {
                            onViewLaterBtnClick(true)
                            enabled = false
                        },
                    )
                }

                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.filter_add, stringResource(Res.string.user))) },
                    onClick = {
                        onBlackRequest()
                        enabled = false
                    },
                )

                val clip = LocalClipboard.current
                val scope = rememberCoroutineScope()
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.open_in_clipboard, stringResource(Res.string.illust))) },
                    onClick = {
                        scope.launch { clip.setText("${AppConfig.customShareDomain}/artworks/${illust.id}") }
                        enabled = false
                    },
                )

                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.show_original_image)) },
                    onClick = onOriginImageRequest,
                )

                val downloadModel = globalViewModel<DownloadScreenModel>()
                DropdownMenuItem(
                    text = { Text("Add to download list") },
                    onClick = {
                        downloadModel.startIllustDownload(illust)
                        enabled = false
                    },
                )
            }
            if (!useWideScreenMode) {
                IconButton(
                    onClick = onCommentPanelBtnClick,
                    modifier = Modifier.padding(start = 8.dp),
                ) {
                    Icon(Icons.Default.Edit, null)
                }
            }
        },
    )
}

@Composable
private fun WideScreenIllustDetail(
    state: IllustDetailViewState.Success,
    model: IllustDetailViewModel,
) {
    Scaffold(
        topBar = {
            IllustTopAppBar(
                illust = state.illust,
                inViewLater = state.itemInViewLater,
                onCommentPanelBtnClick = {},
                onOriginImageRequest = {
                    model.toggleOrigin()
                },
                onViewLaterBtnClick = {
                    if (it) model.addViewLater() else model.removeViewLater()
                },
                onBlackRequest = {
                    model.black()
                },
            )
        },
    ) {
        Row(modifier = Modifier.fillMaxSize().padding(it)) {
            Box(Modifier.fillMaxWidth(0.7f).fillMaxHeight()) {
                IllustPreview(state, model) {
                    model.toggleOrigin()
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                IllustComment(state.illust)
            }
        }
    }
}

@Composable
private fun IllustDetail(
    state: IllustDetailViewState.Success,
    model: IllustDetailViewModel,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    SupportRTLModalNavigationDrawer(
        drawerContent = {
            ModalDrawerSheet {
                IllustComment(state.illust)
            }
        },
        rtlLayout = true,
        drawerState = drawerState,
        // 滑动展开comment模式且comment panel open时，需要启用手势滑动关闭
        gesturesEnabled = AppConfig.illustDetailOpenFor == AppConfig.DetailSlideOpenFor.OpenComment || drawerState.isOpen,
    ) {
        Scaffold(
            topBar = {
                IllustTopAppBar(
                    illust = state.illust,
                    inViewLater = state.itemInViewLater,
                    onCommentPanelBtnClick = {
                        scope.launch {
                            if (drawerState.isOpen) {
                                drawerState.close()
                            } else {
                                drawerState.open()
                            }
                        }
                    },
                    onOriginImageRequest = {
                        model.toggleOrigin()
                    },
                    onViewLaterBtnClick = {
                        if (it) model.addViewLater() else model.removeViewLater()
                    },
                    onBlackRequest = {
                        model.black()
                    },
                )
            },
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(it)) {
                IllustPreview(state, model) {
                    model.toggleOrigin()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IllustPreview(
    state: IllustDetailViewState.Success,
    model: IllustDetailViewModel,
    onOriginImageRequest: () -> Unit,
) {
    val stack = LocalNavBackStack.current
    val illust = state.illust
    val quickSave = rememberQuickSave()
    // Opening a post teaches the Space tab which tags you're into.
    LaunchedEffect(illust.id) { SpaceInterests.record(illust) }
    Box(modifier = Modifier.fillMaxSize()) {
        val scroll = rememberLazyListState()

        val controller = remember {
            keyboardScrollerController(scroll) {
                scroll.layoutInfo.viewportSize.height.toFloat()
            }
        }

        KeyListenerFromGlobalPipe(controller)

        var preview by remember { mutableStateOf(false) }
        var startIndex by remember { mutableStateOf(0) }
        // The pictures shown in the post, reused as instant previews in the full-screen view.
        val shownPictures = remember(illust.id) { mutableMapOf<Int, MemoryCache.Key>() }
        if (preview) {
            ImagePreviewer(
                onDismiss = { preview = false },
                // The gallery always shows the full-size originals, whatever size the detail page uses.
                data = if (illust.isUgoira) {
                    state.data
                } else {
                    illust.contentImages[IllustImagesType.ORIGIN]?.map(String::toUri) ?: state.data
                },
                modifier = Modifier.fillMaxSize(),
                startIndex = startIndex,
                onQuickSave = { page, snack -> QuickSave.launch(illust, page, snack) },
                previews = shownPictures,
                textKeys = state.data.map { it.toString() },
            )
        }

        var expand by remember { mutableStateOf(AppConfig.illustDetailsShowAll) }
        val img by remember(state.data.hashCode(), expand) {
            mutableStateOf(state.data.let { if (!expand) it.take(3) else it })
        }
        LazyColumn(
            state = scroll,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(img, key = { i, _ -> i }) { i, uri ->
                var ratio by remember { mutableStateOf(illust.width.toFloat() / illust.height) }
                var loaded by remember { mutableStateOf(false) }
                var shownSize by remember { mutableStateOf(IntSize.Zero) }
                // Tap Select text, then drag a box around text: it's read and translated.
                val selection = remember { AreaSelection() }
                val haptic = LocalHapticFeedback.current
                val pictureKey = uri.toString()
                val pictureScope = rememberCoroutineScope()
                val pictureSnack = LocalSnackBarHost.current
                val pictureCtx = LocalPlatformContext.current
                Box(
                    Modifier.fillMaxWidth().onSizeChanged { shownSize = it }.selectArea(
                        selection,
                        onStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                        onDone = { area ->
                            pictureScope.launch {
                                val bounds = Rect(0f, 0f, shownSize.width.toFloat(), shownSize.height.toFloat())
                                pictureSnack.showSnackbar(translateDrawnArea(pictureCtx, pictureKey, area, bounds))
                            }
                        },
                    ),
                ) {
                    SubcomposeAsyncImage(
                        model = uri,
                        modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
                        onState = { state: State ->
                            loaded = state is State.Success
                            if (state is State.Success) {
                                state.result.memoryCacheKey?.let { key -> shownPictures[i] = key }
                                val image = state.result.image
                                ratio = image.width.toFloat() / image.height.toFloat()
                            }
                        },
                        contentDescription = null,
                    ) {
                        var menuOffsetPx by remember {
                            mutableStateOf(DpOffset.Zero)
                        }
                        var menuExpanded by remember {
                            mutableStateOf(false)
                        }
                        val density = LocalDensity.current
                        val state by painter.state.collectAsState()
                        when (val s = state) {
                            is State.Success -> SubcomposeAsyncImageContent(
                                modifier = Modifier
                                    .runIf(currentPlatform is Platform.Desktop) {
                                        pointerInput(Unit) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    if (event.type == PointerEventType.Press) {
                                                        val change = event.changes.firstOrNull() ?: continue
                                                        if (event.buttons.isSecondaryPressed) {
                                                            change.consume()
                                                            // 保存鼠标位置（像素）
                                                            menuOffsetPx = with(density) {
                                                                DpOffset(
                                                                    change.position.x.toDp(),
                                                                    change.position.y.toDp(),
                                                                )
                                                            }
                                                            menuExpanded = true
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            startIndex = i
                                            preview = true
                                        },
                                        // Holding saves this page's original (GIF for ugoira) right away.
                                        onLongClick = { if (EnjoyerConfig.longPressSave) quickSave(illust, i) },
                                    ),
                            )

                            is State.Loading -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                // The preview you tapped is already on the phone: show it until the bigger one is in.
                                if (i == 0) {
                                    val previewContext = LocalPlatformContext.current
                                    val previewRequest = remember(illust.id) {
                                        ImageRequest.Builder(previewContext)
                                            .data(illust.imageUrls.content)
                                            .networkCachePolicy(CachePolicy.DISABLED)
                                            .crossfade(false)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = previewRequest,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                CircularProgressIndicator()
                            }

                            is State.Error -> ErrorPage(
                                modifier = Modifier.align(Alignment.Center),
                                text = s.result.throwable.message ?: "Unknown Error",
                                onClick = { model.load() },
                            )

                            else -> Unit
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            offset = menuOffsetPx,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            val scope = rememberCoroutineScope()
                            val snack = LocalSnackBarHost.current
                            val ctx = LocalPlatformContext.current
                            if (currentPlatform is Platform.Desktop) {
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(Res.string.copy_to_clipboard))
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Copy,
                                            null,
                                        )
                                    },
                                    onClick = {
                                        scope.launch {
                                            val bytes = ctx.readBytes(uri.toString())
                                            if (bytes == null) {
                                                snack.showSnackbar(getString(Res.string.file_was_downloading))
                                            } else {
                                                runCatching {
                                                    copyImageToClipboard(bytes)
                                                }.onSuccess {
                                                    snack.showSnackbar(getString(Res.string.copy_to_clipboard_success))
                                                }.onFailure {
                                                    logger.w("copy image to clipboard failed", it)
                                                    snack.showSnackbar(getString(Res.string.copy_to_clipboard_failed))
                                                }
                                            }
                                            menuExpanded = false
                                        }
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(Res.string.save))
                                },
                                leadingIcon = {
                                    Icon(Save, null)
                                },
                                onClick = {
                                    scope.launch {
                                        val key = uri.toString()
                                        val isGif = key.startsWith(UGOIRA_SCHEME)
                                        val bytes = ctx.readBytes(key)
                                        if (bytes == null) {
                                            snack.showSnackbar(getString(Res.string.file_was_downloading))
                                        } else {
                                            val platformFile = FilePicker.openFileSaver(
                                                suggestedName = Uuid.random().toHexString(),
                                                extension = if (isGif) "gif" else "png",
                                            )
                                            platformFile?.buffer()?.use { buf -> buf.write(bytes) }
                                        }
                                        menuExpanded = false
                                    }
                                },
                            )
                            if (currentPlatform is Platform.Android) {
                                SettingsMenuLink(
                                    title = {
                                        Text(stringResource(Res.string.share))
                                    },
                                    icon = {
                                        Icon(Icons.Default.Share, null)
                                    },
                                    onClick = {
                                        scope.launch {
                                            val key = uri.toString()
                                            val isGif = key.startsWith(UGOIRA_SCHEME)
                                            val bytes = ctx.readBytes(key)
                                            if (bytes == null) {
                                                getString(Res.string.file_was_downloading)
                                            } else {
                                                val source = Buffer().write(bytes)
                                                useTempFile { tmp ->
                                                    tmp.sink().buffer().use { source.transfer(it) }
                                                    if (isGif) {
                                                        shareFile(
                                                            tmp,
                                                            name = "${Uuid.random().toHexString()}.gif",
                                                            mime = "image/gif",
                                                        )
                                                    } else {
                                                        shareFile(tmp, mime = "image/*")
                                                    }
                                                }
                                            }
                                        }
                                        menuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    // Text in the picture (manga bubbles and the like), read and translated by itself.
                    AutoPictureText(pictureKey, loaded, shownSize)
                    AreaSelectionFrame(selection)
                    // Select text: tap it, then drag a box around text to read and translate it.
                    // Its corner is set in Settings > Translation.
                    if (loaded) {
                        SelectTextButton(
                            selection,
                            Modifier.align(cornerAlignment(EnjoyerConfig.postSaveButtonCorner)).padding(6.dp),
                        )
                    }
                }
            }
            if (illust.contentImages.size > 3 && !expand) {
                item(key = "expand") {
                    TextButton(
                        onClick = { expand = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(Res.string.expand_more),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (EnjoyerConfig.similarAboveAuthor) similarItem(illust, stack)

            item(key = "author") {
                AuthorCard(
                    modifier = Modifier.fillMaxWidth(),
                    user = illust.user,
                    onFavoritePrivateClick = { model.followUser(true).join() },
                ) {
                    if (it) {
                        model.followUser().join()
                    } else {
                        model.unFollowUser().join()
                    }
                }
            }
            item(key = "info") {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    val clipboard = LocalClipboard.current
                    val theme = MaterialTheme.colorScheme
                    val line = MaterialTheme.colorScheme.outlineVariant
                    val statsWidth = EnjoyerConfig.statsBoxWidth.dp
                    val iconSize = EnjoyerConfig.statsIconSize.dp
                    val leftHanded = EnjoyerConfig.leftHanded
                    // Translate swaps the title and description for English in place; Show original swaps back.
                    val captionText = remember(illust.caption) { htmlToPlainText(illust.caption) }
                    val translation = rememberTranslation(
                        if (captionText.isBlank()) illust.title else "${illust.title}\n\n$captionText",
                    )
                    val translatedTitle = translation.text.substringBefore("\n\n").trim()
                    val translatedCaption = translation.text.substringAfter("\n\n", "").trim()
                    val info: @Composable RowScope.() -> Unit = {
                        SupportListItem(
                            modifier = Modifier.weight(1f),
                            overlineContent = {
                                Text(
                                    text = buildAnnotatedString {
                                        withClickable(theme, illust.id.toString()) {
                                            model.intent {
                                                clipboard.setText(
                                                    illust.id.toString(),
                                                )
                                                postSideEffect(
                                                    IllustDetailSideEffect.Toast(
                                                        getString(Res.string.copy_pid),
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            headlineContent = {
                                Text(
                                    text = if (translation.isTranslated) {
                                        AnnotatedString(translatedTitle)
                                    } else {
                                        buildAnnotatedString {
                                            withClickable(theme, illust.title) {
                                                model.intent {
                                                    clipboard.setText(illust.title)
                                                    postSideEffect(
                                                        IllustDetailSideEffect.Toast(
                                                            getString(Res.string.copy_title_success),
                                                        ),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                )
                            },
                            supportingContent = {
                                Column {
                                    // Views right under the title, then the description.
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(View, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(illust.totalView.toString(), style = MaterialTheme.typography.labelMedium)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    SelectionContainer {
                                        if (translation.isTranslated && translatedCaption.isNotEmpty()) {
                                            Text(
                                                translatedCaption,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ListItemDefaults.colors().supportingTextColor,
                                            )
                                        } else {
                                            HTMLRichText(
                                                html = illust.caption.ifEmpty { stringResource(Res.string.no_description) },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ListItemDefaults.colors().supportingTextColor,
                                            )
                                        }
                                    }
                                    // Translates the title and description together into English.
                                    TranslateToggle(translation, Modifier.padding(top = 8.dp))
                                }
                            },
                        )
                    }
                    // Share, like and download stacked in a box of their own, with a line between each.
                    // Tapping anywhere in a cell triggers it.
                    val stats: @Composable () -> Unit = {
                        Column(modifier = Modifier.width(statsWidth)) {
                            StatCell(color = Color(EnjoyerConfig.shareColor.toInt()), onClick = {
                                shareText("${illust.title} / ${illust.user.name}\n${AppConfig.customShareDomain}/artworks/${illust.id}")
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(iconSize),
                                )
                                Text(stringResource(Res.string.share), style = MaterialTheme.typography.labelMedium)
                            }
                            HorizontalDivider(color = line)

                            var betterFavoriteDialog by remember {
                                mutableStateOf(false)
                            }
                            if (betterFavoriteDialog) {
                                TagFavoriteDialog(
                                    tags = illust.tags,
                                    title = { Text(stringResource(Res.string.bookmark_extra_options)) },
                                    confirm = { tags, publicity ->
                                        model.likeIllust(publicity, tags).join()
                                        betterFavoriteDialog = false
                                    },
                                    cancel = {
                                        betterFavoriteDialog = false
                                    },
                                )
                            }
                            val liveIllust by illustRouter.collectLatest(illust)
                            StatCell(
                                color = Color(EnjoyerConfig.likeColor.toInt()),
                                onClick = { if (liveIllust.isBookMarked) model.disLikeIllust() else model.likeIllust() },
                                onDoubleClick = { betterFavoriteDialog = true },
                            ) {
                                FavoriteButton(
                                    isFavorite = liveIllust.isBookMarked,
                                    modifier = Modifier.size(iconSize),
                                    onDoubleClick = { betterFavoriteDialog = true },
                                ) {
                                    if (it == FavoriteState.Favorite) {
                                        model.likeIllust().join()
                                        return@FavoriteButton
                                    }
                                    if (it == FavoriteState.NotFavorite) {
                                        model.disLikeIllust().join()
                                        return@FavoriteButton
                                    }
                                }
                                RollingNumber(liveIllust.totalBookmarks)
                            }
                            HorizontalDivider(color = line)

                            val quickSave = rememberQuickSave()
                            StatCell(color = Color(EnjoyerConfig.downloadColor.toInt()), onClick = { quickSave(illust, null) }) {
                                // Saves the whole post: galleries ask ZIP or folder; single pictures and ugoira (GIF) save at once.
                                IconButton(
                                    onClick = { quickSave(illust, null) },
                                    modifier = Modifier.size(iconSize),
                                ) {
                                    Icon(Download, null)
                                }
                                Text(stringResource(Res.string.download), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().drawBehind {
                            // Standing line between the title/description and the stats box.
                            val x = if (leftHanded) statsWidth.toPx() else size.width - statsWidth.toPx()
                            drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                        },
                    ) {
                        // Left-handed layout puts the buttons on the left, within reach of the left thumb.
                        if (leftHanded) {
                            stats()
                            info()
                        } else {
                            info()
                            stats()
                        }
                    }
                }
            }
            // Appears once you like the work: other works that people who liked this one also liked.
            item(key = "also_liked") {
                val liked by illustRouter.collectLatest(illust)
                if (liked.isBookMarked) {
                    PeopleAlsoLiked(illust)
                }
            }
            item(key = "tags") {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    TagTable(illust, onBlock = { model.blackTag(it) })
                }
            }
            item(key = "publish_date") {
                OutlinedCard {
                    ListItem(
                        overlineContent = {
                            Text(stringResource(Res.string.publish_date))
                        },
                        headlineContent = {
                            Text(
                                illust.createTime.toReadableString(),
                            )
                        },
                    )
                }
            }

            if (!EnjoyerConfig.similarAboveAuthor) similarItem(illust, stack)
        }

        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scroll),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).fillMaxHeight(),
        )
    }
}

@Composable
private fun IllustComment(illust: Illust) {
    val model = koinViewModel<IllustCommentViewModel>(key = "illust_comment_${illust.id}") {
        parametersOf(illust.id.toLong())
    }

    CommentPanel(
        model = model,
        modifier = Modifier.fillMaxSize(),
    )
}

private fun LazyListScope.similarItem(illust: Illust, stack: MutableList<NavKey>) = item(key = "similar") {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = {
                Text(
                    stringResource(Res.string.find_similar_illust),
                )
            },
            modifier = Modifier.clickable {
                stack += IllustSimilarRoute(illust.id.toLong())
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatCell(
    color: Color,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Fixed traffic-light colors in light and dark mode: red share, yellow like, green download (Settings > EnjoyerPXV).
    val onColor = if (color.luminance() > 0.5f) Color.Black else Color.White
    CompositionLocalProvider(LocalContentColor provides onColor) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(color)
                .combinedClickable(onClick = onClick, onDoubleClick = onDoubleClick)
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/**
 * Tags in a table with visible lines. Tap a tag to select it (it turns light blue); the round button below then
 * searches for all of the selected tags together, or for any of them. Hold a tag to favorite it: it gets a star on every post that has it, and
 * it is always in Space. Hold it again to unfavorite it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TagTable(illust: Illust, onBlock: (Tag) -> Unit) {
    val stack = LocalNavBackStack.current
    val selected = remember(illust.id) { mutableStateListOf<String>() }
    var showBlockDialog by remember { mutableStateOf(false) }
    val columns = EnjoyerConfig.tagColumns.coerceIn(1, 5)
    val line = MaterialTheme.colorScheme.outline
    val selectedColor = Color(EnjoyerConfig.tagSelectedColor.toInt())
    val searchColor = Color(EnjoyerConfig.tagSearchButtonColor.toInt())

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text(stringResource(Res.string.filter_add, stringResource(Res.string.tags))) },
            text = { Text(stringResource(Res.string.filter_add_tags_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    showBlockDialog = false
                    illust.tags.filter { it.name in selected }.forEach(onBlock)
                    selected.clear()
                }) {
                    Text(stringResource(Res.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    Column(Modifier.padding(12.dp)) {
        Text(stringResource(Res.string.tags), style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().border(1.dp, line)) {
            illust.tags.chunked(columns).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) HorizontalDivider(color = line)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    for (c in 0 until columns) {
                        if (c > 0) VerticalDivider(color = line)
                        val tag = row.getOrNull(c)
                        val isSelected = tag != null && tag.name in selected
                        val toggle = {
                            if (tag != null) {
                                if (isSelected) selected.remove(tag.name) else selected.add(tag.name)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(if (isSelected) selectedColor else Color.Transparent)
                                .combinedClickable(
                                    enabled = tag != null,
                                    onClick = toggle,
                                    onLongClick = { if (tag != null) SpaceInterests.toggleStar(tag.name) },
                                )
                                .padding(6.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (tag != null) {
                                val textColor = if (isSelected) Color.Black else Color.Unspecified
                                Column {
                                    val favorite = SpaceInterests.isStarred(tag.name)
                                    Text(
                                        if (favorite) "★ ${tag.name}" else tag.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (favorite && !isSelected) Color(0xFFFFC107) else textColor,
                                    )
                                    tag.translatedName?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall, color = textColor)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        TagMatchChoice(selected)
        Spacer(Modifier.height(12.dp))
        val any = selected.isNotEmpty()
        Button(
            onClick = {
                stack += SearchResultRoute(
                    keyword = searchFor(selected),
                    sort = SearchSort.DATE_DESC,
                    target = SearchTarget.PARTIAL_MATCH_FOR_TAGS,
                )
            },
            enabled = any,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = searchColor, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(EnjoyerConfig.tagSearchButtonHeight.dp),
        ) {
            Text(if (any) "Search by tag(s) (${selected.size})" else "Search by tag(s)")
        }
        if (any) {
            TextButton(onClick = { showBlockDialog = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(Res.string.filter_add, stringResource(Res.string.tags)))
            }
        }
    }
}

/** A tap-to-expand / tap-to-hide box with up to 50 random works that people who liked [illust] also liked. */
@Composable
private fun PeopleAlsoLiked(illust: Illust) {
    val stack = LocalNavBackStack.current
    // Open/closed state and the list are kept for the whole session, so opening a post from here and coming back
    // finds the box still open with the same pictures. Only closing it by hand clears the list for a fresh one.
    val saved = AlsoLikedMemory.of(illust.id)
    var expanded by remember(illust.id) { mutableStateOf(saved.expanded) }
    var works by remember(illust.id) { mutableStateOf(saved.works) }
    var failed by remember(illust.id) { mutableStateOf(false) }
    LaunchedEffect(expanded, works) {
        AlsoLikedMemory.save(illust.id, expanded, works)
    }

    var reloads by remember(illust.id) { mutableStateOf(0) }
    LaunchedEffect(illust.id, expanded, reloads) {
        if (!expanded || works != null) return@LaunchedEffect
        failed = false
        runCatching {
            val client = PixivConfig.newAccountFromConfig()
            val all = mutableListOf<Illust>()
            var page: IllustResult? = client.getRelatedIllust(illust.id.toLong())
            var pages = 0
            while (page != null && pages < 6) {
                all += page.illusts
                pages++
                page = if (all.size >= 120) null else client.getRelatedIllustNext(page)
            }
            // Works you already liked are left out; they live in the Liked tab.
            all.distinctBy { it.id }.filter { it.id != illust.id && !it.isBookMarked }.withoutBlocked().shuffled().take(50)
        }.onSuccess { works = it }.onFailure { failed = true }
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text("People also liked") },
            trailingContent = {
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Hide" else "Show",
                )
            },
            modifier = Modifier.clickable {
                if (expanded) {
                    // Closed by hand: forget this list, so the next opening loads a fresh one.
                    works = null
                }
                expanded = !expanded
            },
        )
        if (!expanded) return@OutlinedCard
        RatingFilterBar()
        // Blocked tags are dropped even from a list loaded before you blocked them.
        val blockedTags = BlockList.tags
        val list = works?.filterNot { w ->
            BlockList.hides(w) || !RatingFilter.shows(w) || w.tags.any { it.name in blockedTags }
        }
        when {
            failed -> TextButton(
                onClick = {
                    failed = false
                    works = null
                    expanded = false
                },
                modifier = Modifier.padding(horizontal = 8.dp),
            ) { Text("Couldn't load. Tap to close and try again") }

            list == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            list.isEmpty() -> Text("Nothing found", modifier = Modifier.padding(16.dp))

            else -> Column(
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val ids = list.map { it.id }
                var actionsFor by remember { mutableStateOf<Illust?>(null) }
                actionsFor?.let { PostActionsDialog(it) { actionsFor = null } }
                // A Refresh tile sits in the first free spot after the last picture (on a new row if the last is full).
                val rows = list.chunked(3).let { if (it.last().size == 3) it + listOf(emptyList()) else it }
                rows.forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEachIndexed { col, work ->
                            AsyncImage(
                                model = work.thumbnail(),
                                contentDescription = work.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .ratingMarks(work, RoundedCornerShape(6.dp))
                                    .combinedClickable(
                                        onClick = { stack += IllustDetailRoute(rowIndex * 3 + col, ids) },
                                        onLongClick = { actionsFor = work },
                                        onClickLabel = "Open post",
                                        onLongClickLabel = "More options",
                                    ),
                            )
                        }
                        if (rowIndex == rows.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .clickable {
                                        // Throw away this list and load a new random one.
                                        works = null
                                        reloads++
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Text("Refresh", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        // Keep the last row's pictures the same size as the others.
                        repeat(3 - row.size - (if (rowIndex == rows.lastIndex) 1 else 0)) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** Remembers each post's "People also liked" box (open or closed, and its pictures) while the app is running. */
private object AlsoLikedMemory {
    class Entry(val expanded: Boolean, val works: List<Illust>?)

    private val entries = LinkedHashMap<Int, Entry>()

    fun of(id: Int): Entry = entries[id] ?: Entry(expanded = false, works = null)

    fun save(id: Int, expanded: Boolean, works: List<Illust>?) {
        entries.remove(id)
        entries[id] = Entry(expanded, works)
        // Keep memory small: only the 30 most recently used posts.
        while (entries.size > 30) entries.remove(entries.keys.first())
    }
}

/** Where a corner setting puts a button. */
fun cornerAlignment(corner: Int): Alignment = when (corner) {
    EnjoyerConfig.CORNER_BOTTOM_START -> Alignment.BottomStart
    EnjoyerConfig.CORNER_TOP_START -> Alignment.TopStart
    EnjoyerConfig.CORNER_TOP_END -> Alignment.TopEnd
    else -> Alignment.BottomEnd
}
