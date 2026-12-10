package com.lumina.launcher.ui.widgets

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.*
import kotlin.math.*

data class WeatherData(
    val temp: Float, val feelsLike: Float, val code: Int,
    val description: String, val humidity: Int, val wind: Float,
    val high: Float, val low: Float, val city: String
) {
    val emoji: String get() = when (code) {
        0 -> "☀️"; 1, 2 -> "🌤️"; 3 -> "☁️"; 45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"; 61, 63, 65 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"; 95 -> "⛈️"; else -> "🌈"
    }
    val condition: String get() = when {
        code == 0 -> "sun"
        code in 1..3 -> "cloud"
        code in 45..48 -> "cloud"
        code in 51..67 -> "rain"
        code in 71..86 -> "snow"
        else -> "rain"
    }
}

fun deviceCoordinates(context: Context): Pair<Double, Double>? = runCatching {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
    val providers = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.PASSIVE_PROVIDER)
    for (p in providers) {
        val loc = lm.getLastKnownLocation(p)
        if (loc != null) return@runCatching loc.latitude to loc.longitude
    }
    null
}.getOrNull()

object WeatherRepository {
    private val client = OkHttpClient()

    suspend fun load(city: String, metric: Boolean): WeatherData? = withContext(Dispatchers.IO) {
        runCatching {
            val geoReq = Request.Builder().url(
                "https://geocoding-api.open-meteo.com/v1/search?name=${java.net.URLEncoder.encode(city, "UTF-8")}&count=1"
            ).build()
            val geo = JSONObject(client.newCall(geoReq).execute().use { it.body!!.string() })
            val result = geo.getJSONArray("results").getJSONObject(0)
            val lat = result.getDouble("latitude"); val lon = result.getDouble("longitude")
            val name = result.getString("name")
            fetchAt(lat, lon, name, metric)
        }.getOrNull()
    }

    suspend fun loadAt(lat: Double, lon: Double, metric: Boolean): WeatherData? =
        withContext(Dispatchers.IO) { runCatching { fetchAt(lat, lon, "My location", metric) }.getOrNull() }

    private fun fetchAt(lat: Double, lon: Double, name: String, metric: Boolean): WeatherData {
            val unit = if (metric) "celsius" else "fahrenheit"
            val req = Request.Builder().url(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                        "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&temperature_unit=$unit"
            ).build()
            val json = JSONObject(client.newCall(req).execute().use { it.body!!.string() })
            val cur = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            return WeatherData(
                temp = cur.getDouble("temperature_2m").toFloat(),
                feelsLike = cur.getDouble("apparent_temperature").toFloat(),
                code = cur.getInt("weather_code"),
                description = describe(cur.getInt("weather_code")),
                humidity = cur.getInt("relative_humidity_2m"),
                wind = cur.getDouble("wind_speed_10m").toFloat(),
                high = daily.getJSONArray("temperature_2m_max").getDouble(0).toFloat(),
                low = daily.getJSONArray("temperature_2m_min").getDouble(0).toFloat(),
                city = name
            )
    }

    private fun describe(code: Int) = when (code) {
        0 -> "Clear sky"; 1 -> "Mainly clear"; 2 -> "Partly cloudy"; 3 -> "Overcast"
        45, 48 -> "Fog"; 51 -> "Light drizzle"; 53 -> "Drizzle"; 55 -> "Heavy drizzle"
        61 -> "Light rain"; 63 -> "Rain"; 65 -> "Heavy rain"; 71 -> "Light snow"
        73 -> "Snow"; 75 -> "Heavy snow"; 80 -> "Showers"; 95 -> "Thunderstorm"
        else -> "Mixed weather"
    }
}

data class ZmanimData(
    val sunrise: String, val sunset: String, val candleLighting: String,
    val shacharit: String, val mincha: String, val havdalah: String,
    val israelStandardTime: Boolean
)

object ZmanimCalculator {
    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year; var m = month
        if (m <= 2) { y--; m += 12 }
        val a = floor(y / 100.0); val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunTimes(year: Int, month: Int, day: Int, lat: Double, lon: Double, zenith: Double): Pair<Double, Double> {
        val jd = julianDay(year, month, day)
        val n = jd - 2451545.0 + 0.0008
        val jStar = n - lon / 360.0
        val m = (357.5291 + 0.98560028 * jStar) % 360
        val c = 1.9148 * sin(Math.toRadians(m)) + 0.02 * sin(2 * Math.toRadians(m)) + 0.0003 * sin(3 * Math.toRadians(m))
        val lambda = (m + c + 180 + 102.9372) % 360
        val jTransit = 2451545.0 + jStar + 0.0053 * sin(Math.toRadians(m)) - 0.0069 * sin(2 * Math.toRadians(lambda))
        val decl = asin(sin(Math.toRadians(lambda)) * sin(Math.toRadians(23.44)))
        val cosH = (cos(Math.toRadians(zenith)) - sin(Math.toRadians(lat)) * sin(decl)) /
                (cos(Math.toRadians(lat)) * cos(decl))
        if (cosH < -1 || cosH > 1) return 0.0 to 0.0
        val h = acos(cosH)
        val omega = Math.toDegrees(h)
        val rise = jTransit - omega / 360.0
        val set = jTransit + omega / 360.0
        return (rise - 2451545.0) * 24.0 to (set - 2451545.0) * 24.0
    }

    private fun format(hours: Double): String {
        val total = ((hours % 24 + 24) % 24)
        val h = floor(total).toInt()
        val m = floor((total - h) * 60).toInt()
        return "%02d:%02d".format(h, m)
    }

    fun calculate(location: String): ZmanimData {
        val (lat, lon) = LOCATIONS[location.lowercase()] ?: LOCATIONS["jerusalem"]!!
        return calculateAt(lat, lon, location.lowercase() == "jerusalem")
    }

    fun calculateAt(lat: Double, lon: Double, israel: Boolean = false): ZmanimData {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR); val m = cal.get(Calendar.MONTH) + 1; val d = cal.get(Calendar.DAY_OF_MONTH)
        val (sunrise, sunset) = sunTimes(y, m, d, lat, lon, 90.833)
        val (_, candle) = sunTimes(y, m, d, lat, lon, 96.0)
        val shacharit = sunrise + 0.75
        val mincha = sunset - 1.0
        val havdalah = sunset + (42.0 / 60.0)
        return ZmanimData(
            format(sunrise), format(sunset), format(candle - (40.0 / 60.0)),
            format(shacharit), format(mincha), format(havdalah),
            israel
        )
    }

    val LOCATIONS = mapOf(
        "jerusalem" to (31.7683 to 35.2137),
        "tel aviv" to (32.0853 to 34.7818),
        "haifa" to (32.7940 to 34.9896),
        "be'er sheva" to (31.2538 to 34.7915),
        "new york" to (40.7128 to -74.0060),
        "london" to (51.5074 to -0.1278),
        "los angeles" to (34.0522 to -118.2437),
        "chicago" to (41.8781 to -87.6298),
        "miami" to (25.7617 to -80.1918),
        "toronto" to (43.6532 to -79.3832),
        "paris" to (48.8566 to 2.3522),
        "sydney" to (-33.8688 to 151.2093),
        "boston" to (42.3601 to -71.0589)
    )
}
