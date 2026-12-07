package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.SipilNusaApplication
import com.example.data.local.AppDatabase
import java.util.concurrent.Executors

class PackageUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        Executors.newSingleThreadExecutor().execute {
            try {
                SipilNusaApplication.performPostUpdateHousekeeping(context)
                AppDatabase.verifyOrResetIfCorrupt(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
