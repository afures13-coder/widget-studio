package com.widgetstudio.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetKind
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WidgetStudioTheme
import com.widgetstudio.app.ui.components.OptionsEditor
import com.widgetstudio.app.ui.components.WidgetPreview
import kotlinx.coroutines.launch

/**
 * Launcher'ın widget listesinden eklenen widget'lar ve yeniden yapılandırma (Android 12+ uzun basma)
 * için ayar ekranı. Seçilen tasarım ve ayarlar bu widget örneğine özel kaydedilir.
 */
class WidgetConfigActivity : ComponentActivity() {
    companion object { const val EXTRA_RECONFIGURE = "reconfigure" }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val kind = WidgetUpdater.kindOfProvider(this, id)
        if (kind == null) { finish(); return }

        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            val all by vm.designs.collectAsState()
            val candidates = all.filter { it.kind == kind }
            var selected by remember { mutableStateOf<WidgetDesign?>(null) }
            var options by remember { mutableStateOf(WidgetOptions()) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(candidates.size) {
                if (selected == null) {
                    val existing = WidgetUpdater.instance(this@WidgetConfigActivity, id)
                    if (existing != null) { selected = existing.first; options = existing.second }
                    else selected = candidates.firstOrNull()
                }
            }
            WidgetStudioTheme(settings.theme) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.systemBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            Text(kind.title, style = MaterialTheme.typography.headlineMedium)
                            Text("Bu widget için tasarım ve ayar seçin. Her widget örneğinin ayarları ayrı saklanır.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (candidates.isEmpty() && kind != WidgetKind.STUDIO) item { Text("Bu tür için yüklü tasarım yok. Uygulamada Koleksiyon Marketi'nden paket yükleyin.") }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(candidates, key = { it.id }) { d ->
                                    Surface(
                                        Modifier.width(180.dp).clickable { selected = d },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(2.dp, if (selected?.id == d.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Column(Modifier.padding(8.dp)) {
                                            WidgetPreview(d, maxHeightDp = 110)
                                            Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                                        }
                                    }
                                }
                            }
                        }
                        selected?.let { d ->
                            item { WidgetPreview(d, options, d.defaultSize, maxHeightDp = 240) }
                            item { OptionsEditor(d, options, vm) { options = it } }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                                    OutlinedButton({ finish() }, Modifier.weight(1f)) { Text("İptal") }
                                    Button({
                                        scope.launch {
                                            WidgetUpdater.saveInstance(this@WidgetConfigActivity, id, d, options)
                                            WidgetUpdater.schedulePeriodic(this@WidgetConfigActivity)
                                            WidgetUpdater.updateNow(this@WidgetConfigActivity, id)
                                            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                                            finish()
                                        }
                                    }, Modifier.weight(1.4f)) { Text("Kaydet") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
