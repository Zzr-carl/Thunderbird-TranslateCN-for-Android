package net.zzr.thunderbird.translate.update

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import net.zzr.thunderbird.translate.R
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * In-app update check against the user's own release repository on GitHub.
 * Automatic checks are throttled to once a day and stay silent unless a newer
 * release exists; manual checks always report the result.
 */
object UpdateChecker {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases/latest"
    private const val LATEST_RELEASE_PAGE_URL =
        "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases/latest"
    private const val RELEASE_DOWNLOAD_BASE_URL =
        "https://github.com/Zzr-carl/Thunderbird-TranslateCN-for-Android/releases/download"
    private const val PREFS = "tt_update_check"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val THROTTLE_MS = 24L * 60 * 60 * 1000

    private val executor = Executors.newSingleThreadExecutor()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Same timeouts, but leaves redirects unfollowed so the Location header can be read. */
    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    data class ReleaseInfo(val version: String, val apkUrl: String)

    fun currentVersion(context: Context): String =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()

    /** Compares dotted numeric versions ("28.10" > "28.9"). Non-numeric parts count as 0. */
    internal fun compareVersions(a: String, b: String): Int {
        val pa = a.trim().removePrefix("v").split(".")
        val pb = b.trim().removePrefix("v").split(".")
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val na = pa.getOrNull(i)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
            val nb = pb.getOrNull(i)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
            if (na != nb) return na.compareTo(nb)
        }
        return 0
    }

    /** Extracts tag and first .apk asset download URL from a GitHub release JSON payload. */
    internal fun parseRelease(json: String): ReleaseInfo? {
        val tag = Regex(""""tag_name"\s*:\s*"([^"]+)"""").find(json)?.groupValues?.get(1)
            ?: return null
        val apkUrl = Regex(""""browser_download_url"\s*:\s*"([^"]+\.apk)"""")
            .find(json)?.groupValues?.get(1) ?: return null
        return ReleaseInfo(version = tag.removePrefix("v"), apkUrl = apkUrl)
    }

    /** APK download URL for a version, following the release asset naming convention. */
    internal fun apkUrlForVersion(version: String): String {
        val v = version.trim().removePrefix("v")
        return "$RELEASE_DOWNLOAD_BASE_URL/v$v/thunderbird-translate-v$v.apk"
    }

    /**
     * Parses the redirect target of the releases/latest page, e.g.
     * ".../releases/tag/v28.4", into a ReleaseInfo with a constructed APK URL.
     */
    internal fun parseReleaseLocation(location: String?): ReleaseInfo? {
        val tag = location
            ?.let { Regex("""/releases/tag/([^/?#]+)""").find(it)?.groupValues?.get(1) }
            ?: return null
        val version = tag.removePrefix("v")
        if (version.isBlank()) return null
        return ReleaseInfo(version = version, apkUrl = apkUrlForVersion(version))
    }

    /** Primary channel: GitHub REST API. Throws with the HTTP status on failure. */
    private fun fetchLatestViaApi(): ReleaseInfo {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Thunderbird-TranslateCN")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            parseRelease(response.body?.string().orEmpty())
                ?: error("无法解析发布信息")
        }
    }

    /**
     * Fallback channel for networks where api.github.com is unreachable: the
     * releases/latest page redirects to the newest tag, which is all we need.
     */
    private fun fetchLatestViaRedirect(): ReleaseInfo {
        val request = Request.Builder()
            .url(LATEST_RELEASE_PAGE_URL)
            .header("User-Agent", "Thunderbird-TranslateCN")
            .build()
        return noRedirectClient.newCall(request).execute().use { response ->
            parseReleaseLocation(response.header("Location"))
                ?: error("HTTP ${response.code}，无跳转地址")
        }
    }

    fun check(activity: Activity, manual: Boolean) {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!manual && now - prefs.getLong(KEY_LAST_CHECK, 0L) < THROTTLE_MS) return
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
        if (manual) {
            Toast.makeText(activity, R.string.tt_update_checking, Toast.LENGTH_SHORT).show()
        }
        executor.execute {
            val result = runCatching { fetchLatestViaApi() }
                .recoverCatching { apiError ->
                    try {
                        fetchLatestViaRedirect()
                    } catch (fallbackError: Exception) {
                        // Surface both channels' errors so manual checks are diagnosable.
                        error(
                            "API: ${describeError(apiError)}；备用: ${describeError(fallbackError)}",
                        )
                    }
                }
            val release = result.getOrNull()
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                when {
                    release == null -> if (manual) {
                        val detail = result.exceptionOrNull()?.let { describeError(it) }
                        val message = if (detail.isNullOrBlank()) {
                            activity.getString(R.string.tt_update_failed)
                        } else {
                            activity.getString(R.string.tt_update_failed) + "（$detail）"
                        }
                        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
                    }
                    compareVersions(release.version, currentVersion(activity)) > 0 ->
                        showUpdateDialog(activity, release)
                    manual -> Toast.makeText(
                        activity,
                        activity.getString(R.string.tt_update_latest, currentVersion(activity)),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    /** Short human-readable error: HTTP status message, else exception type and message. */
    internal fun describeError(error: Throwable): String {
        val message = error.message?.takeIf { it.isNotBlank() }
        return when {
            message == null -> error.javaClass.simpleName
            message.startsWith("HTTP ") || message.startsWith("API: ") -> message
            else -> "${error.javaClass.simpleName}: $message"
        }
    }

    private fun showUpdateDialog(activity: Activity, release: ReleaseInfo) {
        AlertDialog.Builder(activity)
            .setTitle(R.string.tt_update_available_title)
            .setMessage(
                activity.getString(
                    R.string.tt_update_available_body,
                    release.version,
                    currentVersion(activity),
                ),
            )
            .setPositiveButton(R.string.tt_update_now) { _, _ -> downloadAndInstall(activity, release) }
            .setNegativeButton(R.string.tt_update_later, null)
            .show()
    }

    private fun downloadAndInstall(activity: Activity, release: ReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(activity, R.string.tt_update_allow_install, Toast.LENGTH_LONG).show()
            activity.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.packageName),
                ),
            )
            return
        }
        val fileName = "thunderbird-translate-v${release.version}.apk"
        val dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (dir == null) {
            Toast.makeText(activity, R.string.tt_update_failed, Toast.LENGTH_LONG).show()
            return
        }
        File(dir, fileName).delete()
        val request = DownloadManager.Request(Uri.parse(release.apkUrl))
            .setTitle(fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, fileName)
            .setMimeType("application/vnd.android.package-archive")
        val downloadManager =
            activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = downloadManager.enqueue(request)
        Toast.makeText(activity, R.string.tt_update_downloading, Toast.LENGTH_LONG).show()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != downloadId) return
                runCatching { context.unregisterReceiver(this) }
                val apk = File(dir, fileName)
                if (!apk.exists() || apk.length() == 0L) {
                    Toast.makeText(context, R.string.tt_update_failed, Toast.LENGTH_LONG).show()
                    return
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    context.packageName + ".tt.fileprovider",
                    apk,
                )
                val install = Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(install) }
            }
        }
        ContextCompat.registerReceiver(
            activity,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }
}
