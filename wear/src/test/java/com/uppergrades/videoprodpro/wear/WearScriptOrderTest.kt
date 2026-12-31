package com.uppergrades.videoprodpro.wear

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.wear.ui.WearScriptOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class WearScriptOrderTest {

    private fun shot(
        id: String,
        scene: String?,
        number: Int?,
        total: Int? = null,
        title: String = id,
    ) = WearSceneSummary(
        id = id,
        title = title,
        spokenScript = "",
        parentSceneTitle = scene,
        shotNumber = number,
        totalShotsInScene = total,
    )

    @Test
    fun inOrderDataKeepsScenesAndShotsInScriptOrder() {
        val scenes = listOf(
            shot("a1", "Lighting Tips", 1, 3),
            shot("a2", "Lighting Tips", 2, 3),
            shot("a3", "Lighting Tips", 3, 3),
            shot("b1", "Sound Tips", 1, 2),
            shot("b2", "Sound Tips", 2, 2),
        )

        val groups = WearScriptOrder.groups(scenes)

        assertThat(groups.map { it.groupTitle }).containsExactly("Lighting Tips", "Sound Tips").inOrder()
        assertThat(groups[0].shots.map { it.id }).containsExactly("a1", "a2", "a3").inOrder()
        assertThat(groups[1].shots.map { it.id }).containsExactly("b1", "b2").inOrder()
    }

    @Test
    fun outOfOrderShotsAreSortedAndRegroupedUnderTheirScene() {
        // Two scenes with several shots each, arriving shuffled and interleaved.
        val scenes = listOf(
            shot("a3", "Lighting Tips", 3, 3),
            shot("b2", "Sound Tips", 2, 3),
            shot("a1", "Lighting Tips", 1, 3),
            shot("b3", "Sound Tips", 3, 3),
            shot("a2", "Lighting Tips", 2, 3),
            shot("b1", "Sound Tips", 1, 3),
        )

        val groups = WearScriptOrder.groups(scenes)

        assertThat(groups).hasSize(2)
        assertThat(groups[0].groupTitle).isEqualTo("Lighting Tips")
        assertThat(groups[0].shots.map { it.id }).containsExactly("a1", "a2", "a3").inOrder()
        assertThat(groups[1].groupTitle).isEqualTo("Sound Tips")
        assertThat(groups[1].shots.map { it.id }).containsExactly("b1", "b2", "b3").inOrder()
        assertThat(WearScriptOrder.order(scenes).map { it.id })
            .containsExactly("a1", "a2", "a3", "b1", "b2", "b3").inOrder()
    }

    @Test
    fun orderingIsStableWhenAppliedTwice() {
        val scenes = listOf(
            shot("b2", "Sound Tips", 2),
            shot("a2", "Lighting Tips", 2),
            shot("b1", "Sound Tips", 1),
            shot("a1", "Lighting Tips", 1),
        )
        val once = WearScriptOrder.order(scenes)
        assertThat(WearScriptOrder.order(once)).isEqualTo(once)
    }

    @Test
    fun sameScriptImportedTwiceStaysAsTwoScenes() {
        // The phone starts a new scene when shot numbers start again under the same title.
        val scenes = listOf(
            shot("first-1", "Lighting Tips", 1),
            shot("first-2", "Lighting Tips", 2),
            shot("second-1", "Lighting Tips", 1),
            shot("second-2", "Lighting Tips", 2),
        )

        val groups = WearScriptOrder.groups(scenes)

        assertThat(groups.map { g -> g.shots.map { it.id } })
            .containsExactly(listOf("first-1", "first-2"), listOf("second-1", "second-2")).inOrder()
    }

    @Test
    fun standaloneScenesStayInPlaceAsTheirOwnScene() {
        val scenes = listOf(
            shot("intro", null, null, title = "Intro"),
            shot("a2", "Lighting Tips", 2),
            shot("a1", "Lighting Tips", 1),
            shot("outro", null, null, title = "Outro"),
        )

        val groups = WearScriptOrder.groups(scenes)

        assertThat(groups.map { g -> g.shots.map { it.id } })
            .containsExactly(listOf("intro"), listOf("a1", "a2"), listOf("outro")).inOrder()
        assertThat(groups[0].groupTitle).isNull()
    }

    @Test
    fun shotLabelMatchesThePhone() {
        assertThat(
            WearScriptOrder.shotLabel(shot("a", "Lighting Tips", 2, title = "Lighting Tips · Shot 2: Key light"), 1),
        ).isEqualTo("Shot 2 · Key light")
        assertThat(WearScriptOrder.shotLabel(shot("a", "Lighting Tips", 3, title = "Shot 3"), 1))
            .isEqualTo("Shot 3")
        assertThat(WearScriptOrder.shotLabel(shot("a", "Lighting Tips", 1, title = "Lighting Tips"), 1))
            .isEqualTo("Shot 1")
        assertThat(WearScriptOrder.shotLabel(shot("a", null, null, title = "My Vlog"), 1))
            .isEqualTo("My Vlog")
    }
}
