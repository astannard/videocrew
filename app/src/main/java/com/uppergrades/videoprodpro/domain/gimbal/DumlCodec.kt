package com.uppergrades.videoprodpro.domain.gimbal

/**
 * DJI "DUML" frames as used by the Osmo Mobile 6 over Bluetooth (service FFF0: commands written
 * to FFF5, events notified on FFF4).
 *
 * Layout: `55 | len(10 bits) + version | crc8 | sender | receiver | seq(2) | flags | cmdSet | cmd |
 * payload | crc16(2, little-endian)`.
 *
 * Checksums, addresses and the speed command follow the MIT-licensed OM6 write-up
 * (github.com/BlushTTV/om6-ble-protocol), which checked them against 10,100 received frames and a
 * real gimbal; this is our own implementation. CRC-8: reflected poly 0x8C, init 0x77 over bytes
 * 0..2. CRC-16: reflected poly 0x8408, init 0x3692 over everything but the last two bytes.
 */
object DumlCodec {
    const val ADDR_APP = 0x02
    const val ADDR_GIMBAL = 0x04
    const val ADDR_HANDLE = 0x27

    const val CMD_SET_GIMBAL = 0x04
    const val CMD_SET_BATTERY = 0x05
    const val CMD_SPEED = 0x0C
    const val CMD_HANDLE_INPUT = 0x57
    const val CMD_BATTERY = 0x06
    const val CMD_ORIENTATION = 0x27
    const val CMD_DEVICE_TYPE = 0x1C

    private const val MODE_SPEED = 0x80
    private const val HEADER_SIZE = 11
    private const val MIN_FRAME = 13

    fun crc8(data: ByteArray, from: Int = 0, until: Int = data.size): Int {
        var c = 0x77
        for (i in from until until) {
            c = c xor (data[i].toInt() and 0xFF)
            repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0x8C else c ushr 1 }
        }
        return c and 0xFF
    }

    fun crc16(data: ByteArray, from: Int = 0, until: Int = data.size): Int {
        var c = 0x3692
        for (i in from until until) {
            c = c xor (data[i].toInt() and 0xFF)
            repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0x8408 else c ushr 1 }
        }
        return c and 0xFFFF
    }

    fun build(
        cmdSet: Int,
        cmd: Int,
        payload: ByteArray,
        seq: Int,
        sender: Int = ADDR_APP,
        receiver: Int = ADDR_GIMBAL,
        flags: Int = 0x00,
    ): ByteArray {
        val length = MIN_FRAME + payload.size
        require(length <= 0x3FF) { "payload too long" }
        val frame = ByteArray(length)
        frame[0] = 0x55
        frame[1] = (length and 0xFF).toByte()
        frame[2] = (((length shr 8) and 0x03) or 0x04).toByte()
        frame[3] = crc8(frame, 0, 3).toByte()
        frame[4] = sender.toByte()
        frame[5] = receiver.toByte()
        frame[6] = (seq and 0xFF).toByte()
        frame[7] = ((seq shr 8) and 0xFF).toByte()
        frame[8] = flags.toByte()
        frame[9] = cmdSet.toByte()
        frame[10] = cmd.toByte()
        payload.copyInto(frame, HEADER_SIZE)
        val crc = crc16(frame, 0, length - 2)
        frame[length - 2] = (crc and 0xFF).toByte()
        frame[length - 1] = ((crc shr 8) and 0xFF).toByte()
        return frame
    }

    /**
     * Turn at a speed, in degrees a second, for [seconds] (the gimbal stops by itself when that
     * runs out, so the app re-sends about 25 times a second while it wants movement).
     *
     * Signs here are the app's: **positive pan = right, positive tilt = up**. On the wire the OM6
     * turns left for positive yaw (measured), so pan is negated. The tilt sign on the wire is not
     * yet measured; [tiltSign] lets the gimbal check flip it without a code change.
     */
    fun speedCommand(
        panDegPerSec: Double,
        tiltDegPerSec: Double,
        seq: Int,
        seconds: Double = 0.2,
        tiltSign: Int = 1,
    ): ByteArray {
        fun tenths(v: Double): Int = Math.round(v * 10.0).toInt().coerceIn(-1800, 1800)
        val yaw = tenths(-panDegPerSec)
        val roll = 0
        val pitch = tenths(tiltDegPerSec * tiltSign)
        val payload = ByteArray(8)
        putInt16(payload, 0, yaw)
        putInt16(payload, 2, roll)
        putInt16(payload, 4, pitch)
        payload[6] = MODE_SPEED.toByte()
        payload[7] = Math.round(seconds * 10.0).toInt().coerceIn(0, 255).toByte()
        return build(CMD_SET_GIMBAL, CMD_SPEED, payload, seq)
    }

    fun stopCommand(seq: Int): ByteArray = speedCommand(0.0, 0.0, seq, seconds = 0.1)

    private fun putInt16(target: ByteArray, at: Int, value: Int) {
        target[at] = (value and 0xFF).toByte()
        target[at + 1] = ((value shr 8) and 0xFF).toByte()
    }

    private fun int16(data: ByteArray, at: Int): Int =
        ((data[at].toInt() and 0xFF) or (data[at + 1].toInt() shl 8)).toShort().toInt()

    data class Frame(
        val sender: Int,
        val receiver: Int,
        val seq: Int,
        val flags: Int,
        val cmdSet: Int,
        val cmd: Int,
        val payload: ByteArray,
    )

    /** Parses one frame; null if it is too short, the length is wrong or a checksum fails. */
    fun parse(bytes: ByteArray, offset: Int = 0): Frame? {
        if (bytes.size - offset < MIN_FRAME || bytes[offset] != 0x55.toByte()) return null
        val length = (bytes[offset + 1].toInt() and 0xFF) or ((bytes[offset + 2].toInt() and 0x03) shl 8)
        if (length < MIN_FRAME || offset + length > bytes.size) return null
        if (crc8(bytes, offset, offset + 3) != (bytes[offset + 3].toInt() and 0xFF)) return null
        val crc = (bytes[offset + length - 2].toInt() and 0xFF) or ((bytes[offset + length - 1].toInt() and 0xFF) shl 8)
        if (crc16(bytes, offset, offset + length - 2) != crc) return null
        return Frame(
            sender = bytes[offset + 4].toInt() and 0xFF,
            receiver = bytes[offset + 5].toInt() and 0xFF,
            seq = (bytes[offset + 6].toInt() and 0xFF) or ((bytes[offset + 7].toInt() and 0xFF) shl 8),
            flags = bytes[offset + 8].toInt() and 0xFF,
            cmdSet = bytes[offset + 9].toInt() and 0xFF,
            cmd = bytes[offset + 10].toInt() and 0xFF,
            payload = bytes.copyOfRange(offset + HEADER_SIZE, offset + length - 2),
        )
    }

    /** Splits a notification (which may hold several frames, or a partial one) into frames. */
    fun parseAll(bytes: ByteArray): List<Frame> {
        val frames = mutableListOf<Frame>()
        var i = 0
        while (i < bytes.size) {
            if (bytes[i] != 0x55.toByte()) { i++; continue }
            val frame = parse(bytes, i)
            if (frame == null) { i++; continue }
            frames += frame
            i += MIN_FRAME + frame.payload.size
        }
        return frames
    }

    /** What the handle reports: joystick (−1..1, right and up positive) and button edges. */
    data class HandleInput(val joystickX: Float, val joystickY: Float, val mPressed: Boolean, val triggerPressed: Boolean)

    sealed interface Event {
        data class Handle(val input: HandleInput) : Event
        data class Battery(val percent: Int, val charging: Boolean) : Event
        data class Orientation(val portrait: Boolean) : Event
        data class DeviceType(val code: Int) : Event
    }

    fun decodeEvent(frame: Frame): Event? = when {
        frame.cmdSet == CMD_SET_GIMBAL && frame.cmd == CMD_HANDLE_INPUT && frame.payload.size >= 5 -> {
            val flags = frame.payload[4].toInt() and 0xFF
            Event.Handle(
                HandleInput(
                    joystickX = (int16(frame.payload, 0) / 660f).coerceIn(-1f, 1f),
                    joystickY = (int16(frame.payload, 2) / 660f).coerceIn(-1f, 1f),
                    mPressed = flags and 0x02 != 0,
                    triggerPressed = flags and 0x10 != 0,
                ),
            )
        }
        frame.cmdSet == CMD_SET_BATTERY && frame.cmd == CMD_BATTERY && frame.payload.isNotEmpty() ->
            Event.Battery(
                percent = frame.payload[0].toInt() and 0xFF,
                charging = frame.payload.size > 39 && frame.payload[39].toInt() != 0,
            )
        frame.cmdSet == CMD_SET_GIMBAL && frame.cmd == CMD_ORIENTATION && frame.payload.size >= 3 ->
            Event.Orientation(portrait = frame.payload[2].toInt() and 0x10 != 0)
        frame.cmdSet == CMD_SET_GIMBAL && frame.cmd == CMD_DEVICE_TYPE && frame.payload.isNotEmpty() ->
            Event.DeviceType(frame.payload[0].toInt() and 0xFF)
        else -> null
    }
}
