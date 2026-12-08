package com.example.tracker.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.tracker.MainActivity
import java.util.concurrent.TimeUnit

object InactivityReminderScheduler {
    private const val WORK_NAME = "inactivity_reminder_work"
    private const val TAG = "InactivityReminderScheduler"

    /**
     * Menjadwalkan pengecekan inaktivitas pengguna secara periodik (setiap 6 jam) di background.
     */
    fun schedule(context: Context) {
        val workRequest = PeriodicWorkRequestBuilder<InactivityReminderWorker>(
            6, TimeUnit.HOURS
        )
            .addTag(TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        Log.d(TAG, "Inactivity periodic reminder worker scheduled (every 6 hours).")
    }

    /**
     * Membatalkan pekerjaan background inaktivitas.
     */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        Log.d(TAG, "Inactivity reminder worker cancelled.")
    }

    /**
     * Menjalankan pengecekan inaktivitas sekali langsung saat ini (OneTimeWork).
     */
    fun triggerInstantCheck(context: Context) {
        val workRequest = OneTimeWorkRequestBuilder<InactivityReminderWorker>()
            .addTag("inactivity_instant_check")
            .build()
        WorkManager.getInstance(context).enqueue(workRequest)
        Log.d(TAG, "Instant inactivity check enqueued.")
    }

    /**
     * Memicu notifikasi gambar uji coba secara langsung untuk milestone hari tertentu (1, 4, 7, 14, 30, 45, 60, atau 90 hari).
     */
    fun triggerTestNotification(context: Context, days: Int = 7) {
        val milestone = InactivityReminderWorker.MILESTONES.find { it.days == days }
            ?: InactivityReminderWorker.MILESTONES.first()

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = InactivityReminderWorker.CHANNEL_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (notificationManager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId,
                    "Pengingat Keaktifan Aplikasi",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi bertema gambar saat pengguna lama tidak mengecek aplikasi"
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            999888 + days,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bannerBitmap = InactivityNotificationImageUtils.createInactivityBanner(
            context = context,
            daysInactive = milestone.days,
            title = milestone.title,
            message = milestone.message,
            startColorHex = milestone.startColorHex,
            endColorHex = milestone.endColorHex
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🧪 [Uji Coba] ${milestone.title}")
            .setContentText(milestone.message)
            .setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(bannerBitmap)
                    .setSummaryText("Tracker Reminders • Uji Coba ${milestone.days} Hari Absen")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT) // Tanpa alarm suara / exact alarm
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(999888 + days, notification)
        Log.d(TAG, "Test inactivity picture notification dispatched for $days days milestone.")
    }
}
