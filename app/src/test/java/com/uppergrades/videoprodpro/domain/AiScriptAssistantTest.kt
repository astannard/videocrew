package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiScriptAssistantTest {

    @Test
    fun offlineGenerateFromIdea_producesValidMultiShotVpml() {
        val request = AiScriptRequest(
            action = AiScriptAction.GENERATE_FROM_IDEA,
            topicOrTitle = "3 Lighting Tips for Phone Video",
            notesOrScript = "- Face a window instead of overhead lights\n- Lock exposure before hitting record\n- Step two feet away from the back wall",
            targetDurationSec = 45,
            tone = AiTone.WARM_CONFIDENT,
        )

        val result = OfflineVpmlDirector.run(request)
        val parsedShots = ScriptMarkupParser.parseMultiShot(result.vpmlScript)

        assertEquals(AiEngineUsed.OFFLINE_DIRECTOR, result.engineUsed)
        assertEquals(5, parsedShots.size) // Hook + 3 points + CTA
        assertEquals("3 Lighting Tips for Phone Video", parsedShots.first().parentSceneTitle)
        assertEquals(1.0f, parsedShots[0].parsedScript.initialZoomRatio ?: 0f, 0.01f)
        assertEquals(1.5f, parsedShots[1].parsedScript.initialZoomRatio ?: 0f, 0.01f)
        assertTrue(parsedShots.last().parsedScript.endHoldSeconds >= 0.5f)
    }

    @Test
    fun offlineAutoDirectIntoShots_splitsPlainScriptWithAlternatingZoom() {
        val raw = """
            Most solo creators waste half an hour re-recording the exact same paragraph.
            Instead of trying to nail three minutes in one breath, break your script into short four-second beats.
            Each beat gets its own framing, so when you assemble the scene it looks like a polished studio edit.
            Start with one strong hook, lock your exposure, and let the teleprompter carry you through.
        """.trimIndent()

        val vpml = OfflineVpmlDirector.autoDirectIntoShots(
            title = "Short Beats Workflow",
            rawScript = raw,
            targetWpm = 140,
            targetSecondsPerCut = 4.0f,
        )
        val shots = ScriptMarkupParser.parseMultiShot(vpml)

        assertTrue("Expected at least 3 directed shots, got ${shots.size}", shots.size >= 3)
        assertEquals(1.0f, shots[0].parsedScript.initialZoomRatio ?: 0f, 0.01f)
        assertEquals(1.5f, shots[1].parsedScript.initialZoomRatio ?: 0f, 0.01f)
        val combinedSpoken = shots.joinToString(" ") { it.parsedScript.spokenScript }
        assertTrue(combinedSpoken.contains("solo creators"))
        assertTrue(combinedSpoken.contains("teleprompter"))
    }

    @Test
    fun offlineGenerateHooks_returnsThreeDistinctVariations() {
        val hooks = OfflineVpmlDirector.generateHooks(
            topic = "GCSE Computer Science Revision",
            tone = AiTone.ENERGETIC_SHORT,
        )

        assertEquals(3, hooks.size)
        assertEquals(3, hooks.map { it.text }.toSet().size)
        assertTrue(hooks.all { it.style.isNotBlank() && it.text.isNotBlank() })
    }

    @Test
    fun offlineTightenToDuration_removesFillersAndReducesWordCount() {
        val verbose = """
            Basically, you know, at the end of the day, in order to actually record a really really clean video,
            you just kind of need to face a bright window and speak clearly.
            Honestly, the fact that most people ignore audio is literally the number one reason viewers click away early.
            You should also check your framing, test your microphone levels, and keep every single shot short and focused.
        """.trimIndent()

        val tightened = OfflineVpmlDirector.tightenToDuration(
            rawScript = verbose,
            targetDurationSec = 10,
            targetWpm = 120,
        )

        val originalWords = verbose.trim().split(Regex("\\s+")).size
        val tightenedWords = tightened.trim().split(Regex("\\s+")).size
        assertTrue("Expected fewer words ($tightenedWords < $originalWords)", tightenedWords < originalWords)
        assertTrue(!tightened.contains("basically", ignoreCase = true))
        assertTrue(!tightened.contains("literally", ignoreCase = true))
    }

    @Test
    fun vpmlSanitizer_stripsCodeFencesAndExtractsTitle() {
        val fenced = """
            Here is your script:
            ```vpml
            ---
            title: Studio Hook
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Ready to upgrade your camera setup?
            </shot>
            ```
        """.trimIndent()

        val cleaned = VpmlSanitizer.cleanResponse(fenced)
        assertTrue(cleaned.startsWith("---"))
        assertEquals("Studio Hook", VpmlSanitizer.extractTitle(cleaned, "Fallback"))
        assertEquals(1, ScriptMarkupParser.parseMultiShot(cleaned).size)
    }

    @Test
    fun hookOptionsParser_parsesPipeAndNumberedFormats() {
        val raw = """
            1. Curiosity | What if one 10-second tweak doubled your watch time?
            2. Common Mistake | Stop pointing your camera up at the ceiling.
            3. Direct Promise | Here is the 3-step checklist I use before every shoot.
        """.trimIndent()

        val hooks = HookOptionsParser.parse(raw)
        assertEquals(3, hooks.size)
        assertEquals("Curiosity", hooks[0].style)
        assertEquals("What if one 10-second tweak doubled your watch time?", hooks[0].text)
        assertEquals("Common Mistake", hooks[1].style)
        assertEquals("Direct Promise", hooks[2].style)
    }

    @Test
    fun cloudGeminiJsonCodec_encodesAndExtractsCandidateText() {
        val body = CloudGeminiJsonCodec.encodeGenerateContentBody("Hello prompt", temperature = 0.3f)
        assertTrue(body.contains("Hello prompt"))
        assertTrue(body.contains("generationConfig"))

        val fakeResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "---\ntitle: Demo\n---\n<shot id=\"1\" zoom=\"1.0x\">Hi there.</shot>" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val extracted = CloudGeminiJsonCodec.extractTextFromResponse(fakeResponse).getOrThrow()
        assertTrue(extracted.contains("title: Demo"))
        assertEquals(1, ScriptMarkupParser.parseMultiShot(extracted).size)
    }

    @Test
    fun cloudGeminiJsonCodec_surfacesApiError() {
        val errJson = """{"error":{"code":400,"message":"API key not valid."}}"""
        val res = CloudGeminiJsonCodec.extractTextFromResponse(errJson)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("API key not valid") == true)
    }

    @Test
    fun cloudGeminiJsonCodec_filtersThoughtPartsAndEncodesSystemInstruction() {
        val body = CloudGeminiJsonCodec.encodeGenerateContentBody(
            prompt = "Write a script",
            temperature = 0.7f,
            maxOutputTokens = 4096,
            systemInstruction = "You are a director.",
        )
        assertTrue(body.contains("systemInstruction"))
        assertTrue(body.contains("You are a director."))
        assertTrue(body.contains("4096"))

        val thinkingResponse = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Let me plan the hook first..." },
                      { "text": "---\ntitle: Clean Script\n---\n<shot id=\"1\" zoom=\"1.0x\">Real spoken line.</shot>" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val extracted = CloudGeminiJsonCodec.extractTextFromResponse(thinkingResponse).getOrThrow()
        assertTrue(!extracted.contains("Let me plan"))
        assertTrue(extracted.contains("Real spoken line."))
    }

    @Test
    fun normalizeGeminiModelName_migratesRetiredModels() {
        assertEquals(
            com.uppergrades.videoprodpro.data.TeleprompterSettings.DEFAULT_GEMINI_MODEL,
            com.uppergrades.videoprodpro.data.TeleprompterSettings.normalizeGeminiModelName("gemini-2.5-flash"),
        )
        assertEquals(
            "gemini-pro-latest",
            com.uppergrades.videoprodpro.data.TeleprompterSettings.normalizeGeminiModelName("gemini-2.5-pro"),
        )
        assertEquals(
            "gemini-3.5-flash",
            com.uppergrades.videoprodpro.data.TeleprompterSettings.normalizeGeminiModelName("gemini-3.5-flash"),
        )
    }

    @Test
    fun aiPromptBuilder_cloudModeProducesRichDirectingPromptWithVarietyBudget() {
        val req = AiScriptRequest(
            action = AiScriptAction.GENERATE_FROM_IDEA,
            topicOrTitle = "GCSE Computer Science Revision",
            notesOrScript = "- Past papers\n- Mark schemes",
            targetDurationSec = 60,
            tone = AiTone.WARM_CONFIDENT,
        )
        val cloudPrompt = AiPromptBuilder.buildPrompt(req, forCloud = true)
        assertTrue(cloudPrompt.contains("VPML Directing Rules"))
        assertTrue(cloudPrompt.contains("<angle-30"))
        assertTrue(cloudPrompt.contains("GCSE Computer Science Revision"))
        assertTrue(cloudPrompt.contains("TRANSITION VARIETY (hard rules"))
        assertTrue(cloudPrompt.contains("Signature moves"))

        val nanoPrompt = AiPromptBuilder.buildPrompt(req, forCloud = false)
        assertTrue(nanoPrompt.contains("Transitions: mostly plain cuts"))
        assertTrue(nanoPrompt.contains("<exit-enter />"))
    }
}
