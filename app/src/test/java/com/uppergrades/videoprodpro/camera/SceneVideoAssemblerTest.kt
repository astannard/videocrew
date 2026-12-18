package com.uppergrades.videoprodpro.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class SceneVideoAssemblerTest {

    @Test
    fun computeSafeOutputDimensions_keepsStandardPortraitAndLandscapeFhd() {
        assertEquals(1080 to 1920, SceneVideoAssembler.computeSafeOutputDimensions(1080, 1920))
        assertEquals(1920 to 1080, SceneVideoAssembler.computeSafeOutputDimensions(1920, 1080))
    }

    @Test
    fun computeSafeOutputDimensions_caps4kUhdToEncoderSafe1080p() {
        assertEquals(1080 to 1920, SceneVideoAssembler.computeSafeOutputDimensions(2160, 3840))
        assertEquals(1920 to 1080, SceneVideoAssembler.computeSafeOutputDimensions(3840, 2160))
    }

    @Test
    fun computeSafeOutputDimensions_roundsOddDimensionsToEvenAndHandlesInvalidInputs() {
        assertEquals(1080 to 1920, SceneVideoAssembler.computeSafeOutputDimensions(1081, 1921))
        assertEquals(1080 to 1920, SceneVideoAssembler.computeSafeOutputDimensions(0, -10))
    }
}
