package co.cloudtv.app.cast

import android.content.Context
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.Session
import com.google.android.gms.cast.framework.SessionManagerListener

/**
 * Thin wrapper around the Cast framework. When a cast session is connected the current stream is
 * loaded on the receiver (Default Media Receiver) while local playback pauses.
 */
class CastController(
    context: Context,
    private val onCastStarted: (CastSession) -> Unit,
    private val onCastEnded: () -> Unit,
) {
    private val castContext: CastContext? = try {
        CastContext.getSharedInstance(context.applicationContext)
    } catch (_: Exception) {
        null
    }

    val isAvailable: Boolean get() = castContext != null

    private val listener = object : SessionManagerListener<Session> {
        override fun onSessionStarted(session: Session, sessionId: String) {
            (session as? CastSession)?.let(onCastStarted)
        }

        override fun onSessionEnded(session: Session, error: Int) {
            onCastEnded()
        }

        override fun onSessionStarting(session: Session) = Unit
        override fun onSessionStartFailed(session: Session, error: Int) = Unit
        override fun onSessionEnding(session: Session) = Unit
        override fun onSessionResuming(session: Session, sessionId: String) = Unit
        override fun onSessionResumed(session: Session, wasSuspended: Boolean) {
            (session as? CastSession)?.let(onCastStarted)
        }

        override fun onSessionResumeFailed(session: Session, error: Int) = Unit
        override fun onSessionSuspended(session: Session, reason: Int) = Unit
    }

    fun start() {
        try {
            castContext?.sessionManager?.addSessionManagerListener(listener)
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            castContext?.sessionManager?.removeSessionManagerListener(listener)
        } catch (_: Exception) {
        }
    }

    fun currentSession(): CastSession? = try {
        castContext?.sessionManager?.currentCastSession?.takeIf { it.isConnected }
    } catch (_: Exception) {
        null
    }

    fun load(
        session: CastSession,
        url: String,
        contentType: String,
        title: String,
        subtitle: String,
        isLive: Boolean,
    ): Boolean {
        return try {
            val client = session.remoteMediaClient ?: return false
            val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE)
            metadata.putString(MediaMetadata.KEY_TITLE, title)
            if (subtitle.isNotBlank()) metadata.putString(MediaMetadata.KEY_SUBTITLE, subtitle)
            val mediaInfo = MediaInfo.Builder(url)
                .setStreamType(if (isLive) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED)
                .setContentType(contentType)
                .setMetadata(metadata)
                .build()
            val request = MediaLoadRequestData.Builder()
                .setMediaInfo(mediaInfo)
                .setAutoplay(true)
                .build()
            client.load(request)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun contentTypeFor(url: String): String {
            val path = url.substringBefore('?').lowercase()
            return when {
                path.endsWith(".m3u8") -> "application/x-mpegurl"
                path.endsWith(".mpd") -> "application/dash+xml"
                path.endsWith(".mp4") -> "video/mp4"
                path.endsWith(".mkv") -> "video/x-matroska"
                path.endsWith(".ts") -> "video/mp2t"
                path.endsWith(".webm") -> "video/webm"
                else -> "video/*"
            }
        }
    }
}
