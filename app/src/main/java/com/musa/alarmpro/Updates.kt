package com.musa.alarmpro

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * فحص تحديثات داخل التطبيق.
 * المستودع صار عامًا باختيار موسى، فيقرأ الفحص version.json الخام مباشرة
 * ويقارن versionCode بإصدار الحزمة الفعلي من PackageManager (لا رقم مكتوب
 * يدويًا)، ثم GitHub Releases API احتياطًا. التنزيل من صفحة Actions.
 */
object UpdateChecker {
    // الإصدار الحالي من الحزمة نفسها — كان مكتوبًا يدويًا 1.2 فظل يعرضه
    // رغم أن التطبيق أحدث، وقارن versionCode قديمًا فظنّ كل إصدار تحديثًا
    fun currentCode(ctx: Context): Int = runCatching {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt()
        else @Suppress("DEPRECATION") pi.versionCode
    }.getOrDefault(0)
    fun currentName(ctx: Context): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    }.getOrDefault("")
    private const val REPO = "musa123king4-tech/MusaAlarm-Pro"
    const val ACTIONS_URL = "https://github.com/$REPO/actions"
    const val RELEASES_URL = "https://github.com/$REPO/releases"

    data class Result(val newer: Boolean, val latestName: String, val message: String)

    private fun get(ctx: Context, url: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000; conn.readTimeout = 20000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "MusaAlarmPro/${currentName(ctx)}")
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText().orEmpty()
        conn.disconnect()
        return code to text
    }

    /** يُستدعى من خيط خلفي. */
    fun check(ctx: Context): Result {
        val curCode = currentCode(ctx)
        val curName = currentName(ctx)
        // 1) ملف إصدار في المستودع (يعمل لو صار عامًا)
        runCatching {
            val (code, text) = get(ctx,
                "https://raw.githubusercontent.com/$REPO/main/version.json")
            if (code in 200..299) {
                val o = JSONObject(text)
                val latest = o.optInt("versionCode", 0)
                val name = o.optString("versionName", latest.toString())
                return if (latest > curCode)
                    Result(true, name, "يوجد تحديث جديد: الإصدار $name (عندك $curName)")
                else Result(false, name, "أنت على آخر إصدار ($curName)")
            }
        }
        // 2) آخر Release منشور
        runCatching {
            val (code, text) = get(ctx, "https://api.github.com/repos/$REPO/releases/latest")
            if (code in 200..299) {
                val tag = JSONObject(text).optString("tag_name").trimStart('v')
                val parts = tag.split(".").mapNotNull { it.toIntOrNull() }
                val cur = curName.split(".").mapNotNull { it.toIntOrNull() }
                val newer = parts.zip(cur + listOf(0, 0, 0))
                    .firstOrNull { it.first != it.second }
                    ?.let { it.first > it.second } ?: (parts.size > cur.size)
                return if (newer)
                    Result(true, tag, "يوجد تحديث جديد: الإصدار $tag (عندك $curName)")
                else Result(false, tag, "أنت على آخر إصدار ($curName)")
            }
        }
        // 3) تعذر القراءة (شبكة غالبًا) — المستودع عام وversion.json يُقرأ مباشرة
        return Result(false, "",
            "ما قدرت أقرأ آخر إصدار الآن، تأكد من الشبكة وحاول مرة ثانية " +
                "(إصدارك $curName)")
    }

    fun openDownload(ctx: Context) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ACTIONS_URL))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(ctx, "افتح github.com/$REPO/actions", Toast.LENGTH_LONG).show()
        }
    }

    /** فحص تلقائي مرة باليوم كحد أقصى؛ يرجع رسالة إن وُجد تحديث أحدث فقط. */
    fun checkDaily(ctx: Context, onNewer: (String) -> Unit) {
        val last = Store.str(ctx, "update_last_check").toLongOrNull() ?: 0L
        if (System.currentTimeMillis() - last < 24 * 3600_000L) return
        Thread {
            val r = runCatching { check(ctx) }.getOrNull()
            Store.setStr(ctx, "update_last_check", System.currentTimeMillis().toString())
            if (r?.newer == true)
                android.os.Handler(ctx.mainLooper).post { onNewer(r.message) }
        }.start()
    }
}

@Composable
fun UpdateSettingsCard(palette: Palette) {
    val ctx = LocalContext.current
    var status by remember { mutableStateOf("إصدارك الحالي ${UpdateChecker.currentName(ctx)}") }
    var busy by remember { mutableStateOf(false) }
    var newer by remember { mutableStateOf(false) }
    SoftCard(palette) {
        CardHead(palette, Icons.Filled.SystemUpdate, "تحديثات التطبيق",
            "فحص آخر إصدار على GitHub")
        Spacer(Modifier.height(10.dp))
        Text(status, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        Spacer(Modifier.height(12.dp))
        Column {
            Button(
                onClick = {
                    busy = true; status = "جارٍ فحص التحديثات…"
                    Thread {
                        val r = runCatching { UpdateChecker.check(ctx) }
                            .getOrElse { UpdateChecker.Result(false, "",
                                "تعذر الفحص — تأكد من الشبكة") }
                        android.os.Handler(ctx.mainLooper).post {
                            busy = false; status = r.message; newer = r.newer
                        }
                    }.start()
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            ) { Text("فحص التحديثات الآن", color = Color.White) }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { UpdateChecker.openDownload(ctx) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (newer) palette.accent else palette.primary),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (newer) "تنزيل التحديث من GitHub" else "فتح صفحة البناءات والتنزيل",
                    color = Color.White)
            }
        }
    }
}

@Composable
fun DeleteAllAlarmsCard(palette: Palette, onAlarmsChanged: () -> Unit) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(Store.loadAlarms(ctx).size) }
    SoftCard(palette) {
        CardHead(palette, Icons.Filled.DeleteForever, "حذف كل المنبهات",
            "يحذف جميع منبهاتك نهائيًا")
        Spacer(Modifier.height(10.dp))
        Text("عندك $count منبه. الحذف نهائي ولا يمكن التراجع عنه.",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { confirm = true },
            enabled = count > 0,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.DeleteForever, null, tint = Color.White,
                modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("حذف كل المنبهات", color = Color.White)
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = palette.sheet,
            title = { Text("حذف كل المنبهات؟", color = palette.onSky) },
            text = {
                Text("سيُحذف $count منبه نهائيًا وتُلغى جدولتها. ما فيه تراجع.",
                    color = palette.onSkyMuted)
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.loadAlarms(ctx).forEach { Scheduler.cancel(ctx, it) }
                    Store.saveAlarms(ctx, emptyList())
                    count = 0; confirm = false; onAlarmsChanged()
                    Toast.makeText(ctx, "حُذفت كل المنبهات", Toast.LENGTH_LONG).show()
                }) { Text("نعم، احذف الكل", color = Color(0xFFC62828)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) {
                    Text("إلغاء", color = palette.accent)
                }
            }
        )
    }
}

/** زر صغير لحذف كل المنبهات في الرئيسية: ضغطتان، الثانية تأكيد الحذف. */
@Composable
fun DeleteAllSmallRow(palette: Palette, count: Int, onAlarmsChanged: () -> Unit) {
    val ctx = LocalContext.current
    var armed by remember { mutableStateOf(false) }
    // إن لم يضغط الثانية خلال 4 ثوانٍ يرجع الزر لحالته
    LaunchedEffect(armed) {
        if (armed) { kotlinx.coroutines.delay(4000); armed = false }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text("منبهاتك ($count)", style = MaterialTheme.typography.titleMedium,
            color = palette.onSky)
        if (count > 0) TextButton(onClick = {
            if (!armed) {
                armed = true
                Toast.makeText(ctx, "اضغط مرة ثانية لحذف كل المنبهات نهائيًا",
                    Toast.LENGTH_SHORT).show()
            } else {
                Store.loadAlarms(ctx).forEach { Scheduler.cancel(ctx, it) }
                Store.saveAlarms(ctx, emptyList())
                armed = false; onAlarmsChanged()
                Toast.makeText(ctx, "حُذفت كل المنبهات", Toast.LENGTH_LONG).show()
            }
        }) {
            Icon(Icons.Filled.DeleteForever, null,
                tint = if (armed) Color.White else Color(0xFFE57373),
                modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (armed) "اضغط ثانية للحذف!" else "حذف الكل",
                color = if (armed) Color(0xFFFF5252) else Color(0xFFE57373))
        }
    }
}

/** تنبيه تحديث تلقائي خفيف في الرئيسية عند وجود إصدار أحدث. */
@Composable
fun UpdateBanner(palette: Palette) {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { UpdateChecker.checkDaily(ctx) { msg = it } }
    if (msg.isEmpty()) return
    SoftCard(palette) {
        Text(msg, style = MaterialTheme.typography.titleMedium, color = palette.onSky)
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { UpdateChecker.openDownload(ctx) },
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        ) { Text("تنزيل التحديث", color = Color.White) }
        TextButton(onClick = { msg = "" }, modifier = Modifier.fillMaxWidth()) {
            Text("لاحقًا", color = palette.onSkyMuted)
        }
    }
}
