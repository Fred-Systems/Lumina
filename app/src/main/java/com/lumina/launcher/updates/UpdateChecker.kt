package com.lumina.launcher.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lumina.launcher.BuildConfig
import com.lumina.launcher.R
import com.lumina.launcher.data.Settings
import com.lumina.launcher.data.prefs
import com.lumina.launcher.wallpaper.WallpaperWorker
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class GithubRelease(
    val tag_name: String,
    val name: String?,
    val body: String?,
    val published_at: String?,
    val assets: List<GithubAsset> = emptyList()
)

data class GithubAsset(
    val name: String,
    val browser_download_url: String,
    val size: Long = 0
)

class UpdateChecker(private val context: Context) {
    private val settings = Settings(context)
    private val client = OkHttpClient()
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter: JsonAdapter<List<GithubRelease>> =
        moshi.adapter(com.squareup.moshi.Types.newParameterizedType(List::class.java, GithubRelease::class.java))

    suspend fun check(repo: String? = null): Result<GithubRelease?> = withContext(Dispatchers.IO) {
        try {
            val repoName = repo ?: settings.updateRepo.first()
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repoName/releases?per_page=1")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "LuminaLauncher/${BuildConfig.VERSION_NAME}")
                .build()
            var httpFailure: Exception? = null
            val releases = client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    httpFailure = Exception("HTTP ${response.code}")
                    emptyList()
                } else response.body?.source()?.let { adapter.fromJson(it) } ?: emptyList()
            }
            httpFailure?.let { return@withContext Result.failure(it) }
            val latest = releases.firstOrNull()
            if (latest == null) return@withContext Result.success(null)
            settings.setLastUpdateCheck(System.currentTimeMillis())
            val newer = compareVersion(latest.tag_name, BuildConfig.VERSION_NAME) > 0
            if (newer) Result.success(latest) else Result.success(null)
        } catch (e: Exception) {
            Log.e("LuminaUpdate", "check failed", e)
            Result.failure(e)
        }
    }

    fun apkAsset(release: GithubRelease): GithubAsset? =
        release.assets.firstOrNull { it.name.endsWith(".apk", true) }

    fun versionFromTag(tag: String) = tag.trimStart('v', 'V')

    private fun compareVersion(a: String, b: String): Int {
        val av = versionFromTag(a).split(".").map { it.toIntOrNull() ?: 0 }
        val bv = versionFromTag(b).split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(av.size, bv.size)) {
            val x = av.getOrElse(i) { 0 }; val y = bv.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun installPermission(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
                context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission() {
        val i = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
    }
}

class UpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (!Settings(applicationContext).updateCheckEnabled.first()) return Result.success()
        val result = UpdateChecker(applicationContext).check()
        val release = result.getOrNull()
        if (release != null) {
            NotificationCompat.Builder(applicationContext, "lumina_updates")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Lumina ${release.tag_name} is available")
                .setContentText("Open Lumina Settings to download and install")
                .setAutoCancel(true)
                .setContentIntent(android.app.PendingIntent.getActivity(
                    applicationContext, 0,
                    Intent(applicationContext, com.lumina.launcher.SettingsActivity::class.java),
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                ))
                .build().also {
                    NotificationManagerCompat.from(applicationContext).notify(9001, it)
                }
        }
        return Result.success()
    }
}

class BootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        androidx.work.OneTimeWorkRequestBuilder<UpdateWorker>().build().also {
            androidx.work.WorkManager.getInstance(context).enqueue(it)
        }
        androidx.work.OneTimeWorkRequestBuilder<WallpaperWorker>().build().also {
            androidx.work.WorkManager.getInstance(context).enqueue(it)
        }
    }
}
