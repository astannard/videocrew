package com.uppergrades.videoprodpro.wear

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.wear.ui.KeepScreenOnRequests
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class KeepScreenOnRequestsTest {

    @Test
    fun framingScreenClosingAfterRecordingStartsKeepsTheScreenOn() {
        val changes = mutableListOf<Boolean>()
        val requests = KeepScreenOnRequests { changes += it }

        requests.acquire() // framing screen open
        requests.acquire() // filming screen opens as recording starts
        requests.release() // framing screen closes

        assertThat(requests.isHeld).isTrue()
        assertThat(changes).containsExactly(true)

        requests.release() // recording stops: filming screen drops its request
        assertThat(requests.isHeld).isFalse()
        assertThat(changes).containsExactly(true, false).inOrder()
    }

    @Test
    fun extraReleaseDoesNothing() {
        val changes = mutableListOf<Boolean>()
        val requests = KeepScreenOnRequests { changes += it }
        requests.release()
        requests.acquire()
        requests.release()
        requests.release()
        assertThat(changes).containsExactly(true, false).inOrder()
    }
}
