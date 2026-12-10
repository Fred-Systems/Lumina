package com.lumina.launcher.usage

import android.app.*
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.data.PackageTotal
import com.lumina.launcher.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class UsageBucket(val label: String, val minutes: Long, val percent: Float, val packageName: String? = null)

class UsageTracker(private val context: Context) {
    private val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val dao = LuminaDatabase.get(context).usage()

    fun hasPermission(): Boolean {
        if (usm == null) return false
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            appOps.unsafeCheckOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), context.packageName)
        else @Suppress("DEPRECATION") appOps.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun requestPermission() {
        context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    suspend fun syncFromSystem() = withContext(Dispatchers.IO) {
        if (!hasPermission() || usm == null) return@withContext
        val now = System.currentTimeMillis()
        val start = now - 86_400_000L
        runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now).forEach { stat ->
                if (stat.totalTimeInForeground > 0) {
                    dao.add(com.lumina.launcher.data.UsageEventEntity(
                        packageName = stat.packageName, start = stat.firstTimeStamp,
                        end = stat.lastTimeStamp, durationMillis = stat.totalTimeInForeground
                    ))
                }
            }
        }
        dao.prune(now - 30L * 86_400_000L)
    }

    suspend fun totals(days: Int = 7): List<PackageTotal> = withContext(Dispatchers.IO) {
        dao.totalsSince(System.currentTimeMillis() - days * 86_400_000L)
    }

    suspend fun weeklyTrend(days: Int = 7): List<UsageBucket> = withContext(Dispatchers.IO) {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val fmt = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault())
        (days - 1 downTo 0).map { offset ->
            val from = now - (offset + 1) * day
            val to = now - offset * day
            val events = dao.eventsSince(from).filter { it.start <= to }
            val minutes = events.sumOf { it.durationMillis } / 60000
            UsageBucket(fmt.format(java.util.Date(from)), minutes, 0f)
        }
    }

    suspend fun appBreakdown(days: Int = 7): List<UsageBucket> = withContext(Dispatchers.IO) {
        val totals = totals(days)
        val sum = totals.sumOf { it.total }.coerceAtLeast(1)
        val pm = context.packageManager
        totals.take(12).map { t ->
            val label = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(t.packageName, 0)).toString()
            }.getOrDefault(t.packageName)
            UsageBucket(label, t.total / 60000, t.total * 100f / sum, t.packageName)
        }
    }

    suspend fun launchCounts(days: Int = 7): Map<String, Int> = withContext(Dispatchers.IO) {
        dao.eventsSince(System.currentTimeMillis() - days * 86_400_000L)
            .groupingBy { it.packageName }.eachCount()
    }

    suspend fun totalMinutes(days: Int = 7): Long = withContext(Dispatchers.IO) {
        totals(days).sumOf { it.total } / 60000
    }

    suspend fun totalLaunches(days: Int = 7): Int = withContext(Dispatchers.IO) {
        launchCounts(days).values.sum()
    }

    suspend fun categories(days: Int = 7): Map<String, Long> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        totals(days).groupBy { t ->
            com.lumina.launcher.data.AppRepository.guessCategory(
                runCatching { pm.getApplicationLabel(pm.getApplicationInfo(t.packageName, 0)).toString() }
                    .getOrDefault(t.packageName), t.packageName
            )
        }.mapValues { (_, list) -> list.sumOf { it.total } / 60000 }
    }

    suspend fun focusScore(days: Int = 7): Int = withContext(Dispatchers.IO) {
        val totals = totals(days)
        if (totals.isEmpty()) return@withContext 0
        val focusRatio = totals.take(3).sumOf { it.total }.toFloat() /
                totals.sumOf { it.total }.coerceAtLeast(1).toFloat()
        (focusRatio * 100).toInt()
    }
}

class UsageSyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (!Settings(applicationContext).usageTracking.first()) return Result.success()
        runCatching { UsageTracker(applicationContext).syncFromSystem() }
        return Result.success()
    }
}

class UsageForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotificationCompat.Builder(this, "lumina_widgets")
            .setSmallIcon(com.lumina.launcher.R.drawable.ic_launcher_foreground)
            .setContentTitle("Lumina is tracking usage")
            .setContentText("Private, on-device statistics")
            .setOngoing(true).build()
        startForeground(7001, notification)
        return START_STICKY
    }
}
