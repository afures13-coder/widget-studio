package com.widgetstudio.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.catalog.WidgetOptions
import com.widgetstudio.app.ui.WS
import com.widgetstudio.app.widget.WidgetPinner

/** Büyük görsel kart: gerçek önizleme, ad, kategori, boyutlar, önizle/özelleştir/ekle. */
@Composable
fun DesignCard(design: WidgetDesign, favorite: Boolean, onFavorite: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier = Modifier, width: Int? = 300) {
    var manual by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Surface(
        modifier = (if (width != null) modifier.width(width.dp) else modifier.fillMaxWidth()).clickable { onOpen("detail/${design.id}") },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetPreview(design, maxHeightDp = 180)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(design.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(design.categoryEnum.title + " · " + design.sizes.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(onFavorite) {
                    Icon(if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Favori", tint = if (favorite) androidx.compose.ui.graphics.Color(0xFFFF5C7A) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ onOpen("detail/${design.id}") }, Modifier.weight(1f)) { Text("Özelleştir") }
                FilledTonalButton({
                    when (WidgetPinner.pin(context, design, WidgetOptions())) {
                        WidgetPinner.Result.REQUESTED -> Toast.makeText(context, "Launcher onayı bekleniyor…", Toast.LENGTH_SHORT).show()
                        else -> manual = true
                    }
                }, Modifier.weight(1f)) { Text("Ekle") }
            }
        }
    }
    if (manual) ManualAddDialog { manual = false }
}

@Composable
fun ManualAddDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text("Anladım") } },
        title = { Text("Launcher otomatik eklemeyi desteklemiyor") },
        text = { Text(WidgetPinner.MANUAL_STEPS) },
    )
}

@Composable
fun SmallDesignTile(design: WidgetDesign, onOpen: (String) -> Unit) {
    Column(Modifier.width(170.dp).clickable { onOpen("detail/${design.id}") }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WidgetPreview(design, maxHeightDp = 120)
        Text(design.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) { Pill(design.defaultSize, WS.Teal); Spacer(Modifier.size(4.dp)); if (design.isNew) Pill("YENİ", WS.Amber) }
    }
}
