package com.uppergrades.videoprodpro.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

enum class MicConnectionType {
    USB,
    BLUETOOTH_LE,
    BLUETOOTH_SCO,
    WIRED,
    BUILT_IN,
}

data class AudioInputOption(
    val deviceId: Int,
    val name: String,
    val connectionType: MicConnectionType,
    val isExternal: Boolean,
    val isDjiLikely: Boolean,
) {
    val badgeLabel: String
        get() = when (connectionType) {
            MicConnectionType.USB -> "USB-C"
            MicConnectionType.BLUETOOTH_LE -> "BT LE"
            MicConnectionType.BLUETOOTH_SCO -> "Bluetooth"
            MicConnectionType.WIRED -> "Wired"
            MicConnectionType.BUILT_IN -> "Internal"
        }
}

class AudioInputManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val routingExecutor = Executors.newSingleThreadExecutor()

    private val _availableInputs = MutableStateFlow<List<AudioInputOption>>(emptyList())
    val availableInputs: StateFlow<List<AudioInputOption>> = _availableInputs.asStateFlow()

    private val _selectedInput = MutableStateFlow<AudioInputOption?>(null)
    val selectedInput: StateFlow<AudioInputOption?> = _selectedInput.asStateFlow()

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private var userManuallySelectedId: Int? = null
    private var monitorJob: Job? = null
    private var isRegistered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshDevices()
        }
    }

    fun startObservingDevices() {
        if (!isRegistered) {
            audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
            isRegistered = true
        }
        refreshDevices()
    }

    fun stopObservingDevices() {
        stopLevelMonitor()
        deactivateRouting()
        if (isRegistered) {
            runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
            isRegistered = false
        }
    }

    fun refreshDevices() {
        val inputDevices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val commDevices = runCatching { audioManager.availableCommunicationDevices }.getOrDefault(emptyList())

        val collected = LinkedHashMap<Int, AudioInputOption>()

        for (device in inputDevices) {
            val mapped = mapAudioDevice(device) ?: continue
            collected[mapped.deviceId] = mapped
        }

        // Also surface BLE/SCO communication headsets (e.g., DJI Mic 2 / Mic Mini over Bluetooth)
        for (device in commDevices) {
            if (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            ) {
                if (!collected.containsKey(device.id)) {
                    mapAudioDevice(device)?.let { collected[it.deviceId] = it }
                }
            }
        }

        val sorted = collected.values.sortedWith(
            compareBy<AudioInputOption> { priorityOrder(it) }
                .thenBy { it.name.lowercase() },
        )
        _availableInputs.value = sorted

        val manual = userManuallySelectedId?.let { id -> sorted.find { it.deviceId == id } }
        if (manual != null) {
            _selectedInput.value = manual
        } else {
            // Auto-prefer connected external mic (e.g., DJI Mic USB-C RX or Bluetooth)
            _selectedInput.value = sorted.firstOrNull()
        }
    }

    fun selectInput(option: AudioInputOption) {
        userManuallySelectedId = option.deviceId
        _selectedInput.value = option
    }

    fun updateRecordingAmplitude(amplitude: Double) {
        // CameraX AudioStats.audioAmplitude is 0.0..1.0 (or > 1.0 on some devices)
        val normalized = amplitude.toFloat().coerceIn(0f, 1f)
        _inputLevel.value = normalized
    }

    suspend fun activateRoutingForRecording(): Boolean {
        val selected = _selectedInput.value ?: return false
        return when (selected.connectionType) {
            MicConnectionType.BLUETOOTH_LE,
            MicConnectionType.BLUETOOTH_SCO -> routeToBluetoothCommunicationDevice(selected)
            MicConnectionType.USB,
            MicConnectionType.WIRED,
            MicConnectionType.BUILT_IN -> {
                deactivateRouting()
                true
            }
        }
    }

    fun deactivateRouting() {
        runCatching {
            audioManager.clearCommunicationDevice()
            if (audioManager.mode != AudioManager.MODE_NORMAL) {
                audioManager.mode = AudioManager.MODE_NORMAL
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLevelMonitor(scope: CoroutineScope) {
        stopLevelMonitor()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            _inputLevel.value = 0f
            return
        }

        monitorJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuf <= 0) return@launch

            val selected = _selectedInput.value
            val isBluetooth = selected?.connectionType == MicConnectionType.BLUETOOTH_LE ||
                selected?.connectionType == MicConnectionType.BLUETOOTH_SCO
            val audioSource = if (isBluetooth) {
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            } else {
                MediaRecorder.AudioSource.CAMCORDER
            }

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord.Builder()
                    .setAudioSource(audioSource)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()

                val targetInfo = findAudioDeviceInfo(selected?.deviceId)
                if (targetInfo != null) {
                    recorder.preferredDevice = targetInfo
                }

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    return@launch
                }

                val buffer = ShortArray(minBuf / 2)
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val sample = buffer[i].toDouble() / Short.MAX_VALUE
                            sumSquares += sample * sample
                        }
                        val rms = sqrt(sumSquares / read)
                        // Boost slightly for readable voice VU feedback
                        val level = (rms * 3.2).toFloat().coerceIn(0f, 1f)
                        _inputLevel.value = level
                    } else {
                        delay(40)
                    }
                }
            } catch (_: Exception) {
                _inputLevel.value = 0f
            } finally {
                runCatching {
                    recorder?.stop()
                    recorder?.release()
                }
                _inputLevel.value = 0f
            }
        }
    }

    fun stopLevelMonitor() {
        monitorJob?.cancel()
        monitorJob = null
        _inputLevel.value = 0f
    }

    private suspend fun routeToBluetoothCommunicationDevice(option: AudioInputOption): Boolean {
        val hasBtPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasBtPermission) return false

        val commDevices = runCatching { audioManager.availableCommunicationDevices }.getOrDefault(emptyList())
        val targetDevice = commDevices.find { it.id == option.deviceId }
            ?: commDevices.find {
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            ?: return false

        return runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (audioManager.communicationDevice?.id == targetDevice.id) {
                return@runCatching true
            }
            val requested = audioManager.setCommunicationDevice(targetDevice)
            if (!requested) {
                deactivateRouting()
                return@runCatching false
            }

            withTimeoutOrNull(1500L) {
                suspendCancellableCoroutine { cont ->
                    val listener = object : AudioManager.OnCommunicationDeviceChangedListener {
                        override fun onCommunicationDeviceChanged(active: AudioDeviceInfo?) {
                            if (active?.id == targetDevice.id && cont.isActive) {
                                audioManager.removeOnCommunicationDeviceChangedListener(this)
                                cont.resume(true)
                            }
                        }
                    }
                    audioManager.addOnCommunicationDeviceChangedListener(routingExecutor, listener)
                    cont.invokeOnCancellation {
                        runCatching { audioManager.removeOnCommunicationDeviceChangedListener(listener) }
                    }
                    if (audioManager.communicationDevice?.id == targetDevice.id && cont.isActive) {
                        runCatching { audioManager.removeOnCommunicationDeviceChangedListener(listener) }
                        cont.resume(true)
                    }
                }
            } ?: true
        }.getOrDefault(false)
    }

    private fun findAudioDeviceInfo(deviceId: Int?): AudioDeviceInfo? {
        if (deviceId == null) return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).find { it.id == deviceId }
    }

    private fun mapAudioDevice(device: AudioDeviceInfo): AudioInputOption? {
        val type = when (device.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> MicConnectionType.USB
            AudioDeviceInfo.TYPE_BLE_HEADSET -> MicConnectionType.BLUETOOTH_LE
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MicConnectionType.BLUETOOTH_SCO
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> MicConnectionType.WIRED
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> MicConnectionType.BUILT_IN
            else -> return null
        }

        val rawName = device.productName?.toString()?.trim().orEmpty()
        val displayName = when {
            rawName.isNotBlank() && !rawName.equals(android.os.Build.MODEL, ignoreCase = true) -> rawName
            type == MicConnectionType.USB -> "USB-C External Mic"
            type == MicConnectionType.BLUETOOTH_LE -> "Bluetooth LE Mic"
            type == MicConnectionType.BLUETOOTH_SCO -> "Bluetooth Mic"
            type == MicConnectionType.WIRED -> "Wired Microphone"
            else -> "Built-in Microphone"
        }

        val isDjiLikely = displayName.contains("dji", ignoreCase = true) ||
            displayName.contains("mic", ignoreCase = true) && type != MicConnectionType.BUILT_IN

        return AudioInputOption(
            deviceId = device.id,
            name = displayName,
            connectionType = type,
            isExternal = type != MicConnectionType.BUILT_IN,
            isDjiLikely = isDjiLikely,
        )
    }

    private fun priorityOrder(option: AudioInputOption): Int = when {
        option.isDjiLikely && option.connectionType == MicConnectionType.USB -> 0
        option.connectionType == MicConnectionType.USB -> 1
        option.isDjiLikely && option.connectionType == MicConnectionType.BLUETOOTH_LE -> 2
        option.isDjiLikely && option.connectionType == MicConnectionType.BLUETOOTH_SCO -> 3
        option.connectionType == MicConnectionType.WIRED -> 4
        option.connectionType == MicConnectionType.BLUETOOTH_LE -> 5
        option.connectionType == MicConnectionType.BLUETOOTH_SCO -> 6
        else -> 7
    }
}
