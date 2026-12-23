package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HookTitleSuggestionsTest {
    private val vpml = """
        ---
        title: Exam Revision
        hook_titles: STOP DOING THIS | ARE YOU EXAM READY? | 3 REVISION MISTAKES
        hook_title_fit: no
        camera: front
        ---
        <shot id="1" title="Hook" zoom="1.0x">
          Most students revise the wrong way.
        </shot>
    """.trimIndent()

    @Test
    fun parsesOptionsFitAndDefaultsTitleToFirstOption() {
        val parsed = ScriptMarkupParser.parse(vpml)
        assertEquals(listOf("STOP DOING THIS", "ARE YOU EXAM READY?", "3 REVISION MISTAKES"), parsed.hookTitleOptions)
        assertEquals(false, parsed.hookTitleFit)
        assertEquals("STOP DOING THIS", parsed.defaultHookText)
        val shot = ScriptMarkupParser.parseMultiShot(vpml, fallbackSceneTitle = "x").first().parsedScript
        assertEquals(3, shot.hookTitleOptions.size)
        assertEquals(false, shot.hookTitleFit)
    }

    @Test
    fun noFieldsMeansNoOpinion() {
        val parsed = ScriptMarkupParser.parse("---\ntitle: A\n---\nHello there.")
        assertEquals(emptyList<String>(), parsed.hookTitleOptions)
        assertNull(parsed.hookTitleFit)
    }

    @Test
    fun varietyAvoidsRepeatingLastEntranceAndPosition() {
        val base = HookTitleConfig(enabled = true, text = "HI")
        repeat(50) { i ->
            val v = HookTitleVariety.vary(base, "scene-$i", "DROP_IN", "UPPER")
            assertNotEquals(HookTitleEntranceTransition.DROP_IN, v.entranceTransition)
            assertNotEquals(HookTitlePosition.UPPER, v.position)
        }
        assertEquals(
            HookTitleVariety.vary(base, "same", null, null),
            HookTitleVariety.vary(base, "same", null, null),
        )
    }
}
