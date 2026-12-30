package top.kagg886.pmf.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.database.AppDatabase
import top.kagg886.pmf.backend.database.dao.BlackListItem
import top.kagg886.pmf.backend.database.dao.BlackListType
import top.kagg886.pmf.ui.route.main.tagspace.SpaceInterests

/**
 * Your block list (Settings > Filter, and Block in Space), read once and kept in memory so every screen can drop
 * blocked posts before showing even a thumbnail. R-18G posts are always hidden.
 */
object BlockList : KoinComponent {
    private val database by inject<AppDatabase>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Blocked tag names; also drives the list in Settings > EnjoyerPXV. */
    var tags by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Blocked artist ids. */
    var authors by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Posts you blocked one by one (hold a picture > Block this post); kept in Settings. */
    var posts by mutableStateOf(
        EnjoyerConfig.blockedPosts.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet(),
    )
        private set

    fun isPostBlocked(id: Int) = id in posts

    fun blockPost(id: Int) {
        posts = posts + id
        EnjoyerConfig.blockedPosts = posts.joinToString(",")
    }

    fun unblockPost(id: Int) {
        posts = posts - id
        EnjoyerConfig.blockedPosts = posts.joinToString(",")
    }

    fun blockAuthorLater(id: Int) {
        if (id.toString() in authors) return
        scope.launch {
            database.blacklistDAO().insert(BlackListItem(type = BlackListType.AUTHOR_ID, payload = id.toString()))
        }
    }

    private var started = false
    private val ready = CompletableDeferred<Unit>()

    /** Waits until the list has been read (only the very first screen ever has to). */
    suspend fun awaitReady() {
        start()
        ready.await()
    }

    /** Starts following the block list; called once when the app opens. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            database.blacklistDAO().allFlow().collect { items ->
                tags = items.filter { it.type == BlackListType.TAG_NAME }.map { it.payload }.toSet()
                authors = items.filter { it.type == BlackListType.AUTHOR_ID }.map { it.payload }.toSet()
                ready.complete(Unit)
            }
        }
        scope.launch { runCatching { SpaceInterests.migrateBlocked() } }
    }

    fun isTagBlocked(tag: String) = tag in tags

    /** True when the post must not be shown anywhere. */
    fun hides(illust: Illust): Boolean = illust.isR18G ||
        illust.id in posts ||
        illust.user.id.toString() in authors ||
        illust.tags.any { it.name in tags }

    suspend fun blockTag(tag: String) {
        database.blacklistDAO().insert(BlackListItem(tag))
    }

    fun unblockLater(tag: String) {
        scope.launch { unblockTag(tag) }
    }

    suspend fun unblockTag(tag: String) {
        database.blacklistDAO().deleteRule(BlackListType.TAG_NAME, tag)
    }
}

/** Leaves out posts that are blocked (or R-18G). */
fun List<Illust>.withoutBlocked() = filterNot { BlockList.hides(it) }
