package com.widgetstudio.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.widgetstudio.app.data.FeedRepository
import com.widgetstudio.app.data.FeedSource
import com.widgetstudio.app.data.RssSnapshot
import com.widgetstudio.app.ui.MainViewModel
import com.widgetstudio.app.ui.WS
import com.widgetstudio.app.ui.components.Pill
import com.widgetstudio.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/** RSS kaynak rehberi: isimle seç, listene ekle, okuyucuda başlıkları gör, siteden akış bul. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RssScreen(vm: MainViewModel, back: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val mine by vm.rssList.collectAsState()
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("RSS kaynakları") }, navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        TabRow(tab, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Rehber", "Listem (${mine.size})", "Okuyucu", "Site ekle").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        when (tab) {
            0 -> Directory(vm, mine)
            1 -> MyList(vm, mine)
            2 -> Reader(vm, mine)
            else -> AddSite(vm)
        }
    }
}

@Composable
private fun Directory(vm: MainViewModel, mine: List<FeedSource>) {
    var q by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<FeedSource?>(null) }
    val all = vm.rssDirectory.filter { q.isBlank() || it.name.contains(q, true) || it.category.contains(q, true) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Kaynak ara (ör. BBC, teknoloji)") }, singleLine = true)
            Text("Kaynağın adına dokunarak başlıklarını görebilir, + ile listene ekleyebilirsin. Widget'ta tek bir kaynak ya da tüm listen gösterilir.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
        }
        all.groupBy { it.category }.forEach { (cat, list) ->
            item { Text(cat, style = MaterialTheme.typography.titleMedium, color = WS.Blue, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) }
            items(list, key = { it.id }) { f ->
                val added = mine.any { it.url == f.url }
                Row(Modifier.fillMaxWidth().clickable { preview = if (preview?.id == f.id) null else f }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name, fontWeight = FontWeight.Medium)
                        Text(Uri.parse(f.url).host ?: f.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalIconButton({ if (added) vm.removeFeed(f.url) else vm.addFeed(f) }) {
                        Icon(if (added) Icons.Default.Check else Icons.Default.Add, if (added) "Listeden çıkar" else "Listeye ekle")
                    }
                }
                if (preview?.id == f.id) FeedPreview(vm, f.url)
            }
        }
    }
}

@Composable
private fun FeedPreview(vm: MainViewModel, url: String) {
    var snap by remember(url) { mutableStateOf<RssSnapshot?>(null) }
    var err by remember(url) { mutableStateOf<String?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    LaunchedEffect(url) {
        vm.loadFeed(url).onSuccess { snap = it; if (it == null) err = "Akış okunamadı" }.onFailure { err = it.message ?: "Bağlantı hatası" }
        loading = false
    }
    SectionCard {
        when {
            loading -> CircularProgressIndicator()
            err != null -> Text("Bu kaynağa şu an ulaşılamadı: $err", color = MaterialTheme.colorScheme.error)
            else -> HeadlineList(snap?.items?.take(6) ?: emptyList())
        }
    }
}

@Composable
private fun HeadlineList(items: List<com.widgetstudio.app.data.RssItem>) {
    val context = LocalContext.current
    items.forEach { it2 ->
        Column(Modifier.fillMaxWidth().clickable(enabled = it2.link.startsWith("http")) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it2.link))) }
        }.padding(vertical = 4.dp)) {
            Text(it2.title, maxLines = 2)
            if (it2.source.isNotBlank()) Text(it2.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MyList(vm: MainViewModel, mine: List<FeedSource>) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mine.isEmpty()) item { Text("Listen boş. “Rehber” sekmesinden kaynak ekle.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(mine, key = { it.url }) { f ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name, fontWeight = FontWeight.SemiBold)
                        Text(f.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Pill(f.category)
                    IconButton({ vm.removeFeed(f.url) }) { Icon(Icons.Outlined.Delete, "Çıkar") }
                }
            }
        }
    }
}

@Composable
private fun Reader(vm: MainViewModel, mine: List<FeedSource>) {
    var snap by remember { mutableStateOf<RssSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun load(force: Boolean) { scope.launch { loading = true; snap = vm.loadFeed(FeedRepository.LIST_ALL, force).getOrNull(); loading = false } }
    LaunchedEffect(mine.size) { if (mine.isNotEmpty()) load(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (mine.isEmpty()) "Önce listene kaynak ekle." else "${mine.size} kaynaktan karışık başlıklar", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ load(true) }, enabled = mine.isNotEmpty() && !loading) { Text("Yenile") }
            }
            if (loading) CircularProgressIndicator(Modifier.padding(16.dp))
        }
        item { HeadlineList(snap?.items ?: emptyList()) }
    }
}

@Composable
private fun AddSite(vm: MainViewModel) {
    var site by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Bir sitenin adresini yaz (ör. ntv.com.tr). Uygulama sayfadaki RSS/Atom akışlarını otomatik bulur.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(site, { site = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Site veya akış adresi") }, singleLine = true)
        OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), label = { Text("Görünen ad (isteğe bağlı)") }, singleLine = true)
        Button({
            scope.launch {
                busy = true; err = null
                vm.discoverFeeds(site).onSuccess { results = it; if (it.isEmpty()) err = "Bu sitede RSS akışı bulunamadı." }.onFailure { err = "Siteye ulaşılamadı: ${it.message}" }
                busy = false
            }
        }, enabled = site.length > 3 && !busy) { Text(if (busy) "Aranıyor…" else "Akış bul") }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        results?.forEach { u ->
            SectionCard {
                Text(u, style = MaterialTheme.typography.bodySmall)
                Button({
                    vm.addFeed(FeedSource(id = "u_" + u.hashCode(), name = name.ifBlank { Uri.parse(u).host ?: u }, category = "Kendi eklediklerim", url = u))
                    results = results?.minus(u)
                }) { Text("Listeme ekle") }
            }
        }
    }
}
