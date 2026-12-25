package co.cloudtv.app.util

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import co.cloudtv.app.R
import co.cloudtv.app.data.LocalStore
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocaleResourcesTest {

    private val originalLocale: Locale = Locale.getDefault()

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun arabicLocaleAppliesRtlAndArabicStrings() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val arabic = LocaleManager.wrap(base, LocalStore.LANGUAGE_ARABIC)

        assertThat(arabic.resources.configuration.layoutDirection).isEqualTo(View.LAYOUT_DIRECTION_RTL)
        assertThat(arabic.getString(R.string.nav_home)).isEqualTo("الرئيسية")
        assertThat(arabic.getString(R.string.nav_live)).isEqualTo("البث المباشر")
        assertThat(arabic.getString(R.string.live_title)).isEqualTo("البث المباشر")
        assertThat(arabic.getString(R.string.settings_title)).isEqualTo("الإعدادات")
        assertThat(arabic.getString(R.string.player_buffering)).isEqualTo("جارٍ التحميل…")
        assertThat(arabic.getString(R.string.player_quality_auto)).isEqualTo("تلقائي")
        assertThat(arabic.getString(R.string.sports_schedule_empty_message)).contains("CLOUDTV")
        assertThat(arabic.getString(R.string.live_subtitle_channels, 36)).contains("قناة")
        assertThat(arabic.getString(R.string.player_retrying, 1, 2)).contains("من")
    }

    @Test
    fun englishLocaleAppliesLtrAndEnglishStrings() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val english = LocaleManager.wrap(base, LocalStore.LANGUAGE_ENGLISH)

        assertThat(english.resources.configuration.layoutDirection).isEqualTo(View.LAYOUT_DIRECTION_LTR)
        assertThat(english.getString(R.string.nav_home)).isEqualTo("Home")
        assertThat(english.getString(R.string.nav_live)).isEqualTo("Live TV")
        assertThat(english.getString(R.string.live_title)).isEqualTo("Live TV")
        assertThat(english.getString(R.string.settings_title)).isEqualTo("Settings")
        assertThat(english.getString(R.string.player_buffering)).isEqualTo("Buffering…")
        assertThat(english.getString(R.string.player_quality_auto)).isEqualTo("Auto")
        assertThat(english.getString(R.string.player_retrying, 1, 2)).contains("attempt 1 of 2")
    }

    @Test
    fun keyUserFacingStringsAreTranslatedForArabic() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val english = LocaleManager.wrap(base, LocalStore.LANGUAGE_ENGLISH)
        val arabic = LocaleManager.wrap(base, LocalStore.LANGUAGE_ARABIC)

        val keys = listOf(
            R.string.nav_home,
            R.string.nav_sports,
            R.string.nav_settings,
            R.string.action_search,
            R.string.action_retry,
            R.string.action_watch_live,
            R.string.live_title,
            R.string.live_filter_favorites,
            R.string.live_unavailable,
            R.string.home_live_now,
            R.string.home_categories_title,
            R.string.sports_title,
            R.string.sports_schedule_title,
            R.string.sports_schedule_empty_message,
            R.string.settings_language_title,
            R.string.settings_notifications_title,
            R.string.settings_immersive_title,
            R.string.player_buffering,
            R.string.player_quality,
            R.string.player_subtitles,
            R.string.player_error_offline_title,
            R.string.player_error_network_message,
            R.string.player_error_session_title,
            R.string.tv_live_select_hint,
            R.string.state_empty_title,
        )
        keys.forEach { key ->
            val en = english.getString(key)
            val ar = arabic.getString(key)
            assertThat(ar).isNotEqualTo(en)
            assertThat(ar).isNotEmpty()
        }
    }
}
