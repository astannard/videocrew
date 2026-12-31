package com.uppergrades.videoprodpro.gimbal

import com.uppergrades.videoprodpro.domain.gimbal.GimbalConnectionState
import com.uppergrades.videoprodpro.domain.gimbal.GimbalDriver
import com.uppergrades.videoprodpro.domain.gimbal.GimbalEvent
import com.uppergrades.videoprodpro.domain.gimbal.SimulatedGimbal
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

/**
 * A pretend gimbal for practising the screens: nothing real moves. Unlike real drivers it knows
 * its own angles, so the screens read [angles] instead of the phone's motion sensor.
 */
class SimulatedGimbalDriver(private val scope: CoroutineScope) : GimbalDriver {
    override val label = "Practice (no gimbal)"
    override val requiredPermissions: List<String> = emptyList()

    private val sim = SimulatedGimbal()
    private var job: Job? = null

    private val _state = MutableStateFlow<GimbalConnectionState>(GimbalConnectionState.Idle)
    override val state: StateFlow<GimbalConnectionState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<GimbalEvent>(extraBufferCapacity = 8)
    override val events: SharedFlow<GimbalEvent> = _events.asSharedFlow()
    private val _log = MutableStateFlow<List<String>>(emptyList())
    override val log: StateFlow<List<String>> = _log.asStateFlow()

    private val _angles = MutableStateFlow(0.0 to 0.0)
    /** Pan and tilt in degrees. */
    val angles: StateFlow<Pair<Double, Double>> = _angles.asStateFlow()

    override fun connect() {
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                sim.step(10.0)
                _angles.value = sim.panDeg to sim.tiltDeg
                delay(10L)
            }
        }
        _state.value = GimbalConnectionState.Ready("Practice gimbal")
        _events.tryEmit(GimbalEvent.Model("Practice gimbal"))
        note("Practice gimbal ready: nothing real moves")
    }

    override fun disconnect() {
        sim.command(0.0, 0.0, 0.0)
        job?.cancel()
        job = null
        _state.value = GimbalConnectionState.Idle
    }

    override fun setSpeed(panDegPerSec: Double, tiltDegPerSec: Double) {
        // Re-sent by the caller about 25 times a second, like a real gimbal.
        sim.command(panDegPerSec, tiltDegPerSec)
    }

    fun zero() {
        sim.panDeg = 0.0
        sim.tiltDeg = 0.0
    }

    override fun note(message: String) {
        _log.value = (_log.value + message).takeLast(60)
    }
}

/** The drivers the app offers. Experimental: none is guaranteed to work with a given gimbal. */
object GimbalDrivers {
    enum class Kind(val label: String) {
        OSMO_MOBILE("DJI Osmo Mobile"),
        PRACTICE("Practice (no gimbal)"),
    }

    fun create(kind: Kind, context: android.content.Context, scope: CoroutineScope): GimbalDriver = when (kind) {
        Kind.OSMO_MOBILE -> OsmoMobileDriver(context, scope)
        Kind.PRACTICE -> SimulatedGimbalDriver(scope)
    }
}
