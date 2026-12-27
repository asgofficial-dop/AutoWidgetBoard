package com.autowidget.board.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dashboardDataStore by preferencesDataStore(name = "auto_widget_board_prefs")

class DashboardPreferences(private val context: Context) {

    private object Keys {
        val LAYOUT_PRESET = stringPreferencesKey("layout_preset")
        val SLOT_WIDGETS = stringPreferencesKey("slot_widgets")
        val SLIDESHOW_SEC = intPreferencesKey("slideshow_sec")
        val KEN_BURNS = booleanPreferencesKey("ken_burns")
        val SHOW_PHOTO_CAPTION = booleanPreferencesKey("show_photo_caption")
        val CLOCK_24H = booleanPreferencesKey("clock_24h")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val MAP_ZOOM = intPreferencesKey("map_zoom")
        val CITY_NAME = stringPreferencesKey("city_name")
        val CITY_LAT = doublePreferencesKey("city_lat")
        val CITY_LON = doublePreferencesKey("city_lon")
        val CAR_LABEL = stringPreferencesKey("car_label")
        val CAR_ACCENT = longPreferencesKey("car_accent")
        val CAR_TILT_3D = booleanPreferencesKey("car_tilt_3d")
        val SHOW_CAR_IN_SPEED = booleanPreferencesKey("show_car_in_speed")
        val ROUTE_DEST_NAME = stringPreferencesKey("route_dest_name")
        val ROUTE_DEST_LAT = doublePreferencesKey("route_dest_lat")
        val ROUTE_DEST_LON = doublePreferencesKey("route_dest_lon")
    }

    val configFlow: Flow<DashboardConfig> = context.dashboardDataStore.data.map { prefs ->
        val preset = prefs[Keys.LAYOUT_PRESET]
            ?.let { runCatching { LayoutPreset.valueOf(it) }.getOrNull() }
            ?: LayoutPreset.HERO_PLUS_3

        val parsedSlots = prefs[Keys.SLOT_WIDGETS]
            ?.split(",")
            ?.mapNotNull { token -> runCatching { WidgetType.valueOf(token.trim()) }.getOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: preset.defaultSlots

        val speedUnit = prefs[Keys.SPEED_UNIT]
            ?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() }
            ?: SpeedUnit.KMH

        val mapStyle = prefs[Keys.MAP_STYLE]
            ?.let { runCatching { MapStyle.valueOf(it) }.getOrNull() }
            ?: MapStyle.AUTO

        DashboardConfig(
            layoutPreset = preset,
            slotWidgets = ensureFourSlots(parsedSlots, preset.defaultSlots),
            slideshowIntervalSec = (prefs[Keys.SLIDESHOW_SEC] ?: 10).coerceIn(4, 60),
            photoKenBurns = prefs[Keys.KEN_BURNS] ?: true,
            showPhotoCaption = prefs[Keys.SHOW_PHOTO_CAPTION] ?: true,
            use24HourClock = prefs[Keys.CLOCK_24H] ?: false,
            speedUnit = speedUnit,
            mapStyle = mapStyle,
            mapZoom = (prefs[Keys.MAP_ZOOM] ?: 15).coerceIn(11, 18),
            customCityName = prefs[Keys.CITY_NAME] ?: "",
            customCityLat = prefs[Keys.CITY_LAT],
            customCityLon = prefs[Keys.CITY_LON],
            carLabel = prefs[Keys.CAR_LABEL] ?: "My Ride",
            carAccentHex = prefs[Keys.CAR_ACCENT] ?: 0xFF4C9EFF,
            carTilt3DEnabled = prefs[Keys.CAR_TILT_3D] ?: true,
            showCarInSpeedWidget = prefs[Keys.SHOW_CAR_IN_SPEED] ?: true,
            routeDestName = prefs[Keys.ROUTE_DEST_NAME] ?: "",
            routeDestLat = prefs[Keys.ROUTE_DEST_LAT],
            routeDestLon = prefs[Keys.ROUTE_DEST_LON]
        )
    }

    suspend fun setLayoutPreset(preset: LayoutPreset, applyDefaultSlots: Boolean = false) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.LAYOUT_PRESET] = preset.name
            if (applyDefaultSlots || !prefs.contains(Keys.SLOT_WIDGETS)) {
                prefs[Keys.SLOT_WIDGETS] = ensureFourSlots(preset.defaultSlots, preset.defaultSlots)
                    .joinToString(",") { it.name }
            }
        }
    }

    suspend fun setSlotWidget(slotIndex: Int, type: WidgetType) {
        context.dashboardDataStore.edit { prefs ->
            val current = prefs[Keys.SLOT_WIDGETS]
                ?.split(",")
                ?.mapNotNull { runCatching { WidgetType.valueOf(it.trim()) }.getOrNull() }
                ?: LayoutPreset.HERO_PLUS_3.defaultSlots
            val mutable = ensureFourSlots(current, LayoutPreset.HERO_PLUS_3.defaultSlots).toMutableList()
            if (slotIndex in mutable.indices) {
                mutable[slotIndex] = type
            }
            prefs[Keys.SLOT_WIDGETS] = mutable.joinToString(",") { it.name }
        }
    }

    suspend fun setSlideshowInterval(seconds: Int) {
        context.dashboardDataStore.edit { it[Keys.SLIDESHOW_SEC] = seconds.coerceIn(4, 60) }
    }

    suspend fun setPhotoKenBurns(enabled: Boolean) {
        context.dashboardDataStore.edit { it[Keys.KEN_BURNS] = enabled }
    }

    suspend fun setShowPhotoCaption(enabled: Boolean) {
        context.dashboardDataStore.edit { it[Keys.SHOW_PHOTO_CAPTION] = enabled }
    }

    suspend fun setUse24HourClock(enabled: Boolean) {
        context.dashboardDataStore.edit { it[Keys.CLOCK_24H] = enabled }
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.dashboardDataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
    }

    suspend fun setMapStyle(style: MapStyle) {
        context.dashboardDataStore.edit { it[Keys.MAP_STYLE] = style.name }
    }

    suspend fun setMapZoom(zoom: Int) {
        context.dashboardDataStore.edit { it[Keys.MAP_ZOOM] = zoom.coerceIn(11, 18) }
    }

    suspend fun setCustomCity(name: String, lat: Double?, lon: Double?) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.CITY_NAME] = name
            if (lat != null && lon != null) {
                prefs[Keys.CITY_LAT] = lat
                prefs[Keys.CITY_LON] = lon
            } else {
                prefs.remove(Keys.CITY_LAT)
                prefs.remove(Keys.CITY_LON)
            }
        }
    }

    suspend fun setCarLabel(label: String) {
        context.dashboardDataStore.edit { it[Keys.CAR_LABEL] = label.trim().ifEmpty { "My Ride" } }
    }

    suspend fun setCarAccent(colorHex: Long) {
        context.dashboardDataStore.edit { it[Keys.CAR_ACCENT] = colorHex }
    }

    suspend fun setCarTilt3D(enabled: Boolean) {
        context.dashboardDataStore.edit { it[Keys.CAR_TILT_3D] = enabled }
    }

    suspend fun setShowCarInSpeedWidget(enabled: Boolean) {
        context.dashboardDataStore.edit { it[Keys.SHOW_CAR_IN_SPEED] = enabled }
    }

    suspend fun setRouteDestination(name: String, point: GeoPoint?) {
        context.dashboardDataStore.edit { prefs ->
            if (point != null) {
                prefs[Keys.ROUTE_DEST_NAME] = name
                prefs[Keys.ROUTE_DEST_LAT] = point.lat
                prefs[Keys.ROUTE_DEST_LON] = point.lon
            } else {
                prefs.remove(Keys.ROUTE_DEST_NAME)
                prefs.remove(Keys.ROUTE_DEST_LAT)
                prefs.remove(Keys.ROUTE_DEST_LON)
            }
        }
    }

    private fun ensureFourSlots(items: List<WidgetType>, fallback: List<WidgetType>): List<WidgetType> {
        val result = ArrayList<WidgetType>(4)
        for (i in 0 until 4) {
            result.add(
                items.getOrNull(i)
                    ?: fallback.getOrNull(i)
                    ?: WidgetType.entries[i % WidgetType.entries.size]
            )
        }
        return result
    }
}
