package com.timothymatthews007.chat1

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class WapPushDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.provider.Telephony.WAP_PUSH_DELIVER") {
            Log.d(TAG, "Received WAP_PUSH_DELIVER broadcast")
        }
    }

    companion object {
        private const val TAG = "WapPushDeliverReceiver"
    }
}
