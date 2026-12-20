package com.widgetstudio.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Sade HTTPS istemcisi – yalnızca HTTPS adresleri kabul edilir. */
object Http {
    suspend fun get(url: String, timeoutMs: Int = 15000): String = withContext(Dispatchers.IO) {
        require(url.startsWith("https://")) { "Yalnızca HTTPS bağlantılarına izin verilir" }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "WidgetStudio/1.0 (Android)")
            c.setRequestProperty("Accept", "*/*")
            val code = c.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
