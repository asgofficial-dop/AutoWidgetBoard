package com.autowidget.board.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autowidget.board.AutoWidgetApp
import com.autowidget.board.data.LayoutPreset
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.MapStyle
import com.autowidget.board.data.PhotoEntry
import com.autowidget.board.data.SpeedUnit
import com.autowidget.board.data.WidgetType
import com.autowidget.board.services.AutoNotificationListener
import com.autowidget.board.services.CitySearchResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AutoWidgetApp

    val config = LiveDashboardHub.config
    val weather = LiveDashboardHub.weather
    val music = LiveDashboardHub.music
    val mapsNav = LiveDashboardHub.googleMapsNav
    val route = LiveDashboardHub.route
    val telemetry = LiveDashboardHub.telemetry
    val photos = LiveDashboardHub.photos
    val carBitmap = LiveDashboardHub.carBitmap
    val permissions = LiveDashboardHub.permissions
    val isDarkMode = LiveDashboardHub.isDarkMode

    private val _cityResults = MutableStateFlow<List<CitySearchResult>>(emptyList())
    val cityResults: StateFlow<List<CitySearchResult>> = _cityResults.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun refreshPermissions() {
        val locOk = app.telemetryTracker.hasLocationPermission()
        val notifOk = AutoNotificationListener.isEnabled(app)
        LiveDashboardHub.updatePermissions {
            it.copy(hasLocationPermission = locOk, hasNotificationAccess = notifOk)
        }
        if (locOk) {
            app.telemetryTracker.restartForPermissionChange()
            viewModelScope.launch { app.refreshWeatherNow() }
        }
    }

    fun selectLayoutPreset(preset: LayoutPreset) {
        viewModelScope.launch {
            app.preferences.setLayoutPreset(preset, applyDefaultSlots = true)
        }
    }

    fun setSlotWidget(slotIndex: Int, type: WidgetType) {
        viewModelScope.launch {
            app.preferences.setSlotWidget(slotIndex, type)
        }
    }

    fun setSlideshowInterval(seconds: Int) {
        viewModelScope.launch { app.preferences.setSlideshowInterval(seconds) }
    }

    fun setPhotoKenBurns(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setPhotoKenBurns(enabled) }
    }

    fun setShowPhotoCaption(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setShowPhotoCaption(enabled) }
    }

    fun setUse24HourClock(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setUse24HourClock(enabled) }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch { app.preferences.setSpeedUnit(unit) }
    }

    fun setMapStyle(style: MapStyle) {
        viewModelScope.launch { app.preferences.setMapStyle(style) }
    }

    fun setMapZoom(zoom: Int) {
        viewModelScope.launch { app.preferences.setMapZoom(zoom) }
    }

    fun setPreviewDarkMode(dark: Boolean) {
        LiveDashboardHub.setDarkMode(dark)
    }

    fun importPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val updated = app.photoRepository.importPhotos(uris)
            LiveDashboardHub.updatePhotos(updated)
            _statusBanner.value = "Added ${uris.size} photo(s) to slideshow"
        }
    }

    fun deletePhoto(entry: PhotoEntry) {
        viewModelScope.launch {
            val updated = app.photoRepository.deletePhoto(entry)
            LiveDashboardHub.updatePhotos(updated)
        }
    }

    fun importCarPng(uri: Uri) {
        viewModelScope.launch {
            val bmp = app.photoRepository.importCarImage(uri)
            if (bmp != null) {
                LiveDashboardHub.updateCarBitmap(bmp)
                _statusBanner.value = "Custom Car PNG updated!"
            } else {
                _statusBanner.value = "Couldn't read that image"
            }
        }
    }

    fun clearCarPng() {
        viewModelScope.launch {
            app.photoRepository.clearCarImage()
            LiveDashboardHub.updateCarBitmap(null)
            _statusBanner.value = "Restored default 2.5D car silhouette"
        }
    }

    fun setCarLabel(label: String) {
        viewModelScope.launch { app.preferences.setCarLabel(label) }
    }

    fun setCarAccent(colorHex: Long) {
        viewModelScope.launch { app.preferences.setCarAccent(colorHex) }
    }

    fun setCarTilt3D(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setCarTilt3D(enabled) }
    }

    fun setShowCarInSpeed(enabled: Boolean) {
        viewModelScope.launch { app.preferences.setShowCarInSpeedWidget(enabled) }
    }

    fun searchCity(query: String) {
        viewModelScope.launch {
            _cityResults.value = app.weatherClient.searchCity(query)
        }
    }

    fun selectWeatherCity(city: CitySearchResult?) {
        viewModelScope.launch {
            if (city == null) {
                app.preferences.setCustomCity("", null, null)
            } else {
                app.preferences.setCustomCity(city.displayName.substringBefore(","), city.lat, city.lon)
            }
            _cityResults.value = emptyList()
            app.refreshWeatherNow()
        }
    }

    fun refreshWeather() {
        viewModelScope.launch { app.refreshWeatherNow() }
    }

    fun setRouteFromInput(queryOrGoogleMapsUrl: String) {
        viewModelScope.launch {
            app.applyRouteFromQuery(queryOrGoogleMapsUrl)
        }
    }

    fun clearRoute() {
        viewModelScope.launch { app.clearRoute() }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }
}
