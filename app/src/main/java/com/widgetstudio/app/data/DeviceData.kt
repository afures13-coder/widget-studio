package com.widgetstudio.app.data

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BatteryInfo(val level: Int, val charging: Boolean, val plug: String, val tempC: Double, val health: String, val voltage: Int)
data class MemoryInfo(val totalMb: Long, val availMb: Long) { val usedPct get() = if (totalMb == 0L) 0 else ((totalMb - availMb) * 100 / totalMb).toInt() }
data class StorageInfo(val totalGb: Double, val freeGb: Double) { val usedPct get() = if (totalGb == 0.0) 0 else ((totalGb - freeGb) * 100 / totalGb).toInt() }
data class NetworkInfo(val connected: Boolean, val wifi: Boolean, val cellular: Boolean, val validated: Boolean)
data class CalendarEvent(val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int)

object DeviceData {
    fun battery(context: Context): BatteryInfo {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.let { it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: -1
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plug = when (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> "Adaptör"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Kablosuz"
            else -> ""
        }
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "İyi"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Aşırı ısınma"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Zayıf"
            BatteryManager.BATTERY_HEALTH_COLD -> "Soğuk"
            else -> "—"
        }
        return BatteryInfo(level, charging, plug, (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0, health, i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0)
    }

    fun memory(context: Context): MemoryInfo {
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return MemoryInfo(mi.totalMem / 1_048_576, mi.availMem / 1_048_576)
    }

    fun storage(): StorageInfo {
        val st = StatFs(Environment.getDataDirectory().path)
        return StorageInfo(st.totalBytes / 1e9, st.availableBytes / 1e9)
    }

    fun network(context: Context): NetworkInfo {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        return NetworkInfo(
            connected = caps != null,
            wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
        )
    }

    /** Bluetooth açık mı? Android 12+ için izin gerekmez (isEnabled), daha eskilerde BLUETOOTH (normal izin). */
    fun bluetoothOn(context: Context): Boolean? = runCatching {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled
    }.getOrNull()

    fun deviceName(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    fun androidVersion(): String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    fun uptimeText(): String {
        val m = SystemClock.elapsedRealtime() / 60000
        return if (m >= 1440) "${m / 1440} g ${(m % 1440) / 60} sa" else "${m / 60} sa ${m % 60} dk"
    }

    fun nextAlarm(context: Context, use24: Boolean): String? {
        val info = context.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
        val diff = info.triggerTime - System.currentTimeMillis()
        if (diff > 7L * 86_400_000) return null
        val pattern = if (diff > 86_400_000) (if (use24) "EEE HH:mm" else "EEE h:mm a") else (if (use24) "HH:mm" else "h:mm a")
        return SimpleDateFormat(pattern, Locale("tr")).format(Date(info.triggerTime))
    }

    fun hasCalendarPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Cihaz takviminden etkinlikler (izin verilmişse). */
    fun events(context: Context, days: Int = 7, limit: Int = 12): List<CalendarEvent> {
        if (!hasCalendarPermission(context)) return emptyList()
        val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
        val end = start + days * 86_400_000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, start); android.content.ContentUris.appendId(it, end)
        }.build()
        val proj = arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR)
        val out = mutableListOf<CalendarEvent>()
        runCatching {
            context.contentResolver.query(uri, proj, null, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext() && out.size < limit) {
                    out += CalendarEvent(c.getString(0) ?: "(Başlıksız)", c.getLong(1), c.getLong(2), c.getInt(3) == 1, c.getInt(4))
                }
            }
        }
        return out.filter { it.end >= System.currentTimeMillis() || it.allDay }
    }
}

/** Türkiye'nin sabit tarihli resmî tatilleri. Dini bayramlar her yıl değiştiği için bilinçli olarak dahil edilmedi. */
object TurkishHolidays {
    data class Holiday(val month: Int, val day: Int, val name: String)
    val fixed = listOf(
        Holiday(1, 1, "Yılbaşı"),
        Holiday(4, 23, "Ulusal Egemenlik ve Çocuk Bayramı"),
        Holiday(5, 1, "Emek ve Dayanışma Günü"),
        Holiday(5, 19, "Atatürk'ü Anma, Gençlik ve Spor Bayramı"),
        Holiday(7, 15, "Demokrasi ve Millî Birlik Günü"),
        Holiday(8, 30, "Zafer Bayramı"),
        Holiday(10, 29, "Cumhuriyet Bayramı"),
    )

    fun isHoliday(cal: Calendar) = fixed.any { it.month == cal.get(Calendar.MONTH) + 1 && it.day == cal.get(Calendar.DAY_OF_MONTH) }

    /** Bugünden itibaren sıradaki tatiller (gün farkı, ad). */
    fun upcoming(from: Calendar = Calendar.getInstance(), count: Int = 3): List<Pair<Int, Holiday>> {
        val today = from.clone() as Calendar
        today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0); today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0)
        return fixed.map { h ->
            val c = today.clone() as Calendar
            c.set(Calendar.MONTH, h.month - 1); c.set(Calendar.DAY_OF_MONTH, h.day)
            if (c.before(today)) c.add(Calendar.YEAR, 1)
            ((c.timeInMillis - today.timeInMillis) / 86_400_000L).toInt() to h
        }.sortedBy { it.first }.take(count)
    }
}

/** Uygulamaya özgü, özgün Türkçe motivasyon cümleleri ve halk atasözleri (kamu malı). */
object Quotes {
    val all = listOf(
        "Damlaya damlaya göl olur." to "Atasözü",
        "Sakla samanı, gelir zamanı." to "Atasözü",
        "Bugün attığın küçük adım, yarının büyük yolu." to "Widget Studio",
        "İşleyen demir ışıldar." to "Atasözü",
        "Başlamak, bitirmenin yarısıdır." to "Widget Studio",
        "Az olsun, öz olsun." to "Atasözü",
        "Acele işe şeytan karışır." to "Atasözü",
        "Odaklan, nefes al, bir sonraki adımı at." to "Widget Studio",
        "Bir elin nesi var, iki elin sesi var." to "Atasözü",
        "Sabırla koruk helva olur." to "Atasözü",
        "Mükemmeli bekleme; iyiyi bugün yap." to "Widget Studio",
        "Ayağını yorganına göre uzat." to "Atasözü",
        "Bilgi en iyi yol arkadaşıdır." to "Widget Studio",
        "Yavaş giden ama duran yok, yolu yarılar." to "Widget Studio",
        "Komşu komşunun külüne muhtaçtır." to "Atasözü",
        "Her gün biraz daha iyi." to "Widget Studio",
        "Ağaç yaşken eğilir." to "Atasözü",
        "Düşmek ayıp değil, kalkmamak ayıp." to "Atasözü",
        "Bugünün işini yarına bırakma." to "Atasözü",
        "Hedefini yaz, sonra ona yürü." to "Widget Studio",
        "Tatlı dil yılanı deliğinden çıkarır." to "Atasözü",
        "Emek olmadan yemek olmaz." to "Atasözü",
        "Küçük kazanımlar büyük alışkanlıklar kurar." to "Widget Studio",
        "Gülme komşuna, gelir başına." to "Atasözü",
    )
    fun ofDay(dayIndex: Long) = all[(dayIndex % all.size).toInt()]
    fun random(seed: Long) = all[((seed / 1_800_000L) % all.size).toInt()]
}
