package com.autowidget.board.car.widgets

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import com.autowidget.board.data.DashboardConfig
import com.autowidget.board.data.GeoPoint
import com.autowidget.board.data.GoogleMapsNavState
import com.autowidget.board.data.RouteState
import com.autowidget.board.data.TelemetryState
import com.autowidget.board.services.MapTileCache
import com.autowidget.board.services.RouteClient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/**
 * Renders a crisp Google-Maps-styled live mini-map (CartoDB Voyager / Dark Matter / OSM tiles)
 * directly onto Android Auto's Canvas with:
 * - Glowing blue OSRM driving route polyline (from Google Maps Share link or search)
 * - Live pulsing GPS location blue dot + heading arrow
 * - Live Google Maps turn-by-turn green banner synced via NotificationListenerService
 */
class MapNavWidgetRenderer(private val tileCache: MapTileCache) {

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        config: DashboardConfig,
        telemetry: TelemetryState,
        googleMapsNav: GoogleMapsNavState,
        route: RouteState,
        isDarkMode: Boolean,
        timeSec: Float
    ) {
        val styleKey = tileCache.resolveEffectiveStyle(config.mapStyle, isDarkMode)
        val isLightMap = styleKey == "voyager" || styleKey == "osm"

        DrawUtils.withRoundedClip(canvas, bounds, radius) {
            // Clean map base color while tiles stream in
            canvas.drawRect(
                bounds,
                Paint().apply {
                    color = if (isLightMap) Color.parseColor("#E5ECF2") else Color.parseColor("#111926")
                }
            )

            // Fallback to New Delhi center until first GPS fix arrives
            val centerLat = telemetry.latitude ?: 28.6139
            val centerLon = telemetry.longitude ?: 77.2090
            val zoom = config.mapZoom.coerceIn(11, 18)

            val worldTileSize = 256.0
            val n = 2.0.pow(zoom.toDouble())
            val centerWorldX = lonToWorldX(centerLon, n) * worldTileSize
            val centerWorldY = latToWorldY(centerLat, n) * worldTileSize

            val cx = bounds.centerX()
            val cy = bounds.centerY() + (if (googleMapsNav.isActive) bounds.height() * 0.08f else 0f)

            val minTileX = floor((centerWorldX - (cx - bounds.left)) / worldTileSize).toInt()
            val maxTileX = floor((centerWorldX + (bounds.right - cx)) / worldTileSize).toInt()
            val minTileY = floor((centerWorldY - (cy - bounds.top)) / worldTileSize).toInt()
            val maxTileY = floor((centerWorldY + (bounds.bottom - cy)) / worldTileSize).toInt()

            val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
            var drewAnyTile = false

            for (tx in minTileX..maxTileX) {
                for (ty in minTileY..maxTileY) {
                    val bmp = tileCache.getTile(styleKey, zoom, tx, ty)
                    if (bmp != null && !bmp.isRecycled) {
                        val dx = (tx * worldTileSize - centerWorldX + cx).toFloat()
                        val dy = (ty * worldTileSize - centerWorldY + cy).toFloat()
                        val dst = RectF(dx, dy, dx + worldTileSize.toFloat() + 1f, dy + worldTileSize.toFloat() + 1f)
                        canvas.drawBitmap(bmp, null, dst, tilePaint)
                        drewAnyTile = true
                    }
                }
            }

            if (!drewAnyTile) {
                drawSubtleGridFallback(canvas, bounds, isLightMap)
            }

            // Draw OSRM Route Polyline (Google Maps-style blue path with darker casing)
            if (route.polyline.size >= 2) {
                val path = Path()
                route.polyline.forEachIndexed { idx, pt ->
                    val px = (lonToWorldX(pt.lon, n) * worldTileSize - centerWorldX + cx).toFloat()
                    val py = (latToWorldY(pt.lat, n) * worldTileSize - centerWorldY + cy).toFloat()
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(
                    path,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#1D4ED8")
                        style = Paint.Style.STROKE
                        strokeWidth = 13f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                )
                canvas.drawPath(
                    path,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#60A5FA")
                        style = Paint.Style.STROKE
                        strokeWidth = 7.5f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                )
            }

            // Destination Pin if set
            route.destination?.let { dest ->
                val dx = (lonToWorldX(dest.lon, n) * worldTileSize - centerWorldX + cx).toFloat()
                val dy = (latToWorldY(dest.lat, n) * worldTileSize - centerWorldY + cy).toFloat()
                if (dx in bounds.left - 30f..bounds.right + 30f && dy in bounds.top - 30f..bounds.bottom + 30f) {
                    canvas.drawCircle(dx, dy, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    canvas.drawCircle(dx, dy, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EA4335") })
                }
            }

            // Live pulsing GPS blue dot + heading cone
            drawLocationPuck(canvas, cx, cy, telemetry.bearingDeg, timeSec)

            val pad = (minOf(bounds.width(), bounds.height()) * 0.055f).coerceIn(10f, 20f)

            // Google Maps Turn-by-Turn Green Banner (when Google Maps is actively navigating)
            if (googleMapsNav.isActive) {
                drawGoogleMapsBanner(canvas, bounds, pad, googleMapsNav)
            } else if (route.destination != null) {
                // OSRM route destination pill
                drawRoutePill(canvas, bounds, pad, route, isLightMap)
            } else {
                // Subtle corner label
                val chipPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isLightMap) Color.parseColor("#0F172A") else Color.WHITE
                    textSize = (bounds.height() * 0.068f).coerceIn(10f, 14f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val label = if (telemetry.hasLocation) "LIVE MAP" else "MAP PREVIEW"
                val w = chipPaint.measureText(label) + 22f
                val h = chipPaint.textSize * 1.8f
                val r = RectF(bounds.left + pad, bounds.top + pad, bounds.left + pad + w, bounds.top + pad + h)
                canvas.drawRoundRect(
                    r, h / 2f, h / 2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (isLightMap) Color.argb(225, 255, 255, 255) else Color.argb(200, 15, 23, 42)
                    }
                )
                canvas.drawText(label, r.left + 11f, r.centerY() + chipPaint.textSize * 0.35f, chipPaint)
            }

            // Bottom-left tiny attribution badge (CartoDB / OSM)
            val attrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isLightMap) Color.argb(150, 30, 41, 59) else Color.argb(145, 226, 232, 240)
                textSize = 9.5f
            }
            val attrText = if (styleKey == "osm") "© OSM" else "© OSM • CARTO"
            canvas.drawText(attrText, bounds.left + pad, bounds.bottom - 8f, attrPaint)

            // Bottom-right "Open Maps" / ETA chip
            val etaChipText = when {
                googleMapsNav.isActive && googleMapsNav.etaLine.isNotBlank() -> googleMapsNav.etaLine
                route.distanceMeters > 0.0 -> "${RouteClient.formatDistance(route.distanceMeters)} • ${RouteClient.formatDuration(route.durationSeconds)}"
                else -> "Tap for Maps"
            }
            val etaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (bounds.height() * 0.068f).coerceIn(10f, 14f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val maxChipW = bounds.width() * 0.58f
            val clipped = DrawUtils.ellipsize(etaChipText, etaPaint, maxChipW - 22f)
            val cw = etaPaint.measureText(clipped) + 22f
            val ch = etaPaint.textSize * 1.85f
            val cr = RectF(bounds.right - pad - cw, bounds.bottom - pad - ch, bounds.right - pad, bounds.bottom - pad)
            canvas.drawRoundRect(
                cr, ch / 2f, ch / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (googleMapsNav.isActive) Color.parseColor("#0F9D58") else Color.argb(215, 15, 23, 42)
                }
            )
            canvas.drawText(clipped, cr.left + 11f, cr.centerY() + etaPaint.textSize * 0.34f, etaPaint)
        }

        canvas.drawRoundRect(
            bounds, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(56, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
        )
    }

    private fun drawGoogleMapsBanner(
        canvas: Canvas,
        bounds: RectF,
        pad: Float,
        nav: GoogleMapsNavState
    ) {
        val bannerH = (bounds.height() * 0.27f).coerceIn(48f, 84f)
        val bannerRect = RectF(bounds.left + pad, bounds.top + pad, bounds.right - pad, bounds.top + pad + bannerH)
        canvas.drawRoundRect(
            bannerRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bannerRect.left, bannerRect.top, bannerRect.right, bannerRect.bottom,
                    Color.parseColor("#0F9D58"),
                    Color.parseColor("#0B8043"),
                    Shader.TileMode.CLAMP
                )
            }
        )

        var textLeft = bannerRect.left + 14f
        nav.icon?.takeIf { !it.isRecycled }?.let { bmp ->
            val iconS = bannerH * 0.62f
            val ir = RectF(
                bannerRect.left + 12f,
                bannerRect.centerY() - iconS / 2f,
                bannerRect.left + 12f + iconS,
                bannerRect.centerY() + iconS / 2f
            )
            DrawUtils.drawFitCenterBitmap(canvas, bmp, ir)
            textLeft = ir.right + 12f
        }

        val maxW = (bannerRect.right - 14f - textLeft).coerceAtLeast(30f)
        val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (bannerH * 0.34f).coerceIn(12f, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 236, 253, 245)
            textSize = (bannerH * 0.24f).coerceIn(10f, 15f)
        }
        canvas.drawText(
            DrawUtils.ellipsize(nav.maneuverTitle, titleP, maxW),
            textLeft,
            bannerRect.centerY() - 2f,
            titleP
        )
        if (nav.roadSubtitle.isNotBlank()) {
            canvas.drawText(
                DrawUtils.ellipsize(nav.roadSubtitle, subP, maxW),
                textLeft,
                bannerRect.centerY() + subP.textSize * 1.15f,
                subP
            )
        }
    }

    private fun drawRoutePill(
        canvas: Canvas,
        bounds: RectF,
        pad: Float,
        route: RouteState,
        isLightMap: Boolean
    ) {
        val h = (bounds.height() * 0.16f).coerceIn(32f, 52f)
        val rect = RectF(bounds.left + pad, bounds.top + pad, bounds.right - pad, bounds.top + pad + h)
        canvas.drawRoundRect(
            rect, 12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isLightMap) Color.argb(235, 255, 255, 255) else Color.argb(215, 15, 23, 42)
            }
        )
        val dotColor = Color.parseColor("#2563EB")
        canvas.drawCircle(rect.left + 18f, rect.centerY(), 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })

        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightMap) Color.parseColor("#0F172A") else Color.WHITE
            textSize = (h * 0.42f).coerceIn(11f, 16f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val text = "To ${route.destinationName}"
        canvas.drawText(
            DrawUtils.ellipsize(text, p, rect.width() - 44f),
            rect.left + 32f,
            rect.centerY() + p.textSize * 0.34f,
            p
        )
    }

    private fun drawLocationPuck(canvas: Canvas, cx: Float, cy: Float, bearingDeg: Float, timeSec: Float) {
        val pulse = (sin(timeSec * 3.0f) + 1f) * 0.5f
        val haloR = 14f + pulse * 14f
        canvas.drawCircle(
            cx, cy, haloR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((70 - pulse * 45).toInt(), 59, 130, 246)
            }
        )

        val save = canvas.save()
        canvas.rotate(bearingDeg, cx, cy)
        val cone = Path().apply {
            moveTo(cx, cy)
            lineTo(cx - 14f, cy - 32f)
            lineTo(cx + 14f, cy - 32f)
            close()
        }
        canvas.drawPath(
            cone,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx, cy, cx, cy - 32f,
                    Color.argb(120, 66, 133, 244),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restoreToCount(save)

        canvas.drawCircle(cx, cy, 9.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(cx, cy, 6.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#4285F4") })
    }

    private fun drawSubtleGridFallback(canvas: Canvas, b: RectF, isLight: Boolean) {
        val linePaint = Paint().apply {
            color = if (isLight) Color.argb(30, 100, 116, 139) else Color.argb(35, 148, 163, 184)
            strokeWidth = 1f
        }
        val step = 36f
        var x = b.left
        while (x < b.right) {
            canvas.drawLine(x, b.top, x, b.bottom, linePaint)
            x += step
        }
        var y = b.top
        while (y < b.bottom) {
            canvas.drawLine(b.left, y, b.right, y, linePaint)
            y += step
        }
    }

    private fun lonToWorldX(lon: Double, n: Double): Double = (lon + 180.0) / 360.0 * n

    private fun latToWorldY(lat: Double, n: Double): Double {
        val clamped = lat.coerceIn(-85.0511, 85.0511)
        val rad = clamped * PI / 180.0
        return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * n
    }
}
