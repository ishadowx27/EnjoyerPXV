package top.kagg886.pmf.util

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlin.time.Clock
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.PlatformEngine

/**
 * Translates on the phone with Google ML Kit (the language pack downloads once). Returns the text unchanged when it
 * is already English, or null when this phone can't translate on its own.
 */
expect suspend fun translateOnDevice(text: String): String?

/** A plain connection (no Pixiv bypass settings, which only work for Pixiv's servers). */
private val translateHttp by lazy {
    HttpClient(PlatformEngine) {
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 15_000
        }
    }
}

/** One free translation service. */
private class Service(val name: String, val translate: suspend (String) -> String)

private fun JsonElement.firstString(): String = when (this) {
    is JsonArray -> first().firstString()
    else -> jsonPrimitive.content
}

private suspend fun getText(url: String, block: HttpRequestBuilder.() -> Unit = {}): String {
    val response = translateHttp.get(url, block)
    if (!response.status.isSuccess()) throw ServiceError(response.status.value)
    return response.bodyAsText()
}

private class ServiceError(val code: Int) : Exception("answered $code")

/** Every translation service, by id; the id is what Settings > Translation stores. */
val translationServices: List<Pair<String, String>> = listOf(
    "auto" to "Automatic (best available)",
    "google" to "Google",
    "yandex" to "Yandex",
    "lingva" to "Lingva (Google, open source)",
    "mymemory" to "MyMemory",
    "deepl" to "DeepL (free API key)",
    "gemini" to "Gemini AI (free API key)",
)

private val yandexId by lazy { (1..32).map { "0123456789abcdef".random() }.joinToString("") }

private val serviceById: Map<String, Service> = listOf(
    // Google, the address its Chrome extension uses.
    Service("google") { text ->
        val body = getText("https://clients5.google.com/translate_a/t") {
            parameter("client", "dict-chrome-ex")
            parameter("sl", "auto")
            parameter("tl", "en")
            parameter("q", text)
        }
        Json.parseToJsonElement(body).firstString()
    },
    // Google, the address its web widgets use.
    Service("google2") { text ->
        val body = getText("https://translate.googleapis.com/translate_a/single") {
            parameter("client", "gtx")
            parameter("sl", "auto")
            parameter("tl", "en")
            parameter("dt", "t")
            parameter("q", text)
        }
        // [[["translated","original",...],...],...]
        val parts = Json.parseToJsonElement(body).jsonArray[0] as JsonArray
        parts.joinToString("") { (it as JsonArray)[0].jsonPrimitive.content }
    },
    // Yandex, the address its Android app uses.
    Service("yandex") { text ->
        val response = translateHttp.submitForm(
            url = "https://translate.yandex.net/api/v1/tr.json/translate?id=$yandexId-0-0&srv=android",
            formParameters = parameters {
                append("lang", "en")
                append("text", text)
            },
        )
        if (!response.status.isSuccess()) throw ServiceError(response.status.value)
        Json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("text").jsonArray
            .joinToString("\n") { it.jsonPrimitive.content }
    },
    // Lingva, an open-source front end to Google Translate.
    Service("lingva") { text ->
        val body = getText("https://lingva.ml/api/v1/auto/en/${text.encodeURLPathPart()}")
        Json.parseToJsonElement(body).jsonObject.getValue("translation").jsonPrimitive.content
    },
    // MyMemory (short texts only).
    Service("mymemory") { text ->
        require(text.length <= 500) { "text too long" }
        val body = getText("https://api.mymemory.translated.net/get") {
            parameter("q", text)
            parameter("langpair", "autodetect|en")
        }
        val data = Json.parseToJsonElement(body).jsonObject
        data.getValue("responseData").jsonObject.getValue("translatedText").jsonPrimitive.content
    },
    // DeepL, with your own free API key (deepl.com/pro-api, "DeepL API Free").
    Service("deepl") { text ->
        val key = EnjoyerConfig.deeplKey.trim()
        require(key.isNotEmpty()) { "no API key" }
        val host = if (key.endsWith(":fx")) "api-free.deepl.com" else "api.deepl.com"
        val response = translateHttp.submitForm(
            url = "https://$host/v2/translate",
            formParameters = parameters {
                append("text", text)
                append("target_lang", "EN-US")
            },
        ) { header("Authorization", "DeepL-Auth-Key $key") }
        if (!response.status.isSuccess()) throw ServiceError(response.status.value)
        Json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("translations").jsonArray
            .joinToString("\n") { it.jsonObject.getValue("text").jsonPrimitive.content }
    },
    // Google's Gemini AI, with your own free API key (aistudio.google.com). Best with manga lines and slang.
    Service("gemini") { text ->
        val key = EnjoyerConfig.geminiKey.trim()
        require(key.isNotEmpty()) { "no API key" }
        val model = EnjoyerConfig.geminiModel.trim().ifEmpty { "gemini-2.5-flash" }
        val prompt = "Translate the following text into natural English. It may be manga or comic dialogue. " +
            "Keep the line breaks and blank lines exactly as they are. Reply with only the translation.\n\n$text"
        val body = buildJsonObject {
            putJsonArray("contents") {
                addJsonObject { putJsonArray("parts") { addJsonObject { put("text", prompt) } } }
            }
        }
        val response = translateHttp.post(
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent",
        ) {
            header("x-goog-api-key", key)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        if (!response.status.isSuccess()) throw ServiceError(response.status.value)
        Json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("candidates").jsonArray[0]
            .jsonObject.getValue("content").jsonObject.getValue("parts").jsonArray
            .joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
            .trim()
    },
).associateBy { it.name }

/** The order to try services in: your choice first, then the free ones (paid-key ones only when they have a key). */
private fun serviceOrder(): List<Service> {
    val free = listOf("google", "google2", "yandex", "lingva", "mymemory")
    val keyed = buildList {
        if (EnjoyerConfig.geminiKey.isNotBlank()) add("gemini")
        if (EnjoyerConfig.deeplKey.isNotBlank()) add("deepl")
    }
    val chosen = EnjoyerConfig.translateService
    val first = when (chosen) {
        "auto" -> keyed
        "google" -> listOf("google", "google2")
        else -> listOf(chosen)
    }
    return (first + keyed + free).distinct().mapNotNull { serviceById[it] }
}

/** When each service last said it was too busy. */
private val busyUntil = HashMap<String, Long>()

private fun now() = Clock.System.now().toEpochMilliseconds()

/**
 * Translates [text] into English: tries the service chosen in Settings > Translation first, then the others,
 * then the phone's own translator.
 * Throws with a readable reason when everything fails.
 */
suspend fun translateToEnglish(text: String): String {
    if (text.isBlank()) return text
    val problems = mutableListOf<String>()
    for (service in serviceOrder()) {
        if ((busyUntil[service.name] ?: 0L) > now()) {
            problems += "${service.name} busy"
            continue
        }
        val result = runCatching { service.translate(text) }
        result.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        val error = result.exceptionOrNull()
        if (error is ServiceError && error.code == 429) busyUntil[service.name] = now() + 5 * 60_000
        problems += "${service.name} ${error?.message ?: "gave no text"}"
    }
    if (EnjoyerConfig.usePhoneTranslator) {
        val device = runCatching { translateOnDevice(text) }
        device.getOrNull()?.let { return it }
        problems += "phone ${device.exceptionOrNull()?.message ?: "translator not available"}"
    }
    throw IllegalStateException(problems.joinToString("; "))
}

/** Translations made while the app runs, so switching back and forth is instant. */
private val translationCache = HashMap<String, String>()

/** Turns a Pixiv description (HTML) into plain text for translating. */
fun htmlToPlainText(html: String): String = html
    .replace(Regex("(?i)<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
    .trim()

/** Holds a text and its English translation; [text] is whichever is showing. */
class TranslationState(val original: String) {
    var translated by mutableStateOf<String?>(null)
    var showing by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    val isTranslated get() = showing && translated != null
    val text get() = if (isTranslated) translated!! else original

    suspend fun toggle() {
        error = null
        when {
            showing -> showing = false

            translated != null -> showing = true

            else -> {
                loading = true
                runCatching { translationCache[original] ?: translateToEnglish(original) }
                    .onSuccess {
                        translationCache[original] = it
                        translated = it
                        showing = true
                    }
                    .onFailure { error = it.message }
                loading = false
            }
        }
    }
}

@Composable
fun rememberTranslation(original: String) = remember(original) { TranslationState(original) }

/** The pill button: "Translate", then "Show original" once the text is translated; errors show underneath. */
@Composable
fun TranslateToggle(state: TranslationState, modifier: Modifier = Modifier) {
    if (state.original.isBlank()) return
    val scope = rememberCoroutineScope()
    Column(modifier) {
        FilledTonalButton(
            onClick = { scope.launch { state.toggle() } },
            enabled = !state.loading,
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp),
        ) {
            if (state.loading) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
                Icon(TranslateIcon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    state.loading -> "Translating…"
                    state.showing -> "Show original"
                    else -> "Translate"
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
        state.error?.let {
            Text(
                "Couldn't translate: $it",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Shows [original] or, after tapping Translate, its English translation in the same place. */
@Composable
fun TranslatableText(
    original: String,
    modifier: Modifier = Modifier,
    content: @Composable (text: String) -> Unit,
) {
    val state = rememberTranslation(original)
    Column(modifier.animateContentSize()) {
        content(state.text)
        Spacer(Modifier.height(6.dp))
        TranslateToggle(state)
    }
}

/** The usual "文A" translate symbol. */
val TranslateIcon: ImageVector by lazy {
    ImageVector.Builder("Translate", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12.87f, 15.07f)
            lineToRelative(-2.54f, -2.51f)
            lineToRelative(0.03f, -0.03f)
            curveToRelative(1.74f, -1.94f, 2.98f, -4.17f, 3.71f, -6.53f)
            horizontalLineTo(17f)
            verticalLineTo(4f)
            horizontalLineToRelative(-7f)
            verticalLineTo(2f)
            horizontalLineTo(8f)
            verticalLineToRelative(2f)
            horizontalLineTo(1f)
            verticalLineToRelative(1.99f)
            horizontalLineToRelative(11.17f)
            curveTo(11.5f, 7.92f, 10.44f, 9.75f, 9f, 11.35f)
            curveTo(8.07f, 10.32f, 7.3f, 9.19f, 6.69f, 8f)
            horizontalLineToRelative(-2f)
            curveToRelative(0.73f, 1.63f, 1.73f, 3.17f, 2.98f, 4.56f)
            lineToRelative(-5.09f, 5.02f)
            lineTo(4f, 19f)
            lineToRelative(5f, -5f)
            lineToRelative(3.11f, 3.11f)
            lineToRelative(0.76f, -2.04f)
            close()
            moveTo(18.5f, 10f)
            horizontalLineToRelative(-2f)
            lineTo(12f, 22f)
            horizontalLineToRelative(2f)
            lineToRelative(1.12f, -3f)
            horizontalLineToRelative(4.75f)
            lineTo(21f, 22f)
            horizontalLineToRelative(2f)
            lineToRelative(-4.5f, -12f)
            close()
            moveTo(15.88f, 17f)
            lineToRelative(1.62f, -4.33f)
            lineTo(19.12f, 17f)
            horizontalLineToRelative(-3.24f)
            close()
        }
    }.build()
}
