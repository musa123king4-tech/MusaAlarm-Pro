package com.musa.alarmpro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

/**
 * مهام أول ما يصحى موسى: لكل منبه مهامه الخاصة من داخل إعداداته، والقائمة
 * العامة في الإعدادات افتراضية لأي منبه بلا مهام خاصة. تظهر كقائمة تحقق
 * بعد إيقاف ذلك المنبه (وحتى بعد غفوته/قيلولته إن فعّلها) حتى لا ينسى أشياءه
 * إذا قام يصلي أو طلع. عند كل مهمة دائرة: ضغطها يعلّمها بصح ويشخط النص.
 * إن بقيت مهام غير منجزة يصله تذكير بعد دقائق يختارها، ويتكرر حتى يخلّصها.
 */
object WakeTasks {
    data class Task(val id: Long, val text: String, val urgent: Boolean = false)

    private const val KEY_TASKS = "wake_tasks"
    private const val KEY_ENABLED = "wake_tasks_on"
    private const val KEY_AFTER_NAP = "wake_tasks_after_nap"
    private const val KEY_REMIND_MIN = "wake_tasks_remind_min"
    private const val KEY_PENDING = "wake_tasks_pending"   // ids مفصولة بفواصل
    private const val KEY_DONE = "wake_tasks_done"
    private const val KEY_REMIND_COUNT = "wake_tasks_remind_count"
    private const val KEY_SESSION_TASKS = "wake_tasks_session"  // لقطة مهام المنبه الذي رن
    private const val KEY_SESSION_LABEL = "wake_tasks_session_label"
    private const val REQ = 7771
    private const val MAX_REMINDERS = 4

    fun enabled(ctx: Context) = Store.bool(ctx, KEY_ENABLED, true)
    fun setEnabled(ctx: Context, v: Boolean) = Store.setBool(ctx, KEY_ENABLED, v)
    fun afterNap(ctx: Context) = Store.bool(ctx, KEY_AFTER_NAP, true)
    fun setAfterNap(ctx: Context, v: Boolean) = Store.setBool(ctx, KEY_AFTER_NAP, v)
    fun remindMin(ctx: Context) = Store.int(ctx, KEY_REMIND_MIN, 15)
    fun setRemindMin(ctx: Context, v: Int) = Store.setInt(ctx, KEY_REMIND_MIN, v)

    fun parseTasks(arr: JSONArray?): List<Task> {
        if (arr == null) return emptyList()
        return try {
            List(arr.length()) {
                val o = arr.getJSONObject(it)
                Task(o.optLong("id", it.toLong()), o.optString("text"), o.optBoolean("urgent", false))
            }.filter { it.text.isNotBlank() }
        } catch (_: Exception) { emptyList() }
    }

    fun tasksToJson(tasks: List<Task>): JSONArray {
        val arr = JSONArray()
        tasks.forEach { arr.put(JSONObject().put("id", it.id).put("text", it.text).put("urgent", it.urgent)) }
        return arr
    }

    /** القائمة الافتراضية العامة من الإعدادات. */
    fun list(ctx: Context): List<Task> {
        val raw = Store.str(ctx, KEY_TASKS)
        if (raw.isEmpty()) return emptyList()
        return try { parseTasks(JSONArray(raw)) } catch (_: Exception) { emptyList() }
    }

    fun save(ctx: Context, tasks: List<Task>) =
        Store.setStr(ctx, KEY_TASKS, tasksToJson(tasks).toString())

    fun add(ctx: Context, text: String): List<Task> {
        val clean = text.trim()
        val cur = list(ctx)
        if (clean.isEmpty() || cur.any { it.text == clean }) return cur
        val next = cur + Task(System.currentTimeMillis(), clean)
        save(ctx, next)
        return next
    }

    // ===== جلسة الصحوات الحالية =====
    private fun ids(ctx: Context, key: String): List<Long> =
        Store.str(ctx, key).split(",").mapNotNull { it.trim().toLongOrNull() }

    private fun setIds(ctx: Context, key: String, v: List<Long>) =
        Store.setStr(ctx, key, v.joinToString(","))

    /**
     * تبدأ جلسة جديدة عند إيقاف منبه بعينه: مهامه الخاصة إن اختارها،
     * أو الافتراضية العامة، أو لا شيء إن أطفأها لهذا المنبه.
     * تُحفظ لقطة المهام حتى تبقى القائمة خاصة بذلك المنبه مهما تغيرت الإعدادات.
     */
    fun startSession(ctx: Context, alarm: AlarmItem): Boolean {
        if (!enabled(ctx)) return false
        val isNap = alarm.label.contains("قيلولة") || alarm.label.contains("غفوة")
        if (isNap && !afterNap(ctx)) return false
        val tasks = when (alarm.wakeTasksMode) {
            "off" -> emptyList()
            "own" -> alarm.wakeTasks
            else -> list(ctx)
        }
        if (tasks.isEmpty()) return false
        Store.setStr(ctx, KEY_SESSION_TASKS, tasksToJson(tasks).toString())
        Store.setStr(ctx, KEY_SESSION_LABEL, alarm.label)
        setIds(ctx, KEY_PENDING, tasks.map { it.id })
        setIds(ctx, KEY_DONE, emptyList())
        Store.setInt(ctx, KEY_REMIND_COUNT, 0)
        scheduleReminder(ctx)
        return true
    }

    fun sessionLabel(ctx: Context): String = Store.str(ctx, KEY_SESSION_LABEL)

    fun sessionTasks(ctx: Context): List<Task> {
        val raw = Store.str(ctx, KEY_SESSION_TASKS)
        if (raw.isNotEmpty()) {
            val snap = try { parseTasks(JSONArray(raw)) } catch (_: Exception) { emptyList() }
            if (snap.isNotEmpty()) return snap
        }
        // جلسات قديمة قبل اللقطة: ids من القائمة العامة
        val pending = ids(ctx, KEY_PENDING).toSet()
        return list(ctx).filter { it.id in pending }
    }

    fun doneIds(ctx: Context): Set<Long> = ids(ctx, KEY_DONE).toSet()

    fun remaining(ctx: Context): List<Task> {
        val done = doneIds(ctx)
        return sessionTasks(ctx).filter { it.id !in done }
    }

    fun toggle(ctx: Context, id: Long): Boolean {
        val done = doneIds(ctx).toMutableSet()
        val nowDone = if (id in done) { done.remove(id); false } else { done.add(id); true }
        setIds(ctx, KEY_DONE, done.toList())
        if (remaining(ctx).isEmpty()) {
            cancelReminder(ctx)
            setIds(ctx, KEY_PENDING, emptyList())
            setIds(ctx, KEY_DONE, emptyList())
            Store.setStr(ctx, KEY_SESSION_TASKS, "")
            Store.setStr(ctx, KEY_SESSION_LABEL, "")
        }
        return nowDone
    }

    // ===== التذكير بالمهام المتبقية =====
    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ, Intent(ctx, WakeTasksReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun scheduleReminder(ctx: Context) {
        val min = remindMin(ctx)
        if (min <= 0 || remaining(ctx).isEmpty()) return
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + min * 60_000L,
                pendingIntent(ctx)
            )
        } catch (_: Exception) {}
    }

    fun cancelReminder(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pendingIntent(ctx))
        } catch (_: Exception) {}
    }

    /** يُستدعى من المستقبِل: إشعار بالباقي ثم إعادة جدولة حتى حدّ معين. */
    fun onReminderFired(ctx: Context) {
        val left = remaining(ctx)
        if (left.isEmpty()) return
        val count = Store.int(ctx, KEY_REMIND_COUNT, 0) + 1
        Store.setInt(ctx, KEY_REMIND_COUNT, count)
        val sorted = left.sortedByDescending { it.urgent }
        Notify.wakeTasks(ctx, sorted.map { if (it.urgent) "لازم: ${it.text}" else it.text },
            sorted.count { it.urgent })
        if (count < MAX_REMINDERS) scheduleReminder(ctx)
    }
}

class WakeTasksReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        try { WakeTasks.onReminderFired(ctx) } catch (_: Exception) {}
    }
}

// ===== بطاقة الإعدادات: القائمة الافتراضية العامة =====

@Composable
fun WakeTasksSettingsCard(palette: Palette) {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(WakeTasks.enabled(ctx)) }
    var afterNap by remember { mutableStateOf(WakeTasks.afterNap(ctx)) }
    var remindMin by remember { mutableStateOf(WakeTasks.remindMin(ctx)) }

    SoftCard(palette) {
        CardHead(palette, Icons.Filled.Checklist, "مهام أول ما تصحى — الافتراضية",
            "لأي منبه ما له مهام خاصة؛ الخاصة تُضبط من داخل المنبه نفسه")
        Spacer(Modifier.height(6.dp))
        SwitchRow(palette, "إظهار المهام بعد الصحوات", "قائمة تحقق تعلّم عليها بنفسك", enabled) { v ->
            enabled = v; WakeTasks.setEnabled(ctx, v)
        }
        SwitchRow(palette, "حتى بعد الغفوة والقيلولة", "مو بس منبه الصباح", afterNap) { v ->
            afterNap = v; WakeTasks.setAfterNap(ctx, v)
        }
        WakeTasksListEditor(palette, WakeTasks.list(ctx)) { WakeTasks.save(ctx, it) }
        Spacer(Modifier.height(14.dp))
        Text("تذكير بالمهام المتبقية", style = MaterialTheme.typography.titleMedium,
            color = palette.onSky, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        val remindOptions = listOf(0, 5, 10, 15, 30)
        WrapChips(palette,
            remindOptions.map { if (it == 0) "بدون تذكير" else "بعد $it دقيقة" },
            selected = { remindOptions[it] == remindMin }) { i ->
            remindMin = remindOptions[i]; WakeTasks.setRemindMin(ctx, remindMin)
        }
    }
}

/**
 * محرر قائمة مهام ما بعد الصحوه — يُستعمل للقائمة الافتراضية في الإعدادات
 * ولمهام كل منبه الخاصة داخل محرره. إضافة وحذف وترتيب وأولوية.
 */
@Composable
fun WakeTasksListEditor(
    palette: Palette,
    initial: List<WakeTasks.Task>,
    onChange: (List<WakeTasks.Task>) -> Unit
) {
    val ctx = LocalContext.current
    val tasks = remember { mutableStateListOf<WakeTasks.Task>().apply { addAll(initial) } }
    var newText by remember { mutableStateOf("") }
    var newUrgent by remember { mutableStateOf(false) }
    fun persist() = onChange(tasks.toList())
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Spacer(Modifier.height(8.dp))
    Text("مهامك بالترتيب", style = MaterialTheme.typography.titleMedium, color = palette.onSky,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    if (tasks.isEmpty()) {
        Text("ما عندك مهام بعد — أضف أول مهمة تحت، مثل: آخذ مفاتيحي ومحفظتي قبل ما أطلع.",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
    }
    tasks.forEachIndexed { i, task ->
        Row(
            Modifier.fillMaxWidth()
                .background(palette.card, RoundedCornerShape(16.dp))
                .border(1.dp, palette.cardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${i + 1}", style = MaterialTheme.typography.titleMedium,
                color = palette.accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(task.text, style = MaterialTheme.typography.bodyLarge,
                    color = palette.onSky, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
                Text(if (task.urgent) "مهمة مرة — لازم تسويها" else "عادية — يمديك تطلع وما تسويها",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (task.urgent) Color(0xFFFF8A65) else palette.onSkyMuted,
                    fontWeight = if (task.urgent) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable {
                        tasks[i] = task.copy(urgent = !task.urgent); persist()
                    }.padding(vertical = 2.dp))
            }
            IconButton(onClick = {
                if (i > 0) { val t = tasks.removeAt(i); tasks.add(i - 1, t); persist() }
            }, enabled = i > 0) {
                Icon(Icons.Filled.KeyboardArrowUp, "ارفع", tint = palette.onSky)
            }
            IconButton(onClick = {
                if (i < tasks.lastIndex) { val t = tasks.removeAt(i); tasks.add(i + 1, t); persist() }
            }, enabled = i < tasks.lastIndex) {
                Icon(Icons.Filled.KeyboardArrowDown, "نزّل", tint = palette.onSky)
            }
            IconButton(onClick = { tasks.removeAt(i); persist() }) {
                Icon(Icons.Filled.Delete, "احذف", tint = Color(0xFFFF6B6B))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = newText, onValueChange = { newText = it },
            placeholder = { Text("مهمة جديدة…") },
            shape = RoundedCornerShape(16.dp), colors = fieldColors(palette),
            singleLine = true, modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(palette.primary)
                .clickable {
                    val clean = newText.trim()
                    if (clean.isNotEmpty() && tasks.none { it.text == clean }) {
                        tasks.add(WakeTasks.Task(System.currentTimeMillis(), clean, newUrgent))
                        persist(); newText = ""
                    } else if (clean.isNotEmpty()) {
                        Toast.makeText(ctx, "المهمة موجودة أصلًا", Toast.LENGTH_SHORT).show()
                    }
                },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Add, "أضف", tint = Color.White, modifier = Modifier.size(26.dp)) }
    }
    Spacer(Modifier.height(10.dp))
    WrapChips(palette, listOf("عادية — يمديك تطلع وما تسويها", "مهمة مرة — لازم تسويها"),
        selected = { (it == 1) == newUrgent }) { i -> newUrgent = i == 1 }
    Spacer(Modifier.height(12.dp))
    Text("أمثلة سريعة — اضغط تضيفها", style = MaterialTheme.typography.bodyMedium,
        color = palette.onSkyMuted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    val examples = listOf("أتوضأ وأصلي", "آخذ مفاتيحي ومحفظتي", "أشرب كوب ماء",
        "أجهّز أغراض المدرسة", "أفتح الشباك وأتنفس")
    WrapChips(palette, examples, selected = { i -> tasks.any { it.text == examples[i] } }) { i ->
        val ex = examples[i]
        if (tasks.none { it.text == ex }) {
            tasks.add(WakeTasks.Task(System.currentTimeMillis() + i, ex)); persist()
        }
    }
    }
}

// ===== قائمة التحقق بعد الصحوات (شاشة النجاح والرئيسية) =====

/**
 * قائمة تحقق المهام: عند كل مهمة دائرة، ضغطها (أو ضغط المهمة) يعلّمها
 * بعلامة صح داخل الدائرة ويشخط النص. ترجع true إن فيه جلسة تُعرض.
 */
@Composable
fun WakeTasksChecklist(palette: Palette): Boolean {
    val ctx = LocalContext.current
    val tasks = remember { WakeTasks.sessionTasks(ctx).sortedByDescending { it.urgent } }
    if (tasks.isEmpty()) return false
    var done by remember { mutableStateOf(WakeTasks.doneIds(ctx)) }
    val left = tasks.count { it.id !in done }

    Card(shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        modifier = Modifier.fillMaxWidth()
            .border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp))) {
        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Checklist, null, tint = palette.accent,
                    modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("مهام أول ما تصحى", style = MaterialTheme.typography.titleLarge,
                        color = palette.onSky, textAlign = TextAlign.Center)
                    val lbl = WakeTasks.sessionLabel(ctx)
                    if (lbl.isNotBlank()) Text("بعد منبه: $lbl",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSkyMuted, textAlign = TextAlign.Center)
                }
                Text("${tasks.size - left}/${tasks.size}",
                    style = MaterialTheme.typography.titleMedium, color = palette.accent,
                    fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { if (tasks.isEmpty()) 1f else (tasks.size - left).toFloat() / tasks.size },
                color = palette.accent, trackColor = palette.onSky.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
            )
            Spacer(Modifier.height(12.dp))
            tasks.forEach { task ->
                val isDone = task.id in done
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable {
                            WakeTasks.toggle(ctx, task.id)
                            done = WakeTasks.doneIds(ctx)
                            if (isDone) Effects.buzz(ctx, 25) else Effects.buzz(ctx, 60)
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // الدائرة: فارغة قبل الإنجاز، وفيها صح بعد الضغط
                    Box(
                        Modifier.size(30.dp).clip(CircleShape)
                            .background(if (isDone) palette.accent else Color.Transparent)
                            .border(2.dp, if (isDone) palette.accent else palette.onSkyMuted,
                                CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDone) Icon(Icons.Filled.Check, null, tint = Color.White,
                            modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (task.urgent && !isDone) Text("لازم تسويها",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFF8A65), fontWeight = FontWeight.Bold)
                    Text(
                        task.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDecoration = if (isDone) TextDecoration.LineThrough else null
                        ),
                        color = if (isDone) palette.onSkyMuted else palette.onSky,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    left == 0 -> "خلّصت كل مهامك، يومك مرتب من أوله"
                    tasks.any { it.urgent && it.id !in done } ->
                        "باقي عليك مهمة لازم تسويها قبل ما تطلع" +
                            if (WakeTasks.remindMin(ctx) > 0)
                                " — وبنذكّرك بعد ${WakeTasks.remindMin(ctx)} دقيقة" else ""
                    WakeTasks.remindMin(ctx) > 0 ->
                        "باقي $left — بنذكّرك بعد ${WakeTasks.remindMin(ctx)} دقيقة إن ما خلّصتها"
                    else -> "باقي $left — علّم عليها قبل ما تطلع"
                },
                style = MaterialTheme.typography.bodyMedium, color = palette.accent,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
    }
    return true
}

/** بطاقة الرئيسية إن بقيت مهام من جلسة صحوات سابقة. */
@Composable
fun WakeTasksHomeCard(palette: Palette) {
    val ctx = LocalContext.current
    if (WakeTasks.remaining(ctx).isEmpty()) return
    WakeTasksChecklist(palette)
}
