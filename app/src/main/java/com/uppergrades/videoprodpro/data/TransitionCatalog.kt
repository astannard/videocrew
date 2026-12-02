package com.uppergrades.videoprodpro.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TransitionCatalog(
    val version: Int = 1,
    val markupFormat: String = "<tag />",
    val categories: List<TransitionCategory> = emptyList(),
) {
    val allTransitions: List<ShotTransition>
        get() = categories.flatMap { it.transitions }

    /**
     * Resolves a transition by its HTML-like [ShotTransition.tag] (e.g. `punch-in` or `<punch-in />`),
     * [ShotTransition.id], [ShotTransition.title], or any alias.
     */
    fun findByMarkup(rawName: String): ShotTransition? {
        val stripped = rawName
            .trim()
            .removePrefix("<")
            .removeSuffix(">")
            .removeSuffix("/")
            .trim()
            .substringBefore(' ')
        val needle = normalizeKey(stripped)
        if (needle.isEmpty()) return null
        val fullNeedle = normalizeKey(rawName)
        return allTransitions.firstOrNull { transition ->
            normalizeKey(transition.tag) == needle ||
                normalizeKey(transition.id) == needle ||
                normalizeKey(transition.title) == fullNeedle ||
                transition.aliases.any { normalizeKey(it) == fullNeedle || normalizeKey(it) == needle }
        }
    }

    companion object {
        const val ASSET_FILE_NAME = "transitions.json"

        private val json = Json {
            ignoreUnknownKeys = true
        }

        fun fromJson(jsonString: String): TransitionCatalog =
            json.decodeFromString(serializer(), jsonString)

        fun loadFromAssets(context: Context): TransitionCatalog {
            val raw = context.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }
            return fromJson(raw)
        }

        private fun normalizeKey(value: String): String =
            value.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")
    }
}

@Serializable
data class TransitionCategory(
    val id: String,
    val title: String,
    val transitions: List<ShotTransition> = emptyList(),
)

@Serializable
data class ShotTransition(
    val id: String,
    val tag: String,
    val markupTag: String,
    val title: String,
    val aliases: List<String> = emptyList(),
    val exitCue: String,
    val entryCue: String,
    val bestUsedFor: String,
)
