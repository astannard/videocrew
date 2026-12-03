package com.uppergrades.videoprodpro.domain

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

enum class AiTone(
    val displayName: String,
    val directionTone: String,
    val styleHint: String,
) {
    WARM_CONFIDENT(
        displayName = "Warm & Confident",
        directionTone = "warm",
        styleHint = "conversational, encouraging, clear, expert friend speaking directly to camera",
    ),
    ENERGETIC_SHORT(
        displayName = "Energetic Short",
        directionTone = "energetic",
        styleHint = "fast-paced, punchy short sentences, high-retention social video style",
    ),
    CALM_EXPLAINER(
        displayName = "Calm Explainer",
        directionTone = "calm",
        styleHint = "measured, reassuring, structured tutorial cadence with clean pauses",
    ),
    STORYTELLING(
        displayName = "Storytelling",
        directionTone = "engaged",
        styleHint = "vivid narrative arc with relatable setup, turning point, and memorable takeaway",
    ),
}

enum class AiScriptAction(val label: String) {
    GENERATE_FROM_IDEA("Generate Multi-Shot Script"),
    AUTO_DIRECT_SHOTS("Auto-Direct Shots"),
    GENERATE_HOOKS("3 Opening Hooks"),
    TIGHTEN_TO_DURATION("Tighten"),
    POLISH_DELIVERY("Polish Flow"),
}

enum class AiEngineUsed(val displayLabel: String) {
    CLOUD_GEMINI("Cloud Gemini"),
    ON_DEVICE_NANO("Gemini Nano (On-Device)"),
    OFFLINE_DIRECTOR("Offline VPML Director"),
}

enum class NanoModelAvailability(val displayLabel: String) {
    UNKNOWN("Checking…"),
    AVAILABLE("Ready on device"),
    DOWNLOADABLE("Available to download"),
    DOWNLOADING("Downloading…"),
    UNAVAILABLE("Not supported on this device"),
}

sealed interface NanoDownloadState {
    data object Idle : NanoDownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : NanoDownloadState {
        val progressFraction: Float
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    data object Completed : NanoDownloadState
    data class Error(val message: String) : NanoDownloadState
}

data class HookVariation(
    val style: String,
    val text: String,
)

data class AiScriptRequest(
    val action: AiScriptAction,
    val topicOrTitle: String = "",
    val notesOrScript: String = "",
    val targetDurationSec: Int = 45,
    val tone: AiTone = AiTone.WARM_CONFIDENT,
    val targetWpm: Int = TeleprompterSettings.DEFAULT_TARGET_WPM,
    val targetSecondsPerCut: Float = TeleprompterSettings.DEFAULT_TARGET_SECONDS_PER_CUT,
)

data class AiScriptResult(
    val vpmlScript: String,
    val suggestedTitle: String,
    val engineUsed: AiEngineUsed,
    val hooks: List<HookVariation> = emptyList(),
    val note: String? = null,
)

/**
 * Builds concise, ##-delimited prompts tailored for both Gemini Nano on-device
 * and Cloud Gemini, always targeting valid VPML v1.1 output.
 */
object AiPromptBuilder {

    private const val COMPACT_VPML_EXAMPLE = """---
title: Focus Tip
camera: front
---
<shot id="1" title="Hook" zoom="1.0x">
  <dir when="start" tone="warm">Direct to lens</dir>
  Still losing ten minutes every time you hit record?
  <look-off role="exit" dir="left" />
</shot>

<shot id="2" title="Fix" zoom="1.5x">
  <look-off role="entry" dir="left" />
  Lock your exposure once, then film every shot in order.
  <hold sec="0.5" end="true" />
</shot>"""

    fun buildPrompt(request: AiScriptRequest): String {
        val safeDuration = request.targetDurationSec.coerceIn(10, 300)
        val safeWpm = request.targetWpm.coerceIn(
            TeleprompterSettings.MIN_TARGET_WPM,
            TeleprompterSettings.MAX_TARGET_WPM,
        )
        val targetWords = ((safeDuration / 60f) * safeWpm).roundToInt().coerceAtLeast(25)
        val shotCount = (safeDuration / request.targetSecondsPerCut.coerceIn(2.5f, 12f))
            .roundToInt()
            .coerceIn(3, 8)
        val wordsPerShot = (targetWords / shotCount).coerceIn(10, 35)

        return when (request.action) {
            AiScriptAction.GENERATE_FROM_IDEA -> buildString {
                appendLine("## Role")
                appendLine("You write spoken teleprompter scripts in VPML v1.1 for solo mobile video creators.")
                appendLine("## Rules")
                appendLine("- Output ONLY raw VPML (no markdown fences, no commentary).")
                appendLine("- Start with YAML frontmatter (title, camera: front).")
                appendLine("- Write $shotCount sequential <shot id=\"N\" title=\"...\" zoom=\"1.0x|1.5x\"> blocks.")
                appendLine("- Alternate zoom between 1.0x and 1.5x across consecutive shots.")
                appendLine("- Target ~$targetWords total spoken words (~$wordsPerShot words per shot, ${safeDuration}s at $safeWpm WPM).")
                appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                appendLine("- Include <dir when=\"start\" tone=\"${request.tone.directionTone}\"> on shot 1, natural transition tags like <look-off /> or <punch-in />, and <hold sec=\"0.5\" end=\"true\" /> on the final shot.")
                appendLine("## Format Example")
                appendLine(COMPACT_VPML_EXAMPLE)
                appendLine("## Topic")
                appendLine(request.topicOrTitle.ifBlank { "Creator Video" })
                if (request.notesOrScript.isNotBlank()) {
                    appendLine("## Key Points")
                    appendLine(request.notesOrScript.trim())
                }
            }

            AiScriptAction.AUTO_DIRECT_SHOTS -> buildString {
                appendLine("## Role")
                appendLine("Convert this spoken script into a multi-shot VPML v1.1 teleprompter script.")
                appendLine("## Rules")
                appendLine("- Keep the speaker's meaning and natural spoken wording intact.")
                appendLine("- Output ONLY raw VPML (no markdown fences or explanation).")
                appendLine("- Split into sequential <shot id=\"N\" title=\"...\" zoom=\"1.0x|1.5x\"> blocks of ~${wordsPerShot} words each.")
                appendLine("- Alternate zoom between 1.0x and 1.5x, add short <dir when=\"start\" tone=\"${request.tone.directionTone}\"> cues and <hold sec=\"0.5\" end=\"true\" /> at the end.")
                appendLine("## Format Example")
                appendLine(COMPACT_VPML_EXAMPLE)
                appendLine("## Title")
                appendLine(request.topicOrTitle.ifBlank { "Untitled Scene" })
                appendLine("## Script")
                appendLine(request.notesOrScript.trim())
            }

            AiScriptAction.GENERATE_HOOKS -> buildString {
                appendLine("## Role")
                appendLine("Write 3 scroll-stopping spoken opening hooks (1-2 short sentences each, max 20 words) for a video.")
                appendLine("## Rules")
                appendLine("- Output EXACTLY 3 lines, one per hook, in the format: Style | Hook text")
                appendLine("- Use these 3 styles: Curiosity, Common Mistake, Direct Promise.")
                appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                appendLine("- Spoken language only; no hashtags, emojis, or quotes.")
                appendLine("## Topic")
                appendLine(request.topicOrTitle.ifBlank { "Video Topic" })
                if (request.notesOrScript.isNotBlank()) {
                    appendLine("## Context")
                    appendLine(request.notesOrScript.trim().take(600))
                }
            }

            AiScriptAction.TIGHTEN_TO_DURATION -> buildString {
                appendLine("## Role")
                appendLine("Tighten this teleprompter script to be punchier and fit ~$targetWords spoken words (~${safeDuration}s at $safeWpm WPM).")
                appendLine("## Rules")
                appendLine("- Preserve any existing VPML tags (<shot>, <dir>, <hold>, <look-off>, YAML frontmatter) if present.")
                appendLine("- Cut filler words, repetition, and throat-clearing while keeping the core points.")
                appendLine("- Output ONLY the revised script (no markdown fences or commentary).")
                appendLine("## Script")
                appendLine(request.notesOrScript.trim())
            }

            AiScriptAction.POLISH_DELIVERY -> buildString {
                appendLine("## Role")
                appendLine("Polish this teleprompter script so it sounds natural, rhythmic, and effortless to read aloud.")
                appendLine("## Rules")
                appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                appendLine("- Break up tongue-twisters and long sentences into short breathable lines.")
                appendLine("- Preserve any existing VPML tags (<shot>, <dir>, <hold>, YAML frontmatter) if present.")
                appendLine("- Output ONLY the polished script (no markdown fences or commentary).")
                appendLine("## Script")
                appendLine(request.notesOrScript.trim())
            }
        }
    }
}

/**
 * Cleans LLM responses by stripping markdown code fences/preambles, extracting frontmatter titles,
 * and guaranteeing valid VPML structure for multi-shot actions.
 */
object VpmlSanitizer {

    private val fencedBlockRegex = Regex("""```(?:[a-zA-Z0-9_-]*)\s*\r?\n([\s\S]*?)```""")
    private val titleLineRegex = Regex("""(?im)^\s*title\s*:\s*(.+?)\s*$""")
    private val shotTagRegex = Regex("""<shot\b""", RegexOption.IGNORE_CASE)

    fun cleanResponse(raw: String): String {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        val unwrapped = fencedBlockRegex.find(normalized)?.groupValues?.get(1)?.trim() ?: normalized
        // Strip leading conversational filler before frontmatter or first <shot>
        val fmIndex = unwrapped.indexOf("---")
        val shotIndex = shotTagRegex.find(unwrapped)?.range?.first ?: -1
        val startOffset = when {
            fmIndex in 1..120 && (shotIndex == -1 || fmIndex < shotIndex) -> fmIndex
            shotIndex in 1..120 && fmIndex == -1 -> shotIndex
            else -> 0
        }
        return unwrapped.substring(startOffset).trim()
    }

    fun extractTitle(vpml: String, fallback: String): String {
        val parsed = ScriptMarkupParser.parse(vpml)
        val fromParser = parsed.title?.trim()?.takeIf { it.isNotBlank() }
        if (fromParser != null) return fromParser

        val fromRegex = titleLineRegex.find(vpml)?.groupValues?.get(1)?.trim()?.trim('"', '\'')
        if (!fromRegex.isNullOrBlank()) return fromRegex

        return fallback.trim().ifBlank { "AI Generated Scene" }
    }

    fun ensureMultiShotVpml(
        rawOutput: String,
        fallbackTitle: String,
        request: AiScriptRequest,
    ): String {
        val cleaned = cleanResponse(rawOutput)
        val shots = ScriptMarkupParser.parseMultiShot(cleaned, fallbackSceneTitle = fallbackTitle)
        if (shots.isNotEmpty()) return cleaned
        // Model returned plain text without <shot> tags — auto-direct it cleanly so VPML always works.
        return OfflineVpmlDirector.autoDirectIntoShots(
            title = fallbackTitle,
            rawScript = cleaned,
            tone = request.tone,
            targetWpm = request.targetWpm,
            targetSecondsPerCut = request.targetSecondsPerCut,
        )
    }
}

/**
 * Parses 3-hook responses from Gemini or offline templates into structured [HookVariation] items.
 */
object HookOptionsParser {

    private val leadingNumberRegex = Regex("""^\s*(?:\d+[.)]|[-*•])\s*""")
    private val defaultStyles = listOf("Curiosity", "Common Mistake", "Direct Promise")

    fun parse(raw: String): List<HookVariation> {
        val cleaned = VpmlSanitizer.cleanResponse(raw)
        val lines = cleaned.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("---") }

        val parsed = mutableListOf<HookVariation>()
        for (line in lines) {
            val withoutBullet = leadingNumberRegex.replace(line, "").trim()
            if (withoutBullet.isBlank()) continue
            val pipeIdx = withoutBullet.indexOf('|')
            val colonIdx = withoutBullet.indexOf(':')
            val (style, text) = when {
                pipeIdx in 2..30 -> {
                    withoutBullet.substring(0, pipeIdx).trim().trim('*', '_') to
                        withoutBullet.substring(pipeIdx + 1).trim().trim('"', '“', '”')
                }
                colonIdx in 2..28 -> {
                    withoutBullet.substring(0, colonIdx).trim().trim('*', '_') to
                        withoutBullet.substring(colonIdx + 1).trim().trim('"', '“', '”')
                }
                else -> {
                    val fallbackStyle = defaultStyles.getOrElse(parsed.size) { "Hook ${parsed.size + 1}" }
                    fallbackStyle to withoutBullet.trim('"', '“', '”')
                }
            }
            if (text.length >= 8) {
                parsed.add(HookVariation(style = style.ifBlank { "Hook ${parsed.size + 1}" }, text = text))
            }
            if (parsed.size >= 3) break
        }
        return parsed
    }
}

/**
 * Pure JSON encoder/decoder for the Gemini Generative Language REST API.
 */
object CloudGeminiJsonCodec {

    private val json = Json { ignoreUnknownKeys = true }

    fun encodeGenerateContentBody(
        prompt: String,
        temperature: Float = 0.35f,
        maxOutputTokens: Int = 1024,
    ): String {
        val payload = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("text", JsonPrimitive(prompt))
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", JsonPrimitive(temperature))
                    put("maxOutputTokens", JsonPrimitive(maxOutputTokens))
                },
            )
        }
        return payload.toString()
    }

    fun extractTextFromResponse(responseBody: String): Result<String> {
        return runCatching {
            val root = json.parseToJsonElement(responseBody).jsonObject
            val errorObj = root["error"] as? JsonObject
            if (errorObj != null) {
                val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull ?: "Gemini API error"
                error(msg)
            }
            val candidates = root["candidates"] as? JsonArray
                ?: error("Gemini returned no candidates")
            val firstCandidate = candidates.firstOrNull()?.jsonObject
                ?: error("Gemini returned empty candidates")
            val content = firstCandidate["content"]?.jsonObject
                ?: error("Gemini candidate missing content")
            val parts = content["parts"]?.jsonArray
                ?: error("Gemini content missing parts")
            val text = parts.mapNotNull { part ->
                part.jsonObject["text"]?.jsonPrimitive?.contentOrNull
            }.joinToString("\n").trim()
            if (text.isBlank()) {
                error("Gemini returned blank text")
            }
            text
        }
    }
}

/**
 * Zero-dependency deterministic VPML Auto-Director. Always works offline with no API key
 * and no Gemini Nano hardware requirement, producing ready-to-film VPML v1.1 scripts.
 */
object OfflineVpmlDirector {

    private val sentenceSplitRegex = Regex("""(?<=[.!?])\s+""")
    private val whitespaceRegex = Regex("""\s+""")
    private val fillerPatterns = listOf(
        Regex("""\b(?:basically|actually|literally|honestly|just kind of|kind of|sort of|really really|very very|you know,?\s*)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:in order to)\b""", RegexOption.IGNORE_CASE) to "to",
        Regex("""\b(?:at the end of the day,?\s*)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:the fact that)\b""", RegexOption.IGNORE_CASE) to "that",
    )

    fun run(request: AiScriptRequest): AiScriptResult {
        val title = request.topicOrTitle.trim().ifBlank { "Untitled Scene" }
        return when (request.action) {
            AiScriptAction.GENERATE_FROM_IDEA -> {
                val vpml = generateFromIdea(request)
                AiScriptResult(
                    vpmlScript = vpml,
                    suggestedTitle = title,
                    engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                )
            }

            AiScriptAction.AUTO_DIRECT_SHOTS -> {
                val vpml = autoDirectIntoShots(
                    title = title,
                    rawScript = request.notesOrScript,
                    tone = request.tone,
                    targetWpm = request.targetWpm,
                    targetSecondsPerCut = request.targetSecondsPerCut,
                )
                AiScriptResult(
                    vpmlScript = vpml,
                    suggestedTitle = title,
                    engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                )
            }

            AiScriptAction.GENERATE_HOOKS -> {
                val hooks = generateHooks(
                    topic = title,
                    context = request.notesOrScript,
                    tone = request.tone,
                )
                val formatted = hooks.joinToString("\n") { "${it.style} | ${it.text}" }
                AiScriptResult(
                    vpmlScript = formatted,
                    suggestedTitle = title,
                    engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                    hooks = hooks,
                )
            }

            AiScriptAction.TIGHTEN_TO_DURATION -> {
                val tightened = tightenToDuration(
                    rawScript = request.notesOrScript,
                    targetDurationSec = request.targetDurationSec,
                    targetWpm = request.targetWpm,
                )
                AiScriptResult(
                    vpmlScript = tightened,
                    suggestedTitle = title,
                    engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                )
            }

            AiScriptAction.POLISH_DELIVERY -> {
                val polished = polishForTeleprompter(request.notesOrScript)
                AiScriptResult(
                    vpmlScript = polished,
                    suggestedTitle = title,
                    engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                )
            }
        }
    }

    fun generateFromIdea(request: AiScriptRequest): String {
        val topic = request.topicOrTitle.trim().ifBlank { "Your Topic" }
        val bulletLines = request.notesOrScript
            .lines()
            .map { it.trim().trimStart('-', '*', '•', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.', ')').trim() }
            .filter { it.isNotBlank() }

        val points = if (bulletLines.isNotEmpty()) {
            bulletLines.take(5)
        } else {
            listOf(
                "First, focus on the one detail about $topic that makes the biggest difference right away.",
                "Second, keep your workflow simple so you can repeat it reliably without overthinking.",
                "Finally, review the result with fresh eyes and trim anything that slows the pace.",
            )
        }

        val hookText = generateHooks(topic, request.notesOrScript, request.tone).first().text
        val ctaText = when (request.tone) {
            AiTone.ENERGETIC_SHORT -> "Try this on your very next take, and follow for more quick wins."
            AiTone.CALM_EXPLAINER -> "Save this checklist so you have it handy next time you set up."
            AiTone.STORYTELLING -> "Give that a try today and notice how much smoother the whole process feels."
            AiTone.WARM_CONFIDENT -> "Try that simple shift on your next video—you'll feel the difference immediately."
        }

        val sections = buildList {
            add("Hook" to hookText)
            points.forEachIndexed { idx, point ->
                val polishedPoint = ensureSentencePunctuation(point)
                val label = if (points.size == 1) "Core Point" else "Point ${idx + 1}"
                add(label to polishedPoint)
            }
            add("Takeaway & CTA" to ctaText)
        }

        return formatMultiShotVpml(
            title = topic,
            tone = request.tone,
            shots = sections,
        )
    }

    fun autoDirectIntoShots(
        title: String,
        rawScript: String,
        tone: AiTone = AiTone.WARM_CONFIDENT,
        targetWpm: Int = TeleprompterSettings.DEFAULT_TARGET_WPM,
        targetSecondsPerCut: Float = TeleprompterSettings.DEFAULT_TARGET_SECONDS_PER_CUT,
    ): String {
        val parsedExisting = ScriptMarkupParser.parse(rawScript)
        val cleanSpoken = parsedExisting.spokenScript.trim().ifBlank { rawScript.trim() }
        val effectiveTitle = parsedExisting.title?.takeIf { it.isNotBlank() }
            ?: title.trim().ifBlank { "Directed Scene" }

        if (cleanSpoken.isBlank()) {
            return formatMultiShotVpml(
                title = effectiveTitle,
                tone = tone,
                shots = listOf("Hook" to "Start with your opening line here."),
            )
        }

        val wordsPerCut = ((targetWpm / 60f) * targetSecondsPerCut.coerceIn(2.5f, 15f))
            .roundToInt()
            .coerceIn(10, 40)

        val sentences = cleanSpoken
            .split(Regex("""\n+"""))
            .flatMap { para ->
                para.trim()
                    .takeIf { it.isNotBlank() }
                    ?.let { sentenceSplitRegex.split(it).toList() }
                    ?: emptyList()
            }
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val chunks = mutableListOf<String>()
        val buffer = StringBuilder()
        var bufferedWords = 0

        for (sentence in sentences) {
            val words = countWords(sentence)
            if (bufferedWords > 0 && bufferedWords + words > (wordsPerCut * 1.25f).roundToInt()) {
                chunks.add(buffer.toString().trim())
                buffer.clear()
                bufferedWords = 0
            }
            if (buffer.isNotEmpty()) buffer.append(' ')
            buffer.append(sentence)
            bufferedWords += words
            if (bufferedWords >= wordsPerCut) {
                chunks.add(buffer.toString().trim())
                buffer.clear()
                bufferedWords = 0
            }
        }
        if (buffer.isNotEmpty()) {
            val remainder = buffer.toString().trim()
            if (chunks.isNotEmpty() && countWords(remainder) < max(5, wordsPerCut / 3)) {
                chunks[chunks.lastIndex] = "${chunks.last()} $remainder"
            } else {
                chunks.add(remainder)
            }
        }

        // If the script was a single long sentence without punctuation, chunk by word count.
        val finalChunks = if (chunks.size == 1 && countWords(chunks.first()) > wordsPerCut * 2) {
            chunks.first().split(whitespaceRegex).chunked(wordsPerCut).map { it.joinToString(" ") }
        } else {
            chunks
        }

        val labeledShots = finalChunks.mapIndexed { idx, text ->
            val shotTitle = when {
                idx == 0 -> "Hook"
                idx == finalChunks.lastIndex && finalChunks.size > 1 -> "Wrap-Up"
                else -> "Beat ${idx + 1}"
            }
            shotTitle to text
        }

        return formatMultiShotVpml(
            title = effectiveTitle,
            tone = tone,
            shots = labeledShots,
        )
    }

    fun generateHooks(
        topic: String,
        context: String = "",
        tone: AiTone = AiTone.WARM_CONFIDENT,
    ): List<HookVariation> {
        val cleanTopic = topic.trim().ifBlank {
            context.trim().split(whitespaceRegex).take(5).joinToString(" ").ifBlank { "this" }
        }
        val lowerTopic = cleanTopic.replaceFirstChar { it.lowercase(Locale.US) }

        return when (tone) {
            AiTone.ENERGETIC_SHORT -> listOf(
                HookVariation(
                    style = "Curiosity",
                    text = "Stop scrolling—here is the fastest way to level up $lowerTopic in under a minute.",
                ),
                HookVariation(
                    style = "Common Mistake",
                    text = "Almost everyone gets $lowerTopic backwards on their first try. Here's the fix.",
                ),
                HookVariation(
                    style = "Direct Promise",
                    text = "Give me thirty seconds and I'll show you how to nail $lowerTopic every single time.",
                ),
            )

            AiTone.CALM_EXPLAINER -> listOf(
                HookVariation(
                    style = "Curiosity",
                    text = "Have you ever wondered why $lowerTopic feels harder than it needs to be?",
                ),
                HookVariation(
                    style = "Common Mistake",
                    text = "There's one subtle mistake with $lowerTopic that quietly costs you time.",
                ),
                HookVariation(
                    style = "Direct Promise",
                    text = "Let's walk through a clear, repeatable way to get $lowerTopic right from the start.",
                ),
            )

            AiTone.STORYTELLING -> listOf(
                HookVariation(
                    style = "Curiosity",
                    text = "I used to overcomplicate $lowerTopic until one simple change turned everything around.",
                ),
                HookVariation(
                    style = "Common Mistake",
                    text = "For months I made the exact same mistake with $lowerTopic—and I didn't even notice.",
                ),
                HookVariation(
                    style = "Direct Promise",
                    text = "Here's what actually clicked for me with $lowerTopic, so you can skip the trial and error.",
                ),
            )

            AiTone.WARM_CONFIDENT -> listOf(
                HookVariation(
                    style = "Curiosity",
                    text = "Want to make $lowerTopic feel effortless without changing your entire setup?",
                ),
                HookVariation(
                    style = "Common Mistake",
                    text = "If $lowerTopic has been slowing you down, you're probably missing one easy step.",
                ),
                HookVariation(
                    style = "Direct Promise",
                    text = "Here is the simplest way to get great results with $lowerTopic on your very next take.",
                ),
            )
        }
    }

    fun tightenToDuration(
        rawScript: String,
        targetDurationSec: Int,
        targetWpm: Int = TeleprompterSettings.DEFAULT_TARGET_WPM,
    ): String {
        val targetWords = ((targetDurationSec.coerceIn(10, 300) / 60f) * targetWpm)
            .roundToInt()
            .coerceAtLeast(18)

        // If multi-shot VPML, tighten spoken lines inside each shot while preserving tags.
        if (rawScript.contains("<shot", ignoreCase = true)) {
            val totalSpokenWords = ScriptMarkupParser.parseMultiShot(rawScript)
                .sumOf { countWords(it.parsedScript.spokenScript) }
                .coerceAtLeast(1)
            val ratio = (targetWords.toFloat() / totalSpokenWords.toFloat()).coerceIn(0.45f, 0.95f)
            return rawScript.lines().joinToString("\n") { line ->
                val trimmed = line.trim()
                if (trimmed.isBlank() || trimmed.startsWith("<") || trimmed.startsWith("---") ||
                    trimmed.matches(Regex("""^[a-zA-Z0-9_-]+\s*:\s*.*$"""))
                ) {
                    line
                } else {
                    val indent = line.takeWhile { it == ' ' || it == '\t' }
                    val tightenedLine = tightenPlainText(
                        trimmed,
                        maxWords = max(6, (countWords(trimmed) * ratio).roundToInt()),
                    )
                    indent + tightenedLine
                }
            }
        }

        return tightenPlainText(rawScript, maxWords = targetWords)
    }

    fun polishForTeleprompter(rawScript: String): String {
        if (rawScript.isBlank()) return rawScript
        return rawScript.lines().joinToString("\n") { line ->
            val trimmed = line.trim()
            if (trimmed.isBlank() || trimmed.startsWith("<") || trimmed.startsWith("---") ||
                trimmed.matches(Regex("""^[a-zA-Z0-9_-]+\s*:\s*.*$"""))
            ) {
                line
            } else {
                val indent = line.takeWhile { it == ' ' || it == '\t' }
                val cleaned = stripFillers(trimmed)
                    .replace(Regex("""\s*;\s*"""), ". ")
                    .replace(Regex("""\s+--\s+"""), " — ")
                    .replace(Regex("""\s{2,}"""), " ")
                    .trim()
                indent + ensureSentencePunctuation(cleaned)
            }
        }
    }

    private fun tightenPlainText(text: String, maxWords: Int): String {
        val cleaned = stripFillers(text)
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        if (countWords(cleaned) <= maxWords) return cleaned

        val sentences = sentenceSplitRegex.split(cleaned).map { it.trim() }.filter { it.isNotBlank() }
        if (sentences.size > 1) {
            val kept = mutableListOf<String>()
            var total = 0
            for (s in sentences) {
                val w = countWords(s)
                if (kept.isEmpty() || total + w <= maxWords) {
                    kept.add(s)
                    total += w
                }
            }
            if (kept.isNotEmpty() && total <= (maxWords * 1.15f).roundToInt()) {
                return kept.joinToString(" ")
            }
        }

        val words = cleaned.split(whitespaceRegex)
        if (words.size <= maxWords) return cleaned
        return ensureSentencePunctuation(words.take(maxWords).joinToString(" ").trimEnd(',', ';', ':'))
    }

    private fun stripFillers(text: String): String {
        var out = text
        for (entry in fillerPatterns) {
            out = when (entry) {
                is Regex -> entry.replace(out, "")
                is Pair<*, *> -> (entry.first as Regex).replace(out, entry.second as String)
                else -> out
            }
        }
        return out
            .replace(Regex("""\s+([,.!?])"""), "$1")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    private fun formatMultiShotVpml(
        title: String,
        tone: AiTone,
        shots: List<Pair<String, String>>,
    ): String {
        val safeSlug = title.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifBlank { "scene" }
            .take(36)

        return buildString {
            appendLine("---")
            appendLine("title: $title")
            appendLine("output: $safeSlug.mp4")
            appendLine("camera: front")
            appendLine("---")
            shots.forEachIndexed { idx, (shotTitle, spoken) ->
                val shotNum = idx + 1
                val isFirst = idx == 0
                val isLast = idx == shots.lastIndex
                val zoom = if (idx % 2 == 0) "1.0x" else "1.5x"
                val lookDir = if ((idx / 2) % 2 == 0) "left" else "right"

                appendLine("""<shot id="$shotNum" title="$shotTitle" zoom="$zoom">""")
                when {
                    isFirst -> {
                        appendLine("""  <dir when="start" tone="${tone.directionTone}">Direct eye contact into lens</dir>""")
                    }
                    idx == 1 && shots.size >= 3 -> {
                        appendLine("""  <look-off role="entry" dir="$lookDir" />""")
                    }
                    else -> {
                        val energyHint = if (zoom == "1.5x") "Lean in slightly for emphasis" else "Relaxed posture, open framing"
                        appendLine("""  <dir when="start" tone="${tone.directionTone}">$energyHint</dir>""")
                    }
                }
                appendLine("  ${spoken.trim()}")
                when {
                    isLast -> {
                        appendLine("""  <hold sec="0.5" end="true" />""")
                    }
                    isFirst && shots.size >= 3 -> {
                        appendLine("""  <look-off role="exit" dir="$lookDir" />""")
                    }
                    else -> {
                        appendLine("""  <nod-cut />""")
                    }
                }
                appendLine("</shot>")
                if (!isLast) appendLine()
            }
        }.trimEnd()
    }

    private fun ensureSentencePunctuation(text: String): String {
        val t = text.trim()
        if (t.isEmpty()) return t
        val last = t.last()
        return if (last == '.' || last == '!' || last == '?' || last == '…') t else "$t."
    }

    private fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(whitespaceRegex).count { it.isNotBlank() }
    }
}

/**
 * Hybrid AI scripting orchestrator:
 * 1. On-Device Gemini Nano (ML Kit GenAI Prompt API) — private, zero-cost, offline-capable.
 * 2. Optional Cloud Gemini API (user-configured key) — rich long-context scripting.
 * 3. Offline VPML Auto-Director — guaranteed deterministic fallback with zero external dependencies.
 *
 * Always call [close] when the owning ViewModel is cleared to release ML Kit resources.
 */
class AiScriptService {

    @Volatile
    private var nanoModel: GenerativeModel? = null
    private val modelLock = Any()

    private fun getOrCreateNanoModel(): GenerativeModel {
        nanoModel?.let { return it }
        return synchronized(modelLock) {
            nanoModel ?: Generation.getClient().also { nanoModel = it }
        }
    }

    suspend fun checkNanoAvailability(): NanoModelAvailability = withContext(Dispatchers.IO) {
        runCatching {
            when (getOrCreateNanoModel().checkStatus()) {
                FeatureStatus.AVAILABLE -> NanoModelAvailability.AVAILABLE
                FeatureStatus.DOWNLOADABLE -> NanoModelAvailability.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> NanoModelAvailability.DOWNLOADING
                else -> NanoModelAvailability.UNAVAILABLE
            }
        }.getOrDefault(NanoModelAvailability.UNAVAILABLE)
    }

    fun downloadNanoModel(): Flow<NanoDownloadState> = flow {
        val model = getOrCreateNanoModel()
        var expectedBytes = 0L
        model.download().collect { status ->
            when (status) {
                is DownloadStatus.DownloadStarted -> {
                    expectedBytes = status.bytesToDownload
                    emit(NanoDownloadState.Downloading(0L, expectedBytes))
                }
                is DownloadStatus.DownloadProgress -> {
                    emit(NanoDownloadState.Downloading(status.totalBytesDownloaded, expectedBytes))
                }
                is DownloadStatus.DownloadCompleted -> {
                    emit(NanoDownloadState.Completed)
                }
                is DownloadStatus.DownloadFailed -> {
                    emit(
                        NanoDownloadState.Error(
                            status.e.localizedMessage ?: "Failed to download Gemini Nano",
                        ),
                    )
                }
            }
        }
    }.catch { err ->
        emit(NanoDownloadState.Error(err.localizedMessage ?: "Gemini Nano download unavailable"))
    }.flowOn(Dispatchers.IO)

    suspend fun runAction(
        request: AiScriptRequest,
        settings: TeleprompterSettings,
    ): Result<AiScriptResult> = withContext(Dispatchers.IO) {
        val hasApiKey = settings.geminiApiKey.trim().isNotBlank()
        val mode = settings.aiEngineMode

        when (mode) {
            TeleprompterSettings.AI_ENGINE_OFFLINE -> {
                Result.success(OfflineVpmlDirector.run(request))
            }

            TeleprompterSettings.AI_ENGINE_CLOUD -> {
                if (!hasApiKey) {
                    Result.failure(
                        IllegalStateException(
                            "Cloud Gemini selected, but no Gemini API key is configured in Settings.",
                        ),
                    )
                } else {
                    runCloudGemini(request, settings.geminiApiKey.trim(), settings.geminiModelName)
                }
            }

            TeleprompterSettings.AI_ENGINE_ON_DEVICE -> {
                val nanoResult = runOnDeviceNano(request)
                if (nanoResult.isSuccess) {
                    nanoResult
                } else {
                    val reason = nanoResult.exceptionOrNull()?.localizedMessage ?: "Gemini Nano unavailable"
                    val offline = OfflineVpmlDirector.run(request)
                    Result.success(
                        offline.copy(
                            note = "Used Offline Director ($reason)",
                        ),
                    )
                }
            }

            else -> {
                // AUTO: Cloud Gemini (if API key set) -> On-Device Gemini Nano -> Offline Director
                var fallbackReason: String? = null
                if (hasApiKey) {
                    val cloudResult = runCloudGemini(
                        request = request,
                        apiKey = settings.geminiApiKey.trim(),
                        modelName = settings.geminiModelName,
                    )
                    if (cloudResult.isSuccess) return@withContext cloudResult
                    fallbackReason = cloudResult.exceptionOrNull()?.localizedMessage
                }

                val nanoResult = runOnDeviceNano(request)
                if (nanoResult.isSuccess) {
                    val res = nanoResult.getOrThrow()
                    return@withContext Result.success(
                        if (fallbackReason != null) {
                            res.copy(note = "Cloud unavailable; ran on-device Gemini Nano")
                        } else {
                            res
                        },
                    )
                }

                val offline = OfflineVpmlDirector.run(request)
                val note = when {
                    fallbackReason != null -> "Cloud error ($fallbackReason); used Offline VPML Director"
                    else -> null
                }
                Result.success(offline.copy(note = note))
            }
        }
    }

    private suspend fun runOnDeviceNano(request: AiScriptRequest): Result<AiScriptResult> {
        return runCatching {
            val model = getOrCreateNanoModel()
            val status = model.checkStatus()
            if (status != FeatureStatus.AVAILABLE) {
                val msg = when (status) {
                    FeatureStatus.DOWNLOADABLE -> "Gemini Nano model not downloaded yet (download in Settings)"
                    FeatureStatus.DOWNLOADING -> "Gemini Nano model is still downloading"
                    else -> "Gemini Nano not supported on this device"
                }
                error(msg)
            }

            val prompt = AiPromptBuilder.buildPrompt(request)
            val temperatureForAction = when (request.action) {
                AiScriptAction.GENERATE_HOOKS -> 0.55f
                AiScriptAction.GENERATE_FROM_IDEA -> 0.35f
                else -> 0.25f
            }
            val genRequest = generateContentRequest(TextPart(prompt)) {
                temperature = temperatureForAction
                topK = 24
                candidateCount = 1
                maxOutputTokens = 768
            }
            val response = model.generateContent(genRequest)
            val rawText = response.candidates.firstOrNull()?.text?.trim()
                ?: error("Gemini Nano returned an empty response")
            postProcessModelOutput(rawText, request, AiEngineUsed.ON_DEVICE_NANO)
        }
    }

    private fun runCloudGemini(
        request: AiScriptRequest,
        apiKey: String,
        modelName: String,
    ): Result<AiScriptResult> {
        return runCatching {
            val safeModel = modelName.trim().ifBlank { TeleprompterSettings.DEFAULT_GEMINI_MODEL }
            val encodedModel = URLEncoder.encode(safeModel, "UTF-8")
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey"

            val prompt = AiPromptBuilder.buildPrompt(request)
            val temperatureForAction = when (request.action) {
                AiScriptAction.GENERATE_HOOKS -> 0.65f
                AiScriptAction.GENERATE_FROM_IDEA -> 0.45f
                else -> 0.30f
            }
            val requestBody = CloudGeminiJsonCodec.encodeGenerateContentBody(
                prompt = prompt,
                temperature = temperatureForAction,
                maxOutputTokens = 1536,
            )

            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 35_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            try {
                OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write(requestBody)
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = if (stream != null) {
                    BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
                } else {
                    ""
                }
                if (code !in 200..299) {
                    val parsedErr = CloudGeminiJsonCodec.extractTextFromResponse(body)
                        .exceptionOrNull()?.message
                    error(parsedErr ?: "HTTP $code from Gemini API")
                }
                val rawText = CloudGeminiJsonCodec.extractTextFromResponse(body).getOrThrow()
                postProcessModelOutput(rawText, request, AiEngineUsed.CLOUD_GEMINI)
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun postProcessModelOutput(
        rawText: String,
        request: AiScriptRequest,
        engine: AiEngineUsed,
    ): AiScriptResult {
        val fallbackTitle = request.topicOrTitle.trim().ifBlank { "AI Script" }
        return when (request.action) {
            AiScriptAction.GENERATE_FROM_IDEA,
            AiScriptAction.AUTO_DIRECT_SHOTS,
            -> {
                val vpml = VpmlSanitizer.ensureMultiShotVpml(
                    rawOutput = rawText,
                    fallbackTitle = fallbackTitle,
                    request = request,
                )
                AiScriptResult(
                    vpmlScript = vpml,
                    suggestedTitle = VpmlSanitizer.extractTitle(vpml, fallbackTitle),
                    engineUsed = engine,
                )
            }

            AiScriptAction.GENERATE_HOOKS -> {
                val hooks = HookOptionsParser.parse(rawText).ifEmpty {
                    OfflineVpmlDirector.generateHooks(
                        topic = fallbackTitle,
                        context = request.notesOrScript,
                        tone = request.tone,
                    )
                }
                AiScriptResult(
                    vpmlScript = hooks.joinToString("\n") { "${it.style} | ${it.text}" },
                    suggestedTitle = fallbackTitle,
                    engineUsed = engine,
                    hooks = hooks,
                )
            }

            AiScriptAction.TIGHTEN_TO_DURATION,
            AiScriptAction.POLISH_DELIVERY,
            -> {
                val cleaned = VpmlSanitizer.cleanResponse(rawText)
                AiScriptResult(
                    vpmlScript = cleaned,
                    suggestedTitle = VpmlSanitizer.extractTitle(cleaned, fallbackTitle),
                    engineUsed = engine,
                )
            }
        }
    }

    fun close() {
        synchronized(modelLock) {
            runCatching { nanoModel?.close() }
            nanoModel = null
        }
    }
}
