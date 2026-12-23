package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShotScriptBlocksTest {
    private val raw = """
---
title: Binary to Hex · Shot 3
camera: front
wpm: 145
---

<dir when="start" icon="camera">Back to camera</dir>

Convert each nibble on its own. That's eleven.

<punch-in to="1.4x" />

0 1 1 1 is seven.

So the answer is B7.

<nod-cut role="exit" />
<hold sec="0.5" end="true" note="Smile" />
""".trimStart()

    @Test
    fun parsesTextAndCuesAndRoundTripsMeaning() {
        val doc = ShotScriptBlocks.parse(raw)!!
        assertTrue(doc.header.startsWith("---") && doc.header.endsWith("---"))
        val kinds = doc.blocks.map { if (it is ShotScriptBlocks.Text) "T" else "C" }
        assertEquals(listOf("C", "T", "C", "T", "C", "C"), kinds)
        assertEquals("0 1 1 1 is seven.\n\nSo the answer is B7.", (doc.blocks[3] as ShotScriptBlocks.Text).text)
        val out = ShotScriptBlocks.serialize(doc)
        val reparsed = ScriptMarkupParser.parse(out)
        val original = ScriptMarkupParser.parse(raw)
        assertEquals(original.spokenScript, reparsed.spokenScript)
        assertEquals(original.title, reparsed.title)
        assertEquals(original.startDirections, reparsed.startDirections)
        assertEquals(ShotScriptBlocks.parse(out), doc)
    }

    @Test
    fun multiShotFallsBack() {
        assertNull(ShotScriptBlocks.parse("<shot id=\"1\">Hi</shot>"))
    }

    @Test
    fun describesCuesInPlainWords() {
        assertEquals("Hold 0.5s at the end", ShotScriptBlocks.describe("<hold sec=\"0.5\" end=\"true\" />").title)
        assertEquals("Back to camera", ShotScriptBlocks.describe("<dir when=\"start\">Back to camera</dir>").editableText)
        val look = ShotScriptBlocks.describe("<look-off role=\"exit\" dir=\"left\" />")
        assertTrue(look.detail!!.startsWith("At the end of this shot, to your left"))
    }

    @Test
    fun editsNotesAndAttributes() {
        assertEquals("<dir when=\"start\">Smile</dir>", ShotScriptBlocks.withEditableText("<dir when=\"start\">Old</dir>", "Smile"))
        assertEquals("<punch-in note=\"Lean\" />", ShotScriptBlocks.withEditableText("<punch-in />", "Lean"))
        assertEquals("<hold sec=\"1.0\" end=\"true\" />", ShotScriptBlocks.withAttribute("<hold sec=\"0.5\" end=\"true\" />", "sec", "1.0"))
        assertEquals("<punch-in to=\"1.5x\" />", ShotScriptBlocks.withAttribute("<punch-in />", "to", "1.5x"))
    }

    @Test
    fun rawOffsetPointsIntoText() {
        val doc = ShotScriptBlocks.parse(raw)!!
        val out = ShotScriptBlocks.serialize(doc)
        val off = ShotScriptBlocks.rawOffsetOf(doc, 3, 0)
        assertTrue(out.substring(off).startsWith("0 1 1 1 is seven."))
    }
}
