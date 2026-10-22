package com.gabedev.mangako.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gabedev.mangako.BuildConfig
import com.gabedev.mangako.MangaKoApplication
import com.gabedev.mangako.R
import com.gabedev.mangako.updates.AppUpdatePreferences
import com.gabedev.mangako.updates.ReleaseNotesDialog
import com.gabedev.mangako.updates.UpdateInterval
import com.gabedev.mangako.updates.activeDownload
import com.gabedev.mangako.updates.messageResource
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun AppUpdateSettingsSection() {
    val context = LocalContext.current
    val manager = (context.applicationContext as MangaKoApplication).updateManager
    val preferences by manager.preferences.collectAsState(initial = AppUpdatePreferences())
    val checking by manager.checking.collectAsState()
    val work by manager.downloadWork.collectAsState(initial = emptyList())
    val downloading = work.activeDownload() != null
    val scope = rememberCoroutineScope()
    var intervalsOpen by remember { mutableStateOf(false) }
    var notesOpen by remember { mutableStateOf(false) }
    val latest = preferences.latestRelease

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.updates_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.updates_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.updates_installed_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
        ListItem(
            headlineContent = { Text(stringResource(R.string.updates_automatic)) },
            supportingContent = { Text(stringResource(if (preferences.automaticChecks) R.string.updates_automatic_on else R.string.updates_automatic_off)) },
            trailingContent = {
                Switch(
                    checked = preferences.automaticChecks,
                    onCheckedChange = { enabled -> scope.launch { manager.configure(enabled, preferences.interval) } },
                    modifier = Modifier.testTag("updates-automatic"),
                )
            },
        )
        Text(stringResource(R.string.updates_interval), style = MaterialTheme.typography.titleMedium)
        Box {
            OutlinedButton(onClick = { intervalsOpen = true }, modifier = Modifier.fillMaxWidth().testTag("updates-interval")) {
                Text(stringResource(preferences.interval.labelResource()))
            }
            DropdownMenu(expanded = intervalsOpen, onDismissRequest = { intervalsOpen = false }) {
                UpdateInterval.entries.forEach { interval ->
                    DropdownMenuItem(
                        text = { Text(stringResource(interval.labelResource())) },
                        onClick = {
                            intervalsOpen = false
                            scope.launch { manager.configure(preferences.automaticChecks, interval) }
                        },
                        modifier = Modifier.testTag("updates-interval-${interval.name.lowercase()}"),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.updates_last_checked, if (preferences.lastCheckedAt == 0L) stringResource(R.string.updates_never)
            else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(preferences.lastCheckedAt))),
            style = MaterialTheme.typography.bodySmall,
        )
        if (latest != null && preferences.lastCheckError == null) {
            Text(stringResource(if (latest.isNewerThan(BuildConfig.VERSION_NAME)) R.string.updates_available else R.string.updates_up_to_date, latest.tag))
        }
        preferences.lastCheckError?.let { Text(stringResource(it.messageResource()), color = MaterialTheme.colorScheme.error) }
        preferences.lastDownloadError?.let { Text(stringResource(it.messageResource()), color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = manager::checkNow,
            enabled = !checking && !downloading,
            modifier = Modifier.fillMaxWidth().testTag("updates-check-now"),
        ) { Text(stringResource(if (checking) R.string.updates_checking else R.string.updates_check_now)) }
        if (latest?.isNewerThan(BuildConfig.VERSION_NAME) == true) {
            Button(
                onClick = { scope.launch { manager.beginDownload(latest) } },
                enabled = !downloading,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.updates_download_install)) }
        }
        OutlinedButton(
            onClick = { notesOpen = true },
            enabled = latest != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.updates_changelog)) }
        Text(stringResource(R.string.updates_android_confirmation), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (BuildConfig.DEBUG) {
            Text(stringResource(R.string.updates_debug_build), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
    }
    if (notesOpen && latest != null) ReleaseNotesDialog(latest) { notesOpen = false }
}

private fun UpdateInterval.labelResource(): Int = when (this) {
    UpdateInterval.DAILY -> R.string.updates_interval_daily
    UpdateInterval.WEEKLY -> R.string.updates_interval_weekly
    UpdateInterval.FORTNIGHTLY -> R.string.updates_interval_fortnightly
    UpdateInterval.MONTHLY -> R.string.updates_interval_monthly
}
