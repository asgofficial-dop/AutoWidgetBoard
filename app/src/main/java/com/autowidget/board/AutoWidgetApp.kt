package com.autowidget.board

import android.app.Application
import com.autowidget.board.data.DashboardPreferences
import com.autowidget.board.data.GeoPoint
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.PhotoRepository
import com.autowidget.board.services.LocationTelemetryTracker
import com.autowidget.board.services.MapTileCache
import com.autowidget.board.services.RouteClient
import com.autowidget.board.services.WeatherClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AutoWidgetApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var preferences: DashboardPreferences
        private set

    lateinit var photoRepository: PhotoRepository
        private set

    lateinit var mapTileCache: MapTileCache
        private set

    lateinit var telemetryTracker: LocationTelemetryTracker
        private set

    lateinit var weatherClient: WeatherClient
        private set

    lateinit var routeClient: RouteClient
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = DashboardPreferences(this)
        photoRepository = PhotoRepository(this)
        mapTileCache = MapTileCache(this, appScope)
        telemetryTracker = LocationTelemetryTracker(this)
        weatherClient = WeatherClient()
        routeClient = RouteClient()

        LiveDashboardHub.onRequestWeatherRefresh = {
            appScope.launch { refreshWeatherNow() }
        }

        // Hydrate config, photos, and car image immediately
        appScope.launch {
            preferences.configFlow.collect { cfg ->
                LiveDashboardHub.updateConfig(cfg)
            }
        }
        appScope.launch(Dispatchers.IO) {
            LiveDashboardHub.updatePhotos(photoRepository.listPhotos())
            LiveDashboardHub.updateCarBitmap(photoRepository.loadCarBitmap())
        }

        // Restore persisted route destination if present
        appScope.launch {
            val cfg = preferences.configFlow.first()
            if (cfg.routeDestLat != null && cfg.routeDestLon != null) {
                LiveDashboardHub.updateRoute(
                    LiveDashboardHub.route.value.copy(
                        destinationName = cfg.routeDestName.ifBlank { "Saved Destination" },
                        destination = GeoPoint(cfg.routeDestLat, cfg.routeDestLon)
                    )
                )
            }
        }

        // Periodic weather refresh loop (every 20 minutes while process alive)
        appScope.launch {
            while (true) {
                refreshWeatherNow()
                delay(20 * 60 * 1000L)
            }
        }
    }

    suspend fun refreshWeatherNow() {
        val cfg = LiveDashboardHub.config.value
        val telemetry = LiveDashboardHub.telemetry.value

        val lat = cfg.customCityLat ?: telemetry.latitude
        val lon = cfg.customCityLon ?: telemetry.longitude
        if (lat == null || lon == null) {
            // Default to India (New Delhi) fallback preview until GPS or custom city is set
            val fallback = weatherClient.fetchWeather(28.6139, 77.2090, "New Delhi (default)")
            if (fallback != null && LiveDashboardHub.weather.value.tempC == null) {
                LiveDashboardHub.updateWeather(fallback)
            }
            return
        }

        val label = if (cfg.customCityLat != null && cfg.customCityName.isNotBlank()) {
            cfg.customCityName
        } else {
            weatherClient.reverseGeocodeCity(this, lat, lon) ?: "Current Location"
        }

        LiveDashboardHub.updateWeather(LiveDashboardHub.weather.value.copy(isLoading = true))
        val updated = weatherClient.fetchWeather(lat, lon, label)
        if (updated != null) {
            LiveDashboardHub.updateWeather(updated)
        } else {
            LiveDashboardHub.updateWeather(LiveDashboardHub.weather.value.copy(isLoading = false))
        }
    }

    suspend fun applyRouteFromQuery(queryOrUrl: String) {
        val currentLoc = LiveDashboardHub.telemetry.value.let {
            if (it.latitude != null && it.longitude != null) GeoPoint(it.latitude, it.longitude) else null
        } ?: GeoPoint(28.6139, 77.2090)

        LiveDashboardHub.updateRoute(
            LiveDashboardHub.route.value.copy(isLoading = true, statusMessage = "Resolving destination...")
        )
        val result = routeClient.resolveAndFetchRoute(queryOrUrl, currentLoc)
        if (result != null) {
            LiveDashboardHub.updateRoute(result)
            preferences.setRouteDestination(result.destinationName, result.destination)
        } else {
            LiveDashboardHub.updateRoute(
                LiveDashboardHub.route.value.copy(
                    isLoading = false,
                    statusMessage = "Couldn't find route. Paste a Google Maps link or city/place name."
                )
            )
        }
    }

    suspend fun refreshActiveRouteFromCurrentLocation() {
        val route = LiveDashboardHub.route.value
        val dest = route.destination ?: return
        val telemetry = LiveDashboardHub.telemetry.value
        val lat = telemetry.latitude ?: return
        val lon = telemetry.longitude ?: return
        val refreshed = routeClient.fetchOsrmRoute(GeoPoint(lat, lon), dest, route.destinationName)
        if (refreshed != null) {
            LiveDashboardHub.updateRoute(refreshed)
        }
    }

    suspend fun clearRoute() {
        LiveDashboardHub.updateRoute(com.autowidget.board.data.RouteState())
        preferences.setRouteDestination("", null)
    }
}
