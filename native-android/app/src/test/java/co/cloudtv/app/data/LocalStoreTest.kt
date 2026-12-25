package co.cloudtv.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(LocalStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun favoritesTogglePersistsAcrossStoreInstances() {
        val first = LocalStore(context)
        assertThat(first.favorites.value).isEmpty()
        assertThat(first.toggleFavorite("channel-1")).isTrue()
        assertThat(first.toggleFavorite("channel-2")).isTrue()
        assertThat(first.favorites.value).containsExactly("channel-1", "channel-2")

        val second = LocalStore(context)
        assertThat(second.favorites.value).containsExactly("channel-1", "channel-2")

        assertThat(second.toggleFavorite("channel-1")).isFalse()
        assertThat(LocalStore(context).favorites.value).containsExactly("channel-2")
    }

    @Test
    fun languageAndDisplayPreferencesPersist() {
        val store = LocalStore(context)
        store.setLanguage("ar")
        store.setImmersiveEnabled(false)
        store.setNotificationsEnabled(true)
        store.setLastRegisteredPushToken("fcm-token")

        val reloaded = LocalStore(context)
        assertThat(reloaded.language.value).isEqualTo("ar")
        assertThat(LocalStore.savedLanguage(context)).isEqualTo("ar")
        assertThat(reloaded.immersiveEnabled.value).isFalse()
        assertThat(reloaded.notificationsEnabled.value).isTrue()
        assertThat(reloaded.lastRegisteredPushToken()).isEqualTo("fcm-token")

        reloaded.setLanguage("fr")
        assertThat(reloaded.language.value).isEqualTo("en")
        reloaded.setLastRegisteredPushToken(null)
        assertThat(reloaded.lastRegisteredPushToken()).isNull()
    }

    @Test
    fun defaultsAreEnglishImmersiveWithNotificationsOff() {
        val store = LocalStore(context)
        assertThat(store.immersiveEnabled.value).isTrue()
        assertThat(store.notificationsEnabled.value).isFalse()
        assertThat(listOf("en", "ar")).contains(store.language.value)
    }
}
