package com.example.data.preferences

import android.content.Context
import com.example.model.ChecklistItemState
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared synchronous store backed by SharedPreferences so both the in-app ViewModel
 * and the Android Home Screen AppWidgetProvider stay instantaneously in sync.
 */
object LumioWidgetStateStore {

    private const val PREFS_NAME = "lumio_shared_widget_state"
    private const val KEY_CHECKLIST_JSON = "checklist_json"
    private const val KEY_HABIT_DAYS = "habit_days_csv"
    private const val KEY_HABIT_STREAK = "habit_streak_days"

    private fun defaultChecklist(): List<ChecklistItemState> = listOf(
        ChecklistItemState(1, "Export 2×2 icons", true),
        ChecklistItemState(2, "Check contrast", true),
        ChecklistItemState(3, "Matcha & oat milk", false),
        ChecklistItemState(4, "Send spec to Dev", false),
    )

    private fun defaultHabitDays(): List<Boolean> = listOf(true, true, true, true, true, true, false)

    fun readChecklist(context: Context): List<ChecklistItemState> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CHECKLIST_JSON, null) ?: return defaultChecklist()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ChecklistItemState(
                            id = obj.getInt("id"),
                            text = obj.getString("text"),
                            isDone = obj.getBoolean("isDone"),
                        )
                    )
                }
            }.ifEmpty { defaultChecklist() }
        }.getOrDefault(defaultChecklist())
    }

    fun writeChecklist(context: Context, items: List<ChecklistItemState>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("isDone", item.isDone)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHECKLIST_JSON, arr.toString())
            .apply()
    }

    fun toggleChecklistItem(context: Context, itemId: Int): List<ChecklistItemState> {
        val updated = readChecklist(context).map {
            if (it.id == itemId) it.copy(isDone = !it.isDone) else it
        }
        writeChecklist(context, updated)
        return updated
    }

    fun toggleNextOpenChecklistItem(context: Context): List<ChecklistItemState> {
        val current = readChecklist(context)
        val nextOpen = current.firstOrNull { !it.isDone }
        val updated = if (nextOpen != null) {
            current.map { if (it.id == nextOpen.id) it.copy(isDone = true) else it }
        } else {
            current.map { it.copy(isDone = false) }
        }
        writeChecklist(context, updated)
        return updated
    }

    fun readHabitDays(context: Context): List<Boolean> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_HABIT_DAYS, null) ?: return defaultHabitDays()
        val parsed = raw.split(",").mapNotNull {
            when (it.trim()) {
                "1" -> true
                "0" -> false
                else -> null
            }
        }
        return if (parsed.size == 7) parsed else defaultHabitDays()
    }

    fun writeHabitDays(context: Context, days: List<Boolean>) {
        val csv = days.joinToString(",") { if (it) "1" else "0" }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HABIT_DAYS, csv)
            .putInt(KEY_HABIT_STREAK, (6 + days.count { it }).coerceAtLeast(1))
            .apply()
    }

    fun toggleHabitDay(context: Context, index: Int): List<Boolean> {
        val updated = readHabitDays(context).mapIndexed { i, value ->
            if (i == index) !value else value
        }
        writeHabitDays(context, updated)
        return updated
    }

    fun toggleTodayHabit(context: Context): List<Boolean> {
        val cal = java.util.Calendar.getInstance()
        val dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
        // Map Calendar.MONDAY..SUNDAY -> 0..6
        val idx = when (dayOfWeek) {
            java.util.Calendar.MONDAY -> 0
            java.util.Calendar.TUESDAY -> 1
            java.util.Calendar.WEDNESDAY -> 2
            java.util.Calendar.THURSDAY -> 3
            java.util.Calendar.FRIDAY -> 4
            java.util.Calendar.SATURDAY -> 5
            else -> 6
        }
        return toggleHabitDay(context, idx)
    }

    fun readHabitStreak(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_HABIT_STREAK, 6 + readHabitDays(context).count { it })
    }
}
