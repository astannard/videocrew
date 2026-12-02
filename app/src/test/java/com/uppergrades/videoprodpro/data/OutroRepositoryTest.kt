package com.uppergrades.videoprodpro.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class OutroRepositoryTest {

    @Test
    fun sanitizeDisplayName_stripsPathAndExtensionAndNormalizesUnderscores() {
        assertThat(OutroRepository.sanitizeDisplayName("channel_outro_v2.mp4", 1))
            .isEqualTo("channel outro v2")
        assertThat(OutroRepository.sanitizeDisplayName("content/brand-cta.MOV", 2))
            .isEqualTo("brand-cta")
        assertThat(OutroRepository.sanitizeDisplayName("   ", 3))
            .isEqualTo("Outro 3")
        assertThat(OutroRepository.sanitizeDisplayName(null, 4))
            .isEqualTo("Outro 4")
    }
}
