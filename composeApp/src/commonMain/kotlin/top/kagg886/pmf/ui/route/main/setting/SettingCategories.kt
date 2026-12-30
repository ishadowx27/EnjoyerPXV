package top.kagg886.pmf.ui.route.main.setting

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.alorma.compose.settings.ui.SettingsMenuLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.backend.AppConfig
import top.kagg886.pmf.ui.component.FolderIcon
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.component.icon.DarkMode
import top.kagg886.pmf.ui.component.icon.Download
import top.kagg886.pmf.ui.component.icon.UpdateIcon
import top.kagg886.pmf.ui.component.icon.View
import top.kagg886.pmf.ui.component.icon.ViewOff
import top.kagg886.pmf.ui.component.settings.SettingsGroup
import top.kagg886.pmf.ui.route.main.about.AboutRoute
import top.kagg886.pmf.util.QuickSave
import top.kagg886.pmf.util.TranslateIcon
import top.kagg886.pmf.util.askForLocalNetwork
import top.kagg886.pmf.util.canInstallUpdates
import top.kagg886.pmf.util.folderLabel
import top.kagg886.pmf.util.localNetworkAllowed
import top.kagg886.pmf.util.openAppSettings
import top.kagg886.pmf.util.openInstallPermissionSettings

/** The settings categories, in the order they're listed. */
enum class SettingCategory(
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val content: (@Composable () -> Unit)?,
) {
    LOOK("Look & layout", "Theme, language, colors, sizes, rating ribbons, left-handed layout", DarkMode, {
        AppearanceSettings()
        EnjoyerLookSettings()
    }),
    BROWSING("Browsing & gallery", "Grid columns, opening posts and the gallery, Back, messages", View, {
        GallerySettings()
        EnjoyerBrowsingSettings()
    }),
    HOME_SPACE("Home & Space", "What Home and Space show you", Icons.Default.Home, {
        EnjoyerHomeSpaceSettings()
    }),
    DOWNLOADS("Downloads", "Save folders, one-tap saving, the download arrow", Download, {
        DownloadSettings()
        EnjoyerDownloadSettings()
    }),
    BLOCKING("Blocking & filters", "Blocked tags and users, your pixiv mute list, filters", ViewOff, {
        EnjoyerBlockingSettings()
        FilterSettings()
    }),
    HISTORY("History & lists", "Watch later, viewing and search history", Icons.Default.DateRange, {
        WatchLaterSettings()
        HistorySettings()
    }),
    NOVELS("Novels", "Reading options for novels", Icons.AutoMirrored.Filled.List, {
        NovelSettings()
    }),
    ACCOUNT("Account & connection", "Your login, network and proxy", Icons.Default.AccountCircle, {
        LoginSettings()
        NetworkSettings()
    }),
    PERMISSIONS("Permissions", "What EnjoyerPXV may do on your phone", Icons.Default.Lock, {
        PermissionsSettings()
    }),
    TRANSLATION("Translation", "Translation services, AI and DeepL keys, text in pictures", TranslateIcon, {
        TranslationSettings()
    }),
    UPDATES("Updates", "Checking for and installing new versions", UpdateIcon, {
        UpdateSettings()
    }),
    ABOUT("About & licenses", "Version and open-source licenses", Icons.Default.Info, null),
    ADVANCED("Advanced", "Rarely needed technical options", Icons.Default.Build, {
        AdvancedSettings()
    }),
}

/** Settings: a short list of categories; each opens its own screen. */
@Composable
fun SettingScreen() {
    val stack = LocalNavBackStack.current
    Column(Modifier.verticalScroll(rememberScrollState())) {
        for (category in SettingCategory.entries) {
            SettingsMenuLink(
                title = { Text(category.title) },
                subtitle = { Text(category.summary) },
                icon = { Icon(category.icon, contentDescription = null) },
                action = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                onClick = {
                    stack += if (category.content == null) AboutRoute else SettingCategoryRoute(category.name)
                },
            )
        }
    }
}

@Serializable
data class SettingCategoryRoute(val category: String) : NavKey

@Composable
fun SettingCategoryScreen(route: SettingCategoryRoute) {
    val stack = LocalNavBackStack.current
    val category = SettingCategory.entries.firstOrNull { it.name == route.category } ?: SettingCategory.LOOK
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category.title) },
                navigationIcon = {
                    IconButton(onClick = { stack.removeLastOrNull() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { HomeButton() },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            category.content?.invoke()
        }
    }
}

/** Permissions: what the app may do on the phone, each with its state and a button to change it. */
@Composable
private fun PermissionsSettings() {
    SettingsGroup(title = { Text("On this phone") }) {
        // Re-read the states every few seconds, so coming back from Android's settings shows the change.
        var tick by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(2_000)
                tick++
            }
        }
        val canInstall = remember(tick) { canInstallUpdates() }
        val folder = remember(tick) { AppConfig.quickSaveUri }
        SettingsMenuLink(
            title = { Text("Install updates") },
            subtitle = {
                Text(
                    if (canInstall) {
                        "Allowed: updates install from inside the app"
                    } else {
                        "Not allowed yet: tap to allow, so updates can install from inside the app"
                    },
                )
            },
            icon = { Icon(UpdateIcon, contentDescription = null) },
            onClick = { openInstallPermissionSettings() },
        )
        val scope = rememberCoroutineScope()
        var picking by remember { mutableStateOf(false) }
        SettingsMenuLink(
            title = { Text("Save folder") },
            subtitle = {
                Text(
                    if (folder.isNullOrBlank()) {
                        "No folder allowed yet: tap to pick the folder for one-tap saves"
                    } else {
                        "One-tap saves go to ${folderLabel(folder)}. Tap to pick another: this phone, another file app, or a server"
                    },
                )
            },
            icon = { Icon(Download, contentDescription = null) },
            onClick = {
                if (picking) return@SettingsMenuLink
                picking = true
                scope.launch {
                    runCatching { QuickSave.chooseFolder() }
                    picking = false
                    tick++
                }
            },
        )
        val network = remember(tick) { localNetworkAllowed }
        SettingsMenuLink(
            title = { Text("Devices on your network") },
            subtitle = {
                Text(if (network) "Allowed: pictures can be saved to a server at home" else "Not allowed yet: tap to allow, to save to a server at home")
            },
            icon = { Icon(FolderIcon, contentDescription = null) },
            onClick = {
                scope.launch {
                    if (!askForLocalNetwork()) openAppSettings()
                    tick++
                }
            },
        )
        Text(
            "Internet access is always on; the app can't work without it.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
