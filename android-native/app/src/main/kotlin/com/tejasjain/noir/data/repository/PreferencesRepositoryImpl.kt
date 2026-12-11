package com.tejasjain.noir.data.repository

import com.tejasjain.noir.data.datastore.UserPreferencesDataStore
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.PreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val dataStore: UserPreferencesDataStore
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = dataStore.preferences

    override suspend fun setThemeMode(mode: NoirThemeMode) = dataStore.setThemeMode(mode)

    override suspend fun setPureBlackBackground(enabled: Boolean) =
        dataStore.setPureBlackBackground(enabled)

    override suspend fun setDynamicArtworkTint(enabled: Boolean) =
        dataStore.setDynamicArtworkTint(enabled)

    override suspend fun setAutoplayEnabled(enabled: Boolean) =
        dataStore.setAutoplayEnabled(enabled)

    override suspend fun setPlaybackSpeed(speed: Float) =
        dataStore.setPlaybackSpeed(speed)

    override suspend fun setFavoriteGenres(genres: Set<String>) =
        dataStore.setFavoriteGenres(genres)

    override suspend fun setFavoriteArtists(artists: Set<String>) =
        dataStore.setFavoriteArtists(artists)

    override suspend fun setSkippedUpdateVersion(version: String) =
        dataStore.setSkippedUpdateVersion(version)
}
