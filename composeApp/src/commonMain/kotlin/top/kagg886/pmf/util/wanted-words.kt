package top.kagg886.pmf.util

/** What a post has to have: any one of [options]. "male, elf" has two, a plain word just itself. */
class WantedChoice(val options: List<WantedWord>) {
    fun matches(text: String): Boolean = options.any { it.matches(text) }

    companion object {
        /** Reads [typed], in which commas separate the options. See [WantedWord.of]. */
        suspend fun of(typed: String, suggest: suspend (String) -> List<PostTag>, translate: suspend (String) -> String?): WantedChoice = WantedChoice(
            SearchWords.options(SearchWords.read(typed)).map { WantedWord.of(it, suggest, translate) },
        )

        /**
         * Searches that together cover [wanted]: one word from each, in every combination, with up to [ways] spellings.
         * Every option is in there at least once; beyond that there are no more than [ways].
         */
        fun searches(wanted: List<WantedChoice>, ways: Int): List<String> {
            fun combine(way: Int) = wanted.fold(listOf("")) { made, choice ->
                made.flatMap { start -> choice.options.map { "$start ${it.searches.getOrElse(way) { _ -> it.searches.first() }}".trim() } }
            }
            val first = combine(0).distinct().take(MOST)
            return (first + (1 until ways).flatMap { combine(it) }).distinct().take(maxOf(ways, first.size))
        }

        private const val MOST = 12
    }
}

/**
 * A word a post has to have in its tags, title or description. Pixiv is mostly written in Japanese, so [spellings] also
 * holds the word's Japanese forms, best one for searching first.
 */
class WantedWord(typed: String, spellings: List<String>, private val parts: List<WantedWord> = emptyList()) {
    /** What to search pixiv for. */
    val searches: List<String> = (
        spellings.filterNot { isLatin(it) } +
            listOfNotNull(parts.takeIf { it.isNotEmpty() }?.map { it.searches.first() }?.distinct()?.joinToString(" ")) +
            spellings.filter { isLatin(it) } + typed
        ).distinct().take(3)

    private val plain = (spellings + typed).filterNot { isLatin(it) }.map { fold(it) }.distinct()

    // Whole words only: "male" must not find "female".
    private val latin = (spellings + typed).filter { isLatin(it) }.distinctBy { it.lowercase() }
        .map { Regex("(?<![$LETTERS])${Regex.escape(it)}(e?s)?(?![$LETTERS])", RegexOption.IGNORE_CASE) }

    fun matches(text: String): Boolean {
        val folded = fold(text)
        return plain.any { it in folded } || latin.any { it.containsMatchIn(text) } ||
            (parts.isNotEmpty() && parts.all { it.matches(text) })
    }

    companion object {
        private const val LETTERS = "A-Za-z\\u00C0-\\u024F"

        // "For men", "dressed as a man": they name a gender without the picture showing it.
        private val MISLEADING = Regex("[男女]性向け?|[男女]向け|[男女]装|彼女")

        private val MALE = setOf("male", "man", "men", "boy", "guy", "男", "少年", "オス", "雄")
        private val FEMALE = setOf("female", "woman", "women", "girl", "lady", "女", "メス", "雌")

        private fun isLatin(text: String) = text.none { it.code > 0x24F }

        /** Hiragana and katakana count as the same. */
        private fun fold(text: String) = text.replace(MISLEADING, " ").lowercase()
            .map { if (it in '\u3041'..'\u3096') it + 0x60 else it }.joinToString("")

        /**
         * Works out what [typed] is called on pixiv. [suggest] gives pixiv's tags for a word, [translate] its Japanese
         * translation; either may fail and give nothing.
         */
        suspend fun of(typed: String, suggest: suspend (String) -> List<PostTag>, translate: suspend (String) -> String?): WantedWord {
            val word = typed.trim()
            val family = listOf(MALE, FEMALE).firstOrNull { word.lowercase().removeSuffix("s") in it || word.lowercase() in it }
            if (family != null) return WantedWord(word, family.toList().sortedBy { isLatin(it) })
            val same = suggest(word).filter { it.name.equals(word, true) || it.english.equals(word, true) || it.english.equals(word + "s", true) }
            val japanese = if (isLatin(word)) translate(word)?.trim()?.takeIf { it.isNotEmpty() && !isLatin(it) } else null
            val parts = word.split(' ', '\u3000').filter { it.isNotBlank() }
            return WantedWord(
                word,
                (same.take(3).map { it.name } + listOfNotNull(japanese)).distinct(),
                if (parts.size > 1) parts.map { of(it, suggest, translate) } else emptyList(),
            )
        }
    }
}
