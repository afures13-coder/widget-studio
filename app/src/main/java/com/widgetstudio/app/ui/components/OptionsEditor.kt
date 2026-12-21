package com.widgetstudio.app.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.data.NoteEntity
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WS
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val ZONES = listOf(
    "Europe/Istanbul", "Europe/London", "Europe/Berlin", "Europe/Paris", "Europe/Moscow", "Europe/Athens", "Europe/Amsterdam", "Asia/Baku",
    "Asia/Dubai", "Asia/Tokyo", "Asia/Shanghai", "Asia/Singapore", "America/New_York", "America/Los_Angeles", "America/Chicago", "Australia/Sydney",
)

private val clockKinds = setOf(WidgetKind.FLIP, WidgetKind.DIGITAL, WidgetKind.ANALOG)

/** Her widget örneği için bağımsız kişiselleştirme. Yalnızca o tasarımın gerçekten kullandığı ayarlar gösterilir. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsEditor(design: WidgetDesign, options: WidgetOptions, vm: MainViewModel, onChange: (WidgetOptions) -> Unit) {
    val k = design.kind
    val l = design.layout
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (k in clockKinds || l in setOf("p_clock", "studio")) {
            SectionCard("Saat") {
                ChoiceRow("Saat biçimi", listOf<Pair<Boolean?, String>>(null to "Sistem", true to "24 saat", false to "12 saat"), options.use24h) { onChange(options.copy(use24h = it)) }
                if (k == WidgetKind.DIGITAL || k == WidgetKind.ANALOG) SwitchRow("Saniyeyi göster", options.showSeconds, if (k == WidgetKind.ANALOG) "Android 12+ saniye ibresi; pil tüketimini biraz artırır" else null) { onChange(options.copy(showSeconds = it)) }
                if (k != WidgetKind.ANALOG || l == "analog_side") SwitchRow("Tarihi göster", options.showDate) { onChange(options.copy(showDate = it)) }
                if (k == WidgetKind.FLIP || l in setOf("digital_center", "digital_left", "analog_side")) SwitchRow("Hava durumunu göster", options.showWeather) { onChange(options.copy(showWeather = it)) }
                if (k == WidgetKind.FLIP || l in setOf("digital_center", "analog_side")) SwitchRow("Sonraki alarmı göster", options.showAlarm) { onChange(options.copy(showAlarm = it)) }
                ChoiceRow("Saat dilimi", listOf<Pair<String?, String>>(null to "Cihaz") + ZONES.map { it to it.substringAfter('/').replace('_', ' ') }, options.timeZone) { onChange(options.copy(timeZone = it)) }
                if (l == "digital_dual" || l == "world_clock") {
                    Text("Ek şehirler", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ZONES.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { z ->
                                val on = z in options.zones
                                androidx.compose.material3.FilterChip(on, { onChange(options.copy(zones = if (on) options.zones - z else options.zones + z)) }, { Text(z.substringAfter('/').replace('_', ' ')) })
                            }
                        }
                    }
                }
            }
        }
        if (k == WidgetKind.FLIP || k == WidgetKind.WEATHER || (k == WidgetKind.DIGITAL && l in setOf("digital_center", "digital_left", "digital_terminal", "digital_info")) || l == "analog_side") {
            SectionCard("Sıcaklık birimi") {
                ChoiceRow(null, listOf<Pair<String?, String>>(null to "Uygulama ayarı", "C" to "Celsius", "F" to "Fahrenheit"), options.tempUnit) { onChange(options.copy(tempUnit = it)) }
            }
        }
        if (k != WidgetKind.STUDIO) SectionCard("Görünüm") {
            ColorRow("Vurgu rengi", WS.accents, options.accent) { onChange(options.copy(accent = it)) }
            ColorRow(if (k == WidgetKind.FLIP) "Rakam rengi" else "Metin rengi", listOf("#FFFFFF", "#C9CCD3", "#FFE9C4", "#000000", "#4D8DFF", "#2DE1C2", "#FFC24D"), options.textColor) { onChange(options.copy(textColor = it)) }
            if (k in setOf(WidgetKind.DIGITAL, WidgetKind.WEATHER, WidgetKind.CALENDAR, WidgetKind.SYSTEM, WidgetKind.TOOL, WidgetKind.MUSIC))
                ChoiceRow("Yazı tipi", listOf<Pair<String?, String>>(null to "Tasarımın", "sans" to "Sans", "light" to "İnce", "thin" to "Çok ince", "condensed" to "Dar", "black" to "Kalın", "mono" to "Mono", "serif" to "Serif"), options.font) { onChange(options.copy(font = it)) }
            Text("Arka plan saydamlığı: %${((options.bgOpacity ?: design.style.opacity) * 100).toInt()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(options.bgOpacity ?: design.style.opacity, { onChange(options.copy(bgOpacity = (it * 20).toInt() / 20f)) }, valueRange = 0f..1f)
        }

        // ---- Türe özgü içerik ----
        when {
            k == WidgetKind.PHOTO -> PhotoOptions(options, vm, onChange, multi = true, captions = l in setOf("p_polaroid", "p_favorite", "p_glass"))
            k == WidgetKind.NOTE -> NotePicker(options, vm, design, onChange)
            k == WidgetKind.STUDIO -> StudioPicker(options, vm, onChange)
            l in setOf("t_countdown", "t_countup", "t_event") -> DateOptions(options, onChange, l)
            l == "t_counter" || l == "t_segment_counter" || l == "t_goal" -> SectionCard(if (l == "t_goal") "Günlük hedef" else "Sayaç") {
                OutlinedTextField(options.targetLabel, { onChange(options.copy(targetLabel = it.take(30))) }, label = { Text("Etiket") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (l == "t_goal") {
                    Text("Hedef: ${options.goal}")
                    Slider(options.goal.toFloat(), { onChange(options.copy(goal = it.toInt().coerceAtLeast(1))) }, valueRange = 1f..30f, steps = 28)
                }
                OutlinedButton({ onChange(options.copy(counter = 0)) }) { Text("Sayacı sıfırla (${options.counter})") }
            }
            l == "t_qr" -> SectionCard("QR kod içeriği") {
                OutlinedTextField(options.qrText, { onChange(options.copy(qrText = it.take(600))) }, label = { Text("Metin, bağlantı veya Wi-Fi bilgisi") }, modifier = Modifier.fillMaxWidth())
                Text("QR kod cihazda üretilir; içerik hiçbir yere gönderilmez.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            l == "t_rss" -> RssOptions(options, vm, onChange)
            l == "t_currency" -> SectionCard("Döviz") {
                ChoiceRow("Baz para birimi", listOf("USD", "EUR", "GBP", "TRY", "CHF", "JPY").map { it to it }, options.currencyBase) { onChange(options.copy(currencyBase = it)) }
                Text("Gösterilecekler", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("TRY", "EUR", "USD", "GBP", "CHF", "JPY").filter { it != options.currencyBase }.forEach { c ->
                        val on = c in options.currencyTargets
                        androidx.compose.material3.FilterChip(on, { onChange(options.copy(currencyTargets = if (on) options.currencyTargets - c else options.currencyTargets + c)) }, { Text(c) })
                    }
                }
                Text("Veri: Avrupa Merkez Bankası günlük referans kurları. Gerçek zamanlı değildir; widget kur tarihini gösterir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            l == "t_shortcut" -> ShortcutOptions(options, onChange)
            l == "t_pomodoro" -> SectionCard("Pomodoro") {
                Text("Süre: ${options.pomodoroMinutes} dk")
                Slider(options.pomodoroMinutes.toFloat(), { onChange(options.copy(pomodoroMinutes = it.toInt())) }, valueRange = 5f..60f, steps = 10)
            }
        }
    }
}

@Composable
fun PhotoOptions(options: WidgetOptions, vm: MainViewModel, onChange: (WidgetOptions) -> Unit, multi: Boolean, captions: Boolean) {
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val paths = uris.mapNotNull { vm.importPhoto(it) }
            if (paths.isNotEmpty()) onChange(options.copy(photos = paths, photoIndex = 0))
        }
    }
    SectionCard("Fotoğraflar") {
        Text("${options.photos.size} fotoğraf seçili. Fotoğraflar yalnızca bu cihazda, uygulamanın özel klasöründe saklanır.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(if (multi) "Fotoğraf seç (en fazla 8)" else "Fotoğraf seç") }
            if (options.photos.isNotEmpty()) TextButton({ onChange(options.copy(photos = emptyList())) }) { Text("Temizle") }
        }
        if (captions) OutlinedTextField(options.targetLabel, { onChange(options.copy(targetLabel = it.take(30))) }, label = { Text("Alt yazı (isteğe bağlı)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun NotePicker(options: WidgetOptions, vm: MainViewModel, design: WidgetDesign, onChange: (WidgetOptions) -> Unit) {
    val notes by vm.notes.collectAsState()
    var newTitle by remember { mutableStateOf("") }
    val type = when (design.layout) { "n_shopping" -> "shopping"; "n_todo" -> "todo"; else -> "note" }
    SectionCard("Gösterilecek not") {
        if (notes.isEmpty()) Text("Henüz not yok. Aşağıdan oluşturabilirsiniz.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        notes.forEach { n ->
            androidx.compose.material3.FilterChip(options.noteId == n.id, { onChange(options.copy(noteId = n.id)) }, { Text("${n.title.ifBlank { "Başlıksız" }} · ${typeName(n.type)}") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newTitle, { newTitle = it }, label = { Text("Yeni not başlığı") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedButton({
                val body = if (type == "note") "" else "[ ] "
                vm.saveNote(NoteEntity(title = newTitle.ifBlank { typeName(type) }, body = body, type = type)) { id -> onChange(options.copy(noteId = id)) }
                newTitle = ""
            }) { Text("Oluştur") }
        }
        Text("Not içeriğini Ayarlar › Notlar bölümünden veya widget'a dokunarak düzenleyebilirsiniz. Listelerde satır başına “[ ]” veya “[x]” yazın.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun typeName(t: String) = when (t) { "shopping" -> "Alışveriş"; "todo" -> "Yapılacaklar"; else -> "Not" }

@Composable
private fun StudioPicker(options: WidgetOptions, vm: MainViewModel, onChange: (WidgetOptions) -> Unit) {
    val list by vm.studio.collectAsState()
    SectionCard("Stüdyo tasarımı") {
        if (list.isEmpty()) Text("Önce Tasarım Stüdyosu sekmesinde bir tasarım oluşturun.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        list.forEach { s -> androidx.compose.material3.FilterChip(options.studioId == s.id, { onChange(options.copy(studioId = s.id)) }, { Text(s.name) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateOptions(options: WidgetOptions, onChange: (WidgetOptions) -> Unit, layout: String) {
    var show by remember { mutableStateOf(false) }
    SectionCard(if (layout == "t_countup") "Başlangıç tarihi" else "Hedef tarih") {
        OutlinedTextField(options.targetLabel, { onChange(options.copy(targetLabel = it.take(30))) }, label = { Text("Etiket (ör. Tatil, Doğum günü)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedButton({ show = true }) { Text(options.targetDate?.let { SimpleDateFormat("d MMMM yyyy", Locale("tr")).format(Date(it)) } ?: "Tarih seç") }
    }
    if (show) {
        val st = rememberDatePickerState(initialSelectedDateMillis = options.targetDate ?: System.currentTimeMillis())
        DatePickerDialog(onDismissRequest = { show = false }, confirmButton = {
            TextButton({ st.selectedDateMillis?.let { onChange(options.copy(targetDate = it)) }; show = false }) { Text("Tamam") }
        }, dismissButton = { TextButton({ show = false }) { Text("İptal") } }) { DatePicker(st) }
    }
}

@Composable
private fun ShortcutOptions(options: WidgetOptions, onChange: (WidgetOptions) -> Unit) {
    val context = LocalContext.current
    var showApps by remember { mutableStateOf(false) }
    SectionCard("Kısayol") {
        ChoiceRow("Tür", listOf("app" to "Uygulama", "call" to "Telefon", "sms" to "Mesaj", "web" to "Web sitesi", "map" to "Harita", "timer" to "Zamanlayıcı", "stopwatch" to "Kronometre", "alarm" to "Alarmlar"), options.shortcutType) {
            onChange(options.copy(shortcutType = it, shortcutValue = "", shortcutLabel = ""))
        }
        when (options.shortcutType) {
            "app" -> OutlinedButton({ showApps = true }) { Text(if (options.shortcutValue.isBlank()) "Uygulama seç" else options.shortcutLabel) }
            "call", "sms" -> OutlinedTextField(options.shortcutValue, { onChange(options.copy(shortcutValue = it.filter { c -> c.isDigit() || c == '+' })) }, label = { Text("Telefon numarası") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            "web" -> OutlinedTextField(options.shortcutValue, { onChange(options.copy(shortcutValue = it.trim())) }, label = { Text("Adres (ör. https://…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            "map" -> OutlinedTextField(options.shortcutValue, { onChange(options.copy(shortcutValue = it)) }, label = { Text("Yer veya adres") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        if (options.shortcutType in setOf("call", "sms", "web", "map", "timer", "stopwatch", "alarm"))
            OutlinedTextField(options.shortcutLabel, { onChange(options.copy(shortcutLabel = it.take(20))) }, label = { Text("Etiket") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (options.shortcutType == "call") Text("Güvenlik için arama doğrudan başlatılmaz; numara çevirici açılır.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (options.shortcutType == "stopwatch") Text("Saat uygulamanız kronometre kısayolunu desteklemiyorsa Saat uygulaması açılır.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (showApps) {
        val pm = context.packageManager
        val apps = remember {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
        }
        AlertDialog(onDismissRequest = { showApps = false }, confirmButton = { TextButton({ showApps = false }) { Text("Kapat") } }, title = { Text("Uygulama seç") }, text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(apps) { (pkg, label) ->
                    ListItem(headlineContent = { Text(label) }, modifier = Modifier.fillMaxWidth().clickable { onChange(options.copy(shortcutValue = pkg, shortcutLabel = label)); showApps = false })
                }
            }
        })
    }
}


@Composable
private fun RssOptions(options: WidgetOptions, vm: MainViewModel, onChange: (WidgetOptions) -> Unit) {
    val mine by vm.rssList.collectAsState()
    var showDir by remember { mutableStateOf(false) }
    SectionCard("Haber kaynağı") {
        androidx.compose.material3.FilterChip(options.rssUrl == com.widgetstudio.app.data.FeedRepository.LIST_ALL,
            { onChange(options.copy(rssUrl = com.widgetstudio.app.data.FeedRepository.LIST_ALL)) }, { Text("Tüm listem (${mine.size} kaynak, karışık)") })
        mine.forEach { f -> androidx.compose.material3.FilterChip(options.rssUrl == f.url, { onChange(options.copy(rssUrl = f.url)) }, { Text(f.name) }) }
        OutlinedButton({ showDir = !showDir }) { Text(if (showDir) "Rehberi gizle" else "Rehberden kaynak seç (${vm.rssDirectory.size})") }
        if (showDir) vm.rssDirectory.groupBy { it.category }.forEach { (cat, list) ->
            Text(cat, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            list.forEach { f ->
                ListItem(headlineContent = { Text(f.name) }, supportingContent = { Text(android.net.Uri.parse(f.url).host ?: "") },
                    modifier = Modifier.fillMaxWidth().clickable { vm.addFeed(f); onChange(options.copy(rssUrl = f.url)); showDir = false })
            }
        }
        OutlinedTextField(if (options.rssUrl.startsWith("https://")) options.rssUrl else "", { onChange(options.copy(rssUrl = it.trim())) },
            label = { Text("veya https:// akış adresi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Widget'taki başlıklara dokununca haber tarayıcıda açılır. Daha fazla kaynak: Ayarlar › RSS kaynakları.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
