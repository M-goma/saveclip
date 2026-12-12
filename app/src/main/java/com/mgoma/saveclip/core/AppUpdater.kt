package com.mgoma.saveclip.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val version: String, val url: String, val sizeBytes: Long)

sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck
    data class Available(val info: UpdateInfo) : UpdateCheck
    /** Network failure, repo not public, or no release published yet. */
    data object Unavailable : UpdateCheck
}

/** Checks the latest GitHub release of the app and installs its APK. The repo must be public for this to work. */
object AppUpdater {
    const val REPO = "M-goma/saveclip"

    /** True when [remote] (like "v1.2.0") is a higher version than [local] (like "1.1.0"). */
    fun isNewer(remote: String, local: String): Boolean {
        fun parts(s: String) = s.trim().removePrefix("v").removePrefix("V").split('.', '-').mapNotNull { it.toIntOrNull() }
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Picks the APK asset that matches this phone's CPU out of a GitHub "latest release" JSON document. */
    fun parseRelease(json: String, abis: List<String>): UpdateInfo? = runCatching {
        val root = JSONObject(json)
        val tag = root.getString("tag_name")
        val assets = root.getJSONArray("assets")
        val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
            .filter { it.getString("name").endsWith(".apk", ignoreCase = true) }
        for (abi in abis) {
            val key = when {
                abi.startsWith("arm64") -> "arm64"
                abi.startsWith("armeabi") -> "armv7"
                else -> abi
            }
            val a = apks.firstOrNull { it.getString("name").contains(key, ignoreCase = true) } ?: continue
            return@runCatching UpdateInfo(tag, a.getString("browser_download_url"), a.optLong("size", 0L))
        }
        null
    }.getOrNull()

    suspend fun check(currentVersion: String, abis: List<String>): UpdateCheck = withContext(Dispatchers.IO) {
        try {
            val conn = (URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SaveClip")
            }
            try {
                if (conn.responseCode != 200) return@withContext UpdateCheck.Unavailable
                val info = parseRelease(conn.inputStream.bufferedReader().readText(), abis)
                    ?: return@withContext UpdateCheck.Unavailable
                if (isNewer(info.version, currentVersion)) UpdateCheck.Available(info) else UpdateCheck.UpToDate
            } finally {
                conn.disconnect()
            }
        } catch (e: Throwable) {
            UpdateCheck.Unavailable
        }
    }

    suspend fun download(ctx: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "SaveClip-${info.version.removePrefix("v")}.apk")
        val conn = (URL(info.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SaveClip")
        }
        try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            var done = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                        }
                    }
                }
            }
            if (total > 0 && done != total) error("Incomplete download")
        } catch (e: Throwable) {
            out.delete()
            throw e
        } finally {
            conn.disconnect()
        }
        out
    }

    /** Opens the system installer. Returns false when the user must first allow installs from this app. */
    fun install(ctx: Context, apk: File): Boolean {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
