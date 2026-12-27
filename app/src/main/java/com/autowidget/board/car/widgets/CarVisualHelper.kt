package com.autowidget.board.car.widgets

import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.sin

/**
 * Lightweight pseudo-3D (2.5D) car showcase helper using Android's built-in Camera + Matrix.
 * Adds ZERO native 3D engine weight while delivering smooth perspective tilt, glowing showroom
 * turntable rings, breathing ground shadow, headlight glow, and sleek default vector car art.
 */
object CarVisualHelper {

    private val camera = Camera()
    private val camMatrix = Matrix()

    fun drawCarSpotlight(
        canvas: Canvas,
        bounds: RectF,
        carBitmap: Bitmap?,
        accentColor: Int,
        tilt3DEnabled: Boolean,
        speedKmh: Float,
        isDarkMode: Boolean,
        timeSec: Float
    ) {
        val cx = bounds.centerX()
        val floorY = bounds.top + bounds.height() * 0.77f
        val ringRx = bounds.width() * 0.42f
        val ringRy = bounds.height() * 0.14f

        // 1. Ambient showroom glow on the floor
        val floorGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, floorY, ringRx * 1.15f,
                intArrayOf(
                    DrawUtils.withAlpha(accentColor, 0.36f),
                    DrawUtils.withAlpha(accentColor, 0.10f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val glowRect = RectF(cx - ringRx * 1.15f, floorY - ringRy * 1.4f, cx + ringRx * 1.15f, floorY + ringRy * 1.5f)
        canvas.drawOval(glowRect, floorGlow)

        // 2. Dual elliptical turntable rings
        val outerRing = RectF(cx - ringRx, floorY - ringRy, cx + ringRx, floorY + ringRy)
        val innerRing = RectF(
            cx - ringRx * 0.74f, floorY - ringRy * 0.70f,
            cx + ringRx * 0.74f, floorY + ringRy * 0.70f
        )
        canvas.drawOval(
            outerRing,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DrawUtils.withAlpha(accentColor, 0.45f)
                style = Paint.Style.STROKE
                strokeWidth = 2.0f
            }
        )
        canvas.drawOval(
            innerRing,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(70, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
        )

        // 3. Soft breathing contact shadow
        val hoverOffset = if (tilt3DEnabled) sin(timeSec * 1.7f) * (bounds.height() * 0.014f) else 0f
        val shadowScale = 1f - (hoverOffset / (bounds.height() * 0.15f))
        val shRx = ringRx * 0.72f * shadowScale
        val shRy = ringRy * 0.48f * shadowScale
        canvas.drawOval(
            RectF(cx - shRx, floorY - shRy * 0.65f, cx + shRx, floorY + shRy * 0.55f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 0, 0, 0)
            }
        )

        // 4. Optional subtle headlight glow when dark mode or driving
        if (isDarkMode || speedKmh > 3f) {
            val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx + ringRx * 0.56f,
                    floorY - ringRy * 0.65f,
                    bounds.width() * 0.25f,
                    intArrayOf(Color.argb(85, 224, 242, 254), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx + ringRx * 0.56f, floorY - ringRy * 0.65f, bounds.width() * 0.25f, beamPaint)
        }

        // 5. Apply smooth Camera 3D perspective tilt
        val carArea = RectF(
            bounds.left + bounds.width() * 0.08f,
            bounds.top + bounds.height() * 0.14f + hoverOffset,
            bounds.right - bounds.width() * 0.08f,
            floorY + ringRy * 0.12f + hoverOffset
        )

        val save = canvas.save()
        if (tilt3DEnabled) {
            val speedFactor = (speedKmh / 100f).coerceIn(0f, 1f)
            val rotY = sin(timeSec * 0.75f) * (7.5f + speedFactor * 4.5f)
            val rotX = 3.5f + sin(timeSec * 0.5f) * 1.8f

            camera.save()
            camera.rotateX(rotX)
            camera.rotateY(rotY)
            camera.getMatrix(camMatrix)
            camera.restore()

            camMatrix.preTranslate(-carArea.centerX(), -carArea.centerY())
            camMatrix.postTranslate(carArea.centerX(), carArea.centerY())
            canvas.concat(camMatrix)
        }

        if (carBitmap != null && !carBitmap.isRecycled) {
            DrawUtils.drawFitCenterBitmap(canvas, carBitmap, carArea)
        } else {
            drawStylizedVectorCar(canvas, carArea, accentColor, timeSec)
        }
        canvas.restoreToCount(save)
    }

    /**
     * Sleek 3D-shaded modern fastback car silhouette shown before the user uploads their own PNG.
     */
    private fun drawStylizedVectorCar(
        canvas: Canvas,
        area: RectF,
        accentColor: Int,
        timeSec: Float
    ) {
        val w = area.width()
        val h = area.height()
        val left = area.left + w * 0.05f
        val baseY = area.bottom - h * 0.18f
        val cw = w * 0.90f
        val ch = h * 0.56f

        // Body silhouette
        val body = Path().apply {
            moveTo(left + cw * 0.05f, baseY - ch * 0.12f)
            lineTo(left + cw * 0.08f, baseY - ch * 0.44f)
            cubicTo(
                left + cw * 0.14f, baseY - ch * 0.58f,
                left + cw * 0.24f, baseY - ch * 0.62f,
                left + cw * 0.34f, baseY - ch * 0.66f
            )
            cubicTo(
                left + cw * 0.44f, baseY - ch * 0.95f,
                left + cw * 0.62f, baseY - ch * 0.96f,
                left + cw * 0.74f, baseY - ch * 0.68f
            )
            cubicTo(
                left + cw * 0.85f, baseY - ch * 0.60f,
                left + cw * 0.94f, baseY - ch * 0.50f,
                left + cw * 0.97f, baseY - ch * 0.30f
            )
            lineTo(left + cw * 0.98f, baseY - ch * 0.12f)
            close()
        }

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, baseY - ch, left + cw, baseY,
                intArrayOf(
                    Color.parseColor("#E2E8F0"),
                    DrawUtils.blendColors(Color.parseColor("#94A3B8"), accentColor, 0.28f),
                    Color.parseColor("#334155")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(body, bodyPaint)

        // Subtle animated sheen edge highlight
        val sheenX = left + cw * (((timeSec * 0.22f) % 1.4f) - 0.2f)
        canvas.drawPath(
            body,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.0f
                shader = LinearGradient(
                    sheenX - cw * 0.22f, 0f, sheenX + cw * 0.22f, 0f,
                    intArrayOf(
                        Color.argb(65, 255, 255, 255),
                        Color.argb(220, 255, 255, 255),
                        Color.argb(65, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Tinted cabin glass
        val glass = Path().apply {
            moveTo(left + cw * 0.36f, baseY - ch * 0.62f)
            cubicTo(
                left + cw * 0.45f, baseY - ch * 0.87f,
                left + cw * 0.60f, baseY - ch * 0.88f,
                left + cw * 0.70f, baseY - ch * 0.64f
            )
            lineTo(left + cw * 0.36f, baseY - ch * 0.62f)
            close()
        }
        canvas.drawPath(
            glass,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    left + cw * 0.4f, baseY - ch * 0.88f,
                    left + cw * 0.65f, baseY - ch * 0.60f,
                    Color.parseColor("#0F172A"),
                    DrawUtils.blendColors(Color.parseColor("#1E293B"), accentColor, 0.35f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Tail light & Headlight LED strips
        canvas.drawRoundRect(
            RectF(left + cw * 0.06f, baseY - ch * 0.42f, left + cw * 0.14f, baseY - ch * 0.35f),
            4f, 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
        )
        canvas.drawRoundRect(
            RectF(left + cw * 0.86f, baseY - ch * 0.38f, left + cw * 0.96f, baseY - ch * 0.30f),
            4f, 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") }
        )

        // Wheels (sport alloy rims)
        val wheelR = (cw * 0.10f).coerceIn(10f, 34f)
        drawWheel(canvas, left + cw * 0.25f, baseY - wheelR * 0.18f, wheelR, accentColor)
        drawWheel(canvas, left + cw * 0.76f, baseY - wheelR * 0.18f, wheelR, accentColor)
    }

    private fun drawWheel(canvas: Canvas, cx: Float, cy: Float, r: Float, accentColor: Int) {
        canvas.drawCircle(cx, cy, r * 1.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#090D16") })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") })
        canvas.drawCircle(
            cx, cy, r * 0.62f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = (r * 0.15f).coerceIn(2f, 5f)
            }
        )
        canvas.drawCircle(cx, cy, r * 0.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
    }
}
