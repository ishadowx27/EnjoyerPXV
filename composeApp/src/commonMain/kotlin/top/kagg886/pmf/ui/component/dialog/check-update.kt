package top.kagg886.pmf.ui.component.dialog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.mp.KoinPlatform.getKoin
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect
import top.kagg886.pmf.BuildConfig
import top.kagg886.pmf.LocalSnackBarHost
import top.kagg886.pmf.res.*
import top.kagg886.pmf.ui.util.UpdateCheckSideEffect
import top.kagg886.pmf.ui.util.UpdateCheckState
import top.kagg886.pmf.ui.util.UpdateCheckViewModel
import top.kagg886.pmf.util.AppUpdater
import top.kagg886.pmf.util.is64BitDevice
import top.kagg886.pmf.util.stringResource

@Composable
fun CheckUpdateDialog() {
    val updateModel by getKoin().inject<UpdateCheckViewModel>()
    val state by updateModel.collectAsState()
    val s = LocalSnackBarHost.current
    updateModel.collectSideEffect {
        when (it) {
            is UpdateCheckSideEffect.Toast -> {
                s.showSnackbar(it.msg, withDismissAction = true)
            }
        }
    }

    UpdateCheckDialogContent(state)
}

@Composable
private fun UpdateCheckDialogContent(state: UpdateCheckState) {
    val updateModel by getKoin().inject<UpdateCheckViewModel>()
    when (state) {
        is UpdateCheckState.HaveUpdate -> {
            if (!state.dismiss) {
                AlertDialog(
                    onDismissRequest = {
                        updateModel.dismiss()
                    },
                    title = {
                        Text(stringResource(Res.string.have_update, BuildConfig.APP_VERSION_NAME, state.release.tagName))
                    },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            // Download progress and problems of the in-app update.
                            AppUpdater.progress?.let { p ->
                                Text("Downloading… ${(p * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                LinearProgressIndicator(
                                    progress = { p },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                )
                            }
                            AppUpdater.error?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(state.release.body)
                        }
                    },
                    confirmButton = {
                        // Each release has a 64-bit and a 32-bit file: take the one this device can run.
                        val files = state.release.assets.filter { it.name.endsWith(".apk") }
                        val uri = files.find { ("32bit" in it.name) != is64BitDevice } ?: files.singleOrNull()
                        if (uri == null) {
                            Text(stringResource(Res.string.platform_not_support), modifier = Modifier.padding(ButtonDefaults.TextButtonContentPadding))
                            return@AlertDialog
                        }
                        // Downloads the new version and opens Android's installer: tap Install, then Open.
                        Button(
                            onClick = { AppUpdater.start(uri.download) },
                            enabled = !AppUpdater.busy,
                        ) {
                            Text(if (AppUpdater.busy) "Downloading…" else "Install update")
                        }
                    },
                    dismissButton = {
                        Row {
                            TextButton(
                                onClick = {
                                    updateModel.dismiss()
                                },
                            ) {
                                Text(stringResource(Res.string.not_check_in_this_version))
                            }
                        }
                    },
                )
            }
        }

        UpdateCheckState.Loading -> {}
    }
}
