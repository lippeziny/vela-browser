// language: Kotlin, file: Diagnostics.kt, target: Android 8+ (minSdk 26)
package app.vela.browser.core

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crash and boot diagnostics written to public Download/ so they can be read
 * without adb or root (MediaStore on API 29+, app filesDir fallback).
 */
object Diagnostics {
    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun installCrashHandler(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val trace = buildString {
                    appendLine("time=${stamp.format(Date())}")
                    appendLine("version=${versionName(app)}")
                    appendLine("thread=${thread.name}")
                    appendLine(error.stackTraceToString())
                }
                writeFile(app, "vela-crash.txt", trace)
            } catch (_: Exception) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun dumpPreviousExit(context: Context) {
        val app = context.applicationContext
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val am = app.getSystemService(ActivityManager::class.java) ?: return
                val reasons = am.getHistoricalProcessExitReasons(app.packageName, 0, 5)
                val text = buildString {
                    appendLine("time=${stamp.format(Date())} version=${versionName(app)}")
                    reasons.forEachIndexed { i, r ->
                        appendLine(
                            "--- #$i timestamp=${stamp.format(Date(r.timestamp))} " +
                                "reason=${reasonName(r.reason)} status=${r.status} importance=${r.importance}"
                        )
                        appendLine("description=${r.description ?: ""}")
                        val trace = r.traceInputStream
                        if (trace != null) {
                            try {
                                appendLine(trace.bufferedReader().use { it.readText().take(20000) })
                            } catch (_: Exception) {
                            } finally {
                                try { trace.close() } catch (_: Exception) {}
                            }
                        }
                    }
                }
                writeFile(app, "vela-exit-info.txt", text)
            }
        } catch (_: Exception) {
        }
    }

    fun log(context: Context, message: String) {
        val app = context.applicationContext
        try {
            val line = "${stamp.format(Date())} $message\n"
            val file = File(app.filesDir, "vela-boot.log")
            file.appendText(line)
            writeFile(app, "vela-boot.txt", file.readText().takeLast(16000))
        } catch (_: Exception) {
        }
    }

    private fun versionName(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }

    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        else -> "UNKNOWN($reason)"
    }

    private fun findDownload(context: Context, name: String): Uri? {
        return try {
            val projection = arrayOf(MediaStore.Downloads._ID)
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                arrayOf(name),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(0))
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeFile(context: Context, name: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val existing = findDownload(context, name)
                if (existing != null) {
                    resolver.openOutputStream(existing, "wt")?.use { it.write(content.toByteArray()) }
                    return
                }
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, "Download/")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    return
                }
            } catch (_: Exception) {
            }
        }
        try {
            File(context.filesDir, name).writeText(content)
        } catch (_: Exception) {
        }
    }
}
