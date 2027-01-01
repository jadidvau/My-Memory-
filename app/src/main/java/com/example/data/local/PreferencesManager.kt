package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.AppThemeId
import com.example.data.service.GitHubUpdateService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "perfect_memory_prefs")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val THEME_ID = stringPreferencesKey("theme_id")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val GITHUB_OWNER = stringPreferencesKey("github_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val CACHED_WEATHER_JSON = stringPreferencesKey("cached_weather_json")
        val CLOUD_PROVIDER = stringPreferencesKey("cloud_provider_name")
        val CLOUD_ENDPOINT = stringPreferencesKey("cloud_endpoint_url")
        val CLOUD_TOKEN = stringPreferencesKey("cloud_auth_token")
        val CLOUD_LAST_SYNC = longPreferencesKey("cloud_last_sync_ms")
    }

    val cachedWeatherFlow: Flow<com.example.data.service.LiveWeather?> = context.dataStore.data.map { prefs ->
        com.example.data.service.LiveWeather.fromJsonString(prefs[Keys.CACHED_WEATHER_JSON])
    }

    val cloudConfigFlow: Flow<com.example.data.service.CloudConnectorConfig> = context.dataStore.data.map { prefs ->
        com.example.data.service.CloudConnectorConfig(
            providerName = prefs[Keys.CLOUD_PROVIDER]?.ifBlank { "Custom HTTPS" } ?: "Custom HTTPS",
            endpointUrl = prefs[Keys.CLOUD_ENDPOINT].orEmpty(),
            authToken = prefs[Keys.CLOUD_TOKEN].orEmpty(),
            lastSyncedAtMs = prefs[Keys.CLOUD_LAST_SYNC] ?: 0L
        )
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val rawOwner = prefs[Keys.GITHUB_OWNER]?.trim()
        val rawRepo = prefs[Keys.GITHUB_REPO]?.trim()
        val legacyRepos = setOf("perfect-memory", "perfect-memory-app", "perfect-memory-android")
        val normalizedRepo = if (rawRepo.isNullOrBlank() || rawRepo.lowercase() in legacyRepos) {
            GitHubUpdateService.DEFAULT_REPO
        } else {
            rawRepo
        }
        val legacyDark = prefs[Keys.IS_DARK_THEME] ?: false
        val themeId = AppThemeId.fromId(prefs[Keys.THEME_ID], fallbackDark = legacyDark)
        AppSettings(
            isDarkTheme = themeId.isDark,
            themeId = themeId,
            language = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            gitHubOwner = rawOwner?.ifBlank { GitHubUpdateService.DEFAULT_OWNER }
                ?: GitHubUpdateService.DEFAULT_OWNER,
            gitHubRepo = normalizedRepo,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK] ?: 0L
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        val nextTheme = if (isDark) AppThemeId.OBSIDIAN else AppThemeId.ALABASTER
        context.dataStore.edit {
            it[Keys.IS_DARK_THEME] = isDark
            it[Keys.THEME_ID] = nextTheme.id
        }
    }

    suspend fun setThemeId(themeId: AppThemeId) {
        context.dataStore.edit {
            it[Keys.THEME_ID] = themeId.id
            it[Keys.IS_DARK_THEME] = themeId.isDark
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun setGitHubRepository(owner: String, repo: String) {
        context.dataStore.edit {
            it[Keys.GITHUB_OWNER] = owner.trim().ifBlank { GitHubUpdateService.DEFAULT_OWNER }
            it[Keys.GITHUB_REPO] = repo.trim().ifBlank { GitHubUpdateService.DEFAULT_REPO }
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setLastUpdateCheck(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK] = timestampMs }
    }

    suspend fun saveCachedWeather(weather: com.example.data.service.LiveWeather) {
        context.dataStore.edit { it[Keys.CACHED_WEATHER_JSON] = weather.toJsonString() }
    }

    suspend fun saveCloudConnectorConfig(providerName: String, endpointUrl: String, authToken: String) {
        context.dataStore.edit {
            it[Keys.CLOUD_PROVIDER] = providerName.trim().ifBlank { "Custom HTTPS" }
            it[Keys.CLOUD_ENDPOINT] = endpointUrl.trim()
            it[Keys.CLOUD_TOKEN] = authToken.trim()
        }
    }

    suspend fun setCloudLastSync(timestampMs: Long) {
        context.dataStore.edit { it[Keys.CLOUD_LAST_SYNC] = timestampMs }
    }

    suspend fun clearCloudConnectorConfig() {
        context.dataStore.edit {
            it.remove(Keys.CLOUD_PROVIDER)
            it.remove(Keys.CLOUD_ENDPOINT)
            it.remove(Keys.CLOUD_TOKEN)
            it.remove(Keys.CLOUD_LAST_SYNC)
        }
    }
}
