package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.TimelineAction
import com.uppergrades.videoprodpro.data.TimelineActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptReaderFormatterTest {

    @Test
    fun buildInlineSegments_insertsCuesAtWordBoundariesAndIgnoresEndOfClipHolds() {
        val spoken = "If you see one plus one, do not write two."
        val actions = listOf(
            TimelineAction(
                id = "a1",
                type = TimelineActionType.ZOOM,
                positionFraction = 0.5f,
                wordIndex = 6,
                label = "Punch in to 1.5x",
                zoomRatio = 1.5f,
            ),
            TimelineAction(
                id = "a2",
                type = TimelineActionType.HOLD,
                positionFraction = 1f,
                wordIndex = 10,
                label = "Hold pose 0.5s",
                endOfClip = true,
            ),
        )

        val segments = ScriptReaderFormatter.buildInlineSegments(spoken, actions)

        assertEquals(3, segments.size)
        assertEquals(ScriptReadSegment.SpokenText("If you see one plus one,"), segments[0])
        val cue = segments[1] as ScriptReadSegment.InlineCue
        assertEquals("Punch in to 1.5x", cue.label)
        assertTrue(cue.isZoom)
        assertEquals(ScriptReadSegment.SpokenText("do not write two."), segments[2])
    }

    @Test
    fun buildInlineSegments_returnsPlainSpokenTextWhenNoInlineActions() {
        val segments = ScriptReaderFormatter.buildInlineSegments(
            spokenScript = "  Hello world.\n\nSecond line.  ",
            timelineActions = emptyList(),
        )

        assertEquals(
            listOf(ScriptReadSegment.SpokenText("Hello world.\n\nSecond line.")),
            segments,
        )
    }

    @Test
    fun resolveSceneGroup_extractsOnlyContiguousGroupAndSplitsBackToBackReimports() {
        val scenes = listOf(
            sampleScene(id = "a1", title = "Hook", parent = "CS Guide", shotNumber = 1),
            sampleScene(id = "a2", title = "Body", parent = "CS Guide", shotNumber = 2),
            sampleScene(id = "b1", title = "Hook", parent = "CS Guide", shotNumber = 1),
            sampleScene(id = "b2", title = "Body", parent = "CS Guide", shotNumber = 2),
        )

        assertTrue(ScriptReaderFormatter.isGroupHeaderAt(scenes, 0))
        assertFalse(ScriptReaderFormatter.isGroupHeaderAt(scenes, 1))
        assertTrue(ScriptReaderFormatter.isGroupHeaderAt(scenes, 2))
        assertFalse(ScriptReaderFormatter.isGroupHeaderAt(scenes, 3))

        val secondGroup = ScriptReaderFormatter.resolveSceneGroup(scenes, focusSceneId = "b1")
        assertEquals("CS Guide", secondGroup.title)
        assertEquals(listOf("b1", "b2"), secondGroup.shots.map { it.id })
        assertEquals(0, secondGroup.focusedShotIndex)
    }

    @Test
    fun resolveSceneGroup_tracksFocusedShotIndexWithinContiguousGroup() {
        val scenes = listOf(
            sampleScene(id = "s1", title = "Hook", parent = "CS Guide", shotNumber = 1),
            sampleScene(id = "s2", title = "No Tech", parent = "CS Guide", shotNumber = 2),
            sampleScene(id = "s3", title = "Other Scene", parent = null, shotNumber = null),
            sampleScene(id = "s4", title = "Later Copy", parent = "CS Guide", shotNumber = 1),
        )

        val group = ScriptReaderFormatter.resolveSceneGroup(scenes, focusSceneId = "s2")

        assertEquals("CS Guide", group.title)
        assertEquals(listOf("s1", "s2"), group.shots.map { it.id })
        assertEquals(1, group.focusedShotIndex)
    }

    @Test
    fun resolveSceneGroup_returnsSingleSceneForStandaloneScene() {
        val scenes = listOf(
            sampleScene(id = "s1", title = "Standalone Hook", parent = null, shotNumber = null),
            sampleScene(id = "s2", title = "Another Scene", parent = null, shotNumber = null),
        )

        val group = ScriptReaderFormatter.resolveSceneGroup(scenes, focusSceneId = "s1")

        assertEquals("Standalone Hook", group.title)
        assertEquals(listOf("s1"), group.shots.map { it.id })
        assertEquals(0, group.focusedShotIndex)
    }

    @Test
    fun buildTopLevelEntries_collapsesMultiShotScenesIntoOneEntryPerScene() {
        val scenes = listOf(
            sampleScene(id = "solo1", title = "Standalone Intro", parent = null, shotNumber = null),
            sampleScene(id = "cs1", title = "Hook", parent = "CS Guide", shotNumber = 1),
            sampleScene(id = "cs2", title = "No Tech", parent = "CS Guide", shotNumber = 2),
            sampleScene(id = "cs3", title = "Closing", parent = "CS Guide", shotNumber = 3),
            sampleScene(id = "solo2", title = "Standalone Outro", parent = null, shotNumber = null),
        )

        val entries = ScriptReaderFormatter.buildTopLevelEntries(scenes)

        assertEquals(3, entries.size)
        assertTrue(entries[0] is SceneListEntry.SingleScene)
        val multi = entries[1] as SceneListEntry.MultiShotScene
        assertEquals("CS Guide", multi.title)
        assertEquals("cs1", multi.firstShotId)
        assertEquals(listOf("cs1", "cs2", "cs3"), multi.shots.map { it.id })
        assertTrue(entries[2] is SceneListEntry.SingleScene)
    }

    @Test
    fun distinctShotLabel_stripsParentTitleAndGenericShotNumber() {
        assertEquals(
            null,
            ScriptReaderFormatter.distinctShotLabel(
                sceneTitle = "Compiler vs Interpreter · Shot 1",
                parentSceneTitle = "Compiler vs Interpreter",
            ),
        )
        assertEquals(
            "Hook",
            ScriptReaderFormatter.distinctShotLabel(
                sceneTitle = "Compiler vs Interpreter · Shot 1: Hook",
                parentSceneTitle = "Compiler vs Interpreter",
            ),
        )
        assertEquals(
            "Hook — Window Key Light",
            ScriptReaderFormatter.distinctShotLabel(
                sceneTitle = "Hook — Window Key Light",
                parentSceneTitle = "3 Lighting Tips",
            ),
        )
        assertEquals(
            "Live Demo",
            ScriptReaderFormatter.distinctShotLabel(
                sceneTitle = "Shot 2 — Live Demo",
                parentSceneTitle = "Episode 1",
            ),
        )
        assertEquals(
            null,
            ScriptReaderFormatter.distinctShotLabel(
                sceneTitle = "Compiler vs Interpreter",
                parentSceneTitle = "Compiler vs Interpreter",
            ),
        )
    }

    @Test
    fun resolveSceneGroup_detectsLatestAssembledVideoAndNewerTakes() {
        val assembled = com.uppergrades.videoprodpro.data.AssembledVideoRecord(
            filePath = "/tmp/assembled.mp4",
            displayName = "assembled.mp4",
            sceneTitle = "CS Guide",
            durationMs = 20_000L,
            fileSizeBytes = 10_000_000L,
            clipCount = 2,
            createdAtEpochMs = 5_000L,
        )
        val oldTake = com.uppergrades.videoprodpro.data.Take(
            id = "t1",
            sceneId = "s1",
            takeNumber = 1,
            filePath = "/tmp/t1.mp4",
            displayName = "t1.mp4",
            durationMs = 5_000L,
            fileSizeBytes = 1_000_000L,
            createdAtEpochMs = 4_000L,
        )
        val newTake = com.uppergrades.videoprodpro.data.Take(
            id = "t2",
            sceneId = "s2",
            takeNumber = 2,
            filePath = "/tmp/t2.mp4",
            displayName = "t2.mp4",
            durationMs = 5_000L,
            fileSizeBytes = 1_000_000L,
            createdAtEpochMs = 6_000L,
        )

        val upToDateScenes = listOf(
            sampleScene(id = "s1", title = "Hook", parent = "CS Guide", shotNumber = 1)
                .copy(takes = listOf(oldTake), assembledVideo = assembled),
            sampleScene(id = "s2", title = "Body", parent = "CS Guide", shotNumber = 2)
                .copy(takes = listOf(oldTake), assembledVideo = assembled),
        )
        val upToDateGroup = ScriptReaderFormatter.resolveSceneGroup(upToDateScenes, "s1")
        assertEquals(assembled, upToDateGroup.latestAssembledVideo)
        assertFalse(upToDateGroup.hasNewerTakesThanAssembly)

        val staleScenes = listOf(
            upToDateScenes[0],
            upToDateScenes[1].copy(takes = listOf(oldTake, newTake)),
        )
        val staleGroup = ScriptReaderFormatter.resolveSceneGroup(staleScenes, "s1")
        assertTrue(staleGroup.hasNewerTakesThanAssembly)
    }

    private fun sampleScene(
        id: String,
        title: String,
        parent: String?,
        shotNumber: Int?,
    ) = Scene(
        id = id,
        title = title,
        rawScript = "Sample spoken line.",
        spokenScript = "Sample spoken line.",
        parentSceneTitle = parent,
        shotNumber = shotNumber,
    )
}
