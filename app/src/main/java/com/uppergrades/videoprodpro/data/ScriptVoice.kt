package com.uppergrades.videoprodpro.data

import com.uppergrades.videoprodpro.domain.AiTone
import kotlinx.serialization.Serializable

/**
 * Coarse delivery pacing tier for a [ScriptVoice].
 * Maps directly to Prod Pro's transition variety budget and director cues.
 */
@Serializable
enum class VoicePacing(
    val displayName: String,
    val directionTone: String,
    val defaultTone: AiTone,
) {
    CALM(
        displayName = "Calm",
        directionTone = "calm",
        defaultTone = AiTone.CALM_EXPLAINER,
    ),
    CONVERSATIONAL(
        displayName = "Conversational",
        directionTone = "warm",
        defaultTone = AiTone.WARM_CONFIDENT,
    ),
    ENERGETIC(
        displayName = "Energetic",
        directionTone = "energetic",
        defaultTone = AiTone.ENERGETIC_SHORT,
    ),
}

/**
 * Defines a reusable spoken-word writing voice for AI script generation and editing.
 * Every scene uses at most one [ScriptVoice] across all of its shots for delivery consistency.
 */
@Serializable
data class ScriptVoice(
    val id: String,
    val name: String,
    val shortSummary: String,
    val stylePrompt: String,
    val wordsToAvoid: String = "",
    val samplePhrase: String = "",
    val pacing: VoicePacing = VoicePacing.CONVERSATIONAL,
    val mappedToneName: String? = null,
    val isBuiltIn: Boolean = false,
    val isCustomized: Boolean = false,
) {
    val effectiveTone: AiTone
        get() = mappedToneName
            ?.let { raw -> runCatching { AiTone.valueOf(raw) }.getOrNull() }
            ?: pacing.defaultTone

    val effectiveDirectionTone: String
        get() = effectiveTone.directionTone

    /**
     * Compact, structured instruction block sent to Cloud Gemini / Firebase proxy.
     * Bounded to keep prompt token overhead predictable and within server validation limits.
     */
    fun toCloudPromptInstructions(): String {
        val parts = buildList {
            val cleanedStyle = stylePrompt.trim().take(360)
            if (cleanedStyle.isNotBlank()) {
                add(cleanedStyle)
            }
            val avoid = wordsToAvoid.trim().take(120)
            if (avoid.isNotBlank()) {
                add("Avoid: $avoid.")
            }
            val sample = samplePhrase.trim().take(110)
            if (sample.isNotBlank()) {
                add("Example cadence: \"$sample\"")
            }
        }
        return parts.joinToString(" ").trim().take(580)
    }

    /**
     * Ultra-compact one-line voice summary for on-device Gemini Nano prompts.
     */
    fun toNanoCompactSummary(): String {
        val base = stylePrompt.trim().ifBlank { shortSummary.trim() }.take(140)
        val avoid = wordsToAvoid.trim().take(60)
        return buildString {
            append(name.trim())
            if (base.isNotBlank()) {
                append(" — ")
                append(base)
            }
            if (avoid.isNotBlank()) {
                append(" Avoid: ")
                append(avoid)
            }
        }
    }
}

@Serializable
data class ScriptVoiceLibraryDatabase(
    val builtInOverrides: List<ScriptVoice> = emptyList(),
    val customVoices: List<ScriptVoice> = emptyList(),
)

object BuiltInScriptVoices {

    const val ID_FRIENDLY_SUPPORTIVE = "friendly_supportive"
    const val ID_PROFESSIONAL_BUSINESS = "professional_business"
    const val ID_CLEAR_TEACHER = "clear_teacher"
    const val ID_PUNCHY_SHORT_FORM = "punchy_short_form"
    const val ID_STORYTELLER = "storyteller"
    const val ID_DIRECT_NO_NONSENSE = "direct_no_nonsense"

    const val DEFAULT_ID = ID_FRIENDLY_SUPPORTIVE

    val all: List<ScriptVoice> = listOf(
        ScriptVoice(
            id = ID_FRIENDLY_SUPPORTIVE,
            name = "Friendly & Supportive",
            shortSummary = "Warm, encouraging, approachable friend speaking to camera.",
            stylePrompt = "Speak like a knowledgeable, supportive friend talking one-to-one to camera. Use warm, plain English, natural contractions, and reassuring momentum without ever sounding patronizing.",
            wordsToAvoid = "corporate jargon, hype slang, clickbait",
            samplePhrase = "If this part has felt tricky, you are not alone — here is the simple way to make it click.",
            pacing = VoicePacing.CONVERSATIONAL,
            mappedToneName = AiTone.WARM_CONFIDENT.name,
            isBuiltIn = true,
            isCustomized = false,
        ),
        ScriptVoice(
            id = ID_PROFESSIONAL_BUSINESS,
            name = "Professional Business",
            shortSummary = "Crisp, credible, executive clarity with zero fluff.",
            stylePrompt = "Deliver crisp, credible, structured communication suited for LinkedIn, founders, and client updates. Lead with the outcome, back it with concrete specifics, and keep sentences composed and authoritative.",
            wordsToAvoid = "slang, filler words, overly casual idioms, exclamation hype",
            samplePhrase = "Three changes cut our onboarding time in half last quarter. Here is what actually moved the needle.",
            pacing = VoicePacing.CALM,
            mappedToneName = AiTone.CALM_EXPLAINER.name,
            isBuiltIn = true,
            isCustomized = false,
        ),
        ScriptVoice(
            id = ID_CLEAR_TEACHER,
            name = "Clear Teacher",
            shortSummary = "Patient, step-by-step explanations with clean pauses.",
            stylePrompt = "Explain concepts step by step with calm clarity and logical signposting. Break complex ideas into one simple action per shot, using everyday analogies so viewers never feel lost.",
            wordsToAvoid = "unexplained acronyms, rushed lists, filler",
            samplePhrase = "Start with one small check before you change anything else — watch how cleanly the next step follows.",
            pacing = VoicePacing.CALM,
            mappedToneName = AiTone.CALM_EXPLAINER.name,
            isBuiltIn = true,
            isCustomized = false,
        ),
        ScriptVoice(
            id = ID_PUNCHY_SHORT_FORM,
            name = "Punchy Short-Form",
            shortSummary = "Fast hooks, tight 6–10 word sentences, high retention.",
            stylePrompt = "Write tight, high-retention short-form scripts for Reels, Shorts, and TikTok. Open with immediate tension, keep sentences crisp (6 to 10 words), cut every unnecessary syllable, and land on a sharp takeaway.",
            wordsToAvoid = "slow introductions, rambling transitions, passive voice",
            samplePhrase = "Most people fix the wrong setting first. Tap this once and your lighting stays locked.",
            pacing = VoicePacing.ENERGETIC,
            mappedToneName = AiTone.ENERGETIC_SHORT.name,
            isBuiltIn = true,
            isCustomized = false,
        ),
        ScriptVoice(
            id = ID_STORYTELLER,
            name = "Storyteller",
            shortSummary = "Relatable setup, vivid turning point, memorable lesson.",
            stylePrompt = "Build a vivid spoken narrative with a relatable moment, a clear turning point, and a grounded lesson. Use concrete sensory details and rhythmic pacing that feels natural read aloud.",
            wordsToAvoid = "dry bullet-point phrasing, generic morals",
            samplePhrase = "Two minutes before going live, the audio dropped completely — and it taught me a rule I still use.",
            pacing = VoicePacing.CONVERSATIONAL,
            mappedToneName = AiTone.STORYTELLING.name,
            isBuiltIn = true,
            isCustomized = false,
        ),
        ScriptVoice(
            id = ID_DIRECT_NO_NONSENSE,
            name = "Direct & No-Nonsense",
            shortSummary = "Practical, numbers-first, cuts straight to what works.",
            stylePrompt = "Be blunt, practical, and honest. Skip warm-up pleasantries, challenge common myths directly, prioritize numbers and testable facts, and tell the viewer plainly what to do and what to skip.",
            wordsToAvoid = "hedging, fluff, soft disclaimers, buzzwords",
            samplePhrase = "You do not need another lens. Fix your distance from the window and you get eighty percent of the result.",
            pacing = VoicePacing.CONVERSATIONAL,
            mappedToneName = AiTone.WARM_CONFIDENT.name,
            isBuiltIn = true,
            isCustomized = false,
        ),
    )

    private val byId: Map<String, ScriptVoice> = all.associateBy { it.id }

    fun defaultVoice(): ScriptVoice = byId.getValue(DEFAULT_ID)

    fun findById(id: String?): ScriptVoice? = id?.trim()?.let { byId[it] }

    fun mapLegacyToneToVoiceId(tone: AiTone): String = when (tone) {
        AiTone.WARM_CONFIDENT -> ID_FRIENDLY_SUPPORTIVE
        AiTone.ENERGETIC_SHORT -> ID_PUNCHY_SHORT_FORM
        AiTone.CALM_EXPLAINER -> ID_CLEAR_TEACHER
        AiTone.STORYTELLING -> ID_STORYTELLER
    }
}
