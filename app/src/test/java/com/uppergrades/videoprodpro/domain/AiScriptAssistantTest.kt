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

    @Test
    fun aiPromptBuilder_reviseScriptSingleShotAndWholeScenePrompts() {
        val sampleVpml = """
            ---
            title: Quick Mic Tip
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Audio matters more than resolution.
            </shot>
            <shot id="2" title="Body" zoom="1.3x">
              Clip your lav mic near your collar bone.
            </shot>
        """.trimIndent()

        val singleShotReq = AiScriptRequest(
            action = AiScriptAction.REVISE_SCRIPT,
            topicOrTitle = "Quick Mic Tip",
            notesOrScript = sampleVpml,
            editInstruction = "Make it sound warmer and mention wind noise",
            targetShotIds = listOf("2"),
            sceneQuotaKey = "scene-mic",
        )
        val singlePrompt = AiPromptBuilder.buildPrompt(singleShotReq, forCloud = true)
        assertTrue(singlePrompt.contains("""Surgically revise ONLY <shot id="2">"""))
        assertTrue(singlePrompt.contains("""Output ONLY the single updated <shot id="2""""))
        assertTrue(singlePrompt.contains("Make it sound warmer and mention wind noise"))

        val wholeSceneReq = AiScriptRequest(
            action = AiScriptAction.REVISE_SCRIPT,
            topicOrTitle = "Quick Mic Tip",
            notesOrScript = sampleVpml,
            editInstruction = "Make the whole scene punchier",
            targetShotIds = emptyList(),
            sceneQuotaKey = "scene-mic",
        )
        val wholePrompt = AiPromptBuilder.buildPrompt(wholeSceneReq, forCloud = true)
        assertTrue(wholePrompt.contains("Revise the VPML v1.1 teleprompter script"))
        assertTrue(wholePrompt.contains("TRANSITION VARIETY (hard rules"))
        assertTrue(wholePrompt.contains("Make the whole scene punchier"))
    }

    @Test
    fun vpmlShotEditor_spliceSingleShotReplacesOnlyTargetShot() {
        val original = """
            ---
            title: Demo Scene
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Original shot one stays untouched.
            </shot>

            <shot id="2" title="Body" zoom="1.5x">
              Original shot two will change.
            </shot>

            <shot id="3" title="Outro" zoom="1.3x">
              Original shot three stays untouched.
            </shot>
        """.trimIndent()

        val fencedModelReply = """
            ```vpml
            <shot id="2" title="Body" zoom="1.5x">
              Brand new crisp shot two line.
            </shot>
            ```
        """.trimIndent()

        val spliced = VpmlShotEditor.spliceSingleShot(
            originalVpml = original,
            targetShotId = "2",
            modelOutput = fencedModelReply,
        )

        assertTrue(spliced.startsWith("---\ntitle: Demo Scene"))
        assertTrue(spliced.contains("Original shot one stays untouched."))
        assertTrue(spliced.contains("Brand new crisp shot two line."))
        assertTrue(!spliced.contains("Original shot two will change."))
        assertTrue(spliced.contains("Original shot three stays untouched."))
        assertEquals(setOf("2"), VpmlShotEditor.diffChangedShotIds(original, spliced))
    }

    @Test
    fun vpmlShotEditor_reconstructMultiShotVpmlRoundTripsWithParser() {
        val shot1 = com.uppergrades.videoprodpro.data.Scene(
            id = "s1",
            title = "Window Light — Shot 1: Hook",
            rawScript = """
                ---
                title: Window Light — Shot 1: Hook
                zoom: 1.0x
                ---
                <dir when="start" tone="warm">Direct to lens</dir>
                Turn off the ceiling light first.
            """.trimIndent(),
            spokenScript = "Turn off the ceiling light first.",
            parentSceneTitle = "Window Light",
            shotNumber = 1,
            shotId = "1",
            initialZoomRatio = 1.0f,
            initialCameraFront = true,
        )
        val shot2 = com.uppergrades.videoprodpro.data.Scene(
            id = "s2",
            title = "Window Light — Shot 2: Reveal",
            rawScript = """
                Now step beside the window and check your shadows.
                <hold sec="0.5" end="true" />
            """.trimIndent(),
            spokenScript = "Now step beside the window and check your shadows.",
            parentSceneTitle = "Window Light",
            shotNumber = 2,
            shotId = "2",
            initialZoomRatio = 1.5f,
            initialCameraFront = true,
            preserveSilence = true,
        )

        val reconstructed = VpmlShotEditor.reconstructMultiShotVpml("Window Light", listOf(shot1, shot2))
        val reparsed = ScriptMarkupParser.parseMultiShot(reconstructed)

        assertEquals(2, reparsed.size)
        assertEquals("Window Light", reparsed[0].parentSceneTitle)
        assertEquals("1", reparsed[0].shotId)
        assertEquals(1.0f, reparsed[0].parsedScript.initialZoomRatio ?: 0f, 0.01f)
        assertTrue(reparsed[0].parsedScript.spokenScript.contains("Turn off the ceiling light first."))
        assertEquals("2", reparsed[1].shotId)
        assertEquals(1.5f, reparsed[1].parsedScript.initialZoomRatio ?: 0f, 0.01f)
        assertTrue(reparsed[1].parsedScript.preserveSilence)
        assertEquals(0.5f, reparsed[1].parsedScript.endHoldSeconds, 0.01f)
    }

    @Test
    fun offlineVpmlDirector_reviseScriptHandlesQuickIntentsAndCustomFallback() {
        val baseVpml = """
            ---
            title: Audio Basics
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Basically, you know, literally every creator forgets to check their microphone levels before hitting record on a busy day.
              <look-off role="exit" dir="right" />
            </shot>
            <shot id="2" title="Fix" zoom="1.5x">
              <look-off role="entry" dir="right" />
              Test three seconds of audio first so you never lose a great take.
              <look-off role="exit" dir="right" />
            </shot>
            <shot id="3" title="Outro" zoom="1.0x">
              <look-off role="entry" dir="right" />
              Save this tip for your next shoot.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val shorter = OfflineVpmlDirector.run(
            AiScriptRequest(
                action = AiScriptAction.REVISE_SCRIPT,
                topicOrTitle = "Audio Basics",
                notesOrScript = baseVpml,
                targetDurationSec = 20,
                editInstruction = "Make it shorter",
            ),
        )
        assertTrue(shorter.vpmlScript.length < baseVpml.length)
        assertTrue(!shorter.vpmlScript.contains("basically", ignoreCase = true))

        val polished = OfflineVpmlDirector.run(
            AiScriptRequest(
                action = AiScriptAction.REVISE_SCRIPT,
                topicOrTitle = "Audio Basics",
                notesOrScript = baseVpml,
                editInstruction = "Polish flow",
            ),
        )
        assertTrue(!polished.vpmlScript.contains("literally", ignoreCase = true))

        val simpler = OfflineVpmlDirector.run(
            AiScriptRequest(
                action = AiScriptAction.REVISE_SCRIPT,
                topicOrTitle = "Audio Basics",
                notesOrScript = baseVpml,
                editInstruction = "Simpler transitions",
            ),
        )
        val reportAfter = TransitionVarietyChecker.check(simpler.vpmlScript, AiTone.CALM_EXPLAINER)
        assertTrue("Expected offline transition simplification to pass checker", reportAfter.isPassing)

        val custom = OfflineVpmlDirector.run(
            AiScriptRequest(
                action = AiScriptAction.REVISE_SCRIPT,
                topicOrTitle = "Audio Basics",
                notesOrScript = baseVpml,
                editInstruction = "Add a joke about coffee",
            ),
        )
        assertEquals(baseVpml, custom.vpmlScript)
        assertTrue(custom.note?.contains("Cloud AI or Gemini Nano") == true)
    }

    @Test
    fun aiPromptBuilder_injectsScriptVoiceForCloudAndNano() {
        val voice = com.uppergrades.videoprodpro.data.BuiltInScriptVoices.findById(
            com.uppergrades.videoprodpro.data.BuiltInScriptVoices.ID_PROFESSIONAL_BUSINESS,
        )!!
        val req = AiScriptRequest(
            action = AiScriptAction.GENERATE_FROM_IDEA,
            topicOrTitle = "Q3 Product Rollout",
            notesOrScript = "- Faster setup\n- Clearer reporting",
            targetDurationSec = 45,
            tone = voice.effectiveTone,
            voiceId = voice.id,
            voiceName = voice.name,
            voiceInstructions = voice.toCloudPromptInstructions(),
        )

        val cloudPrompt = AiPromptBuilder.buildPrompt(req, forCloud = true)
        assertTrue(cloudPrompt.contains("## Script Voice"))
        assertTrue(cloudPrompt.contains("Voice: Professional Business"))
        assertTrue(cloudPrompt.contains("Avoid: slang"))

        val nanoPrompt = AiPromptBuilder.buildPrompt(req, forCloud = false)
        assertTrue(nanoPrompt.contains("- Script Voice (Professional Business):"))

        val reviseReq = req.copy(
            action = AiScriptAction.REVISE_SCRIPT,
            notesOrScript = "---\ntitle: Q3 Product Rollout\n---\n<shot id=\"1\" zoom=\"1.0x\">Hello.</shot>",
            editInstruction = "Rewrite in the selected voice",
        )
        val reviseCloud = AiPromptBuilder.buildPrompt(reviseReq, forCloud = true)
        assertTrue(reviseCloud.contains("## Script Voice"))
        assertTrue(reviseCloud.contains("Voice: Professional Business"))
    }

    @Test
    fun vpmlShotEditor_reconstructMultiShotVpmlPreservesSharedSceneVoice() {
        val shot = com.uppergrades.videoprodpro.data.Scene(
            id = "v1",
            title = "Team Update — Shot 1: Hook",
            rawScript = "Three changes moved the needle this quarter.",
            spokenScript = "Three changes moved the needle this quarter.",
            parentSceneTitle = "Team Update",
            shotNumber = 1,
            shotId = "1",
            voiceId = "professional_business",
            voiceName = "Professional Business",
        )

        val reconstructed = VpmlShotEditor.reconstructMultiShotVpml("Team Update", listOf(shot))
        assertTrue(reconstructed.contains("voice: professional_business"))
        val reparsed = ScriptMarkupParser.parseMultiShot(reconstructed)
        assertEquals("professional_business", reparsed.first().parsedScript.voiceId)
    }

    @Test
    fun aiScriptGeneration_includesDefaultHookTitleAndPreservesExplicitHookTitle() {
        val req = AiScriptRequest(
            action = AiScriptAction.GENERATE_FROM_IDEA,
            topicOrTitle = "Why Exposure Locks Save Your Shoots",
            notesOrScript = "- Tap and hold face\n- Consistent skin tone",
            targetDurationSec = 45,
            tone = AiTone.CALM_EXPLAINER,
        )

        val cloudPrompt = AiPromptBuilder.buildPrompt(req, forCloud = true)
        assertTrue(cloudPrompt.contains("hook_title:"))
        val nanoPrompt = AiPromptBuilder.buildPrompt(req, forCloud = false)
        assertTrue(nanoPrompt.contains("hook_title"))

        // Offline director includes hook_title automatically
        val offlineRes = OfflineVpmlDirector.run(req)
        val offlineShots = ScriptMarkupParser.parseMultiShot(offlineRes.vpmlScript)
        val offlineHook = offlineShots.first().parsedScript.defaultHookText
        assertTrue(!offlineHook.isNullOrBlank())
        assertTrue(offlineHook!!.length <= HookTitleConfig.MAX_CHARS)

        // When cloud output omits hook_title, VpmlSanitizer injects a concise fallback hook_title
        val cloudMissingHook = """
            ---
            title: Better Phone Lighting
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Stop filming with overhead kitchen lights ruining your shots.
            </shot>
        """.trimIndent()
        val ensured = VpmlSanitizer.ensureDefaultHookTitle(cloudMissingHook, "Better Phone Lighting")
        val parsedEnsured = ScriptMarkupParser.parseMultiShot(ensured)
        assertEquals("BETTER PHONE LIGHTING", parsedEnsured.first().parsedScript.defaultHookText)

        // When cloud output already provides hook_title, VpmlSanitizer preserves it verbatim
        val cloudWithHook = """
            ---
            title: Better Phone Lighting
            hook_title: KILL OVERHEAD GLARE
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Stop filming with overhead kitchen lights ruining your shots.
            </shot>
        """.trimIndent()
        val preserved = VpmlSanitizer.ensureDefaultHookTitle(cloudWithHook, "Better Phone Lighting")
        val parsedPreserved = ScriptMarkupParser.parseMultiShot(preserved)
        assertEquals("KILL OVERHEAD GLARE", parsedPreserved.first().parsedScript.defaultHookText)
    }

    @Test
    fun vpmlShotEditor_reconstructMultiShotVpmlPreservesDefaultHookText() {
        val shot = com.uppergrades.videoprodpro.data.Scene(
            id = "h1",
            title = "Phone Audio — Shot 1: Hook",
            rawScript = "Your mic is probably too far away.",
            spokenScript = "Your mic is probably too far away.",
            parentSceneTitle = "Phone Audio",
            shotNumber = 1,
            shotId = "1",
            defaultHookText = "FIX MUDDY AUDIO",
        )

        val reconstructed = VpmlShotEditor.reconstructMultiShotVpml("Phone Audio", listOf(shot))
        assertTrue(reconstructed.contains("hook_title: FIX MUDDY AUDIO"))
        val reparsed = ScriptMarkupParser.parseMultiShot(reconstructed)
        assertEquals("FIX MUDDY AUDIO", reparsed.first().parsedScript.defaultHookText)
    }
}
