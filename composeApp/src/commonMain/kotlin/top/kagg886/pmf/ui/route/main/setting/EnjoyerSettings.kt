package top.kagg886.pmf.ui.route.main.setting

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.alorma.compose.settings.ui.SettingsMenuLink
import com.alorma.compose.settings.ui.SettingsSlider
import com.alorma.compose.settings.ui.SettingsSwitch
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.pixiv.PixivMuteSync
import top.kagg886.pmf.ui.component.settings.SettingsGroup
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.Taste
import top.kagg886.pmf.util.translationServices

/** Look & layout: button colors and sizes, safety frames, left-handed layout. */
@Composable
fun EnjoyerLookSettings() {
    SettingsGroup(title = { Text("Buttons, frames and layout") }) {
        Text(
            "Changes apply the next time a screen opens.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        SwitchPref(
            "Left-handed layout",
            "Share, like and download on the left of the title and description",
            EnjoyerConfig.leftHanded,
        ) { EnjoyerConfig.leftHanded = it }
        // Marks on preview pictures only (never inside a post or the full-screen view).
        ChoicePref(
            "Rating mark on previews",
            listOf(
                "Corner ribbon" to EnjoyerConfig.MARKER_RIBBON,
                "Colored frame" to EnjoyerConfig.MARKER_FRAME,
                "None" to EnjoyerConfig.MARKER_NONE,
            ),
            EnjoyerConfig.ratingMarker,
        ) { EnjoyerConfig.ratingMarker = it }
        SwitchPref(
            "Play corner on animated posts",
            "A small blue corner with ▶ above the rating ribbon",
            EnjoyerConfig.animatedRibbon,
        ) { EnjoyerConfig.animatedRibbon = it }
        SliderPref("Ribbon size", "dp", 8..28, EnjoyerConfig.ribbonSize) {
            EnjoyerConfig.ribbonSize = it
        }
        SliderPref("Frame thickness", "px", 2..20, EnjoyerConfig.safetyFrameWidth) {
            EnjoyerConfig.safetyFrameWidth = it
        }
        SliderPref("Views / likes / download box width", "dp", 64..140, EnjoyerConfig.statsBoxWidth) {
            EnjoyerConfig.statsBoxWidth = it
        }
        SliderPref("Views / likes / download icon size", "dp", 18..44, EnjoyerConfig.statsIconSize) {
            EnjoyerConfig.statsIconSize = it
        }
        ColorPref("Share button color", PALETTE, EnjoyerConfig.shareColor) { EnjoyerConfig.shareColor = it }
        ColorPref("Like button color", PALETTE, EnjoyerConfig.likeColor) { EnjoyerConfig.likeColor = it }
        ColorPref("Download button color", PALETTE, EnjoyerConfig.downloadColor) { EnjoyerConfig.downloadColor = it }
        SliderPref("Tag table columns", "", 1..5, EnjoyerConfig.tagColumns) {
            EnjoyerConfig.tagColumns = it
        }
        ColorPref("Selected tag color", PALETTE, EnjoyerConfig.tagSelectedColor) {
            EnjoyerConfig.tagSelectedColor = it
        }
        ColorPref("\"Search by tag(s)\" button color", PALETTE, EnjoyerConfig.tagSearchButtonColor) {
            EnjoyerConfig.tagSearchButtonColor = it
        }
        SliderPref("\"Search by tag(s)\" button height", "dp", 36..80, EnjoyerConfig.tagSearchButtonHeight) {
            EnjoyerConfig.tagSearchButtonHeight = it
        }
    }
}

/** Browsing & gallery: how posts and the gallery behave, messages, Back. */
@Composable
fun EnjoyerBrowsingSettings() {
    SettingsGroup(title = { Text("Posts, gallery and navigation") }) {
        SwitchPref(
            "\"Find similar\" above the artist",
            "Off: at the very bottom",
            EnjoyerConfig.similarAboveAuthor,
        ) { EnjoyerConfig.similarAboveAuthor = it }
        SwitchPref("Tap anywhere to close the gallery", "Off: only taps outside the picture close it", EnjoyerConfig.galleryTapToClose) {
            EnjoyerConfig.galleryTapToClose = it
        }
        SwitchPref("Gallery opens zoomed to fill the screen", "Drag to see the rest. Off: opens showing the whole picture", EnjoyerConfig.galleryOpenFilled) {
            EnjoyerConfig.galleryOpenFilled = it
        }
        SliderPref("Message duration", "s", 1..5, EnjoyerConfig.messageMillis / 1000) {
            EnjoyerConfig.messageMillis = it * 1000
        }
        SwitchPref("Press Back twice to exit", "Off: one Back on the first screen exits", EnjoyerConfig.exitConfirm) {
            EnjoyerConfig.exitConfirm = it
        }
        SwitchPref(
            "Data saver",
            "Smallest pictures in posts and previews to save data and memory; full screen and downloads stay original",
            EnjoyerConfig.dataSaver,
        ) { EnjoyerConfig.dataSaver = it }
    }
}

/** Home & Space: what feeds them. */
@Composable
fun EnjoyerHomeSpaceSettings() {
    SettingsGroup(title = { Text("Home and Space") }) {
        SliderPref("Home: how much is your taste", "%", 0..100, EnjoyerConfig.homeTasteShare) { EnjoyerConfig.homeTasteShare = it }
        Text(
            "0% is only pixiv's picks, 100% only finds for your taste. The app learns it from all your likes, what you " +
                "open and save, and This or That. It stays on your phone. Pull Home down to see the change.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        SwitchPref("Don't repeat posts on Home", "Leaves out posts you've already scrolled past", EnjoyerConfig.homeSkipSeen) {
            EnjoyerConfig.homeSkipSeen = it
        }
        var forgetting by remember { mutableStateOf(false) }
        SettingsMenuLink(
            title = { Text("Start learning again") },
            subtitle = { Text("Forgets your This or That choices and what you opened. Your likes still count") },
            onClick = { forgetting = true },
        )
        if (forgetting) {
            AlertDialog(
                onDismissRequest = { forgetting = false },
                title = { Text("Start learning again?") },
                text = { Text("Your choices in This or That are forgotten. This can't be undone.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            Taste.forget()
                            forgetting = false
                        },
                    ) { Text("Forget") }
                },
                dismissButton = { TextButton(onClick = { forgetting = false }) { Text("Cancel") } },
            )
        }
        SliderPref("Space: lean towards your most-liked tags", "%", 0..100, EnjoyerConfig.favorMostLiked) { EnjoyerConfig.favorMostLiked = it }
        SliderPref("Space: tags per refresh", "", 5..30, EnjoyerConfig.spaceTagCount) { EnjoyerConfig.spaceTagCount = it }
    }
}

/** Downloads: the arrow on cards and hold-to-save. */
@Composable
fun EnjoyerDownloadSettings() {
    SettingsGroup(title = { Text("One-tap saving") }) {
        SwitchPref("Download arrow on picture cards", "One tap saves the original", EnjoyerConfig.cardSaveButton) {
            EnjoyerConfig.cardSaveButton = it
        }
        SliderPref("Download arrow size", "dp", 24..56, EnjoyerConfig.cardSaveButtonSize) {
            EnjoyerConfig.cardSaveButtonSize = it
        }
        ChoicePref(
            "Download arrow corner",
            listOf(
                "Bottom left" to EnjoyerConfig.CORNER_BOTTOM_START,
                "Bottom right" to EnjoyerConfig.CORNER_BOTTOM_END,
                "Top left" to EnjoyerConfig.CORNER_TOP_START,
                "Top right" to EnjoyerConfig.CORNER_TOP_END,
            ),
            EnjoyerConfig.cardSaveButtonCorner,
        ) { EnjoyerConfig.cardSaveButtonCorner = it }
        ColorPref("Download arrow color", listOf("Theme" to 0L) + PALETTE, EnjoyerConfig.cardSaveButtonColor) {
            EnjoyerConfig.cardSaveButtonColor = it
        }
        SwitchPref(
            "Hold a picture to save it",
            "Inside a post and in the full-screen view (holding a preview opens its menu)",
            EnjoyerConfig.longPressSave,
        ) { EnjoyerConfig.longPressSave = it }
    }
}

/** Blocking: blocked tags and importing your pixiv mute list. */
@Composable
fun EnjoyerBlockingSettings() {
    SettingsGroup(title = { Text("Blocked tags, artists and posts") }) {
        BlockedTags()
        BlockedPosts()
        SwitchPref(
            "Import my pixiv mute list",
            "Tags and users you muted on pixiv are added to the block list (once a day)",
            EnjoyerConfig.importPixivMutes,
        ) { EnjoyerConfig.importPixivMutes = it }
        val scope = rememberCoroutineScope()
        var status by remember { mutableStateOf<String?>(null) }
        SettingsMenuLink(
            title = { Text("Import pixiv mute list now") },
            subtitle = { Text(status ?: "Adds anything new; nothing you blocked here is removed") },
            onClick = {
                status = "Importing…"
                scope.launch {
                    status = runCatching { PixivMuteSync.sync(force = true) }.fold(
                        onSuccess = { (tags, users) -> "Added $tags tags and $users users" },
                        onFailure = { "Couldn't import: ${it.message ?: "unknown error"}" },
                    )
                }
            },
        )
    }
}

private val PALETTE = listOf(
    "Traffic red" to EnjoyerConfig.TRAFFIC_RED,
    "Traffic yellow" to EnjoyerConfig.TRAFFIC_YELLOW,
    "Traffic green" to EnjoyerConfig.TRAFFIC_GREEN,
    "Light blue" to EnjoyerConfig.LIGHT_BLUE,
    "Lime green" to EnjoyerConfig.LIME_GREEN,
    "Pixiv blue" to 0xFF0096FA,
    "Pink" to 0xFFFF9EC4,
    "Yellow" to 0xFFFFE066,
    "Orange" to 0xFFFFA94D,
    "Red" to 0xFFFF6B6B,
    "Purple" to 0xFFB197FC,
    "Teal" to 0xFF63E6BE,
    "Grey" to 0xFFADB5BD,
    "White" to 0xFFFFFFFF,
)

@Composable
private fun SwitchPref(title: String, subtitle: String, initial: Boolean, save: (Boolean) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    SettingsSwitch(
        state = value,
        title = { Text(title) },
        subtitle = { Text(subtitle) },
        onCheckedChange = {
            value = it
            save(it)
        },
    )
}

@Composable
private fun SliderPref(title: String, unit: String, range: IntRange, initial: Int, save: (Int) -> Unit) {
    var value by remember { mutableStateOf(initial.coerceIn(range)) }
    SettingsSlider(
        value = value.toFloat(),
        valueRange = range.first.toFloat()..range.last.toFloat(),
        onValueChange = {
            value = it.roundToInt()
            save(value)
        },
        title = { Text(title) },
        subtitle = { Text("$value$unit") },
    )
}

@Composable
private fun ChoicePref(title: String, options: List<Pair<String, Int>>, initial: Int, save: (Int) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var open by remember { mutableStateOf(false) }
    Box {
        SettingsMenuLink(
            title = { Text(title) },
            subtitle = { Text(options.firstOrNull { it.second == value }?.first ?: options.first().first) },
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((label, option) in options) {
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        value = option
                        save(option)
                        open = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPref(title: String, options: List<Pair<String, Long>>, initial: Long, save: (Long) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var open by remember { mutableStateOf(false) }
    SettingsMenuLink(
        title = { Text(title) },
        subtitle = { Text(options.firstOrNull { it.second == value }?.first ?: "Custom") },
        action = { Swatch(value, selected = false) },
        onClick = { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((_, color) in options) {
                        Swatch(
                            color,
                            selected = color == value,
                            modifier = Modifier.clickable {
                                value = color
                                save(color)
                                open = false
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun Swatch(color: Long, selected: Boolean, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (color == 0L) MaterialTheme.colorScheme.secondaryContainer else Color(color.toInt()))
            .border(if (selected) 3.dp else 1.dp, outline, CircleShape),
    )
}

/** Lists every blocked tag (from Space or the filter), each with an Unblock button. */
@Composable
private fun BlockedTags() {
    var open by remember { mutableStateOf(false) }
    val blocked = BlockList.tags.sorted()
    SettingsMenuLink(
        title = { Text("Blocked tags") },
        subtitle = { Text(if (blocked.isEmpty()) "None" else "${blocked.size} blocked, hidden everywhere. Tap to manage") },
        onClick = { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Blocked tags") },
            text = {
                if (blocked.isEmpty()) {
                    Text("No blocked tags.")
                } else {
                    LazyColumn {
                        items(blocked) { tag ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tag, modifier = Modifier.weight(1f))
                                TextButton(onClick = { BlockList.unblockLater(tag) }) { Text("Unblock") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        )
    }
}

/** Posts blocked one by one from their hold menu, each with an Unblock button. */
@Composable
private fun BlockedPosts() {
    var open by remember { mutableStateOf(false) }
    val blocked = BlockList.posts.sortedDescending()
    SettingsMenuLink(
        title = { Text("Blocked posts") },
        subtitle = { Text(if (blocked.isEmpty()) "None. Hold a preview > Block this post" else "${blocked.size} blocked. Tap to manage") },
        onClick = { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Blocked posts") },
            text = {
                if (blocked.isEmpty()) {
                    Text("No blocked posts.")
                } else {
                    LazyColumn {
                        items(blocked) { id ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Post $id", modifier = Modifier.weight(1f))
                                TextButton(onClick = { BlockList.unblockPost(id) }) { Text("Unblock") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        )
    }
}

/** Settings > Translation: which service translates, API keys, and text in pictures. */
@Composable
fun TranslationSettings() {
    SettingsGroup(title = { Text("Translation service") }) {
        ChoicePrefText(
            "Translate with",
            translationServices,
            EnjoyerConfig.translateService,
        ) { EnjoyerConfig.translateService = it }
        Text(
            "Your choice is tried first; if it fails or is busy, the others are tried in turn. " +
                "Automatic uses an AI or DeepL key when you've added one, otherwise the free services.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        TextPref(
            "Gemini AI API key",
            "Free from aistudio.google.com (API keys). Reads the whole page, so it follows the conversation",
            EnjoyerConfig.geminiKey,
            secret = true,
        ) { EnjoyerConfig.geminiKey = it }
        TextPref(
            "Gemini AI model",
            "auto picks the best free model that still has allowance left today",
            EnjoyerConfig.geminiModel,
        ) { EnjoyerConfig.geminiModel = it }
        TextPref(
            "DeepL API key",
            "Free from deepl.com (DeepL API Free, 500,000 characters a month)",
            EnjoyerConfig.deeplKey,
            secret = true,
        ) { EnjoyerConfig.deeplKey = it }
        SwitchPref(
            "Use the phone's own translator as a last resort",
            "Works offline after a one-time language download",
            EnjoyerConfig.usePhoneTranslator,
        ) { EnjoyerConfig.usePhoneTranslator = it }
    }
    SettingsGroup(title = { Text("Text in pictures") }) {
        SwitchPref(
            "Find text in pictures by itself",
            "Puts a light yellow box over Japanese, Korean and Chinese text (manga bubbles and the like)",
            EnjoyerConfig.autoPictureText,
        ) { EnjoyerConfig.autoPictureText = it }
        SwitchPref(
            "Show the English right away",
            "Off: tap a yellow box to translate it",
            EnjoyerConfig.pictureTextOpen,
        ) { EnjoyerConfig.pictureTextOpen = it }
        SwitchPref(
            "Leave sounds and moans untranslated",
            "They stay as drawn, without a box; inside a sentence, only the speech is translated",
            EnjoyerConfig.keepSounds,
        ) { EnjoyerConfig.keepSounds = it }
        SwitchPref(
            "Skip watermarks",
            "No box over \"don't repost\" notices, account names and web addresses",
            EnjoyerConfig.skipWatermarks,
        ) { EnjoyerConfig.skipWatermarks = it }
        ChoicePref(
            "Select text button corner",
            listOf(
                "Bottom right" to EnjoyerConfig.CORNER_BOTTOM_END,
                "Bottom left" to EnjoyerConfig.CORNER_BOTTOM_START,
                "Top right" to EnjoyerConfig.CORNER_TOP_END,
                "Top left" to EnjoyerConfig.CORNER_TOP_START,
            ),
            EnjoyerConfig.postSaveButtonCorner,
        ) { EnjoyerConfig.postSaveButtonCorner = it }
        Text(
            "Tip: tap the Select text button (dashed square) on a picture, then drag a box around any text; it's " +
                "read and translated when you let go.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

/** A choice between named options stored as text. */
@Composable
private fun ChoicePrefText(title: String, options: List<Pair<String, String>>, value: String, onChange: (String) -> Unit) {
    var current by remember { mutableStateOf(value) }
    var open by remember { mutableStateOf(false) }
    SettingsMenuLink(
        title = { Text(title) },
        subtitle = { Text(options.firstOrNull { it.first == current }?.second ?: current) },
        onClick = { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    for ((id, label) in options) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable {
                                current = id
                                onChange(id)
                                open = false
                            }.padding(vertical = 4.dp),
                        ) {
                            RadioButton(selected = current == id, onClick = null)
                            Text(label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        )
    }
}

/** A text setting edited in a pop-up; [secret] hides it like a password. */
@Composable
private fun TextPref(title: String, hint: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    var current by remember { mutableStateOf(value) }
    var open by remember { mutableStateOf(false) }
    SettingsMenuLink(
        title = { Text(title) },
        subtitle = {
            Text(
                when {
                    current.isBlank() -> hint
                    secret -> "Added (…${current.takeLast(4)})"
                    else -> current
                },
            )
        },
        onClick = { open = true },
    )
    if (open) {
        var draft by remember { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    Text(hint, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    current = draft.trim()
                    onChange(current)
                    open = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        )
    }
}
