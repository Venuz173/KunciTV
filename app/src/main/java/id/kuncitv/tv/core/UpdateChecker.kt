package id.kuncitv.tv.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import id.kuncitv.tv.BuildConfig
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val apkUrl: String?,
    val apkName: String?,
    val releaseUrl: String,
    val notes: String
)

object UpdateChecker {
    private const val TAG = "UpdateChecker"
    private const val LATEST_API = "https://api.github.com/repos/Venuz173/KunciTV/releases/latest"
    const val RELEASES_URL = "https://github.com/Venuz173/KunciTV/releases/latest"

    fun check(): Result<UpdateInfo> {
        return try {
            val conn = (URL(LATEST_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "KunciTV/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                return Result.failure(IllegalStateException("HTTP $code dari GitHub"))
            }

            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            val latest = tag.trimStart('v', 'V').ifBlank { BuildConfig.VERSION_NAME }
            val htmlUrl = json.optString("html_url", RELEASES_URL).ifBlank { RELEASES_URL }
            val notes = json.optString("body", "").trim()

            var apkUrl: String? = null
            var apkName: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkName = name
                        apkUrl = a.optString("browser_download_url", "").ifBlank { null }
                        break
                    }
                }
            }

            val current = BuildConfig.VERSION_NAME
            val hasUpdate = compareVersions(latest, current) > 0
            Result.success(
                UpdateInfo(
                    currentVersion = current,
                    latestVersion = latest,
                    hasUpdate = hasUpdate,
                    apkUrl = apkUrl,
                    apkName = apkName,
                    releaseUrl = htmlUrl,
                    notes = notes
                )
            )
        } catch (t: Throwable) {
            Log.w(TAG, "check failed: ${t.message}")
            Result.failure(t)
        }
    }

    fun downloadApk(ctx: Context, apkUrl: String, apkName: String): Result<File> {
        return try {
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val safeName = apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(dir, safeName.ifBlank { "KunciTV-update.apk" })

            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", "KunciTV/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return Result.failure(IllegalStateException("Gagal mengunduh APK (HTTP $code)"))
            }

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(target).use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                }
            }
            conn.disconnect()
            Result.success(target)
        } catch (t: Throwable) {
            Log.w(TAG, "downloadApk failed: ${t.message}")
            Result.failure(t)
        }
    }

    fun buildInstallIntent(ctx: Context, apkFile: File): Intent {
        val uri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apkFile)
        } else {
            Uri.fromFile(apkFile)
        }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    internal fun compareVersions(a: String, b: String): Int {
        val pa = a.trimStart('v', 'V').split('.').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val pb = b.trimStart('v', 'V').split('.').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
