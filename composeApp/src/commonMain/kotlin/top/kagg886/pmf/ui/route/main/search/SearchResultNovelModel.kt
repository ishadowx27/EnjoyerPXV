package top.kagg886.pmf.ui.route.main.search

import top.kagg886.pixko.module.novel.Novel
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pixko.module.search.searchNovel
import top.kagg886.pmf.ui.util.MergedSearch
import top.kagg886.pmf.ui.util.NovelFetchViewModel
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.ui.util.page

/** Results for any of [options]. With more than one, a search by part of a tag also looks in titles and descriptions. */
class SearchResultNovelModel(val options: List<String>, val target: SearchTarget, val vsort: SearchSort) : NovelFetchViewModel() {
    private var merged: MergedSearch<Novel>? = null

    override fun source() = flowOf(20) { params ->
        params.page { i ->
            if (options.size <= 1) {
                search(options.firstOrNull().orEmpty(), target, i)
            } else {
                (merged.takeIf { i > 1 } ?: start().also { merged = it }).next(20)
            }
        }
    }

    private fun start(): MergedSearch<Novel> {
        val targets = if (target == SearchTarget.PARTIAL_MATCH_FOR_TAGS) listOf(target, SearchTarget.KEYWORD) else listOf(target)
        return MergedSearch(
            searches = options.flatMap { word -> targets.map { where -> { page: Int -> search(word, where, page) } } },
            id = { it.id },
            order = when (vsort) {
                SearchSort.DATE_DESC -> compareByDescending { it.createDate }
                SearchSort.DATE_ASC -> compareBy { it.createDate }
                SearchSort.POPULAR_DESC -> compareByDescending { it.totalBookmarks }
            },
        )
    }

    private suspend fun search(word: String, where: SearchTarget, i: Int): List<Novel> = client.searchNovel(word) {
        searchTarget = where
        sort = vsort
        page = i
    }
}
