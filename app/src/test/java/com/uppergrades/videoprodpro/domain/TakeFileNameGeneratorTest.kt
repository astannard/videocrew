package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.data.Take
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class TakeFileNameGeneratorTest {

    @Test
    fun generateFileName_usesSceneTitleForTake1AndTakeSuffixForMultipleTakes() {
        val take1 = TakeFileNameGenerator.generateFileName("Channel Intro", takeNumber = 1)
        val take2 = TakeFileNameGenerator.generateFileName("Channel Intro", takeNumber = 2)
        val take3 = TakeFileNameGenerator.generateFileName("Channel Intro", takeNumber = 3)

        assertThat(take1).isEqualTo("Channel Intro.mp4")
        assertThat(take2).isEqualTo("Channel Intro - Take 2.mp4")
        assertThat(take3).isEqualTo("Channel Intro - Take 3.mp4")
    }

    @Test
    fun generateFileName_sanitizesIllegalCharactersAndAvoidsCollisions() {
        val sanitized = TakeFileNameGenerator.generateFileName("Scene 1: Q&A / Outro?", takeNumber = 1)
        assertThat(sanitized).isEqualTo("Scene 1 Q&A Outro.mp4")

        val collisionSafe = TakeFileNameGenerator.generateFileName(
            sceneTitle = "Intro",
            takeNumber = 1,
            existingFileNames = setOf("Intro.mp4", "Intro - Take 2.mp4"),
        )
        assertThat(collisionSafe).isEqualTo("Intro - Take 3.mp4")
    }

    @Test
    fun nextTakeNumber_incrementsHighestExistingTake() {
        val takes = listOf(
            Take("1", "s", 1, "Intro.mp4", "/tmp/1.mp4", 1000, 100, 1),
            Take("2", "s", 3, "Intro - Take 3.mp4", "/tmp/3.mp4", 1000, 100, 2),
        )
        assertThat(TakeFileNameGenerator.nextTakeNumber(emptyList())).isEqualTo(1)
        assertThat(TakeFileNameGenerator.nextTakeNumber(takes)).isEqualTo(4)
    }

    @Test
    fun generateFileName_usesTargetFileNameWhenSpecified() {
        val take1 = TakeFileNameGenerator.generateFileName(
            sceneTitle = "The Binary Addition Trap",
            takeNumber = 1,
            targetFileName = "hook-binary-addition.mp4",
        )
        val take2 = TakeFileNameGenerator.generateFileName(
            sceneTitle = "The Binary Addition Trap",
            takeNumber = 2,
            existingFileNames = setOf("hook-binary-addition.mp4"),
            targetFileName = "hook-binary-addition.mp4",
        )

        assertThat(take1).isEqualTo("hook-binary-addition.mp4")
        assertThat(take2).isEqualTo("hook-binary-addition - Take 2.mp4")
    }
}
