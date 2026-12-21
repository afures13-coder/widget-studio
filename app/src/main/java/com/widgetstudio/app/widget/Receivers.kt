package com.widgetstudio.app.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.widgetstudio.app.WidgetStudioApp
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.data.MediaHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** requestPinAppWidget geri çağrısı: launcher yeni widget'ın ID'sini verir, tasarım/ayar burada bağlanır. */
class PinResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val designId = intent.getStringExtra(EXTRA_DESIGN) ?: return
        val opts = intent.getStringExtra(EXTRA_OPTIONS) ?: "{}"
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val app = context.applicationContext
        val pending = goAsync()
        WidgetUpdater.scope.launch {
            try {
                val d = WidgetStudioApp.get(app).catalog.find(designId) ?: return@launch
                WidgetUpdater.saveInstance(app, id, d, WidgetUpdater.decodeOptions(opts))
                WidgetUpdater.updateNow(app, id)
                withContext(Dispatchers.Main) { Toast.makeText(app, "“${d.name}” ana ekrana eklendi", Toast.LENGTH_SHORT).show() }
            } finally { pending.finish() }
        }
    }

    companion object {
        const val EXTRA_DESIGN = "design_id"
        const val EXTRA_OPTIONS = "options_json"
    }
}

/** Widget üzerindeki düğmeler: sayaç, hedef, slayt, müzik, pomodoro, yenile. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        val action = intent.action ?: return
        val app = context.applicationContext
        val pending = goAsync()
        WidgetUpdater.scope.launch {
            try {
                handle(app, id, action)
            } finally { pending.finish() }
        }
    }

    private suspend fun handle(app: Context, id: Int, action: String) {
        when (action) {
            Intents.A_COUNTER_INC -> WidgetUpdater.updateOptions(app, id) { it.copy(counter = it.counter + 1) }
            Intents.A_COUNTER_DEC -> WidgetUpdater.updateOptions(app, id) { it.copy(counter = it.counter - 1) }
            Intents.A_GOAL_INC -> WidgetUpdater.updateOptions(app, id) {
                val today = Calendar.getInstance().let { c -> c.get(Calendar.DAY_OF_YEAR) + c.get(Calendar.YEAR) * 1000L }
                val cur = if (it.goalDay == today) it.counter else 0
                it.copy(counter = if (cur >= it.goal) 0 else cur + 1, goalDay = today)
            }
            Intents.A_PHOTO_NEXT -> WidgetUpdater.updateOptions(app, id) { it.copy(photoIndex = it.photoIndex + 1) }
            Intents.A_POMO_TOGGLE -> {
                var end = 0L
                WidgetUpdater.updateOptions(app, id) {
                    end = if (it.pomodoroEnd > System.currentTimeMillis()) 0L else System.currentTimeMillis() + it.pomodoroMinutes * 60_000L
                    it.copy(pomodoroEnd = end)
                }
                WidgetUpdater.schedulePomodoro(app, id, end)
            }
            Intents.A_POMO_RESET -> {
                WidgetUpdater.updateOptions(app, id) { it.copy(pomodoroEnd = 0L) }
                WidgetUpdater.schedulePomodoro(app, id, 0)
            }
            Intents.A_POMO_DONE -> Unit
            Intents.A_MUSIC_PLAY, Intents.A_MUSIC_NEXT, Intents.A_MUSIC_PREV -> {
                val cmd = when (action) { Intents.A_MUSIC_NEXT -> "next"; Intents.A_MUSIC_PREV -> "prev"; else -> "play_pause" }
                val err = MediaHub.command(app, cmd)
                if (err != null) withContext(Dispatchers.Main) { Toast.makeText(app, err, Toast.LENGTH_SHORT).show() }
                kotlinx.coroutines.delay(350)
            }
            Intents.A_REFRESH -> refreshFeeds(app, id)
        }
        if (id >= 0) WidgetUpdater.updateNow(app, id)
    }

    private suspend fun refreshFeeds(app: Context, id: Int) {
        val (d, o) = WidgetUpdater.instance(app, id) ?: return
        val wsa = WidgetStudioApp.get(app)
        when (d.layout) {
            "t_currency" -> wsa.feeds.currency(o.currencyBase, maxAgeMin = 30)
            "t_rss" -> if (o.rssUrl.isNotBlank()) {
                wsa.feeds.rss(o.rssUrl, maxAgeMin = 5)
                AppWidgetManager.getInstance(app).notifyAppWidgetViewDataChanged(id, com.widgetstudio.app.R.id.rss_list)
            }
        }
        if (d.kind == WidgetKind.WEATHER) wsa.weather.refresh(force = true)
    }
}

/** Açılış, saat dilimi/saat değişikliği, alarm değişikliği ve gece yarısı yenilemesi. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> WidgetUpdater.schedulePeriodic(app)
            ACTION_MIDNIGHT -> WidgetUpdater.scheduleMidnight(app)
        }
        WidgetUpdater.updateAll(app)
    }

    companion object { const val ACTION_MIDNIGHT = "com.widgetstudio.MIDNIGHT" }
}

/** 30 dakikada bir: önbellekleri yeniler (gerektiğinde), slaytları ilerletir, bitmap widget'ları tazeler. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val wsa = WidgetStudioApp.get(app)
        val ids = WidgetUpdater.allIds(app)
        if (ids.isEmpty()) return Result.success()
        val instances = ids.toList().mapNotNull { id -> WidgetUpdater.instance(app, id)?.let { id to it } }
        val needsWeather = instances.any { (_, p) -> p.first.kind in setOf(WidgetKind.WEATHER, WidgetKind.FLIP, WidgetKind.DIGITAL, WidgetKind.ANALOG, WidgetKind.STUDIO) }
        if (needsWeather) wsa.weather.refresh()
        instances.forEach { (id, p) ->
            val (d, o) = p
            when (d.layout) {
                "t_currency" -> wsa.feeds.currency(o.currencyBase)
                "t_rss" -> if (o.rssUrl.isNotBlank()) {
                    wsa.feeds.rss(o.rssUrl)
                    AppWidgetManager.getInstance(app).notifyAppWidgetViewDataChanged(id, com.widgetstudio.app.R.id.rss_list)
                }
                "p_slideshow" -> if (o.photos.size > 1) WidgetUpdater.updateOptions(app, id) { it.copy(photoIndex = it.photoIndex + 1) }
            }
        }
        ids.forEach { WidgetUpdater.updateNow(app, it) }
        return Result.success()
    }
}
