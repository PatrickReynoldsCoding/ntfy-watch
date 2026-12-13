package com.patrickreynolds.ntfywatch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Checker.schedule(context)
        CaffeineService.resumeIfOn(context)
    }
}
