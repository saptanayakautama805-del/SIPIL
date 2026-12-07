package com.example

import android.app.Application
import android.content.Context
import android.util.Log

class SipilNusaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val message = buildString {
                    append(throwable::class.java.simpleName)
                    append(": ")
                    append(throwable.localizedMessage ?: throwable.message ?: "Terjadi kesalahan sistem")
                    throwable.stackTrace.firstOrNull()?.let { frame ->
                        append(" (")
                        append(frame.fileName ?: "Unknown")
                        append(":")
                        append(frame.lineNumber)
                        append(")")
                    }
                }
                prefs.edit().putString(KEY_LAST_CRASH, message.take(400)).commit()
                Log.e("SipilNusaCrash", "Uncaught exception on ${thread.name}", throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val PREFS_NAME = "sipilnusa_crash_diag"
        private const val KEY_LAST_CRASH = "last_crash_summary"

        fun consumeLastCrashMessage(context: Context): String? {
            return runCatching {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val msg = prefs.getString(KEY_LAST_CRASH, null)
                if (!msg.isNullOrBlank()) {
                    prefs.edit().remove(KEY_LAST_CRASH).apply()
                    msg
                } else {
                    null
                }
            }.getOrNull()
        }
    }
}
