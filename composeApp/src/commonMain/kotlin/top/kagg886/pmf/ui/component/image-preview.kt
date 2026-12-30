package top.kagg886.pmf.ui.component

import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Precision
import com.alorma.compose.settings.ui.SettingsMenuLink
import com.dokar.chiptextfield.util.runIf
import kotlin.math.max
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomLimit
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import okio.Buffer
import okio.buffer
import okio.use
import top.kagg886.filepicker.FilePicker
import top.kagg886.filepicker.openFileSaver
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.Platform
import top.kagg886.pmf.backend.currentPlatform
import top.kagg886.pmf.backend.useTempFile
import top.kagg886.pmf.copyImageToClipboard
import top.kagg886.pmf.res.*
import top.kagg886.pmf.shareFile
import top.kagg886.pmf.ui.component.icon.Copy
import top.kagg886.pmf.ui.component.icon.Download
import top.kagg886.pmf.ui.component.icon.Save
import top.kagg886.pmf.util.UGOIRA_SCHEME
import top.kagg886.pmf.util.getString
import top.kagg886.pmf.util.logger
import top.kagg886.pmf.util.sink
import top.kagg886.pmf.util.source
import top.kagg886.pmf.util.stringResource
import top.kagg886.pmf.util.transfer

@Composable
fun ImagePreviewer(
    onDismiss: () -> Unit,
    data: List<Uri>,
    startIndex: Int = 0,
    modifier: Modifier = Modifier,
    // When set, long-press and the download arrow save the page's original right away instead of asking where.
    onQuickSave: ((page: Int, snack: SnackbarHostState) -> Unit)? = null,
    // Pictures already on screen in the post, shown at once while the full-size ones load.
    previews: Map<Int, MemoryCache.Key> = emptyMap(),
    // Where each page's text boxes are kept, so text already read in the post isn't read again here.
    textKeys: List<String> = emptyList(),
) = Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
) {
    val pagerState = rememberPagerState(startIndex) { data.size }
    val ctx = LocalPlatformContext.current
    // The app's own snackbar sits behind this full-screen dialog, so the preview shows its own.
    val previewSnack = remember { SnackbarHostState() }
    // Each page's selection box, so the bottom bar's Select text button can start one on the current page.
    val selections = remember { mutableMapOf<Int, AreaSelection>() }
    Box {
        HorizontalPager(
            state = pagerState,
            modifier = modifier.fillMaxSize(),
        ) {
            var showBottomDialog by remember {
                mutableStateOf(false)
            }

            if (showBottomDialog) {
                ModalBottomSheet(
                    onDismissRequest = { showBottomDialog = false },
                ) {
                    val scope = rememberCoroutineScope()
                    val snack = LocalSnackBarHost.current
                    if (currentPlatform is Platform.Desktop || currentPlatform is Platform.Apple) {
                        SettingsMenuLink(
                            title = {
                                Text(stringResource(Res.string.copy_to_clipboard))
                            },
                            icon = {
                                Icon(
                                    imageVector = Copy,
                                    null,
                                )
                            },
                            onClick = {
                                scope.launch {
                                    val key = data[pagerState.currentPage].toString()
                                    val bytes = ctx.readBytes(key)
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
                                    showBottomDialog = false
                                }
                            },
                        )
                    }
                    SettingsMenuLink(
                        title = {
                            Text(stringResource(Res.string.save))
                        },
                        icon = {
                            Icon(Save, null)
                        },
                        onClick = {
                            if (onQuickSave != null) {
                                onQuickSave(pagerState.currentPage, previewSnack)
                                showBottomDialog = false
                                return@SettingsMenuLink
                            }
                            scope.launch {
                                val key = data[pagerState.currentPage].toString()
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
                                showBottomDialog = false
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
                                    val key = data[pagerState.currentPage].toString()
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
                                showBottomDialog = false
                            },
                        )
                    }
                    SettingsMenuLink(
                        title = {
                            Text(stringResource(Res.string.exit_preview))
                        },
                        icon = {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, null)
                        },
                        onClick = onDismiss,
                    )
                }
            }

            // Decode the picture at full size (up to 4096 px) instead of screen size, so it stays sharp when zoomed;
            // zoom limits are measured against the decoded size, so this also lifts the zoom cap.
            val state = rememberZoomableState(zoomSpec = ZoomSpec(maximum = ZoomLimit(factor = 4f)))
            val platformContext = LocalPlatformContext.current
            val request = remember(data[it]) {
                ImageRequest.Builder(platformContext)
                    .data(data[it])
                    .size(FULL_DECODE_PX)
                    .precision(Precision.INEXACT)
                    .placeholderMemoryCacheKey(previews[it])
                    .build()
            }
            // Open already zoomed to fill the screen (like a double tap), starting at the top, so you can drag around.
            var viewport by remember { mutableStateOf(IntSize.Zero) }
            var pictureSize by remember(data[it]) { mutableStateOf<Size?>(null) }
            LaunchedEffect(viewport, pictureSize) {
                val picture = pictureSize ?: return@LaunchedEffect
                if (!EnjoyerConfig.galleryOpenFilled || viewport == IntSize.Zero) return@LaunchedEffect
                val fill = max(viewport.width / picture.width, viewport.height / picture.height)
                val tall = picture.height / picture.width > viewport.height.toFloat() / viewport.width
                val focus = if (tall) Offset(viewport.width / 2f, 0f) else Offset(viewport.width / 2f, viewport.height / 2f)
                // Already zoomed in while the preview was showing: leave it where it is.
                if ((state.zoomFraction ?: 0f) > 0.01f) return@LaunchedEffect
                state.zoomTo(zoomFactor = fill, centroid = focus, animationSpec = snap())
            }
            // Once this page is up, fetch the next one's file, so swiping on doesn't wait for the download.
            LaunchedEffect(pictureSize != null) {
                val next = data.getOrNull(it + 1)
                if (pictureSize == null || next == null || EnjoyerConfig.dataSaver || next.toString().startsWith(UGOIRA_SCHEME)) {
                    return@LaunchedEffect
                }
                SingletonImageLoader.get(platformContext).enqueue(
                    ImageRequest.Builder(platformContext).data(next).size(16).memoryCachePolicy(CachePolicy.DISABLED).build(),
                )
            }
            // After the Select text button in the bottom bar, a drag draws a box around text to translate it.
            val selection = remember(it) { selections.getOrPut(it) { AreaSelection() } }
            val haptic = LocalHapticFeedback.current
            val pageScope = rememberCoroutineScope()
            Box(
                Modifier.fillMaxSize().selectArea(
                    selection,
                    onStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDone = { area ->
                        pageScope.launch {
                            val message = translateDrawnArea(
                                ctx,
                                data[it].toString(),
                                area,
                                state.transformedContentBounds,
                                textKeys.getOrElse(it) { _ -> data[it].toString() },
                            )
                            previewSnack.showSnackbar(message)
                        }
                    },
                ),
            ) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    onLoading = { s ->
                        // The preview has the same shape as the full picture, so it can be zoomed and tapped already.
                        s.painter?.intrinsicSize?.takeIf { size -> size.isSpecified && !size.isEmpty() }?.let { size ->
                            state.setContentLocation(ZoomableContentLocation.scaledToFitAndCenterAligned(size))
                        }
                    },
                    onSuccess = { s ->
                        val size = Size(s.result.image.width.toFloat(), s.result.image.height.toFloat())
                        val location = ZoomableContentLocation.scaledToFitAndCenterAligned(size)
                        state.setContentLocation(location)
                        pictureSize = size
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { size -> viewport = size }
                        .runIf(currentPlatform is Platform.Desktop) {
                            pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Press) {
                                            val change = event.changes.firstOrNull() ?: continue
                                            if (event.buttons.isSecondaryPressed) {
                                                change.consume()
                                                showBottomDialog = true
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .zoomable(
                            state = state,
                            onClick = { offset ->
                                // A tap anywhere closes the gallery, on the picture too (can be turned off in Settings).
                                if (EnjoyerConfig.galleryTapToClose || offset !in state.transformedContentBounds) onDismiss()
                            },
                            onLongClick = { offset ->
                                if (offset in state.transformedContentBounds) {
                                    if (onQuickSave != null && EnjoyerConfig.longPressSave) {
                                        onQuickSave(pagerState.currentPage, previewSnack)
                                    } else {
                                        showBottomDialog = true
                                    }
                                }
                            },
                        ),
                )
                // Boxes over text found by Translate; they follow zooming and panning.
                // With automatic translation on, each page reads its own text once its picture has loaded.
                val pageKey = data[it].toString()
                val textKey = textKeys.getOrElse(it) { _ -> pageKey }
                val auto = if (EnjoyerConfig.autoPictureText) {
                    remember(textKey) { PictureTextCache.getOrCreate(textKey) }
                } else {
                    null
                }
                if (auto != null) {
                    LaunchedEffect(pageKey) {
                        delay(READ_DELAY)
                        repeat(60) {
                            if (auto.boxes != null || auto.reading) return@LaunchedEffect
                            val bytes = withContext(Dispatchers.Default) { ctx.readBytes(pageKey) }
                            if (bytes != null) {
                                runCatching { auto.run(bytes) }.onFailure { PictureTextCache.forget(textKey) }
                                return@LaunchedEffect
                            }
                            delay(500)
                        }
                    }
                }
                PictureTextOverlay(auto, state.transformedContentBounds)
                AreaSelectionFrame(selection)
            }
        }

        Card(
            Modifier.align(Alignment.BottomCenter).graphicsLayer {
                this.alpha = 0.6f
            }.run {
                if (currentPlatform is Platform.Android) {
                    // can't execute smart cast
                    if ((currentPlatform as Platform.Android).version == 35) {
                        return@run this.padding(bottom = 90.dp)
                    }
                }
                this.padding(bottom = 10.dp)
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val scope = rememberCoroutineScope()
                IconButton(
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                }
                Spacer(Modifier.width(5.dp))
                TextButton(onClick = {}, enabled = false) {
                    Text("${pagerState.currentPage + 1}/${data.size}")
                }
                Spacer(Modifier.width(5.dp))
                IconButton(
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    },
                    enabled = pagerState.currentPage < data.size - 1,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                }
                Spacer(Modifier.width(5.dp))
                SelectTextButton(selections.getOrPut(pagerState.currentPage) { AreaSelection() })
                if (onQuickSave != null) {
                    Spacer(Modifier.width(5.dp))
                    IconButton(onClick = { onQuickSave(pagerState.currentPage, previewSnack) }) {
                        Icon(Download, contentDescription = "Save original")
                    }
                }
            }
        }

        ShortSnackbarHost(previewSnack, modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp))

        // The little house: closes the gallery and jumps straight back to Home.
        Box(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.45f), CircleShape),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                HomeButton(onBeforeGoingHome = onDismiss)
            }
        }
    }
}

fun PlatformContext.readBytes(key: String) = run {
    val coil = SingletonImageLoader.get(this).diskCache!!
    coil.openSnapshot(key)?.use { snapshot ->
        snapshot.data.source().buffer().use { src ->
            src.readByteArray()
        }
    }
}

private const val FULL_DECODE_PX = 4096
