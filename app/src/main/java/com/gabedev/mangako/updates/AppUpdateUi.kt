package com.gabedev.mangako.updates

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gabedev.mangako.BuildConfig
import com.gabedev.mangako.R
import kotlinx.coroutines.launch

@Composable
fun AppUpdatePromptHost(manager: AppUpdateManager) {
    val preferences by manager.preferences.collectAsState(initial = null)
    val work by manager.downloadWork.collectAsState(initial = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var showNotes by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<UpdateError?>(null) }
    val pending by rememberUpdatedState(preferences?.pendingRelease)
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    fun launchInstaller(release: AppRelease) {
        try {
            installer.launch(manager.installationIntent(release))
        } catch (error: Exception) {
            val reason = (error as? AppUpdateException)?.reason ?: UpdateError.INSTALLATION
            localError = reason
            scope.launch {
                if (reason == UpdateError.INVALID_APK) {
                    manager.apkFile(release).delete()
                    manager.store.downloadFailed(reason)
                } else manager.store.installationFailed(reason)
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val release = pending
        if (release != null) {
            if (Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()) {
                launchInstaller(release)
            } else {
                localError = UpdateError.INSTALL_PERMISSION
                scope.launch { manager.store.installationFailed(UpdateError.INSTALL_PERMISSION) }
            }
        }
    }

    val ready = preferences?.pendingRelease?.takeIf {
        preferences?.readyTag == it.tag && preferences?.installerLaunchedTag != it.tag && it.isNewerThan(BuildConfig.VERSION_NAME)
    }
    LaunchedEffect(ready?.tag, resumed) {
        if (ready != null && resumed) {
            manager.store.installerLaunched(ready.tag)
            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                try {
                    permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                } catch (_: Exception) {
                    localError = UpdateError.INSTALL_PERMISSION
                    manager.store.installationFailed(UpdateError.INSTALL_PERMISSION)
                }
            } else launchInstaller(ready)
        }
    }

    val release = preferences?.latestRelease
    val active = work.activeDownload()
    if (active != null) {
        val progress = active.progress.getInt(AppUpdateScheduler.DOWNLOAD_PROGRESS, 0)
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.updates_downloading)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator(progress = { progress / 100f })
                    Text("$progress%")
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { scope.launch { manager.cancelDownload() } }) { Text(stringResource(R.string.updates_cancel_download)) }
            },
        )
    } else if (release != null && release.isNewerThan(BuildConfig.VERSION_NAME) &&
        preferences?.dismissedTag != release.tag && preferences?.pendingRelease?.tag != release.tag) {
        AlertDialog(
            onDismissRequest = { scope.launch { manager.store.dismiss(release.tag) } },
            title = { Text(stringResource(R.string.updates_available, release.tag)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.updates_prompt_description))
                    OutlinedButton(onClick = { showNotes = true }) { Text(stringResource(R.string.updates_changelog)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { scope.launch { manager.beginDownload(release) } }) { Text(stringResource(R.string.updates_download_install)) }
            },
            dismissButton = {
                TextButton(onClick = { scope.launch { manager.store.dismiss(release.tag) } }) { Text(stringResource(R.string.updates_later)) }
            },
        )
    }
    if (showNotes && release != null) ReleaseNotesDialog(release) { showNotes = false }
    localError?.let { error ->
        AlertDialog(
            onDismissRequest = { localError = null },
            title = { Text(stringResource(R.string.updates_title)) },
            text = { Text(stringResource(error.messageResource())) },
            confirmButton = { TextButton(onClick = { localError = null }) { Text(stringResource(R.string.updates_close)) } },
        )
    }
}

@Composable
fun ReleaseNotesDialog(release: AppRelease, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(release.name) },
        text = {
            SelectionContainer {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    Text(release.changelog.ifBlank { stringResource(R.string.updates_no_changelog) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.updates_close)) } },
    )
}

fun UpdateError.messageResource(): Int = when (this) {
    UpdateError.RATE_LIMIT -> R.string.updates_error_rate_limit
    UpdateError.INVALID_RELEASE -> R.string.updates_error_release
    UpdateError.INVALID_APK -> R.string.updates_error_apk
    UpdateError.INCOMPATIBLE_APK -> R.string.updates_error_incompatible
    UpdateError.INSTALL_PERMISSION -> R.string.updates_error_permission
    UpdateError.INSTALLATION -> R.string.updates_error_installation
    UpdateError.NETWORK -> R.string.updates_error_network
    UpdateError.DOWNLOAD -> R.string.updates_error_download
    UpdateError.UNKNOWN -> R.string.updates_error_download
}
