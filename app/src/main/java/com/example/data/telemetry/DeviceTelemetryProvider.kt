package com.example.data.telemetry

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.CalendarContract
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.model.CalendarGridDay
import com.example.model.DailyWeatherPoint
import com.example.model.DeviceCalendarEvent
import com.example.model.DeviceTelemetryState
import com.example.model.HourlyWeatherPoint
import com.example.model.WorldClockCity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

class DeviceTelemetryProvider(private val context: Context) {

    companion object {
        private const val WEATHER_CACHE_PREFS = "lumio_weather_cache_prefs"
        private const val KEY_WEATHER_JSON = "cached_weather_json"
        private const val KEY_WEATHER_CITY = "cached_weather_city"
        private const val KEY_WEATHER_UPDATED_AT = "cached_weather_updated_at"
        private const val WEATHER_STALE_MS = 10 * 60 * 1000L // 10 minutes
    }

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun readSnapshot(): DeviceTelemetryState {
        val battery = readBattery()
        val storage = readStorage()
        val ram = readRam()
        val audio = readAudioState()
        val calGranted = hasCalendarPermission()
        val events = if (calGranted) readUpcomingCalendarEvents() else emptyList()
        val weather = readCachedWeather()
        val clocks = buildWorldClocks()

        val now = Date()
        val locale = Locale.getDefault()
        val dateLabel = SimpleDateFormat("EEE, MMM d", locale).format(now)
        val monthHeader = SimpleDateFormat("MMMM yyyy", locale).format(now)
        val monthShort = SimpleDateFormat("MMM yyyy", locale).format(now).uppercase(locale)
        val dayShort = SimpleDateFormat("EEE", locale).format(now).uppercase(locale)
        val timeFormatted = SimpleDateFormat("HH:mm", locale).format(now)
        val cal = Calendar.getInstance()
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val eventDays = events.map { it.dayOfMonth }.toSet()
        val gridRows = buildCalendarWeekRows(cal, eventDays)

        return DeviceTelemetryState(
            batteryPercent = battery.percent,
            isCharging = battery.isCharging,
            chargeSource = battery.source,
            batteryTempC = battery.tempC,
            isPowerSaveMode = battery.isPowerSaveMode,
            batteryStatusLabel = battery.statusLabel,
            storageTotalGb = storage.totalGb,
            storageUsedGb = storage.usedGb,
            storageFreeGb = storage.freeGb,
            storageUsedPercent = storage.usedPercent,
            ramTotalGb = ram.totalGb,
            ramUsedGb = ram.usedGb,
            ramFreeGb = ram.freeGb,
            ramUsedPercent = ram.usedPercent,
            isDeviceMusicActive = audio.isMusicActive,
            mediaVolumePercent = audio.volumePercent,
            activeAudioOutputLabel = audio.outputLabel,
            currentDateLabel = dateLabel,
            currentMonthHeader = monthHeader,
            currentMonthShort = monthShort,
            currentDayOfWeekShort = dayShort,
            currentDayOfMonth = dayOfMonth,
            calendarWeekRows = gridRows,
            calendarPermissionGranted = calGranted,
            upcomingEvents = events,
            locationPermissionGranted = hasLocationPermission(),
            weatherLoaded = weather.loaded,
            weatherCity = weather.city,
            weatherTempC = weather.tempC,
            weatherCondition = weather.condition,
            weatherCode = weather.weatherCode,
            weatherHighC = weather.highC,
            weatherLowC = weather.lowC,
            weatherFeelsLikeC = weather.feelsLikeC,
            weatherHumidityPct = weather.humidityPct,
            weatherUvIndex = weather.uvIndex,
            hourlyForecast = weather.hourly,
            dailyForecast = weather.daily,
            localTimeFormatted = timeFormatted,
            localTimeZoneId = TimeZone.getDefault().id,
            worldClocks = clocks,
            lastSyncedLabel = "Synced $timeFormatted",
        )
    }

    suspend fun syncLiveWeather(force: Boolean = false): DeviceTelemetryState = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(WEATHER_CACHE_PREFS, Context.MODE_PRIVATE)
        val lastUpdated = prefs.getLong(KEY_WEATHER_UPDATED_AT, 0L)
        val shouldFetch = force || (System.currentTimeMillis() - lastUpdated) > WEATHER_STALE_MS ||
            prefs.getString(KEY_WEATHER_JSON, null) == null

        if (shouldFetch) {
            runCatching {
                val (lat, lon, city) = resolveDeviceCoordinates()
                val urlStr =
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code" +
                        "&hourly=temperature_2m,weather_code" +
                        "&daily=temperature_2m_max,temperature_2m_min,uv_index_max,weather_code" +
                        "&timezone=auto&forecast_days=5"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        // Validate JSON before caching
                        JSONObject(body)
                        prefs.edit()
                            .putString(KEY_WEATHER_JSON, body)
                            .putString(KEY_WEATHER_CITY, city)
                            .putLong(KEY_WEATHER_UPDATED_AT, System.currentTimeMillis())
                            .apply()
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }
        readSnapshot()
    }

    fun dispatchMediaKey(keyCode: Int) {
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
            audioManager.dispatchMediaKeyEvent(down)
            audioManager.dispatchMediaKeyEvent(up)
        }
    }

    private data class BatterySnapshot(
        val percent: Int,
        val isCharging: Boolean,
        val source: String,
        val tempC: Float,
        val isPowerSaveMode: Boolean,
        val statusLabel: String,
    )

    private fun readBattery(): BatterySnapshot {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 290) ?: 290
            val tempC = tempTenths / 10f

            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val bmCapacity = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            val pct = when {
                level >= 0 && scale > 0 -> ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
                bmCapacity in 0..100 -> bmCapacity
                else -> 50
            }

            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val source = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                else -> if (isCharging) "Charging" else "Battery"
            }

            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val isPowerSave = pm?.isPowerSaveMode == true

            val chargeTimeMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isCharging) {
                runCatching { bm?.computeChargeTimeRemaining() ?: -1L }.getOrDefault(-1L)
            } else {
                -1L
            }

            val statusLabel = when {
                status == BatteryManager.BATTERY_STATUS_FULL || (isCharging && pct >= 100) ->
                    "Fully charged · $source"
                isCharging && chargeTimeMs > 60_000L -> {
                    val mins = (chargeTimeMs / 60_000L).toInt()
                    if (mins >= 60) "${mins / 60}h ${mins % 60}m to full · $source"
                    else "${mins}m to full · $source"
                }
                isCharging -> "Charging via $source · ${"%.1f".format(tempC)}°C"
                isPowerSave -> "Power Saver · ${"%.1f".format(tempC)}°C"
                else -> "On Battery · ${"%.1f".format(tempC)}°C"
            }

            BatterySnapshot(
                percent = pct,
                isCharging = isCharging,
                source = source,
                tempC = tempC,
                isPowerSaveMode = isPowerSave,
                statusLabel = statusLabel,
            )
        } catch (_: Exception) {
            BatterySnapshot(50, false, "Battery", 29.0f, false, "Battery telemetry ready")
        }
    }

    private data class StorageSnapshot(
        val totalGb: Int,
        val usedGb: Int,
        val freeGb: Int,
        val usedPercent: Int,
    )

    private fun readStorage(): StorageSnapshot {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.totalBytes
            val availBytes = stat.availableBytes
            val bytesPerGb = 1024.0 * 1024.0 * 1024.0
            val totalGb = (totalBytes / bytesPerGb).roundToInt().coerceAtLeast(1)
            val freeGb = (availBytes / bytesPerGb).roundToInt().coerceIn(0, totalGb)
            val usedGb = (totalGb - freeGb).coerceAtLeast(0)
            val pct = ((usedGb.toFloat() / totalGb.coerceAtLeast(1)) * 100f)
                .roundToInt()
                .coerceIn(0, 100)
            StorageSnapshot(totalGb, usedGb, freeGb, pct)
        } catch (_: Exception) {
            StorageSnapshot(64, 32, 32, 50)
        }
    }

    private data class RamSnapshot(
        val totalGb: Float,
        val usedGb: Float,
        val freeGb: Float,
        val usedPercent: Int,
    )

    private fun readRam(): RamSnapshot {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val bytesPerGb = 1024.0 * 1024.0 * 1024.0
            val totalGb = (mi.totalMem / bytesPerGb).toFloat().coerceAtLeast(1f)
            val freeGb = (mi.availMem / bytesPerGb).toFloat().coerceIn(0f, totalGb)
            val usedGb = (totalGb - freeGb).coerceAtLeast(0f)
            val pct = ((usedGb / totalGb) * 100f).roundToInt().coerceIn(0, 100)
            RamSnapshot(totalGb, usedGb, freeGb, pct)
        } catch (_: Exception) {
            RamSnapshot(8f, 4f, 4f, 50)
        }
    }

    private data class AudioSnapshot(
        val isMusicActive: Boolean,
        val volumePercent: Int,
        val outputLabel: String,
    )

    private fun readAudioState(): AudioSnapshot {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val playing = am?.isMusicActive == true
            val vol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 5
            val maxVol = (am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 10).coerceAtLeast(1)
            val pct = ((vol * 100f) / maxVol).roundToInt().coerceIn(0, 100)

            var outputLabel = "Speaker"
            if (am != null) {
                val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                val preferred = outputs.firstOrNull { device ->
                    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        device.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
                if (preferred != null) {
                    val productName = preferred.productName?.toString()?.trim().orEmpty()
                    outputLabel = when {
                        productName.isNotBlank() && !productName.equals("Android", ignoreCase = true) ->
                            productName.take(18)
                        preferred.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            preferred.type == AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth Audio"
                        preferred.type == AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
                        else -> "Wired Audio"
                    }
                }
            }
            AudioSnapshot(playing, pct, outputLabel)
        } catch (_: Exception) {
            AudioSnapshot(false, 60, "Speaker")
        }
    }

    private fun readUpcomingCalendarEvents(): List<DeviceCalendarEvent> {
        if (!hasCalendarPermission()) return emptyList()
        return runCatching {
            val now = System.currentTimeMillis()
            val windowStart = now - 30 * 60 * 1000L // include events currently in progress
            val windowEnd = now + 7L * 24 * 60 * 60 * 1000L
            val projection = arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.ALL_DAY,
            )
            val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            val results = mutableListOf<DeviceCalendarEvent>()
            CalendarContract.Instances.query(
                context.contentResolver,
                projection,
                windowStart,
                windowEnd,
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext()) {
                    val begin = if (beginIdx >= 0) cursor.getLong(beginIdx) else continue
                    val end = if (endIdx >= 0) cursor.getLong(endIdx) else begin + 3600_000L
                    if (end < now) continue

                    val title = (if (titleIdx >= 0) cursor.getString(titleIdx) else null)
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: "Untitled Event"
                    val location = (if (locIdx >= 0) cursor.getString(locIdx) else null)
                        ?.trim()
                        .orEmpty()
                    val allDay = (if (allDayIdx >= 0) cursor.getInt(allDayIdx) else 0) == 1

                    val startLabel = if (allDay) "All day" else timeFmt.format(Date(begin))
                    val durationMins = ((end - begin) / 60_000L).toInt().coerceAtLeast(15)
                    val durationLabel = when {
                        allDay -> "Day"
                        durationMins >= 60 && durationMins % 60 == 0 -> "${durationMins / 60}h"
                        durationMins >= 60 -> "${durationMins / 60}h ${durationMins % 60}m"
                        else -> "${durationMins}m"
                    }
                    val isNow = now in begin..end
                    val cal = Calendar.getInstance().apply { timeInMillis = begin }
                    results.add(
                        DeviceCalendarEvent(
                            title = title,
                            startTimeLabel = startLabel,
                            durationLabel = durationLabel,
                            location = location,
                            isNow = isNow,
                            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                            startMillis = begin,
                        )
                    )
                }
            }
            results.sortedBy { it.startMillis }.take(8)
        }.getOrDefault(emptyList())
    }

    private fun buildCalendarWeekRows(nowCal: Calendar, eventDays: Set<Int>): List<List<CalendarGridDay>> {
        val today = nowCal.get(Calendar.DAY_OF_MONTH)
        val currentMonth = nowCal.get(Calendar.MONTH)
        val startCal = (nowCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, today)
            // Start from Sunday of previous week so today sits comfortably in the middle 3 rows
            add(Calendar.WEEK_OF_YEAR, -1)
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
        }
        return (0 until 3).map {
            (0 until 7).map {
                val dayNum = startCal.get(Calendar.DAY_OF_MONTH)
                val inMonth = startCal.get(Calendar.MONTH) == currentMonth
                val cell = CalendarGridDay(
                    dayNumber = dayNum.toString(),
                    isCurrentMonth = inMonth,
                    isToday = inMonth && dayNum == today,
                    hasEvent = inMonth && eventDays.contains(dayNum),
                )
                startCal.add(Calendar.DAY_OF_MONTH, 1)
                cell
            }
        }
    }

    private fun resolveDeviceCoordinates(): Triple<Double, Double, String> {
        if (hasLocationPermission()) {
            val location = getBestLastKnownLocation()
            if (location != null) {
                val cityName = reverseGeocodeCity(location.latitude, location.longitude)
                    ?: cityFromTimeZone(TimeZone.getDefault().id).third
                return Triple(location.latitude, location.longitude, cityName)
            }
        }
        return cityFromTimeZone(TimeZone.getDefault().id)
    }

    @Suppress("MissingPermission")
    private fun getBestLastKnownLocation(): Location? {
        if (!hasLocationPermission()) return null
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
                add(LocationManager.GPS_PROVIDER)
            }
            providers.mapNotNull { provider ->
                runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            }.maxByOrNull { it.time }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeCity(lat: Double, lon: Double): String? {
        return runCatching {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull() ?: return null
            addr.locality ?: addr.subAdminArea ?: addr.adminArea
        }.getOrNull()
    }

    private fun cityFromTimeZone(zoneId: String): Triple<Double, Double, String> {
        return when {
            zoneId.contains("Los_Angeles", true) || zoneId.contains("Pacific", true) ->
                Triple(37.7749, -122.4194, "San Francisco")
            zoneId.contains("New_York", true) || zoneId.contains("Eastern", true) ->
                Triple(40.7128, -74.0060, "New York")
            zoneId.contains("Chicago", true) || zoneId.contains("Central", true) ->
                Triple(41.8781, -87.6298, "Chicago")
            zoneId.contains("London", true) || zoneId == "GMT" || zoneId == "UTC" ->
                Triple(51.5072, -0.1276, "London")
            zoneId.contains("Seoul", true) ->
                Triple(37.5665, 126.9780, "Seoul")
            zoneId.contains("Tokyo", true) ->
                Triple(35.6762, 139.6503, "Tokyo")
            zoneId.contains("Kolkata", true) || zoneId.contains("Calcutta", true) ->
                Triple(28.6139, 77.2090, "New Delhi")
            zoneId.contains("Paris", true) || zoneId.contains("Berlin", true) ->
                Triple(48.8566, 2.3522, "Paris")
            zoneId.contains("Sydney", true) ->
                Triple(-33.8688, 151.2093, "Sydney")
            zoneId.contains("Singapore", true) ->
                Triple(1.3521, 103.8198, "Singapore")
            zoneId.contains("Dubai", true) ->
                Triple(25.2048, 55.2708, "Dubai")
            else -> Triple(37.7749, -122.4194, zoneId.substringAfterLast('/').replace('_', ' '))
        }
    }

    private data class WeatherSnapshot(
        val loaded: Boolean,
        val city: String,
        val tempC: Int,
        val condition: String,
        val weatherCode: Int,
        val highC: Int,
        val lowC: Int,
        val feelsLikeC: Int,
        val humidityPct: Int,
        val uvIndex: Int,
        val hourly: List<HourlyWeatherPoint>,
        val daily: List<DailyWeatherPoint>,
    )

    private fun readCachedWeather(): WeatherSnapshot {
        val prefs = context.getSharedPreferences(WEATHER_CACHE_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_WEATHER_JSON, null)
        val fallbackCity = cityFromTimeZone(TimeZone.getDefault().id).third
        val city = prefs.getString(KEY_WEATHER_CITY, null) ?: fallbackCity
        if (raw == null) {
            return WeatherSnapshot(
                loaded = false,
                city = city,
                tempC = 18,
                condition = "Syncing weather...",
                weatherCode = 1,
                highC = 21,
                lowC = 13,
                feelsLikeC = 18,
                humidityPct = 52,
                uvIndex = 2,
                hourly = emptyList(),
                daily = emptyList(),
            )
        }
        return runCatching {
            val root = JSONObject(raw)
            val current = root.getJSONObject("current")
            val tempC = current.optDouble("temperature_2m", 18.0).roundToInt()
            val feelsC = current.optDouble("apparent_temperature", tempC.toDouble()).roundToInt()
            val humidity = current.optDouble("relative_humidity_2m", 50.0).roundToInt()
            val wmo = current.optInt("weather_code", 1)

            val dailyObj = root.optJSONObject("daily")
            val dailyList = mutableListOf<DailyWeatherPoint>()
            var highC = tempC + 3
            var lowC = tempC - 4
            var uvIndex = 2
            if (dailyObj != null) {
                val dates = dailyObj.optJSONArray("time") ?: JSONArray()
                val maxArr = dailyObj.optJSONArray("temperature_2m_max") ?: JSONArray()
                val minArr = dailyObj.optJSONArray("temperature_2m_min") ?: JSONArray()
                val uvArr = dailyObj.optJSONArray("uv_index_max") ?: JSONArray()
                val codeArr = dailyObj.optJSONArray("weather_code") ?: JSONArray()

                if (maxArr.length() > 0) highC = maxArr.optDouble(0, highC.toDouble()).roundToInt()
                if (minArr.length() > 0) lowC = minArr.optDouble(0, lowC.toDouble()).roundToInt()
                if (uvArr.length() > 0) uvIndex = uvArr.optDouble(0, 2.0).roundToInt()

                val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val outFmt = SimpleDateFormat("EEE", Locale.getDefault())
                for (i in 0 until minOf(dates.length(), 5)) {
                    val dStr = dates.optString(i)
                    val label = runCatching {
                        val dt = inFmt.parse(dStr)
                        if (dt != null) outFmt.format(dt) else dStr.takeLast(2)
                    }.getOrDefault(dStr.takeLast(2))
                    dailyList.add(
                        DailyWeatherPoint(
                            dayLabel = label,
                            highC = maxArr.optDouble(i, highC.toDouble()).roundToInt(),
                            lowC = minArr.optDouble(i, lowC.toDouble()).roundToInt(),
                            weatherCode = codeArr.optInt(i, wmo),
                        )
                    )
                }
            }

            val hourlyObj = root.optJSONObject("hourly")
            val hourlyList = mutableListOf<HourlyWeatherPoint>()
            if (hourlyObj != null) {
                val times = hourlyObj.optJSONArray("time") ?: JSONArray()
                val temps = hourlyObj.optJSONArray("temperature_2m") ?: JSONArray()
                val codes = hourlyObj.optJSONArray("weather_code") ?: JSONArray()
                val currentHourPrefix = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).format(Date())
                var startIdx = 0
                for (i in 0 until times.length()) {
                    if (times.optString(i).startsWith(currentHourPrefix)) {
                        startIdx = i
                        break
                    }
                }
                val inHourFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
                val outHourFmt = SimpleDateFormat("h a", Locale.getDefault())
                for (offset in 0 until 6) {
                    val idx = startIdx + offset
                    if (idx >= times.length() || idx >= temps.length()) break
                    val label = if (offset == 0) {
                        "Now"
                    } else {
                        runCatching {
                            val dt = inHourFmt.parse(times.optString(idx))
                            if (dt != null) outHourFmt.format(dt) else "+${offset}h"
                        }.getOrDefault("+${offset}h")
                    }
                    val hc = codes.optInt(idx, wmo)
                    hourlyList.add(
                        HourlyWeatherPoint(
                            timeLabel = label,
                            tempC = temps.optDouble(idx, tempC.toDouble()).roundToInt(),
                            weatherCode = hc,
                            condition = describeWmoCode(hc),
                        )
                    )
                }
            }

            WeatherSnapshot(
                loaded = true,
                city = city,
                tempC = tempC,
                condition = describeWmoCode(wmo),
                weatherCode = wmo,
                highC = highC,
                lowC = lowC,
                feelsLikeC = feelsC,
                humidityPct = humidity,
                uvIndex = uvIndex,
                hourly = hourlyList,
                daily = dailyList,
            )
        }.getOrDefault(
            WeatherSnapshot(
                loaded = false,
                city = city,
                tempC = 18,
                condition = "Syncing weather...",
                weatherCode = 1,
                highC = 21,
                lowC = 13,
                feelsLikeC = 18,
                humidityPct = 52,
                uvIndex = 2,
                hourly = emptyList(),
                daily = emptyList(),
            )
        )
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1 -> "Mostly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }

    private fun buildWorldClocks(): List<WorldClockCity> {
        val localTz = TimeZone.getDefault()
        val localCityName = cityFromTimeZone(localTz.id).third
        val localCode = localCityName.uppercase(Locale.ENGLISH).replace(" ", "").take(5)

        val candidates = listOf(
            Triple(localCode, localCityName, localTz.id),
            Triple("LONDON", "London", "Europe/London"),
            Triple("NYC", "New York", "America/New_York"),
            Triple("TOKYO", "Tokyo", "Asia/Tokyo"),
            Triple("SEOUL", "Seoul", "Asia/Seoul"),
        )
        val distinct = candidates.distinctBy { it.third }.take(4)
        val now = Date()
        return distinct.map { (code, name, zoneId) ->
            val tz = TimeZone.getTimeZone(zoneId)
            val formatter = SimpleDateFormat("HH:mm", Locale.ENGLISH).apply { timeZone = tz }
            val cal = Calendar.getInstance(tz).apply { time = now }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val offsetMinutes = tz.getOffset(now.time) / (1000 * 60)
            val offsetHours = offsetMinutes / 60
            val remMins = kotlin.math.abs(offsetMinutes % 60)
            val offsetStr = when {
                offsetMinutes == 0 -> "GMT"
                remMins != 0 -> "${if (offsetMinutes > 0) "+" else "-"}${kotlin.math.abs(offsetHours)}:${remMins.toString().padStart(2, '0')}"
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
                timeZoneId = zoneId,
            )
        }
    }
}
