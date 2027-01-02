package top.kagg886.pmf.util

import kotlin.math.exp
import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.SYSTEM
import top.kagg886.pixko.PixivAccount
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.RankCategory
import top.kagg886.pixko.module.illust.getRankIllust
import top.kagg886.pixko.module.search.SearchSort
import top.kagg886.pixko.module.search.SearchTarget
import top.kagg886.pixko.module.search.searchIllust
import top.kagg886.pmf.backend.dataPath
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.ui.component.RatingFilter
import top.kagg886.pmf.ui.route.main.tagspace.SpaceInterests
import top.kagg886.pmf.ui.util.hiddenByFilters

fun Illust.toTaste() = TastePost(id, tags.map { it.name }, user.id)

/** A search made for your taste, and what it was for. */
class TasteFind(val idea: TasteIdea, val year: Int?, val posts: List<Illust>)

/**
 * What you like, learned from all your likes, the posts you open and save, and your choices in This or That. Home, the
 * dice and Space use it. It's one file on the phone and is never sent anywhere.
 */
object Taste {
    private val json = Json { ignoreUnknownKeys = true }
    private val file = dataPath.resolve("taste.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val state = MutableStateFlow(
        TasteModel(
            runCatching {
                if (file.exists()) json.decodeFromString(TasteData.serializer(), FileSystem.SYSTEM.read(file) { readUtf8() }) else TasteData()
            }.getOrDefault(TasteData()),
        ),
    )
    val model: StateFlow<TasteModel> = state.asStateFlow()

    private val opened = MutableStateFlow<Set<Int>>(emptySet())
    private var saving: Job? = null

    private fun change(edit: (TasteModel) -> TasteData) {
        state.update { TasteModel(edit(it)) }
        saving?.cancel()
        // Written a moment after the last change, through a second file so a crash can't leave half of one.
        saving = scope.launch(Dispatchers.IO) {
            delay(1_500)
            runCatching {
                val next = file.parent!!.resolve("taste.json.new")
                FileSystem.SYSTEM.write(next) { writeUtf8(json.encodeToString(TasteData.serializer(), state.value.data)) }
                FileSystem.SYSTEM.atomicMove(next, file)
            }.onFailure { logger.w("the taste profile couldn't be saved", it) }
        }
    }

    /** True until your likes have been read for the first time. */
    val needsLikes: Boolean get() = state.value.data.countedAt == 0L

    /** All your likes, read again about once a day. */
    suspend fun learnLikes(liked: List<Illust>) {
        if (liked.isEmpty()) return
        val usual = usualPosts(liked.count { it.isR18 }.toDouble() / liked.size)
        val counted = TasteModel.count(liked.map { it.toTaste() })
        change { old ->
            counted.copy(
                usualPosts = usual.size.takeIf { it > 0 } ?: old.data.usualPosts,
                usualTags = if (usual.isEmpty()) old.data.usualTags else usual.flatMap { it.toTaste().tags }.groupingBy { it }.eachCount(),
                // What was learned from behavior fades a little every day, so old habits don't last forever.
                learned = old.data.learned.mapValues { it.value * 0.99 },
                choices = old.data.choices,
                seen = old.data.seen,
                countedAt = Clock.System.now().toEpochMilliseconds(),
            )
        }
    }

    /** What's on pixiv anyway, with as much R-18 as you like, so the comparison is about the subjects. */
    private suspend fun usualPosts(r18Share: Double): List<Illust> = coroutineScope {
        val client = PixivConfig.newAccountFromConfig()
        val ranked = RankCategory.entries.map { category -> async { attempt { client.getRankIllust(category) }.orEmpty() } }
        val r18 = (1..7).map { i ->
            async {
                attempt {
                    client.searchIllust("R-18") {
                        sort = SearchSort.DATE_DESC
                        page = i * 5
                    }
                }.orEmpty()
            }
        }
        val safe = ranked.awaitAll().flatten().distinctBy { it.id }.shuffled()
        val other = r18.awaitAll().flatten().distinctBy { it.id }.shuffled()
        safe.take((200 * (1 - r18Share)).toInt()) + other.take((200 * r18Share).toInt())
    }

    /** You opened a post: a small sign. On Home it's compared with what you passed by. */
    fun opened(post: Illust) {
        if (post.id in opened.value) return
        opened.update { it + post.id }
        change { it.nudge(post.toTaste(), 0.03) }
    }

    fun liked(post: Illust) {
        opened.update { it + post.id }
        change { it.nudge(post.toTaste(), 0.2) }
    }

    fun saved(post: Illust) = change { it.nudge(post.toTaste(), 0.15) }

    /** These went by on Home. */
    fun passed(posts: List<Illust>) {
        if (posts.isNotEmpty()) change { it.passed(posts.map { post -> post.toTaste() }, opened.value) }
    }

    fun choose(winner: Illust, loser: Illust) = change { it.choose(winner.toTaste(), loser.toTaste()) }

    /** Both or neither of two posts. */
    fun judge(posts: List<Illust>, good: Boolean) = posts.forEach { post -> change { it.nudge(post.toTaste(), if (good) 0.2 else -0.25) } }

    /** Forgets what was learned from choices and behavior; your likes still count. */
    fun forget() = change { it.data.copy(learned = emptyMap(), choices = 0, seen = emptyList()) }

    /** How much more (above 1) or less a tag should come up than its likes alone would say. */
    fun factor(tag: String): Double = exp((state.value.data.learned[tag] ?: 0.0).coerceIn(-2.0, 1.5))

    /** Things to look for. Before your likes have been read, the tags already known from them will do. */
    fun ideas(count: Int): List<TasteIdea> {
        val now = state.value.ideas(count, Random) { !BlockList.isTagBlocked(it) }
        if (now.size >= count) return now
        val known = (SpaceInterests.data.starred.toList().shuffled() + LikedTags.pickFavorites(count)).map { TasteIdea(listOf(it)) }
        return (now + known).distinct().take(count)
    }

    /**
     * Searches for [idea]. The first time it's the best of one random year, the best of all time or something new;
     * the more often it was used ([depth]), the further back in the new ones.
     */
    suspend fun find(client: PixivAccount, idea: TasteIdea, depth: Int = 0, year: Int? = null): TasteFind {
        val word = idea.tags.joinToString(" ")

        // Only some searches can be limited to a year, so what comes back is checked.
        suspend fun bestOf(year: Int) = attempt {
            client.searchIllust(word) {
                searchTarget = SearchTarget.EXACT_MATCH_FOR_TAGS
                sort = SearchSort.POPULAR_DESC
                startDate = LocalDateTime(year, 1, 1, 0, 0)
                endDate = LocalDateTime(year, 12, 31, 0, 0)
            }
        }.orEmpty().filter { it.createTime.toLocalDateTime(TimeZone.UTC).year in year - 1..year + 1 }

        suspend fun plain(order: SearchSort, at: Int) = attempt {
            client.searchIllust(word) {
                searchTarget = if (idea.tags.size > 1) SearchTarget.PARTIAL_MATCH_FOR_TAGS else SearchTarget.EXACT_MATCH_FOR_TAGS
                sort = order
                page = at
            }
        }.orEmpty()

        if (year != null) return TasteFind(idea, year, bestOf(year))
        val pick = Random.nextInt(100)
        val inYear = (FIRST_YEAR..thisYear()).random()
        val posts = when {
            depth == 0 && pick < 30 -> bestOf(inYear)
            depth == 0 && pick < 55 -> plain(SearchSort.POPULAR_DESC, 1)
            else -> plain(SearchSort.DATE_DESC, depth * 2 + Random.nextInt(1, 3))
        }
        return TasteFind(idea, null, posts.ifEmpty { plain(SearchSort.DATE_DESC, 1) })
    }

    /** True when a post may be shown: not blocked, not filtered, not a rating that's switched off. */
    fun canShow(post: Illust) = !BlockList.hides(post) && !post.hiddenByFilters() && RatingFilter.shows(post)

    fun thisYear() = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year

    /** The first year with enough on pixiv. */
    const val FIRST_YEAR = 2009

    suspend fun <T> attempt(run: suspend () -> T): T? = try {
        run()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
