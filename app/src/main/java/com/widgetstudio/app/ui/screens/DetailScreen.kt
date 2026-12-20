package com.widgetstudio.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WS
import com.widgetstudio.app.ui.components.ChoiceRow
import com.widgetstudio.app.ui.components.FlipClockAnimated
import com.widgetstudio.app.ui.components.ManualAddDialog
import com.widgetstudio.app.ui.components.OptionsEditor
import com.widgetstudio.app.ui.components.Pill
import com.widgetstudio.app.ui.components.SectionCard
import com.widgetstudio.app.ui.components.SwitchRow
import com.widgetstudio.app.ui.components.WidgetPreview
import com.widgetstudio.app.widget.WidgetPinner
import com.widgetstudio.app.widget.paint.Gfx

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(vm: MainViewModel, id: String, go: (String) -> Unit, back: () -> Unit) {
    val design = remember(id) { vm.findDesign(id) }
    val favs by vm.favorites.collectAsState()
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    if (design == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Tasarım bulunamadı (paket kaldırılmış olabilir).") }
        return
    }
    var options by remember(id) { mutableStateOf(WidgetOptions()) }
    var size by remember(id) { mutableStateOf(design.defaultSize) }
    var demo by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(design.name) },
            navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
            actions = {
                IconButton({ vm.toggleFavorite(design.id) }) {
                    val fav = design.id in favs
                    Icon(if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Favori", tint = if (fav) Color(0xFFFF5C7A) else MaterialTheme.colorScheme.onSurface)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Ana ekran görünümü", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WidgetPreview(design, options, size, maxHeightDp = 340)
            ChoiceRow("Boyut", design.sizes.map { it to it }, size) { size = it }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(design.categoryEnum.title); Pill(design.kind.title, WS.Purple); if (design.isNew) Pill("YENİ", WS.Amber)
            }
            if (design.description.isNotBlank()) Text(design.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (design.liveNote.isNotBlank()) SectionCard("Ana ekranda nasıl güncellenir?") { Text(design.liveNote, style = MaterialTheme.typography.bodyMedium) }

            if (design.kind == WidgetKind.FLIP) SectionCard("Mekanik flip animasyonu") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    FlipClockAnimated(design.style.card, Gfx.color(options.accent ?: design.style.accent), options.use24h ?: settings.use24h ?: true, demo)
                }
                SwitchRow("Demo modu (rakamları hızlı çevir)", demo) { demo = it }
                Text("Uygulama içinde rakamlar gerçek bir mekanik yaprak gibi döner. Ana ekranda Android sürekli animasyona izin vermediği için rakamlar sistem saatiyle her dakika anında güncellenir; bu sayede widget pil tüketmez.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            OptionsEditor(design, options, vm) { options = it }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                OutlinedButton({ options = WidgetOptions() }, Modifier.weight(1f)) { Text("Sıfırla") }
                Button({
                    when (WidgetPinner.pin(context, design, options)) {
                        WidgetPinner.Result.REQUESTED -> Toast.makeText(context, "Launcher onayı bekleniyor…", Toast.LENGTH_SHORT).show()
                        else -> manual = true
                    }
                }, Modifier.weight(1.4f)) { Text("Ana ekrana ekle") }
            }
        }
    }
    if (manual) ManualAddDialog { manual = false }
}
