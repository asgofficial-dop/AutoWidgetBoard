package com.autowidget.board.car

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.autowidget.board.AutoWidgetApp
import com.autowidget.board.R
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.WidgetType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Main Android Auto Screen using NavigationTemplate + custom SurfaceCallback Canvas rendering.
 * Runs a smooth ~30fps animation loop whenever the car Surface is visible.
 */
class DashboardCarScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {

    private val app = carContext.applicationContext as AutoWidgetApp
    private val renderer = DashboardCanvasRenderer(app.photoRepository, app.mapTileCache)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var visibleArea: Rect? = null
    private var renderLoopRunning = false
    private var musicStateJob: Job? = null
    private var routeRefreshJob: Job? = null
    private var lastKnownPlaying = false

    private val renderRunnable = object : Runnable {
        override fun run() {
            if (!renderLoopRunning) return
            drawFrame()
            mainHandler.postDelayed(this, FRAME_DELAY_MS)
        }
    }

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                app.telemetryTracker.start()
                LiveDashboardHub.updatePermissions { it.copy(isCarConnected = true) }
                app.mapTileCache.onTileReady = {
                    mainHandler.post { drawFrame() }
                }
                startObservers()
                startRenderLoop()
            }

            override fun onStop(owner: LifecycleOwner) {
                stopRenderLoop()
                stopObservers()
                LiveDashboardHub.updatePermissions { it.copy(isCarConnected = false) }
            }
        })
    }

    private fun startObservers() {
        musicStateJob?.cancel()
        musicStateJob = app.appScope.launch {
            LiveDashboardHub.music.collectLatest { state ->
                if (state.isPlaying != lastKnownPlaying) {
                    lastKnownPlaying = state.isPlaying
                    mainHandler.post { invalidate() }
                }
            }
        }
        routeRefreshJob?.cancel()
        routeRefreshJob = app.appScope.launch {
            while (true) {
                app.refreshActiveRouteFromCurrentLocation()
                delay(20_000L)
            }
        }
    }

    private fun stopObservers() {
        musicStateJob?.cancel()
        routeRefreshJob?.cancel()
    }

    private fun startRenderLoop() {
        if (renderLoopRunning || surface == null) return
        renderLoopRunning = true
        mainHandler.post(renderRunnable)
    }

    private fun stopRenderLoop() {
        renderLoopRunning = false
        mainHandler.removeCallbacks(renderRunnable)
    }

    private fun drawFrame() {
        val activeSurface = surface ?: return
        if (!activeSurface.isValid || surfaceWidth <= 0 || surfaceHeight <= 0) return

        val canvas = try {
            activeSurface.lockHardwareCanvas()
        } catch (_: Throwable) {
            runCatching { activeSurface.lockCanvas(null) }.getOrNull()
        } ?: return

        try {
            renderer.draw(canvas, surfaceWidth, surfaceHeight, visibleArea)
        } finally {
            runCatching { activeSurface.unlockCanvasAndPost(canvas) }
        }
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        surface = surfaceContainer.surface
        surfaceWidth = surfaceContainer.width
        surfaceHeight = surfaceContainer.height
        drawFrame()
        startRenderLoop()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = Rect(visibleArea)
        drawFrame()
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        if (this.visibleArea == null) {
            this.visibleArea = Rect(stableArea)
        }
        drawFrame()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        stopRenderLoop()
        surface = null
    }

    override fun onClick(x: Float, y: Float) {
        val hit = renderer.hitTestWidget(x, y) ?: return
        when (hit.second) {
            WidgetType.PHOTO_SLIDESHOW -> LiveDashboardHub.advancePhoto()
            WidgetType.MUSIC -> LiveDashboardHub.onMediaTogglePlayPause?.invoke()
            WidgetType.WEATHER_CLOCK -> LiveDashboardHub.onRequestWeatherRefresh?.invoke()
            WidgetType.MAP_NAV -> launchGoogleMaps()
            WidgetType.CAR_SHOWROOM, WidgetType.SPEED_BATTERY -> {
                val current = LiveDashboardHub.config.value.carTilt3DEnabled
                app.appScope.launch { app.preferences.setCarTilt3D(!current) }
            }
        }
        drawFrame()
    }

    override fun onGetTemplate(): Template {
        val isPlaying = LiveDashboardHub.music.value.isPlaying

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_layout))
                    .setOnClickListener { cycleLayoutPreset() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(if (isPlaying) R.drawable.ic_car_pause else R.drawable.ic_car_play))
                    .setOnClickListener { LiveDashboardHub.onMediaTogglePlayPause?.invoke() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_next))
                    .setOnClickListener { LiveDashboardHub.onMediaSkipNext?.invoke() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_map))
                    .setOnClickListener { launchGoogleMaps() }
                    .build()
            )
            .build()

        val mapActionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_photo))
                    .setOnClickListener {
                        LiveDashboardHub.advancePhoto()
                        drawFrame()
                    }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_zoom_in))
                    .setOnClickListener { adjustMapZoom(+1) }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(carIcon(R.drawable.ic_car_zoom_out))
                    .setOnClickListener { adjustMapZoom(-1) }
                    .build()
            )
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .setMapActionStrip(mapActionStrip)
            .build()
    }

    private fun cycleLayoutPreset() {
        val next = LiveDashboardHub.config.value.layoutPreset.next()
        app.appScope.launch {
            app.preferences.setLayoutPreset(next, applyDefaultSlots = false)
        }
    }

    private fun adjustMapZoom(delta: Int) {
        val next = (LiveDashboardHub.config.value.mapZoom + delta).coerceIn(11, 18)
        app.appScope.launch {
            app.preferences.setMapZoom(next)
        }
    }

    private fun launchGoogleMaps() {
        val route = LiveDashboardHub.route.value
        val intent = if (route.destination != null) {
            Intent(
                CarContext.ACTION_NAVIGATE,
                Uri.parse("geo:${route.destination.lat},${route.destination.lon}?q=${Uri.encode(route.destinationName)}")
            )
        } else {
            Intent(CarContext.ACTION_NAVIGATE, Uri.parse("geo:0,0"))
        }
        runCatching {
            carContext.startCarApp(intent)
        }
    }

    private fun carIcon(resId: Int): CarIcon {
        return CarIcon.Builder(IconCompat.createWithResource(carContext, resId)).build()
    }

    companion object {
        private const val FRAME_DELAY_MS = 33L // ~30 fps
    }
}
