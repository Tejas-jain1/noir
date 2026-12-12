package com.tejasjain.noir.domain.model

enum class NoirThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class AudioQualityTier(val label: String, val bitrateKbps: Int) {
    LOW("Data Saver • 96 kbps", 96),
    NORMAL("Balanced • 160 kbps", 160),
    HIGH("High • 320 kbps", 320),
    MAX("Studio / Lossless", 1411)
}

enum class ReverbPreset(val label: String) {
    OFF("Off"),
    STUDIO("Studio"),
    WARM_HALL("Warm Hall"),
    CATHEDRAL("Cathedral"),
    PLATE("Plate")
}

enum class LyricAnimationStyle(val label: String) {
    KARAOKE_SWEEP("Karaoke Sweep"),
    BLUR_CINEMA("Blur Cinema"),
    WORD_FOCUS("Word Focus"),
    CLASSIC("Classic")
}

enum class AiProviderOption(val label: String, val defaultBaseUrl: String, val defaultModel: String) {
    FREE_TRANSLATE("Built-in Free", "", ""),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1/chat/completions", "openrouter/free"),
    API_ROUTE("API Route", "https://global.api-route.com/v1/chat/completions", "claude-fable-5-1"),
    AIML_API("AI/ML API", "https://api.aimlapi.com/v1/chat/completions", "openai/gpt-4o-mini"),
    CUSTOM_OPENAI("Custom OpenAI", "", "")
}

data class UserPreferences(
    val themeMode: NoirThemeMode = NoirThemeMode.DARK,
    val pureBlackBackground: Boolean = false,
    val dynamicArtworkTint: Boolean = true,
    val autoplayEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val favoriteGenres: Set<String> = emptySet(),
    val favoriteArtists: Set<String> = emptySet(),
    val skippedUpdateVersion: String = "",

    // Echo-Music Audio & DSP
    val equalizerEnabled: Boolean = false,
    val eqPresetId: String = "flat",
    val eqBandGainsDb: List<Float> = List(10) { 0f },
    val eqPreampDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val reverbPreset: ReverbPreset = ReverbPreset.OFF,
    val spatial8dEnabled: Boolean = false,
    val bassBoostStrength: Int = 0,
    val skipSilenceEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val volumeNormalization: Boolean = false,
    val pauseOnMute: Boolean = false,
    val resumeOnBluetooth: Boolean = false,

    // Streaming, Extensions & Offline
    val audioQuality: AudioQualityTier = AudioQualityTier.HIGH,
    val dataSaverMode: Boolean = false,
    val autoDownloadOnLike: Boolean = false,
    val autoDownloadCap: Int = 50,
    val wifiOnlyDownloads: Boolean = false,
    val customExtensionName: String = "",
    val customExtensionUrl: String = "",
    val preferExtensionAudio: Boolean = false,

    // Lyrics & AI
    val lyricAnimationStyle: LyricAnimationStyle = LyricAnimationStyle.KARAOKE_SWEEP,
    val lyricFontScale: Float = 1.0f,
    val lyricsTranslationEnabled: Boolean = false,
    val lyricsTargetLanguage: String = "en",
    val aiProvider: AiProviderOption = AiProviderOption.FREE_TRANSLATE,
    val aiApiKey: String = "",
    val aiBaseUrl: String = "",
    val aiModel: String = "",

    // Visuals, Crazy Animations & Personalization
    val beatReactiveLighting: Boolean = true,
    val squigglySliderEnabled: Boolean = true,
    val canvasVisualsEnabled: Boolean = true,
    val hidePlayerThumbnail: Boolean = false,
    val cropCircularArtwork: Boolean = false,
    val hideVideoNoise: Boolean = true,
    val uiDensityScale: Float = 1.0f,
    val highRefreshRate: Boolean = true,
    val echoBrainEnabled: Boolean = true,
    val interestOnboardingCompleted: Boolean = false
)
