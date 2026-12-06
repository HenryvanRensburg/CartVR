package com.cartvr.app.data.recipe

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.util.Base64
import com.cartvr.app.data.diagnostics.CrashLogger
import com.cartvr.app.data.storage.InvoiceImageDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

data class EncodedMediaPart(
    val mimeType: String,
    val dataBase64: String
)

data class PreparedVideoPayload(
    val keyframes: List<EncodedMediaPart>,
    val audio: EncodedMediaPart?,
    val durationSeconds: Int
)

/**
 * Prepares screenshots and short cooking video clips (compact audio track + up to 10 keyframes)
 * entirely on-device so uploads stay ~1-2 MB and work fast even on 4K screen recordings.
 */
object RecipeMediaExtractor {

    private const val MAX_IMAGES = 4
    private const val IMAGE_MAX_EDGE_PX = 1600
    private const val IMAGE_JPEG_QUALITY = 82

    private const val MAX_VIDEO_KEYFRAMES = 10
    private const val VIDEO_FRAME_MAX_EDGE_PX = 1024
    private const val VIDEO_FRAME_JPEG_QUALITY = 75
    private const val MAX_AUDIO_DURATION_US = 180_000_000L // 3 minutes
    private const val MAX_AUDIO_BYTES = 5_500_000L

    suspend fun prepareImagesForAi(
        context: Context,
        uris: List<Uri>,
        maxImages: Int = MAX_IMAGES
    ): List<EncodedMediaPart> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val results = mutableListOf<EncodedMediaPart>()
        for (uri in uris.take(maxImages)) {
            var bmp: Bitmap? = null
            try {
                bmp = InvoiceImageDecoder.decodeUri(appContext, uri, maxEdge = IMAGE_MAX_EDGE_PX)
                if (bmp != null) {
                    val bytes = compressJpeg(bmp, IMAGE_JPEG_QUALITY)
                    if (bytes.isNotEmpty()) {
                        results.add(
                            EncodedMediaPart(
                                mimeType = "image/jpeg",
                                dataBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                            )
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CrashLogger.recordNonFatal(appContext, "RecipeMediaExtractor.prepareImage", t)
            } finally {
                runCatching { bmp?.recycle() }
            }
        }
        results
    }

    suspend fun prepareVideoForAi(
        context: Context,
        videoUri: Uri
    ): PreparedVideoPayload = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var durationMs = 0L
        val keyframes = mutableListOf<EncodedMediaPart>()

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, videoUri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(1000L)
                ?: 10_000L

            val cappedMs = durationMs.coerceAtMost(MAX_AUDIO_DURATION_US / 1000L)
            val targetCount = ((cappedMs / 6000L).toInt() + 1).coerceIn(4, MAX_VIDEO_KEYFRAMES)
            for (i in 0 until targetCount) {
                val fraction = if (targetCount == 1) 0.0 else i.toDouble() / (targetCount - 1).toDouble()
                val timeUs = (cappedMs * 1000.0 * fraction).toLong().coerceAtLeast(0L)
                var rawFrame: Bitmap? = null
                var scaledFrame: Bitmap? = null
                try {
                    rawFrame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    if (rawFrame != null) {
                        scaledFrame = scaleDownIfNeeded(rawFrame, VIDEO_FRAME_MAX_EDGE_PX)
                        val bytes = compressJpeg(scaledFrame, VIDEO_FRAME_JPEG_QUALITY)
                        if (bytes.isNotEmpty()) {
                            keyframes.add(
                                EncodedMediaPart(
                                    mimeType = "image/jpeg",
                                    dataBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                                )
                            )
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    CrashLogger.recordNonFatal(appContext, "RecipeMediaExtractor.keyframe", t)
                } finally {
                    if (scaledFrame != null && scaledFrame !== rawFrame) {
                        runCatching { scaledFrame.recycle() }
                    }
                    runCatching { rawFrame?.recycle() }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(appContext, "RecipeMediaExtractor.videoKeyframes", t)
        } finally {
            runCatching { retriever.release() }
        }

        val audio = extractCompactAudioTrack(appContext, videoUri)
        PreparedVideoPayload(
            keyframes = keyframes,
            audio = audio,
            durationSeconds = (durationMs / 1000L).toInt().coerceAtLeast(1)
        )
    }

    private fun extractCompactAudioTrack(
        context: Context,
        videoUri: Uri
    ): EncodedMediaPart? {
        val tempFile = File(context.cacheDir, "recipe_audio_${UUID.randomUUID()}.m4a")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        return try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrackIndex = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val buffer = ByteBuffer.allocate(256 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            var copiedBytes = 0L

            while (true) {
                bufferInfo.offset = 0
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > MAX_AUDIO_DURATION_US) break

                copiedBytes += sampleSize
                if (copiedBytes > MAX_AUDIO_BYTES) break

                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = sampleTimeUs
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            muxerStarted = false

            if (!tempFile.exists() || tempFile.length() <= 0L || tempFile.length() > MAX_AUDIO_BYTES + 512_000L) {
                return null
            }
            val bytes = tempFile.readBytes()
            EncodedMediaPart(
                mimeType = "audio/mp4",
                dataBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(context, "RecipeMediaExtractor.audio", t)
            null
        } finally {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().use { baos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            baos.toByteArray()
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
}
