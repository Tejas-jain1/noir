package com.tejasjain.noir.domain.model

data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val coverUri: String? = null,
    val sourceType: String = "noir",
    val trackCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class PlaylistWithSongs(
    val playlist: Playlist,
    val songs: List<Song>
)
