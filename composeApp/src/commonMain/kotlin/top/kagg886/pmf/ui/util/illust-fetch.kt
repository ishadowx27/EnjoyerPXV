package top.kagg886.pmf.ui.util

import androidx.collection.MutableIntSet
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import kotlin.getValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.annotation.OrbitExperimental
import top.kagg886.pixko.Tag
import top.kagg886.pixko.module.illust.BookmarkVisibility
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.bookmarkIllust
import top.kagg886.pixko.module.illust.deleteBookmarkIllust
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.backend.database.AppDatabase
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.route.main.detail.illust.IllustDetailRoute
import top.kagg886.pmf.util.BlockList

abstract class IllustFetchViewModel :
    ContainerHost<IllustFetchViewState, IllustFetchSideEffect>,
    ViewModel(),
    KoinComponent {
    protected val client = PixivConfig.newAccountFromConfig()
    private val signal = MutableSharedFlow<Unit>()
    override val container: Container<IllustFetchViewState, IllustFetchSideEffect> = container(IllustFetchViewState())
    abstract fun source(): Flow<PagingData<Illust>>

    // 为true则不显示
    fun Illust.block() = hiddenByFilters()

    private val database by inject<AppDatabase>()
    val data = merge(flowOf(Unit), signal).flatMapLatestScoped { scope, _ ->
        illustRouter.intercept(
            // The block list is kept in memory, so checking a page of posts takes no database work.
            source().cachedIn(scope).map { data ->
                BlockList.awaitReady()
                data.filterNot { i -> BlockList.hides(i) }
            },
        ).map { data -> data.filterNot { i -> i.block() } }
    }.map { data -> MutableIntSet().let { s -> data.filter { s.add(it.id) } } }.cachedIn(viewModelScope)

    fun refresh() = intent { signal.emit(Unit) }

    fun performClick(illust: Illust) = performClick(illust, 0, listOf(illust))

    fun performClick(illust: Illust, index: Int, todos: List<Illust>) = intent {
        val ids = todos.map { it.id }
        // The tapped post opens as soon as it's saved; its neighbors (for swiping) are saved behind it.
        database.illustGalleryDAO().insert(illust)
        postSideEffect(IllustFetchSideEffect.NavigateIllustDetail(IllustDetailRoute(index, ids)))
        viewModelScope.launch(Dispatchers.Default) {
            database.illustGalleryDAO().insertAll(todos.distinctBy { it.id }.filter { it.id != illust.id })
        }
    }

    @OptIn(OrbitExperimental::class)
    fun likeIllust(
        illust: Illust,
        visibility: BookmarkVisibility = BookmarkVisibility.PUBLIC,
        tags: List<Tag>? = null,
    ) = intent {
        runOn<IllustFetchViewState> {
            val result = runCatching {
                client.bookmarkIllust(illust.id.toLong()) {
                    this.visibility = visibility
                    this.tags = tags
                }
            }

            if (result.isFailure || result.getOrNull() == false) {
                postSideEffect(IllustFetchSideEffect.Toast(getString(Res.string.bookmark_failed)))
                return@runOn
            }
            postSideEffect(IllustFetchSideEffect.Toast(getString(Res.string.bookmark_success)))
            illust.notifyLike()
        }
    }

    @OptIn(OrbitExperimental::class)
    fun disLikeIllust(illust: Illust) = intent {
        runOn<IllustFetchViewState> {
            val result = runCatching { client.deleteBookmarkIllust(illust.id.toLong()) }

            if (result.isFailure || result.getOrNull() == false) {
                postSideEffect(IllustFetchSideEffect.Toast(getString(Res.string.un_bookmark_failed)))
                return@runOn
            }
            postSideEffect(IllustFetchSideEffect.Toast(getString(Res.string.un_bookmark_success)))
            illust.notifyDislike()
        }
    }
}

/** True when the filters in Settings hide this post. */
fun Illust.hiddenByFilters(): Boolean = with(AppConfig) {
    val base = isLimited || (filterAi && isAI) || (filterR18G && isR18G) || (filterR18 && isR18)

    val aspectRatio = when (filterAspectRatioType) {
        AppConfig.AspectRatioFilterType.NONE -> false
        AppConfig.AspectRatioFilterType.PHONE -> width >= height
        AppConfig.AspectRatioFilterType.PC -> width <= height
    }

    base || aspectRatio
}

data class IllustFetchViewState(val scrollerState: LazyStaggeredGridState = LazyStaggeredGridState())

interface IllustFetchSideEffect {
    data class Toast(val msg: String) : IllustFetchSideEffect
    data class NavigateIllustDetail(val route: IllustDetailRoute) : IllustFetchSideEffect
}

inline fun <T : Any> PagingData<T>.filterNot(crossinline f: suspend (T) -> Boolean) = filter { v -> !f(v) }
