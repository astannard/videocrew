package com.uppergrades.videoprodpro.ui.scenes

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.camera.AssembledVideoResult
import com.uppergrades.videoprodpro.camera.AssemblyInputClip
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.ClipSilenceTrimmer
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.ShotColorMatcher
import com.uppergrades.videoprodpro.domain.ShotColorProfile
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import com.uppergrades.videoprodpro.domain.ZipScriptImporter
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AssemblyShotOption(
    val sceneId: String,
    val title: String,
    val spokenScript: String,
    val shotNumber: Int?,
    val takeNumber: Int,
    val isFavoriteTake: Boolean,
    val filePath: String,
    val durationMs: Long,
    val wordCount: Int,
    val startHoldSeconds: Float,
    val endHoldSeconds: Float,
    val preserveSilence: Boolean,
    val autoTrimStartMs: Long = 0L,
    val autoTrimEndMs: Long = durationMs,
    val customTrimStartMs: Long? = null,
    val customTrimEndMs: Long? = null,
    val included: Boolean = true,
) {
    val effectiveTrimStartMs: Long
        get() = customTrimStartMs ?: if (preserveSilence) 0L else autoTrimStartMs

    val effectiveTrimEndMs: Long
        get() = customTrimEndMs ?: if (preserveSilence) durationMs else autoTrimEndMs

    val hasCustomTrim: Boolean
        get() = customTrimStartMs != null && customTrimEndMs != null
}

sealed interface SceneAssemblyUiState {
    data object Idle : SceneAssemblyUiState
    data class Configuring(
        val sceneTitle: String,
        val shots: List<AssemblyShotOption>,
        val autoCropSilence: Boolean = true,
        val skinRednessReduction: Float = 0f,
        val warmth: Float = 0f,
        val matchColorAcrossShots: Boolean = shots.size >= 2,
        val shotColorCorrections: Map<String, ShotColorCorrection> = emptyMap(),
        val isAnalyzingShotColors: Boolean = false,
        val isAnalyzingTrims: Boolean = false,
        val previewSceneId: String? = shots.firstOrNull()?.sceneId,
        val selectedIntroId: String? = null,
        val previewIntroId: String? = null,
        val selectedOutroId: String? = null,
        val previewOutroId: String? = null,
        val selectedMusicId: String? = null,
        val musicVolume: Float = 0.25f,
        val matchAudioLoudness: Boolean = true,
        val windFilterEnabled: Boolean = false,
        val burnCaptions: Boolean = false,
    ) : SceneAssemblyUiState
    data class InProgress(
        val sceneTitle: String,
        val stage: String,
        val progressFraction: Float,
    ) : SceneAssemblyUiState
    data class Completed(
        val result: AssembledVideoResult,
        val isExportedToPhotos: Boolean = false,
    ) : SceneAssemblyUiState
}

class ScenesViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as VideoProdProApp).container
    private val sceneRepository = container.sceneRepository
    private val introRepository = container.introRepository
    private val outroRepository = container.outroRepository
    private val musicRepository = container.musicRepository
    private val preferencesRepository = container.preferencesRepository
    private val transitionCatalog = container.transitionCatalog
    private val sceneVideoAssembler = container.sceneVideoAssembler
    val takeStorageManager = container.takeStorageManager

    val scenes: StateFlow<List<Scene>> = sceneRepository.scenes
    val intros: StateFlow<List<IntroClip>> = introRepository.intros
    val outros: StateFlow<List<OutroClip>> = outroRepository.outros
    val musicTracks: StateFlow<List<MusicTrack>> = musicRepository.tracks
    val settings: StateFlow<TeleprompterSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeleprompterSettings(),
    )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _assemblyUiState = MutableStateFlow<SceneAssemblyUiState>(SceneAssemblyUiState.Idle)
    val assemblyUiState: StateFlow<SceneAssemblyUiState> = _assemblyUiState.asStateFlow()

    private var assemblyJob: Job? = null
    private var shotColorAnalysisJob: Job? = null
    private var shotTrimAnalysisJob: Job? = null
    private var cachedShotColorProfiles: Map<String, ShotColorProfile> = emptyMap()

    fun importZipUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Unable to open selected ZIP file")
                    stream.use { ZipScriptImporter.importFromZip(it, transitionCatalog) }
                }
            }
            result.onSuccess { drafts ->
                if (drafts.isEmpty()) {
                    _messages.tryEmit("No .txt or .md script files found in that ZIP")
                } else {
                    sceneRepository.addImportedScenes(drafts)
                    val shotCount = drafts.count { it.shotNumber != null }
                    val label = when {
                        shotCount > 0 -> "${drafts.size} ${if (drafts.size == 1) "shot" else "shots"}"
                        drafts.size == 1 -> "1 scene"
                        else -> "${drafts.size} scenes"
                    }
                    _messages.tryEmit("Imported $label from ZIP")
                }
            }.onFailure { err ->
                _messages.tryEmit("ZIP import failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun importSingleTextUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val displayName = queryDisplayName(uri) ?: "Imported Script.md"
                    val stream = resolver.openInputStream(uri)
                        ?: error("Unable to open selected file")
                    val raw = stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
                    ZipScriptImporter.importTextFile(displayName, raw, transitionCatalog)
                }
            }
            result.onSuccess { drafts ->
                sceneRepository.addImportedScenes(drafts)
                if (drafts.size > 1) {
                    val parentName = drafts.first().parentSceneTitle ?: drafts.first().sourceFileName
                    _messages.tryEmit("Imported \"$parentName\" (${drafts.size} shots)")
                } else if (drafts.size == 1) {
                    _messages.tryEmit("Imported \"${drafts.first().title}\"")
                }
            }.onFailure { err ->
                _messages.tryEmit("File import failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun createScene(title: String, rawScript: String) {
        viewModelScope.launch {
            val created = sceneRepository.createScenesFromInput(title, rawScript)
            if (created.size > 1) {
                val parentName = created.first().parentSceneTitle ?: title.ifBlank { "Scene" }
                _messages.tryEmit("Added \"$parentName\" (${created.size} shots)")
            } else if (created.isNotEmpty()) {
                _messages.tryEmit("Added \"${created.first().title}\"")
            }
        }
    }

    fun updateScene(sceneId: String, title: String, rawScript: String) {
        viewModelScope.launch {
            sceneRepository.updateScene(sceneId, title, rawScript)
            _messages.tryEmit("Updated scene")
        }
    }

    fun deleteScene(sceneId: String) {
        viewModelScope.launch {
            sceneRepository.deleteScene(sceneId)
            _messages.tryEmit("Scene deleted")
        }
    }

    fun deleteSceneGroup(sceneTitle: String, sceneIds: List<String>) {
        viewModelScope.launch {
            sceneRepository.deleteScenes(sceneIds)
            _messages.tryEmit("Deleted \"$sceneTitle\" (${sceneIds.size} shots)")
        }
    }

    fun deleteAllScenes() {
        viewModelScope.launch {
            sceneRepository.deleteAllScenes()
            _messages.tryEmit("All scenes cleared")
        }
    }

    fun moveScene(sceneId: String, moveUp: Boolean) {
        viewModelScope.launch {
            sceneRepository.moveScene(sceneId, moveUp)
        }
    }

    fun loadSampleScenes() {
        viewModelScope.launch {
            sceneRepository.loadSampleScenes()
            _messages.tryEmit("Added 2 sample scenes")
        }
    }

    fun toggleFavoriteTake(sceneId: String, takeId: String) {
        viewModelScope.launch {
            val scene = scenes.value.find { it.id == sceneId }
            val wasFav = scene?.takes?.find { it.id == takeId }?.isFavorite == true
            sceneRepository.toggleFavoriteTake(sceneId, takeId)
            _messages.tryEmit(
                if (wasFav) "Cleared best take selection" else "Starred as best take for assembly",
            )
        }
    }

    fun deleteTake(sceneId: String, takeId: String) {
        viewModelScope.launch {
            sceneRepository.deleteTake(sceneId, takeId)
            _messages.tryEmit("Take deleted")
        }
    }

    fun exportTakeToPhotos(sceneId: String, take: Take) {
        viewModelScope.launch {
            val res = takeStorageManager.exportTakeToPhotos(take)
            res.onSuccess { uri ->
                sceneRepository.markTakeExported(sceneId, take.id, uri.toString())
                _messages.tryEmit("Exported \"${take.displayName}\" to Photos (Movies/VideoProdPro)")
            }.onFailure { err ->
                _messages.tryEmit("Export failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun exportAllTakesToPhotos(scene: Scene) {
        viewModelScope.launch {
            val pending = scene.takes.filterNot { it.isExportedToPhotos }
            val targets = pending.ifEmpty { scene.takes }
            if (targets.isEmpty()) {
                _messages.tryEmit("No takes to export")
                return@launch
            }
            var exportedCount = 0
            for (take in targets) {
                val res = takeStorageManager.exportTakeToPhotos(take)
                res.onSuccess { uri ->
                    sceneRepository.markTakeExported(scene.id, take.id, uri.toString())
                    exportedCount++
                }
            }
            _messages.tryEmit("Exported $exportedCount of ${targets.size} takes to Photos")
        }
    }

    private fun pickPreferredTake(shot: Scene): Take? {
        val validTakes = shot.takes
            .filter { File(it.filePath).exists() && File(it.filePath).length() > 0L }
            .sortedByDescending { it.takeNumber }
        // Prefer user-starred best take; fall back to latest take
        return validTakes.firstOrNull { it.isFavorite } ?: validTakes.firstOrNull()
    }

    fun openAssemblyOptions(
        sceneGroupTitle: String,
        scenesToAssemble: List<Scene>,
    ) {
        if (_assemblyUiState.value is SceneAssemblyUiState.InProgress) return

        val options = scenesToAssemble.mapNotNull { shot ->
            val preferredTake = pickPreferredTake(shot) ?: return@mapNotNull null
            AssemblyShotOption(
                sceneId = shot.id,
                title = shot.title,
                spokenScript = shot.spokenScript,
                shotNumber = shot.shotNumber,
                takeNumber = preferredTake.takeNumber,
                isFavoriteTake = preferredTake.isFavorite,
                filePath = preferredTake.filePath,
                durationMs = preferredTake.durationMs,
                wordCount = shot.wordCount,
                startHoldSeconds = shot.startHoldSeconds,
                endHoldSeconds = shot.endHoldSeconds,
                preserveSilence = shot.preserveSilence || shot.wordCount == 0,
                autoTrimStartMs = 0L,
                autoTrimEndMs = preferredTake.durationMs,
                included = true,
            )
        }

        if (options.isEmpty()) {
            _messages.tryEmit("Record at least one take before assembling")
            return
        }

        val currentSettings = settings.value
        val shouldAnalyzeColors = options.size >= 2
        cachedShotColorProfiles = emptyMap()
        _assemblyUiState.value = SceneAssemblyUiState.Configuring(
            sceneTitle = sceneGroupTitle,
            shots = options,
            autoCropSilence = true,
            skinRednessReduction = currentSettings.defaultSkinRednessReduction,
            warmth = currentSettings.defaultColorWarmth,
            matchColorAcrossShots = shouldAnalyzeColors,
            shotColorCorrections = emptyMap(),
            isAnalyzingShotColors = shouldAnalyzeColors,
            isAnalyzingTrims = true,
            previewSceneId = options.firstOrNull()?.sceneId,
            musicVolume = currentSettings.defaultMusicVolume,
            matchAudioLoudness = currentSettings.defaultMatchAudioLoudness,
            windFilterEnabled = currentSettings.defaultWindFilterEnabled,
            burnCaptions = currentSettings.defaultBurnCaptions,
        )

        shotColorAnalysisJob?.cancel()
        if (shouldAnalyzeColors) {
            shotColorAnalysisJob = viewModelScope.launch {
                val profiles = withContext(Dispatchers.IO) {
                    options.mapNotNull { shot ->
                        ShotColorMatcher.analyzeVideoFile(File(shot.filePath))?.let { shot.sceneId to it }
                    }.toMap()
                }
                cachedShotColorProfiles = profiles
                val latest = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return@launch
                val includedIds = latest.shots.filter { it.included }.map { it.sceneId }.toSet()
                val corrections = ShotColorMatcher.computeCorrections(
                    profiles.filterKeys { it in includedIds },
                )
                _assemblyUiState.value = latest.copy(
                    shotColorCorrections = corrections,
                    isAnalyzingShotColors = false,
                )
            }
        }

        // Precompute initial auto-crop trim ranges per shot so the user can visually nudge them live
        shotTrimAnalysisJob?.cancel()
        shotTrimAnalysisJob = viewModelScope.launch {
            val trimsBySceneId = withContext(Dispatchers.IO) {
                options.associate { shot ->
                    val range = ClipSilenceTrimmer.detectTrimRange(
                        file = File(shot.filePath),
                        startHoldSeconds = shot.startHoldSeconds,
                        endHoldSeconds = shot.endHoldSeconds,
                    )
                    shot.sceneId to range
                }
            }
            val latest = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return@launch
            _assemblyUiState.value = latest.copy(
                shots = latest.shots.map { shot ->
                    val detected = trimsBySceneId[shot.sceneId]
                    if (detected != null && detected.totalDurationMs > 0L) {
                        shot.copy(
                            durationMs = detected.totalDurationMs,
                            autoTrimStartMs = detected.startMs,
                            autoTrimEndMs = detected.endMs,
                        )
                    } else {
                        shot
                    }
                },
                isAnalyzingTrims = false,
            )
        }
    }

    fun toggleGlobalAutoCrop() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(autoCropSilence = !current.autoCropSilence)
    }

    fun toggleMatchColorAcrossShots() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(matchColorAcrossShots = !current.matchColorAcrossShots)
    }

    fun updateAssemblySkinRedness(strength: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(skinRednessReduction = strength.coerceIn(0f, 1f))
    }

    fun updateAssemblyWarmth(warmth: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(warmth = warmth.coerceIn(-1f, 1f))
    }

    fun resetAssemblyColorGrade() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(skinRednessReduction = 0f, warmth = 0f)
    }

    fun updateShotCustomTrim(sceneId: String, startMs: Long, endMs: Long) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            shots = current.shots.map { shot ->
                if (shot.sceneId == sceneId && shot.durationMs > 0L) {
                    val clampedStart = startMs.coerceIn(0L, (shot.durationMs - 250L).coerceAtLeast(0L))
                    val clampedEnd = endMs.coerceIn((clampedStart + 250L).coerceAtMost(shot.durationMs), shot.durationMs)
                    shot.copy(
                        customTrimStartMs = clampedStart,
                        customTrimEndMs = clampedEnd,
                    )
                } else {
                    shot
                }
            },
        )
    }

    fun resetShotTrimToAuto(sceneId: String) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            shots = current.shots.map { shot ->
                if (shot.sceneId == sceneId) {
                    shot.copy(customTrimStartMs = null, customTrimEndMs = null)
                } else {
                    shot
                }
            },
        )
    }

    fun selectAssemblyPreviewShot(sceneId: String) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        if (current.shots.any { it.sceneId == sceneId }) {
            _assemblyUiState.value = current.copy(
                previewSceneId = sceneId,
                previewIntroId = null,
                previewOutroId = null,
            )
        }
    }

    fun selectAssemblyIntro(introId: String?) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            selectedIntroId = introId,
            previewIntroId = introId,
            previewOutroId = if (introId != null) null else current.previewOutroId,
        )
    }

    fun importIntroUri(uri: Uri) {
        viewModelScope.launch {
            val displayName = withContext(Dispatchers.IO) { queryDisplayName(uri) }
            val result = introRepository.importIntro(uri, displayName)
            result.onSuccess { clip ->
                val current = _assemblyUiState.value
                if (current is SceneAssemblyUiState.Configuring) {
                    _assemblyUiState.value = current.copy(
                        selectedIntroId = clip.id,
                        previewIntroId = clip.id,
                        previewOutroId = null,
                    )
                }
                _messages.tryEmit("Added intro \"${clip.name}\"")
            }.onFailure { err ->
                _messages.tryEmit("Failed to add intro: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun deleteIntro(introId: String) {
        viewModelScope.launch {
            introRepository.deleteIntro(introId)
            val current = _assemblyUiState.value
            if (current is SceneAssemblyUiState.Configuring) {
                _assemblyUiState.value = current.copy(
                    selectedIntroId = current.selectedIntroId.takeUnless { it == introId },
                    previewIntroId = current.previewIntroId.takeUnless { it == introId },
                )
            }
            _messages.tryEmit("Intro removed")
        }
    }

    fun selectAssemblyOutro(outroId: String?) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            selectedOutroId = outroId,
            previewOutroId = outroId,
            previewIntroId = if (outroId != null) null else current.previewIntroId,
        )
    }

    fun importOutroUri(uri: Uri) {
        viewModelScope.launch {
            val displayName = withContext(Dispatchers.IO) { queryDisplayName(uri) }
            val result = outroRepository.importOutro(uri, displayName)
            result.onSuccess { clip ->
                val current = _assemblyUiState.value
                if (current is SceneAssemblyUiState.Configuring) {
                    _assemblyUiState.value = current.copy(
                        selectedOutroId = clip.id,
                        previewOutroId = clip.id,
                        previewIntroId = null,
                    )
                }
                _messages.tryEmit("Added outro \"${clip.name}\"")
            }.onFailure { err ->
                _messages.tryEmit("Failed to add outro: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun deleteOutro(outroId: String) {
        viewModelScope.launch {
            outroRepository.deleteOutro(outroId)
            val current = _assemblyUiState.value
            if (current is SceneAssemblyUiState.Configuring) {
                _assemblyUiState.value = current.copy(
                    selectedOutroId = current.selectedOutroId.takeUnless { it == outroId },
                    previewOutroId = current.previewOutroId.takeUnless { it == outroId },
                )
            }
            _messages.tryEmit("Outro removed")
        }
    }

    fun selectAssemblyMusic(musicId: String?) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(selectedMusicId = musicId)
    }

    fun importMusicUri(uri: Uri) {
        viewModelScope.launch {
            val displayName = withContext(Dispatchers.IO) { queryDisplayName(uri) }
            val result = musicRepository.importTrack(uri, displayName)
            result.onSuccess { track ->
                val current = _assemblyUiState.value
                if (current is SceneAssemblyUiState.Configuring) {
                    _assemblyUiState.value = current.copy(selectedMusicId = track.id)
                }
                _messages.tryEmit("Added music \"${track.name}\"")
            }.onFailure { err ->
                _messages.tryEmit("Failed to add music: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun deleteMusic(musicId: String) {
        viewModelScope.launch {
            musicRepository.deleteTrack(musicId)
            val current = _assemblyUiState.value
            if (current is SceneAssemblyUiState.Configuring) {
                _assemblyUiState.value = current.copy(
                    selectedMusicId = current.selectedMusicId.takeUnless { it == musicId },
                )
            }
            _messages.tryEmit("Music track removed")
        }
    }

    fun updateAssemblyMusicVolume(volume: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(musicVolume = volume.coerceIn(0.05f, 0.8f))
    }

    fun toggleMatchAudioLoudness() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(matchAudioLoudness = !current.matchAudioLoudness)
    }

    fun toggleWindFilter() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(windFilterEnabled = !current.windFilterEnabled)
    }

    fun toggleBurnCaptions() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(burnCaptions = !current.burnCaptions)
    }

    fun toggleShotPreserveSilence(sceneId: String) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            shots = current.shots.map { shot ->
                if (shot.sceneId == sceneId) {
                    shot.copy(
                        preserveSilence = !shot.preserveSilence,
                        customTrimStartMs = null,
                        customTrimEndMs = null,
                    )
                } else {
                    shot
                }
            },
        )
    }

    fun toggleShotIncluded(sceneId: String) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val updatedShots = current.shots.map { shot ->
            if (shot.sceneId == sceneId) {
                shot.copy(included = !shot.included)
            } else {
                shot
            }
        }
        val nextPreviewId = if (current.previewSceneId == sceneId && updatedShots.none { it.sceneId == sceneId && it.included }) {
            updatedShots.firstOrNull { it.included }?.sceneId ?: current.previewSceneId
        } else {
            current.previewSceneId
        }
        val includedIds = updatedShots.filter { it.included }.map { it.sceneId }.toSet()
        val updatedCorrections = if (cachedShotColorProfiles.isNotEmpty()) {
            ShotColorMatcher.computeCorrections(
                cachedShotColorProfiles.filterKeys { it in includedIds },
            )
        } else {
            current.shotColorCorrections
        }
        _assemblyUiState.value = current.copy(
            shots = updatedShots,
            previewSceneId = nextPreviewId,
            shotColorCorrections = updatedCorrections,
        )
    }

    fun dismissAssemblyOptions() {
        shotColorAnalysisJob?.cancel()
        shotColorAnalysisJob = null
        shotTrimAnalysisJob?.cancel()
        shotTrimAnalysisJob = null
        if (_assemblyUiState.value is SceneAssemblyUiState.Configuring) {
            _assemblyUiState.value = SceneAssemblyUiState.Idle
        }
    }

    fun confirmAssemblyFromOptions() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val selectedShots = current.shots.filter { it.included }
        if (selectedShots.isEmpty()) {
            _messages.tryEmit("Select at least one shot to assemble")
            return
        }

        shotColorAnalysisJob?.cancel()
        shotColorAnalysisJob = null
        shotTrimAnalysisJob?.cancel()
        shotTrimAnalysisJob = null

        val flagsBySceneId = current.shots.associate { it.sceneId to it.preserveSilence }
        val colorGrade = VideoColorGrade(
            skinRednessReduction = current.skinRednessReduction,
            warmth = current.warmth,
        )
        viewModelScope.launch {
            sceneRepository.updatePreserveSilenceFlags(flagsBySceneId)
            preferencesRepository.updateAssemblyColorGrade(
                skinRednessReduction = colorGrade.clampedSkinRedness,
                warmth = colorGrade.clampedWarmth,
            )
            preferencesRepository.updateAssemblyAudioAndCaptionPrefs(
                matchAudioLoudness = current.matchAudioLoudness,
                windFilterEnabled = current.windFilterEnabled,
                musicVolume = current.musicVolume,
                burnCaptions = current.burnCaptions,
            )
        }

        val shouldMatchColors = current.matchColorAcrossShots && selectedShots.size >= 2
        val clips = selectedShots.map { shot ->
            AssemblyInputClip(
                file = File(shot.filePath),
                title = shot.title,
                spokenScript = shot.spokenScript,
                startHoldSeconds = shot.startHoldSeconds,
                endHoldSeconds = shot.endHoldSeconds,
                preserveSilence = shot.preserveSilence,
                explicitTrimStartMs = shot.customTrimStartMs,
                explicitTrimEndMs = shot.customTrimEndMs,
                shotColorCorrection = if (shouldMatchColors) {
                    current.shotColorCorrections[shot.sceneId]
                } else {
                    ShotColorCorrection.IDENTITY
                },
            )
        }
        val selectedIntro = current.selectedIntroId?.let { id ->
            intros.value.firstOrNull { it.id == id }
        }
        val selectedOutro = current.selectedOutroId?.let { id ->
            outros.value.firstOrNull { it.id == id }
        }
        val selectedMusic = current.selectedMusicId?.let { id ->
            musicTracks.value.firstOrNull { it.id == id }
        }

        startAssembly(
            sceneGroupTitle = current.sceneTitle,
            clips = clips,
            autoCropSilence = current.autoCropSilence,
            colorGrade = colorGrade,
            matchColorAcrossShots = shouldMatchColors,
            introClip = selectedIntro,
            outroClip = selectedOutro,
            musicTrack = selectedMusic,
            musicVolume = current.musicVolume,
            matchAudioLoudness = current.matchAudioLoudness,
            windFilterEnabled = current.windFilterEnabled,
            burnCaptions = current.burnCaptions,
        )
    }

    fun assembleScenesVideo(
        sceneGroupTitle: String,
        scenesToAssemble: List<Scene>,
        autoCropSilence: Boolean = true,
        colorGrade: VideoColorGrade = VideoColorGrade(
            skinRednessReduction = settings.value.defaultSkinRednessReduction,
            warmth = settings.value.defaultColorWarmth,
        ),
        matchColorAcrossShots: Boolean = scenesToAssemble.size >= 2,
    ) {
        if (_assemblyUiState.value is SceneAssemblyUiState.InProgress) return

        val clips = scenesToAssemble.mapNotNull { shot ->
            val preferredTake = pickPreferredTake(shot) ?: return@mapNotNull null
            AssemblyInputClip(
                file = File(preferredTake.filePath),
                title = shot.title,
                spokenScript = shot.spokenScript,
                startHoldSeconds = shot.startHoldSeconds,
                endHoldSeconds = shot.endHoldSeconds,
                preserveSilence = shot.preserveSilence || shot.wordCount == 0,
            )
        }

        if (clips.isEmpty()) {
            _messages.tryEmit("Record at least one take before assembling")
            return
        }

        val currentSettings = settings.value
        startAssembly(
            sceneGroupTitle = sceneGroupTitle,
            clips = clips,
            autoCropSilence = autoCropSilence,
            colorGrade = colorGrade,
            matchColorAcrossShots = matchColorAcrossShots,
            matchAudioLoudness = currentSettings.defaultMatchAudioLoudness,
            windFilterEnabled = currentSettings.defaultWindFilterEnabled,
            burnCaptions = currentSettings.defaultBurnCaptions,
        )
    }

    private fun startAssembly(
        sceneGroupTitle: String,
        clips: List<AssemblyInputClip>,
        autoCropSilence: Boolean,
        colorGrade: VideoColorGrade = VideoColorGrade(),
        matchColorAcrossShots: Boolean = false,
        introClip: IntroClip? = null,
        outroClip: OutroClip? = null,
        musicTrack: MusicTrack? = null,
        musicVolume: Float = 0.25f,
        matchAudioLoudness: Boolean = true,
        windFilterEnabled: Boolean = false,
        burnCaptions: Boolean = false,
    ) {
        val outputFile = takeStorageManager.createAssembledOutputFile(sceneGroupTitle)
        val totalClips = clips.size +
            (if (introClip != null) 1 else 0) +
            (if (outroClip != null) 1 else 0)
        _assemblyUiState.value = SceneAssemblyUiState.InProgress(
            sceneTitle = sceneGroupTitle,
            stage = "Preparing $totalClips ${if (totalClips == 1) "clip" else "clips"}…",
            progressFraction = 0.02f,
        )

        assemblyJob?.cancel()
        assemblyJob = viewModelScope.launch {
            try {
                val result = sceneVideoAssembler.assembleScene(
                    sceneTitle = sceneGroupTitle,
                    clips = clips,
                    outputFile = outputFile,
                    autoCropSilence = autoCropSilence,
                    colorGrade = colorGrade,
                    matchColorAcrossShots = matchColorAcrossShots,
                    introClip = introClip,
                    outroClip = outroClip,
                    musicTrack = musicTrack,
                    musicVolume = musicVolume,
                    matchAudioLoudness = matchAudioLoudness,
                    windFilterEnabled = windFilterEnabled,
                    burnCaptions = burnCaptions,
                    onProgress = { p ->
                        _assemblyUiState.value = SceneAssemblyUiState.InProgress(
                            sceneTitle = sceneGroupTitle,
                            stage = p.stage,
                            progressFraction = p.progressFraction,
                        )
                    },
                )
                _assemblyUiState.value = SceneAssemblyUiState.Completed(result = result)
            } catch (_: CancellationException) {
                _assemblyUiState.value = SceneAssemblyUiState.Idle
                _messages.tryEmit("Video assembly cancelled")
            } catch (e: Exception) {
                _assemblyUiState.value = SceneAssemblyUiState.Idle
                _messages.tryEmit("Assembly failed: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun cancelAssembly() {
        assemblyJob?.cancel()
        assemblyJob = null
        _assemblyUiState.value = SceneAssemblyUiState.Idle
    }

    fun exportAssembledVideoToPhotos(result: AssembledVideoResult) {
        viewModelScope.launch {
            val res = takeStorageManager.exportFileToPhotos(
                sourceFile = File(result.filePath),
                displayName = result.displayName,
            )
            res.onSuccess {
                val current = _assemblyUiState.value
                if (current is SceneAssemblyUiState.Completed && current.result.filePath == result.filePath) {
                    _assemblyUiState.value = current.copy(isExportedToPhotos = true)
                }
                _messages.tryEmit("Saved \"${result.displayName}\" to Photos (Movies/VideoProdPro)")
            }.onFailure { err ->
                _messages.tryEmit("Export failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun dismissAssembledVideo() {
        _assemblyUiState.value = SceneAssemblyUiState.Idle
    }

    private fun queryDisplayName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }
}
