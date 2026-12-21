package com.widgetstudio.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.util.Log
import android.widget.RemoteViews
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.widgetstudio.app.R
import com.widgetstudio.app.WidgetStudioApp
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.catalog.WidgetSizes
import com.widgetstudio.app.data.WidgetInstanceEntity
import com.widgetstudio.app.widget.provider.AnalogClockWidget
import com.widgetstudio.app.widget.provider.CalendarWidget
import com.widgetstudio.app.widget.provider.DigitalClockWidget
import com.widgetstudio.app.widget.provider.FlipClockWidget
import com.widgetstudio.app.widget.provider.MusicWidget
import com.widgetstudio.app.widget.provider.NoteWidget
import com.widgetstudio.app.widget.provider.PhotoWidget
import com.widgetstudio.app.widget.provider.StudioWidget
import com.widgetstudio.app.widget.provider.SystemWidget
import com.widgetstudio.app.widget.provider.ToolWidget
import com.widgetstudio.app.widget.provider.WeatherWidget
import com.widgetstudio.app.widget.render.Layouts
import com.widgetstudio.app.widget.render.RenderCtx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Ana ekran widget'larının tek güncelleme noktası. */
object WidgetUpdater {
    private const val TAG = "WidgetUpdater"
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun providerClass(kind: WidgetKind): Class<*> = when (kind) {
        WidgetKind.FLIP -> FlipClockWidget::class.java
        WidgetKind.DIGITAL -> DigitalClockWidget::class.java
        WidgetKind.ANALOG -> AnalogClockWidget::class.java
        WidgetKind.WEATHER -> WeatherWidget::class.java
        WidgetKind.CALENDAR -> CalendarWidget::class.java
        WidgetKind.SYSTEM -> SystemWidget::class.java
        WidgetKind.MUSIC -> MusicWidget::class.java
        WidgetKind.PHOTO -> PhotoWidget::class.java
        WidgetKind.NOTE -> NoteWidget::class.java
        WidgetKind.TOOL -> ToolWidget::class.java
        WidgetKind.STUDIO -> StudioWidget::class.java
    }

    fun kindOfProvider(context: Context, id: Int): WidgetKind? {
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id) ?: return null
        return WidgetKind.entries.firstOrNull { providerClass(it).name == info.provider.className }
    }

    fun idsOf(context: Context, kind: WidgetKind): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, providerClass(kind)))

    fun allIds(context: Context): IntArray = WidgetKind.entries.flatMap { idsOf(context, it).toList() }.toIntArray()

    fun decodeOptions(s: String): WidgetOptions = runCatching { json.decodeFromString(WidgetOptions.serializer(), s) }.getOrDefault(WidgetOptions())
    fun encodeOptions(o: WidgetOptions): String = json.encodeToString(WidgetOptions.serializer(), o)

    /** Launcher'ın bildirdiği gerçek boyut (dp). Dikey yönde min genişlik × max yükseklik kullanılır. */
    fun sizeOf(context: Context, id: Int, kind: WidgetKind): Pair<Int, Int> {
        val o = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val w = if (portrait) o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) else o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val h = if (portrait) o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) else o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        if (w > 0 && h > 0) return w to h
        return WidgetSizes.dp(if (kind == WidgetKind.ANALOG || kind == WidgetKind.PHOTO || kind == WidgetKind.SYSTEM) "2x2" else "4x2")
    }

    suspend fun saveInstance(context: Context, id: Int, design: WidgetDesign, options: WidgetOptions) {
        WidgetStudioApp.get(context).db.dao().upsertInstance(WidgetInstanceEntity(id, design.id, design.kind.name, encodeOptions(options)))
    }

    suspend fun instance(context: Context, id: Int): Pair<WidgetDesign, WidgetOptions>? {
        val app = WidgetStudioApp.get(context)
        val e = app.db.dao().instance(id) ?: return null
        val d = app.catalog.find(e.designId) ?: return null
        return d to decodeOptions(e.optionsJson)
    }

    suspend fun updateOptions(context: Context, id: Int, change: (WidgetOptions) -> WidgetOptions) {
        val (d, o) = instance(context, id) ?: return
        saveInstance(context, id, d, change(o))
    }

    /** Bir widget'ı hemen yeniden çizer. */
    suspend fun updateNow(context: Context, id: Int) {
        val mgr = AppWidgetManager.getInstance(context)
        val kind = kindOfProvider(context, id) ?: return
        val rv = runCatching {
            var inst = instance(context, id)
            if (inst == null) {
                // Yapılandırma atlandıysa (bazı launcher'lar) türün varsayılan tasarımıyla başla.
                val app = WidgetStudioApp.get(context)
                app.catalog.ensureDefaults()
                val d = app.catalog.allBundledDesigns().firstOrNull { it.kind == kind && kind != WidgetKind.STUDIO }
                if (d != null) { saveInstance(context, id, d, WidgetOptions()); inst = d to WidgetOptions() }
            }
            if (inst == null) placeholder(context, id, "Ayarlamak için dokun")
            else {
                val (w, h) = sizeOf(context, id, kind)
                val ctx = RenderCtx.create(context, inst.first, inst.second, w, h, id, preview = false)
                Layouts.build(ctx)
            }
        }.getOrElse { e ->
            Log.w(TAG, "Widget $id çizilemedi: ${e.javaClass.simpleName}")
            Diagnostics.record(context, "widget $id", e)
            placeholder(context, id, "Widget çizilemedi (${e.javaClass.simpleName}) · dokun")
        }
        runCatching { mgr.updateAppWidget(id, rv) }.onFailure {
            Log.w(TAG, "updateAppWidget başarısız: ${it.javaClass.simpleName}")
            Diagnostics.record(context, "updateAppWidget $id", it)
            runCatching { mgr.updateAppWidget(id, placeholder(context, id, "Widget çok büyük/geçersiz · dokun")) }
        }
    }

    private fun placeholder(context: Context, id: Int, text: String) = RemoteViews(context.packageName, R.layout.w_root).apply {
        setImageViewResource(R.id.w_bg, R.drawable.bg_loading)
        addView(R.id.w_content, RemoteViews(context.packageName, R.layout.part_text_sans).apply {
            setTextViewText(R.id.p_text, text)
            setTextColor(R.id.p_text, 0xFFA0A4AD.toInt())
        })
        setOnClickPendingIntent(R.id.w_root, Intents.configure(context, id))
    }

    fun update(context: Context, ids: IntArray) {
        if (ids.isEmpty()) return
        val app = context.applicationContext
        scope.launch { ids.forEach { updateNow(app, it) } }
    }

    fun updateKind(context: Context, kind: WidgetKind) = update(context, idsOf(context, kind))
    fun updateAll(context: Context) = update(context, allIds(context))

    // ---------------- Zamanlama ----------------

    /** Düzenli yenileme: hava/kur/RSS önbelleği + bitmap widget'ların tazelenmesi. */
    fun schedulePeriodic(context: Context) {
        val req = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("widget_refresh", ExistingPeriodicWorkPolicy.KEEP, req)
        scheduleMidnight(context)
    }

    /** Takvim/tarih bitmap'lerinin gün değişiminde yenilenmesi (kesin olmayan alarm – özel izin gerekmez). */
    fun scheduleMidnight(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 20)
        }.timeInMillis
        val pi = PendingIntent.getBroadcast(context, 9001, Intent(context, SystemEventReceiver::class.java).setAction(SystemEventReceiver.ACTION_MIDNIGHT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.setWindow(AlarmManager.RTC, next, 5 * 60_000L, pi)
    }

    fun schedulePomodoro(context: Context, id: Int, at: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(context, 7000 + id, Intent(context, WidgetActionReceiver::class.java).setAction(Intents.A_POMO_DONE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (at <= 0) am.cancel(pi) else am.setWindow(AlarmManager.RTC_WAKEUP, at, 60_000L, pi)
    }
}
