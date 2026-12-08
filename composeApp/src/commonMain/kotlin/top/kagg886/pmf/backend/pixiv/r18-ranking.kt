package top.kagg886.pmf.backend.pixiv

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.RankCategory
import top.kagg886.pixko.module.illust.getRankIllust
import top.kagg886.pmf.backend.PlatformConfig
import top.kagg886.pmf.backend.PlatformEngine
import top.kagg886.pmf.util.pixivJson

/**
 * Pixiv's R-18 rankings, which the Pixiv library doesn't offer. Uses your normal login; Pixiv only returns works
 * when your account allows R-18 (pixiv.net > Settings > Viewing restrictions).
 */
object R18Ranking {
    @Serializable
    private class RankingPage(val illusts: List<Illust> = emptyList())

    // Same network setup as the rest of the app (timeouts, connection bypass, proxy).
    private val http = HttpClient(PlatformEngine) { PlatformConfig(this) }

    /** One page (30 works) of an R-18 ranking, e.g. "day_r18", "week_r18", "day_male_r18", "day_female_r18". */
    suspend fun page(mode: String, page: Int): List<Illust> {
        var response = request(mode, page)
        if (response.status != HttpStatusCode.OK) {
            // The login may have expired: a normal request makes the Pixiv library renew it, then try again.
            runCatching { PixivConfig.newAccountFromConfig().getRankIllust(RankCategory.DAY, 1) }
            response = request(mode, page)
        }
        check(response.status == HttpStatusCode.OK) { "Pixiv answered ${response.status}" }
        return pixivJson.decodeFromString(RankingPage.serializer(), response.bodyAsText()).illusts
    }

    private suspend fun request(mode: String, page: Int) = http.get("https://app-api.pixiv.net/v1/illust/ranking") {
        header("Authorization", "Bearer ${PixivConfig.accessToken}")
        header("Referer", "https://app-api.pixiv.net/")
        parameter("filter", "for_android")
        parameter("mode", mode)
        parameter("offset", (page - 1) * 30)
    }
}
