package com.kael.notenapp.update

import android.content.Context
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val tag: String,
    val versionName: String,
    val apkUrl: String,
    val apkName: String,
)

object UpdateChecker {
    private const val REPO = "gaker19sc/EinsKomma"
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** GitHub-Releases-API abrufen; gibt das neueste Release mit APK-Asset zurück. */
    fun fetchLatest(): UpdateInfo? = try {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$REPO/releases/latest")
            .header("User-Agent", "EinsKomma-Android")
            .header("Accept", "application/vnd.github+json")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val json = JsonParser.parseString(resp.body?.string()).asJsonObject
            val tag = json.get("tag_name")?.asString ?: return null
            val assets = json.getAsJsonArray("assets")
            var apkUrl: String? = null
            var apkName: String? = null
            for (i in 0 until assets.size()) {
                val a = assets.get(i).asJsonObject
                val name = a.get("name")?.asString ?: continue
                if (name.endsWith(".apk")) {
                    apkUrl = a.get("browser_download_url")?.asString
                    apkName = name
                    // app-release.apk bevorzugen, sonst erster Treffer
                    if (name.contains("release")) break
                }
            }
            if (apkUrl == null || apkName == null) return null
            UpdateInfo(tag = tag, versionName = tag.removePrefix("v"), apkUrl = apkUrl, apkName = apkName)
        }
    } catch (_: Exception) {
        null
    }

    /** True, wenn latest numerisch neuer als current ist ("1.0.2" > "1.0.1"). */
    fun isNewer(latest: String, current: String): Boolean {
        val l = latest.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val c = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(l.size, c.size)) {
            val lv = if (i < l.size) l[i] else 0
            val cv = if (i < c.size) c[i] else 0
            if (lv != cv) return lv > cv
        }
        return false
    }

    /** APK in den App-Speicher laden; gibt die Zieldatei zurück. */
    fun download(context: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File {
        val dir = File(context.getExternalFilesDir(null), "updates").apply { mkdirs() }
        val target = File(dir, info.apkName)
        val req = Request.Builder().url(info.apkUrl).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Download fehlgeschlagen: ${resp.code}")
            val body = resp.body ?: error("Kein Body")
            val total = body.contentLength()
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buf = ByteArray(16384)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
        }
        return target
    }
}