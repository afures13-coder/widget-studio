package com.widgetstudio.app.widget

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Hata kayıtları: yalnızca cihazda tutulur, kişisel veri içermez (yalnızca hata yığını). */
object Diagnostics {
    private fun file(c: Context) = File(c.applicationContext.filesDir, "widget_errors.txt")
    fun crashFile(c: Context) = File(c.applicationContext.filesDir, "crash.txt")

    @Synchronized
    fun record(c: Context, where: String, t: Throwable) {
        runCatching {
            val f = file(c)
            if (f.length() > 200_000) f.writeText("")
            f.appendText("[${SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).format(Date())}] $where: $t\n${t.stackTraceToString().take(1800)}\n\n")
        }
    }

    fun widgetErrors(c: Context): String = runCatching { file(c).readText() }.getOrDefault("")
    fun lastCrash(c: Context): String = runCatching { crashFile(c).readText() }.getOrDefault("")
    fun clear(c: Context) { file(c).delete(); crashFile(c).delete() }

    fun installCrashHandler(c: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { th, e ->
            runCatching { crashFile(c).writeText("Thread ${th.name}\n${e.stackTraceToString()}") }
            prev?.uncaughtException(th, e)
        }
    }
}
