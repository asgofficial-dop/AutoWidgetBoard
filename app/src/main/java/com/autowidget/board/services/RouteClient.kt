package com.autowidget.board.services

import com.autowidget.board.data.GeoPoint
import com.autowidget.board.data.RouteState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Resolves destinations from:
 * - Shared Google Maps links (maps.app.goo.gl, google.com/maps/dir, ?q=lat,lon, @lat,lon, !3d!4d)
 * - Plain place/address queries (via OpenStreetMap Nominatim)
 *
 * Then fetches real driving route geometry via OSRM (free, zero API key required).
 */
class RouteClient {

    suspend fun resolveAndFetchRoute(queryOrUrl: String, origin: GeoPoint): RouteState? =
        withContext(Dispatchers.IO) {
            val cleaned = queryOrUrl.trim()
            if (cleaned.isEmpty()) return@withContext null

            val urlRegex = Regex("""https?://\S+""")
            val urlMatch = urlRegex.find(cleaned)?.value
            val labelHint = cleaned.replace(urlRegex, "").replace("\n", " ").trim()

            var destinationPoint: GeoPoint? = null
            var destName = labelHint.ifBlank { "Destination" }

            if (urlMatch != null) {
                val expanded = followRedirects(urlMatch)
                destinationPoint = parseCoordinatesFromGoogleMapsUrl(expanded)
                if (destName == "Destination") {
                    destName = parseNameFromGoogleMapsUrl(expanded) ?: "Shared Location"
                }
            }

            if (destinationPoint == null) {
                val searchQuery = if (labelHint.isNotBlank()) labelHint else cleaned
                val geocoded = geocodeNominatim(searchQuery)
                if (geocoded != null) {
                    destinationPoint = geocoded.second
                    destName = geocoded.first
                }
            }

            if (destinationPoint == null) return@withContext null
            fetchOsrmRoute(origin, destinationPoint, destName)
        }

    suspend fun fetchOsrmRoute(origin: GeoPoint, dest: GeoPoint, destName: String): RouteState? =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = "https://router.project-osrm.org/route/v1/driving/" +
                    "${origin.lon},${origin.lat};${dest.lon},${dest.lat}" +
                    "?overview=full&geometries=geojson&steps=true"
                val text = httpGet(urlStr) ?: return@withContext null
                val root = JSONObject(text)
                val routes = root.optJSONArray("routes") ?: return@withContext null
                if (routes.length() == 0) return@withContext null
                val routeObj = routes.getJSONObject(0)
                val dist = routeObj.optDouble("distance", 0.0)
                val dur = routeObj.optDouble("duration", 0.0)

                val coords = routeObj.optJSONObject("geometry")?.optJSONArray("coordinates")
                val points = ArrayList<GeoPoint>()
                if (coords != null) {
                    for (i in 0 until coords.length()) {
                        val pair = coords.getJSONArray(i)
                        points.add(GeoPoint(pair.getDouble(1), pair.getDouble(0)))
                    }
                }

                var nextStep = ""
                val legs = routeObj.optJSONArray("legs")
                if (legs != null && legs.length() > 0) {
                    val steps = legs.getJSONObject(0).optJSONArray("steps")
                    if (steps != null && steps.length() > 0) {
                        val s = steps.getJSONObject(minOf(1, steps.length() - 1))
                        val maneuver = s.optJSONObject("maneuver")
                        val type = maneuver?.optString("type").orEmpty()
                        val mod = maneuver?.optString("modifier").orEmpty()
                        val road = s.optString("name").orEmpty()
                        nextStep = listOf(type.replaceFirstChar { it.uppercase() }, mod, if (road.isNotBlank()) "onto $road" else "")
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                    }
                }

                RouteState(
                    destinationName = destName,
                    destination = dest,
                    polyline = points,
                    distanceMeters = dist,
                    durationSeconds = dur,
                    nextInstruction = nextStep,
                    isLoading = false,
                    statusMessage = "Route active: ${formatDistance(dist)} • ${formatDuration(dur)}"
                )
            }.getOrNull()
        }

    private fun followRedirects(startUrl: String): String {
        var current = startUrl
        repeat(5) {
            val next = runCatching {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                try {
                    val code = conn.responseCode
                    if (code in 300..399) {
                        conn.getHeaderField("Location")
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull() ?: return current
            current = if (next.startsWith("http")) next else return current
        }
        return current
    }

    private fun parseCoordinatesFromGoogleMapsUrl(url: String): GeoPoint? {
        val patterns = listOf(
            Regex("""!3d(-?\d+\.\d+)!4d(-?\d+\.\d+)"""),
            Regex("""@(-?\d+\.\d+),(-?\d+\.\d+)"""),
            Regex("""[?&]q=(-?\d+\.\d+)(?:,|%2C)(-?\d+\.\d+)"""),
            Regex("""[?&]destination=(-?\d+\.\d+)(?:,|%2C)(-?\d+\.\d+)"""),
            Regex("""[?&]query=(-?\d+\.\d+)(?:,|%2C)(-?\d+\.\d+)"""),
            Regex("""/search/(-?\d+\.\d+),\s?\+?(-?\d+\.\d+)""")
        )
        for (regex in patterns) {
            val m = regex.find(url)
            if (m != null) {
                val lat = m.groupValues[1].toDoubleOrNull()
                val lon = m.groupValues[2].toDoubleOrNull()
                if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    return GeoPoint(lat, lon)
                }
            }
        }
        return null
    }

    private fun parseNameFromGoogleMapsUrl(url: String): String? {
        val m = Regex("""/place/([^/@]+)""").find(url)
            ?: Regex("""/dir/[^/]*/([^/@]+)""").find(url)
        return m?.groupValues?.get(1)
            ?.replace("+", " ")
            ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
    }

    private fun geocodeNominatim(query: String): Pair<String, GeoPoint>? {
        return runCatching {
            val q = URLEncoder.encode(query, "UTF-8")
            val text = httpGet("https://nominatim.openstreetmap.org/search?q=$q&format=json&limit=1")
                ?: return null
            val arr = JSONArray(text)
            if (arr.length() == 0) return null
            val first = arr.getJSONObject(0)
            val display = first.optString("display_name").substringBefore(",").ifBlank { query }
            val lat = first.optDouble("lat")
            val lon = first.optDouble("lon")
            display to GeoPoint(lat, lon)
        }.getOrNull()
    }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val USER_AGENT = "AutoWidgetBoard/1.0 (https://github.com/asgofficial-dop/AutoWidgetBoard)"

        fun formatDistance(meters: Double): String {
            return if (meters >= 1000.0) {
                String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
            } else {
                "${meters.roundToInt()} m"
            }
        }

        fun formatDuration(seconds: Double): String {
            val mins = (seconds / 60.0).roundToInt().coerceAtLeast(1)
            return if (mins >= 60) {
                val h = mins / 60
                val m = mins % 60
                "${h}h ${m}m"
            } else {
                "$mins min"
            }
        }
    }
}
