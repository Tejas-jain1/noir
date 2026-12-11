package com.tejasjain.noir

import com.tejasjain.noir.core.util.TimeFormatter
import com.tejasjain.noir.domain.model.AudioSource
import com.tejasjain.noir.network.lyrics.LrcParser
import com.tejasjain.noir.network.saavn.SaavnApi
import com.tejasjain.noir.network.saavn.SaavnArtworkUtils
import com.tejasjain.noir.network.saavn.SaavnCrypto
import io.ktor.client.HttpClient
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoirCoreUnitTest {

    @Test
    fun `lrc parser parses timestamps and binary searches active index`() {
        val raw = """
            [00:10.50]First line
            [00:20.00]Second line
            [01:05.250]Third line
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(10_500L, lines[0].timestampMs)
        assertEquals("First line", lines[0].text)
        assertEquals(65_250L, lines[2].timestampMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 15_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 20_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 80_000L))
    }

    @Test
    fun `time formatter formats mm ss and hh mm ss`() {
        assertEquals("0:00", TimeFormatter.formatMs(0L))
        assertEquals("3:05", TimeFormatter.formatMs(185_000L))
        assertEquals("1:02:03", TimeFormatter.formatMs(3_723_000L))
    }

    @Test
    fun `saavn crypto decrypts DES encrypted_media_url to 320kbps https stream`() {
        val plainUrl = "http://aac.saavncdn.com/527/a1b2c3d4e5f6_96.mp4"
        val keySpec = SecretKeySpec("38346591".toByteArray(StandardCharsets.UTF_8), "DES")
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        val encrypted = Base64.getEncoder().encodeToString(
            cipher.doFinal(plainUrl.toByteArray(StandardCharsets.UTF_8))
        )

        val decrypted = SaavnCrypto.decryptMediaUrl(encrypted)
        assertEquals("https://aac.saavncdn.com/527/a1b2c3d4e5f6_320.mp4", decrypted)
        assertNull(SaavnCrypto.decryptMediaUrl(""))
        assertNull(SaavnCrypto.decryptMediaUrl("not-valid-base64!!!"))
    }

    @Test
    fun `saavn artwork utils upgrades poster resolution and detects compilation albums`() {
        assertEquals(
            "https://c.saavncdn.com/527/Bhediya-Hindi-2022-20221121134510-500x500.jpg",
            SaavnArtworkUtils.getHighResArtworkUrl(
                "http://c.saavncdn.com/527/Bhediya-Hindi-2022-20221121134510-150x150.jpg"
            )
        )
        assertNull(SaavnArtworkUtils.getHighResArtworkUrl("https://static.saavncdn.com/_i/3.0/artist_150x150.png"))

        assertEquals(
            "Bhediya",
            SaavnArtworkUtils.extractOriginalFilmOrAlbum("Apna Bana Le (From \"Bhediya\")")
        )
        assertEquals("Apna Bana Le", SaavnArtworkUtils.cleanCanonicalTrackTitle("Apna Bana Le (From \"Bhediya\")"))
        assertTrue(SaavnArtworkUtils.isCompilationAlbum("Romantic Hits of Arijit Singh", "Apna Bana Le (From \"Bhediya\")"))
        assertFalse(SaavnArtworkUtils.isCompilationAlbum("Bhediya", "Apna Bana Le (From \"Bhediya\")"))
        assertEquals("Arijit & Friends 'Live'", SaavnArtworkUtils.decodeHtml("Arijit &amp; Friends &#039;Live&#39;"))
        assertNotNull(SaavnArtworkUtils.findFeaturedArtistPortrait("Arijit Singh, Sachin-Jigar"))
    }

    @Test
    fun `saavn track mapper formats playable 500x500 poster and 320kbps stream`() {
        val plainUrl = "http://aac.saavncdn.com/100/sample_160.mp4"
        val keySpec = SecretKeySpec("38346591".toByteArray(StandardCharsets.UTF_8), "DES")
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        val encrypted = Base64.getEncoder().encodeToString(
            cipher.doFinal(plainUrl.toByteArray(StandardCharsets.UTF_8))
        )

        val item: JsonObject = buildJsonObject {
            put("id", "abc123")
            put("title", "Blinding Lights &amp; More")
            put("image", "http://c.saavncdn.com/999/AfterHours-150x150.jpg")
            putJsonObject("more_info") {
                put("encrypted_media_url", encrypted)
                put("album", "After Hours")
                put("duration", "200")
                put("primary_artists", "The Weeknd")
                put("release_date", "2020-03-20")
            }
        }

        val api = SaavnApi(HttpClient(), Json { ignoreUnknownKeys = true; isLenient = true })
        val song = api.formatSaavnTrack(item)!!
        assertEquals("abc123", song.id)
        assertEquals("Blinding Lights & More", song.title)
        assertEquals("The Weeknd", song.artist)
        assertEquals("After Hours", song.album)
        assertEquals("https://c.saavncdn.com/999/AfterHours-500x500.jpg", song.artworkUri)
        assertEquals("https://aac.saavncdn.com/100/sample_320.mp4", song.contentUri)
        assertEquals(200_000L, song.durationMs)
        assertEquals(2020, song.year)
        assertEquals(AudioSource.SAAVN, song.source)
        assertTrue(song.isStreaming)
        assertTrue(song.isPlayable)
        assertFalse(song.copy(contentUri = "").isPlayable)
    }
}
