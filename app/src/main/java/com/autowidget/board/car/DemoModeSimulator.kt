package com.autowidget.board.car

import com.autowidget.board.data.GoogleMapsNavState
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.MusicState
import com.autowidget.board.data.TelemetryState
import com.autowidget.board.data.WeatherCondition
import com.autowidget.board.data.WeatherState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Feeds realistic simulated driving telemetry, Google Maps turn-by-turn banner,
 * music playback, and optional weather preview when the user opens the
 * Android Auto Simulator without being connected to a car.
 *
 * Always saves and restores the real LiveDashboardHub state when stopped.
 */
class DemoModeSimulator(private val scope: CoroutineScope) {

    private var job: Job? = null
    private var savedTelemetry: TelemetryState? = null
    private var savedMapsNav: GoogleMapsNavState? = null
    private var savedMusic: MusicState? = null
    private var savedWeather: WeatherState? = null

    val isRunning: Boolean get() = job?.isActive == true

    fun start() {
        if (isRunning) return
        savedTelemetry = LiveDashboardHub.telemetry.value
        savedMapsNav = LiveDashboardHub.googleMapsNav.value
        savedMusic = LiveDashboardHub.music.value
        savedWeather = LiveDashboardHub.weather.value

        val startMs = System.currentTimeMillis()
        val hasRealMusic = savedMusic?.hasActiveSession == true

        job = scope.launch {
            while (true) {
                val t = (System.currentTimeMillis() - startMs) / 1000f
                val speedKmh = 54f + sin(t * 0.45f) * 18f
                val bearing = (45f + sin(t * 0.25f) * 35f + 360f) % 360f
                val baseLat = savedTelemetry?.latitude ?: 28.6139
                val baseLon = savedTelemetry?.longitude ?: 77.2090

                LiveDashboardHub.updateTelemetry {
                    it.copy(
                        latitude = baseLat + t * 0.00004,
                        longitude = baseLon + t * 0.00003,
                        speedMps = (speedKmh / 3.6f).coerceAtLeast(0f),
                        bearingDeg = bearing,
                        hasLocation = true,
                        batteryPercent = savedTelemetry?.batteryPercent ?: 84,
                        isCharging = true,
                        lastLocationAtMs = System.currentTimeMillis()
                    )
                }

                // Cycle realistic Google Maps turn-by-turn prompt
                val stepIdx = ((t / 6f).toInt()) % 3
                val nav = when (stepIdx) {
                    0 -> GoogleMapsNavState(
                        isActive = true,
                        maneuverTitle = "In 250 m • Turn right",
                        roadSubtitle = "onto MG Road",
                        etaLine = "14 min • 6.4 km • 10:15 PM",
                        distanceText = "250 m",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    1 -> GoogleMapsNavState(
                        isActive = true,
                        maneuverTitle = "Keep left • 1.2 km",
                        roadSubtitle = "towards Ring Road Flyover",
                        etaLine = "12 min • 5.8 km • 10:13 PM",
                        distanceText = "1.2 km",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    else -> GoogleMapsNavState(
                        isActive = true,
                        maneuverTitle = "Straight ahead • 800 m",
                        roadSubtitle = "Connaught Place Outer Cir",
                        etaLine = "10 min • 4.6 km • 10:11 PM",
                        distanceText = "800 m",
                        updatedAtMs = System.currentTimeMillis()
                    )
                }
                LiveDashboardHub.updateGoogleMapsNav(nav)

                if (!hasRealMusic) {
                    val durMs = 224_000L
                    val posMs = ((t * 1000f).toLong() + 48_000L) % durMs
                    LiveDashboardHub.updateMusic(
                        MusicState(
                            isPlaying = true,
                            title = "Midnight Highway (Demo)",
                            artist = "AutoWidget Radio",
                            sourceApp = "Demo Player",
                            durationMs = durMs,
                            positionMs = posMs,
                            positionUpdatedAtMs = System.currentTimeMillis(),
                            hasActiveSession = true
                        )
                    )
                }

                // Gently preview weather conditions if no live temp loaded yet
                if (savedWeather?.tempC == null) {
                    val wCycle = ((t / 7f).toInt()) % 3
                    val (cond, desc, day) = when (wCycle) {
                        0 -> Triple(WeatherCondition.PARTLY_CLOUDY, "Partly Cloudy", true)
                        1 -> Triple(WeatherCondition.RAIN, "Light Rain", false)
                        else -> Triple(WeatherCondition.CLEAR, "Clear Night", false)
                    }
                    LiveDashboardHub.updateWeather(
                        WeatherState(
                            tempC = if (day) 28f else 22f,
                            feelsLikeC = if (day) 29f else 21f,
                            humidity = if (cond == WeatherCondition.RAIN) 78 else 46,
                            windKmh = if (cond == WeatherCondition.RAIN) 18f else 9f,
                            condition = cond,
                            description = desc,
                            cityName = "Demo City",
                            isDay = day,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }

                delay(250L)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        savedTelemetry?.let { t -> LiveDashboardHub.updateTelemetry { t } }
        savedMapsNav?.let { LiveDashboardHub.updateGoogleMapsNav(it) }
        savedMusic?.let { LiveDashboardHub.updateMusic(it) }
        savedWeather?.let { LiveDashboardHub.updateWeather(it) }
        savedTelemetry = null
        savedMapsNav = null
        savedMusic = null
        savedWeather = null
    }
}
