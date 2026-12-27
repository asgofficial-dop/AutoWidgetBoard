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
import com.autowidget.board.data.MusicState
import kotlin.math.abs
import kotlin.math.sin

class MusicWidgetRenderer {

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        music: MusicState,
        accentColor: Int,
        timeSec: Float,
        nowMs: Long
    ) {
        DrawUtils.withRoundedClip(canvas, bounds, radius) {
            // Base ambient background
            val baseBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bounds.left, bounds.top, bounds.right, bounds.bottom,
                    Color.parseColor("#18182E"),
                    Color.parseColor("#0B0F19"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(bounds, baseBg)

            // Ambient dimmed album art backdrop
            val art = music.albumArt
            if (art != null && !art.isRecycled) {
                DrawUtils.drawCenterCropBitmap(canvas, art, bounds, 1.35f, 0f, 0f, 90)
                val veil = Paint().apply {
                    shader = LinearGradient(
                        bounds.left, bounds.top, bounds.right, bounds.bottom,
                        Color.argb(145, 10, 14, 24),
                        Color.argb(225, 8, 12, 22),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(bounds, veil)
            } else {
                // Soft purple/accent glow orb
                val orb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        bounds.left + bounds.width() * 0.22f,
                        bounds.top + bounds.height() * 0.38f,
                        bounds.width() * 0.65f,
                        intArrayOf(DrawUtils.withAlpha(accentColor, 0.32f), Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(bounds, orb)
            }

            val pad = (minOf(bounds.width(), bounds.height()) * 0.085f).coerceIn(12f, 24f)
            val showProgress = music.durationMs > 0L
            val progressBarReserve = if (showProgress) 22f else 8f

            val artSize = (bounds.height() - pad * 2f - progressBarReserve)
                .coerceAtMost(bounds.width() * 0.34f)
                .coerceIn(48f, 160f)
            val artRect = RectF(
                bounds.left + pad,
                bounds.top + pad,
                bounds.left + pad + artSize,
                bounds.top + pad + artSize
            )

            // Draw album art or music glyph tile
            val artRadius = (artSize * 0.16f).coerceIn(8f, 18f)
            DrawUtils.withRoundedClip(canvas, artRect, artRadius) {
                if (art != null && !art.isRecycled) {
                    DrawUtils.drawCenterCropBitmap(canvas, art, artRect)
                } else {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            artRect.left, artRect.top, artRect.right, artRect.bottom,
                            Color.parseColor("#6366F1"),
                            Color.parseColor("#8B5CF6"),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(artRect, p)
                    // Minimal vinyl circle
                    canvas.drawCircle(
                        artRect.centerX(), artRect.centerY(), artSize * 0.26f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(90, 255, 255, 255)
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                        }
                    )
                    canvas.drawCircle(
                        artRect.centerX(), artRect.centerY(), artSize * 0.09f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                    )
                }
            }
            canvas.drawRoundRect(
                artRect, artRadius, artRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 255, 255, 255)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f
                }
            )

            // Text area to the right of artwork
            val textLeft = artRect.right + pad * 0.72f
            val textMaxW = (bounds.right - pad - textLeft).coerceAtLeast(40f)

            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (music.isPlaying) Color.parseColor("#4ADE80") else Color.argb(175, 203, 213, 225)
                textSize = (bounds.height() * 0.072f).coerceIn(9.5f, 14f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (bounds.height() * 0.13f).coerceIn(13f, 28f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 226, 232, 240)
                textSize = (bounds.height() * 0.092f).coerceIn(11f, 20f)
            }

            val topLine = buildString {
                append(if (music.isPlaying) "PLAYING" else if (music.hasActiveSession) "PAUSED" else "MUSIC")
                if (music.sourceApp.isNotBlank()) {
                    append(" • ${music.sourceApp.uppercase()}")
                }
            }
            canvas.drawText(
                DrawUtils.ellipsize(topLine, badgePaint, textMaxW - 28f),
                textLeft,
                artRect.top + badgePaint.textSize * 1.1f,
                badgePaint
            )

            // Animated Equalizer bars on top-right
            drawEqualizer(
                canvas,
                right = bounds.right - pad,
                baselineY = artRect.top + badgePaint.textSize * 1.1f,
                maxHeight = badgePaint.textSize * 1.2f,
                isPlaying = music.isPlaying,
                timeSec = timeSec,
                color = if (music.isPlaying) Color.parseColor("#4ADE80") else Color.argb(110, 203, 213, 225)
            )

            val centerY = artRect.centerY() + titlePaint.textSize * 0.15f
            canvas.drawText(
                DrawUtils.ellipsize(music.title, titlePaint, textMaxW),
                textLeft,
                centerY,
                titlePaint
            )
            canvas.drawText(
                DrawUtils.ellipsize(music.artist, artistPaint, textMaxW),
                textLeft,
                centerY + artistPaint.textSize * 1.32f,
                artistPaint
            )

            // Tap hint when idle
            if (!music.hasActiveSession && bounds.height() > 120f) {
                val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(150, 148, 163, 184)
                    textSize = (bounds.height() * 0.068f).coerceIn(9.5f, 13f)
                }
                canvas.drawText(
                    DrawUtils.ellipsize("Enable Notification Access for live sync", hintPaint, textMaxW),
                    textLeft,
                    artRect.bottom - 2f,
                    hintPaint
                )
            }

            // Playback progress bar along bottom
            if (showProgress) {
                val posMs = music.estimatedPositionMs(nowMs)
                val fraction = (posMs.toFloat() / music.durationMs.toFloat()).coerceIn(0f, 1f)
                val barY = bounds.bottom - pad * 0.85f
                val barRect = RectF(bounds.left + pad, barY - 3.5f, bounds.right - pad, barY + 3.5f)
                canvas.drawRoundRect(
                    barRect, 4f, 4f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
                )
                val filled = RectF(barRect.left, barRect.top, barRect.left + barRect.width() * fraction, barRect.bottom)
                canvas.drawRoundRect(
                    filled, 4f, 4f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            filled.left, 0f, barRect.right, 0f,
                            accentColor,
                            Color.parseColor("#4ADE80"),
                            Shader.TileMode.CLAMP
                        )
                    }
                )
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

    private fun drawEqualizer(
        canvas: Canvas,
        right: Float,
        baselineY: Float,
        maxHeight: Float,
        isPlaying: Boolean,
        timeSec: Float,
        color: Int
    ) {
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val barW = 3.2f
        val gap = 3.0f
        for (i in 0 until 4) {
            val h = if (isPlaying) {
                val wave = abs(sin(timeSec * (5.2f + i * 1.1f) + i * 1.3f))
                (0.28f + 0.72f * wave) * maxHeight
            } else {
                maxHeight * (0.22f + (i % 2) * 0.14f)
            }
            val x = right - (4 - i) * (barW + gap)
            canvas.drawRoundRect(RectF(x, baselineY - h, x + barW, baselineY), 2f, 2f, barPaint)
        }
    }
}
