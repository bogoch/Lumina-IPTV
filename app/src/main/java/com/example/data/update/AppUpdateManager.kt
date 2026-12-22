package com.example.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.net.stringLimited
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/** A newer build published as a release in [BuildConfig.UPDATE_REPO]. */
data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    /** SHA-256 of the APK as GitHub reports it (lowercase hex), or null when it doesn't. */
    val apkSha256: String? = null
)

sealed interface AppUpdateState {
    /** No release source configured for this build (local builds). */
    data object NotConfigured : AppUpdateState
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val checkedAtMs: Long) : AppUpdateState
    data class Available(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(val info: AppUpdateInfo, val progress: Float?) : AppUpdateState
    data class ReadyToInstall(val info: AppUpdateInfo, val apk: File) : AppUpdateState
    data class Failed(val message: String, val info: AppUpdateInfo?) : AppUpdateState
}

/**
 * Checks the release repository for a newer signed APK, downloads it and hands it to the
 * system installer. The APK must have the same package name and signing key to update in place,
 * which the system installer enforces; we additionally verify the package name and version code
 * before offering installation.
 */
object AppUpdateManager {
    private const val TAG = "AppUpdate"
    private const val PREFS = "lumina_app_update"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_SNOOZED_VERSION = "snoozed_version"
    private const val KEY_SNOOZED_UNTIL_MS = "snoozed_until_ms"
    // Short throttle: every app open checks, but coming back to the app twice in a few
    // minutes doesn't hit GitHub twice.
    internal const val AUTO_CHECK_INTERVAL_MS = 15 * 60 * 1000L
    private const val SNOOZE_MS = 24 * 60 * 60 * 1000L
    private const val APK_MIME = "application/vnd.android.package-archive"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var cleanedUp = false
    private var checkedThisProcess = false

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val isConfigured: Boolean get() = BuildConfig.UPDATE_REPO.isNotBlank()

    private val _state = MutableStateFlow<AppUpdateState>(
        if (isConfigured) AppUpdateState.Idle else AppUpdateState.NotConfigured
    )
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    /** Whether the update dialog should be on screen. */
    private val _dialogVisible = MutableStateFlow(false)
    val dialogVisible: StateFlow<Boolean> = _dialogVisible.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun updatesDir(context: Context) = File(context.applicationContext.cacheDir, "updates")

    /**
     * Runs when the app opens, when it comes back to the screen, and hourly while open.
     * The first call after the app starts always checks; later calls at most every 15 minutes.
     * (Before, a 6-hour gap meant opening the app usually did not check at all.)
     */
    fun checkIfDue(context: Context) {
        if (!isConfigured) return
        if (!cleanedUp) {
            cleanedUp = true
            runCatching { updatesDir(context).deleteRecursively() }
        }
        val last = prefs(context).getLong(KEY_LAST_CHECK_MS, 0L)
        if (!isCheckDue(checkedThisProcess, last, System.currentTimeMillis())) return
        checkedThisProcess = true
        check(context, userInitiated = false)
    }

    internal fun isCheckDue(checkedThisProcess: Boolean, lastCheckMs: Long, nowMs: Long): Boolean =
        !checkedThisProcess || nowMs - lastCheckMs >= AUTO_CHECK_INTERVAL_MS

    fun check(context: Context, userInitiated: Boolean) {
        if (!isConfigured) return
        val current = _state.value
        if (current is AppUpdateState.Checking || current is AppUpdateState.Downloading) return
        val appContext = context.applicationContext
        activeJob = scope.launch {
            _state.value = AppUpdateState.Checking
            val result = runCatching { fetchLatestRelease() }
            prefs(appContext).edit().putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis()).apply()
            result.fold(
                onSuccess = { info ->
                    if (info != null && info.versionCode > BuildConfig.VERSION_CODE) {
                        // Already downloaded this version: keep it ready, don't fetch it again.
                        _state.value = if (current is AppUpdateState.ReadyToInstall &&
                            current.info.versionCode == info.versionCode &&
                            current.apk.exists()
                        ) current else AppUpdateState.Available(info)
                        if (userInitiated || !isSnoozed(appContext, info.versionCode)) {
                            _dialogVisible.value = true
                        }
                    } else {
                        _state.value = AppUpdateState.UpToDate(System.currentTimeMillis())
                    }
                },
                onFailure = { error ->
                    Log.w(TAG, "Update check failed", error)
                    _state.value = if (userInitiated) {
                        AppUpdateState.Failed("לא הצלחנו לבדוק אם יש עדכון. בדוק את החיבור לאינטרנט ונסה שוב.", null)
                    } else {
                        AppUpdateState.Idle
                    }
                }
            )
        }
    }

    fun showDialog() {
        _dialogVisible.value = true
    }

    /** "Not now": hide the dialog and don't pop it automatically for this version for a day. */
    fun snooze(context: Context) {
        _dialogVisible.value = false
        val info = when (val s = _state.value) {
            is AppUpdateState.Available -> s.info
            is AppUpdateState.ReadyToInstall -> s.info
            is AppUpdateState.Failed -> s.info
            else -> null
        }
        if (info != null) {
            prefs(context).edit()
                .putInt(KEY_SNOOZED_VERSION, info.versionCode)
                .putLong(KEY_SNOOZED_UNTIL_MS, System.currentTimeMillis() + SNOOZE_MS)
                .apply()
        }
        if (_state.value is AppUpdateState.Downloading) {
            activeJob?.cancel()
            _state.value = info?.let { AppUpdateState.Available(it) } ?: AppUpdateState.Idle
        }
    }

    private fun isSnoozed(context: Context, versionCode: Int): Boolean {
        val p = prefs(context)
        return p.getInt(KEY_SNOOZED_VERSION, -1) == versionCode &&
            System.currentTimeMillis() < p.getLong(KEY_SNOOZED_UNTIL_MS, 0L)
    }

    /** Downloads the APK (if needed) and opens the system installer. */
    fun downloadAndInstall(context: Context) {
        when (val s = _state.value) {
            is AppUpdateState.ReadyToInstall -> {
                if (s.apk.exists()) launchInstaller(context, s.info, s.apk) else startDownload(context, s.info)
            }
            is AppUpdateState.Available -> startDownload(context, s.info)
            is AppUpdateState.Failed -> {
                val info = s.info
                val apk = pendingApk
                when {
                    info == null -> check(context, true)
                    apk != null && apk.exists() -> launchInstaller(context, info, apk)
                    else -> startDownload(context, info)
                }
            }
            else -> Unit
        }
    }

    private fun startDownload(context: Context, info: AppUpdateInfo) {
        val appContext = context.applicationContext
        // Set before the coroutine starts: a quick second tap now finds "Downloading" and does
        // nothing, instead of starting a second download into the same file.
        if (_state.value is AppUpdateState.Downloading) return
        _state.value = AppUpdateState.Downloading(info, null)
        activeJob = scope.launch {
            val result = runCatching { downloadApk(appContext, info) }
            result.fold(
                onSuccess = { apk ->
                    _state.value = AppUpdateState.ReadyToInstall(info, apk)
                    withContext(Dispatchers.Main) { launchInstaller(context, info, apk) }
                },
                onFailure = { error ->
                    if (!isActive) return@fold
                    Log.w(TAG, "Update download failed", error)
                    _state.value = AppUpdateState.Failed(
                        error.message?.takeIf { error is UpdateException }
                            ?: "ההורדה נכשלה. בדוק את החיבור לאינטרנט ונסה שוב.",
                        info
                    )
                }
            )
        }
    }

    private fun launchInstaller(context: Context, info: AppUpdateInfo, apk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val opened = runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
            _state.value = AppUpdateState.Failed(
                if (opened) {
                    "צריך לאשר ל-Lumina TV להתקין עדכונים. הפעל את האפשרות במסך שנפתח, חזור לכאן ולחץ שוב על \"עדכן עכשיו\"."
                } else {
                    "צריך לאשר ל-Lumina TV להתקין אפליקציות: הגדרות, אבטחה והגבלות, מקורות לא ידועים. אחר כך לחץ שוב על \"עדכן עכשיו\"."
                },
                info
            )
            pendingApk = apk
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            _state.value = AppUpdateState.ReadyToInstall(info, apk)
        } catch (e: ActivityNotFoundException) {
            _state.value = AppUpdateState.Failed("לא נמצא במכשיר רכיב להתקנת אפליקציות.", info)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to launch installer", e)
            _state.value = AppUpdateState.Failed("פתיחת ההתקנה נכשלה. נסה שוב.", info)
        }
    }

    /** APK already downloaded while waiting for the "install unknown apps" permission. */
    private var pendingApk: File? = null

    /** Called when the app returns to the foreground, e.g. after granting install permission. */
    fun onAppResumed(context: Context) {
        val s = _state.value
        val apk = pendingApk
        if (s is AppUpdateState.Failed && s.info != null && apk != null && apk.exists()) {
            _state.value = AppUpdateState.ReadyToInstall(s.info, apk)
            pendingApk = null
        }
    }

    private class UpdateException(message: String) : IOException(message)

    private fun fetchLatestRelease(): AppUpdateInfo? {
        val request = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LuminaTV-Updater")
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code == 404) return null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val json = JSONObject(response.body?.stringLimited().orEmpty())
            return parseRelease(json)
        }
    }

    private val buildSuffix = Regex("""-b(\d+)(?:\.apk)?$""")

    internal fun parseRelease(json: JSONObject): AppUpdateInfo? {
        val tag = json.optString("tag_name")
        val assets = json.optJSONArray("assets") ?: return null
        var apkUrl = ""
        var apkName = ""
        var apkSize = 0L
        var apkSha256: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://", ignoreCase = true)) {
                apkUrl = url
                apkName = name
                apkSize = asset.optLong("size", 0L)
                apkSha256 = parseSha256Digest(asset.optString("digest"))
                break
            }
        }
        if (apkUrl.isBlank()) return null
        val code = buildSuffix.find(tag)?.groupValues?.get(1)?.toIntOrNull()
            ?: buildSuffix.find(apkName)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        val versionName = tag.removePrefix("v").replace(buildSuffix, "").ifBlank { code.toString() }
        return AppUpdateInfo(
            versionCode = code,
            versionName = versionName,
            notes = json.optString("body").trim(),
            apkUrl = apkUrl,
            apkSizeBytes = apkSize,
            apkSha256 = apkSha256
        )
    }

    private val sha256Digest = Regex("""sha256:([0-9a-f]{64})""", RegexOption.IGNORE_CASE)

    /** The hex of "sha256:..." in lowercase. Null when missing or in another form: then nothing is compared. */
    internal fun parseSha256Digest(raw: String?): String? =
        sha256Digest.matchEntire(raw.orEmpty().trim())?.groupValues?.get(1)?.lowercase(Locale.ROOT)

    /** Whether [file] has the expected SHA-256. True when there is nothing to compare with. */
    internal fun matchesSha256(file: File, expected: String?): Boolean {
        if (expected == null) return true
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buffer).also { read = it } >= 0) digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) } == expected
    }

    private suspend fun downloadApk(context: Context, info: AppUpdateInfo): File = withContext(Dispatchers.IO) {
        val dir = updatesDir(context).apply { mkdirs() }
        val target = File(dir, "LuminaTV-${info.versionCode}.apk")
        val temp = File(dir, "download.tmp")
        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", "LuminaTV-Updater")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty body")
            val total = body.contentLength().takeIf { it > 0 } ?: info.apkSizeBytes.takeIf { it > 0 }
            body.byteStream().use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    var lastReported = -1
                    while (input.read(buffer).also { read = it } >= 0) {
                        if (!isActive) throw IOException("cancelled")
                        output.write(buffer, 0, read)
                        done += read
                        if (total != null) {
                            val pct = ((done * 100) / total).toInt()
                            if (pct != lastReported) {
                                lastReported = pct
                                _state.value = AppUpdateState.Downloading(info, (done.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }
        }
        if (!matchesSha256(temp, info.apkSha256)) {
            temp.delete()
            throw UpdateException("הקובץ שהורד פגום. נסה שוב.")
        }
        verifyApk(context, temp, info)
        target.delete()
        if (!temp.renameTo(target)) throw IOException("rename failed")
        target
    }

    @Suppress("DEPRECATION")
    private fun verifyApk(context: Context, apk: File, info: AppUpdateInfo) {
        val pm = context.packageManager
        val archive = pm.getPackageArchiveInfo(apk.absolutePath, 0)
            ?: throw UpdateException("הקובץ שהורד פגום. נסה שוב.")
        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        if (archive.packageName != context.packageName) {
            apk.delete()
            throw UpdateException("הקובץ שהורד אינו של Lumina TV, ולכן לא יותקן.")
        }
        if (archiveCode <= BuildConfig.VERSION_CODE) {
            apk.delete()
            throw UpdateException("הגרסה שהורדה אינה חדשה יותר מהגרסה המותקנת.")
        }
        if (archiveCode.toInt() != info.versionCode) {
            Log.w(TAG, "Release tag says ${info.versionCode} but APK is $archiveCode")
        }
    }
}
