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

    // MessageClient reply path (Phone -> Watch): what the phone did with one command
    const val COMMAND_REPLY = "/videoprodpro/reply"

    // MessageClient command paths (Watch -> Phone)
    const val CMD_SELECT_SCENE = "/videoprodpro/cmd/select_scene"
    const val CMD_RECORD_TOGGLE = "/videoprodpro/cmd/record_toggle"
    const val CMD_CANCEL_RECORDING = "/videoprodpro/cmd/cancel_recording"
    const val CMD_RESHOOT = "/videoprodpro/cmd/reshoot"
    const val CMD_DISCARD_TAKE = "/videoprodpro/cmd/discard_take"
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
    /** Take saved by the watch's Cancel Take. The watch deletes it once its Undo time runs out. */
    val cancelledTakeId: String? = null,
    /** True while VideoCrew is on screen on the phone, so it can act on commands. */
    val isPhoneAppOpen: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
) {
    /** From the countdown until the take ends. */
    val isRolling: Boolean
        get() = phase == WearRecordingPhase.COUNTDOWN || phase == WearRecordingPhase.RECORDING
}

sealed interface WearCommand {
    data class SelectScene(val sceneId: String) : WearCommand
    data object RecordToggle : WearCommand
    data object CancelRecording : WearCommand
    data object Reshoot : WearCommand

    /** Deletes exactly this take, whichever shot the phone is on. */
    data class DiscardTake(val sceneId: String, val takeId: String) : WearCommand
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

/** What a watch command was about, so the phone can tell when the two are on different shots. */
@Serializable
data class WearCommandContext(
    val requestId: String? = null,
    /** The shot the watch was showing. Null from callers that don't know it. */
    val sceneId: String? = null,
    val takeId: String? = null,
)

data class WearCommandMessage(
    val command: WearCommand,
    val context: WearCommandContext = WearCommandContext(),
)

@Serializable
enum class WearCommandResult {
    /** The phone did it. */
    DONE,

    /** VideoCrew isn't on screen on the phone, so nothing happened. */
    PHONE_APP_CLOSED,

    /** The phone is on another shot, so nothing happened. */
    DIFFERENT_SHOT,

    /** The phone is opening the camera; the command has to be sent again. */
    CAMERA_OPENING,

    /** The phone can't do this now, for example changing shot during a take. */
    BUSY,

    /** The message could not be sent. Decided on the watch. */
    UNREACHABLE,

    /** The message was sent but the phone didn't answer in time. Decided on the watch. */
    NO_REPLY,
}

@Serializable
data class WearCommandReply(
    val requestId: String,
    val result: WearCommandResult,
)

object WearProtocolCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeScenes(payload: WearScenesPayload): String = json.encodeToString(payload)

    fun decodeScenes(raw: String): WearScenesPayload = json.decodeFromString(raw)

    fun encodeState(state: WearTeleprompterState): String = json.encodeToString(state)

    fun decodeState(raw: String): WearTeleprompterState = json.decodeFromString(raw)

    fun encodeReply(reply: WearCommandReply): ByteArray = json.encodeToString(reply).encodeToByteArray()

    fun decodeReply(data: ByteArray?): WearCommandReply? =
        data?.let { runCatching { json.decodeFromString<WearCommandReply>(it.decodeToString()) }.getOrNull() }

    fun pathFor(command: WearCommand): String = when (command) {
        is WearCommand.SelectScene -> WearPaths.CMD_SELECT_SCENE
        is WearCommand.DiscardTake -> WearPaths.CMD_DISCARD_TAKE
        WearCommand.RecordToggle -> WearPaths.CMD_RECORD_TOGGLE
        WearCommand.CancelRecording -> WearPaths.CMD_CANCEL_RECORDING
        WearCommand.Reshoot -> WearPaths.CMD_RESHOOT
        WearCommand.KeepAndRetake -> WearPaths.CMD_KEEP_AND_RETAKE
        WearCommand.RequestReviewReplay -> WearPaths.CMD_REQUEST_REVIEW_REPLAY
        WearCommand.EndShoot -> WearPaths.CMD_END_SHOOT
        WearCommand.NextScene -> WearPaths.CMD_NEXT_SCENE
        WearCommand.PrevScene -> WearPaths.CMD_PREV_SCENE
        WearCommand.RequestSync -> WearPaths.CMD_REQUEST_SYNC
        WearCommand.StartPreview -> WearPaths.CMD_START_PREVIEW
        WearCommand.StopPreview -> WearPaths.CMD_STOP_PREVIEW
        WearCommand.FlipCamera -> WearPaths.CMD_FLIP_CAMERA
    }

    /** The ids inside [WearCommand.SelectScene] and [WearCommand.DiscardTake] always win over the context's. */
    fun encodeContext(message: WearCommandMessage): ByteArray {
        val context = when (val command = message.command) {
            is WearCommand.SelectScene -> message.context.copy(sceneId = command.sceneId)
            is WearCommand.DiscardTake ->
                message.context.copy(sceneId = command.sceneId, takeId = command.takeId)
            else -> message.context
        }
        return json.encodeToString(context).encodeToByteArray()
    }

    fun decodeMessage(path: String, data: ByteArray?): WearCommandMessage? {
        val context = data?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { json.decodeFromString<WearCommandContext>(it.decodeToString()) }.getOrNull() }
            ?: WearCommandContext()
        return commandFor(path, context)?.let { WearCommandMessage(it, context) }
    }

    private fun commandFor(path: String, context: WearCommandContext): WearCommand? = when (path) {
        WearPaths.CMD_SELECT_SCENE ->
            context.sceneId?.takeIf { it.isNotBlank() }?.let { WearCommand.SelectScene(it) }
        WearPaths.CMD_DISCARD_TAKE -> {
            val sceneId = context.sceneId?.takeIf { it.isNotBlank() }
            val takeId = context.takeId?.takeIf { it.isNotBlank() }
            if (sceneId != null && takeId != null) WearCommand.DiscardTake(sceneId, takeId) else null
        }
        WearPaths.CMD_RECORD_TOGGLE -> WearCommand.RecordToggle
        WearPaths.CMD_CANCEL_RECORDING -> WearCommand.CancelRecording
        WearPaths.CMD_RESHOOT -> WearCommand.Reshoot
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
