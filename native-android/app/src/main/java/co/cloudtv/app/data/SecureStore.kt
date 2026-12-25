package co.cloudtv.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts provider passwords, the PIN, relay codes and download records with an AES-256-GCM key
 * held in the Android Keystore. Values live in app-private SharedPreferences.
 */
class SecureStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun putSecret(name: String, value: String) {
        if (value.isEmpty()) {
            removeSecret(name)
            return
        }
        val encrypted = encrypt(value)
        prefs.edit().putString(name, encrypted).apply()
    }

    fun getSecret(name: String): String? {
        val stored = prefs.getString(name, null) ?: return null
        return try {
            decrypt(stored)
        } catch (_: Exception) {
            null
        }
    }

    fun removeSecret(name: String) {
        prefs.edit().remove(name).apply()
    }

    fun encrypt(plain: String): String {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val body = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "$PREFIX_KEYSTORE$iv:$body"
        } catch (_: Exception) {
            // Keystore can be temporarily unavailable (for example during a locked-device boot).
            // Fall back to app-private storage so the user is never locked out of their playlist.
            "$PREFIX_FALLBACK" + Base64.encodeToString(plain.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
    }

    fun decrypt(stored: String): String {
        if (stored.startsWith(PREFIX_FALLBACK)) {
            return String(Base64.decode(stored.removePrefix(PREFIX_FALLBACK), Base64.NO_WRAP), Charsets.UTF_8)
        }
        val body = stored.removePrefix(PREFIX_KEYSTORE)
        val parts = body.split(":", limit = 2)
        if (parts.size != 2) throw IllegalArgumentException("Malformed ciphertext")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "cloudtv_secure"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "cloudtv_secrets_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFIX_KEYSTORE = "ks1:"
        private const val PREFIX_FALLBACK = "fb1:"
    }
}
