package top.kagg886.pmf.ui.route.main.rank

import androidx.paging.PagingSource.LoadResult
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.RankCategory
import top.kagg886.pixko.module.illust.getRankIllust
import top.kagg886.pmf.backend.pixiv.R18Ranking
import top.kagg886.pmf.ui.util.IllustFetchViewModel
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.util.withoutBlocked

/**
 * Ranking tabs. Most tabs blend Pixiv's all-ages ranking with its R-18 ranking of the same kind, rank by rank, so
 * you see everything that is ranking. The R-18 tabs show only the R-18 ranking. R-18G is never shown.
 */
enum class RankTab(val allAges: RankCategory?, val r18: String?) {
    DAY(RankCategory.DAY, "day_r18"),
    WEEK(RankCategory.WEEK, "week_r18"),
    MONTH(RankCategory.MONTH, null),
    MALE(RankCategory.MALE, "day_male_r18"),
    FEMALE(RankCategory.FEMALE, "day_female_r18"),
    ORIGINAL(RankCategory.ORIGINAL, null),
    ROOKIE(RankCategory.FRESHMAN, null),
    R18_DAY(null, "day_r18"),
    R18_WEEK(null, "week_r18"),
    R18_MALE(null, "day_male_r18"),
    R18_FEMALE(null, "day_female_r18"),
}

class IllustRankScreenModel(val type: RankTab) : IllustFetchViewModel() {
    override fun source() = flowOf<Int, Illust>(30) { params ->
        val page = params.key ?: 1
        val safe = type.allAges?.let { client.getRankIllust(mode = it, page = page) }.orEmpty()
        // R-18 lists need an account that allows R-18; if Pixiv refuses, the tab still shows the all-ages list.
        val adult = type.r18?.let { mode ->
            if (type.allAges == null) R18Ranking.page(mode, page) else runCatching { R18Ranking.page(mode, page) }.getOrDefault(emptyList())
        }.orEmpty()
        val merged = blend(safe, adult)
        if (merged.isEmpty()) return@flowOf LoadResult.Page(emptyList(), null, null)
        // Liked works are left out (they live in Liked), as are blocked ones.
        val shown = merged.filterNot { it.isBookMarked }.withoutBlocked().distinctBy { it.id }
        LoadResult.Page(shown, if (page > 1) page - 1 else null, page + 1)
    }

    /** #1 all-ages, #1 R-18, #2 all-ages, #2 R-18, … */
    private fun blend(a: List<Illust>, b: List<Illust>) = buildList {
        for (i in 0 until maxOf(a.size, b.size)) {
            a.getOrNull(i)?.let(::add)
            b.getOrNull(i)?.let(::add)
        }
    }
}
