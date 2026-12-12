package com.tejasjain.noir.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.tejasjain.noir.domain.model.Song
import java.io.File

object MediaItemMapper {
    fun toMediaItem(
        song: Song,
        localFilePath: String? = null,
        preferredBitrateKbps: Int = 320
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .apply {
                song.artworkUri?.takeIf { it.isNotBlank() }?.let { setArtworkUri(it.toUri()) }
            }
            .build()

        val resolvedUri: Uri = if (!localFilePath.isNullOrBlank() && File(localFilePath).exists()) {
            Uri.fromFile(File(localFilePath))
        } else {
            adjustStreamQuality(song.contentUri, preferredBitrateKbps).toUri()
        }

        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(resolvedUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun adjustStreamQuality(url: String, preferredBitrateKbps: Int): String {
        if (!url.startsWith("http", ignoreCase = true)) return url
        return when {
            preferredBitrateKbps <= 96 && url.contains("_320.mp4") -> url.replace("_320.mp4", "_96.mp4")
            preferredBitrateKbps <= 160 && url.contains("_320.mp4") -> url.replace("_320.mp4", "_160.mp4")
            else -> url
        }
    }
}
