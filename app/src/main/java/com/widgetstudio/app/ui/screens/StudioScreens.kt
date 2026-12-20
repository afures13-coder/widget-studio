package com.widgetstudio.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.studio.StudioBackground
import com.widgetstudio.app.studio.StudioDesign
import com.widgetstudio.app.studio.StudioElement
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WS
import com.widgetstudio.app.ui.components.ChoiceRow
import com.widgetstudio.app.ui.components.ColorRow
import com.widgetstudio.app.ui.components.ManualAddDialog
import com.widgetstudio.app.ui.components.SectionCard
import com.widgetstudio.app.ui.components.SwitchRow
import com.widgetstudio.app.ui.components.WidgetPreview
import com.widgetstudio.app.widget.WidgetPinner
import kotlinx.coroutines.launch

private const val STUDIO_DESIGN_ID = "studio_custom"

@Composable
fun StudioScreen(vm: MainViewModel, go: (String) -> Unit) {
    val list by vm.studio.collectAsState()
    var toDelete by remember { mutableStateOf<Long?>(null) }
    val studioDesign = remember { vm.findDesign(STUDIO_DESIGN_ID) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { go("studio/0") }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Yeni tasarım") }) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Tasarım Stüdyosu", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 8.dp))
                Text("Bileşenleri üst üste dizerek kendi widget'ını oluştur. Saat ve tarih bileşenleri ana ekranda sistem saatiyle canlı güncellenir.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Text("Şablondan başla", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf("clock" to "Saat", "minimal" to "Minimal", "dashboard" to "Panel", "blank" to "Boş").forEach { (k, t) ->
                        OutlinedButton({ go("studio/-${listOf("clock", "minimal", "dashboard", "blank").indexOf(k) + 1}") }) { Text(t) }
                    }
                }
            }
            if (list.isEmpty()) item { Text("Henüz kayıtlı tasarımın yok.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp)) }
            items(list, key = { it.id }) { e ->
                val d = remember(e.json) { StudioDesign.decode(e.json) }
                Surface(Modifier.fillMaxWidth().clickable { go("studio/${e.id}") }, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(12.dp)) {
                        if (studioDesign != null) WidgetPreview(studioDesign, WidgetOptions(studioId = e.id), "4x2", maxHeightDp = 160, studio = d)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            IconButton({ vm.duplicateStudio(e) }) { Icon(Icons.Outlined.ContentCopy, "Kopyala") }
                            IconButton({ toDelete = e.id }) { Icon(Icons.Outlined.Delete, "Sil") }
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { id ->
        AlertDialog(onDismissRequest = { toDelete = null }, title = { Text("Tasarım silinsin mi?") },
            text = { Text("Bu tasarımı kullanan ana ekran widget'ları “tasarım bulunamadı” gösterir.") },
            confirmButton = { TextButton({ vm.deleteStudio(id); toDelete = null }) { Text("Sil") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Vazgeç") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioEditorScreen(vm: MainViewModel, idArg: Long, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var id by remember { mutableStateOf(if (idArg > 0) idArg else 0L) }
    var d by remember { mutableStateOf<StudioDesign?>(null) }
    var manual by remember { mutableStateOf(false) }
    val studioDesign = remember { vm.findDesign(STUDIO_DESIGN_ID) }
    LaunchedEffect(idArg) {
        d = when {
            idArg > 0 -> vm.studioDesign(idArg) ?: StudioDesign.template("blank")
            else -> StudioDesign.template(listOf("clock", "minimal", "dashboard", "blank").getOrElse((-idArg - 1).toInt()) { "blank" })
        }
    }
    val design = d ?: return
    fun update(n: StudioDesign) { d = n }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.importPhoto(uri)?.let { p -> update(design.copy(background = design.background.copy(type = "photo", photo = p))) } }
    }
    var photoTarget by remember { mutableStateOf<Long?>(null) }
    val elemPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val t = photoTarget
        if (uri != null && t != null) scope.launch {
            vm.importPhoto(uri)?.let { p -> d = d?.let { cur -> cur.copy(elements = cur.elements.map { if (it.id == t) it.copy(text = p) else it }) } }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Stüdyo Düzenleyici") }, navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
            actions = {
                TextButton({ scope.launch { id = vm.saveStudio(id, design); Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show() } }) { Text("Kaydet") }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        // Canlı önizleme (sabit üst alan)
        Box(Modifier.padding(horizontal = 16.dp)) {
            if (studioDesign != null) WidgetPreview(studioDesign, WidgetOptions(studioId = id), "4x2", maxHeightDp = 200, studio = design)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(design.name, { update(design.copy(name = it.take(40))) }, label = { Text("Tasarım adı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            SectionCard("Arka plan") {
                val bg = design.background
                ChoiceRow(null, listOf("solid" to "Düz", "gradient" to "Gradyan", "glass" to "Cam", "photo" to "Fotoğraf", "none" to "Yok"), bg.type) {
                    if (it == "photo") bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    else update(design.copy(background = bg.copy(type = it)))
                }
                if (bg.type in setOf("solid", "gradient")) ColorRow("Renk 1", listOf("#000000", "#101114", "#17191E", "#0B1020", "#1F3A8A", "#3B2A6B", "#0F3D3A", "#4A1D2E", "#FFFFFF"), bg.color1, false) { update(design.copy(background = bg.copy(color1 = it!!))) }
                if (bg.type == "gradient") ColorRow("Renk 2", listOf("#3B2A6B", "#1F3A8A", "#4D8DFF", "#8B5CF6", "#2DE1C2", "#FFC24D", "#FF5C7A", "#000000"), bg.color2, false) { update(design.copy(background = bg.copy(color2 = it!!))) }
                Text("Saydamlık %${(bg.opacity * 100).toInt()}"); Slider(bg.opacity, { update(design.copy(background = bg.copy(opacity = it))) })
                Text("Köşe yuvarlaklığı ${bg.radius.toInt()} dp"); Slider(bg.radius, { update(design.copy(background = bg.copy(radius = it))) }, valueRange = 0f..40f)
                ColorRow("Kenarlık", listOf("#FFFFFF", "#4D8DFF", "#8B5CF6", "#2DE1C2", "#FFC24D", "#C9CCD3"), bg.borderColor) { update(design.copy(background = bg.copy(borderColor = it, borderWidth = if (it == null) 0f else maxOf(bg.borderWidth, 1.5f)))) }
                if (bg.borderColor != null) { Text("Kenarlık kalınlığı ${"%.1f".format(bg.borderWidth)} dp"); Slider(bg.borderWidth, { update(design.copy(background = bg.copy(borderWidth = it))) }, valueRange = 0.5f..6f) }
                SwitchRow("Gölge", bg.shadow) { update(design.copy(background = bg.copy(shadow = it))) }
            }
            SectionCard("Yerleşim") {
                ChoiceRow("Dikey hizalama", listOf("top" to "Üst", "center" to "Orta", "bottom" to "Alt"), design.verticalAlign) { update(design.copy(verticalAlign = it)) }
                Text("İç boşluk ${design.padding.toInt()} dp"); Slider(design.padding, { update(design.copy(padding = it)) }, valueRange = 0f..32f)
            }
            Text("Bileşenler", style = MaterialTheme.typography.titleMedium)
            design.elements.forEachIndexed { i, e ->
                ElementEditor(e, onChange = { n -> update(design.copy(elements = design.elements.toMutableList().also { it[i] = n })) },
                    onUp = { if (i > 0) update(design.copy(elements = design.elements.toMutableList().also { val t = it[i]; it[i] = it[i - 1]; it[i - 1] = t })) },
                    onDown = { if (i < design.elements.size - 1) update(design.copy(elements = design.elements.toMutableList().also { val t = it[i]; it[i] = it[i + 1]; it[i + 1] = t })) },
                    onDelete = { update(design.copy(elements = design.elements.filterIndexed { j, _ -> j != i })) },
                    onPickPhoto = { photoTarget = e.id; elemPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
            }
            SectionCard("Bileşen ekle") {
                StudioDesign.elementTypes.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (t, n) ->
                            OutlinedButton({
                                update(design.copy(elements = design.elements + StudioElement(type = t, text = when (t) { "text" -> "Metin"; "icon" -> "★"; else -> "" },
                                    size = when (t) { "clock" -> 40f; "icon" -> 28f; "photo" -> 30f; else -> 15f })))
                            }) { Text(n) }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                OutlinedButton({ scope.launch { id = vm.saveStudio(id, design); Toast.makeText(context, "Kaydedildi", Toast.LENGTH_SHORT).show() } }, Modifier.weight(1f)) { Text("Kaydet") }
                Button({
                    scope.launch {
                        id = vm.saveStudio(id, design)
                        val sd = studioDesign ?: return@launch
                        if (WidgetPinner.pin(context, sd, WidgetOptions(studioId = id)) != WidgetPinner.Result.REQUESTED) manual = true
                    }
                }, Modifier.weight(1.3f)) { Text("Kaydet ve ana ekrana ekle") }
            }
        }
    }
    if (manual) ManualAddDialog { manual = false }
}

@Composable
private fun ElementEditor(e: StudioElement, onChange: (StudioElement) -> Unit, onUp: () -> Unit, onDown: () -> Unit, onDelete: () -> Unit, onPickPhoto: () -> Unit) {
    val title = StudioDesign.elementTypes.firstOrNull { it.first == e.type }?.second ?: e.type
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = WS.Blue)
            IconButton(onUp) { Icon(Icons.Outlined.KeyboardArrowUp, "Yukarı") }
            IconButton(onDown) { Icon(Icons.Outlined.KeyboardArrowDown, "Aşağı") }
            IconButton(onDelete) { Icon(Icons.Outlined.Delete, "Sil") }
        }
        when (e.type) {
            "text" -> OutlinedTextField(e.text, { onChange(e.copy(text = it.take(80))) }, label = { Text("Metin") }, modifier = Modifier.fillMaxWidth())
            "icon" -> ChoiceRow("İkon", listOf("★", "♥", "☀", "☾", "⚡", "♪", "☕", "⚽", "✈", "🏠", "💼", "📚").map { it to it }, e.text) { onChange(e.copy(text = it)) }
            "photo" -> OutlinedButton(onPickPhoto) { Text(if (e.text.isBlank()) "Fotoğraf seç" else "Fotoğrafı değiştir") }
            "clock" -> ChoiceRow("Biçim", listOf("" to "Sistem", "HH:mm" to "24 sa", "h:mm" to "12 sa", "h:mm a" to "12 sa ÖÖ/ÖS", "HH:mm:ss" to "Saniyeli"), e.format) { onChange(e.copy(format = it)) }
            "date" -> ChoiceRow("Biçim", listOf("EEEE, d MMMM" to "Pazartesi, 5 Ocak", "d MMMM yyyy" to "5 Ocak 2026", "dd.MM.yyyy" to "05.01.2026", "EEE d MMM" to "Pzt 5 Oca", "EEEE" to "Gün adı"), e.format) { onChange(e.copy(format = it)) }
        }
        if (e.type != "photo" && e.type != "spacer") {
            ColorRow("Renk", listOf("#FFFFFF", "#C9CCD3", "#A0A4AD", "#4D8DFF", "#8B5CF6", "#2DE1C2", "#FFC24D", "#FF5C7A", "#000000"), e.color, false) { onChange(e.copy(color = it!!)) }
            ChoiceRow("Yazı tipi", listOf("sans" to "Sans", "light" to "İnce", "thin" to "Çok ince", "condensed" to "Dar", "black" to "Kalın", "mono" to "Mono", "serif" to "Serif"), e.font) { onChange(e.copy(font = it)) }
        }
        Text("Boyut ${e.size.toInt()}"); Slider(e.size, { onChange(e.copy(size = it)) }, valueRange = 8f..72f)
        ChoiceRow("Hizalama", listOf("start" to "Sol", "center" to "Orta", "end" to "Sağ"), e.align) { onChange(e.copy(align = it)) }
        Text("Üst boşluk ${e.spacing.toInt()} dp"); Slider(e.spacing, { onChange(e.copy(spacing = it)) }, valueRange = 0f..24f)
    }
}
