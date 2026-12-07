package top.kagg886.pmf.ui.route.main.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.mikepenz.aboutlibraries.Libs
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

    val lib = remember(libraries) {
        libraries ?: Libs(emptyList(), emptySet())
    }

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
            items(lib.libraries) {
                val uri = LocalUriHandler.current
                OutlinedCard(
                    Modifier.fillMaxWidth().padding(8.dp).clickable {
                        it.website?.let { u -> uri.openUri(u) }
                    },
                ) {
                    ListItem(
                        headlineContent = {
                            Text(it.name)
                        },
                        supportingContent = {
                            Text(
                                text = it.description?.ifBlank { "No Descriptions." } ?: "No Descriptions.",
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingContent = {
                            it.artifactVersion?.let { u -> Text(u) }
                        },
                    )
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    ) {
                        for (i in it.licenses) {
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(i.name)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
