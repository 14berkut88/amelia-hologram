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
 * The single update source for the app: version.json in the public updates repo.
 * It only opens the download URL; Android installation remains a user action.
 */
object UpdateChecker {
    private const val MANIFEST_URL =
        "https://raw.githubusercontent.com/14berkut88/amelia-hologram-updates/main/version.json"

    data class Result(
        val updateAvailable: Boolean,
        val currentVersion: String,
        val latestVersion: String?,
        val downloadUrl: String?,
        val message: String
    )

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun check(context: Context, callback: (Result) -> Unit) {
        val appContext = context.applicationContext
        executor.execute {
            val current = runCatching {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
                    ?: "0.0.0"
            }.getOrDefault("0.0.0")

            val result = try {
                val connection = (URL(MANIFEST_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "Amelia-Hologram-Android")
                }

                try {
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        error("Сервер обновлений ответил HTTP $status")
                    }

                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val manifest = JSONObject(body)
                    val latest = manifest.getString("version").trim()
                    require(latest.matches(Regex("\\d+(\\.\\d+){1,3}"))) {
                        "Некорректный номер версии в version.json"
                    }

                    val downloadUrl = manifest.getString("releaseUrl").trim()
                    val parsedUrl = Uri.parse(downloadUrl)
                    require(parsedUrl.scheme == "https" && !parsedUrl.host.isNullOrBlank()) {
                        "Некорректная HTTPS-ссылка загрузки"
                    }

                    val newer = compareVersions(latest, current) > 0
                    Result(
                        updateAvailable = newer,
                        currentVersion = current,
                        latestVersion = latest,
                        downloadUrl = downloadUrl,
                        message = if (newer) {
                            "Доступна новая версия $latest"
                        } else {
                            "Амелька обновлена · версия $current"
                        }
                    )
                } finally {
                    connection.disconnect()
                }
            } catch (error: Exception) {
                Result(
                    updateAvailable = false,
                    currentVersion = current,
                    latestVersion = null,
                    downloadUrl = null,
                    message = "Не удалось проверить обновления: ${error.message ?: "ошибка сети"}"
                )
            }

            mainHandler.post { callback(result) }
        }
    }

    fun openDownload(context: Context, url: String) {
        val parsed = Uri.parse(url)
        require(parsed.scheme == "https" && !parsed.host.isNullOrBlank()) {
            "Разрешены только корректные HTTPS-ссылки"
        }
        val intent = Intent(Intent.ACTION_VIEW, parsed).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun compareVersions(leftVersion: String, rightVersion: String): Int {
        val left = leftVersion.split('.').map { it.toIntOrNull() ?: 0 }
        val right = rightVersion.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(left.size, right.size)) {
            val comparison = left.getOrElse(index) { 0 }
                .compareTo(right.getOrElse(index) { 0 })
            if (comparison != 0) return comparison
        }
        return 0
    }
}
