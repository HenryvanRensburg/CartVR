package com.cartvr.app.data.ocr

import android.content.Context
import android.net.Uri
import com.cartvr.app.data.diagnostics.CrashLogger
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * 100% on-device Google ML Kit Latin OCR wrapper for reading vehicle service invoices.
 * Keeps photos completely offline on the phone and cleans up the recognizer after each scan.
 */
object InvoiceTextRecognizer {

    suspend fun readText(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromFilePath(appContext, uri)
            val visionText = suspendCancellableCoroutine<Text?> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { exc ->
                        CrashLogger.recordNonFatal(appContext, "InvoiceTextRecognizer.process", exc)
                        if (cont.isActive) cont.resume(null)
                    }
                cont.invokeOnCancellation {
                    runCatching { recognizer.close() }
                }
            } ?: return@withContext null

            val sortedBlocks = visionText.textBlocks.sortedWith(
                compareBy<com.google.mlkit.vision.text.Text.TextBlock>(
                    { it.boundingBox?.top ?: Int.MAX_VALUE },
                    { it.boundingBox?.left ?: Int.MAX_VALUE }
                )
            )
            val lines = buildList {
                for (block in sortedBlocks) {
                    val sortedLines = block.lines.sortedWith(
                        compareBy(
                            { it.boundingBox?.top ?: Int.MAX_VALUE },
                            { it.boundingBox?.left ?: Int.MAX_VALUE }
                        )
                    )
                    for (line in sortedLines) {
                        val trimmed = line.text.trim()
                        if (trimmed.isNotEmpty()) add(trimmed)
                    }
                }
            }
            lines.joinToString("\n").ifBlank { null }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            CrashLogger.recordNonFatal(appContext, "InvoiceTextRecognizer.readText", t)
            null
        } finally {
            runCatching { recognizer.close() }
        }
    }
}
