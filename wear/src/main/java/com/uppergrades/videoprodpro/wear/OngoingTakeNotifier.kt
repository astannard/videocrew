package com.uppergrades.videoprodpro.wear

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearTeleprompterState

/** Shows an ongoing activity while a take is rolling. Tapping it reopens the app at the take. */
object OngoingTakeNotifier {

    private const val CHANNEL_ID = "recording"
    private const val NOTIFICATION_ID = 41

    /** The phone reports about once a second; the notification only needs refreshing to stay alive. */
    private const val REFRESH_MS = 20_000L

    /** Clears itself if the phone goes silent mid-take, for example when its battery dies. */
    private const val TIMEOUT_MS = 90_000L

    private var shownPhase: WearRecordingPhase? = null
    private var shownAtMs = 0L

    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    @Synchronized
    fun update(context: Context, state: WearTeleprompterState) {
        if (!state.isRolling) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            shownPhase = null
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (state.phase == shownPhase && now - shownAtMs < REFRESH_MS) return
        if (needsPermission(context)) return
        show(context, state, now)
        shownPhase = state.phase
        shownAtMs = now
    }

    @SuppressLint("MissingPermission") // checked in update()
    private fun show(context: Context, state: WearTeleprompterState, now: Long) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.recording_channel),
                // Low: a take is rolling, so it must not buzz or make a sound
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val openApp = PendingIntent.getActivity(
            context,
            0,
            context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val isRecording = state.phase == WearRecordingPhase.RECORDING
        val text = context.getString(if (isRecording) R.string.recording_now else R.string.recording_soon)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ongoing_take)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setTimeoutAfter(TIMEOUT_MS)
        val status = Status.Builder().apply {
            if (isRecording) {
                addTemplate("#label# #time#")
                addPart("time", Status.StopwatchPart(now - state.recordingDurationMs))
            } else {
                addTemplate("#label#")
            }
            addPart("label", Status.TextPart(text))
        }.build()
        OngoingActivity.Builder(context, NOTIFICATION_ID, builder)
            .setStaticIcon(R.drawable.ic_ongoing_take)
            .setTouchIntent(openApp)
            .setStatus(status)
            .build()
            .apply(context)
        manager.notify(NOTIFICATION_ID, builder.build())
    }
}
