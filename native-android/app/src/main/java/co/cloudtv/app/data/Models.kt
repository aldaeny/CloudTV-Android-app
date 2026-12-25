package co.cloudtv.app.data

import kotlinx.serialization.Serializable

// ---------- Persisted state ----------

@Serializable
data class Account(
    val id: String,
    val name: String,
    val host: String,
    val username: String,
    val createdAt: Long = 0L,
)

@Serializable
data class UserInfo(
    val auth: Boolean = false,
    val status: String = "",
    val expDate: Long? = null,
    val maxConnections: Int = 1,
    val allowedFormats: List<String> = emptyList(),
    val message: String = "",
    val username: String = "",
) {
    val isExpired: Boolean
        get() {
            val exp = expDate ?: return false
            return exp > 0 && exp * 1000L < System.currentTimeMillis()
        }

    fun daysUntilExpiry(now: Long = System.currentTimeMillis()): Long? {
        val exp = expDate ?: return null
        if (exp <= 0) return null
        return Math.ceil((exp * 1000L - now) / 86_400_000.0).toLong()
    }
}

@Serializable
data class ServerInfo(
    val url: String = "",
    val port: String = "",
    val timezone: String = "",
    val httpsPort: String = "",
)

@Serializable
data class AccountProfile(
    val user: UserInfo = UserInfo(),
    val server: ServerInfo = ServerInfo(),
    val activeBaseUrl: String = "",
)

@Serializable
enum class ChannelLayout { LIST, GRID }

@Serializable
enum class ThemeMode { SYSTEM, DARK, LIGHT }

@Serializable
enum class ChannelSort { DEFAULT, NAME_AZ, FAVOURITES_FIRST, RECENT_FIRST }

@Serializable
data class AppSettings(
    val activeAccountId: String? = null,
    val channelLayout: ChannelLayout = ChannelLayout.LIST,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val showChannelNumbers: Boolean = true,
    val showCurrentProgramme: Boolean = true,
    val epgEnabled: Boolean = true,
    val powerSaving: Boolean = false,
    val pinEnabled: Boolean = false,
    val pinLockOnBackground: Boolean = true,
    val language: String = "en",
    val channelSort: ChannelSort = ChannelSort.DEFAULT,
    val prefillHost: String = "",
)

// ---------- Live Xtream content ----------

@Serializable
data class Category(
    val id: String,
    val name: String,
)

@Serializable
data class LiveChannel(
    val id: String,
    val name: String,
    val icon: String = "",
    val number: Int = 0,
    val categoryId: String = "",
    val epgChannelId: String = "",
    val tvArchive: Boolean = false,
    val tvArchiveDuration: Int = 0,
    val added: Long = 0L,
) {
    /** First one or two letters used when a channel logo is missing or cannot be loaded. */
    val initials: String
        get() {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return name.trim().take(2).uppercase()
            if (words.size == 1) return words[0].take(2).uppercase()
            return (words[0].take(1) + words[1].take(1)).uppercase()
        }
}

@Serializable
data class LibraryCache(
    val fetchedAt: Long = 0L,
    val categories: List<Category> = emptyList(),
    val channels: List<LiveChannel> = emptyList(),
) {
    val isEmpty: Boolean get() = channels.isEmpty()

    companion object {
        const val MAX_AGE_MS = 6L * 60 * 60 * 1000
    }
}

// ---------- Per-account live preferences ----------

@Serializable
data class FavoriteItem(
    val id: String,
    val name: String,
    val image: String = "",
    val addedAt: Long = 0L,
)

@Serializable
data class RecentChannel(
    val id: String,
    val name: String,
    val image: String = "",
    val watchedAt: Long = 0L,
)

@Serializable
data class UserPrefs(
    val favorites: List<FavoriteItem> = emptyList(),
    val history: List<RecentChannel> = emptyList(),
    val hiddenCategories: List<String> = emptyList(),
    val categoryOrder: List<String> = emptyList(),
)

// ---------- EPG ----------

@Serializable
data class EpgProgramme(
    val title: String,
    val description: String = "",
    val startMs: Long,
    val stopMs: Long,
    val hasArchive: Boolean = false,
) {
    val durationMinutes: Int
        get() = ((stopMs - startMs) / 60000L).toInt().coerceAtLeast(1)

    fun isOnNow(now: Long = System.currentTimeMillis()): Boolean = now in startMs until stopMs

    fun isEnded(now: Long = System.currentTimeMillis()): Boolean = stopMs <= now

    fun progress(now: Long = System.currentTimeMillis()): Float {
        if (stopMs <= startMs) return 0f
        return ((now - startMs).toFloat() / (stopMs - startMs).toFloat()).coerceIn(0f, 1f)
    }
}
