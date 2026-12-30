package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class PreferencesManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themePreference = MutableStateFlow(readThemePreference())
    val themePreference: StateFlow<ThemePreference> = _themePreference.asStateFlow()

    private val _globalRemindersEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_GLOBAL_REMINDERS, true)
    )
    val globalRemindersEnabled: StateFlow<Boolean> = _globalRemindersEnabled.asStateFlow()

    private fun readThemePreference(): ThemePreference {
        val raw = prefs.getString(KEY_THEME, ThemePreference.SYSTEM.name)
        return ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    fun setThemePreference(preference: ThemePreference) {
        prefs.edit().putString(KEY_THEME, preference.name).apply()
        _themePreference.value = preference
    }

    fun setGlobalRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLOBAL_REMINDERS, enabled).apply()
        _globalRemindersEnabled.value = enabled
    }

    fun saveCachedBills(bills: List<BillReminder>) {
        val array = JSONArray()
        bills.forEach { bill ->
            val obj = JSONObject().apply {
                put("id", bill.id)
                put("title", bill.title)
                put("amount", bill.amount)
                put("categoryType", bill.categoryType)
                put("dueDay", bill.dueDay)
                put("reminderDaysBefore", bill.reminderDaysBefore)
                put("reminderEnabled", bill.reminderEnabled)
                put("paidPeriod", bill.paidPeriod)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_CACHED_BILLS, array.toString()).apply()
    }

    fun readCachedBills(): List<BillReminder> {
        val raw = prefs.getString(KEY_CACHED_BILLS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        BillReminder(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            amount = obj.optLong("amount"),
                            categoryType = obj.optString("categoryType", BillCategoryType.OTHER.name),
                            dueDay = obj.optLong("dueDay", 1L),
                            reminderDaysBefore = obj.optLong("reminderDaysBefore", 3L),
                            reminderEnabled = obj.optBoolean("reminderEnabled", true),
                            paidPeriod = obj.optString("paidPeriod", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "aruskas_prefs"
        private const val KEY_THEME = "theme_preference"
        private const val KEY_GLOBAL_REMINDERS = "global_reminders_enabled"
        private const val KEY_CACHED_BILLS = "cached_bills_json"
    }
}
