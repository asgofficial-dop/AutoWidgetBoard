package com.autowidget.board.ui.components

import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.autowidget.board.AutoWidgetApp
import com.autowidget.board.car.DashboardCanvasRenderer
import com.autowidget.board.data.LiveDashboardHub
import com.autowidget.board.data.WidgetType

/**
 * Live 16:9 Android Auto dashboard preview rendered with the EXACT SAME DashboardCanvasRenderer.
 */
@Composable
fun CarScreenPreview(
    modifier: Modifier = Modifier,
    onWidgetTapped: (WidgetType) -> Unit = {}
) {
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(18.dp))
            .border(1.5.dp, androidx.compose.ui.graphics.Color(0xFF2B3B55), RoundedCornerShape(18.dp)),
        factory = { ctx ->
            PreviewCanvasView(ctx, onWidgetTapped)
        }
    )
}

private class PreviewCanvasView(
    context: Context,
    private val onWidgetTapped: (WidgetType) -> Unit
) : View(context) {

    private val app = context.applicationContext as AutoWidgetApp
    private val renderer = DashboardCanvasRenderer(app.photoRepository, app.mapTileCache)

    init {
        app.mapTileCache.onTileReady = {
            postInvalidateOnAnimation()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        renderer.draw(canvas, width, height, null)
        // Smooth live animation in preview
        postInvalidateDelayed(33L)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val hit = renderer.hitTestWidget(event.x, event.y)
            if (hit != null) {
                when (hit.second) {
                    WidgetType.PHOTO_SLIDESHOW -> LiveDashboardHub.advancePhoto()
                    WidgetType.MUSIC -> LiveDashboardHub.onMediaTogglePlayPause?.invoke()
                    WidgetType.WEATHER_CLOCK -> LiveDashboardHub.onRequestWeatherRefresh?.invoke()
                    else -> Unit
                }
                onWidgetTapped(hit.second)
            }
            performClick()
            return true
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
