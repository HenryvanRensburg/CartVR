package com.cartvr.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.cartvr.app.data.remote.SupabaseProvider
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class LogbookPhotoManager(private val context: Context) {

    companion object {
        private const val BUCKET_NAME = "logbook-photos"
        private const val MAX_EDGE_PX = 2560
        private const val JPEG_QUALITY = 88
        private const val FALLBACK_JPEG_QUALITY = 75
        private const val MAX_UPLOAD_BYTES = 4_500_000
    }

    private val photosDir: File
        get() = File(context.filesDir, "logbook_photos").apply { mkdirs() }

    private val cameraTempDir: File
        get() = File(context.cacheDir, "camera_captures").apply { mkdirs() }

    fun localFileFor(entryId: String): File = File(photosDir, "$entryId.jpg")

    fun createCameraCaptureUri(): Pair<Uri, File> {
        val tempFile = File.createTempFile("capture_", ".jpg", cameraTempDir)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    suspend fun compressAndCachePhoto(sourceUri: Uri, entryId: String): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOpts)
                }
                val origWidth = boundsOpts.outWidth
                val origHeight = boundsOpts.outHeight
                if (origWidth <= 0 || origHeight <= 0) return@runCatching null

                var sampleSize = 1
                while (origWidth / sampleSize > MAX_EDGE_PX * 2 || origHeight / sampleSize > MAX_EDGE_PX * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                } ?: return@runCatching null

                val orientation = runCatching {
                    context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        ExifInterface(input).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val oriented = applyExifOrientation(rawBitmap, orientation)
                val scaled = scaleDownIfNeeded(oriented, MAX_EDGE_PX)

                var outBytes = ByteArrayOutputStream().use { baos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
                    baos.toByteArray()
                }
                if (outBytes.size > MAX_UPLOAD_BYTES) {
                    outBytes = ByteArrayOutputStream().use { baos ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, FALLBACK_JPEG_QUALITY, baos)
                        baos.toByteArray()
                    }
                }
                if (scaled !== oriented) scaled.recycle()
                if (oriented !== rawBitmap) oriented.recycle()
                rawBitmap.recycle()

                val target = localFileFor(entryId)
                FileOutputStream(target).use { fos ->
                    fos.write(outBytes)
                }
                target
            }.getOrNull()
        }

    fun deleteLocalPhoto(entryId: String) {
        runCatching {
            val file = localFileFor(entryId)
            if (file.exists()) file.delete()
        }
    }

    suspend fun uploadPhoto(remotePath: String, entryId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val localFile = localFileFor(entryId)
                require(localFile.exists() && localFile.length() > 0L) {
                    "Cached photo not found for $entryId"
                }
                val bytes = localFile.readBytes()
                SupabaseProvider.client.storage
                    .from(BUCKET_NAME)
                    .upload(path = remotePath, data = bytes) {
                        upsert = true
                    }
                Unit
            }
        }

    suspend fun deleteRemotePhoto(remotePath: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                SupabaseProvider.client.storage
                    .from(BUCKET_NAME)
                    .delete(remotePath)
            }
        }

    suspend fun ensureLocalPhotoDownloaded(entryId: String, remotePath: String): File? =
        withContext(Dispatchers.IO) {
            val localFile = localFileFor(entryId)
            if (localFile.exists() && localFile.length() > 0L) {
                return@withContext localFile
            }
            runCatching {
                val bytes = SupabaseProvider.client.storage
                    .from(BUCKET_NAME)
                    .downloadAuthenticated(remotePath)
                if (bytes.isEmpty()) return@runCatching null
                FileOutputStream(localFile).use { fos ->
                    fos.write(bytes)
                }
                localFile
            }.getOrNull()
        }

    fun clearAllCachedPhotos() {
        runCatching {
            photosDir.listFiles()?.forEach { it.delete() }
            cameraTempDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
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
