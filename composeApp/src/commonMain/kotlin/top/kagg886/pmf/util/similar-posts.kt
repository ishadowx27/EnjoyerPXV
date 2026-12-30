package top.kagg886.pmf.util

import kotlin.math.ln

/** A tag and, when pixiv has one, its English name. */
class PostTag(val name: String, val english: String? = null)

/** What a post is about, taken from its tags, title and description; used to find and rank posts like it. */
class PostTopic(tags: List<PostTag>, title: String, description: String) {
    /** The tags that say something, in the artist's order (the first ones usually name the series and character). */
    val tags: List<PostTag> = (tags.filterNot { isGeneral(it.name) } + hashtags(description).map { PostTag(it) })
        .distinctBy { it.name }.take(12)

    /** Words worth searching for in other posts' titles and descriptions. */
    val words: List<String> = title.split(WORD_BREAK)
        .filter { it.length >= 2 && it.lowercase() !in PLAIN_TITLES && it.any { c -> c.isLetter() } && this.tags.none { t -> t.name == it } }
        .sortedByDescending { it.length }
        .distinct()

    private val titlePairs = pairs(title)
    private val descriptionPairs = pairs(description)

    /** How much each tag matters; the artist's order until [learn] knows more. */
    private var weights: Map<PostTag, Double> = this.tags.withIndex().associate { (i, tag) -> tag to order(i) }

    /** How special each tag is, 0 for one that's on everything to 1 for one that's rarely used. */
    private var special: Map<String, Double> = emptyMap()

    /** The tags that matter most, first. */
    val main: List<String> get() = weights.entries.sortedByDescending { it.value }.map { it.key.name }

    /**
     * Weighs the tags. [hours] is how long it takes until 30 new posts have a tag: minutes for "swimsuit", months for a
     * rare character. [related] are the tags of posts pixiv relates to this one: tags they share are what it's about.
     */
    fun learn(hours: Map<String, Double>, related: List<List<String>>) {
        special = hours.mapValues { (_, h) -> (ln(h + 1) / ln(24.0 * 365)).coerceIn(0.0, 1.0) }
        val known = tags.withIndex().associate { (i, tag) ->
            val share = if (related.isEmpty()) 0.0 else related.count { tag.name in it }.toDouble() / related.size
            tag to order(i) * (0.3 + (special[tag.name] ?: 0.4)) * (1 + share)
        }
        // Hardly any tags of its own: borrow the ones most related posts agree on.
        val borrowed = if (tags.size >= 2) {
            emptyMap()
        } else {
            related.flatten().groupingBy { it }.eachCount()
                .filter { (name, count) -> count >= 3 && count * 4 >= related.size && !isGeneral(name) && tags.none { it.name == name } }
                .entries.sortedByDescending { it.value }.take(3)
                .associate { (name, count) -> PostTag(name) to 0.4 * count / related.size }
        }
        weights = known + borrowed
    }

    /** Searches for posts sharing several of the main tags; a single tag only when it's special enough by itself. */
    fun searches(): List<String> {
        val m = main
        val together = listOf(listOf(0, 1, 2), listOf(0, 1), listOf(0, 2), listOf(1, 2), listOf(0, 3))
            .filter { it.last() < m.size }.map { it.joinToString(" ") { i -> m[i] } }
        val alone = m.take(4).filter { (special[it] ?: 0.0) >= 0.5 }.take(2)
        return (together + alone).ifEmpty { m.take(1) }.ifEmpty { words.take(1) }
    }

    /** How much of what matters about this post another post shares, 0 to 1. */
    fun closeness(otherTags: List<PostTag>, otherTitle: String, otherDescription: String): Double {
        // Measured against the five main tags, so a post with twenty tags isn't impossible to match.
        val whole = weights.values.sortedDescending().take(5).sum()
        val shared = weights.entries.sumOf { (tag, weight) ->
            when {
                otherTags.any { it.name.equals(tag.name, true) || (it.english != null && it.english.equals(tag.english, true)) } -> weight

                // 初音ミク and 初音ミク誕生祭: the same subject, written differently.
                tag.name.length >= 2 && otherTags.any { it.name.length >= 2 && (it.name in tag.name || tag.name in it.name) } -> weight / 2

                else -> 0.0
            }
        }
        val byTags = if (whole > 0) (shared / whole).coerceAtMost(1.0) else 0.0
        val byText = maxOf(overlap(titlePairs, pairs(otherTitle)) * 0.8, overlap(descriptionPairs, pairs(otherDescription)) * 0.7)
        return (maxOf(byTags, byText) + minOf(byTags, byText) * 0.3).coerceAtMost(1.0)
    }

    companion object {
        private val RATINGS = setOf("R-18", "R-18G", "R18", "R18G")
        private val POPULARITY = Regex("\\d+ ?users入り|\\d+(点|収蔵|bookmarks)")
        private val GENERAL = setOf(
            "オリジナル", "original", "イラスト", "illustration", "女の子", "女子", "少女", "男の子", "girl", "boy", "落書き", "らくがき", "doodle", "漫画",
            "manga", "comic", "創作", "練習", "模写", "デジタル", "fanart", "ファンアート", "二次創作", "art", "drawing", "sketch", "AI生成", "AIイラスト", "AI",
            "原创", "原創", "插画", "女孩子", "오리지널", "일러스트", "うごイラ", "gif", "アニメ", "anime", "なにこれかわいい", "かわいい", "尻神様", "魅惑の谷間",
        ).map { it.lowercase() }.toSet()
        private val PLAIN_TITLES = setOf(
            "無題", "untitled", "落書き", "らくがき", "log", "ログ", "まとめ", "wip", "sketch", "doodle", "commission", "依頼", "skeb", "rkgk", "練習",
            "no", "the", "and", "for", "with", "vol", "part", "その", "この", "無标题", "无题", "무제", "낙서", "ちゃん", "さん", "くん",
        )
        private val WORD_BREAK = Regex("[^\\p{L}\\p{N}ー]+")

        private fun order(i: Int) = (1.0 - i * 0.07).coerceAtLeast(0.4)

        private fun isGeneral(tag: String) = tag in RATINGS || tag.lowercase() in GENERAL || POPULARITY.containsMatchIn(tag)

        private fun hashtags(text: String) = Regex("[#＃]([\\p{L}\\p{N}_ー]{2,30})").findAll(text).map { it.groupValues[1] }.toList()

        /** Every two neighboring letters, a simple way to compare texts in any language. */
        private fun pairs(text: String): Set<String> = text.lowercase().replace(Regex("https?://\\S+"), "")
            .split(WORD_BREAK).flatMap { it.windowed(2) }.toSet()

        private fun overlap(a: Set<String>, b: Set<String>): Double = if (a.size < 2 || b.size < 2) 0.0 else 2.0 * a.count { it in b } / (a.size + b.size)
    }
}
