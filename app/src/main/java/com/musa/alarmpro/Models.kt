package com.musa.alarmpro

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class TaskType(val label: String, val icon: String) {
    NONE("بدون مهمة",""), MATH("مسائل رياضية",""), PHRASE("كتابة عبارة",""),
    SHAKE("هزّ الجوال",""), MEMORY("ذاكرة ألوان/أرقام",""), STEPS("تحدي المشي",""), QR("مسح QR/باركود","")
}
enum class TorchMode(val label: String) { OFF("مطفأ"), ON("مشغّل ثابت"), STROBE("وميض سريع"), PULSE("نبض هادئ"), SOS("إشارة SOS"), MUSIC("يومض مع النغمة") }
enum class VibratePattern(val label: String) { OFF("بدون اهتزاز"), GENTLE("خفيف"), HEART("نبض قلب"), STRONG("قوي"), SOS("SOS"), WAVE("موجة متصاعدة") }
/** تسجيلات حقيقية مرخصة تُجلب وقت البناء إلى res/raw (المصادر في README). لا موسيقى مولّدة. */
enum class Melody(val label: String, val category: String, val rawName: String, val source: String) {
    ADHAN("الأذان","إسلامية","adhan","Beautiful adhan — CC0"),
    BELL("جرس قوي","عادية","bell","Schruns-Kirchenglocken — CC0"),
    WHISTLE("صافرة حكم","عادية","whistle","SpliceSound — CC0"),
    ROOSTER("صياح ديك","عادية","rooster","Medium rooster crowing — ملكية عامة"),
    ALARM("إنذار قوي","عادية","alarm","Alarm or siren — ملكية عامة"),
    BIRDS("عصافير الغابة","طبيعة","birds","Forest ambience — ملكية عامة"),
    RAIN("مطر ورعد","طبيعة","rain","Rain thunder and birds — ملكية عامة"),
    SEA("أمواج البحر","طبيعة","sea","On a pebble beach — ملكية عامة"),
    SYSTEM("نغمة النظام","خاصة","","نغمة جهازك"),
    CUSTOM("صوتي الخاص","خاصة","","تسجيلك أو ملفك"),
    DEVICE("نغمات الجهاز","خاصة","","من جهازك — يُحفظ الرابط فقط");
    companion object {
        fun fromStored(name: String): Melody = when (name) {
            "SUNRISE","LEGEND","NEON","DEEP","PARTY","CLASSIC" -> BELL
            else -> runCatching { valueOf(name) }.getOrDefault(BELL)
        }
    }
}
enum class BgStyle(val label: String) {
    STARS("نجوم"), WAVES("موجات"), BUBBLES("فقاعات"), HEARTS("قلوب"),
    RAIN("مطر"), SNOW("ثلج"), ORBITS("مدارات"), CONFETTI("قصاصات"), AURORA("شفق"),
    GALAXY("مجرة"), CLOUDS("غيوم"), GRID("شبكة نيون"), NONE("بدون حركة")
}
enum class ClockStyle(val label: String) { DIGITAL("رقمية"), ANALOG("عقارب"), BOTH("رقمية + عقارب"), WORDS("بالكلمات") }

data class AlarmTheme(
    val id: String, val name: String, val bg1: Int, val bg2: Int,
    val accent: Int, val accent2: Int, val text: Int, val card: Int
)
object Themes {
    val all = listOf(
        AlarmTheme("blacknight","الليل الأسود ", Color.parseColor("#05070F"), Color.parseColor("#101736"), Color.parseColor("#7C4DFF"), Color.parseColor("#00E5FF"), Color.WHITE, Color.parseColor("#161D3D")),
        AlarmTheme("aurora","الشفق القطبي ", Color.parseColor("#02141F"), Color.parseColor("#07332E"), Color.parseColor("#00E5A0"), Color.parseColor("#7C4DFF"), Color.WHITE, Color.parseColor("#0B2E33")),
        AlarmTheme("neon","نيون المدينة ", Color.parseColor("#0D0221"), Color.parseColor("#2A0A4A"), Color.parseColor("#FF2E97"), Color.parseColor("#00E5FF"), Color.WHITE, Color.parseColor("#1E0B3D")),
        AlarmTheme("sunset","غروب خرافي ", Color.parseColor("#1A0533"), Color.parseColor("#5C164E"), Color.parseColor("#FF7B54"), Color.parseColor("#FFD54F"), Color.WHITE, Color.parseColor("#33103F")),
        AlarmTheme("ocean","أعماق المحيط ", Color.parseColor("#001B2E"), Color.parseColor("#003D5C"), Color.parseColor("#00B4D8"), Color.parseColor("#90E0EF"), Color.WHITE, Color.parseColor("#06314A")),
        AlarmTheme("rose","وردي حالم ", Color.parseColor("#2B0A1E"), Color.parseColor("#571C3F"), Color.parseColor("#FF6FA5"), Color.parseColor("#FFC2D4"), Color.WHITE, Color.parseColor("#3D1430")),
        AlarmTheme("gold","ذهبي ملكي ", Color.parseColor("#141003"), Color.parseColor("#33270A"), Color.parseColor("#FFC400"), Color.parseColor("#FFE082"), Color.WHITE, Color.parseColor("#2A2008")),
        AlarmTheme("forest","غابة زمردية ", Color.parseColor("#03140B"), Color.parseColor("#0B3320"), Color.parseColor("#2ECC71"), Color.parseColor("#A9DFBF"), Color.WHITE, Color.parseColor("#0E2A1A")),
        AlarmTheme("lava","بركان ", Color.parseColor("#170404"), Color.parseColor("#3D0C02"), Color.parseColor("#FF5722"), Color.parseColor("#FFAB40"), Color.WHITE, Color.parseColor("#2E0D08")),
        AlarmTheme("ice","جليد قطبي ", Color.parseColor("#06121F"), Color.parseColor("#12314F"), Color.parseColor("#81D4FA"), Color.parseColor("#E1F5FE"), Color.WHITE, Color.parseColor("#10293F")),
        AlarmTheme("day","نهاري أبيض ", Color.parseColor("#F4F7FF"), Color.parseColor("#DCE9FF"), Color.parseColor("#5B5BD6"), Color.parseColor("#FF7B54"), Color.parseColor("#141A2E"), Color.WHITE),
        AlarmTheme("candy","حلوى ", Color.parseColor("#FFF0F6"), Color.parseColor("#FFE3F1"), Color.parseColor("#E91E63"), Color.parseColor("#9C27B0"), Color.parseColor("#33102A"), Color.WHITE),
        AlarmTheme("royal","ملكي بنفسجي", Color.parseColor("#120826"), Color.parseColor("#2E1065"), Color.parseColor("#A78BFA"), Color.parseColor("#F59E0B"), Color.WHITE, Color.parseColor("#1E1040")),
        AlarmTheme("mint","نعناع صباحي", Color.parseColor("#E6FFF5"), Color.parseColor("#C8F7E3"), Color.parseColor("#059669"), Color.parseColor("#0EA5E9"), Color.parseColor("#06392B"), Color.WHITE),
        AlarmTheme("desert","رمال الصحراء", Color.parseColor("#2A1808"), Color.parseColor("#5C3A17"), Color.parseColor("#F59E0B"), Color.parseColor("#FDE68A"), Color.WHITE, Color.parseColor("#3D2610")),
        AlarmTheme("galaxy","مجرة بعيدة", Color.parseColor("#030014"), Color.parseColor("#1B0B3B"), Color.parseColor("#818CF8"), Color.parseColor("#F472B6"), Color.WHITE, Color.parseColor("#120A2E")),
        AlarmTheme("coffee","قهوة دافئة", Color.parseColor("#1C1008"), Color.parseColor("#3B2414"), Color.parseColor("#D97706"), Color.parseColor("#FCD34D"), Color.WHITE, Color.parseColor("#2A1A0E")),
        AlarmTheme("skyday","سماء النهار", Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD"), Color.parseColor("#0284C7"), Color.parseColor("#F59E0B"), Color.parseColor("#0C2D48"), Color.WHITE)
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[0]
}

data class AlarmItem(
    var id: Long = System.currentTimeMillis(),
    var hour: Int = 7, var minute: Int = 0,
    var label: String = "استيقظ يا بطل",
    var enabled: Boolean = true,
    var daysMask: Int = 0,               // bit0=الأحد .. bit6=السبت, 0=مرة واحدة
    var oneShotDay: Long = 0,            // epoch day لمرة واحدة بتاريخ، 0=أقرب وقت
    var snoozeMin: Int = 5, var snoozeMax: Int = 3,
    var snoozeUsed: Int = 0,
    var volume: Int = 90, var rampSec: Int = 30,
    var vibrate: VibratePattern = VibratePattern.HEART,
    var torch: TorchMode = TorchMode.PULSE,
    var task: TaskType = TaskType.MATH, var taskLevel: Int = 2, var taskCount: Int = 3,
    var phrase: String = "أنا صاحي ونشيط",
    var shakeCount: Int = 20, var stepsGoal: Int = 30,
    var melody: Melody = Melody.BELL,
    var autoStopMin: Int = 10,
    var preAlertMin: Int = 0,            // تنبيه كشاف/اهتزاز قبل المنبه
    var sunriseMin: Int = 0,             // شروق تدريجي بإضاءة الشاشة عند الرنين
    var tts: Boolean = false,
    var themeId: String = "",            // فارغ = ثيم التطبيق
    var icon: String = "alarm",
    var note: String = "",
    var qrCode: String = "",              // رمز QR/باركود مسجل مسبقًا
    var wakeCheckMin: Int = 0,            // تأكيد الصحوة بعد الإيقاف، 0=مطفأ
    var wheel: Boolean = false,           // عجلة الحظ تختار مهمة عشوائية
    var customAudioUri: String = "",      // صوت مسجل/مختار كنغمة
    var deviceRingtoneUri: String = "",   // URI نغمة جهاز مختارة (لا يُنسخ ملفها)
    var deviceRingtoneTitle: String = "",
    var prayerName: String = "",          // Fajr/Dhuhr/Asr/Maghrib/Isha أو فارغ
    var prayerOffsetMin: Int = 0,         // قبل سالب/بعد موجب
    var adhkarMode: String = "",          // morning/evening أو فارغ
    var bgChoice: String = "app",         // app/weather/theme/custom — خلفية شاشة الرنين
    var bgCustomUri: String = "",         // صورة من جوال المستخدم لخلفية الرنين
    // مهام ما بعد الصحوه الخاصة بهذا المنبه (غير مهمة الإيقاف): default=القائمة
    // الافتراضية العامة، own=مهام هذا المنبه وحده، off=بدون مهام
    var wakeTasksMode: String = "default",
    var wakeTasks: List<WakeTasks.Task> = emptyList()
) {
    fun timeText(): String {
        val h12 = when { hour == 0 -> 12; hour > 12 -> hour - 12; else -> hour }
        val suffix = if (hour < 12) "ص" else "م"
        return String.format("%d:%02d %s", h12, minute, suffix)
    }
    fun daysText(): String {
        if (daysMask == 0) return if (oneShotDay > 0) "مرة واحدة بتاريخ" else "مرة واحدة"
        if (daysMask == 0b1111111) return "كل يوم"
        if (daysMask == 0b0111110) return "أيام الأسبوع" // اثنين..جمعة تقريبًا
        val names = arrayOf("أحد","اثنين","ثلاثاء","أربعاء","خميس","جمعة","سبت")
        return (0..6).filter { daysMask and (1 shl it) != 0 }.joinToString("،") { names[it] }
    }
    /** أقرب وقت رنين بعد [from] أو 0 إن لم يوجد. */
    fun nextTrigger(from: Long = System.currentTimeMillis()): Long {
        if (!enabled) return 0
        if (prayerName.isNotEmpty()) {
            val t = PrayerTimes.cachedTrigger(prayerName, prayerOffsetMin, from)
            if (t > 0) {
                if (oneShotDay > 0 && t / 86400000L != oneShotDay) return 0
                return t
            }
            if (oneShotDay > 0) return 0
        }
        val cal = Calendar.getInstance().apply {
            timeInMillis = from; set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
        }
        if (oneShotDay > 0 && daysMask == 0) {
            // epoch day محسوب UTC، نعيد ضبط التاريخ المحلي
            val local = Calendar.getInstance().apply {
                timeInMillis = oneShotDay * 86400000L
                val y = get(Calendar.YEAR); val m = get(Calendar.MONTH); val d = get(Calendar.DAY_OF_MONTH)
                clear(); set(y, m, d, hour, minute, 0)
            }
            return if (local.timeInMillis > from) local.timeInMillis else 0
        }
        for (add in 0..7) {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, add)
            if (c.timeInMillis <= from) continue
            if (daysMask == 0) return c.timeInMillis
            val dow = c.get(Calendar.DAY_OF_WEEK) - 1 // 0=أحد
            if (daysMask and (1 shl dow) != 0) return c.timeInMillis
        }
        return 0
    }
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("hour", hour); put("minute", minute); put("label", label)
        put("enabled", enabled); put("daysMask", daysMask); put("oneShotDay", oneShotDay)
        put("snoozeMin", snoozeMin); put("snoozeMax", snoozeMax); put("snoozeUsed", snoozeUsed)
        put("volume", volume); put("rampSec", rampSec); put("vibrate", vibrate.name)
        put("torch", torch.name); put("task", task.name); put("taskLevel", taskLevel)
        put("taskCount", taskCount); put("phrase", phrase); put("shakeCount", shakeCount)
        put("stepsGoal", stepsGoal); put("melody", melody.name); put("autoStopMin", autoStopMin)
        put("preAlertMin", preAlertMin); put("sunriseMin", sunriseMin); put("tts", tts)
        put("themeId", themeId); put("icon", icon); put("note", note)
        put("qrCode", qrCode); put("wakeCheckMin", wakeCheckMin); put("wheel", wheel); put("customAudioUri", customAudioUri)
        put("deviceRingtoneUri", deviceRingtoneUri); put("deviceRingtoneTitle", deviceRingtoneTitle)
        put("prayerName", prayerName); put("prayerOffsetMin", prayerOffsetMin); put("adhkarMode", adhkarMode)
        put("bgChoice", bgChoice); put("bgCustomUri", bgCustomUri)
        put("wakeTasksMode", wakeTasksMode)
        put("wakeTasks", WakeTasks.tasksToJson(wakeTasks))
    }
    companion object {
        fun fromJson(o: JSONObject): AlarmItem = AlarmItem().apply {
            id = o.optLong("id", System.currentTimeMillis()); hour = o.optInt("hour", 7)
            minute = o.optInt("minute", 0); label = o.optString("label","منبه")
            enabled = o.optBoolean("enabled", true); daysMask = o.optInt("daysMask", 0)
            oneShotDay = o.optLong("oneShotDay", 0); snoozeMin = o.optInt("snoozeMin", 5)
            snoozeMax = o.optInt("snoozeMax", 3); snoozeUsed = o.optInt("snoozeUsed", 0)
            volume = o.optInt("volume", 90); rampSec = o.optInt("rampSec", 30)
            vibrate = runCatching { VibratePattern.valueOf(o.optString("vibrate")) }.getOrDefault(VibratePattern.HEART)
            torch = runCatching { TorchMode.valueOf(o.optString("torch")) }.getOrDefault(TorchMode.PULSE)
            task = runCatching { TaskType.valueOf(o.optString("task")) }.getOrDefault(TaskType.MATH)
            taskLevel = o.optInt("taskLevel", 2); taskCount = o.optInt("taskCount", 3)
            phrase = o.optString("phrase","أنا صاحي ونشيط"); shakeCount = o.optInt("shakeCount", 20)
            stepsGoal = o.optInt("stepsGoal", 20)
            melody = Melody.fromStored(o.optString("melody"))
            autoStopMin = o.optInt("autoStopMin", 10); preAlertMin = o.optInt("preAlertMin", 0)
            sunriseMin = o.optInt("sunriseMin", 0); tts = o.optBoolean("tts", false)
            themeId = o.optString("themeId",""); icon = o.optString("icon","alarm"); note = o.optString("note","")
            qrCode = o.optString("qrCode",""); wakeCheckMin = o.optInt("wakeCheckMin", 0)
            wheel = o.optBoolean("wheel", false); customAudioUri = o.optString("customAudioUri","")
            deviceRingtoneUri = o.optString("deviceRingtoneUri",""); deviceRingtoneTitle = o.optString("deviceRingtoneTitle","")
            prayerName = o.optString("prayerName",""); prayerOffsetMin = o.optInt("prayerOffsetMin", 0)
            adhkarMode = o.optString("adhkarMode","")
            bgChoice = o.optString("bgChoice","app"); bgCustomUri = o.optString("bgCustomUri","")
            wakeTasksMode = o.optString("wakeTasksMode","default")
                .takeIf { it in listOf("default","own","off") } ?: "default"
            wakeTasks = WakeTasks.parseTasks(o.optJSONArray("wakeTasks"))
        }
    }
}

object Store {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("musa_alarm", Context.MODE_PRIVATE)
    fun loadAlarms(ctx: Context): MutableList<AlarmItem> {
        val raw = prefs(ctx).getString("alarms", null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { AlarmItem.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) { mutableListOf() }
    }
    fun saveAlarms(ctx: Context, list: List<AlarmItem>) {
        val arr = JSONArray(); list.forEach { arr.put(it.toJson()) }
        prefs(ctx).edit().putString("alarms", arr.toString()).apply()
    }
    fun get(ctx: Context, id: Long) = loadAlarms(ctx).firstOrNull { it.id == id }
    fun upsert(ctx: Context, alarm: AlarmItem) {
        val list = loadAlarms(ctx)
        val i = list.indexOfFirst { it.id == alarm.id }
        if (i >= 0) list[i] = alarm else list.add(alarm)
        saveAlarms(ctx, list)
    }
    fun delete(ctx: Context, id: Long) = saveAlarms(ctx, loadAlarms(ctx).filter { it.id != id })

    // إعدادات عامة
    fun themeId(ctx: Context) = prefs(ctx).getString("theme","blacknight") ?:"blacknight"
    fun setTheme(ctx: Context, id: String) = prefs(ctx).edit().putString("theme", id).apply()
    fun customAccent(ctx: Context) = prefs(ctx).getInt("custom_accent", 0)
    fun setCustomAccent(ctx: Context, c: Int) = prefs(ctx).edit().putInt("custom_accent", c).apply()
    fun bgStyle(ctx: Context) = runCatching { BgStyle.valueOf(prefs(ctx).getString("bg","STARS")!!) }.getOrDefault(BgStyle.STARS)
    fun setBg(ctx: Context, s: BgStyle) = prefs(ctx).edit().putString("bg", s.name).apply()
    fun clockStyle(ctx: Context) = runCatching { ClockStyle.valueOf(prefs(ctx).getString("clock","DIGITAL")!!) }.getOrDefault(ClockStyle.DIGITAL)
    fun setClock(ctx: Context, s: ClockStyle) = prefs(ctx).edit().putString("clock", s.name).apply()
    fun bool(ctx: Context, k: String, def: Boolean) = prefs(ctx).getBoolean(k, def)
    fun setBool(ctx: Context, k: String, v: Boolean) = prefs(ctx).edit().putBoolean(k, v).apply()
    fun int(ctx: Context, k: String, def: Int) = prefs(ctx).getInt(k, def)
    /** عتمة البطاقات: الافتراضي 80، وترحيل لمرة واحدة يرفع القيم القديمة الشفافة جدًا. */
    fun cardAlpha(ctx: Context): Int {
        if (!bool(ctx, "card_alpha_v2", false)) {
            setBool(ctx, "card_alpha_v2", true)
            if (int(ctx, "card_alpha", 80) < 55) setInt(ctx, "card_alpha", 80)
        }
        return int(ctx, "card_alpha", 80).coerceIn(40, 95)
    }
    fun setInt(ctx: Context, k: String, v: Int) = prefs(ctx).edit().putInt(k, v).apply()
    fun str(ctx: Context, k: String, def: String = "") = prefs(ctx).getString(k, def) ?: def
    fun setStr(ctx: Context, k: String, v: String) = prefs(ctx).edit().putString(k, v).apply()

    fun recordWake(ctx: Context, snoozes: Int, taskDone: Boolean = false) {
        EventLog.add(ctx, if (snoozes == 0) "صحوة نظيفة بلا غفوة" else "صحوة بعد $snoozes غفوة")
        val p = prefs(ctx)
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) +
            Calendar.getInstance().get(Calendar.YEAR) * 1000
        val last = p.getInt("wake_last_day", 0)
        var streak = p.getInt("wake_streak", 0)
        streak = when { last == today -> streak; last == today - 1 -> streak + 1; else -> 1 }
        val growthDelta = if (snoozes == 0) 3 else -snoozes
        p.edit().putInt("wake_last_day", today).putInt("wake_streak", streak)
            .putInt("companion_points", (p.getInt("companion_points", 0) + growthDelta).coerceAtLeast(0))
            .putInt("no_snooze_wakes", p.getInt("no_snooze_wakes", 0) + if (snoozes == 0) 1 else 0)
            .putInt("wake_total", p.getInt("wake_total", 0) + 1)
            .putInt("snooze_total", p.getInt("snooze_total", 0) + snoozes)
            .putInt("task_done_total", p.getInt("task_done_total", 0) + if (taskDone) 1 else 0).apply()
    }
    fun exportJson(ctx: Context): String {
        val arr = JSONArray(); loadAlarms(ctx).forEach { arr.put(it.toJson()) }
        return JSONObject().put("app","MusaAlarmPro").put("version", 1).put("alarms", arr).toString(2)
    }
    fun importJson(ctx: Context, raw: String): Int {
        val o = JSONObject(raw)
        val arr = o.optJSONArray("alarms") ?: JSONArray(raw)
        val list = MutableList(arr.length()) { AlarmItem.fromJson(arr.getJSONObject(it)) }
        saveAlarms(ctx, list)
        return list.size
    }
}

object Phrases {
    val wake = listOf(
        "صباح الأساطير يا موسى!", "يوم جديد، إنجاز جديد", "قم واصنع يومك الخرافي",
        "الفجر شاهد على الأبطال", "لا نوم بعد اليوم، عندك أحلام كبيرة",
        "ابتسم، اليوم يومك", "النجاح يبدأ بخطوة، وهذي أولها"
    )
    val bedtime = listOf("وقت النوم يا بطل، بكرة يوم كبير", "اخفض الإضاءة وارتاح", "نام بدري تصحى أسطورة")
    fun randomWake() = wake.random()
}

/** مستويات وإنجازات تفتح ثيمات؛ النغمات كلها مفتوحة. */
object Unlocks {
    data class Req(val label: String, val test: (Context) -> Boolean)
    private fun streak(ctx: Context) = Store.int(ctx, "wake_streak", 0)
    private fun total(ctx: Context) = Store.int(ctx, "wake_total", 0)
    private fun clean(ctx: Context) = Store.int(ctx, "no_snooze_wakes", 0)
    val themeReq: Map<String, Req> = mapOf(
        "gold" to Req("سلسلة صحوة 3 أيام") { streak(it) >= 3 },"lava" to Req("10 صحوات بدون غفوة") { clean(it) >= 10 },"candy" to Req("20 صحوة إجمالًا") { total(it) >= 20 },"ice" to Req("سلسلة صحوة 7 أيام") { streak(it) >= 7 }
    )
    // كل النغمات مفتوحة للجميع دون إنجازات (طلب موسى)
    val melodyReq: Map<Melody, Req> = emptyMap()
    /** أيقونات تنفتح بإنجازات؛ غير المذكورة مفتوحة من البداية. النغمات لا تُقفل أبدًا. */
    val iconReq: Map<String, Req> = mapOf(
        "rocket" to Req("3 صحوات بدون غفوة") { clean(it) >= 3 },
        "crown" to Req("سلسلة صحوة 3 أيام") { streak(it) >= 3 },
        "bolt" to Req("إنجاز مهمة إيقاف 3 مرات") { Store.int(it, "task_done_total", 0) >= 3 },
        "star" to Req("5 صحوات بدون غفوة") { clean(it) >= 5 },
        "moon" to Req("10 صحوات إجمالًا") { total(it) >= 10 },
        "trophy" to Req("سلسلة صحوة 7 أيام") { streak(it) >= 7 },
        "diamond" to Req("10 صحوات بدون غفوة") { clean(it) >= 10 },
        "tree" to Req("رفيقك يصل نبتة قوية (20 نقطة)") { Store.int(it, "companion_points", 0) >= 20 },
        "legend" to Req("20 صحوة إجمالًا") { total(it) >= 20 }
    )
    fun iconUnlocked(ctx: Context, key: String) = iconReq[key]?.test?.invoke(ctx) ?: true
    fun themeUnlocked(ctx: Context, id: String) = themeReq[id]?.test?.invoke(ctx) ?: true
    fun melodyUnlocked(ctx: Context, m: Melody) = true // النغمات كلها مفتوحة
    fun level(ctx: Context): Int = 1 + total(ctx) / 5 + streak(ctx) / 3
    fun companionStage(ctx: Context): Pair<String, String> {
        val pts = Store.int(ctx, "companion_points", 0)
        return when {
            pts >= 60 -> "tree" to "شجرة أسطورية"
            pts >= 35 -> "palm" to "نخلة شامخة"
            pts >= 20 -> "plant" to "نبتة قوية"
            pts >= 10 -> "sprout" to "برعم ينمو"
            pts >= 3 -> "seed" to "بذرة استيقظت"
            else -> "sleeping" to "بذرة نائمة"
        }
    }
}

