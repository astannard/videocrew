package com.uppergrades.videoprodpro.data

import kotlinx.serialization.Serializable

@Serializable
data class CueMarker(
    val text: String,
    val positionFraction: Float,
)

@Serializable
data class Take(
    val id: String,
    val sceneId: String,
    val takeNumber: Int,
    val displayName: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long,
    val isExportedToPhotos: Boolean = false,
    val exportedMediaStoreUri: String? = null,
    val isFavorite: Boolean = false,
    val walkInLeadInMs: Long = 0L,
)

@Serializable
data class AssembledVideoRecord(
    val filePath: String,
    val displayName: String,
    val sceneTitle: String,
    val durationMs: Long,
    val fileSizeBytes: Long = 0L,
    val clipCount: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val isExportedToPhotos: Boolean = false,
    val exportedMediaStoreUri: String? = null,
    val srtFilePath: String? = null,
    val srtDisplayName: String? = null,
    val captionCount: Int = 0,
)

@Serializable
data class SavedShotTrim(
    val startMs: Long,
    val endMs: Long,
)

@Serializable
data class SavedAssemblySettings(
    val autoCropSilence: Boolean = true,
    val cutTightnessKey: String = TeleprompterSettings.DEFAULT_CUT_TIGHTNESS,
    val skinRednessReduction: Float = 0f,
    val warmth: Float = 0f,
    val matchColorAcrossShots: Boolean = true,
    val selectedIntroId: String? = null,
    val selectedOutroId: String? = null,
    val selectedMusicId: String? = null,
    val musicVolume: Float = 0.25f,
    val matchAudioLoudness: Boolean = true,
    val windFilterEnabled: Boolean = false,
    val voiceIsolationEnabled: Boolean = false,
    val quietLeadInEnabled: Boolean = true,
    val burnCaptions: Boolean = false,
    val captionExportModeKey: String? = null,
    val captionStyleKey: String = "BOLD_POP",
    val captionPositionKey: String = "SOCIAL_SAFE",
    val hookTitleEnabled: Boolean = false,
    val hookTitleText: String = "",
    val hookTitleColorArgb: Long = 0xFFF5F2EBL,
    val hookTitleStyleKey: String = "CINEMA_3D",
    val hookTitlePositionKey: String = "UPPER",
    val hookTitleDurationMs: Long = 3_000L,
    val hookTitleFontSizeScale: Float = 1.0f,
    val hookTitleBehindPerson: Boolean = false,
    val hookTitleCastSubjectShadow: Boolean = true,
    val hookTitleEntranceTransitionKey: String = "SOFT_FADE",
    val hookTitleExitTransitionKey: String = "FADE",
    val hookTitleDropMotionBlur: Boolean = true,
    val hookTitleMatchRoomLighting: Boolean = true,
    val hookTitleSoundFxEnabled: Boolean = true,
    val hookTitleLayoutModeKey: String = "STANDARD",
    val hookTitleHorizonYFraction: Float? = null,
    val hookTitleHorizonTiltDeg: Float = 0f,
    val hookTitleHorizonPerspectiveYawDeg: Float = 0f,
    val hookTitleClipBehindHorizon: Boolean = false,
    val hookTitleExitTriggerKey: String = "FIXED_TIMER",
    val hookTitleWalkOutTriggerMs: Long? = null,
    val hookTitleSideColorArgb: Long? = null,
    val hookTitleOutlineColorArgb: Long? = null,
    val hookTitleShadowColorArgb: Long? = null,
    val hookTitleFontKey: String = "HEAVY_SANS",
    val hookTitleCastShadowStrength: Float = 0.55f,
    val hookTitleCastShadowDistance: Float = 0.30f,
    val hookTitleCastShadowSoftness: Float = 0.45f,
    val hookTitleCastShadowAngleDeg: Float? = null,
    val excludedSceneIds: List<String> = emptyList(),
    val customTrimsByTakeId: Map<String, SavedShotTrim> = emptyMap(),
)

@Serializable
enum class TimelineActionType {
    ZOOM,
    TRANSITION,
    DIRECTION,
    HOLD,
}

@Serializable
data class TimelineAction(
    val id: String,
    val type: TimelineActionType,
    val positionFraction: Float,
    val wordIndex: Int = 0,
    val label: String,
    val transitionTag: String? = null,
    val transitionRole: String? = null,
    val direction: String? = null,
    val iconHint: String? = null,
    val zoomRatio: Float? = null,
    val durationMs: Long = 0L,
    val easeInOut: Boolean = true,
    val tone: String? = null,
    val endOfClip: Boolean = false,
)

@Serializable
data class Scene(
    val id: String,
    val title: String,
    val rawScript: String,
    val spokenScript: String,
    val topic: String? = null,
    val targetFileName: String? = null,
    val initialCameraFront: Boolean? = null,
    val initialZoomRatio: Float? = null,
    val targetWpmOverride: Int? = null,
    val startHoldSeconds: Float = 0f,
    val endHoldSeconds: Float = 0f,
    val preserveSilence: Boolean = false,
    val startDirections: List<String> = emptyList(),
    val endDirections: List<String> = emptyList(),
    val cueMarkers: List<CueMarker> = emptyList(),
    val timelineActions: List<TimelineAction> = emptyList(),
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val takes: List<Take> = emptyList(),
    val parentSceneTitle: String? = null,
    /** When set, the scene is archived: hidden from the main list until restored. */
    val archivedAtEpochMs: Long? = null,
    val shotId: String? = null,
    val shotNumber: Int? = null,
    val totalShotsInScene: Int? = null,
    val voiceId: String? = null,
    val voiceName: String? = null,
    val defaultHookText: String? = null,
    /** AI-written on-screen hook title options to pick from. */
    val hookTitleOptions: List<String> = emptyList(),
    /** AI's view on whether this opening suits an on-screen title; null = no opinion. */
    val hookTitleFit: Boolean? = null,
    /** Empty-frame lead-in before walking into this shot, in seconds. Per shot; null/0 = off. */
    val walkInHookSeconds: Float? = null,
    val driveFileId: String? = null,
    val driveModifiedTime: String? = null,
    val driveFileName: String? = null,
    val driveRelativePath: String? = null,
    val projectId: String? = null,
    val assembledVideo: AssembledVideoRecord? = null,
    val assemblySettings: SavedAssemblySettings? = null,
) {
    val resolvedProjectId: String
        get() = projectId?.takeIf { it.isNotBlank() } ?: VideoProject.DEFAULT_PROJECT_ID

    val wordCount: Int
        get() = spokenScript
            .trim()
            .split(Regex("\\s+"))
            .count { it.isNotBlank() }

    val hasAutomatedZoom: Boolean
        get() = initialZoomRatio != null ||
            timelineActions.any { it.type == TimelineActionType.ZOOM || it.zoomRatio != null }
}

@Serializable
data class TeleprompterSettings(
    val scrollSpeedPxPerSec: Float = 90f,
    val fontSizeSp: Float = 32f,
    val countdownSeconds: Int = 3,
    val walkInHookSeconds: Float = 0f,
    val directionDisplaySeconds: Float = 3.0f,
    val overlayOpacity: Float = 0.45f,
    val mirrorFrontRecording: Boolean = true,
    val targetWordsPerMinute: Int = DEFAULT_TARGET_WPM,
    val targetSecondsPerCut: Float = DEFAULT_TARGET_SECONDS_PER_CUT,
    val syncScrollToWpm: Boolean = true,
    val autoStopOnSilence: Boolean = true,
    val silenceStopSeconds: Float = DEFAULT_SILENCE_STOP_SECONDS,
    val defaultSkinRednessReduction: Float = 0f,
    val defaultColorWarmth: Float = 0f,
    val defaultMatchAudioLoudness: Boolean = true,
    val defaultWindFilterEnabled: Boolean = false,
    val defaultVoiceIsolationEnabled: Boolean = false,
    val defaultQuietLeadInEnabled: Boolean = true,
    val defaultMusicVolume: Float = 0.25f,
    val defaultBurnCaptions: Boolean = false,
    val defaultCaptionStyle: String = "BOLD_POP",
    val defaultCaptionPosition: String = "SOCIAL_SAFE",
    val defaultHookTitleColorArgb: Long = 0xFFF5F2EBL,
    val defaultHookTitleStyle: String = "CINEMA_3D",
    val defaultCutTightness: String = DEFAULT_CUT_TIGHTNESS,
    val aiEngineMode: String = DEFAULT_AI_ENGINE_MODE,
    val geminiApiKey: String = "",
    val geminiModelName: String = DEFAULT_GEMINI_MODEL,
    val managedAiEndpointUrl: String = "",
    val defaultScriptVoiceId: String = BuiltInScriptVoices.DEFAULT_ID,
    val driveConnected: Boolean = false,
    val driveFolderName: String = DEFAULT_DRIVE_FOLDER_NAME,
    val driveFolderId: String = "",
    val driveLastSyncEpochMs: Long = 0L,
    val debugProPreviewEnabled: Boolean = false,
    val activeProjectId: String = VideoProject.DEFAULT_PROJECT_ID,
    val completedAssembledExportsCount: Int = 0,
    val exportMilestoneNudgeDismissed: Boolean = false,
) {
    /** Average number of spoken words expected per camera cut based on target pacing. */
    val targetWordsPerCut: Float
        get() = (targetWordsPerMinute.coerceAtLeast(1) / 60f) * targetSecondsPerCut.coerceAtLeast(0.1f)

    /** Estimated speaking duration in seconds for a script with [wordCount] words. */
    fun estimatedDurationSeconds(wordCount: Int, wpmOverride: Int? = null): Float {
        if (wordCount <= 0) return 0f
        val effectiveWpm = (wpmOverride ?: targetWordsPerMinute).coerceAtLeast(1)
        return (wordCount.toFloat() / effectiveWpm) * 60f
    }

    /** Estimated number of cuts for a script with [wordCount] words. */
    fun estimatedCutCount(wordCount: Int, wpmOverride: Int? = null): Int {
        val durationSec = estimatedDurationSeconds(wordCount, wpmOverride)
        if (durationSec <= 0f) return 0
        return kotlin.math.ceil(durationSec / targetSecondsPerCut.coerceAtLeast(0.1f)).toInt()
    }

    companion object {
        const val DEFAULT_TARGET_WPM = 140
        const val MIN_TARGET_WPM = 60
        const val MAX_TARGET_WPM = 260

        const val DEFAULT_TARGET_SECONDS_PER_CUT = 4.0f
        const val MIN_TARGET_SECONDS_PER_CUT = 1.0f
        const val MAX_TARGET_SECONDS_PER_CUT = 30.0f

        const val DEFAULT_SILENCE_STOP_SECONDS = 2.0f
        const val MIN_SILENCE_STOP_SECONDS = 0.8f
        const val MAX_SILENCE_STOP_SECONDS = 5.0f

        const val AI_ENGINE_AUTO = "AUTO"
        const val AI_ENGINE_MANAGED_CLOUD = "MANAGED_CLOUD"
        const val AI_ENGINE_ON_DEVICE = "ON_DEVICE"
        const val AI_ENGINE_CLOUD = "CLOUD"
        const val AI_ENGINE_OFFLINE = "OFFLINE"

        const val DEFAULT_AI_ENGINE_MODE = AI_ENGINE_AUTO
        const val DEFAULT_GEMINI_MODEL = "gemini-flash-lite-latest"
        const val FALLBACK_GEMINI_MODEL = "gemini-3.5-flash-lite"
        const val DEFAULT_CUT_TIGHTNESS = "NATURAL"
        const val DEFAULT_DRIVE_FOLDER_NAME = "VideoCrew"

        fun normalizeGeminiModelName(raw: String?): String {
            val cleaned = raw?.trim().orEmpty()
            return when {
                cleaned.isBlank() -> DEFAULT_GEMINI_MODEL
                cleaned == "gemini-2.5-flash" ||
                    cleaned == "gemini-2.5-flash-lite" ||
                    cleaned == "gemini-2.0-flash" -> DEFAULT_GEMINI_MODEL
                cleaned == "gemini-2.5-pro" -> "gemini-pro-latest"
                else -> cleaned
            }
        }
    }
}

@Serializable
data class ScenesDatabase(
    val scenes: List<Scene> = emptyList(),
)

@Serializable
data class OutroClip(
    val id: String,
    val name: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class OutroLibraryDatabase(
    val outros: List<OutroClip> = emptyList(),
)

@Serializable
data class IntroClip(
    val id: String,
    val name: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class IntroLibraryDatabase(
    val intros: List<IntroClip> = emptyList(),
)

@Serializable
data class MusicTrack(
    val id: String,
    val name: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class MusicLibraryDatabase(
    val tracks: List<MusicTrack> = emptyList(),
)

@Serializable
data class VideoProject(
    val id: String,
    val name: String,
    val category: String = "",
    val accentColorHex: String = DEFAULT_ACCENT_HEX,
    val driveFolderId: String? = null,
    val driveFolderName: String? = null,
    val defaultVoiceId: String? = null,
    val defaultIntroId: String? = null,
    val defaultOutroId: String? = null,
    val defaultMusicId: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
) {
    val isDefaultProject: Boolean
        get() = id == DEFAULT_PROJECT_ID

    val hasBrandDefaults: Boolean
        get() = !defaultVoiceId.isNullOrBlank() ||
            !defaultIntroId.isNullOrBlank() ||
            !defaultOutroId.isNullOrBlank() ||
            !defaultMusicId.isNullOrBlank()

    companion object {
        const val DEFAULT_PROJECT_ID = "default_my_videos"
        const val DEFAULT_PROJECT_NAME = "My Videos"
        const val DEFAULT_ACCENT_HEX = "#FF6B35"

        val PRESET_CATEGORIES = listOf(
            "Promotional",
            "Educational",
            "YouTube",
            "Client",
            "Personal",
        )

        val PRESET_ACCENT_COLORS = listOf(
            "#FF6B35",
            "#3B82F6",
            "#10B981",
            "#A855F7",
            "#EC4899",
            "#EAB308",
        )

        fun defaultProject(): VideoProject = VideoProject(
            id = DEFAULT_PROJECT_ID,
            name = DEFAULT_PROJECT_NAME,
            accentColorHex = DEFAULT_ACCENT_HEX,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
        )
    }
}

@Serializable
data class ProjectsDatabase(
    val projects: List<VideoProject> = emptyList(),
)
