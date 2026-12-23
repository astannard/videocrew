package com.uppergrades.videoprodpro.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.uppergrades.videoprodpro.MainActivity
import com.uppergrades.videoprodpro.R
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.data.AssembledVideoRecord
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.data.PreferencesRepository
import com.uppergrades.videoprodpro.data.SceneRepository
import com.uppergrades.videoprodpro.domain.CaptionPosition
import com.uppergrades.videoprodpro.domain.CaptionStyle
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.RenderTimeEstimator
import com.uppergrades.videoprodpro.domain.RenderWorkMeter
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Complete immutable request handed to [VideoAssemblyCoordinator] for background-safe assembly. */
data class VideoAssemblyRequest(
    val sceneGroupTitle: String,
    val sceneIds: List<String>,
    val clips: List<AssemblyInputClip>,
    val outputFile: File,
    val autoCropSilence: Boolean,
    val cutTightness: CutTightness,
    val colorGrade: VideoColorGrade,
    val matchColorAcrossShots: Boolean,
    val introClip: IntroClip?,
    val outroClip: OutroClip?,
    val musicTrack: MusicTrack?,
    val musicVolume: Float,
    val matchAudioLoudness: Boolean,
    val windFilterEnabled: Boolean,
    val voiceIsolationEnabled: Boolean = false,
    val quietLeadInEnabled: Boolean = true,
    val burnCaptions: Boolean,
    val captionStyle: CaptionStyle = CaptionStyle.BOLD_POP,
    val captionPosition: CaptionPosition = CaptionPosition.SOCIAL_SAFE,
    val hookTitle: HookTitleConfig,
    val exportSrt: Boolean,
    val hasStudioPolishPro: Boolean,
)

/** Application-scoped state for an active or recently finished background video assembly. */
sealed interface BackgroundAssemblyState {
    data object Idle : BackgroundAssemblyState

    data class Running(
        val sceneTitle: String,
        val stage: String,
        val progressFraction: Float,
        /** Estimated time left, or null before an estimate exists. */
        val estimatedRemainingMs: Long? = null,
        /** Estimated length of the whole export when it started. */
        val estimatedTotalMs: Long? = null,
    ) : BackgroundAssemblyState

    data class Completed(
        val result: AssembledVideoResult,
        val sceneIds: List<String>,
        val fileSizeBytes: Long,
        val showMilestoneProNudge: Boolean,
        val completedExportNumber: Int,
    ) : BackgroundAssemblyState

    data class Failed(
        val sceneTitle: String,
        val message: String,
    ) : BackgroundAssemblyState

    data object Cancelled : BackgroundAssemblyState
}

/**
 * Application-scoped assembly coordinator that survives Activity pauses, screen sleep, and
 * ViewModel recreation. Pairs with [VideoAssemblyService] (foreground `mediaProcessing` service +
 * partial WakeLock) so video assembly continues reliably with the phone locked or in another app.
 */
class VideoAssemblyCoordinator(
    private val application: Application,
    private val sceneVideoAssembler: SceneVideoAssembler,
    private val sceneRepository: SceneRepository,
    private val preferencesRepository: PreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<BackgroundAssemblyState>(BackgroundAssemblyState.Idle)
    val state: StateFlow<BackgroundAssemblyState> = _state.asStateFlow()

    private var activeJob: Job? = null

    private val speedPrefs by lazy {
        application.getSharedPreferences("render_time_estimator", Context.MODE_PRIVATE)
    }

    private fun msPerUnit(): Double =
        speedPrefs.getFloat(KEY_MS_PER_UNIT, RenderTimeEstimator.DEFAULT_MS_PER_UNIT.toFloat()).toDouble()

    private fun learnMsPerUnit(units: Double, actualMs: Long) {
        val next = RenderTimeEstimator.updatedMsPerUnit(msPerUnit(), units, actualMs)
        speedPrefs.edit().putFloat(KEY_MS_PER_UNIT, next.toFloat()).apply()
    }

    /** Source length and the options that cost the most time. */
    private fun estimateInputsFor(request: VideoAssemblyRequest): RenderTimeEstimator.Inputs {
        fun durationSec(file: File): Double = runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.absolutePath)
                (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000.0
            } finally {
                r.release()
            }
        }.getOrDefault(0.0)
        val clipsSec = request.clips.sumOf { durationSec(it.file) }
        val introSec = request.introClip?.let { if (it.durationMs > 0) it.durationMs / 1000.0 else durationSec(File(it.filePath)) } ?: 0.0
        val outroSec = request.outroClip?.let { if (it.durationMs > 0) it.durationMs / 1000.0 else durationSec(File(it.filePath)) } ?: 0.0
        val hook = request.hookTitle
        return RenderTimeEstimator.Inputs(
            videoSec = clipsSec + introSec + outroSec,
            // Same window the export mats: walk-out titles can stay up for the whole first shot.
            hookTitleSec = if (hook.enabled) {
                val firstClipMs = request.clips.firstOrNull()?.let { (durationSec(it.file) * 1000).toLong() }
                hook.resolveEffectiveDurationMs(firstClipMs) / 1000.0 + 0.2
            } else {
                0.0
            },
            hookBehindPerson = hook.enabled && hook.placeBehindPerson,
            burnCaptions = request.burnCaptions,
            audioPolish = request.voiceIsolationEnabled || request.windFilterEnabled,
        )
    }

    fun startAssembly(request: VideoAssemblyRequest) {
        activeJob?.cancel()
        val totalClips = request.clips.size +
            (if (request.introClip != null) 1 else 0) +
            (if (request.outroClip != null) 1 else 0)
        val startedAt = SystemClock.elapsedRealtime()
        _state.value = BackgroundAssemblyState.Running(
            sceneTitle = request.sceneGroupTitle,
            stage = "Preparing $totalClips ${if (totalClips == 1) "clip" else "clips"}…",
            progressFraction = 0.02f,
        )

        // Elevate process via mediaProcessing Foreground Service + WakeLock so sleep won't kill it
        VideoAssemblyService.start(application)

        activeJob = scope.launch {
            // Reading clip lengths touches the files, so do it off the main thread.
            val estimateInputs = withContext(Dispatchers.IO) { estimateInputsFor(request) }
            val units = RenderTimeEstimator.workUnits(estimateInputs)
            val plannedTotalMs = RenderTimeEstimator.estimateTotalMs(estimateInputs, msPerUnit())
            val hookShare = RenderTimeEstimator.hookShare(estimateInputs)
            RenderWorkMeter.reset()
            (_state.value as? BackgroundAssemblyState.Running)?.let {
                _state.value = it.copy(estimatedRemainingMs = plannedTotalMs, estimatedTotalMs = plannedTotalMs)
            }
            try {
                val result = sceneVideoAssembler.assembleScene(
                    sceneTitle = request.sceneGroupTitle,
                    clips = request.clips,
                    outputFile = request.outputFile,
                    autoCropSilence = request.autoCropSilence,
                    cutTightness = request.cutTightness,
                    colorGrade = request.colorGrade,
                    matchColorAcrossShots = request.matchColorAcrossShots,
                    introClip = request.introClip,
                    outroClip = request.outroClip,
                    musicTrack = request.musicTrack,
                    musicVolume = request.musicVolume,
                    matchAudioLoudness = request.matchAudioLoudness,
                    windFilterEnabled = request.windFilterEnabled,
                    voiceIsolationEnabled = request.voiceIsolationEnabled,
                    quietLeadInEnabled = request.quietLeadInEnabled,
                    burnCaptions = request.burnCaptions,
                    captionStyle = request.captionStyle,
                    captionPosition = request.captionPosition,
                    hookTitle = request.hookTitle,
                    exportSrt = request.exportSrt,
                    onProgress = { p ->
                        val fraction = p.progressFraction.coerceIn(0f, 1f)
                        _state.value = BackgroundAssemblyState.Running(
                            sceneTitle = request.sceneGroupTitle,
                            stage = p.stage,
                            progressFraction = fraction,
                            estimatedRemainingMs = RenderTimeEstimator.remainingMs(
                                plannedTotalMs = plannedTotalMs,
                                elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                                workProgress = RenderTimeEstimator.workProgress(
                                    timelineProgress = fraction,
                                    hookFraction = RenderWorkMeter.hookFraction,
                                    hookShare = hookShare,
                                ),
                            ),
                            estimatedTotalMs = plannedTotalMs,
                        )
                    },
                )
                learnMsPerUnit(units, SystemClock.elapsedRealtime() - startedAt)
                val fileSizeBytes = File(result.filePath).length().coerceAtLeast(0L)
                if (request.sceneIds.isNotEmpty()) {
                    sceneRepository.saveAssembledVideo(
                        sceneIds = request.sceneIds,
                        record = AssembledVideoRecord(
                            filePath = result.filePath,
                            displayName = result.displayName,
                            sceneTitle = result.sceneTitle,
                            durationMs = result.totalDurationMs,
                            fileSizeBytes = fileSizeBytes,
                            clipCount = result.clipCount,
                            createdAtEpochMs = System.currentTimeMillis(),
                            isExportedToPhotos = false,
                            exportedMediaStoreUri = null,
                            srtFilePath = result.srtFilePath,
                            srtDisplayName = result.srtDisplayName,
                            captionCount = result.captionCount,
                        ),
                    )
                }
                val exportCount = preferencesRepository.incrementCompletedAssembledExportsCount()
                val currentSettings = preferencesRepository.getSettings()
                val showMilestoneNudge = ProTrialPolicy.shouldShowExportMilestoneNudge(
                    completedExportsCount = exportCount,
                    nudgeDismissed = currentSettings.exportMilestoneNudgeDismissed,
                    hasStudioPolishPro = request.hasStudioPolishPro,
                )
                _state.value = BackgroundAssemblyState.Completed(
                    result = result,
                    sceneIds = request.sceneIds,
                    fileSizeBytes = fileSizeBytes,
                    showMilestoneProNudge = showMilestoneNudge,
                    completedExportNumber = exportCount,
                )
            } catch (_: CancellationException) {
                if (_state.value is BackgroundAssemblyState.Running) {
                    _state.value = BackgroundAssemblyState.Cancelled
                }
            } catch (e: Exception) {
                Log.e(TAG, "Background scene video assembly failed", e)
                val rootCause = generateSequence<Throwable>(e.cause) { it.cause }
                    .lastOrNull()
                    ?.localizedMessage
                    ?.takeIf { it.isNotBlank() && it != e.localizedMessage }
                val detail = buildString {
                    append(e.localizedMessage ?: "Unknown error")
                    if (rootCause != null) {
                        append(" (")
                        append(rootCause)
                        append(")")
                    }
                }
                _state.value = BackgroundAssemblyState.Failed(
                    sceneTitle = request.sceneGroupTitle,
                    message = "Assembly failed: $detail",
                )
            } finally {
                activeJob = null
            }
        }
    }

    fun cancelAssembly() {
        val job = activeJob
        activeJob = null
        job?.cancel()
        if (_state.value is BackgroundAssemblyState.Running) {
            _state.value = BackgroundAssemblyState.Cancelled
        }
        VideoAssemblyService.stop(application)
    }

    fun acknowledgeTerminalState() {
        if (_state.value !is BackgroundAssemblyState.Running) {
            _state.value = BackgroundAssemblyState.Idle
        }
    }

    companion object {
        private const val TAG = "VideoAssemblyCoord"
        // v2: unit costs changed, so speeds learnt with the old model are dropped.
        private const val KEY_MS_PER_UNIT = "ms_per_unit_v4"
    }
}

/**
 * Foreground Service (`mediaProcessing` on Android 15+, `shortService` fallback on Android 14)
 * that keeps CPU + ML Kit segmentation + Media3 hardware video encoding active when the screen
 * locks or the user switches away from VideoCrew, while showing live status-bar progress.
 */
class VideoAssemblyService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotificationUpdateMs: Long = 0L
    private var lastNotifiedPercent: Int = -1
    private var lastNotifiedStage: String = ""

    private val coordinator: VideoAssemblyCoordinator
        get() = (application as VideoProdProApp).container.videoAssemblyCoordinator

    private val notificationManager: NotificationManager
        get() = getSystemService(NotificationManager::class.java)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureNotificationChannels()

        if (intent?.action == ACTION_CANCEL) {
            coordinator.cancelAssembly()
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val currentState = coordinator.state.value
        val runningState = currentState as? BackgroundAssemblyState.Running
            ?: BackgroundAssemblyState.Running(
                sceneTitle = "VideoCrew",
                stage = "Preparing video assembly…",
                progressFraction = 0f,
            )

        // Immediately enter foreground mode before doing anything else (Android 5s requirement)
        startForegroundCompat(buildProgressNotification(runningState))

        if (currentState !is BackgroundAssemblyState.Running) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        startObservingAssembly()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Required on Android 15+ for mediaProcessing/shortService to avoid RemoteServiceException ANR
        Log.w(TAG, "Foreground service timeout reached (type=$fgsType); cancelling assembly gracefully")
        coordinator.cancelAssembly()
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        observerJob = null
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startObservingAssembly() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            coordinator.state.collect { state ->
                when (state) {
                    is BackgroundAssemblyState.Running -> {
                        val now = SystemClock.elapsedRealtime()
                        val percent = (state.progressFraction.coerceIn(0f, 1f) * 100f).roundToInt()
                        val stageChanged = state.stage != lastNotifiedStage
                        val percentMoved = abs(percent - lastNotifiedPercent) >= 2
                        if (stageChanged || percentMoved || (now - lastNotificationUpdateMs) >= 300L) {
                            lastNotificationUpdateMs = now
                            lastNotifiedPercent = percent
                            lastNotifiedStage = state.stage
                            notifySafely(PROGRESS_NOTIFICATION_ID, buildProgressNotification(state))
                        }
                    }
                    is BackgroundAssemblyState.Completed -> {
                        stopForegroundAndSelf()
                        notifySafely(
                            COMPLETION_NOTIFICATION_ID,
                            buildCompletionNotification(state.result.sceneTitle),
                        )
                    }
                    is BackgroundAssemblyState.Failed -> {
                        stopForegroundAndSelf()
                        notifySafely(
                            COMPLETION_NOTIFICATION_ID,
                            buildFailureNotification(state.sceneTitle, state.message),
                        )
                    }
                    BackgroundAssemblyState.Cancelled,
                    BackgroundAssemblyState.Idle,
                    -> {
                        stopForegroundAndSelf()
                    }
                }
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> {
                startForeground(
                    PROGRESS_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING,
                )
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                startForeground(
                    PROGRESS_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE,
                )
            }
            else -> {
                startForeground(PROGRESS_NOTIFICATION_ID, notification)
            }
        }
    }

    private fun stopForegroundAndSelf() {
        releaseWakeLock()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun acquireWakeLock() {
        val current = wakeLock
        if (current != null && current.isHeld) return
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
                setReferenceCounted(false)
                // Safety cap of 20 minutes so a crash can never leak battery
                acquire(20L * 60L * 1_000L)
            }
            wakeLock = lock
        }.onFailure { err ->
            Log.w(TAG, "Unable to acquire partial wake lock for video assembly", err)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
        }
        wakeLock = null
    }

    private fun ensureNotificationChannels() {
        val manager = notificationManager
        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS_ID,
            "Video Assembly Progress",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows live progress while VideoCrew renders your video in the background."
            setShowBadge(false)
        }
        val completeChannel = NotificationChannel(
            CHANNEL_COMPLETE_ID,
            "Video Assembly Complete",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies you when a background video export finishes."
        }
        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(completeChannel)
    }

    private fun openAppPendingIntent(): PendingIntent {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelPendingIntent(): PendingIntent {
        val cancelIntent = Intent(this, VideoAssemblyService::class.java).apply {
            action = ACTION_CANCEL
        }
        return PendingIntent.getService(
            this,
            101,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildProgressNotification(state: BackgroundAssemblyState.Running): Notification {
        val percent = (state.progressFraction.coerceIn(0f, 1f) * 100f).roundToInt()
        val indeterminate = percent <= 2
        return NotificationCompat.Builder(this, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Assembling ${state.sceneTitle}")
            .setContentText(if (indeterminate) state.stage else "$percent% · ${state.stage}")
            .setProgress(100, percent, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openAppPendingIntent())
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                cancelPendingIntent(),
            )
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun buildCompletionNotification(sceneTitle: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Video ready")
            .setContentText("\"$sceneTitle\" finished assembling — tap to watch or save to Photos.")
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openAppPendingIntent())
            .build()

    private fun buildFailureNotification(sceneTitle: String, detail: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_COMPLETE_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Assembly failed: $sceneTitle")
            .setContentText(detail)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setContentIntent(openAppPendingIntent())
            .build()

    @SuppressLint("MissingPermission")
    private fun notifySafely(id: Int, notification: Notification) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching { notificationManager.notify(id, notification) }
    }

    companion object {
        private const val TAG = "VideoAssemblyService"
        private const val CHANNEL_PROGRESS_ID = "video_assembly_progress"
        private const val CHANNEL_COMPLETE_ID = "video_assembly_complete"
        private const val PROGRESS_NOTIFICATION_ID = 4101
        private const val COMPLETION_NOTIFICATION_ID = 4102
        private const val ACTION_CANCEL = "com.uppergrades.videoprodpro.action.CANCEL_ASSEMBLY"
        private const val WAKELOCK_TAG = "VideoCrew:VideoAssembly"

        fun start(context: Context) {
            val intent = Intent(context, VideoAssemblyService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                Log.w(TAG, "Unable to start foreground service; continuing assembly in-process", err)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, VideoAssemblyService::class.java))
            }
        }
    }
}
