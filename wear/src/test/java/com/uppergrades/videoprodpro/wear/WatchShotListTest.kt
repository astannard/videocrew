package com.uppergrades.videoprodpro.wear

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.wear.ui.WearUiState
import com.uppergrades.videoprodpro.wear.ui.groupShotsByScene
import com.uppergrades.videoprodpro.wear.ui.shotName
import org.junit.Test

class WatchShotListTest {

    private fun shot(id: String, scene: String? = null, number: Int? = null, title: String = id) =
        WearSceneSummary(id = id, title = title, spokenScript = "", parentSceneTitle = scene, shotNumber = number)

    private fun ids(shots: List<WearSceneSummary>) =
        groupShotsByScene(shots).map { group -> group.shots.map { it.id } }

    @Test
    fun mixedUpShotsGoUnderTheirSceneInNumberOrder() {
        val shots = listOf(
            shot("a1", "A", 1), shot("b1", "B", 1), shot("a3", "A", 3), shot("b2", "B", 2), shot("a2", "A", 2),
        )
        assertThat(ids(shots)).containsExactly(listOf("a1", "a2", "a3"), listOf("b1", "b2")).inOrder()
    }

    @Test
    fun sameScriptImportedTwiceStaysAsTwoScenes() {
        val shots = listOf(shot("a1", "A", 1), shot("a2", "A", 2), shot("x1", "A", 1), shot("x2", "A", 2))
        assertThat(ids(shots)).containsExactly(listOf("a1", "a2"), listOf("x1", "x2")).inOrder()
        assertThat(WearUiState(scenes = shots, selectedSceneId = "a2").hasNextShotInScene).isFalse()
    }

    @Test
    fun singleShotsDoNotJoinTheSceneAboveThem() {
        val shots = listOf(shot("a1", "A", 1), shot("s1"), shot("s2"), shot("b1", "B", 1))
        assertThat(ids(shots)).containsExactly(listOf("a1"), listOf("s1", "s2"), listOf("b1")).inOrder()
        val state = WearUiState(scenes = shots, selectedSceneId = "s2")
        assertThat(state.currentSceneShots.map { it.id }).containsExactly("s1", "s2").inOrder()
        assertThat(state.nextSceneFirstShot?.id).isEqualTo("b1")
    }

    @Test
    fun shotNameLeavesOutTheSceneAndShotNumber() {
        assertThat(shot("1", "Lighting tips", 3, "Lighting tips · Shot 3: Window").shotName()).isEqualTo("Window")
        assertThat(shot("1", "Lighting tips", 3, "Lighting tips · Shot 3").shotName()).isNull()
        assertThat(shot("1", "Light", 1, "Lighting setup").shotName()).isEqualTo("Lighting setup")
        assertThat(shot("1", title = "Shot 1: Hello").shotName()).isEqualTo("Shot 1: Hello")
    }
}
