package com.widgetstudio.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.widgetstudio.app.R
import com.widgetstudio.app.WidgetStudioApp
import com.widgetstudio.app.data.RssItem
import kotlinx.coroutines.runBlocking

/** RSS widget'ının kaydırılabilir başlık listesi (her başlık dokununca haberi açar). */
class RssWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))

    private class Factory(val context: Context, val id: Int) : RemoteViewsFactory {
        private var items: List<RssItem> = emptyList()
        private var textColor = 0xFFFFFFFF.toInt()
        private var subColor = 0xFFA0A4AD.toInt()

        override fun onCreate() = Unit
        override fun onDataSetChanged() {
            runBlocking {
                val (d, o) = WidgetUpdater.instance(context, id) ?: return@runBlocking
                textColor = com.widgetstudio.app.widget.paint.Gfx.color(o.textColor ?: d.style.text)
                subColor = com.widgetstudio.app.widget.paint.Gfx.color(d.style.text2)
                val feeds = WidgetStudioApp.get(context).feeds
                items = (feeds.cachedRss(o.rssUrl) ?: feeds.rss(o.rssUrl))?.items ?: emptyList()
            }
        }
        override fun onDestroy() = Unit
        override fun getCount() = items.size.coerceAtMost(40)
        override fun getViewAt(position: Int): RemoteViews {
            val it = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.w_rss_item)
            return RemoteViews(context.packageName, R.layout.w_rss_item).apply {
                setTextViewText(R.id.ri_title, it.title)
                setTextViewText(R.id.ri_source, it.source)
                setTextColor(R.id.ri_title, textColor)
                setTextColor(R.id.ri_source, subColor)
                if (it.link.startsWith("http")) setOnClickFillInIntent(R.id.ri_root, Intent().putExtra(OpenLinkActivity.EXTRA_URL, it.link))
            }
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}

/** Widget'taki başlığa dokununca bağlantıyı tarayıcıda açan görünmez ara ekran (Android 14+ uyumlu açık intent). */
class OpenLinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent?.getStringExtra(EXTRA_URL)
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        finish()
    }

    companion object { const val EXTRA_URL = "url" }
}
