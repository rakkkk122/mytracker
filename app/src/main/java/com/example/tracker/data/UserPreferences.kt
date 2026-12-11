package com.example.tracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

val Context.reminderDataStore: DataStore<Preferences> by preferencesDataStore(name = "reminder_settings")

data class BackupBudget(
    val year: Int,
    val month: Int,
    val amount: Double,
    val startDate: String? = null,
    val endDate: String? = null
)

data class Budget(
    val amount: Double = 0.0,
    val startDate: LocalDate,
    val endDate: LocalDate
)

class UserPreferences(private val context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("tracker_prefs", Context.MODE_PRIVATE)

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()

    /** URI nada alarm default untuk plan baru. null = default sistem. */
    var defaultAlarmTone: String?
        get() = prefs.getString(KEY_DEFAULT_TONE, null)
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_DEFAULT_TONE) else putString(KEY_DEFAULT_TONE, value)
            }.apply()
        }

    /** 0: System, 1: Light, 2: Dark */
    var darkMode: Int
        get() = prefs.getInt(KEY_DARK_MODE, 0)
        set(value) = prefs.edit().putInt(KEY_DARK_MODE, value).apply()

    /** 0: Indigo, 1: Emerald, 2: Rose */
    var themeColor: Int
        get() = prefs.getInt(KEY_THEME_COLOR, 0)
        set(value) = prefs.edit().putInt(KEY_THEME_COLOR, value).apply()

    var workoutUrl: String
        get() = prefs.getString(KEY_WORKOUT_URL, DEFAULT_WORKOUT_URL) ?: DEFAULT_WORKOUT_URL
        set(value) = prefs.edit().putString(KEY_WORKOUT_URL, value).apply()

    var adBlockerEnabled: Boolean
        get() = prefs.getBoolean(KEY_AD_BLOCKER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AD_BLOCKER_ENABLED, value).apply()

    // --- DataStore untuk Smart Daily Reminder ---
    val dailyReminderEnabledFlow: Flow<Boolean> = context.applicationContext.reminderDataStore.data.map { preferences ->
        preferences[KEY_DAILY_REMINDER_ENABLED] ?: true
    }

    val dailyReminderHourFlow: Flow<Int> = context.applicationContext.reminderDataStore.data.map { preferences ->
        preferences[KEY_DAILY_REMINDER_HOUR] ?: 20
    }

    val dailyReminderMinuteFlow: Flow<Int> = context.applicationContext.reminderDataStore.data.map { preferences ->
        preferences[KEY_DAILY_REMINDER_MINUTE] ?: 30
    }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.applicationContext.reminderDataStore.edit { preferences ->
            preferences[KEY_DAILY_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setDailyReminderTime(hour: Int, minute: Int) {
        context.applicationContext.reminderDataStore.edit { preferences ->
            preferences[KEY_DAILY_REMINDER_HOUR] = hour
            preferences[KEY_DAILY_REMINDER_MINUTE] = minute
        }
    }

    suspend fun getDailyReminderSettings(): Triple<Boolean, Int, Int> {
        val prefs = context.applicationContext.reminderDataStore.data.first()
        val enabled = prefs[KEY_DAILY_REMINDER_ENABLED] ?: true
        val hour = prefs[KEY_DAILY_REMINDER_HOUR] ?: 20
        val minute = prefs[KEY_DAILY_REMINDER_MINUTE] ?: 30
        return Triple(enabled, hour, minute)
    }

    // --- DataStore untuk Inactivity Reminder (Pengingat Inaktivitas) ---
    val inactivityReminderEnabledFlow: Flow<Boolean> = context.applicationContext.reminderDataStore.data.map { preferences ->
        preferences[KEY_INACTIVITY_REMINDER_ENABLED] ?: true
    }

    suspend fun setInactivityReminderEnabled(enabled: Boolean) {
        context.applicationContext.reminderDataStore.edit { preferences ->
            preferences[KEY_INACTIVITY_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun recordAppOpen() {
        context.applicationContext.reminderDataStore.edit { preferences ->
            preferences[KEY_LAST_APP_OPEN_TIMESTAMP] = System.currentTimeMillis()
            preferences[KEY_LAST_NOTIFIED_INACTIVITY_DAYS] = 0
        }
    }

    suspend fun getLastAppOpenTimestamp(): Long {
        val prefs = context.applicationContext.reminderDataStore.data.first()
        return prefs[KEY_LAST_APP_OPEN_TIMESTAMP] ?: System.currentTimeMillis()
    }

    suspend fun getLastNotifiedInactivityDays(): Int {
        val prefs = context.applicationContext.reminderDataStore.data.first()
        return prefs[KEY_LAST_NOTIFIED_INACTIVITY_DAYS] ?: 0
    }

    suspend fun setLastNotifiedInactivityDays(days: Int) {
        context.applicationContext.reminderDataStore.edit { preferences ->
            preferences[KEY_LAST_NOTIFIED_INACTIVITY_DAYS] = days
        }
    }

    fun getBudgetForMonth(yearMonth: YearMonth): Budget {
        val key = "budget_${yearMonth.year}_${yearMonth.monthValue}"
        val amountStr = prefs.getString(key, null)
        val amount = amountStr?.toDoubleOrNull() ?: 0.0

        val startStr = prefs.getString("${key}_start", null)
        val endStr = prefs.getString("${key}_end", null)

        val startDate = startStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: yearMonth.atDay(1)
        val endDate = endStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: yearMonth.atEndOfMonth()

        return Budget(
            amount = amount,
            startDate = startDate,
            endDate = endDate
        )
    }

    fun setBudgetForMonth(
        yearMonth: YearMonth,
        amount: Double,
        startDate: LocalDate = yearMonth.atDay(1),
        endDate: LocalDate = yearMonth.atEndOfMonth()
    ) {
        val key = "budget_${yearMonth.year}_${yearMonth.monthValue}"
        prefs.edit().apply {
            putString(key, amount.toString())
            putString("${key}_start", startDate.toString())
            putString("${key}_end", endDate.toString())
        }.apply()
    }

    fun getAllMonthlyBudgets(): List<BackupBudget> {
        val list = mutableListOf<BackupBudget>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("budget_") && !key.endsWith("_start") && !key.endsWith("_end")) {
                val parts = key.removePrefix("budget_").split("_")
                if (parts.size == 2) {
                    val year = parts[0].toIntOrNull()
                    val month = parts[1].toIntOrNull()
                    val amount = (value as? String)?.toDoubleOrNull()
                    if (year != null && month != null && amount != null) {
                        val startStr = prefs.getString("${key}_start", null)
                        val endStr = prefs.getString("${key}_end", null)
                        list.add(
                            BackupBudget(
                                year = year,
                                month = month,
                                amount = amount,
                                startDate = startStr,
                                endDate = endStr
                            )
                        )
                    }
                }
            }
        }
        return list
    }

    companion object {
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_DEFAULT_TONE = "default_alarm_tone"
        const val KEY_DARK_MODE = "dark_mode"
        const val KEY_THEME_COLOR = "theme_color"

        const val KEY_WORKOUT_URL = "workout_url"
        const val DEFAULT_WORKOUT_URL = "https://darebee.com/"
        const val KEY_AD_BLOCKER_ENABLED = "ad_blocker_enabled"

        val KEY_DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val KEY_DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val KEY_DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")

        val KEY_INACTIVITY_REMINDER_ENABLED = booleanPreferencesKey("inactivity_reminder_enabled")
        val KEY_LAST_APP_OPEN_TIMESTAMP = longPreferencesKey("last_app_open_timestamp")
        val KEY_LAST_NOTIFIED_INACTIVITY_DAYS = intPreferencesKey("last_notified_inactivity_days")
    }
}
