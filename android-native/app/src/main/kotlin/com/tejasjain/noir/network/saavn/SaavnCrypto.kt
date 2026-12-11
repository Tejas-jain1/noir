package com.tejasjain.noir.network.saavn

import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object SaavnCrypto {
    private const val DES_KEY = "38346591"

    /**
     * Decrypts JioSaavn's DES-ECB encrypted_media_url into a direct 320kbps AAC/MP4 CDN URL.
     */
    fun decryptMediaUrl(encryptedUrl: String?): String? {
        val clean = encryptedUrl?.trim().orEmpty()
        if (clean.isEmpty()) return null

        return runCatching {
            val cipherBytes = Base64.getDecoder().decode(clean)
            val keySpec = SecretKeySpec(DES_KEY.toByteArray(StandardCharsets.UTF_8), "DES")
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val rawUrl = String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8).trim()
            if (!rawUrl.startsWith("http", ignoreCase = true)) return null

            rawUrl
                .replaceFirst("http://", "https://", ignoreCase = true)
                .replace("_96.mp4", "_320.mp4")
                .replace("_160.mp4", "_320.mp4")
        }.getOrNull()
    }
}
