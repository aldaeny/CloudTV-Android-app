package co.cloudtv.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.cloudtv.app.data.CatalogError
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.QaFixture
import co.cloudtv.app.player.FitMode
import co.cloudtv.app.player.PlayerScreen
import co.cloudtv.app.player.PlayerUiState
import co.cloudtv.app.player.PlayerError
import co.cloudtv.app.player.StreamKind
import co.cloudtv.app.player.TrackChoice
import co.cloudtv.app.player.VideoInfo
import co.cloudtv.app.ui.AppUiState
import co.cloudtv.app.ui.ErrorState
import co.cloudtv.app.ui.LiveScreen
import co.cloudtv.app.ui.LoadingState
import co.cloudtv.app.ui.UiSettings
import co.cloudtv.app.ui.theme.CloudTvTheme
import co.cloudtv.app.ui.theme.LocalIsTv
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun richState(): PlayerUiState = PlayerUiState(
        channelId = "s1",
        channelName = "Sports One HD",
        categoryName = "Sports",
        streamKind = StreamKind.HLS,
        video = VideoInfo(
            width = 1920,
            height = 1080,
            frameRate = 50f,
            bitrate = 4_500_000,
            videoCodec = "HEVC (H.265)",
            audioCodec = "AAC",
            mimeType = "video/hevc",
        ),
        isBuffering = false,
        isPlaying = true,
        audioTracks = listOf(
            TrackChoice(0, 0, "English"),
            TrackChoice(0, 1, "Arabic"),
        ),
        textTracks = listOf(TrackChoice(1, 0, "French")),
        selectedAudioLabel = "English",
        selectedTextLabel = "",
        fitMode = FitMode.FIT,
        queueIndex = 0,
        queueSize = 2,
        controlsVisible = true,
    )

    private fun setPlayer(
        state: PlayerUiState,
        keepControlsVisible: Boolean = true,
        onClose: () -> Unit = {},
        onRetry: () -> Unit = {},
        onPlayPause: () -> Unit = {},
        onPrevious: () -> Unit = {},
        onNext: () -> Unit = {},
        onToggleLock: () -> Unit = {},
        onUnlock: () -> Unit = {},
        onFitModeChange: (FitMode) -> Unit = {},
        onSelectAudio: (TrackChoice) -> Unit = {},
        onSelectText: (TrackChoice?) -> Unit = {},
    ) {
        composeRule.setContent {
            CloudTvTheme(darkTheme = true) {
                PlayerScreen(
                    state = state,
                    player = null,
                    keepControlsVisible = keepControlsVisible,
                    onClose = onClose,
                    onRetry = onRetry,
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleLock = onToggleLock,
                    onUnlock = onUnlock,
                    onFitModeChange = onFitModeChange,
                    onSelectAudio = onSelectAudio,
                    onSelectText = onSelectText,
                )
            }
        }
    }

    private fun textExists(text: String, substring: Boolean = false): Boolean =
        composeRule.onAllNodesWithText(text, substring = substring)
            .fetchSemanticsNodes().isNotEmpty()

    @Test
    fun portraitPlayerShowsChannelBadgeMeasuredQualityAndCenterControls() {
        var nextClicks = 0
        setPlayer(richState(), onNext = { nextClicks++ })
        composeRule.onNodeWithTag("player_portrait").assertExists()
        assertThat(textExists("Sports One HD")).isTrue()
        assertThat(textExists("LIVE • 1080P • 50FPS")).isTrue()
        composeRule.onNodeWithContentDescription("Pause").assertExists()
        composeRule.onNodeWithContentDescription("Previous channel").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Next channel").performClick()
        assertThat(nextClicks).isEqualTo(1)
        composeRule.onNodeWithText("Tracks").assertExists()
        composeRule.onNodeWithText("Fit").assertExists()
        composeRule.onNodeWithText("Info").assertExists()
        composeRule.onNodeWithText("Lock").assertExists()
    }

    @Test
    fun playPauseCallsCallback() {
        var toggles = 0
        setPlayer(richState(), onPlayPause = { toggles++ })
        composeRule.onNodeWithContentDescription("Pause").performClick()
        assertThat(toggles).isEqualTo(1)
    }

    @Test
    fun tracksPanelListsRealTracksAndAppliesSelection() {
        var selectedAudio: TrackChoice? = null
        var textSelectionCalled = false
        var selectedText: TrackChoice? = null
        setPlayer(
            richState().copy(isPlaying = false),
            onSelectAudio = { selectedAudio = it },
            onSelectText = {
                textSelectionCalled = true
                selectedText = it
            },
        )
        composeRule.onNodeWithText("Tracks").performClick()
        assertThat(textExists("Audio")).isTrue()
        assertThat(textExists("Subtitles")).isTrue()
        assertThat(textExists("French")).isTrue()
        assertThat(textExists("Off")).isTrue()
        composeRule.onNodeWithText("Arabic").performClick()
        assertThat(selectedAudio?.label).isEqualTo("Arabic")

        composeRule.onNodeWithText("Tracks").performClick()
        composeRule.onNodeWithText("Off").performClick()
        assertThat(textSelectionCalled).isTrue()
        assertThat(selectedText).isNull()

        composeRule.onNodeWithText("Tracks").performClick()
        composeRule.onNodeWithText("French").performClick()
        assertThat(selectedText?.label).isEqualTo("French")
    }

    @Test
    fun tracksPanelReportsWhenStreamHasNoTracks() {
        setPlayer(
            richState().copy(
                isPlaying = false,
                audioTracks = emptyList(),
                textTracks = emptyList(),
                selectedAudioLabel = "",
            )
        )
        composeRule.onNodeWithText("Tracks").performClick()
        assertThat(textExists("No audio tracks reported by this stream.")).isTrue()
        assertThat(textExists("No subtitle tracks reported by this stream.")).isTrue()
    }

    @Test
    fun fitPanelCyclesModesAndCallsCallback() {
        var chosen: FitMode? = null
        setPlayer(richState().copy(isPlaying = false), onFitModeChange = { chosen = it })
        composeRule.onNodeWithText("Fit").performClick()
        assertThat(textExists("Aspect ratio")).isTrue()
        assertThat(textExists("Stretch")).isTrue()
        composeRule.onNodeWithText("Fill").performClick()
        assertThat(chosen).isEqualTo(FitMode.FILL)
    }

    @Test
    fun infoPanelShowsOnlyMeasuredStreamFacts() {
        setPlayer(richState().copy(isPlaying = false))
        composeRule.onNodeWithText("Info").performClick()
        assertThat(textExists("Stream info")).isTrue()
        assertThat(textExists("1920×1080")).isTrue()
        assertThat(textExists("50 fps")).isTrue()
        assertThat(textExists("4.5 Mbps")).isTrue()
        assertThat(textExists("HEVC (H.265)")).isTrue()
        assertThat(textExists("AAC")).isTrue()
        assertThat(textExists("HLS")).isTrue()
        assertThat(textExists("Position")).isTrue()
        assertThat(textExists("Channel 1 of 2")).isTrue()
    }

    @Test
    fun infoPanelReportsNotReportedForMissingFacts() {
        setPlayer(richState().copy(isPlaying = false, video = VideoInfo(), streamKind = null))
        composeRule.onNodeWithText("Info").performClick()
        assertThat(textExists("1920×1080")).isFalse()
        assertThat(textExists("Not reported")).isTrue()
        composeRule.onNodeWithContentDescription("Close").performClick()
        assertThat(textExists("Stream info")).isFalse()
    }

    @Test
    fun errorStateShowsRetryAndCloseCallbacks() {
        var retries = 0
        var closes = 0
        setPlayer(
            richState().copy(
                isPlaying = false,
                isBuffering = false,
                error = PlayerError.UNAVAILABLE,
            ),
            onRetry = { retries++ },
            onClose = { closes++ },
        )
        assertThat(textExists("Couldn't play this stream")).isTrue()
        assertThat(textExists("This channel has no playable stream URL.")).isTrue()
        composeRule.onNodeWithText("Retry").performClick()
        assertThat(retries).isEqualTo(1)
        composeRule.onNodeWithText("Close").performClick()
        assertThat(closes).isEqualTo(1)
    }

    @Test
    fun bufferingAndReconnectingStatesAreVisible() {
        val state = mutableStateOf(richState().copy(isPlaying = false, isBuffering = true, reconnecting = false))
        composeRule.setContent {
            CloudTvTheme(darkTheme = true) {
                PlayerScreen(state = state.value, player = null, keepControlsVisible = true)
            }
        }
        assertThat(textExists("Buffering…")).isTrue()
        composeRule.runOnIdle {
            state.value = state.value.copy(reconnecting = true)
        }
        assertThat(textExists("Reconnecting…")).isTrue()
    }

    @Test
    fun lockHidesControlsAndShowsVisibleUnlock() {
        var unlocks = 0
        setPlayer(
            richState().copy(isPlaying = true, locked = true, controlsVisible = true),
            onUnlock = { unlocks++ },
        )
        assertThat(textExists("Tap to unlock")).isTrue()
        assertThat(textExists("Tracks")).isFalse()
        assertThat(textExists("Sports One HD")).isFalse()
        composeRule.onNodeWithContentDescription("Close player").assertDoesNotExist()
        composeRule.onNodeWithText("Tap to unlock").performClick()
        assertThat(unlocks).isEqualTo(1)
    }

    @Test
    fun lockButtonLocksControls() {
        var locks = 0
        setPlayer(richState().copy(isPlaying = true), onToggleLock = { locks++ })
        composeRule.onNodeWithText("Lock").performClick()
        assertThat(locks).isEqualTo(1)
    }

    @Test
    fun hiddenControlsHideOverlaysButKeepVideoSurface() {
        setPlayer(richState().copy(isPlaying = true, controlsVisible = false), keepControlsVisible = false)
        composeRule.onNodeWithTag("player_portrait").assertExists()
        assertThat(textExists("Tracks")).isFalse()
        composeRule.onNodeWithContentDescription("Close player").assertDoesNotExist()
    }

    @Test
    fun landscapeLayoutUsesLandscapeOverlay() {
        composeRule.setContent {
            CloudTvTheme(darkTheme = true) {
                Box(modifier = Modifier.requiredSize(800.dp, 400.dp)) {
                    PlayerScreen(
                        state = richState(),
                        player = null,
                        keepControlsVisible = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("player_landscape").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("player_landscape").assertExists()
    }

    @Test
    fun offlineErrorStateShowsRetryAndInvokesCallback() {
        var retried = 0
        composeRule.setContent {
            CloudTvTheme(darkTheme = true) {
                ErrorState(error = CatalogError.Offline, onRetry = { retried++ })
            }
        }
        assertThat(textExists("You are offline")).isTrue()
        composeRule.onNodeWithText("Try again").performClick()
        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun loadingStateShowsCloudTvBranding() {
        composeRule.setContent {
            CloudTvTheme(darkTheme = true) {
                LoadingState()
            }
        }
        assertThat(textExists("Loading CLOUDTV…")).isTrue()
        assertThat(textExists("CLOUDTV")).isTrue()
    }

    @Test
    fun tvLiveScreenAutofocusesFirstCategory() {
        val state = AppUiState(
            catalog = CatalogState.Ready(QaFixture.catalog()),
            favorites = emptySet(),
            settings = UiSettings(),
        )
        composeRule.setContent {
            CloudTvTheme(darkTheme = true) {
                CompositionLocalProvider(LocalIsTv provides true) {
                    LiveScreen(
                        state = state,
                        onRefresh = {},
                        onOpenCategory = {},
                        onOpenFavorites = {},
                        onOpenSettings = {},
                        onQuickPlay = {},
                    )
                }
            }
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(isFocused(), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
