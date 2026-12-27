package com.autowidget.board.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Stores slideshow photos and the user's custom Car PNG locally under filesDir
 * so URIs remain valid across reboots without broad storage permissions.
 */
class PhotoRepository(private val context: Context) {

    private val photosDir: File by lazy {
        File(context.filesDir, "photos").apply { mkdirs() }
    }

    private val carDir: File by lazy {
        File(context.filesDir, "car").apply { mkdirs() }
    }

    private val carFile: File get() = File(carDir, "my_car.png")

    private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun listPhotos(): List<PhotoEntry> {
        val files = photosDir.listFiles { f ->
            f.isFile && (f.extension.equals("jpg", true) ||
                f.extension.equals("jpeg", true) ||
                f.extension.equals("png", true) ||
                f.extension.equals("webp", true))
        } ?: emptyArray()
        return files.sortedBy { it.name }.mapIndexed { idx, file ->
            PhotoEntry(
                id = file.nameWithoutExtension,
                filePath = file.absolutePath,
                caption = "Photo ${idx + 1}"
            )
        }
    }

    suspend fun importPhotos(uris: List<Uri>): List<PhotoEntry> = withContext(Dispatchers.IO) {
        uris.forEach { uri ->
            runCatching {
                val bitmap = decodeScaledBitmap(uri, maxDim = 1440, preserveAlpha = false) ?: return@runCatching
                val target = File(photosDir, "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
                FileOutputStream(target).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                bitmap.recycle()
            }
        }
        listPhotos()
    }

    suspend fun deletePhoto(entry: PhotoEntry): List<PhotoEntry> = withContext(Dispatchers.IO) {
        bitmapCache.remove(entry.filePath)
        File(entry.filePath).delete()
        listPhotos()
    }

    fun loadBitmapCached(path: String): Bitmap? {
        bitmapCache.get(path)?.takeIf { !it.isRecycled }?.let { return it }
        val file = File(path)
        if (!file.exists()) return null
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        bitmapCache.put(path, bmp)
        return bmp
    }

    suspend fun importCarImage(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(uri, maxDim = 1024, preserveAlpha = true) ?: return@runCatching null
            FileOutputStream(carFile).use { out ->
                // Preserve PNG transparency for sleek cutout car images!
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmapCache.remove(carFile.absolutePath)
            bitmapCache.put(carFile.absolutePath, bitmap)
            bitmap
        }.getOrNull()
    }

    fun loadCarBitmap(): Bitmap? {
        if (!carFile.exists()) return null
        return loadBitmapCached(carFile.absolutePath)
    }

    suspend fun clearCarImage() = withContext(Dispatchers.IO) {
        bitmapCache.remove(carFile.absolutePath)
        if (carFile.exists()) carFile.delete()
    }

    private fun decodeScaledBitmap(uri: Uri, maxDim: Int, preserveAlpha: Boolean): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest / sample > maxDim * 2) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = if (preserveAlpha) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val maxRaw = maxOf(raw.width, raw.height)
        if (maxRaw <= maxDim) return raw

        val scale = maxDim.toFloat() / maxRaw.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        val scaled = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}
