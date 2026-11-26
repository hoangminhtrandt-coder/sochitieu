package com.example.reminder

import com.example.platform.KeyValueStore
import com.example.platform.ReminderScheduler

class ReminderPreferences(
    private val store: KeyValueStore,
    private val scheduler: ReminderScheduler
) {
    fun setReminder(enabled: Boolean, hour: Int = 20, minute: Int = 0) {
        store.putBoolean(KEY_ENABLED, enabled)
        store.putInt(KEY_HOUR, hour)
        store.putInt(KEY_MINUTE, minute)

        if (enabled) {
            scheduler.scheduleDailyReminder(hour, minute)
        } else {
            scheduler.cancelDailyReminder()
        }
    }

    fun isReminderEnabled(): Boolean = store.getBoolean(KEY_ENABLED, true)

    fun getReminderTime(): Pair<Int, Int> {
        val hour = store.getInt(KEY_HOUR, 20)
        val minute = store.getInt(KEY_MINUTE, 0)
        return Pair(hour, minute)
    }

    companion object {
        const val PREFS_NAME = "finance_reminder_prefs"
        private const val KEY_ENABLED = "reminder_enabled"
        private const val KEY_HOUR = "reminder_hour"
        private const val KEY_MINUTE = "reminder_minute"
    }
}
