package top.kagg886.pmf.util

import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustResult
import top.kagg886.pixko.module.user.UserLikePublicity
import top.kagg886.pixko.module.user.getUserLikeIllust
import top.kagg886.pixko.module.user.getUserLikeIllustNext
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.pixiv.PixivConfig

/**
 * What you like over the long run: every tag counted across your whole Liked history (public and private, up to
 * about 1,200 works), not just your latest likes. Worked out at most once a day and kept between app starts.
 */
object LikedTags {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), Int.serializer())

    // Rating labels and very general labels say nothing about taste.
    private val ignored = setOf("R-18", "R-18G", "R18", "R18G", "オリジナル", "original", "AI生成", "AI-generated")

    @Volatile private var counts: Map<String, Int> = runCatching {
        EnjoyerConfig.likedTagProfile.takeIf { it.isNotBlank() }?.let { json.decodeFromString(serializer, it) }
    }.getOrNull().orEmpty()

    /** Tag counts, most-liked first; refreshed from pixiv when older than a day. */
    suspend fun counts(): Map<String, Int> = mutex.withLock {
        val now = Clock.System.now().toEpochMilliseconds()
        if (counts.isEmpty() || Taste.needsLikes || now - EnjoyerConfig.likedTagProfileTime > DAY) {
            runCatching { fetch() }
                .onSuccess {
                    if (it.isNotEmpty()) {
                        counts = it
                        EnjoyerConfig.likedTagProfile = json.encodeToString(serializer, it)
                        EnjoyerConfig.likedTagProfileTime = now
                    }
                }
                .onFailure { logger.w("could not build the liked-tags profile", it) }
        }
        counts
    }

    /** Already-known counts without waiting for pixiv (may be empty on a first start). */
    fun cached(): Map<String, Int> = counts

    private suspend fun fetch(): Map<String, Int> {
        val user = PixivConfig.pixiv_user?.userId ?: return emptyMap()
        val client = PixivConfig.newAccountFromConfig()
        val tally = HashMap<String, Int>()
        val liked = mutableListOf<Illust>()
        for (publicity in listOf(UserLikePublicity.PUBLIC, UserLikePublicity.PRIVATE)) {
            var page: IllustResult? = runCatching { client.getUserLikeIllust(user, publicity) }.getOrNull()
            var pages = 0
            while (page != null && pages < MAX_PAGES) {
                val current: IllustResult = page
                liked += current.illusts
                for (illust in current.illusts) {
                    for (tag in illust.tags.map { it.name }.distinct()) {
                        if (tag !in ignored) tally[tag] = (tally[tag] ?: 0) + 1
                    }
                }
                pages++
                page = runCatching { client.getUserLikeIllustNext(current) }.getOrNull()
            }
        }
        // The same works say which tags you like together, and which artists.
        Taste.learnLikes(liked.distinctBy { it.id })
        // A tag on only one liked work isn't a pattern yet.
        return tally.filterValues { it >= 2 }.entries.sortedByDescending { it.value }.take(300).associate { it.key to it.value }
    }

    /**
     * [count] different tags drawn from your top liked tags, more-liked tags being more likely; never blocked ones.
     */
    fun pickFavorites(count: Int, from: Map<String, Int> = counts, exclude: Set<String> = emptySet()): List<String> {
        val pool = from.entries
            .filter { it.key !in exclude && !BlockList.isTagBlocked(it.key) }
            .take(60)
            .toMutableList()
        val picked = mutableListOf<String>()
        while (picked.size < count && pool.isNotEmpty()) {
            // What you chose in This or That and opened on Home counts too.
            val weights = pool.map { it.value * Taste.factor(it.key) }
            var roll = Random.nextDouble() * weights.sum()
            var index = 0
            while (index < pool.lastIndex && roll >= weights[index]) {
                roll -= weights[index]
                index++
            }
            picked += pool.removeAt(index).key
        }
        return picked
    }

    private const val DAY = 24 * 60 * 60 * 1000L
    private const val MAX_PAGES = 20
}
