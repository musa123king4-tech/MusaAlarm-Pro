import java.net.HttpURLConnection
import java.net.URL

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.musa.alarmpro"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.musa.alarmpro"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    // Jetpack Compose (متوافق مع Kotlin 1.9.24 / compileSdk 34)
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
}

// تسجيلات حقيقية مرخصة تُجلب وقت البناء (لا ملفات ثنائية في GitHub). المصادر والرخص في README.
val alarmSounds = mapOf(
    "adhan.mp3" to "https://upload.wikimedia.org/wikipedia/commons/transcoded/b/b0/Beautiful_adhan.ogg/Beautiful_adhan.ogg.mp3",
    "bell.ogg" to "https://upload.wikimedia.org/wikipedia/commons/9/9a/Old_school_bell_1.ogg",
    "whistle.ogg" to "https://upload.wikimedia.org/wikipedia/commons/transcoded/7/7d/218318_splicesound_referee-whistle-blow-gymnasium.wav/218318_splicesound_referee-whistle-blow-gymnasium.wav.ogg",
    "rooster.mp3" to "https://upload.wikimedia.org/wikipedia/commons/transcoded/0/0d/Medium_rooster_crowing.ogg/Medium_rooster_crowing.ogg.mp3",
    "alarm.ogg" to "https://upload.wikimedia.org/wikipedia/commons/a/ae/American_police_siren_i.ogg",
    "birds.ogg" to "https://upload.wikimedia.org/wikipedia/commons/0/0e/Gentle_breeze_and_birds_singing.ogg",
    "rain.ogg" to "https://upload.wikimedia.org/wikipedia/commons/3/3d/Rain.ogg",
    "sea.mp3" to "https://upload.wikimedia.org/wikipedia/commons/transcoded/7/73/On_a_pebble_beach.ogg/On_a_pebble_beach.ogg.mp3"
)
val generatedRes = layout.buildDirectory.dir("generated/alarmSounds/res")
val downloadAlarmSounds by tasks.registering {
    outputs.dir(generatedRes)
    doLast {
        val rawDir = generatedRes.get().dir("raw").asFile.apply { mkdirs() }
        alarmSounds.forEach { (name, url) ->
            val out = rawDir.resolve(name)
            if (out.exists() && out.length() > 10000) return@forEach
            var lastError: Exception? = null
            for (attempt in 1..6) {
                try {
                    val conn = URL(url).openConnection() as HttpURLConnection
                    conn.connectTimeout = 30000; conn.readTimeout = 60000
                    conn.setRequestProperty("User-Agent", "MusaAlarmPro/1.0 (personal alarm app; build-time fetch of licensed sounds)")
                    if (conn.responseCode == 429 || conn.responseCode >= 500) {
                        val wait = (conn.getHeaderField("Retry-After")?.toLongOrNull() ?: (attempt * 15L)).coerceIn(10, 120)
                        conn.disconnect(); Thread.sleep(wait * 1000); continue
                    }
                    check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode} for $name" }
                    conn.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
                    lastError = null; break
                } catch (e: Exception) { lastError = e; Thread.sleep(attempt * 10000L) }
            }
            if (lastError != null) throw lastError
            check(out.length() > 10000) { "فشل جلب التسجيل: $name" }
            Thread.sleep(3000)
        }
    }
}
android.sourceSets.getByName("main").res.srcDir(generatedRes)
tasks.named("preBuild") { dependsOn(downloadAlarmSounds) }
