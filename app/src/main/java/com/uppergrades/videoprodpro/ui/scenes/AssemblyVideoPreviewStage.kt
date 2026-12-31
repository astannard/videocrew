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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.uppergrades.videoprodpro.domain.CaptionPosition
import com.uppergrades.videoprodpro.domain.CaptionStyle
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleDropPhysics
import com.uppergrades.videoprodpro.domain.HookTitleEntrancePhysics
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleRenderer
import com.uppergrades.videoprodpro.domain.HorizonDragTarget
import com.uppergrades.videoprodpro.domain.HorizonHandleMath
import com.uppergrades.videoprodpro.domain.HorizonPerspectiveMath
import com.uppergrades.videoprodpro.domain.NormalizedOverlayRect
import com.uppergrades.videoprodpro.domain.RoomLightingAnalyzer
import com.uppergrades.videoprodpro.domain.RoomLightingProfile
import com.uppergrades.videoprodpro.domain.SubjectMaskExtractor
import com.uppergrades.videoprodpro.domain.SubjectMaskFrame
import com.uppergrades.videoprodpro.domain.SubjectMaskMath
import com.uppergrades.videoprodpro.domain.SubjectMaskSequence
import com.uppergrades.videoprodpro.domain.SubtitleGenerator
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import java.util.Locale
import kotlin.math.abs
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
    onUpdateHorizonLine: ((Float, Float) -> Unit)? = null,
    entrancePreviewReplayToken: Int = 0,
    exitPreviewReplayToken: Int = 0,
    walkOutPreviewReplayToken: Int = 0,
    firstShotTrimStartMs: Long = 0L,
    firstShotDurationMs: Long = 8_000L,
    burnCaptions: Boolean,
    captionStyle: CaptionStyle = CaptionStyle.BOLD_POP,
    captionPosition: CaptionPosition = CaptionPosition.SOCIAL_SAFE,
    captionSpokenScript: String?,
    compactForIme: Boolean = false,
    collapseFraction: Float = 0f,
    heroMaxHeight: Dp? = null,
    isLiveAdjustDockOpen: Boolean = false,
    onRequestExpand: (() -> Unit)? = null,
    isLineSlidersOpen: Boolean = false,
    onToggleLineSliders: (() -> Unit)? = null,
    onToggleBehindPerson: (() -> Unit)? = null,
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

    // Sample room lighting + surface strip tint whenever clip or horizon line height changes
    val lightingHorizonBucket = if (hookTitle.isHorizonAligned) {
        (hookTitle.resolvedHorizonLineYFraction * 20f).roundToInt()
    } else {
        -1
    }
    var roomLighting by remember(activePreviewPath) { mutableStateOf<RoomLightingProfile?>(null) }
    LaunchedEffect(activePreviewPath, lightingHorizonBucket) {
        val surfaceY = if (hookTitle.isHorizonAligned) {
            hookTitle.resolvedHorizonLineYFraction
        } else {
            null
        }
        roomLighting = RoomLightingAnalyzer.extractFromVideo(
            videoFile = File(activePreviewPath),
            horizonYFraction = surfaceY,
        )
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

    // Track current playback position for live behind-person mask & Bold Pop caption highlight
    val needsBoldPopCaptionPreview = !isPreviewingBrandedClip &&
        burnCaptions &&
        captionStyle == CaptionStyle.BOLD_POP &&
        !captionSpokenScript.isNullOrBlank()
    var sampledPlaybackPosMs by remember(activePreviewPath) { mutableLongStateOf(0L) }
    LaunchedEffect(
        previewPlayer,
        activePreviewPath,
        needsBehindPersonPreview,
        needsBoldPopCaptionPreview,
        previewMaskSequence,
    ) {
        if (!needsBehindPersonPreview && !needsBoldPopCaptionPreview) return@LaunchedEffect
        while (true) {
            sampledPlaybackPosMs = previewPlayer.currentPosition.coerceAtLeast(0L)
            delay(33L)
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
        hookTitle.castShadowStrength,
        hookTitle.castShadowDistance,
        hookTitle.castShadowSoftness,
        hookTitle.castShadowAngleDeg,
        hookTitle.shadowColorArgb,
        roomLighting,
    ) {
        if (needsBehindPersonPreview && hookTitle.castSubjectShadow) {
            SubjectMaskMath.SubjectCastShadowConfig.forTitle(hookTitle, 
                if (hookTitle.matchRoomLighting) roomLighting else null,
            )
        } else {
            null
        }
    }

    // Render the exact same unmasked base Bitmap that Media3 exports whenever hook title changes
    var renderedHookBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var baseHookPixels by remember { mutableStateOf<IntArray?>(null) }
    var renderedHookTiltDeg by remember { mutableFloatStateOf(0f) }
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
        hookTitle.horizonPerspectiveYawDeg,
        hookTitle.clipBehindHorizonLine,
        hookTitle.fontSizeScale,
        hookTitle.entranceTransition,
        hookTitle.exitTransition,
        hookTitle.matchRoomLighting,
        roomLighting,
        refDims,
    ) {
        if (!isPreviewingBrandedClip && hookTitle.isActive) {
            val targetTilt = hookTitle.resolvedHorizonLineTiltDeg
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
            renderedHookTiltDeg = targetTilt
        } else {
            renderedHookBitmap = null
            baseHookPixels = null
            renderedHookTiltDeg = 0f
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
        hookTitle.horizonPerspectiveYawDeg,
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
        hookTitle.horizonPerspectiveYawDeg,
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
                    SubjectMaskMath.SubjectCastShadowConfig.forTitle(hookTitle, 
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
        hookTitle.horizonPerspectiveYawDeg,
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
                    SubjectMaskMath.SubjectCastShadowConfig.forTitle(hookTitle, 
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
        hookTitle.horizonPerspectiveYawDeg,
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
                        SubjectMaskMath.SubjectCastShadowConfig.forTitle(hookTitle, 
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

    // Adaptive 3-height preview theater:
    //  1) Hero (expanded): tall preview (~300-360dp portrait) for inspecting 3D depth & dragging handles
    //  2) Live-Adjust (mid): balanced height (~236dp) when a fine-tune slider dock is pinned underneath
    //  3) Mini-Bar (collapsed / IME): sleek 76dp bar with live thumbnail on left + controls on right
    val imeBlend by animateFloatAsState(
        targetValue = if (compactForIme) 1f else 0f,
        label = "previewImeBlend",
    )
    val adjustBlend by animateFloatAsState(
        targetValue = if (isLiveAdjustDockOpen && !compactForIme) 1f else 0f,
        label = "previewAdjustBlend",
    )
    val clampedCollapse = collapseFraction.coerceIn(0f, 1f)
    val effectiveCollapse = maxOf(clampedCollapse, imeBlend)
    val expandedHeight = if (isPortraitVideo) {
        heroMaxHeight ?: 330.dp
    } else {
        ((heroMaxHeight ?: 330.dp) * 0.65f).coerceIn(190.dp, 240.dp)
    }
    val liveAdjustHeight = if (isPortraitVideo) 236.dp else 174.dp
    val collapsedHeight = 76.dp
    val baseExpandedHeight = lerp(expandedHeight, liveAdjustHeight, adjustBlend)
    val stageHeight = lerp(baseExpandedHeight, collapsedHeight, effectiveCollapse)
    val isCompact = effectiveCollapse > 0.55f
    val heroOverlaysAlpha = (1f - (effectiveCollapse - 0.18f) / 0.32f).coerceIn(0f, 1f)
    val miniBarAlpha = ((effectiveCollapse - 0.52f) / 0.34f).coerceIn(0f, 1f)
    val canTapToExpand = clampedCollapse > 0.35f && !compactForIme && onRequestExpand != null
    val overlayPadding = if (isCompact) 6.dp else 8.dp

    BoxWithConstraints(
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
        val stageMaxW = maxWidth
        val stageMaxH = maxHeight
        val frameVerticalPad = when {
            isCompact -> 4.dp
            !isPortraitVideo -> 0.dp
            else -> 8.dp
        }
        val availFrameH = (stageMaxH - frameVerticalPad * 2).coerceAtLeast(32.dp)
        val availFrameW = stageMaxW
        val fitByHeightW = availFrameH * aspectRatio
        val (targetW, targetH) = if (fitByHeightW <= availFrameW) {
            fitByHeightW to availFrameH
        } else {
            availFrameW to (availFrameW / aspectRatio)
        }
        val centeredStartX = ((stageMaxW - targetW) / 2f).coerceAtLeast(0.dp)
        val frameStartX = lerp(centeredStartX, 8.dp, effectiveCollapse)
        val miniBarContentStartX = (8.dp + targetW + 10.dp).coerceAtMost(stageMaxW * 0.55f)

        // Exact-aspect-ratio Video Frame (glides smoothly from centered Hero to left-docked Mini-Bar)
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = frameStartX)
                .width(targetW)
                .height(targetH)
                .clip(RoundedCornerShape(if (isPortraitVideo || isCompact) 8.dp else 14.dp))
                .background(Color.Black)
                .then(
                    if (isPortraitVideo || isCompact) {
                        Modifier.border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp),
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
                        (
                            android.view.LayoutInflater.from(ctx)
                                .inflate(com.uppergrades.videoprodpro.R.layout.assembly_preview_player_view, null, false) as PlayerView
                            ).apply {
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

                    val liveTiltDeltaDeg = if (hookTitle.isHorizonAligned) {
                        hookTitle.resolvedHorizonLineTiltDeg - renderedHookTiltDeg
                    } else {
                        0f
                    }
                    Image(
                        bitmap = bmpImage,
                        contentDescription = "Opening hook title preview",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = topOffsetY)
                            .width(displayW)
                            .height(displayH)
                            .graphicsLayer {
                                if (abs(liveTiltDeltaDeg) > 0.05f) {
                                    rotationZ = liveTiltDeltaDeg
                                }
                            },
                    )
                }

                // Interactive 2-Point Drag Handles + Alignment Guide Line for "Snap to Line"
                if (!isPreviewingBrandedClip && hookTitle.isActive && hookTitle.isHorizonAligned) {
                    val yFrac = hookTitle.resolvedHorizonLineYFraction
                    val tiltDeg = hookTitle.resolvedHorizonLineTiltDeg
                    val lineColor = if (hookTitle.clipBehindHorizonLine) DirectionStartAmber else StudioTertiary
                    val haptics = LocalHapticFeedback.current
                    val density = LocalDensity.current
                    val latestHookTitle by rememberUpdatedState(hookTitle)
                    val latestOnUpdateHorizonLine by rememberUpdatedState(onUpdateHorizonLine)
                    var activeDragTarget by remember { mutableStateOf(HorizonDragTarget.NONE) }
                    val canDragHandles = !isCompact && onUpdateHorizonLine != null

                    val handleHitRadiusPx = with(density) { 26.dp.toPx() }
                    val lineHitTolerancePx = with(density) { 18.dp.toPx() }
                    val handleRadiusPx = with(density) { 7.dp.toPx() }
                    val activeHandleRadiusPx = with(density) { 9.5.dp.toPx() }
                    val handleRingStrokePx = with(density) { 2.2.dp.toPx() }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (canDragHandles) {
                                    Modifier.pointerInput(Unit) {
                                        var leftYFrac = 0.56f
                                        var rightYFrac = 0.56f
                                        var dragCenterYFrac = 0.56f
                                        var dragTiltDeg = 0f
                                        var wasSnappedLevel = false

                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                val h = size.height.toFloat().coerceAtLeast(1f)
                                                val curY = latestHookTitle.resolvedHorizonLineYFraction
                                                val curTilt = latestHookTitle.resolvedHorizonLineTiltDeg
                                                val endpoints = HorizonHandleMath.endpointsFromLine(
                                                    yFraction = curY,
                                                    tiltDeg = curTilt,
                                                    frameWidthPx = w,
                                                    frameHeightPx = h,
                                                )
                                                val leftPt = Offset(
                                                    HorizonHandleMath.LEFT_HANDLE_X_FRACTION * w,
                                                    endpoints.leftYFraction * h,
                                                )
                                                val rightPt = Offset(
                                                    HorizonHandleMath.RIGHT_HANDLE_X_FRACTION * w,
                                                    endpoints.rightYFraction * h,
                                                )
                                                val target = HorizonHandleMath.hitTestHandle(
                                                    touchX = startOffset.x,
                                                    touchY = startOffset.y,
                                                    leftPtX = leftPt.x,
                                                    leftPtY = leftPt.y,
                                                    rightPtX = rightPt.x,
                                                    rightPtY = rightPt.y,
                                                    handleHitRadiusPx = handleHitRadiusPx,
                                                    lineHitTolerancePx = lineHitTolerancePx,
                                                )
                                                activeDragTarget = target
                                                if (target != HorizonDragTarget.NONE) {
                                                    leftYFrac = endpoints.leftYFraction
                                                    rightYFrac = endpoints.rightYFraction
                                                    dragCenterYFrac = curY
                                                    dragTiltDeg = curTilt
                                                    wasSnappedLevel = abs(curTilt) < 0.05f
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = { activeDragTarget = HorizonDragTarget.NONE },
                                            onDragCancel = { activeDragTarget = HorizonDragTarget.NONE },
                                            onDrag = { change, dragAmount ->
                                                val target = activeDragTarget
                                                if (target == HorizonDragTarget.NONE) return@detectDragGestures
                                                change.consume()
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                val h = size.height.toFloat().coerceAtLeast(1f)
                                                val dyFrac = dragAmount.y / h

                                                val (nextY, nextTilt) = if (target == HorizonDragTarget.LEFT_HANDLE) {
                                                    leftYFrac = (leftYFrac + dyFrac).coerceIn(0.08f, 0.92f)
                                                    HorizonHandleMath.lineFromEndpoints(
                                                        leftYFraction = leftYFrac,
                                                        rightYFraction = rightYFrac,
                                                        frameWidthPx = w,
                                                        frameHeightPx = h,
                                                    )
                                                } else if (target == HorizonDragTarget.RIGHT_HANDLE) {
                                                    rightYFrac = (rightYFrac + dyFrac).coerceIn(0.08f, 0.92f)
                                                    HorizonHandleMath.lineFromEndpoints(
                                                        leftYFraction = leftYFrac,
                                                        rightYFraction = rightYFrac,
                                                        frameWidthPx = w,
                                                        frameHeightPx = h,
                                                    )
                                                } else {
                                                    val shifted = HorizonHandleMath.shiftLineVertically(
                                                        yFraction = dragCenterYFrac,
                                                        deltaYFraction = dyFrac,
                                                        tiltDeg = dragTiltDeg,
                                                    )
                                                    dragCenterYFrac = shifted.first
                                                    shifted
                                                }

                                                val isSnappedLevel = abs(nextTilt) < 0.05f
                                                if (isSnappedLevel && !wasSnappedLevel && target != HorizonDragTarget.CENTER_LINE) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                wasSnappedLevel = isSnappedLevel
                                                latestOnUpdateHorizonLine?.invoke(nextY, nextTilt)
                                            },
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val yPx = size.height * yFrac
                            val dy = (size.width * 0.5f) *
                                kotlin.math.tan(Math.toRadians(tiltDeg.toDouble())).toFloat()
                            val startPt = Offset(0f, yPx - dy)
                            val endPt = Offset(size.width, yPx + dy)
                            val isDraggingAny = activeDragTarget != HorizonDragTarget.NONE
                            val perspYawDeg = hookTitle.resolvedHorizonPerspectiveYawDeg

                            // Subtle receding perspective plane guide above the aligned surface line
                            if (abs(perspYawDeg) >= 0.5f) {
                                val guideEndpoints = HorizonHandleMath.endpointsFromLine(
                                    yFraction = yFrac,
                                    tiltDeg = tiltDeg,
                                    frameWidthPx = size.width,
                                    frameHeightPx = size.height,
                                )
                                val gLeftX = HorizonHandleMath.LEFT_HANDLE_X_FRACTION * size.width
                                val gLeftY = guideEndpoints.leftYFraction * size.height
                                val gRightX = HorizonHandleMath.RIGHT_HANDLE_X_FRACTION * size.width
                                val gRightY = guideEndpoints.rightYFraction * size.height
                                val trap = HorizonPerspectiveMath.projectTrapezoidGuide(
                                    leftX = gLeftX,
                                    leftY = gLeftY,
                                    rightX = gRightX,
                                    rightY = gRightY,
                                    baseGuideHeightPx = (size.height * 0.14f).coerceIn(28f, 110f),
                                    yawDeg = perspYawDeg,
                                    focalPx = HorizonPerspectiveMath.resolveFocalPx(
                                        size.width.roundToInt().coerceAtLeast(360),
                                        size.height.roundToInt().coerceAtLeast(360),
                                    ),
                                )
                                val guidePath = Path().apply {
                                    moveTo(trap.bottomLeftX, trap.bottomLeftY)
                                    lineTo(trap.topLeftX, trap.topLeftY)
                                    lineTo(trap.topRightX, trap.topRightY)
                                    lineTo(trap.bottomRightX, trap.bottomRightY)
                                    close()
                                }
                                drawPath(
                                    path = guidePath,
                                    color = lineColor.copy(alpha = 0.10f),
                                )
                                drawLine(
                                    color = lineColor.copy(alpha = 0.55f),
                                    start = Offset(trap.topLeftX, trap.topLeftY),
                                    end = Offset(trap.topRightX, trap.topRightY),
                                    strokeWidth = 1.6f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                                )
                                drawLine(
                                    color = lineColor.copy(alpha = 0.40f),
                                    start = Offset(trap.bottomLeftX, trap.bottomLeftY),
                                    end = Offset(trap.topLeftX, trap.topLeftY),
                                    strokeWidth = 1.4f,
                                )
                                drawLine(
                                    color = lineColor.copy(alpha = 0.40f),
                                    start = Offset(trap.bottomRightX, trap.bottomRightY),
                                    end = Offset(trap.topRightX, trap.topRightY),
                                    strokeWidth = 1.4f,
                                )
                            }

                            drawLine(
                                color = Color.Black.copy(alpha = if (isDraggingAny) 0.72f else 0.55f),
                                start = startPt,
                                end = endPt,
                                strokeWidth = if (isDraggingAny) 5f else 4f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                            )
                            drawLine(
                                color = lineColor.copy(alpha = if (isDraggingAny) 1f else 0.92f),
                                start = startPt,
                                end = endPt,
                                strokeWidth = if (isDraggingAny) 3.0f else 2.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                            )

                            if (canDragHandles) {
                                val endpoints = HorizonHandleMath.endpointsFromLine(
                                    yFraction = yFrac,
                                    tiltDeg = tiltDeg,
                                    frameWidthPx = size.width,
                                    frameHeightPx = size.height,
                                )
                                val leftCenter = Offset(
                                    HorizonHandleMath.LEFT_HANDLE_X_FRACTION * size.width,
                                    endpoints.leftYFraction * size.height,
                                )
                                val rightCenter = Offset(
                                    HorizonHandleMath.RIGHT_HANDLE_X_FRACTION * size.width,
                                    endpoints.rightYFraction * size.height,
                                )

                                fun drawHandle(center: Offset, isActive: Boolean) {
                                    val r = if (isActive) activeHandleRadiusPx else handleRadiusPx
                                    // Soft outer halo while dragging so finger never obscures anchor
                                    if (isActive) {
                                        drawCircle(
                                            color = lineColor.copy(alpha = 0.28f),
                                            radius = r * 1.95f,
                                            center = center,
                                        )
                                    }
                                    drawCircle(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        radius = r + handleRingStrokePx * 0.75f,
                                        center = center,
                                    )
                                    drawCircle(
                                        color = if (isActive) lineColor else Color.White,
                                        radius = r,
                                        center = center,
                                    )
                                    drawCircle(
                                        color = if (isActive) Color.White else lineColor,
                                        radius = r,
                                        center = center,
                                        style = Stroke(width = handleRingStrokePx),
                                    )
                                    drawCircle(
                                        color = if (isActive) Color.White else lineColor,
                                        radius = r * 0.34f,
                                        center = center,
                                    )
                                }

                                drawHandle(leftCenter, activeDragTarget == HorizonDragTarget.LEFT_HANDLE)
                                drawHandle(rightCenter, activeDragTarget == HorizonDragTarget.RIGHT_HANDLE)
                            }
                        }

                        // Compact floating HUD readout while dragging height / angle
                        if (activeDragTarget != HorizonDragTarget.NONE) {
                            val angleText = if (abs(tiltDeg) < 0.1f) {
                                "Level 0°"
                            } else {
                                String.format(Locale.US, "%+.1f°", tiltDeg)
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp),
                            ) {
                                Text(
                                    text = "${(yFrac * 100f).roundToInt()}% · $angleText",
                                    color = lineColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                // True-to-frame creator-style caption preview (matches style & Social Safe / Bottom anchor)
                if (!isPreviewingBrandedClip && burnCaptions && !captionSpokenScript.isNullOrBlank()) {
                    val sampleWords = remember(captionSpokenScript) {
                        // First caption exactly as the export will split it
                        SubtitleGenerator.splitIntoCaptionChunks(captionSpokenScript)
                            .firstOrNull()
                            ?.split(" ")
                            .orEmpty()
                    }
                    if (sampleWords.isNotEmpty()) {
                        val density = LocalDensity.current
                        val minFramePx = with(density) { minOf(frameW, frameH).toPx() }
                        val bottomInset = when (captionPosition) {
                            CaptionPosition.SOCIAL_SAFE -> frameH * 0.21f
                            CaptionPosition.CLASSIC_BOTTOM -> frameH * 0.075f
                        }

                        when (captionStyle) {
                            CaptionStyle.BOLD_POP -> {
                                val activeWordIdx = ((sampledPlaybackPosMs / 420L).toInt())
                                    .coerceAtLeast(0) % sampleWords.size
                                val popSp = with(density) { (minFramePx * 0.058f).coerceIn(18f, 48f).toSp() }
                                val annotated = buildAnnotatedString {
                                    sampleWords.forEachIndexed { idx, w ->
                                        if (idx > 0) append(" ")
                                        val upper = w.uppercase()
                                        if (idx == activeWordIdx) {
                                            withStyle(
                                                SpanStyle(
                                                    color = Color(0xFFFFD64F),
                                                    background = Color(0xC410121C),
                                                    fontWeight = FontWeight.Black,
                                                ),
                                            ) {
                                                append(" $upper ")
                                            }
                                        } else {
                                            withStyle(
                                                SpanStyle(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Black,
                                                ),
                                            ) {
                                                append(upper)
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = annotated,
                                    style = TextStyle(
                                        fontSize = popSp,
                                        lineHeight = popSp * 1.18f,
                                        textAlign = TextAlign.Center,
                                        shadow = Shadow(
                                            color = Color.Black,
                                            offset = Offset(0f, 3f),
                                            blurRadius = 8f,
                                        ),
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 10.dp)
                                        .padding(bottom = bottomInset),
                                )
                            }

                            CaptionStyle.MINIMAL_SHADOW -> {
                                val captionSp = with(density) { (minFramePx * 0.052f).coerceIn(18f, 44f).toSp() }
                                Text(
                                    text = sampleWords.joinToString(" "),
                                    style = TextStyle(
                                        color = Color.White,
                                        fontSize = captionSp,
                                        lineHeight = captionSp * 1.18f,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        shadow = Shadow(
                                            color = Color.Black,
                                            offset = Offset(0f, 3f),
                                            blurRadius = 7f,
                                        ),
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 10.dp)
                                        .padding(bottom = bottomInset),
                                )
                            }

                            CaptionStyle.CLEAN_BOX -> {
                                val captionSp = with(density) { (minFramePx * 0.050f).coerceIn(18f, 42f).toSp() }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 8.dp)
                                        .padding(bottom = bottomInset),
                                ) {
                                    Text(
                                        text = sampleWords.joinToString(" "),
                                        color = Color.White,
                                        fontSize = captionSp,
                                        lineHeight = captionSp * 1.18f,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
        }

        // Mini-Bar horizontal layout (shown when scrolled compact or typing so controls never cover the thumbnail)
        if (miniBarAlpha > 0.02f) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = miniBarContentStartX, end = 8.dp)
                    .graphicsLayer { alpha = miniBarAlpha },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = badgeText.ifBlank { "Live Preview" },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val miniStatus = buildList {
                        add(orientationTag)
                        if (!isPreviewingBrandedClip && hookTitle.isActive) {
                            add(if (hookTitle.placeBehindPerson) "Behind You" else "3D Hook")
                        }
                        if (canTapToExpand) add("Tap to expand")
                    }.joinToString(" · ")
                    Text(
                        text = miniStatus,
                        color = StudioTertiary.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = CircleShape,
                ) {
                    IconButton(
                        onClick = onTogglePlaying,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = CircleShape,
                ) {
                    IconButton(
                        onClick = onToggleMuted,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (isMuted) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (canTapToExpand) {
                    Surface(
                        color = StudioTertiary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onRequestExpand?.invoke() },
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Expand video preview",
                            tint = StudioTertiary,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .size(16.dp),
                        )
                    }
                }
            }
        }

        // Expanded Hero corner overlays (smoothly fade out as the preview shrinks into the Mini-Bar)
        if (heroOverlaysAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = heroOverlaysAlpha },
            ) {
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = orientationTag,
                            color = StudioTertiary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = badgeText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Bottom-left preview pills: 1-tap Behind You depth toggle + Sliders button when Snap to Surface is active
                val showBehindPersonPill = !isPreviewingBrandedClip &&
                    hookTitle.isActive &&
                    (onToggleBehindPerson != null || needsBehindPersonPreview)
                val showLineSlidersPill = !isPreviewingBrandedClip &&
                    hookTitle.isActive &&
                    hookTitle.isHorizonAligned &&
                    onToggleLineSliders != null
                if (showBehindPersonPill || showLineSlidersPill) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(overlayPadding),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showBehindPersonPill) {
                            val isBehind = hookTitle.placeBehindPerson
                            Surface(
                                color = if (isBehind) {
                                    StudioTertiary.copy(alpha = 0.92f)
                                } else {
                                    Color.Black.copy(alpha = 0.74f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = if (onToggleBehindPerson != null) {
                                    Modifier.clickable { onToggleBehindPerson() }
                                } else {
                                    Modifier
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = if (isBehind) "Text behind person on" else "Place text behind person",
                                        tint = if (isBehind) Color.Black else StudioTertiary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = when {
                                            isBehind && activePreviewMask == null && isExtractingPreviewMask -> "Masking…"
                                            isBehind -> "Behind You"
                                            else -> "Behind You?"
                                        },
                                        color = if (isBehind) Color.Black else Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        if (showLineSlidersPill) {
                            Surface(
                                color = if (isLineSlidersOpen) {
                                    StudioTertiary.copy(alpha = 0.94f)
                                } else {
                                    Color.Black.copy(alpha = 0.74f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { onToggleLineSliders?.invoke() },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = if (isLineSlidersOpen) "Hide line sliders" else "Adjust line sliders",
                                        tint = if (isLineSlidersOpen) Color.Black else StudioTertiary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (isLineSlidersOpen) "Hide sliders" else "Sliders",
                                        color = if (isLineSlidersOpen) Color.Black else Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Top-right controls: Before/After compare toggle
                if (hasActiveColorTransform) {
                    Surface(
                        color = if (showOriginal) {
                            DirectionStartAmber.copy(alpha = 0.90f)
                        } else {
                            StudioTertiary.copy(alpha = 0.90f)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(overlayPadding)
                            .clickable { onToggleShowOriginal() },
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

                // Play/Pause + Mute controls (bottom-right of outer stage)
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
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = CircleShape,
                    ) {
                        IconButton(
                            onClick = onToggleMuted,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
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
