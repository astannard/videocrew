package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HookTitleStyleCatalogTest {

    private fun top(query: String, n: Int = 2) = HookTitleStyleSearch.search(query).take(n)

    @Test
    fun keysAreUniqueAndThereAreEnoughStyles() {
        val keys = HookTitleStyleCatalog.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.size >= 40)
    }

    @Test
    fun fontAndSchemeKeysAreUnique() {
        assertEquals(HookTitleFont.entries.size, HookTitleFont.entries.map { it.key }.toSet().size)
        assertEquals(HookTitleColorScheme.entries.size, HookTitleColorScheme.entries.map { it.key }.toSet().size)
        // Keys saved by version 1 must still load.
        listOf("HEAVY_SANS", "CONDENSED", "SERIF", "MONO", "CASUAL", "SCRIPT").forEach {
            assertEquals(it, HookTitleFont.fromKey(it).key)
        }
    }

    @Test
    fun tenEverydaySearchesShowASensibleStyleInTheFirstRow() {
        val expectations = mapOf(
            "bold red" to { s: HookTitleGalleryStyle -> s.scheme.label.contains("Red") || "red" in s.searchWords || s.scheme == HookTitleColorScheme.FIRE_TRUCK },
            "clean and minimal" to { s: HookTitleGalleryStyle -> HookStyleFilter.MINIMAL in s.filters },
            "calm" to { s: HookTitleGalleryStyle -> "calm" in s.tags || "minimal" in s.tags },
            "loud" to { s: HookTitleGalleryStyle -> "loud" in s.tags || "bold" in s.tags },
            "teacher" to { s: HookTitleGalleryStyle -> "teacher" in s.tags || "school" in s.tags },
            "exam" to { s: HookTitleGalleryStyle -> "exam" in s.tags },
            "neon" to { s: HookTitleGalleryStyle -> "neon" in s.tags },
            "gold" to { s: HookTitleGalleryStyle -> s.scheme == HookTitleColorScheme.GOLD_RUSH },
            "handwritten" to { s: HookTitleGalleryStyle -> "handwritten" in s.tags || s.font in setOf(HookTitleFont.MARKER, HookTitleFont.BRUSH, HookTitleFont.PACIFICO, HookTitleFont.LOBSTER) },
            "retro" to { s: HookTitleGalleryStyle -> "retro" in s.tags },
        )
        expectations.forEach { (query, isSensible) ->
            val firstRow = top(query)
            assertTrue("'$query' gave ${firstRow.map { it.name }}", firstRow.isNotEmpty() && firstRow.all(isSensible))
        }
    }

    @Test
    fun smallTyposStillFindTheStyle() {
        assertTrue(top("chalkbord", 3).any { it.key == "chalkboard" })
        assertTrue(top("neom", 3).any { "neon" in it.tags })
    }

    @Test
    fun emptyQueryReturnsEverything() {
        assertEquals(HookTitleStyleCatalog.all.size, HookTitleStyleSearch.search("  ").size)
    }

    @Test
    fun applyingAStyleKeepsTheWordsAndMatchesAfterwards() {
        val before = HookTitleConfig(enabled = true, text = "Are you exam ready?", durationMs = 3_500L)
        val style = HookTitleStyleCatalog.byKey("exam_alert")!!
        val after = style.applyTo(before)
        assertEquals("Are you exam ready?", after.text)
        assertEquals(3_500L, after.durationMs)
        assertTrue(after.placeBehindPerson)
        assertTrue(style.matches(after))
        assertEquals(style, HookTitleStyleCatalog.matching(after))
        assertFalse(style.matches(before))
    }

    @Test
    fun nonBehindStyleLeavesBehindPersonAsItWas() {
        val before = HookTitleConfig(placeBehindPerson = true)
        val after = HookTitleStyleCatalog.byKey("plain_white")!!.applyTo(before)
        assertTrue(after.placeBehindPerson)
    }

    @Test
    fun filtersAreWorkedOut() {
        val ink = HookTitleStyleCatalog.byKey("ink")!!
        assertTrue(HookStyleFilter.DARK in ink.filters)
        val stack = HookTitleStyleCatalog.byKey("poster_stack")!!
        assertTrue(HookStyleFilter.STACKED in stack.filters)
        assertTrue(HookStyleFilter.BEHIND_YOU in stack.filters)
        assertTrue(HookStyleFilter.THREE_D in stack.filters)
        HookStyleFilter.entries.forEach { f ->
            assertTrue("no style for filter $f", HookTitleStyleCatalog.all.any { f in it.filters })
        }
    }

    @Test
    fun editDistanceBasics() {
        assertEquals(0, HookTitleStyleSearch.editDistance("neon", "neon"))
        assertEquals(1, HookTitleStyleSearch.editDistance("neom", "neon"))
        assertEquals(1, HookTitleStyleSearch.editDistance("chalkbord", "chalkboard"))
    }
}
