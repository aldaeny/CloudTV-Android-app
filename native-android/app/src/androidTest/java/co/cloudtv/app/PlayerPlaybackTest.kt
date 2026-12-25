package co.cloudtv.app

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.cloudtv.app.data.QaFixture
import co.cloudtv.app.player.PlaybackProbe
import co.cloudtv.app.player.PlayerActivity
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerPlaybackTest {

    private fun waitUntil(timeoutMs: Long, description: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(250)
        }
        throw AssertionError(
            "Timed out after ${timeoutMs}ms waiting for $description " +
                "(state=${PlaybackProbe.lastState.value}, active=${PlaybackProbe.activePlayers.value})"
        )
    }

    @Test
    fun playerStartsStreamSwitchesChannelReusesSingleSessionAndReleasesOnLeave() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context as CloudTvApp
        app.container.repository.applyQaCatalog(QaFixture.catalog())
        val intent = PlayerActivity.intent(context, QaFixture.SPORTS_ONE_ID, keepControls = true).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val scenario = ActivityScenario.launch<PlayerActivity>(intent)
        try {
            waitUntil(60_000, "first channel playback") {
                PlaybackProbe.lastState.value == "playing" || PlaybackProbe.lastState.value == "error"
            }
            assertThat(PlaybackProbe.lastState.value).isEqualTo("playing")
            assertThat(PlaybackProbe.activePlayers.value).isEqualTo(1)
            assertThat(app.container.repository.lastPlayedChannelId.value).isEqualTo(QaFixture.SPORTS_ONE_ID)

            scenario.onActivity { activity ->
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CHANNEL_UP))
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CHANNEL_UP))
            }
            waitUntil(60_000, "next channel playback after switching") {
                app.container.repository.lastPlayedChannelId.value == QaFixture.SPORTS_TWO_ID &&
                    (PlaybackProbe.lastState.value == "playing" || PlaybackProbe.lastState.value == "error")
            }
            assertThat(PlaybackProbe.lastState.value).isEqualTo("playing")
            assertThat(PlaybackProbe.activePlayers.value).isEqualTo(1)
        } finally {
            scenario.close()
        }
        waitUntil(5_000, "player release on leaving") { PlaybackProbe.activePlayers.value == 0 }
        assertThat(PlaybackProbe.lastState.value).isEqualTo("released")
    }
}
