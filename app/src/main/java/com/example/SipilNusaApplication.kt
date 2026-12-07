package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import com.example.notifications.DeadlineReminderScheduler
import java.io.File

class SipilNusaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
        performPostUpdateHousekeeping(this)
    }

    private fun installCrashRecorder() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val prefs = getSharedPreferences(PREFS_CRASH, Context.MODE_PRIVATE)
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
        private const val TAG = "SipilNusaApp"
        private const val PREFS_CRASH = "sipilnusa_crash_diag"
        private const val KEY_LAST_CRASH = "last_crash_summary"
        private const val PREFS_UPDATE = "sipilnusa_update_state"
        private const val KEY_LAST_VERSION_CODE = "last_installed_version_code"

        fun performPostUpdateHousekeeping(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.packageManager.getPackageInfo(
                        appContext.packageName,
                        android.content.pm.PackageManager.PackageInfoFlags.of(0)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appContext.packageManager.getPackageInfo(appContext.packageName, 0)
                }
                val currentVersionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
                val updatePrefs = appContext.getSharedPreferences(PREFS_UPDATE, Context.MODE_PRIVATE)
                val previousVersionCode = updatePrefs.getLong(KEY_LAST_VERSION_CODE, -1L)

                if (previousVersionCode != currentVersionCode) {
                    Log.i(TAG, "App updated/overwritten: $previousVersionCode -> $currentVersionCode")
                    // Clear stale crash diagnostic from older version so it won't confuse after updating
                    appContext.getSharedPreferences(PREFS_CRASH, Context.MODE_PRIVATE)
                        .edit()
                        .remove(KEY_LAST_CRASH)
                        .apply()

                    // Clean stale temporary export cache files
                    val exportsDir = File(appContext.cacheDir, "exports")
                    if (exportsDir.exists()) {
                        exportsDir.listFiles()?.forEach { file ->
                            if (file.name.endsWith(".tmp") ||
                                System.currentTimeMillis() - file.lastModified() > 86_400_000L
                            ) {
                                runCatching { file.delete() }
                            }
                        }
                    }

                    DeadlineReminderScheduler.ensureChannel(appContext)
                    updatePrefs.edit().putLong(KEY_LAST_VERSION_CODE, currentVersionCode).apply()
                }
            }.onFailure { e ->
                Log.w(TAG, "Post-update housekeeping skipped safely", e)
            }
        }

        fun consumeLastCrashMessage(context: Context): String? {
            return runCatching {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_CRASH, Context.MODE_PRIVATE)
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
