package com.tejasjain.noir.playback.dsp

import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.tejasjain.noir.database.dao.EqProfileDao
import com.tejasjain.noir.database.entity.EqProfileEntity
import com.tejasjain.noir.domain.model.ReverbPreset
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.playback.BeatAnalyzerEngine
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class CustomEqProfile(
    val id: String,
    val name: String,
    val bandGainsDb: List<Float>,
    val preampDb: Float,
    val isCustom: Boolean
)

@OptIn(UnstableApi::class)
@Singleton
class AudioDspController @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val eqProfileDao: EqProfileDao,
    private val beatAnalyzerEngine: BeatAnalyzerEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val eqProcessors = CopyOnWriteArrayList<CustomEqualizerAudioProcessor>()
    private val widenerProcessors = CopyOnWriteArrayList<StereoWidenerAudioProcessor>()
    private val reverbProcessors = CopyOnWriteArrayList<SpatialReverbAudioProcessor>()
    private val silenceProcessors = CopyOnWriteArrayList<SilenceDetectorAudioProcessor>()

    private val _currentPrefs = MutableStateFlow(UserPreferences())
    val currentPrefs: StateFlow<UserPreferences> = _currentPrefs.asStateFlow()

    @Volatile private var silenceCallback: (() -> Unit)? = null

    val savedProfiles: Flow<List<CustomEqProfile>> = eqProfileDao.observeAll().map { entities ->
        entities.map { entity ->
            CustomEqProfile(
                id = entity.id,
                name = entity.name,
                bandGainsDb = entity.bandGainsCsv.split(',').mapNotNull { it.trim().toFloatOrNull() }
                    .let { parsed ->
                        if (parsed.size == 10) parsed else List(10) { parsed.getOrElse(it) { 0f } }
                    },
                preampDb = entity.preampDb,
                isCustom = entity.isCustom
            )
        }
    }

    init {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _currentPrefs.value = prefs
                pushToProcessors(prefs)
            }
        }
    }

    fun setOnLongSilenceListener(listener: (() -> Unit)?) {
        silenceCallback = listener
    }

    fun createAudioProcessors(): List<AudioProcessor> {
        val prefs = _currentPrefs.value
        val eq = CustomEqualizerAudioProcessor().apply {
            updateSettings(
                enabled = prefs.equalizerEnabled,
                bandGainsDb = prefs.eqBandGainsDb,
                preampDb = prefs.eqPreampDb,
                bassBoostStrength = prefs.bassBoostStrength,
                normalizationEnabled = prefs.volumeNormalization
            )
        }
        val widener = StereoWidenerAudioProcessor().apply {
            width = prefs.stereoWidth
        }
        val reverb = SpatialReverbAudioProcessor().apply {
            reverbPreset = prefs.reverbPreset
            spatial8dEnabled = prefs.spatial8dEnabled
        }
        val silence = SilenceDetectorAudioProcessor(
            onLongSilence = { silenceCallback?.invoke() },
            onAudioMeterFrame = { b, m, t, peak ->
                beatAnalyzerEngine.onPcmMeterFrame(b, m, t, peak)
            }
        ).apply {
            skipSilenceEnabled = prefs.skipSilenceEnabled
            meterEnabled = true
        }

        eqProcessors.add(eq)
        widenerProcessors.add(widener)
        reverbProcessors.add(reverb)
        silenceProcessors.add(silence)

        return listOf(eq, widener, reverb, silence)
    }

    fun clearRegisteredProcessors() {
        eqProcessors.clear()
        widenerProcessors.clear()
        reverbProcessors.clear()
        silenceProcessors.clear()
    }

    private fun pushToProcessors(prefs: UserPreferences) {
        eqProcessors.forEach {
            it.updateSettings(
                enabled = prefs.equalizerEnabled,
                bandGainsDb = prefs.eqBandGainsDb,
                preampDb = prefs.eqPreampDb,
                bassBoostStrength = prefs.bassBoostStrength,
                normalizationEnabled = prefs.volumeNormalization
            )
        }
        widenerProcessors.forEach { it.width = prefs.stereoWidth }
        reverbProcessors.forEach {
            it.reverbPreset = prefs.reverbPreset
            it.spatial8dEnabled = prefs.spatial8dEnabled
        }
        silenceProcessors.forEach {
            it.skipSilenceEnabled = prefs.skipSilenceEnabled
        }
    }

    fun isAnyDspActive(): Boolean {
        val p = _currentPrefs.value
        return p.equalizerEnabled || p.stereoWidth > 1.02f || p.reverbPreset != ReverbPreset.OFF ||
            p.spatial8dEnabled || p.bassBoostStrength > 0 || p.volumeNormalization
    }

    fun computeResponseCurveDb(frequenciesHz: List<Double>): List<Float> {
        val p = _currentPrefs.value
        val activeFilters = mutableListOf<BiquadFilter>()
        if (p.equalizerEnabled) {
            EqPresets.ISO_10_FREQUENCIES.forEachIndexed { idx, freq ->
                val gain = p.eqBandGainsDb.getOrElse(idx) { 0f }
                if (kotlin.math.abs(gain) > 0.05f) {
                    activeFilters.add(BiquadFilter(44100, freq.toDouble(), gain.toDouble(), 1.41, FilterType.PK))
                }
            }
        }
        if (p.bassBoostStrength > 0) {
            val boostDb = (p.bassBoostStrength / 1000.0) * 9.0
            activeFilters.add(BiquadFilter(44100, 85.0, boostDb, 0.85, FilterType.LSC))
        }
        val basePreamp = if (p.equalizerEnabled) p.eqPreampDb.toDouble() else 0.0
        return frequenciesHz.map { f ->
            var sum = basePreamp
            activeFilters.forEach { sum += it.magnitudeDbAt(f) }
            sum.toFloat().coerceIn(-15f, 15f)
        }
    }

    suspend fun saveCustomProfile(name: String, gains: List<Float>, preampDb: Float): CustomEqProfile {
        val id = "custom-${UUID.randomUUID()}"
        val cleanName = name.trim().ifEmpty { "Custom Curve" }
        val normalized = List(10) { idx -> gains.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
        val entity = EqProfileEntity(
            id = id,
            name = cleanName,
            bandGainsCsv = normalized.joinToString(","),
            preampDb = preampDb.coerceIn(-12f, 12f),
            isCustom = true
        )
        eqProfileDao.upsert(entity)
        preferencesRepository.setEqualizerEnabled(true)
        preferencesRepository.setEqProfile(id, normalized, preampDb)
        return CustomEqProfile(id, cleanName, normalized, preampDb, true)
    }

    suspend fun deleteCustomProfile(id: String) {
        eqProfileDao.deleteById(id)
    }
}
