package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CastShadowConfigTest {
    @Test
    fun manualDirectionAndDistanceDriveTheOffset() {
        val left = SubjectMaskMath.SubjectCastShadowConfig.forTitle(
            HookTitleConfig(castShadowAngleDeg = 180f, castShadowDistance = 0.8f),
            lighting = null,
        )
        assertTrue(left.isotropic)
        assertTrue("falls left", left.offsetU < -0.05f)
        assertEquals(0f, left.offsetV, 1e-4f)

        val nearDown = SubjectMaskMath.SubjectCastShadowConfig.forTitle(
            HookTitleConfig(castShadowAngleDeg = 90f, castShadowDistance = 0.1f),
            lighting = null,
        )
        assertTrue(nearDown.offsetV > 0f && nearDown.offsetV < left.offsetU * -1f)
    }

    @Test
    fun penumbraWidensWithDistanceAndStrengthControlsDarkness() {
        val near = SubjectMaskMath.SubjectCastShadowConfig.forTitle(HookTitleConfig(castShadowDistance = 0.1f), null)
        val far = SubjectMaskMath.SubjectCastShadowConfig.forTitle(HookTitleConfig(castShadowDistance = 0.9f), null)
        assertTrue(far.blurRadiusU > near.blurRadiusU)
        val faint = SubjectMaskMath.SubjectCastShadowConfig.forTitle(HookTitleConfig(castShadowStrength = 0f), null)
        val dark = SubjectMaskMath.SubjectCastShadowConfig.forTitle(HookTitleConfig(castShadowStrength = 1f), null)
        assertTrue(dark.maxDarken > faint.maxDarken + 0.5f)
    }

    @Test
    fun shadowColourOverrideIsUsed() {
        val c = SubjectMaskMath.SubjectCastShadowConfig.forTitle(HookTitleConfig(shadowColorArgb = 0xFF3B0764L), null)
        assertEquals(0xFF3B0764L.toInt(), c.shadowFloorArgb)
    }
}
