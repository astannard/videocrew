package com.uppergrades.videoprodpro.gimbal

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.util.Log
import android.Manifest
import com.uppergrades.videoprodpro.domain.gimbal.DumlCodec
import com.uppergrades.videoprodpro.domain.gimbal.GimbalConnectionState
import com.uppergrades.videoprodpro.domain.gimbal.GimbalDriver
import com.uppergrades.videoprodpro.domain.gimbal.GimbalEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Driver for DJI Osmo Mobile gimbals over Bluetooth (DUML on service FFF0). Built and checked
 * against an Osmo Mobile 6; other Osmo Mobile models use the same message family and may work,
 * but nothing is guaranteed: gimbal control is experimental.
 *
 * No pairing is needed. Speed commands are re-sent about 25 times a second while movement is
 * wanted; each lasts only 0.2 s on the gimbal, so if the app stops sending, the gimbal stops.
 */
@SuppressLint("MissingPermission")
class OsmoMobileDriver(context: Context, private val scope: CoroutineScope) : GimbalDriver {

    override val label = "DJI Osmo Mobile"
    override val requiredPermissions = listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)

    private val appContext = context.applicationContext
    private val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter

    private val _state = MutableStateFlow<GimbalConnectionState>(GimbalConnectionState.Idle)
    override val state: StateFlow<GimbalConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<GimbalEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<GimbalEvent> = _events.asSharedFlow()

    private var framesReceived = 0

    private val _log = MutableStateFlow<List<String>>(emptyList())
    override val log: StateFlow<List<String>> = _log.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var scanCallback: ScanCallback? = null
    private var scanTimeout: Job? = null
    private var sender: Job? = null
    private var seq = 1

    @Volatile private var wantPan = 0.0
    @Volatile private var wantTilt = 0.0
    @Volatile private var stopFramesLeft = 0

    override fun note(message: String) {
        Log.i(TAG, message)
        _log.value = (_log.value + message).takeLast(60)
    }

    override fun connect() {
        val bt = adapter
        if (bt == null || !bt.isEnabled) {
            _state.value = GimbalConnectionState.Failed("Bluetooth is off. Turn it on and try again.")
            return
        }
        disconnect()
        // A gimbal already bonded to the phone may not advertise while it's connected elsewhere.
        bt.bondedDevices.orEmpty().firstOrNull { it.name?.let(::isOsmoName) == true }?.let {
            note("Found bonded ${it.name}; connecting without a scan")
            openGatt(it)
            return
        }
        val scanner = bt.bluetoothLeScanner ?: run {
            _state.value = GimbalConnectionState.Failed("Can't scan for Bluetooth devices on this phone.")
            return
        }
        _state.value = GimbalConnectionState.Searching
        note("Searching for an Osmo Mobile…")
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (!looksLikeOsmo(result)) return
                stopScan()
                note("Found ${result.device.name ?: result.device.address} (signal ${result.rssi} dBm)")
                openGatt(result.device)
            }

            override fun onScanFailed(errorCode: Int) {
                note("Scan failed: $errorCode")
                _state.value = GimbalConnectionState.Failed("Bluetooth scan failed (code $errorCode). Try again.")
            }
        }
        scanCallback = callback
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
        scanTimeout = scope.launch {
            delay(15_000L)
            if (_state.value == GimbalConnectionState.Searching) {
                stopScan()
                _state.value = GimbalConnectionState.Failed("Couldn't find the gimbal. Switch it on, close the DJI Mimo app and try again.")
            }
        }
    }

    /** Osmo Mobile names look like "OM6-XXXXXX"; "-IBC" is a discovery-only beacon. */
    private fun isOsmoName(name: String): Boolean =
        (name.startsWith("OM") || name.startsWith("Osmo", ignoreCase = true)) && !name.endsWith("-IBC")

    private fun looksLikeOsmo(result: ScanResult): Boolean {
        val record = result.scanRecord
        var score = 0
        val name = result.device.name ?: record?.deviceName
        if (name != null && isOsmoName(name)) score += 3
        if (record?.serviceUuids?.any { it.uuid == SERVICE } == true) score += 3
        if (record?.getManufacturerSpecificData(0x08AA) != null) score += 2
        return score >= 3
    }

    private fun stopScan() {
        scanTimeout?.cancel()
        scanCallback?.let { runCatching { adapter?.bluetoothLeScanner?.stopScan(it) } }
        scanCallback = null
    }

    private fun openGatt(device: BluetoothDevice) {
        val name = device.name ?: "Osmo Mobile"
        _state.value = GimbalConnectionState.Connecting(name)
        gatt = device.connectGatt(appContext, false, callback(name), BluetoothDevice.TRANSPORT_LE)
    }

    private fun callback(name: String) = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    note("Connected; asking for a larger packet size")
                    g.requestMtu(247)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    wantPan = 0.0
                    wantTilt = 0.0
                    sender?.cancel()
                    commandChar = null
                    note("Disconnected (status $status)")
                    if (_state.value !is GimbalConnectionState.Failed) {
                        _state.value = if (_state.value is GimbalConnectionState.Ready) GimbalConnectionState.Failed("The gimbal disconnected.") else GimbalConnectionState.Failed("Couldn't connect (status $status). Try again.")
                    }
                    g.close()
                    if (gatt == g) gatt = null
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            note("Packet size $mtu; looking for the gimbal's services")
            g.discoverServices()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(SERVICE)
            val events = service?.getCharacteristic(EVENTS)
            val commands = service?.getCharacteristic(COMMANDS)
            if (events == null || commands == null) {
                note("Service FFF0 not found (status $status)")
                _state.value = GimbalConnectionState.Failed("This doesn't look like an Osmo Mobile.")
                g.disconnect()
                return
            }
            commandChar = commands
            g.setCharacteristicNotification(events, true)
            val cccd = events.getDescriptor(CCCD)
            if (cccd != null) {
                g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                ready(name)
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            note("Listening for gimbal events (status $status)")
            ready(name)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            if (characteristic.uuid != EVENTS) return
            DumlCodec.parseAll(value).forEach { frame ->
                framesReceived += 1
                if (framesReceived % 25 == 1) _events.tryEmit(GimbalEvent.Traffic(framesReceived))
                when (val e = DumlCodec.decodeEvent(frame)) {
                    is DumlCodec.Event.Handle -> _events.tryEmit(
                        GimbalEvent.Handle(e.input.joystickX, e.input.joystickY, e.input.mPressed, e.input.triggerPressed),
                    )
                    is DumlCodec.Event.Battery -> _events.tryEmit(GimbalEvent.Battery(e.percent, e.charging))
                    is DumlCodec.Event.Orientation -> _events.tryEmit(GimbalEvent.Orientation(e.portrait))
                    is DumlCodec.Event.DeviceType -> if (e.code != lastModelCode) {
                        lastModelCode = e.code
                        _events.tryEmit(GimbalEvent.Model(modelName(e.code)))
                    }
                    null -> Unit
                }
            }
        }
    }

    private fun ready(name: String) {
        _state.value = GimbalConnectionState.Ready(name)
        note("Ready")
        startSender()
    }

    private var lastModelCode: Int? = null

    override fun setSpeed(panDegPerSec: Double, tiltDegPerSec: Double) {
        val stopping = panDegPerSec == 0.0 && tiltDegPerSec == 0.0
        if (stopping && (wantPan != 0.0 || wantTilt != 0.0)) stopFramesLeft = 3
        wantPan = panDegPerSec
        wantTilt = tiltDegPerSec
    }

    private fun startSender() {
        sender?.cancel()
        sender = scope.launch {
            while (isActive) {
                val pan = wantPan
                val tilt = wantTilt
                when {
                    pan != 0.0 || tilt != 0.0 -> write(DumlCodec.speedCommand(pan, tilt, nextSeq()))
                    stopFramesLeft > 0 -> {
                        stopFramesLeft -= 1
                        write(DumlCodec.stopCommand(nextSeq()))
                    }
                }
                delay(40L)
            }
        }
    }

    private fun nextSeq(): Int {
        seq = (seq + 1) and 0xFFFF
        return seq
    }

    private fun write(frame: ByteArray) {
        val g = gatt ?: return
        val c = commandChar ?: return
        val result = g.writeCharacteristic(c, frame, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
        if (result != BluetoothStatusCodes.SUCCESS && result != BluetoothStatusCodes.ERROR_GATT_WRITE_REQUEST_BUSY) {
            note("Write failed ($result)")
        }
    }

    override fun disconnect() {
        stopScan()
        wantPan = 0.0
        wantTilt = 0.0
        val g = gatt
        if (g != null && commandChar != null) {
            runCatching { write(DumlCodec.stopCommand(nextSeq())) }
        }
        sender?.cancel()
        sender = null
        commandChar = null
        gatt = null
        runCatching { g?.disconnect() }
        runCatching { g?.close() }
        if (_state.value !is GimbalConnectionState.Failed) _state.value = GimbalConnectionState.Idle
    }

    companion object {
        private const val TAG = "OsmoMobileDriver"

        /** Model codes reported in message 04/1C, from public protocol notes. */
        fun modelName(code: Int): String = when (code) {
            0x47 -> "Osmo Mobile 6"
            0x6A -> "Osmo Mobile 7"
            else -> "Osmo Mobile (model code 0x%02X, untested)".format(code)
        }

        val SERVICE: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
        val EVENTS: UUID = UUID.fromString("0000fff4-0000-1000-8000-00805f9b34fb")
        val COMMANDS: UUID = UUID.fromString("0000fff5-0000-1000-8000-00805f9b34fb")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
