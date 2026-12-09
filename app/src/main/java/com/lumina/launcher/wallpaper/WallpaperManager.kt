package com.lumina.launcher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lumina.launcher.data.Settings
import com.lumina.launcher.model.WallpaperTarget
import kotlinx.coroutines.flow.first
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object BuiltInWallpapers {
    data class Wallpaper(val id: String, val name: String, val colors: List<Int>, val weather: String = "")

    val ALL = listOf(
        Wallpaper("aurora", "Aurora", listOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt())),
        Wallpaper("sunset", "Golden Hour", listOf(0xFFFF7E5F.toInt(), 0xFFFFB75E.toInt(), 0xFFED8F03.toInt()), "sun"),
        Wallpaper("rain", "Rainy Window", listOf(0xFF3A6073.toInt(), 0xFF16222A.toInt()), "rain"),
        Wallpaper("snow", "Winter Calm", listOf(0xFFE0EAFC.toInt(), 0xFFCFDEF3.toInt()), "snow"),
        Wallpaper("forest", "Deep Forest", listOf(0xFF134E5E.toInt(), 0xFF71B280.toInt()), "cloud"),
        Wallpaper("lavender", "Lavender Dream", listOf(0xFF7F00FF.toInt(), 0xFFE100FF.toInt())),
        Wallpaper("midnight", "Midnight Blue", listOf(0xFF000428.toInt(), 0xFF004E92.toInt())),
        Wallpaper("candy", "Candy Floss", listOf(0xFFFF9A9E.toInt(), 0xFFFECFEF.toInt())),
        Wallpaper("moss", "Moss", listOf(0xFF1D2B64.toInt(), 0xFFF8CDDA.toInt())),
        Wallpaper("coffee", "Coffee", listOf(0xFF3E2723.toInt(), 0xFF795548.toInt())),
        Wallpaper("ocean", "Ocean Depth", listOf(0xFF2E3192.toInt(), 0xFF1BFFFF.toInt())),
        Wallpaper("neon", "Neon Grid", listOf(0xFF000000.toInt(), 0xFF6C5CE7.toInt(), 0xFF00FFFF.toInt())),
        Wallpaper("sand", "Desert Sand", listOf(0xFFF2994A.toInt(), 0xFFF2C94C.toInt())),
        Wallpaper("rose", "Rose Gold", listOf(0xFFB76E79.toInt(), 0xFFFFDAB9.toInt())),
        Wallpaper("mono", "Zen Mono", listOf(0xFF232526.toInt(), 0xFF414345.toInt())),
        Wallpaper("alpine", "Alpine Peaks", listOf(0xFF1A2980.toInt(), 0xFF26D0CE.toInt()), "cloud"),
        Wallpaper("meadow", "Morning Meadow", listOf(0xFFA8E063.toInt(), 0xFFEEF9B8.toInt(), 0xFF56AB2F.toInt()), "sun"),
        Wallpaper("canyon", "Red Canyon", listOf(0xFF642B33.toInt(), 0xFFCB2D3E.toInt(), 0xFFEF473A.toInt()), "sun"),
        Wallpaper("tropical", "Tropical Lagoon", listOf(0xFF00C9FF.toInt(), 0xFF92FE9D.toInt()), "sun"),
        Wallpaper("autumn", "Autumn Woods", listOf(0xFF3E2723.toInt(), 0xFFD38312.toInt(), 0xFFA83232.toInt()), "cloud"),
        Wallpaper("bloom", "Spring Bloom", listOf(0xFFFFAFBD.toInt(), 0xFFFFC3A0.toInt()), "sun"),
        Wallpaper("stormsea", "Stormy Sea", listOf(0xFF16222A.toInt(), 0xFF3A6073.toInt()), "rain"),
        Wallpaper("mist", "Misty Forest", listOf(0xFF355C4D.toInt(), 0xFF8FB8A8.toInt(), 0xFFCFDEF3.toInt()), "cloud"),
        Wallpaper("desertnight", "Starry Desert", listOf(0xFF0B1026.toInt(), 0xFF3B2F4A.toInt())),
        Wallpaper("coral", "Coral Sunset", listOf(0xFFFF6B6B.toInt(), 0xFFFFA07A.toInt(), 0xFFFFE29F.toInt()), "sun"),
        Wallpaper("nordic", "Nordic Night", listOf(0xFF0F2027.toInt(), 0xFF2C5364.toInt()), "snow"),
        Wallpaper("sakura", "Sakura Dawn", listOf(0xFFFFD1DC.toInt(), 0xFFFFE4E1.toInt(), 0xFFB5DEFF.toInt()), "cloud")
    )

    fun generate(id: String, width: Int, height: Int): Bitmap {
        val wall = ALL.firstOrNull { it.id == id } ?: ALL[0]
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), wall.colors.toIntArray(), null, Shader.TileMode.CLAMP)
        paint.shader = shader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        paint.shader = null
        val rnd = Random(wall.id.hashCode())
        repeat(90) {
            val x = rnd.nextInt(width); val y = rnd.nextInt(height)
            val r = rnd.nextInt(90) + 8
            paint.color = Color.argb(rnd.nextInt(30) + 8, 255, 255, 255)
            canvas.drawCircle(x.toFloat(), y.toFloat(), r.toFloat(), paint)
        }

        // Sun / moon glow
        val glowX = width * 0.72f; val glowY = height * 0.2f; val glowR = minOf(width, height) * 0.42f
        paint.shader = RadialGradient(glowX, glowY, glowR,
            intArrayOf(Color.argb(110, 255, 255, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(glowX, glowY, glowR, paint)
        paint.shader = null
        paint.color = Color.argb(200, 255, 255, 255)
        canvas.drawCircle(glowX, glowY, minOf(width, height) * 0.055f, paint)

        // Layered mountain / dune silhouettes
        val seed = wall.id.hashCode().toDouble()
        for (layer in 0..2) {
            val baseY = height * (0.60f + layer * 0.13f)
            val alpha = 46 + layer * 38
            val ridge = Path()
            ridge.moveTo(0f, height.toFloat())
            ridge.lineTo(0f, baseY)
            var x = 0f
            while (x <= width) {
                val y = baseY + (sin(x / (140f + layer * 40f) + seed + layer * 2.1) * (26f + layer * 14f)).toFloat()
                ridge.lineTo(x, y)
                x += 18f
            }
            ridge.lineTo(width.toFloat(), height.toFloat())
            ridge.close()
            paint.color = Color.argb(alpha, 8, 8, 18)
            canvas.drawPath(ridge, paint)
        }

        paint.style = Paint.Style.STROKE
        paint.color = Color.argb(28, 255, 255, 255)
        paint.strokeWidth = 2f
        for (i in 0..6) {
            val path = Path()
            val yBase = height * (i / 6f)
            path.moveTo(0f, yBase)
            for (x in 0..width step 24) {
                path.lineTo(x.toFloat(), yBase + sin(x / 90f + i) * 28)
            }
            canvas.drawPath(path, paint)
        }
        return bmp
    }
}

class WallpaperManagerHelper(private val context: Context) {
    private val settings = Settings(context)
    private val systemWp = WallpaperManager.getInstance(context)

    suspend fun apply(target: WallpaperTarget, uri: Uri?) {
        val bitmap = uri?.let { readBitmap(it) }
            ?: BuiltInWallpapers.generate(BuiltInWallpapers.ALL.random().id, 1080, 1920)
        settings.setWallpaperUri(target, uri?.toString() ?: "")
        when (target) {
            WallpaperTarget.HOME, WallpaperTarget.ALL ->
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N)
                        systemWp.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                    else @Suppress("DEPRECATION") systemWp.setBitmap(bitmap)
                }
            WallpaperTarget.LOCK, WallpaperTarget.ALL ->
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N)
                        systemWp.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
                }
            WallpaperTarget.DRAWER -> Unit
        }
    }

    suspend fun refreshIfNeeded() {
        val mode = settings.wallpaperMode.first()
        val last = settings.flow.first()[longPreferencesKey("wallpaper_last_change")] ?: 0L
        val day = 86_400_000L
        if (System.currentTimeMillis() - last < day) return
        when (mode) {
            com.lumina.launcher.model.WallpaperMode.DAILY,
            com.lumina.launcher.model.WallpaperMode.SLIDESHOW,
            com.lumina.launcher.model.WallpaperMode.TIME_OF_DAY -> {
                val wall = BuiltInWallpapers.ALL.random()
                apply(WallpaperTarget.ALL, null)
                settings.setWallpaperUri(WallpaperTarget.HOME, "builtin:${wall.id}")
            }
            com.lumina.launcher.model.WallpaperMode.WEATHER -> {
                val weather = settings.flow.first()[stringPreferencesKey("last_weather")] ?: "sun"
                val wall = BuiltInWallpapers.ALL.firstOrNull { it.weather == weather } ?: BuiltInWallpapers.ALL[1]
                settings.setWallpaperUri(WallpaperTarget.HOME, "builtin:${wall.id}")
            }
            else -> Unit
        }
        settings.setWallpaperLastChange(System.currentTimeMillis())
    }

    private fun readBitmap(uri: Uri): Bitmap? = runCatching {
        when (uri.scheme) {
            "content", "file" -> android.provider.MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            "http", "https" -> java.net.URL(uri.toString()).openStream().use { BitmapFactory.decodeStream(it) }
            else -> null
        }
    }.getOrNull()
}

class WallpaperWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        runCatching { WallpaperManagerHelper(applicationContext).refreshIfNeeded() }
        return Result.success()
    }
}
