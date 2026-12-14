package com.uppergrades.videoprodpro.camera

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.domain.CaptionSegmentInput
import com.uppergrades.videoprodpro.domain.ClipAudioAnalyzer
import com.uppergrades.videoprodpro.domain.ClipAudioEnhancerProcessor
import com.uppergrades.videoprodpro.domain.ClipSilenceTrimmer
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.DuckingMusicAudioProcessor
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.ShotColorMatcher
import com.uppergrades.videoprodpro.domain.SkinToneColorLut
import com.uppergrades.videoprodpro.domain.SubtitleGenerator
import com.uppergrades.videoprodpro.domain.TimedCaptionBitmapOverlay
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class AssemblyInputClip(
    val file: File,
    val title: String,
    val spokenScript: String = "",
    val startHoldSeconds: Float = 0f,
    val endHoldSeconds: Float = 0f,
    val preserveSilence: Boolean = false,
    val explicitTrimStartMs: Long? = null,
    val explicitTrimEndMs: Long? = null,
    val shotColorCorrection: ShotColorCorrection? = null,
)

data class AssemblyProgress(
    val stage: String,
    val progressFraction: Float,
    val clipIndex: Int = 0,
    val totalClips: Int = 0,
)

data class ClipAssemblySummary(
    val title: String,
    val keptDurationMs: Long,
    val trimmedStartMs: Long,
    val trimmedEndMs: Long,
    val keptFullClip: Boolean,
)

data class AssembledVideoResult(
    val filePath: String,
    val displayName: String,
    val sceneTitle: String,
    val clipCount: Int,
    val totalDurationMs: Long,
    val trimmedSilenceMs: Long,
    val clipSummaries: List<ClipAssemblySummary> = emptyList(),
    val colorGrade: VideoColorGrade = VideoColorGrade(),
    val matchedColorAcrossShots: Boolean = false,
    val introName: String? = null,
    val outroName: String? = null,
    val musicName: String? = null,
    val matchedAudioLoudness: Boolean = false,
    val windFilterApplied: Boolean = false,
    val burnedCaptions: Boolean = false,
    val srtFilePath: String? = null,
    val srtDisplayName: String? = null,
    val captionCount: Int = 0,
)

/**
 * Full post-filming video assembly pipeline powered by Jetpack Media3 Transformer:
 * - Optional untouched branded Intro & Outro clips (resolution-matched without grading)
 * - Automatic silence cropping OR user-nudged explicit start/end trim bounds per shot
 * - Per-shot white-balance/exposure matching + selective skin-tone/warmth GPU 3D LUTs
 * - Per-clip audio loudness matching (-16 dBFS active speech + soft limiter), 85 Hz outdoor
 *   wind high-pass filter, and 30 ms boundary micro-fades to eliminate cut clicks
 * - Optional looping background music bed with automatic ducking under speech windows
 * - Companion `.srt` subtitle export + optional GPU burned-in lower-third captions
 */
class SceneVideoAssembler(private val context: Context) {

    @OptIn(UnstableApi::class)
    suspend fun assembleScene(
        sceneTitle: String,
        clips: List<AssemblyInputClip>,
        outputFile: File,
        autoCropSilence: Boolean = true,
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
        exportSrt: Boolean = true,
        onProgress: (AssemblyProgress) -> Unit = {},
    ): AssembledVideoResult {
        val validClips = clips.filter { it.file.exists() && it.file.length() > 0L }
        require(validClips.isNotEmpty()) { "No recorded clips found to assemble" }

        val validIntroFile = introClip?.let { File(it.filePath) }?.takeIf { it.exists() && it.length() > 0L }
        val activeIntro = if (validIntroFile != null) introClip else null

        val validOutroFile = outroClip?.let { File(it.filePath) }?.takeIf { it.exists() && it.length() > 0L }
        val activeOutro = if (validOutroFile != null) outroClip else null

        val validMusicFile = musicTrack?.let { File(it.filePath) }?.takeIf { it.exists() && it.length() > 0L }
        val activeMusic = if (validMusicFile != null) musicTrack else null

        val totalOutputClips = validClips.size +
            (if (activeIntro != null) 1 else 0) +
            (if (activeOutro != null) 1 else 0)

        var totalTrimmedMs = 0L
        val clipSummaries = mutableListOf<ClipAssemblySummary>()
        val speechIntervalsMs = mutableListOf<LongRange>()
        val captionSegments = mutableListOf<CaptionSegmentInput>()
        val shouldMatchColors = matchColorAcrossShots && validClips.size >= 2

        // Step 1: Compute per-shot color match corrections if enabled and not already precomputed
        val correctionsByIndex: Map<Int, ShotColorCorrection> = if (shouldMatchColors) {
            val allPrecomputed = validClips.all { it.shotColorCorrection != null }
            if (allPrecomputed) {
                validClips.mapIndexed { idx, clip ->
                    idx to (clip.shotColorCorrection ?: ShotColorCorrection.IDENTITY)
                }.toMap()
            } else {
                onProgress(
                    AssemblyProgress(
                        stage = "Matching color balance across ${validClips.size} shots…",
                        progressFraction = 0.05f,
                        clipIndex = 0,
                        totalClips = validClips.size,
                    ),
                )
                withContext(Dispatchers.IO) {
                    val profiles = validClips.mapIndexedNotNull { idx, clip ->
                        ShotColorMatcher.analyzeVideoFile(clip.file)?.let { idx.toString() to it }
                    }.toMap()
                    val computed = ShotColorMatcher.computeCorrections(profiles)
                    validClips.indices.associateWith { idx ->
                        computed[idx.toString()] ?: ShotColorCorrection.IDENTITY
                    }
                }
            }
        } else {
            emptyMap()
        }

        // Step 2: Prepare Intro + Filmed Shots (trim, audio polish, per-clip LUT) + Outro
        var anyColorEffect = false
        var timelineCursorMs = 0L
        val targetDims = withContext(Dispatchers.IO) {
            readDisplayDimensions(validClips.first().file)
        }

        val editedItems = withContext(Dispatchers.IO) {
            val items = mutableListOf<EditedMediaItem>()

            // 2a. Optional Branded Intro Clip (untouched, resolution-matched)
            if (activeIntro != null && validIntroFile != null) {
                onProgress(
                    AssemblyProgress(
                        stage = "Prepending intro \"${activeIntro.name}\"…",
                        progressFraction = 0.06f,
                        clipIndex = 1,
                        totalClips = totalOutputClips,
                    ),
                )
                val introDims = readDisplayDimensions(validIntroFile)
                val introVideoEffects = mutableListOf<Effect>()
                if (targetDims != null && introDims != null && targetDims != introDims) {
                    introVideoEffects += Presentation.createForWidthAndHeight(
                        targetDims.first,
                        targetDims.second,
                        Presentation.LAYOUT_SCALE_TO_FIT,
                    )
                }
                val introDur = readDurationMs(validIntroFile)
                clipSummaries += ClipAssemblySummary(
                    title = "Intro: ${activeIntro.name}",
                    keptDurationMs = introDur,
                    trimmedStartMs = 0L,
                    trimmedEndMs = 0L,
                    keptFullClip = true,
                )
                timelineCursorMs += introDur
                val introItemBuilder = EditedMediaItem.Builder(
                    MediaItem.Builder().setUri(Uri.fromFile(validIntroFile)).build(),
                )
                if (introVideoEffects.isNotEmpty()) {
                    introItemBuilder.setEffects(Effects(emptyList(), introVideoEffects))
                }
                items += introItemBuilder.build()
            }

            // 2b. Filmed Shots
            validClips.forEachIndexed { idx, clip ->
                val hasExplicitTrim = clip.explicitTrimStartMs != null && clip.explicitTrimEndMs != null
                val shouldAutoCrop = !hasExplicitTrim && autoCropSilence && !clip.preserveSilence
                onProgress(
                    AssemblyProgress(
                        stage = when {
                            hasExplicitTrim -> "Preparing trimmed clip ${idx + 1} of ${validClips.size}…"
                            shouldAutoCrop -> "Analyzing & polishing clip ${idx + 1} of ${validClips.size}…"
                            else -> "Preparing clip ${idx + 1} of ${validClips.size}…"
                        },
                        progressFraction = 0.07f + ((idx + 1).toFloat() / validClips.size.toFloat()) * 0.18f,
                        clipIndex = idx + 1,
                        totalClips = validClips.size,
                    ),
                )

                val totalDur = readDurationMs(clip.file)
                val trimStartMs: Long
                val trimEndMs: Long
                if (hasExplicitTrim && totalDur > 0L) {
                    val s = clip.explicitTrimStartMs!!.coerceIn(0L, totalDur)
                    val e = clip.explicitTrimEndMs!!.coerceIn(s, totalDur)
                    if (e - s >= 200L) {
                        trimStartMs = s
                        trimEndMs = e
                    } else {
                        trimStartMs = 0L
                        trimEndMs = totalDur
                    }
                } else if (shouldAutoCrop) {
                    val detected = ClipSilenceTrimmer.detectTrimRange(
                        file = clip.file,
                        startHoldSeconds = clip.startHoldSeconds,
                        endHoldSeconds = clip.endHoldSeconds,
                        cutTightness = cutTightness,
                    )
                    if (detected.totalDurationMs > 0L && detected.endMs > detected.startMs) {
                        trimStartMs = detected.startMs
                        trimEndMs = detected.endMs
                    } else {
                        trimStartMs = 0L
                        trimEndMs = totalDur
                    }
                } else {
                    trimStartMs = 0L
                    trimEndMs = totalDur
                }

                val keptDurMs = (trimEndMs - trimStartMs).coerceAtLeast(0L)
                val trimmedStart = trimStartMs.coerceAtLeast(0L)
                val trimmedEnd = (totalDur - trimEndMs).coerceAtLeast(0L)
                val trimmedThisClip = (trimmedStart + trimmedEnd).coerceAtLeast(0L)
                totalTrimmedMs += trimmedThisClip

                val mediaItemBuilder = MediaItem.Builder().setUri(Uri.fromFile(clip.file))
                if (totalDur > 0L && trimEndMs > trimStartMs && trimmedThisClip > 0L) {
                    mediaItemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs)
                            .setEndPositionMs(trimEndMs)
                            .build(),
                    )
                }

                clipSummaries += ClipAssemblySummary(
                    title = clip.title,
                    keptDurationMs = keptDurMs,
                    trimmedStartMs = trimmedStart,
                    trimmedEndMs = trimmedEnd,
                    keptFullClip = trimmedThisClip == 0L,
                )

                // Track spoken timeline windows for both auto-ducking music and subtitle cues
                if (clip.spokenScript.isNotBlank() && keptDurMs > 250L) {
                    speechIntervalsMs += timelineCursorMs..(timelineCursorMs + keptDurMs)
                    captionSegments += CaptionSegmentInput(
                        spokenScript = clip.spokenScript,
                        timelineStartMs = timelineCursorMs,
                        durationMs = keptDurMs,
                    )
                }
                timelineCursorMs += keptDurMs

                // Audio polish: per-clip loudness matching + optional 85 Hz wind filter + 30ms micro-fades
                val audioGain = if (matchAudioLoudness && !clip.preserveSilence && keptDurMs > 250L) {
                    ClipAudioAnalyzer.measureActiveSpeechRms(
                        file = clip.file,
                        startMs = trimStartMs,
                        endMs = if (trimEndMs > trimStartMs) trimEndMs else Long.MAX_VALUE,
                    ).recommendedGainLinear
                } else {
                    1.0f
                }
                val audioProcessors = mutableListOf<AudioProcessor>()
                audioProcessors += ClipAudioEnhancerProcessor(
                    gainLinear = audioGain,
                    enableWindFilter85Hz = windFilterEnabled,
                    clipDurationMs = keptDurMs,
                    microFadeMs = ClipAudioAnalyzer.DEFAULT_MICRO_FADE_MS,
                )

                // Dedicated per-clip 3D LUT (white-balance match + skin redness / warmth)
                val videoEffects = mutableListOf<Effect>()
                val shotCorrection = correctionsByIndex[idx] ?: ShotColorCorrection.IDENTITY
                val clipLut = SkinToneColorLut.createMedia3Effect(
                    grade = colorGrade,
                    shotCorrection = shotCorrection,
                    lutSize = SkinToneColorLut.EXPORT_LUT_SIZE,
                )
                if (clipLut != null) {
                    anyColorEffect = true
                    videoEffects += clipLut
                }

                val editedItemBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
                if (audioProcessors.isNotEmpty() || videoEffects.isNotEmpty()) {
                    editedItemBuilder.setEffects(Effects(audioProcessors, videoEffects))
                }
                items += editedItemBuilder.build()
            }

            // 2c. Optional Branded Outro Clip (untouched, resolution-matched)
            if (activeOutro != null && validOutroFile != null) {
                onProgress(
                    AssemblyProgress(
                        stage = "Appending outro \"${activeOutro.name}\"…",
                        progressFraction = 0.25f,
                        clipIndex = totalOutputClips,
                        totalClips = totalOutputClips,
                    ),
                )
                val outroDims = readDisplayDimensions(validOutroFile)
                val outroVideoEffects = mutableListOf<Effect>()
                if (targetDims != null && outroDims != null && targetDims != outroDims) {
                    outroVideoEffects += Presentation.createForWidthAndHeight(
                        targetDims.first,
                        targetDims.second,
                        Presentation.LAYOUT_SCALE_TO_FIT,
                    )
                }
                val outroDur = readDurationMs(validOutroFile)
                clipSummaries += ClipAssemblySummary(
                    title = "Outro: ${activeOutro.name}",
                    keptDurationMs = outroDur,
                    trimmedStartMs = 0L,
                    trimmedEndMs = 0L,
                    keptFullClip = true,
                )
                timelineCursorMs += outroDur
                val outroItemBuilder = EditedMediaItem.Builder(
                    MediaItem.Builder().setUri(Uri.fromFile(validOutroFile)).build(),
                )
                if (outroVideoEffects.isNotEmpty()) {
                    outroItemBuilder.setEffects(Effects(emptyList(), outroVideoEffects))
                }
                items += outroItemBuilder.build()
            }

            items
        }

        // Step 3: Generate companion .srt subtitles (Pro Studio Polish export)
        val captionCues = if (exportSrt || burnCaptions) {
            SubtitleGenerator.generateCues(captionSegments)
        } else {
            emptyList()
        }
        val srtFile: File? = if (exportSrt && captionCues.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                outputFile.parentFile?.mkdirs()
                val companion = File(outputFile.parentFile, "${outputFile.nameWithoutExtension}.srt")
                runCatching {
                    companion.writeText(SubtitleGenerator.formatSrt(captionCues))
                    companion
                }.getOrNull()
            }
        } else {
            null
        }

        // Step 4: Build Media3 Composition (main video/speech sequence + optional looping ducked music + optional burned captions)
        onProgress(
            AssemblyProgress(
                stage = "Assembling $totalOutputClips ${if (totalOutputClips == 1) "clip" else "clips"}…",
                progressFraction = 0.26f,
                clipIndex = totalOutputClips,
                totalClips = totalOutputClips,
            ),
        )

        val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
        val sequences = mutableListOf(videoSequence)

        if (activeMusic != null && validMusicFile != null && timelineCursorMs > 0L) {
            val duckingProcessor = DuckingMusicAudioProcessor(
                baseVolume = musicVolume.coerceIn(0.05f, 0.8f),
                speechIntervalsMs = speechIntervalsMs,
                totalDurationMs = timelineCursorMs,
            )
            val musicEditedItem = EditedMediaItem.Builder(
                MediaItem.Builder().setUri(Uri.fromFile(validMusicFile)).build(),
            )
                .setRemoveVideo(true)
                .setEffects(Effects(listOf(duckingProcessor), emptyList()))
                .build()
            val musicSequence = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                .addItem(musicEditedItem)
                .setIsLooping(true)
                .build()
            sequences += musicSequence
        }

        val compositionBuilder = Composition.Builder(sequences)
        val shouldBurnCaptions = burnCaptions && captionCues.isNotEmpty()
        if (shouldBurnCaptions) {
            val captionOverlay = TimedCaptionBitmapOverlay(
                cues = captionCues,
                videoWidth = targetDims?.first ?: 1080,
                videoHeight = targetDims?.second ?: 1920,
            )
            compositionBuilder.setEffects(
                Effects(emptyList(), listOf(OverlayEffect(listOf(captionOverlay)))),
            )
        }
        if (anyColorEffect || shouldBurnCaptions) {
            compositionBuilder.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
        }
        val composition = compositionBuilder.build()

        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) {
            runCatching { outputFile.delete() }
        }

        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var pollJob: kotlinx.coroutines.Job? = null
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(
                        object : Transformer.Listener {
                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult,
                            ) {
                                pollJob?.cancel()
                                if (cont.isActive) {
                                    onProgress(
                                        AssemblyProgress(
                                            stage = "Finishing…",
                                            progressFraction = 1f,
                                            clipIndex = totalOutputClips,
                                            totalClips = totalOutputClips,
                                        ),
                                    )
                                    cont.resume(Unit)
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException,
                            ) {
                                pollJob?.cancel()
                                if (cont.isActive) {
                                    cont.resumeWithException(exportException)
                                }
                            }
                        },
                    )
                    .build()

                cont.invokeOnCancellation {
                    pollJob?.cancel()
                    runCatching { transformer.cancel() }
                    runCatching { outputFile.delete() }
                }

                transformer.start(composition, outputFile.absolutePath)

                val progressHolder = ProgressHolder()
                pollJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                    while (isActive && cont.isActive) {
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val pct = progressHolder.progress.coerceIn(0, 100)
                            val overall = 0.26f + (pct / 100f) * 0.74f
                            onProgress(
                                AssemblyProgress(
                                    stage = "Assembling full video ($pct%)…",
                                    progressFraction = overall,
                                    clipIndex = totalOutputClips,
                                    totalClips = totalOutputClips,
                                ),
                            )
                        }
                        delay(150L)
                    }
                }
            }
        }

        val finalDurationMs = withContext(Dispatchers.IO) {
            readDurationMs(outputFile)
        }

        return AssembledVideoResult(
            filePath = outputFile.absolutePath,
            displayName = outputFile.name,
            sceneTitle = sceneTitle,
            clipCount = totalOutputClips,
            totalDurationMs = finalDurationMs,
            trimmedSilenceMs = totalTrimmedMs,
            clipSummaries = clipSummaries,
            colorGrade = colorGrade,
            matchedColorAcrossShots = shouldMatchColors,
            introName = activeIntro?.name,
            outroName = activeOutro?.name,
            musicName = activeMusic?.name,
            matchedAudioLoudness = matchAudioLoudness,
            windFilterApplied = windFilterEnabled,
            burnedCaptions = shouldBurnCaptions,
            srtFilePath = srtFile?.absolutePath,
            srtDisplayName = srtFile?.name,
            captionCount = captionCues.size,
        )
    }

    private fun readDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Returns the oriented display `(width, height)` of [file], accounting for rotation metadata. */
    private fun readDisplayDimensions(file: File): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: return null
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: return null
            if (width <= 0 || height <= 0) return null
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                height to width
            } else {
                width to height
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
