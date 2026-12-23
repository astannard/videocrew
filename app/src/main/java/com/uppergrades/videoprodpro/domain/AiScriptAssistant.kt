package com.uppergrades.videoprodpro.domain

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.uppergrades.videoprodpro.billing.AiQuotaSnapshot
import com.uppergrades.videoprodpro.billing.ShotEditAllowance
import com.uppergrades.videoprodpro.billing.UserEntitlement
import com.uppergrades.videoprodpro.data.Scene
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
import kotlinx.serialization.json.booleanOrNull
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
    REVISE_SCRIPT("Revise Script"),
}

enum class AiEngineUsed(val displayLabel: String) {
    MANAGED_CLOUD("VideoCrew Cloud AI"),
    CLOUD_GEMINI("Cloud Gemini (BYOK)"),
    ON_DEVICE_NANO("Gemini Nano (On-Device)"),
    OFFLINE_DIRECTOR("Offline Template (No AI)"),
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
    val editInstruction: String = "",
    val targetShotIds: List<String> = emptyList(),
    val sceneQuotaKey: String? = null,
    val voiceId: String? = null,
    val voiceName: String? = null,
    val voiceInstructions: String? = null,
    val isTrialFollowUp: Boolean = false,
) {
    val isSingleShotEdit: Boolean
        get() = action == AiScriptAction.REVISE_SCRIPT &&
            targetShotIds.size == 1 &&
            !sceneQuotaKey.isNullOrBlank()

    val isMultiShotSpliceEdit: Boolean
        get() = isSingleShotEdit && notesOrScript.contains("<shot", ignoreCase = true)
}

data class AiScriptResult(
    val vpmlScript: String,
    val suggestedTitle: String,
    val engineUsed: AiEngineUsed,
    val hooks: List<HookVariation> = emptyList(),
    val note: String? = null,
    val transitionReport: TransitionVarietyReport? = null,
    val originalVpmlBeforeRewrite: String? = null,
    val varietyChangesApplied: Int = 0,
    val shotEditAllowance: ShotEditAllowance? = null,
    val quota: AiQuotaSnapshot? = null,
)

/**
 * Builds concise, ##-delimited prompts tailored for both Gemini Nano on-device
 * and Cloud Gemini, always targeting valid VPML v1.1 output.
 */
object AiPromptBuilder {

    const val CLOUD_SYSTEM_INSTRUCTION = """You are an elite short-form video director and spoken-word scriptwriter for solo creators filming on a phone teleprompter.
Write scripts designed for the human voice — conversational, crisp, vivid, and rhythmic, never essay prose or corporate fluff.
Strict craft rules:
- Open with immediate tension, a sharp observation, a relatable misconception, or a concrete payoff. NEVER open with clichés like "Stop scrolling", "In today's video", "Want to make X feel effortless", "Hey guys", or "Let's dive in".
- Keep sentences short and breathable (6–16 words). Use contractions naturally ("you'll", "don't", "it's").
- Deliver real, concrete value specific to the topic — expand rough notes into sharp examples and clear takeaways instead of repeating generic filler.
- Match camera framing, pacing, and transitions to emotional shifts in the script.
- Write plain text inside tags and dialogue; do not HTML-escape &, < or >.
- Always follow the requested output format exactly with zero markdown code fences and zero extra commentary."""

    private const val COMPACT_VPML_EXAMPLE = """---
title: Focus Tip
hook_title: STOP LOSING 10 MINUTES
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

    private const val CLOUD_VPML_EXAMPLE = """---
title: Why Exposure Locks Save Your Shoots
hook_title: STOP FLICKERING VIDEO
camera: front
---
<shot id="1" title="Hook" zoom="1.0x">
  <dir when="start" tone="warm">Direct eye contact, calm authority</dir>
  Have you ever watched a clip back and wondered why the brightness keeps flickering every time you move?
  <look-off role="exit" dir="left" />
</shot>

<shot id="2" title="The Cause" zoom="1.3x">
  <look-off role="entry" dir="left" />
  Your phone is constantly recalculating exposure mid-sentence. Even raising a hand shifts your skin tone.
  <punch-in />
</shot>

<shot id="3" title="The Fix" zoom="1.5x">
  <dir when="start" tone="warm">Lean in slightly on the key step</dir>
  Before you hit record, tap and hold on your face for two seconds until you see the lock icon.
  <angle-30 role="exit" dir="left" />
</shot>

<shot id="4" title="Payoff" zoom="1.0x">
  <angle-30 role="entry" dir="left" />
  One lock at the start gives every cut the exact same studio look — no fixing it in the edit.
  <hold sec="0.6" end="true" />
</shot>"""

    fun buildPrompt(
        request: AiScriptRequest,
        forCloud: Boolean = false,
    ): String {
        val safeDuration = request.targetDurationSec.coerceIn(10, 300)
        val safeWpm = request.targetWpm.coerceIn(
            TeleprompterSettings.MIN_TARGET_WPM,
            TeleprompterSettings.MAX_TARGET_WPM,
        )
        val targetWords = ((safeDuration / 60f) * safeWpm).roundToInt().coerceAtLeast(25)
        val maxShots = if (forCloud) 12 else 8
        val shotCount = (safeDuration / request.targetSecondsPerCut.coerceIn(2.5f, 12f))
            .roundToInt()
            .coerceIn(4, maxShots)
        val wordsPerShot = (targetWords / shotCount).coerceIn(10, 32)
        val example = if (forCloud) CLOUD_VPML_EXAMPLE else COMPACT_VPML_EXAMPLE
        val varietyBudget = TransitionBudget.compute(
            runtimeSec = safeDuration,
            shotCount = shotCount,
            tone = request.tone,
        )
        val cloudVoiceLines = buildCloudVoiceLines(request)
        val nanoVoiceLine = buildNanoVoiceLine(request)

        return when (request.action) {
            AiScriptAction.GENERATE_FROM_IDEA -> buildString {
                if (forCloud) {
                    appendLine("## Task")
                    appendLine("Write a complete, ready-to-film VPML v1.1 multi-shot teleprompter script that feels genuinely written by a top educator/creator — specific, human, engaging, and effortless to speak aloud.")
                    appendLine("## Pacing & Structure")
                    appendLine("- Output ONLY raw VPML (no markdown code fences, no intro or outro commentary).")
                    val voiceFmHint = request.voiceId?.takeIf { it.isNotBlank() }?.let { ", `voice: $it`" }.orEmpty()
                    appendLine("- Start with YAML frontmatter containing a sharp, natural `title:`, a punchy 2–5 word (max 38 chars) on-screen opening `hook_title:` for Shot 1$voiceFmHint, and `camera: front`.")
                    appendLine("- In the frontmatter also add `hook_titles:` with 2-3 alternative on-screen title options separated by ` | ` (each 2-6 words, UPPER CASE, max 36 chars). They must ADD to the spoken hook, not repeat it, and vary in angle (warning, question, promise). Set `hook_title:` to the best one.")
                    appendLine("- Add `hook_title_fit: yes` for question, number, list, bold-claim or mistake openings; `hook_title_fit: no` when the opening is personal or story-led and works better as pure face-to-camera.")
                    appendLine("- Write $shotCount sequential `<shot id=\"N\" title=\"...\" zoom=\"1.0x|1.3x|1.5x\">` blocks.")
                    appendLine("- Target ~$targetWords total spoken words (~$wordsPerShot words per shot, fitting ${safeDuration}s at $safeWpm WPM).")
                    appendLine("- Story arc: Shot 1 = compelling specific hook paired with an intentional visual opening move (such as walking into camera, stepping into frame, or raising the subject into view) inside `<dir when=\"start\" ...>`; middle shots = crisp, concrete points with real examples/insights; final shot = memorable takeaway or natural CTA.")
                    appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                    cloudVoiceLines.forEach { appendLine(it) }
                    appendLine("## VPML Directing Rules")
                    appendLine("- Vary `zoom` across consecutive shots (1.0x, 1.3x, 1.5x) so every cut feels intentional.")
                    appendLine("- Use short, practical `<dir when=\"start\" tone=\"${request.tone.directionTone}\">...</dir>` performance cues on key emotional shifts (not identical on every shot).")
                    appendLine("- Use paired tags for directional transitions (`<look-off role=\"exit\" dir=\"left\" />` -> `<look-off role=\"entry\" dir=\"left\" />`, `<angle-30 role=\"exit\" dir=\"left\" />` -> `<angle-30 role=\"entry\" dir=\"left\" />`, or `<exit-enter role=\"exit\" dir=\"right\" />` -> `<exit-enter role=\"entry\" dir=\"left\" />`) or single framing tags (`<punch-in />`, `<pull-back />`, `<high-low />`).")
                    appendLine("- End the final shot with `<hold sec=\"0.6\" end=\"true\" />`.")
                    appendLine("## Transition Variety")
                    appendLine(varietyBudget.toCloudPromptBlock())
                    appendLine("## Example Output")
                    appendLine(example)
                    appendLine("## Topic")
                    appendLine(request.topicOrTitle.ifBlank { "Creator Video" })
                    if (request.notesOrScript.isNotBlank()) {
                        appendLine("## Creator's Key Points (weave all of these in naturally with concrete detail)")
                        appendLine(request.notesOrScript.trim())
                    }
                } else {
                    appendLine("## Role")
                    appendLine("You write spoken teleprompter scripts in VPML v1.1 for solo mobile video creators.")
                    appendLine("## Rules")
                    appendLine("- Output ONLY raw VPML (no markdown fences, no commentary).")
                    appendLine("- Start with YAML frontmatter (title, a punchy 2-5 word on-screen hook_title, camera: front).")
                    appendLine("- In the frontmatter also add `hook_titles:` with 2-3 alternative on-screen title options separated by ` | ` (each 2-6 words, UPPER CASE, max 36 chars). They must ADD to the spoken hook, not repeat it, and vary in angle (warning, question, promise). Set `hook_title:` to the best one.")
                    appendLine("- Add `hook_title_fit: yes` for question, number, list, bold-claim or mistake openings; `hook_title_fit: no` when the opening is personal or story-led and works better as pure face-to-camera.")
                    appendLine("- Write $shotCount sequential <shot id=\"N\" title=\"...\" zoom=\"1.0x|1.3x|1.5x\"> blocks.")
                    appendLine("- Target ~$targetWords total spoken words (~$wordsPerShot words per shot, ${safeDuration}s at $safeWpm WPM).")
                    appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                    nanoVoiceLine?.let { appendLine(it) }
                    appendLine("- ${varietyBudget.toNanoCompactPromptBlock()}")
                    appendLine("- Include <dir when=\"start\" tone=\"${request.tone.directionTone}\"> on shot 1 with a hook and a clear visual opening move (e.g., walking into frame or stepping into camera), and <hold sec=\"0.5\" end=\"true\" /> on the final shot.")
                    appendLine("## Format Example")
                    appendLine(example)
                    appendLine("## Topic")
                    appendLine(request.topicOrTitle.ifBlank { "Creator Video" })
                    if (request.notesOrScript.isNotBlank()) {
                        appendLine("## Key Points")
                        appendLine(request.notesOrScript.trim())
                    }
                }
            }

            AiScriptAction.AUTO_DIRECT_SHOTS -> buildString {
                appendLine("## Role")
                appendLine("Convert this spoken script into a dynamic multi-shot VPML v1.1 teleprompter script.")
                appendLine("## Rules")
                appendLine("- Preserve the speaker's exact voice, meaning, and wording — only break into visual beats.")
                appendLine("- Output ONLY raw VPML (no markdown fences or explanation).")
                appendLine("- Include YAML frontmatter with `title:`, a punchy 2-5 word on-screen `hook_title:` for Shot 1, and `camera: front`.")
                appendLine("- Split into sequential <shot id=\"N\" title=\"...\" zoom=\"1.0x|1.3x|1.5x\"> blocks of ~${wordsPerShot} words each, breaking at natural thought boundaries.")
                appendLine("- Add concise <dir when=\"start\" tone=\"${request.tone.directionTone}\"> cues (opening Shot 1 with a strong hook and an intentional visual move such as walking into camera or stepping into frame) and <hold sec=\"0.6\" end=\"true\" /> on the last shot.")
                if (forCloud) {
                    cloudVoiceLines.forEach { appendLine(it) }
                    appendLine("## Transition Variety")
                    appendLine(varietyBudget.toCloudPromptBlock())
                } else {
                    nanoVoiceLine?.let { appendLine(it) }
                    appendLine("- ${varietyBudget.toNanoCompactPromptBlock()}")
                }
                appendLine("## Format Example")
                appendLine(example)
                appendLine("## Title")
                appendLine(request.topicOrTitle.ifBlank { "Untitled Scene" })
                appendLine("## Script")
                appendLine(request.notesOrScript.trim())
            }

            AiScriptAction.GENERATE_HOOKS -> buildString {
                appendLine("## Role")
                appendLine("Write 3 genuinely scroll-stopping spoken opening hooks (1–2 crisp sentences each, 10–22 words) for a talking-head video.")
                appendLine("## Rules")
                appendLine("- Output EXACTLY 3 lines, one per hook, in the format: Style | Hook text")
                appendLine("- Use these 3 styles: Curiosity, Common Mistake, Direct Promise.")
                appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                if (forCloud) {
                    cloudVoiceLines.forEach { appendLine(it) }
                } else {
                    nanoVoiceLine?.let { appendLine(it) }
                }
                appendLine("- Be specific to the topic — NO generic clichés ('Stop scrolling', 'Want to make X feel effortless', 'In today's video', 'Let's dive in').")
                appendLine("- Natural spoken language only; no hashtags, emojis, or surrounding quotes.")
                appendLine("## Topic")
                appendLine(request.topicOrTitle.ifBlank { "Video Topic" })
                if (request.notesOrScript.isNotBlank()) {
                    appendLine("## Context")
                    appendLine(request.notesOrScript.trim().take(1200))
                }
            }

            AiScriptAction.TIGHTEN_TO_DURATION -> buildString {
                appendLine("## Role")
                appendLine("Tighten this teleprompter script so every word earns its place and it fits ~$targetWords spoken words (~${safeDuration}s at $safeWpm WPM).")
                appendLine("## Rules")
                appendLine("- Preserve all existing VPML tags (<shot>, <dir>, <hold>, <look-off>, <angle-30>, <punch-in>, <pull-back>, <nod-cut>, YAML frontmatter) if present.")
                appendLine("- Cut filler words, weak openings, and repetition while making the core points sharper and punchier.")
                appendLine("- Output ONLY the revised script (no markdown fences or commentary).")
                if (forCloud) {
                    cloudVoiceLines.forEach { appendLine(it) }
                } else {
                    nanoVoiceLine?.let { appendLine(it) }
                }
                appendLine("## Script")
                appendLine(request.notesOrScript.trim())
            }

            AiScriptAction.POLISH_DELIVERY -> buildString {
                appendLine("## Role")
                appendLine("Polish this teleprompter script so it sounds natural, rhythmic, and effortless to speak aloud to camera.")
                appendLine("## Rules")
                appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                appendLine("- Replace stiff written phrasing with conversational contractions and short breathable sentences.")
                appendLine("- Break up tongue-twisters and long clauses while keeping every key fact intact.")
                appendLine("- Preserve all existing VPML tags (<shot>, <dir>, <hold>, <look-off>, <angle-30>, <punch-in>, <pull-back>, <nod-cut>, YAML frontmatter) if present.")
                appendLine("- Output ONLY the polished script (no markdown fences or commentary).")
                if (forCloud) {
                    cloudVoiceLines.forEach { appendLine(it) }
                } else {
                    nanoVoiceLine?.let { appendLine(it) }
                }
                appendLine("## Script")
                appendLine(request.notesOrScript.trim())
            }

            AiScriptAction.REVISE_SCRIPT -> buildString {
                val instruction = request.editInstruction.trim().ifBlank {
                    "Improve clarity and spoken delivery."
                }
                val targets = request.targetShotIds.map { it.trim() }.filter { it.isNotEmpty() }
                if (targets.size == 1 && request.notesOrScript.contains("<shot", ignoreCase = true)) {
                    val targetId = targets.first()
                    appendLine("## Task")
                    appendLine("Surgically revise ONLY <shot id=\"$targetId\"> in the VPML v1.1 script below to satisfy the creator's edit request.")
                    appendLine("## Rules")
                    appendLine("- Output ONLY the single updated <shot id=\"$targetId\" ...>...</shot> block (no YAML frontmatter, no other shots, no markdown fences, no commentary).")
                    appendLine("- Keep id=\"$targetId\" and valid VPML v1.1 tags (<dir>, zoom, transitions, holds).")
                    appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                    appendLine("- Keep transitions compatible with neighboring shots (no back-to-back identical non-plain transitions; keep opposite exit/entry directions on <exit-enter />).")
                    if (forCloud) {
                        cloudVoiceLines.forEach { appendLine(it) }
                    } else {
                        nanoVoiceLine?.let { appendLine(it) }
                    }
                    appendLine("## Creator's Edit Request")
                    appendLine(instruction)
                    appendLine("## Full Script (context — edit ONLY shot $targetId)")
                    appendLine(request.notesOrScript.trim())
                } else {
                    appendLine("## Task")
                    appendLine("Revise the VPML v1.1 teleprompter script below according to the creator's edit request.")
                    appendLine("## Rules")
                    appendLine("- Output ONLY the complete updated raw VPML script (no markdown code fences, no commentary).")
                    if (targets.size > 1) {
                        appendLine("- Focus changes on shot IDs [${targets.joinToString(", ")}] and keep all other shots unchanged.")
                    } else {
                        appendLine("- Apply ONLY the requested changes; preserve untouched shots, YAML frontmatter, and VPML v1.1 structure.")
                    }
                    appendLine("- Tone: ${request.tone.displayName} (${request.tone.styleHint}).")
                    if (forCloud) {
                        cloudVoiceLines.forEach { appendLine(it) }
                        appendLine("## Transition Variety")
                        appendLine(varietyBudget.toCloudPromptBlock())
                    } else {
                        nanoVoiceLine?.let { appendLine(it) }
                        appendLine("- ${varietyBudget.toNanoCompactPromptBlock()}")
                    }
                    appendLine("## Creator's Edit Request")
                    appendLine(instruction)
                    appendLine("## Current Script")
                    appendLine(request.notesOrScript.trim())
                }
            }
        }
    }

    private fun buildCloudVoiceLines(request: AiScriptRequest): List<String> {
        val name = request.voiceName?.trim().orEmpty()
        val instructions = request.voiceInstructions?.trim().orEmpty()
        if (name.isBlank() && instructions.isBlank()) return emptyList()
        return buildList {
            add("## Script Voice (keep consistent across every shot in this scene)")
            if (name.isNotBlank()) add("- Voice: $name")
            if (instructions.isNotBlank()) add("- Guidance: $instructions")
        }
    }

    private fun buildNanoVoiceLine(request: AiScriptRequest): String? {
        val name = request.voiceName?.trim().orEmpty()
        val instructions = request.voiceInstructions?.trim().orEmpty()
        if (name.isBlank() && instructions.isBlank()) return null
        val compact = instructions.take(180)
        return when {
            name.isNotBlank() && compact.isNotBlank() -> "- Script Voice ($name): $compact"
            name.isNotBlank() -> "- Script Voice: $name"
            else -> "- Script Voice: $compact"
        }
    }
}

/**
 * Pure utilities for reconstructing multi-shot VPML from saved [Scene] shots,
 * surgically splicing a single AI-edited `<shot>` block back into a VPML script,
 * and diffing which shot IDs changed across a revision.
 */
object VpmlShotEditor {

    private val shotBlockRegex = Regex("""<shot\b([^>]*)>([\s\S]*?)</shot>""", RegexOption.IGNORE_CASE)
    private val idAttrRegex = Regex("""\bid\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'/>]+))""", RegexOption.IGNORE_CASE)
    private val frontmatterRegex = Regex("""\A---\r?\n[\s\S]*?\r?\n---\r?\n?""")
    private val whitespaceRegex = Regex("""\s+""")

    fun buildSceneQuotaKey(sceneTitle: String, existingShots: List<Scene>): String {
        val anchorId = existingShots.firstOrNull()?.id?.takeIf { it.isNotBlank() }
        return if (anchorId != null) {
            "scene-$anchorId"
        } else {
            "draft-${sceneTitle.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(36)}"
        }
    }

    /**
     * Reconstructs a single VPML v1.1 document from a saved multi-shot scene group so the user
     * can request whole-scene or single-shot AI edits while preserving per-shot tags & metadata.
     */
    fun reconstructMultiShotVpml(
        sceneTitle: String,
        shots: List<Scene>,
        voiceId: String? = null,
    ): String {
        if (shots.isEmpty()) return ""
        val cleanTitle = sceneTitle.trim().ifBlank { "Untitled Scene" }
        val firstShot = shots.first()
        val defaultCamera = if (firstShot.initialCameraFront == false) "back" else "front"
        val resolvedVoiceId = voiceId?.takeIf { it.isNotBlank() }
            ?: shots.firstNotNullOfOrNull { it.voiceId?.takeIf { id -> id.isNotBlank() } }
        val resolvedHookText = shots.firstNotNullOfOrNull {
            it.defaultHookText?.trim()?.takeIf { text -> text.isNotEmpty() }
        }

        return buildString {
            appendLine("---")
            appendLine("title: $cleanTitle")
            resolvedHookText?.let { appendLine("hook_title: $it") }
            shots.firstOrNull { it.hookTitleOptions.isNotEmpty() }?.hookTitleOptions?.let {
                appendLine("hook_titles: ${it.joinToString(" | ")}")
            }
            shots.firstNotNullOfOrNull { it.hookTitleFit }?.let {
                appendLine("hook_title_fit: ${if (it) "yes" else "no"}")
            }
            firstShot.topic?.takeIf { it.isNotBlank() }?.let { appendLine("topic: $it") }
            resolvedVoiceId?.let { appendLine("voice: $it") }
            appendLine("camera: $defaultCamera")
            appendLine("---")
            shots.forEachIndexed { idx, shot ->
                val shotId = shot.shotId?.takeIf { it.isNotBlank() }
                    ?: shot.shotNumber?.toString()
                    ?: (idx + 1).toString()
                val shortTitle = extractShortShotTitle(shot.title, cleanTitle, shotId)
                val zoomStr = shot.initialZoomRatio?.let { String.format(Locale.US, "%.1fx", it) } ?: "1.0x"
                val attrs = buildList {
                    add("""id="$shotId"""")
                    if (shortTitle.isNotBlank()) add("""title="${shortTitle.replace("\"", "'")}"""")
                    add("""zoom="$zoomStr"""")
                    shot.initialCameraFront?.let { front ->
                        val cam = if (front) "front" else "back"
                        if (cam != defaultCamera) add("""camera="$cam"""")
                    }
                    if (shot.preserveSilence) add("""silence="keep"""")
                }.joinToString(" ")

                val body = extractInnerBodyFromStandalone(shot.rawScript)
                appendLine("<shot $attrs>")
                if (body.isNotBlank()) {
                    body.lines().forEach { line ->
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty()) appendLine("  $trimmed")
                    }
                }
                appendLine("</shot>")
                if (idx < shots.lastIndex) appendLine()
            }
        }.trimEnd()
    }

    /**
     * Splices a single `<shot id="targetShotId">...</shot>` block from [modelOutput] back into
     * [originalVpml], leaving every other shot and YAML frontmatter byte-for-byte intact.
     */
    fun spliceSingleShot(
        originalVpml: String,
        targetShotId: String,
        modelOutput: String,
    ): String {
        val cleaned = VpmlSanitizer.cleanResponse(modelOutput)
        val outputMatches = shotBlockRegex.findAll(cleaned).toList()
        if (outputMatches.isEmpty()) return originalVpml

        val replacementBlock = outputMatches.withIndex()
            .firstOrNull { (idx, m) -> extractShotId(m.groupValues[1], idx + 1) == targetShotId }
            ?.value?.value
            ?: outputMatches.first().value

        var shotIdx = 0
        var replaced = false
        val updated = shotBlockRegex.replace(originalVpml) { match ->
            shotIdx += 1
            if (!replaced && extractShotId(match.groupValues[1], shotIdx) == targetShotId) {
                replaced = true
                replacementBlock
            } else {
                match.value
            }
        }
        return if (replaced) updated else originalVpml
    }

    /**
     * Returns the set of shot IDs whose content (attributes or body) changed between [beforeVpml]
     * and [afterVpml], used to show subtle "Edited" pills in Visual Script preview.
     */
    fun diffChangedShotIds(
        beforeVpml: String,
        afterVpml: String,
    ): Set<String> {
        if (beforeVpml.isBlank() || afterVpml.isBlank() || beforeVpml == afterVpml) return emptySet()
        val beforeMap = shotBlockRegex.findAll(beforeVpml).mapIndexed { idx, m ->
            extractShotId(m.groupValues[1], idx + 1) to normalizeShotForDiff(m.value)
        }.toMap()
        val changed = linkedSetOf<String>()
        shotBlockRegex.findAll(afterVpml).forEachIndexed { idx, m ->
            val id = extractShotId(m.groupValues[1], idx + 1)
            val normAfter = normalizeShotForDiff(m.value)
            if (beforeMap[id] != normAfter) {
                changed.add(id)
            }
        }
        return changed
    }

    private fun extractShotId(attrStr: String, index1Based: Int): String {
        val m = idAttrRegex.find(attrStr) ?: return index1Based.toString()
        val raw = m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }.trim()
        return raw.ifBlank { index1Based.toString() }
    }

    private fun extractInnerBodyFromStandalone(rawScript: String): String {
        val normalized = rawScript.replace("\r\n", "\n").replace("\r", "\n").trim()
        val withoutFm = frontmatterRegex.replaceFirst(normalized, "").trim()
        // If someone manually saved a single <shot> wrapper inside rawScript, unwrap it cleanly.
        val singleShotMatch = shotBlockRegex.matchEntire(withoutFm)
        return (singleShotMatch?.groupValues?.get(2) ?: withoutFm).trim()
    }

    private fun extractShortShotTitle(
        fullTitle: String,
        sceneTitle: String,
        shotId: String,
    ): String {
        val trimmed = fullTitle.trim()
        val afterDot = trimmed.substringAfter(" · ", trimmed)
        val afterColon = afterDot.substringAfter(": ", "")
        if (afterColon.isNotBlank()) return afterColon.trim()
        if (afterDot.equals("Shot $shotId", ignoreCase = true) || afterDot.equals(sceneTitle, ignoreCase = true)) {
            return ""
        }
        return afterDot.trim()
    }

    private fun normalizeShotForDiff(shotBlock: String): String =
        shotBlock.replace(whitespaceRegex, " ").trim()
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

    private val frontmatterBlockRegex = Regex("""^(\s*---\s*\r?\n)([\s\S]*?)(\r?\n---\s*(?:\r?\n|$))""")

    /**
     * Distills a short, punchy on-screen opening hook title (2–5 words, <= 38 chars) when an AI
     * engine or offline director does not already supply an explicit `hook_title:` in frontmatter.
     */
    fun deriveDefaultHookTitle(
        title: String,
        shot1SpokenScript: String? = null,
    ): String {
        val cleanTitle = title
            .replace(Regex("""^(?:scene|video|episode|part)\s*\d*\s*[:\-–—]\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\r\n]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('"', '\'', '.', '!', '?')

        fun compactWords(source: String, maxChars: Int = 36, maxWords: Int = 5): String {
            val words = source.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return ""
            val sb = StringBuilder()
            var count = 0
            for (word in words) {
                if (count >= maxWords) break
                val nextLen = if (sb.isEmpty()) word.length else sb.length + 1 + word.length
                if (nextLen > maxChars) break
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(word)
                count++
            }
            return sb.toString().trim().trimEnd(',', ';', ':', '-')
        }

        val candidateFromTitle = compactWords(cleanTitle)
        if (candidateFromTitle.length >= 4 &&
            !candidateFromTitle.equals("Untitled Scene", ignoreCase = true) &&
            !candidateFromTitle.equals("AI Generated Scene", ignoreCase = true) &&
            !candidateFromTitle.equals("AI Script", ignoreCase = true) &&
            !candidateFromTitle.equals("Creator Video", ignoreCase = true)
        ) {
            return candidateFromTitle.uppercase(Locale.US).take(HookTitleConfig.MAX_CHARS)
        }

        val firstClause = shot1SpokenScript
            ?.replace(Regex("""[\r\n]+"""), " ")
            ?.split(Regex("""[.!?—–]+"""))
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            .orEmpty()
        val candidateFromShot = compactWords(firstClause)
        if (candidateFromShot.isNotBlank()) {
            return candidateFromShot.uppercase(Locale.US).take(HookTitleConfig.MAX_CHARS)
        }
        return "WATCH THIS FIRST"
    }

    /**
     * Ensures a VPML script contains a clean `hook_title:` entry in its YAML frontmatter so every
     * AI-scripted scene arrives in Assembly Studio with a ready-to-use default hook title.
     */
    fun ensureDefaultHookTitle(
        vpml: String,
        fallbackTitle: String,
    ): String {
        val shots = ScriptMarkupParser.parseMultiShot(vpml, fallbackSceneTitle = fallbackTitle)
        val existingHook = shots.firstOrNull()?.parsedScript?.defaultHookText
            ?: ScriptMarkupParser.parse(vpml).defaultHookText
        if (!existingHook.isNullOrBlank()) return vpml

        val resolvedTitle = extractTitle(vpml, fallbackTitle)
        val shot1Spoken = shots.firstOrNull()?.parsedScript?.spokenScript
            ?: ScriptMarkupParser.parse(vpml).spokenScript
        val hookText = deriveDefaultHookTitle(resolvedTitle, shot1Spoken)
        if (hookText.isBlank()) return vpml

        val fmMatch = frontmatterBlockRegex.find(vpml)
        return if (fmMatch != null) {
            val open = fmMatch.groupValues[1]
            val body = fmMatch.groupValues[2].trimEnd()
            val close = fmMatch.groupValues[3]
            val updatedFm = "$open$body\nhook_title: $hookText$close"
            vpml.replaceRange(fmMatch.range, updatedFm)
        } else {
            "---\ntitle: $resolvedTitle\nhook_title: $hookText\ncamera: front\n---\n$vpml"
        }
    }

    fun ensureMultiShotVpml(
        rawOutput: String,
        fallbackTitle: String,
        request: AiScriptRequest,
    ): String {
        val cleaned = cleanResponse(rawOutput)
        val shots = ScriptMarkupParser.parseMultiShot(cleaned, fallbackSceneTitle = fallbackTitle)
        if (shots.isNotEmpty()) {
            return ensureDefaultHookTitle(cleaned, fallbackTitle)
        }
        // Model returned plain text without <shot> tags — auto-direct it cleanly so VPML always works.
        val directed = OfflineVpmlDirector.autoDirectIntoShots(
            title = fallbackTitle,
            rawScript = cleaned,
            tone = request.tone,
            targetWpm = request.targetWpm,
            targetSecondsPerCut = request.targetSecondsPerCut,
        )
        return ensureDefaultHookTitle(directed, fallbackTitle)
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
        systemInstruction: String? = null,
    ): String {
        val payload = buildJsonObject {
            if (!systemInstruction.isNullOrBlank()) {
                put(
                    "systemInstruction",
                    buildJsonObject {
                        put(
                            "parts",
                            buildJsonArray {
                                add(
                                    buildJsonObject {
                                        put("text", JsonPrimitive(systemInstruction))
                                    },
                                )
                            },
                        )
                    },
                )
            }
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
            val finishReason = firstCandidate["finishReason"]?.jsonPrimitive?.contentOrNull
            val content = firstCandidate["content"]?.jsonObject
                ?: error("Gemini candidate missing content${finishReason?.let { " ($it)" } ?: ""}")
            val parts = content["parts"]?.jsonArray
                ?: error("Gemini content missing parts${finishReason?.let { " ($it)" } ?: ""}")
            val text = parts
                .filterNot { part ->
                    part.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull == true
                }
                .mapNotNull { part ->
                    part.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                }
                .joinToString("\n")
                .trim()
            if (text.isBlank()) {
                val reasonSuffix = when (finishReason) {
                    "MAX_TOKENS" -> " (truncated at token limit)"
                    "SAFETY" -> " (blocked by safety filter)"
                    null -> ""
                    else -> " ($finishReason)"
                }
                error("Gemini returned blank text$reasonSuffix")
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

            AiScriptAction.REVISE_SCRIPT -> {
                val instructionLower = request.editInstruction.lowercase(Locale.US)
                val current = request.notesOrScript
                when {
                    listOf("short", "tight", "trim", "cut", "concise", "brief").any { it in instructionLower } -> {
                        val tightened = tightenToDuration(
                            rawScript = current,
                            targetDurationSec = (request.targetDurationSec * 0.75f).roundToInt().coerceAtLeast(15),
                            targetWpm = request.targetWpm,
                        )
                        AiScriptResult(
                            vpmlScript = tightened,
                            suggestedTitle = title,
                            engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                            note = "Applied offline tighten. Enable Cloud AI or Gemini Nano for custom creative edits.",
                        )
                    }
                    listOf("transition", "plain cut", "simpler", "calm", "less gag", "fewer gag").any { it in instructionLower } -> {
                        val rewritten = TransitionVarietyChecker.rewrite(
                            vpml = current,
                            tone = AiTone.CALM_EXPLAINER,
                            targetWpm = request.targetWpm,
                        )
                        AiScriptResult(
                            vpmlScript = rewritten.rewrittenVpml,
                            suggestedTitle = title,
                            engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                            note = "Simplified transitions offline. Enable Cloud AI or Gemini Nano for custom creative edits.",
                        )
                    }
                    listOf("polish", "smooth", "casual", "natural", "flow", "punch").any { it in instructionLower } -> {
                        val polished = polishForTeleprompter(current)
                        AiScriptResult(
                            vpmlScript = polished,
                            suggestedTitle = title,
                            engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                            note = "Polished delivery offline. Enable Cloud AI or Gemini Nano for custom creative edits.",
                        )
                    }
                    else -> {
                        AiScriptResult(
                            vpmlScript = current,
                            suggestedTitle = title,
                            engineUsed = AiEngineUsed.OFFLINE_DIRECTOR,
                            note = "Custom AI edits require Cloud AI or Gemini Nano (Settings → AI Script Engine).",
                        )
                    }
                }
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
            targetWpm = request.targetWpm,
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
            targetWpm = targetWpm,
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

    private data class PlannedBoundary(
        val tag: String, // "cut", "hold", framing, gesture, or signature tag
        val dir: String? = null,
    )

    private fun formatMultiShotVpml(
        title: String,
        tone: AiTone,
        shots: List<Pair<String, String>>,
        targetWpm: Int = TeleprompterSettings.DEFAULT_TARGET_WPM,
    ): String {
        val safeSlug = title.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifBlank { "scene" }
            .take(36)

        val boundaryCount = (shots.size - 1).coerceAtLeast(0)
        val wpmPerSec = targetWpm.coerceIn(60, 260) / 60f
        val estRuntimeSec = shots.sumOf { (_, text) ->
            max(2.5, countWords(text).toDouble() / wpmPerSec.toDouble())
        }.roundToInt().coerceAtLeast(1)
        val budget = TransitionBudget.compute(
            runtimeSec = estRuntimeSec,
            shotCount = shots.size,
            tone = tone,
        )

        // Seeded deterministic rotation deck per tone — reproducible for a given topic title
        val rng = java.util.Random(title.lowercase(Locale.US).hashCode().toLong() * 31L + shots.size)
        val framingDeck = mutableListOf("punch-in", "angle-30", "pull-back", "high-low").apply {
            shuffle(rng)
        }
        val gestureDeck = mutableListOf("look-off", "nod-cut", "turn-to-cam", "step-in").apply {
            shuffle(rng)
        }
        val tierWeights = when (tone) {
            AiTone.CALM_EXPLAINER -> listOf(
                TransitionTier.PLAIN, TransitionTier.PLAIN, TransitionTier.PLAIN,
                TransitionTier.PLAIN, TransitionTier.PLAIN, TransitionTier.PLAIN,
                TransitionTier.FRAMING, TransitionTier.FRAMING, TransitionTier.FRAMING,
                TransitionTier.GESTURE,
            )
            AiTone.ENERGETIC_SHORT -> listOf(
                TransitionTier.PLAIN, TransitionTier.PLAIN, TransitionTier.PLAIN, TransitionTier.PLAIN,
                TransitionTier.FRAMING, TransitionTier.FRAMING, TransitionTier.FRAMING, TransitionTier.FRAMING,
                TransitionTier.GESTURE, TransitionTier.GESTURE,
            )
            AiTone.WARM_CONFIDENT, AiTone.STORYTELLING -> listOf(
                TransitionTier.PLAIN, TransitionTier.PLAIN, TransitionTier.PLAIN,
                TransitionTier.PLAIN, TransitionTier.PLAIN,
                TransitionTier.FRAMING, TransitionTier.FRAMING, TransitionTier.FRAMING,
                TransitionTier.GESTURE, TransitionTier.GESTURE,
            )
        }.toMutableList().apply { shuffle(rng) }

        val planned = MutableList(boundaryCount) { PlannedBoundary("cut") }
        if (boundaryCount > 0) {
            var remainingPlainNeeded = budget.plainMin
            var gestureAndSigUsed = 0
            var signatureUsed = 0
            var framingCursor = 0
            var gestureCursor = 0
            val tagUseCounts = mutableMapOf<String, Int>()
            val maxSingleTagUses = max(1, kotlin.math.floor(boundaryCount * 0.40).toInt())
            val dirHistory = mutableListOf<String?>()

            fun nextDirection(): String {
                val recent = dirHistory.takeLast(3)
                val preferred = if (dirHistory.count { it != null } % 2 == 0) "left" else "right"
                val alt = TransitionVarietyChecker.oppositeDirection(preferred) ?: "right"
                return when {
                    preferred !in recent -> preferred
                    alt !in recent -> alt
                    else -> preferred
                }
            }

            fun pickFraming(prevTag: String?): PlannedBoundary? {
                for (attempt in framingDeck.indices) {
                    val tag = framingDeck[(framingCursor + attempt) % framingDeck.size]
                    val used = tagUseCounts[tag] ?: 0
                    if (tag != prevTag && used < maxSingleTagUses) {
                        val isDirTag = tag == "angle-30"
                        val recentDirs = dirHistory.takeLast(3)
                        if (isDirTag && "left" in recentDirs && "right" in recentDirs) {
                            continue
                        }
                        framingCursor = (framingCursor + attempt + 1) % framingDeck.size
                        tagUseCounts[tag] = used + 1
                        val dir = if (isDirTag) nextDirection() else null
                        return PlannedBoundary(tag, dir)
                    }
                }
                return null
            }

            val motivatedTitleRegex = Regex(
                """\b(?:tip|step|point|rule|secret|mistake|fix|solution|cause|reveal|twist|payoff|cta|wrap|summary|sign.?off|conclusion|bonus|scene|part|chapter|reason|lesson|example|proof|hook|intro|outro)\b""",
                RegexOption.IGNORE_CASE,
            )

            fun isMotivatedBoundary(idx: Int): Boolean {
                val (titleA, spokenA) = shots[idx]
                val (titleB, _) = shots[idx + 1]
                return idx == 0 ||
                    idx == boundaryCount - 1 ||
                    spokenA.trimEnd().endsWith("?") ||
                    motivatedTitleRegex.containsMatchIn(titleB) ||
                    (titleA != titleB && Regex("""\b(?:hook|intro)\b""", RegexOption.IGNORE_CASE).containsMatchIn(titleA))
            }

            for (i in 0 until boundaryCount) {
                val prevTag = if (i > 0) planned[i - 1].tag else null
                val remainingSlots = boundaryCount - i
                val mustBePlain = remainingPlainNeeded >= remainingSlots

                val chosen: PlannedBoundary = if (mustBePlain) {
                    remainingPlainNeeded--
                    PlannedBoundary(if (i == 0) "hold" else "cut")
                } else {
                    // Place at most 1 signature move on a strong final payoff boundary on longer scripts
                    val canPlaceSignature = boundaryCount >= 5 &&
                        i == boundaryCount - 1 &&
                        signatureUsed < budget.signatureMax &&
                        gestureAndSigUsed < budget.gestureAndSignatureMax &&
                        isMotivatedBoundary(i) &&
                        !("left" in dirHistory.takeLast(3) && "right" in dirHistory.takeLast(3))

                    if (canPlaceSignature) {
                        signatureUsed++
                        gestureAndSigUsed++
                        val exitDir = nextDirection()
                        tagUseCounts["exit-enter"] = (tagUseCounts["exit-enter"] ?: 0) + 1
                        PlannedBoundary("exit-enter", exitDir)
                    } else {
                        val desiredTier = tierWeights[i % tierWeights.size]
                        when (desiredTier) {
                            TransitionTier.PLAIN -> {
                                remainingPlainNeeded = (remainingPlainNeeded - 1).coerceAtLeast(0)
                                PlannedBoundary(if (i == 0) "hold" else "cut")
                            }
                            TransitionTier.GESTURE -> {
                                val canGesture = gestureAndSigUsed < budget.gestureAndSignatureMax &&
                                    isMotivatedBoundary(i)
                                if (canGesture) {
                                    var picked: PlannedBoundary? = null
                                    for (attempt in gestureDeck.indices) {
                                        val tag = gestureDeck[(gestureCursor + attempt) % gestureDeck.size]
                                        val used = tagUseCounts[tag] ?: 0
                                        val isDirTag = tag == "look-off"
                                        val dirBlocked = isDirTag &&
                                            "left" in dirHistory.takeLast(3) &&
                                            "right" in dirHistory.takeLast(3)
                                        if (tag != prevTag && used < maxSingleTagUses && !dirBlocked) {
                                            gestureCursor = (gestureCursor + attempt + 1) % gestureDeck.size
                                            tagUseCounts[tag] = used + 1
                                            gestureAndSigUsed++
                                            val dir = if (isDirTag) nextDirection() else null
                                            picked = PlannedBoundary(tag, dir)
                                            break
                                        }
                                    }
                                    picked ?: pickFraming(prevTag) ?: run {
                                        remainingPlainNeeded = (remainingPlainNeeded - 1).coerceAtLeast(0)
                                        PlannedBoundary("cut")
                                    }
                                } else {
                                    pickFraming(prevTag) ?: run {
                                        remainingPlainNeeded = (remainingPlainNeeded - 1).coerceAtLeast(0)
                                        PlannedBoundary("cut")
                                    }
                                }
                            }
                            else -> {
                                pickFraming(prevTag) ?: run {
                                    remainingPlainNeeded = (remainingPlainNeeded - 1).coerceAtLeast(0)
                                    PlannedBoundary("cut")
                                }
                            }
                        }
                    }
                }

                planned[i] = chosen
                dirHistory.add(chosen.dir)
            }

            // Guarantee >= 3 distinct transition types when boundaries >= 6 (R5 diversity)
            if (boundaryCount >= 6) {
                var distinct = planned.map {
                    if (TransitionVarietyChecker.tierForTag(it.tag) == TransitionTier.PLAIN) "plain" else it.tag
                }.toSet()
                var plainCountNow = planned.count { TransitionVarietyChecker.tierForTag(it.tag) == TransitionTier.PLAIN }
                for (tag in listOf("punch-in", "pull-back", "high-low", "angle-30")) {
                    if (distinct.size >= 3) break
                    if (tag in distinct) continue
                    val targetIdx = planned.indices.firstOrNull { idx ->
                        val isPlain = TransitionVarietyChecker.tierForTag(planned[idx].tag) == TransitionTier.PLAIN
                        val canReplace = if (isPlain) plainCountNow > budget.plainMin else (tagUseCounts[planned[idx].tag] ?: 0) > 1
                        val prevOk = idx == 0 || planned[idx - 1].tag != tag
                        val nextOk = idx == boundaryCount - 1 || planned[idx + 1].tag != tag
                        canReplace && prevOk && nextOk
                    } ?: continue
                    if (TransitionVarietyChecker.tierForTag(planned[targetIdx].tag) == TransitionTier.PLAIN) {
                        plainCountNow--
                    }
                    planned[targetIdx] = PlannedBoundary(tag, dir = null)
                    tagUseCounts[tag] = (tagUseCounts[tag] ?: 0) + 1
                    distinct = planned.map {
                        if (TransitionVarietyChecker.tierForTag(it.tag) == TransitionTier.PLAIN) "plain" else it.tag
                    }.toSet()
                }
            }
        }

        // Cycle 3 zoom presets (1.0x -> 1.5x -> 1.3x) so shot 1=1.0x, shot 2=1.5x and R8 never ping-pongs
        val zoomCycle = listOf("1.0x", "1.5x", "1.3x")

        val defaultHookText = VpmlSanitizer.deriveDefaultHookTitle(
            title = title,
            shot1SpokenScript = shots.firstOrNull()?.second,
        )

        val rawVpml = buildString {
            appendLine("---")
            appendLine("title: $title")
            if (defaultHookText.isNotBlank()) {
                appendLine("hook_title: $defaultHookText")
            }
            appendLine("output: $safeSlug.mp4")
            appendLine("camera: front")
            appendLine("---")
            shots.forEachIndexed { idx, (shotTitle, spoken) ->
                val shotNum = idx + 1
                val isFirst = idx == 0
                val isLast = idx == shots.lastIndex
                val zoom = zoomCycle[idx % zoomCycle.size]
                val incoming = if (idx > 0) planned[idx - 1] else null
                val outgoing = if (idx < boundaryCount) planned[idx] else null

                appendLine("""<shot id="$shotNum" title="$shotTitle" zoom="$zoom">""")
                when {
                    isFirst -> {
                        appendLine("""  <dir when="start" tone="${tone.directionTone}">Direct eye contact into lens</dir>""")
                    }
                    incoming?.tag == "exit-enter" -> {
                        val entryDir = TransitionVarietyChecker.oppositeDirection(incoming.dir) ?: "left"
                        appendLine("""  <exit-enter role="entry" dir="$entryDir" />""")
                    }
                    incoming?.tag == "look-off" -> {
                        val entryDir = incoming.dir ?: "left"
                        appendLine("""  <look-off role="entry" dir="$entryDir" />""")
                    }
                    incoming?.tag == "angle-30" -> {
                        val dirAttr = incoming.dir?.let { """ dir="$it"""" }.orEmpty()
                        appendLine("""  <angle-30 role="entry"$dirAttr />""")
                    }
                    else -> {
                        val energyHint = when (zoom) {
                            "1.5x" -> "Lean in slightly for emphasis"
                            "1.3x" -> "Direct to lens, steady energy"
                            else -> "Relaxed posture, open framing"
                        }
                        appendLine("""  <dir when="start" tone="${tone.directionTone}">$energyHint</dir>""")
                    }
                }
                appendLine("  ${spoken.trim()}")
                when {
                    isLast -> {
                        appendLine("""  <hold sec="0.5" end="true" />""")
                    }
                    outgoing == null || outgoing.tag == "cut" -> {
                        // Clean straight cut — no trailing transition tag
                    }
                    outgoing.tag == "hold" -> {
                        appendLine("""  <hold sec="0.4" end="true" />""")
                    }
                    outgoing.tag == "exit-enter" -> {
                        val exitDir = outgoing.dir ?: "right"
                        appendLine("""  <exit-enter role="exit" dir="$exitDir" />""")
                    }
                    outgoing.tag == "look-off" -> {
                        val exitDir = outgoing.dir ?: "left"
                        appendLine("""  <look-off role="exit" dir="$exitDir" />""")
                    }
                    outgoing.tag == "angle-30" -> {
                        val dirAttr = outgoing.dir?.let { """ dir="$it"""" }.orEmpty()
                        appendLine("""  <angle-30 role="exit"$dirAttr />""")
                    }
                    else -> {
                        appendLine("""  <${outgoing.tag} />""")
                    }
                }
                appendLine("</shot>")
                if (!isLast) appendLine()
            }
        }.trimEnd()

        return rawVpml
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
 * 1. Managed VideoProdPro Cloud AI (zero-setup trial & Studio subscription via Firebase proxy).
 * 2. Optional Bring-Your-Own-Key (BYOK) Cloud Gemini API for power users.
 * 3. On-Device Gemini Nano (ML Kit GenAI Prompt API) — private, zero-cost, offline-capable.
 * 4. Offline VPML Auto-Director — guaranteed deterministic fallback with zero external dependencies.
 *
 * Always call [close] when the owning ViewModel is cleared to release ML Kit resources.
 */
class AiScriptService(
    private val managedAiTransport: ManagedAiTransport? = null,
    private val defaultManagedEndpointUrl: () -> String = {
        HttpManagedAiTransport.resolveEndpointUrl("")
    },
) {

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
        entitlement: UserEntitlement? = null,
        onQuotaUpdated: (suspend (AiQuotaSnapshot) -> Unit)? = null,
    ): Result<AiScriptResult> = withContext(Dispatchers.IO) {
        val hasApiKey = settings.geminiApiKey.trim().isNotBlank()
        val managedEndpoint = settings.managedAiEndpointUrl.trim()
            .ifBlank { defaultManagedEndpointUrl().trim() }
        val hasManagedBackend = managedAiTransport != null && managedEndpoint.isNotBlank()
        val mode = settings.aiEngineMode

        when (mode) {
            TeleprompterSettings.AI_ENGINE_OFFLINE -> {
                Result.success(enforceTransitionVariety(OfflineVpmlDirector.run(request), request))
            }

            TeleprompterSettings.AI_ENGINE_MANAGED_CLOUD -> {
                if (!hasManagedBackend) {
                    Result.failure(
                        IllegalStateException(
                            "VideoCrew Managed Cloud AI endpoint is not configured yet. Deploy the Firebase proxy or add your own Gemini API key in Settings → Advanced.",
                        ),
                    )
                } else {
                    runManagedCloudAi(
                        endpointUrl = managedEndpoint,
                        request = request,
                        entitlement = entitlement ?: UserEntitlement(),
                        onQuotaUpdated = onQuotaUpdated,
                    )
                }
            }

            TeleprompterSettings.AI_ENGINE_CLOUD -> {
                if (!hasApiKey) {
                    Result.failure(
                        IllegalStateException(
                            "Cloud Gemini (BYOK) selected, but no Gemini API key is configured in Settings → Advanced.",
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
                    val offline = enforceTransitionVariety(OfflineVpmlDirector.run(request), request)
                    Result.success(
                        offline.copy(
                            note = "Used Offline Director ($reason)",
                        ),
                    )
                }
            }

            else -> {
                // AUTO:
                // 1. Personal BYOK Cloud Gemini key (if explicitly configured by a power user)
                // 2. Managed VideoProdPro Cloud AI (if backend endpoint configured & trial/Studio available)
                // 3. On-Device Gemini Nano (if supported & downloaded)
                // 4. Offline VPML Auto-Director (guaranteed fallback)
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

                if (hasManagedBackend) {
                    val effectiveEntitlement = entitlement ?: UserEntitlement()
                    // Single-shot edits and trial follow-ups (rewrites/hooks on a trial script)
                    // may still be allowed on the server even when script credits are 0; let the
                    // server enforce authoritatively.
                    if (effectiveEntitlement.canUseManagedCloudAi ||
                        request.isSingleShotEdit ||
                        request.isTrialFollowUp
                    ) {
                        val managedResult = runManagedCloudAi(
                            endpointUrl = managedEndpoint,
                            request = request,
                            entitlement = effectiveEntitlement,
                            onQuotaUpdated = onQuotaUpdated,
                        )
                        if (managedResult.isSuccess) return@withContext managedResult
                        val err = managedResult.exceptionOrNull()
                        if (err is ManagedAiQuotaExceededException) {
                            return@withContext Result.failure(err)
                        }
                        fallbackReason = err?.localizedMessage
                    } else {
                        return@withContext Result.failure(
                            ManagedAiQuotaExceededException(
                                quota = effectiveEntitlement.quota,
                                message = if (effectiveEntitlement.hasStudioSubscription) {
                                    "You've reached your monthly Pro AI script limit. Quota resets automatically next billing cycle."
                                } else {
                                    "You've used all ${effectiveEntitlement.quota.limit} Pro trial scripts. Upgrade to VideoCrew Pro for 200 scripts/month."
                                },
                            ),
                        )
                    }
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

                val offline = enforceTransitionVariety(OfflineVpmlDirector.run(request), request)
                val note = when {
                    fallbackReason != null -> "Cloud error ($fallbackReason); used Offline Director"
                    else -> null
                }
                Result.success(offline.copy(note = note))
            }
        }
    }

    private suspend fun runManagedCloudAi(
        endpointUrl: String,
        request: AiScriptRequest,
        entitlement: UserEntitlement,
        onQuotaUpdated: (suspend (AiQuotaSnapshot) -> Unit)?,
    ): Result<AiScriptResult> {
        val transport = managedAiTransport
            ?: return Result.failure(IllegalStateException("Managed Cloud AI transport unavailable"))

        val responseResult = transport.generateScript(
            endpointUrl = endpointUrl,
            request = request,
            entitlement = entitlement,
        )
        return responseResult.fold(
            onSuccess = { proxyRes ->
                proxyRes.quota?.let { onQuotaUpdated?.invoke(it) }
                val fallbackTitle = request.topicOrTitle.trim().ifBlank { "AI Script" }
                val normalized = when (request.action) {
                    AiScriptAction.GENERATE_HOOKS -> {
                        val hooks = proxyRes.hooks.ifEmpty {
                            HookOptionsParser.parse(proxyRes.vpmlScript)
                        }.ifEmpty {
                            OfflineVpmlDirector.generateHooks(
                                topic = fallbackTitle,
                                context = request.notesOrScript,
                                tone = request.tone,
                            )
                        }
                        AiScriptResult(
                            vpmlScript = hooks.joinToString("\n") { "${it.style} | ${it.text}" },
                            suggestedTitle = proxyRes.suggestedTitle.ifBlank { fallbackTitle },
                            engineUsed = AiEngineUsed.MANAGED_CLOUD,
                            hooks = hooks,
                            quota = proxyRes.quota,
                        )
                    }
                    AiScriptAction.GENERATE_FROM_IDEA,
                    AiScriptAction.AUTO_DIRECT_SHOTS,
                    -> {
                        val vpml = VpmlSanitizer.ensureMultiShotVpml(
                            rawOutput = proxyRes.vpmlScript,
                            fallbackTitle = proxyRes.suggestedTitle.ifBlank { fallbackTitle },
                            request = request,
                        )
                        enforceTransitionVariety(
                            AiScriptResult(
                                vpmlScript = vpml,
                                suggestedTitle = VpmlSanitizer.extractTitle(vpml, proxyRes.suggestedTitle),
                                engineUsed = AiEngineUsed.MANAGED_CLOUD,
                                quota = proxyRes.quota,
                            ),
                            request,
                        )
                    }
                    AiScriptAction.TIGHTEN_TO_DURATION,
                    AiScriptAction.POLISH_DELIVERY,
                    AiScriptAction.REVISE_SCRIPT,
                    -> {
                        val cleaned = VpmlSanitizer.cleanResponse(proxyRes.vpmlScript)
                        val spliced = if (request.isMultiShotSpliceEdit && !cleaned.startsWith("---")) {
                            VpmlShotEditor.spliceSingleShot(
                                originalVpml = request.notesOrScript,
                                targetShotId = request.targetShotIds.first(),
                                modelOutput = cleaned,
                            )
                        } else {
                            cleaned
                        }
                        enforceTransitionVariety(
                            AiScriptResult(
                                vpmlScript = spliced,
                                suggestedTitle = VpmlSanitizer.extractTitle(spliced, proxyRes.suggestedTitle),
                                engineUsed = AiEngineUsed.MANAGED_CLOUD,
                                shotEditAllowance = proxyRes.shotEditAllowance,
                                quota = proxyRes.quota,
                            ),
                            request,
                        )
                    }
                }
                Result.success(normalized)
            },
            onFailure = { err ->
                if (err is ManagedAiQuotaExceededException) {
                    err.quota?.let { onQuotaUpdated?.invoke(it) }
                }
                Result.failure(err)
            },
        )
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
        val primaryModel = TeleprompterSettings.normalizeGeminiModelName(modelName)
        val candidateModels = listOf(
            primaryModel,
            TeleprompterSettings.DEFAULT_GEMINI_MODEL,
            TeleprompterSettings.FALLBACK_GEMINI_MODEL,
            "gemini-3.5-flash",
        ).distinct()

        val prompt = AiPromptBuilder.buildPrompt(request, forCloud = true)
        val temperatureForAction = when (request.action) {
            AiScriptAction.GENERATE_HOOKS -> 0.80f
            AiScriptAction.GENERATE_FROM_IDEA -> 0.70f
            AiScriptAction.REVISE_SCRIPT -> 0.45f
            else -> 0.40f
        }
        val requestBody = CloudGeminiJsonCodec.encodeGenerateContentBody(
            prompt = prompt,
            temperature = temperatureForAction,
            maxOutputTokens = if (request.isSingleShotEdit) 1024 else 4096,
            systemInstruction = AiPromptBuilder.CLOUD_SYSTEM_INSTRUCTION,
        )

        var lastError: Throwable? = null
        for ((index, candidateModel) in candidateModels.withIndex()) {
            val attempt = callCloudGeminiModel(
                model = candidateModel,
                apiKey = apiKey,
                requestBody = requestBody,
            )
            if (attempt.isSuccess) {
                val rawText = attempt.getOrThrow()
                val baseResult = postProcessModelOutput(
                    rawText = rawText,
                    request = request,
                    engine = AiEngineUsed.CLOUD_GEMINI,
                    cloudRepairer = if (request.action == AiScriptAction.GENERATE_FROM_IDEA ||
                        request.action == AiScriptAction.AUTO_DIRECT_SHOTS ||
                        (request.action == AiScriptAction.REVISE_SCRIPT && !request.isSingleShotEdit)
                    ) {
                        { vpml, violations ->
                            val repairPrompt = TransitionVarietyChecker.buildRepairPrompt(vpml, violations)
                            val repairBody = CloudGeminiJsonCodec.encodeGenerateContentBody(
                                prompt = repairPrompt,
                                temperature = 0.2f,
                                maxOutputTokens = 4096,
                                systemInstruction = AiPromptBuilder.CLOUD_SYSTEM_INSTRUCTION,
                            )
                            callCloudGeminiModel(
                                model = candidateModel,
                                apiKey = apiKey,
                                requestBody = repairBody,
                            ).getOrNull()?.let { VpmlSanitizer.cleanResponse(it) }
                        }
                    } else {
                        null
                    },
                )
                val fallbackNote = if (index > 0) {
                    "Used $candidateModel ($primaryModel was temporarily unavailable)"
                } else {
                    baseResult.note
                }
                return Result.success(baseResult.copy(note = fallbackNote))
            }

            val err = attempt.exceptionOrNull()
            lastError = err
            // Fail fast on auth/key errors; retry fallback models on 404/429/503/timeouts.
            if (err is CloudGeminiHttpException && err.statusCode in listOf(400, 401, 403)) {
                return Result.failure(err)
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Cloud Gemini request failed"))
    }

    private class CloudGeminiHttpException(
        val statusCode: Int,
        message: String,
    ) : Exception(message)

    private fun callCloudGeminiModel(
        model: String,
        apiKey: String,
        requestBody: String,
    ): Result<String> {
        return runCatching {
            val encodedModel = URLEncoder.encode(model, "UTF-8")
            val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey"

            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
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
                    throw CloudGeminiHttpException(code, parsedErr ?: "HTTP $code from Gemini API")
                }
                CloudGeminiJsonCodec.extractTextFromResponse(body).getOrThrow()
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun postProcessModelOutput(
        rawText: String,
        request: AiScriptRequest,
        engine: AiEngineUsed,
        cloudRepairer: ((vpml: String, violations: List<TransitionViolation>) -> String?)? = null,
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
                enforceTransitionVariety(
                    result = AiScriptResult(
                        vpmlScript = vpml,
                        suggestedTitle = VpmlSanitizer.extractTitle(vpml, fallbackTitle),
                        engineUsed = engine,
                    ),
                    request = request,
                    cloudRepairer = cloudRepairer,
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
            AiScriptAction.REVISE_SCRIPT,
            -> {
                val cleaned = VpmlSanitizer.cleanResponse(rawText)
                val finalVpml = if (request.isMultiShotSpliceEdit) {
                    VpmlShotEditor.spliceSingleShot(
                        originalVpml = request.notesOrScript,
                        targetShotId = request.targetShotIds.first(),
                        modelOutput = cleaned,
                    )
                } else {
                    cleaned
                }
                enforceTransitionVariety(
                    result = AiScriptResult(
                        vpmlScript = finalVpml,
                        suggestedTitle = VpmlSanitizer.extractTitle(finalVpml, fallbackTitle),
                        engineUsed = engine,
                    ),
                    request = request,
                    cloudRepairer = cloudRepairer,
                )
            }
        }
    }

    private fun enforceTransitionVariety(
        result: AiScriptResult,
        request: AiScriptRequest,
        cloudRepairer: ((vpml: String, violations: List<TransitionViolation>) -> String?)? = null,
    ): AiScriptResult {
        if (request.action == AiScriptAction.GENERATE_HOOKS) return result
        if (!result.vpmlScript.contains("<shot", ignoreCase = true)) return result

        val rawBefore = result.vpmlScript
        val initialCheck = TransitionVarietyChecker.check(
            vpml = rawBefore,
            tone = request.tone,
            targetWpm = request.targetWpm,
        )
        if (initialCheck.isPassing) {
            return result.copy(transitionReport = initialCheck)
        }

        // Single optional cloud repair attempt for BYOK Cloud Gemini before deterministic rewrite
        var candidateVpml = rawBefore
        var repairedViaCloud = false
        if (cloudRepairer != null) {
            val repaired = runCatching { cloudRepairer(rawBefore, initialCheck.violations) }.getOrNull()
            if (!repaired.isNullOrBlank() && repaired.contains("<shot", ignoreCase = true)) {
                val repairCheck = TransitionVarietyChecker.check(
                    vpml = repaired,
                    tone = request.tone,
                    targetWpm = request.targetWpm,
                )
                if (repairCheck.isPassing) {
                    return result.copy(
                        vpmlScript = repaired,
                        transitionReport = repairCheck,
                        originalVpmlBeforeRewrite = rawBefore,
                        varietyChangesApplied = initialCheck.violations.size,
                    )
                }
                if (repairCheck.violations.size < initialCheck.violations.size) {
                    candidateVpml = repaired
                    repairedViaCloud = true
                }
            }
        }

        val rewrite = TransitionVarietyChecker.rewrite(
            vpml = candidateVpml,
            tone = request.tone,
            targetWpm = request.targetWpm,
        )
        val totalChanges = if (repairedViaCloud) {
            max(rewrite.changesApplied, initialCheck.violations.size)
        } else {
            rewrite.changesApplied
        }
        return result.copy(
            vpmlScript = rewrite.rewrittenVpml,
            transitionReport = rewrite.finalReport,
            originalVpmlBeforeRewrite = if (rewrite.rewrittenVpml != rawBefore) rawBefore else null,
            varietyChangesApplied = totalChanges,
        )
    }

    fun close() {
        synchronized(modelLock) {
            runCatching { nanoModel?.close() }
            nanoModel = null
        }
    }
}
