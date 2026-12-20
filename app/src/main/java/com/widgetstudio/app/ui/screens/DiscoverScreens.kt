package com.widgetstudio.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.widgetstudio.app.catalog.Category
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WS
import com.widgetstudio.app.ui.components.DesignCard
import com.widgetstudio.app.ui.components.Pill
import com.widgetstudio.app.ui.components.SmallDesignTile

fun matches(d: WidgetDesign, q: String): Boolean {
    if (q.isBlank()) return true
    val t = q.trim().lowercase()
    return listOf(d.name, d.description, d.categoryEnum.title, d.kind.title, d.layout).plus(d.tags).plus(d.collections).any { it.lowercase().contains(t) }
}

@Composable
fun DiscoverScreen(vm: MainViewModel, go: (String) -> Unit) {
    val designs by vm.designs.collectAsState()
    val favs by vm.favorites.collectAsState()
    val studio by vm.studio.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val sections = remember(designs, favs) { vm.sections(designs, favs) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("WIDGET STUDIO", style = MaterialTheme.typography.labelSmall, color = WS.Blue, letterSpacing = 3.sp)
                        Text("Keşfet", style = MaterialTheme.typography.headlineLarge)
                    }
                    IconButton({ go("market") }) { Icon(Icons.Outlined.Storefront, "Koleksiyon marketi") }
                }
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth().padding(top = 12.dp),
                    placeholder = { Text("Widget, kategori veya stil ara…") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true, shape = RoundedCornerShape(18.dp),
                )
                Text("${designs.size} tasarım · ${designs.map { it.layout }.distinct().size} farklı şablon", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (query.isNotBlank()) {
            val res = designs.filter { matches(it, query) }
            item { Text("${res.size} sonuç", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(res, key = { it.id }) { d ->
                DesignCard(d, d.id in favs, { vm.toggleFavorite(d.id) }, go, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), width = null)
            }
        } else {
            sections.forEachIndexed { idx, s ->
                item(key = "h_${s.key}") {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        TextButton({ go("category/${s.key}") }) { Text("Tümü") }
                    }
                }
                item(key = "r_${s.key}") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(s.designs.take(12), key = { it.id }) { d ->
                            if (idx == 0 || s.key == "htc") DesignCard(d, d.id in favs, { vm.toggleFavorite(d.id) }, go, width = 300)
                            else SmallDesignTile(d, go)
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(16.dp)) {
                    Text("Tasarımlarım", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                    Surface(Modifier.fillMaxWidth().clickable { go("studio") }, shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Box(Modifier.background(Brush.linearGradient(listOf(WS.Purple.copy(alpha = 0.35f), WS.Blue.copy(alpha = 0.2f)))).padding(20.dp)) {
                            Column {
                                Text(if (studio.isEmpty()) "Kendi widget'ını tasarla" else "${studio.size} kayıtlı tasarım", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Saat, tarih, hava, pil, metin, ikon ve fotoğraf bileşenleriyle sıfırdan oluştur.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val categoryColors = listOf(WS.Blue, WS.Purple, WS.Teal, WS.Amber, WS.Silver, Color(0xFFFF5C7A))

@Composable
fun CategoriesScreen(vm: MainViewModel, go: (String) -> Unit) {
    val designs by vm.designs.collectAsState()
    LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
            Text("Kategoriler", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
        }
        items(Category.entries.filter { c -> designs.any { it.categoryEnum == c } }) { c ->
            val n = designs.count { it.categoryEnum == c }
            val col = categoryColors[c.ordinal % categoryColors.size]
            Surface(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(22.dp)).clickable { go("category/${c.key}") }, color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(22.dp)) {
                Box(Modifier.background(Brush.linearGradient(listOf(col.copy(alpha = 0.28f), Color.Transparent))).padding(16.dp)) {
                    Column(Modifier.align(Alignment.BottomStart)) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("$n tasarım", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(vm: MainViewModel, key: String, go: (String) -> Unit, back: () -> Unit) {
    val designs by vm.designs.collectAsState()
    val favs by vm.favorites.collectAsState()
    val section = vm.sections(designs, favs).firstOrNull { it.key == key }
    val cat = Category.entries.firstOrNull { it.key == key }
    val list = section?.designs ?: designs.filter { it.categoryEnum == cat }
    val title = section?.title ?: cat?.title ?: "Koleksiyon"
    var sizeFilter by remember { mutableStateOf<String?>(null) }
    Column {
        TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { androidx.compose.material3.FilterChip(sizeFilter == null, { sizeFilter = null }, { Text("Tüm boyutlar") }) }
            items(list.flatMap { it.sizes }.distinct().sorted()) { s -> androidx.compose.material3.FilterChip(sizeFilter == s, { sizeFilter = s }, { Text(s) }) }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list.filter { sizeFilter == null || sizeFilter in it.sizes }, key = { it.id }) { d ->
                DesignCard(d, d.id in favs, { vm.toggleFavorite(d.id) }, go, width = null)
            }
        }
    }
}

@Composable
fun FavoritesScreen(vm: MainViewModel, go: (String) -> Unit) {
    val designs by vm.designs.collectAsState()
    val favs by vm.favorites.collectAsState()
    val instances by vm.instances.collectAsState()
    val list = designs.filter { it.id in favs }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Favoriler", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 8.dp)) }
        item {
            Surface(Modifier.fillMaxWidth().clickable { go("instances") }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ana ekrandaki widget'larım", fontWeight = FontWeight.SemiBold)
                        Text("${instances.size} örnek · her birinin ayarları ayrı", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Pill("Yönet")
                }
            }
        }
        if (list.isEmpty()) item {
            Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                Text("Henüz favori yok.\nKartlardaki kalp simgesine dokunun.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(list, key = { it.id }) { d -> DesignCard(d, true, { vm.toggleFavorite(d.id) }, go, width = null) }
    }
}

