package top.kagg886.pmf.util

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What counts about a post when judging taste. */
class TastePost(val id: Int, tags: List<String>, val artist: Int) {
    /** Ratings and popularity labels say nothing about what's in the picture. */
    val tags: List<String> = tags.filterNot { it in RATINGS || POPULARITY.containsMatchIn(it) }.distinct().take(25)

    companion object {
        val RATINGS = setOf("R-18", "R-18G", "R18", "R18G", "AI生成", "AI-generated")
        private val POPULARITY = Regex("\\d+ ?users入り|\\d+(点|収蔵|bookmarks)")
    }
}

/** Everything known about what you like. Kept on the phone only. */
@Serializable
data class TasteData(
    /** Your likes, counted: how many posts, and how many of them have each tag, pair of tags (split by a line break) and artist. */
    val likedPosts: Int = 0,
    val likedTags: Map<String, Int> = emptyMap(),
    val likedPairs: Map<String, Int> = emptyMap(),
    val likedArtists: Map<Int, Int> = emptyMap(),
    /** The same for what's on pixiv in general, to tell a taste from a tag that's simply on everything. */
    val usualPosts: Int = 0,
    val usualTags: Map<String, Int> = emptyMap(),
    /** What was learned on top of that from your choices, by tag and by artist (@ and the number). */
    val learned: Map<String, Double> = emptyMap(),
    /** Choices made in This or That. */
    val choices: Int = 0,
    /** Posts that went by on Home, newest last, so they aren't shown over and over. */
    val seen: List<Int> = emptyList(),
    /** When the likes were last counted. */
    val countedAt: Long = 0,
)

/** Something to search for because you'd probably like it: a tag, or two that you like together. */
data class TasteIdea(val tags: List<String>)

/** Judges posts by [data]. */
class TasteModel(val data: TasteData) {
    private val tagWeights = HashMap<String, Double>()

    /** How much you like a tag: 0 is neutral, 3 is a lot, below 0 is a dislike. */
    fun tag(name: String): Double = tagWeights.getOrPut(name) { (fromLikes(name) + (data.learned[name] ?: 0.0)).coerceIn(-4.0, 5.0) }

    /** A tag on a third of your likes but on few posts elsewhere is a taste; one that's on everything isn't. */
    private fun fromLikes(name: String): Double {
        val posts = data.likedPosts
        if (posts == 0) return 0.0
        val liked = data.likedTags[name] ?: 0
        val usual = data.usualTags[name] ?: 0
        val share = liked.toDouble() / posts
        val usualShare = if (data.usualPosts == 0) 0.0 else usual.toDouble() / data.usualPosts
        val lift = ln((share + 0.005) / (usualShare + 0.005))
        // The fewer times it was counted, the less it means.
        return if (liked > 0) {
            (lift * liked / (liked + 4.0)).coerceIn(-1.0, 3.5)
        } else if (posts >= 50) {
            (lift * usual / (usual + 10.0) * 0.4).coerceIn(-1.0, 0.0)
        } else {
            0.0
        }
    }

    private val pairs: Map<Pair<String, String>, Double> by lazy {
        buildMap {
            for ((key, count) in data.likedPairs) {
                val (a, b) = key.split('\n').takeIf { it.size == 2 } ?: continue
                val expected = (data.likedTags[a] ?: continue).toDouble() * (data.likedTags[b] ?: continue) / data.likedPosts.coerceAtLeast(1)
                val bonus = (ln((count + 0.5) / (expected + 0.5)) * 0.5 * count / (count + 4.0)).coerceIn(0.0, 1.0)
                if (bonus > 0.05) put(a to b, bonus)
            }
        }
    }

    fun artist(id: Int): Double = (0.5 * ln(1.0 + (data.likedArtists[id] ?: 0)) + (data.learned["@$id"] ?: 0.0)).coerceIn(-2.0, 2.0)

    /** How much you'd probably like [post]. Below 0 you probably wouldn't. */
    fun score(post: TastePost): Double {
        val weights = post.tags.map { tag(it) }

        // The best few tags decide; otherwise posts with thirty tags would always win.
        fun sum(list: List<Double>) = list.foldIndexed(0.0) { i, all, w -> all + w * FADE.getOrElse(i) { 0.05 } }
        val good = sum(weights.filter { it > 0 }.sortedDescending())
        val bad = sum(weights.filter { it < 0 }.sorted())
        var together = 0.0
        if (pairs.isNotEmpty()) {
            val known = post.tags.filter { it in data.likedTags }
            val found = mutableListOf<Double>()
            for (i in known.indices) for (j in i + 1 until known.size) pairs[key(known[i], known[j])]?.let { found += it }
            together = found.sortedDescending().take(2).sum()
        }
        return good + bad + together + artist(post.artist)
    }

    /** The share of its tags that nothing is known about, 0 to 1. */
    fun novelty(post: TastePost): Double = if (post.tags.isEmpty()) 1.0 else post.tags.count { abs(tag(it)) < 0.15 }.toDouble() / post.tags.size

    /** The same data after choosing [winner] over [loser]. What surprises the model teaches it the most. */
    fun choose(winner: TastePost, loser: TastePost): TasteData {
        val expected = 1 / (1 + exp(score(loser) - score(winner)))
        val step = 0.9 * (1 - expected) + 0.1
        val won = winner.tags - loser.tags.toSet()
        val lost = loser.tags - winner.tags.toSet()
        val changes = won.associateWith { step / sqrt(won.size.toDouble()) } + lost.associateWith { -step / sqrt(lost.size.toDouble()) } +
            mapOf("@${winner.artist}" to step * 0.3, "@${loser.artist}" to -step * 0.3)
        return learn(if (winner.artist == loser.artist) changes - "@${winner.artist}" else changes).copy(choices = data.choices + 1)
    }

    /** The same data after showing interest ([amount] above 0) or none (below 0) in [post]. */
    fun nudge(post: TastePost, amount: Double): TasteData {
        if (post.tags.isEmpty()) return data
        val each = amount / sqrt(post.tags.size.toDouble())
        return learn(post.tags.associateWith { each } + ("@${post.artist}" to amount * 0.3))
    }

    /**
     * The same data after [shown] went by on Home and only [opened] of them were opened. What was opened gains exactly
     * as much as the rest loses, so a tag doesn't sink just because it's shown a lot. A page where nothing was opened
     * says nothing: maybe you were only scrolling.
     */
    fun passed(shown: List<TastePost>, opened: Set<Int>): TasteData {
        val seen = (data.seen + shown.map { it.id }).distinct().takeLast(MAX_SEEN)
        val yes = shown.count { it.id in opened }
        if (yes == 0 || yes == shown.size) return data.copy(seen = seen)
        val share = yes.toDouble() / shown.size
        val changes = HashMap<String, Double>()
        for (post in shown) {
            val amount = PASSING * (if (post.id in opened) 1 - share else -share) / sqrt(post.tags.size.coerceAtLeast(1).toDouble())
            for (tag in post.tags) changes[tag] = (changes[tag] ?: 0.0) + amount
        }
        return learn(changes).copy(seen = seen)
    }

    private fun learn(changes: Map<String, Double>): TasteData {
        val learned = data.learned.toMutableMap()
        for ((key, change) in changes) learned[key] = ((learned[key] ?: 0.0) + change).coerceIn(-3.0, 3.0)
        val kept = if (learned.size <= MAX_LEARNED) learned else learned.entries.sortedByDescending { abs(it.value) }.take(MAX_LEARNED).associate { it.key to it.value }
        return data.copy(learned = kept)
    }

    /** What to look for: [count] tags or pairs, drawn so that what you like more comes up more often. */
    fun ideas(count: Int, random: Random, allowed: (String) -> Boolean = { true }): List<TasteIdea> {
        val tags = (data.likedTags.keys + data.learned.keys.filter { !it.startsWith("@") })
            .filter { it !in TastePost.RATINGS && allowed(it) && ((data.likedTags[it] ?: 0) >= FEW || (data.learned[it] ?: 0.0) > 0.4) }
            .map { TasteIdea(listOf(it)) to tag(it) }
            .filter { it.second > 0.2 }
            .sortedByDescending { it.second }
            .take(60)
        // Two tags you like together, even when neither says much alone.
        val both = pairs.entries
            .filter { (pair, _) -> data.likedPairs.getValue("${pair.first}\n${pair.second}") >= FEW }
            .filter { (pair, _) -> tag(pair.first) > -0.2 && tag(pair.second) > -0.2 && allowed(pair.first) && allowed(pair.second) }
            .map { (pair, bonus) -> TasteIdea(listOf(pair.first, pair.second)) to (tag(pair.first) + tag(pair.second)) / 2 + bonus * 1.5 }
            .filter { it.second > 0.3 }
            .sortedByDescending { it.second }
            .take(60)
        // About half pairs, so the searches are about combinations too.
        val scale = if (both.isEmpty()) 1.0 else tags.sumOf { it.second * it.second } / both.sumOf { it.second * it.second }
        val pool = (tags.map { it.first to it.second * it.second } + both.map { it.first to it.second * it.second * scale }).toMutableList()
        val drawn = mutableListOf<TasteIdea>()
        while (drawn.size < count && pool.isNotEmpty()) {
            var roll = random.nextDouble() * pool.sumOf { it.second }
            val at = pool.indexOfFirst {
                roll -= it.second
                roll <= 0
            }.let { if (it < 0) pool.lastIndex else it }
            drawn += pool.removeAt(at).first
        }
        return drawn
    }

    /** The tags that most set apart what you chose: for showing what was learned. */
    fun mainDifference(a: TastePost, b: TastePost): List<String> = (a.tags - b.tags.toSet()).sortedByDescending { abs(tag(it)) }.take(2)

    /**
     * Two posts worth asking about: about equally good as far as the model knows, different from each other, and with
     * tags it knows little about.
     */
    fun question(pool: List<TastePost>, random: Random): Pair<TastePost, TastePost>? {
        if (pool.size < 2) return null
        return (0 until 40).mapNotNull {
            val a = pool.random(random)
            val b = pool.random(random)
            if (a.id == b.id || a.artist == b.artist) return@mapNotNull null
            val shared = a.tags.intersect(b.tags.toSet()).size.toDouble() / minOf(a.tags.size, b.tags.size).coerceAtLeast(1)
            val worth = -abs(score(a) - score(b)) * 0.5 + (novelty(a) + novelty(b)) * 0.5 - shared * 1.5 + random.nextDouble() * 0.5
            (a to b) to worth
        }.maxByOrNull { it.second }?.first ?: pool.shuffled(random).take(2).let { it[0] to it[1] }
    }

    companion object {
        private val FADE = listOf(1.0, 0.8, 0.6, 0.45, 0.35, 0.25, 0.15)
        private const val PASSING = 0.12

        /** Seen less often than this on your likes, it can be chance. */
        private const val FEW = 4
        private const val MAX_SEEN = 3000
        private const val MAX_LEARNED = 1500

        private fun key(a: String, b: String) = if (a < b) a to b else b to a

        /** Counts [posts] you liked. */
        fun count(posts: List<TastePost>): TasteData {
            val tags = posts.flatMap { it.tags }.groupingBy { it }.eachCount()
            val top = tags.entries.sortedByDescending { it.value }.take(80).map { it.key }.toSet()
            val pairs = HashMap<String, Int>()
            for (post in posts) {
                val known = post.tags.filter { it in top }.sorted()
                for (i in known.indices) for (j in i + 1 until known.size) "${known[i]}\n${known[j]}".let { pairs[it] = (pairs[it] ?: 0) + 1 }
            }
            fun <K> most(counts: Map<K, Int>, least: Int, max: Int) = counts.entries.filter { it.value >= least }.sortedByDescending { it.value }.take(max).associate { it.key to it.value }
            return TasteData(
                likedPosts = posts.size,
                likedTags = most(tags, 2, 600),
                likedPairs = most(pairs, 3, 400),
                likedArtists = most(posts.groupingBy { it.artist }.eachCount(), 1, 600),
            )
        }
    }
}

/**
 * Puts a page of Home together. [share] is how much of it is your taste instead of pixiv's picks, 0 to 1. [mine] are
 * finds for your taste, [theirs] pixiv's picks. What isn't used can be offered again for the next page.
 */
fun <T> TasteModel.mixHome(mine: List<T>, theirs: List<T>, share: Double, count: Int, random: Random, post: (T) -> TastePost): List<T> {
    if (share <= 0.0) return theirs
    class Candidate(val item: T, val post: TastePost, val score: Double)

    fun List<T>.judged() = map { item -> post(item).let { Candidate(item, it, score(it)) } }
    val own = mine.judged()
    // Pixiv's picks have to suit you too: the stronger your taste counts, the fewer get through.
    val all = theirs.judged().sortedByDescending { it.score }
    val passing = all.take((all.size * (1 - 0.7 * share)).roundToInt()).filter { it.score > -0.5 }

    val result = mutableListOf<Candidate>()
    val taken = HashSet<Int>()
    val tags = HashMap<String, Int>()
    val artists = HashMap<Int, Int>()
    fun add(c: Candidate) {
        result += c
        taken += c.post.id
        c.post.tags.forEach { tags[it] = (tags[it] ?: 0) + 1 }
        artists[c.post.artist] = (artists[c.post.artist] ?: 0) + 1
    }

    // One in ten is a surprise: mostly tags you've never met, but nothing you dislike. Only when there's room for pixiv's picks at all.
    val surprises = all.filter { it.score > -0.3 }.sortedByDescending { novelty(it.post) + random.nextDouble() * 0.5 }.take((count / 10).coerceAtLeast(1))

    /** The best ones, except that every post with the same tag or artist makes the next one count for less. */
    fun fill(from: List<Candidate>, amount: Int) {
        val pool = from.filter { it.post.id !in taken }.distinctBy { it.post.id }.map { it to random.nextDouble() * 0.8 }.toMutableList()
        repeat(amount) {
            val best = pool.maxByOrNull { (c, luck) ->
                val main = c.post.tags.sortedByDescending { tag(it) }.take(3)
                val repeated = main.sumOf { (tags[it] ?: 0) * tag(it).coerceAtLeast(0.3) } * 0.12
                c.score + luck - repeated - (artists[c.post.artist] ?: 0) * 1.5
            } ?: return
            pool.remove(best)
            add(best.first)
        }
    }

    surprises.forEach { add(it) }
    val fromMine = (count * share).roundToInt()
    fill(own, minOf(fromMine, count - result.size))
    fill(passing, count - result.size)
    // Not enough of one kind: the other fills the page.
    fill(own + all.filter { it.score > -0.5 }, count - result.size)
    return result.map { it.item }.shuffled(random)
}
