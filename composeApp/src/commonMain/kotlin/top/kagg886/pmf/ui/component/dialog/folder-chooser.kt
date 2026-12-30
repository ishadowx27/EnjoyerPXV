package top.kagg886.pmf.ui.component.dialog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.kagg886.pmf.ui.component.FolderIcon
import top.kagg886.pmf.util.FolderChooser
import top.kagg886.pmf.util.SavedServer
import top.kagg886.pmf.util.SavedServers
import top.kagg886.pmf.util.ServerFolders
import top.kagg886.pmf.util.ServerKind
import top.kagg886.pmf.util.askForLocalNetwork
import top.kagg886.pmf.util.browseServer
import top.kagg886.pmf.util.checkServerFolder
import top.kagg886.pmf.util.makeServerFolder
import top.kagg886.pmf.util.otherFolderApps
import top.kagg886.pmf.util.sealPassword

private sealed interface Step {
    /** Phone, another app, or one of your servers. */
    data object Start : Step

    /** A server's address and login; [server] is the one being changed. */
    data class Login(val server: SavedServer?) : Step

    /** Walking through a server's folders. */
    data class Browse(val server: SavedServer, val at: ServerFolders) : Step
}

/** Something that takes a moment, one at a time, with what went wrong in words. */
private class Work(private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)

    fun run(job: suspend () -> Unit) {
        if (busy) return
        busy = true
        problem = null
        scope.launch {
            try {
                job()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem = e.message ?: "Something went wrong"
            } finally {
                busy = false
            }
        }
    }
}

/** Asks where pictures should be saved. Shown whenever [FolderChooser.choose] is waiting for an answer. */
@Composable
fun FolderChooserDialog() {
    if (!FolderChooser.isOpen) return
    var step by remember { mutableStateOf<Step>(Step.Start) }
    val scope = rememberCoroutineScope()
    val work = remember { Work(scope) }
    val go = { next: Step ->
        work.problem = null
        step = next
    }
    when (val now = step) {
        Step.Start -> StartStep(work, go)
        is Step.Login -> LoginStep(now.server, work, go)
        is Step.Browse -> BrowseStep(now, work, go)
    }
}

/** A dialog's content that scrolls, with what's going on (or went wrong) always in view below it. */
@Composable
private fun WithState(work: Work, spacing: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
        WorkState(work)
    }
}

@Composable
private fun WorkState(work: Work) {
    if (work.busy) CircularProgressIndicator(Modifier.padding(8.dp).size(24.dp))
    work.problem?.let {
        Text(
            text = it,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun Choice(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        actions()
    }
}

@Composable
private fun StartStep(work: Work, go: (Step) -> Unit) {
    var removing by remember { mutableStateOf<SavedServer?>(null) }
    val otherApps = remember { otherFolderApps }
    AlertDialog(
        onDismissRequest = FolderChooser::cancel,
        title = { Text("Where should pictures go?") },
        text = {
            WithState(work) {
                Choice(Icons.Default.Phone, "This phone", "A folder on the phone or its memory card", FolderChooser::onPhone)
                if (otherApps) {
                    Choice(Icons.Default.Share, "Another file app", "Pick the folder with a file app you've installed", FolderChooser::withOtherApp)
                }
                for (server in SavedServers.all) {
                    Choice(
                        icon = FolderIcon,
                        title = server.name,
                        subtitle = "${server.kind.title} · ${server.host}",
                        onClick = {
                            work.run {
                                check(askForLocalNetwork()) { NOT_ALLOWED }
                                go(Step.Browse(server, browseServer(server, null)))
                            }
                        },
                    ) {
                        IconButton(onClick = { go(Step.Login(server)) }) { Icon(Icons.Default.Edit, contentDescription = "Change ${server.name}") }
                        IconButton(onClick = { removing = server }) { Icon(Icons.Default.Delete, contentDescription = "Remove ${server.name}") }
                    }
                }
                Choice(Icons.Default.Add, "Add a server", "SMB, SFTP (SSH) or FTP", { go(Step.Login(null)) })
            }
        },
        confirmButton = { TextButton(onClick = FolderChooser::cancel) { Text("Cancel") } },
    )
    removing?.let { server ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${server.name}?") },
            text = { Text("The app forgets its address and password. Pictures already on the server stay there.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        SavedServers.remove(server)
                        removing = null
                    },
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}

private const val NOT_ALLOWED = "The app needs Android's permission to reach devices on your network. You can allow it in Settings > Permissions"

/** Pulls apart what can be typed or pasted as an address: 192.168.1.10, nas:2222, smb://nas/photos, \\nas\photos. */
private fun splitAddress(typed: String): Triple<String, Int?, String> {
    val plain = typed.trim().replace('\\', '/').substringAfter("://").trimStart('/').substringAfterLast('@')
    val host = plain.substringBefore('/')
    return Triple(host.substringBefore(':'), host.substringAfter(':', "").toIntOrNull(), plain.substringAfter('/', "").trim('/'))
}

@Composable
private fun LoginStep(server: SavedServer?, work: Work, go: (Step) -> Unit) {
    var kind by remember { mutableStateOf(server?.kind ?: ServerKind.SMB) }
    var address by remember {
        mutableStateOf(server?.let { if (it.port == it.kind.port) it.host else "${it.host}:${it.port}" }.orEmpty())
    }
    var user by remember { mutableStateOf(server?.user.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(server?.name.orEmpty()) }
    val connect = {
        val (host, port, path) = splitAddress(address)
        work.run {
            check(askForLocalNetwork()) { NOT_ALLOWED }
            val entered = SavedServer(
                id = server?.id ?: SavedServer(name = "", kind = kind, host = "", port = 0, user = "", sealedPassword = "").id,
                name = name.trim().ifEmpty { host },
                kind = kind,
                host = host,
                port = port ?: kind.port,
                user = user.trim(),
                // Left empty while changing a server: the password stays as it was.
                sealedPassword = if (password.isEmpty() && server != null) server.sealedPassword else sealPassword(password),
            )
            val folders = browseServer(entered, path.ifEmpty { null })
            val known = entered.copy(hostKey = folders.hostKey)
            SavedServers.save(known)
            go(Step.Browse(known, folders))
        }
    }
    AlertDialog(
        onDismissRequest = { go(Step.Start) },
        title = { Text(if (server == null) "Add a server" else "Change ${server.name}") },
        text = {
            WithState(work, spacing = 8.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (choice in ServerKind.entries) {
                        FilterChip(selected = kind == choice, onClick = { kind = choice }, label = { Text(choice.title) })
                    }
                }
                Text(kind.hint, style = MaterialTheme.typography.bodySmall)
                Field("Address", address, "192.168.1.10") { address = it }
                Field("User name", user, "Empty to go in as a guest") { user = it }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    placeholder = { Text(if (server == null) "" else "Unchanged") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Field("Name (optional)", name, "How it's listed here") { name = it }
            }
        },
        confirmButton = {
            Button(onClick = connect, enabled = !work.busy && splitAddress(address).first.isNotEmpty()) { Text("Connect") }
        },
        dismissButton = { TextButton(onClick = { go(Step.Start) }) { Text("Back") } },
    )
}

@Composable
private fun Field(label: String, value: String, hint: String, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(label) },
    placeholder = { Text(hint) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun BrowseStep(step: Step.Browse, work: Work, go: (Step) -> Unit) {
    val server = step.server
    val here = step.at.path
    var naming by remember { mutableStateOf<String?>(null) }
    // The top of an SMB server is its list of shares; files only go inside one.
    val canSave = !work.busy && (server.kind != ServerKind.SMB || here.isNotEmpty())
    val open = { path: String -> work.run { go(Step.Browse(server, browseServer(server, path))) } }
    fun inside(folder: String) = if (here.isEmpty()) folder else "$here/$folder"

    AlertDialog(
        onDismissRequest = FolderChooser::cancel,
        title = { Text(server.name) },
        text = {
            Column {
                Text("/$here", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 320.dp)) {
                    if (here.isNotEmpty()) {
                        item { FolderRow("..  (one folder up)", enabled = !work.busy) { open(here.substringBeforeLast('/', "")) } }
                    }
                    items(step.at.folders) { folder -> FolderRow(folder, enabled = !work.busy) { open(inside(folder)) } }
                    if (step.at.folders.isEmpty()) {
                        item { Text("No folders in here", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 10.dp)) }
                    }
                }
                if (canSave) TextButton(onClick = { naming = "" }) { Text("New folder") }
                WorkState(work)
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    work.run {
                        checkServerFolder(server, here)
                        FolderChooser.use(SavedServers.uri(server, here))
                    }
                },
            ) { Text("Save here") }
        },
        dismissButton = { TextButton(onClick = { go(Step.Start) }) { Text("Back") } },
    )
    naming?.let { typed ->
        val name = typed.trim()
        AlertDialog(
            onDismissRequest = { naming = null },
            title = { Text("New folder") },
            text = { Field("Name", typed, "Pictures") { naming = it } },
            confirmButton = {
                TextButton(
                    enabled = name.isNotEmpty() && name != "." && name != ".." && name.none { it in "/\\:*?\"<>|" },
                    onClick = {
                        naming = null
                        work.run {
                            makeServerFolder(server, inside(name))
                            go(Step.Browse(server, browseServer(server, inside(name))))
                        }
                    },
                ) { Text("Make") }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun FolderRow(name: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 10.dp),
    ) {
        Icon(FolderIcon, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(name)
    }
}
