package com.cartvr.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Safely decodes high-resolution invoice/receipt images down to a displayable size
 * with EXIF rotation applied, avoiding OutOfMemoryError on full-resolution camera captures.
 */
object InvoiceImageDecoder {

    private const val DEFAULT_MAX_EDGE = 2560

    suspend fun decodeUri(
        context: Context,
        uri: Uri,
        maxEdge: Int = DEFAULT_MAX_EDGE
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            val sampleSize = computeSampleSize(origW, origH, maxEdge)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@withContext null

            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            orientAndScale(rawBitmap, orientation, maxEdge)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun decodeFile(
        file: File,
        maxEdge: Int = DEFAULT_MAX_EDGE
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return@withContext null

            val sampleSize = computeSampleSize(origW, origH, maxEdge)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                ?: return@withContext null

            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            orientAndScale(rawBitmap, orientation, maxEdge)
        } catch (_: Throwable) {
            null
        }
    }

    private fun computeSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sampleSize = 1
        while (width / sampleSize > maxEdge * 2 || height / sampleSize > maxEdge * 2) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun orientAndScale(rawBitmap: Bitmap, orientation: Int, maxEdge: Int): Bitmap {
        val oriented = applyExifOrientation(rawBitmap, orientation)
        if (oriented !== rawBitmap) rawBitmap.recycle()

        val w = oriented.width
        val h = oriented.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return oriented

        val ratio = maxEdge.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
        if (scaled !== oriented) oriented.recycle()
        return scaled
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
