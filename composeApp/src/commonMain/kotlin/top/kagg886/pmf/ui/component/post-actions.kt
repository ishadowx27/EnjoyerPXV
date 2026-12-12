package top.kagg886.pmf.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import top.kagg886.pixko.module.illust.BookmarkVisibility
import top.kagg886.pixko.module.illust.Illust
import top.kagg886.pixko.module.illust.bookmarkIllust
import top.kagg886.pixko.module.illust.deleteBookmarkIllust
import top.kagg886.pmf.LocalNavBackStack
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.backend.pixiv.PixivConfig
import top.kagg886.pmf.ui.component.dialog.TagFavoriteDialog
import top.kagg886.pmf.ui.component.icon.ViewOff
import top.kagg886.pmf.ui.route.main.detail.author.AuthorRoute
import top.kagg886.pmf.ui.route.main.detail.illust.IllustDetailRoute
import top.kagg886.pmf.ui.util.notifyDislike
import top.kagg886.pmf.ui.util.notifyLike
import top.kagg886.pmf.util.BlockList

/**
 * What holding a preview picture shows: open the post, open the artist, like or unlike it, bookmark it with tags
 * (public or private), block the post, block the artist. Opening the post from here also helps anyone who can't
 * tap precisely; screen readers offer the same menu as "More options".
 */
@Composable
fun PostActionsDialog(illust: Illust, onDismiss: () -> Unit) {
    val stack = LocalNavBackStack.current
    val snack = LocalSnackBarHost.current
    val scope = rememberCoroutineScope()
    var tagDialog by remember { mutableStateOf(false) }
    if (tagDialog) {
        TagFavoriteDialog(
            tags = illust.tags,
            title = { Text("Bookmark with tags") },
            confirm = { tags, publicity ->
                val ok = runCatching {
                    PixivConfig.newAccountFromConfig().bookmarkIllust(illust.id.toLong()) {
                        visibility = publicity
                        this.tags = tags
                    }
                }.getOrDefault(false)
                if (ok) illust.notifyLike()
                tagDialog = false
                onDismiss()
                snack.showSnackbar(if (ok) "Bookmarked" else "Couldn't bookmark")
            },
            cancel = { tagDialog = false },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(illust.title.ifBlank { "Post ${illust.id}" }, maxLines = 2) },
        text = {
            Column {
                Action("Open post", Icons.AutoMirrored.Filled.ArrowForward) {
                    onDismiss()
                    stack += IllustDetailRoute(0, listOf(illust.id))
                }
                Action("Open artist: ${illust.user.name}", Icons.Default.Person) {
                    onDismiss()
                    stack += AuthorRoute(illust.user.id)
                }
                if (illust.isBookMarked) {
                    Action("Remove like", Icons.Default.FavoriteBorder) {
                        onDismiss()
                        scope.launch {
                            val ok = runCatching {
                                PixivConfig.newAccountFromConfig().deleteBookmarkIllust(illust.id.toLong())
                            }.getOrDefault(false)
                            if (ok) illust.notifyDislike()
                            snack.showSnackbar(if (ok) "Like removed" else "Couldn't remove the like")
                        }
                    }
                } else {
                    Action("Like", Icons.Default.Favorite) {
                        onDismiss()
                        scope.launch {
                            val ok = runCatching {
                                PixivConfig.newAccountFromConfig().bookmarkIllust(illust.id.toLong()) {
                                    visibility = BookmarkVisibility.PUBLIC
                                }
                            }.getOrDefault(false)
                            if (ok) illust.notifyLike()
                            snack.showSnackbar(if (ok) "Liked" else "Couldn't like")
                        }
                    }
                }
                Action("Bookmark with tags (public or private)", Icons.Default.Star) { tagDialog = true }
                Action("Block this post", ViewOff, danger = true) {
                    BlockList.blockPost(illust.id)
                    onDismiss()
                    scope.launch { snack.showSnackbar("Post blocked. Unblock it in Settings → Blocking & filters") }
                }
                Action("Block this artist", ViewOff, danger = true) {
                    BlockList.blockAuthorLater(illust.user.id)
                    onDismiss()
                    scope.launch {
                        snack.showSnackbar("${illust.user.name} blocked. Unblock in Settings → Blocking & filters")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun Action(label: String, icon: ImageVector, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    ListItem(
        headlineContent = { Text(label, color = color) },
        leadingContent = { Icon(icon, contentDescription = null, tint = color) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Small square preview picture; the smallest pixiv offers when Data saver is on. */
fun Illust.thumbnail(): String = if (EnjoyerConfig.dataSaver) {
    imageUrls.squareMedium ?: imageUrls.content
} else {
    imageUrls.content
}
