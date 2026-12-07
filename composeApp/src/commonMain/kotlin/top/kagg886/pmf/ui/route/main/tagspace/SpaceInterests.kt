package top.kagg886.pmf.ui.route.main.tagspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.backend.EnjoyerConfig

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

    /** Called when you open a post: each of its tags (except rating labels and blocked ones) gains a point. */
    fun record(illust: Illust) {
        val tags = illust.tags.filterNot { it.name in RATING_TAGS || it.name in data.blocked }
        if (tags.isEmpty()) return
        val scores = data.scores.toMutableMap()
        val translations = data.translations.toMutableMap()
        for (tag in tags) {
            scores[tag.name] = (scores[tag.name] ?: 0) + 1
            tag.translatedName?.takeIf { it.isNotBlank() }?.let { translations[tag.name] = it }
        }
        // Keep the list from growing forever: only the 300 strongest tags (starred ones always stay).
        val kept = scores.entries
            .sortedByDescending { it.value }
            .filterIndexed { i, e -> i < MAX_TAGS || e.key in data.starred }
            .associate { it.key to it.value }
        save(data.copy(scores = kept, translations = translations.filterKeys { it in kept }))
    }

    /** Tags to show, best first: every starred tag, then the most-seen ones, up to [limit] sections. */
    fun sections(limit: Int): List<String> {
        val starred = data.starred.filterNot { it in data.blocked }
            .sortedByDescending { data.scores[it] ?: 0 }
        val others = data.scores.entries
            .filter { it.key !in data.starred && it.key !in data.blocked }
            .sortedByDescending { it.value }
            .map { it.key }
        return (starred + others).take(limit.coerceAtLeast(starred.size))
    }

    fun translation(tag: String) = data.translations[tag]

    fun isStarred(tag: String) = tag in data.starred

    fun toggleStar(tag: String) = save(
        data.copy(starred = if (tag in data.starred) data.starred - tag else data.starred + tag),
    )

    /** Takes the tag off Space; it can come back if you keep opening posts with it. */
    fun remove(tag: String) = save(data.copy(scores = data.scores - tag, starred = data.starred - tag))

    /** Never suggests the tag again (until unblocked in Settings > EnjoyerPXV). */
    fun block(tag: String) = save(
        data.copy(scores = data.scores - tag, starred = data.starred - tag, blocked = data.blocked + tag),
    )

    fun unblock(tag: String) = save(data.copy(blocked = data.blocked - tag))

    private const val MAX_TAGS = 300
    private val RATING_TAGS = setOf("R-18", "R-18G", "R18", "R18G")
}
