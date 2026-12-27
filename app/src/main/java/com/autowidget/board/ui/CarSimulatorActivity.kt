package com.autowidget.board.ui

import android.content.Context
import android.graphics.Canvas
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.autowidget.board.AutoWidgetApp
import com.autowidget.board.car.DashboardCanvasRenderer
import com.autowidget.board.car.DemoModeSimulator
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.WidgetType
import com.autowidget.board.ui.theme.AccentBlue
import com.autowidget.board.ui.theme.AccentGreen
import com.autowidget.board.ui.theme.AutoWidgetTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SimulatorAspect(val label: String, val ratio: Float) {
    STANDARD_16_9("16:9", 16f / 9f),
    ULTRAWIDE_21_9("21:9", 21f / 9f),
    COOLWALK_SPLIT("Coolwalk Split", 16f / 9f)
}

/**
 * Full-screen landscape Android Auto head unit simulator.
 * Lets the user preview and interact with the exact Car Surface dashboard
 * (plus Coolwalk taskbar dock, ActionStrip, MapActionStrip, and optional Demo Drive mode)
 * without connecting to a physical car or DHU.
 */
class CarSimulatorActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val app = application as AutoWidgetApp
        setContent {
            AutoWidgetTheme {
                CarSimulatorScreen(
                    app = app,
                    onExit = { finish() }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun CarSimulatorScreen(
    app: AutoWidgetApp,
    onExit: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val simulator = remember { DemoModeSimulator(scope) }

    var aspect by remember { mutableStateOf(SimulatorAspect.STANDARD_16_9) }
    var demoActive by remember { mutableStateOf(true) }
    var clockStr by remember { mutableStateOf(SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())) }

    val config by LiveDashboardHub.config.collectAsState()
    val music by LiveDashboardHub.music.collectAsState()
    val telemetry by LiveDashboardHub.telemetry.collectAsState()
    val isDark by LiveDashboardHub.isDarkMode.collectAsState()

    // Start demo telemetry immediately so user sees an impressive live car cockpit
    DisposableEffect(Unit) {
        simulator.start()
        val clockJob = scope.launch {
            val fmt = SimpleDateFormat("h:mm", Locale.getDefault())
            while (true) {
                clockStr = fmt.format(Date())
                delay(10_000L)
            }
        }
        onDispose {
            clockJob.cancel()
            simulator.stop()
        }
    }

    val toggleDemo = {
        demoActive = !demoActive
        if (demoActive) simulator.start() else simulator.stop()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF03050A))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact simulator control bar (outside the head-unit bezel)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.DirectionsCar,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "Android Auto Simulator",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Spacer(Modifier.width(4.dp))

                SimulatorAspect.entries.forEach { opt ->
                    FilterChip(
                        selected = aspect == opt,
                        onClick = { aspect = opt },
                        label = { Text(opt.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentBlue.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                }

                FilterChip(
                    selected = demoActive,
                    onClick = toggleDemo,
                    leadingIcon = {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(14.dp))
                    },
                    label = { Text(if (demoActive) "Demo Drive ON" else "Live Data", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentGreen.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.height(28.dp)
                )

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = { LiveDashboardHub.setDarkMode(!isDark) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Day/Night",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onExit,
                    modifier = Modifier
                        .size(30.dp)
                        .background(Color(0xFF1F2937), CircleShape)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close Simulator",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Realistic Android Auto Head Unit Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0A0D12),
                    modifier = Modifier
                        .aspectRatio(aspect.ratio, matchHeightConstraintsFirst = true)
                        .border(2.dp, Color(0xFF283344), RoundedCornerShape(22.dp))
                        .padding(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left Android Auto Coolwalk Vertical Rail Dock
                        CoolwalkRailDock(
                            clock = clockStr,
                            batteryPct = telemetry.batteryPercent,
                            onCycleLayout = {
                                scope.launch {
                                    app.preferences.setLayoutPreset(config.layoutPreset.next(), false)
                                }
                            },
                            onNextPhoto = { LiveDashboardHub.advancePhoto() },
                            onToggleMusic = { LiveDashboardHub.onMediaTogglePlayPause?.invoke() },
                            onExit = onExit
                        )

                        Spacer(Modifier.width(6.dp))

                        // Main Android Auto Display Canvas Area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            if (aspect == SimulatorAspect.COOLWALK_SPLIT) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Main Card: AutoWidget Board
                                    Box(
                                        modifier = Modifier
                                            .weight(0.68f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(14.dp))
                                    ) {
                                        SimulatorCanvasHost(app)
                                        SimulatedActionOverlays(
                                            isPlaying = music.isPlaying,
                                            onCycleLayout = {
                                                scope.launch {
                                                    app.preferences.setLayoutPreset(config.layoutPreset.next(), false)
                                                }
                                            },
                                            onPlayPause = { LiveDashboardHub.onMediaTogglePlayPause?.invoke() },
                                            onNextTrack = { LiveDashboardHub.onMediaSkipNext?.invoke() },
                                            onNextPhoto = { LiveDashboardHub.advancePhoto() },
                                            onZoom = { delta ->
                                                val z = (config.mapZoom + delta).coerceIn(11, 18)
                                                scope.launch { app.preferences.setMapZoom(z) }
                                            }
                                        )
                                    }

                                    // Right Coolwalk companion card (Music mini-card mock)
                                    Column(
                                        modifier = Modifier
                                            .weight(0.32f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF151C2C))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "ANDROID AUTO CARD",
                                            fontSize = 9.sp,
                                            color = Color(0xFF94A3B8),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Column {
                                            Icon(
                                                Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = AccentBlue,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                music.title,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                music.artist,
                                                color = Color(0xFF94A3B8),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            IconButton(
                                                onClick = { LiveDashboardHub.onMediaTogglePlayPause?.invoke() },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .background(AccentBlue, CircleShape)
                                            ) {
                                                Icon(
                                                    if (music.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = "Play/Pause",
                                                    tint = Color(0xFF06111F)
                                                )
                                            }
                                            IconButton(
                                                onClick = { LiveDashboardHub.onMediaSkipNext?.invoke() },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .background(Color(0xFF26334B), CircleShape)
                                            ) {
                                                Icon(
                                                    Icons.Default.SkipNext,
                                                    contentDescription = "Next",
                                                    tint = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                SimulatorCanvasHost(app)
                                SimulatedActionOverlays(
                                    isPlaying = music.isPlaying,
                                    onCycleLayout = {
                                        scope.launch {
                                            app.preferences.setLayoutPreset(config.layoutPreset.next(), false)
                                        }
                                    },
                                    onPlayPause = { LiveDashboardHub.onMediaTogglePlayPause?.invoke() },
                                    onNextTrack = { LiveDashboardHub.onMediaSkipNext?.invoke() },
                                    onNextPhoto = { LiveDashboardHub.advancePhoto() },
                                    onZoom = { delta ->
                                        val z = (config.mapZoom + delta).coerceIn(11, 18)
                                        scope.launch { app.preferences.setMapZoom(z) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoolwalkRailDock(
    clock: String,
    batteryPct: Int,
    onCycleLayout: () -> Unit,
    onNextPhoto: () -> Unit,
    onToggleMusic: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(54.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0F141D))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Status cluster (Clock + Signal + Battery)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(clock, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Default.SignalCellularAlt, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(11.dp))
                Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(11.dp))
            }
            Text("$batteryPct%", color = Color(0xFF94A3B8), fontSize = 8.5.sp)
        }

        // Recent app shortcut icons (matches Coolwalk rail)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DockIcon(Icons.Default.GridView, tint = AccentBlue, highlighted = true, onClick = onCycleLayout)
            DockIcon(Icons.Default.Map, tint = Color(0xFF34D399), highlighted = false, onClick = onNextPhoto)
            DockIcon(Icons.Default.MusicNote, tint = Color(0xFFA78BFA), highlighted = false, onClick = onToggleMusic)
        }

        // Mic + App Drawer / Home
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Mic,
                contentDescription = "Assistant",
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1F2937))
                    .clickable(onClick = onExit),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Home, contentDescription = "Home", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DockIcon(
    icon: ImageVector,
    tint: Color,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) tint.copy(alpha = 0.2f) else Color(0xFF1B2433))
            .border(
                width = if (highlighted) 1.5.dp else 0.dp,
                color = if (highlighted) tint else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/**
 * Floating pills mirroring Android Auto NavigationTemplate's ActionStrip & MapActionStrip.
 */
@Composable
private fun SimulatedActionOverlays(
    isPlaying: Boolean,
    onCycleLayout: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onNextPhoto: () -> Unit,
    onZoom: (Int) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top ActionStrip
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xCC111827))
                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(24.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OverlayAction(Icons.Default.GridView, "Layout", onCycleLayout)
            OverlayAction(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/Pause", onPlayPause)
            OverlayAction(Icons.Default.SkipNext, "Next", onNextTrack)
        }

        // Right MapActionStrip
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xCC111827))
                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(24.dp))
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OverlayAction(Icons.Default.PhotoLibrary, "Next Photo", onNextPhoto)
            OverlayAction(Icons.Default.Add, "Zoom In") { onZoom(+1) }
            OverlayAction(Icons.Default.Remove, "Zoom Out") { onZoom(-1) }
        }
    }
}

@Composable
private fun OverlayAction(icon: ImageVector, desc: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SimulatorCanvasHost(app: AutoWidgetApp) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx -> FullSimulatorCanvasView(ctx, app) }
    )
}

private class FullSimulatorCanvasView(
    context: Context,
    private val app: AutoWidgetApp
) : View(context) {

    private val renderer = DashboardCanvasRenderer(app.photoRepository, app.mapTileCache)

    init {
        app.mapTileCache.onTileReady = { postInvalidateOnAnimation() }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        renderer.draw(canvas, width, height, null)
        postInvalidateDelayed(33L)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val hit = renderer.hitTestWidget(event.x, event.y)
            when (hit?.second) {
                WidgetType.PHOTO_SLIDESHOW -> LiveDashboardHub.advancePhoto()
                WidgetType.MUSIC -> LiveDashboardHub.onMediaTogglePlayPause?.invoke()
                WidgetType.WEATHER_CLOCK -> LiveDashboardHub.onRequestWeatherRefresh?.invoke()
                WidgetType.CAR_SHOWROOM, WidgetType.SPEED_BATTERY -> {
                    val cur = LiveDashboardHub.config.value.carTilt3DEnabled
                    app.appScope.launch { app.preferences.setCarTilt3D(!cur) }
                }
                else -> Unit
            }
            performClick()
            return true
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
