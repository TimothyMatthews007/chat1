package com.timothymatthews007.chat1

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log

class RcsManagerService : Service() {

    override fun onCreate() {
        super.onCreate()
        Log.d("RcsManagerService", "SMS Manager Service started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
