package top.kagg886.pmf.server

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/** A server's connections: at most three at a time, kept open for a minute so a gallery doesn't log in for every picture. */
internal class ServerPool private constructor(private val address: ServerAddress) {
    private class Idle(val connection: ServerConnection, val since: Long)

    private val slots = Semaphore(3, true)
    private val idle = ArrayDeque<Idle>()

    private fun takeIdle(): ServerConnection? = synchronized(idle) { idle.removeLastOrNull()?.connection }

    private fun giveBack(connection: ServerConnection) {
        synchronized(idle) { idle.addLast(Idle(connection, System.nanoTime())) }
        cleaner.schedule(::closeOld, KEEP_SECONDS + 1, TimeUnit.SECONDS)
    }

    private fun closeOld() {
        val old = synchronized(idle) {
            idle.filter { System.nanoTime() - it.since >= TimeUnit.SECONDS.toNanos(KEEP_SECONDS) }.also { idle.removeAll(it) }
        }
        old.forEach { runCatching { it.connection.close() } }
    }

    fun <T> use(run: (ServerConnection) -> T): T {
        slots.acquire()
        try {
            takeIdle()?.let { kept ->
                // A connection that waited may have been dropped by the server. If it fails, a new one gets a try.
                val result = runCatching { run(kept) }
                if (result.isSuccess) {
                    giveBack(kept)
                    return result.getOrThrow()
                }
                runCatching { kept.close() }
            }
            val fresh = connect(address)
            try {
                return run(fresh).also { giveBack(fresh) }
            } catch (e: Throwable) {
                runCatching { fresh.close() }
                throw e
            }
        } catch (e: Exception) {
            throw explain(e, address)
        } finally {
            slots.release()
        }
    }

    companion object {
        private const val KEEP_SECONDS = 60L
        private val pools = ConcurrentHashMap<ServerAddress, ServerPool>()
        private val cleaner = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "server-folders").apply { isDaemon = true }
        }

        fun of(address: ServerAddress): ServerPool = pools.getOrPut(address) { ServerPool(address) }
    }
}
