package co.cloudtv.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import co.cloudtv.app.CloudTvApp
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** Confirms the built debug app can read the live CLOUDTV CMS with its configured endpoint/key. */
@RunWith(AndroidJUnit4::class)
class CloudTvApiInstrumentedTest {
    @Test
    fun debugBuildLoadsTheLiveCloudTvCatalog() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as CloudTvApp
        val catalog = runBlocking { app.container.repository.loadCatalog(forceRefresh = true).getOrThrow() }

        assertThat(catalog.channels).isNotEmpty()
        assertThat(catalog.playableChannels).isNotEmpty()
        assertThat(catalog.channels.any { it.category.equals(Catalog.CATEGORY_SPORTS, ignoreCase = true) }).isTrue()
        assertThat(catalog.channels.none { !it.isActive }).isTrue()
    }
}
