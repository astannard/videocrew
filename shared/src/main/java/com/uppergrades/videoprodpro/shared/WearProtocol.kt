package com.uppergrades.videoprodpro.shared

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object WearPaths {
    const val CAPABILITY_PHONE_HOST = "videoprodpro_phone_host"
    const val CAPABILITY_WATCH_REMOTE = "videoprodpro_watch_remote"

    // DataClient paths (Phone -> Watch)
    const val DATA_SCENES = "/videoprodpro/scenes"
    const val DATA_STATE = "/videoprodpro/state"
    const val KEY_JSON = "json"
    const val KEY_TIMESTAMP = "timestamp"

    // ChannelClient paths (Phone -> Watch live framing preview & post-take review frames)
    const val CHANNEL_PREVIEW = "/videoprodpro/preview_stream"
    const val CHANNEL_REVIEW = "/videoprodpro/review_stream"

    // MessageClient command paths (Watch -> Phone)
    const val CMD_SELECT_SCENE = "/videoprodpro/cmd/select_scene"
    const val CMD_RECORD_TOGGLE = "/videoprodpro/cmd/record_toggle"
    const val CMD_CANCEL_RECORDING = "/videoprodpro/cmd/cancel_recording"
    const val CMD_RESHOOT = "/videoprodpro/cmd/reshoot"
    const val CMD_DISCARD_AND_RESHOOT = "/videoprodpro/cmd/discard_and_reshoot"
    const val CMD_DISCARD_LAST_TAKE = "/videoprodpro/cmd/discard_last_take"
    const val CMD_KEEP_AND_RETAKE = "/videoprodpro/cmd/keep_and_retake"
    const val CMD_REQUEST_REVIEW_REPLAY = "/videoprodpro/cmd/request_review_replay"
    const val CMD_END_SHOOT = "/videoprodpro/cmd/end_shoot"
    const val CMD_NEXT_SCENE = "/videoprodpro/cmd/next_scene"
    const val CMD_PREV_SCENE = "/videoprodpro/cmd/prev_scene"
    const val CMD_REQUEST_SYNC = "/videoprodpro/cmd/request_sync"
    const val CMD_START_PREVIEW = "/videoprodpro/cmd/start_preview"
    const val CMD_STOP_PREVIEW = "/videoprodpro/cmd/stop_preview"
    const val CMD_FLIP_CAMERA = "/videoprodpro/cmd/flip_camera"
}

@Serializable
enum class WearRecordingPhase {
    IDLE,
    COUNTDOWN,
    RECORDING,
    TAKE_COMPLETED,
    ERROR,
}

@Serializable
enum class WearWalkInPhase {
    NONE,
    HOLD_OUT_OF_FRAME,
    WALK_IN_NOW,
}

@Serializable
data class WearSceneSummary(
    val id: String,
    val title: String,
    val spokenScript: String,
    val startDirections: List<String> = emptyList(),
    val endDirections: List<String> = emptyList(),
    val takeCount: Int = 0,
    val nextTakeNumber: Int = 1,
    val parentSceneTitle: String? = null,
    val shotNumber: Int? = null,
    val totalShotsInScene: Int? = null,
)

@Serializable
data class WearScenesPayload(
    val scenes: List<WearSceneSummary> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class WearTeleprompterState(
    val activeSceneId: String? = null,
    val phase: WearRecordingPhase = WearRecordingPhase.IDLE,
    val countdownRemaining: Int = 0,
    val walkInPhase: WearWalkInPhase = WearWalkInPhase.NONE,
    val walkInRemainingMs: Long = 0L,
    val walkInLeadInSeconds: Float = 0f,
    val recordingDurationMs: Long = 0L,
    val activeTakeNumber: Int = 1,
    val lastSavedTakeId: String? = null,
    val lastSavedTakeName: String? = null,
    val lastSavedDurationMs: Long = 0L,
    val isFrontCamera: Boolean = true,
    val isPreviewStreaming: Boolean = false,
    val isReviewStreaming: Boolean = false,
    val errorMessage: String? = null,
    val updatedAtEpochMs: Long = 0L,
)

sealed interface WearCommand {
    data class SelectScene(val sceneId: String) : WearCommand
    data object RecordToggle : WearCommand
    data object CancelRecording : WearCommand
    data object Reshoot : WearCommand
    data object DiscardAndReshoot : WearCommand
    data object DiscardLastTake : WearCommand
    data object KeepAndRetake : WearCommand
    data object RequestReviewReplay : WearCommand
    data object EndShoot : WearCommand
    data object NextScene : WearCommand
    data object PrevScene : WearCommand
    data object RequestSync : WearCommand
    data object StartPreview : WearCommand
    data object StopPreview : WearCommand
    data object FlipCamera : WearCommand
}

object WearProtocolCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeScenes(payload: WearScenesPayload): String = json.encodeToString(payload)

    fun decodeScenes(raw: String): WearScenesPayload = json.decodeFromString(raw)

    fun encodeState(state: WearTeleprompterState): String = json.encodeToString(state)

    fun decodeState(raw: String): WearTeleprompterState = json.decodeFromString(raw)

    fun commandFromMessage(path: String, data: ByteArray?): WearCommand? = when (path) {
        WearPaths.CMD_SELECT_SCENE -> {
            val sceneId = data?.decodeToString()?.trim().orEmpty()
            if (sceneId.isNotEmpty()) WearCommand.SelectScene(sceneId) else null
        }
        WearPaths.CMD_RECORD_TOGGLE -> WearCommand.RecordToggle
        WearPaths.CMD_CANCEL_RECORDING -> WearCommand.CancelRecording
        WearPaths.CMD_RESHOOT -> WearCommand.Reshoot
        WearPaths.CMD_DISCARD_AND_RESHOOT -> WearCommand.DiscardAndReshoot
        WearPaths.CMD_DISCARD_LAST_TAKE -> WearCommand.DiscardLastTake
        WearPaths.CMD_KEEP_AND_RETAKE -> WearCommand.KeepAndRetake
        WearPaths.CMD_REQUEST_REVIEW_REPLAY -> WearCommand.RequestReviewReplay
        WearPaths.CMD_END_SHOOT -> WearCommand.EndShoot
        WearPaths.CMD_NEXT_SCENE -> WearCommand.NextScene
        WearPaths.CMD_PREV_SCENE -> WearCommand.PrevScene
        WearPaths.CMD_REQUEST_SYNC -> WearCommand.RequestSync
        WearPaths.CMD_START_PREVIEW -> WearCommand.StartPreview
        WearPaths.CMD_STOP_PREVIEW -> WearCommand.StopPreview
        WearPaths.CMD_FLIP_CAMERA -> WearCommand.FlipCamera
        else -> null
    }
}

object PreviewStreamFraming {
    const val MAX_FRAME_BYTES: Int = 512 * 1024

    fun writeFrame(outputStream: OutputStream, jpegBytes: ByteArray) {
        require(jpegBytes.isNotEmpty() && jpegBytes.size <= MAX_FRAME_BYTES) {
            "Invalid preview frame size: ${jpegBytes.size}"
        }
        val out = DataOutputStream(outputStream)
        out.writeInt(jpegBytes.size)
        out.write(jpegBytes)
        out.flush()
    }

    fun readFrame(inputStream: InputStream): ByteArray? {
        val input = DataInputStream(inputStream)
        val length = try {
            input.readInt()
        } catch (_: EOFException) {
            return null
        }
        if (length <= 0 || length > MAX_FRAME_BYTES) return null
        val buffer = ByteArray(length)
        return try {
            input.readFully(buffer)
            buffer
        } catch (_: EOFException) {
            null
        }
    }
}
