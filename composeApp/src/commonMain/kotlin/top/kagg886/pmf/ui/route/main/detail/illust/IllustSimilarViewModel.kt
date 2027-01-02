package top.kagg886.pmf.ui.route.main.detail.illust

import kotlin.math.ln
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustResult
import top.kagg886.pixko.module.illust.getIllustDetail
import top.kagg886.pixko.module.illust.getRelatedIllust
import top.kagg886.pixko.module.illust.getRelatedIllustNext
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pixko.module.search.searchIllust
import top.kagg886.pixko.module.search.searchTag
import top.kagg886.pmf.ui.util.IllustFetchViewModel
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.ui.util.next
import top.kagg886.pmf.ui.util.page
import top.kagg886.pmf.util.PostTag
import top.kagg886.pmf.util.PostTopic
import top.kagg886.pmf.util.Taste
import top.kagg886.pmf.util.WantedChoice
import top.kagg886.pmf.util.htmlToPlainText
import top.kagg886.pmf.util.japaneseFor
import top.kagg886.pmf.util.toTaste

/** Words every similar post must have in its tags, title or description; for one with commas, any of its parts is enough. */
class SimilarWords(val words: List<String>)

/**
 * Similar Posts.
 * - Similar/Recent ([timeless] = false): Pixiv's own related works, which lean towards recent uploads. With [words], new
 *   uploads that have them are added, since few of the related works do.
 * - Timeless ([timeless] = true): works about the same thing from any year, found through this post's tags, title and
 *   description. Only close matches are shown, the closest first.
 * Works you already liked are left out; they live in the Liked tab.
 */
class IllustSimilarViewModel(
    private val illust: Long,
    private val timeless: Boolean,
    private val words: SimilarWords,
) : IllustFetchViewModel() {
    private var topic: PostTopic? = null
    private var related: IllustResult? = null
    private var wanted: List<WantedChoice> = emptyList()

    /** How close a post must be to be shown; lowered only when too few are. */
    private var closeEnough = LEVELS.first()

    // Some searches can't be limited to a year; then newer and older pages are browsed instead.
    private var yearsWork = true
    private var nextYear = 0
    private var browsed = 0

    override fun source() = if (!timeless && words.words.isEmpty()) {
        flowOf(30) { params ->
            params.next(
                { client.getRelatedIllust(illust) },
                { ctx -> client.getRelatedIllustNext(ctx) },
                { ctx -> ctx.illusts.filterNot { it.isBookMarked } },
            )
        }
    } else {
        flowOf(30) { params ->
            params.page { i -> if (timeless) timelessPage(i) else recentPage(i) }
        }
    }

    /** What the post is about, and how much each of its tags says. */
    private suspend fun about(): PostTopic = topic ?: coroutineScope {
        val similar = async { attempt { client.getRelatedIllust(illust) } }
        val asked = async {
            words.words.map { word ->
                WantedChoice.of(
                    word,
                    suggest = { attempt { client.searchTag(it) }.orEmpty().map { tag -> PostTag(tag.name, tag.translatedName) } },
                    translate = ::japaneseFor,
                )
            }
        }
        val post = client.getIllustDetail(illust)
        val about = PostTopic(post.tags.map { PostTag(it.name, it.translatedName) }, post.title, htmlToPlainText(post.caption))
        // How fast new posts with a tag come in tells how special it is.
        about.tags.map { it.name }.take(8).filter { it !in tagHours.value }.chunked(AT_ONCE).forEach { part ->
            val found = part.map { tag ->
                async {
                    val posts = attempt { search(tag, SearchSort.DATE_DESC, 1) } ?: return@async null
                    val hours = if (posts.size < 20) RARE else (posts.maxOf { it.createTime } - posts.minOf { it.createTime }).inWholeMinutes / 60.0
                    tag to hours
                }
            }.awaitAll().filterNotNull()
            tagHours.update { it + found }
        }
        related = similar.await()
        wanted = asked.await()
        about.learn(
            about.tags.mapNotNull { tag -> tagHours.value[tag.name]?.let { tag.name to it } }.toMap(),
            related?.illusts.orEmpty().filter { it.id.toLong() != illust }.map { it.tags.map { t -> t.name } },
        )
        about.also { topic = it }
    }

    private suspend fun timelessPage(page: Int): List<Illust> {
        val about = about()
        if (page == 1) {
            yearsWork = true
            browsed = 0
            nextYear = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year
            return bestMatches(about)
        }
        // Then year by year, back to pixiv's beginning: the most popular matches of each.
        val searches = narrowed(about, about.searches().take(3), 2)
        val target = if (wanted.isEmpty()) SearchTarget.EXACT_MATCH_FOR_TAGS else SearchTarget.PARTIAL_MATCH_FOR_TAGS
        val matches = mutableListOf<Illust>()
        while (yearsWork && nextYear >= FIRST_YEAR && matches.size < PAGE) {
            val year = nextYear--
            val found = ask(searches) { search(it, SearchSort.POPULAR_DESC, 1, target, year) }
            val inYear = found.orEmpty().filter { it.createTime.toLocalDateTime(TimeZone.UTC).year in year - 1..year + 1 }
            if (found == null || (found.isNotEmpty() && inYear.isEmpty())) {
                yearsWork = false
            } else {
                // A year without matches isn't the end: go on to the next one.
                matches += rank(about, inYear, closeEnough)
            }
        }
        if (matches.isNotEmpty() || yearsWork) return matches
        return browse(about, searches, target)
    }

    /** Pixiv's related works and new uploads that have the wanted words. */
    private suspend fun recentPage(page: Int): List<Illust> {
        val about = about()
        val first = if (page > 1) {
            emptyList()
        } else {
            browsed = 0
            closeEnough = LEVELS.last()
            relatedWithWords()
        }
        val searches = narrowed(about, about.main.ifEmpty { about.words }.take(3), 3) + about.main.take(1)
        val fresh = browse(about, searches, SearchTarget.PARTIAL_MATCH_FOR_TAGS)
        return (first + rank(about, fresh, closeEnough).sortedByDescending { it.createTime }).distinctBy { it.id }
    }

    /** The newest posts of several searches, going on until some fit or there are no more. */
    private suspend fun browse(about: PostTopic, searches: List<String>, target: SearchTarget): List<Illust> {
        val matches = mutableListOf<Illust>()
        repeat(6) {
            browsed++
            val found = ask(searches) { search(it, SearchSort.DATE_DESC, browsed, target) }.orEmpty()
            if (found.isEmpty()) return matches
            matches += rank(about, found, closeEnough)
            if (matches.size >= PAGE) return matches
        }
        return matches
    }

    private suspend fun relatedWithWords(): List<Illust> {
        var part = related ?: return emptyList()
        val all = part.illusts.toMutableList()
        repeat(2) {
            part = attempt { client.getRelatedIllustNext(part) } ?: return@repeat
            all += part.illusts
        }
        return all.filter { fits(it) }
    }

    /** The closest matches of all time: several searches at once, ranked together. */
    private suspend fun bestMatches(about: PostTopic): List<Illust> {
        val main = about.main
        val titles = SearchTarget.TITLE_AND_CAPTION
        val partial = SearchTarget.PARTIAL_MATCH_FOR_TAGS
        val found = ask(about.searches()) { search(it, SearchSort.POPULAR_DESC, 1) }.orEmpty().toMutableList()
        found += ask(about.words.take(2)) { search(it, SearchSort.POPULAR_DESC, 1, titles) }.orEmpty()
        found += related?.illusts.orEmpty()
        if (wanted.isNotEmpty()) {
            val subjects = main.ifEmpty { about.words }.take(3)
            found += ask(narrowed(about, subjects, 3)) { search(it, SearchSort.POPULAR_DESC, 1, partial) }.orEmpty()
            found += ask(narrowed(about, subjects.take(1), 2)) { search(it, SearchSort.POPULAR_DESC, 1, titles) }.orEmpty()
            found += relatedWithWords()
        }
        fun close() = LEVELS.firstNotNullOfOrNull { level -> rank(about, found, level).takeIf { it.size >= ENOUGH }?.let { level to it } }
        var best = close()
        if (best == null) {
            // Too few: newer posts too, longer tags holding the same words, and the main tags one by one.
            found += ask(narrowed(about, about.searches().take(3) + main.take(2), 2)) { search(it, SearchSort.DATE_DESC, 1, partial) }.orEmpty()
            found += ask(main.take(4)) { search(it, SearchSort.POPULAR_DESC, 1) }.orEmpty()
            best = close()
        }
        closeEnough = best?.first ?: LEVELS.last()
        // With so few of them, going through twenty years one by one is a waste; the newest posts are browsed instead.
        yearsWork = best != null
        // Nothing to go by at all: pixiv's own suggestions are better than an empty page.
        return best?.second ?: rank(about, found, LEVELS.last()).ifEmpty { related?.illusts.orEmpty().filter { fits(it) } }
    }

    /** [searches] with the wanted words added, in up to [ways] spellings each. */
    private fun narrowed(about: PostTopic, searches: List<String>, ways: Int): List<String> = if (wanted.isEmpty()) {
        searches
    } else {
        // One tag plus the words: more would leave nothing.
        val subjects = searches.filter { it in about.main || it in about.words }.ifEmpty { about.main.take(2) }
        subjects.flatMap { subject ->
            WantedChoice.searches(wanted, ways).map { "$subject $it" }
        }.distinct()
    }

    /** Runs a search for each word, a few at a time. Null when every single one failed. */
    private suspend fun ask(words: List<String>, run: suspend (String) -> List<Illust>): List<Illust>? {
        if (words.isEmpty()) return emptyList()
        val answers = words.distinct().chunked(AT_ONCE).flatMap { part ->
            coroutineScope { part.map { word -> async { attempt { run(word) } } }.awaitAll() }
        }
        return if (answers.all { it == null }) null else answers.filterNotNull().flatten()
    }

    private suspend fun <T : Any> attempt(run: suspend () -> T?): T? = try {
        run()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Not this post, not liked yet, and it has every wanted word. */
    private fun fits(post: Illust): Boolean {
        if (post.isBookMarked || post.id.toLong() == illust) return false
        if (wanted.isEmpty()) return true
        val text = buildString {
            for (tag in post.tags) append(tag.name).append('\n').append(tag.translatedName.orEmpty()).append('\n')
            append(post.title).append('\n').append(htmlToPlainText(post.caption))
        }
        return wanted.all { it.matches(text) }
    }

    /** The posts at least [level] close, closest first; your taste and popularity only decide between equals. */
    private fun rank(about: PostTopic, posts: List<Illust>, level: Double): List<Illust> = posts.asSequence()
        .distinctBy { it.id }
        .filter { fits(it) }
        .map { it to about.closeness(it.tags.map { t -> PostTag(t.name, t.translatedName) }, it.title, htmlToPlainText(it.caption)) }
        .filter { it.second >= level }
        .sortedByDescending { (post, close) -> close + ln(post.totalBookmarks + 1.0) * 0.01 + Taste.model.value.score(post.toTaste()).coerceIn(-2.0, 4.0) * 0.015 }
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

        /** From "clearly the same thing" to "has something in common". */
        val LEVELS = listOf(0.5, 0.35, 0.25)

        /** Matches to collect before showing the next page. */
        const val PAGE = 12

        /** Searches sent together. */
        const val AT_ONCE = 4

        /** Hours counted for a tag with hardly any posts: a year. */
        const val RARE = 24.0 * 365

        /** Hours it takes until 30 new posts have a tag, remembered while the app runs. */
        val tagHours = MutableStateFlow<Map<String, Double>>(emptyMap())

        /** The year pixiv opened. */
        const val FIRST_YEAR = 2007
    }
}
