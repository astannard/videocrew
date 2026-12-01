package com.uppergrades.videoprodpro.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.teleprompterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "teleprompter_settings",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SCROLL_SPEED = floatPreferencesKey("scroll_speed_px_per_sec")
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val COUNTDOWN_SECONDS = intPreferencesKey("countdown_seconds")
        val DIRECTION_DISPLAY_SECONDS = floatPreferencesKey("direction_display_seconds")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front_recording")
    }

    val settings: Flow<TeleprompterSettings> = context.teleprompterDataStore.data.map { prefs ->
        TeleprompterSettings(
            scrollSpeedPxPerSec = prefs[Keys.SCROLL_SPEED] ?: 90f,
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 32f,
            countdownSeconds = prefs[Keys.COUNTDOWN_SECONDS] ?: 3,
            directionDisplaySeconds = prefs[Keys.DIRECTION_DISPLAY_SECONDS] ?: 3.0f,
            overlayOpacity = prefs[Keys.OVERLAY_OPACITY] ?: 0.45f,
            mirrorFrontRecording = prefs[Keys.MIRROR_FRONT] ?: true,
        )
    }

    suspend fun updateScrollSpeed(speedPxPerSec: Float) {
        context.teleprompterDataStore.edit { it[Keys.SCROLL_SPEED] = speedPxPerSec.coerceIn(15f, 260f) }
    }

    suspend fun updateFontSize(fontSizeSp: Float) {
        context.teleprompterDataStore.edit { it[Keys.FONT_SIZE] = fontSizeSp.coerceIn(18f, 56f) }
    }

    suspend fun updateCountdownSeconds(seconds: Int) {
        context.teleprompterDataStore.edit { it[Keys.COUNTDOWN_SECONDS] = seconds.coerceIn(0, 15) }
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
}
