package top.kagg886.pmf.util

/**
 * What's typed in a search: a space means all of them, a comma means any of them.
 * "girl cat, dog" finds posts with girl and cat, and posts with dog.
 *
 * A search is kept as a list of words in which [OR] stands between the choices: girl, cat, [OR], dog.
 */
object SearchWords {
    const val OR = ","
    private val SPACES = Regex("\\s+")

    /** The commas of Japanese and Chinese keyboards count too. */
    fun tidy(text: String): String = text.replace(Regex("[，、､]"), OR)

    private fun join(options: List<List<String>>): List<String> = options.filter { it.isNotEmpty() }.distinct()
        .flatMapIndexed { i, words -> if (i == 0) words else listOf(OR) + words }

    /** Reads typed text. */
    fun read(text: String): List<String> = join(tidy(text).split(OR).map { part -> part.split(SPACES).filter { it.isNotEmpty() }.distinct() })

    /** The searches to run; a post found by any of them counts. Just one when there's no comma. */
    fun options(search: List<String>): List<String> {
        val options = mutableListOf(mutableListOf<String>())
        for (word in search) if (word == OR) options.add(mutableListOf()) else options.last().add(word)
        return options.filter { it.isNotEmpty() }.map { it.joinToString(" ") }.distinct()
    }

    /** Only the words, without what's between them. */
    fun words(search: List<String>): List<String> = search.filter { it != OR }

    /** The search as text, the way it can be typed. */
    fun show(search: List<String>): String = options(search).joinToString("$OR ")

    /** A search for posts with any of [tags]. */
    fun anyOf(tags: List<String>): List<String> = join(tags.map { listOf(it) })

    /** The search as chips for the search bar, where a chip with commas is one choice. */
    fun toChips(search: List<String>): List<String> = if (OR in search) listOf(show(search)) else search

    /** Every chip has to match, and a chip with commas matches when any of its parts does. */
    fun fromChips(chips: List<String>): List<String> {
        val choices = chips.map { chip -> options(read(chip)).map { it.split(SPACES) } }.filter { it.isNotEmpty() }
        if (choices.isEmpty()) return emptyList()
        val all = choices.fold(listOf(emptyList<String>())) { made, choice -> made.flatMap { start -> choice.map { start + it } } }
        return join(all.map { it.distinct() })
    }
}
