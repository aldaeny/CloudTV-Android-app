package co.cloudtv.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.ui.components.CloudActionPill
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography
import kotlinx.coroutines.launch

/** Minimal settings in the same identity: display mode, about, reset local preferences. */
@Composable
fun SettingsScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val playerState by container.playerManager.state.collectAsStateWithLifecycle()
    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .statusBarsPadding()
            .padding(CloudDimensions.screenPaddingH)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(CloudDimensions.spaceL),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = CloudTypography.displayTitle,
            color = CloudColors.TextPrimary,
        )

        // Display mode preference
        Column(
            Modifier
                .clip(CloudShapes.channelCard)
                .background(CloudColors.SearchFieldFill)
                .border(1.dp, CloudColors.BorderSoft, CloudShapes.channelCard)
                .padding(CloudDimensions.spaceL)
                .testTag("display_mode_card"),
            verticalArrangement = Arrangement.spacedBy(CloudDimensions.spaceM),
        ) {
            Text(
                text = stringResource(R.string.settings_display),
                style = CloudTypography.title,
                color = CloudColors.TextPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS)) {
                co.cloudtv.app.player.DisplayMode.entries.forEach { mode ->
                    val selected = playerState.displayMode == mode
                    Column(
                        modifier = Modifier
                            .clip(CloudShapes.pill)
                            .background(
                                if (selected) CloudColors.ActiveRed.copy(alpha = 0.25f)
                                else CloudColors.SearchFieldFill,
                            )
                            .border(
                                1.dp,
                                if (selected) CloudColors.BorderFocus else CloudColors.BorderSoft,
                                CloudShapes.pill,
                            )
                            .clickable {
                                container.playerManager.setDisplayMode(mode)
                                scope.launch { container.prefs.setDisplayMode(mode) }
                            }
                            .padding(horizontal = CloudDimensions.spaceL, vertical = CloudDimensions.spaceS)
                            .testTag("mode_${mode.name.lowercase()}"),
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            style = CloudTypography.pillLabel,
                            color = if (selected) CloudColors.TextPrimary else CloudColors.TextSecondary,
                        )
                    }
                }
            }
        }

        // About
        Column(
            Modifier
                .clip(CloudShapes.channelCard)
                .background(CloudColors.SearchFieldFill)
                .border(1.dp, CloudColors.BorderSoft, CloudShapes.channelCard)
                .padding(CloudDimensions.spaceL),
            verticalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS),
        ) {
            Text(
                text = stringResource(R.string.settings_about),
                style = CloudTypography.title,
                color = CloudColors.TextPrimary,
            )
            Text(
                text = "${stringResource(R.string.settings_version)} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = CloudTypography.cardSubtitle,
                color = CloudColors.TextSecondary,
            )
        }

        CloudActionPill(
            icon = Icons.Rounded.RestartAlt,
            label = stringResource(R.string.settings_reset),
            onClick = { showResetDialog = true },
            modifier = Modifier.testTag("reset_prefs"),
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset)) },
            text = { Text(stringResource(R.string.settings_reset_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    scope.launch { container.resetPreferences() }
                }) { Text(stringResource(R.string.settings_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.settings_cancel))
                }
            },
            containerColor = Color(0xFF14141A),
            titleContentColor = CloudColors.TextPrimary,
            textContentColor = CloudColors.TextSecondary,
        )
    }
}
