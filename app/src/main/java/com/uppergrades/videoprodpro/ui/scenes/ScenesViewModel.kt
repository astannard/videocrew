package com.uppergrades.videoprodpro.ui.scenes

import android.app.Activity
import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer
import com.uppergrades.videoprodpro.billing.ShotEditAllowance
import com.uppergrades.videoprodpro.camera.AssembledVideoResult
import com.uppergrades.videoprodpro.camera.AssemblyInputClip
import com.uppergrades.videoprodpro.data.BuiltInScriptVoices
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MergeShotOutcome
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.SplitShotOutcome
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiEngineUsed
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.AiScriptRequest
import com.uppergrades.videoprodpro.domain.AiScriptService
import com.uppergrades.videoprodpro.domain.AiTone
import com.uppergrades.videoprodpro.domain.ClipAudioEnvelope
import com.uppergrades.videoprodpro.domain.ClipSilenceTrimmer
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.HookVariation
import com.uppergrades.videoprodpro.domain.ManagedAiQuotaExceededException
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.ShotColorMatcher
import com.uppergrades.videoprodpro.domain.ShotColorProfile
import com.uppergrades.videoprodpro.domain.ShotSplitMergeHelper
import com.uppergrades.videoprodpro.domain.TransitionVarietyChecker
import com.uppergrades.videoprodpro.domain.TransitionVarietyReport
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import com.uppergrades.videoprodpro.domain.VpmlShotEditor
import com.uppergrades.videoprodpro.domain.ZipScriptImporter
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlin.math.roundToInt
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
        val cutTightness: CutTightness = CutTightness.DEFAULT,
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
        val exportedMediaStoreUri: String? = null,
    ) : SceneAssemblyUiState
}

data class AiStudioUiState(
    val isGenerating: Boolean = false,
    val generatedVpml: String = "",
    val suggestedTitle: String = "",
    val engineUsed: AiEngineUsed? = null,
    val hooks: List<HookVariation> = emptyList(),
    val parsedShotCount: Int = 0,
    val estimatedDurationSec: Int = 0,
    val note: String? = null,
    val error: String? = null,
    val showUpgradePaywall: Boolean = false,
    val lastTone: AiTone = AiTone.WARM_CONFIDENT,
    val selectedVoiceId: String = BuiltInScriptVoices.DEFAULT_ID,
    val selectedVoiceName: String = BuiltInScriptVoices.defaultVoice().name,
    val originalSceneVoiceId: String? = null,
    val transitionReport: TransitionVarietyReport? = null,
    val originalVpmlBeforeRewrite: String? = null,
    val varietyChangesApplied: Int = 0,
    // Conversational AI editing + saved-scene editing state
    val editingExistingSceneTitle: String? = null,
    val editingExistingShots: List<Scene> = emptyList(),
    val sceneQuotaKey: String = "",
    val targetShotId: String? = null,
    val revisionHistory: List<String> = emptyList(),
    val revisionIndex: Int = -1,
    val lastEditedShotIds: Set<String> = emptySet(),
    val shotEditAllowance: ShotEditAllowance? = null,
    val lastEditInstruction: String = "",
) {
    val isEditingSavedScene: Boolean get() = editingExistingShots.isNotEmpty()
    val canUndoRevision: Boolean get() = revisionIndex > 0 && revisionHistory.isNotEmpty()
    val canRedoRevision: Boolean get() = revisionIndex >= 0 && revisionIndex < revisionHistory.lastIndex
    val hasPendingVoiceSwitch: Boolean
        get() = generatedVpml.isNotBlank() &&
            originalSceneVoiceId != null &&
            selectedVoiceId != originalSceneVoiceId
}

class ScenesViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as VideoProdProApp).container
    private val sceneRepository = container.sceneRepository
    private val introRepository = container.introRepository
    private val outroRepository = container.outroRepository
    private val musicRepository = container.musicRepository
    private val voiceRepository = container.voiceRepository
    private val preferencesRepository = container.preferencesRepository
    private val entitlementRepository = container.entitlementRepository
    private val playBillingManager = container.playBillingManager
    private val transitionCatalog = container.transitionCatalog
    private val sceneVideoAssembler = container.sceneVideoAssembler
    private val aiScriptService = AiScriptService(container.managedAiTransport)
    val takeStorageManager = container.takeStorageManager

    val billingState: StateFlow<BillingUiState> = playBillingManager.uiState
    val scenes: StateFlow<List<Scene>> = sceneRepository.scenes
    val intros: StateFlow<List<IntroClip>> = introRepository.intros
    val outros: StateFlow<List<OutroClip>> = outroRepository.outros
    val musicTracks: StateFlow<List<MusicTrack>> = musicRepository.tracks
    val scriptVoices: StateFlow<List<ScriptVoice>> = voiceRepository.voices
    val settings: StateFlow<TeleprompterSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeleprompterSettings(),
    )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _assemblyUiState = MutableStateFlow<SceneAssemblyUiState>(SceneAssemblyUiState.Idle)
    val assemblyUiState: StateFlow<SceneAssemblyUiState> = _assemblyUiState.asStateFlow()

    private val _aiStudioState = MutableStateFlow(AiStudioUiState())
    val aiStudioState: StateFlow<AiStudioUiState> = _aiStudioState.asStateFlow()

    private val _showScriptingPaywall = MutableStateFlow(false)
    val showScriptingPaywall: StateFlow<Boolean> = _showScriptingPaywall.asStateFlow()

    private val _isEditorAiBusy = MutableStateFlow(false)
    val isEditorAiBusy: StateFlow<Boolean> = _isEditorAiBusy.asStateFlow()

    private var assemblyJob: Job? = null
    private var aiStudioJob: Job? = null
    private var shotColorAnalysisJob: Job? = null
    private var shotTrimAnalysisJob: Job? = null
    private var cachedShotColorProfiles: Map<String, ShotColorProfile> = emptyMap()
    private var cachedShotAudioEnvelopes: Map<String, ClipAudioEnvelope> = emptyMap()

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

    fun createScene(
        title: String,
        rawScript: String,
        voiceId: String? = null,
        voiceName: String? = null,
    ) {
        viewModelScope.launch {
            val resolvedVoice = voiceId?.let { voiceRepository.findById(it) }
            val created = sceneRepository.createScenesFromInput(
                title = title,
                rawScript = rawScript,
                voiceId = voiceId ?: resolvedVoice?.id,
                voiceName = voiceName ?: resolvedVoice?.name,
            )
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

    fun splitShotAtCaret(
        sceneId: String?,
        title: String,
        rawScript: String,
        caretIndex: Int,
        voiceId: String? = null,
        voiceName: String? = null,
        onSplitComplete: (SplitShotOutcome) -> Unit = {},
    ) {
        if (!ShotSplitMergeHelper.canSplitAtCaret(rawScript, caretIndex)) {
            _messages.tryEmit("Place the cursor between lines of text to split the shot")
            return
        }
        viewModelScope.launch {
            val outcome = if (sceneId != null) {
                sceneRepository.splitShotAtCaret(
                    sceneId = sceneId,
                    titleOverride = title,
                    rawScriptOverride = rawScript,
                    caretIndex = caretIndex,
                )
            } else {
                val resolvedVoice = voiceId?.let { voiceRepository.findById(it) }
                sceneRepository.createAndSplitSceneAtCaret(
                    title = title,
                    rawScript = rawScript,
                    caretIndex = caretIndex,
                    voiceId = voiceId ?: resolvedVoice?.id,
                    voiceName = voiceName ?: resolvedVoice?.name,
                )
            }
            if (outcome != null) {
                _messages.tryEmit(
                    "Split into Shot ${outcome.firstShot.shotNumber} & Shot ${outcome.secondShot.shotNumber}",
                )
                onSplitComplete(outcome)
            } else {
                _messages.tryEmit("Could not split at the current cursor position")
            }
        }
    }

    fun mergeShotWithPrevious(
        sceneId: String,
        currentRawScriptOverride: String? = null,
        onMergeComplete: (MergeShotOutcome) -> Unit = {},
    ) {
        viewModelScope.launch {
            val outcome = sceneRepository.mergeShotWithPrevious(
                sceneId = sceneId,
                currentRawScriptOverride = currentRawScriptOverride,
            )
            if (outcome != null) {
                val label = if (outcome.remainingShotsInScene == 1) {
                    "Merged back into 1 shot"
                } else {
                    "Merged into Shot ${outcome.mergedShot.shotNumber ?: 1}"
                }
                _messages.tryEmit(label)
                onMergeComplete(outcome)
            } else {
                _messages.tryEmit("No previous shot to merge into")
            }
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
                _messages.tryEmit("Exported \"${take.displayName}\" to Photos (Movies/VideoCrew)")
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
        val initialCutTightness = CutTightness.fromKey(currentSettings.defaultCutTightness)
        val shouldAnalyzeColors = options.size >= 2
        cachedShotColorProfiles = emptyMap()
        cachedShotAudioEnvelopes = emptyMap()
        _assemblyUiState.value = SceneAssemblyUiState.Configuring(
            sceneTitle = sceneGroupTitle,
            shots = options,
            autoCropSilence = true,
            cutTightness = initialCutTightness,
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

        // Precompute audio envelopes & initial auto-crop trim ranges per shot so switching
        // Cut Tightness presets or nudging RangeSlider handles updates instantaneously.
        shotTrimAnalysisJob?.cancel()
        shotTrimAnalysisJob = viewModelScope.launch {
            val envelopesBySceneId = withContext(Dispatchers.IO) {
                options.mapNotNull { shot ->
                    ClipSilenceTrimmer.extractAudioEnvelope(File(shot.filePath))
                        ?.let { shot.sceneId to it }
                }.toMap()
            }
            cachedShotAudioEnvelopes = envelopesBySceneId
            val latest = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return@launch
            _assemblyUiState.value = latest.copy(
                shots = applyCutTightnessToShots(
                    shots = latest.shots,
                    envelopes = envelopesBySceneId,
                    cutTightness = latest.cutTightness,
                ),
                isAnalyzingTrims = false,
            )
        }
    }

    private fun applyCutTightnessToShots(
        shots: List<AssemblyShotOption>,
        envelopes: Map<String, ClipAudioEnvelope>,
        cutTightness: CutTightness,
    ): List<AssemblyShotOption> = shots.map { shot ->
        val envelope = envelopes[shot.sceneId]
        if (envelope != null && envelope.totalDurationMs > 0L) {
            val detected = ClipSilenceTrimmer.computeTrimRange(
                envelope = envelope,
                startHoldSeconds = shot.startHoldSeconds,
                endHoldSeconds = shot.endHoldSeconds,
                cutTightness = cutTightness,
            )
            shot.copy(
                durationMs = detected.totalDurationMs,
                autoTrimStartMs = detected.startMs,
                autoTrimEndMs = detected.endMs,
            )
        } else {
            shot
        }
    }

    fun toggleGlobalAutoCrop() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(autoCropSilence = !current.autoCropSilence)
    }

    fun updateAssemblyCutTightness(tightness: CutTightness) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        if (current.cutTightness == tightness) return
        val updatedShots = if (cachedShotAudioEnvelopes.isNotEmpty()) {
            applyCutTightnessToShots(
                shots = current.shots,
                envelopes = cachedShotAudioEnvelopes,
                cutTightness = tightness,
            )
        } else {
            current.shots
        }
        _assemblyUiState.value = current.copy(
            cutTightness = tightness,
            shots = updatedShots,
        )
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
                cutTightnessKey = current.cutTightness.key,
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
            cutTightness = current.cutTightness,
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
            cutTightness = CutTightness.fromKey(currentSettings.defaultCutTightness),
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
        cutTightness: CutTightness = CutTightness.DEFAULT,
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
                    cutTightness = cutTightness,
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
            res.onSuccess { exportedUri ->
                val current = _assemblyUiState.value
                if (current is SceneAssemblyUiState.Completed && current.result.filePath == result.filePath) {
                    _assemblyUiState.value = current.copy(
                        isExportedToPhotos = true,
                        exportedMediaStoreUri = exportedUri.toString(),
                    )
                }
                _messages.tryEmit("Saved \"${result.displayName}\" to Photos (Movies/VideoCrew)")
            }.onFailure { err ->
                _messages.tryEmit("Export failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun dismissAssembledVideo() {
        _assemblyUiState.value = SceneAssemblyUiState.Idle
    }

    fun prepareNewAiStudioSession() {
        val defaultVoice = voiceRepository.resolveVoice(settings.value.defaultScriptVoiceId)
        _aiStudioState.value = AiStudioUiState(
            selectedVoiceId = defaultVoice.id,
            selectedVoiceName = defaultVoice.name,
            lastTone = defaultVoice.effectiveTone,
        )
    }

    fun selectStudioVoice(voiceId: String) {
        val resolved = voiceRepository.resolveVoice(voiceId, settings.value.defaultScriptVoiceId)
        _aiStudioState.value = _aiStudioState.value.copy(
            selectedVoiceId = resolved.id,
            selectedVoiceName = resolved.name,
            lastTone = resolved.effectiveTone,
        )
    }

    fun generateVpmlFromIdea(
        topic: String,
        bullets: String,
        targetDurationSec: Int,
        voiceId: String,
    ) {
        if (topic.isBlank() && bullets.isBlank()) {
            _aiStudioState.value = _aiStudioState.value.copy(
                error = "Enter a topic or a few bullet points first.",
            )
            return
        }
        aiStudioJob?.cancel()
        aiStudioJob = viewModelScope.launch {
            val entitlement = entitlementRepository.getEntitlement()
            if (!entitlement.hasProFeatures) {
                _aiStudioState.value = _aiStudioState.value.copy(showUpgradePaywall = true)
                return@launch
            }
            val currentSettings = preferencesRepository.getSettings()
            val voice = voiceRepository.resolveVoice(voiceId, currentSettings.defaultScriptVoiceId)
            val tone = voice.effectiveTone
            _aiStudioState.value = _aiStudioState.value.copy(
                isGenerating = true,
                error = null,
                note = null,
                selectedVoiceId = voice.id,
                selectedVoiceName = voice.name,
                lastTone = tone,
            )
            val request = AiScriptRequest(
                action = AiScriptAction.GENERATE_FROM_IDEA,
                topicOrTitle = topic.trim(),
                notesOrScript = bullets.trim(),
                targetDurationSec = targetDurationSec,
                tone = tone,
                targetWpm = currentSettings.targetWordsPerMinute,
                targetSecondsPerCut = currentSettings.targetSecondsPerCut,
                voiceId = voice.id,
                voiceName = voice.name,
                voiceInstructions = voice.toCloudPromptInstructions(),
            )
            val result = aiScriptService.runAction(
                request = request,
                settings = currentSettings,
                entitlement = entitlement,
                onQuotaUpdated = { entitlementRepository.syncServerQuota(it) },
            )
            result.onSuccess { res ->
                val (shotCount, estSec) = inspectVpmlStats(res.vpmlScript, currentSettings)
                val report = res.transitionReport ?: if (res.vpmlScript.contains("<shot", ignoreCase = true)) {
                    TransitionVarietyChecker.check(
                        vpml = res.vpmlScript,
                        tone = tone,
                        targetWpm = currentSettings.targetWordsPerMinute,
                    )
                } else {
                    null
                }
                val stableQuotaKey = _aiStudioState.value.sceneQuotaKey.ifBlank {
                    "studio-${UUID.randomUUID()}"
                }
                _aiStudioState.value = AiStudioUiState(
                    isGenerating = false,
                    generatedVpml = res.vpmlScript,
                    suggestedTitle = res.suggestedTitle,
                    engineUsed = res.engineUsed,
                    parsedShotCount = shotCount,
                    estimatedDurationSec = estSec,
                    note = res.note,
                    lastTone = tone,
                    selectedVoiceId = voice.id,
                    selectedVoiceName = voice.name,
                    originalSceneVoiceId = voice.id,
                    transitionReport = report,
                    originalVpmlBeforeRewrite = res.originalVpmlBeforeRewrite,
                    varietyChangesApplied = res.varietyChangesApplied,
                    sceneQuotaKey = stableQuotaKey,
                    revisionHistory = listOf(res.vpmlScript),
                    revisionIndex = 0,
                )
            }.onFailure { err ->
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "AI script generation failed",
                    showUpgradePaywall = err is ManagedAiQuotaExceededException,
                )
            }
        }
    }

    fun generateHooksInStudio(
        topic: String,
        notes: String,
        voiceId: String,
    ) {
        if (topic.isBlank() && notes.isBlank()) {
            _aiStudioState.value = _aiStudioState.value.copy(
                error = "Enter a topic or context to brainstorm hooks.",
            )
            return
        }
        aiStudioJob?.cancel()
        aiStudioJob = viewModelScope.launch {
            val entitlement = entitlementRepository.getEntitlement()
            if (!entitlement.hasProFeatures) {
                _aiStudioState.value = _aiStudioState.value.copy(showUpgradePaywall = true)
                return@launch
            }
            val currentSettings = preferencesRepository.getSettings()
            val voice = voiceRepository.resolveVoice(voiceId, currentSettings.defaultScriptVoiceId)
            val tone = voice.effectiveTone
            _aiStudioState.value = _aiStudioState.value.copy(
                isGenerating = true,
                error = null,
                note = null,
                selectedVoiceId = voice.id,
                selectedVoiceName = voice.name,
                lastTone = tone,
            )
            val request = AiScriptRequest(
                action = AiScriptAction.GENERATE_HOOKS,
                topicOrTitle = topic.trim(),
                notesOrScript = notes.trim(),
                tone = tone,
                targetWpm = currentSettings.targetWordsPerMinute,
                targetSecondsPerCut = currentSettings.targetSecondsPerCut,
                voiceId = voice.id,
                voiceName = voice.name,
                voiceInstructions = voice.toCloudPromptInstructions(),
            )
            val result = aiScriptService.runAction(
                request = request,
                settings = currentSettings,
                entitlement = entitlement,
                onQuotaUpdated = { entitlementRepository.syncServerQuota(it) },
            )
            result.onSuccess { res ->
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    suggestedTitle = res.suggestedTitle,
                    engineUsed = res.engineUsed,
                    hooks = res.hooks,
                    note = res.note,
                    error = null,
                )
            }.onFailure { err ->
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "Hook generation failed",
                    showUpgradePaywall = err is ManagedAiQuotaExceededException,
                )
            }
        }
    }

    fun updateStudioDraftVpml(vpml: String) {
        val current = _aiStudioState.value
        val currentSettings = settings.value
        val (shotCount, estSec) = inspectVpmlStats(vpml, currentSettings)
        val report = if (vpml.contains("<shot", ignoreCase = true)) {
            TransitionVarietyChecker.check(
                vpml = vpml,
                tone = current.lastTone,
                targetWpm = currentSettings.targetWordsPerMinute,
            )
        } else {
            null
        }
        _aiStudioState.value = current.copy(
            generatedVpml = vpml,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            transitionReport = report,
            originalVpmlBeforeRewrite = null,
            varietyChangesApplied = 0,
        )
    }

    fun undoStudioVarietyRewrite() {
        val current = _aiStudioState.value
        val original = current.originalVpmlBeforeRewrite ?: return
        val currentSettings = settings.value
        val (shotCount, estSec) = inspectVpmlStats(original, currentSettings)
        val report = if (original.contains("<shot", ignoreCase = true)) {
            TransitionVarietyChecker.check(
                vpml = original,
                tone = current.lastTone,
                targetWpm = currentSettings.targetWordsPerMinute,
            )
        } else {
            null
        }
        _aiStudioState.value = current.copy(
            generatedVpml = original,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            transitionReport = report,
            originalVpmlBeforeRewrite = null,
            varietyChangesApplied = 0,
        )
    }

    fun fixStudioTransitionVariety() {
        val current = _aiStudioState.value
        if (current.generatedVpml.isBlank()) return
        val currentSettings = settings.value
        val rewrite = TransitionVarietyChecker.rewrite(
            vpml = current.generatedVpml,
            tone = current.lastTone,
            targetWpm = currentSettings.targetWordsPerMinute,
        )
        val (shotCount, estSec) = inspectVpmlStats(rewrite.rewrittenVpml, currentSettings)
        _aiStudioState.value = current.copy(
            generatedVpml = rewrite.rewrittenVpml,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            transitionReport = rewrite.finalReport,
            originalVpmlBeforeRewrite = if (rewrite.wasModified) rewrite.originalVpml else null,
            varietyChangesApplied = rewrite.changesApplied,
        )
    }

    fun openAiEditForExistingScene(
        sceneTitle: String,
        shots: List<Scene>,
        initialTargetShotId: String? = null,
    ) {
        if (shots.isEmpty()) return
        aiStudioJob?.cancel()
        val currentSettings = settings.value
        val savedVoiceId = shots.firstNotNullOfOrNull { it.voiceId?.takeIf { id -> id.isNotBlank() } }
        val resolvedVoice = voiceRepository.resolveVoice(savedVoiceId, currentSettings.defaultScriptVoiceId)
        val vpml = VpmlShotEditor.reconstructMultiShotVpml(
            sceneTitle = sceneTitle,
            shots = shots,
            voiceId = resolvedVoice.id,
        )
        val (shotCount, estSec) = inspectVpmlStats(vpml, currentSettings)
        val report = if (vpml.contains("<shot", ignoreCase = true)) {
            TransitionVarietyChecker.check(
                vpml = vpml,
                tone = resolvedVoice.effectiveTone,
                targetWpm = currentSettings.targetWordsPerMinute,
            )
        } else {
            null
        }
        val quotaKey = VpmlShotEditor.buildSceneQuotaKey(sceneTitle, shots)
        _aiStudioState.value = AiStudioUiState(
            isGenerating = false,
            generatedVpml = vpml,
            suggestedTitle = sceneTitle,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            lastTone = resolvedVoice.effectiveTone,
            selectedVoiceId = resolvedVoice.id,
            selectedVoiceName = resolvedVoice.name,
            originalSceneVoiceId = resolvedVoice.id,
            transitionReport = report,
            editingExistingSceneTitle = sceneTitle,
            editingExistingShots = shots,
            sceneQuotaKey = quotaKey,
            targetShotId = initialTargetShotId,
            revisionHistory = listOf(vpml),
            revisionIndex = 0,
        )
    }

    fun selectStudioTargetShot(shotId: String?) {
        val current = _aiStudioState.value
        val next = if (current.targetShotId == shotId) null else shotId
        _aiStudioState.value = current.copy(targetShotId = next)
    }

    /**
     * Rewrites the entire active scene in a new [ScriptVoice] (uses 1 credit, clears single-shot
     * targeting so all shots stay consistent in a single voice).
     */
    fun rewriteSceneInVoice(voiceId: String) {
        val voice = voiceRepository.resolveVoice(voiceId, settings.value.defaultScriptVoiceId)
        _aiStudioState.value = _aiStudioState.value.copy(
            selectedVoiceId = voice.id,
            selectedVoiceName = voice.name,
            lastTone = voice.effectiveTone,
            targetShotId = null,
        )
        reviseStudioScript(
            instruction = "Rewrite the entire scene in the ${voice.name} voice while keeping the same core message, key facts, and multi-shot structure.",
            voiceOverride = voice,
            forceWholeScene = true,
        )
    }

    fun reviseStudioScript(
        instruction: String,
        voiceOverride: ScriptVoice? = null,
        forceWholeScene: Boolean = false,
    ) {
        val trimmed = instruction.trim()
        val current = _aiStudioState.value
        if (trimmed.isBlank()) {
            _aiStudioState.value = current.copy(error = "Tell the AI what you'd like to change.")
            return
        }
        if (current.generatedVpml.isBlank()) {
            _aiStudioState.value = current.copy(error = "Generate a script first before requesting edits.")
            return
        }

        aiStudioJob?.cancel()
        aiStudioJob = viewModelScope.launch {
            val entitlement = entitlementRepository.getEntitlement()
            if (!entitlement.hasProFeatures) {
                _aiStudioState.value = _aiStudioState.value.copy(showUpgradePaywall = true)
                return@launch
            }
            val currentSettings = preferencesRepository.getSettings()
            // For single-shot edits, preserve the scene's original voice so a scene never mixes two voices.
            val effectiveTargetId = if (forceWholeScene) null else current.targetShotId
            val voice = when {
                voiceOverride != null -> voiceOverride
                effectiveTargetId != null && !current.originalSceneVoiceId.isNullOrBlank() ->
                    voiceRepository.resolveVoice(current.originalSceneVoiceId, currentSettings.defaultScriptVoiceId)
                else -> voiceRepository.resolveVoice(current.selectedVoiceId, currentSettings.defaultScriptVoiceId)
            }
            val activeTone = voice.effectiveTone

            _aiStudioState.value = _aiStudioState.value.copy(
                isGenerating = true,
                error = null,
                note = null,
                lastEditInstruction = trimmed,
            )
            val quotaKey = current.sceneQuotaKey.ifBlank {
                VpmlShotEditor.buildSceneQuotaKey(
                    sceneTitle = current.suggestedTitle.ifBlank { "AI Scene" },
                    existingShots = current.editingExistingShots,
                )
            }
            val targetIds = effectiveTargetId?.takeIf { it.isNotBlank() }?.let(::listOf).orEmpty()
            val request = AiScriptRequest(
                action = AiScriptAction.REVISE_SCRIPT,
                topicOrTitle = current.suggestedTitle.ifBlank { current.editingExistingSceneTitle.orEmpty() },
                notesOrScript = current.generatedVpml,
                targetDurationSec = current.estimatedDurationSec.coerceIn(15, 300),
                tone = activeTone,
                targetWpm = currentSettings.targetWordsPerMinute,
                targetSecondsPerCut = currentSettings.targetSecondsPerCut,
                editInstruction = trimmed,
                targetShotIds = targetIds,
                sceneQuotaKey = quotaKey,
                voiceId = voice.id,
                voiceName = voice.name,
                voiceInstructions = voice.toCloudPromptInstructions(),
            )
            val result = aiScriptService.runAction(
                request = request,
                settings = currentSettings,
                entitlement = entitlement,
                onQuotaUpdated = { entitlementRepository.syncServerQuota(it) },
            )
            result.onSuccess { res ->
                val prevVpml = current.generatedVpml
                val nextVpml = res.vpmlScript
                val (shotCount, estSec) = inspectVpmlStats(nextVpml, currentSettings)
                val report = res.transitionReport ?: if (nextVpml.contains("<shot", ignoreCase = true)) {
                    TransitionVarietyChecker.check(
                        vpml = nextVpml,
                        tone = activeTone,
                        targetWpm = currentSettings.targetWordsPerMinute,
                    )
                } else {
                    null
                }
                val baseHistory = if (current.revisionHistory.isEmpty()) {
                    listOf(prevVpml)
                } else {
                    current.revisionHistory.take((current.revisionIndex + 1).coerceAtLeast(1))
                }
                val updatedHistory = (baseHistory + nextVpml).takeLast(12)
                val changedIds = VpmlShotEditor.diffChangedShotIds(prevVpml, nextVpml)
                val updatedOriginalVoiceId = if (targetIds.isEmpty()) voice.id else current.originalSceneVoiceId
                _aiStudioState.value = current.copy(
                    isGenerating = false,
                    generatedVpml = nextVpml,
                    suggestedTitle = res.suggestedTitle.ifBlank { current.suggestedTitle },
                    engineUsed = res.engineUsed,
                    parsedShotCount = shotCount,
                    estimatedDurationSec = estSec,
                    note = res.note,
                    error = null,
                    lastTone = activeTone,
                    selectedVoiceId = if (targetIds.isEmpty()) voice.id else current.selectedVoiceId,
                    selectedVoiceName = if (targetIds.isEmpty()) voice.name else current.selectedVoiceName,
                    originalSceneVoiceId = updatedOriginalVoiceId,
                    transitionReport = report,
                    originalVpmlBeforeRewrite = res.originalVpmlBeforeRewrite,
                    varietyChangesApplied = res.varietyChangesApplied,
                    sceneQuotaKey = quotaKey,
                    targetShotId = effectiveTargetId,
                    revisionHistory = updatedHistory,
                    revisionIndex = updatedHistory.lastIndex,
                    lastEditedShotIds = changedIds,
                    shotEditAllowance = res.shotEditAllowance ?: current.shotEditAllowance,
                    lastEditInstruction = trimmed,
                )
            }.onFailure { err ->
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "AI edit failed",
                    showUpgradePaywall = err is ManagedAiQuotaExceededException,
                )
            }
        }
    }

    fun undoStudioRevision() {
        val current = _aiStudioState.value
        if (!current.canUndoRevision) return
        val newIndex = current.revisionIndex - 1
        val targetVpml = current.revisionHistory[newIndex]
        val currentSettings = settings.value
        val (shotCount, estSec) = inspectVpmlStats(targetVpml, currentSettings)
        val report = if (targetVpml.contains("<shot", ignoreCase = true)) {
            TransitionVarietyChecker.check(
                vpml = targetVpml,
                tone = current.lastTone,
                targetWpm = currentSettings.targetWordsPerMinute,
            )
        } else {
            null
        }
        _aiStudioState.value = current.copy(
            generatedVpml = targetVpml,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            transitionReport = report,
            revisionIndex = newIndex,
            lastEditedShotIds = emptySet(),
            originalVpmlBeforeRewrite = null,
            varietyChangesApplied = 0,
        )
    }

    fun redoStudioRevision() {
        val current = _aiStudioState.value
        if (!current.canRedoRevision) return
        val newIndex = current.revisionIndex + 1
        val prevVpml = current.generatedVpml
        val targetVpml = current.revisionHistory[newIndex]
        val currentSettings = settings.value
        val (shotCount, estSec) = inspectVpmlStats(targetVpml, currentSettings)
        val report = if (targetVpml.contains("<shot", ignoreCase = true)) {
            TransitionVarietyChecker.check(
                vpml = targetVpml,
                tone = current.lastTone,
                targetWpm = currentSettings.targetWordsPerMinute,
            )
        } else {
            null
        }
        _aiStudioState.value = current.copy(
            generatedVpml = targetVpml,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            transitionReport = report,
            revisionIndex = newIndex,
            lastEditedShotIds = VpmlShotEditor.diffChangedShotIds(prevVpml, targetVpml),
            originalVpmlBeforeRewrite = null,
            varietyChangesApplied = 0,
        )
    }

    fun saveEditedExistingScene(title: String, updatedVpml: String) {
        val current = _aiStudioState.value
        val existingShots = current.editingExistingShots
        val committedVoiceId = current.originalSceneVoiceId ?: current.selectedVoiceId
        val committedVoice = voiceRepository.resolveVoice(committedVoiceId, settings.value.defaultScriptVoiceId)
        if (existingShots.isEmpty()) {
            createScene(
                title = title,
                rawScript = updatedVpml,
                voiceId = committedVoice.id,
                voiceName = committedVoice.name,
            )
            clearAiStudioState()
            return
        }
        viewModelScope.launch {
            val resolvedTitle = title.trim().ifBlank { current.editingExistingSceneTitle ?: "Scene" }
            val updatedCount = sceneRepository.updateMultiShotSceneFromVpml(
                existingShots = existingShots,
                fallbackSceneTitle = resolvedTitle,
                updatedVpml = updatedVpml,
                voiceId = committedVoice.id,
                voiceName = committedVoice.name,
            )
            clearAiStudioState()
            _messages.tryEmit("Updated \"$resolvedTitle\" ($updatedCount shots, filmed takes preserved)")
        }
    }

    fun clearAiStudioState() {
        aiStudioJob?.cancel()
        aiStudioJob = null
        val defaultVoice = voiceRepository.resolveVoice(settings.value.defaultScriptVoiceId)
        _aiStudioState.value = AiStudioUiState(
            selectedVoiceId = defaultVoice.id,
            selectedVoiceName = defaultVoice.name,
            lastTone = defaultVoice.effectiveTone,
        )
    }

    fun openUpgradePaywall() {
        playBillingManager.clearTransientMessages()
        _aiStudioState.value = _aiStudioState.value.copy(showUpgradePaywall = true)
    }

    fun dismissUpgradePaywall() {
        _aiStudioState.value = _aiStudioState.value.copy(showUpgradePaywall = false)
    }

    fun openScriptingPaywall() {
        playBillingManager.clearTransientMessages()
        _showScriptingPaywall.value = true
    }

    fun dismissScriptingPaywall() {
        _showScriptingPaywall.value = false
    }

    fun launchStudioPurchase(activity: Activity, offer: PlanOffer) {
        playBillingManager.launchPurchase(activity, offer)
    }

    fun restoreStudioPurchases() {
        playBillingManager.restorePurchases()
    }

    fun switchToAutoCloudEngine(onSwitched: () -> Unit = {}) {
        viewModelScope.launch {
            preferencesRepository.updateAiEngineMode(TeleprompterSettings.AI_ENGINE_AUTO)
            onSwitched()
        }
    }

    fun reviseEditorScript(
        title: String,
        currentScript: String,
        instruction: String,
        sceneQuotaKey: String? = null,
        targetShotId: String? = null,
        voiceId: String? = null,
        onScriptReady: (String) -> Unit,
    ) {
        if (_isEditorAiBusy.value) return
        val trimmedInstruction = instruction.trim()
        if (trimmedInstruction.isBlank()) {
            _messages.tryEmit("Enter an edit instruction for the AI")
            return
        }
        if (currentScript.isBlank()) {
            _messages.tryEmit("Write or paste some script text first")
            return
        }
        viewModelScope.launch {
            val entitlement = entitlementRepository.getEntitlement()
            if (!entitlement.hasProFeatures) {
                openScriptingPaywall()
                return@launch
            }
            _isEditorAiBusy.value = true
            try {
                val currentSettings = preferencesRepository.getSettings()
                val voice = voiceRepository.resolveVoice(voiceId, currentSettings.defaultScriptVoiceId)
                val currentWords = ScriptMarkupParser.parse(currentScript).spokenScript
                    .trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }
                val currentEstSec = currentSettings.estimatedDurationSeconds(currentWords).roundToInt().coerceIn(15, 300)
                val request = AiScriptRequest(
                    action = AiScriptAction.REVISE_SCRIPT,
                    topicOrTitle = title.trim(),
                    notesOrScript = currentScript,
                    targetDurationSec = currentEstSec,
                    tone = voice.effectiveTone,
                    targetWpm = currentSettings.targetWordsPerMinute,
                    targetSecondsPerCut = currentSettings.targetSecondsPerCut,
                    editInstruction = trimmedInstruction,
                    targetShotIds = targetShotId?.takeIf { it.isNotBlank() }?.let(::listOf).orEmpty(),
                    sceneQuotaKey = sceneQuotaKey,
                    voiceId = voice.id,
                    voiceName = voice.name,
                    voiceInstructions = voice.toCloudPromptInstructions(),
                )
                val result = aiScriptService.runAction(
                    request = request,
                    settings = currentSettings,
                    entitlement = entitlement,
                    onQuotaUpdated = { entitlementRepository.syncServerQuota(it) },
                )
                result.onSuccess { res ->
                    onScriptReady(res.vpmlScript)
                    val allowanceText = res.shotEditAllowance?.let { " · ${it.formatHelperText()}" }.orEmpty()
                    val msg = res.note ?: "Updated with ${res.engineUsed.displayLabel}$allowanceText"
                    _messages.tryEmit(msg)
                }.onFailure { err ->
                    if (err is ManagedAiQuotaExceededException) {
                        openScriptingPaywall()
                    }
                    _messages.tryEmit(err.localizedMessage ?: "AI edit failed")
                }
            } finally {
                _isEditorAiBusy.value = false
            }
        }
    }

    fun enhanceEditorScript(
        action: AiScriptAction,
        title: String,
        currentScript: String,
        voiceId: String? = null,
        onScriptReady: (String) -> Unit,
        onHooksReady: (List<HookVariation>) -> Unit = {},
    ) {
        if (_isEditorAiBusy.value) return
        if (action != AiScriptAction.GENERATE_HOOKS && currentScript.isBlank()) {
            _messages.tryEmit("Write or paste some script text first")
            return
        }
        if (action == AiScriptAction.GENERATE_HOOKS && title.isBlank() && currentScript.isBlank()) {
            _messages.tryEmit("Add a scene title or script first to generate hooks")
            return
        }
        viewModelScope.launch {
            val entitlement = entitlementRepository.getEntitlement()
            if (!entitlement.hasProFeatures) {
                openScriptingPaywall()
                return@launch
            }
            _isEditorAiBusy.value = true
            try {
                val currentSettings = preferencesRepository.getSettings()
                val voice = voiceRepository.resolveVoice(voiceId, currentSettings.defaultScriptVoiceId)
                val currentWords = ScriptMarkupParser.parse(currentScript).spokenScript
                    .trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }
                val currentEstSec = currentSettings.estimatedDurationSeconds(currentWords).roundToInt()
                val tightenTargetSec = (currentEstSec * 0.72f).roundToInt().coerceIn(15, 180)
                val request = AiScriptRequest(
                    action = action,
                    topicOrTitle = title.trim(),
                    notesOrScript = currentScript,
                    targetDurationSec = tightenTargetSec,
                    tone = voice.effectiveTone,
                    targetWpm = currentSettings.targetWordsPerMinute,
                    targetSecondsPerCut = currentSettings.targetSecondsPerCut,
                    voiceId = voice.id,
                    voiceName = voice.name,
                    voiceInstructions = voice.toCloudPromptInstructions(),
                )
                val result = aiScriptService.runAction(
                    request = request,
                    settings = currentSettings,
                    entitlement = entitlement,
                    onQuotaUpdated = { entitlementRepository.syncServerQuota(it) },
                )
                result.onSuccess { res ->
                    if (action == AiScriptAction.GENERATE_HOOKS) {
                        onHooksReady(res.hooks)
                    } else {
                        onScriptReady(res.vpmlScript)
                    }
                    val engineNote = res.note ?: "Enhanced with ${res.engineUsed.displayLabel}"
                    _messages.tryEmit(engineNote)
                }.onFailure { err ->
                    if (err is ManagedAiQuotaExceededException) {
                        openScriptingPaywall()
                    }
                    _messages.tryEmit(err.localizedMessage ?: "AI enhancement failed")
                }
            } finally {
                _isEditorAiBusy.value = false
            }
        }
    }

    private fun inspectVpmlStats(
        vpml: String,
        currentSettings: TeleprompterSettings,
    ): Pair<Int, Int> {
        if (vpml.isBlank()) return 0 to 0
        val multi = ScriptMarkupParser.parseMultiShot(vpml, transitionCatalog = transitionCatalog)
        val totalWords = if (multi.isNotEmpty()) {
            multi.sumOf { shot ->
                shot.parsedScript.spokenScript.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            }
        } else {
            ScriptMarkupParser.parse(vpml, transitionCatalog).spokenScript
                .trim()
                .split(Regex("\\s+"))
                .count { it.isNotBlank() }
        }
        val shotCount = if (multi.isNotEmpty()) multi.size else 1
        val estSec = currentSettings.estimatedDurationSeconds(totalWords).roundToInt()
        return shotCount to estSec
    }

    override fun onCleared() {
        aiStudioJob?.cancel()
        aiScriptService.close()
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
