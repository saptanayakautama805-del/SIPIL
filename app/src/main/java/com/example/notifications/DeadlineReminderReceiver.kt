package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class DeadlineReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val projectName = intent.getStringExtra(EXTRA_PROJECT_NAME) ?: "Proyek Konstruksi"
        val message = intent.getStringExtra(EXTRA_MESSAGE)
            ?: "Periksa progres lapangan dan pembaruan kurva-S hari ini."
        val notificationId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)
        DeadlineReminderScheduler.showNotification(context, notificationId, projectName, message)
    }

    companion object {
        const val EXTRA_PROJECT_NAME = "extra_project_name"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
    }
}

object DeadlineReminderScheduler {
    private const val CHANNEL_ID = "sipilnusa_deadlines"

    fun ensureChannel(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Pengingat Tenggat Proyek",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi otomatis tenggat waktu progres konstruksi & inspeksi SNI"
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.createNotificationChannel(channel)
            }
        }
    }

    fun showNotification(context: Context, id: Int, projectName: String, message: String) {
        runCatching {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPending = PendingIntent.getActivity(
                context,
                id,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Tenggat Proyek: $projectName")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPending)
                .build()

            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    fun scheduleProjectReminders(
        context: Context,
        projectId: String,
        projectName: String,
        deadlineEpochMs: Long,
        progressPercent: Long,
        enabled: Boolean
    ) {
        runCatching {
            ensureChannel(context)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
                ?: return
            val offsetsDays = listOf(7L, 3L, 1L)
            val now = System.currentTimeMillis()

            offsetsDays.forEachIndexed { idx, daysBefore ->
                val reqCode = (projectId.hashCode() and 0xFFFFFF) + idx
                val intent = Intent(context, DeadlineReminderReceiver::class.java).apply {
                    putExtra(DeadlineReminderReceiver.EXTRA_PROJECT_NAME, projectName)
                    putExtra(DeadlineReminderReceiver.EXTRA_NOTIF_ID, reqCode)
                    putExtra(
                        DeadlineReminderReceiver.EXTRA_MESSAGE,
                        "H-$daysBefore tenggat waktu proyek! Progres saat ini: $progressPercent%. Segera verifikasi item struktur & laporan keuangan."
                    )
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val triggerAt = deadlineEpochMs - daysBefore * 86_400_000L
                if (enabled && triggerAt > now) {
                    alarmManager.setAndAllowWhileIdle(
                        android.app.AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                } else if (!enabled) {
                    alarmManager.cancel(pendingIntent)
                }
            }
        }
    }
}
