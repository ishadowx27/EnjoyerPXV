package top.kagg886.pmf.ui.route.main.detail.illust

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.backend.PlatformEngine
import top.kagg886.pmf.ui.route.login.v2.defaultPlatformConfig
import top.kagg886.wvbridge.LoadingState
import top.kagg886.wvbridge.WebView
import top.kagg886.wvbridge.config.WebViewConfig
import top.kagg886.wvbridge.rememberWebViewController

/** The post's page on pixiv.net, opened inside the app, where pixiv's own tag editor lets you add tags. */
@Serializable
data class TagEditRoute(val illustId: Int) : NavKey

private val tagHttp by lazy {
    HttpClient(PlatformEngine) {
        install(HttpTimeout) {
            requestTimeoutMillis = 10_000
            connectTimeoutMillis = 10_000
        }
    }
}

/**
 * Whether the artist lets other people add tags to [illustId]: false when the artist locked the tags, true when
 * they're open, null when pixiv didn't say (the Add tag button is still shown then).
 */
suspend fun tagsOpenForEditing(illustId: Int): Boolean? = runCatching {
    val body = tagHttp.get("https://www.pixiv.net/ajax/illust/$illustId") {
        header("Referer", "https://www.pixiv.net/")
    }.bodyAsText()
    val locked = Json.parseToJsonElement(body).jsonObject["body"]?.jsonObject?.get("tags")?.jsonObject
        ?.get("isLocked")?.jsonPrimitive?.booleanOrNull
    locked?.not()
}.getOrNull()

@Composable
fun TagEditScreen(route: TagEditRoute) {
    val stack = LocalNavBackStack.current
    val controller = rememberWebViewController(
        url = "https://www.pixiv.net/artworks/${route.illustId}",
        config = WebViewConfig(
            // pixiv's full site, which has the tag editor.
            userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.7727.56 Safari/537.36",
            platform = defaultPlatformConfig(),
        ),
    )
    val progress by remember {
        derivedStateOf { (controller.loadingState as? LoadingState.Loading)?.progress ?: -1f }
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Add tags") },
            navigationIcon = {
                IconButton(onClick = { stack.removeLastOrNull() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
        )
        Text(
            "Tap the pencil next to the tags to add one. If pixiv asks you to log in, use the same account. " +
                "New tags appear in EnjoyerPXV the next time the post loads.",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (progress in 0.0f..<1.0f) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
        WebView(controller = controller, modifier = Modifier.fillMaxSize())
    }
}
