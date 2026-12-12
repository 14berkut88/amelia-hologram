package com.amelia.hologram

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Checks the latest GitHub Release.
 * It does not silently install APKs: Android requires user confirmation.
 */
object UpdateChecker {
    private const val RELEASE_API =
        "https://api.github.com/repos/14berkut88/amelia-hologram/releases/latest"

    data class Result(
        val updateAvailable: Boolean,
        val latestVersion: String?,
        val releaseUrl: String?,
        val message: String
    )

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun check(context: Context, callback: (Result) -> Unit) {
        val appContext = context.applicationContext
        executor.execute {
            val result = try {
                val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Amelia-Hologram-Android")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()

                val json = JSONObject(body)
                val tag = json.optString("tag_name").removePrefix("v")
                val htmlUrl = json.optString("html_url")
                val current = appContext.packageManager
                    .getPackageInfo(appContext.packageName, 0)
                    .versionName.orEmpty()

                val newer = compareVersions(tag, current) > 0
                Result(
                    updateAvailable = newer,
                    latestVersion = tag,
                    releaseUrl = htmlUrl,
                    message = if (newer) "Доступна версия $tag" else "Установлена актуальная версия"
                )
            } catch (e: Exception) {
                Result(false, null, null, "Не удалось проверить обновления: ${e.message ?: "ошибка сети"}")
            }

            main.post { callback(result) }
        }
    }

    fun openRelease(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        val right = b.removePrefix("v").split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(left.size, right.size)) {
            val x = left.getOrElse(i) { 0 }
            val y = right.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
