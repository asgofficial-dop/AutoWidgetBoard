package com.autowidget.board.ui.components

import android.content.Intent
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.autowidget.board.data.LayoutPreset
import com.autowidget.board.data.MapStyle
import com.autowidget.board.data.SpeedUnit
import com.autowidget.board.data.WidgetType
import com.autowidget.board.ui.MainViewModel
import com.autowidget.board.ui.theme.AccentBlue
import com.autowidget.board.ui.theme.AccentGreen
import com.autowidget.board.ui.theme.BgObsidian
import com.autowidget.board.ui.theme.BorderSubtle
import com.autowidget.board.ui.theme.SurfaceCard
import com.autowidget.board.ui.theme.SurfaceElevated
import com.autowidget.board.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardConfigScreen(
    viewModel: MainViewModel,
    onRequestLocationPermission: () -> Unit
) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val carBmp by viewModel.carBitmap.collectAsState()
    val weather by viewModel.weather.collectAsState()
    val route by viewModel.route.collectAsState()
    val music by viewModel.music.collectAsState()
    val mapsNav by viewModel.mapsNav.collectAsState()
    val perms by viewModel.permissions.collectAsState()
    val isDark by viewModel.isDarkMode.collectAsState()
    val cityResults by viewModel.cityResults.collectAsState()
    val banner by viewModel.statusBanner.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissBanner()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Widgets" to Icons.Default.GridView,
        "Photos" to Icons.Default.PhotoLibrary,
        "My Car" to Icons.Default.DirectionsCar,
        "Maps & Weather" to Icons.Default.Map,
        "Setup" to Icons.Default.Settings
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        viewModel.importPhotos(uris)
    }

    val carPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importCarPng(uri)
    }

    Scaffold(
        containerColor = BgObsidian,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BgObsidian),
                title = {
                    Column {
                        Text(
                            "AutoWidget Board",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            if (perms.isCarConnected) "Android Auto connected" else "Live 16:9 car preview",
                            color = if (perms.isCarConnected) AccentGreen else TextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        context.startActivity(Intent(context, com.autowidget.board.ui.CarSimulatorActivity::class.java))
                    }) {
                        Icon(
                            Icons.Default.Fullscreen,
                            contentDescription = "Open Full-Screen Android Auto Simulator",
                            tint = AccentBlue
                        )
                    }
                    IconButton(onClick = { viewModel.setPreviewDarkMode(!isDark) }) {
                        Icon(
                            if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Day/Night Preview"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Persistent Live 16:9 Android Auto Screen Preview + quick Simulator launch pill
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                CarScreenPreview(onWidgetTapped = { type ->
                    when (type) {
                        WidgetType.PHOTO_SLIDESHOW -> viewModel.showMessage("Next photo")
                        WidgetType.WEATHER_CLOCK -> viewModel.showMessage("Refreshing weather...")
                        WidgetType.MUSIC -> viewModel.showMessage("Play / Pause toggled")
                        WidgetType.MAP_NAV -> selectedTab = 3
                        WidgetType.CAR_SHOWROOM, WidgetType.SPEED_BATTERY -> selectedTab = 2
                    }
                })
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xDD0F172A))
                        .border(1.dp, AccentBlue.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .clickable {
                            context.startActivity(
                                Intent(context, com.autowidget.board.ui.CarSimulatorActivity::class.java)
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        "Simulate in Car",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = BgObsidian,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) },
                        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> item {
                        WidgetsTabContent(
                            layoutPreset = config.layoutPreset,
                            slotWidgets = List(config.layoutPreset.slotCount) { config.widgetForSlot(it) },
                            use24h = config.use24HourClock,
                            speedUnit = config.speedUnit,
                            onSelectPreset = viewModel::selectLayoutPreset,
                            onSelectSlotWidget = viewModel::setSlotWidget,
                            onToggle24h = viewModel::setUse24HourClock,
                            onSelectSpeedUnit = viewModel::setSpeedUnit
                        )
                    }

                    1 -> item {
                        PhotosTabContent(
                            photos = photos,
                            intervalSec = config.slideshowIntervalSec,
                            kenBurns = config.photoKenBurns,
                            showCaption = config.showPhotoCaption,
                            onAddPhotos = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onDeletePhoto = viewModel::deletePhoto,
                            onIntervalChange = viewModel::setSlideshowInterval,
                            onToggleKenBurns = viewModel::setPhotoKenBurns,
                            onToggleCaption = viewModel::setShowPhotoCaption
                        )
                    }

                    2 -> item {
                        CarTabContent(
                            carLabel = config.carLabel,
                            carAccentHex = config.carAccentHex,
                            tilt3D = config.carTilt3DEnabled,
                            showInSpeed = config.showCarInSpeedWidget,
                            hasCustomPng = carBmp != null,
                            onPickCarPng = {
                                carPngLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onResetCarPng = viewModel::clearCarPng,
                            onLabelChange = viewModel::setCarLabel,
                            onAccentChange = viewModel::setCarAccent,
                            onToggleTilt = viewModel::setCarTilt3D,
                            onToggleShowInSpeed = viewModel::setShowCarInSpeed
                        )
                    }

                    3 -> item {
                        MapsWeatherTabContent(
                            mapStyle = config.mapStyle,
                            mapZoom = config.mapZoom,
                            routeStatus = route.statusMessage,
                            routeDestName = route.destinationName,
                            routeLoading = route.isLoading,
                            weatherCity = weather.cityName,
                            weatherDesc = weather.tempC?.let { "${it.toInt()}°C • ${weather.description}" } ?: weather.description,
                            cityResults = cityResults,
                            onMapStyleChange = viewModel::setMapStyle,
                            onMapZoomChange = viewModel::setMapZoom,
                            onApplyRoute = viewModel::setRouteFromInput,
                            onClearRoute = viewModel::clearRoute,
                            onSearchCity = viewModel::searchCity,
                            onSelectCity = viewModel::selectWeatherCity,
                            onUseGpsCity = { viewModel.selectWeatherCity(null) },
                            onRefreshWeather = viewModel::refreshWeather
                        )
                    }

                    4 -> item {
                        SetupTabContent(
                            hasLocation = perms.hasLocationPermission,
                            hasNotifAccess = perms.hasNotificationAccess,
                            musicActive = music.hasActiveSession,
                            musicTitle = music.title,
                            mapsNavActive = mapsNav.isActive,
                            mapsNavText = mapsNav.maneuverTitle,
                            onRequestLocation = onRequestLocationPermission,
                            onOpenNotifSettings = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            },
                            onRefreshPerms = viewModel::refreshPermissions
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetsTabContent(
    layoutPreset: LayoutPreset,
    slotWidgets: List<WidgetType>,
    use24h: Boolean,
    speedUnit: SpeedUnit,
    onSelectPreset: (LayoutPreset) -> Unit,
    onSelectSlotWidget: (Int, WidgetType) -> Unit,
    onToggle24h: (Boolean) -> Unit,
    onSelectSpeedUnit: (SpeedUnit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "Parallel Screen Layout") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LayoutPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == layoutPreset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.title) }
                    )
                }
            }
        }

        SectionCard(title = "Choose Widget for Each Slot") {
            slotWidgets.forEachIndexed { idx, current ->
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(
                        "Slot ${idx + 1}" + if (idx == 0 && layoutPreset != LayoutPreset.BENTO_4 && layoutPreset != LayoutPreset.SPLIT_2) " (Main)" else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentBlue
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetType.entries.forEach { widget ->
                            FilterChip(
                                selected = widget == current,
                                onClick = { onSelectSlotWidget(idx, widget) },
                                label = { Text(widget.title, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }

        SectionCard(title = "Display Preferences") {
            ToggleRow("24-hour clock format", use24h, onToggle24h)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Speed unit", color = TextSecondary, modifier = Modifier.weight(1f))
                SpeedUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = unit == speedUnit,
                        onClick = { onSelectSpeedUnit(unit) },
                        label = { Text(unit.label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotosTabContent(
    photos: List<com.autowidget.board.data.PhotoEntry>,
    intervalSec: Int,
    kenBurns: Boolean,
    showCaption: Boolean,
    onAddPhotos: () -> Unit,
    onDeletePhoto: (com.autowidget.board.data.PhotoEntry) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onToggleKenBurns: (Boolean) -> Unit,
    onToggleCaption: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "Photo Frame Slideshow (${photos.size})") {
            Button(onClick = onAddPhotos, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Pick Photos from Gallery")
            }

            if (photos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(photos, key = { it.id }) { item ->
                        val bmp = remember(item.filePath) { BitmapFactory.decodeFile(item.filePath) }
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = item.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            IconButton(
                                onClick = { onDeletePhoto(item) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(26.dp)
                                    .background(Color(0xBB000000), CircleShape)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    "No photos added yet — the car screen shows a calm sunset preview until you add photos.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        SectionCard(title = "Slideshow Animation") {
            Text("Slide interval: ${intervalSec}s", color = TextSecondary)
            Slider(
                value = intervalSec.toFloat(),
                onValueChange = { onIntervalChange(it.toInt()) },
                valueRange = 4f..60f
            )
            ToggleRow("Smooth Ken Burns pan/zoom", kenBurns, onToggleKenBurns)
            ToggleRow("Show counter & dots overlay", showCaption, onToggleCaption)
        }
    }
}

@Composable
private fun CarTabContent(
    carLabel: String,
    carAccentHex: Long,
    tilt3D: Boolean,
    showInSpeed: Boolean,
    hasCustomPng: Boolean,
    onPickCarPng: () -> Unit,
    onResetCarPng: () -> Unit,
    onLabelChange: (String) -> Unit,
    onAccentChange: (Long) -> Unit,
    onToggleTilt: (Boolean) -> Unit,
    onToggleShowInSpeed: (Boolean) -> Unit
) {
    var draftLabel by remember(carLabel) { mutableStateOf(carLabel) }
    val swatches = listOf(0xFF4C9EFF, 0xFF10B981, 0xFFF59E0B, 0xFFEF4444, 0xFF8B5CF6, 0xFFEC4899, 0xFFE2E8F0)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "Lightweight 2.5D Car Image") {
            Text(
                "Uses a transparent PNG of your car with Android's built-in Camera 3D tilt, glowing showroom rings & shadow — zero heavy 3D engine.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onPickCarPng, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasCustomPng) "Change Car PNG" else "Upload Car PNG")
                }
                if (hasCustomPng) {
                    OutlinedButton(onClick = onResetCarPng) {
                        Icon(Icons.Default.Delete, contentDescription = "Reset")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = draftLabel,
                onValueChange = {
                    draftLabel = it
                    onLabelChange(it)
                },
                label = { Text("Car Name / Badge") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard(title = "Showroom Glow & 2.5D Motion") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                swatches.forEach { hex ->
                    val selected = hex == carAccentHex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.Transparent, CircleShape)
                            .clickable { onAccentChange(hex) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            ToggleRow("2.5D perspective tilt animation", tilt3D, onToggleTilt)
            ToggleRow("Show car inside Speed & Battery widget", showInSpeed, onToggleShowInSpeed)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapsWeatherTabContent(
    mapStyle: MapStyle,
    mapZoom: Int,
    routeStatus: String,
    routeDestName: String,
    routeLoading: Boolean,
    weatherCity: String,
    weatherDesc: String,
    cityResults: List<com.autowidget.board.services.CitySearchResult>,
    onMapStyleChange: (MapStyle) -> Unit,
    onMapZoomChange: (Int) -> Unit,
    onApplyRoute: (String) -> Unit,
    onClearRoute: () -> Unit,
    onSearchCity: (String) -> Unit,
    onSelectCity: (com.autowidget.board.services.CitySearchResult) -> Unit,
    onUseGpsCity: () -> Unit,
    onRefreshWeather: () -> Unit
) {
    var routeQuery by remember { mutableStateOf("") }
    var cityQuery by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "Route from Google Maps Link or Search") {
            Text(
                "Tip: In Google Maps, tap Share → AutoWidget Board, OR paste any destination / maps.app.goo.gl link below to draw the route polyline on the mini-map.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = routeQuery,
                onValueChange = { routeQuery = it },
                label = { Text("Paste Google Maps link or place name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onApplyRoute(routeQuery) },
                    enabled = routeQuery.isNotBlank() && !routeLoading,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Route, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (routeLoading) "Loading..." else "Plot Route")
                }
                if (routeDestName.isNotBlank()) {
                    OutlinedButton(onClick = onClearRoute) { Text("Clear") }
                }
            }
            if (routeStatus.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(routeStatus, color = AccentGreen, style = MaterialTheme.typography.bodySmall)
            }
        }

        SectionCard(title = "Mini-Map Style & Zoom") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MapStyle.entries.forEach { style ->
                    FilterChip(
                        selected = style == mapStyle,
                        onClick = { onMapStyleChange(style) },
                        label = { Text(style.title) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Default zoom: $mapZoom", color = TextSecondary)
            Slider(
                value = mapZoom.toFloat(),
                onValueChange = { onMapZoomChange(it.toInt()) },
                valueRange = 11f..18f,
                steps = 6
            )
        }

        SectionCard(title = "Weather Location (Open-Meteo)") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(weatherCity, fontWeight = FontWeight.SemiBold)
                    Text(weatherDesc, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onRefreshWeather) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Weather")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cityQuery,
                onValueChange = { cityQuery = it },
                label = { Text("Override city (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onSearchCity(cityQuery) }, enabled = cityQuery.length >= 2) {
                    Text("Search")
                }
                OutlinedButton(onClick = onUseGpsCity) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Use GPS")
                }
            }
            cityResults.forEach { res ->
                Text(
                    res.displayName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectCity(res)
                            cityQuery = ""
                        }
                        .padding(vertical = 8.dp),
                    color = AccentBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SetupTabContent(
    hasLocation: Boolean,
    hasNotifAccess: Boolean,
    musicActive: Boolean,
    musicTitle: String,
    mapsNavActive: Boolean,
    mapsNavText: String,
    onRequestLocation: () -> Unit,
    onOpenNotifSettings: () -> Unit,
    onRefreshPerms: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(title = "Permissions & Live Sync") {
            StatusActionRow(
                icon = Icons.Default.LocationOn,
                title = "GPS Location",
                subtitle = if (hasLocation) "Active — powers Mini-Map, Speedometer & Weather" else "Grant for live GPS map & speed",
                ok = hasLocation,
                actionText = "Allow",
                onClick = onRequestLocation
            )
            Spacer(Modifier.height(10.dp))
            StatusActionRow(
                icon = Icons.Default.Notifications,
                title = "Notification Access",
                subtitle = if (hasNotifAccess) {
                    "Connected • Music: ${if (musicActive) musicTitle else "Idle"} • Maps: ${if (mapsNavActive) mapsNavText else "Idle"}"
                } else {
                    "Required for Spotify/YT Music & live Google Maps turn-by-turn"
                },
                ok = hasNotifAccess,
                actionText = "Open",
                onClick = onOpenNotifSettings
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onRefreshPerms, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Re-check Status")
            }
        }

        SectionCard(title = "Enable on Android Auto (Sideload)") {
            val steps = listOf(
                "1. Open Phone Settings → Android Auto → tap 'Version' 10 times to unlock Developer mode.",
                "2. Tap top-right ⋮ menu → Developer settings → enable 'Unknown sources'.",
                "3. Connect to your car (or Android Auto DHU) and open 'AutoWidget Board' from the car launcher.",
                "4. Optional: Share any destination from Google Maps to AutoWidget Board to plot its route!"
            )
            steps.forEach {
                Text(it, color = TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StatusActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ok: Boolean,
    actionText: String,
    onClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = if (ok) AccentGreen else AccentBlue)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp))
                Icon(
                    if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (ok) AccentGreen else Color(0xFFF59E0B),
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = if (ok) SurfaceElevated else AccentBlue),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(if (ok) "OK" else actionText, color = if (ok) Color.White else Color(0xFF06111F))
        }
    }
}
