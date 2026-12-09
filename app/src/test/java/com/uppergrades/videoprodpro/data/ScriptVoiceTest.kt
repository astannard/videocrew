package com.uppergrades.videoprodpro.data

import com.uppergrades.videoprodpro.domain.AiTone
import java.io.File
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptVoiceTest {

    @Test
    fun builtInVoices_containsSixDistinctPresetsWithExpectedDefaultAndTones() {
        val all = BuiltInScriptVoices.all
        assertEquals(6, all.size)
        assertEquals(6, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.isBuiltIn && !it.isCustomized })

        val defaultVoice = BuiltInScriptVoices.defaultVoice()
        assertEquals(BuiltInScriptVoices.ID_FRIENDLY_SUPPORTIVE, defaultVoice.id)
        assertEquals("Friendly & Supportive", defaultVoice.name)
        assertEquals(VoicePacing.CONVERSATIONAL, defaultVoice.pacing)
        assertEquals(AiTone.WARM_CONFIDENT, defaultVoice.effectiveTone)

        assertEquals(
            AiTone.CALM_EXPLAINER,
            BuiltInScriptVoices.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)?.effectiveTone,
        )
        assertEquals(
            AiTone.ENERGETIC_SHORT,
            BuiltInScriptVoices.findById(BuiltInScriptVoices.ID_PUNCHY_SHORT_FORM)?.effectiveTone,
        )
        assertEquals(
            AiTone.STORYTELLING,
            BuiltInScriptVoices.findById(BuiltInScriptVoices.ID_STORYTELLER)?.effectiveTone,
        )
    }

    @Test
    fun promptFormatting_producesBoundedCloudAndCompactNanoStrings() {
        val voice = BuiltInScriptVoices.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)!!
        val cloud = voice.toCloudPromptInstructions()
        assertTrue(cloud.contains("Avoid:"))
        assertTrue(cloud.contains("Example cadence:"))
        assertTrue(cloud.length <= 580)

        val nano = voice.toNanoCompactSummary()
        assertTrue(nano.startsWith("Professional Business"))
        assertTrue(nano.contains("Avoid:"))

        val hugeCustom = ScriptVoice(
            id = "custom_long",
            name = "Very Long Custom Voice",
            shortSummary = "Summary",
            stylePrompt = "A".repeat(800),
            wordsToAvoid = "B".repeat(300),
            samplePhrase = "C".repeat(300),
        )
        assertTrue(hugeCustom.toCloudPromptInstructions().length <= 580)
    }

    @Test
    fun voiceRepository_persistsBuiltInEditsResetAndCustomVoiceCrud() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val tempFile = File.createTempFile("script_voices_test", ".json").apply {
            delete()
            deleteOnExit()
        }

        val repo = VoiceRepository(dbFile = tempFile, ioDispatcher = dispatcher)
        repo.load()
        assertEquals(6, repo.voices.value.size)

        // Edit a built-in voice -> marked isCustomized = true and survives reload
        val business = repo.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)!!
        val editedBusiness = repo.saveVoice(
            business.copy(
                name = "Founder Executive",
                stylePrompt = "Speak concisely like a B2B founder addressing enterprise buyers.",
                wordsToAvoid = "synergy, disrupt",
            ),
        )
        assertTrue(editedBusiness.isBuiltIn)
        assertTrue(editedBusiness.isCustomized)
        assertEquals("Founder Executive", repo.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)?.name)

        // Create a custom voice
        val custom = repo.saveVoice(
            ScriptVoice(
                id = "",
                name = "Workshop Coach",
                shortSummary = "Hands-on and practical.",
                stylePrompt = "Guide viewers through one physical setup step per shot.",
                wordsToAvoid = "theory",
                samplePhrase = "Hold the mic six inches away and listen.",
                pacing = VoicePacing.ENERGETIC,
            ),
        )
        assertFalse(custom.isBuiltIn)
        assertTrue(custom.id.startsWith("custom_"))
        assertEquals(7, repo.voices.value.size)

        // Duplicate a built-in voice into a custom voice
        val duplicated = repo.duplicateVoice(BuiltInScriptVoices.ID_STORYTELLER)
        assertNotNull(duplicated)
        assertFalse(duplicated!!.isBuiltIn)
        assertEquals(8, repo.voices.value.size)

        // Reload in a fresh repository instance to verify disk persistence
        val reloaded = VoiceRepository(dbFile = tempFile, ioDispatcher = dispatcher)
        reloaded.load()
        assertEquals(8, reloaded.voices.value.size)
        val reloadedBusiness = reloaded.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)!!
        assertEquals("Founder Executive", reloadedBusiness.name)
        assertTrue(reloadedBusiness.isCustomized)
        assertNotNull(reloaded.findById(custom.id))

        // Deleting a built-in ID is ignored
        reloaded.deleteCustomVoice(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)
        assertNotNull(reloaded.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS))

        // Resetting a customized built-in restores factory defaults
        reloaded.resetBuiltInVoice(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)
        val restored = reloaded.findById(BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS)!!
        assertEquals("Professional Business", restored.name)
        assertFalse(restored.isCustomized)

        // Deleting a custom voice removes it
        reloaded.deleteCustomVoice(custom.id)
        assertNull(reloaded.findById(custom.id))
        assertEquals(7, reloaded.voices.value.size)

        // resolveVoice falls back cleanly to fallbackDefaultId or built-in default
        assertEquals(
            BuiltInScriptVoices.ID_CLEAR_TEACHER,
            reloaded.resolveVoice("missing_id", fallbackDefaultId = BuiltInScriptVoices.ID_CLEAR_TEACHER).id,
        )
        assertEquals(
            BuiltInScriptVoices.DEFAULT_ID,
            reloaded.resolveVoice("missing_id", fallbackDefaultId = "also_missing").id,
        )

        tempFile.delete()
    }
}
