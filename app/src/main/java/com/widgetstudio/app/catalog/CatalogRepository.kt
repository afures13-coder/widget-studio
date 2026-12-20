package com.widgetstudio.app.catalog

import android.content.Context
import com.widgetstudio.app.BuildConfig
import com.widgetstudio.app.data.Http
import com.widgetstudio.app.data.InstalledPackEntity
import com.widgetstudio.app.data.WidgetDao
import com.widgetstudio.app.widget.render.Layouts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/** Marketplace'te bir paketin durumu. */
data class PackEntry(
    val pack: WidgetPack,
    val source: String,          // "bundled" | "remote"
    val installed: Boolean,
    val supportedDesigns: Int,
)

@Serializable
data class RemotePackRef(val id: String, val name: String, val version: Int, val url: String, val sha256: String, val minEngine: Int = 1, val description: String = "")

@Serializable
data class RemoteIndex(val packs: List<RemotePackRef>)

sealed interface RemoteState {
    data object NotConfigured : RemoteState
    data class Available(val packs: List<RemotePackRef>) : RemoteState
    data class Error(val message: String) : RemoteState
}

/**
 * Merkezi widget kataloğu.
 * - Paketler JSON veridir (assets/packs/ *.json). Yeni tasarım = yeni JSON kaydı; kod değişmez.
 * - Bir tasarım, motorun bildiği bir "layout" şablonunu ve stil parametrelerini kullanır.
 * - Yüklü paket bilgisi Room'da tutulur; yalnızca yüklü paketlerin tasarımları kullanıcıya görünür.
 */
class CatalogRepository(private val context: Context, private val dao: WidgetDao, scope: CoroutineScope) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val bundled: List<WidgetPack> by lazy { loadBundled() }
    private fun remoteDir() = File(context.filesDir, "packs").apply { mkdirs() }

    private fun loadBundled(): List<WidgetPack> {
        val names = context.assets.list("packs")?.filter { it.endsWith(".json") }?.sorted() ?: emptyList()
        return names.mapNotNull { n ->
            runCatching { parsePack(context.assets.open("packs/$n").bufferedReader().use { it.readText() }) }.getOrNull()
        }
    }

    fun parsePack(text: String): WidgetPack {
        val p = json.decodeFromString(WidgetPack.serializer(), text)
        p.designs.forEach { it.packId = p.id }
        return p
    }

    private fun loadRemoteInstalled(): List<WidgetPack> =
        remoteDir().listFiles { f -> f.extension == "json" }?.mapNotNull { f -> runCatching { parsePack(f.readText()) }.getOrNull() } ?: emptyList()

    /** Paket motor sürümünü ve şablonları destekliyor mu? */
    fun supported(d: WidgetDesign) = Layouts.isSupported(d.kind, d.layout)

    val packs: StateFlow<List<PackEntry>> = dao.packsFlow().map { inst ->
        val ids = inst.associateBy { it.packId }
        val remote = loadRemoteInstalled()
        (bundled.map { it to "bundled" } + remote.map { it to "remote" }).map { (p, src) ->
            PackEntry(p, src, ids.containsKey(p.id) && p.minEngine <= BuildConfig.ENGINE_VERSION, p.designs.count(::supported))
        }
    }.flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.Eagerly, emptyList())

    val designs: StateFlow<List<WidgetDesign>> = packs.map { list ->
        list.filter { it.installed }.flatMap { e -> e.pack.designs.filter(::supported) }.distinctBy { it.id }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Kurulu olsun olmasın, ID ile tasarım bul (ana ekrandaki widget paketi kaldırılsa da çalışmaya devam eder). */
    fun find(id: String): WidgetDesign? =
        designs.value.firstOrNull { it.id == id }
            ?: bundled.asSequence().flatMap { it.designs }.firstOrNull { it.id == id }
            ?: loadRemoteInstalled().asSequence().flatMap { it.designs }.firstOrNull { it.id == id }

    fun allBundledDesigns(): List<WidgetDesign> = bundled.flatMap { it.designs }.filter(::supported)

    suspend fun ensureDefaults() {
        val have = dao.packs().map { it.packId }.toSet()
        if (have.isEmpty()) bundled.filter { it.autoInstall }.forEach { dao.installPack(InstalledPackEntity(it.id, it.version, "bundled")) }
    }

    suspend fun install(p: WidgetPack, source: String) = dao.installPack(InstalledPackEntity(p.id, p.version, source))
    suspend fun uninstall(p: WidgetPack) = dao.uninstallPack(p.id)

    // ---------------- Çevrimiçi paket altyapısı ----------------
    // Sunucu yapılandırılmadığında (BuildConfig.PACK_INDEX_URL boş) hiçbir ağ isteği yapılmaz ve
    // arayüz bunu açıkça "yapılandırılmadı" olarak gösterir.

    val remoteConfigured: Boolean get() = BuildConfig.PACK_INDEX_URL.isNotBlank()

    suspend fun fetchRemoteIndex(): RemoteState {
        if (!remoteConfigured) return RemoteState.NotConfigured
        return runCatching { RemoteState.Available(json.decodeFromString(RemoteIndex.serializer(), Http.get(BuildConfig.PACK_INDEX_URL)).packs) }
            .getOrElse { RemoteState.Error(it.message ?: "Bağlantı hatası") }
    }

    /** Uzak paketi indirir, SHA-256 doğrular, motor sürümünü ve şablonları kontrol eder, sonra kurar. */
    suspend fun downloadAndInstall(ref: RemotePackRef): Result<WidgetPack> = runCatching {
        require(ref.minEngine <= BuildConfig.ENGINE_VERSION) { "Bu paket için uygulama güncellemesi gerekiyor" }
        val text = Http.get(ref.url)
        val hash = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        require(hash.equals(ref.sha256, ignoreCase = true)) { "Paket doğrulaması başarısız (SHA-256)" }
        val pack = parsePack(text)
        require(pack.designs.any(::supported)) { "Paket bu sürümün desteklediği şablon içermiyor" }
        File(remoteDir(), "${pack.id}.json").writeText(text)
        install(pack, "remote")
        pack
    }
}
