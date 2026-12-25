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
import com.example.data.service.CachedGitHubRelease
import com.example.data.service.GitHubReleaseCache
import com.example.data.service.GitHubUpdateService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "perfect_memory_prefs")

class PreferencesManager(private val context: Context) : GitHubReleaseCache {
    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val GITHUB_OWNER = stringPreferencesKey("github_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val GITHUB_CACHE_KEY = stringPreferencesKey("github_cache_key")
        val GITHUB_CACHE_JSON = stringPreferencesKey("github_cache_json")
        val GITHUB_CACHE_ETAG = stringPreferencesKey("github_cache_etag")
        val GITHUB_CACHE_TIMESTAMP = longPreferencesKey("github_cache_timestamp")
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
        AppSettings(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: false,
            language = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            gitHubOwner = rawOwner?.ifBlank { GitHubUpdateService.DEFAULT_OWNER }
                ?: GitHubUpdateService.DEFAULT_OWNER,
            gitHubRepo = normalizedRepo,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK] ?: 0L
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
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

    override suspend fun getCachedRelease(repoKey: String): CachedGitHubRelease? {
        val prefs = context.dataStore.data.first()
        val storedKey = prefs[Keys.GITHUB_CACHE_KEY] ?: return null
        if (storedKey != repoKey) return null
        val jsonBody = prefs[Keys.GITHUB_CACHE_JSON] ?: return null
        val timestamp = prefs[Keys.GITHUB_CACHE_TIMESTAMP] ?: return null
        return CachedGitHubRelease(
            repoKey = storedKey,
            jsonBody = jsonBody,
            etag = prefs[Keys.GITHUB_CACHE_ETAG],
            timestampMs = timestamp
        )
    }

    override suspend fun saveCachedRelease(cache: CachedGitHubRelease) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GITHUB_CACHE_KEY] = cache.repoKey
            prefs[Keys.GITHUB_CACHE_JSON] = cache.jsonBody
            if (cache.etag != null) {
                prefs[Keys.GITHUB_CACHE_ETAG] = cache.etag
            } else {
                prefs.remove(Keys.GITHUB_CACHE_ETAG)
            }
            prefs[Keys.GITHUB_CACHE_TIMESTAMP] = cache.timestampMs
            prefs[Keys.LAST_UPDATE_CHECK] = cache.timestampMs
        }
    }
}
