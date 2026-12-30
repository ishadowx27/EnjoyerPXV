package top.kagg886.pmf.ui.route.main.detail.illust

import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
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
import top.kagg886.pmf.util.PostTopic
import top.kagg886.pmf.util.htmlToPlainText

/**
 * Similar Posts.
 * - Similar/Recent ([timeless] = false): Pixiv's own related works, which lean towards recent uploads.
 * - Timeless ([timeless] = true): works about the same thing from any year, found through this post's tags, title and
 *   description and ranked by how alike they are, so even a brand-new post gets matches.
 * Works you already liked are left out; they live in the Liked tab.
 */
class IllustSimilarViewModel(private val illust: Long, private val timeless: Boolean) : IllustFetchViewModel() {
    private var topic: PostTopic? = null

    // Some searches can't be limited to a year; then newer and older pages are browsed instead.
    private var yearsWork = true
    private var nextYear = 0
    private var browsed = 0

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
        val about = topic.takeIf { page > 1 } ?: client.getIllustDetail(illust).let { post ->
            PostTopic(post.tags.map { it.name }, post.title, htmlToPlainText(post.caption))
        }.also { topic = it }
        if (page == 1) {
            yearsWork = true
            browsed = 0
            nextYear = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year
            return bestMatches(about)
        }
        // Then year by year, back to pixiv's beginning: the most popular matches of each.
        val main = (about.tags.ifEmpty { about.words.ifEmpty { about.generalTags } }).take(3)
        if (main.isEmpty()) return emptyList()
        val words = listOfNotNull(main.take(2).joinToString(" ").takeIf { main.size > 1 }, main[0], main.getOrNull(1))
        while (yearsWork && nextYear >= FIRST_YEAR) {
            val year = nextYear--
            val found = ask(words) { search(it, SearchSort.POPULAR_DESC, 1, year = year) }
            val inYear = found.orEmpty().filter { it.createTime.toLocalDateTime(TimeZone.UTC).year in year - 1..year + 1 }
            if (found == null || (found.isNotEmpty() && inYear.isEmpty())) {
                yearsWork = false
                break
            }
            // An empty year isn't the end: go on to the next one that has something.
            rank(about, inYear).takeIf { it.isNotEmpty() }?.let { return it }
        }
        if (yearsWork) return emptyList()
        browsed++
        return rank(about, ask(words.take(2)) { search(it, SearchSort.DATE_DESC, browsed) }.orEmpty())
    }

    /** The closest matches of all time: several searches at once, ranked together. */
    private suspend fun bestMatches(about: PostTopic): List<Illust> {
        val t = about.tags
        val pairs = listOfNotNull(
            if (t.size > 1) "${t[0]} ${t[1]}" else null,
            if (t.size > 2) "${t[0]} ${t[2]}" else null,
            if (t.size > 2) "${t[1]} ${t[2]}" else null,
        )
        val found = ask(pairs + t.take(3)) { search(it, SearchSort.POPULAR_DESC, 1) }.orEmpty().toMutableList()
        found += ask(about.words.take(2)) { search(it, SearchSort.POPULAR_DESC, 1, SearchTarget.TITLE_AND_CAPTION) }.orEmpty()
        var ranked = rank(about, found)
        if (ranked.size < ENOUGH) {
            // A rare or misspelled tag: look for longer tags holding the same words, and at the remaining tags.
            found += ask(t.take(3) + about.words.take(2)) { search(it, SearchSort.DATE_DESC, 1, SearchTarget.PARTIAL_MATCH_FOR_TAGS) }.orEmpty()
            found += ask(t.drop(3).take(3)) { search(it, SearchSort.POPULAR_DESC, 1) }.orEmpty()
            ranked = rank(about, found)
        }
        if (ranked.size < ENOUGH && about.generalTags.isNotEmpty()) {
            found += ask(listOf(about.generalTags.take(2).joinToString(" "))) { search(it, SearchSort.POPULAR_DESC, 1) }.orEmpty()
            ranked = rank(about, found)
        }
        // Nothing to go by at all: pixiv's own suggestions are better than an empty page.
        return ranked.ifEmpty { runCatching { client.getRelatedIllust(illust).illusts.filterNot { it.isBookMarked } }.getOrDefault(emptyList()) }
    }

    /** Runs a search for each word, three at a time. Null when every single one failed. */
    private suspend fun ask(words: List<String>, run: suspend (String) -> List<Illust>): List<Illust>? {
        if (words.isEmpty()) return emptyList()
        val answers = words.distinct().chunked(3).flatMap { part ->
            coroutineScope { part.map { word -> async { attempt { run(word) } } }.awaitAll() }
        }
        return if (answers.all { it == null }) null else answers.filterNotNull().flatten()
    }

    private suspend fun attempt(run: suspend () -> List<Illust>): List<Illust>? = try {
        run()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun rank(about: PostTopic, posts: List<Illust>): List<Illust> = posts.asSequence()
        .distinctBy { it.id }
        .filterNot { it.isBookMarked || it.id.toLong() == illust }
        .map { it to about.likeness(it.tags.map { t -> t.name }, it.title, htmlToPlainText(it.caption), it.totalBookmarks) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .map { it.first }
        .toList()

    private suspend fun search(
        word: String,
        sort: SearchSort,
        page: Int,
        target: SearchTarget = SearchTarget.EXACT_MATCH_FOR_TAGS,
        year: Int? = null,
    ) = client.searchIllust(word) {
        this.searchTarget = target
        this.sort = sort
        this.page = page
        if (year != null) {
            startDate = LocalDateTime(year, 1, 1, 0, 0)
            endDate = LocalDateTime(year, 12, 31, 0, 0)
        }
    }

    private companion object {
        /** Fewer matches than this and the search is widened. */
        const val ENOUGH = 20

        /** The year pixiv opened. */
        const val FIRST_YEAR = 2007
    }
}
