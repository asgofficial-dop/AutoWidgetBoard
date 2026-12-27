package com.autowidget.board.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.autowidget.board.data.MapStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight Slippy-Map tile downloader + LRU memory + disk cache.
 * Supports CartoDB Voyager (crisp Google-Maps-like light style), CartoDB Dark Matter, and OSM Standard.
 * Zero native libs or API keys required.
 */
class MapTileCache(
    context: Context,
    private val scope: CoroutineScope
) {
    private val cacheRoot = File(context.cacheDir, "map_tiles").apply { mkdirs() }
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    private val memoryCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    @Volatile
    var onTileReady: (() -> Unit)? = null

    fun resolveEffectiveStyle(configured: MapStyle, isDarkMode: Boolean): String {
        return when (configured) {
            MapStyle.AUTO -> if (isDarkMode) "dark" else "voyager"
            MapStyle.VOYAGER -> "voyager"
            MapStyle.DARK -> "dark"
            MapStyle.OSM -> "osm"
        }
    }

    fun getTile(styleKey: String, z: Int, x: Int, y: Int): Bitmap? {
        val maxTile = 1 shl z
        if (y < 0 || y >= maxTile) return null
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        val key = "${styleKey}_${z}_${wrappedX}_${y}"

        memoryCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        if (inFlight.add(key)) {
            scope.launch(Dispatchers.IO) {
                try {
                    val file = File(cacheRoot, "$key.png")
                    val bytes = if (file.exists() && file.length() > 100L) {
                        file.readBytes()
                    } else {
                        downloadTile(styleKey, z, wrappedX, y)?.also {
                            runCatching {
                                FileOutputStream(file).use { out -> out.write(it) }
                            }
                        }
                    }
                    if (bytes != null) {
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            memoryCache.put(key, bmp)
                            onTileReady?.invoke()
                        }
                    }
                } finally {
                    inFlight.remove(key)
                }
            }
        }
        return null
    }

    private fun downloadTile(styleKey: String, z: Int, x: Int, y: Int): ByteArray? {
        val urlStr = when (styleKey) {
            "dark" -> "https://basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
            "voyager" -> "https://basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
            else -> "https://tile.openstreetmap.org/$z/$x/$y.png"
        }
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "AutoWidgetBoard/1.0 (https://github.com/asgofficial-dop/AutoWidgetBoard)")
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { it.readBytes() }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
