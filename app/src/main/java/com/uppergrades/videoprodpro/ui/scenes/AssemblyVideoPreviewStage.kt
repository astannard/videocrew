package com.uppergrades.videoprodpro.ui.scenes

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.uppergrades.videoprodpro.domain.RoomLightingAnalyzer
import com.uppergrades.videoprodpro.domain.RoomLightingProfile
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
 * Title using the exact same [HookTitleRenderer.renderBitmap] pipeline and NDC vertical anchor
 * used during final Media3 export — giving 100% WYSIWYG text size, wrapping, and placement.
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
    burnCaptions: Boolean,
    captionSpokenScript: String?,
) {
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

    // Render the exact same Bitmap that Media3 exports whenever hook title config or dimensions change
    var renderedHookBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.textColorArgb,
        hookTitle.style,
        hookTitle.position,
        hookTitle.fontSizeScale,
        hookTitle.entranceTransition,
        hookTitle.exitTransition,
        hookTitle.matchRoomLighting,
        roomLighting,
        refDims,
    ) {
        val prev = renderedHookBitmap
        if (!isPreviewingBrandedClip && hookTitle.isActive) {
            val fresh = withContext(Dispatchers.Default) {
                val usesVolumetric = hookTitle.exitTransition == HookTitleExitTransition.UNSTICK_DROP ||
                    hookTitle.entranceTransition != HookTitleEntranceTransition.SOFT_FADE
                if (usesVolumetric) {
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
            }
            renderedHookBitmap = fresh
        } else {
            renderedHookBitmap = null
        }
        if (prev != null && prev !== renderedHookBitmap && !prev.isRecycled) {
            prev.recycle()
        }
    }

    // Live volumetric 3D animation preview (entrance: 3D Wall Snap / Word Pop, or exit: Peel & Drop)
    var activeEntranceFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeDropFrameBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(
        entrancePreviewReplayToken,
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.textColorArgb,
        hookTitle.style,
        hookTitle.position,
        hookTitle.fontSizeScale,
        hookTitle.entranceTransition,
        hookTitle.matchRoomLighting,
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
        var useA = true
        try {
            val startNanos = System.nanoTime()
            while (true) {
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                val progress = (elapsedMs.toFloat() / enterDurationMs.toFloat()).coerceIn(0f, 1f)
                val target = if (useA) bufA else bufB
                useA = !useA
                withContext(Dispatchers.Default) {
                    target.eraseColor(AndroidColor.TRANSPARENT)
                    scene.drawEntranceFrame(
                        canvas = AndroidCanvas(target),
                        entranceProgress = progress,
                        transition = hookTitle.entranceTransition,
                    )
                }
                activeEntranceFrameBitmap = target
                if (progress >= 1f) break
                delay(33L)
            }
            delay(220L)
        } finally {
            activeEntranceFrameBitmap = null
            if (!bufA.isRecycled) bufA.recycle()
            if (!bufB.isRecycled) bufB.recycle()
        }
    }

    LaunchedEffect(
        exitPreviewReplayToken,
        isPreviewingBrandedClip,
        hookTitle.enabled,
        hookTitle.trimmedText,
        hookTitle.textColorArgb,
        hookTitle.style,
        hookTitle.position,
        hookTitle.fontSizeScale,
        hookTitle.exitTransition,
        hookTitle.dropMotionBlur,
        hookTitle.matchRoomLighting,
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
        var useA = true
        try {
            val startNanos = System.nanoTime()
            while (true) {
                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                val progress = (elapsedMs.toFloat() / dropDurationMs.toFloat()).coerceIn(0f, 1f)
                val target = if (useA) bufA else bufB
                useA = !useA
                withContext(Dispatchers.Default) {
                    target.eraseColor(AndroidColor.TRANSPARENT)
                    scene.drawDropFrame(AndroidCanvas(target), progress)
                }
                activeDropFrameBitmap = target
                if (progress >= 1f) break
                delay(33L)
            }
            delay(240L)
        } finally {
            activeDropFrameBitmap = null
            if (!bufA.isRecycled) bufA.recycle()
            if (!bufB.isRecycled) bufB.recycle()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            renderedHookBitmap?.let { if (!it.isRecycled) it.recycle() }
            renderedHookBitmap = null
        }
    }

    // Outer dark theater stage: tall enough for portrait video to feel crisp & unmistakably vertical
    val stageHeight = if (isPortraitVideo) 300.dp else 210.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(stageHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0D1017)),
    ) {
        // Centered exact-aspect-ratio Video Frame (zero black pillarboxes inside the frame!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (isPortraitVideo) 8.dp else 0.dp),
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

                // Pixel-exact WYSIWYG Opening Hook Title overlay (or live 3D entrance / Peel & Drop animation)
                val animBmp = activeEntranceFrameBitmap ?: activeDropFrameBitmap
                val hookBmp = renderedHookBitmap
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
                    val centerY = frameH * (1f - hookTitle.position.ndcAnchorY) * 0.5f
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
                .padding(8.dp),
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

        // Before / After compare toggle (top-right of outer stage)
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
                    .padding(8.dp)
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
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = CircleShape,
            ) {
                IconButton(
                    onClick = onTogglePlaying,
                    modifier = Modifier.size(34.dp),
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
                    modifier = Modifier.size(34.dp),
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
