package top.kagg886.pmf.ui.route.main.detail.illust

import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.getIllustDetail
import top.kagg886.pixko.module.illust.getRelatedIllust
import top.kagg886.pixko.module.illust.getRelatedIllustNext
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pixko.module.search.searchIllust
import top.kagg886.pmf.ui.util.IllustFetchViewModel
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.ui.util.next
import top.kagg886.pmf.ui.util.page

/**
 * Similar Posts.
 * - Similar/Recent ([timeless] = false): Pixiv's own related works, which lean towards recent uploads.
 * - Timeless ([timeless] = true): works sharing this post's main tags from any year: the all-time most popular
 *   first, then the rest from the oldest upload onwards.
 * Works you already liked are left out; they live in the Liked tab.
 */
class IllustSimilarViewModel(private val illust: Long, private val timeless: Boolean) : IllustFetchViewModel() {
    private var keyword: String? = null

    override fun source() = if (!timeless) {
        flowOf(30) { params ->
            params.next(
                { client.getRelatedIllust(illust) },
                { ctx -> client.getRelatedIllustNext(ctx) },
                { ctx -> ctx.illusts.filterNot { it.isBookMarked } },
            )
        }
    } else {
        flowOf(30) { params ->
            params.page { i -> timelessPage(i) }
        }
    }

    private suspend fun timelessPage(page: Int): List<Illust> {
        if (page == 1) keyword = null
        val word = keyword ?: chooseKeyword() ?: return emptyList()
        val result = if (page == 1) {
            search(word, SearchSort.POPULAR_DESC, 1)
        } else {
            search(word, SearchSort.DATE_ASC, page - 1)
        }
        return result.filterNot { it.isBookMarked || it.id.toLong() == illust }
    }

    // The post's two main tags together; if nothing matches both, its first tag alone.
    private suspend fun chooseKeyword(): String? {
        val tags = client.getIllustDetail(illust).tags.map { it.name }.filterNot { it in RATING_TAGS }
        if (tags.isEmpty()) return null
        val candidates = listOfNotNull(tags.take(2).joinToString(" ").takeIf { tags.size >= 2 }, tags.first())
        for (word in candidates) {
            if (search(word, SearchSort.DATE_ASC, 1).isNotEmpty()) {
                keyword = word
                return word
            }
        }
        return null
    }

    private suspend fun search(word: String, sort: SearchSort, page: Int) = client.searchIllust(word) {
        this.searchTarget = SearchTarget.EXACT_MATCH_FOR_TAGS
        this.sort = sort
        this.page = page
    }

    private companion object {
        val RATING_TAGS = setOf("R-18", "R-18G", "R18", "R18G")
    }
}
