package com.autowidget.board.car.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils

object DrawUtils {

    private val clipPath = Path()
    private val tempRect = RectF()
    private val cropMatrix = Matrix()

    fun drawCardFrame(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        bgColor: Int,
        borderColor: Int = Color.argb(46, 255, 255, 255)
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(bounds, radius, radius, fillPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        canvas.drawRoundRect(bounds, radius, radius, borderPaint)
    }

    inline fun withRoundedClip(
        canvas: Canvas,
        bounds: RectF,
        radius: Float,
        block: () -> Unit
    ) {
        val save = canvas.save()
        val path = Path().apply {
            addRoundRect(bounds, radius, radius, Path.Direction.CW)
        }
        canvas.clipPath(path)
        try {
            block()
        } finally {
            canvas.restoreToCount(save)
        }
    }

    fun drawCenterCropBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        dest: RectF,
        scaleMultiplier: Float = 1f,
        panXFraction: Float = 0f,
        panYFraction: Float = 0f,
        alpha: Int = 255
    ) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return
        val destW = dest.width()
        val destH = dest.height()
        if (destW <= 0f || destH <= 0f) return

        val baseScale = maxOf(destW / bitmap.width.toFloat(), destH / bitmap.height.toFloat())
        val finalScale = baseScale * scaleMultiplier
        val scaledW = bitmap.width * finalScale
        val scaledH = bitmap.height * finalScale

        val extraX = (scaledW - destW).coerceAtLeast(0f)
        val extraY = (scaledH - destH).coerceAtLeast(0f)

        val dx = dest.left - extraX * (0.5f + panXFraction.coerceIn(-0.45f, 0.45f))
        val dy = dest.top - extraY * (0.5f + panYFraction.coerceIn(-0.45f, 0.45f))

        cropMatrix.reset()
        cropMatrix.postScale(finalScale, finalScale)
        cropMatrix.postTranslate(dx, dy)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        }
        canvas.drawBitmap(bitmap, cropMatrix, paint)
    }

    fun drawFitCenterBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        dest: RectF,
        alpha: Int = 255
    ) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return
        val scale = minOf(dest.width() / bitmap.width.toFloat(), dest.height() / bitmap.height.toFloat())
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        tempRect.set(
            dest.centerX() - drawW / 2f,
            dest.centerY() - drawH / 2f,
            dest.centerX() + drawW / 2f,
            dest.centerY() + drawH / 2f
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        }
        canvas.drawBitmap(bitmap, null, tempRect, paint)
    }

    fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 8f) return ""
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    fun withAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun blendColors(from: Int, to: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        val inv = 1f - r
        val a = (Color.alpha(from) * inv + Color.alpha(to) * r).toInt()
        val red = (Color.red(from) * inv + Color.red(to) * r).toInt()
        val g = (Color.green(from) * inv + Color.green(to) * r).toInt()
        val b = (Color.blue(from) * inv + Color.blue(to) * r).toInt()
        return Color.argb(a, red, g, b)
    }
}
