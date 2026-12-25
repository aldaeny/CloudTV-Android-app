package co.cloudtv.app.data

import android.content.Context
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** JSON file persistence in the app's private storage; secrets go through [SecureStore]. */
class AppStore(context: Context, private val secure: SecureStore) {

    private val appContext = context.applicationContext
    private val filesDir: File = appContext.filesDir
    private val prefs = appContext.getSharedPreferences(LANGUAGE_PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun loadSettings(): AppSettings = readJson(File(filesDir, "settings.json"), AppSettings.serializer()) ?: AppSettings()

    @Synchronized
    fun saveSettings(settings: AppSettings) {
        writeJson(File(filesDir, "settings.json"), AppSettings.serializer(), settings)
        prefs.edit().putString(KEY_LANGUAGE, settings.language).apply()
    }

    @Synchronized
    fun loadAccounts(): List<Account> =
        readJson(File(filesDir, "accounts.json"), ListSerializer(Account.serializer())) ?: emptyList()

    @Synchronized
    fun saveAccounts(accounts: List<Account>) {
        writeJson(File(filesDir, "accounts.json"), ListSerializer(Account.serializer()), accounts)
    }

    fun setPassword(accountId: String, password: String) = secure.putSecret(passwordKey(accountId), password)

    fun getPassword(accountId: String): String? = secure.getSecret(passwordKey(accountId))

    fun removePassword(accountId: String) = secure.removeSecret(passwordKey(accountId))

    @Synchronized
    fun loadCache(accountId: String): LibraryCache? =
        readJson(cacheFile(accountId), LibraryCache.serializer())

    @Synchronized
    fun saveCache(accountId: String, cache: LibraryCache) {
        writeJson(cacheFile(accountId), LibraryCache.serializer(), cache)
    }

    @Synchronized
    fun deleteCache(accountId: String) {
        cacheFile(accountId).delete()
    }

    @Synchronized
    fun loadPrefs(accountId: String): UserPrefs =
        readJson(prefsFile(accountId), UserPrefs.serializer()) ?: UserPrefs()

    @Synchronized
    fun savePrefs(accountId: String, prefs: UserPrefs) {
        writeJson(prefsFile(accountId), UserPrefs.serializer(), prefs)
    }

    @Synchronized
    fun deletePrefs(accountId: String) {
        prefsFile(accountId).delete()
    }

    @Synchronized
    fun loadProfile(accountId: String): AccountProfile? =
        readJson(File(filesDir, "profile_$accountId.json"), AccountProfile.serializer())

    @Synchronized
    fun saveProfile(accountId: String, profile: AccountProfile) {
        writeJson(File(filesDir, "profile_$accountId.json"), AccountProfile.serializer(), profile)
    }

    @Synchronized
    fun loadDownloads(): List<DownloadRecord> {
        val file = File(appPrivate(filesDir), "downloads.dat")
        if (!file.exists()) return emptyList()
        return try {
            val json = secure.decrypt(file.readText())
            AppJson.decodeFromString(ListSerializer(DownloadRecord.serializer()), json)
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveDownloads(records: List<DownloadRecord>) {
        val json = AppJson.encodeToString(ListSerializer(DownloadRecord.serializer()), records)
        try {
            atomicWrite(File(appPrivate(filesDir), "downloads.dat"), secure.encrypt(json))
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun loadXmltv(): XmltvData? = readJson(File(filesDir, "xmltv.json"), XmltvData.serializer())

    @Synchronized
    fun saveXmltv(data: XmltvData) {
        writeJson(File(filesDir, "xmltv.json"), XmltvData.serializer(), data)
    }

    fun savePin(pin: String) = secure.putSecret(KEY_PIN, pin)

    fun getPin(): String? = secure.getSecret(KEY_PIN)

    fun clearPin() = secure.removeSecret(KEY_PIN)

    fun backupDirectory(): File {
        val dir = File(filesDir, "backup")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun writeBackupFile(name: String, json: String): File {
        val file = File(backupDirectory(), name)
        file.writeText(json)
        return file
    }

    fun savedLanguage(): String? = prefs.getString(KEY_LANGUAGE, null)

    fun saveLanguage(language: String) {
        prefs.edit().putString(KEY_LANGUAGE, language).apply()
    }

    private fun cacheFile(accountId: String) = File(filesDir, "cache_$accountId.json")
    private fun prefsFile(accountId: String) = File(filesDir, "prefs_$accountId.json")
    private fun passwordKey(accountId: String) = "pw_$accountId"
    private fun appPrivate(dir: File) = dir

    private fun <T> readJson(file: File, serializer: KSerializer<T>): T? {
        if (!file.exists()) return null
        return try {
            AppJson.decodeFromString(serializer, file.readText())
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> writeJson(file: File, serializer: KSerializer<T>, value: T) {
        try {
            AtomicFiles.write(file, AppJson.encodeToString(serializer, value))
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val LANGUAGE_PREFS = "cloudtv_prefs"
        private const val KEY_LANGUAGE = "language"
        const val KEY_PIN = "app_pin"
        const val LANGUAGE_EN = "en"
        const val LANGUAGE_AR = "ar"

        fun atomicWrite(file: File, content: String) = AtomicFiles.write(file, content)
    }
}

object AtomicFiles {
    fun write(file: File, content: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(file)) {
            file.writeText(content)
            tmp.delete()
        }
    }
}
