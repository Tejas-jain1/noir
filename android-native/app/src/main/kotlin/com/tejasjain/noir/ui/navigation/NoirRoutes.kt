package com.tejasjain.noir.ui.navigation

import android.net.Uri

object NoirRoutes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val SEARCH = "search"
    const val EXPLORE = "explore"
    const val LIBRARY = "library"
    const val LIKED = "liked"
    const val RECENT = "recent"
    const val PLAYLIST = "playlist/{playlistId}"
    const val ARTIST = "artist/{artistName}"
    const val ALBUM = "album/{albumTitle}"
    const val NOW_PLAYING = "now_playing"
    const val QUEUE = "queue"
    const val LYRICS = "lyrics"
    const val SETTINGS = "settings"
    const val AUDIO_LAB = "audio_lab"
    const val MUSIC_FLOW = "music_flow"
    const val STATS = "stats"
    const val WRAPPED = "wrapped"

    fun playlist(playlistId: String): String = "playlist/${Uri.encode(playlistId)}"
    fun artist(artistName: String): String = "artist/${Uri.encode(artistName)}"
    fun album(albumTitle: String): String = "album/${Uri.encode(albumTitle)}"
}
