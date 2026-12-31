package com.uppergrades.videoprodpro.wear.ui

import com.uppergrades.videoprodpro.shared.WearSceneSummary

private val shotPrefixRegex = Regex(
    "^Shot\\s+[A-Za-z0-9_.-]+(?:\\s*[:\\-–—·|]\\s*|\\s*$)",
    RegexOption.IGNORE_CASE,
)
private val separatorRegex = Regex("^[\\s·:\\-–—|]+")

private val WearSceneSummary.sceneTitle: String?
    get() = parentSceneTitle?.trim()?.takeIf { it.isNotEmpty() }

/**
 * Puts every shot under its own scene, with scenes in the phone's order and shots in number order.
 * A second copy of a script stays separate, because its shot numbers repeat. Shots that belong to
 * no scene are kept together where they sit in the list.
 */
internal fun groupShotsByScene(shots: List<WearSceneSummary>): List<WearSceneGroup> {
    val groups = mutableListOf<Pair<String?, MutableList<WearSceneSummary>>>()
    for (shot in shots) {
        val title = shot.sceneTitle
        val group = if (title == null) {
            groups.lastOrNull()?.takeIf { it.first == null }
        } else {
            groups.lastOrNull { (groupTitle, members) ->
                groupTitle == title &&
                    (shot.shotNumber == null || members.none { it.shotNumber == shot.shotNumber })
            }
        }
        if (group != null) group.second.add(shot) else groups.add(title to mutableListOf(shot))
    }
    return groups.map { (title, members) ->
        val canSort = title != null && members.all { it.shotNumber != null }
        WearSceneGroup(title, if (canSort) members.sortedBy { it.shotNumber } else members.toList())
    }
}

/**
 * The shot's own name. The phone sends "Scene · Shot 3: Name", and on the watch the scene name
 * filled the space, so every shot looked the same. Null when the shot has no name of its own.
 */
internal fun WearSceneSummary.shotName(): String? {
    val scene = sceneTitle ?: return title.trim().ifEmpty { null }
    var name = title.trim()
    if (name.startsWith(scene, ignoreCase = true)) {
        val rest = name.substring(scene.length)
        if (rest.isEmpty() || separatorRegex.containsMatchIn(rest)) {
            name = separatorRegex.replaceFirst(rest, "").trim()
        }
    }
    return shotPrefixRegex.replaceFirst(name, "").trim().ifEmpty { null }
}
