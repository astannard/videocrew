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
)

@Serializable
data class Scene(
    val id: String,
    val title: String,
    val rawScript: String,
    val spokenScript: String,
    val startDirections: List<String> = emptyList(),
    val endDirections: List<String> = emptyList(),
    val cueMarkers: List<CueMarker> = emptyList(),
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val takes: List<Take> = emptyList(),
)

@Serializable
data class TeleprompterSettings(
    val scrollSpeedPxPerSec: Float = 90f,
    val fontSizeSp: Float = 32f,
    val countdownSeconds: Int = 3,
    val directionDisplaySeconds: Float = 3.0f,
    val overlayOpacity: Float = 0.45f,
    val mirrorFrontRecording: Boolean = true,
)

@Serializable
data class ScenesDatabase(
    val scenes: List<Scene> = emptyList(),
)
