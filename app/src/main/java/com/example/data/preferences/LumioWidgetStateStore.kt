package com.example.data.preferences

import android.content.Context
import com.example.model.ChecklistItemState
import com.example.model.DeliveryStage
import com.example.model.DeliveryTimelineEvent
import com.example.model.NotesSyncState
import com.example.model.TrackedDelivery
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared synchronous store backed by SharedPreferences so both the in-app ViewModel
 * and the Android Home Screen AppWidgetProvider stay instantaneously in sync.
 */
object LumioWidgetStateStore {

    private const val PREFS_NAME = "lumio_shared_widget_state"
    private const val KEY_CHECKLIST_JSON = "checklist_json"
    private const val KEY_NOTES_TITLE = "notes_list_title"
    private const val KEY_NOTES_SUBTITLE = "notes_list_subtitle"
    private const val KEY_NOTES_FILE_URI = "notes_linked_file_uri"
    private const val KEY_NOTES_FILE_NAME = "notes_linked_file_name"
    private const val KEY_NOTES_LAST_SYNCED = "notes_last_synced"
    private const val KEY_HABIT_DAYS = "habit_days_csv"
    private const val KEY_HABIT_STREAK = "habit_streak_days"
    private const val KEY_DELIVERIES_JSON = "tracked_deliveries_json"

    private fun defaultChecklist(): List<ChecklistItemState> = emptyList()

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
                            sourceLabel = obj.optString("sourceLabel", "Manual"),
                            isAutoSynced = obj.optBoolean("isAutoSynced", false),
                            updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                        )
                    )
                }
            }
        }.getOrDefault(defaultChecklist())
    }

    fun writeChecklist(context: Context, items: List<ChecklistItemState>, synchronous: Boolean = false) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("isDone", item.isDone)
                    put("sourceLabel", item.sourceLabel)
                    put("isAutoSynced", item.isAutoSynced)
                    put("updatedAtMillis", item.updatedAtMillis)
                }
            )
        }
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHECKLIST_JSON, arr.toString())
        if (synchronous) editor.commit() else editor.apply()
    }

    fun readNotesState(context: Context, notificationAccessGranted: Boolean = false): NotesSyncState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return NotesSyncState(
            listTitle = prefs.getString(KEY_NOTES_TITLE, "My Checklist")
                ?.takeIf { it.isNotBlank() }
                ?: "My Checklist",
            listSubtitle = prefs.getString(KEY_NOTES_SUBTITLE, "") ?: "",
            items = readChecklist(context),
            linkedFileUri = prefs.getString(KEY_NOTES_FILE_URI, "") ?: "",
            linkedFileName = prefs.getString(KEY_NOTES_FILE_NAME, "") ?: "",
            notificationAccessGranted = notificationAccessGranted,
            lastSyncedLabel = prefs.getString(KEY_NOTES_LAST_SYNCED, "") ?: "",
        )
    }

    fun writeNotesState(context: Context, state: NotesSyncState, synchronous: Boolean = false) {
        val arr = JSONArray()
        state.items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("isDone", item.isDone)
                    put("sourceLabel", item.sourceLabel)
                    put("isAutoSynced", item.isAutoSynced)
                    put("updatedAtMillis", item.updatedAtMillis)
                }
            )
        }
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHECKLIST_JSON, arr.toString())
            .putString(KEY_NOTES_TITLE, state.listTitle.ifBlank { "My Checklist" })
            .putString(KEY_NOTES_SUBTITLE, state.listSubtitle)
            .putString(KEY_NOTES_FILE_URI, state.linkedFileUri)
            .putString(KEY_NOTES_FILE_NAME, state.linkedFileName)
            .putString(KEY_NOTES_LAST_SYNCED, state.lastSyncedLabel)
        if (synchronous) editor.commit() else editor.apply()
    }

    fun toggleChecklistItem(context: Context, itemId: Int): List<ChecklistItemState> {
        val updated = readChecklist(context).map {
            if (it.id == itemId) it.copy(isDone = !it.isDone, updatedAtMillis = System.currentTimeMillis()) else it
        }
        writeChecklist(context, updated, synchronous = true)
        return updated
    }

    fun toggleNextOpenChecklistItem(context: Context): List<ChecklistItemState> {
        val current = readChecklist(context)
        if (current.isEmpty()) return current
        val nextOpen = current.firstOrNull { !it.isDone }
        val now = System.currentTimeMillis()
        val updated = if (nextOpen != null) {
            current.map { if (it.id == nextOpen.id) it.copy(isDone = true, updatedAtMillis = now) else it }
        } else {
            current.map { it.copy(isDone = false, updatedAtMillis = now) }
        }
        writeChecklist(context, updated, synchronous = true)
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

    fun readDeliveries(context: Context): List<TrackedDelivery> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_DELIVERIES_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val stage = runCatching {
                        DeliveryStage.valueOf(obj.optString("stage", DeliveryStage.ORDERED.name))
                    }.getOrDefault(DeliveryStage.ORDERED)
                    val eventsArr = obj.optJSONArray("events")
                    val events = buildList {
                        if (eventsArr != null) {
                            for (j in 0 until eventsArr.length()) {
                                val ev = eventsArr.optJSONObject(j) ?: continue
                                add(
                                    DeliveryTimelineEvent(
                                        label = ev.optString("label", ""),
                                        timeLabel = ev.optString("timeLabel", ""),
                                    )
                                )
                            }
                        }
                    }
                    add(
                        TrackedDelivery(
                            id = obj.getString("id"),
                            itemTitle = obj.optString("itemTitle", "Package"),
                            carrierOrApp = obj.optString("carrierOrApp", "Delivery"),
                            sourcePackage = obj.optString("sourcePackage", ""),
                            stage = stage,
                            progressPercent = obj.optInt("progressPercent", stage.defaultProgress).coerceIn(0, 100),
                            etaLabel = obj.optString("etaLabel", "Today"),
                            statusDetail = obj.optString("statusDetail", ""),
                            trackingCode = obj.optString("trackingCode", ""),
                            isAutoDetected = obj.optBoolean("isAutoDetected", false),
                            isPinned = obj.optBoolean("isPinned", false),
                            updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                            events = events,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun writeDeliveries(context: Context, items: List<TrackedDelivery>, synchronous: Boolean = false) {
        val arr = JSONArray()
        items.forEach { item ->
            val eventsArr = JSONArray()
            item.events.takeLast(6).forEach { ev ->
                eventsArr.put(
                    JSONObject().apply {
                        put("label", ev.label)
                        put("timeLabel", ev.timeLabel)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("itemTitle", item.itemTitle)
                    put("carrierOrApp", item.carrierOrApp)
                    put("sourcePackage", item.sourcePackage)
                    put("stage", item.stage.name)
                    put("progressPercent", item.progressPercent.coerceIn(0, 100))
                    put("etaLabel", item.etaLabel)
                    put("statusDetail", item.statusDetail)
                    put("trackingCode", item.trackingCode)
                    put("isAutoDetected", item.isAutoDetected)
                    put("isPinned", item.isPinned)
                    put("updatedAtMillis", item.updatedAtMillis)
                    put("events", eventsArr)
                }
            )
        }
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DELIVERIES_JSON, arr.toString())
        if (synchronous) editor.commit() else editor.apply()
    }
}

