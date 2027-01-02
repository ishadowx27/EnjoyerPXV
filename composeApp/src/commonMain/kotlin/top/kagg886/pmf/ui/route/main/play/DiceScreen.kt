package top.kagg886.pmf.ui.route.main.play

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import coil3.compose.AsyncImage
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.RankCategory
import top.kagg886.pixko.module.illust.getRankIllust
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.ui.component.ErrorPage
import top.kagg886.pmf.ui.component.HomeButton
import top.kagg886.pmf.ui.component.Loading
import top.kagg886.pmf.ui.route.main.detail.illust.IllustDetailRoute
import top.kagg886.pmf.ui.util.removeLastOrNullWorkaround
import top.kagg886.pmf.util.BlockList
import top.kagg886.pmf.util.Taste
import top.kagg886.pmf.util.toTaste

@Serializable
data object DiceRoute : NavKey

sealed interface DiceState {
    data object Rolling : DiceState
    data object Nothing : DiceState

    /** [why]: the tags of yours it was found with, and its year. */
    data class Landed(val post: Illust, val why: String) : DiceState
}

/** One post at a time that should suit you, from any year since pixiv got going. */
class DiceViewModel : ViewModel() {
    private val client = PixivConfig.newAccountFromConfig()
    private val state = MutableStateFlow<DiceState>(DiceState.Rolling)
    val view = state.asStateFlow()
    private val shown = HashSet<Int>()
    private var work: Job? = null

    init {
        roll()
    }

    fun roll() {
        if (work?.isActive == true) return
        state.value = DiceState.Rolling
        work = viewModelScope.launch(Dispatchers.Default) {
            BlockList.awaitReady()
            state.value = land() ?: DiceState.Nothing
        }
    }

    private suspend fun land(): DiceState.Landed? {
        // A year can be empty for a tag, so a few are tried; after that any year will do.
        repeat(8) { i ->
            val idea = Taste.ideas(1).firstOrNull() ?: return@repeat
            val year = (Taste.FIRST_YEAR..Taste.thisYear()).random().takeIf { i < 6 }
            draw(Taste.find(client, idea, year = year).posts)?.let { return DiceState.Landed(it, "${names(it, idea.tags)}, ${yearOf(it)}") }
        }
        val popular = Taste.attempt { client.getRankIllust(RankCategory.entries.random(), Random.nextInt(1, 6)) }.orEmpty()
        return draw(popular)?.let { DiceState.Landed(it, "Popular right now") }
    }

    /** One of the ten that suit you best, so luck still has a say. */
    private fun draw(posts: List<Illust>): Illust? = posts
        .filter { it.id !in shown && !it.isBookMarked && Taste.canShow(it) }
        .sortedByDescending { Taste.model.value.score(it.toTaste()) }
        .take(10)
        .randomOrNull()
        ?.also { shown += it.id }

    private fun yearOf(post: Illust) = post.createTime.toLocalDateTime(TimeZone.currentSystemDefault()).year
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceScreen() {
    val model = koinViewModel<DiceViewModel>()
    val state by model.view.collectAsState()
    val stack = LocalNavBackStack.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dice") },
                navigationIcon = {
                    IconButton(onClick = { stack.removeLastOrNullWorkaround() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = { HomeButton() },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val landed = state as? DiceState.Landed
            val open = { if (landed != null) stack += IllustDetailRoute(0, listOf(landed.post.id)) }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (val now = state) {
                    DiceState.Rolling -> Loading()

                    DiceState.Nothing -> ErrorPage(text = "No luck this time. Tap to roll again") { model.roll() }

                    is DiceState.Landed -> Card(Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Open post", onClick = open)) {
                        AsyncImage(
                            model = now.post.imageUrls.content,
                            contentDescription = now.post.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            Text(landed?.post?.title.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = landed?.why.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = open, enabled = landed != null, modifier = Modifier.weight(1f)) { Text("Open") }
                Button(onClick = model::roll, enabled = state != DiceState.Rolling, modifier = Modifier.weight(1f)) { Text("Roll again") }
            }
        }
    }
}
