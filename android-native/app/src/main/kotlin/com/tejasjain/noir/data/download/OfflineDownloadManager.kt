package com.tejasjain.noir.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.tejasjain.noir.data.mapper.toEntity
import com.tejasjain.noir.database.dao.DownloadedSongDao
import com.tejasjain.noir.database.dao.SongDao
import com.tejasjain.noir.database.entity.DownloadedSongEntity
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadedSongDao: DownloadedSongDao,
    private val songDao: SongDao,
    private val preferencesRepository: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val downloadDir: File
        get() = File(context.filesDir, "offline_audio").apply { if (!exists()) mkdirs() }

    private val _progressMap = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progressMap: StateFlow<Map<String, Float>> = _progressMap.asStateFlow()

    val downloadedSongs: Flow<List<DownloadedSongEntity>> = downloadedSongDao.observeAll()

    val downloadedIds: Flow<Set<String>> = downloadedSongs.map { list ->
        list.mapTo(mutableSetOf()) { it.songId }
    }

    val totalStorageBytes: Flow<Long> = downloadedSongs.map { list ->
        list.sumOf { it.fileSizeBytes }
    }

    fun onSongLiked(song: Song) {
        scope.launch {
            val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull() ?: return@launch
            if (!prefs.autoDownloadOnLike || !song.isStreaming) return@launch
            if (prefs.wifiOnlyDownloads && !isOnUnmeteredWifi()) return@launch
            if (downloadedSongDao.getById(song.id) != null) return@launch

            downloadSong(song, isAutoDownload = true)
            enforceAutoDownloadCap(prefs.autoDownloadCap)
        }
    }

    suspend fun downloadSong(song: Song, isAutoDownload: Boolean = false): Result<DownloadedSongEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull()
                if (prefs?.wifiOnlyDownloads == true && !isOnUnmeteredWifi()) {
                    error("Wi-Fi only downloads is enabled.")
                }

                downloadedSongDao.getById(song.id)?.let { existing ->
                    if (File(existing.localFilePath).exists()) return@runCatching existing
                }

                require(song.contentUri.startsWith("http", ignoreCase = true)) {
                    "Only online tracks can be downloaded for offline playback."
                }

                _progressMap.update { it + (song.id to 0.02f) }
                val targetFile = File(downloadDir, "${song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.m4a")
                val tempFile = File(downloadDir, "${song.id.hashCode()}.part")

                try {
                    val conn = (URL(song.contentUri).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 30_000
                        instanceFollowRedirects = true
                    }
                    val total = conn.contentLength.toLong().coerceAtLeast(1L)
                    conn.inputStream.use { input ->
                        tempFile.outputStream().use { out ->
                            val buf = ByteArray(8192)
                            var read: Int
                            var copied = 0L
                            var lastEmit = 0f
                            while (input.read(buf).also { read = it } != -1) {
                                out.write(buf, 0, read)
                                copied += read
                                val pct = (copied.toFloat() / total).coerceIn(0.02f, 0.98f)
                                if (pct - lastEmit >= 0.05f) {
                                    lastEmit = pct
                                    _progressMap.update { it + (song.id to pct) }
                                }
                            }
                        }
                    }

                    if (targetFile.exists()) targetFile.delete()
                    check(tempFile.renameTo(targetFile)) { "Unable to save offline audio file." }

                    songDao.upsertSongs(listOf(song.toEntity()))
                    val entity = DownloadedSongEntity(
                        songId = song.id,
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        artworkUri = song.artworkUri,
                        durationMs = song.durationMs,
                        localFilePath = targetFile.absolutePath,
                        fileSizeBytes = targetFile.length(),
                        qualityLabel = prefs?.audioQuality?.label ?: "High • 320 kbps",
                        isAutoDownload = isAutoDownload
                    )
                    downloadedSongDao.upsert(entity)
                    entity
                } finally {
                    tempFile.delete()
                    _progressMap.update { it - song.id }
                }
            }
        }

    suspend fun deleteDownload(songId: String) = withContext(Dispatchers.IO) {
        downloadedSongDao.getById(songId)?.let { entity ->
            runCatching { File(entity.localFilePath).delete() }
        }
        downloadedSongDao.deleteById(songId)
    }

    suspend fun clearAllDownloads() = withContext(Dispatchers.IO) {
        downloadedSongDao.getAll().forEach { entity ->
            runCatching { File(entity.localFilePath).delete() }
        }
        downloadedSongDao.deleteAll()
    }

    private suspend fun enforceAutoDownloadCap(cap: Int) {
        if (cap <= 0) return
        val autos = downloadedSongDao.getAll().filter { it.isAutoDownload }.sortedBy { it.downloadedAtMs }
        val excess = autos.size - cap
        if (excess > 0) {
            autos.take(excess).forEach { deleteDownload(it.songId) }
        }
    }

    private fun isOnUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
