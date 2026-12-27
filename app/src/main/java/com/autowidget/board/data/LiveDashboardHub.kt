package com.autowidget.board.data

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-wide reactive hub connecting NotificationListenerService, GPS/Battery tracker,
 * WeatherClient, RouteClient, Android Auto CarAppService, and the Phone Compose UI.
 */
object LiveDashboardHub {

    private val _config = MutableStateFlow(DashboardConfig())
    val config: StateFlow<DashboardConfig> = _config.asStateFlow()

    private val _weather = MutableStateFlow(WeatherState())
    val weather: StateFlow<WeatherState> = _weather.asStateFlow()

    private val _music = MutableStateFlow(MusicState())
    val music: StateFlow<MusicState> = _music.asStateFlow()

    private val _googleMapsNav = MutableStateFlow(GoogleMapsNavState())
    val googleMapsNav: StateFlow<GoogleMapsNavState> = _googleMapsNav.asStateFlow()

    private val _route = MutableStateFlow(RouteState())
    val route: StateFlow<RouteState> = _route.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetryState())
    val telemetry: StateFlow<TelemetryState> = _telemetry.asStateFlow()

    private val _photos = MutableStateFlow<List<PhotoEntry>>(emptyList())
    val photos: StateFlow<List<PhotoEntry>> = _photos.asStateFlow()

    private val _carBitmap = MutableStateFlow<Bitmap?>(null)
    val carBitmap: StateFlow<Bitmap?> = _carBitmap.asStateFlow()

    private val _photoAdvanceCounter = MutableStateFlow(0)
    val photoAdvanceCounter: StateFlow<Int> = _photoAdvanceCounter.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionsSnapshot())
    val permissions: StateFlow<PermissionsSnapshot> = _permissions.asStateFlow()

    private val _isDarkMode = MutableStateFlow(true)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    // Optional transport control callbacks registered by AutoNotificationListener
    @Volatile
    var onMediaTogglePlayPause: (() -> Unit)? = null

    @Volatile
    var onMediaSkipNext: (() -> Unit)? = null

    @Volatile
    var onMediaSkipPrevious: (() -> Unit)? = null

    @Volatile
    var onRequestWeatherRefresh: (() -> Unit)? = null

    fun updateConfig(config: DashboardConfig) {
        _config.value = config
    }

    fun updateWeather(weather: WeatherState) {
        _weather.value = weather
    }

    fun updateMusic(music: MusicState) {
        _music.value = music
    }

    fun updateGoogleMapsNav(nav: GoogleMapsNavState) {
        _googleMapsNav.value = nav
    }

    fun updateRoute(route: RouteState) {
        _route.value = route
    }

    fun updateTelemetry(block: (TelemetryState) -> TelemetryState) {
        _telemetry.update(block)
    }

    fun updatePhotos(photos: List<PhotoEntry>) {
        _photos.value = photos
    }

    fun updateCarBitmap(bitmap: Bitmap?) {
        _carBitmap.value = bitmap
    }

    fun advancePhoto() {
        _photoAdvanceCounter.update { it + 1 }
    }

    fun updatePermissions(block: (PermissionsSnapshot) -> PermissionsSnapshot) {
        _permissions.update(block)
    }

    fun setDarkMode(dark: Boolean) {
        _isDarkMode.value = dark
    }
}
