package com.tejasjain.noir.ui.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.LyricsDocument
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LyricsRepository
import com.tejasjain.noir.network.lyrics.LrcParser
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class LyricsUiState(
    val song: Song? = null,
    val isLoading: Boolean = false,
    val lyrics: LyricsDocument? = null,
    val activeLineIndex: Int = -1,
    val errorMessage: String? = null
)

@HiltViewModel
class LyricsViewModel @Inject constructor(
    private val playerController: PlayerController,
    private val lyricsRepository: LyricsRepository
) : ViewModel() {

    private val reloadTrigger = MutableStateFlow(0)
    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    @OptIn(ExperimentalCoroutinesApi::class)
    private val lyricsLoadFlow = combine(
        playbackState.distinctUntilChangedBy { it.currentSong?.id },
        reloadTrigger
    ) { state, _ -> state.currentSong }
        .flatMapLatest { song ->
            flow {
                if (song == null) {
                    emit(Triple<Song?, Boolean, Pair<LyricsDocument?, String?>>(null, false, null to null))
                    return@flow
                }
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

    val uiState: StateFlow<LyricsUiState> = combine(
        lyricsLoadFlow,
        playbackState
    ) { (song, loading, docAndErr), state ->
        val (doc, err) = docAndErr
        val activeIndex = if (doc != null && doc.hasSyncedLyrics) {
            LrcParser.findActiveLineIndex(doc.syncedLines, state.positionMs)
        } else {
            -1
        }
        LyricsUiState(
            song = song,
            isLoading = loading,
            lyrics = doc,
            activeLineIndex = activeIndex,
            errorMessage = err
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LyricsUiState()
    )

    fun seekToMs(timestampMs: Long) = playerController.seekTo(timestampMs)

    fun retry() {
        reloadTrigger.value += 1
    }
}
