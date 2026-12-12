package com.tejasjain.noir

import com.tejasjain.noir.core.util.MetadataCleaner
import com.tejasjain.noir.network.extension.ExtensionAudioClient
import com.tejasjain.noir.network.lyrics.LrcParser
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EchoFeaturesUnitTest {

    @Test
    fun `metadata cleaner strips video tags features and extracts soundtrack names`() {
        assertEquals(
            "Blinding Lights",
            MetadataCleaner.cleanTitle("Blinding Lights (Official Video) (Remastered 2024)")
        )
        assertEquals(
            "Kesariya",
            MetadataCleaner.cleanTitle("Kesariya (From \"Brahmastra\") feat. Pritam")
        )
        assertEquals(
            "Brahmastra",
            MetadataCleaner.extractSoundtrackName("Kesariya (From \"Brahmastra\")")
        )
        assertNull(MetadataCleaner.extractSoundtrackName("Regular Single"))

        assertEquals(
            "Arijit Singh",
            MetadataCleaner.cleanArtist("Arijit Singh, Sachin-Jigar (Official)")
        )
        assertEquals(
            "The Weeknd",
            MetadataCleaner.cleanArtist("The Weeknd - Topic")
        )
    }

    @Test
    fun `lrc parser handles explicit word timings heuristic enrichment and background lines`() {
        val raw = """
            [offset:100]
            [00:05.00]<00:05.00>Hello <00:05.60>darkness <00:06.40>my
            [00:09.00]Old friend I've come
            [00:13.00](ooh yeah)
        """.trimIndent()

        val lines = LrcParser.parse(raw, fallbackDurationMs = 16_000L)
        assertEquals(3, lines.size)

        // Line 0: explicit word timestamps + offset
        assertEquals(5_100L, lines[0].timestampMs)
        assertEquals("Hello darkness my", lines[0].text)
        assertFalse(lines[0].isBackground)
        assertEquals(3, lines[0].words.size)
        assertEquals("Hello", lines[0].words[0].text)
        assertEquals(5_100L, lines[0].words[0].startMs)
        assertEquals(5_700L, lines[0].words[0].endMs)
        assertEquals("darkness", lines[0].words[1].text)
        assertEquals(5_700L, lines[0].words[1].startMs)

        // Line 1: heuristic word timing enrichment
        assertEquals(9_100L, lines[1].timestampMs)
        assertFalse(lines[1].isBackground)
        assertEquals(4, lines[1].words.size)
        assertEquals("Old", lines[1].words.first().text)
        assertEquals(9_100L, lines[1].words.first().startMs)
        assertTrue(lines[1].words.last().endMs <= 13_100L)

        // Line 2: background vocal detection
        assertTrue(lines[2].isBackground)
        assertEquals("(ooh yeah)", lines[2].text)
    }

    @Test
    fun `extension audio client sanitizes urls with missing scheme and manifest suffix`() {
        val client = ExtensionAudioClient(HttpClient(), Json { ignoreUnknownKeys = true })
        assertEquals("", client.sanitizeUrl("   "))
        assertEquals(
            "https://ext.example.com/v1",
            client.sanitizeUrl("ext.example.com/v1/manifest.json/")
        )
        assertEquals(
            "http://localhost:8080",
            client.sanitizeUrl("http://localhost:8080/manifest.json")
        )
    }
}
