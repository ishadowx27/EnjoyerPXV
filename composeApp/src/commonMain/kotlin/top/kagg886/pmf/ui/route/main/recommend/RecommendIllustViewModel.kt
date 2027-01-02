package top.kagg886.pmf.ui.route.main.recommend

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import org.koin.core.component.inject
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustResult
import top.kagg886.pixko.module.illust.getRecommendIllust
import top.kagg886.pixko.module.illust.getRecommendIllustNext
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pixko.module.search.searchIllust
import top.kagg886.pixko.module.user.getAllFavoriteTags
import top.kagg886.pixko.module.user.getUserLikeIllust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.database.AppDatabase
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.ui.util.IllustFetchViewModel
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.ui.util.page
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.LikedTags
import top.kagg886.pmf.util.SearchWords
import top.kagg886.pmf.util.logger

/**
 * Home feed: Pixiv's own personal recommendations (the same engine as pixiv.net/illustrations, built from your
 * bookmarks, likes, views and follows) mixed with works for the tags you've liked most over time, the tags you
 * search most, the tags of pictures you liked recently and your own bookmark tags. Safe and R-18 works are mixed alike, as far as your Pixiv account's
 * viewing settings and the app's filters allow.
 */
class RecommendIllustViewModel : IllustFetchViewModel() {
    private val database by inject<AppDatabase>()

    private var recommendCursor: IllustResult? = null
    private var recommendDone = false
    private var seeds: List<String> = emptyList()

    override fun source() = flowOf(30) { params ->
        params.page { i -> mixPage(i) }
    }

    private suspend fun mixPage(page: Int): List<Illust> = coroutineScope {
        if (page == 1) {
            recommendCursor = null
            recommendDone = false
            seeds = runCatching { buildSeeds() }.getOrElse {
                logger.w("could not collect home feed tags", it)
                emptyList()
            }
            logger.i("home feed tags: $seeds")
        }

        val recommended = async { nextRecommended(page) }

        // A few of your tags per page (Settings > EnjoyerPXV), taking turns through the list; each pass goes one page deeper.
        val perPage = EnjoyerConfig.homeTagsPerPage.coerceIn(0, 6)
        val searched = if (seeds.isEmpty() || !EnjoyerConfig.homeMixTags || perPage == 0) {
            emptyList()
        } else {
            val first = (page - 1) * perPage
            (first until first + perPage).map { n ->
                val word = seeds[n % seeds.size]
                val depth = n / seeds.size
                async { searchSeed(word, depth) }
            }
        }

        // Works you already liked are left out; they live in the Liked tab.
        val mixed = recommended.await() + searched.awaitAll().flatten()
        var fresh = mixed.filterNot { it.isBookMarked }
        // An empty page would end the feed, so if everything here was already liked, pull more recommendations.
        var extra = 0
        while (fresh.isEmpty() && !recommendDone && extra < 3) {
            fresh = nextRecommended(page + 1).filterNot { it.isBookMarked }
            extra++
        }
        fresh.shuffled()
    }

    private suspend fun nextRecommended(page: Int): List<Illust> {
        if (recommendDone) return emptyList()
        return runCatching {
            val result = if (page == 1) client.getRecommendIllust() else recommendCursor?.let { client.getRecommendIllustNext(it) }
            if (result == null) recommendDone = true
            recommendCursor = result
            result?.illusts.orEmpty()
        }.getOrElse {
            logger.w("recommended works failed to load", it)
            emptyList()
        }
    }

    // Depth 0: the tag's popular works; deeper: its newest works, page by page.
    private suspend fun searchSeed(word: String, depth: Int): List<Illust> = runCatching {
        client.searchIllust(word) {
            searchTarget = SearchTarget.PARTIAL_MATCH_FOR_TAGS
            sort = if (depth == 0) SearchSort.POPULAR_DESC else SearchSort.DATE_DESC
            page = if (depth == 0) 1 else depth
        }.take(EnjoyerConfig.homeWorksPerTag.coerceIn(1, 30))
    }.getOrElse {
        logger.w("home feed search for '$word' failed", it)
        emptyList()
    }

    /** Your tags, most important first: searched most, tags of recent bookmarks, then your own bookmark tags. */
    private suspend fun buildSeeds(): List<String> = coroutineScope {
        val searchedTerms = async {
            runCatching {
                database.searchHistoryDAO().allFlow().first()
                    .flatMap { SearchWords.options(it.keyword) }
                    .filter { it.isNotEmpty() }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key }
                    .take(6)
            }.getOrDefault(emptyList())
        }
        val userId = PixivConfig.pixiv_user?.userId
        val recentlyLikedTags = async {
            if (userId == null) return@async emptyList()
            runCatching {
                client.getUserLikeIllust(userId).illusts
                    .take(30)
                    .flatMap { illust -> illust.tags.map { it.name } }
                    .filterNot { it in IGNORED_TAGS }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .map { it.key }
                    .take(6)
            }.getOrDefault(emptyList())
        }
        val bookmarkTags = async {
            runCatching {
                client.getAllFavoriteTags()
                    .sortedByDescending { it.count }
                    .map { it.name }
                    .filterNot { it in IGNORED_TAGS }
                    .take(4)
            }.getOrDefault(emptyList())
        }
        val longTerm = async {
            runCatching { LikedTags.pickFavorites(12, LikedTags.counts()) }.getOrDefault(emptyList())
        }
        // Your long-run favorites (the tags you've liked most overall) get the biggest share, as set in
        // Settings > Home & Space; recent likes, searches and bookmark tags take turns with them.
        val favorites = longTerm.await()
        val others = listOf(searchedTerms.await(), recentlyLikedTags.await(), bookmarkTags.await())
        val othersFlat = (0 until others.maxOf { it.size }).flatMap { i -> others.mapNotNull { it.getOrNull(i) } }
        val favorShare = EnjoyerConfig.favorMostLiked.coerceIn(0, 100) / 100.0
        val result = mutableListOf<String>()
        var f = 0
        var o = 0
        while (f < favorites.size || o < othersFlat.size) {
            val wantFavorite = favorShare > 0 && result.count { it in favorites } < favorShare * (result.size + 1)
            if ((wantFavorite && f < favorites.size) || o >= othersFlat.size) {
                result += favorites[f++]
            } else {
                result += othersFlat[o++]
            }
        }
        result.distinct().filterNot { BlockList.isTagBlocked(it) }
    }

    private companion object {
        // Rating labels are not topics; searching them would just flood the feed.
        val IGNORED_TAGS = setOf("R-18", "R-18G", "R18", "R18G")
    }
}
