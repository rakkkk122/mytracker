package com.example.tracker.reminder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

object InactivityNotificationImageUtils {

    /**
     * Membuat Bitmap grafis bertema banner yang menarik untuk BigPictureStyle notifikasi inaktivitas.
     */
    fun createInactivityBanner(
        context: Context,
        daysInactive: Int,
        title: String,
        message: String,
        startColorHex: Long = 0xFF4F46E5,
        endColorHex: Long = 0xFF059669
    ): Bitmap {
        val width = 900
        val height = 450

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                startColorHex.toInt(), endColorHex.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        val bgRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(bgRect, 32f, 32f, bgPaint)

        // 2. Decorative Background Circles
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 25
            style = Paint.Style.FILL
        }
        canvas.drawCircle(width * 0.85f, height * 0.2f, 180f, circlePaint)
        canvas.drawCircle(width * 0.95f, height * 0.8f, 120f, circlePaint)

        // 3. Header Pill Badge ("TRACKER REMINDER")
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 40
            style = Paint.Style.FILL
        }
        val badgeRect = RectF(40f, 40f, 290f, 86f)
        canvas.drawRoundRect(badgeRect, 23f, 23f, badgePaint)

        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("✨ TRACKER APP", 60f, 70f, badgeTextPaint)

        // 4. Inactivity Days Pill Badge (e.g. "7 HARI ABSEN")
        val daysBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFD700.toInt() // Gold color
            style = Paint.Style.FILL
        }
        val daysBadgeText = "$daysInactive HARI ABSEN"
        val daysTextWidth = badgeTextPaint.measureText(daysBadgeText)
        val daysBadgeRect = RectF(width - daysTextWidth - 80f, 40f, width - 40f, 86f)
        canvas.drawRoundRect(daysBadgeRect, 23f, 23f, daysBadgePaint)

        val daysBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E1B4B.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(daysBadgeText, width - daysTextWidth - 60f, 70f, daysBadgeTextPaint)

        // 5. Main Title Text
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        // Truncate title if needed
        val maxTitleWidth = width - 100f
        var displayTitle = title
        if (titlePaint.measureText(displayTitle) > maxTitleWidth) {
            displayTitle = title.take(28) + "..."
        }
        canvas.drawText(displayTitle, 50f, 170f, titlePaint)

        // 6. Subtitle / Message Text (Multi-line)
        val messagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 230
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val words = message.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()

        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "${currentLine} $word"
            if (messagePaint.measureText(testLine) <= (width - 120f)) {
                currentLine.append(if (currentLine.isEmpty()) word else " $word")
            } else {
                lines.add(currentLine.toString())
                currentLine = StringBuilder(word)
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }

        var startY = 230f
        for (line in lines.take(3)) {
            canvas.drawText(line, 50f, startY, messagePaint)
            startY += 36f
        }

        // 7. Bottom Call to Action Badge
        val ctaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val ctaRect = RectF(50f, height - 90f, 360f, height - 36f)
        canvas.drawRoundRect(ctaRect, 27f, 27f, ctaPaint)

        val ctaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = startColorHex.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Buka Tracker Sekarang ➔", 70f, height - 54f, ctaTextPaint)

        return bitmap
    }
}
