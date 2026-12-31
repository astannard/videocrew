package com.uppergrades.videoprodpro.wear.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.util.WeakHashMap

/**
 * Counts keep-awake requests so that one screen closing can't cancel another screen's request.
 *
 * The window flag is a single on/off switch. When the framing screen hands over to the filming
 * screen, the filming screen turns it on and then the framing screen, as it closes, turns it off.
 * With a count, the flag is cleared only when the last request is released.
 */
internal class KeepScreenOnRequests(private val setKeepOn: (Boolean) -> Unit) {
    private var count = 0

    val isHeld: Boolean get() = count > 0

    fun acquire() {
        count++
        if (count == 1) setKeepOn(true)
    }

    fun release() {
        if (count == 0) return
        count--
        if (count == 0) setKeepOn(false)
    }
}

private val requestsByActivity = WeakHashMap<Activity, KeepScreenOnRequests>()

private fun Activity.keepScreenOnRequests(): KeepScreenOnRequests =
    requestsByActivity.getOrPut(this) {
        KeepScreenOnRequests { keepOn ->
            if (keepOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

/** Keeps the watch screen on while this is in the composition and [active] is true. */
@Composable
internal fun KeepScreenOn(activity: Activity?, active: Boolean = true) {
    DisposableEffect(activity, active) {
        val requests = if (active) activity?.keepScreenOnRequests() else null
        requests?.acquire()
        onDispose { requests?.release() }
    }
}
