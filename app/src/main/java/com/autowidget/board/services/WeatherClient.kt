package com.autowidget.board.services

import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.autowidget.board.data.WeatherCondition
import com.autowidget.board.data.WeatherState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class CitySearchResult(
    val displayName: String,
    val lat: Double,
    val lon: Double
)

/**
 * Fetches live weather from Open-Meteo (free, no API key required).
 */
class WeatherClient {

    suspend fun fetchWeather(lat: Double, lon: Double, cityLabel: String): WeatherState? =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m" +
                    "&timezone=auto"
                val jsonText = httpGet(urlStr) ?: return@withContext null
                val current = JSONObject(jsonText).optJSONObject("current") ?: return@withContext null
                val code = current.optInt("weather_code", 0)
                val (condition, desc) = mapWmoCode(code)

                WeatherState(
                    tempC = current.optDouble("temperature_2m").toFloat(),
                    feelsLikeC = current.optDouble("apparent_temperature").toFloat(),
                    humidity = current.optInt("relative_humidity_2m"),
                    windKmh = current.optDouble("wind_speed_10m").toFloat(),
                    condition = condition,
                    description = desc,
                    cityName = cityLabel,
                    isDay = current.optInt("is_day", 1) == 1,
                    updatedAtMs = System.currentTimeMillis(),
                    isLoading = false
                )
            }.getOrNull()
        }

    suspend fun searchCity(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val jsonText = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en&format=json")
                ?: return@withContext emptyList()
            val results = JSONObject(jsonText).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val obj = results.getJSONObject(i)
                    val name = obj.optString("name")
                    val admin = obj.optString("admin1")
                    val country = obj.optString("country")
                    val display = listOf(name, admin, country).filter { it.isNotBlank() }.joinToString(", ")
                    add(CitySearchResult(display, obj.optDouble("latitude"), obj.optDouble("longitude")))
                }
            }
        }.getOrDefault(emptyList())
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocodeCity(context: Context, lat: Double, lon: Double): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!Geocoder.isPresent()) return@withContext null
                val geocoder = Geocoder(context, Locale.getDefault())
                val list = geocoder.getFromLocation(lat, lon, 1)
                val addr = list?.firstOrNull()
                addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
            }.getOrNull()
        }

    private fun mapWmoCode(code: Int): Pair<WeatherCondition, String> {
        return when (code) {
            0 -> WeatherCondition.CLEAR to "Clear Sky"
            1, 2 -> WeatherCondition.PARTLY_CLOUDY to "Partly Cloudy"
            3 -> WeatherCondition.CLOUDY to "Overcast"
            45, 48 -> WeatherCondition.FOG to "Foggy"
            51, 53, 55, 56, 57 -> WeatherCondition.RAIN to "Drizzle"
            61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN to "Rain"
            71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW to "Snow"
            95, 96, 99 -> WeatherCondition.STORM to "Thunderstorm"
            else -> WeatherCondition.PARTLY_CLOUDY to "Cloudy"
        }
    }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", "AutoWidgetBoard/1.0")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }
}
