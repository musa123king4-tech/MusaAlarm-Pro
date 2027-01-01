package com.musa.alarmpro

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.AlarmClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Calendar

// ===== فهم أوامر عربية محليًا (قواعد شفافة، بلا خادم وبلا مفتاح) =====

sealed class VoiceResult {
    data class Create(val alarm: AlarmItem, val summary: String) : VoiceResult()
    data class Cancel(val matches: List<AlarmItem>, val summary: String) : VoiceResult()
    data class Unknown(val reason: String) : VoiceResult()
}

object VoiceCommands {
    private val wordNums = mapOf(
        "واحد" to 1, "واحدة" to 1, "وحده" to 1, "اثنين" to 2, "اثنتين" to 2, "تنين" to 2,
        "ثلاثة" to 3, "ثلاث" to 3, "تلاته" to 3, "اربعة" to 4, "أربعة" to 4, "اربع" to 4,
        "خمسة" to 5, "خمس" to 5, "ستة" to 6, "ست" to 6, "سبعة" to 7, "سبع" to 7,
        "ثمانية" to 8, "ثمان" to 8, "تسعة" to 9, "تسع" to 9, "عشرة" to 10, "عشر" to 10,
        "عشرين" to 20, "عشرون" to 20, "ثلاثين" to 30, "اربعين" to 40, "أربعين" to 40,
        "خمسين" to 50, "ستين" to 60, "خمسة عشر" to 15, "خمسة وعشرين" to 25,
        "خمسة واربعين" to 45, "خمسة وأربعين" to 45
    )
    private val dayWords = listOf(
        "الاحد" to 0, "الأحد" to 0, "الاثنين" to 1, "الإثنين" to 1, "الثلاثاء" to 2,
        "الاربعاء" to 3, "الأربعاء" to 3, "الخميس" to 4, "الجمعة" to 5, "الجمعه" to 5,
        "السبت" to 6
    )
    private val prayers = listOf(
        "الفجر" to "Fajr", "الظهر" to "Dhuhr", "العصر" to "Asr",
        "المغرب" to "Maghrib", "العشاء" to "Isha"
    )

    fun normalize(raw: String): String {
        var s = raw.trim()
        s = s.map { c -> if (c in '٠'..'٩') ('0' + (c - '٠')) else c }.joinToString("")
        s = s.replace(Regex("[ًٌٍَُِّْٰ]"), "")
        s = s.replace('إ', 'ا').replace('أ', 'ا').replace('آ', 'ا').replace('ى', 'ي')
        return s.replace(Regex("\\s+"), " ")
    }

    private fun numNear(s: String): Int? {
        Regex("\\d+").find(s)?.value?.toIntOrNull()?.let { return it }
        // الأطول أولًا حتى لا يسبق «خمسة» عبارة «خمسة وعشرين»
        return wordNums.entries.sortedByDescending { it.key.length }
            .firstOrNull { s.contains(normalize(it.key)) }?.value
    }

    /** مدة بالدقائق من عبارة مثل «نص ساعة» أو «عشرين دقيقة» أو «ساعة ونص». */
    fun durationMin(s: String): Int? {
        val t = normalize(s)
        if (t.contains("نص ساعة") || t.contains("نصف ساعة")) return 30
        if (t.contains("ربع ساعة")) return 15
        if (t.contains("ثلث ساعة")) return 20
        if (t.contains("ساعتين")) return 120
        Regex("(\\d+)\\s*(دقيقة|دقيقه|دقائق|دقايق)").find(t)?.let { return it.groupValues[1].toInt() }
        Regex("(\\d+)\\s*(ساعة|ساعه|ساعات)").find(t)?.let {
            var m = it.groupValues[1].toInt() * 60
            if (t.contains("ونص") || t.contains("ونصف")) m += 30
            return m
        }
        wordNums.entries.sortedByDescending { it.key.length }.forEach { (w, v) ->
            val nw = normalize(w)
            if (t.contains("$nw دقيقة") || t.contains("$nw دقيقه") || t.contains("$nw دقائق")) return v
            if (t.contains("$nw ساعة") || t.contains("$nw ساعات")) return v * 60
        }
        if (t.contains("ساعة") || t.contains("ساعه")) return 60
        return null
    }

    private fun daysMask(t: String): Int {
        if (t.contains("كل يوم") || t.contains("يوميا") || t.contains("يومياً")) return 0b1111111
        if (t.contains("ايام الاسبوع") || t.contains("أيام الأسبوع")) return 0b0111110
        var mask = 0
        dayWords.forEach { (w, d) -> if (t.contains(normalize(w))) mask = mask or (1 shl d) }
        return mask
    }

    private fun labelFor(t: String, fallback: String): String {
        Regex("(?:اسمه|اسمها|بعنوان)\\s+(.+)$").find(t)?.let { return it.groupValues[1].trim() }
        return when {
            t.contains("مدرسة") || t.contains("مدرسه") -> "المدرسة"
            t.contains("دواء") -> "الدواء"
            t.contains("رياضة") || t.contains("رياضه") || t.contains("تمرين") -> "رياضة الصباح"
            t.contains("دوام") || t.contains("شغل") -> "الدوام"
            t.contains("فجر") -> "صلاة الفجر"
            t.contains("قيلولة") || t.contains("قيلوله") -> fallback
            else -> fallback
        }
    }

    /** ساعة 1..12 + دقائق من «الساعة 6 ونص» ونحوها، مع فترة ص/م إن وجدت. */
    private fun clockTime(t: String): Triple<Int, Int, String?>? {
        var minute = 0
        var hour: Int? = null
        Regex("(\\d{1,2})\\s*[:.،]\\s*(\\d{2})").find(t)?.let {
            hour = it.groupValues[1].toInt(); minute = it.groupValues[2].toInt()
        }
        if (hour == null) {
            Regex("(?:الساعة|الساعه|ساعة)\\s+(\\d{1,2})").find(t)?.let { hour = it.groupValues[1].toInt() }
        }
        if (hour == null) {
            // «صحني 6» أو «منبه 7»
            Regex("(?:صحني|صحيني|منبه|ايقظني|أيقظني)\\s+(?:الساعة\\s+)?(\\d{1,2})\\b").find(t)
                ?.let { hour = it.groupValues[1].toInt() }
        }
        if (hour == null && (t.contains("منبه") || t.contains("صحني"))) {
            // «منبه كل جمعة 7»: رقم أخير وحيد
            Regex("(\\d{1,2})\\s*$").find(t)?.let { hour = it.groupValues[1].toInt() }
        }
        if (hour == null) {
            // «الساعة ستة»
            val after = t.substringAfter("الساعة", "").ifEmpty { t.substringAfter("الساعه", "") }
            if (after.isNotEmpty()) hour = numNear(after.take(24))?.takeIf { it in 1..12 }
        }
        val h = hour ?: return null
        if (h !in 0..23) return null
        when {
            t.contains("الا ربع") || t.contains("إلا ربع") -> { minute = 45; return Triple((h + 23) % 24, minute, period(t)) }
            t.contains("ونص") || t.contains("ونصف") -> minute = 30
            t.contains("وربع") -> minute = 15
            t.contains("وثلث") -> minute = 20
            else -> Regex("(?:و)\\s*(\\d{1,2})\\s*(?:دقيقة|دقيقه)?\\s*$").find(t)?.let {
                val m = it.groupValues[1].toInt(); if (m in 1..59) minute = m
            }
        }
        return Triple(h, minute, period(t))
    }

    private fun period(t: String): String? = when {
        t.contains("مساء") || t.contains("المساء") || t.contains("العصر") ||
            t.contains("المغرب") || t.contains("العشاء") || t.contains("الليل") || Regex("\\bم\\b").containsMatchIn(t) -> "pm"
        t.contains("صباح") || t.contains("الصباح") || t.contains("الفجر") ||
            t.contains("الظهر") || Regex("\\bص\\b").containsMatchIn(t) -> "am"
        else -> null
    }

    /** يحسم ص/م: بالفترة إن ذُكرت، وإلا أقرب حدوث قادم. */
    private fun resolveHour(h: Int, minute: Int, period: String?): Int {
        if (h > 12) return h
        val h12 = if (h == 0) 12 else h
        return when (period) {
            "am" -> if (h12 == 12) 0 else h12
            "pm" -> if (h12 == 12) 12 else h12 + 12
            else -> {
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val am = (if (h12 == 12) 0 else h12) * 60 + minute
                val pm = am + 12 * 60
                when {
                    am > nowMin -> am / 60
                    pm > nowMin -> pm / 60
                    else -> am / 60 // غدًا صباحًا
                }
            }
        }
    }

    fun parse(ctx: Context, raw: String): VoiceResult {
        val t = normalize(raw)
        if (t.isBlank()) return VoiceResult.Unknown("ما سمعت أمرًا واضحًا")

        // إلغاء/إطفاء/حذف
        if (listOf("الغي", "ألغي", "الغ", "اطفي", "أطفي", "عطل", "احذف", "وقف منبه", "شيل منبه")
                .any { t.contains(normalize(it)) }) {
            val alarms = Store.loadAlarms(ctx)
            val ct = clockTime(t)
            val matches = alarms.filter { a ->
                val labelHit = a.label.split(" ").any { w -> w.length > 2 && t.contains(normalize(w)) }
                val timeHit = ct != null && a.hour == resolveHour(ct.first, ct.second, ct.third) && a.minute == ct.second
                labelHit || timeHit
            }
            return if (matches.isEmpty())
                VoiceResult.Unknown("ما لقيت منبهًا يطابق «$raw»")
            else VoiceResult.Cancel(matches, "إطفاء ${matches.size} منبه: " +
                matches.joinToString("، ") { "${it.label} ${it.timeText()}" })
        }

        // تعديل آخر منبه: «خلها 6 بدل 5» / «أضف مهمة حساب» — لا منبه جديد
        val modifyWords = listOf("خلها", "خليه", "غيرها", "غيره", "بدل", "عدل", "عدّل",
            "قدمها", "قدمه", "اخرها", "أخرها", "اضف مهمة", "أضف مهمة", "ضيف مهمة", "حط مهمة")
        if (modifyWords.any { t.contains(normalize(it)) }) {
            val last = CloudAi.lastAlarm(ctx)
                ?: Store.loadAlarms(ctx).maxByOrNull { it.id }
            if (last != null) {
                val a = last.copy()
                clockTime(t)?.let { (h, m, per) ->
                    a.hour = resolveHour(h, m, per); a.minute = m
                    a.prayerName = ""; a.adhkarMode = ""
                }
                when {
                    t.contains("حساب") || t.contains("رياضيات") -> a.task = TaskType.MATH
                    t.contains("مشي") -> a.task = TaskType.STEPS
                    t.contains("هز") -> a.task = TaskType.SHAKE
                    t.contains("عبارة") || t.contains("كتابه") || t.contains("كتابة") -> a.task = TaskType.PHRASE
                    t.contains("ذاكرة") -> a.task = TaskType.MEMORY
                    t.contains("باركود") || t.contains("كيو ار") -> a.task = TaskType.QR
                    t.contains("بدون مهمة") || t.contains("شيل المهمة") -> a.task = TaskType.NONE
                }
                a.enabled = true
                return VoiceResult.Create(a,
                    "تعديل منبه «${a.label}» إلى ${a.timeText()}، مهمة: ${a.task.label}")
            }
        }

        // قيلولة
        if (t.contains("قيلولة") || t.contains("قيلوله") || t.contains("غفوة") || t.contains("نومة")) {
            val mins = durationMin(t) ?: 20
            val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, mins) }
            val a = AlarmItem(hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE),
                label = "قيلولة $mins دقيقة", task = TaskType.NONE, melody = Melody.BIRDS)
            return VoiceResult.Create(a, "قيلولة $mins دقيقة، يرن ${a.timeText()}")
        }

        // أذكار
        if (t.contains("اذكار") || t.contains("أذكار")) {
            val evening = t.contains("مساء") || t.contains("المساء")
            val a = AlarmItem(
                label = if (evening) "أذكار المساء" else "أذكار الصباح",
                adhkarMode = if (evening) "evening" else "morning",
                prayerName = if (evening) "Maghrib" else "Fajr",
                prayerOffsetMin = if (evening) 0 else 15,
                daysMask = 0b1111111, task = TaskType.NONE, melody = Melody.BIRDS)
            PrayerTimes.cachedTrigger(a.prayerName, a.prayerOffsetMin, System.currentTimeMillis())
                .takeIf { it > 0 }?.let { trig ->
                    val c = Calendar.getInstance().apply { timeInMillis = trig }
                    a.hour = c.get(Calendar.HOUR_OF_DAY); a.minute = c.get(Calendar.MINUTE)
                }
            return VoiceResult.Create(a, "${a.label} كل يوم مع ${PrayerTimes.label(a.prayerName)}" +
                if (a.prayerOffsetMin != 0) " بعدها بـ${a.prayerOffsetMin} دقيقة" else "")
        }

        // مربوط بصلاة: قبل/بعد الفجر بنص ساعة
        val prayer = prayers.firstOrNull { t.contains(normalize(it.first)) }
        if (prayer != null && (t.contains("قبل") || t.contains("بعد") ||
                t.contains("منبه") || t.contains("صحني"))) {
            val dur = durationMin(t) ?: 0
            val offset = when {
                t.contains("قبل") -> -dur
                t.contains("بعد") -> dur
                else -> 0
            }
            val a = AlarmItem(label = labelFor(t, "منبه ${PrayerTimes.label(prayer.second)}"),
                prayerName = prayer.second, prayerOffsetMin = offset,
                daysMask = daysMask(t).let { if (it == 0) 0b1111111 else it })
            PrayerTimes.cachedTrigger(prayer.second, offset, System.currentTimeMillis())
                .takeIf { it > 0 }?.let { trig ->
                    val c = Calendar.getInstance().apply { timeInMillis = trig }
                    a.hour = c.get(Calendar.HOUR_OF_DAY); a.minute = c.get(Calendar.MINUTE)
                }
            val whenText = when {
                offset < 0 -> "قبل ${PrayerTimes.label(prayer.second)} بـ${-offset} دقيقة"
                offset > 0 -> "بعد ${PrayerTimes.label(prayer.second)} بـ$offset دقيقة"
                else -> "مع ${PrayerTimes.label(prayer.second)}"
            }
            return VoiceResult.Create(a, "منبه «${a.label}» $whenText، ${a.daysText()}")
        }

        // بعد مدة: صحني بعد ساعة
        if (t.contains("بعد")) {
            durationMin(t)?.let { mins ->
                val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, mins) }
                val a = AlarmItem(hour = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE), label = labelFor(t, "منبه بعد $mins دقيقة"))
                return VoiceResult.Create(a, "منبه بعد $mins دقيقة، يرن ${a.timeText()}")
            }
        }

        // وقت محدد
        clockTime(t)?.let { (h, m, per) ->
            val hour = resolveHour(h, m, per)
            val a = AlarmItem(hour = hour, minute = m,
                label = labelFor(t, "استيقظ يا بطل"), daysMask = daysMask(t))
            return VoiceResult.Create(a, "منبه «${a.label}» الساعة ${a.timeText()}، ${a.daysText()}")
        }

        return VoiceResult.Unknown("ما فهمت «$raw». جرّب: صحّني الساعة 6، أو قيلولة عشرين دقيقة")
    }
}

// ===== مساعد نوم محلي: قواعد شفافة على بيانات الجهاز فقط =====

data class SleepAdvice(
    val headline: String, val reason: String,
    val bedHour: Int, val bedMinute: Int, val cycles: Int,
    val wakeText: String, val warning: String?, val morningLine: String
)

object SleepAssistant {
    fun advice(ctx: Context): SleepAdvice {
        val total = Store.int(ctx, "wake_total", 0)
        val snoozes = Store.int(ctx, "snooze_total", 0)
        val streak = Store.int(ctx, "wake_streak", 0)
        val clean = Store.int(ctx, "no_snooze_wakes", 0)
        val snoozeRate = if (total > 0) snoozes.toFloat() / total else 0f

        val next = Scheduler.nextAlarm(ctx)
        val wakeCal = Calendar.getInstance().apply {
            if (next != null) timeInMillis = next.second
            else { set(Calendar.HOUR_OF_DAY, 6); set(Calendar.MINUTE, 0); add(Calendar.DAY_OF_YEAR, 1) }
        }
        // دورات: غفوات كثيرة = نوم أطول؛ سلسلة نظيفة = 5 دورات تكفي غالبًا
        val cycles = when {
            total >= 3 && snoozeRate >= 1.5f -> 6
            total >= 5 && snoozeRate == 0f && streak >= 3 -> 5
            else -> 5
        }
        val bed = (wakeCal.clone() as Calendar).apply { add(Calendar.MINUTE, -(14 + cycles * 90)) }
        val bedH = bed.get(Calendar.HOUR_OF_DAY); val bedM = bed.get(Calendar.MINUTE)

        val reason = when {
            total == 0 -> "لسا ما عندي صحوات مسجلة، فهذا اقتراح بداية: $cycles دورات قبل منبهك"
            snoozeRate >= 1.5f -> "متوسط غفواتك ${"%.1f".format(snoozeRate)} لكل صحوة، فزدت دورة نوم كاملة"
            streak >= 3 -> "سلسلتك $streak أيام وصحواتك نظيفة، حافظ على نفس الإيقاع"
            clean > 0 -> "$clean صحوة بدون غفوة من $total، قربت من الإيقاع المثالي"
            else -> "بناءً على $total صحوة مسجلة ومنبهك القادم"
        }
        val warning = when {
            total >= 3 && snoozeRate >= 2f ->
                "غفواتك تزيد: جرّب مهمة مشي أو QR وتأكيد الصحوة"
            total >= 3 && snoozeRate >= 1f ->
                "غفوة كل صحوة تقريبًا: قدّم نومك نصف ساعة أسبوعًا"
            else -> null
        }
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val lines = listOf(
            "صباحك أسطوري يا موسى، يومك يبدأ بخطوة",
            "صحيت، وهذا نصف الإنجاز. الباقي عليك",
            "الفجر شاهد، واليوم فرصتك",
            "سلسلة جديدة أو تكملة سلسلة؟ أنت تقرر",
            "قم بهدوء، وخل أول ساعة لك",
            "يوم جديد بلا غفوة يقرّب رفيقك من النمو",
            "ابتسم قبل الجوال، وابدأ بأذكارك"
        )
        return SleepAdvice(
            headline = "نام ${fmtTime(bedH, bedM)} واصحَ ${fmtTime(wakeCal.get(Calendar.HOUR_OF_DAY), wakeCal.get(Calendar.MINUTE))}",
            reason = reason, bedHour = bedH, bedMinute = bedM, cycles = cycles,
            wakeText = fmtTime(wakeCal.get(Calendar.HOUR_OF_DAY), wakeCal.get(Calendar.MINUTE)),
            warning = warning,
            morningLine = lines[(day + streak) % lines.size]
        )
    }
}

// ===== واجهة: بطاقة المساعد وورقة الأوامر الصوتية =====

@Composable
fun SleepAssistantCard(palette: Palette, onApplied: () -> Unit = {}, onVoiceClick: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val advice = remember(refresh) { SleepAssistant.advice(ctx) }
    SoftCard(palette) {
        CardHead(palette, Icons.Filled.AutoAwesome, "مساعدك الذكي", "يعمل على جهازك — بلا مفتاح API")
        Spacer(Modifier.height(10.dp))
        Text(advice.morningLine, style = MaterialTheme.typography.bodyLarge, color = palette.accent)
        Spacer(Modifier.height(6.dp))
        Text(advice.headline, style = MaterialTheme.typography.titleLarge, color = palette.onSky)
        Text("${advice.cycles} دورات نوم • ${advice.reason}",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        advice.warning?.let {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Snooze, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.onSky)
            }
        }
        val lastCmd = remember(refresh) { Store.str(ctx, "last_voice_command") }
        if (lastCmd.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("آخر أمر فهمته: «$lastCmd»" +
                Store.str(ctx, "last_voice_summary").let { if (it.isEmpty()) "" else " — $it" },
                style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        }
        if (onVoiceClick != null) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onVoiceClick,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Mic, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("كلّمني أو اكتب أمرك", color = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                Store.setBool(ctx, "bedtime_on", true)
                Store.setInt(ctx, "bedtime_hour", advice.bedHour)
                Store.setInt(ctx, "bedtime_min", advice.bedMinute)
                Scheduler.scheduleBedtime(ctx)
                refresh++
                Toast.makeText(ctx, "موعد نومك ${fmtTime(advice.bedHour, advice.bedMinute)}",
                    Toast.LENGTH_SHORT).show()
                onApplied()
            },
            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().bounceClick {}
        ) {
            Icon(Icons.Filled.Bedtime, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("طبّق موعد النوم", color = Color.White)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceCommandSheet(
    palette: Palette,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) "التعرف الصوتي غير متاح على هذا الجهاز، اكتب الأمر"
        else if (CloudAiKey.has(ctx)) "قل أمرك أو اكتبه — الذكاء السحابي مفعّل ويفهم المتابعة"
        else "قل أمرك أو اكتبه — يعمل على جهازك بلا مفتاح") }
    var result by remember { mutableStateOf<VoiceResult?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun applyResult(input: String, r: VoiceResult) {
        result = r
        Store.setStr(ctx, "last_voice_command", input)
        Store.setStr(ctx, "last_voice_summary", when (r) {
            is VoiceResult.Create -> r.summary
            is VoiceResult.Cancel -> r.summary
            is VoiceResult.Unknown -> r.reason
        })
    }

    fun parse(input: String) {
        if (input.isBlank()) return
        text = input
        if (CloudAiKey.has(ctx)) {
            status = "الذكاء السحابي يفهم أمرك…"
            Thread {
                val r = runCatching { CloudAi.parse(ctx, input) }.getOrNull()
                android.os.Handler(ctx.mainLooper).post {
                    if (r != null) { status = "فهمه الذكاء السحابي — أكّد قبل التنفيذ"; applyResult(input, r) }
                    else {
                        status = "تعذر السحابي، فهمته محليًا"
                        applyResult(input, VoiceCommands.parse(ctx, input))
                    }
                }
            }.start()
        } else {
            applyResult(input, VoiceCommands.parse(ctx, input))
        }
    }

    fun startListening(preferOffline: Boolean = false) {
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            status = "التعرف الصوتي غير متاح على هذا الجهاز، اكتب الأمر"
            return
        }
        try {
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { listening = true; status = "أسمعك…" }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false }
                override fun onError(e: Int) {
                    listening = false
                    status = when (e) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "ما التقطت كلامًا — قرّب الجوال وتكلم بوضوح، أو اكتب الأمر"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "يحتاج إذن الميكروفون — فعّله من إعدادات التطبيق أو اكتب الأمر"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "خدمة التعرف تحتاج شبكة الآن، أو اكتب الأمر"
                        SpeechRecognizer.ERROR_AUDIO -> "مشكلة في الميكروفون، أو اكتب الأمر"
                        SpeechRecognizer.ERROR_CLIENT -> "الميكروفون مشغول بتطبيق ثانٍ، أو اكتب الأمر"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "ما سمعت صوتًا — اضغط المايك وتكلم مباشرة، أو اكتب الأمر"
                        else -> "تعذر الاستماع (خطأ $e)، اكتب الأمر"
                    }
                }
                override fun onResults(b: Bundle?) {
                    listening = false
                    val heard = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (heard.isNotEmpty()) { status = "سمعت: $heard"; parse(heard) }
                }
                override fun onPartialResults(b: Bundle?) {
                    b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.let { status = "أسمعك… $it" }
                }
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                if (preferOffline) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-SA")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            listening = false; status = "تعذر الاستماع، اكتب الأمر"
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening() else status = "بدون إذن ميكروفون، اكتب الأمر"
    }
    DisposableEffect(Unit) { onDispose { recognizer?.destroy() } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.sheet, contentColor = palette.onSky
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("أمر صوتي", style = MaterialTheme.typography.titleLarge, color = palette.onSky)
            Text(if (CloudAiKey.has(ctx)) "أمرك يُرسل لذكاء Gemini بمفتاحك لفهمه، والتأكيد بيدك دائمًا"
                else "يعمل على جهازك بلا مفتاح API؛ فعّل الذكاء السحابي من الإعدادات لفهم أقوى",
                style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.size(84.dp).clip(CircleShape)
                    .border(2.dp, if (listening) palette.accent else palette.cardBorder, CircleShape)
                    .bounceClick {
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
                            == PackageManager.PERMISSION_GRANTED) startListening()
                        else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                contentAlignment = Alignment.Center
            ) {
                CompanionAvatar(palette, Store.int(ctx, "companion_points", 0), true,
                    Modifier.size(72.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(status, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                placeholder = { Text("مثال: صحّني قبل الفجر بنص ساعة") },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
                    focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("صحّني الساعة 6", "قبل الفجر بنص ساعة", "قيلولة عشرين دقيقة",
                    "منبه كل جمعة 7", "ألغي منبه المدرسة").forEach { ex ->
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .border(1.dp, palette.cardBorder, RoundedCornerShape(50))
                            .bounceClick { parse(ex) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) { Text(ex, style = MaterialTheme.typography.labelLarge, color = palette.onSky) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { parse(text) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("افهم الأمر", color = Color.White) }

            when (val r = result) {
                is VoiceResult.Create -> {
                    Spacer(Modifier.height(16.dp))
                    var label by remember(r.alarm.id) { mutableStateOf(r.alarm.label) }
                    var hour by remember(r.alarm.id) { mutableStateOf(r.alarm.hour) }
                    var minute by remember(r.alarm.id) { mutableStateOf(r.alarm.minute) }
                    Text(r.summary, style = MaterialTheme.typography.titleMedium,
                        color = palette.onSky, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = label, onValueChange = { label = it },
                        label = { Text("اسم المنبه") }, singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
                            focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (r.alarm.prayerName.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("− ساعة") }
                            Text(fmtTime(hour, minute), style = MaterialTheme.typography.titleLarge,
                                color = palette.onSky)
                            TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+ ساعة") }
                            TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("−5د") }
                            TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("+5د") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val a = r.alarm.copy(label = label.ifBlank { r.alarm.label },
                                    hour = hour, minute = minute)
                                Store.upsert(ctx, a); Scheduler.schedule(ctx, a)
                                CloudAi.rememberLastAlarm(ctx, a.id)
                                Toast.makeText(ctx, "تم: ${a.label} ${a.timeText()}",
                                    Toast.LENGTH_SHORT).show()
                                onDone(); onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp)); Text("حفظ", color = Color.White)
                        }
                        TextButton(onClick = { result = null }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Close, null, tint = palette.onSkyMuted, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp)); Text("إلغاء", color = palette.onSkyMuted)
                        }
                    }
                }
                is VoiceResult.Cancel -> {
                    Spacer(Modifier.height(16.dp))
                    Text(r.summary, style = MaterialTheme.typography.titleMedium,
                        color = palette.onSky, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                r.matches.forEach { a ->
                                    a.enabled = false; Store.upsert(ctx, a); Scheduler.cancel(ctx, a)
                                }
                                Toast.makeText(ctx, "أُطفئت المنبهات", Toast.LENGTH_SHORT).show()
                                onDone(); onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)
                        ) { Text("إطفاء", color = Color.White) }
                        Button(
                            onClick = {
                                r.matches.forEach { a -> Scheduler.cancel(ctx, a); Store.delete(ctx, a.id) }
                                Toast.makeText(ctx, "حُذفت المنبهات", Toast.LENGTH_SHORT).show()
                                onDone(); onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Delete, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp)); Text("حذف", color = Color.White)
                        }
                    }
                }
                is VoiceResult.Unknown -> {
                    Spacer(Modifier.height(14.dp))
                    Text(r.reason, style = MaterialTheme.typography.bodyMedium,
                        color = palette.accent, textAlign = TextAlign.Center)
                }
                null -> {}
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ===== ارتباطات النظام: ساعة وطقس ومساعدات =====

object SystemLinks {
    /** منبه النظام القادم (من تطبيق الساعة غالبًا) كما يراه أندرويد. */
    fun nextSystemAlarm(ctx: Context): Long {
        return try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.nextAlarmClock?.triggerTime ?: 0L
        } catch (_: Exception) { 0L }
    }

    fun openClockApp(ctx: Context) {
        // السبب القديم: نية SHOW_ALARMS كانت تُحسم لتطبيقنا نفسه لأنه يعلنها في
        // المانيفست، فيفتح نفسه بدل ساعة سامسونج. الحل: حزمة الساعة صراحة أولًا،
        // ثم أي نشاط يعالج النية غير حزمتنا.
        val pm = ctx.packageManager
        val candidates = mutableListOf<Intent>()
        listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock",
            "com.android.deskclock", "com.oneplus.deskclock", "com.coloros.alarmclock")
            .forEach { pkg ->
                pm.getLaunchIntentForPackage(pkg)?.let { candidates.add(it) }
                candidates.add(Intent(AlarmClock.ACTION_SHOW_ALARMS).setPackage(pkg))
            }
        runCatching {
            pm.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
                .filter { it.activityInfo.packageName != ctx.packageName }
                .forEach { ri ->
                    candidates.add(Intent(AlarmClock.ACTION_SHOW_ALARMS).setClassName(
                        ri.activityInfo.packageName, ri.activityInfo.name))
                }
        }
        for (i in candidates) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
            } catch (_: Exception) {}
        }
        Toast.makeText(ctx, "ما قدرت أفتح تطبيق الساعة على هذا الجهاز", Toast.LENGTH_LONG).show()
    }

    fun openWeatherApp(ctx: Context) {
        val pkgs = listOf("com.sec.android.daemonapp", "com.samsung.android.weather",
            "com.google.android.apps.weather")
        for (p in pkgs) {
            val i = ctx.packageManager.getLaunchIntentForPackage(p) ?: continue
            try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
            catch (_: Exception) {}
        }
        Toast.makeText(ctx, "ما لقيت تطبيق طقس، طقسنا من Open-Meteo", Toast.LENGTH_SHORT).show()
    }

    /** إرشاد جعل التطبيق منبهًا افتراضيًا: يفتح إعدادات التطبيقات الافتراضية إن وجدت. */
    fun openDefaultAppsSettings(ctx: Context) {
        val intents = listOf(
            Intent("android.settings.MANAGE_DEFAULT_APPS_SETTINGS"),
            Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS)
        )
        for (i in intents) {
            try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
            catch (_: Exception) {}
        }
    }
}

@Composable
fun SystemAlarmCard(palette: Palette) {
    val ctx = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(60000); nowMs = System.currentTimeMillis() }
    }
    val sys = remember(nowMs / 60000) { SystemLinks.nextSystemAlarm(ctx) }
    if (sys <= 0) return
    val cal = Calendar.getInstance().apply { timeInMillis = sys }
    SoftCard(palette) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WbSunny, null, tint = palette.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text("منبه الساعة القادم ${fmtTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))}",
                    style = MaterialTheme.typography.titleMedium, color = palette.onSky)
                Text("من تطبيق ساعة جهازك • ${fmtRemaining(sys - nowMs)}",
                    style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
            }
            TextButton(onClick = { SystemLinks.openClockApp(ctx) }) { Text("افتح الساعة") }
        }
    }
}
