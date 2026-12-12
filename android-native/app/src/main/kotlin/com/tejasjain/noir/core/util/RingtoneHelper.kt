package com.tejasjain.noir.core.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import com.tejasjain.noir.domain.model.Song
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RingtoneHelper {

    suspend fun saveTrackAsRingtone(
        context: Context,
        song: Song,
        localPath: String? = null,
        startMs: Long = 0L,
        endMs: Long = 30_000L,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(0.1f, "Preparing audio...")
            val tempInput = File(context.cacheDir, "ringtone_src_${song.id.hashCode()}.m4a")
            val tempTrimmed = File(context.cacheDir, "ringtone_trim_${song.id.hashCode()}.m4a")
            try {
                if (!localPath.isNullOrBlank() && File(localPath).exists()) {
                    File(localPath).copyTo(tempInput, overwrite = true)
                } else {
                    val urlStr = song.contentUri
                    require(urlStr.startsWith("http", ignoreCase = true)) { "Track has no downloadable stream." }
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 20000
                    }
                    val total = conn.contentLength.toLong()
                    conn.inputStream.use { input ->
                        tempInput.outputStream().use { out ->
                            val buf = ByteArray(8192)
                            var read: Int
                            var copied = 0L
                            while (input.read(buf).also { read = it } != -1) {
                                out.write(buf, 0, read)
                                copied += read
                                if (total > 0) {
                                    onProgress(0.1f + (copied.toFloat() / total) * 0.5f, "Downloading track...")
                                }
                            }
                        }
                    }
                }

                onProgress(0.7f, "Trimming ringtone clip...")
                val trimmedOk = trimAudioSegment(tempInput, tempTrimmed, startMs, endMs)
                val finalSource = if (trimmedOk && tempTrimmed.exists() && tempTrimmed.length() > 1024L) {
                    tempTrimmed
                } else {
                    tempInput
                }

                onProgress(0.88f, "Saving to Ringtones...")
                val cleanTitle = song.title.replace(Regex("[^a-zA-Z0-9\\s_-]"), "").trim().ifEmpty { "NOIR_Ringtone" }
                val fileName = "${cleanTitle}_${song.id.take(8)}.m4a"
                val uri = writeToMediaStoreRingtones(context, finalSource, fileName, song)
                onProgress(1.0f, "Ringtone saved!")
                uri
            } finally {
                tempInput.delete()
                tempTrimmed.delete()
            }
        }
    }

    private fun trimAudioSegment(inputFile: File, outputFile: File, startMs: Long, endMs: Long): Boolean {
        return runCatching {
            val extractor = MediaExtractor()
            extractor.setDataSource(inputFile.absolutePath)
            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    audioTrack = i
                    format = f
                    break
                }
            }
            if (audioTrack < 0 || format == null) {
                extractor.release()
                return false
            }
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (!mime.contains("mp4") && !mime.contains("aac")) {
                extractor.release()
                return false
            }

            extractor.selectTrack(audioTrack)
            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = endMs.coerceAtLeast(startMs + 5_000L) * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val dstTrack = muxer.addTrack(format)
            muxer.start()

            val maxBuf = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(64 * 1024)
            } else 256 * 1024
            val buffer = ByteBuffer.allocate(maxBuf)
            val info = MediaCodec.BufferInfo()

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val pts = extractor.sampleTime
                if (pts > endUs) break
                if (pts >= startUs) {
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = (pts - startUs).coerceAtLeast(0L)
                    @Suppress("DEPRECATION")
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, info)
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            extractor.release()
            true
        }.getOrDefault(false)
    }

    private fun writeToMediaStoreRingtones(
        context: Context,
        sourceFile: File,
        fileName: String,
        song: Song
    ): Uri {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES)
                put(MediaStore.Audio.Media.IS_RINGTONE, true)
                put(MediaStore.Audio.Media.IS_NOTIFICATION, true)
                put(MediaStore.Audio.Media.TITLE, "${song.title} (NOIR Ringtone)")
                put(MediaStore.Audio.Media.ARTIST, song.artist)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create MediaStore ringtone entry.")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES)
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            sourceFile.copyTo(outFile, overwrite = true)
            val values = ContentValues().apply {
                @Suppress("DEPRECATION")
                put(MediaStore.Audio.Media.DATA, outFile.absolutePath)
                put(MediaStore.Audio.Media.TITLE, "${song.title} (NOIR Ringtone)")
                put(MediaStore.Audio.Media.ARTIST, song.artist)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.IS_RINGTONE, true)
                put(MediaStore.Audio.Media.IS_NOTIFICATION, true)
            }
            context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: Uri.fromFile(outFile)
        }
    }

    fun openRingtonePicker(context: Context, ringtoneUri: Uri? = null) {
        val intent = runCatching {
            Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select NOIR Ringtone")
                if (ringtoneUri != null) {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, ringtoneUri)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrElse {
            Intent(Settings.ACTION_SOUND_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        }
        runCatching { context.startActivity(intent) }
    }
}
