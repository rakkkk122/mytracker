package com.example.tracker.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.tracker.MainActivity
import com.example.tracker.data.Plan
import com.example.tracker.data.UserPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Notifikasi progress plan yang sedang berjalan, diperbarui berkala lewat AlarmManager. */
object PlanTracker {
    const val ACTION_TICK = "com.example.tracker.ACTION_TRACK_TICK"
    const val ACTION_STOP = "com.example.tracker.ACTION_TRACK_STOP"

    private const val CHANNEL_ID = "plan_tracking"
    private const val ID_OFFSET = 400_000
    private const val TICK_OFFSET = 400_000
    private const val FINISH_OFFSET = 500_000
    private const val TICK_MILLIS = 60_000L

    private fun endMillis(plan: Plan) = plan.startTime + plan.durationMinutes * 60_000L

    fun isFinished(plan: Plan) = System.currentTimeMillis() >= endMillis(plan)

    /** Tampilkan atau perbarui progress, lalu jadwalkan pembaruan berikutnya. */
    fun update(context: Context, plan: Plan) {
        val now = System.currentTimeMillis()
        val end = endMillis(plan)
        val total = (end - plan.startTime).coerceAtLeast(1L)
        val elapsed = (now - plan.startTime).coerceIn(0L, total)
        val percent = (elapsed * 100 / total).toInt()

        val status = if (now < plan.startTime) "Menunggu jadwal" else "Berjalan $percent%"
        val text = "$status (${time(plan.startTime)} - ${time(end)})"

        val builder = baseBuilder(context, plan)
            .setContentTitle("🛵 ${plan.title}")
            .setContentText(text)
            .setProgress(100, percent, false)
            .setOngoing(true)
            // Hitung mundur digambar oleh sistem, tetap berjalan di antara pembaruan
            .setWhen(end)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setDeleteIntent(broadcast(context, plan.id, ACTION_STOP, plan.id + TICK_OFFSET))
            .addAction(
                android.R.drawable.checkbox_on_background,
                "Centang Selesai",
                broadcast(context, plan.id, "com.example.tracker.ACTION_COMPLETE_ALARM", plan.id + 200_000)
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Matikan",
                broadcast(context, plan.id, ACTION_STOP, plan.id + TICK_OFFSET)
            )
        notify(context, plan.id, builder)

        // Tick tidak membangunkan perangkat (hemat baterai), alarm selesai membangunkan
        setAlarm(context, AlarmManager.RTC, minOf(now + TICK_MILLIS, end), tick(context, plan.id, TICK_OFFSET))
        setAlarm(context, AlarmManager.RTC_WAKEUP, end, tick(context, plan.id, FINISH_OFFSET))
    }

    fun showFinished(context: Context, plan: Plan) {
        stop(context, plan.id)
        val builder = baseBuilder(context, plan)
            .setContentTitle("🎉 Selesai: ${plan.title}")
            .setContentText("Waktu plan sudah habis (${time(plan.startTime)} - ${time(endMillis(plan))})")
            .setProgress(100, 100, false)
            .setAutoCancel(true)
        notify(context, plan.id, builder)
    }

    /** Matikan notifikasi progress dan tick. Alarm selesai tetap ada. */
    fun hide(context: Context, planId: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(tick(context, planId, TICK_OFFSET))
        context.getSystemService(NotificationManager::class.java).cancel(planId + ID_OFFSET)
    }

    fun stop(context: Context, planId: Int) {
        hide(context, planId)
        context.getSystemService(AlarmManager::class.java).cancel(tick(context, planId, FINISH_OFFSET))
    }

    private fun baseBuilder(context: Context, plan: Plan): NotificationCompat.Builder {
        // Channel terpisah dan senyap, supaya tiap pembaruan tidak membunyikan nada alarm
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Progress plan", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openApp = PendingIntent.getActivity(
            context,
            plan.id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("FROM_ALARM", true)
                putExtra("PLAN_ID", plan.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
    }

    private fun notify(context: Context, planId: Int, builder: NotificationCompat.Builder) {
        if (!UserPreferences(context).notificationsEnabled) return
        context.getSystemService(NotificationManager::class.java)
            .notify(planId + ID_OFFSET, builder.build())
    }

    private fun tick(context: Context, planId: Int, offset: Int) =
        broadcast(context, planId, ACTION_TICK, planId + offset)

    private fun broadcast(context: Context, planId: Int, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmReceiver::class.java).apply {
                this.action = action
                putExtra("PLAN_ID", planId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun setAlarm(context: Context, type: Int, at: Long, intent: PendingIntent) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        try {
            if (AlarmPermissionUtils.canScheduleExactAlarms(context)) {
                if (type == AlarmManager.RTC_WAKEUP) {
                    alarmManager.setExactAndAllowWhileIdle(type, at, intent)
                } else {
                    alarmManager.setExact(type, at, intent)
                }
            } else {
                alarmManager.setAndAllowWhileIdle(type, at, intent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(type, at, intent)
        }
    }

    private fun time(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
}
