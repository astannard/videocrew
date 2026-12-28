package com.uppergrades.videoprodpro.ui.teleprompter

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.shared.WearCommand
import org.junit.Test

class WearCommandFitsShotTest {

    @Test
    fun recordIsRefusedWhenThePhoneIsOnAnotherShot() {
        assertThat(wearCommandFitsShot(WearCommand.RecordToggle, "a", "b", isRolling = false)).isFalse()
        assertThat(wearCommandFitsShot(WearCommand.RecordToggle, "a", "a", isRolling = false)).isTrue()
    }

    @Test
    fun stopIsNeverRefused() {
        assertThat(wearCommandFitsShot(WearCommand.RecordToggle, "a", "b", isRolling = true)).isTrue()
        assertThat(wearCommandFitsShot(WearCommand.CancelRecording, "a", "b", isRolling = true)).isTrue()
    }
}
