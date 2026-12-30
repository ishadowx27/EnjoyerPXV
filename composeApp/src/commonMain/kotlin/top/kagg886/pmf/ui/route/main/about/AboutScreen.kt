package top.kagg886.pmf.ui.route.main.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.License
import com.mikepenz.aboutlibraries.ui.compose.produceLibraries
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.painterResource
import top.kagg886.pmf.BuildConfig
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.component.collapsable.v3.CollapsableTopAppBarScaffold
import top.kagg886.pmf.ui.component.icon.Github
import top.kagg886.pmf.ui.util.removeLastOrNullWorkaround
import top.kagg886.pmf.util.stringResource

@Serializable
data object AboutRoute : NavKey

@Composable
fun AboutScreen() {
    val libraries by produceLibraries {
        Res.readBytes("files/aboutlibraries.json").decodeToString()
    }

    val credits = remember(libraries) { libraries?.let(::creditsOf).orEmpty() }

    CollapsableTopAppBarScaffold(
        modifier = Modifier.fillMaxSize(),
        background = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedCard(
                    it.fillMaxWidth(0.9f)
                        .padding(top = TopAppBarDefaults.MediumAppBarCollapsedHeight + 16.dp)
                        .align(Alignment.CenterHorizontally),
                ) {
                    Spacer(Modifier.height(16.dp))
                    Image(
                        painter = painterResource(Res.drawable.enjoyerpxv_logo),
                        contentDescription = null,
                        modifier = Modifier.size(96.dp).align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = BuildConfig.APP_NAME,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "${BuildConfig.APP_VERSION_NAME} | ${BuildConfig.APP_VERSION_CODE}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ListItemDefaults.colors().supportingTextColor,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.align(Alignment.CenterHorizontally)) {
                        val uri = LocalUriHandler.current
                        IconButton(
                            onClick = {
                                uri.openUri("https://github.com/ishadowx27/EnjoyerPXV")
                            },
                        ) {
                            Icon(imageVector = Github, contentDescription = null)
                        }
                        IconButton(
                            onClick = {
                                uri.openUri("https://github.com/ishadowx27/EnjoyerPXV/releases")
                            },
                        ) {
                            Icon(imageVector = Icons.Default.Home, contentDescription = null)
                        }
                    }
                }
            }
        },
        title = {
            Text(stringResource(Res.string.open_source))
        },
        navigationIcon = {
            val stack = LocalNavBackStack.current
            IconButton(
                onClick = { stack.removeLastOrNullWorkaround() },
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
        },
    ) { modifier ->
        val state = rememberLazyListState()
        LazyColumn(modifier.fillMaxWidth().fixComposeListScrollToTopBug(state), state = state) {
            // Legal notice the GPL license requires, at the top of the open-source licenses list.
            item(key = "license_notice") {
                val uri = LocalUriHandler.current
                OutlinedCard(
                    Modifier.fillMaxWidth().padding(8.dp).clickable {
                        uri.openUri("https://github.com/ishadowx27/EnjoyerPXV/blob/master/NOTICE")
                    },
                ) {
                    Text(
                        "${BuildConfig.APP_NAME} is free software under the GNU GPL v3.0, with no warranty. " +
                            "It is a modified version of Pixiv-MultiPlatform (GPL v3.0). Tap for details.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            items(credits) { credit ->
                val uri = LocalUriHandler.current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .clickable(enabled = credit.website != null) { credit.website?.let { uri.openUri(it) } }
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = credit.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    for (license in credit.licenses) {
                        Text(
                            text = license.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable(enabled = license.url != null) { license.url?.let { uri.openUri(it) } }
                                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

/** One line of the list: a library, or several by the same makers under the same license. */
private class Credit(val name: String, val website: String?, val licenses: List<License>)

/** Libraries made of many parts, by the start of their ID; they'd fill the list otherwise. The first match counts. */
private val FAMILIES = listOf(
    "androidx." to ("Android Jetpack" to "https://developer.android.com/jetpack"),
    "org.jetbrains.compose" to ("Compose Multiplatform" to "https://github.com/JetBrains/compose-multiplatform"),
    "org.jetbrains.androidx" to ("Compose Multiplatform" to "https://github.com/JetBrains/compose-multiplatform"),
    "org.jetbrains.kotlin" to ("Kotlin" to "https://github.com/JetBrains/kotlin"),
    "com.google.mlkit" to ("Google ML Kit" to "https://developers.google.com/ml-kit"),
    "com.google.android.gms:play-services-mlkit" to ("Google ML Kit" to "https://developers.google.com/ml-kit"),
    "com.google.android.gms" to ("Google Play services" to "https://developers.google.com/android"),
    "com.google.android.odml" to ("Google Play services" to "https://developers.google.com/android"),
    "com.google.android.datatransport" to ("Firebase" to "https://github.com/firebase/firebase-android-sdk"),
    "com.google.firebase" to ("Firebase" to "https://github.com/firebase/firebase-android-sdk"),
    "com.squareup.okhttp3" to ("OkHttp" to "https://github.com/square/okhttp"),
    "com.squareup.okio" to ("Okio" to "https://github.com/square/okio"),
    "commons-" to ("Apache Commons" to "https://commons.apache.org"),
    "org.apache.commons" to ("Apache Commons" to "https://commons.apache.org"),
    "io.coil-kt" to ("Coil" to "https://github.com/coil-kt/coil"),
    "io.ktor" to ("Ktor" to "https://github.com/ktorio/ktor"),
    "me.saket.telephoto" to ("Telephoto" to "https://github.com/saket/telephoto"),
    "org.orbit-mvi" to ("Orbit" to "https://github.com/orbit-mvi/orbit-mvi"),
    "org.slf4j" to ("SLF4J" to "https://www.slf4j.org"),
)

private fun creditsOf(libs: Libs): List<Credit> = libs.libraries
    .map { library ->
        val (name, website) = FAMILIES.firstOrNull { (start, _) -> library.uniqueId.startsWith(start) }?.second
            ?: (library.name to library.website)
        Credit(name, website, library.licenses.sortedBy { it.name })
    }
    .distinctBy { credit -> credit.name to credit.licenses.map { it.name } }
    .sortedBy { it.name.lowercase() }
