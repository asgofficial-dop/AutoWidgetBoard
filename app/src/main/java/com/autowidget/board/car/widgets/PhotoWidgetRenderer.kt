package com.autowidget.board.car.widgets

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import com.autowidget.board.data.DashboardConfig
import com.autowidget.board.data.PhotoEntry
import com.autowidget.board.data.PhotoRepository
import kotlin.math.sin

class PhotoWidgetRenderer(private val photoRepository: PhotoRepository) {

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        photos: List<PhotoEntry>,
        config: DashboardConfig,
        advanceOffset: Int,
        timeSec: Float,
        nowMs: Long
    ) {
        DrawUtils.withRoundedClip(canvas, bounds, radius) {
            if (photos.isEmpty()) {
                drawPlaceholderScene(canvas, bounds, timeSec)
                return@withRoundedClip
            }

            val intervalMs = (config.slideshowIntervalSec * 1000L).coerceAtLeast(4000L)
            val cycleIndex = ((nowMs / intervalMs) + advanceOffset).toInt()
            val currentIdx = ((cycleIndex % photos.size) + photos.size) % photos.size
            val prevIdx = ((currentIdx - 1) % photos.size + photos.size) % photos.size
            val progressInSlide = (nowMs % intervalMs).toFloat() / intervalMs.toFloat()

            // Gentle Ken Burns zoom + pan
            val zoom = if (config.photoKenBurns) 1.04f + 0.08f * progressInSlide else 1.0f
            val panX = if (config.photoKenBurns) sin(timeSec * 0.25f) * 0.14f else 0f
            val panY = if (config.photoKenBurns) -0.06f + 0.12f * progressInSlide else 0f

            // Crossfade during the first 12% of each slide
            val fadeFraction = if (photos.size > 1 && progressInSlide < 0.12f) {
                (progressInSlide / 0.12f).coerceIn(0f, 1f)
            } else 1f

            val bgPaint = Paint().apply { color = Color.parseColor("#0B1120") }
            canvas.drawRect(bounds, bgPaint)

            if (fadeFraction < 1f) {
                photoRepository.loadBitmapCached(photos[prevIdx].filePath)?.let { prevBmp ->
                    DrawUtils.drawCenterCropBitmap(canvas, prevBmp, bounds, 1.12f, -panX, 0.04f, 255)
                }
            }

            photoRepository.loadBitmapCached(photos[currentIdx].filePath)?.let { curBmp ->
                DrawUtils.drawCenterCropBitmap(
                    canvas,
                    curBmp,
                    bounds,
                    zoom,
                    panX,
                    panY,
                    (fadeFraction * 255f).toInt()
                )
            }

            if (config.showPhotoCaption) {
                // Soft bottom vignette for crisp readability
                val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, bounds.bottom - bounds.height() * 0.36f,
                        0f, bounds.bottom,
                        Color.TRANSPARENT,
                        Color.argb(190, 6, 10, 18),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(bounds, shadePaint)

                val pad = (bounds.width() * 0.055f).coerceIn(12f, 24f)
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = (bounds.height() * 0.065f).coerceIn(13f, 22f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val label = "${currentIdx + 1} / ${photos.size}"
                val pillH = titlePaint.textSize * 1.65f
                val pillW = titlePaint.measureText(label) + pad * 1.2f
                val pillRect = RectF(
                    bounds.left + pad,
                    bounds.bottom - pad - pillH,
                    bounds.left + pad + pillW,
                    bounds.bottom - pad
                )
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(145, 15, 23, 42)
                }
                canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillPaint)
                canvas.drawText(
                    label,
                    pillRect.centerX() - titlePaint.measureText(label) / 2f,
                    pillRect.centerY() + titlePaint.textSize * 0.34f,
                    titlePaint
                )

                // Subtle dots indicator when <= 8 photos
                if (photos.size in 2..8) {
                    val dotR = (bounds.height() * 0.012f).coerceIn(2.5f, 4.5f)
                    val gap = dotR * 3.1f
                    val totalW = (photos.size - 1) * gap
                    val startX = bounds.right - pad - totalW
                    val cy = pillRect.centerY()
                    for (i in photos.indices) {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (i == currentIdx) Color.WHITE else Color.argb(110, 255, 255, 255)
                        }
                        canvas.drawCircle(startX + i * gap, cy, if (i == currentIdx) dotR * 1.25f else dotR, p)
                    }
                }
            }
        }

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        canvas.drawRoundRect(bounds, radius, radius, border)
    }

    private fun drawPlaceholderScene(canvas: Canvas, b: RectF, timeSec: Float) {
        val sky = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                b.left, b.top, b.right, b.bottom,
                intArrayOf(
                    Color.parseColor("#13203A"),
                    Color.parseColor("#2B3562"),
                    Color.parseColor("#9A5B6B"),
                    Color.parseColor("#E38C5B")
                ),
                floatArrayOf(0f, 0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(b, sky)

        // Glowing horizon sun
        val sunX = b.left + b.width() * 0.62f
        val sunY = b.top + b.height() * (0.58f + sin(timeSec * 0.4f) * 0.02f)
        val sunR = minOf(b.width(), b.height()) * 0.24f
        val sunGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                sunX, sunY, sunR * 2.2f,
                intArrayOf(Color.argb(230, 255, 224, 150), Color.argb(90, 255, 160, 100), Color.TRANSPARENT),
                floatArrayOf(0f, 0.38f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sunX, sunY, sunR * 2.2f, sunGlow)

        // Layered mountain silhouette
        val hillFar = Path().apply {
            moveTo(b.left, b.bottom)
            lineTo(b.left, b.top + b.height() * 0.68f)
            lineTo(b.left + b.width() * 0.28f, b.top + b.height() * 0.52f)
            lineTo(b.left + b.width() * 0.55f, b.top + b.height() * 0.66f)
            lineTo(b.left + b.width() * 0.80f, b.top + b.height() * 0.50f)
            lineTo(b.right, b.top + b.height() * 0.64f)
            lineTo(b.right, b.bottom)
            close()
        }
        canvas.drawPath(hillFar, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D243C") })

        val hillNear = Path().apply {
            moveTo(b.left, b.bottom)
            lineTo(b.left, b.top + b.height() * 0.78f)
            lineTo(b.left + b.width() * 0.36f, b.top + b.height() * 0.67f)
            lineTo(b.left + b.width() * 0.72f, b.top + b.height() * 0.79f)
            lineTo(b.right, b.top + b.height() * 0.70f)
            lineTo(b.right, b.bottom)
            close()
        }
        canvas.drawPath(hillNear, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D1322") })

        // Friendly prompt overlay
        val pad = (b.width() * 0.06f).coerceIn(12f, 26f)
        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (minOf(b.width(), b.height()) * 0.11f).coerceIn(14f, 28f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 226, 232, 240)
            textSize = (title.textSize * 0.62f).coerceIn(11f, 17f)
        }
        canvas.drawText(
            DrawUtils.ellipsize("Photo Frame", title, b.width() - pad * 2f),
            b.left + pad,
            b.bottom - pad - sub.textSize * 1.45f,
            title
        )
        canvas.drawText(
            DrawUtils.ellipsize("Add photos in AutoWidget phone app", sub, b.width() - pad * 2f),
            b.left + pad,
            b.bottom - pad,
            sub
        )
    }
}
