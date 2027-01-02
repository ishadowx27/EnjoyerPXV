package top.kagg886.pmf.ui.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Several searches shown as one list, without doubles and in the right order across all of them. Each of [searches]
 * gives its results page by page, from page 1 until one is empty. [order] is the order they're sorted in; without one
 * they take turns.
 */
class MergedSearch<T : Any>(searches: List<suspend (page: Int) -> List<T>>, private val id: (T) -> Any, private val order: Comparator<T>? = null) {
    private class Lane<T>(val load: suspend (Int) -> List<T>) {
        var page = 0
        var taken = 0
        var done = false
        val waiting = ArrayDeque<T>()
    }

    private val lanes = searches.map { Lane(it) }
    private val seen = HashSet<Any>()

    /** The next [count] results, fewer when that's all there is. */
    suspend fun next(count: Int): List<T> {
        val results = mutableListOf<T>()
        while (results.size < count) {
            try {
                fill()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // What's already in order can be shown; the failed page is asked for again next time.
                if (results.isEmpty()) throw e
                break
            }
            val ready = lanes.filter { it.waiting.isNotEmpty() }
            if (ready.isEmpty()) break
            val lane = if (order == null) ready.minBy { it.taken } else ready.minWith { a, b -> order.compare(a.waiting.first(), b.waiting.first()) }
            lane.taken++
            val item = lane.waiting.removeFirst()
            if (seen.add(id(item))) results += item
        }
        return results
    }

    /** The next one in order is only known when every search that still has results has one waiting. */
    private suspend fun fill() {
        lanes.filter { !it.done && it.waiting.isEmpty() }.chunked(AT_ONCE).forEach { part ->
            val pages = coroutineScope { part.map { lane -> async { lane.load(lane.page + 1) } }.awaitAll() }
            part.forEachIndexed { i, lane ->
                lane.page++
                lane.waiting += pages[i]
                lane.done = pages[i].isEmpty() || lane.page >= LAST_PAGE
            }
        }
    }

    private companion object {
        const val AT_ONCE = 4

        /** Pixiv doesn't go further than 5000 results. */
        const val LAST_PAGE = 166
    }
}
