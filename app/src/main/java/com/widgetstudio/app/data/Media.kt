package com.widgetstudio.app.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.widgetstudio.app.widget.WidgetUpdater

data class NowPlaying(
    val title: String,
    val artist: String,
    val album: String,
    val art: Bitmap?,
    val playing: Boolean,
    val appLabel: String,
    val position: Long,
    val duration: Long,
)

/**
 * MediaSession erişimi: Android, başka uygulamaların medya oturumlarına yalnızca
 * "Bildirim erişimi" verilmiş bir NotificationListenerService üzerinden izin verir.
 */
object MediaHub {
    fun listenerComponent(context: Context) = ComponentName(context, MediaListenerService::class.java)

    fun hasAccess(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        return enabled.split(":").any { ComponentName.unflattenFromString(it)?.packageName == context.packageName }
    }

    fun controller(context: Context): MediaController? {
        if (!hasAccess(context)) return null
        return runCatching {
            val msm = context.getSystemService(MediaSessionManager::class.java)
            val list = msm.getActiveSessions(listenerComponent(context))
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        }.getOrNull()
    }

    fun nowPlaying(context: Context): NowPlaying? {
        val c = controller(context) ?: return null
        val md = c.metadata
        val label = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString()
        }.getOrDefault(c.packageName)
        return NowPlaying(
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "Bilinmeyen parça",
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "",
            art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            appLabel = label,
            position = c.playbackState?.position ?: 0,
            duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
        )
    }

    /** @return kullanıcıya gösterilecek hata mesajı veya null (başarılı) */
    fun command(context: Context, action: String): String? {
        if (!hasAccess(context)) return "Müzik kontrolü için bildirim erişimi gerekli"
        val c = controller(context) ?: return "Aktif müzik oturumu bulunamadı"
        val t = c.transportControls
        val actions = c.playbackState?.actions ?: 0L
        when (action) {
            "play_pause" -> if (c.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause() else t.play()
            "next" -> if (actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L || actions == 0L) t.skipToNext() else return "Bu uygulama 'sonraki' komutunu desteklemiyor"
            "prev" -> if (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L || actions == 0L) t.skipToPrevious() else return "Bu uygulama 'önceki' komutunu desteklemiyor"
        }
        return null
    }
}

/** Bildirim içeriklerini okumaz/saklamaz; yalnızca medya oturumu değişikliklerini dinlemek için vardır. */
class MediaListenerService : NotificationListenerService() {
    private var msm: MediaSessionManager? = null
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        rebind(list ?: emptyList())
        WidgetUpdater.updateKind(this, com.widgetstudio.app.catalog.WidgetKind.MUSIC)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        msm = getSystemService(MediaSessionManager::class.java)
        runCatching {
            val comp = MediaHub.listenerComponent(this)
            msm?.addOnActiveSessionsChangedListener(sessionsListener, comp)
            rebind(msm?.getActiveSessions(comp) ?: emptyList())
        }
        WidgetUpdater.updateKind(this, com.widgetstudio.app.catalog.WidgetKind.MUSIC)
    }

    private fun rebind(list: List<MediaController>) {
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
        list.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) = WidgetUpdater.updateKind(this@MediaListenerService, com.widgetstudio.app.catalog.WidgetKind.MUSIC)
                override fun onPlaybackStateChanged(state: PlaybackState?) = WidgetUpdater.updateKind(this@MediaListenerService, com.widgetstudio.app.catalog.WidgetKind.MUSIC)
            }
            c.registerCallback(cb)
            callbacks[c] = cb
        }
    }

    override fun onListenerDisconnected() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
        super.onListenerDisconnected()
    }
}
