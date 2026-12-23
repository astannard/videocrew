package com.uppergrades.videoprodpro.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.teleprompterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "teleprompter_settings",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SCROLL_SPEED = floatPreferencesKey("scroll_speed_px_per_sec")
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val COUNTDOWN_SECONDS = intPreferencesKey("countdown_seconds")
        val WALK_IN_HOOK_SECONDS = floatPreferencesKey("walk_in_hook_seconds")
        val DIRECTION_DISPLAY_SECONDS = floatPreferencesKey("direction_display_seconds")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front_recording")
        val TARGET_WORDS_PER_MINUTE = intPreferencesKey("target_words_per_minute")
        val TARGET_SECONDS_PER_CUT = floatPreferencesKey("target_seconds_per_cut")
        val SYNC_SCROLL_TO_WPM = booleanPreferencesKey("sync_scroll_to_wpm")
        val AUTO_STOP_ON_SILENCE = booleanPreferencesKey("auto_stop_on_silence")
        val SILENCE_STOP_SECONDS = floatPreferencesKey("silence_stop_seconds")
        val DEFAULT_SKIN_REDNESS_REDUCTION = floatPreferencesKey("default_skin_redness_reduction")
        val DEFAULT_COLOR_WARMTH = floatPreferencesKey("default_color_warmth")
        val DEFAULT_MATCH_AUDIO_LOUDNESS = booleanPreferencesKey("default_match_audio_loudness")
        val DEFAULT_WIND_FILTER_ENABLED = booleanPreferencesKey("default_wind_filter_enabled")
        val DEFAULT_VOICE_ISOLATION_ENABLED = booleanPreferencesKey("default_voice_isolation_enabled")
        val DEFAULT_QUIET_LEAD_IN_ENABLED = booleanPreferencesKey("default_quiet_lead_in_enabled")
        val DEFAULT_MUSIC_VOLUME = floatPreferencesKey("default_music_volume")
        val DEFAULT_BURN_CAPTIONS = booleanPreferencesKey("default_burn_captions")
        val DEFAULT_CAPTION_STYLE = stringPreferencesKey("default_caption_style")
        val DEFAULT_CAPTION_POSITION = stringPreferencesKey("default_caption_position")
        val DEFAULT_HOOK_TITLE_COLOR_ARGB = longPreferencesKey("default_hook_title_color_argb")
        val DEFAULT_HOOK_TITLE_STYLE = stringPreferencesKey("default_hook_title_style")
        val DEFAULT_CUT_TIGHTNESS = stringPreferencesKey("default_cut_tightness")
        val AI_ENGINE_MODE = stringPreferencesKey("ai_engine_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL_NAME = stringPreferencesKey("gemini_model_name")
        val MANAGED_AI_ENDPOINT_URL = stringPreferencesKey("managed_ai_endpoint_url")
        val DEFAULT_SCRIPT_VOICE_ID = stringPreferencesKey("default_script_voice_id")
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val DRIVE_FOLDER_NAME = stringPreferencesKey("drive_folder_name")
        val DRIVE_FOLDER_ID = stringPreferencesKey("drive_folder_id")
        val DRIVE_LAST_SYNC_EPOCH_MS = longPreferencesKey("drive_last_sync_epoch_ms")
        val DEBUG_PRO_PREVIEW_ENABLED = booleanPreferencesKey("debug_pro_preview_enabled")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
        val COMPLETED_ASSEMBLED_EXPORTS_COUNT = intPreferencesKey("completed_assembled_exports_count")
        val EXPORT_MILESTONE_NUDGE_DISMISSED = booleanPreferencesKey("export_milestone_nudge_dismissed")
    }

    val settings: Flow<TeleprompterSettings> = context.teleprompterDataStore.data.map { prefs ->
        TeleprompterSettings(
            scrollSpeedPxPerSec = prefs[Keys.SCROLL_SPEED] ?: 90f,
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 32f,
            countdownSeconds = prefs[Keys.COUNTDOWN_SECONDS] ?: 3,
            walkInHookSeconds = (prefs[Keys.WALK_IN_HOOK_SECONDS] ?: 0f).coerceIn(0f, 5f),
            directionDisplaySeconds = prefs[Keys.DIRECTION_DISPLAY_SECONDS] ?: 3.0f,
            overlayOpacity = prefs[Keys.OVERLAY_OPACITY] ?: 0.45f,
            mirrorFrontRecording = prefs[Keys.MIRROR_FRONT] ?: true,
            targetWordsPerMinute = (prefs[Keys.TARGET_WORDS_PER_MINUTE]
                ?: TeleprompterSettings.DEFAULT_TARGET_WPM)
                .coerceIn(TeleprompterSettings.MIN_TARGET_WPM, TeleprompterSettings.MAX_TARGET_WPM),
            targetSecondsPerCut = (prefs[Keys.TARGET_SECONDS_PER_CUT]
                ?: TeleprompterSettings.DEFAULT_TARGET_SECONDS_PER_CUT)
                .coerceIn(
                    TeleprompterSettings.MIN_TARGET_SECONDS_PER_CUT,
                    TeleprompterSettings.MAX_TARGET_SECONDS_PER_CUT,
                ),
            syncScrollToWpm = prefs[Keys.SYNC_SCROLL_TO_WPM] ?: true,
            autoStopOnSilence = prefs[Keys.AUTO_STOP_ON_SILENCE] ?: true,
            silenceStopSeconds = (prefs[Keys.SILENCE_STOP_SECONDS]
                ?: TeleprompterSettings.DEFAULT_SILENCE_STOP_SECONDS)
                .coerceIn(
                    TeleprompterSettings.MIN_SILENCE_STOP_SECONDS,
                    TeleprompterSettings.MAX_SILENCE_STOP_SECONDS,
                ),
            defaultSkinRednessReduction = (prefs[Keys.DEFAULT_SKIN_REDNESS_REDUCTION] ?: 0f)
                .coerceIn(0f, 1f),
            defaultColorWarmth = (prefs[Keys.DEFAULT_COLOR_WARMTH] ?: 0f)
                .coerceIn(-1f, 1f),
            defaultMatchAudioLoudness = prefs[Keys.DEFAULT_MATCH_AUDIO_LOUDNESS] ?: true,
            defaultWindFilterEnabled = prefs[Keys.DEFAULT_WIND_FILTER_ENABLED] ?: false,
            defaultVoiceIsolationEnabled = prefs[Keys.DEFAULT_VOICE_ISOLATION_ENABLED] ?: false,
            defaultQuietLeadInEnabled = prefs[Keys.DEFAULT_QUIET_LEAD_IN_ENABLED] ?: true,
            defaultMusicVolume = (prefs[Keys.DEFAULT_MUSIC_VOLUME] ?: 0.25f)
                .coerceIn(0.05f, 0.8f),
            defaultBurnCaptions = prefs[Keys.DEFAULT_BURN_CAPTIONS] ?: false,
            defaultCaptionStyle = prefs[Keys.DEFAULT_CAPTION_STYLE]
                ?: com.uppergrades.videoprodpro.domain.CaptionStyle.BOLD_POP.key,
            defaultCaptionPosition = prefs[Keys.DEFAULT_CAPTION_POSITION]
                ?: com.uppergrades.videoprodpro.domain.CaptionPosition.SOCIAL_SAFE.key,
            defaultHookTitleColorArgb = prefs[Keys.DEFAULT_HOOK_TITLE_COLOR_ARGB]
                ?: com.uppergrades.videoprodpro.domain.HookTitleConfig.DEFAULT_OFF_WHITE_ARGB,
            defaultHookTitleStyle = prefs[Keys.DEFAULT_HOOK_TITLE_STYLE]
                ?: com.uppergrades.videoprodpro.domain.HookTitleStyle.CINEMA_3D.key,
            defaultCutTightness = prefs[Keys.DEFAULT_CUT_TIGHTNESS]
                ?: TeleprompterSettings.DEFAULT_CUT_TIGHTNESS,
            aiEngineMode = prefs[Keys.AI_ENGINE_MODE] ?: TeleprompterSettings.DEFAULT_AI_ENGINE_MODE,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            geminiModelName = TeleprompterSettings.normalizeGeminiModelName(prefs[Keys.GEMINI_MODEL_NAME]),
            managedAiEndpointUrl = prefs[Keys.MANAGED_AI_ENDPOINT_URL] ?: "",
            defaultScriptVoiceId = prefs[Keys.DEFAULT_SCRIPT_VOICE_ID]
                ?.takeIf { it.isNotBlank() }
                ?: BuiltInScriptVoices.DEFAULT_ID,
            driveConnected = prefs[Keys.DRIVE_CONNECTED] ?: false,
            driveFolderName = prefs[Keys.DRIVE_FOLDER_NAME]
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME,
            driveFolderId = prefs[Keys.DRIVE_FOLDER_ID] ?: "",
            driveLastSyncEpochMs = prefs[Keys.DRIVE_LAST_SYNC_EPOCH_MS] ?: 0L,
            debugProPreviewEnabled = prefs[Keys.DEBUG_PRO_PREVIEW_ENABLED] ?: false,
            activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID]
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: VideoProject.DEFAULT_PROJECT_ID,
            completedAssembledExportsCount = (prefs[Keys.COMPLETED_ASSEMBLED_EXPORTS_COUNT] ?: 0)
                .coerceAtLeast(0),
            exportMilestoneNudgeDismissed = prefs[Keys.EXPORT_MILESTONE_NUDGE_DISMISSED] ?: false,
        )
    }

    suspend fun getSettings(): TeleprompterSettings = settings.first()

    suspend fun updateScrollSpeed(speedPxPerSec: Float) {
        context.teleprompterDataStore.edit { it[Keys.SCROLL_SPEED] = speedPxPerSec.coerceIn(15f, 260f) }
    }

    suspend fun updateFontSize(fontSizeSp: Float) {
        context.teleprompterDataStore.edit { it[Keys.FONT_SIZE] = fontSizeSp.coerceIn(18f, 56f) }
    }

    suspend fun updateCountdownSeconds(seconds: Int) {
        context.teleprompterDataStore.edit { it[Keys.COUNTDOWN_SECONDS] = seconds.coerceIn(0, 15) }
    }

    suspend fun updateWalkInHookSeconds(seconds: Float) {
        context.teleprompterDataStore.edit { it[Keys.WALK_IN_HOOK_SECONDS] = seconds.coerceIn(0f, 5f) }
    }

    suspend fun updateDirectionDisplaySeconds(seconds: Float) {
        context.teleprompterDataStore.edit { it[Keys.DIRECTION_DISPLAY_SECONDS] = seconds.coerceIn(1.5f, 8.0f) }
    }

    suspend fun updateOverlayOpacity(opacity: Float) {
        context.teleprompterDataStore.edit { it[Keys.OVERLAY_OPACITY] = opacity.coerceIn(0.15f, 0.85f) }
    }

    suspend fun updateMirrorFrontRecording(mirror: Boolean) {
        context.teleprompterDataStore.edit { it[Keys.MIRROR_FRONT] = mirror }
    }

    suspend fun updateTargetWordsPerMinute(wpm: Int) {
        val clamped = wpm.coerceIn(
            TeleprompterSettings.MIN_TARGET_WPM,
            TeleprompterSettings.MAX_TARGET_WPM,
        )
        context.teleprompterDataStore.edit { it[Keys.TARGET_WORDS_PER_MINUTE] = clamped }
    }

    suspend fun updateTargetSecondsPerCut(seconds: Float) {
        val clamped = seconds.coerceIn(
            TeleprompterSettings.MIN_TARGET_SECONDS_PER_CUT,
            TeleprompterSettings.MAX_TARGET_SECONDS_PER_CUT,
        )
        val rounded = (clamped * 10f).roundToInt() / 10f
        context.teleprompterDataStore.edit { it[Keys.TARGET_SECONDS_PER_CUT] = rounded }
    }

    suspend fun updateSyncScrollToWpm(sync: Boolean) {
        context.teleprompterDataStore.edit { it[Keys.SYNC_SCROLL_TO_WPM] = sync }
    }

    suspend fun updateAutoStopOnSilence(enabled: Boolean) {
        context.teleprompterDataStore.edit { it[Keys.AUTO_STOP_ON_SILENCE] = enabled }
    }

    suspend fun updateSilenceStopSeconds(seconds: Float) {
        val clamped = seconds.coerceIn(
            TeleprompterSettings.MIN_SILENCE_STOP_SECONDS,
            TeleprompterSettings.MAX_SILENCE_STOP_SECONDS,
        )
        val rounded = (clamped * 10f).roundToInt() / 10f
        context.teleprompterDataStore.edit { it[Keys.SILENCE_STOP_SECONDS] = rounded }
    }

    suspend fun updateAssemblyColorGrade(skinRednessReduction: Float, warmth: Float) {
        context.teleprompterDataStore.edit {
            it[Keys.DEFAULT_SKIN_REDNESS_REDUCTION] = skinRednessReduction.coerceIn(0f, 1f)
            it[Keys.DEFAULT_COLOR_WARMTH] = warmth.coerceIn(-1f, 1f)
        }
    }

    suspend fun updateAssemblyAudioAndCaptionPrefs(
        matchAudioLoudness: Boolean,
        windFilterEnabled: Boolean,
        musicVolume: Float,
        burnCaptions: Boolean,
        cutTightnessKey: String = TeleprompterSettings.DEFAULT_CUT_TIGHTNESS,
        voiceIsolationEnabled: Boolean = false,
        quietLeadInEnabled: Boolean = true,
        captionStyleKey: String = com.uppergrades.videoprodpro.domain.CaptionStyle.BOLD_POP.key,
        captionPositionKey: String = com.uppergrades.videoprodpro.domain.CaptionPosition.SOCIAL_SAFE.key,
    ) {
        context.teleprompterDataStore.edit {
            it[Keys.DEFAULT_MATCH_AUDIO_LOUDNESS] = matchAudioLoudness
            it[Keys.DEFAULT_WIND_FILTER_ENABLED] = windFilterEnabled
            it[Keys.DEFAULT_VOICE_ISOLATION_ENABLED] = voiceIsolationEnabled
            it[Keys.DEFAULT_QUIET_LEAD_IN_ENABLED] = quietLeadInEnabled
            it[Keys.DEFAULT_MUSIC_VOLUME] = musicVolume.coerceIn(0.05f, 0.8f)
            it[Keys.DEFAULT_BURN_CAPTIONS] = burnCaptions
            it[Keys.DEFAULT_CAPTION_STYLE] = captionStyleKey
            it[Keys.DEFAULT_CAPTION_POSITION] = captionPositionKey
            it[Keys.DEFAULT_CUT_TIGHTNESS] = cutTightnessKey
        }
    }

    suspend fun updateHookTitleDefaults(
        colorArgb: Long,
        styleKey: String,
    ) {
        context.teleprompterDataStore.edit {
            it[Keys.DEFAULT_HOOK_TITLE_COLOR_ARGB] = colorArgb
            it[Keys.DEFAULT_HOOK_TITLE_STYLE] = styleKey
        }
    }

    suspend fun updateAiEngineMode(mode: String) {
        context.teleprompterDataStore.edit { it[Keys.AI_ENGINE_MODE] = mode }
    }

    suspend fun updateGeminiApiKey(apiKey: String) {
        context.teleprompterDataStore.edit { it[Keys.GEMINI_API_KEY] = apiKey.trim() }
    }

    suspend fun updateGeminiModelName(modelName: String) {
        context.teleprompterDataStore.edit { it[Keys.GEMINI_MODEL_NAME] = modelName.trim() }
    }

    suspend fun updateManagedAiEndpointUrl(url: String) {
        context.teleprompterDataStore.edit { it[Keys.MANAGED_AI_ENDPOINT_URL] = url.trim() }
    }

    suspend fun updateDefaultScriptVoiceId(voiceId: String) {
        val cleaned = voiceId.trim().ifBlank { BuiltInScriptVoices.DEFAULT_ID }
        context.teleprompterDataStore.edit { it[Keys.DEFAULT_SCRIPT_VOICE_ID] = cleaned }
    }

    suspend fun updateDriveConnection(
        connected: Boolean,
        folderId: String? = null,
        folderName: String? = null,
    ) {
        context.teleprompterDataStore.edit { prefs ->
            prefs[Keys.DRIVE_CONNECTED] = connected
            if (folderId != null) {
                prefs[Keys.DRIVE_FOLDER_ID] = folderId.trim()
            }
            if (folderName != null) {
                prefs[Keys.DRIVE_FOLDER_NAME] = folderName.trim()
                    .ifBlank { TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME }
            }
        }
    }

    suspend fun updateDriveFolderName(folderName: String) {
        val cleaned = folderName.trim().ifBlank { TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME }
        context.teleprompterDataStore.edit { prefs ->
            val previous = prefs[Keys.DRIVE_FOLDER_NAME]?.trim().orEmpty()
            prefs[Keys.DRIVE_FOLDER_NAME] = cleaned
            if (!previous.equals(cleaned, ignoreCase = true)) {
                prefs[Keys.DRIVE_FOLDER_ID] = ""
            }
        }
    }

    suspend fun updateDriveLastSync(epochMs: Long) {
        context.teleprompterDataStore.edit { it[Keys.DRIVE_LAST_SYNC_EPOCH_MS] = epochMs.coerceAtLeast(0L) }
    }

    suspend fun clearDriveConnection() {
        context.teleprompterDataStore.edit { prefs ->
            prefs[Keys.DRIVE_CONNECTED] = false
            prefs[Keys.DRIVE_FOLDER_ID] = ""
        }
    }

    suspend fun updateDebugProPreviewEnabled(enabled: Boolean) {
        context.teleprompterDataStore.edit { it[Keys.DEBUG_PRO_PREVIEW_ENABLED] = enabled }
    }

    suspend fun updateActiveProjectId(projectId: String) {
        val cleaned = projectId.trim().ifBlank { VideoProject.DEFAULT_PROJECT_ID }
        context.teleprompterDataStore.edit { it[Keys.ACTIVE_PROJECT_ID] = cleaned }
    }

    suspend fun incrementCompletedAssembledExportsCount(): Int {
        var newCount = 0
        context.teleprompterDataStore.edit { prefs ->
            val current = (prefs[Keys.COMPLETED_ASSEMBLED_EXPORTS_COUNT] ?: 0).coerceAtLeast(0)
            newCount = current + 1
            prefs[Keys.COMPLETED_ASSEMBLED_EXPORTS_COUNT] = newCount
        }
        return newCount
    }

    suspend fun dismissExportMilestoneNudge() {
        context.teleprompterDataStore.edit { it[Keys.EXPORT_MILESTONE_NUDGE_DISMISSED] = true }
    }

    suspend fun resetToDefaults() {
        context.teleprompterDataStore.edit { it.clear() }
    }
}
