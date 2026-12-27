package com.autowidget.board.car.widgets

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
import com.autowidget.board.data.WeatherCondition
import com.autowidget.board.data.WeatherState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class WeatherClockRenderer {

    private val time24Fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val time12Fmt = SimpleDateFormat("h:mm", Locale.getDefault())
    private val amPmFmt = SimpleDateFormat("a", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        weather: WeatherState,
        config: DashboardConfig,
        timeSec: Float,
        nowMs: Long
    ) {
        DrawUtils.withRoundedClip(canvas, bounds, radius) {
            // Dynamic sky gradient
            val (cTop, cMid, cBottom) = skyPalette(weather)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bounds.left, bounds.top, bounds.right, bounds.bottom,
                    intArrayOf(cTop, cMid, cBottom),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(bounds, bgPaint)

            // Animated sky effects (stars / sun / clouds / rain / snow / lightning)
            drawAnimatedSky(canvas, bounds, weather, timeSec)

            val pad = (minOf(bounds.width(), bounds.height()) * 0.085f).coerceIn(12f, 26f)
            val now = Date(nowMs)
            val isCompact = bounds.height() < 190f || bounds.width() < 260f

            // Top left: Clock & Date
            val clockText = if (config.use24HourClock) time24Fmt.format(now) else time12Fmt.format(now)
            val amPmText = if (config.use24HourClock) "" else amPmFmt.format(now)
            val dateText = dateFmt.format(now)

            val clockPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (bounds.height() * (if (isCompact) 0.30f else 0.27f)).coerceIn(24f, 66f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(8f, 0f, 2f, Color.argb(120, 0, 0, 0))
            }
            val amPmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 226, 232, 240)
                textSize = (clockPaint.textSize * 0.34f).coerceIn(10f, 20f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(228, 241, 245, 249)
                textSize = (bounds.height() * 0.095f).coerceIn(11f, 21f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }

            val clockBaseline = bounds.top + pad + clockPaint.textSize * 0.85f
            canvas.drawText(clockText, bounds.left + pad, clockBaseline, clockPaint)
            if (amPmText.isNotEmpty()) {
                val cw = clockPaint.measureText(clockText)
                canvas.drawText(amPmText, bounds.left + pad + cw + 6f, clockBaseline - clockPaint.textSize * 0.08f, amPmPaint)
            }
            canvas.drawText(
                DrawUtils.ellipsize(dateText, datePaint, bounds.width() * 0.65f),
                bounds.left + pad,
                clockBaseline + datePaint.textSize * 1.3f,
                datePaint
            )

            // Bottom row: Temperature + condition + city + wind/humidity
            val tempStr = weather.tempC?.let { "${it.roundToInt()}°" } ?: "--°"
            val tempPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (bounds.height() * (if (isCompact) 0.25f else 0.23f)).coerceIn(20f, 52f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val condPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 241, 245, 249)
                textSize = (bounds.height() * 0.092f).coerceIn(11f, 19f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 226, 232, 240)
                textSize = (bounds.height() * 0.078f).coerceIn(10f, 16f)
            }

            val tempBaseline = bounds.bottom - pad
            canvas.drawText(tempStr, bounds.left + pad, tempBaseline, tempPaint)

            val infoX = bounds.left + pad + tempPaint.measureText(tempStr) + pad * 0.65f
            val infoMaxW = (bounds.right - pad - infoX).coerceAtLeast(40f)
            canvas.drawText(
                DrawUtils.ellipsize(weather.description, condPaint, infoMaxW),
                infoX,
                tempBaseline - metaPaint.textSize * 1.25f,
                condPaint
            )
            val metaLine = buildString {
                append(weather.cityName.ifBlank { "Location" })
                if (!isCompact && weather.humidity != null) {
                    append(" • ${weather.humidity}%")
                }
                if (!isCompact && weather.windKmh != null) {
                    append(" • ${weather.windKmh.roundToInt()} km/h")
                }
            }
            canvas.drawText(
                DrawUtils.ellipsize(metaLine, metaPaint, infoMaxW),
                infoX,
                tempBaseline - 2f,
                metaPaint
            )
        }

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(54, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        canvas.drawRoundRect(bounds, radius, radius, border)
    }

    private fun skyPalette(w: WeatherState): Triple<Int, Int, Int> {
        return when (w.condition) {
            WeatherCondition.CLEAR -> if (w.isDay) {
                Triple(Color.parseColor("#0EA5E9"), Color.parseColor("#2563EB"), Color.parseColor("#1E3A8A"))
            } else {
                Triple(Color.parseColor("#090E1A"), Color.parseColor("#131C36"), Color.parseColor("#1E293B"))
            }
            WeatherCondition.PARTLY_CLOUDY -> if (w.isDay) {
                Triple(Color.parseColor("#1D4ED8"), Color.parseColor("#3B82F6"), Color.parseColor("#0F172A"))
            } else {
                Triple(Color.parseColor("#0B1120"), Color.parseColor("#1E293B"), Color.parseColor("#334155"))
            }
            WeatherCondition.CLOUDY, WeatherCondition.FOG -> Triple(
                Color.parseColor("#334155"),
                Color.parseColor("#1E293B"),
                Color.parseColor("#0F172A")
            )
            WeatherCondition.RAIN -> Triple(
                Color.parseColor("#1E3A5F"),
                Color.parseColor("#172554"),
                Color.parseColor("#0B1120")
            )
            WeatherCondition.STORM -> Triple(
                Color.parseColor("#111827"),
                Color.parseColor("#1E1B4B"),
                Color.parseColor("#090D16")
            )
            WeatherCondition.SNOW -> Triple(
                Color.parseColor("#1E3A5F"),
                Color.parseColor("#334155"),
                Color.parseColor("#0F172A")
            )
        }
    }

    private fun drawAnimatedSky(canvas: Canvas, b: RectF, w: WeatherState, t: Float) {
        val iconCx = b.right - b.width() * 0.22f
        val iconCy = b.top + b.height() * 0.31f
        val iconR = (minOf(b.width(), b.height()) * 0.16f).coerceIn(14f, 44f)

        // Subtle lightning pulse during storms
        if (w.condition == WeatherCondition.STORM) {
            val flashPhase = (t * 0.6f) % 4.5f
            if (flashPhase in 0.0..0.14) {
                val alpha = ((1f - flashPhase / 0.14f) * 90f).toInt()
                canvas.drawRect(b, Paint().apply { color = Color.argb(alpha, 224, 242, 254) })
            }
        }

        // Twinkling night stars
        if (!w.isDay && (w.condition == WeatherCondition.CLEAR || w.condition == WeatherCondition.PARTLY_CLOUDY)) {
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until 18) {
                val sx = b.left + ((i * 73 % 97) / 97f) * b.width()
                val sy = b.top + ((i * 41 % 67) / 67f) * b.height() * 0.7f
                val twinkle = 0.35f + 0.65f * ((sin(t * (1.2f + (i % 4) * 0.4f) + i) + 1f) * 0.5f)
                starPaint.color = Color.argb((twinkle * 210).toInt(), 255, 255, 255)
                canvas.drawCircle(sx, sy, 1.4f + (i % 2) * 0.9f, starPaint)
            }
        }

        // Sun with rotating rays OR glowing moon
        if (w.condition == WeatherCondition.CLEAR || w.condition == WeatherCondition.PARTLY_CLOUDY) {
            if (w.isDay) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        iconCx, iconCy, iconR * 2.4f,
                        intArrayOf(Color.argb(180, 253, 224, 71), Color.argb(70, 251, 146, 60), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(iconCx, iconCy, iconR * 2.4f, glowPaint)

                // Rotating sun rays
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(165, 254, 240, 138)
                    strokeWidth = (iconR * 0.14f).coerceIn(2f, 5f)
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0 until 8) {
                    val angle = (i * PI / 4.0) + t * 0.45
                    val x1 = iconCx + cos(angle).toFloat() * (iconR * 1.05f)
                    val y1 = iconCy + sin(angle).toFloat() * (iconR * 1.05f)
                    val x2 = iconCx + cos(angle).toFloat() * (iconR * 1.48f)
                    val y2 = iconCy + sin(angle).toFloat() * (iconR * 1.48f)
                    canvas.drawLine(x1, y1, x2, y2, rayPaint)
                }

                canvas.drawCircle(
                    iconCx, iconCy, iconR * 0.78f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FDE047") }
                )
            } else {
                // Crescent moon
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        iconCx, iconCy, iconR * 2.1f,
                        intArrayOf(Color.argb(120, 199, 210, 254), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(iconCx, iconCy, iconR * 2.1f, glowPaint)
                canvas.drawCircle(
                    iconCx, iconCy, iconR * 0.72f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
                )
                canvas.drawCircle(
                    iconCx + iconR * 0.3f, iconCy - iconR * 0.18f, iconR * 0.62f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#131C36") }
                )
            }
        }

        // Animated drifting clouds
        if (w.condition != WeatherCondition.CLEAR) {
            val drift1 = sin(t * 0.35f) * (b.width() * 0.045f)
            val drift2 = cos(t * 0.25f) * (b.width() * 0.035f)
            val cloudAlpha = if (w.condition == WeatherCondition.RAIN || w.condition == WeatherCondition.STORM) 175 else 210
            val cloudTint = if (w.condition == WeatherCondition.STORM) {
                Color.argb(cloudAlpha, 148, 163, 184)
            } else {
                Color.argb(cloudAlpha, 241, 245, 249)
            }
            drawCloud(canvas, iconCx + drift1, iconCy + iconR * 0.38f, iconR * 1.15f, cloudTint)
            drawCloud(canvas, iconCx - iconR * 0.9f + drift2, iconCy - iconR * 0.25f, iconR * 0.62f, DrawUtils.withAlpha(cloudTint, 0.55f))
        }

        // Rain streaks
        if (w.condition == WeatherCondition.RAIN || w.condition == WeatherCondition.STORM) {
            val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(145, 186, 230, 253)
                strokeWidth = 2.0f
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 24) {
                val baseX = ((i * 53) % 100) / 100f
                val speed = 0.7f + (i % 5) * 0.12f
                val prog = (t * speed + i * 0.17f) % 1.2f - 0.1f
                val x = b.left + baseX * b.width() - prog * 18f
                val y = b.top + prog * b.height()
                canvas.drawLine(x, y, x - 5f, y + 16f, rainPaint)
            }
        }

        // Falling snow
        if (w.condition == WeatherCondition.SNOW) {
            val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 255, 255, 255)
            }
            for (i in 0 until 24) {
                val baseX = ((i * 47) % 100) / 100f
                val prog = (t * (0.16f + (i % 4) * 0.04f) + i * 0.19f) % 1.1f - 0.05f
                val sway = sin(t * 1.4f + i) * 10f
                val x = b.left + baseX * b.width() + sway
                val y = b.top + prog * b.height()
                canvas.drawCircle(x, y, 2.2f + (i % 3) * 1.1f, snowPaint)
            }
        }
    }

    private fun drawCloud(canvas: Canvas, cx: Float, cy: Float, width: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val h = width * 0.36f
        canvas.drawRoundRect(RectF(cx - width * 0.55f, cy - h * 0.35f, cx + width * 0.55f, cy + h * 0.55f), h, h, p)
        canvas.drawCircle(cx - width * 0.22f, cy - h * 0.32f, width * 0.26f, p)
        canvas.drawCircle(cx + width * 0.12f, cy - h * 0.45f, width * 0.30f, p)
    }
}
