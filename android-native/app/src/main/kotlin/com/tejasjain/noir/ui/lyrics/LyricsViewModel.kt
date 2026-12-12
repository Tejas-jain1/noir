package com.tejasjain.noir.ui.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.LyricsDocument
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.LyricsRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.lyrics.LrcParser
import com.tejasjain.noir.network.lyrics.LyricsTranslationService
import com.tejasjain.noir.playback.BeatAnalyzerEngine
import com.tejasjain.noir.playback.BeatSnapshot
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LyricsUiState(
    val song: Song? = null,
    val isLoading: Boolean = false,
    val lyrics: LyricsDocument? = null,
    val activeLineIndex: Int = -1,
    val positionMs: Long = 0L,
    val errorMessage: String? = null,
    val translatedLines: List<String> = emptyList(),
    val isTranslating: Boolean = false,
    val translationEnabled: Boolean = false,
    val targetLanguage: String = "en",
    val animationStyle: LyricAnimationStyle = LyricAnimationStyle.KARAOKE_SWEEP,
    val fontScale: Float = 1.0f,
    val beatReactiveLighting: Boolean = true
)

@HiltViewModel
class LyricsViewModel @Inject constructor(
    private val playerController: PlayerController,
    private val lyricsRepository: LyricsRepository,
    private val translationService: LyricsTranslationService,
    private val preferencesRepository: PreferencesRepository,
    beatAnalyzerEngine: BeatAnalyzerEngine
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    private val translatedLines = MutableStateFlow<List<String>>(emptyList())
    private val isTranslating = MutableStateFlow(false)
    private var lastTranslatedKey: String? = null

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState
    val beatSnapshot: StateFlow<BeatSnapshot> = beatAnalyzerEngine.snapshot

    @OptIn(ExperimentalCoroutinesApi::class)
    private val lyricsLoadFlow = combine(
        playbackState.distinctUntilChangedBy { it.currentSong?.id },
        reloadTrigger
    ) { state, _ -> state.currentSong }
        .flatMapLatest { song ->
            flow {
                if (song == null) {
                    translatedLines.value = emptyList()
                    lastTranslatedKey = null
                    emit(Triple<Song?, Boolean, Pair<LyricsDocument?, String?>>(null, false, null to null))
                    return@flow
                }
                translatedLines.value = emptyList()
                lastTranslatedKey = null
                emit(Triple(song, true, null to null))
                val result = lyricsRepository.getLyricsForSong(song)
                result.fold(
                    onSuccess = { doc ->
                        emit(Triple(song, false, doc to null))
                    },
                    onFailure = { err ->
                        emit(Triple(song, false, null to (err.localizedMessage ?: "Failed to load lyrics.")))
                    }
                )
            }
        }

    private val translationMetaFlow = combine(
        preferencesRepository.preferences,
        translatedLines,
        isTranslating
    ) { prefs, trans, translating ->
        Triple(prefs, trans, translating)
    }

    val uiState: StateFlow<LyricsUiState> = combine(
        lyricsLoadFlow,
        playbackState,
        translationMetaFlow
    ) { (song, loading, docAndErr), state, (prefs, trans, translating) ->
        val (doc, err) = docAndErr
        val activeIndex = if (doc != null && doc.hasSyncedLyrics) {
            LrcParser.findActiveLineIndex(doc.syncedLines, state.positionMs)
        } else {
            -1
        }

        if (song != null && doc != null && prefs.lyricsTranslationEnabled) {
            val cacheKey = "${song.id}_${prefs.lyricsTargetLanguage}"
            if (lastTranslatedKey != cacheKey && !translating) {
                triggerTranslation(song, doc, prefs)
            }
        }

        LyricsUiState(
            song = song,
            isLoading = loading,
            lyrics = doc,
            activeLineIndex = activeIndex,
            positionMs = state.positionMs,
            errorMessage = err,
            translatedLines = if (prefs.lyricsTranslationEnabled) trans else emptyList(),
            isTranslating = translating,
            translationEnabled = prefs.lyricsTranslationEnabled,
            targetLanguage = prefs.lyricsTargetLanguage,
            animationStyle = prefs.lyricAnimationStyle,
            fontScale = prefs.lyricFontScale,
            beatReactiveLighting = prefs.beatReactiveLighting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LyricsUiState()
    )

    private fun triggerTranslation(song: Song, doc: LyricsDocument, prefs: UserPreferences) {
        val rawLines = if (doc.hasSyncedLyrics) {
            doc.syncedLines.map { it.text }
        } else {
            doc.plainLyrics.orEmpty().lines().filter { it.isNotBlank() }
        }
        if (rawLines.isEmpty()) return

        val key = "${song.id}_${prefs.lyricsTargetLanguage}"
        lastTranslatedKey = key
        viewModelScope.launch {
            isTranslating.value = true
            translationService.translateLines(
                trackId = song.id,
                lines = rawLines,
                targetLanguageCode = prefs.lyricsTargetLanguage,
                prefs = prefs
            ).onSuccess { result ->
                if (lastTranslatedKey == key) {
                    translatedLines.value = result
                }
            }
            isTranslating.value = false
        }
    }

    fun toggleTranslation() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val next = !prefs.lyricsTranslationEnabled
            lastTranslatedKey = null
            preferencesRepository.setLyricsTranslation(next, prefs.lyricsTargetLanguage)
        }
    }

    fun setTargetLanguage(code: String) {
        viewModelScope.launch {
            lastTranslatedKey = null
            translatedLines.value = emptyList()
            preferencesRepository.setLyricsTranslation(true, code)
        }
    }

    fun cycleAnimationStyle() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val entries = LyricAnimationStyle.entries
            val next = entries[(entries.indexOf(prefs.lyricAnimationStyle) + 1) % entries.size]
            preferencesRepository.setLyricAnimationStyle(next)
        }
    }

    fun setAnimationStyle(style: LyricAnimationStyle) {
        viewModelScope.launch {
            preferencesRepository.setLyricAnimationStyle(style)
        }
    }

    fun seekToMs(timestampMs: Long) = playerController.seekTo(timestampMs)

    fun retry() {
        lastTranslatedKey = null
        translatedLines.value = emptyList()
        reloadTrigger.value += 1
    }
}
