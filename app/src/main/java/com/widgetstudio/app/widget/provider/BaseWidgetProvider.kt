package com.widgetstudio.app.widget.provider

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.widgetstudio.app.WidgetStudioApp
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.widget.WidgetUpdater
import kotlinx.coroutines.launch

/**
 * Tüm widget türleri için ortak AppWidgetProvider. Her ana ekran örneğinin tasarımı ve
 * ayarları Room'da appWidgetId ile bağımsız saklanır.
 */
abstract class BaseWidgetProvider(val kind: WidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // goAsync: çizim bitene kadar süreç canlı tutulur (aksi halde widget boş kalabilir).
        val app = context.applicationContext
        val pending = goAsync()
        WidgetUpdater.scope.launch {
            try { appWidgetIds.forEach { WidgetUpdater.updateNow(app, it) } } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        // Yeniden boyutlandırma: içerik yeni boyuta göre yeniden çizilir.
        val app = context.applicationContext
        val pending = goAsync()
        WidgetUpdater.scope.launch { try { WidgetUpdater.updateNow(app, appWidgetId) } finally { pending.finish() } }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.schedulePeriodic(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val app = context.applicationContext
        WidgetUpdater.scope.launch { appWidgetIds.forEach { WidgetStudioApp.get(app).db.dao().deleteInstance(it) } }
    }

    /** Yedekten geri yüklemede eski ID'lerin ayarlarını yeni ID'lere taşı. */
    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        val app = context.applicationContext
        val pending = goAsync()
        WidgetUpdater.scope.launch {
            try {
                val dao = WidgetStudioApp.get(app).db.dao()
                oldWidgetIds.zip(newWidgetIds).forEach { (o, n) ->
                    dao.instance(o)?.let { e -> dao.deleteInstance(o); dao.upsertInstance(e.copy(appWidgetId = n)) }
                }
                newWidgetIds.forEach { WidgetUpdater.updateNow(app, it) }
            } finally { pending.finish() }
        }
    }
}
