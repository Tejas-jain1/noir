package com.tejasjain.noir.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.tejasjain.noir.domain.model.AudioQualityTier
import com.tejasjain.noir.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class OutputDeviceType(val label: String) {
    USB_DAC("USB DAC"),
    BLUETOOTH("Bluetooth"),
    WIRED_HEADSET("Wired"),
    SPEAKER("Speaker")
}

data class AudioPipelineInfo(
    val deviceName: String = "Device Speaker",
    val deviceType: OutputDeviceType = OutputDeviceType.SPEAKER,
    val sampleRateHz: Int = 44100,
    val channelCount: Int = 2,
    val bitrateKbps: Int = 320,
    val codecLabel: String = "AAC / PCM",
    val isHiRes: Boolean = false,
    val isDspProcessing: Boolean = false
)

@Singleton
class AudioPipelineTelemetry @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _info = MutableStateFlow(AudioPipelineInfo())
    val info: StateFlow<AudioPipelineInfo> = _info.asStateFlow()

    @Volatile private var onBluetoothReconnected: (() -> Unit)? = null
    private var hadBluetoothBefore = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val bluetoothAdded = addedDevices?.any { isBluetoothType(it.type) } == true
            refreshOutputDevice()
            if (bluetoothAdded && !hadBluetoothBefore) {
                onBluetoothReconnected?.invoke()
            }
            hadBluetoothBefore = _info.value.deviceType == OutputDeviceType.BLUETOOTH
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputDevice()
            hadBluetoothBefore = _info.value.deviceType == OutputDeviceType.BLUETOOTH
        }
    }

    init {
        refreshOutputDevice()
        hadBluetoothBefore = _info.value.deviceType == OutputDeviceType.BLUETOOTH
        runCatching { audioManager.registerAudioDeviceCallback(deviceCallback, null) }
    }

    fun setBluetoothReconnectListener(listener: (() -> Unit)?) {
        onBluetoothReconnected = listener
    }

    fun refreshOutputDevice() {
        val outputs = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
        if (outputs.isNullOrEmpty()) return

        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_LINE_ANALOG
        }
        val bluetooth = outputs.firstOrNull { isBluetoothType(it.type) }
        val chosen = usb ?: wired ?: bluetooth ?: outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        } ?: outputs.first()

        val type = when {
            usb != null -> OutputDeviceType.USB_DAC
            wired != null -> OutputDeviceType.WIRED_HEADSET
            bluetooth != null -> OutputDeviceType.BLUETOOTH
            else -> OutputDeviceType.SPEAKER
        }
        val name = chosen.productName?.toString()?.takeIf { it.isNotBlank() } ?: type.label

        _info.update { prev ->
            prev.copy(deviceName = name, deviceType = type)
        }
    }

    fun updateTrackFormat(
        song: Song?,
        sampleRateHz: Int,
        channelCount: Int,
        codec: String?,
        qualityTier: AudioQualityTier,
        isDspActive: Boolean
    ) {
        val sr = sampleRateHz.takeIf { it > 0 } ?: 44100
        val ch = channelCount.takeIf { it > 0 } ?: 2
        val mime = song?.mimeType.orEmpty()
        val codecName = when {
            !codec.isNullOrBlank() -> codec.uppercase()
            mime.contains("flac", ignoreCase = true) -> "FLAC"
            mime.contains("mp4", ignoreCase = true) || mime.contains("aac", ignoreCase = true) -> "AAC-LC"
            mime.contains("mpeg", ignoreCase = true) || mime.contains("mp3", ignoreCase = true) -> "MP3"
            song?.contentUri?.contains("320", ignoreCase = true) == true -> "AAC 320"
            else -> "AAC"
        }
        val isLossless = codecName.contains("FLAC") || codecName.contains("ALAC") || codecName.contains("WAV") || sr > 48000
        val bitrate = when {
            isLossless -> 1411
            song?.contentUri?.contains("320", ignoreCase = true) == true -> 320
            song?.contentUri?.contains("160", ignoreCase = true) == true -> 160
            song?.contentUri?.contains("96", ignoreCase = true) == true -> 96
            else -> qualityTier.bitrateKbps
        }
        _info.update {
            it.copy(
                sampleRateHz = sr,
                channelCount = ch,
                bitrateKbps = bitrate,
                codecLabel = codecName,
                isHiRes = isLossless || sr >= 48000 || bitrate >= 320,
                isDspProcessing = isDspActive
            )
        }
    }

    private fun isBluetoothType(type: Int): Boolean {
        val isBle = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            isBle
    }
}
