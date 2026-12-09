package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.SceneRepository
import com.uppergrades.videoprodpro.data.Take
import java.io.File
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShotSplitMergeTest {

    @Test
    fun splitRawScriptAtCaret_splitsPlainScriptCleanlyAtCursor() {
        val raw = "First sentence for shot one.\n\nSecond sentence for shot two."
        val caret = raw.indexOf("Second")

        assertTrue(ShotSplitMergeHelper.canSplitAtCaret(raw, caret))
        val result = ShotSplitMergeHelper.splitRawScriptAtCaret(raw, caret)
        assertNotNull(result)
        assertEquals("First sentence for shot one.", result!!.firstRawScript)
        assertEquals("Second sentence for shot two.", result.secondRawScript)
    }

    @Test
    fun splitRawScriptAtCaret_preservesFrontmatterAndInheritsSceneMetadata() {
        val raw = """
            ---
            title: Quarterly Update · Shot 1
            topic: Product Launch
            voice: professional_business
            camera: front
            zoom: 1.5x
            wpm: 145
            output: quarterly-shot-01.mp4
            ---

            Three changes cut onboarding time in half last quarter.

            Here is what actually moved the needle.
        """.trimIndent()
        val caret = raw.indexOf("Here is what")

        val result = ShotSplitMergeHelper.splitRawScriptAtCaret(
            rawScript = raw,
            caretIndex = caret,
            firstTitle = "Quarterly Update · Shot 1",
            secondTitle = "Quarterly Update · Shot 2",
        )
        assertNotNull(result)

        val parsedFirst = ScriptMarkupParser.parse(result!!.firstRawScript)
        val parsedSecond = ScriptMarkupParser.parse(result.secondRawScript)

        assertEquals("Quarterly Update · Shot 1", parsedFirst.title)
        assertEquals("professional_business", parsedFirst.voiceId)
        assertEquals(1.5f, parsedFirst.initialZoomRatio ?: 0f, 0.01f)
        assertEquals("Three changes cut onboarding time in half last quarter.", parsedFirst.spokenScript)

        assertEquals("Quarterly Update · Shot 2", parsedSecond.title)
        assertEquals("Product Launch", parsedSecond.topic)
        assertEquals("professional_business", parsedSecond.voiceId)
        assertEquals(true, parsedSecond.initialCameraFront)
        assertEquals(145, parsedSecond.targetWpmOverride)
        assertNull(parsedSecond.initialZoomRatio)
        assertNull(parsedSecond.targetFileName)
        assertEquals("Here is what actually moved the needle.", parsedSecond.spokenScript)
    }

    @Test
    fun splitRawScriptAtCaret_rejectsEdgesOrFrontmatterAndSnapsOutOfInlineTag() {
        val raw = """
            ---
            title: Demo
            ---

            Opening line here.
            <punch-in to="1.5x" />
            Closing line here.
        """.trimIndent()

        // Caret inside frontmatter or at edges cannot split
        assertFalse(ShotSplitMergeHelper.canSplitAtCaret(raw, 0))
        assertFalse(ShotSplitMergeHelper.canSplitAtCaret(raw, raw.indexOf("title:")))
        assertFalse(ShotSplitMergeHelper.canSplitAtCaret(raw, raw.length))

        // Caret inside <punch-in to="1.5x" /> snaps cleanly before the tag so tag stays intact
        val insideTagCaret = raw.indexOf("to=\"1.5x\"")
        val result = ShotSplitMergeHelper.splitRawScriptAtCaret(raw, insideTagCaret)
        assertNotNull(result)
        assertFalse(result!!.firstRawScript.contains("<punch-in"))
        assertTrue(result.secondRawScript.contains("<punch-in to=\"1.5x\" />"))
        assertTrue(result.secondRawScript.contains("Closing line here."))
    }

    @Test
    fun mergeRawScripts_stripsSecondFrontmatterAndJoinsBodies() {
        val shot1 = """
            ---
            title: Lighting Guide · Shot 1
            voice: clear_teacher
            ---

            Face a bright window first.
        """.trimIndent()
        val shot2 = """
            ---
            title: Lighting Guide · Shot 2
            voice: clear_teacher
            ---

            Then lock exposure on your face.
        """.trimIndent()

        val merged = ShotSplitMergeHelper.mergeRawScripts(
            previousRawScript = shot1,
            currentRawScript = shot2,
            mergedTitle = "Lighting Guide",
        )
        assertEquals(1, Regex("^---$", RegexOption.MULTILINE).findAll(merged).count() / 2)
        val parsed = ScriptMarkupParser.parse(merged)
        assertEquals("Lighting Guide", parsed.title)
        assertEquals("clear_teacher", parsed.voiceId)
        assertEquals("Face a bright window first.\n\nThen lock exposure on your face.", parsed.spokenScript)
    }

    @Test
    fun sceneRepository_splitPromoteMultiSplitAndMergeRoundTrip() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val tempDb = File.createTempFile("scenes_split_merge_test", ".json").apply {
            delete()
            deleteOnExit()
        }
        val fakeTakeFile = File.createTempFile("shot1_take1", ".mp4").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            deleteOnExit()
        }

        val repo = SceneRepository(dbFile = tempDb, ioDispatcher = dispatcher)
        val initialScript = "Line one of the script.\n\nLine two of the script.\n\nLine three of the script."
        val created = repo.createScene(
            title = "Lighting Basics",
            rawScript = initialScript,
            voiceId = "professional_business",
            voiceName = "Professional Business",
        )
        repo.addTake(
            created.id,
            Take(
                id = "take-1",
                sceneId = created.id,
                takeNumber = 1,
                displayName = "Shot1_Take1.mp4",
                filePath = fakeTakeFile.absolutePath,
                durationMs = 5_000L,
                fileSizeBytes = 3L,
                createdAtEpochMs = 1_700_000_000_000L,
            ),
        )

        // 1. Split standalone scene into 2 shots
        val firstSplit = repo.splitShotAtCaret(
            sceneId = created.id,
            caretIndex = initialScript.indexOf("Line two"),
        )
        assertNotNull(firstSplit)
        assertEquals(2, firstSplit!!.totalShotsInScene)
        assertEquals(2, repo.scenes.value.size)
        assertEquals("Lighting Basics", repo.scenes.value[0].parentSceneTitle)
        assertEquals(1, repo.scenes.value[0].shotNumber)
        assertEquals(2, repo.scenes.value[0].totalShotsInScene)
        assertEquals(1, repo.scenes.value[0].takes.size) // Takes preserved on Shot 1
        assertEquals("Line one of the script.", repo.scenes.value[0].spokenScript)

        assertEquals("Lighting Basics", repo.scenes.value[1].parentSceneTitle)
        assertEquals(2, repo.scenes.value[1].shotNumber)
        assertEquals(2, repo.scenes.value[1].totalShotsInScene)
        assertEquals(0, repo.scenes.value[1].takes.size)
        assertEquals("professional_business", repo.scenes.value[1].voiceId)
        assertEquals("Professional Business", repo.scenes.value[1].voiceName)
        assertTrue(repo.scenes.value[1].spokenScript.contains("Line two"))
        assertTrue(repo.scenes.value[1].spokenScript.contains("Line three"))

        // 2. Split Shot 2 further into Shot 2 & Shot 3
        val shot2 = firstSplit.secondShot
        val secondSplit = repo.splitShotAtCaret(
            sceneId = shot2.id,
            caretIndex = shot2.rawScript.indexOf("Line three"),
        )
        assertNotNull(secondSplit)
        assertEquals(3, secondSplit!!.totalShotsInScene)
        assertEquals(3, repo.scenes.value.size)
        assertEquals(listOf(1, 2, 3), repo.scenes.value.map { it.shotNumber })
        assertEquals(listOf(3, 3, 3), repo.scenes.value.map { it.totalShotsInScene })

        // Verify previousShotInGroup helper
        assertNull(ScriptReaderFormatter.previousShotInGroup(repo.scenes.value, repo.scenes.value[0].id))
        assertEquals(
            repo.scenes.value[0].id,
            ScriptReaderFormatter.previousShotInGroup(repo.scenes.value, repo.scenes.value[1].id)?.id,
        )
        assertEquals(
            repo.scenes.value[1].id,
            ScriptReaderFormatter.previousShotInGroup(repo.scenes.value, repo.scenes.value[2].id)?.id,
        )

        // 3. Merge Shot 3 back into Shot 2 -> 2 shots remaining
        val merge3Into2 = repo.mergeShotWithPrevious(repo.scenes.value[2].id)
        assertNotNull(merge3Into2)
        assertEquals(2, merge3Into2!!.remainingShotsInScene)
        assertEquals(2, repo.scenes.value.size)
        assertEquals(listOf(1, 2), repo.scenes.value.map { it.shotNumber })
        assertTrue(repo.scenes.value[1].spokenScript.contains("Line two"))
        assertTrue(repo.scenes.value[1].spokenScript.contains("Line three"))

        // 4. Merge Shot 2 back into Shot 1 -> cleanly demotes to standalone 1-shot scene
        val merge2Into1 = repo.mergeShotWithPrevious(repo.scenes.value[1].id)
        assertNotNull(merge2Into1)
        assertEquals(1, merge2Into1!!.remainingShotsInScene)
        assertEquals(1, repo.scenes.value.size)
        val restoredSingle = repo.scenes.value.first()
        assertEquals("Lighting Basics", restoredSingle.title)
        assertNull(restoredSingle.parentSceneTitle)
        assertNull(restoredSingle.shotNumber)
        assertNull(restoredSingle.totalShotsInScene)
        assertEquals(1, restoredSingle.takes.size) // Shot 1 take still preserved
        assertTrue(restoredSingle.spokenScript.contains("Line one"))
        assertTrue(restoredSingle.spokenScript.contains("Line three"))

        fakeTakeFile.delete()
        tempDb.delete()
    }

    @Test
    fun sceneRepository_createAndSplitSceneAtCaretHandlesDraftAndRejectsInvalidCaret() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val tempDb = File.createTempFile("scenes_create_split_test", ".json").apply {
            delete()
            deleteOnExit()
        }

        val repo = SceneRepository(dbFile = tempDb, ioDispatcher = dispatcher)
        val draft = "Intro line.\n\nMain body line."

        // Invalid caret at start does not create an orphan scene
        val invalid = repo.createAndSplitSceneAtCaret("Draft", draft, caretIndex = 0)
        assertNull(invalid)
        assertTrue(repo.scenes.value.isEmpty())

        // Valid caret creates a 2-shot group immediately
        val valid = repo.createAndSplitSceneAtCaret("Draft", draft, caretIndex = draft.indexOf("Main body"))
        assertNotNull(valid)
        assertEquals(2, repo.scenes.value.size)
        assertEquals("Intro line.", repo.scenes.value[0].spokenScript)
        assertEquals("Main body line.", repo.scenes.value[1].spokenScript)

        tempDb.delete()
    }
}
