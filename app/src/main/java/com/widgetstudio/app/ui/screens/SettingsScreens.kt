package com.widgetstudio.app.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.widgetstudio.app.BuildConfig
import com.widgetstudio.app.catalog.RemoteState
import com.widgetstudio.app.data.AppTheme
import com.widgetstudio.app.data.DeviceData
import com.widgetstudio.app.data.GeoResult
import com.widgetstudio.app.data.MediaHub
import com.widgetstudio.app.data.NoteEntity
import com.widgetstudio.app.data.SpecialDayEntity
import com.widgetstudio.app.data.Units
import com.widgetstudio.app.data.WeatherCodes
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WS
import com.widgetstudio.app.ui.components.ChoiceRow
import com.widgetstudio.app.ui.components.Pill
import com.widgetstudio.app.ui.components.SectionCard
import com.widgetstudio.app.ui.components.SwitchRow
import com.widgetstudio.app.ui.components.WidgetPreview
import com.widgetstudio.app.ui.components.typeName
import com.widgetstudio.app.widget.WidgetUpdater
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Bar(title: String, back: () -> Unit) = TopAppBar(
    title = { Text(title) }, navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
)

@Composable
private fun NavRow(title: String, sub: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
fun SettingsScreen(vm: MainViewModel, go: (String) -> Unit) {
    val s by vm.settings.collectAsState()
    val context = LocalContext.current
    var calGranted by remember { mutableStateOf(DeviceData.hasCalendarPermission(context)) }
    val calPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { calGranted = it; WidgetUpdater.updateAll(context) }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.updateSettings { it.setUseLocation(ok) }
        if (ok) vm.refreshWeather(true) else Toast.makeText(context, "Konum izni verilmedi; seçili şehir kullanılacak", Toast.LENGTH_SHORT).show()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Ayarlar", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 8.dp))
        SectionCard("Tema") {
            ChoiceRow(null, AppTheme.entries.map { it to it.title }, s.theme) { t -> vm.updateSettings { it.setTheme(t) } }
        }
        SectionCard("Saat ve birimler") {
            ChoiceRow("Varsayılan saat biçimi", listOf<Pair<Boolean?, String>>(null to "Sistem", true to "24 saat", false to "12 saat"), s.use24h) { v -> vm.updateSettings { it.setUse24h(v) } }
            ChoiceRow("Sıcaklık", listOf("C" to "Celsius (°C)", "F" to "Fahrenheit (°F)"), s.tempUnit) { v -> vm.updateSettings { it.setTempUnit(v) } }
        }
        SectionCard("Hava durumu") {
            NavRow("Şehir", if (s.useLocation) "Cihaz konumu" else s.cityName) { go("weather") }
            SwitchRow("Konumumu kullan", s.useLocation, "İsteğe bağlı · yaklaşık konum") { on ->
                if (on) locPerm.launch(Manifest.permission.ACCESS_COARSE_LOCATION) else vm.updateSettings { it.setUseLocation(false) }
            }
            ChoiceRow("Yenileme sıklığı", listOf(30 to "30 dk", 60 to "1 saat", 120 to "2 saat", 180 to "3 saat"), s.weatherIntervalMin) { v -> vm.updateSettings { it.setWeatherInterval(v) } }
            Text("Veri kaynağı: Open-Meteo (anahtarsız, HTTPS). İnternet yoksa son veri “x sa önce” etiketiyle gösterilir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard("İzinler ve erişim") {
            SwitchRow("Takvim etkinlikleri", calGranted, "Ajanda ve etkinlik widget'ları için") { on ->
                if (on && !calGranted) calPerm.launch(Manifest.permission.READ_CALENDAR)
                else if (!on && calGranted) context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}")))
            }
            SwitchRow("Müzik kontrolü (bildirim erişimi)", MediaHub.hasAccess(context), "Çalan şarkı bilgisi ve oynat/duraklat için gereklidir") {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        SectionCard("İçerik") {
            NavRow("RSS kaynakları", "Hazır rehberden haber kaynağı seç") { go("rss") }
            NavRow("Notlar ve listeler") { go("notes") }
            NavRow("Özel günler", "Doğum günleri, yıldönümleri") { go("specialdays") }
            NavRow("Ana ekrandaki widget'larım") { go("instances") }
            NavRow("Koleksiyon marketi", "Paketleri yönet") { go("market") }
        }
        SectionCard("Tanılama") {
            var crash by remember { mutableStateOf(com.widgetstudio.app.widget.Diagnostics.lastCrash(context)) }
            var errs by remember { mutableStateOf(com.widgetstudio.app.widget.Diagnostics.widgetErrors(context)) }
            Text(if (crash.isBlank() && errs.isBlank()) "Kayıtlı hata yok." else "Hata kaydı var. “Kopyala” ile alıp geliştiriciye iletebilirsiniz.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (crash.isNotBlank()) Text("Son çökme:\n" + crash.take(600), style = MaterialTheme.typography.bodySmall)
            if (errs.isNotBlank()) Text("Widget hataları:\n" + errs.takeLast(600), style = MaterialTheme.typography.bodySmall)
            if (crash.isNotBlank() || errs.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Widget Studio hata kaydı", "Android ${android.os.Build.VERSION.RELEASE} ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n\n$crash\n\n$errs"))
                    Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
                }) { Text("Kopyala") }
                OutlinedButton({ com.widgetstudio.app.widget.Diagnostics.clear(context); crash = ""; errs = "" }) { Text("Temizle") }
            }
        }
        SectionCard("Hakkında") {
            NavRow("Gizlilik politikası") { go("privacy") }
            Text("Widget Studio ${BuildConfig.VERSION_NAME} · motor v${BuildConfig.ENGINE_VERSION}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton({ vm.refreshWeather(false); WidgetUpdater.updateAll(context); Toast.makeText(context, "Widget'lar yenileniyor", Toast.LENGTH_SHORT).show() }) { Text("Tüm widget'ları şimdi yenile") }
        }
    }
}

@Composable
fun WeatherScreen(vm: MainViewModel, back: () -> Unit) {
    val w by vm.weather.collectAsState()
    val err by vm.weatherError.collectAsState()
    val s by vm.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<GeoResult>>(emptyList()) }
    var searchErr by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refreshWeather(false) }
    Column(Modifier.fillMaxSize()) {
        Bar("Hava durumu", back)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            w?.let { cur ->
                item {
                    com.widgetstudio.app.ui.components.AnimatedWeather(cur.code, cur.isDay, height = 300.dp) {
                        Column(Modifier.padding(20.dp)) {
                            Text(cur.city, style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold)
                            Text(WeatherCodes.describe(cur.code), color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f))
                            Text(Units.temp(cur.temp, s.tempUnit), style = MaterialTheme.typography.displayLarge, color = androidx.compose.ui.graphics.Color.White)
                        }
                        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            cur.daily.take(5).forEachIndexed { i, d ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (i == 0) "Bugün" else runCatching { SimpleDateFormat("EEE", Locale("tr")).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(d.date)!!) }.getOrDefault(""),
                                        color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                    Text("${Units.temp(d.max, s.tempUnit)} / ${Units.temp(d.min, s.tempUnit)}", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            item {
                SectionCard {
                    val cur = w
                    if (cur == null) Text("Henüz veri yok. İnternet bağlantısını kontrol edin.")
                    else {
                        Text(cur.city, style = MaterialTheme.typography.titleLarge)
                        Text("${Units.temp(cur.temp, s.tempUnit)}  ${WeatherCodes.describe(cur.code)}", style = MaterialTheme.typography.headlineMedium)
                        Text("Hissedilen ${Units.temp(cur.feels, s.tempUnit)} · Nem %${cur.humidity} · Rüzgâr ${Math.round(cur.windSpeed)} km/s", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Güncellendi: " + SimpleDateFormat("d MMM HH:mm", Locale("tr")).format(Date(cur.fetchedAt)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    OutlinedButton({ vm.refreshWeather(true) }) { Text("Şimdi yenile") }
                }
            }
            item {
                SectionCard("Şehir seç") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(q, { q = it }, label = { Text("Şehir adı") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button({ scope.launch {
                            searchErr = null
                            vm.searchCity(q).onSuccess { results = it; if (it.isEmpty()) searchErr = "Sonuç bulunamadı" }.onFailure { searchErr = "Arama başarısız: internet bağlantısı yok" }
                        } }, enabled = q.length >= 2) { Text("Ara") }
                    }
                    searchErr?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    results.forEach { r ->
                        ListItem(headlineContent = { Text(r.name) }, supportingContent = { Text(listOf(r.admin, r.country).filter { it.isNotBlank() }.joinToString(", ")) },
                            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                            modifier = Modifier.clickable { vm.setCity(r.name, r.lat, r.lon); results = emptyList(); q = "" })
                    }
                }
            }
        }
    }
}

@Composable
fun MarketplaceScreen(vm: MainViewModel, back: () -> Unit) {
    val packs by vm.packs.collectAsState()
    var remote by remember { mutableStateOf<RemoteState?>(null) }
    LaunchedEffect(Unit) { remote = vm.remoteIndex() }
    var confirm by remember { mutableStateOf<com.widgetstudio.app.catalog.PackEntry?>(null) }
    Column(Modifier.fillMaxSize()) {
        Bar("Koleksiyon Marketi", back)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Uygulamayla gelen koleksiyonlar", style = MaterialTheme.typography.titleMedium)
                Text("Bu paketler APK'nın içinde yerel olarak bulunur; “Yükle” paketi kataloğa ekler, internet gerekmez.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(packs, key = { it.pack.id }) { e ->
                val first = e.pack.designs.firstOrNull { vm.findDesign(it.id) != null }
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.pack.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                            Text("${e.supportedDesigns} tasarım · v${e.pack.version} · ${if (e.source == "bundled") "Yerel" else "İndirildi"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (e.installed) Pill("Yüklü", WS.Teal) else Pill("Yüklü değil", WS.Grey)
                    }
                    Text(e.pack.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (first != null) WidgetPreview(first, maxHeightDp = 140)
                    if (e.installed) OutlinedButton({ confirm = e }) { Text("Kaldır") } else Button({ vm.install(e) }) { Text("Yükle") }
                }
            }
            item {
                SectionCard("Çevrimiçi paketler") {
                    when (val r = remote) {
                        null -> Text("Kontrol ediliyor…")
                        RemoteState.NotConfigured -> {
                            Pill("Henüz aktif değil", WS.Amber)
                            Text("İnternetten yeni tasarım paketi indirme altyapısı hazır (paket dizini, SHA-256 doğrulama, motor sürüm kontrolü) ancak bu sürümde bir paket sunucusu yapılandırılmadı. Bu yüzden indirme veya satın alma seçeneği gösterilmiyor.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        is RemoteState.Error -> Text("Paket sunucusuna ulaşılamadı: ${r.message}", color = MaterialTheme.colorScheme.error)
                        is RemoteState.Available -> r.packs.forEach { Text("${it.name} (v${it.version})") }
                    }
                }
            }
        }
    }
    confirm?.let { e ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("${e.pack.name} kaldırılsın mı?") },
            text = { Text("Tasarımlar katalogdan gizlenir. Ana ekrandaki mevcut widget'lar çalışmaya devam eder; paketi istediğiniz zaman tekrar yükleyebilirsiniz.") },
            confirmButton = { TextButton({ vm.uninstall(e); confirm = null }) { Text("Kaldır") } }, dismissButton = { TextButton({ confirm = null }) { Text("Vazgeç") } })
    }
}

@Composable
fun NotesScreen(vm: MainViewModel, go: (String) -> Unit, back: () -> Unit) {
    val notes by vm.notes.collectAsState()
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { Bar("Notlar ve listeler", back) },
        floatingActionButton = { FloatingActionButton({ go("note/0") }) { Icon(Icons.Default.Add, "Yeni not") } }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (notes.isEmpty()) item { Text("Henüz not yok.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(notes, key = { it.id }) { n ->
                SectionCard(modifier = Modifier.clickable { go("note/${n.id}") }) {
                    Row { Text(n.title.ifBlank { "Başlıksız" }, Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Pill(typeName(n.type)) }
                    Text(n.body.take(120), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                }
            }
        }
    }
}

@Composable
fun NoteEditorScreen(vm: MainViewModel, id: Long, back: () -> Unit) {
    var note by remember { mutableStateOf<NoteEntity?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    LaunchedEffect(id) { note = if (id > 0) vm.note(id) ?: NoteEntity(title = "", body = "") else NoteEntity(title = "", body = "") }
    val n = note ?: return
    Column(Modifier.fillMaxSize()) {
        Bar(if (id > 0) "Notu düzenle" else "Yeni not", back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChoiceRow("Tür", listOf("note" to "Not", "todo" to "Yapılacaklar", "shopping" to "Alışveriş"), n.type) { note = n.copy(type = it) }
            OutlinedTextField(n.title, { note = n.copy(title = it.take(60)) }, label = { Text("Başlık") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (n.type != "note") {
                Text("Maddeler (dokunarak işaretle)", style = MaterialTheme.typography.labelLarge)
                n.body.lines().filter { it.isNotBlank() }.forEachIndexed { i, line ->
                    val checked = line.startsWith("[x]", true)
                    val text = line.removePrefix("[x]").removePrefix("[X]").removePrefix("[ ]").trim()
                    SwitchRow(text.ifBlank { "(boş madde)" }, checked) { on ->
                        val lines = n.body.lines().filter { it.isNotBlank() }.toMutableList()
                        lines[i] = (if (on) "[x] " else "[ ] ") + text
                        note = n.copy(body = lines.joinToString("\n"))
                    }
                }
            }
            OutlinedTextField(n.body, { note = n.copy(body = it) }, label = { Text(if (n.type == "note") "Not" else "Her satır bir madde ([ ] / [x])") }, minLines = 6, modifier = Modifier.fillMaxWidth())
            ChoiceRow("Kâğıt rengi", listOf("#FFE28A" to "Sarı", "#FFB3C7" to "Pembe", "#B8F2C9" to "Yeşil", "#B8D8FF" to "Mavi", "#E3D1FF" to "Lila"), n.color) { note = n.copy(color = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ vm.saveNote(n) { back() } }, Modifier.weight(1f)) { Text("Kaydet") }
                if (id > 0) OutlinedButton({ askDelete = true }) { Text("Sil") }
            }
        }
    }
    if (askDelete) AlertDialog(onDismissRequest = { askDelete = false }, title = { Text("Not silinsin mi?") },
        confirmButton = { TextButton({ vm.deleteNote(id); askDelete = false; back() }) { Text("Sil") } }, dismissButton = { TextButton({ askDelete = false }) { Text("Vazgeç") } })
}

@Composable
fun SpecialDaysScreen(vm: MainViewModel, back: () -> Unit) {
    val days by vm.specialDays.collectAsState()
    var title by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("birthday") }
    Column(Modifier.fillMaxSize()) {
        Bar("Özel günler", back)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SectionCard("Yeni özel gün") {
                    OutlinedTextField(title, { title = it.take(40) }, label = { Text("Ad (ör. Annemin doğum günü)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, label = { Text("Gün") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(month, { month = it.filter(Char::isDigit).take(2) }, label = { Text("Ay") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text("Yıl (ops.)") }, singleLine = true, modifier = Modifier.weight(1.3f))
                    }
                    ChoiceRow("Tür", listOf("birthday" to "Doğum günü", "anniversary" to "Yıldönümü", "other" to "Diğer"), type) { type = it }
                    val d = day.toIntOrNull(); val m = month.toIntOrNull()
                    val valid = title.isNotBlank() && d != null && m != null && m in 1..12 && d in 1..31
                    Button({ vm.saveSpecialDay(SpecialDayEntity(title = title, month = m!!, day = d!!, year = year.toIntOrNull(), type = type)); title = ""; day = ""; month = ""; year = "" }, enabled = valid) { Text("Ekle") }
                }
            }
            items(days, key = { it.id }) { s ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, fontWeight = FontWeight.SemiBold)
                            Text("${s.day}.${s.month}${s.year?.let { ".$it" } ?: ""}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({ vm.deleteSpecialDay(s.id) }) { Icon(Icons.Outlined.Delete, "Sil") }
                    }
                }
            }
        }
    }
}

@Composable
fun InstancesScreen(vm: MainViewModel, go: (String) -> Unit, back: () -> Unit) {
    val list by vm.instances.collectAsState()
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Bar("Ana ekrandaki widget'larım", back)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (list.isEmpty()) item { Text("Ana ekranda henüz Widget Studio widget'ı yok.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(list, key = { it.appWidgetId }) { inst ->
                val d = vm.findDesign(inst.designId)
                val opts = WidgetUpdater.decodeOptions(inst.optionsJson)
                SectionCard {
                    Text(d?.name ?: inst.designId, fontWeight = FontWeight.SemiBold)
                    Text("Widget #${inst.appWidgetId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d != null) WidgetPreview(d, opts, d.defaultSize, maxHeightDp = 140)
                    OutlinedButton({
                        context.startActivity(Intent(context, com.widgetstudio.app.widget.WidgetConfigActivity::class.java)
                            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, inst.appWidgetId)
                            .putExtra(com.widgetstudio.app.widget.WidgetConfigActivity.EXTRA_RECONFIGURE, true))
                    }) { Text("Ayarları düzenle") }
                }
            }
        }
    }
}

@Composable
fun PrivacyScreen(back: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Bar("Gizlilik politikası", back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "Toplanan veri" to "Widget Studio hesap, reklam kimliği veya analiz SDK'sı kullanmaz. Ayarlarınız, notlarınız, özel günleriniz ve tasarımlarınız yalnızca cihazınızda (Room/DataStore) saklanır.",
                "Fotoğraflar" to "Android Fotoğraf Seçici ile seçtiğiniz görseller uygulamanın özel klasörüne kopyalanır ve hiçbir sunucuya gönderilmez.",
                "Konum" to "Konum izni isteğe bağlıdır. Verilirse yalnızca yaklaşık koordinatlar hava durumu sorgusu için Open-Meteo'ya gönderilir.",
                "Ağ bağlantıları" to "Yalnızca HTTPS kullanılır: Open-Meteo (hava, hava kalitesi, şehir arama), Frankfurter/ECB (döviz widget'ı eklediyseniz) ve sizin girdiğiniz RSS adresi.",
                "Takvim" to "Takvim izni isteğe bağlıdır; etkinlikler yalnızca widget'ta göstermek için cihazda okunur.",
                "Müzik" to "Bildirim erişimi yalnızca medya oturumlarını (çalan parça, oynat/duraklat) okumak için kullanılır; bildirim içerikleri okunmaz veya saklanmaz.",
                "Kayıtlar" to "Uygulama hassas bilgileri günlüğe (log) yazmaz.",
            ).forEach { (t, b) -> SectionCard(t) { Text(b, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        }
    }
}
