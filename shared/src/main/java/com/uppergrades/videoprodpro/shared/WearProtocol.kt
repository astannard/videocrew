package com.uppergrades.videoprodpro.shared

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

    // MessageClient command paths (Watch -> Phone)
    const val CMD_SELECT_SCENE = "/videoprodpro/cmd/select_scene"
    const val CMD_RECORD_TOGGLE = "/videoprodpro/cmd/record_toggle"
    const val CMD_RESHOOT = "/videoprodpro/cmd/reshoot"
    const val CMD_DISCARD_AND_RESHOOT = "/videoprodpro/cmd/discard_and_reshoot"
    const val CMD_NEXT_SCENE = "/videoprodpro/cmd/next_scene"
    const val CMD_PREV_SCENE = "/videoprodpro/cmd/prev_scene"
    const val CMD_REQUEST_SYNC = "/videoprodpro/cmd/request_sync"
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
data class WearSceneSummary(
    val id: String,
    val title: String,
    val spokenScript: String,
    val startDirections: List<String> = emptyList(),
    val endDirections: List<String> = emptyList(),
    val takeCount: Int = 0,
    val nextTakeNumber: Int = 1,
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
    val recordingDurationMs: Long = 0L,
    val activeTakeNumber: Int = 1,
    val lastSavedTakeId: String? = null,
    val lastSavedTakeName: String? = null,
    val lastSavedDurationMs: Long = 0L,
    val errorMessage: String? = null,
    val updatedAtEpochMs: Long = 0L,
)

sealed interface WearCommand {
    data class SelectScene(val sceneId: String) : WearCommand
    data object RecordToggle : WearCommand
    data object Reshoot : WearCommand
    data object DiscardAndReshoot : WearCommand
    data object NextScene : WearCommand
    data object PrevScene : WearCommand
    data object RequestSync : WearCommand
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
        WearPaths.CMD_RESHOOT -> WearCommand.Reshoot
        WearPaths.CMD_DISCARD_AND_RESHOOT -> WearCommand.DiscardAndReshoot
        WearPaths.CMD_NEXT_SCENE -> WearCommand.NextScene
        WearPaths.CMD_PREV_SCENE -> WearCommand.PrevScene
        WearPaths.CMD_REQUEST_SYNC -> WearCommand.RequestSync
        else -> null
    }
}
