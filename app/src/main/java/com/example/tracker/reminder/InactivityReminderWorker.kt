package com.example.tracker.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.tracker.MainActivity
import com.example.tracker.data.UserPreferences
import kotlinx.coroutines.flow.first

data class InactivityMilestone(
    val days: Int,
    val title: String,
    val message: String,
    val startColorHex: Long,
    val endColorHex: Long
)

class InactivityReminderWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d(TAG, "InactivityReminderWorker running check...")

        val prefs = UserPreferences(context)

        // Check overall notification toggle & inactivity reminder toggle
        val inactivityEnabled = prefs.inactivityReminderEnabledFlow.first()
        if (!inactivityEnabled || !prefs.notificationsEnabled) {
            Log.d(TAG, "Inactivity reminder skipped: Disabled in settings.")
            return Result.success()
        }

        val lastOpenTime = prefs.getLastAppOpenTimestamp()
        val now = System.currentTimeMillis()
        val diffMillis = (now - lastOpenTime).coerceAtLeast(0)
        val daysInactive = (diffMillis / (1000 * 60 * 60 * 24)).toInt()

        Log.d(TAG, "Days inactive: $daysInactive")

        // Cari milestone tertinggi yang sudah tercapai (1, 4, 7, 14, 30, 45, 60, 90)
        val matchingMilestone = MILESTONES
            .filter { daysInactive >= it.days }
            .maxByOrNull { it.days }

        if (matchingMilestone == null) {
            Log.d(TAG, "No inactivity milestone reached yet (daysInactive: $daysInactive)")
            return Result.success()
        }

        val lastNotifiedDays = prefs.getLastNotifiedInactivityDays()
        if (matchingMilestone.days <= lastNotifiedDays) {
            Log.d(
                TAG,
                "Milestone ${matchingMilestone.days} days already notified (lastNotified: $lastNotifiedDays)"
            )
            return Result.success()
        }

        // Tampilkan notifikasi gambar tanpa alarm
        showInactivityNotification(matchingMilestone, daysInactive)

        // Simpan milestone hari terakhir yang telah dinotifikasikan
        prefs.setLastNotifiedInactivityDays(matchingMilestone.days)

        return Result.success()
    }

    private fun showInactivityNotification(
        milestone: InactivityMilestone,
        actualDaysInactive: Int
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Pastikan NotificationChannel terdaftar
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (notificationManager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Pengingat Keaktifan Aplikasi",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi bertema gambar saat pengguna lama tidak mengecek aplikasi"
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }

        // Intent untuk membuka aplikasi ke layar utama
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID + milestone.days,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Hasilkan gambar banner BigPictureStyle secara dinamis
        val bannerBitmap = InactivityNotificationImageUtils.createInactivityBanner(
            context = context,
            daysInactive = actualDaysInactive,
            title = milestone.title,
            message = milestone.message,
            startColorHex = milestone.startColorHex,
            endColorHex = milestone.endColorHex
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(milestone.title)
            .setContentText(milestone.message)
            .setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(bannerBitmap)
                    .setSummaryText("Tracker Reminders • ${actualDaysInactive} Hari Inaktif")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT) // Tanpa alarm suara / exact alarm
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID + milestone.days, notification)
        Log.d(TAG, "Inactivity picture notification sent for milestone ${milestone.days} days!")
    }

    companion object {
        const val TAG = "InactivityReminder"
        const val CHANNEL_ID = "INACTIVITY_REMINDER_CHANNEL"
        const val NOTIFICATION_ID = 990000

        val MILESTONES = listOf(
            InactivityMilestone(
                days = 1,
                title = "Yuk, check-in hari ini! 🌟",
                message = "Sudah 1 hari kamu belum membuka Tracker. Catat kebiasaan & keuanganmu!",
                startColorHex = 0xFF4F46E5,
                endColorHex = 0xFF06B6D4
            ),
            InactivityMilestone(
                days = 4,
                title = "Kangen kamu nih! 💙",
                message = "Sudah 4 hari berlalu. Jangan biarkan rencana & kebiasaan baikmu terhenti!",
                startColorHex = 0xFF2563EB,
                endColorHex = 0xFF3B82F6
            ),
            InactivityMilestone(
                days = 7,
                title = "1 Minggu Tanpa Kabar! 📅",
                message = "Sudah 7 hari kamu belum check-in. Mari evaluasi perkembangan minggu ini!",
                startColorHex = 0xFF7C3AED,
                endColorHex = 0xFF9333EA
            ),
            InactivityMilestone(
                days = 14,
                title = "2 Minggu Berlalu, Mari Bangkit! 🚀",
                message = "Sudah 14 hari kamu tidak mengecek aplikasi. Bangkitkan kembali momentum positifmu!",
                startColorHex = 0xFFDB2777,
                endColorHex = 0xFFE11D48
            ),
            InactivityMilestone(
                days = 30,
                title = "1 Bulan Sudah Berlalu ⏳",
                message = "Sudah 30 hari kamu belum membuka Tracker. Evaluasi & atur target barumu!",
                startColorHex = 0xFFD97706,
                endColorHex = 0xFFEA580C
            ),
            InactivityMilestone(
                days = 45,
                title = "Tetap Semangat Meraih Impian! 💪",
                message = "Sudah 45 hari tanpa catatan. Langkah kecil hari ini membawa perubahan besar!",
                startColorHex = 0xFF059669,
                endColorHex = 0xFF10B981
            ),
            InactivityMilestone(
                days = 60,
                title = "2 Bulan Berlalu, Kami Rindu! ✨",
                message = "Sudah 60 hari tidak ber-check-in. Tracker siap membantumu memulai kembali!",
                startColorHex = 0xFF0891B2,
                endColorHex = 0xFF0D9488
            ),
            InactivityMilestone(
                days = 90,
                title = "3 Bulan! Saatnya Fresh Start 🌱",
                message = "Sudah 90 hari kamu belum mengecek app. Mari mulai lembaran baru hari ini!",
                startColorHex = 0xFF475569,
                endColorHex = 0xFF334155
            )
        )
    }
}
