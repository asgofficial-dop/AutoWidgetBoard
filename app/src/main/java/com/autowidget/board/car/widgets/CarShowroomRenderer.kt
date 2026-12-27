package com.autowidget.board.car.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import com.autowidget.board.data.DashboardConfig
import com.autowidget.board.data.TelemetryState
import kotlin.math.roundToInt

/**
 * Dedicated standalone My Car 2.5D Showroom widget.
 */
class CarShowroomRenderer {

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
            // Sleek dark showroom backdrop
            canvas.drawRect(
                bounds,
                Paint().apply {
                    shader = LinearGradient(
                        bounds.left, bounds.top, bounds.left, bounds.bottom,
                        intArrayOf(
                            Color.parseColor("#0B101D"),
                            Color.parseColor("#131B2E"),
                            Color.parseColor("#090D16")
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )
            // Subtle top spotlight cone
            canvas.drawRect(
                bounds,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        bounds.centerX(), bounds.top,
                        bounds.width() * 0.72f,
                        intArrayOf(DrawUtils.withAlpha(accent, 0.28f), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            )

            CarVisualHelper.drawCarSpotlight(
                canvas,
                bounds,
                carBitmap,
                accent,
                config.carTilt3DEnabled,
                telemetry.speedMps * 3.6f,
                isDarkMode,
                timeSec
            )

            val pad = (minOf(bounds.width(), bounds.height()) * 0.065f).coerceIn(12f, 24f)
            val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (bounds.height() * 0.095f).coerceIn(13f, 24f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 203, 213, 225)
                textSize = (titleP.textSize * 0.65f).coerceIn(10f, 15f)
            }

            canvas.drawText(
                DrawUtils.ellipsize(config.carLabel.ifBlank { "My Ride" }, titleP, bounds.width() * 0.6f),
                bounds.left + pad,
                bounds.top + pad + titleP.textSize * 0.85f,
                titleP
            )
            canvas.drawText(
                if (carBitmap == null) "2.5D Preview • Add PNG in phone app" else "2.5D Showroom",
                bounds.left + pad,
                bounds.top + pad + titleP.textSize * 0.85f + subP.textSize * 1.25f,
                subP
            )

            // Bottom subtle speed + battery readout pills
            val speed = (telemetry.speedMps * config.speedUnit.factorFromMps).roundToInt()
            val statsText = "$speed ${config.speedUnit.label}  •  ${telemetry.batteryPercent}%${if (telemetry.isCharging) " ⚡" else ""}"
            val sp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (bounds.height() * 0.078f).coerceIn(10f, 15f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val pw = sp.measureText(statsText) + 26f
            val ph = sp.textSize * 1.85f
            val pr = RectF(
                bounds.centerX() - pw / 2f,
                bounds.bottom - pad * 0.7f - ph,
                bounds.centerX() + pw / 2f,
                bounds.bottom - pad * 0.7f
            )
            canvas.drawRoundRect(
                pr, ph / 2f, ph / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 15, 23, 42) }
            )
            canvas.drawText(statsText, pr.centerX() - sp.measureText(statsText) / 2f, pr.centerY() + sp.textSize * 0.34f, sp)
        }

        canvas.drawRoundRect(
            bounds, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DrawUtils.withAlpha(accent, 0.35f)
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
        )
    }
}
