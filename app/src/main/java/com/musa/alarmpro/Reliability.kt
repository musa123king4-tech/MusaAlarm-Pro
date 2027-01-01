package com.musa.alarmpro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** سجل أحداث المنبه: رنين/غفوة/صحوة/فائت — آخر 60 حدثًا، لتشخيص أي مشكلة بسرعة. */
object EventLog {
    private const val KEY = "event_log"
    fun add(ctx: Context, text: String) {
        try {
            val arr = JSONArray(Store.str(ctx, KEY, "[]"))
            arr.put(JSONObject().put("t", System.currentTimeMillis()).put("x", text))
            while (arr.length() > 60) arr.remove(0)
            Store.setStr(ctx, KEY, arr.toString())
        } catch (_: Exception) {}
    }
    fun entries(ctx: Context): List<Pair<Long, String>> = try {
        val arr = JSONArray(Store.str(ctx, KEY, "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it); o.optLong("t") to o.optString("x")
        }.reversed()
    } catch (_: Exception) { emptyList() }
    fun clear(ctx: Context) = Store.setStr(ctx, KEY, "[]")
    fun fmt(t: Long): String =
        SimpleDateFormat("EEE d/M h:mm a", Locale("ar")).format(Date(t))
}

/**
 * كشف المنبه الفائت: عند الجدولة نحفظ وقت الرنين المتوقع، وعند الرنين نمسحه.
 * إن مرّ الوقت المتوقع بأكثر من دقيقتين دون رنين (جوال مطفأ/مقيد)، ننبّه عند
 * الإقلاع أو فتح التطبيق ونوثّقه في السجل بدل أن يضيع بصمت.
 */
object MissedCheck {
    private fun key(id: Long) = "expected_$id"
    fun markScheduled(ctx: Context, id: Long, trigger: Long) =
        Store.setStr(ctx, key(id), trigger.toString())
    fun markFired(ctx: Context, id: Long) = Store.setStr(ctx, key(id), "")
    fun check(ctx: Context) {
        try {
            val now = System.currentTimeMillis()
            Store.loadAlarms(ctx).forEach { a ->
                val exp = Store.str(ctx, key(a.id)).toLongOrNull() ?: return@forEach
                if (exp in 1 until now - 120_000) {
                    Store.setStr(ctx, key(a.id), "")
                    val whenTxt = EventLog.fmt(exp)
                    EventLog.add(ctx, "فات منبه «${a.label}» كان $whenTxt")
                    Notify.info(ctx, "فاتك منبه «${a.label}»",
                        "كان المفروض يرن $whenTxt — يمكن الجوال كان مطفأ أو مقيدًا. أعدنا جدولته.", 5006)
                    if (a.enabled) Scheduler.schedule(ctx, a)
                }
            }
        } catch (e: Exception) { Stability.record(ctx, "كشف الفائت", e) }
    }
}

/**
 * نسخة احتياطية كاملة لملف: كل الإعدادات والمنبهات والمهام والأذكار وإحصاءات
 * الرفيق، عدا مفتاح Gemini المشفر (يبقى على الجهاز ولا يخرج أبدًا).
 */
object FullBackup {
    private val EXCLUDE = setOf("cloud_ai_key_enc")
    fun export(ctx: Context): String {
        val prefs = ctx.getSharedPreferences("musa_alarm", Context.MODE_PRIVATE)
        val all = JSONObject()
        prefs.all.forEach { (k, v) ->
            if (k in EXCLUDE || k.startsWith("expected_")) return@forEach
            when (v) {
                is String -> all.put(k, JSONObject().put("t", "s").put("v", v))
                is Int -> all.put(k, JSONObject().put("t", "i").put("v", v))
                is Long -> all.put(k, JSONObject().put("t", "l").put("v", v))
                is Boolean -> all.put(k, JSONObject().put("t", "b").put("v", v))
                is Float -> all.put(k, JSONObject().put("t", "f").put("v", v.toDouble()))
            }
        }
        return JSONObject()
            .put("app", "MusaAlarmPro").put("backupVersion", 2)
            .put("exportedAt", System.currentTimeMillis())
            .put("prefs", all).toString(2)
    }
    /** يعيد عدد المفاتيح المستعادة، ويرمي استثناء عند ملف غير صالح. */
    fun import(ctx: Context, raw: String): Int {
        val o = JSONObject(raw)
        require(o.optString("app") == "MusaAlarmPro") { "مو ملف نسخة منبه موسى" }
        // توافق مع النسخة القديمة (منبهات فقط)
        if (!o.has("prefs")) return Store.importJson(ctx, raw)
        val all = o.getJSONObject("prefs")
        val prefs = ctx.getSharedPreferences("musa_alarm", Context.MODE_PRIVATE)
        val ed = prefs.edit()
        var n = 0
        all.keys().forEach { k ->
            if (k in EXCLUDE) return@forEach
            val e = all.getJSONObject(k)
            when (e.optString("t")) {
                "s" -> ed.putString(k, e.optString("v"))
                "i" -> ed.putInt(k, e.optInt("v"))
                "l" -> ed.putLong(k, e.optLong("v"))
                "b" -> ed.putBoolean(k, e.optBoolean("v"))
                "f" -> ed.putFloat(k, e.optDouble("v").toFloat())
                else -> return@forEach
            }
            n++
        }
        ed.apply()
        return n
    }
}
