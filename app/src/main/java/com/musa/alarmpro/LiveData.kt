package com.musa.alarmpro

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.icu.util.IslamicCalendar
import android.location.LocationManager
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.concurrent.thread

data class WeatherInfo(val kind: WeatherKind, val tempC: Double, val code: Int, val updatedAt: Long) {
    fun summary(): String = "${kind.label} • ${tempC.toInt()}°"
}

object LiveData {
    // موقع افتراضي: الرياض، ويُستبدل بالموقع التقريبي أو اليدوي
    fun coords(ctx: Context): Pair<Double, Double> {
        val manualLat = Store.str(ctx, "manual_lat").toDoubleOrNull()
        val manualLon = Store.str(ctx, "manual_lon").toDoubleOrNull()
        if (manualLat != null && manualLon != null) return manualLat to manualLon
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            try {
                val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val loc = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER).firstNotNullOfOrNull { p ->
                    runCatching { lm.getLastKnownLocation(p) }.getOrNull()
                }
                if (loc != null) {
                    Store.setStr(ctx, "last_lat", loc.latitude.toString())
                    Store.setStr(ctx, "last_lon", loc.longitude.toString())
                    return loc.latitude to loc.longitude
                }
            } catch (_: Exception) {}
        }
        val la = Store.str(ctx, "last_lat").toDoubleOrNull() ?: 24.7136
        val lo = Store.str(ctx, "last_lon").toDoubleOrNull() ?: 46.6753
        return la to lo
    }

    fun cachedWeather(ctx: Context): WeatherInfo? {
        val raw = Store.str(ctx, "weather_cache")
        if (raw.isEmpty()) return null
        return runCatching {
            val o = JSONObject(raw)
            WeatherInfo(WeatherKind.valueOf(o.getString("kind")), o.getDouble("temp"),
                o.getInt("code"), o.getLong("at"))
        }.getOrNull()
    }

    /** Open-Meteo: طقس حالي بلا مفتاح. عند الفشل يبقى المخزّن. */
    fun refreshWeather(ctx: Context, onDone: (WeatherInfo?) -> Unit = {}) {
        thread(isDaemon = true) {
            val result = runCatching {
                val (lat, lon) = coords(ctx)
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code,visibility&timezone=auto"
                val text = httpGet(url)
                val cur = JSONObject(text).getJSONObject("current")
                val code = cur.getInt("weather_code")
                val visibility = cur.optDouble("visibility", 10000.0)
                val kind = when {
                    code in 51..67 || code in 80..82 || code in 95..99 -> WeatherKind.RAIN
                    visibility < 2000 -> WeatherKind.DUST
                    code == 0 || code == 1 -> WeatherKind.CLEAR
                    else -> WeatherKind.CLOUDY
                }
                WeatherInfo(kind, cur.getDouble("temperature_2m"), code, System.currentTimeMillis())
            }.getOrNull()
            if (result != null) {
                Store.setStr(ctx, "weather_cache", JSONObject()
                    .put("kind", result.kind.name).put("temp", result.tempC)
                    .put("code", result.code).put("at", result.updatedAt).toString())
            }
            val out = result ?: cachedWeather(ctx)
            android.os.Handler(android.os.Looper.getMainLooper()).post { onDone(out) }
        }
    }

    fun hijriToday(): String = runCatching {
        val cal = IslamicCalendar()
        val months = arrayOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
        "${cal.get(Calendar.DAY_OF_MONTH)} ${months[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}هـ"
    }.getOrDefault("")

    fun isFriday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY

    internal fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000; conn.readTimeout = 8000
        conn.setRequestProperty("User-Agent", "MusaAlarmPro/1.0")
        return conn.inputStream.bufferedReader().use { it.readText() }
    }
}

/** مواقيت الصلاة من Aladhan (بلا مفتاح) مع تخزين يومي وإعادة جدولة. */
object PrayerTimes {
    val names = listOf("Fajr" to "الفجر", "Dhuhr" to "الظهر", "Asr" to "العصر",
        "Maghrib" to "المغرب", "Isha" to "العشاء")
    fun label(key: String) = names.firstOrNull { it.first == key }?.second ?: key

    private fun cacheKey(dayOffset: Int): String {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
        return "prayer_" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    fun cachedDay(ctx: Context, dayOffset: Int): Map<String, Long> {
        val raw = Store.str(ctx, cacheKey(dayOffset))
        if (raw.isEmpty()) return emptyMap()
        return runCatching {
            val o = JSONObject(raw); val map = mutableMapOf<String, Long>()
            names.forEach { (k, _) -> if (o.has(k)) map[k] = o.getLong(k) }
            map
        }.getOrDefault(emptyMap())
    }

    /** يحتاج Context للكاش؛ يُستدعى من AlarmItem عبر آخر سياق معروف. */
    @Volatile var appContext: Context? = null
    fun cachedTrigger(prayer: String, offsetMin: Int, from: Long): Long {
        val ctx = appContext ?: return 0
        for (d in 0..2) {
            val t = cachedDay(ctx, d)[prayer] ?: continue
            val trigger = t + offsetMin * 60000L
            if (trigger > from) return trigger
        }
        return 0
    }

    @Volatile private var refreshing = false
    fun refresh(ctx: Context, onDone: () -> Unit = {}) {
        appContext = ctx.applicationContext
        if (refreshing) { onDone(); return }
        refreshing = true
        thread(isDaemon = true) {
            val (lat, lon) = LiveData.coords(ctx)
            val method = Store.int(ctx, "prayer_method", 4) // أم القرى افتراضيًا
            for (d in 0..2) {
                runCatching {
                    val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, d) }
                    val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(c.time)
                    val url = "https://api.aladhan.com/v1/timings/$date?latitude=$lat&longitude=$lon&method=$method"
                    val timings = JSONObject(LiveData.httpGet(url))
                        .getJSONObject("data").getJSONObject("timings")
                    val out = JSONObject()
                    names.forEach { (k, _) ->
                        val hm = timings.getString(k).substring(0, 5).split(":")
                        val cal = Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, d)
                            set(Calendar.HOUR_OF_DAY, hm[0].toInt()); set(Calendar.MINUTE, hm[1].toInt())
                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }
                        out.put(k, cal.timeInMillis)
                    }
                    Store.setStr(ctx, cacheKey(d), out.toString())
                }
            }
            refreshing = false
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                // جدولة مباشرة بلا rescheduleAll حتى لا تدور حلقة تحديث
                Store.loadAlarms(ctx).filter { it.enabled }.forEach { Scheduler.schedule(ctx, it) }
                onDone()
            }
        }
    }
}
