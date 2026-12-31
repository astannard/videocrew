package com.uppergrades.videoprodpro.domain.gimbal

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.tan

/**
 * Where the eyes and head should sit for each kind of shot, on the portrait video frame
 * (0 = top/left edge, 1 = bottom/right). Starting values; to be tuned on real footage. Keys are
 * saved per shot, so never rename one.
 */
enum class ShotFraming(
    val key: String,
    val label: String,
    val eyesFromTop: Double,
    val eyesAcross: Double,
    val headHeight: Double,
) {
    WIDE("WIDE", "Wide", 0.30, 0.50, 0.08),
    MEDIUM("MEDIUM", "Medium", 0.33, 0.50, 0.15),
    MEDIUM_CLOSE("MEDIUM_CLOSE", "Medium close-up", 0.36, 0.50, 0.22),
    CLOSE_UP("CLOSE_UP", "Close-up", 0.40, 0.50, 0.32),
    INTERVIEW_LEFT("INTERVIEW_LEFT", "Interview left", 0.35, 0.36, 0.18),
    INTERVIEW_RIGHT("INTERVIEW_RIGHT", "Interview right", 0.35, 0.64, 0.18),
    ;

    companion object {
        fun fromKey(key: String?): ShotFraming = entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

/**
 * What the face detector saw, in the coordinates of the picture as recorded (not a mirrored
 * selfie preview): the point between the eyes, and the face height, all as fractions of the frame.
 */
data class FaceInFrame(val eyesX: Double, val eyesY: Double, val faceHeight: Double)

/** The camera's view: field of view of the portrait frame at 1× zoom, current zoom, and which camera. */
data class CameraView(
    val horizontalFovDeg: Double,
    val verticalFovDeg: Double,
    val zoom: Double = 1.0,
    val frontCamera: Boolean = false,
)

/** How to fix the framing: turn and tilt by these angles, and zoom by this factor. */
data class FramingCorrection(
    val panDeg: Double,
    val tiltDeg: Double,
    val zoomFactor: Double,
    /** Distance from the target, as a fraction of the frame, before correcting. */
    val offBy: Double,
    val advice: Advice?,
) {
    val isGoodEnough: Boolean get() = offBy <= FramingMath.GOOD_ENOUGH

    enum class Advice(val message: String) {
        STEP_CLOSER("Step closer to the camera"),
        STEP_BACK("Step back from the camera"),
    }
}

object FramingMath {
    /** Eyes within 3% of the target count as framed. */
    const val GOOD_ENOUGH = 0.03
    const val MAX_ZOOM = 2.0

    /**
     * Works out how to move the camera so the eyes land on [framing]'s target.
     *
     * Turning the camera right moves the scene left in its picture, for the back and front
     * camera alike, so pan has the same sign for both. Tilting up points the front camera down,
     * so tilt flips for the front camera. Both signs are to be confirmed on the real gimbal.
     */
    fun correction(face: FaceInFrame, framing: ShotFraming, view: CameraView, allowZoom: Boolean = true): FramingCorrection {
        val zoom = view.zoom.coerceAtLeast(1.0)
        val halfH = Math.toRadians(view.horizontalFovDeg / 2.0)
        val halfV = Math.toRadians(view.verticalFovDeg / 2.0)
        val tanH = tan(halfH) / zoom
        val tanV = tan(halfV) / zoom

        fun angleAcross(x: Double) = Math.toDegrees(atan((x - 0.5) * 2.0 * tanH))
        fun angleUp(y: Double) = Math.toDegrees(atan((0.5 - y) * 2.0 * tanV))

        val pan = angleAcross(face.eyesX) - angleAcross(framing.eyesAcross)
        val tiltBack = angleUp(face.eyesY) - angleUp(framing.eyesFromTop)
        val tilt = if (view.frontCamera) -tiltBack else tiltBack

        val sizeRatio = if (face.faceHeight > 0.0) framing.headHeight / face.faceHeight else 1.0
        val zoomFactor = when {
            !allowZoom -> 1.0
            else -> (zoom * sizeRatio).coerceIn(1.0, MAX_ZOOM) / zoom
        }
        val sizeAfterZoom = face.faceHeight * zoomFactor
        val advice = when {
            sizeAfterZoom < framing.headHeight * 0.75 -> FramingCorrection.Advice.STEP_CLOSER
            sizeAfterZoom > framing.headHeight * 1.35 -> FramingCorrection.Advice.STEP_BACK
            else -> null
        }
        val offBy = maxOf(abs(face.eyesX - framing.eyesAcross), abs(face.eyesY - framing.eyesFromTop))
        return FramingCorrection(pan, tilt, zoomFactor, offBy, advice)
    }
}
