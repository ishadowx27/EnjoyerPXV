package top.kagg886.pmf.ui.route.main.tagspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.LikedTags
import top.kagg886.pmf.util.Taste

/**
 * What the Space tab is built from: the tags on the posts you open, plus your starred, removed and blocked tags.
 * Saved on the phone (Settings storage), never sent anywhere.
 */
object SpaceInterests {
    @Serializable
    data class Data(
        val scores: Map<String, Int> = emptyMap(),
        val translations: Map<String, String> = emptyMap(),
        val starred: Set<String> = emptySet(),
        val blocked: Set<String> = emptySet(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    var data by mutableStateOf(load())
        private set

    private fun load(): Data = runCatching {
        EnjoyerConfig.spaceData.takeIf { it.isNotBlank() }?.let { json.decodeFromString(Data.serializer(), it) }
    }.getOrNull() ?: Data()

    private fun save(new: Data) {
        data = new
        EnjoyerConfig.spaceData = json.encodeToString(Data.serializer(), new)
    }

    /** Called when you open a post (1 point per tag) or like it (3 points). */
    fun record(illust: Illust, points: Int = 1) {
        Taste.opened(illust)
        recordTags(illust.tags.map { it.name to it.translatedName }, points)
    }

    /** Called when you search: the words searched join the Space pool. */
    fun recordSearch(words: List<String>) = recordTags(words.map { it to null }, 2)

    private fun recordTags(names: List<Pair<String, String?>>, points: Int) {
        val tags = names.filterNot { (name, _) -> name.isBlank() || name in RATING_TAGS || BlockList.isTagBlocked(name) }
        if (tags.isEmpty()) return
        val scores = data.scores.toMutableMap()
        val translations = data.translations.toMutableMap()
        for ((name, translated) in tags) {
            scores[name] = (scores[name] ?: 0) + points
            translated?.takeIf { it.isNotBlank() }?.let { translations[name] = it }
        }
        // Keep the list from growing forever: only the 300 strongest tags (starred ones always stay).
        val kept = scores.entries
            .sortedByDescending { it.value }
            .filterIndexed { i, e -> i < MAX_TAGS || e.key in data.starred }
            .associate { it.key to it.value }
        save(data.copy(scores = kept, translations = translations.filterKeys { it in kept }))
    }

    /** Tags taken off Space with the close button; they stay off until the app restarts or you open them again. */
    var removedNow by mutableStateOf<Set<String>>(emptySet())
        private set

    /**
     * A fresh pick of [count] tags in random order. Starred tags are always in it. Most of the rest (the share set
     * in Settings > Home & Space) are the tags you've liked most over time, more-liked ones being more likely;
     * the others are random picks from everything you've liked, opened and searched.
     */
    fun pick(count: Int): List<String> {
        val starred = data.starred.filterNot { BlockList.isTagBlocked(it) }
        val room = (count - starred.size).coerceAtLeast(0)
        val share = EnjoyerConfig.favorMostLiked.coerceIn(0, 100) / 100.0
        val favorites = LikedTags.pickFavorites(
            (room * share).roundToInt(),
            exclude = starred.toSet() + removedNow,
        )
        val others = data.scores.keys
            .filter { it !in data.starred && it !in favorites && it !in removedNow && !BlockList.isTagBlocked(it) }
            .shuffled()
            .take(room - favorites.size)
        return (starred + favorites + others).shuffled()
    }

    /** True when the tag can appear in Space. */
    fun isInPool(tag: String) = tag !in removedNow &&
        (tag in data.scores || tag in data.starred || tag in LikedTags.cached())

    fun translation(tag: String) = data.translations[tag]

    fun isStarred(tag: String) = tag in data.starred

    fun toggleStar(tag: String) = save(
        data.copy(starred = if (tag in data.starred) data.starred - tag else data.starred + tag),
    )

    /** Takes the tag off Space; it can come back if you keep opening posts with it. */
    fun remove(tag: String) {
        removedNow = removedNow + tag
        save(data.copy(scores = data.scores - tag, starred = data.starred - tag))
    }

    /** Blocks the tag everywhere in the app (it joins your block list) and takes it off Space. */
    suspend fun block(tag: String) {
        BlockList.blockTag(tag)
        save(data.copy(scores = data.scores - tag, starred = data.starred - tag, blocked = data.blocked - tag))
    }

    suspend fun unblock(tag: String) {
        BlockList.unblockTag(tag)
        save(data.copy(blocked = data.blocked - tag))
    }

    /** Tags blocked from Space before 2.1.0 move into the app-wide block list. */
    suspend fun migrateBlocked() {
        if (data.blocked.isEmpty()) return
        data.blocked.forEach { BlockList.blockTag(it) }
        save(data.copy(blocked = emptySet()))
    }

    private const val MAX_TAGS = 300
    private val RATING_TAGS = setOf("R-18", "R-18G", "R18", "R18G")
}
