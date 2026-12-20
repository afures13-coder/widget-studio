package com.widgetstudio.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import com.widgetstudio.app.MainActivity

/** Widget'lardaki tüm dokunma eylemleri. Çözümlenemeyen bir sistem ekranı varsa uygulamaya düşer. */
object Intents {
    const val A_REFRESH = "com.widgetstudio.REFRESH"
    const val A_COUNTER_INC = "com.widgetstudio.COUNTER_INC"
    const val A_COUNTER_DEC = "com.widgetstudio.COUNTER_DEC"
    const val A_GOAL_INC = "com.widgetstudio.GOAL_INC"
    const val A_PHOTO_NEXT = "com.widgetstudio.PHOTO_NEXT"
    const val A_MUSIC_PLAY = "com.widgetstudio.MUSIC_PLAY"
    const val A_MUSIC_NEXT = "com.widgetstudio.MUSIC_NEXT"
    const val A_MUSIC_PREV = "com.widgetstudio.MUSIC_PREV"
    const val A_POMO_TOGGLE = "com.widgetstudio.POMO_TOGGLE"
    const val A_POMO_RESET = "com.widgetstudio.POMO_RESET"
    const val A_POMO_DONE = "com.widgetstudio.POMO_DONE"
    const val EXTRA_ROUTE = "route"

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun action(context: Context, id: Int, action: String): PendingIntent {
        val i = Intent(context, WidgetActionReceiver::class.java).setAction(action)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .setData(Uri.parse("widgetstudio://action/$id/$action"))
        return PendingIntent.getBroadcast(context, id * 31 + action.hashCode(), i, FLAGS)
    }

    fun openRoute(context: Context, id: Int, route: String): PendingIntent {
        val i = Intent(context, MainActivity::class.java).putExtra(EXTRA_ROUTE, route)
            .setData(Uri.parse("widgetstudio://open/$id/$route"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, id * 37 + route.hashCode(), i, FLAGS)
    }

    fun openApp(context: Context, id: Int, designId: String) = openRoute(context, id, "detail/$designId")
    fun openWeather(context: Context, id: Int) = openRoute(context, id, "weather")

    fun configure(context: Context, id: Int): PendingIntent {
        val i = Intent(context, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(WidgetConfigActivity.EXTRA_RECONFIGURE, true)
            .setData(Uri.parse("widgetstudio://configure/$id"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, id * 41 + 7, i, FLAGS)
    }

    private fun system(context: Context, id: Int, salt: Int, vararg candidates: Intent): PendingIntent {
        val pm = context.packageManager
        val target = candidates.firstOrNull { it.resolveActivity(pm) != null }
        return if (target != null) PendingIntent.getActivity(context, id * 43 + salt, target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)
        else openRoute(context, id, "home")
    }

    fun alarms(context: Context, id: Int) = system(context, id, 1, Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun calendar(context: Context, id: Int) = system(context, id, 2,
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()),
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))

    fun notificationAccess(context: Context, id: Int) = system(context, id, 3, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

    fun settingsPanel(context: Context, id: Int, which: String): PendingIntent = when (which) {
        "wifi" -> system(context, id, 4, Intent(Settings.Panel.ACTION_WIFI), Intent(Settings.ACTION_WIFI_SETTINGS))
        "bluetooth" -> system(context, id, 5, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        "network" -> system(context, id, 6, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        else -> system(context, id, 7, Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    }

    /** Kullanıcının seçtiği kısayol. Arama yapılmaz, yalnızca numara çevirici açılır (izin gerekmez). */
    fun shortcutIntent(context: Context, type: String, value: String): List<Intent> = when (type) {
        "app" -> listOfNotNull(context.packageManager.getLaunchIntentForPackage(value))
        "call" -> listOf(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(value)}")))
        "sms" -> listOf(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(value)}")))
        "web" -> listOf(Intent(Intent.ACTION_VIEW, Uri.parse(if (value.startsWith("http")) value else "https://$value")))
        "map" -> listOf(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(value)}")))
        "timer" -> listOf(Intent(AlarmClock.ACTION_SHOW_TIMERS), Intent(AlarmClock.ACTION_SHOW_ALARMS))
        "stopwatch" -> listOf(Intent("android.intent.action.SHOW_STOPWATCH"), Intent(AlarmClock.ACTION_SHOW_ALARMS))
        "alarm" -> listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        else -> emptyList()
    }

    fun shortcut(context: Context, id: Int, type: String, value: String): PendingIntent =
        system(context, id, 8 + type.hashCode(), *shortcutIntent(context, type, value).toTypedArray())
}
