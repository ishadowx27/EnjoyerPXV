package top.kagg886.pmf.backend.pixiv

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import top.kagg886.pixko.module.illust.RankCategory
import top.kagg886.pixko.module.illust.getRankIllust
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.PlatformConfig
import top.kagg886.pmf.backend.PlatformEngine
import top.kagg886.pmf.backend.database.AppDatabase
import top.kagg886.pmf.backend.database.dao.BlackListItem
import top.kagg886.pmf.backend.database.dao.BlackListType
import top.kagg886.pmf.util.logger
import top.kagg886.pmf.util.pixivJson

/**
 * Copies the tags and users you muted on pixiv (pixiv.net > Settings > Mute) into the app's block list, so they're
 * hidden here too. Only adds: nothing you blocked in the app is removed. Runs at most once a day, or on demand.
 */
object PixivMuteSync : KoinComponent {
    private val database by inject<AppDatabase>()
    private val http by lazy { HttpClient(PlatformEngine) { PlatformConfig(this) } }

    /** Returns how many new tags and users were added. */
    suspend fun sync(force: Boolean = false): Pair<Int, Int> {
        val now = Clock.System.now().toEpochMilliseconds()
        if (!force && (!EnjoyerConfig.importPixivMutes || now - EnjoyerConfig.pixivMutesTime < DAY)) return 0 to 0
        if (PixivConfig.pixiv_user == null) return 0 to 0
        var response = request()
        if (response.status != HttpStatusCode.OK) {
            // The login may have expired: a normal request makes the Pixiv library renew it, then try again.
            runCatching { PixivConfig.newAccountFromConfig().getRankIllust(RankCategory.DAY, 1) }
            response = request()
        }
        check(response.status == HttpStatusCode.OK) { "pixiv answered ${response.status.value}" }
        val body = pixivJson.parseToJsonElement(response.bodyAsText()).jsonObject
        val tags = body["muted_tags"]?.jsonArray.orEmpty().mapNotNull {
            it.jsonObject["tag"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull
        }
        val users = body["muted_users"]?.jsonArray.orEmpty().mapNotNull {
            it.jsonObject["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
        }
        val dao = database.blacklistDAO()
        val existing = dao.allFlowOnce()
        val knownTags = existing.filter { it.type == BlackListType.TAG_NAME }.map { it.payload }.toSet()
        val knownUsers = existing.filter { it.type == BlackListType.AUTHOR_ID }.map { it.payload }.toSet()
        val newTags = tags.filter { it !in knownTags }.distinct()
        val newUsers = users.filter { it !in knownUsers }.distinct()
        newTags.forEach { dao.insert(BlackListItem(it)) }
        newUsers.forEach { dao.insert(BlackListItem(type = BlackListType.AUTHOR_ID, payload = it)) }
        EnjoyerConfig.pixivMutesTime = now
        logger.i("pixiv mutes imported: ${newTags.size} tags, ${newUsers.size} users")
        return newTags.size to newUsers.size
    }

    private suspend fun request() = http.get("https://app-api.pixiv.net/v1/mute/list") {
        header("Authorization", "Bearer ${PixivConfig.accessToken}")
        header("Referer", "https://app-api.pixiv.net/")
    }

    private const val DAY = 24 * 60 * 60 * 1000L
}
