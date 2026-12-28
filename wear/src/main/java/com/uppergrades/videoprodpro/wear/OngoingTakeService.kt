package com.uppergrades.videoprodpro.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.uppergrades.videoprodpro.shared.WearPaths
import com.uppergrades.videoprodpro.shared.WearProtocolCodec

/**
 * Keeps the "recording" icon on the watch face in step with the phone. It is a listener service, not
 * part of the app's screens, so the icon also clears if the take ends while the watch app is closed.
 */
class OngoingTakeService : WearableListenerService() {

    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            if (event.dataItem.uri.path != WearPaths.DATA_STATE) continue
            val state = runCatching {
                DataMapItem.fromDataItem(event.dataItem).dataMap.getString(WearPaths.KEY_JSON)
                    ?.let(WearProtocolCodec::decodeState)
            }.getOrNull() ?: continue
            OngoingTakeNotifier.update(applicationContext, state)
        }
    }
}
