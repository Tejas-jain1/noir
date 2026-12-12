package com.tejasjain.noir.playback

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val pauseAtEndOfTrack: Boolean = false
)

@Singleton
class SleepTimer @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var triggerAtMs: Long = -1L

    @Volatile private var onFadeOutAndPause: (suspend () -> Unit)? = null

    fun setFadePauseHandler(handler: suspend () -> Unit) {
        onFadeOutAndPause = handler
    }

    fun startMinutes(minutes: Int) {
        timerJob?.cancel()
        if (minutes <= 0) {
            startEndOfTrack()
            return
        }
        val durationMs = minutes.minutes.inWholeMilliseconds
        triggerAtMs = System.currentTimeMillis() + durationMs
        _state.value = SleepTimerState(isActive = true, remainingMs = durationMs, pauseAtEndOfTrack = false)

        timerJob = scope.launch {
            while (isActive) {
                val left = (triggerAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                if (left <= 0L) {
                    _state.value = SleepTimerState()
                    triggerAtMs = -1L
                    onFadeOutAndPause?.invoke()
                    break
                }
                _state.value = SleepTimerState(isActive = true, remainingMs = left, pauseAtEndOfTrack = false)
                delay(1000L)
            }
        }
    }

    fun startEndOfTrack() {
        timerJob?.cancel()
        triggerAtMs = -1L
        _state.value = SleepTimerState(isActive = true, remainingMs = 0L, pauseAtEndOfTrack = true)
    }

    fun onTrackEndedOrTransitioned() {
        if (_state.value.pauseAtEndOfTrack) {
            clear()
            scope.launch {
                onFadeOutAndPause?.invoke()
            }
        }
    }

    fun clear() {
        timerJob?.cancel()
        timerJob = null
        triggerAtMs = -1L
        _state.value = SleepTimerState()
    }
}
