package com.tejasjain.noir.playback

import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.tejasjain.noir.domain.model.Song

object MediaItemMapper {
    fun toMediaItem(song: Song): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .apply {
                song.artworkUri?.takeIf { it.isNotBlank() }?.let { setArtworkUri(it.toUri()) }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(song.contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
