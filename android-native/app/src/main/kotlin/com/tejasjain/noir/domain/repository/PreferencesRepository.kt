package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(mode: NoirThemeMode)
    suspend fun setPureBlackBackground(enabled: Boolean)
    suspend fun setDynamicArtworkTint(enabled: Boolean)
    suspend fun setAutoplayEnabled(enabled: Boolean)
    suspend fun setPlaybackSpeed(speed: Float)
    suspend fun setFavoriteGenres(genres: Set<String>)
    suspend fun setFavoriteArtists(artists: Set<String>)
    suspend fun setSkippedUpdateVersion(version: String)
}
