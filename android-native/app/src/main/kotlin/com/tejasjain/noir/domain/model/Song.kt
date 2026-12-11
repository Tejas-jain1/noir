package com.tejasjain.noir.domain.model

enum class AudioSource {
    LOCAL_DEVICE,
    SAAVN,
    IMPORTED_METADATA
}

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val contentUri: String = "",
    val artworkUri: String? = null,
    val mimeType: String? = null,
    val dateAddedSec: Long = 0L,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val source: AudioSource = AudioSource.LOCAL_DEVICE
) {
    val isStreaming: Boolean
        get() = source == AudioSource.SAAVN

    val isPlayable: Boolean
        get() = when (source) {
            AudioSource.LOCAL_DEVICE -> contentUri.isNotBlank()
            AudioSource.SAAVN -> contentUri.startsWith("http", ignoreCase = true)
            AudioSource.IMPORTED_METADATA -> false
        }
}
