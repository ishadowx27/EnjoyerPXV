package top.kagg886.pmf.ui.route.main.recommend

import kotlin.math.ceil
import kotlin.random.Random
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustResult
import top.kagg886.pixko.module.illust.getRecommendIllust
import top.kagg886.pixko.module.illust.getRecommendIllustNext
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.ui.util.IllustFetchViewModel
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.ui.util.hiddenByFilters
import top.kagg886.pmf.ui.util.page
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.Taste
import top.kagg886.pmf.util.TasteIdea
import top.kagg886.pmf.util.logger
import top.kagg886.pmf.util.mixHome
import top.kagg886.pmf.util.toTaste

/**
 * Home: finds made for your taste ([Taste]), mixed with pixiv's own recommendations. The slider on Home decides how
 * much of each. Pixiv fills its list after what you looked at last; here its picks have to suit your taste in the long
 * run to get through, and about one post in ten is a surprise.
 */
class RecommendIllustViewModel : IllustFetchViewModel() {
    private var recommendCursor: IllustResult? = null
    private var recommendDone = false

    /** Good finds that didn't fit on a page yet. */
    private var leftOver: List<Illust> = emptyList()

    /** How often each idea was searched for; the next time goes further back. */
    private val searched = HashMap<TasteIdea, Int>()

    /** What's on each page, to learn from what was opened once it has gone by. */
    private val pages = HashMap<Int, List<Illust>>()

    override fun source() = flowOf(30) { params ->
        params.page { i -> homePage(i) }
    }

    private suspend fun homePage(page: Int): List<Illust> = coroutineScope {
        if (page == 1) {
            recommendCursor = null
            recommendDone = false
            leftOver = emptyList()
            searched.clear()
            pages.clear()
        }
        // A page is loaded while the one before it is on the screen, so the one before that has gone by.
        pages.remove(page - 2)?.let { Taste.passed(it) }

        val share = EnjoyerConfig.homeTasteShare.coerceIn(0, 100) / 100.0
        val wanted = (COUNT * share).toInt()
        // Each search brings up to 30 posts, but only a few of each are used, so a page isn't all about one thing.
        val searches = if (wanted == 0) 0 else ceil((wanted * 2 - leftOver.size).coerceAtLeast(10) / 15.0).toInt().coerceIn(1, 4)
        val finds = Taste.ideas(searches).map { idea ->
            val depth = searched[idea] ?: 0
            searched[idea] = depth + 1
            async { Taste.find(client, idea, depth).posts }
        }
        var theirs = nextRecommended()
        val mine = leftOver + finds.awaitAll().flatten()

        // Works you already liked are left out (they live in the Liked tab), and so is what has gone by before.
        val before = if (EnjoyerConfig.homeSkipSeen) Taste.model.value.data.seen.toHashSet() else emptySet()
        val here = pages.values.flatten().map { it.id }.toSet()
        fun List<Illust>.fresh() = distinctBy { it.id }
            .filterNot { it.isBookMarked || it.id in here || BlockList.hides(it) || it.hiddenByFilters() }

        fun List<Illust>.unseen() = filterNot { it.id in before }
        var mixed = mix(mine.fresh().unseen(), theirs.fresh().unseen(), share)
        // An empty page would end the feed, so more is asked for, and in the end seen posts are better than none.
        var tries = 0
        while (mixed.size < 6 && !recommendDone && tries++ < 3) {
            theirs = theirs + nextRecommended()
            mixed = mix(mine.fresh().unseen(), theirs.fresh().unseen(), share)
        }
        if (mixed.isEmpty()) mixed = mix(mine.fresh(), theirs.fresh(), share)
        val used = mixed.map { it.id }.toSet()
        leftOver = mine.fresh().unseen().filterNot { it.id in used }.shuffled().take(60)
        pages[page] = mixed
        mixed
    }

    private fun mix(mine: List<Illust>, theirs: List<Illust>, share: Double) = Taste.model.value.mixHome(mine, theirs, share, COUNT, Random) { it.toTaste() }

    private suspend fun nextRecommended(): List<Illust> {
        if (recommendDone) return emptyList()
        return runCatching {
            val result = recommendCursor?.let { client.getRecommendIllustNext(it) ?: return@runCatching null } ?: client.getRecommendIllust()
            recommendCursor = result
            result.illusts
        }.getOrElse {
            logger.w("recommended works failed to load", it)
            emptyList()
        } ?: emptyList<Illust>().also { recommendDone = true }
    }

    private companion object {
        /** Posts on a page. */
        const val COUNT = 30
    }
}
