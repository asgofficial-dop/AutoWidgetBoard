package com.autowidget.board.car.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import com.autowidget.board.data.DashboardConfig
import com.autowidget.board.data.TelemetryState
import kotlin.math.roundToInt

class SpeedBatteryRenderer {

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        config: DashboardConfig,
        telemetry: TelemetryState,
        carBitmap: Bitmap?,
        isDarkMode: Boolean,
        timeSec: Float
    ) {
        val accent = config.carAccentHex.toInt()
        DrawUtils.withRoundedClip(canvas, bounds, radius) {
            canvas.drawRect(
                bounds,
                Paint().apply {
                    shader = LinearGradient(
                        bounds.left, bounds.top, bounds.right, bounds.bottom,
                        Color.parseColor("#111827"),
                        Color.parseColor("#0A0F1C"),
                        Shader.TileMode.CLAMP
                    )
                }
            )

            val pad = (minOf(bounds.width(), bounds.height()) * 0.08f).coerceIn(12f, 22f)
            val speedValue = telemetry.speedMps * config.speedUnit.factorFromMps
            val speedKmh = telemetry.speedMps * 3.6f
            val maxSpeed = if (config.speedUnit.label == "mph") 120f else 180f

            val showCar = config.showCarInSpeedWidget && bounds.width() > 210f

            if (showCar) {
                // Split layout: left speedometer arc, right mini 2.5D car + battery pill
                val gaugeSize = minOf(bounds.height() - pad * 2f, bounds.width() * 0.44f)
                val gaugeCx = bounds.left + pad + gaugeSize * 0.5f
                val gaugeCy = bounds.centerY() + gaugeSize * 0.04f
                drawSpeedGauge(canvas, gaugeCx, gaugeCy, gaugeSize * 0.46f, speedValue, maxSpeed, config.speedUnit.label, accent)

                val carRect = RectF(
                    gaugeCx + gaugeSize * 0.46f + 6f,
                    bounds.top + pad * 0.8f,
                    bounds.right - pad * 0.5f,
                    bounds.bottom - pad * 2.1f
                )
                CarVisualHelper.drawCarSpotlight(
                    canvas,
                    carRect,
                    carBitmap,
                    accent,
                    config.carTilt3DEnabled,
                    speedKmh,
                    isDarkMode,
                    timeSec
                )
                drawBatteryBadge(canvas, bounds.right - pad, bounds.bottom - pad, telemetry, bounds.height())
                drawCompassBadge(canvas, bounds.right - pad, bounds.top + pad, telemetry.bearingDeg, bounds.height())
            } else {
                // Centered speedometer + bottom battery bar
                val gaugeR = (minOf(bounds.width(), bounds.height()) * 0.36f).coerceIn(28f, 96f)
                drawSpeedGauge(
                    canvas,
                    bounds.centerX(),
                    bounds.centerY() - 4f,
                    gaugeR,
                    speedValue,
                    maxSpeed,
                    config.speedUnit.label,
                    accent
                )
                drawBatteryBadge(canvas, bounds.right - pad, bounds.bottom - pad, telemetry, bounds.height())
                drawCompassBadge(canvas, bounds.left + pad + 42f, bounds.top + pad, telemetry.bearingDeg, bounds.height())
            }
        }

        canvas.drawRoundRect(
            bounds, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(46, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
        )
    }

    private fun drawSpeedGauge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        speed: Float,
        maxSpeed: Float,
        unit: String,
        accent: Int
    ) {
        val stroke = (r * 0.16f).coerceIn(6f, 14f)
        val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
        val startAngle = 140f
        val sweepTotal = 260f
        val progress = (speed / maxSpeed).coerceIn(0f, 1f)

        canvas.drawArc(
            arcRect, startAngle, sweepTotal, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(55, 148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
            }
        )

        if (progress > 0.005f) {
            val activeColor = if (progress > 0.72f) Color.parseColor("#F59E0B") else accent
            canvas.drawArc(
                arcRect, startAngle, sweepTotal * progress, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = activeColor
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeCap = Paint.Cap.ROUND
                }
            )
        }

        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (r * 0.72f).coerceIn(18f, 46f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val unitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 203, 213, 225)
            textSize = (r * 0.25f).coerceIn(9f, 16f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(speed.roundToInt().toString(), cx, cy + numPaint.textSize * 0.28f, numPaint)
        canvas.drawText(unit.uppercase(), cx, cy + numPaint.textSize * 0.28f + unitPaint.textSize * 1.4f, unitPaint)
    }

    private fun drawBatteryBadge(
        canvas: Canvas,
        right: Float,
        bottom: Float,
        telemetry: TelemetryState,
        cardHeight: Float
    ) {
        val pct = telemetry.batteryPercent
        val tint = when {
            telemetry.isCharging -> Color.parseColor("#4ADE80")
            pct <= 20 -> Color.parseColor("#F87171")
            else -> Color.parseColor("#60A5FA")
        }
        val label = if (telemetry.isCharging) "⚡ $pct%" else "$pct%"
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (cardHeight * 0.088f).coerceIn(10f, 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val w = p.measureText(label) + 28f
        val h = p.textSize * 1.9f
        val rect = RectF(right - w, bottom - h, right, bottom)
        canvas.drawRoundRect(
            rect, h / 2f, h / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DrawUtils.withAlpha(tint, 0.24f) }
        )
        canvas.drawRoundRect(
            rect, h / 2f, h / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DrawUtils.withAlpha(tint, 0.72f)
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            }
        )
        canvas.drawText(label, rect.centerX() - p.measureText(label) / 2f, rect.centerY() + p.textSize * 0.34f, p)
    }

    private fun drawCompassBadge(
        canvas: Canvas,
        right: Float,
        top: Float,
        bearingDeg: Float,
        cardHeight: Float
    ) {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = ((bearingDeg % 360f) + 360f) % 360f
        val label = dirs[((normalized + 22.5f) / 45f).toInt() % 8]
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 226, 232, 240)
            textSize = (cardHeight * 0.082f).coerceIn(10f, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val w = p.measureText(label) + 20f
        val h = p.textSize * 1.75f
        val rect = RectF(right - w, top, right, top + h)
        canvas.drawRoundRect(
            rect, h / 2f, h / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(120, 30, 41, 59) }
        )
        canvas.drawText(label, rect.centerX() - p.measureText(label) / 2f, rect.centerY() + p.textSize * 0.34f, p)
    }
}
