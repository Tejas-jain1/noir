package com.tejasjain.noir.core.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ArtworkPalette(
    val primary: Color,
    val secondary: Color,
    val ambient: Color
)

object ArtworkColorExtractor {
    private val DEFAULT_PALETTE = ArtworkPalette(
        primary = Color(0xFFFF1E42),
        secondary = Color(0xFF7E1228),
        ambient = Color(0xFF280812)
    )

    private val cache = ConcurrentHashMap<String, ArtworkPalette>()

    suspend fun extractPalette(artworkUrl: String?): ArtworkPalette {
        if (artworkUrl.isNullOrBlank()) return DEFAULT_PALETTE
        cache[artworkUrl]?.let { return it }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = loadSmallBitmap(artworkUrl) ?: return@runCatching DEFAULT_PALETTE
                try {
                    quantizeBitmap(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }.getOrDefault(DEFAULT_PALETTE)
        }
        cache[artworkUrl] = extracted
        return extracted
    }

    private fun loadSmallBitmap(urlStr: String): Bitmap? {
        if (!urlStr.startsWith("http", ignoreCase = true)) return null
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        conn.connectTimeout = 3500
        conn.readTimeout = 3500
        conn.instanceFollowRedirects = true
        return conn.inputStream.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
            val scaled = Bitmap.createScaledBitmap(raw, 48, 48, true)
            if (scaled !== raw) raw.recycle()
            scaled
        }
    }

    private fun quantizeBitmap(bitmap: Bitmap): ArtworkPalette {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        // Quantize RGB into 12-bit buckets (4 bits per channel) scored by saturation + balanced luminance
        val bucketCounts = HashMap<Int, Int>()
        val bucketColorSums = HashMap<Int, LongArray>()
        val hsv = FloatArray(3)

        for (px in pixels) {
            val alpha = AndroidColor.alpha(px)
            if (alpha < 128) continue
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            AndroidColor.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val valLum = hsv[2]
            if (valLum < 0.12f || valLum > 0.96f) continue

            val bucket = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val weight = (1f + sat * 5f + (1f - kotlin.math.abs(valLum - 0.55f)) * 2f).toInt().coerceAtLeast(1)
            bucketCounts[bucket] = (bucketCounts[bucket] ?: 0) + weight
            val sums = bucketColorSums.getOrPut(bucket) { LongArray(4) }
            sums[0] += r
            sums[1] += g
            sums[2] += b
            sums[3] += 1
        }

        if (bucketCounts.isEmpty()) return DEFAULT_PALETTE

        val sorted = bucketCounts.entries.sortedByDescending { it.value }
        val top1 = avgColor(bucketColorSums[sorted.first().key]!!)
        val top2 = sorted.drop(1).firstOrNull { entry ->
            val c = avgColor(bucketColorSums[entry.key]!!)
            colorDistanceSq(c, top1) > 2500
        }?.let { avgColor(bucketColorSums[it.key]!!) } ?: darkenColor(top1, 0.55f)

        val primary = ensureVibrant(top1)
        val secondary = ensureMutedRich(top2)
        val ambient = Color(
            red = (primary.red * 0.35f + secondary.red * 0.25f).coerceIn(0.05f, 0.45f),
            green = (primary.green * 0.35f + secondary.green * 0.25f).coerceIn(0.02f, 0.35f),
            blue = (primary.blue * 0.35f + secondary.blue * 0.25f).coerceIn(0.04f, 0.45f),
            alpha = 1f
        )
        return ArtworkPalette(primary = primary, secondary = secondary, ambient = ambient)
    }

    private fun avgColor(sums: LongArray): Int {
        val count = sums[3].coerceAtLeast(1L)
        return AndroidColor.rgb((sums[0] / count).toInt(), (sums[1] / count).toInt(), (sums[2] / count).toInt())
    }

    private fun colorDistanceSq(a: Int, b: Int): Int {
        val dr = AndroidColor.red(a) - AndroidColor.red(b)
        val dg = AndroidColor.green(a) - AndroidColor.green(b)
        val db = AndroidColor.blue(a) - AndroidColor.blue(b)
        return dr * dr + dg * dg + db * db
    }

    private fun darkenColor(color: Int, factor: Float): Int = AndroidColor.rgb(
        (AndroidColor.red(color) * factor).toInt().coerceIn(0, 255),
        (AndroidColor.green(color) * factor).toInt().coerceIn(0, 255),
        (AndroidColor.blue(color) * factor).toInt().coerceIn(0, 255)
    )

    private fun ensureVibrant(argb: Int): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb, hsv)
        hsv[1] = hsv[1].coerceAtLeast(0.45f)
        hsv[2] = hsv[2].coerceIn(0.55f, 0.95f)
        return Color(AndroidColor.HSVToColor(hsv))
    }

    private fun ensureMutedRich(argb: Int): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb, hsv)
        hsv[1] = hsv[1].coerceIn(0.35f, 0.85f)
        hsv[2] = hsv[2].coerceIn(0.30f, 0.72f)
        return Color(AndroidColor.HSVToColor(hsv))
    }
}
