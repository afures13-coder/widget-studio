package com.widgetstudio.app

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.catalog.WidgetSizes
import com.widgetstudio.app.widget.WidgetUpdater
import com.widgetstudio.app.widget.render.Layouts
import com.widgetstudio.app.widget.render.RenderCtx
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Her tasarımı (1) uygulama içi önizleme yolu ile ve (2) gerçek AppWidgetHost üzerinden
 * (RemoteViews sistem sunucusu üzerinden taşınarak, launcher ile aynı yol) çizer ve PNG kaydeder.
 */
@RunWith(AndroidJUnit4::class)
class RenderAllTest {
    private val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val out by lazy { File(ctx.getExternalFilesDir(null), "renders").apply { deleteRecursively(); mkdirs() } }

    private fun drawView(v: View, wDp: Int, hDp: Int): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val w = (wDp * d).toInt(); val h = (hDp * d).toInt()
        val frame = FrameLayout(ctx)
        frame.addView(v, FrameLayout.LayoutParams(w, h))
        frame.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, w, h)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b); c.drawColor(0xFF33405E.toInt()); frame.draw(c)
        }
    }

    private fun save(b: Bitmap, name: String) = FileOutputStream(File(out, "$name.png")).use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }

    @Test
    fun renderEveryDesign() = runBlocking {
        val app = WidgetStudioApp.get(ctx)
        app.catalog.ensureDefaults()
        val report = StringBuilder()
        var fails = 0
        val designs = app.catalog.allBundledDesigns()
        for (d in designs) {
            val size = d.defaultSize
            try {
                val (w, h) = WidgetSizes.dp(size)
                val rc = RenderCtx.create(ctx, d, WidgetOptions(), w, h, 0, preview = true)
                val rv = Layouts.build(rc)
                var bmp: Bitmap? = null
                var err: Throwable? = null
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    try { bmp = drawView(rv.apply(ctx, FrameLayout(ctx)), w, h) } catch (t: Throwable) { err = t }
                }
                err?.let { throw it }
                save(bmp!!, "preview_${d.id}")
                report.append("OK preview ${d.id}\n")
            } catch (t: Throwable) {
                fails++; report.append("FAIL preview ${d.id}: $t\n${t.stackTraceToString().take(2000)}\n")
            }
        }
        // Gerçek widget host testi (launcher ile aynı süreçler arası yol)
        val mgr = AppWidgetManager.getInstance(ctx)
        val host = AppWidgetHost(ctx, 4242)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { host.startListening() }
        val sample = WidgetKind.entries.flatMap { k -> designs.filter { it.kind == k }.take(if (k == WidgetKind.FLIP) 8 else 3) }
        for (d in sample) {
            try {
                val id = host.allocateAppWidgetId()
                val ok = mgr.bindAppWidgetIdIfAllowed(id, ComponentName(ctx, WidgetUpdater.providerClass(d.kind)))
                if (!ok) { report.append("SKIP host ${d.id}: bind izni yok\n"); host.deleteAppWidgetId(id); continue }
                val (w, h) = WidgetSizes.dp(d.defaultSize)
                // Launcher'ın bildirdiği gerçek boyutu taklit et
                mgr.updateAppWidgetOptions(id, android.os.Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
                })
                WidgetUpdater.saveInstance(ctx, id, d, WidgetOptions())
                WidgetUpdater.updateNow(ctx, id)
                var bmp: Bitmap? = null
                var err: Throwable? = null
                // Gerçek bir pencereye bağla: TextClock/AnalogClock ancak böyle canlı saati gösterir
                val scenario = androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java)
                var frame: FrameLayout? = null
                scenario.onActivity { act ->
                    try {
                        val dd = act.resources.displayMetrics.density
                        val hv = host.createView(act, id, mgr.getAppWidgetInfo(id))
                        frame = FrameLayout(act).apply { setBackgroundColor(0xFF33405E.toInt()) }
                        frame!!.addView(hv, FrameLayout.LayoutParams((w * dd).toInt(), (h * dd).toInt()))
                        act.addContentView(frame, android.view.ViewGroup.LayoutParams((w * dd).toInt(), (h * dd).toInt()))
                    } catch (t: Throwable) { err = t }
                }
                Thread.sleep(1500)
                scenario.onActivity {
                    try {
                        val f = frame!!
                        bmp = Bitmap.createBitmap(f.width.coerceAtLeast(1), f.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { b -> f.draw(Canvas(b)) }
                    } catch (t: Throwable) { if (err == null) err = t }
                }
                scenario.close()
                err?.let { throw it }
                save(bmp!!, "host_${d.id}")
                report.append("OK host ${d.id}\n")
                host.deleteAppWidgetId(id)
            } catch (t: Throwable) {
                fails++; report.append("FAIL host ${d.id}: $t\n${t.stackTraceToString().take(2000)}\n")
            }
        }
        File(ctx.filesDir, "widget_errors.txt").takeIf { it.exists() }?.let { report.append("\n--- widget_errors.txt ---\n").append(it.readText()) }
        File(out, "report.txt").writeText(report.toString())
        assertEquals(report.toString().take(4000), 0, fails)
    }
}
