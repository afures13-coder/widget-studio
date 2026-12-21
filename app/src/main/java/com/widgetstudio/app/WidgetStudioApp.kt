package com.widgetstudio.app

import android.app.Application
import android.content.Context
import com.widgetstudio.app.catalog.CatalogRepository
import com.widgetstudio.app.data.AppDatabase
import com.widgetstudio.app.data.FeedRepository
import com.widgetstudio.app.data.SettingsRepository
import com.widgetstudio.app.data.WeatherRepository
import com.widgetstudio.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Sade bağımlılık kabı (DI): tüm depolar tek yerde oluşturulur. */
class WidgetStudioApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db by lazy { AppDatabase.get(this) }
    val settings by lazy { SettingsRepository(this) }
    val weather by lazy { WeatherRepository(this, settings) }
    val feeds by lazy { FeedRepository(this) }
    val catalog by lazy { CatalogRepository(this, db.dao(), appScope) }

    override fun onCreate() {
        super.onCreate()
        com.widgetstudio.app.widget.Diagnostics.installCrashHandler(this)
        appScope.launch {
            catalog.ensureDefaults()
            if (WidgetUpdater.allIds(this@WidgetStudioApp).isNotEmpty()) WidgetUpdater.schedulePeriodic(this@WidgetStudioApp)
        }
    }

    companion object {
        fun get(context: Context): WidgetStudioApp = context.applicationContext as WidgetStudioApp
    }
}
