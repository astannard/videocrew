package com.uppergrades.videoprodpro.shared

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class WearProtocolTest {

    @Test
    fun scenesPayload_roundTripsThroughJson() {
        val payload = WearScenesPayload(
            scenes = listOf(
                WearSceneSummary(
                    id = "scene-1",
                    title = "data-compression",
                    spokenScript = "Hi, I'm Andy!",
                    startDirections = listOf("Look left then smile"),
                    endDirections = listOf("Hold grin"),
                    takeCount = 2,
                    nextTakeNumber = 3,
                    parentSceneTitle = "Episode 1",
                    shotNumber = 2,
                    totalShotsInScene = 5,
                ),
            ),
            updatedAtEpochMs = 123456L,
        )

        val decoded = WearProtocolCodec.decodeScenes(WearProtocolCodec.encodeScenes(payload))
        assertThat(decoded).isEqualTo(payload)
    }

    @Test
    fun teleprompterState_roundTripsThroughJson() {
        val state = WearTeleprompterState(
            activeSceneId = "scene-1",
            phase = WearRecordingPhase.TAKE_COMPLETED,
            countdownRemaining = 0,
            recordingDurationMs = 9500L,
            activeTakeNumber = 2,
            lastSavedTakeId = "take-2",
            lastSavedTakeName = "data-compression - Take 2.mp4",
            lastSavedDurationMs = 9500L,
            isReviewStreaming = true,
            walkInPhase = WearWalkInPhase.WALK_IN_NOW,
            walkInRemainingMs = 0L,
            walkInLeadInSeconds = 1.5f,
            updatedAtEpochMs = 999999L,
        )

        val decoded = WearProtocolCodec.decodeState(WearProtocolCodec.encodeState(state))
        assertThat(decoded).isEqualTo(state)
    }

    @Test
    fun commandFromMessage_mapsAllPathsCorrectly() {
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_SELECT_SCENE, "abc".encodeToByteArray()),
        ).isEqualTo(WearCommand.SelectScene("abc"))
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_SELECT_SCENE, ByteArray(0)),
        ).isNull()
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_RECORD_TOGGLE, null),
        ).isEqualTo(WearCommand.RecordToggle)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_CANCEL_RECORDING, null),
        ).isEqualTo(WearCommand.CancelRecording)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_RESHOOT, null),
        ).isEqualTo(WearCommand.Reshoot)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_DISCARD_AND_RESHOOT, null),
        ).isEqualTo(WearCommand.DiscardAndReshoot)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_DISCARD_LAST_TAKE, null),
        ).isEqualTo(WearCommand.DiscardLastTake)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_KEEP_AND_RETAKE, null),
        ).isEqualTo(WearCommand.KeepAndRetake)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_REQUEST_REVIEW_REPLAY, null),
        ).isEqualTo(WearCommand.RequestReviewReplay)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_END_SHOOT, null),
        ).isEqualTo(WearCommand.EndShoot)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_NEXT_SCENE, null),
        ).isEqualTo(WearCommand.NextScene)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_PREV_SCENE, null),
        ).isEqualTo(WearCommand.PrevScene)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_REQUEST_SYNC, null),
        ).isEqualTo(WearCommand.RequestSync)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_START_PREVIEW, null),
        ).isEqualTo(WearCommand.StartPreview)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_STOP_PREVIEW, null),
        ).isEqualTo(WearCommand.StopPreview)
        assertThat(
            WearProtocolCodec.commandFromMessage(WearPaths.CMD_FLIP_CAMERA, null),
        ).isEqualTo(WearCommand.FlipCamera)
        assertThat(
            WearProtocolCodec.commandFromMessage("/unknown", null),
        ).isNull()
    }

    @Test
    fun previewStreamFraming_roundTripsMultipleFrames() {
        val frame1 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0x03)
        val frame2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x0A, 0x0B)
        val out = java.io.ByteArrayOutputStream()

        PreviewStreamFraming.writeFrame(out, frame1)
        PreviewStreamFraming.writeFrame(out, frame2)

        val input = java.io.ByteArrayInputStream(out.toByteArray())
        assertThat(PreviewStreamFraming.readFrame(input)).isEqualTo(frame1)
        assertThat(PreviewStreamFraming.readFrame(input)).isEqualTo(frame2)
        assertThat(PreviewStreamFraming.readFrame(input)).isNull()
    }
}
