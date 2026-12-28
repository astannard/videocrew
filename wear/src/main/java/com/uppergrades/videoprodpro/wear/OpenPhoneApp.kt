package com.uppergrades.videoprodpro.wear

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.concurrent.futures.await
import androidx.wear.remote.interactions.RemoteActivityHelper

/** Opens VideoCrew on the paired phone. False if the phone couldn't be asked. */
suspend fun openPhoneApp(context: Context): Boolean = runCatching {
    RemoteActivityHelper(context.applicationContext).startRemoteActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse("videocrew://open"))
            .addCategory(Intent.CATEGORY_BROWSABLE),
    ).await()
}.isSuccess
