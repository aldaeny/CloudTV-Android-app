package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BackupCodecTest {

    private fun settings(): AppSettings = AppSettings(
        activeAccountId = "acc-1",
        titleLayout = TitleLayout.POSTER_GRID,
        themeMode = ThemeMode.LIGHT,
        tmdbApiKey = "tmdb-secret-key",
        mdblistApiKey = "mdblist-secret-key",
        relayCode = "relay-secret-code",
        backupApiKey = "backup-secret-key",
        xmltvUrl = "https://example.com/epg.xml",
        pinEnabled = true,
        plusLocalTrialStart = 123L,
    )

    @Test
    fun encodeDecode_roundTripsWithoutCredentialsOrSecrets() {
        val accounts = listOf(Account("acc-1", "Home", "provider.com", "user1"))
        val prefs = mapOf(
            "acc-1" to UserPrefs(
                favorites = listOf(FavoriteItem("movies", "10", "Film", addedAt = 1L)),
                history = listOf(HistoryEntry(type = "movie", id = "10", title = "Film", positionMs = 50_000, durationMs = 100_000, updatedAt = 5L)),
                watchedEpisodes = listOf("s:1"),
                hiddenCategories = listOf("live:9"),
                categoryOrder = mapOf("live" to listOf("b", "a")),
            )
        )
        val backup = BackupCodec.build(accounts, prefs, settings())
        val json = BackupCodec.encode(backup)
        assertThat(json).doesNotContain("tmdb-secret-key")
        assertThat(json).doesNotContain("mdblist-secret-key")
        assertThat(json).doesNotContain("relay-secret-code")
        assertThat(json).doesNotContain("backup-secret-key")
        assertThat(json).doesNotContain("password")
        val decoded = BackupCodec.decode(json)
        assertThat(decoded).isNotNull()
        assertThat(decoded!!.accounts).containsExactly(accounts[0])
        assertThat(decoded.settings.xmltvUrl).isEqualTo("https://example.com/epg.xml")
        assertThat(decoded.prefs["acc-1"]?.hiddenCategories).containsExactly("live:9")
        assertThat(decoded.prefs["acc-1"]?.categoryOrder?.get("live")).containsExactly("b", "a").inOrder()
    }

    @Test
    fun decode_rejectsInvalidJson() {
        assertThat(BackupCodec.decode("not json")).isNull()
        assertThat(BackupCodec.decode("[1,2]")).isNull()
    }

    @Test
    fun mergeAccounts_deduplicatesByIdAndHostUsername() {
        val local = listOf(Account("id-1", "Mine", "a.com", "u1"))
        val backup = listOf(
            Account("id-1", "Mine again", "a.com", "u1"),
            Account("id-2", "Same host user", "A.com", "u1"),
            Account("id-3", "Other", "b.com", "u2"),
        )
        val merged = BackupCodec.mergeAccounts(local, backup)
        assertThat(merged.map { it.id }).containsExactly("id-1", "id-3").inOrder()
    }

    @Test
    fun mergePrefs_respectsModeAndPicksNewestHistory() {
        val local = UserPrefs(
            favorites = listOf(FavoriteItem("movies", "1", "A")),
            history = listOf(HistoryEntry(type = "movie", id = "1", title = "A", updatedAt = 10L)),
            watchedEpisodes = listOf("s:1"),
            hiddenCategories = listOf("live:1"),
            categoryOrder = mapOf("live" to listOf("a", "b")),
        )
        val backup = UserPrefs(
            favorites = listOf(FavoriteItem("movies", "2", "B"), FavoriteItem("movies", "1", "A old")),
            history = listOf(
                HistoryEntry(type = "movie", id = "1", title = "A backup", updatedAt = 20L),
                HistoryEntry(type = "movie", id = "2", title = "B", updatedAt = 5L),
            ),
            watchedEpisodes = listOf("s:2"),
            hiddenCategories = listOf("live:2"),
            categoryOrder = mapOf("live" to listOf("b", "a"), "movies" to listOf("x")),
        )
        assertThat(BackupCodec.mergePrefs(local, backup, BackupCodec.MergeMode.PREFER_LOCAL)).isEqualTo(local)
        assertThat(BackupCodec.mergePrefs(local, backup, BackupCodec.MergeMode.PREFER_BACKUP)).isEqualTo(backup)

        val merged = BackupCodec.mergePrefs(local, backup, BackupCodec.MergeMode.MERGE)
        assertThat(merged.favorites.map { it.id }).containsExactly("2", "1")
        assertThat(merged.history.first { it.id == "1" }.title).isEqualTo("A backup")
        assertThat(merged.history.map { it.id }).containsExactly("1", "2")
        assertThat(merged.watchedEpisodes).containsExactly("s:1", "s:2")
        assertThat(merged.hiddenCategories).containsExactly("live:1", "live:2")
        assertThat(merged.categoryOrder["live"]).containsExactly("a", "b").inOrder()
        assertThat(merged.categoryOrder["movies"]).containsExactly("x")
    }

    @Test
    fun mergeSettings_keepsLocalKeysAndAppliesUiSettings() {
        val local = settings()
        val backupSettings = BackupSettings(
            titleLayout = TitleLayout.COMPACT_CARDS,
            channelLayout = ChannelLayout.GRID,
            themeMode = ThemeMode.SYSTEM,
            xmltvUrl = "https://other.example/epg.xml",
        )
        val localWins = BackupCodec.mergeSettings(local, backupSettings, BackupCodec.MergeMode.PREFER_LOCAL)
        assertThat(localWins).isEqualTo(local)
        val applied = BackupCodec.mergeSettings(local, backupSettings, BackupCodec.MergeMode.PREFER_BACKUP)
        assertThat(applied.titleLayout).isEqualTo(TitleLayout.COMPACT_CARDS)
        assertThat(applied.channelLayout).isEqualTo(ChannelLayout.GRID)
        assertThat(applied.themeMode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(applied.xmltvUrl).isEqualTo("https://other.example/epg.xml")
        // Secrets and local-only state are preserved.
        assertThat(applied.tmdbApiKey).isEqualTo("tmdb-secret-key")
        assertThat(applied.relayCode).isEqualTo("relay-secret-code")
        assertThat(applied.activeAccountId).isEqualTo("acc-1")
        assertThat(applied.pinEnabled).isTrue()
    }

    @Test
    fun hasConflicts_detectsDifferentFavoritesAndSettings() {
        val backup = BackupCodec.build(
            emptyList(),
            mapOf("acc-1" to UserPrefs(favorites = listOf(FavoriteItem("movies", "9", "Z")))),
            settings(),
        )
        assertThat(BackupCodec.hasConflicts(emptyMap(), backup, settings())).isTrue()
        val same = BackupCodec.build(emptyList(), emptyMap(), settings().copy(backupApiKey = "different-local-key"))
        assertThat(BackupCodec.hasConflicts(emptyMap(), same, settings())).isFalse()
    }
}
