package top.kagg886.pmf.util

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Translates [text] into English on the phone itself (nothing is sent to a server). Returns the text unchanged when
 * it is already English, or null when translation isn't possible here.
 */
expect suspend fun translateToEnglish(text: String): String?

/** Translations made while the app runs, so tapping Translate again is instant. */
private val translationCache = HashMap<String, String>()

/** Turns a Pixiv description (HTML) into plain text for translating. */
fun htmlToPlainText(html: String): String = html
    .replace(Regex("(?i)<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
    .trim()

/** A small "Translate" link; tapping it shows the English translation underneath, tapping again hides it. */
@Composable
fun TranslateButton(text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    val scope = rememberCoroutineScope()
    var shown by remember(text) { mutableStateOf(false) }
    var loading by remember(text) { mutableStateOf(false) }
    var result by remember(text) { mutableStateOf(translationCache[text]) }
    var failed by remember(text) { mutableStateOf(false) }

    Column(modifier) {
        Text(
            text = if (shown) "Hide translation" else "Translate",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable {
                shown = !shown
                if (shown && result == null && !loading) {
                    loading = true
                    failed = false
                    scope.launch {
                        val translated = runCatching { translateToEnglish(text) }.getOrNull()
                        if (translated == null) {
                            failed = true
                        } else {
                            translationCache[text] = translated
                            result = translated
                        }
                        loading = false
                    }
                }
            }.padding(vertical = 4.dp),
        )
        if (!shown) return@Column
        val box = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(8.dp)
        when {
            loading -> Column(box) {
                Text("Translating… (the first time can take a moment)", style = MaterialTheme.typography.labelSmall)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
            }

            failed -> Text("Couldn't translate. Check your connection and try again.", style = MaterialTheme.typography.labelSmall, modifier = box)

            else -> Text(result.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = box)
        }
    }
}
