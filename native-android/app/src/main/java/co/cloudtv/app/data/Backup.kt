package co.cloudtv.app.data

/** Export/import of user data without any provider credentials. */
object BackupCodec {

    enum class MergeMode { PREFER_LOCAL, PREFER_BACKUP, MERGE }

    fun build(accounts: List<Account>, prefsByAccount: Map<String, UserPrefs>, settings: AppSettings): AppBackup {
        return AppBackup(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            accounts = accounts.map { it.copy() },
            prefs = prefsByAccount,
            settings = BackupSettings(
                titleLayout = settings.titleLayout,
                channelLayout = settings.channelLayout,
                themeMode = settings.themeMode,
                showPosterTitles = settings.showPosterTitles,
                posterShadow = settings.posterShadow,
                metadataEnabled = settings.metadataEnabled,
                epgEnabled = settings.epgEnabled,
                batterySaver = settings.batterySaver,
                autoplayNextEpisode = settings.autoplayNextEpisode,
                backgroundAudio = settings.backgroundAudio,
                pipEnabled = settings.pipEnabled,
                xmltvUrl = settings.xmltvUrl,
            ),
        )
    }

    fun encode(backup: AppBackup): String = AppJson.encodeToString(AppBackup.serializer(), backup)

    fun decode(json: String): AppBackup? {
        return try {
            AppJson.decodeFromString(AppBackup.serializer(), json.trim())
        } catch (_: Exception) {
            null
        }
    }

    fun mergeAccounts(local: List<Account>, backup: List<Account>): List<Account> {
        val result = local.toMutableList()
        for (account in backup) {
            val existing = result.firstOrNull { it.id == account.id }
                ?: result.firstOrNull { it.host.equals(account.host, ignoreCase = true) && it.username == account.username }
            if (existing == null) result.add(account)
        }
        return result
    }

    fun mergeSettings(local: AppSettings, backup: BackupSettings, mode: MergeMode): AppSettings {
        if (mode == MergeMode.PREFER_LOCAL) return local
        return local.copy(
            titleLayout = backup.titleLayout,
            channelLayout = backup.channelLayout,
            themeMode = backup.themeMode,
            showPosterTitles = backup.showPosterTitles,
            posterShadow = backup.posterShadow,
            metadataEnabled = backup.metadataEnabled,
            epgEnabled = backup.epgEnabled,
            batterySaver = backup.batterySaver,
            autoplayNextEpisode = backup.autoplayNextEpisode,
            backgroundAudio = backup.backgroundAudio,
            pipEnabled = backup.pipEnabled,
            xmltvUrl = backup.xmltvUrl,
        )
    }

    fun mergePrefs(local: UserPrefs, backup: UserPrefs, mode: MergeMode): UserPrefs = when (mode) {
        MergeMode.PREFER_LOCAL -> local
        MergeMode.PREFER_BACKUP -> backup
        MergeMode.MERGE -> UserPrefs(
            favorites = (local.favorites + backup.favorites)
                .distinctBy { it.type to it.id }
                .sortedByDescending { it.addedAt },
            history = mergeHistory(local.history, backup.history),
            watchedEpisodes = (local.watchedEpisodes + backup.watchedEpisodes).distinct(),
            hiddenCategories = (local.hiddenCategories + backup.hiddenCategories).distinct(),
            categoryOrder = backup.categoryOrder + local.categoryOrder,
        )
    }

    private fun mergeHistory(local: List<HistoryEntry>, backup: List<HistoryEntry>): List<HistoryEntry> {
        val merged = LinkedHashMap<String, HistoryEntry>()
        for (entry in local + backup) {
            val existing = merged[entry.key]
            if (existing == null || entry.updatedAt > existing.updatedAt) {
                merged[entry.key] = entry
            }
        }
        return merged.values.sortedByDescending { it.updatedAt }
    }

    fun hasConflicts(localPrefs: Map<String, UserPrefs>, backup: AppBackup, localSettings: AppSettings): Boolean {
        for ((accountId, backupPrefs) in backup.prefs) {
            val local = localPrefs[accountId] ?: UserPrefs()
            if (local.favorites.map { it.type to it.id }.toSet() != backupPrefs.favorites.map { it.type to it.id }.toSet()) return true
            if (local.history.isNotEmpty() && backupPrefs.history.isNotEmpty() && local.history != backupPrefs.history) return true
            if (local.watchedEpisodes.toSet() != backupPrefs.watchedEpisodes.toSet()) return true
        }
        return localSettings.titleLayout != backup.settings.titleLayout ||
            localSettings.channelLayout != backup.settings.channelLayout ||
            localSettings.themeMode != backup.settings.themeMode
    }
}
