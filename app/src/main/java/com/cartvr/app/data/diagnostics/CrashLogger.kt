package com.cartvr.app.data.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.cartvr.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LoggedErrorEntry(
    val header: String,
    val body: String
)

data class SystemExitEntry(
    val timestampFormatted: String,
    val reasonLabel: String,
    val importanceLabel: String,
    val description: String?,
    val status: Int,
    val traceSnippet: String?
)

/**
 * Lightweight, 100% offline crash and background-error logger.
 * Persists uncaught exceptions, caught background worker/widget errors, and Android 11+ exit reasons
 * so issues can be inspected and copied right inside Settings -> Diagnostics & Crash Log.
 */
object CrashLogger {

    private const val TAG = "CartVRCrashLogger"
    private const val LOG_FILE_NAME = "cartvr_crash_log.txt"
    private const val ENTRY_DELIMITER = "=== CARTVR_LOG_ENTRY ==="
    private const val MAX_ENTRIES = 25
    private const val MAX_FILE_BYTES = 128 * 1024
    private const val MAX_TRACE_CHARS = 3500
    private const val MAX_EXIT_TRACE_CHARS = 2500

    private val fileLock = Any()
    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var installed = false

    fun install(context: Context) {
        appContextRef = context.applicationContext
        if (installed) return
        installed = true

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                appendEntry(
                    context = appContextRef,
                    kind = "FATAL CRASH",
                    source = "Thread:${thread.name}",
                    throwable = throwable
                )
            } catch (_: Throwable) {
                // Never throw inside uncaught exception handler
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun recordNonFatal(context: Context?, source: String, throwable: Throwable) {
        if (throwable is CancellationException) return
        val ctx = context?.applicationContext ?: appContextRef ?: return
        runCatching {
            Log.w(TAG, "[$source] ${throwable.javaClass.simpleName}: ${throwable.message}")
            appendEntry(
                context = ctx,
                kind = "BG ERROR",
                source = source,
                throwable = throwable
            )
        }
    }

    fun coroutineExceptionHandler(
        source: String,
        contextProvider: () -> Context? = { null }
    ): CoroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        recordNonFatal(contextProvider(), source, throwable)
    }

    fun readLoggedEntries(context: Context): List<LoggedErrorEntry> {
        val ctx = context.applicationContext
        val raw = synchronized(fileLock) {
            val file = File(ctx.filesDir, LOG_FILE_NAME)
            if (!file.exists()) return@synchronized ""
            runCatching { file.readText() }.getOrDefault("")
        }
        if (raw.isBlank()) return emptyList()

        return raw.split(ENTRY_DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { chunk ->
                val lines = chunk.lines()
                val header = lines.firstOrNull().orEmpty().trim()
                val body = lines.drop(1).joinToString("\n").trim()
                LoggedErrorEntry(header = header, body = body)
            }
            .reversed()
    }

    fun clearLog(context: Context) {
        val ctx = context.applicationContext
        synchronized(fileLock) {
            runCatching {
                val file = File(ctx.filesDir, LOG_FILE_NAME)
                if (file.exists()) file.delete()
            }
        }
    }

    fun readSystemExitReasons(context: Context): List<SystemExitEntry> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return runCatching { readSystemExitReasonsApi30(context.applicationContext) }
            .getOrDefault(emptyList())
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readSystemExitReasonsApi30(context: Context): List<SystemExitEntry> {
        val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
        val relevantReasons = setOf(
            ApplicationExitInfo.REASON_CRASH,
            ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_ANR,
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
            15 // Foreground service timeout (API 34+)
        )
        val zone = ZoneId.systemDefault()
        return am.getHistoricalProcessExitReasons(context.packageName, 0, 15)
            .filter { it.reason in relevantReasons }
            .map { info ->
                val formattedTime = runCatching {
                    Instant.ofEpochMilli(info.timestamp).atZone(zone).format(timeFormatter)
                }.getOrDefault(info.timestamp.toString())

                val traceSnippet = if (
                    info.reason == ApplicationExitInfo.REASON_CRASH ||
                    info.reason == ApplicationExitInfo.REASON_ANR
                ) {
                    runCatching {
                        info.traceInputStream?.bufferedReader()?.use { reader ->
                            reader.readText().trim().take(MAX_EXIT_TRACE_CHARS).ifBlank { null }
                        }
                    }.getOrNull()
                } else {
                    null
                }

                SystemExitEntry(
                    timestampFormatted = formattedTime,
                    reasonLabel = mapExitReason(info.reason),
                    importanceLabel = mapImportance(info.importance),
                    description = info.description?.trim()?.ifBlank { null },
                    status = info.status,
                    traceSnippet = traceSnippet
                )
            }
    }

    fun buildShareableReport(context: Context): String {
        val ctx = context.applicationContext
        val exits = readSystemExitReasons(ctx)
        val entries = readLoggedEntries(ctx)
        val nowFormatted = Instant.now().atZone(ZoneId.systemDefault()).format(timeFormatter)

        return buildString {
            appendLine("CartVR Diagnostics Report")
            appendLine("Generated: $nowFormatted")
            appendLine("App: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine()
            appendLine("=== Android System Exit History (${exits.size}) ===")
            if (exits.isEmpty()) {
                appendLine("(None recorded)")
            } else {
                exits.forEachIndexed { idx, exit ->
                    appendLine("#${idx + 1} [${exit.timestampFormatted}] ${exit.reasonLabel} (${exit.importanceLabel}, status=${exit.status})")
                    exit.description?.let { appendLine("Description: $it") }
                    exit.traceSnippet?.let {
                        appendLine("System Trace:")
                        appendLine(it)
                    }
                    appendLine()
                }
            }
            appendLine("=== App Crash & Background Error Log (${entries.size}) ===")
            if (entries.isEmpty()) {
                appendLine("(No logged errors)")
            } else {
                entries.forEachIndexed { idx, entry ->
                    appendLine("#${idx + 1} ${entry.header}")
                    if (entry.body.isNotBlank()) {
                        appendLine(entry.body)
                    }
                    appendLine()
                }
            }
        }.trim()
    }

    private fun appendEntry(
        context: Context?,
        kind: String,
        source: String,
        throwable: Throwable
    ) {
        val ctx = context ?: return
        val timestamp = Instant.now().atZone(ZoneId.systemDefault()).format(timeFormatter)
        val version = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
        val device = "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
        val summary = "${throwable.javaClass.name}: ${throwable.message.orEmpty().ifBlank { "(no message)" }}"
        val stack = runCatching {
            Log.getStackTraceString(throwable).ifBlank { throwable.stackTraceToString() }
        }.getOrDefault(throwable.toString()).trim().take(MAX_TRACE_CHARS)

        val block = buildString {
            appendLine("[$kind] $timestamp • $version • $source")
            appendLine("Device: $device")
            appendLine("Exception: $summary")
            if (stack.isNotBlank()) {
                appendLine(stack)
            }
        }.trim()

        synchronized(fileLock) {
            val file = File(ctx.filesDir, LOG_FILE_NAME)
            val existingChunks = if (file.exists()) {
                runCatching { file.readText() }
                    .getOrDefault("")
                    .split(ENTRY_DELIMITER)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            } else {
                emptyList()
            }

            val retained = (existingChunks + block).takeLast(MAX_ENTRIES).toMutableList()
            var combined = retained.joinToString("\n$ENTRY_DELIMITER\n")
            while (combined.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES && retained.size > 1) {
                retained.removeAt(0)
                combined = retained.joinToString("\n$ENTRY_DELIMITER\n")
            }
            file.writeText("$ENTRY_DELIMITER\n$combined\n")
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun mapExitReason(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "App Crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native Crash"
        ApplicationExitInfo.REASON_ANR -> "App Not Responding (ANR)"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "Startup Failure"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Excessive Resource Usage"
        15 -> "Foreground Service Timeout"
        else -> "Exit Reason #$reason"
    }

    private fun mapImportance(importance: Int): String = when (importance) {
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "Foreground Service"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "Background Service"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "Cached / Background"
        else -> "Importance #$importance"
    }
}
