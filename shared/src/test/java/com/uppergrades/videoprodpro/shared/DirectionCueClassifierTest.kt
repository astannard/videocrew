package com.uppergrades.videoprodpro.shared

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class DirectionCueClassifierTest {

    @Test
    fun classifiesLookRightWithSmile() {
        val result = DirectionCueClassifier.classify("Look right and hold a relaxed smile for 2 seconds")
        assertThat(result.kind).isEqualTo(DirectionCueKind.LOOK_RIGHT)
        assertThat(result.isSmiling).isTrue()
    }

    @Test
    fun classifiesLookLeftOffCameraWithSmile() {
        val result = DirectionCueClassifier.classify("Look left off-camera, then turn and smile into the lens")
        assertThat(result.kind).isEqualTo(DirectionCueKind.LOOK_LEFT)
        assertThat(result.isSmiling).isTrue()
    }

    @Test
    fun classifiesUpDownGestureNodAndCameraFraming() {
        assertThat(DirectionCueClassifier.classify("Glance up thoughtfully").kind)
            .isEqualTo(DirectionCueKind.LOOK_UP)
        assertThat(DirectionCueClassifier.classify("Look down at your desk").kind)
            .isEqualTo(DirectionCueKind.LOOK_DOWN)
        assertThat(DirectionCueClassifier.classify("Gesture slightly toward the camera").kind)
            .isEqualTo(DirectionCueKind.GESTURE)
        assertThat(DirectionCueClassifier.classify("Nod once and hold eye contact").kind)
            .isEqualTo(DirectionCueKind.NOD)
        assertThat(DirectionCueClassifier.classify("Start framed center with calm energy").kind)
            .isEqualTo(DirectionCueKind.LOOK_CAMERA)
        assertThat(DirectionCueClassifier.classify("Lean in for emphasis").kind)
            .isEqualTo(DirectionCueKind.LEAN_IN)
        assertThat(DirectionCueClassifier.classify("Hold for 2 seconds").kind)
            .isEqualTo(DirectionCueKind.HOLD_PAUSE)
        assertThat(DirectionCueClassifier.classify("Keep energy steady").kind)
            .isEqualTo(DirectionCueKind.GENERIC)
    }
}
