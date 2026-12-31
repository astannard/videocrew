package com.uppergrades.videoprodpro.gimbal

import android.content.Context
import android.util.Log
import com.uppergrades.videoprodpro.domain.gimbal.GimbalDriver
import com.uppergrades.videoprodpro.domain.gimbal.GimbalEvent
import com.uppergrades.videoprodpro.domain.gimbal.GimbalMove
import com.uppergrades.videoprodpro.domain.gimbal.MoveFollower
import com.uppergrades.videoprodpro.domain.gimbal.PanDirection
import com.uppergrades.videoprodpro.domain.gimbal.PanPlan
import com.uppergrades.videoprodpro.domain.gimbal.PanPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Drives the gimbal test screen through whichever [GimbalDriver] is chosen, plus the phone's heading:
 * hold-to-move, the direction check and the pan test. Everything is logged under the tag
 * "GimbalTest" so a test session can be read back afterwards.
 */
class GimbalTestController(context: Context, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private val _driver = MutableStateFlow(GimbalDrivers.create(GimbalDrivers.Kind.OSMO_MOBILE, appContext, scope))
    val driver: StateFlow<GimbalDriver> = _driver.asStateFlow()
    private val connection: GimbalDriver get() = _driver.value
    val sensor = PhoneHeadingSensor(context)
    private val prefs = context.applicationContext.getSharedPreferences("gimbal_test", Context.MODE_PRIVATE)

    data class Angles(val panDeg: Double, val tiltDeg: Double)

    enum class Question { DID_IT_TURN_RIGHT, DID_IT_TILT_UP }

    data class UiState(
        val kind: GimbalDrivers.Kind = GimbalDrivers.Kind.OSMO_MOBILE,
        val model: String? = null,
        val messages: Int = 0,
        val angles: Angles? = null,
        val battery: Int? = null,
        val joystickX: Float = 0f,
        val joystickY: Float = 0f,
        val status: String = "",
        val busy: Boolean = false,
        val question: Question? = null,
        val startPan: Double? = null,
        val endPan: Double? = null,
        val tiltAtStart: Double? = null,
        val direction: PanDirection = PanDirection.RIGHT,
        val seconds: Double = 10.0,
        val backToStartAfter: Boolean = true,
        val plan: PanPlan? = null,
        val lastRunError: Double? = null,
        val panWireSign: Int = 1,
        val tiltWireSign: Int = 1,
        val panSensorSign: Int = 1,
        val tiltSensorSign: Int = 1,
    )

    private val _ui = MutableStateFlow(
        UiState(
            panWireSign = prefs.getInt(KEY_PAN_WIRE, 1),
            tiltWireSign = prefs.getInt(KEY_TILT_WIRE, 1),
            panSensorSign = prefs.getInt(KEY_PAN_SENSOR, 1),
            tiltSensorSign = prefs.getInt(KEY_TILT_SENSOR, 1),
        ),
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private val simulate: Boolean get() = _ui.value.kind == GimbalDrivers.Kind.PRACTICE
    private var moveJob: Job? = null
    private var answer: ((Boolean) -> Unit)? = null

    init {
        applySigns()
        sensor.start()
        scope.launch {
            sensor.heading.collect { h ->
                if (h != null && !simulate) update { it.copy(angles = Angles(h.panDeg, h.tiltDeg)) }
            }
        }
        scope.launch {
            _driver.flatMapLatest { d -> (d as? SimulatedGimbalDriver)?.angles ?: flowOf(null) }.collect { a ->
                if (a != null && simulate) update { it.copy(angles = Angles(a.first, a.second)) }
            }
        }
        scope.launch {
            _driver.flatMapLatest { it.events }.collect { e ->
                when (e) {
                    is GimbalEvent.Battery -> update { it.copy(battery = e.percent) }
                    is GimbalEvent.Model -> {
                        update { it.copy(model = e.name) }
                        log("Model: ${e.name}")
                    }
                    is GimbalEvent.Handle -> update { it.copy(joystickX = e.joystickX, joystickY = e.joystickY) }
                    is GimbalEvent.Orientation -> log("Gimbal reports ${if (e.portrait) "portrait" else "landscape"}")
                    is GimbalEvent.Traffic -> update { it.copy(messages = e.messagesReceived) }
                }
            }
        }
        if (!sensor.isAvailable) log("This phone has no rotation sensor: pans will not be accurate")
    }

    private inline fun update(f: (UiState) -> UiState) {
        _ui.value = f(_ui.value)
    }

    private fun log(message: String) {
        Log.i(TAG, message)
        connection.note(message)
    }

    private fun status(message: String) {
        log(message)
        update { it.copy(status = message) }
    }

    private fun applySigns() {
        val s = _ui.value
        sensor.panSign = s.panSensorSign
        sensor.tiltSign = s.tiltSensorSign
        prefs.edit()
            .putInt(KEY_PAN_WIRE, s.panWireSign)
            .putInt(KEY_TILT_WIRE, s.tiltWireSign)
            .putInt(KEY_PAN_SENSOR, s.panSensorSign)
            .putInt(KEY_TILT_SENSOR, s.tiltSensorSign)
            .apply()
    }

    /** Switches gimbal driver; the old one is stopped and disconnected first. */
    fun choose(kind: GimbalDrivers.Kind) {
        if (kind == _ui.value.kind) return
        stopAll()
        connection.disconnect()
        _driver.value = GimbalDrivers.create(kind, appContext, scope)
        update { it.copy(kind = kind, startPan = null, endPan = null, plan = null, model = null, battery = null, messages = 0, angles = null) }
        if (kind == GimbalDrivers.Kind.PRACTICE) {
            connection.connect()
        } else {
            sensor.heading.value?.let { h -> update { it.copy(angles = Angles(h.panDeg, h.tiltDeg)) } }
        }
        status("Using: ${kind.label}")
    }

    fun connect() = connection.connect()
    fun disconnect() {
        stopAll()
        connection.disconnect()
    }

    fun zeroHere() {
        val d = connection
        if (d is SimulatedGimbalDriver) d.zero() else sensor.zeroHere()
        update { it.copy(startPan = null, endPan = null, plan = null) }
        log("Heading zeroed")
    }

    /** Pan right + / tilt up +, in degrees a second, in the app's signs. */
    private fun drive(pan: Double, tilt: Double) {
        val s = _ui.value
        if (simulate) {
            connection.setSpeed(pan, tilt)
        } else {
            connection.setSpeed(pan * s.panWireSign, tilt * s.tiltWireSign)
        }
    }

    private var jogJob: Job? = null

    fun jog(pan: Double, tilt: Double) {
        moveJob?.cancel()
        jogJob?.cancel()
        log("Hold-to-move pan ${"%.0f".format(pan)} °/s, tilt ${"%.0f".format(tilt)} °/s")
        jogJob = scope.launch {
            while (isActive) {
                drive(pan, tilt)
                delay(40L)
            }
        }
    }

    fun stopJog() {
        jogJob?.cancel()
        jogJob = null
        drive(0.0, 0.0)
    }

    fun stopAll() {
        moveJob?.cancel()
        moveJob = null
        stopJog()
        update { it.copy(busy = false) }
    }

    private fun anglesNow(): Angles? = _ui.value.angles

    fun answer(yes: Boolean) {
        val a = answer ?: return
        answer = null
        update { it.copy(question = null) }
        a(yes)
    }

    /**
     * The direction check: turns right for a second, asks whether it really went right, and
     * compares with what the phone's sensor saw; then the same for tilt up.
     */
    fun checkDirections() {
        if (_ui.value.busy) return
        moveJob?.cancel()
        moveJob = scope.launch {
            update { it.copy(busy = true) }
            status("Direction check: turning RIGHT for one second…")
            val panBefore = anglesNow()?.panDeg ?: 0.0
            runFor(15.0, 0.0, 1_000L)
            delay(500L)
            val panSeen = (anglesNow()?.panDeg ?: 0.0) - panBefore
            log("Sensor saw pan change of ${"%.1f".format(panSeen)}°")
            val wentRight = ask(Question.DID_IT_TURN_RIGHT)
            val newPanWire = if (wentRight) _ui.value.panWireSign else -_ui.value.panWireSign
            val actuallyRight = wentRight
            val sensorOk = (panSeen > 0) == actuallyRight
            val newPanSensor = if (abs(panSeen) < 2.0) _ui.value.panSensorSign else if (sensorOk) _ui.value.panSensorSign else -_ui.value.panSensorSign
            log("Pan: turned ${if (wentRight) "right" else "left"}, wire sign $newPanWire, sensor sign $newPanSensor, ${"%.1f".format(abs(panSeen))}° for 15°")
            update { it.copy(panWireSign = newPanWire, panSensorSign = newPanSensor) }
            applySigns()
            status("Turning back…")
            runFor(if (wentRight) -15.0 else 15.0, 0.0, 1_000L)
            delay(500L)

            status("Direction check: tilting UP for one second…")
            val tiltBefore = anglesNow()?.tiltDeg ?: 0.0
            runFor(0.0, 10.0, 1_000L)
            delay(500L)
            val tiltSeen = (anglesNow()?.tiltDeg ?: 0.0) - tiltBefore
            log("Sensor saw tilt change of ${"%.1f".format(tiltSeen)}°")
            val wentUp = ask(Question.DID_IT_TILT_UP)
            val newTiltWire = if (wentUp) _ui.value.tiltWireSign else -_ui.value.tiltWireSign
            val tiltSensorOk = (tiltSeen > 0) == wentUp
            val newTiltSensor = if (abs(tiltSeen) < 2.0) _ui.value.tiltSensorSign else if (tiltSensorOk) _ui.value.tiltSensorSign else -_ui.value.tiltSensorSign
            log("Tilt: went ${if (wentUp) "up" else "down"}, wire sign $newTiltWire, sensor sign $newTiltSensor, ${"%.1f".format(abs(tiltSeen))}° for 10°")
            update { it.copy(tiltWireSign = newTiltWire, tiltSensorSign = newTiltSensor) }
            applySigns()
            status("Tilting back…")
            runFor(0.0, if (wentUp) -10.0 else 10.0, 1_000L)
            delay(300L)
            status("Direction check done. Hold ▶ and the heading should go up.")
            update { it.copy(busy = false) }
        }
    }

    private suspend fun runFor(pan: Double, tilt: Double, ms: Long) {
        var t = 0L
        while (t < ms) {
            drive(pan, tilt)
            delay(40L)
            t += 40L
        }
        drive(0.0, 0.0)
    }

    private suspend fun ask(q: Question): Boolean {
        val result = kotlinx.coroutines.CompletableDeferred<Boolean>()
        answer = { result.complete(it) }
        update { it.copy(question = q) }
        return result.await()
    }

    fun setStart() {
        val a = anglesNow() ?: return
        update { it.copy(startPan = a.panDeg, tiltAtStart = a.tiltDeg) }
        log("Start set at pan ${"%.1f".format(a.panDeg)}°, tilt ${"%.1f".format(a.tiltDeg)}°")
        replan()
    }

    fun setEnd() {
        val a = anglesNow() ?: return
        val start = _ui.value.startPan
        update {
            it.copy(
                endPan = a.panDeg,
                direction = if (start != null) PanPlanner.naturalDirection(start, a.panDeg) else it.direction,
            )
        }
        log("End set at pan ${"%.1f".format(a.panDeg)}°")
        replan()
    }

    fun setDirection(d: PanDirection) {
        update { it.copy(direction = d) }
        replan()
    }

    fun setSeconds(s: Double) {
        update { it.copy(seconds = s.coerceIn(PanPlanner.MIN_SECONDS, PanPlanner.MAX_SECONDS)) }
        replan()
    }

    fun setBackToStartAfter(on: Boolean) = update { it.copy(backToStartAfter = on) }

    private fun replan() {
        val s = _ui.value
        val start = s.startPan
        val end = s.endPan
        val plan = if (start != null && end != null) PanPlanner.plan(start, end, s.direction, s.seconds, tiltDeg = s.tiltAtStart) else null
        update { it.copy(plan = plan) }
    }

    fun goToStart() {
        val s = _ui.value
        val start = s.startPan ?: return
        val a = anglesNow() ?: return
        runMove("Going to the start point", GimbalMove.goTo(a.panDeg, a.tiltDeg, start, s.tiltAtStart), then = null)
    }

    /** Goes to the start, pans to the end in the set time, then (if chosen) goes back. */
    fun runPan() {
        val s = _ui.value
        val plan = s.plan ?: return
        val start = s.startPan ?: return
        val a = anglesNow() ?: return
        runMove("Going to the start point", GimbalMove.goTo(a.panDeg, a.tiltDeg, start, s.tiltAtStart)) {
            runMove("Panning ${"%.0f".format(plan.totalDeg)}° ${s.direction.name.lowercase()} over ${"%.0f".format(s.seconds)} s", plan.move, recordError = true) {
                if (_ui.value.backToStartAfter) {
                    val now = anglesNow() ?: return@runMove
                    runMove("Back to the start point", GimbalMove.goTo(now.panDeg, now.tiltDeg, start, s.tiltAtStart), then = null)
                }
            }
        }
    }

    private fun runMove(label: String, move: GimbalMove, recordError: Boolean = false, then: (() -> Unit)?) {
        moveJob?.cancel()
        jogJob?.cancel()
        moveJob = scope.launch {
            update { it.copy(busy = true) }
            status("$label…")
            val follower = MoveFollower(move)
            val startedAt = System.currentTimeMillis()
            var finished = false
            while (isActive && !finished) {
                val a = anglesNow()
                if (a == null) {
                    status("No heading from the phone's sensor; stopped")
                    break
                }
                when (val r = follower.tick(System.currentTimeMillis() - startedAt, a.panDeg, a.tiltDeg)) {
                    is MoveFollower.Result.Move -> drive(r.panDegPerSec, r.tiltDegPerSec)
                    MoveFollower.Result.Done -> {
                        drive(0.0, 0.0)
                        finished = true
                        log("$label: done, worst tracking error ${"%.1f".format(follower.worstErrorDeg)}°, ended at pan ${"%.1f".format(a.panDeg)}°")
                        if (recordError) update { it.copy(lastRunError = follower.worstErrorDeg) }
                    }
                    is MoveFollower.Result.Stopped -> {
                        drive(0.0, 0.0)
                        status("Stopped: ${r.reason.message}")
                        update { it.copy(busy = false) }
                        return@launch
                    }
                }
                delay(40L)
            }
            update { it.copy(busy = false) }
            if (finished) {
                status("$label: done")
                then?.invoke()
            }
        }
    }

    fun close() {
        stopAll()
        connection.disconnect()
        sensor.stop()
    }

    private companion object {
        const val TAG = "GimbalTest"
        const val KEY_PAN_WIRE = "pan_wire_sign"
        const val KEY_TILT_WIRE = "tilt_wire_sign"
        const val KEY_PAN_SENSOR = "pan_sensor_sign"
        const val KEY_TILT_SENSOR = "tilt_sensor_sign"
    }
}
