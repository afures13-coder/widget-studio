package com.widgetstudio.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetOptions

/** Android 8+ requestPinAppWidget akışı. Launcher desteklemiyorsa çağıran manuel talimat gösterir. */
object WidgetPinner {
    enum class Result { REQUESTED, UNSUPPORTED, FAILED }

    fun isSupported(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    fun pin(context: Context, design: WidgetDesign, options: WidgetOptions): Result {
        val mgr = AppWidgetManager.getInstance(context)
        if (!mgr.isRequestPinAppWidgetSupported) return Result.UNSUPPORTED
        val provider = ComponentName(context, WidgetUpdater.providerClass(design.kind))
        val cb = Intent(context, PinResultReceiver::class.java)
            .putExtra(PinResultReceiver.EXTRA_DESIGN, design.id)
            .putExtra(PinResultReceiver.EXTRA_OPTIONS, WidgetUpdater.encodeOptions(options))
        // Launcher, yeni widget ID'sini bu intent'e ekler: bu yüzden MUTABLE olmalı.
        val pi = PendingIntent.getBroadcast(context, (design.id + System.nanoTime()).hashCode(), cb,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        return if (runCatching { mgr.requestPinAppWidget(provider, null, pi) }.getOrDefault(false)) Result.REQUESTED else Result.FAILED
    }

    const val MANUAL_STEPS = "1) Ana ekranda boş bir alana basılı tutun.\n2) “Widget'lar” seçeneğine dokunun.\n3) Listede “Widget Studio”yu bulun.\n4) İstediğiniz türü (ör. HTC Flip Saat) ana ekrana sürükleyin.\n5) Açılan ekranda tasarımı seçip “Kaydet”e dokunun."
}
