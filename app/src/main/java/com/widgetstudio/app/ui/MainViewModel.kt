package com.widgetstudio.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.widgetstudio.app.WidgetStudioApp
import com.widgetstudio.app.catalog.Category
import com.widgetstudio.app.catalog.PackEntry
import com.widgetstudio.app.catalog.RemoteState
import com.widgetstudio.app.catalog.WidgetDesign
import com.widgetstudio.app.data.AppSettings
import com.widgetstudio.app.data.FavoriteEntity
import com.widgetstudio.app.data.NoteEntity
import com.widgetstudio.app.data.SpecialDayEntity
import com.widgetstudio.app.data.StudioDesignEntity
import com.widgetstudio.app.data.WeatherSnapshot
import com.widgetstudio.app.data.WidgetInstanceEntity
import com.widgetstudio.app.studio.StudioDesign
import com.widgetstudio.app.ui.components.PreviewCache
import com.widgetstudio.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class Section(val key: String, val title: String, val designs: List<WidgetDesign>)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val wsa = WidgetStudioApp.get(app)
    private val dao = wsa.db.dao()

    val settings: StateFlow<AppSettings> = wsa.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val designs: StateFlow<List<WidgetDesign>> = wsa.catalog.designs
    val packs: StateFlow<List<PackEntry>> = wsa.catalog.packs
    val favorites: StateFlow<Set<String>> = dao.favoritesFlow().map { l -> l.map(FavoriteEntity::designId).toSet() }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val notes: StateFlow<List<NoteEntity>> = dao.notesFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val studio: StateFlow<List<StudioDesignEntity>> = dao.studioFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val specialDays: StateFlow<List<SpecialDayEntity>> = dao.specialDaysFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val instances: StateFlow<List<WidgetInstanceEntity>> = dao.instancesFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _weather = MutableStateFlow(wsa.weather.cached())
    val weather: StateFlow<WeatherSnapshot?> = _weather.asStateFlow()
    private val _weatherError = MutableStateFlow<String?>(null)
    val weatherError: StateFlow<String?> = _weatherError.asStateFlow()

    val remoteConfigured get() = wsa.catalog.remoteConfigured

    // RSS
    val rssDirectory get() = wsa.feeds.directory
    val rssList: StateFlow<List<com.widgetstudio.app.data.FeedSource>> = wsa.feeds.myList.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun addFeed(s: com.widgetstudio.app.data.FeedSource) = viewModelScope.launch { wsa.feeds.add(s); WidgetUpdater.updateKind(getApplication(), com.widgetstudio.app.catalog.WidgetKind.TOOL) }
    fun removeFeed(url: String) = viewModelScope.launch { wsa.feeds.remove(url); WidgetUpdater.updateKind(getApplication(), com.widgetstudio.app.catalog.WidgetKind.TOOL) }
    suspend fun discoverFeeds(site: String) = runCatching { wsa.feeds.discover(site) }
    suspend fun loadFeed(url: String, force: Boolean = false) = runCatching { wsa.feeds.rss(url, if (force) 0 else 30) }

    fun sections(all: List<WidgetDesign>, favs: Set<String>): List<Section> {
        fun col(c: String) = all.filter { c in it.collections }
        return listOf(
            Section("featured", "Öne Çıkanlar", col("featured")),
            Section("popular", "Popüler Widget'lar", all.sortedByDescending { it.popularity }.take(12)),
            Section("new", "Yeni Eklenenler", all.filter { it.isNew }),
            Section("htc", "HTC Classics", all.filter { it.categoryEnum == Category.HTC }),
            Section("premium_clock", "Premium Clock Collection", col("premium_clock")),
            Section("weather", "Weather Collection", all.filter { it.categoryEnum == Category.WEATHER }),
            Section("minimal", "Minimal Collection", col("minimal")),
            Section("3d", "3D Collection", col("3d")),
            Section("cyberpunk", "Cyberpunk Collection", col("cyberpunk")),
            Section("calendar", "Calendar Collection", all.filter { it.categoryEnum == Category.CALENDAR }),
            Section("system", "System Collection", all.filter { it.categoryEnum == Category.SYSTEM }),
            Section("favorites", "Favorilerim", all.filter { it.id in favs }),
        ).filter { it.designs.isNotEmpty() }
    }

    fun toggleFavorite(id: String) = viewModelScope.launch {
        if (id in favorites.value) dao.removeFavorite(id) else dao.addFavorite(FavoriteEntity(id))
    }

    fun refreshWeather(force: Boolean = true) = viewModelScope.launch {
        val r = wsa.weather.refresh(force)
        r.onSuccess { _weather.value = it; _weatherError.value = null; PreviewCache.clear(); WidgetUpdater.updateAll(getApplication()) }
            .onFailure { _weatherError.value = "Hava durumu alınamadı: ${it.message ?: "bağlantı yok"}"; _weather.value = wsa.weather.cached() }
    }

    fun setCity(name: String, lat: Double, lon: Double) = viewModelScope.launch {
        wsa.settings.setCity(name, lat, lon); wsa.settings.setUseLocation(false); refreshWeather(true)
    }

    suspend fun searchCity(q: String) = runCatching { wsa.weather.searchCity(q) }

    fun updateSettings(block: suspend (com.widgetstudio.app.data.SettingsRepository) -> Unit) = viewModelScope.launch {
        block(wsa.settings); PreviewCache.clear(); WidgetUpdater.updateAll(getApplication())
    }

    fun install(p: PackEntry) = viewModelScope.launch { wsa.catalog.install(p.pack, p.source) }
    fun uninstall(p: PackEntry) = viewModelScope.launch { wsa.catalog.uninstall(p.pack) }
    suspend fun remoteIndex(): RemoteState = wsa.catalog.fetchRemoteIndex()

    // Notlar
    fun saveNote(n: NoteEntity, done: (Long) -> Unit = {}) = viewModelScope.launch {
        val id = dao.upsertNote(n.copy(updatedAt = System.currentTimeMillis()))
        WidgetUpdater.updateKind(getApplication(), com.widgetstudio.app.catalog.WidgetKind.NOTE)
        done(if (n.id != 0L) n.id else id)
    }
    fun deleteNote(id: Long) = viewModelScope.launch { dao.deleteNote(id); WidgetUpdater.updateKind(getApplication(), com.widgetstudio.app.catalog.WidgetKind.NOTE) }
    suspend fun note(id: Long) = dao.note(id)

    // Özel günler
    fun saveSpecialDay(d: SpecialDayEntity) = viewModelScope.launch { dao.upsertSpecialDay(d); WidgetUpdater.updateAll(getApplication()) }
    fun deleteSpecialDay(id: Long) = viewModelScope.launch { dao.deleteSpecialDay(id); WidgetUpdater.updateAll(getApplication()) }

    // Stüdyo
    suspend fun studioDesign(id: Long): StudioDesign? = dao.studio(id)?.let { StudioDesign.decode(it.json) }
    suspend fun saveStudio(id: Long, d: StudioDesign): Long {
        val newId = dao.upsertStudio(StudioDesignEntity(id = id, name = d.name, json = d.encode()))
        PreviewCache.clear()
        WidgetUpdater.updateKind(getApplication(), com.widgetstudio.app.catalog.WidgetKind.STUDIO)
        return if (id != 0L) id else newId
    }
    fun duplicateStudio(e: StudioDesignEntity) = viewModelScope.launch {
        val d = StudioDesign.decode(e.json)
        dao.upsertStudio(StudioDesignEntity(name = d.name + " (kopya)", json = d.copy(name = d.name + " (kopya)").encode()))
    }
    fun deleteStudio(id: Long) = viewModelScope.launch { dao.deleteStudio(id) }

    /** Photo Picker ile seçilen görseli uygulamanın özel klasörüne kopyalar (sunucuya gönderilmez). */
    suspend fun importPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(getApplication<Application>().filesDir, "photos").apply { mkdirs() }
            val f = File(dir, UUID.randomUUID().toString() + ".jpg")
            getApplication<Application>().contentResolver.openInputStream(uri)!!.use { input -> f.outputStream().use { input.copyTo(it) } }
            f.absolutePath
        }.getOrNull()
    }

    fun findDesign(id: String) = wsa.catalog.find(id)
}
