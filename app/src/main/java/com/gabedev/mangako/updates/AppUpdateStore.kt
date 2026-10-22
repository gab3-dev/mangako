package com.gabedev.mangako.updates

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.appUpdateDataStore by preferencesDataStore(name = "app_updates")

class AppUpdateStore(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.appUpdateDataStore)
    private val json = Json { ignoreUnknownKeys = true }
    private val enabled = booleanPreferencesKey("automatic_checks")
    private val interval = stringPreferencesKey("interval")
    private val lastChecked = longPreferencesKey("last_checked")
    private val release = stringPreferencesKey("latest_release")
    private val dismissed = stringPreferencesKey("dismissed_tag")
    private val pending = stringPreferencesKey("pending_release")
    private val ready = stringPreferencesKey("ready_tag")
    private val launched = stringPreferencesKey("installer_launched_tag")
    private val checkError = stringPreferencesKey("check_error")
    private val downloadError = stringPreferencesKey("download_error")

    val preferences = dataStore.data.map { values ->
        AppUpdatePreferences(
            automaticChecks = values[enabled] ?: true,
            interval = UpdateInterval.entries.firstOrNull { it.name == values[interval] } ?: UpdateInterval.WEEKLY,
            lastCheckedAt = values[lastChecked] ?: 0,
            latestRelease = decode(values[release]),
            dismissedTag = values[dismissed],
            pendingRelease = decode(values[pending]),
            readyTag = values[ready],
            installerLaunchedTag = values[launched],
            lastCheckError = UpdateError.entries.firstOrNull { it.name == values[checkError] },
            lastDownloadError = UpdateError.entries.firstOrNull { it.name == values[downloadError] },
        )
    }

    suspend fun configure(automatic: Boolean, frequency: UpdateInterval) {
        dataStore.edit { it[enabled] = automatic; it[interval] = frequency.name }
    }

    suspend fun checked(latest: AppRelease, timestamp: Long, manual: Boolean) {
        dataStore.edit {
            it[release] = json.encodeToString(latest)
            it[lastChecked] = timestamp
            it.remove(checkError)
            if (manual) it.remove(dismissed)
        }
    }

    suspend fun checkFailed(error: UpdateError) { dataStore.edit { it[checkError] = error.name } }
    suspend fun dismiss(tag: String) { dataStore.edit { it[dismissed] = tag } }
    suspend fun review() {
        dataStore.edit {
            it.remove(dismissed)
            if (it[ready] != null) it.remove(launched)
        }
    }

    suspend fun approve(latest: AppRelease, keepDownloaded: Boolean = false) {
        dataStore.edit {
            it[pending] = json.encodeToString(latest)
            it[dismissed] = latest.tag
            it.remove(launched)
            it.remove(downloadError)
            if (!keepDownloaded || it[ready] != latest.tag) it.remove(ready)
        }
    }

    suspend fun downloaded(tag: String) { dataStore.edit { it[ready] = tag; it.remove(downloadError) } }
    suspend fun installerLaunched(tag: String) { dataStore.edit { it[launched] = tag } }
    suspend fun downloadFailed(error: UpdateError) { dataStore.edit { it[downloadError] = error.name; it.remove(ready) } }
    suspend fun installationFailed(error: UpdateError) { dataStore.edit { it[downloadError] = error.name } }
    suspend fun clearPending() {
        dataStore.edit { it.remove(pending); it.remove(ready); it.remove(launched); it.remove(downloadError) }
    }

    private fun decode(value: String?): AppRelease? = value?.let {
        runCatching { json.decodeFromString<AppRelease>(it) }.getOrNull()
    }
}
