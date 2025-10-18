package org.superemergency.dialer.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.superemergency.dialer.activities.CallActivity
import org.superemergency.dialer.helpers.ACCEPT_CALL
import org.superemergency.dialer.helpers.CallManager
import org.superemergency.dialer.helpers.DECLINE_CALL

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACCEPT_CALL -> {
                context.startActivity(CallActivity.getStartIntent(context))
                CallManager.accept()
            }

            DECLINE_CALL -> CallManager.reject()
        }
    }
}
