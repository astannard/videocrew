package com.uppergrades.videoprodpro.wear.ui

import com.uppergrades.videoprodpro.shared.WearSceneSummary

/**
 * Puts the phone's shots into script order and groups them into scenes the way the phone's
 * scene list does, so the watch shows the same scenes, shots, names and numbers.
 *
 * - A scene is the run of shots that share a `parentSceneTitle`. Scenes keep the order in which
 *   they first appear in the phone's list.
 * - Inside a scene, shots are in shot-number order, even if they arrived out of order.
 * - The same script imported twice gives two scenes with the same title: a repeated shot number
 *   under the same title starts the next copy, like the phone's "shot numbers start again" rule.
 * - A shot with no scene title is a scene of its own, in its place in the list.
 */
internal object WearScriptOrder {

    fun groups(scenes: List<WearSceneSummary>): List<WearSceneGroup> {
        if (scenes.isEmpty()) return emptyList()

        data class Key(val title: String, val copy: Int)

        val byKey = LinkedHashMap<Any, MutableList<WearSceneSummary>>()
        val seenNumbers = HashMap<Pair<String, Int>, Int>()
        val lastCopyForTitle = HashMap<String, Int>()

        for (shot in scenes) {
            val title = titleOf(shot)
            if (title == null) {
                byKey[shot.id] = mutableListOf(shot)
                continue
            }
            val number = shot.shotNumber
            val copy = if (number != null) {
                val seen = seenNumbers[title to number] ?: 0
                seenNumbers[title to number] = seen + 1
                seen
            } else {
                lastCopyForTitle[title] ?: 0
            }
            lastCopyForTitle[title] = copy
            byKey.getOrPut(Key(title, copy)) { mutableListOf() }.add(shot)
        }

        return byKey.values.map { shots ->
            val title = titleOf(shots.first())
            WearSceneGroup(
                groupTitle = title,
                // Stable sort: shots without a number keep their arrival order, after numbered ones.
                shots = shots.sortedBy { it.shotNumber ?: Int.MAX_VALUE },
            )
        }
    }

    /** All shots, flattened in script order. */
    fun order(scenes: List<WearSceneSummary>): List<WearSceneSummary> =
        groups(scenes).flatMap { it.shots }

    /**
     * The shot's name as the phone shows it: "Shot 2" plus any distinct label, with the scene's
     * title and a repeated "Shot N" prefix removed. A shot outside a scene keeps its full title.
     */
    fun shotLabel(shot: WearSceneSummary, fallbackNumber: Int): String {
        val title = titleOf(shot) ?: return shot.title
        val number = shot.shotNumber ?: fallbackNumber
        val distinct = distinctShotLabel(shot.title, title)
        return if (distinct != null) "Shot $number · $distinct" else "Shot $number"
    }

    private fun titleOf(shot: WearSceneSummary): String? =
        shot.parentSceneTitle?.trim()?.takeIf { it.isNotBlank() }

    private val leadingShotPrefixRegex = Regex(
        "^Shot\\s+[A-Za-z0-9_.-]+(?:\\s*[:\\-–—·|]\\s*|\\s*$)",
        RegexOption.IGNORE_CASE,
    )
    private val leadingSeparatorRegex = Regex("^[\\s·:\\-–—|]+")

    /** Same rule as the phone's `ScriptReaderFormatter.distinctShotLabel`. */
    internal fun distinctShotLabel(sceneTitle: String, parentSceneTitle: String?): String? {
        var candidate = sceneTitle.trim()
        if (candidate.isEmpty()) return null
        val parent = parentSceneTitle?.trim().orEmpty()
        if (parent.isNotEmpty()) {
            if (candidate.equals(parent, ignoreCase = true)) return null
            if (candidate.startsWith(parent, ignoreCase = true)) {
                val afterParent = candidate.substring(parent.length)
                if (afterParent.isEmpty() || leadingSeparatorRegex.containsMatchIn(afterParent)) {
                    candidate = leadingSeparatorRegex.replaceFirst(afterParent, "").trim()
                }
            }
        }
        candidate = leadingShotPrefixRegex.replaceFirst(candidate, "").trim()
        return candidate.ifEmpty { null }
    }
}
