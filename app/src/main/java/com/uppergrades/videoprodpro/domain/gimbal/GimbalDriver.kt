package com.uppergrades.videoprodpro.domain.gimbal

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * One kind of gimbal. Everything above this (planning, steering, framing, the screens) works
 * with any driver, because angles come from the phone's own motion sensor; a driver only has to
 * connect and turn at a speed.
 *
 * Gimbal control is experimental: drivers are offered "as is", not guaranteed for any model.
 *
 * Signs are the app's: pan right +, tilt up +, in degrees a second. Per-unit sign fixes from the
 * direction check are applied before [setSpeed] is called, so drivers send what they're given.
 */
interface GimbalDriver {
    /** Shown in the picker, e.g. "DJI Osmo Mobile". */
    val label: String

    /** Android runtime permissions needed before [connect]. */
    val requiredPermissions: List<String>

    val state: StateFlow<GimbalConnectionState>
    val events: SharedFlow<GimbalEvent>
    val log: StateFlow<List<String>>

    fun connect()
    fun disconnect()

    /** The movement wanted now. The driver keeps it going until told otherwise; zero stops. */
    fun setSpeed(panDegPerSec: Double, tiltDegPerSec: Double)
    fun stop() = setSpeed(0.0, 0.0)

    /** Adds a line to this driver's log (also used by the screens for their own notes). */
    fun note(message: String)
}

sealed interface GimbalConnectionState {
    data object Idle : GimbalConnectionState
    data object Searching : GimbalConnectionState
    data class Connecting(val name: String) : GimbalConnectionState
    data class Ready(val name: String) : GimbalConnectionState
    data class Failed(val message: String) : GimbalConnectionState
}

sealed interface GimbalEvent {
    /** Joystick −1..1 (right and up positive) and button presses, if the gimbal reports them. */
    data class Handle(val joystickX: Float, val joystickY: Float, val mPressed: Boolean, val triggerPressed: Boolean) : GimbalEvent
    data class Battery(val percent: Int, val charging: Boolean) : GimbalEvent
    /** The model, once known (e.g. from a model code). */
    data class Model(val name: String) : GimbalEvent
    data class Orientation(val portrait: Boolean) : GimbalEvent
    /** Count of messages received so far, for the test screen. */
    data class Traffic(val messagesReceived: Int) : GimbalEvent
}
