package top.kagg886.pmf.util

import kotlin.math.ln

/** What a post is about, taken from its tags, title and description; used to find and rank posts like it. */
class PostTopic(tags: List<String>, title: String, description: String) {
    /** The tags that say something, in the artist's order (the first ones usually name the series and character). */
    val tags: List<String> = (tags.filterNot { isGeneral(it) } + hashtags(description)).distinct()

    /** Tags every other post has too; only used when there's nothing better. */
    val generalTags: List<String> = tags.filter { isGeneral(it) && it !in RATINGS && !POPULARITY.containsMatchIn(it) }

    /** Words worth searching for in other posts' titles and descriptions. */
    val words: List<String> = title.split(WORD_BREAK)
        .filter { it.length >= 2 && it.lowercase() !in PLAIN_TITLES && it.any { c -> c.isLetter() } && it !in this.tags }
        .sortedByDescending { it.length }
        .distinct()

    private val titlePairs = pairs(title)
    private val descriptionPairs = pairs(description)

    /**
     * How alike another post is, 0 for not at all. Shared tags count most, the first ones above the rest; then a
     * similar title and description; popular posts win ties.
     */
    fun likeness(otherTags: List<String>, otherTitle: String, otherDescription: String, likes: Int): Double {
        var shared = 0.0
        var possible = 0.0
        tags.forEachIndexed { i, tag ->
            val weight = (1.0 - i * 0.08).coerceAtLeast(0.4)
            possible += weight
            shared += when {
                tag in otherTags -> weight

                // 初音ミク and 初音ミク誕生祭: the same subject, written differently.
                tag.length >= 2 && otherTags.any { it.length >= 2 && (it in tag || tag in it) } -> weight / 2

                else -> 0.0
            }
        }
        val title = overlap(titlePairs, pairs(otherTitle))
        val description = overlap(descriptionPairs, pairs(otherDescription))
        val general = generalTags.count { it in otherTags } * 0.1
        if (shared == 0.0 && title < 0.15 && description < 0.15 && general == 0.0) return 0.0
        return (if (possible > 0) shared / possible * 10 else 0.0) + title * 4 + description * 2 + general + ln(likes + 1.0) * 0.12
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

        private fun isGeneral(tag: String) = tag in RATINGS || tag.lowercase() in GENERAL || POPULARITY.containsMatchIn(tag)

        private fun hashtags(text: String) = Regex("[#＃]([\\p{L}\\p{N}_ー]{2,30})").findAll(text).map { it.groupValues[1] }.toList()

        /** Every two neighboring letters, a simple way to compare texts in any language. */
        private fun pairs(text: String): Set<String> = text.lowercase().replace(Regex("https?://\\S+"), "")
            .split(WORD_BREAK).flatMap { it.windowed(2) }.toSet()

        private fun overlap(a: Set<String>, b: Set<String>): Double = if (a.size < 2 || b.size < 2) 0.0 else 2.0 * a.count { it in b } / (a.size + b.size)
    }
}
