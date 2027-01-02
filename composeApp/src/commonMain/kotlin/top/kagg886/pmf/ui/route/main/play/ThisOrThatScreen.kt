package top.kagg886.pmf.ui.route.main.play

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.ui.component.ErrorPage
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.component.Loading
import top.kagg886.pmf.ui.route.main.detail.illust.IllustDetailRoute
import top.kagg886.pmf.ui.util.removeLastOrNullWorkaround
import top.kagg886.pmf.util.Taste

@Serializable
data object ThisOrThatRoute : NavKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThisOrThatScreen() {
    val model = koinViewModel<ThisOrThatViewModel>()
    val state by model.view.collectAsState()
    val taste by Taste.model.collectAsState()
    val stack = LocalNavBackStack.current

    // The next two are fetched while you look at these, so there's no waiting between choices.
    val context = LocalPlatformContext.current
    LaunchedEffect(state.next) {
        state.next?.toList()?.forEach { SingletonImageLoader.get(context).enqueue(ImageRequest.Builder(context).data(it.imageUrls.content).build()) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("This or That") },
                navigationIcon = {
                    IconButton(onClick = { stack.removeLastOrNullWorkaround() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Text("${taste.data.choices}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp))
                    HomeButton()
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val duel = state.duel
            when {
                duel != null -> AnimatedContent(duel, Modifier.weight(1f), contentKey = { it.first.id to it.second.id }) { (a, b) ->
                    // Side by side when there's width for it, otherwise one above the other.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val open = { post: Illust -> stack += IllustDetailRoute(0, listOf(post.id)) }
                        if (maxWidth > maxHeight) {
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Choice(a, Modifier.weight(1f).fillMaxHeight(), { model.choose(a) }, { open(a) })
                                Choice(b, Modifier.weight(1f).fillMaxHeight(), { model.choose(b) }, { open(b) })
                            }
                        } else {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Choice(a, Modifier.weight(1f).fillMaxWidth(), { model.choose(a) }, { open(a) })
                                Choice(b, Modifier.weight(1f).fillMaxWidth(), { model.choose(b) }, { open(b) })
                            }
                        }
                    }
                }

                state.loading -> Loading(Modifier.weight(1f).fillMaxWidth())

                else -> ErrorPage(modifier = Modifier.weight(1f), text = "Nothing to choose from right now. Tap to try again") { model.load() }
            }
            Text(
                text = state.lesson.ifEmpty { "Tap the one you like more. Hold one to open it." },
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = model::neither, enabled = duel != null, modifier = Modifier.weight(1f)) { Text("Neither") }
                OutlinedButton(onClick = model::both, enabled = duel != null, modifier = Modifier.weight(1f)) { Text("Both") }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Choice(post: Illust, modifier: Modifier, onChoose: () -> Unit, onOpen: () -> Unit) {
    Card(
        modifier.clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onChoose, onLongClick = onOpen, onClickLabel = "Choose this one", onLongClickLabel = "Open post"),
    ) {
        AsyncImage(
            model = post.imageUrls.content,
            contentDescription = post.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
