package com.tejasjain.noir.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.noirPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "noir_user_preferences")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black_background")
        val DYNAMIC_ARTWORK_TINT = booleanPreferencesKey("dynamic_artwork_tint")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val FAVORITE_GENRES = stringSetPreferencesKey("favorite_genres")
        val FAVORITE_ARTISTS = stringSetPreferencesKey("favorite_artists")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
    }

    val preferences: Flow<UserPreferences> = context.noirPrefsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: NoirThemeMode.DARK.name
            val themeMode = runCatching { NoirThemeMode.valueOf(themeName) }
                .getOrDefault(NoirThemeMode.DARK)

            UserPreferences(
                themeMode = themeMode,
                pureBlackBackground = prefs[Keys.PURE_BLACK] ?: false,
                dynamicArtworkTint = prefs[Keys.DYNAMIC_ARTWORK_TINT] ?: false,
                autoplayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true,
                playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
                favoriteGenres = prefs[Keys.FAVORITE_GENRES] ?: emptySet(),
                favoriteArtists = prefs[Keys.FAVORITE_ARTISTS] ?: emptySet(),
                skippedUpdateVersion = prefs[Keys.SKIPPED_UPDATE_VERSION] ?: ""
            )
        }

    suspend fun setThemeMode(mode: NoirThemeMode) {
        context.noirPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPureBlackBackground(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.PURE_BLACK] = enabled }
    }

    suspend fun setDynamicArtworkTint(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.DYNAMIC_ARTWORK_TINT] = enabled }
    }

    suspend fun setAutoplayEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.noirPrefsDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setFavoriteGenres(genres: Set<String>) {
        context.noirPrefsDataStore.edit { it[Keys.FAVORITE_GENRES] = genres }
    }

    suspend fun setFavoriteArtists(artists: Set<String>) {
        context.noirPrefsDataStore.edit { it[Keys.FAVORITE_ARTISTS] = artists }
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.noirPrefsDataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION] = version }
    }
}
