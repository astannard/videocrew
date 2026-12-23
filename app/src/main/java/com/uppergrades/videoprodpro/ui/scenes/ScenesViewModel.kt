package com.uppergrades.videoprodpro.ui.scenes

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.billing.ShotEditAllowance
import com.uppergrades.videoprodpro.billing.TrialTimeSavedEstimator
import com.uppergrades.videoprodpro.camera.AssembledVideoResult
import com.uppergrades.videoprodpro.camera.AssemblyInputClip
import com.uppergrades.videoprodpro.camera.BackgroundAssemblyState
import com.uppergrades.videoprodpro.camera.VideoAssemblyRequest
import com.uppergrades.videoprodpro.data.AssembledVideoRecord
import com.uppergrades.videoprodpro.data.BuiltInScriptVoices
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MergeShotOutcome
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.data.SavedAssemblySettings
import com.uppergrades.videoprodpro.data.SavedShotTrim
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.SplitShotOutcome
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.data.VideoProject
import com.uppergrades.videoprodpro.domain.AiEngineUsed
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.AiScriptRequest
import com.uppergrades.videoprodpro.domain.AiScriptService
import com.uppergrades.videoprodpro.domain.AiTone
import com.uppergrades.videoprodpro.domain.CaptionExportMode
import com.uppergrades.videoprodpro.domain.CaptionPosition
import com.uppergrades.videoprodpro.domain.CaptionStyle
import com.uppergrades.videoprodpro.domain.ClipAudioEnvelope
import com.uppergrades.videoprodpro.domain.ClipSilenceTrimmer
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.DetectedHorizontalLine
import com.uppergrades.videoprodpro.domain.DriveApiException
import com.uppergrades.videoprodpro.domain.DriveAuthResult
import com.uppergrades.videoprodpro.domain.DriveFolder
import com.uppergrades.videoprodpro.domain.DriveScriptCandidate
import com.uppergrades.videoprodpro.domain.DriveSyncItemStatus
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleVariety
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTrigger
import com.uppergrades.videoprodpro.domain.HookTitleFont
import com.uppergrades.videoprodpro.domain.HookTitleLayoutMode
import com.uppergrades.videoprodpro.domain.HookTitleLookPreset
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.HorizonLineDetector
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.domain.HookVariation
import com.uppergrades.videoprodpro.domain.ManagedAiQuotaExceededException
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.ShotColorMatcher
import com.uppergrades.videoprodpro.domain.ShotColorProfile
import com.uppergrades.videoprodpro.domain.ShotSplitMergeHelper
import com.uppergrades.videoprodpro.domain.SubjectMaskExtractor
import com.uppergrades.videoprodpro.domain.SubtitleGenerator
import com.uppergrades.videoprodpro.domain.TransitionVarietyChecker
import com.uppergrades.videoprodpro.domain.TransitionVarietyReport
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import com.uppergrades.videoprodpro.domain.VpmlShotEditor
import com.uppergrades.videoprodpro.domain.WalkOutDirection
import com.uppergrades.videoprodpro.domain.WalkOutMath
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AssemblyShotOption(
    val sceneId: String,
    val takeId: String = "",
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
    val walkInLeadInMs: Long = 0L,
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
        val voiceIsolationEnabled: Boolean = false,
        val quietLeadInEnabled: Boolean = true,
        val burnCaptions: Boolean = false,
        val exportCaptionFile: Boolean = false,
        val captionStyle: CaptionStyle = CaptionStyle.BOLD_POP,
        val captionPosition: CaptionPosition = CaptionPosition.SOCIAL_SAFE,
        val hookTitle: HookTitleConfig = HookTitleConfig(),
        /** AI-written on-screen title options for this scene (may be empty). */
        val hookTitleSuggestions: List<String> = emptyList(),
        /** True when the AI judged this opening better without an on-screen title. */
        val hookTitleAiRecommendsNone: Boolean = false,
        val detectedHorizonLines: List<DetectedHorizontalLine> = emptyList(),
        val isDetectingHorizonLines: Boolean = false,
        val detectedWalkOutMs: Long? = null,
        val walkOutDirection: WalkOutDirection = WalkOutDirection.NONE,
        val isDetectingWalkOut: Boolean = false,
        val showProPolishExportPrompt: Boolean = false,
    ) : SceneAssemblyUiState {
        val captionExportMode: CaptionExportMode
            get() = when {
                burnCaptions -> CaptionExportMode.BURNED_AND_FILE
                exportCaptionFile -> CaptionExportMode.FILE_ONLY
                else -> CaptionExportMode.OFF
            }

        val proPolishSummary: com.uppergrades.videoprodpro.billing.AssemblyProPolishSummary
            get() = ProTrialPolicy.evaluateAssemblyProPolish(
                matchColorAcrossShots = matchColorAcrossShots,
                includedShotCount = shots.count { it.included },
                skinRednessReduction = skinRednessReduction,
                warmth = warmth,
                matchAudioLoudness = matchAudioLoudness,
                windFilterEnabled = windFilterEnabled,
                voiceIsolationEnabled = voiceIsolationEnabled,
                hasMusic = selectedMusicId != null,
                burnCaptions = burnCaptions,
                exportCaptionFile = exportCaptionFile,
                hasIntro = selectedIntroId != null,
                hasOutro = selectedOutroId != null,
                hasHookTitle = hookTitle.isActive,
                hasHookTitleBehindPerson = hookTitle.isActive && hookTitle.placeBehindPerson,
            )
    }
    data class InProgress(
        val sceneTitle: String,
        val stage: String,
        val progressFraction: Float,
        val estimatedRemainingMs: Long? = null,
        val estimatedTotalMs: Long? = null,
    ) : SceneAssemblyUiState
    data class Completed(
        val result: AssembledVideoResult,
        val sceneIds: List<String> = emptyList(),
        val fileSizeBytes: Long = 0L,
        val isExportedToPhotos: Boolean = false,
        val exportedMediaStoreUri: String? = null,
        val showMilestoneProNudge: Boolean = false,
        val completedExportNumber: Int = 0,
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
    // Pro trial experience state (time saved, run-3 soft banner, run-5 paywall, inline hooks)
    val isTrialScriptSession: Boolean = false,
    val lastGenerationElapsedSec: Int? = null,
    val lastTrialRunNumber: Int? = null,
    val showRun3SoftBanner: Boolean = false,
    val activeScriptHooks: List<HookVariation> = emptyList(),
    val isGeneratingInlineHooks: Boolean = false,
    val paywallSource: PaywallSource = PaywallSource.LOCKED_BUTTON,
) {
    val isEditingSavedScene: Boolean get() = editingExistingShots.isNotEmpty()
    val canUndoRevision: Boolean get() = revisionIndex > 0 && revisionHistory.isNotEmpty()
    val canRedoRevision: Boolean get() = revisionIndex >= 0 && revisionIndex < revisionHistory.lastIndex
    val hasPendingVoiceSwitch: Boolean
        get() = generatedVpml.isNotBlank() &&
            originalSceneVoiceId != null &&
            selectedVoiceId != originalSceneVoiceId
}

enum class GoogleDriveSyncPhase {
    IDLE,
    AUTHORIZING,
    SCANNING,
    FOLDER_NOT_FOUND,
    READY,
    IMPORTING,
    ERROR,
}

data class GoogleDriveUiState(
    val isSheetOpen: Boolean = false,
    val phase: GoogleDriveSyncPhase = GoogleDriveSyncPhase.IDLE,
    val folderName: String = TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME,
    val activeFolder: DriveFolder? = null,
    val matchingFolders: List<DriveFolder> = emptyList(),
    val detectedProjectFolders: List<DriveFolder> = emptyList(),
    val projectFilterName: String? = null,
    val candidates: List<DriveScriptCandidate> = emptyList(),
    val selectedFileIds: Set<String> = emptySet(),
    val scannedSubfolderCount: Int = 0,
    val pendingConsentIntentSender: IntentSender? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isConfigurationError: Boolean = false,
) {
    val visibleCandidates: List<DriveScriptCandidate>
        get() = if (projectFilterName.isNullOrBlank()) {
            candidates
        } else {
            candidates.filter {
                it.file.projectFolderName.equals(projectFilterName, ignoreCase = true)
            }
        }
}

class ScenesViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as VideoProdProApp).container
    private val projectRepository = container.projectRepository
    private val sceneRepository = container.sceneRepository
    private val introRepository = container.introRepository
    private val outroRepository = container.outroRepository
    private val musicRepository = container.musicRepository
    private val voiceRepository = container.voiceRepository
    private val preferencesRepository = container.preferencesRepository
    private val entitlementRepository = container.entitlementRepository
    private val playBillingManager = container.playBillingManager
    private val analytics = container.proTrialAnalytics
    private val transitionCatalog = container.transitionCatalog
    private val sceneVideoAssembler = container.sceneVideoAssembler
    private val videoAssemblyCoordinator = container.videoAssemblyCoordinator
    private val aiScriptService = AiScriptService(container.managedAiTransport)
    private val googleDriveAuthProvider = container.googleDriveAuthProvider
    private val googleDriveScriptImporter = container.googleDriveScriptImporter
    val takeStorageManager = container.takeStorageManager

    val billingState: StateFlow<BillingUiState> = playBillingManager.uiState
    val projects: StateFlow<List<VideoProject>> = projectRepository.projects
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

    val hasStudioPolishPro: StateFlow<Boolean> = combine(
        billingState,
        settings,
    ) { billing, currentSettings ->
        ProTrialPolicy.canAccessStudioPolish(
            entitlement = billing.entitlement,
            settings = currentSettings,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    private fun hasStudioPolishProNow(): Boolean = ProTrialPolicy.canAccessStudioPolish(
        entitlement = billingState.value.entitlement,
        settings = settings.value,
        isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
    )

    val activeProject: StateFlow<VideoProject> = combine(
        projects,
        settings,
        billingState,
    ) { allProjects, currentSettings, billing ->
        val canUseProjects = ProTrialPolicy.canAccessProjects(
            entitlement = billing.entitlement,
            settings = currentSettings,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
        val requestedId = if (canUseProjects) {
            currentSettings.activeProjectId
        } else {
            VideoProject.DEFAULT_PROJECT_ID
        }
        allProjects.firstOrNull { it.id == requestedId }
            ?: allProjects.firstOrNull { it.isDefaultProject }
            ?: VideoProject.defaultProject()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VideoProject.defaultProject(),
    )

    val activeProjectScenes: StateFlow<List<Scene>> = combine(
        scenes,
        activeProject,
    ) { allScenes, project ->
        allScenes.filter { it.resolvedProjectId == project.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    /** After a video is saved to Photos: offer to archive its scene(s) to tidy the list. */
    data class ArchiveSuggestion(val title: String, val sceneIds: List<String>)

    private val _archiveSuggestion = MutableStateFlow<ArchiveSuggestion?>(null)
    val archiveSuggestion: StateFlow<ArchiveSuggestion?> = _archiveSuggestion.asStateFlow()

    fun dismissArchiveSuggestion() {
        _archiveSuggestion.value = null
    }

    fun acceptArchiveSuggestion() {
        val suggestion = _archiveSuggestion.value ?: return
        _archiveSuggestion.value = null
        archiveScenes(suggestion.title, suggestion.sceneIds)
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _assemblyUiState = MutableStateFlow<SceneAssemblyUiState>(SceneAssemblyUiState.Idle)
    val assemblyUiState: StateFlow<SceneAssemblyUiState> = _assemblyUiState.asStateFlow()

    private val _isAssemblyMinimized = MutableStateFlow(false)
    val isAssemblyMinimized: StateFlow<Boolean> = _isAssemblyMinimized.asStateFlow()

    private val _aiStudioState = MutableStateFlow(AiStudioUiState())
    val aiStudioState: StateFlow<AiStudioUiState> = _aiStudioState.asStateFlow()

    private val _showScriptingPaywall = MutableStateFlow(false)
    val showScriptingPaywall: StateFlow<Boolean> = _showScriptingPaywall.asStateFlow()

    private val _scriptingPaywallSource = MutableStateFlow(PaywallSource.LOCKED_BUTTON)
    val scriptingPaywallSource: StateFlow<PaywallSource> = _scriptingPaywallSource.asStateFlow()

    private val _isEditorAiBusy = MutableStateFlow(false)
    val isEditorAiBusy: StateFlow<Boolean> = _isEditorAiBusy.asStateFlow()

    private val _googleDriveUiState = MutableStateFlow(GoogleDriveUiState())
    val googleDriveUiState: StateFlow<GoogleDriveUiState> = _googleDriveUiState.asStateFlow()

    private var cachedDriveAccessToken: String? = null
    private var driveSyncJob: Job? = null
    private var aiStudioJob: Job? = null
    private var shotColorAnalysisJob: Job? = null
    private var shotTrimAnalysisJob: Job? = null
    private var horizonDetectionJob: Job? = null
    private var walkOutDetectionJob: Job? = null
    private var cachedShotColorProfiles: Map<String, ShotColorProfile> = emptyMap()
    private var cachedShotAudioEnvelopes: Map<String, ClipAudioEnvelope> = emptyMap()

    init {
        viewModelScope.launch {
            videoAssemblyCoordinator.state.collect { bgState ->
                when (bgState) {
                    is BackgroundAssemblyState.Running -> {
                        _assemblyUiState.value = SceneAssemblyUiState.InProgress(
                            sceneTitle = bgState.sceneTitle,
                            stage = bgState.stage,
                            progressFraction = bgState.progressFraction,
                            estimatedRemainingMs = bgState.estimatedRemainingMs,
                            estimatedTotalMs = bgState.estimatedTotalMs,
                        )
                    }
                    is BackgroundAssemblyState.Completed -> {
                        val existing = _assemblyUiState.value as? SceneAssemblyUiState.Completed
                        val sameFile = existing?.result?.filePath == bgState.result.filePath
                        _assemblyUiState.value = SceneAssemblyUiState.Completed(
                            result = bgState.result,
                            sceneIds = bgState.sceneIds,
                            fileSizeBytes = bgState.fileSizeBytes,
                            isExportedToPhotos = if (sameFile) existing.isExportedToPhotos else false,
                            exportedMediaStoreUri = if (sameFile) existing.exportedMediaStoreUri else null,
                            showMilestoneProNudge = bgState.showMilestoneProNudge,
                            completedExportNumber = bgState.completedExportNumber,
                        )
                    }
                    is BackgroundAssemblyState.Failed -> {
                        _isAssemblyMinimized.value = false
                        if (_assemblyUiState.value is SceneAssemblyUiState.InProgress) {
                            _assemblyUiState.value = SceneAssemblyUiState.Idle
                        }
                        _messages.tryEmit(bgState.message)
                        videoAssemblyCoordinator.acknowledgeTerminalState()
                    }
                    BackgroundAssemblyState.Cancelled -> {
                        _isAssemblyMinimized.value = false
                        if (_assemblyUiState.value is SceneAssemblyUiState.InProgress) {
                            _assemblyUiState.value = SceneAssemblyUiState.Idle
                        }
                        _messages.tryEmit("Video assembly cancelled")
                        videoAssemblyCoordinator.acknowledgeTerminalState()
                    }
                    BackgroundAssemblyState.Idle -> Unit
                }
            }
        }
    }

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
                    sceneRepository.addImportedScenes(
                        drafts = drafts,
                        projectId = activeProject.value.id,
                    )
                    val shotCount = drafts.count { it.shotNumber != null }
                    val label = when {
                        shotCount > 0 -> "${drafts.size} ${if (drafts.size == 1) "shot" else "shots"}"
                        drafts.size == 1 -> "1 scene"
                        else -> "${drafts.size} scenes"
                    }
                    _messages.tryEmit("Imported $label into ${activeProject.value.name}")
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
                sceneRepository.addImportedScenes(
                    drafts = drafts,
                    projectId = activeProject.value.id,
                )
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
                projectId = activeProject.value.id,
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
                    projectId = activeProject.value.id,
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

    fun archiveScenes(title: String, sceneIds: List<String>) {
        viewModelScope.launch {
            sceneRepository.setScenesArchived(sceneIds, archived = true)
            _messages.tryEmit("Archived \"$title\"")
        }
    }

    fun restoreArchivedScenes(title: String, sceneIds: List<String>) {
        viewModelScope.launch {
            sceneRepository.setScenesArchived(sceneIds, archived = false)
            _messages.tryEmit("Restored \"$title\"")
        }
    }

    fun deleteAllScenes() {
        viewModelScope.launch {
            val targetProject = activeProject.value
            sceneRepository.deleteScenesForProject(targetProject.id)
            _messages.tryEmit("Cleared scenes in ${targetProject.name}")
        }
    }

    fun moveScene(sceneId: String, moveUp: Boolean) {
        viewModelScope.launch {
            sceneRepository.moveScene(sceneId, moveUp)
        }
    }

    fun loadSampleScenes() {
        viewModelScope.launch {
            val targetProject = activeProject.value
            sceneRepository.loadSampleScenes(projectId = targetProject.id)
            _messages.tryEmit("Added 2 sample scenes to ${targetProject.name}")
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

    fun openAssemblyOptionsForSceneId(sceneId: String) {
        val allScenes = scenes.value
        if (allScenes.isEmpty()) return
        val group = ScriptReaderFormatter.resolveSceneGroup(allScenes, sceneId)
        val targetScenes = group.shots.ifEmpty {
            listOfNotNull(allScenes.firstOrNull { it.id == sceneId })
        }
        if (targetScenes.isEmpty()) return
        openAssemblyOptions(
            sceneGroupTitle = group.title,
            scenesToAssemble = targetScenes,
        )
    }

    fun openAssemblyOptions(
        sceneGroupTitle: String,
        scenesToAssemble: List<Scene>,
    ) {
        if (_assemblyUiState.value is SceneAssemblyUiState.InProgress) return

        val saved = scenesToAssemble.firstNotNullOfOrNull { it.assemblySettings }
        val excludedIdSet = saved?.excludedSceneIds?.toSet().orEmpty()
        val savedTrims = saved?.customTrimsByTakeId.orEmpty()

        val options = scenesToAssemble.mapNotNull { shot ->
            val preferredTake = pickPreferredTake(shot) ?: return@mapNotNull null
            val savedTrim = savedTrims[preferredTake.id]?.let { trim ->
                val maxDur = preferredTake.durationMs.coerceAtLeast(1L)
                val safeStart = trim.startMs.coerceIn(0L, maxDur)
                val safeEnd = trim.endMs.coerceIn(safeStart, maxDur)
                if (safeEnd > safeStart) SavedShotTrim(safeStart, safeEnd) else null
            }
            AssemblyShotOption(
                sceneId = shot.id,
                takeId = preferredTake.id,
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
                walkInLeadInMs = preferredTake.walkInLeadInMs,
                autoTrimStartMs = 0L,
                autoTrimEndMs = preferredTake.durationMs,
                customTrimStartMs = savedTrim?.startMs,
                customTrimEndMs = savedTrim?.endMs,
                included = shot.id !in excludedIdSet,
            )
        }.let { list ->
            // Ensure at least one shot starts included if every previously saved shot was excluded
            if (list.isNotEmpty() && list.none { it.included }) {
                list.map { it.copy(included = true) }
            } else {
                list
            }
        }

        if (options.isEmpty()) {
            _messages.tryEmit("Record at least one take before assembling")
            return
        }

        val currentSettings = settings.value
        val currentProject = activeProject.value
        val hasProPolish = hasStudioPolishProNow()
        val initialCutTightness = CutTightness.fromKey(
            saved?.cutTightnessKey ?: currentSettings.defaultCutTightness,
        )
        val shouldAnalyzeColors = options.size >= 2
        val resolvedIntroId = if (saved != null) {
            saved.selectedIntroId?.takeIf { id -> intros.value.any { it.id == id } }
        } else if (hasProPolish) {
            currentProject.defaultIntroId?.takeIf { id -> intros.value.any { it.id == id } }
        } else {
            null
        }
        val resolvedOutroId = if (saved != null) {
            saved.selectedOutroId?.takeIf { id -> outros.value.any { it.id == id } }
        } else if (hasProPolish) {
            currentProject.defaultOutroId?.takeIf { id -> outros.value.any { it.id == id } }
        } else {
            null
        }
        val resolvedMusicId = if (saved != null) {
            saved.selectedMusicId?.takeIf { id -> musicTracks.value.any { it.id == id } }
        } else if (hasProPolish) {
            currentProject.defaultMusicId?.takeIf { id -> musicTracks.value.any { it.id == id } }
        } else {
            null
        }
        val sceneDefaultHookText = scenesToAssemble.firstNotNullOfOrNull { shot ->
            shot.defaultHookText?.trim()?.takeIf { it.isNotEmpty() }
        }
        val hookTitleAiFit = scenesToAssemble.firstNotNullOfOrNull { it.hookTitleFit }
        val hookTitleSuggestions = buildList {
            scenesToAssemble.firstOrNull { it.hookTitleOptions.isNotEmpty() }?.hookTitleOptions?.let { addAll(it) }
            sceneDefaultHookText?.let { if (none { o -> o.equals(it, ignoreCase = true) }) add(0, it) }
        }.map { it.take(HookTitleConfig.MAX_CHARS) }.distinct().take(4)
        val restoredHookTitle = if (saved != null) {
            HookTitleConfig(
                enabled = saved.hookTitleEnabled,
                text = saved.hookTitleText
                    .ifBlank { sceneDefaultHookText ?: sceneGroupTitle.trim() }
                    .take(HookTitleConfig.MAX_CHARS),
                textColorArgb = saved.hookTitleColorArgb,
                style = HookTitleStyle.fromKey(saved.hookTitleStyleKey),
                layoutMode = HookTitleLayoutMode.fromKey(saved.hookTitleLayoutModeKey),
                position = HookTitlePosition.fromKey(saved.hookTitlePositionKey),
                horizonLineYFraction = saved.hookTitleHorizonYFraction?.coerceIn(
                    HookTitleConfig.MIN_HORIZON_Y_FRACTION,
                    HookTitleConfig.MAX_HORIZON_Y_FRACTION,
                ),
                horizonLineTiltDeg = saved.hookTitleHorizonTiltDeg.coerceIn(
                    HookTitleConfig.MIN_HORIZON_TILT_DEG,
                    HookTitleConfig.MAX_HORIZON_TILT_DEG,
                ),
                horizonPerspectiveYawDeg = saved.hookTitleHorizonPerspectiveYawDeg.coerceIn(
                    HookTitleConfig.MIN_HORIZON_PERSPECTIVE_YAW_DEG,
                    HookTitleConfig.MAX_HORIZON_PERSPECTIVE_YAW_DEG,
                ),
                clipBehindHorizonLine = saved.hookTitleClipBehindHorizon,
                durationMs = saved.hookTitleDurationMs.coerceIn(
                    HookTitleConfig.MIN_DURATION_MS,
                    HookTitleConfig.MAX_DURATION_MS,
                ),
                exitTrigger = HookTitleExitTrigger.fromKey(saved.hookTitleExitTriggerKey),
                walkOutTriggerMs = saved.hookTitleWalkOutTriggerMs,
                fontSizeScale = saved.hookTitleFontSizeScale.coerceIn(
                    HookTitleConfig.MIN_FONT_SIZE_SCALE,
                    HookTitleConfig.MAX_FONT_SIZE_SCALE,
                ),
                placeBehindPerson = saved.hookTitleBehindPerson,
                castSubjectShadow = saved.hookTitleCastSubjectShadow,
                entranceTransition = HookTitleEntranceTransition.fromKey(saved.hookTitleEntranceTransitionKey),
                exitTransition = HookTitleExitTransition.fromKey(saved.hookTitleExitTransitionKey),
                dropMotionBlur = saved.hookTitleDropMotionBlur,
                matchRoomLighting = saved.hookTitleMatchRoomLighting,
                soundFxEnabled = saved.hookTitleSoundFxEnabled,
                sideColorArgb = saved.hookTitleSideColorArgb,
                outlineColorArgb = saved.hookTitleOutlineColorArgb,
                shadowColorArgb = saved.hookTitleShadowColorArgb,
                font = HookTitleFont.fromKey(saved.hookTitleFontKey),
                castShadowStrength = saved.hookTitleCastShadowStrength.coerceIn(0f, 1f),
                castShadowDistance = saved.hookTitleCastShadowDistance.coerceIn(0f, 1f),
                castShadowSoftness = saved.hookTitleCastShadowSoftness.coerceIn(0f, 1f),
                castShadowAngleDeg = saved.hookTitleCastShadowAngleDeg,
            )
        } else {
            val text = (sceneDefaultHookText ?: sceneGroupTitle.trim()).take(HookTitleConfig.MAX_CHARS)
            val base = HookTitleConfig(
                enabled = !sceneDefaultHookText.isNullOrBlank() && hookTitleAiFit != false,
                text = text,
                textColorArgb = currentSettings.defaultHookTitleColorArgb,
                style = HookTitleStyle.fromKey(currentSettings.defaultHookTitleStyle),
                position = HookTitlePosition.UPPER,
                durationMs = HookTitleConfig.DEFAULT_DURATION_MS,
            )
            // Keep the creator's brand look (colours, font, style) from their most recent
            // titled video in this project, but rotate entrance and position so a run of
            // videos doesn't feel templated.
            val brand = scenes.value
                .asSequence()
                .filter { it.resolvedProjectId == currentProject.id && it.id !in scenesToAssemble.map { s -> s.id } }
                .mapNotNull { sc -> sc.assemblySettings?.takeIf { it.hookTitleEnabled }?.let { sc to it } }
                .maxByOrNull { (sc, _) -> sc.assembledVideo?.createdAtEpochMs ?: sc.createdAtEpochMs }
                ?.second
            val seed = scenesToAssemble.firstOrNull()?.id.orEmpty()
            if (brand == null) {
                HookTitleVariety.vary(base, seed, lastEntranceKey = null, lastPositionKey = null)
            } else {
                HookTitleVariety.vary(
                    base.copy(
                        textColorArgb = brand.hookTitleColorArgb,
                        style = HookTitleStyle.fromKey(brand.hookTitleStyleKey),
                        layoutMode = HookTitleLayoutMode.fromKey(brand.hookTitleLayoutModeKey),
                        fontSizeScale = brand.hookTitleFontSizeScale.coerceIn(
                            HookTitleConfig.MIN_FONT_SIZE_SCALE,
                            HookTitleConfig.MAX_FONT_SIZE_SCALE,
                        ),
                        sideColorArgb = brand.hookTitleSideColorArgb,
                        outlineColorArgb = brand.hookTitleOutlineColorArgb,
                        shadowColorArgb = brand.hookTitleShadowColorArgb,
                        font = HookTitleFont.fromKey(brand.hookTitleFontKey),
                        matchRoomLighting = brand.hookTitleMatchRoomLighting,
                        soundFxEnabled = brand.hookTitleSoundFxEnabled,
                        castShadowStrength = brand.hookTitleCastShadowStrength.coerceIn(0f, 1f),
                        castShadowDistance = brand.hookTitleCastShadowDistance.coerceIn(0f, 1f),
                        castShadowSoftness = brand.hookTitleCastShadowSoftness.coerceIn(0f, 1f),
                        castShadowAngleDeg = brand.hookTitleCastShadowAngleDeg,
                    ),
                    seed = seed,
                    lastEntranceKey = brand.hookTitleEntranceTransitionKey,
                    lastPositionKey = brand.hookTitlePositionKey,
                )
            }
        }
        cachedShotColorProfiles = emptyMap()
        cachedShotAudioEnvelopes = emptyMap()
        horizonDetectionJob?.cancel()
        horizonDetectionJob = null
        walkOutDetectionJob?.cancel()
        walkOutDetectionJob = null
        _assemblyUiState.value = SceneAssemblyUiState.Configuring(
            sceneTitle = sceneGroupTitle,
            shots = options,
            autoCropSilence = saved?.autoCropSilence ?: true,
            cutTightness = initialCutTightness,
            skinRednessReduction = (saved?.skinRednessReduction
                ?: if (hasProPolish) currentSettings.defaultSkinRednessReduction else 0f)
                .coerceIn(0f, 1f),
            warmth = (saved?.warmth
                ?: if (hasProPolish) currentSettings.defaultColorWarmth else 0f)
                .coerceIn(-1f, 1f),
            matchColorAcrossShots = (saved?.matchColorAcrossShots ?: hasProPolish) && shouldAnalyzeColors,
            shotColorCorrections = emptyMap(),
            isAnalyzingShotColors = shouldAnalyzeColors,
            isAnalyzingTrims = true,
            previewSceneId = options.firstOrNull { it.included }?.sceneId ?: options.firstOrNull()?.sceneId,
            selectedIntroId = resolvedIntroId,
            selectedOutroId = resolvedOutroId,
            selectedMusicId = resolvedMusicId,
            musicVolume = (saved?.musicVolume ?: currentSettings.defaultMusicVolume).coerceIn(0.05f, 0.8f),
            matchAudioLoudness = saved?.matchAudioLoudness
                ?: if (hasProPolish) currentSettings.defaultMatchAudioLoudness else false,
            windFilterEnabled = saved?.windFilterEnabled
                ?: if (hasProPolish) currentSettings.defaultWindFilterEnabled else false,
            voiceIsolationEnabled = saved?.voiceIsolationEnabled
                ?: if (hasProPolish) currentSettings.defaultVoiceIsolationEnabled else false,
            quietLeadInEnabled = saved?.quietLeadInEnabled
                ?: currentSettings.defaultQuietLeadInEnabled,
            burnCaptions = CaptionExportMode.resolve(
                modeKey = saved?.captionExportModeKey,
                burnCaptions = saved?.burnCaptions
                    ?: if (hasProPolish) currentSettings.defaultBurnCaptions else false,
            ).burnsIntoVideo,
            exportCaptionFile = CaptionExportMode.resolve(
                modeKey = saved?.captionExportModeKey,
                burnCaptions = saved?.burnCaptions
                    ?: if (hasProPolish) currentSettings.defaultBurnCaptions else false,
            ).exportsCaptionFile,
            captionStyle = CaptionStyle.fromKey(saved?.captionStyleKey ?: currentSettings.defaultCaptionStyle),
            captionPosition = CaptionPosition.fromKey(saved?.captionPositionKey ?: currentSettings.defaultCaptionPosition),
            hookTitle = restoredHookTitle,
            hookTitleSuggestions = hookTitleSuggestions,
            hookTitleAiRecommendsNone = hookTitleAiFit == false,
            showProPolishExportPrompt = false,
        )

        if (restoredHookTitle.isHorizonAligned) {
            detectHorizonLinesForFirstShot(autoSnap = restoredHookTitle.horizonLineYFraction == null)
        }
        if (restoredHookTitle.usesWalkOutExit) {
            detectWalkOutForFirstShot(autoApplyTrigger = restoredHookTitle.walkOutTriggerMs == null)
        }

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
                    protectFirstShotTail = latest.hookTitle.usesWalkOutExit,
                ),
                isAnalyzingTrims = false,
            )
        }
    }

    private fun applyCutTightnessToShots(
        shots: List<AssemblyShotOption>,
        envelopes: Map<String, ClipAudioEnvelope>,
        cutTightness: CutTightness,
        protectFirstShotTail: Boolean = false,
    ): List<AssemblyShotOption> {
        val firstIncludedSceneId = shots.firstOrNull { it.included }?.sceneId ?: shots.firstOrNull()?.sceneId
        return shots.map { shot ->
            val envelope = envelopes[shot.sceneId]
            if (envelope != null && envelope.totalDurationMs > 0L) {
                val detected = ClipSilenceTrimmer.computeTrimRange(
                    envelope = envelope,
                    startHoldSeconds = shot.startHoldSeconds,
                    endHoldSeconds = shot.endHoldSeconds,
                    cutTightness = cutTightness,
                )
                val protectedStartMs = if (shot.walkInLeadInMs > 0L) 0L else detected.startMs
                val protectedEndMs = if (protectFirstShotTail && shot.sceneId == firstIncludedSceneId) {
                    detected.totalDurationMs
                } else {
                    detected.endMs
                }
                shot.copy(
                    durationMs = detected.totalDurationMs,
                    autoTrimStartMs = protectedStartMs,
                    autoTrimEndMs = protectedEndMs,
                )
            } else {
                shot
            }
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
                protectFirstShotTail = current.hookTitle.usesWalkOutExit,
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

    fun toggleVoiceIsolation() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(voiceIsolationEnabled = !current.voiceIsolationEnabled)
    }

    fun toggleQuietLeadIn() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(quietLeadInEnabled = !current.quietLeadInEnabled)
    }

    fun toggleBurnCaptions() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val nextBurn = !current.burnCaptions
        _assemblyUiState.value = current.copy(
            burnCaptions = nextBurn,
            exportCaptionFile = if (nextBurn) true else current.exportCaptionFile,
        )
    }

    fun updateCaptionExportMode(mode: CaptionExportMode) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            burnCaptions = mode.burnsIntoVideo,
            exportCaptionFile = mode.exportsCaptionFile,
        )
    }

    fun updateCaptionStyle(style: CaptionStyle) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(captionStyle = style)
    }

    fun updateCaptionPosition(position: CaptionPosition) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(captionPosition = position)
    }

    fun toggleHookTitle() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val nextEnabled = !current.hookTitle.enabled
        val prefilledText = if (nextEnabled && current.hookTitle.text.isBlank()) {
            current.sceneTitle.trim().take(HookTitleConfig.MAX_CHARS)
        } else {
            current.hookTitle.text
        }
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                enabled = nextEnabled,
                text = prefilledText,
            ),
        )
    }

    fun updateHookTitleText(text: String) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                text = text.take(HookTitleConfig.MAX_CHARS),
            ),
        )
    }

    /** Generic hook-title edit (colour scheme parts, font, cast-shadow tuning). */
    fun editHookTitle(transform: (HookTitleConfig) -> HookTitleConfig) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(hookTitle = transform(current.hookTitle))
    }

    fun updateHookTitleColor(argb: Long) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(textColorArgb = argb),
        )
    }

    fun updateHookTitleStyle(style: HookTitleStyle) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(style = style),
        )
    }

    fun updateHookTitleLayoutMode(layoutMode: HookTitleLayoutMode) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(layoutMode = layoutMode),
        )
    }

    fun updateHookTitlePosition(position: HookTitlePosition) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(position = position),
        )
        if (position == HookTitlePosition.HORIZON) {
            if (current.detectedHorizonLines.isEmpty()) {
                detectHorizonLinesForFirstShot(autoSnap = current.hookTitle.horizonLineYFraction == null)
            } else if (current.hookTitle.horizonLineYFraction == null) {
                val first = current.detectedHorizonLines.first()
                _assemblyUiState.value = (_assemblyUiState.value as? SceneAssemblyUiState.Configuring)?.copy(
                    hookTitle = current.hookTitle.copy(
                        position = position,
                        horizonLineYFraction = first.yFraction,
                        horizonLineTiltDeg = first.tiltDeg,
                    ),
                ) ?: return
            }
        }
    }

    fun selectDetectedHorizonLine(candidate: DetectedHorizontalLine) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                position = HookTitlePosition.HORIZON,
                horizonLineYFraction = candidate.yFraction.coerceIn(
                    HookTitleConfig.MIN_HORIZON_Y_FRACTION,
                    HookTitleConfig.MAX_HORIZON_Y_FRACTION,
                ),
                horizonLineTiltDeg = candidate.tiltDeg.coerceIn(
                    HookTitleConfig.MIN_HORIZON_TILT_DEG,
                    HookTitleConfig.MAX_HORIZON_TILT_DEG,
                ),
            ),
        )
    }

    fun updateHookTitleHorizonY(yFraction: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                position = HookTitlePosition.HORIZON,
                horizonLineYFraction = yFraction.coerceIn(
                    HookTitleConfig.MIN_HORIZON_Y_FRACTION,
                    HookTitleConfig.MAX_HORIZON_Y_FRACTION,
                ),
            ),
        )
    }

    fun updateHookTitleHorizonTilt(tiltDeg: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val snapped = if (kotlin.math.abs(tiltDeg) < 0.2f) 0f else tiltDeg
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                position = HookTitlePosition.HORIZON,
                horizonLineTiltDeg = snapped.coerceIn(
                    HookTitleConfig.MIN_HORIZON_TILT_DEG,
                    HookTitleConfig.MAX_HORIZON_TILT_DEG,
                ),
            ),
        )
    }

    fun updateHookTitleHorizonLine(yFraction: Float, tiltDeg: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val snapped = if (kotlin.math.abs(tiltDeg) < 0.2f) 0f else tiltDeg
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                position = HookTitlePosition.HORIZON,
                horizonLineYFraction = yFraction.coerceIn(
                    HookTitleConfig.MIN_HORIZON_Y_FRACTION,
                    HookTitleConfig.MAX_HORIZON_Y_FRACTION,
                ),
                horizonLineTiltDeg = snapped.coerceIn(
                    HookTitleConfig.MIN_HORIZON_TILT_DEG,
                    HookTitleConfig.MAX_HORIZON_TILT_DEG,
                ),
            ),
        )
    }

    fun updateHookTitleHorizonPerspectiveYaw(yawDeg: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val snapped = if (kotlin.math.abs(yawDeg) < 1.2f) 0f else yawDeg
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                position = HookTitlePosition.HORIZON,
                horizonPerspectiveYawDeg = snapped.coerceIn(
                    HookTitleConfig.MIN_HORIZON_PERSPECTIVE_YAW_DEG,
                    HookTitleConfig.MAX_HORIZON_PERSPECTIVE_YAW_DEG,
                ),
            ),
        )
    }

    fun toggleHookTitleClipBehindHorizon() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                clipBehindHorizonLine = !current.hookTitle.clipBehindHorizonLine,
            ),
        )
    }

    fun updateHookTitleDuration(durationMs: Long) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val wasWalkOut = current.hookTitle.usesWalkOutExit
        val updatedShots = if (wasWalkOut && cachedShotAudioEnvelopes.isNotEmpty()) {
            applyCutTightnessToShots(
                shots = current.shots,
                envelopes = cachedShotAudioEnvelopes,
                cutTightness = current.cutTightness,
                protectFirstShotTail = false,
            )
        } else {
            current.shots
        }
        _assemblyUiState.value = current.copy(
            shots = updatedShots,
            hookTitle = current.hookTitle.copy(
                exitTrigger = HookTitleExitTrigger.FIXED_TIMER,
                durationMs = durationMs.coerceIn(
                    HookTitleConfig.MIN_DURATION_MS,
                    HookTitleConfig.MAX_DURATION_MS,
                ),
            ),
        )
    }

    fun selectHookTitleWalkOutExit() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val nextExitTransition = if (current.hookTitle.exitTransition == HookTitleExitTransition.FADE) {
            HookTitleExitTransition.UNSTICK_DROP
        } else {
            current.hookTitle.exitTransition
        }
        val updatedShots = if (cachedShotAudioEnvelopes.isNotEmpty()) {
            applyCutTightnessToShots(
                shots = current.shots,
                envelopes = cachedShotAudioEnvelopes,
                cutTightness = current.cutTightness,
                protectFirstShotTail = true,
            )
        } else {
            current.shots
        }
        _assemblyUiState.value = current.copy(
            shots = updatedShots,
            hookTitle = current.hookTitle.copy(
                exitTrigger = HookTitleExitTrigger.ON_WALK_OUT,
                exitTransition = nextExitTransition,
            ),
        )
        if (current.detectedWalkOutMs == null && !current.isDetectingWalkOut) {
            detectWalkOutForFirstShot(autoApplyTrigger = current.hookTitle.walkOutTriggerMs == null)
        }
    }

    fun updateHookTitleWalkOutTriggerMs(triggerMs: Long) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val firstShot = current.shots.firstOrNull { it.included } ?: current.shots.firstOrNull()
        val maxTrigger = (firstShot?.durationMs?.minus(300L) ?: HookTitleConfig.MAX_WALK_OUT_DURATION_MS)
            .coerceAtLeast(1_500L)
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                exitTrigger = HookTitleExitTrigger.ON_WALK_OUT,
                walkOutTriggerMs = triggerMs.coerceIn(1_000L, maxTrigger),
            ),
        )
    }

    private fun detectHorizonLinesForFirstShot(autoSnap: Boolean) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val firstShot = current.shots.firstOrNull { it.included } ?: current.shots.firstOrNull() ?: return
        horizonDetectionJob?.cancel()
        _assemblyUiState.value = current.copy(isDetectingHorizonLines = true)
        horizonDetectionJob = viewModelScope.launch {
            val file = File(firstShot.filePath)
            val sampleMs = firstShot.effectiveTrimStartMs.coerceAtLeast(0L)
            val candidates = withContext(Dispatchers.Default) {
                val mask = SubjectMaskExtractor(getApplication()).extractSinglePreviewMask(
                    videoFile = file,
                    timeMs = sampleMs,
                )
                HorizonLineDetector.detectFromVideo(
                    videoFile = file,
                    sampleTimeMs = sampleMs,
                    personMask = mask,
                )
            }
            val latest = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return@launch
            val autoApplied = autoSnap && latest.hookTitle.horizonLineYFraction == null
            val firstCandidate = candidates.firstOrNull()
            val snappedY = if (autoApplied) {
                firstCandidate?.yFraction ?: HookTitleConfig.DEFAULT_HORIZON_Y_FRACTION
            } else {
                latest.hookTitle.horizonLineYFraction
            }
            val snappedTilt = if (autoApplied && firstCandidate != null) {
                firstCandidate.tiltDeg
            } else {
                latest.hookTitle.horizonLineTiltDeg
            }
            _assemblyUiState.value = latest.copy(
                detectedHorizonLines = candidates,
                isDetectingHorizonLines = false,
                hookTitle = latest.hookTitle.copy(
                    horizonLineYFraction = snappedY,
                    horizonLineTiltDeg = snappedTilt,
                ),
            )
        }
    }

    private fun detectWalkOutForFirstShot(autoApplyTrigger: Boolean) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val firstShot = current.shots.firstOrNull { it.included } ?: current.shots.firstOrNull() ?: return
        walkOutDetectionJob?.cancel()
        _assemblyUiState.value = current.copy(isDetectingWalkOut = true)
        walkOutDetectionJob = viewModelScope.launch {
            val file = File(firstShot.filePath)
            val startMs = firstShot.effectiveTrimStartMs.coerceAtLeast(0L)
            val result = withContext(Dispatchers.Default) {
                SubjectMaskExtractor(getApplication()).detectWalkOut(
                    videoFile = file,
                    clipTrimStartMs = startMs,
                    clipTrimEndMs = null,
                )
            }
            val latest = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return@launch
            val fallbackMs = WalkOutMath.resolveFallbackTriggerMs(
                clipDurationMs = result.clipDurationMs.takeIf { it > 0L } ?: firstShot.durationMs,
            )
            val resolvedTrigger = if (autoApplyTrigger && latest.hookTitle.walkOutTriggerMs == null) {
                result.walkOutStartMs ?: fallbackMs
            } else {
                latest.hookTitle.walkOutTriggerMs
            }
            _assemblyUiState.value = latest.copy(
                detectedWalkOutMs = result.walkOutStartMs,
                walkOutDirection = result.direction,
                isDetectingWalkOut = false,
                hookTitle = latest.hookTitle.copy(walkOutTriggerMs = resolvedTrigger),
            )
        }
    }

    fun applyHookTitlePreset(preset: HookTitleLookPreset) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = preset.applyTo(current.hookTitle),
        )
    }

    fun updateHookTitleFontSizeScale(scale: Float) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                fontSizeScale = scale.coerceIn(
                    HookTitleConfig.MIN_FONT_SIZE_SCALE,
                    HookTitleConfig.MAX_FONT_SIZE_SCALE,
                ),
            ),
        )
    }

    fun toggleHookTitleBehindPerson() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                placeBehindPerson = !current.hookTitle.placeBehindPerson,
            ),
        )
    }

    fun toggleHookTitleCastSubjectShadow() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                castSubjectShadow = !current.hookTitle.castSubjectShadow,
            ),
        )
    }

    fun updateHookTitleEntranceTransition(entranceTransition: HookTitleEntranceTransition) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(entranceTransition = entranceTransition),
        )
    }

    fun updateHookTitleExitTransition(exitTransition: HookTitleExitTransition) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(exitTransition = exitTransition),
        )
    }

    fun toggleHookTitleDropMotionBlur() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                dropMotionBlur = !current.hookTitle.dropMotionBlur,
            ),
        )
    }

    fun toggleHookTitleMatchRoomLighting() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                matchRoomLighting = !current.hookTitle.matchRoomLighting,
            ),
        )
    }

    fun toggleHookTitleSoundFx() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        _assemblyUiState.value = current.copy(
            hookTitle = current.hookTitle.copy(
                soundFxEnabled = !current.hookTitle.soundFxEnabled,
            ),
        )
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

    private fun buildSavedAssemblySettings(
        state: SceneAssemblyUiState.Configuring,
    ): SavedAssemblySettings {
        val trimsByTakeId = state.shots.mapNotNull { shot ->
            val start = shot.customTrimStartMs
            val end = shot.customTrimEndMs
            if (shot.takeId.isNotBlank() && start != null && end != null && end > start) {
                shot.takeId to SavedShotTrim(startMs = start, endMs = end)
            } else {
                null
            }
        }.toMap()
        return SavedAssemblySettings(
            autoCropSilence = state.autoCropSilence,
            cutTightnessKey = state.cutTightness.key,
            skinRednessReduction = state.skinRednessReduction,
            warmth = state.warmth,
            matchColorAcrossShots = state.matchColorAcrossShots,
            selectedIntroId = state.selectedIntroId,
            selectedOutroId = state.selectedOutroId,
            selectedMusicId = state.selectedMusicId,
            musicVolume = state.musicVolume,
            matchAudioLoudness = state.matchAudioLoudness,
            windFilterEnabled = state.windFilterEnabled,
            voiceIsolationEnabled = state.voiceIsolationEnabled,
            quietLeadInEnabled = state.quietLeadInEnabled,
            burnCaptions = state.burnCaptions,
            captionExportModeKey = state.captionExportMode.key,
            captionStyleKey = state.captionStyle.key,
            captionPositionKey = state.captionPosition.key,
            hookTitleEnabled = state.hookTitle.enabled,
            hookTitleText = state.hookTitle.text,
            hookTitleColorArgb = state.hookTitle.textColorArgb,
            hookTitleStyleKey = state.hookTitle.style.key,
            hookTitlePositionKey = state.hookTitle.position.key,
            hookTitleDurationMs = state.hookTitle.durationMs,
            hookTitleFontSizeScale = state.hookTitle.fontSizeScale,
            hookTitleBehindPerson = state.hookTitle.placeBehindPerson,
            hookTitleCastSubjectShadow = state.hookTitle.castSubjectShadow,
            hookTitleEntranceTransitionKey = state.hookTitle.entranceTransition.key,
            hookTitleExitTransitionKey = state.hookTitle.exitTransition.key,
            hookTitleDropMotionBlur = state.hookTitle.dropMotionBlur,
            hookTitleMatchRoomLighting = state.hookTitle.matchRoomLighting,
            hookTitleSoundFxEnabled = state.hookTitle.soundFxEnabled,
            hookTitleLayoutModeKey = state.hookTitle.layoutMode.key,
            hookTitleHorizonYFraction = state.hookTitle.horizonLineYFraction,
            hookTitleHorizonTiltDeg = state.hookTitle.horizonLineTiltDeg,
            hookTitleHorizonPerspectiveYawDeg = state.hookTitle.horizonPerspectiveYawDeg,
            hookTitleClipBehindHorizon = state.hookTitle.clipBehindHorizonLine,
            hookTitleExitTriggerKey = state.hookTitle.exitTrigger.key,
            hookTitleWalkOutTriggerMs = state.hookTitle.walkOutTriggerMs,
            hookTitleSideColorArgb = state.hookTitle.sideColorArgb,
            hookTitleOutlineColorArgb = state.hookTitle.outlineColorArgb,
            hookTitleShadowColorArgb = state.hookTitle.shadowColorArgb,
            hookTitleFontKey = state.hookTitle.font.key,
            hookTitleCastShadowStrength = state.hookTitle.castShadowStrength,
            hookTitleCastShadowDistance = state.hookTitle.castShadowDistance,
            hookTitleCastShadowSoftness = state.hookTitle.castShadowSoftness,
            hookTitleCastShadowAngleDeg = state.hookTitle.castShadowAngleDeg,
            excludedSceneIds = state.shots.filterNot { it.included }.map { it.sceneId },
            customTrimsByTakeId = trimsByTakeId,
        )
    }

    fun dismissAssemblyOptions() {
        shotColorAnalysisJob?.cancel()
        shotColorAnalysisJob = null
        shotTrimAnalysisJob?.cancel()
        shotTrimAnalysisJob = null
        horizonDetectionJob?.cancel()
        horizonDetectionJob = null
        walkOutDetectionJob?.cancel()
        walkOutDetectionJob = null
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring
        if (current != null) {
            val sceneIds = current.shots.map { it.sceneId }
            val flagsBySceneId = current.shots.associate { it.sceneId to it.preserveSilence }
            val savedSettings = buildSavedAssemblySettings(current)
            viewModelScope.launch {
                sceneRepository.updatePreserveSilenceFlags(flagsBySceneId)
                sceneRepository.saveAssemblySettings(sceneIds, savedSettings)
            }
            _assemblyUiState.value = SceneAssemblyUiState.Idle
        }
    }

    fun dismissProPolishExportPrompt() {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        if (current.showProPolishExportPrompt) {
            _assemblyUiState.value = current.copy(showProPolishExportPrompt = false)
        }
    }

    fun logAssemblyPaywallShown(source: PaywallSource) {
        playBillingManager.clearTransientMessages()
        playBillingManager.setLastPaywallSource(source)
        analytics.logPaywallShown(source)
    }

    fun dismissExportMilestoneNudge() {
        viewModelScope.launch {
            preferencesRepository.dismissExportMilestoneNudge()
        }
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Completed ?: return
        if (current.showMilestoneProNudge) {
            _assemblyUiState.value = current.copy(showMilestoneProNudge = false)
        }
    }

    fun confirmAssemblyFromOptions(stripProPolishForFreeExport: Boolean = false) {
        val current = _assemblyUiState.value as? SceneAssemblyUiState.Configuring ?: return
        val selectedShots = current.shots.filter { it.included }
        if (selectedShots.isEmpty()) {
            _messages.tryEmit("Select at least one shot to assemble")
            return
        }

        val hasProPolish = hasStudioPolishProNow()
        val polishSummary = current.proPolishSummary
        if (!hasProPolish && polishSummary.hasProPolish && !stripProPolishForFreeExport) {
            _assemblyUiState.value = current.copy(showProPolishExportPrompt = true)
            return
        }

        val applyProPolish = hasProPolish && !stripProPolishForFreeExport

        shotColorAnalysisJob?.cancel()
        shotColorAnalysisJob = null
        shotTrimAnalysisJob?.cancel()
        shotTrimAnalysisJob = null
        horizonDetectionJob?.cancel()
        horizonDetectionJob = null
        walkOutDetectionJob?.cancel()
        walkOutDetectionJob = null

        val sceneIds = current.shots.map { it.sceneId }
        val flagsBySceneId = current.shots.associate { it.sceneId to it.preserveSilence }
        val savedSettings = buildSavedAssemblySettings(current)
        val colorGrade = if (applyProPolish) {
            VideoColorGrade(
                skinRednessReduction = current.skinRednessReduction,
                warmth = current.warmth,
            )
        } else {
            VideoColorGrade()
        }
        viewModelScope.launch {
            sceneRepository.updatePreserveSilenceFlags(flagsBySceneId)
            sceneRepository.saveAssemblySettings(sceneIds, savedSettings)
            if (applyProPolish) {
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
                    voiceIsolationEnabled = current.voiceIsolationEnabled,
                    quietLeadInEnabled = current.quietLeadInEnabled,
                    captionStyleKey = current.captionStyle.key,
                    captionPositionKey = current.captionPosition.key,
                )
                if (current.hookTitle.isActive) {
                    preferencesRepository.updateHookTitleDefaults(
                        colorArgb = current.hookTitle.textColorArgb,
                        styleKey = current.hookTitle.style.key,
                    )
                }
            } else {
                val existing = settings.value
                preferencesRepository.updateAssemblyAudioAndCaptionPrefs(
                    matchAudioLoudness = existing.defaultMatchAudioLoudness,
                    windFilterEnabled = existing.defaultWindFilterEnabled,
                    musicVolume = existing.defaultMusicVolume,
                    burnCaptions = existing.defaultBurnCaptions,
                    cutTightnessKey = current.cutTightness.key,
                    voiceIsolationEnabled = existing.defaultVoiceIsolationEnabled,
                    quietLeadInEnabled = current.quietLeadInEnabled,
                    captionStyleKey = existing.defaultCaptionStyle,
                    captionPositionKey = existing.defaultCaptionPosition,
                )
            }
        }

        val shouldMatchColors = applyProPolish && current.matchColorAcrossShots && selectedShots.size >= 2
        val clips = selectedShots.mapIndexed { shotIdx, shot ->
            AssemblyInputClip(
                file = File(shot.filePath),
                title = shot.title,
                spokenScript = shot.spokenScript,
                startHoldSeconds = shot.startHoldSeconds,
                endHoldSeconds = shot.endHoldSeconds,
                preserveSilence = shot.preserveSilence,
                walkInLeadInMs = shot.walkInLeadInMs,
                protectTrailingWalkOut = shotIdx == 0 &&
                    applyProPolish &&
                    current.hookTitle.isActive &&
                    current.hookTitle.usesWalkOutExit,
                explicitTrimStartMs = shot.customTrimStartMs,
                explicitTrimEndMs = shot.customTrimEndMs,
                shotColorCorrection = if (shouldMatchColors) {
                    current.shotColorCorrections[shot.sceneId]
                } else {
                    ShotColorCorrection.IDENTITY
                },
            )
        }
        val selectedIntro = if (applyProPolish) {
            current.selectedIntroId?.let { id -> intros.value.firstOrNull { it.id == id } }
        } else {
            null
        }
        val selectedOutro = if (applyProPolish) {
            current.selectedOutroId?.let { id -> outros.value.firstOrNull { it.id == id } }
        } else {
            null
        }
        val selectedMusic = if (applyProPolish) {
            current.selectedMusicId?.let { id -> musicTracks.value.firstOrNull { it.id == id } }
        } else {
            null
        }

        startAssembly(
            sceneGroupTitle = current.sceneTitle,
            sceneIds = current.shots.map { it.sceneId },
            clips = clips,
            autoCropSilence = current.autoCropSilence,
            cutTightness = current.cutTightness,
            colorGrade = colorGrade,
            matchColorAcrossShots = shouldMatchColors,
            introClip = selectedIntro,
            outroClip = selectedOutro,
            musicTrack = selectedMusic,
            musicVolume = current.musicVolume,
            matchAudioLoudness = applyProPolish && current.matchAudioLoudness,
            windFilterEnabled = applyProPolish && current.windFilterEnabled,
            voiceIsolationEnabled = applyProPolish && current.voiceIsolationEnabled,
            quietLeadInEnabled = current.quietLeadInEnabled,
            burnCaptions = applyProPolish && current.burnCaptions,
            captionStyle = current.captionStyle,
            captionPosition = current.captionPosition,
            hookTitle = if (applyProPolish) current.hookTitle else HookTitleConfig(),
            exportSrt = applyProPolish && (current.exportCaptionFile || current.burnCaptions),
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
                walkInLeadInMs = preferredTake.walkInLeadInMs,
            )
        }

        if (clips.isEmpty()) {
            _messages.tryEmit("Record at least one take before assembling")
            return
        }

        val currentSettings = settings.value
        val hasProPolish = hasStudioPolishProNow()
        startAssembly(
            sceneGroupTitle = sceneGroupTitle,
            sceneIds = scenesToAssemble.map { it.id },
            clips = clips,
            autoCropSilence = autoCropSilence,
            cutTightness = CutTightness.fromKey(currentSettings.defaultCutTightness),
            colorGrade = if (hasProPolish) colorGrade else VideoColorGrade(),
            matchColorAcrossShots = hasProPolish && matchColorAcrossShots,
            matchAudioLoudness = hasProPolish && currentSettings.defaultMatchAudioLoudness,
            windFilterEnabled = hasProPolish && currentSettings.defaultWindFilterEnabled,
            voiceIsolationEnabled = hasProPolish && currentSettings.defaultVoiceIsolationEnabled,
            quietLeadInEnabled = currentSettings.defaultQuietLeadInEnabled,
            burnCaptions = hasProPolish && currentSettings.defaultBurnCaptions,
            captionStyle = CaptionStyle.fromKey(currentSettings.defaultCaptionStyle),
            captionPosition = CaptionPosition.fromKey(currentSettings.defaultCaptionPosition),
            exportSrt = hasProPolish,
        )
    }

    private fun startAssembly(
        sceneGroupTitle: String,
        sceneIds: List<String>,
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
        voiceIsolationEnabled: Boolean = false,
        quietLeadInEnabled: Boolean = true,
        burnCaptions: Boolean = false,
        captionStyle: CaptionStyle = CaptionStyle.BOLD_POP,
        captionPosition: CaptionPosition = CaptionPosition.SOCIAL_SAFE,
        hookTitle: HookTitleConfig = HookTitleConfig(),
        exportSrt: Boolean = true,
    ) {
        _isAssemblyMinimized.value = false
        val outputFile = takeStorageManager.createAssembledOutputFile(sceneGroupTitle)
        videoAssemblyCoordinator.startAssembly(
            VideoAssemblyRequest(
                sceneGroupTitle = sceneGroupTitle,
                sceneIds = sceneIds,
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
                voiceIsolationEnabled = voiceIsolationEnabled,
                quietLeadInEnabled = quietLeadInEnabled,
                burnCaptions = burnCaptions,
                captionStyle = captionStyle,
                captionPosition = captionPosition,
                hookTitle = hookTitle,
                exportSrt = exportSrt,
                hasStudioPolishPro = hasStudioPolishProNow(),
            ),
        )
    }

    fun minimizeAssembly() {
        if (_assemblyUiState.value is SceneAssemblyUiState.InProgress ||
            _assemblyUiState.value is SceneAssemblyUiState.Completed
        ) {
            _isAssemblyMinimized.value = true
        }
    }

    fun expandAssembly() {
        _isAssemblyMinimized.value = false
    }

    fun reopenAssemblyFromCompleted(
        sceneTitle: String,
        sceneIds: List<String>,
    ) {
        val allScenes = scenes.value
        val idSet = sceneIds.toSet()
        val matchedScenes = if (idSet.isNotEmpty()) {
            allScenes.filter { it.id in idSet }
        } else {
            emptyList()
        }
        val targetScenes = matchedScenes.ifEmpty {
            allScenes.filter { it.parentSceneTitle == sceneTitle || it.title == sceneTitle }
        }
        if (targetScenes.isEmpty()) {
            _messages.tryEmit("Original shots are no longer available to re-assemble")
            return
        }
        videoAssemblyCoordinator.acknowledgeTerminalState()
        _isAssemblyMinimized.value = false
        _assemblyUiState.value = SceneAssemblyUiState.Idle
        openAssemblyOptions(
            sceneGroupTitle = sceneTitle,
            scenesToAssemble = targetScenes,
        )
    }

    fun openSavedAssembledVideo(
        sceneIds: List<String>,
        record: AssembledVideoRecord,
    ) {
        val file = File(record.filePath)
        if (!file.exists() || file.length() <= 0L) {
            viewModelScope.launch {
                sceneRepository.deleteAssembledVideo(sceneIds)
                _messages.tryEmit("Saved assembled video file is no longer on this device")
            }
            return
        }
        val srtPath = record.srtFilePath?.takeIf { File(it).exists() }
        _isAssemblyMinimized.value = false
        _assemblyUiState.value = SceneAssemblyUiState.Completed(
            result = AssembledVideoResult(
                filePath = record.filePath,
                displayName = record.displayName,
                sceneTitle = record.sceneTitle,
                clipCount = record.clipCount,
                totalDurationMs = record.durationMs,
                trimmedSilenceMs = 0L,
                srtFilePath = srtPath,
                srtDisplayName = if (srtPath != null) record.srtDisplayName else null,
                captionCount = if (srtPath != null) record.captionCount else 0,
            ),
            sceneIds = sceneIds,
            fileSizeBytes = file.length().coerceAtLeast(record.fileSizeBytes),
            isExportedToPhotos = record.isExportedToPhotos,
            exportedMediaStoreUri = record.exportedMediaStoreUri,
            showMilestoneProNudge = false,
            completedExportNumber = 0,
        )
    }

    fun deleteAssembledVideo(sceneIds: List<String>) {
        viewModelScope.launch {
            val current = _assemblyUiState.value
            val wasExported = (current as? SceneAssemblyUiState.Completed)?.isExportedToPhotos == true
            sceneRepository.deleteAssembledVideo(sceneIds)
            if (current is SceneAssemblyUiState.Completed) {
                _isAssemblyMinimized.value = false
                _assemblyUiState.value = SceneAssemblyUiState.Idle
            }
            _messages.tryEmit(
                if (wasExported) {
                    "Deleted local assembled video (Photos copy stays safe)"
                } else {
                    "Deleted assembled video"
                },
            )
        }
    }

    fun cancelAssembly() {
        _isAssemblyMinimized.value = false
        videoAssemblyCoordinator.cancelAssembly()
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
                val sceneIds = (current as? SceneAssemblyUiState.Completed)?.sceneIds.orEmpty()
                if (sceneIds.isNotEmpty()) {
                    sceneRepository.markAssembledVideoExported(sceneIds, exportedUri.toString())
                }
                if (current is SceneAssemblyUiState.Completed && current.result.filePath == result.filePath) {
                    _assemblyUiState.value = current.copy(
                        isExportedToPhotos = true,
                        exportedMediaStoreUri = exportedUri.toString(),
                    )
                }
                _messages.tryEmit("Saved \"${result.displayName}\" to Photos (Movies/VideoCrew)")
                val notArchived = scenes.value.filter { it.id in sceneIds && it.archivedAtEpochMs == null }
                if (notArchived.isNotEmpty()) {
                    _archiveSuggestion.value = ArchiveSuggestion(result.sceneTitle, notArchived.map { it.id })
                }
            }.onFailure { err ->
                _messages.tryEmit("Export failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun saveCaptionsToDownloads(result: AssembledVideoResult, asVtt: Boolean) {
        val srtPath = result.srtFilePath ?: return
        viewModelScope.launch {
            val srtFile = File(srtPath)
            val srtText = withContext(Dispatchers.IO) {
                runCatching { srtFile.takeIf { it.exists() }?.readText(Charsets.UTF_8) }.getOrNull()
            }
            if (srtText.isNullOrBlank()) {
                _messages.tryEmit("Captions file not found")
                return@launch
            }
            val baseName = (result.srtDisplayName ?: srtFile.name)
                .removeSuffix(".srt")
                .removeSuffix(".vtt")
                .ifBlank { result.displayName.removeSuffix(".mp4") }
            val ext = if (asVtt) "vtt" else "srt"
            val outContent = if (asVtt) SubtitleGenerator.convertSrtToVtt(srtText) else srtText
            val outName = "$baseName.$ext"
            val mimeType = if (asVtt) "text/vtt" else "text/plain"
            val res = takeStorageManager.exportTextFileToDownloads(
                content = outContent,
                displayName = outName,
                mimeType = mimeType,
            )
            res.onSuccess {
                _messages.tryEmit("Saved \"$outName\" to Downloads/VideoCrew")
            }.onFailure { err ->
                _messages.tryEmit("Couldn't save captions: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun createShareCaptionsIntent(result: AssembledVideoResult, asVtt: Boolean): Intent? {
        val srtPath = result.srtFilePath ?: return null
        val srtFile = File(srtPath)
        val srtText = runCatching { srtFile.takeIf { it.exists() }?.readText(Charsets.UTF_8) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val baseName = (result.srtDisplayName ?: srtFile.name)
            .removeSuffix(".srt")
            .removeSuffix(".vtt")
            .ifBlank { result.displayName.removeSuffix(".mp4") }
        return if (asVtt) {
            takeStorageManager.createShareIntentForTextContent(
                content = SubtitleGenerator.convertSrtToVtt(srtText),
                fileName = "$baseName.vtt",
                mimeType = "text/plain",
            )
        } else {
            takeStorageManager.createShareIntentForFile(
                file = srtFile,
                displayName = "$baseName.srt",
                mimeType = "text/plain",
            )
        }
    }

    fun createShareVideoAndCaptionsBundleIntent(
        result: AssembledVideoResult,
        preferredVideoMediaStoreUri: String?,
    ): Intent? {
        val srtPath = result.srtFilePath ?: return null
        val srtFile = File(srtPath)
        if (!srtFile.exists()) return null
        val captionName = result.srtDisplayName ?: srtFile.name
        return takeStorageManager.createVideoAndCaptionsBundleShareIntent(
            videoFile = File(result.filePath),
            videoDisplayName = result.displayName,
            preferredVideoMediaStoreUri = preferredVideoMediaStoreUri,
            captionFile = srtFile,
            captionDisplayName = captionName,
        )
    }

    fun readPlainTranscript(result: AssembledVideoResult): String? {
        val srtPath = result.srtFilePath ?: return null
        val srtText = runCatching { File(srtPath).takeIf { it.exists() }?.readText(Charsets.UTF_8) }
            .getOrNull()
            ?: return null
        return SubtitleGenerator.extractPlainTranscriptFromSrt(srtText).takeIf { it.isNotBlank() }
    }

    fun notifyMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun dismissAssembledVideo() {
        _isAssemblyMinimized.value = false
        videoAssemblyCoordinator.acknowledgeTerminalState()
        _assemblyUiState.value = SceneAssemblyUiState.Idle
    }

    fun prepareNewAiStudioSession() {
        val preferredVoiceId = activeProject.value.defaultVoiceId
            ?.takeIf { it.isNotBlank() }
            ?: settings.value.defaultScriptVoiceId
        val defaultVoice = voiceRepository.resolveVoice(preferredVoiceId)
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
            val currentSettings = preferencesRepository.getSettings()
            if (!ProTrialPolicy.canAccessAiScripting(entitlement, currentSettings)) {
                openUpgradePaywall(PaywallSource.LOCKED_BUTTON)
                return@launch
            }
            val voice = voiceRepository.resolveVoice(voiceId, currentSettings.defaultScriptVoiceId)
            val tone = voice.effectiveTone
            val stableQuotaKey = "studio-${UUID.randomUUID()}"
            val startedAtMs = System.currentTimeMillis()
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
                sceneQuotaKey = stableQuotaKey,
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
                val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L)
                    .toInt()
                    .coerceAtLeast(1)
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
                val isTrialManagedRun = !entitlement.hasPaidPro &&
                    res.engineUsed == AiEngineUsed.MANAGED_CLOUD
                val serverQuota = res.quota
                val trialRunNumber = if (isTrialManagedRun) {
                    serverQuota?.trialRunNumber
                        ?: serverQuota?.effectiveTrialRunsUsed?.takeIf { it > 0 }
                        ?: (entitlement.quota.effectiveTrialRunsUsed + 1)
                            .coerceAtMost(ProTrialPolicy.MAX_TRIAL_RUNS)
                } else {
                    null
                }
                val showRun3Banner = ProTrialPolicy.shouldShowSoftUpgradeBanner(trialRunNumber)
                val showRun5Paywall = ProTrialPolicy.shouldShowFullPaywall(trialRunNumber)

                if (isTrialManagedRun && trialRunNumber != null) {
                    val remaining = serverQuota?.remaining
                        ?: (ProTrialPolicy.MAX_TRIAL_RUNS - trialRunNumber).coerceAtLeast(0)
                    analytics.logTrialRunUsed(
                        runNumber = trialRunNumber,
                        remaining = remaining,
                        action = AiScriptAction.GENERATE_FROM_IDEA.name,
                    )
                    analytics.logTrialTimeSavedShown(
                        runNumber = trialRunNumber,
                        elapsedSeconds = elapsedSec,
                        estimatedManualMinutes = TrialTimeSavedEstimator.estimateManualMinutes(shotCount),
                        shotCount = shotCount,
                    )
                    if (showRun5Paywall) {
                        analytics.logPaywallShown(PaywallSource.RUN_5)
                        playBillingManager.setLastPaywallSource(PaywallSource.RUN_5)
                    }
                }

                _aiStudioState.value = AiStudioUiState(
                    isGenerating = false,
                    generatedVpml = res.vpmlScript,
                    suggestedTitle = res.suggestedTitle,
                    engineUsed = res.engineUsed,
                    parsedShotCount = shotCount,
                    estimatedDurationSec = estSec,
                    note = res.note,
                    showUpgradePaywall = showRun5Paywall,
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
                    isTrialScriptSession = isTrialManagedRun,
                    lastGenerationElapsedSec = if (isTrialManagedRun) elapsedSec else null,
                    lastTrialRunNumber = trialRunNumber,
                    showRun3SoftBanner = showRun3Banner,
                    paywallSource = if (showRun5Paywall) PaywallSource.RUN_5 else PaywallSource.STUDIO_BAR,
                )
            }.onFailure { err ->
                val isQuotaErr = err is ManagedAiQuotaExceededException
                if (isQuotaErr) {
                    analytics.logPaywallShown(PaywallSource.LOCKED_BUTTON)
                    playBillingManager.setLastPaywallSource(PaywallSource.LOCKED_BUTTON)
                }
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "AI script generation failed",
                    showUpgradePaywall = isQuotaErr,
                    paywallSource = if (isQuotaErr) PaywallSource.LOCKED_BUTTON else _aiStudioState.value.paywallSource,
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
            val currentSettings = preferencesRepository.getSettings()
            val current = _aiStudioState.value
            if (!ProTrialPolicy.canAccessAiScripting(entitlement, currentSettings) &&
                !current.isTrialScriptSession
            ) {
                openUpgradePaywall(PaywallSource.LOCKED_BUTTON)
                return@launch
            }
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
                sceneQuotaKey = current.sceneQuotaKey.takeIf { it.isNotBlank() },
                voiceId = voice.id,
                voiceName = voice.name,
                voiceInstructions = voice.toCloudPromptInstructions(),
                isTrialFollowUp = !entitlement.hasPaidPro,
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
                val isQuotaErr = err is ManagedAiQuotaExceededException
                if (isQuotaErr) {
                    analytics.logPaywallShown(PaywallSource.LOCKED_BUTTON)
                    playBillingManager.setLastPaywallSource(PaywallSource.LOCKED_BUTTON)
                }
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "Hook generation failed",
                    showUpgradePaywall = isQuotaErr,
                )
            }
        }
    }

    /**
     * Generates 3 opening hook alternatives for the active script without consuming another
     * Pro trial run, so trial users can test and 1-tap apply hooks directly onto Shot 1.
     */
    fun generateHooksForActiveScript() {
        val current = _aiStudioState.value
        if (current.generatedVpml.isBlank() || current.isGenerating || current.isGeneratingInlineHooks) return
        viewModelScope.launch {
            val entitlement = entitlementRepository.getEntitlement()
            val currentSettings = preferencesRepository.getSettings()
            if (!ProTrialPolicy.canAccessAiScripting(entitlement, currentSettings) &&
                !current.isTrialScriptSession
            ) {
                openUpgradePaywall(PaywallSource.LOCKED_BUTTON)
                return@launch
            }
            val voice = voiceRepository.resolveVoice(current.selectedVoiceId, currentSettings.defaultScriptVoiceId)
            _aiStudioState.value = _aiStudioState.value.copy(
                isGeneratingInlineHooks = true,
                error = null,
            )
            val request = AiScriptRequest(
                action = AiScriptAction.GENERATE_HOOKS,
                topicOrTitle = current.suggestedTitle.ifBlank { current.editingExistingSceneTitle.orEmpty() },
                notesOrScript = current.generatedVpml,
                tone = voice.effectiveTone,
                targetWpm = currentSettings.targetWordsPerMinute,
                targetSecondsPerCut = currentSettings.targetSecondsPerCut,
                sceneQuotaKey = current.sceneQuotaKey.takeIf { it.isNotBlank() },
                voiceId = voice.id,
                voiceName = voice.name,
                voiceInstructions = voice.toCloudPromptInstructions(),
                isTrialFollowUp = current.isTrialScriptSession || !entitlement.hasPaidPro,
            )
            val result = aiScriptService.runAction(
                request = request,
                settings = currentSettings,
                entitlement = entitlement,
                onQuotaUpdated = { entitlementRepository.syncServerQuota(it) },
            )
            result.onSuccess { res ->
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGeneratingInlineHooks = false,
                    activeScriptHooks = res.hooks,
                )
            }.onFailure { err ->
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGeneratingInlineHooks = false,
                    error = err.localizedMessage ?: "Hook generation failed",
                )
            }
        }
    }

    fun applyHookToActiveScriptShotOne(hookText: String) {
        val current = _aiStudioState.value
        val trimmed = hookText.trim()
        if (trimmed.isBlank() || current.generatedVpml.isBlank()) return
        val updatedVpml = replaceShotOneSpokenHook(current.generatedVpml, trimmed)
        val currentSettings = settings.value
        val (shotCount, estSec) = inspectVpmlStats(updatedVpml, currentSettings)
        val baseHistory = if (current.revisionHistory.isEmpty()) {
            listOf(current.generatedVpml)
        } else {
            current.revisionHistory.take((current.revisionIndex + 1).coerceAtLeast(1))
        }
        val updatedHistory = (baseHistory + updatedVpml).takeLast(12)
        _aiStudioState.value = current.copy(
            generatedVpml = updatedVpml,
            parsedShotCount = shotCount,
            estimatedDurationSec = estSec,
            revisionHistory = updatedHistory,
            revisionIndex = updatedHistory.lastIndex,
            lastEditedShotIds = setOf("1"),
            activeScriptHooks = emptyList(),
        )
    }

    fun dismissRun3SoftBanner() {
        _aiStudioState.value = _aiStudioState.value.copy(showRun3SoftBanner = false)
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
            val currentSettings = preferencesRepository.getSettings()
            if (!ProTrialPolicy.canAccessAiScripting(entitlement, currentSettings) &&
                !current.isTrialScriptSession
            ) {
                openUpgradePaywall(PaywallSource.LOCKED_BUTTON)
                return@launch
            }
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
                isTrialFollowUp = current.isTrialScriptSession || !entitlement.hasPaidPro,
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
                val isQuotaErr = err is ManagedAiQuotaExceededException
                if (isQuotaErr) {
                    analytics.logPaywallShown(PaywallSource.LOCKED_BUTTON)
                    playBillingManager.setLastPaywallSource(PaywallSource.LOCKED_BUTTON)
                }
                _aiStudioState.value = _aiStudioState.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "AI edit failed",
                    showUpgradePaywall = isQuotaErr,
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

    fun openUpgradePaywall(source: PaywallSource = PaywallSource.STUDIO_BAR) {
        playBillingManager.clearTransientMessages()
        playBillingManager.setLastPaywallSource(source)
        analytics.logPaywallShown(source)
        _aiStudioState.value = _aiStudioState.value.copy(
            showUpgradePaywall = true,
            paywallSource = source,
        )
    }

    fun dismissUpgradePaywall() {
        _aiStudioState.value = _aiStudioState.value.copy(showUpgradePaywall = false)
    }

    fun openScriptingPaywall(source: PaywallSource = PaywallSource.LOCKED_BUTTON) {
        playBillingManager.clearTransientMessages()
        playBillingManager.setLastPaywallSource(source)
        analytics.logPaywallShown(source)
        _scriptingPaywallSource.value = source
        _showScriptingPaywall.value = true
    }

    fun dismissScriptingPaywall() {
        _showScriptingPaywall.value = false
    }

    fun launchStudioPurchase(
        activity: Activity,
        offer: PlanOffer,
        source: PaywallSource? = null,
    ) {
        val resolvedSource = source
            ?: if (_aiStudioState.value.showUpgradePaywall) {
                _aiStudioState.value.paywallSource
            } else {
                _scriptingPaywallSource.value
            }
        playBillingManager.setLastPaywallSource(resolvedSource)
        analytics.logUpgradeStarted(offer.productId, resolvedSource)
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
            val currentSettings = preferencesRepository.getSettings()
            if (!ProTrialPolicy.canAccessAiScripting(entitlement, currentSettings)) {
                openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
                return@launch
            }
            _isEditorAiBusy.value = true
            try {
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
                    isTrialFollowUp = !entitlement.hasPaidPro,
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
                        openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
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
            val currentSettings = preferencesRepository.getSettings()
            if (!ProTrialPolicy.canAccessAiScripting(entitlement, currentSettings)) {
                openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
                return@launch
            }
            _isEditorAiBusy.value = true
            try {
                val voice = voiceRepository.resolveVoice(voiceId, currentSettings.defaultScriptVoiceId)
                val currentWords = ScriptMarkupParser.parse(currentScript).spokenScript
                    .trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }
                val currentEstSec = currentSettings.estimatedDurationSeconds(currentWords).roundToInt()
                val tightenTargetSec = (currentEstSec * 0.72f).roundToInt().coerceIn(15, 180)
                val isFollowUp = !entitlement.hasPaidPro && ProTrialPolicy.isFollowUpAction(action)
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
                    isTrialFollowUp = isFollowUp,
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
                    if (!entitlement.hasPaidPro &&
                        res.engineUsed == AiEngineUsed.MANAGED_CLOUD &&
                        ProTrialPolicy.isNewScriptRunAction(action)
                    ) {
                        val runNum = res.quota?.trialRunNumber ?: res.quota?.effectiveTrialRunsUsed
                        if (runNum != null && runNum > 0) {
                            val rem = res.quota?.remaining
                                ?: (ProTrialPolicy.MAX_TRIAL_RUNS - runNum).coerceAtLeast(0)
                            analytics.logTrialRunUsed(runNum, rem, action.name)
                            if (ProTrialPolicy.shouldShowFullPaywall(runNum)) {
                                openScriptingPaywall(PaywallSource.RUN_5)
                            }
                        }
                    }
                    val engineNote = res.note ?: "Enhanced with ${res.engineUsed.displayLabel}"
                    _messages.tryEmit(engineNote)
                }.onFailure { err ->
                    if (err is ManagedAiQuotaExceededException) {
                        openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
                    }
                    _messages.tryEmit(err.localizedMessage ?: "AI enhancement failed")
                }
            } finally {
                _isEditorAiBusy.value = false
            }
        }
    }

    private fun replaceShotOneSpokenHook(vpml: String, newHookText: String): String {
        val shotRegex = Regex("""(<shot\b[^>]*>)([\s\S]*?)(</shot>)""", RegexOption.IGNORE_CASE)
        val firstMatch = shotRegex.find(vpml) ?: return "$newHookText\n\n$vpml"
        val openTag = firstMatch.groupValues[1]
        val innerBody = firstMatch.groupValues[2]
        val closeTag = firstMatch.groupValues[3]
        val keptTags = innerBody.lines().filter { line ->
            val t = line.trim()
            t.startsWith("<") && t.endsWith(">")
        }
        val startTags = keptTags.filter { !it.trim().startsWith("<hold", ignoreCase = true) && !it.contains("role=\"exit\"", ignoreCase = true) }
        val endTags = keptTags.filterNot { it in startTags }
        val rebuiltInner = buildString {
            appendLine()
            startTags.forEach { appendLine("  ${it.trim()}") }
            appendLine("  $newHookText")
            endTags.forEach { appendLine("  ${it.trim()}") }
        }
        return vpml.replaceRange(firstMatch.range, "$openTag$rebuiltInner$closeTag")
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

    fun openGoogleDriveSheet() {
        val currentSettings = settings.value
        val hasDrivePro = ProTrialPolicy.canAccessGoogleDriveSync(
            entitlement = billingState.value.entitlement,
            settings = currentSettings,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
        if (!hasDrivePro) {
            openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
            return
        }
        val configuredFolder = currentSettings.driveFolderName
            .ifBlank { TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME }
        _googleDriveUiState.value = _googleDriveUiState.value.copy(
            isSheetOpen = true,
            folderName = configuredFolder,
            errorMessage = null,
            statusMessage = null,
            isConfigurationError = false,
        )
        if (currentSettings.driveConnected || !cachedDriveAccessToken.isNullOrBlank()) {
            startGoogleDriveScan(folderNameOverride = configuredFolder)
        }
    }

    fun dismissGoogleDriveSheet() {
        _googleDriveUiState.value = _googleDriveUiState.value.copy(
            isSheetOpen = false,
            pendingConsentIntentSender = null,
        )
    }

    fun consumePendingDriveConsent() {
        _googleDriveUiState.value = _googleDriveUiState.value.copy(
            pendingConsentIntentSender = null,
        )
    }

    fun startGoogleDriveScan(
        folderNameOverride: String? = null,
        preferredFolderIdOverride: String? = null,
    ) {
        driveSyncJob?.cancel()
        driveSyncJob = viewModelScope.launch {
            val currentSettings = preferencesRepository.getSettings()
            val targetFolderName = (folderNameOverride ?: currentSettings.driveFolderName)
                .trim()
                .ifBlank { TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME }
            if (!targetFolderName.equals(currentSettings.driveFolderName, ignoreCase = true)) {
                preferencesRepository.updateDriveFolderName(targetFolderName)
            }

            _googleDriveUiState.value = _googleDriveUiState.value.copy(
                isSheetOpen = true,
                phase = GoogleDriveSyncPhase.AUTHORIZING,
                folderName = targetFolderName,
                errorMessage = null,
                statusMessage = "Connecting to Google Drive…",
                isConfigurationError = false,
            )

            val token = cachedDriveAccessToken?.takeIf { it.isNotBlank() } ?: run {
                when (val auth = googleDriveAuthProvider.requestAuthorization()) {
                    is DriveAuthResult.Authorized -> auth.accessToken
                    is DriveAuthResult.NeedsUserConsent -> {
                        _googleDriveUiState.value = _googleDriveUiState.value.copy(
                            phase = GoogleDriveSyncPhase.AUTHORIZING,
                            pendingConsentIntentSender = auth.intentSender,
                            statusMessage = "Approve read-only Google Drive access…",
                        )
                        return@launch
                    }
                    is DriveAuthResult.Error -> {
                        _googleDriveUiState.value = _googleDriveUiState.value.copy(
                            phase = GoogleDriveSyncPhase.ERROR,
                            errorMessage = auth.message,
                            isConfigurationError = auth.isConfigurationIssue,
                            statusMessage = null,
                        )
                        return@launch
                    }
                }
            }

            cachedDriveAccessToken = token
            scanDriveWithToken(
                accessToken = token,
                folderName = targetFolderName,
                preferredFolderId = preferredFolderIdOverride
                    ?: currentSettings.driveFolderId.takeIf { it.isNotBlank() },
                allowTokenRetry = true,
            )
        }
    }

    fun onGoogleDriveConsentResult(resultCode: Int, data: Intent?) {
        when (val result = googleDriveAuthProvider.parseConsentResult(resultCode, data)) {
            is DriveAuthResult.Authorized -> {
                cachedDriveAccessToken = result.accessToken
                val targetFolderName = _googleDriveUiState.value.folderName
                    .ifBlank { TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME }
                driveSyncJob?.cancel()
                driveSyncJob = viewModelScope.launch {
                    val prefId = preferencesRepository.getSettings().driveFolderId
                        .takeIf { it.isNotBlank() }
                    scanDriveWithToken(
                        accessToken = result.accessToken,
                        folderName = targetFolderName,
                        preferredFolderId = prefId,
                        allowTokenRetry = false,
                    )
                }
            }
            is DriveAuthResult.NeedsUserConsent -> {
                _googleDriveUiState.value = _googleDriveUiState.value.copy(
                    phase = GoogleDriveSyncPhase.AUTHORIZING,
                    pendingConsentIntentSender = result.intentSender,
                )
            }
            is DriveAuthResult.Error -> {
                _googleDriveUiState.value = _googleDriveUiState.value.copy(
                    phase = GoogleDriveSyncPhase.ERROR,
                    errorMessage = result.message,
                    isConfigurationError = result.isConfigurationIssue,
                    statusMessage = null,
                )
            }
        }
    }

    fun selectDriveFolder(folder: DriveFolder) {
        val token = cachedDriveAccessToken
        if (token.isNullOrBlank()) {
            startGoogleDriveScan(
                folderNameOverride = folder.name,
                preferredFolderIdOverride = folder.id,
            )
            return
        }
        driveSyncJob?.cancel()
        driveSyncJob = viewModelScope.launch {
            preferencesRepository.updateDriveConnection(
                connected = true,
                folderId = folder.id,
                folderName = folder.name,
            )
            scanDriveWithToken(
                accessToken = token,
                folderName = folder.name,
                preferredFolderId = folder.id,
                allowTokenRetry = true,
            )
        }
    }

    fun toggleDriveFileSelection(fileId: String) {
        val current = _googleDriveUiState.value.selectedFileIds
        val updated = if (fileId in current) current - fileId else current + fileId
        _googleDriveUiState.value = _googleDriveUiState.value.copy(selectedFileIds = updated)
    }

    fun selectProject(projectId: String) {
        val canUseProjects = ProTrialPolicy.canAccessProjects(
            entitlement = billingState.value.entitlement,
            settings = settings.value,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
        if (!canUseProjects && projectId != VideoProject.DEFAULT_PROJECT_ID) {
            openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
            return
        }
        val resolved = projectRepository.resolveProject(projectId)
        viewModelScope.launch {
            preferencesRepository.updateActiveProjectId(resolved.id)
        }
    }

    fun createProject(
        name: String,
        category: String = "",
        accentColorHex: String? = null,
        driveFolderName: String? = null,
        defaultVoiceId: String? = null,
        defaultIntroId: String? = null,
        defaultOutroId: String? = null,
        defaultMusicId: String? = null,
    ) {
        val canUseProjects = ProTrialPolicy.canAccessProjects(
            entitlement = billingState.value.entitlement,
            settings = settings.value,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
        if (!canUseProjects) {
            openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
            return
        }
        viewModelScope.launch {
            val created = projectRepository.createProject(
                name = name,
                category = category,
                accentColorHex = accentColorHex,
                driveFolderName = driveFolderName,
                defaultVoiceId = defaultVoiceId,
                defaultIntroId = defaultIntroId,
                defaultOutroId = defaultOutroId,
                defaultMusicId = defaultMusicId,
            )
            preferencesRepository.updateActiveProjectId(created.id)
            _messages.tryEmit("Created project \"${created.name}\"")
        }
    }

    fun updateProject(updated: VideoProject) {
        val canUseProjects = ProTrialPolicy.canAccessProjects(
            entitlement = billingState.value.entitlement,
            settings = settings.value,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
        if (!canUseProjects) {
            openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
            return
        }
        viewModelScope.launch {
            val saved = projectRepository.updateProject(updated)
            _messages.tryEmit("Saved \"${saved.name}\"")
        }
    }

    fun deleteProject(projectId: String, deleteScenes: Boolean = false) {
        if (projectId == VideoProject.DEFAULT_PROJECT_ID) return
        viewModelScope.launch {
            val existing = projects.value.firstOrNull { it.id == projectId }
            if (deleteScenes) {
                sceneRepository.deleteScenesForProject(projectId)
            } else {
                sceneRepository.reassignProjectScenes(
                    fromProjectId = projectId,
                    toProjectId = VideoProject.DEFAULT_PROJECT_ID,
                )
            }
            projectRepository.deleteProject(projectId)
            if (settings.value.activeProjectId == projectId) {
                preferencesRepository.updateActiveProjectId(VideoProject.DEFAULT_PROJECT_ID)
            }
            val label = existing?.name ?: "Project"
            _messages.tryEmit(
                if (deleteScenes) {
                    "Deleted \"$label\" and its scenes"
                } else {
                    "Deleted \"$label\" (scenes moved to ${VideoProject.DEFAULT_PROJECT_NAME})"
                },
            )
        }
    }

    fun moveScenesToProject(sceneIds: List<String>, targetProjectId: String) {
        val canUseProjects = ProTrialPolicy.canAccessProjects(
            entitlement = billingState.value.entitlement,
            settings = settings.value,
            isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
        )
        if (!canUseProjects && targetProjectId != VideoProject.DEFAULT_PROJECT_ID) {
            openScriptingPaywall(PaywallSource.LOCKED_BUTTON)
            return
        }
        val target = projectRepository.resolveProject(targetProjectId)
        viewModelScope.launch {
            sceneRepository.moveScenesToProject(sceneIds, target.id)
            val countLabel = if (sceneIds.size == 1) "Scene" else "${sceneIds.size} shots"
            _messages.tryEmit("Moved $countLabel to \"${target.name}\"")
        }
    }

    fun setDriveProjectFilter(projectFolderName: String?) {
        val cleaned = projectFolderName?.trim()?.takeIf { it.isNotBlank() }
        val state = _googleDriveUiState.value
        val filteredCandidates = if (cleaned == null) {
            state.candidates
        } else {
            state.candidates.filter {
                it.file.projectFolderName.equals(cleaned, ignoreCase = true)
            }
        }
        val preselected = filteredCandidates
            .filter { it.status != DriveSyncItemStatus.IMPORTED }
            .map { it.file.id }
            .toSet()
        _googleDriveUiState.value = state.copy(
            projectFilterName = cleaned,
            selectedFileIds = preselected,
        )
    }

    fun openProjectDriveSync(project: VideoProject) {
        val filterName = if (project.isDefaultProject) {
            null
        } else {
            project.driveFolderName?.takeIf { it.isNotBlank() } ?: project.name
        }
        _googleDriveUiState.value = _googleDriveUiState.value.copy(
            projectFilterName = filterName,
        )
        openGoogleDriveSheet()
    }

    fun selectNewAndUpdatedDriveFiles() {
        val ids = _googleDriveUiState.value.visibleCandidates
            .filter { it.status != DriveSyncItemStatus.IMPORTED }
            .map { it.file.id }
            .toSet()
        _googleDriveUiState.value = _googleDriveUiState.value.copy(selectedFileIds = ids)
    }

    fun selectAllDriveFiles() {
        val ids = _googleDriveUiState.value.visibleCandidates.map { it.file.id }.toSet()
        _googleDriveUiState.value = _googleDriveUiState.value.copy(selectedFileIds = ids)
    }

    fun clearDriveFileSelection() {
        _googleDriveUiState.value = _googleDriveUiState.value.copy(selectedFileIds = emptySet())
    }

    fun importSelectedDriveFiles() {
        val state = _googleDriveUiState.value
        val selectedFiles = state.visibleCandidates
            .filter { it.file.id in state.selectedFileIds }
            .map { it.file }
        if (selectedFiles.isEmpty()) {
            _messages.tryEmit("Select at least one script to import")
            return
        }
        val token = cachedDriveAccessToken
        if (token.isNullOrBlank()) {
            startGoogleDriveScan(folderNameOverride = state.folderName)
            return
        }

        driveSyncJob?.cancel()
        driveSyncJob = viewModelScope.launch {
            _googleDriveUiState.value = _googleDriveUiState.value.copy(
                phase = GoogleDriveSyncPhase.IMPORTING,
                statusMessage = "Downloading ${selectedFiles.size} " +
                    if (selectedFiles.size == 1) "script…" else "scripts…",
                errorMessage = null,
            )

            try {
                val batch = googleDriveScriptImporter.downloadAndParseFiles(
                    accessToken = token,
                    files = selectedFiles,
                )
                if (batch.drafts.isEmpty()) {
                    val failureDetail = batch.failedFiles.firstOrNull()?.second
                    _googleDriveUiState.value = _googleDriveUiState.value.copy(
                        phase = GoogleDriveSyncPhase.READY,
                        statusMessage = null,
                        errorMessage = failureDetail
                            ?: "No readable script content was found in the selected files.",
                    )
                    return@launch
                }

                // Resolve 1st-level Drive project subfolders into local VideoCrew Projects
                val canUseProjects = ProTrialPolicy.canAccessProjects(
                    entitlement = billingState.value.entitlement,
                    settings = settings.value,
                    isDebugBuild = BuildConfig.ALLOW_PRO_PREVIEW,
                )
                val activeProjectId = activeProject.value.id
                val fileById = selectedFiles.associateBy { it.id }
                val resolvedProjectIdByFolderKey = mutableMapOf<String, VideoProject>()
                val touchedProjects = linkedSetOf<VideoProject>()

                val taggedDrafts = batch.drafts.map { draft ->
                    val sourceFile = draft.driveFileId?.let { fileById[it] }
                    val folderName = sourceFile?.projectFolderName?.takeIf { it.isNotBlank() }
                    val targetProjectId = if (canUseProjects && folderName != null) {
                        val cacheKey = sourceFile.projectFolderId?.takeIf { it.isNotBlank() }
                            ?: folderName.lowercase()
                        val project = resolvedProjectIdByFolderKey.getOrPut(cacheKey) {
                            projectRepository.findOrCreateDriveProject(
                                driveFolderId = sourceFile.projectFolderId,
                                driveFolderName = folderName,
                            )
                        }
                        touchedProjects.add(project)
                        project.id
                    } else {
                        activeProjectId
                    }
                    draft.copy(projectId = targetProjectId)
                }

                val summary = sceneRepository.upsertDriveImportedScenes(
                    drafts = taggedDrafts,
                    fallbackProjectId = activeProjectId,
                )
                preferencesRepository.updateDriveLastSync(System.currentTimeMillis())

                // If all imported scripts came from a single Drive project subfolder, switch to it
                if (canUseProjects && touchedProjects.size == 1) {
                    preferencesRepository.updateActiveProjectId(touchedProjects.first().id)
                }

                // Recompute sync statuses against the newly updated local scenes
                val latestScenesByDriveId = sceneRepository.scenes.value
                    .filter { !it.driveFileId.isNullOrBlank() }
                    .groupBy { it.driveFileId!! }
                val refreshedCandidates = _googleDriveUiState.value.candidates.map { candidate ->
                    val matched = latestScenesByDriveId[candidate.file.id].orEmpty()
                    candidate.copy(
                        status = com.uppergrades.videoprodpro.domain.GoogleDriveScriptImporter
                            .computeSyncStatus(candidate.file, matched),
                        existingSceneCount = matched.size,
                    )
                }

                val projectSuffix = when (touchedProjects.size) {
                    0 -> ""
                    1 -> " into ${touchedProjects.first().name}"
                    else -> " across ${touchedProjects.size} projects"
                }
                val summaryMessage = buildString {
                    when {
                        summary.addedScenesCount > 0 && summary.updatedScenesCount > 0 ->
                            append("Imported ${summary.addedScenesCount} new and updated ${summary.updatedScenesCount}$projectSuffix")
                        summary.addedScenesCount > 0 ->
                            append(
                                "Imported ${summary.addedScenesCount} " +
                                    if (summary.addedScenesCount == 1) "scene" else "scenes" +
                                    projectSuffix,
                            )
                        summary.updatedScenesCount > 0 ->
                            append(
                                "Updated ${summary.updatedScenesCount} " +
                                    if (summary.updatedScenesCount == 1) "scene" else "scenes" +
                                    projectSuffix,
                            )
                    }
                    if (batch.failedFiles.isNotEmpty()) {
                        append(" (${batch.failedFiles.size} failed)")
                    }
                }

                _googleDriveUiState.value = _googleDriveUiState.value.copy(
                    isSheetOpen = false,
                    phase = GoogleDriveSyncPhase.READY,
                    candidates = refreshedCandidates,
                    selectedFileIds = refreshedCandidates
                        .filter { it.status != DriveSyncItemStatus.IMPORTED }
                        .map { it.file.id }
                        .toSet(),
                    statusMessage = null,
                    errorMessage = null,
                )
                if (summaryMessage.isNotBlank()) {
                    _messages.tryEmit(summaryMessage)
                }
            } catch (err: DriveApiException) {
                if (err.statusCode == 401) {
                    googleDriveAuthProvider.clearCachedToken(token)
                    cachedDriveAccessToken = null
                    startGoogleDriveScan(folderNameOverride = state.folderName)
                } else {
                    _googleDriveUiState.value = _googleDriveUiState.value.copy(
                        phase = GoogleDriveSyncPhase.ERROR,
                        errorMessage = err.message,
                        statusMessage = null,
                    )
                }
            } catch (err: Exception) {
                if (err is CancellationException) throw err
                _googleDriveUiState.value = _googleDriveUiState.value.copy(
                    phase = GoogleDriveSyncPhase.ERROR,
                    errorMessage = err.localizedMessage ?: "Failed to import scripts from Google Drive.",
                    statusMessage = null,
                )
            }
        }
    }

    fun disconnectGoogleDrive() {
        driveSyncJob?.cancel()
        val oldToken = cachedDriveAccessToken
        cachedDriveAccessToken = null
        viewModelScope.launch {
            if (!oldToken.isNullOrBlank()) {
                googleDriveAuthProvider.clearCachedToken(oldToken)
            }
            preferencesRepository.clearDriveConnection()
            _googleDriveUiState.value = GoogleDriveUiState(
                isSheetOpen = _googleDriveUiState.value.isSheetOpen,
                folderName = preferencesRepository.getSettings().driveFolderName,
            )
            _messages.tryEmit("Disconnected Google Drive")
        }
    }

    private suspend fun scanDriveWithToken(
        accessToken: String,
        folderName: String,
        preferredFolderId: String?,
        allowTokenRetry: Boolean,
    ) {
        _googleDriveUiState.value = _googleDriveUiState.value.copy(
            phase = GoogleDriveSyncPhase.SCANNING,
            statusMessage = "Looking for \"$folderName\" folder and project subfolders…",
            errorMessage = null,
            isConfigurationError = false,
        )

        try {
            val scanResult = googleDriveScriptImporter.discoverAndScan(
                accessToken = accessToken,
                folderName = folderName,
                preferredFolderId = preferredFolderId,
                existingScenes = sceneRepository.scenes.value,
            )
            if (scanResult == null) {
                preferencesRepository.updateDriveConnection(
                    connected = true,
                    folderId = "",
                    folderName = folderName,
                )
                _googleDriveUiState.value = _googleDriveUiState.value.copy(
                    phase = GoogleDriveSyncPhase.FOLDER_NOT_FOUND,
                    activeFolder = null,
                    matchingFolders = emptyList(),
                    detectedProjectFolders = emptyList(),
                    projectFilterName = null,
                    candidates = emptyList(),
                    selectedFileIds = emptySet(),
                    scannedSubfolderCount = 0,
                    statusMessage = null,
                    errorMessage = null,
                )
                return
            }

            preferencesRepository.updateDriveConnection(
                connected = true,
                folderId = scanResult.folder.id,
                folderName = scanResult.folder.name,
            )
            val existingFilter = _googleDriveUiState.value.projectFilterName
            val validFilter = existingFilter?.takeIf { filter ->
                scanResult.detectedProjectFolders.any { it.name.equals(filter, ignoreCase = true) }
            }
            val visible = if (validFilter == null) {
                scanResult.candidates
            } else {
                scanResult.candidates.filter {
                    it.file.projectFolderName.equals(validFilter, ignoreCase = true)
                }
            }
            val preselected = visible
                .filter { it.status != DriveSyncItemStatus.IMPORTED }
                .map { it.file.id }
                .toSet()

            _googleDriveUiState.value = _googleDriveUiState.value.copy(
                phase = GoogleDriveSyncPhase.READY,
                folderName = scanResult.folder.name,
                activeFolder = scanResult.folder,
                matchingFolders = scanResult.matchingFolders,
                detectedProjectFolders = scanResult.detectedProjectFolders,
                projectFilterName = validFilter,
                candidates = scanResult.candidates,
                selectedFileIds = preselected,
                scannedSubfolderCount = scanResult.scannedSubfolderCount,
                statusMessage = null,
                errorMessage = null,
            )
        } catch (err: DriveApiException) {
            if (err.statusCode == 401 && allowTokenRetry) {
                googleDriveAuthProvider.clearCachedToken(accessToken)
                cachedDriveAccessToken = null
                when (val refreshed = googleDriveAuthProvider.requestAuthorization()) {
                    is DriveAuthResult.Authorized -> {
                        cachedDriveAccessToken = refreshed.accessToken
                        scanDriveWithToken(
                            accessToken = refreshed.accessToken,
                            folderName = folderName,
                            preferredFolderId = preferredFolderId,
                            allowTokenRetry = false,
                        )
                    }
                    is DriveAuthResult.NeedsUserConsent -> {
                        _googleDriveUiState.value = _googleDriveUiState.value.copy(
                            phase = GoogleDriveSyncPhase.AUTHORIZING,
                            pendingConsentIntentSender = refreshed.intentSender,
                            statusMessage = "Approve read-only Google Drive access…",
                        )
                    }
                    is DriveAuthResult.Error -> {
                        _googleDriveUiState.value = _googleDriveUiState.value.copy(
                            phase = GoogleDriveSyncPhase.ERROR,
                            errorMessage = refreshed.message,
                            isConfigurationError = refreshed.isConfigurationIssue,
                            statusMessage = null,
                        )
                    }
                }
            } else {
                _googleDriveUiState.value = _googleDriveUiState.value.copy(
                    phase = GoogleDriveSyncPhase.ERROR,
                    errorMessage = err.message,
                    statusMessage = null,
                )
            }
        } catch (err: Exception) {
            if (err is CancellationException) throw err
            _googleDriveUiState.value = _googleDriveUiState.value.copy(
                phase = GoogleDriveSyncPhase.ERROR,
                errorMessage = err.localizedMessage ?: "Unable to scan Google Drive folder.",
                statusMessage = null,
            )
        }
    }

    override fun onCleared() {
        driveSyncJob?.cancel()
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
