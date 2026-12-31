package com.uppergrades.videoprodpro.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.shared.WearProtocolCodec

class PhoneWearListenerService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        val message = WearProtocolCodec.decodeMessage(messageEvent.path, messageEvent.data)
            ?: return
        val app = applicationContext as? VideoProdProApp ?: return
        app.container.phoneWearSyncManager.onIncomingCommand(message, messageEvent.sourceNodeId)
    }
}
