package com.timothymatthews007.chat1

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.provider.Telephony.SMS_DELIVER") {
            Log.d(TAG, "Received SMS_DELIVER broadcast")
        }
    }

    companion object {
        private const val TAG = "SmsDeliverReceiver"
    }
}
