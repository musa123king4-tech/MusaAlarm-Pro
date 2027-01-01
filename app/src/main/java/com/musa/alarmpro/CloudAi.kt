package com.musa.alarmpro

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// ===== ذكاء سحابي اختياري بمفتاح موسى الخاص (Gemini) =====
// المفتاح يُحفظ مشفرًا بمفتاح AES داخل Android Keystore على الجهاز فقط،
// ولا يدخل الكود أو المستودع أبدًا، ولا يُعرض كاملًا بعد الحفظ.

object CloudAiKey {
    private const val ALIAS = "musa_alarm_cloud_ai"
    private const val PREF = "cloud_ai_key_enc"

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build()
        )
        return gen.generateKey()
    }

    fun save(ctx: Context, key: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val enc = cipher.doFinal(key.trim().toByteArray(Charsets.UTF_8))
        val stored = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(enc, Base64.NO_WRAP)
        Store.setStr(ctx, PREF, stored)
    }

    fun load(ctx: Context): String {
        val stored = Store.str(ctx, PREF)
        if (stored.isEmpty() || !stored.contains(":")) return ""
        return try {
            val (ivB64, encB64) = stored.split(":", limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, secretKey(),
                GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(encB64, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) { "" }
    }

    fun has(ctx: Context) = load(ctx).isNotEmpty()
    fun clear(ctx: Context) = Store.setStr(ctx, PREF, "")
    /** تلميح آمن: آخر 4 أحرف فقط. */
    fun hint(ctx: Context): String {
        val k = load(ctx)
        return if (k.length >= 4) "••••" + k.takeLast(4) else ""
    }
}

object CloudAi {
    // نماذج تُجرَّب بالترتيب حتى ينجح واحد (توفرها يختلف حسب الحساب/المشروع)
    private val MODELS = listOf("gemini-2.5-flash", "gemini-flash-latest", "gemini-2.0-flash")
    private fun endpoint(model: String) =
        "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

    /** آخر منبه أُنشئ/عُدّل من الأوامر، حتى يعدّله الأمر التالي بدل إنشاء جديد. */
    fun rememberLastAlarm(ctx: Context, id: Long) =
        Store.setStr(ctx, "ai_last_alarm_id", id.toString())

    fun lastAlarm(ctx: Context): AlarmItem? {
        val id = Store.str(ctx, "ai_last_alarm_id").toLongOrNull() ?: return null
        return Store.get(ctx, id)
    }

    private fun postOnce(model: String, key: String, body: JSONObject): JSONObject {
        val conn = URL(endpoint(model)).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 20000; conn.readTimeout = 30000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key.trim())
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText().orEmpty()
        conn.disconnect()
        if (code !in 200..299) {
            val msg = runCatching {
                JSONObject(text).optJSONObject("error")?.optString("message").orEmpty()
            }.getOrDefault("").replace(key.trim(), "•••").take(180)
            throw IllegalStateException("HTTP $code ($model)" + if (msg.isNotBlank()) ": $msg" else "")
        }
        return JSONObject(text)
    }

    /** يجرّب النماذج بالترتيب؛ يرمي آخر خطأ حقيقي إن فشلت كلها. */
    private fun post(key: String, body: JSONObject): JSONObject {
        var last: Exception? = null
        for (model in MODELS) {
            try { return postOnce(model, key, body) }
            catch (e: Exception) { last = e }
        }
        throw last ?: IllegalStateException("تعذر الاتصال")
    }

    /** اختبار اتصال بسيط بالمفتاح. يُستدعى من خيط خلفي. */
    /** يرجع رسالة نجاح أو سبب الفشل الحقيقي باختصار (دون المفتاح). */
    fun testConnection(key: String): String {
        val body = JSONObject().put(
            "contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "قل: تمام")))
            )
        ).put("generationConfig", JSONObject().put("maxOutputTokens", 16))
        return try {
            val r = post(key, body)
            if (r.optJSONArray("candidates")?.length()?.let { it > 0 } == true)
                "الاتصال يعمل، الذكاء السحابي جاهز"
            else "وصل رد بلا محتوى — جرّب مرة ثانية"
        } catch (e: Exception) {
            "تعذر الاتصال: " + (e.message ?: e.javaClass.simpleName).take(220)
        }
    }

    private fun systemPrompt(ctx: Context): String {
        val now = SimpleDateFormat("EEEE yyyy-MM-dd HH:mm", Locale("ar")).format(Calendar.getInstance().time)
        val alarms = Store.loadAlarms(ctx).joinToString("\n") { a ->
            "- id=${a.id} «${a.label}» ${a.timeText()} ${a.daysText()} مهمة=${a.task.name}" +
                (if (a.prayerName.isNotEmpty()) " صلاة=${a.prayerName} إزاحة=${a.prayerOffsetMin}" else "") +
                (if (a.adhkarMode.isNotEmpty()) " أذكار=${a.adhkarMode}" else "") +
                (if (a.enabled) "" else " (مطفأ)")
        }.ifEmpty { "لا منبهات" }
        val last = lastAlarm(ctx)
        val history = Store.str(ctx, "ai_history")
        return """
أنت مساعد منبه عربي. حوّل أمر المستخدم إلى فعل واحد بصيغة JSON فقط دون أي نص خارجها.
الوقت الآن: $now (توقيت الجهاز).
المنبهات الحالية:
$alarms
آخر منبه تعامل معه المستخدم: ${last?.let { "id=${it.id} «${it.label}» ${it.timeText()}" } ?: "لا يوجد"}
محادثة سابقة (أحدثها آخر سطر):
$history

القواعد:
- إذا دلّ الأمر على تعديل منبه قائم أو آخر منبه («خلها 6 بدل 5»، «أضف مهمة حساب»، «غيّر اسمه»، «قدّمه نص ساعة») فالفعل modify مع targetId لذلك المنبه، ولا تنشئ منبهًا جديدًا.
- لا تنشئ منبهًا جديدًا (create) إلا إذا طلب منبهًا/قيلولة/أذكار صراحة أو لم يوجد ما يُعدَّل.
- الإلغاء/الإطفاء/الحذف: cancel مع targetId أو targetLabel.
- القيلولة: nap مع napMinutes. المربوط بصلاة: prayerName من Fajr/Dhuhr/Asr/Maghrib/Isha وprayerOffsetMin (قبل سالب).
- الأذكار: adhkarMode morning/evening.
- hour بنظام 24 ساعة دائمًا. daysMask: bit0 الأحد..bit6 السبت، 0 مرة واحدة، 127 كل يوم.
- task من: NONE, MATH, PHRASE, SHAKE, MEMORY, STEPS, QR.
- summary جملة عربية قصيرة تصف ما سيحدث للمستخدم قبل التأكيد.
الصيغة: {"action":"create|modify|cancel|nap","targetId":0,"targetLabel":"","hour":7,"minute":0,"label":"","daysMask":0,"task":"","prayerName":"","prayerOffsetMin":0,"adhkarMode":"","napMinutes":0,"summary":""}
للتعديل املأ فقط الحقول المتغيرة واترك الباقي فارغًا أو -1 للأرقام.
""".trimIndent()
    }

    /**
     * يرسل الأمر إلى Gemini ويرجع VoiceResult جاهزًا للتأكيد المرئي.
     * يُستدعى من خيط خلفي. يرمي استثناء عند فشل الشبكة/المفتاح ليرجع المستدعي للمحلي.
     */
    fun parse(ctx: Context, raw: String): VoiceResult {
        val key = CloudAiKey.load(ctx)
        check(key.isNotEmpty()) { "لا مفتاح" }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", systemPrompt(ctx)))))
            .put("contents", JSONArray().put(JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", raw)))))
            .put("generationConfig", JSONObject()
                .put("responseMimeType", "application/json")
                .put("temperature", 0.1))
        val r = post(key, body)
        val text = r.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
            ?.optString("text").orEmpty()
        check(text.isNotBlank()) { "رد فارغ" }
        val o = JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1))
        val summary = o.optString("summary").ifBlank { "أمر سحابي" }
        val result = when (o.optString("action")) {
            "create" -> VoiceResult.Create(buildAlarm(ctx, o, null), summary)
            "modify" -> {
                val target = findTarget(ctx, o) ?: lastAlarm(ctx)
                    ?: return VoiceResult.Unknown("ما لقيت منبهًا أعدّله — قل «حط منبه» أولًا")
                VoiceResult.Create(buildAlarm(ctx, o, target), summary)
            }
            "nap" -> {
                val mins = o.optInt("napMinutes", 20).coerceIn(1, 720)
                val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, mins) }
                val a = AlarmItem(
                    hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE),
                    label = o.optString("label").ifBlank { "قيلولة $mins دقيقة" },
                    task = TaskType.NONE, melody = Melody.BIRDS
                )
                VoiceResult.Create(a, summary.ifBlank { "قيلولة $mins دقيقة" })
            }
            "cancel" -> {
                val target = findTarget(ctx, o)
                if (target == null) VoiceResult.Unknown("ما لقيت منبهًا يطابق أمرك")
                else VoiceResult.Cancel(listOf(target), summary)
            }
            else -> VoiceResult.Unknown(summary)
        }
        // سياق محادثة قصير للأمر التالي
        val hist = (Store.str(ctx, "ai_history") + "\nالمستخدم: $raw\nالمساعد: $summary")
            .lines().takeLast(8).joinToString("\n")
        Store.setStr(ctx, "ai_history", hist)
        return result
    }

    private fun findTarget(ctx: Context, o: JSONObject): AlarmItem? {
        val id = o.optLong("targetId", 0)
        if (id != 0L) Store.get(ctx, id)?.let { return it }
        val label = o.optString("targetLabel")
        if (label.isNotBlank()) {
            val n = VoiceCommands.normalize(label)
            Store.loadAlarms(ctx).firstOrNull {
                VoiceCommands.normalize(it.label).contains(n) || n.contains(VoiceCommands.normalize(it.label))
            }?.let { return it }
        }
        return null
    }

    /** يبني منبهًا جديدًا أو يطبّق الحقول المتغيرة على منبه قائم (نفس id فيُحدَّث لا يُكرَّر). */
    private fun buildAlarm(ctx: Context, o: JSONObject, base: AlarmItem?): AlarmItem {
        val a = base?.copy() ?: AlarmItem()
        o.optInt("hour", -1).takeIf { it in 0..23 }?.let { a.hour = it }
        o.optInt("minute", -1).takeIf { it in 0..59 }?.let { a.minute = it }
        o.optString("label").takeIf { it.isNotBlank() }?.let { a.label = it }
        o.optInt("daysMask", -1).takeIf { it in 0..127 }?.let { a.daysMask = it }
        o.optString("task").takeIf { it.isNotBlank() }?.let { t ->
            runCatching { TaskType.valueOf(t) }.getOrNull()?.let { a.task = it }
        }
        if (o.has("prayerName")) a.prayerName = o.optString("prayerName")
        o.optInt("prayerOffsetMin", Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
            ?.let { a.prayerOffsetMin = it.coerceIn(-180, 180) }
        if (o.has("adhkarMode")) a.adhkarMode = o.optString("adhkarMode")
        a.enabled = true
        if (a.prayerName.isNotEmpty()) {
            PrayerTimes.cachedTrigger(a.prayerName, a.prayerOffsetMin, System.currentTimeMillis())
                .takeIf { it > 0 }?.let { trig ->
                    val c = Calendar.getInstance().apply { timeInMillis = trig }
                    a.hour = c.get(Calendar.HOUR_OF_DAY); a.minute = c.get(Calendar.MINUTE)
                }
        }
        return a
    }
}

// ===== قسم الإعدادات: الذكاء السحابي =====

@Composable
fun CloudAiSettingsCard(palette: Palette) {
    val ctx = LocalContext.current
    var hasKey by remember { mutableStateOf(CloudAiKey.has(ctx)) }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    SoftCard(palette) {
        CardHead(palette, Icons.Filled.Cloud, "الذكاء السحابي",
            "اختياري — يحتاج مفتاح Gemini API مجاني من Google AI Studio")
        Spacer(Modifier.height(10.dp))
        Text(
            "بالمفتاح يفهم المساعد أوامرك المتتابعة ويعدّل آخر منبه بدل إنشاء جديد. " +
                "المفتاح يُحفظ مشفرًا على جهازك فقط ولا يظهر كاملًا، وبدونه يعمل الذكاء المحلي.",
            style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted
        )
        Spacer(Modifier.height(12.dp))
        if (hasKey) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("المفتاح محفوظ ${CloudAiKey.hint(ctx)}",
                    style = MaterialTheme.typography.titleMedium, color = palette.onSky)
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        busy = true; status = "جارٍ اختبار الاتصال…"
                        Thread {
                            val result = CloudAi.testConnection(CloudAiKey.load(ctx))
                            android.os.Handler(ctx.mainLooper).post {
                                busy = false; status = result
                            }
                        }.start()
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
                ) { Text("اختبار الاتصال", color = Color.White) }
                TextButton(onClick = {
                    CloudAiKey.clear(ctx); hasKey = false; status = "حُذف المفتاح، رجع الذكاء المحلي"
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Delete, null, tint = Color(0xFFD32F2F), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("حذف المفتاح", color = Color(0xFFD32F2F))
                }
            }
        } else {
            Button(
                onClick = {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://aistudio.google.com/apikey")))
                    } catch (_: Exception) {
                        Toast.makeText(ctx, "افتح aistudio.google.com/apikey", Toast.LENGTH_LONG).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("احصل على مفتاح مجاني من AI Studio", color = Color.White)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                label = { Text("مفتاح Gemini API") },
                placeholder = { Text("الصقه هنا") },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.onSky, unfocusedTextColor = palette.onSky,
                    focusedBorderColor = palette.accent, unfocusedBorderColor = palette.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    if (input.trim().length < 10) {
                        status = "المفتاح قصير جدًا — تأكد أنك نسخته كاملًا"
                    } else {
                        runCatching { CloudAiKey.save(ctx, input) }
                            .onSuccess {
                                input = ""; hasKey = true
                                status = "حُفظ مشفرًا على جهازك. جرّب اختبار الاتصال"
                            }
                            .onFailure { status = "تعذر حفظ المفتاح على هذا الجهاز" }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("حفظ المفتاح مشفرًا", color = Color.White)
            }
        }
        if (status.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(status, style = MaterialTheme.typography.bodyMedium, color = palette.accent)
        }
    }
}
