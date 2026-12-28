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
    fun everyCommand_roundTripsWithItsContext() {
        val commands = listOf(
            WearCommand.SelectScene("shot"),
            WearCommand.DiscardTake("shot", "take"),
            WearCommand.RecordToggle,
            WearCommand.CancelRecording,
            WearCommand.Reshoot,
            WearCommand.KeepAndRetake,
            WearCommand.RequestReviewReplay,
            WearCommand.EndShoot,
            WearCommand.NextScene,
            WearCommand.PrevScene,
            WearCommand.RequestSync,
            WearCommand.StartPreview,
            WearCommand.StopPreview,
            WearCommand.FlipCamera,
        )
        for (command in commands) {
            val sent = WearCommandMessage(command, WearCommandContext(requestId = "r1", sceneId = "shot"))
            val received = WearProtocolCodec.decodeMessage(
                WearProtocolCodec.pathFor(command),
                WearProtocolCodec.encodeContext(sent),
            )
            assertThat(received?.command).isEqualTo(command)
            assertThat(received?.context?.requestId).isEqualTo("r1")
            assertThat(received?.context?.sceneId).isEqualTo("shot")
        }
    }

    @Test
    fun discardWithoutATakeId_isIgnored() {
        assertThat(WearProtocolCodec.decodeMessage(WearPaths.CMD_DISCARD_TAKE, null)).isNull()
        assertThat(
            WearProtocolCodec.decodeMessage(
                WearPaths.CMD_DISCARD_TAKE,
                """{"sceneId":"shot"}""".encodeToByteArray(),
            ),
        ).isNull()
        assertThat(WearProtocolCodec.decodeMessage(WearPaths.CMD_SELECT_SCENE, ByteArray(0))).isNull()
        assertThat(WearProtocolCodec.decodeMessage("/unknown", null)).isNull()
    }

    @Test
    fun reply_roundTrips() {
        val reply = WearCommandReply("r1", WearCommandResult.DIFFERENT_SHOT)
        assertThat(WearProtocolCodec.decodeReply(WearProtocolCodec.encodeReply(reply))).isEqualTo(reply)
        assertThat(WearProtocolCodec.decodeReply("nonsense".encodeToByteArray())).isNull()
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
