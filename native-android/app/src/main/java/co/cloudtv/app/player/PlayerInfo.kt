package co.cloudtv.app.player

import co.cloudtv.app.data.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class FitMode(val key: String) {
    FIT("fit"),
    FILL("fill"),
    STRETCH("stretch");

    fun next(): FitMode = when (this) {
        FIT -> FILL
        FILL -> STRETCH
        STRETCH -> FIT
    }

    companion object {
        fun fromKey(key: String?): FitMode = entries.firstOrNull { it.key == key } ?: FIT
    }
}

enum class StreamKind {
    HLS, DASH, PROGRESSIVE;

    companion object {
        fun fromUrl(url: String?): StreamKind {
            val path = url?.substringBefore('?')?.lowercase(Locale.ROOT).orEmpty()
            return when {
                path.contains(".m3u8") -> HLS
                path.contains(".mpd") -> DASH
                else -> PROGRESSIVE
            }
        }
    }
}

enum class PlayerError {
    UNAVAILABLE, ENDED, GENERIC
}

data class TrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
)

/** Technical stream facts reported by the decoder; null means the stream did not report it. */
data class VideoInfo(
    val width: Int? = null,
    val height: Int? = null,
    val frameRate: Float? = null,
    val bitrate: Int? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val mimeType: String? = null,
) {
    val resolutionLabel: String? get() = resolutionLabel(width, height)
    val resolutionValue: Pair<String, String>?
        get() {
            val w = width?.takeIf { it > 0 } ?: return null
            val h = height?.takeIf { it > 0 } ?: return null
            return w.toString() to h.toString()
        }
    val fpsToken: String? get() = fpsToken(frameRate)
    val fpsValue: String? get() = fpsText(frameRate)
    val bitrateValue: String? get() = bitrateText(bitrate)
}

data class PlayerUiState(
    val channelId: String = "",
    val channelName: String = "",
    val categoryName: String = "",
    val streamKind: StreamKind? = null,
    val video: VideoInfo = VideoInfo(),
    val isBuffering: Boolean = true,
    val isPlaying: Boolean = false,
    val reconnecting: Boolean = false,
    val error: PlayerError? = null,
    val audioTracks: List<TrackChoice> = emptyList(),
    val textTracks: List<TrackChoice> = emptyList(),
    val selectedAudioLabel: String = "",
    val selectedTextLabel: String = "",
    val fitMode: FitMode = FitMode.FIT,
    val queueIndex: Int = -1,
    val queueSize: Int = 0,
    val locked: Boolean = false,
    val controlsVisible: Boolean = true,
) {
    val position: Int get() = if (queueIndex >= 0) queueIndex + 1 else 0
    val canPrevious: Boolean get() = queueIndex > 0
    val canNext: Boolean get() = queueIndex >= 0 && queueIndex < queueSize - 1
}

/** Resolution label derived strictly from the reported video height. */
fun resolutionLabel(width: Int?, height: Int?): String? {
    val h = height?.takeIf { it > 0 } ?: return null
    return when {
        h >= 2160 -> "4K"
        h >= 1080 -> "1080P"
        h >= 720 -> "720P"
        h >= 576 -> "576P"
        h >= 480 -> "480P"
        else -> "${h}P"
    }
}

fun fpsText(frameRate: Float?): String? {
    if (frameRate == null || frameRate <= 0.5f) return null
    val rounded = frameRate.roundToInt()
    return if (abs(frameRate - rounded) < 0.05f) {
        rounded.toString()
    } else {
        String.format(Locale.US, "%.2f", frameRate).trimEnd('0').trimEnd('.')
    }
}

fun fpsToken(frameRate: Float?): String? = fpsText(frameRate)?.let { "${it}FPS" }

fun bitrateText(bitsPerSecond: Int?): String? {
    if (bitsPerSecond == null || bitsPerSecond <= 0) return null
    return if (bitsPerSecond >= 1_000_000) {
        String.format(Locale.US, "%.1f Mbps", bitsPerSecond / 1_000_000.0)
    } else {
        "${(bitsPerSecond / 1000.0).roundToInt()} kbps"
    }
}

fun codecLabel(mimeType: String?, codecs: String?): String? {
    val rawCodecs = codecs?.lowercase(Locale.ROOT).orEmpty()
    val rawMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
    fun has(vararg keys: String): Boolean = keys.any { it in rawCodecs || it in rawMime }
    return when {
        has("hevc", "hvc1", "hev1", "h265", "h.265") -> "HEVC (H.265)"
        has("avc", "h264", "h.264") -> "H.264 (AVC)"
        has("vp09", "vp9") -> "VP9"
        has("av01", "av1") -> "AV1"
        has("mp4a", "aac") -> "AAC"
        has("opus") -> "Opus"
        has("ec-3", "eac3") -> "E-AC-3"
        has("ac-3", "ac3") -> "AC-3"
        has("flac") -> "FLAC"
        has("mp3", "mpeg") -> "MP3"
        else -> codecs?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT)
            ?: mimeType?.trim()?.takeIf { it.isNotEmpty() }
                ?.substringAfter('/', missingDelimiterValue = "")
                ?.takeIf { it.isNotEmpty() }
                ?.uppercase(Locale.ROOT)
    }
}

data class QueuePosition(val index: Int, val count: Int) {
    val position: Int get() = if (index >= 0) index + 1 else 0
    val canPrevious: Boolean get() = index > 0
    val canNext: Boolean get() = index >= 0 && index < count - 1
}

fun queuePosition(queue: List<Channel>, channelId: String): QueuePosition =
    QueuePosition(queue.indexOfFirst { it.id == channelId }, queue.size)

fun neighborChannel(queue: List<Channel>, channelId: String, delta: Int): Channel? {
    val index = queue.indexOfFirst { it.id == channelId }
    if (index < 0) return null
    return queue.getOrNull(index + delta)
}

/**
 * Allows at most one automatic stream-refresh retry per watched channel. Manual Retry always
 * works; the gate only bounds the silent retry so a dead URL never loops.
 */
class RetryGate {
    private var refreshedFor: String? = null

    fun reset() {
        refreshedFor = null
    }

    fun takeAutomaticRefresh(channelId: String): Boolean {
        if (refreshedFor == channelId) return false
        refreshedFor = channelId
        return true
    }
}

/** Test probe reporting live ExoPlayer lifecycle transitions without exposing player internals. */
object PlaybackProbe {
    val activePlayers = MutableStateFlow(0)
    val lastState = MutableStateFlow("idle")

    internal fun playerCreated() {
        activePlayers.value = activePlayers.value + 1
        lastState.value = "created"
    }

    internal fun playerReleased() {
        activePlayers.value = (activePlayers.value - 1).coerceAtLeast(0)
        lastState.value = "released"
    }

    fun update(state: String) {
        lastState.value = state
    }

    fun reset() {
        lastState.value = "idle"
    }
}
