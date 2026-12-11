package com.tejasjain.noir.domain.model

enum class NoirThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

data class UserPreferences(
    val themeMode: NoirThemeMode = NoirThemeMode.DARK,
    val pureBlackBackground: Boolean = false,
    val dynamicArtworkTint: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val favoriteGenres: Set<String> = emptySet(),
    val favoriteArtists: Set<String> = emptySet(),
    val skippedUpdateVersion: String = ""
)
