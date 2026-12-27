package com.autowidget.board.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.autowidget.board.car.widgets.CarShowroomRenderer
import com.autowidget.board.car.widgets.MapNavWidgetRenderer
import com.autowidget.board.car.widgets.MusicWidgetRenderer
import com.autowidget.board.car.widgets.PhotoWidgetRenderer
import com.autowidget.board.car.widgets.SpeedBatteryRenderer
import com.autowidget.board.car.widgets.WeatherClockRenderer
import com.autowidget.board.data.LayoutPreset
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.PhotoRepository
import com.autowidget.board.data.WidgetType
import com.autowidget.board.services.MapTileCache

/**
 * Shared pure-Canvas dashboard renderer used identically on:
 * 1) Android Auto Surface (via NavigationTemplate + SurfaceCallback)
 * 2) Phone Companion 16:9 Live Preview (via AndroidView)
 */
class DashboardCanvasRenderer(
    photoRepository: PhotoRepository,
    mapTileCache: MapTileCache
) {
    private val photoRenderer = PhotoWidgetRenderer(photoRepository)
    private val weatherRenderer = WeatherClockRenderer()
    private val musicRenderer = MusicWidgetRenderer()
    private val mapRenderer = MapNavWidgetRenderer(mapTileCache)
    private val speedRenderer = SpeedBatteryRenderer()
    private val carShowroomRenderer = CarShowroomRenderer()

    private val startTimeMs = System.currentTimeMillis()
    private var lastSlotRects: List<Pair<Int, RectF>> = emptyList()

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        visibleArea: Rect? = null
    ) {
        if (width <= 0 || height <= 0) return

        val nowMs = System.currentTimeMillis()
        val timeSec = (nowMs - startTimeMs) / 1000f
        val config = LiveDashboardHub.config.value
        val weather = LiveDashboardHub.weather.value
        val music = LiveDashboardHub.music.value
        val mapsNav = LiveDashboardHub.googleMapsNav.value
        val route = LiveDashboardHub.route.value
        val telemetry = LiveDashboardHub.telemetry.value
        val photos = LiveDashboardHub.photos.value
        val carBmp = LiveDashboardHub.carBitmap.value
        val advanceOffset = LiveDashboardHub.photoAdvanceCounter.value
        val isDark = LiveDashboardHub.isDarkMode.value
        val accent = config.carAccentHex.toInt()

        // Full-bleed sleek automotive backdrop
        canvas.drawRect(
            0f, 0f, width.toFloat(), height.toFloat(),
            Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    Color.parseColor("#070B13"),
                    Color.parseColor("#0F172A"),
                    Shader.TileMode.CLAMP
                )
            }
        )

        val safe = if (visibleArea != null && !visibleArea.isEmpty) {
            RectF(
                visibleArea.left.toFloat(),
                visibleArea.top.toFloat(),
                visibleArea.right.toFloat(),
                visibleArea.bottom.toFloat()
            )
        } else {
            RectF(0f, 0f, width.toFloat(), height.toFloat())
        }

        val outerPad = (minOf(safe.width(), safe.height()) * 0.028f).coerceIn(8f, 18f)
        val gap = (minOf(safe.width(), safe.height()) * 0.024f).coerceIn(8f, 16f)
        val cardRadius = (minOf(safe.width(), safe.height()) * 0.042f).coerceIn(12f, 24f)

        val content = RectF(
            safe.left + outerPad,
            safe.top + outerPad,
            safe.right - outerPad,
            safe.bottom - outerPad
        )

        val slots = computeSlotRects(config.layoutPreset, content, gap)
        lastSlotRects = slots

        for ((slotIdx, rect) in slots) {
            val type = config.widgetForSlot(slotIdx)
            when (type) {
                WidgetType.PHOTO_SLIDESHOW -> photoRenderer.draw(
                    canvas, rect, cardRadius, photos, config, advanceOffset, timeSec, nowMs
                )
                WidgetType.WEATHER_CLOCK -> weatherRenderer.draw(
                    canvas, rect, cardRadius, weather, config, timeSec, nowMs
                )
                WidgetType.MUSIC -> musicRenderer.draw(
                    canvas, rect, cardRadius, music, accent, timeSec, nowMs
                )
                WidgetType.MAP_NAV -> mapRenderer.draw(
                    canvas, rect, cardRadius, config, telemetry, mapsNav, route, isDark, timeSec
                )
                WidgetType.SPEED_BATTERY -> speedRenderer.draw(
                    canvas, rect, cardRadius, config, telemetry, carBmp, isDark, timeSec
                )
                WidgetType.CAR_SHOWROOM -> carShowroomRenderer.draw(
                    canvas, rect, cardRadius, config, telemetry, carBmp, isDark, timeSec
                )
            }
        }
    }

    fun hitTestWidget(x: Float, y: Float): Pair<Int, WidgetType>? {
        val config = LiveDashboardHub.config.value
        for ((idx, rect) in lastSlotRects) {
            if (rect.contains(x, y)) {
                return idx to config.widgetForSlot(idx)
            }
        }
        return null
    }

    private fun computeSlotRects(
        preset: LayoutPreset,
        c: RectF,
        gap: Float
    ): List<Pair<Int, RectF>> {
        val w = c.width()
        val h = c.height()
        return when (preset) {
            LayoutPreset.SINGLE -> listOf(0 to RectF(c))

            LayoutPreset.SPLIT_2 -> {
                val halfW = (w - gap) / 2f
                listOf(
                    0 to RectF(c.left, c.top, c.left + halfW, c.bottom),
                    1 to RectF(c.left + halfW + gap, c.top, c.right, c.bottom)
                )
            }

            LayoutPreset.HERO_PLUS_2 -> {
                val leftW = (w - gap) * 0.59f
                val rightLeft = c.left + leftW + gap
                val rowH = (h - gap) / 2f
                listOf(
                    0 to RectF(c.left, c.top, c.left + leftW, c.bottom),
                    1 to RectF(rightLeft, c.top, c.right, c.top + rowH),
                    2 to RectF(rightLeft, c.top + rowH + gap, c.right, c.bottom)
                )
            }

            LayoutPreset.HERO_PLUS_3 -> {
                val leftW = (w - gap) * 0.53f
                val rightLeft = c.left + leftW + gap
                val rowH = (h - gap * 2f) / 3f
                listOf(
                    0 to RectF(c.left, c.top, c.left + leftW, c.bottom),
                    1 to RectF(rightLeft, c.top, c.right, c.top + rowH),
                    2 to RectF(rightLeft, c.top + rowH + gap, c.right, c.top + rowH * 2f + gap),
                    3 to RectF(rightLeft, c.top + rowH * 2f + gap * 2f, c.right, c.bottom)
                )
            }

            LayoutPreset.BENTO_4 -> {
                val halfW = (w - gap) / 2f
                val halfH = (h - gap) / 2f
                listOf(
                    0 to RectF(c.left, c.top, c.left + halfW, c.top + halfH),
                    1 to RectF(c.left + halfW + gap, c.top, c.right, c.top + halfH),
                    2 to RectF(c.left, c.top + halfH + gap, c.left + halfW, c.bottom),
                    3 to RectF(c.left + halfW + gap, c.top + halfH + gap, c.right, c.bottom)
                )
            }
        }
    }
}
