package com.uppergrades.videoprodpro.ui.scenes

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleDropPhysics
import com.uppergrades.videoprodpro.domain.HookTitleEntrancePhysics
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleRenderer
import com.uppergrades.videoprodpro.domain.NormalizedOverlayRect
import com.uppergrades.videoprodpro.domain.RoomLightingAnalyzer
import com.uppergrades.videoprodpro.domain.RoomLightingProfile
import com.uppergrades.videoprodpro.domain.SubjectMaskExtractor
import com.uppergrades.videoprodpro.domain.SubjectMaskFrame
import com.uppergrades.videoprodpro.domain.SubjectMaskMath
import com.uppergrades.videoprodpro.domain.SubjectMaskSequence
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * True-aspect-ratio Assembly Studio preview stage.
 *
 * Automatically adapts to portrait (9:16) vs landscape (16:9) clips so vertical videos display as
 * crisp portrait frames (zero black pillarboxes inside the frame) and renders the Opening Hook
 * Title using the exact same [HookTitleRenderer.renderBitmap], room lighting profile, and
 * [SubjectMaskMath.applySubjectCutoutToTitlePixels] Behind-Person + Directional Cast Shadow
 * pipeline used during final Media3 export — giving 100% WYSIWYG preview.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun AssemblyVideoPreviewStage(
    previewPlayer: ExoPlayer,
    activePreviewPath: String,
    badgeText: String,
    isPreviewingBrandedClip: Boolean,
    hasActiveColorTransform: Boolean,
    showOriginal: Boolean,
    onToggleShowOriginal: () -> Unit,
    isPlaying: Boolean,
    onTogglePlaying: () -> Unit,
    isMuted: Boolean,
    onToggleMuted: () -> Unit,
    hookTitle: HookTitleConfig,
    entrancePreviewReplayToken: Int = 0,
    exitPreviewReplayToken: Int = 0,
    walkOutPreviewReplayToken: Int = 0,
    firstShotTrimStartMs: Long = 0L,
    firstShotDurationMs: Long = 8_000L,
    burnCaptions: Boolean,
    captionSpokenScript: String?,
    compactForIme: Boolean = false,
    collapseFraction: Float = 0f,
    onRequestExpand: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val subjectMaskExtractor = remember(context) {
        SubjectMaskExtractor(context.applicationContext)
    }

    // Detect true oriented display dimensions (accounting for 90/270 rotation metadata)
    var videoDims by remember(activePreviewPath) { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(activePreviewPath) {
        videoDims = withContext(Dispatchers.IO) {
            readOrientedVideoDimensions(activePreviewPath)
        }
    }

    // Also update from ExoPlayer's live VideoSize callback if metadata wasn't immediately available
    DisposableEffect(previewPlayer, activePreviewPath) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0 && videoDims == null) {
                    videoDims = videoSize.width to videoSize.height
                }
            }
        }
        previewPlayer.addListener(listener)
        onDispose { previewPlayer.removeListener(listener) }
    }

    val resolvedW = videoDims?.first?.coerceAtLeast(1) ?: 1080
    val resolvedH = videoDims?.second?.coerceAtLeast(1) ?: 1920
    val isPortraitVideo = resolvedH > resolvedW
    val aspectRatio = (resolvedW.toFloat() / resolvedH.toFloat()).coerceIn(0.45f, 2.35f)
    val orientationTag = when {
        aspectRatio < 0.72f -> "9:16"
        aspectRatio > 1.35f -> "16:9"
        else -> "${resolvedW}×${resolvedH}"
    }

    // Normalized reference dimensions preserving the exact aspect ratio for pixel-accurate WYSIWYG
    // bitmap rendering (identical proportions to 720p, 1080p, and 4K export).
    val refDims = remember(resolvedW, resolvedH) {
        val minSide = minOf(resolvedW, resolvedH).coerceAtLeast(1)
        val scale = 720f / minSide.toFloat()
        (resolvedW * scale).roundToInt().coerceAtLeast(360) to
            (resolvedH * scale).roundToInt().coerceAtLeast(360)
    }

    // Sample room lighting once per preview clip so Hook Title preview matches export lighting live
    var roomLighting by remember(activePreviewPath) { mutableStateOf<RoomLightingProfile?>(null) }
    LaunchedEffect(activePreviewPath) {
        roomLighting = RoomLightingAnalyzer.extractFromVideo(File(activePreviewPath))
    }

    // Live Behind-Person ML Kit preview masks (instant single frame -> full clip sequence)
    val needsBehindPersonPreview = !isPreviewingBrandedClip &&
        hookTitle.isActive &&
        hookTitle.placeBehindPerson
    var singlePreviewMask by remember(activePreviewPath) { mutableStateOf<SubjectMaskFrame?>(null) }
    var previewMaskSequence by remember(activePreviewPath) { mutableStateOf<SubjectMaskSequence?>(null) }
    var isExtractingPreviewMask by remember(activePreviewPath) { mutableStateOf(false) }

    LaunchedEffect(activePreviewPath, needsBehindPersonPreview) {
        if (!needsBehindPersonPreview) {
            isExtractingPreviewMask = false
            return@LaunchedEffect
        }
        if (previewMaskSequence != null) return@LaunchedEffect
        val file = File(activePreviewPath)
        if (!file.exists()) return@LaunchedEffect
        isExtractingPreviewMask = true
        try {
            // Instant first mask at the player's current timestamp so the user sees depth right away
            if (singlePreviewMask == null) {
                val initialTimeMs = previewPlayer.currentPosition.coerceAtLeast(0L)
                singlePreviewMask = subjectMaskExtractor.extractSinglePreviewMask(
                    videoFile = file,
                    timeMs = initialTimeMs,
                )
            }
            // Lightweight evenly-spaced sequence so playing/looping tracks head & shoulders live
            previewMaskSequence = subjectMaskExtractor.extractPreviewSequence(videoFile = file)
        } finally {
            isExtractingPreviewMask = false
        }
    }

    // Track current playback position for live behind-person mask frame selection
    var sampledPlaybackPosMs by remember(activePreviewPath) { mutableLongStateOf(0L) }
    LaunchedEffect(previewPlayer, activePreviewPath, needsBehindPersonPreview, previewMaskSequence) {
        if (!needsBehindPersonPreview) return@LaunchedEffect
        while (true) {
            sampledPlaybackPosMs = previewPlayer.currentPosition.coerceAtLeast(0L)
            delay(110L)
        }
    }

    val activePreviewMask: SubjectMaskFrame? = remember(
        needsBehindPersonPreview,
        previewMaskSequence,
        singlePreviewMask,
        sampledPlaybackPosMs,
    ) {
        if (!needsBehindPersonPreview) {
            null
        } else {
            previewMaskSequence?.frameAt(sampledPlaybackPosMs) ?: singlePreviewMask
        }
    }

    val previewShadowConfig = remember(
        needsBehindPersonPreview,
        hookTitle.castSubjectShadow,
        hookTitle.matchRoomLighting,
        roomLighting,
    ) {
        if (needsBehindPersonPreview && hookTitle.castSubjectShadow) {
            SubjectMaskMath.SubjectCastShadowConfig.fromRoomLighting(
                if (hookTitle.matchRoomLighting) roomLighting else null,
            )
        } else {
            null
        }
    }

    // Render the exact same unmasked base Bitmap that Media3 exports whenever hook title changes
    var renderedHookBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var baseHookPixels by remember { mutableStateOf<IntArray?>(null) }
    LaunchedEffect(
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.textColorArgb,
        hookTitle.style,
        hookTitle.layoutMode,
        hookTitle.position,
        hookTitle.horizonLineYFraction,
        hookTitle.horizonLineTiltDeg,
        hookTitle.clipBehindHorizonLine,
        hookTitle.fontSizeScale,
        hookTitle.entranceTransition,
        hookTitle.exitTransition,
        hookTitle.matchRoomLighting,
        roomLighting,
        refDims,
    ) {
        if (!isPreviewingBrandedClip && hookTitle.isActive) {
            val (fresh, pixels) = withContext(Dispatchers.Default) {
                val usesVolumetric = hookTitle.exitTransition == HookTitleExitTransition.UNSTICK_DROP ||
                    hookTitle.entranceTransition != HookTitleEntranceTransition.SOFT_FADE
                val bmp = if (usesVolumetric) {
                    HookTitleRenderer.renderVolumetricRestingBitmap(
                        config = hookTitle,
                        videoWidth = refDims.first,
                        videoHeight = refDims.second,
                        roomLighting = roomLighting,
                    )
                } else {
                    HookTitleRenderer.renderBitmap(
                        config = hookTitle,
                        videoWidth = refDims.first,
                        videoHeight = refDims.second,
                        roomLighting = roomLighting,
                    )
                }
                val px = IntArray(bmp.width * bmp.height)
                bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                bmp to px
            }
            renderedHookBitmap = fresh
            baseHookPixels = pixels
        } else {
            renderedHookBitmap = null
            baseHookPixels = null
        }
    }

    // Composite live Behind-Person + Directional Cast Shadow onto the resting hook title bitmap
    var maskedHookBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(
        renderedHookBitmap,
        baseHookPixels,
        activePreviewMask,
        previewShadowConfig,
        hookTitle.position,
        hookTitle.horizonLineYFraction,
        hookTitle.horizonLineTiltDeg,
        hookTitle.clipBehindHorizonLine,
        refDims,
    ) {
        val baseBmp = renderedHookBitmap
        val basePx = baseHookPixels
        val mask = activePreviewMask
        if (baseBmp == null || baseBmp.isRecycled || basePx == null || mask == null) {
            maskedHookBitmap = null
            return@LaunchedEffect
        }
        val composited = withContext(Dispatchers.Default) {
            val w = baseBmp.width
            val h = baseBmp.height
            val safeAnchorY = HookTitleRenderer.resolveSafeAnchorY(
                config = hookTitle,
                overlayHeightPx = h,
                frameHeightPx = refDims.second,
                overlayWidthPx = w,
            )
            val rect = SubjectMaskMath.computeOverlayNormalizedRect(
                overlayWidth = w,
                overlayHeight = h,
                videoWidth = refDims.first,
                videoHeight = refDims.second,
                ndcAnchorX = 0f,
                ndcAnchorY = safeAnchorY,
                scale = 1f,
            )
            val outPx = IntArray(w * h)
            SubjectMaskMath.applySubjectCutoutToTitlePixels(
                basePixels = basePx,
                outPixels = outPx,
                overlayWidth = w,
                overlayHeight = h,
                mask = mask,
                overlayRect = rect,
                shadowConfig = previewShadowConfig,
            )
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(outPx, 0, w, 0, 0, w, h)
            }
        }
        maskedHookBitmap = composited
    }

    // Live volumetric 3D animation preview (entrance: 3D Wall Snap / Word Pop, or exit: Peel & Drop)
    // Also composites live Behind-Person + Directional Cast Shadow onto animated frames!
    var activeEntranceFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeDropFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(
        entrancePreviewReplayToken,
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.textColorArgb,
        hookTitle.style,
        hookTitle.layoutMode,
        hookTitle.position,
        hookTitle.horizonLineYFraction,
        hookTitle.horizonLineTiltDeg,
        hookTitle.clipBehindHorizonLine,
        hookTitle.fontSizeScale,
        hookTitle.entranceTransition,
        hookTitle.dropMotionBlur,
        hookTitle.matchRoomLighting,
        hookTitle.placeBehindPerson,
        hookTitle.castSubjectShadow,
        hookTitle.durationMs,
        roomLighting,
        refDims,
    ) {
        if (entrancePreviewReplayToken <= 0 ||
            isPreviewingBrandedClip ||
            !hookTitle.isActive ||
            hookTitle.entranceTransition == HookTitleEntranceTransition.SOFT_FADE
        ) {
            activeEntranceFrameBitmap = null
            return@LaunchedEffect
        }
        activeDropFrameBitmap = null
        val longest = maxOf(refDims.first, refDims.second).coerceAtLeast(1)
        val previewScale = (640f / longest.toFloat()).coerceAtMost(1f)
        val animW = (refDims.first * previewScale).roundToInt().coerceAtLeast(240)
        val animH = (refDims.second * previewScale).roundToInt().coerceAtLeast(240)
        val scene = withContext(Dispatchers.Default) {
            HookTitleRenderer.createVolumetricDropScene(
                config = hookTitle,
                canvasWidth = animW,
                canvasHeight = animH,
                roomLighting = roomLighting,
            )
        }
        val enterDurationMs = HookTitleEntrancePhysics.entranceDurationMs(
            hookDurationMs = hookTitle.durationMs,
            transition = hookTitle.entranceTransition,
        )
        val bufA = Bitmap.createBitmap(animW, animH, Bitmap.Config.ARGB_8888)
        val bufB = Bitmap.createBitmap(animW, animH, Bitmap.Config.ARGB_8888)
        val rawPx = IntArray(animW * animH)
        val outPx = IntArray(animW * animH)
        val fullRect = NormalizedOverlayRect(0f, 0f, 1f, 1f)
        var useA = true
        try {
            val startNanos = System.nanoTime()
            while (true) {
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                val progress = (elapsedMs.toFloat() / enterDurationMs.toFloat()).coerceIn(0f, 1f)
                val target = if (useA) bufA else bufB
                useA = !useA
                val liveMask = if (hookTitle.placeBehindPerson) {
                    val posMs = previewPlayer.currentPosition.coerceAtLeast(0L)
                    previewMaskSequence?.frameAt(posMs) ?: singlePreviewMask
                } else {
                    null
                }
                val liveShadow = if (liveMask != null && hookTitle.castSubjectShadow) {
                    SubjectMaskMath.SubjectCastShadowConfig.fromRoomLighting(
                        if (hookTitle.matchRoomLighting) roomLighting else null,
                    )
                } else {
                    null
                }
                withContext(Dispatchers.Default) {
                    target.eraseColor(AndroidColor.TRANSPARENT)
                    scene.drawEntranceFrame(
                        canvas = AndroidCanvas(target),
                        entranceProgress = progress,
                        transition = hookTitle.entranceTransition,
                    )
                    if (liveMask != null) {
                        target.getPixels(rawPx, 0, animW, 0, 0, animW, animH)
                        SubjectMaskMath.applySubjectCutoutToTitlePixels(
                            basePixels = rawPx,
                            outPixels = outPx,
                            overlayWidth = animW,
                            overlayHeight = animH,
                            mask = liveMask,
                            overlayRect = fullRect,
                            shadowConfig = liveShadow,
                        )
                        target.setPixels(outPx, 0, animW, 0, 0, animW, animH)
                    }
                }
                activeEntranceFrameBitmap = target
                if (progress >= 1f) break
                delay(33L)
            }
            delay(220L)
        } finally {
            activeEntranceFrameBitmap = null
        }
    }

    LaunchedEffect(
        exitPreviewReplayToken,
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.textColorArgb,
        hookTitle.style,
        hookTitle.layoutMode,
        hookTitle.position,
        hookTitle.horizonLineYFraction,
        hookTitle.horizonLineTiltDeg,
        hookTitle.clipBehindHorizonLine,
        hookTitle.fontSizeScale,
        hookTitle.exitTransition,
        hookTitle.dropMotionBlur,
        hookTitle.matchRoomLighting,
        hookTitle.placeBehindPerson,
        hookTitle.castSubjectShadow,
        hookTitle.durationMs,
        roomLighting,
        refDims,
    ) {
        if (exitPreviewReplayToken <= 0 ||
            isPreviewingBrandedClip ||
            !hookTitle.isActive ||
            hookTitle.exitTransition != HookTitleExitTransition.UNSTICK_DROP
        ) {
            activeDropFrameBitmap = null
            return@LaunchedEffect
        }
        activeEntranceFrameBitmap = null
        val longest = maxOf(refDims.first, refDims.second).coerceAtLeast(1)
        val previewScale = (640f / longest.toFloat()).coerceAtMost(1f)
        val dropW = (refDims.first * previewScale).roundToInt().coerceAtLeast(240)
        val dropH = (refDims.second * previewScale).roundToInt().coerceAtLeast(240)
        val scene = withContext(Dispatchers.Default) {
            HookTitleRenderer.createVolumetricDropScene(
                config = hookTitle,
                canvasWidth = dropW,
                canvasHeight = dropH,
                roomLighting = roomLighting,
            )
        }
        val dropDurationMs = HookTitleDropPhysics.exitDurationMs(hookTitle.durationMs)
        val bufA = Bitmap.createBitmap(dropW, dropH, Bitmap.Config.ARGB_8888)
        val bufB = Bitmap.createBitmap(dropW, dropH, Bitmap.Config.ARGB_8888)
        val rawPx = IntArray(dropW * dropH)
        val outPx = IntArray(dropW * dropH)
        val fullRect = NormalizedOverlayRect(0f, 0f, 1f, 1f)
        var useA = true
        try {
            val startNanos = System.nanoTime()
            while (true) {
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                val progress = (elapsedMs.toFloat() / dropDurationMs.toFloat()).coerceIn(0f, 1f)
                val target = if (useA) bufA else bufB
                useA = !useA
                val liveMask = if (hookTitle.placeBehindPerson) {
                    val posMs = previewPlayer.currentPosition.coerceAtLeast(0L)
                    previewMaskSequence?.frameAt(posMs) ?: singlePreviewMask
                } else {
                    null
                }
                val liveShadow = if (liveMask != null && hookTitle.castSubjectShadow) {
                    SubjectMaskMath.SubjectCastShadowConfig.fromRoomLighting(
                        if (hookTitle.matchRoomLighting) roomLighting else null,
                    )
                } else {
                    null
                }
                withContext(Dispatchers.Default) {
                    target.eraseColor(AndroidColor.TRANSPARENT)
                    scene.drawDropFrame(AndroidCanvas(target), progress)
                    if (liveMask != null) {
                        target.getPixels(rawPx, 0, dropW, 0, 0, dropW, dropH)
                        SubjectMaskMath.applySubjectCutoutToTitlePixels(
                            basePixels = rawPx,
                            outPixels = outPx,
                            overlayWidth = dropW,
                            overlayHeight = dropH,
                            mask = liveMask,
                            overlayRect = fullRect,
                            shadowConfig = liveShadow,
                        )
                        target.setPixels(outPx, 0, dropW, 0, 0, dropW, dropH)
                    }
                }
                activeDropFrameBitmap = target
                if (progress >= 1f) break
                delay(33L)
            }
            delay(240L)
        } finally {
            activeDropFrameBitmap = null
        }
    }

    // Live synchronized Walk-Out collapse replay: seeks ExoPlayer 1s before walk-out onset,
    // plays live while holding the title solid, and triggers Peel & Drop right as you step out.
    LaunchedEffect(
        walkOutPreviewReplayToken,
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.exitTrigger,
        hookTitle.walkOutTriggerMs,
        hookTitle.style,
        hookTitle.layoutMode,
        hookTitle.position,
        hookTitle.horizonLineYFraction,
        hookTitle.horizonLineTiltDeg,
        hookTitle.clipBehindHorizonLine,
        hookTitle.fontSizeScale,
        hookTitle.dropMotionBlur,
        hookTitle.matchRoomLighting,
        hookTitle.placeBehindPerson,
        hookTitle.castSubjectShadow,
        roomLighting,
        refDims,
    ) {
        if (walkOutPreviewReplayToken <= 0 ||
            isPreviewingBrandedClip ||
            !hookTitle.isActive ||
            !hookTitle.usesWalkOutExit
        ) {
            return@LaunchedEffect
        }
        activeEntranceFrameBitmap = null
        val triggerRelMs = hookTitle.resolveExitStartMs(firstShotDurationMs) ?: hookTitle.durationMs
        val triggerAbsMs = firstShotTrimStartMs + triggerRelMs
        val seekStartMs = (triggerAbsMs - 1_000L).coerceAtLeast(firstShotTrimStartMs)
        previewPlayer.seekTo(seekStartMs)
        previewPlayer.playWhenReady = true

        val longest = maxOf(refDims.first, refDims.second).coerceAtLeast(1)
        val previewScale = (640f / longest.toFloat()).coerceAtMost(1f)
        val dropW = (refDims.first * previewScale).roundToInt().coerceAtLeast(240)
        val dropH = (refDims.second * previewScale).roundToInt().coerceAtLeast(240)
        val scene = withContext(Dispatchers.Default) {
            HookTitleRenderer.createVolumetricDropScene(
                config = hookTitle,
                canvasWidth = dropW,
                canvasHeight = dropH,
                roomLighting = roomLighting,
            )
        }
        val dropDurationMs = HookTitleDropPhysics.exitDurationMs(
            triggerRelMs.coerceAtLeast(HookTitleConfig.MIN_DURATION_MS),
        )
        val bufA = Bitmap.createBitmap(dropW, dropH, Bitmap.Config.ARGB_8888)
        val bufB = Bitmap.createBitmap(dropW, dropH, Bitmap.Config.ARGB_8888)
        val rawPx = IntArray(dropW * dropH)
        val outPx = IntArray(dropW * dropH)
        val fullRect = NormalizedOverlayRect(0f, 0f, 1f, 1f)
        var useA = true
        try {
            val maxWaitNanos = 4_500_000_000L
            val startedNanos = System.nanoTime()
            while (System.nanoTime() - startedNanos < maxWaitNanos) {
                val posMs = previewPlayer.currentPosition.coerceAtLeast(0L)
                if (posMs >= triggerAbsMs) {
                    val progress = ((posMs - triggerAbsMs).toFloat() / dropDurationMs.toFloat()).coerceIn(0f, 1f)
                    val target = if (useA) bufA else bufB
                    useA = !useA
                    val liveMask = if (hookTitle.placeBehindPerson) {
                        previewMaskSequence?.frameAt(posMs) ?: singlePreviewMask
                    } else {
                        null
                    }
                    val liveShadow = if (liveMask != null && hookTitle.castSubjectShadow) {
                        SubjectMaskMath.SubjectCastShadowConfig.fromRoomLighting(
                            if (hookTitle.matchRoomLighting) roomLighting else null,
                        )
                    } else {
                        null
                    }
                    withContext(Dispatchers.Default) {
                        target.eraseColor(AndroidColor.TRANSPARENT)
                        scene.drawDropFrame(AndroidCanvas(target), progress)
                        if (liveMask != null) {
                            target.getPixels(rawPx, 0, dropW, 0, 0, dropW, dropH)
                            SubjectMaskMath.applySubjectCutoutToTitlePixels(
                                basePixels = rawPx,
                                outPixels = outPx,
                                overlayWidth = dropW,
                                overlayHeight = dropH,
                                mask = liveMask,
                                overlayRect = fullRect,
                                shadowConfig = liveShadow,
                            )
                            target.setPixels(outPx, 0, dropW, 0, 0, dropW, dropH)
                        }
                    }
                    activeDropFrameBitmap = target
                    if (progress >= 1f) break
                }
                delay(33L)
            }
            delay(220L)
        } finally {
            activeDropFrameBitmap = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Release Compose state references without manual recycle() so HWUI RenderThread
            // never reads freed bitmap memory during screen exit transitions.
            maskedHookBitmap = null
            renderedHookBitmap = null
        }
    }

    // Outer dark theater stage: tall at top of scroll for crisp 9:16 preview, and smoothly shrinks
    // into a compact live mini-preview as you scroll down through controls or open the keyboard.
    val imeBlend by animateFloatAsState(
        targetValue = if (compactForIme) 1f else 0f,
        label = "previewImeBlend",
    )
    val clampedCollapse = collapseFraction.coerceIn(0f, 1f)
    val expandedHeight = if (isPortraitVideo) 284.dp else 204.dp
    val collapsedHeight = if (isPortraitVideo) 96.dp else 88.dp
    val imeMaxHeight = if (isPortraitVideo) 120.dp else 96.dp
    val scrollHeight = lerp(expandedHeight, collapsedHeight, clampedCollapse)
    val stageHeight = lerp(scrollHeight, minOf(scrollHeight, imeMaxHeight), imeBlend)
    val isCompact = clampedCollapse > 0.55f || compactForIme
    val canTapToExpand = clampedCollapse > 0.35f && !compactForIme && onRequestExpand != null
    val overlayPadding = if (isCompact) 6.dp else 8.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(stageHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0D1017))
            .then(
                if (canTapToExpand) {
                    Modifier.clickable { onRequestExpand?.invoke() }
                } else {
                    Modifier
                },
            ),
    ) {
        // Centered exact-aspect-ratio Video Frame (zero black pillarboxes inside the frame!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    vertical = when {
                        !isPortraitVideo -> 0.dp
                        isCompact -> 4.dp
                        else -> 8.dp
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val frameModifier = if (isPortraitVideo) {
                val targetW = (maxH * aspectRatio).coerceAtMost(maxW)
                val targetH = targetW / aspectRatio
                Modifier.width(targetW).height(targetH)
            } else {
                val targetH = (maxW / aspectRatio).coerceAtMost(maxH)
                val targetW = targetH * aspectRatio
                Modifier.width(targetW).height(targetH)
            }

            BoxWithConstraints(
                modifier = frameModifier
                    .clip(RoundedCornerShape(if (isPortraitVideo) 10.dp else 14.dp))
                    .background(Color.Black)
                    .then(
                        if (isPortraitVideo) {
                            Modifier.border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(10.dp),
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                val frameW = this.maxWidth
                val frameH = this.maxHeight

                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = previewPlayer
                            useController = false
                            keepScreenOn = true
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    update = { view ->
                        view.player = previewPlayer
                        view.keepScreenOn = true
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Pixel-exact WYSIWYG Opening Hook Title overlay (with live Behind-Person + Shadow!)
                val animBmp = activeEntranceFrameBitmap ?: activeDropFrameBitmap
                val hookBmp = if (needsBehindPersonPreview) {
                    maskedHookBitmap?.takeUnless { it.isRecycled } ?: renderedHookBitmap
                } else {
                    renderedHookBitmap
                }
                if (!isPreviewingBrandedClip && hookTitle.isActive && animBmp != null && !animBmp.isRecycled) {
                    Image(
                        bitmap = animBmp.asImageBitmap(),
                        contentDescription = "Opening hook title 3D animation preview",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (!isPreviewingBrandedClip && hookTitle.isActive && hookBmp != null && !hookBmp.isRecycled) {
                    val bmpImage = remember(hookBmp) { hookBmp.asImageBitmap() }
                    val displayW = frameW * (hookBmp.width.toFloat() / refDims.first.toFloat())
                    val displayH = frameH * (hookBmp.height.toFloat() / refDims.second.toFloat())
                    val safeAnchorY = HookTitleRenderer.resolveSafeAnchorY(
                        config = hookTitle,
                        overlayHeightPx = hookBmp.height,
                        frameHeightPx = refDims.second,
                        overlayWidthPx = hookBmp.width,
                    )
                    val centerY = frameH * (1f - safeAnchorY) * 0.5f
                    val topOffsetY = (centerY - displayH * 0.5f).coerceIn(0.dp, (frameH - displayH).coerceAtLeast(0.dp))

                    Image(
                        bitmap = bmpImage,
                        contentDescription = "Opening hook title preview",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = topOffsetY)
                            .width(displayW)
                            .height(displayH),
                    )
                }

                // Subtle alignment guide line when "Snap to Line" (Horizon) is active
                if (!isPreviewingBrandedClip && hookTitle.isActive && hookTitle.isHorizonAligned) {
                    val yFrac = hookTitle.resolvedHorizonLineYFraction
                    val tiltDeg = hookTitle.resolvedHorizonLineTiltDeg
                    val lineColor = if (hookTitle.clipBehindHorizonLine) DirectionStartAmber else StudioTertiary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val yPx = size.height * yFrac
                        val dy = (size.width * 0.5f) *
                            kotlin.math.tan(Math.toRadians(tiltDeg.toDouble())).toFloat()
                        val startPt = Offset(0f, yPx - dy)
                        val endPt = Offset(size.width, yPx + dy)
                        drawLine(
                            color = Color.Black.copy(alpha = 0.55f),
                            start = startPt,
                            end = endPt,
                            strokeWidth = 4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                        )
                        drawLine(
                            color = lineColor.copy(alpha = 0.92f),
                            start = startPt,
                            end = endPt,
                            strokeWidth = 2.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                        )
                    }
                }

                // True-to-frame lower-third caption preview (scaled proportionally to the video frame)
                if (!isPreviewingBrandedClip && burnCaptions && !captionSpokenScript.isNullOrBlank()) {
                    val sampleCaption = remember(captionSpokenScript) {
                        captionSpokenScript
                            .trim()
                            .split(Regex("\\s+"))
                            .take(7)
                            .joinToString(" ")
                    }
                    if (sampleCaption.isNotBlank()) {
                        val density = LocalDensity.current
                        val minFramePx = with(density) { minOf(frameW, frameH).toPx() }
                        val captionSp = with(density) { (minFramePx * 0.052f).coerceIn(18f, 44f).toSp() }
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 8.dp, vertical = frameH * 0.07f),
                        ) {
                            Text(
                                text = sampleCaption,
                                color = Color.White,
                                fontSize = captionSp,
                                lineHeight = captionSp * 1.18f,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        // Preview clip & aspect ratio badge (top-left of outer stage)
        Surface(
            color = Color.Black.copy(alpha = 0.68f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(overlayPadding),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(
                    horizontal = if (isCompact) 6.dp else 8.dp,
                    vertical = if (isCompact) 3.dp else 4.dp,
                ),
            ) {
                Text(
                    text = orientationTag,
                    color = StudioTertiary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (!isCompact) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Live 3D Depth indicator pill (bottom-left of outer stage when Behind-Person preview is on)
        if (needsBehindPersonPreview && !isCompact) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(overlayPadding),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = StudioTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = when {
                            activePreviewMask == null && isExtractingPreviewMask -> "Masking…"
                            hookTitle.castSubjectShadow -> "3D Depth + Shadow"
                            else -> "3D Depth"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Top-right controls: 1-tap Expand pill when scrolled compact, or Before/After compare toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(overlayPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasActiveColorTransform && !canTapToExpand) {
                Surface(
                    color = if (showOriginal) {
                        DirectionStartAmber.copy(alpha = 0.90f)
                    } else {
                        StudioTertiary.copy(alpha = 0.90f)
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onToggleShowOriginal() },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Compare,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showOriginal) "Original" else "Graded",
                            color = Color.Black,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (canTapToExpand) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onRequestExpand?.invoke() },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Expand video preview",
                            tint = StudioTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Expand",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Play/Pause + Mute controls (bottom-right of outer stage)
        val controlBtnSize = if (isCompact) 30.dp else 34.dp
        val controlIconSize = if (isCompact) 16.dp else 18.dp
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(overlayPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = CircleShape,
            ) {
                IconButton(
                    onClick = onTogglePlaying,
                    modifier = Modifier.size(controlBtnSize),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                        tint = Color.White,
                        modifier = Modifier.size(controlIconSize),
                    )
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = CircleShape,
            ) {
                IconButton(
                    onClick = onToggleMuted,
                    modifier = Modifier.size(controlBtnSize),
                ) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                        tint = Color.White,
                        modifier = Modifier.size(controlIconSize),
                    )
                }
            }
        }
    }
}

private fun readOrientedVideoDimensions(path: String): Pair<Int, Int>? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (rawW == null || rawH == null || rawW <= 0 || rawH <= 0) return null
        if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
