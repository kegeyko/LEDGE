package com.ledge.app.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.ledge.app.BuildConfig
import com.ledge.app.data.LedgePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data class UpToDate(val currentVersion: String) : UpdateState()
    data class Available(
        val version: String,
        val notes: String,
        val browserUrl: String,
        val apiAssetUrl: String,
        val sizeBytes: Long
    ) : UpdateState()
    data class Downloading(val progress: Float, val version: String) : UpdateState()
    data class ReadyToInstall(val file: File, val version: String) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

class AppUpdater(
    private val context: Context,
    private val preferences: LedgePreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var lastAvailable: UpdateState.Available? = null

    fun checkForUpdate(silent: Boolean = false) {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        if (!silent) {
            _state.value = UpdateState.Checking
        }

        scope.launch {
            runCatching {
                val url = URL("https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "LEDGE-Android/${BuildConfig.VERSION_NAME}")
                    preferences.githubToken?.takeIf { it.isNotBlank() }?.let { token ->
                        setRequestProperty("Authorization", "Bearer $token")
                    }
                }

                val code = conn.responseCode
                if (code == 404) {
                    throw IllegalStateException("Release bulunamadı. Repo gizliyse Ayarlar'dan GitHub token ekle veya repoyu public yap.")
                }
                if (code == 401 || code == 403) {
                    throw IllegalStateException("GitHub erişimi reddedildi ($code). Token gerekli veya süre dolmuş.")
                }
                if (code !in 200..299) {
                    throw IllegalStateException("Güncelleme kontrolü başarısız ($code).")
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val notes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets") ?: throw IllegalStateException("Release içinde APK bulunamadı.")

                var browserUrl = ""
                var apiAssetUrl = ""
                var sizeBytes = 0L
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        browserUrl = asset.optString("browser_download_url", "")
                        apiAssetUrl = asset.optString("url", "")
                        sizeBytes = asset.optLong("size", 0L)
                        break
                    }
                }

                if (browserUrl.isEmpty() && apiAssetUrl.isEmpty()) {
                    throw IllegalStateException("Release içinde indirilebilir .apk dosyası yok.")
                }

                val remoteVer = tagName.removePrefix("v").removePrefix("V")
                if (isNewerVersion(remoteVer, BuildConfig.VERSION_NAME)) {
                    val info = UpdateState.Available(
                        version = remoteVer,
                        notes = notes,
                        browserUrl = browserUrl,
                        apiAssetUrl = apiAssetUrl,
                        sizeBytes = sizeBytes
                    )
                    lastAvailable = info
                    _state.value = info
                } else if (!silent) {
                    _state.value = UpdateState.UpToDate(BuildConfig.VERSION_NAME)
                }
            }.onFailure { err ->
                if (!silent) {
                    _state.value = UpdateState.Error(err.message ?: "Bağlantı hatası.")
                }
            }
        }
    }

    fun downloadAndInstall(activityContext: Context) {
        val available = lastAvailable ?: (_state.value as? UpdateState.Available) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activityContext.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activityContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            activityContext.startActivity(permIntent)
            _state.value = UpdateState.Error("Bilinmeyen uygulamaları yükleme iznini açıp tekrar 'Güncelle'ye dokun.")
            return
        }

        _state.value = UpdateState.Downloading(0f, available.version)
        scope.launch {
            runCatching {
                val token = preferences.githubToken?.takeIf { it.isNotBlank() }
                val targetUrl = if (token != null && available.apiAssetUrl.isNotEmpty()) {
                    available.apiAssetUrl
                } else {
                    available.browserUrl
                }

                val conn = openFollowRedirects(targetUrl, token)
                val total = conn.contentLengthLong.takeIf { it > 0L } ?: available.sizeBytes

                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, "LEDGE.apk")
                if (apkFile.exists()) apkFile.delete()

                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    _state.value = UpdateState.Downloading(pct / 100f, available.version)
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                _state.value = UpdateState.ReadyToInstall(apkFile, available.version)
                withContext(Dispatchers.Main) {
                    launchInstaller(activityContext, apkFile)
                }
            }.onFailure { err ->
                _state.value = UpdateState.Error("İndirme hatası: ${err.message}")
            }
        }
    }

    fun installExisting(activityContext: Context) {
        val ready = _state.value as? UpdateState.ReadyToInstall ?: return
        if (ready.file.exists()) {
            launchInstaller(activityContext, ready.file)
        }
    }

    private fun openFollowRedirects(startUrl: String, token: String?): HttpURLConnection {
        var currentUrl = startUrl
        var sendAuth = token != null
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "LEDGE-Android/${BuildConfig.VERSION_NAME}")
                if (sendAuth && token != null) {
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/octet-stream")
                }
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val loc = conn.getHeaderField("Location") ?: throw IllegalStateException("Yönlendirme hatası")
                conn.disconnect()
                // Do NOT forward GitHub Authorization header to S3/Azure blob storage!
                sendAuth = false
                currentUrl = loc
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IllegalStateException("HTTP $code")
            }
        }
        throw IllegalStateException("Çok fazla yönlendirme")
    }

    private fun launchInstaller(activityContext: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            activityContext,
            "${activityContext.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activityContext.startActivity(intent)
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    companion object {
        private const val REPO_OWNER = "kegeyko"
        private const val REPO_NAME = "LEDGE"
    }
}
