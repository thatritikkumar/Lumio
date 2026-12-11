package com.example.data.telemetry

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import com.example.model.DeviceTelemetryState
import com.example.model.WorldClockCity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

class DeviceTelemetryProvider(private val context: Context) {

    fun readSnapshot(): DeviceTelemetryState {
        val batteryInfo = readBattery()
        val storageInfo = readStorage()
        val clocks = buildWorldClocks()

        val now = Date()
        val dateLabel = SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(now)
        val monthHeader = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(now)
        val monthShort = SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val dayShort = SimpleDateFormat("EEE", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        val cal = Calendar.getInstance()
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)

        return DeviceTelemetryState(
            batteryPercent = batteryInfo.first,
            isCharging = batteryInfo.second,
            batteryStatusLabel = if (batteryInfo.second) {
                val minsLeft = ((100 - batteryInfo.first) * 1.4).roundToInt().coerceAtLeast(1)
                if (batteryInfo.first >= 100) "Fully charged · 45W PD" else "${minsLeft}m to full · 45W PD"
            } else {
                "On battery · Est. ${(batteryInfo.first / 8).coerceAtLeast(1)}h left"
            },
            budsPercent = 92,
            watchPercent = 76,
            storageTotalGb = storageInfo.first,
            storageUsedGb = storageInfo.second,
            storageFreeGb = storageInfo.third,
            storageUsedPercent = ((storageInfo.second.toFloat() / storageInfo.first.coerceAtLeast(1)) * 100f)
                .roundToInt()
                .coerceIn(1, 99),
            appsGb = (storageInfo.second * 0.51f).roundToInt().coerceAtLeast(1),
            mediaGb = (storageInfo.second * 0.27f).roundToInt().coerceAtLeast(1),
            systemGb = (storageInfo.second - (storageInfo.second * 0.51f).roundToInt() - (storageInfo.second * 0.27f).roundToInt()).coerceAtLeast(1),
            currentDateLabel = dateLabel,
            currentMonthHeader = monthHeader,
            currentMonthShort = monthShort,
            currentDayOfWeekShort = dayShort,
            currentDayOfMonth = dayOfMonth,
            worldClocks = clocks,
        )
    }

    private fun readBattery(): Pair<Int, Boolean> {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(1, 100) else 88
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            pct to charging
        } catch (_: Exception) {
            88 to true
        }
    }

    private fun readStorage(): Triple<Int, Int, Int> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.totalBytes
            val availBytes = stat.availableBytes
            val bytesPerGb = 1024.0 * 1024.0 * 1024.0
            val totalGb = (totalBytes / bytesPerGb).roundToInt().coerceAtLeast(16)
            val freeGb = (availBytes / bytesPerGb).roundToInt().coerceIn(1, totalGb)
            val usedGb = (totalGb - freeGb).coerceAtLeast(1)
            Triple(totalGb, usedGb, freeGb)
        } catch (_: Exception) {
            Triple(256, 168, 88)
        }
    }

    private fun buildWorldClocks(): List<WorldClockCity> {
        val specs = listOf(
            Triple("SEOUL", "Seoul", "Asia/Seoul"),
            Triple("LONDON", "London", "Europe/London"),
            Triple("NYC", "New York", "America/New_York"),
            Triple("TOKYO", "Tokyo", "Asia/Tokyo"),
        )
        val now = Date()
        return specs.map { (code, name, zoneId) ->
            val tz = TimeZone.getTimeZone(zoneId)
            val formatter = SimpleDateFormat("HH:mm", Locale.ENGLISH).apply { timeZone = tz }
            val cal = Calendar.getInstance(tz).apply { time = now }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val offsetHours = tz.getOffset(now.time) / (1000 * 60 * 60)
            val offsetStr = when {
                offsetHours == 0 -> "GMT"
                offsetHours > 0 -> "+${offsetHours}h"
                else -> "${offsetHours}h"
            }
            val period = when (hour) {
                in 5..11 -> "Morning"
                in 12..16 -> "Afternoon"
                in 17..20 -> "Evening"
                else -> "Tonight"
            }
            val isNight = hour < 6 || hour >= 19
            WorldClockCity(
                code = code,
                name = name,
                time = formatter.format(now),
                offsetLabel = offsetStr,
                periodLabel = period,
                isNight = isNight,
            )
        }
    }
}
