package com.lumina.launcher

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.*
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.updates.UpdateWorker
import com.lumina.launcher.usage.UsageSyncWorker
import com.lumina.launcher.wallpaper.WallpaperWorker
import java.util.concurrent.TimeUnit

class LuminaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createChannels()
        scheduleWorkers()
        LuminaDatabase.get(this)
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("lumina_updates", "Updates", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "New Lumina versions" }
            )
            nm.createNotificationChannel(
                NotificationChannel("lumina_widgets", "Widgets", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Weather, zmanim and status widgets" }
            )
        }
    }

    private fun scheduleWorkers() {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "lumina_update_check", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints).build()
        )

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "lumina_wallpaper", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WallpaperWorker>(1, TimeUnit.DAYS).build()
        )

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "lumina_usage_sync", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UsageSyncWorker>(1, TimeUnit.HOURS).build()
        )
    }
}
