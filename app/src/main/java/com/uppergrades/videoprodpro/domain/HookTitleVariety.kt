package com.uppergrades.videoprodpro.domain

/**
 * Picks a fresh entrance animation and position for a new video's hook title so a run of
 * videos keeps one brand look (colours, font) without every opening feeling templated.
 *
 * Deterministic per [seed] (the scene id), so reopening Assembly Studio gives the same pick,
 * and it never repeats the previous video's entrance or position when another option exists.
 */
object HookTitleVariety {
    private val ENTRANCES = listOf(
        HookTitleEntranceTransition.SOFT_FADE,
        HookTitleEntranceTransition.DROP_IN,
        HookTitleEntranceTransition.WALL_SNAP,
        HookTitleEntranceTransition.WORD_POP,
    )
    private val POSITIONS = listOf(
        HookTitlePosition.UPPER,
        HookTitlePosition.TOP,
        HookTitlePosition.CENTER,
    )

    fun vary(
        base: HookTitleConfig,
        seed: String,
        lastEntranceKey: String?,
        lastPositionKey: String?,
    ): HookTitleConfig {
        val hash = seed.hashCode().toLong() and 0x7fffffffL
        val entrances = ENTRANCES.filter { it.key != lastEntranceKey }.ifEmpty { ENTRANCES }
        val positions = POSITIONS.filter { it.key != lastPositionKey }.ifEmpty { POSITIONS }
        return base.copy(
            entranceTransition = entrances[(hash % entrances.size).toInt()],
            position = positions[((hash / 7) % positions.size).toInt()],
        )
    }
}
