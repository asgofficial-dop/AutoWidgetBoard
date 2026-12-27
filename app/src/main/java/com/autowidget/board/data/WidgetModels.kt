package com.autowidget.board.data

import android.graphics.Bitmap

enum class WidgetType(val title: String, val subtitle: String) {
    PHOTO_SLIDESHOW("Photo Frame", "Gallery slideshow with fade & Ken Burns motion"),
    WEATHER_CLOCK("Weather & Clock", "Animated sky, live weather, date & digital clock"),
    MUSIC("Now Playing", "Spotify / YT Music artwork, EQ & controls"),
    MAP_NAV("Maps & Route", "Live GPS mini-map, route polyline & Google Maps nav card"),
    SPEED_BATTERY("Speed & Battery", "Speedometer arc, compass, car view & battery ring"),
    CAR_SHOWROOM("My Car 2.5D", "Lightweight 2.5D tilted car PNG showroom spotlight")
}

enum class LayoutPreset(val title: String, val slotCount: Int, val defaultSlots: List<WidgetType>) {
    HERO_PLUS_3(
        title = "Hero + 3",
        slotCount = 4,
        defaultSlots = listOf(
            WidgetType.PHOTO_SLIDESHOW,
            WidgetType.MAP_NAV,
            WidgetType.WEATHER_CLOCK,
            WidgetType.MUSIC
        )
    ),
    BENTO_4(
        title = "2×2 Grid",
        slotCount = 4,
        defaultSlots = listOf(
            WidgetType.MAP_NAV,
            WidgetType.WEATHER_CLOCK,
            WidgetType.MUSIC,
            WidgetType.SPEED_BATTERY
        )
    ),
    HERO_PLUS_2(
        title = "Wide + 2",
        slotCount = 3,
        defaultSlots = listOf(
            WidgetType.MAP_NAV,
            WidgetType.WEATHER_CLOCK,
            WidgetType.MUSIC
        )
    ),
    SPLIT_2(
        title = "50 / 50",
        slotCount = 2,
        defaultSlots = listOf(
            WidgetType.PHOTO_SLIDESHOW,
            WidgetType.MAP_NAV
        )
    ),
    SINGLE(
        title = "Full Focus",
        slotCount = 1,
        defaultSlots = listOf(WidgetType.CAR_SHOWROOM)
    );

    fun next(): LayoutPreset {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class MapStyle(val title: String) {
    AUTO("Auto Day/Night"),
    VOYAGER("Light (Google-like)"),
    DARK("Dark Matter"),
    OSM("OpenStreetMap")
}

enum class SpeedUnit(val label: String, val factorFromMps: Float) {
    KMH("km/h", 3.6f),
    MPH("mph", 2.23694f)
}

enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    STORM,
    SNOW
}

data class GeoPoint(val lat: Double, val lon: Double)

data class DashboardConfig(
    val layoutPreset: LayoutPreset = LayoutPreset.HERO_PLUS_3,
    val slotWidgets: List<WidgetType> = LayoutPreset.HERO_PLUS_3.defaultSlots,
    val slideshowIntervalSec: Int = 10,
    val photoKenBurns: Boolean = true,
    val showPhotoCaption: Boolean = true,
    val use24HourClock: Boolean = false,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val mapStyle: MapStyle = MapStyle.AUTO,
    val mapZoom: Int = 15,
    val customCityName: String = "",
    val customCityLat: Double? = null,
    val customCityLon: Double? = null,
    val carLabel: String = "My Ride",
    val carAccentHex: Long = 0xFF4C9EFF,
    val carTilt3DEnabled: Boolean = true,
    val showCarInSpeedWidget: Boolean = true,
    val routeDestName: String = "",
    val routeDestLat: Double? = null,
    val routeDestLon: Double? = null
) {
    fun widgetForSlot(index: Int): WidgetType {
        return slotWidgets.getOrNull(index) ?: layoutPreset.defaultSlots.getOrElse(index) {
            WidgetType.WEATHER_CLOCK
        }
    }
}

data class WeatherState(
    val tempC: Float? = null,
    val feelsLikeC: Float? = null,
    val humidity: Int? = null,
    val windKmh: Float? = null,
    val condition: WeatherCondition = WeatherCondition.PARTLY_CLOUDY,
    val description: String = "Waiting for location",
    val cityName: String = "Current Location",
    val isDay: Boolean = true,
    val updatedAtMs: Long = 0L,
    val isLoading: Boolean = false
)

data class MusicState(
    val isPlaying: Boolean = false,
    val title: String = "No Music Playing",
    val artist: String = "Play Spotify, YT Music or any audio app",
    val album: String = "",
    val sourceApp: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionUpdatedAtMs: Long = 0L,
    val albumArt: Bitmap? = null,
    val hasActiveSession: Boolean = false
) {
    fun estimatedPositionMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (durationMs <= 0L) return 0L
        val raw = if (isPlaying && positionUpdatedAtMs > 0L) {
            positionMs + (nowMs - positionUpdatedAtMs).coerceAtLeast(0L)
        } else {
            positionMs
        }
        return raw.coerceIn(0L, durationMs)
    }
}

data class GoogleMapsNavState(
    val isActive: Boolean = false,
    val maneuverTitle: String = "",
    val roadSubtitle: String = "",
    val etaLine: String = "",
    val distanceText: String = "",
    val icon: Bitmap? = null,
    val updatedAtMs: Long = 0L
)

data class RouteState(
    val destinationName: String = "",
    val destination: GeoPoint? = null,
    val polyline: List<GeoPoint> = emptyList(),
    val distanceMeters: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val nextInstruction: String = "",
    val isLoading: Boolean = false,
    val statusMessage: String = ""
)

data class TelemetryState(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val speedMps: Float = 0f,
    val bearingDeg: Float = 0f,
    val accuracyMeters: Float = 0f,
    val hasLocation: Boolean = false,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val lastLocationAtMs: Long = 0L
)

data class PhotoEntry(
    val id: String,
    val filePath: String,
    val caption: String
)

data class PermissionsSnapshot(
    val hasLocationPermission: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val isCarConnected: Boolean = false
)
