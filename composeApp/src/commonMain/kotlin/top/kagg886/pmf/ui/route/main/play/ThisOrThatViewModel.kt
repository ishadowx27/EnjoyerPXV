package top.kagg886.pmf.ui.route.main.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.IllustResult
import top.kagg886.pixko.module.illust.RankCategory
import top.kagg886.pixko.module.illust.getRankIllust
import top.kagg886.pixko.module.illust.getRecommendIllust
import top.kagg886.pixko.module.illust.getRecommendIllustNext
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.Taste
import top.kagg886.pmf.util.toTaste

typealias Duel = Pair<Illust, Illust>

data class ThisOrThatState(
    val duel: Duel? = null,
    /** Already chosen, so its pictures can be loaded ahead. */
    val next: Duel? = null,
    val loading: Boolean = true,
    /** What the last choice taught, in words. */
    val lesson: String = "",
)

/**
 * Two posts, one choice. Choices teach [Taste] much faster than browsing, because they also say what you like less.
 * The pairs are picked so that the answer isn't known yet.
 */
class ThisOrThatViewModel : ViewModel() {
    private val client = PixivConfig.newAccountFromConfig()
    private val state = MutableStateFlow(ThisOrThatState())
    val view = state.asStateFlow()

    private val pool = LinkedHashMap<Int, Illust>()
    private val asked = HashSet<Int>()
    private var recommended: IllustResult? = null
    private var work: Job? = null

    init {
        load()
    }

    /** Gets posts until there are enough to ask about. */
    fun load() {
        if (work?.isActive == true) return
        state.update { it.copy(loading = it.duel == null) }
        work = viewModelScope.launch(Dispatchers.Default) {
            BlockList.awaitReady()
            var tries = 0
            while (pool.size < ENOUGH && tries++ < 3) gather()
            state.update { fillIn(it).copy(loading = false) }
        }
    }

    /** A bit of everything: pixiv's picks, things you like, and what's popular with others. */
    private suspend fun gather() = coroutineScope {
        val theirs = async {
            Taste.attempt {
                val result = recommended?.let { client.getRecommendIllustNext(it) } ?: client.getRecommendIllust()
                recommended = result
                result.illusts
            }
        }
        val popular = async { Taste.attempt { client.getRankIllust(RankCategory.entries.random(), Random.nextInt(1, 6)) } }
        val mine = Taste.ideas(2).map { async { Taste.find(client, it).posts.shuffled().take(12) } }
        val found = theirs.await().orEmpty() + popular.await().orEmpty() + mine.flatMap { it.await() }
        for (post in found) if (post.id !in asked && !post.isBookMarked && Taste.canShow(post)) pool[post.id] = post
    }

    private fun draw(): Duel? {
        val posts = pool.values.filter { Taste.canShow(it) }.associateBy { it.id }
        val (a, b) = Taste.model.value.question(posts.values.map { it.toTaste() }, Random) ?: return null
        val duel = posts.getValue(a.id) to posts.getValue(b.id)
        for (id in listOf(a.id, b.id)) {
            asked += id
            pool.remove(id)
        }
        return duel
    }

    private fun fillIn(now: ThisOrThatState): ThisOrThatState {
        val duel = now.duel ?: draw()
        return now.copy(duel = duel, next = now.next ?: if (duel == null) null else draw())
    }

    private fun advance(lesson: String) {
        // Nothing may touch the pool while more posts are being added to it.
        val busy = work?.isActive == true
        state.update {
            val moved = it.copy(duel = it.next, next = null, lesson = lesson)
            if (busy) moved.copy(loading = moved.duel == null) else fillIn(moved)
        }
        if (pool.size < ENOUGH / 2 || state.value.duel == null) load()
    }

    fun choose(winner: Illust) {
        val (a, b) = state.value.duel ?: return
        val loser = if (winner.id == a.id) b else a
        Taste.choose(winner, loser)
        val now = Taste.model.value
        val more = names(winner, now.mainDifference(winner.toTaste(), loser.toTaste()))
        val less = names(loser, now.mainDifference(loser.toTaste(), winner.toTaste()))
        advance(listOfNotNull("More: $more".takeIf { more.isNotEmpty() }, "Less: $less".takeIf { less.isNotEmpty() }).joinToString("   "))
    }

    fun both() = judge(true, "You like both")

    fun neither() = judge(false, "Fewer of both")

    private fun judge(good: Boolean, lesson: String) {
        val duel = state.value.duel ?: return
        Taste.judge(duel.toList(), good)
        advance(lesson)
    }

    private companion object {
        const val ENOUGH = 40
    }
}

/** Tags in English where pixiv has a translation. */
internal fun names(post: Illust, tags: List<String>): String = tags.joinToString(", ") { name ->
    post.tags.find { it.name == name }?.translatedName?.takeIf { it.isNotBlank() } ?: name
}
