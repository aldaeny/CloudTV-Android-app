package co.cloudtv.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.AppContainer
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.data.local.AppLanguage
import co.cloudtv.app.data.local.ThemeMode
import co.cloudtv.app.ui.components.CloudActionPill
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography
import kotlinx.coroutines.launch

/**
 * Settings in the same identity: language (Arabic / English), appearance (dark / light),
 * display mode, about and reset local preferences. Language and theme changes apply
 * immediately and are persisted.
 */
@Composable
fun SettingsScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val playerState by container.playerManager.state.collectAsStateWithLifecycle()
    val language by container.appearance.language.collectAsStateWithLifecycle()
    val themeMode by container.appearance.themeMode.collectAsStateWithLifecycle()
    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(CloudColors.ScreenBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(CloudDimensions.screenPaddingH)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(CloudDimensions.spaceL),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = CloudTypography.displayTitle,
            color = CloudColors.TextPrimary,
        )

        // Language: Arabic (RTL) or English (LTR).
        SettingsCard(testTag = "language_card") {
            Text(
                text = stringResource(R.string.settings_language),
                style = CloudTypography.title,
                color = CloudColors.TextPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS)) {
                AppLanguage.entries.forEach { option ->
                    SettingsPill(
                        label = stringResource(
                            if (option == AppLanguage.ARABIC) R.string.language_arabic else R.string.language_english,
                        ),
                        selected = language == option,
                        onClick = { container.appearance.setLanguage(option) },
                        testTag = "language_${option.tag}",
                    )
                }
            }
        }

        // Appearance: dark identity or the light counterpart.
        SettingsCard(testTag = "theme_card") {
            Text(
                text = stringResource(R.string.settings_theme),
                style = CloudTypography.title,
                color = CloudColors.TextPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS)) {
                ThemeMode.entries.forEach { option ->
                    SettingsPill(
                        label = stringResource(
                            if (option == ThemeMode.DARK) R.string.theme_dark else R.string.theme_light,
                        ),
                        selected = themeMode == option,
                        onClick = { container.appearance.setThemeMode(option) },
                        testTag = "theme_${option.name.lowercase()}",
                    )
                }
            }
        }

        // More options: the section that replaces the Home hero's old three-dot button.
        // It now hosts the display-mode choice (the former Aspect control) here in Settings.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_more_options"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .background(CloudColors.ActiveRed),
            )
            Spacer(Modifier.width(CloudDimensions.spaceS))
            Text(
                text = stringResource(R.string.settings_more_options),
                style = CloudTypography.title,
                color = CloudColors.TextPrimary,
            )
        }

        // Display mode preference: proportional ZOOM by default, persisted across restarts.
        SettingsCard(testTag = "display_mode_card") {
            Text(
                text = stringResource(R.string.settings_display),
                style = CloudTypography.title,
                color = CloudColors.TextPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CloudDimensions.spaceS)) {
                co.cloudtv.app.player.DisplayMode.entries.forEach { mode ->
                    val selected = playerState.displayMode == mode
                    SettingsPill(
                        label = stringResource(mode.labelRes),
                        selected = selected,
                        onClick = {
                            container.playerManager.setDisplayMode(mode)
                            scope.launch { container.prefs.setDisplayMode(mode) }
                        },
                        testTag = "mode_${mode.name.lowercase()}",
                    )
                }
            }
        }

        // About: the official CLOUDTV icon and the app name, matching the launcher.
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_square),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(percent = 26)),
                )
                Spacer(Modifier.width(CloudDimensions.spaceM))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = CloudTypography.title,
                        color = CloudColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.settings_about),
                        style = CloudTypography.cardSubtitle,
                        color = CloudColors.TextSecondary,
                    )
                }
            }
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
            containerColor = CloudColors.DialogSurface,
            titleContentColor = CloudColors.TextPrimary,
            textContentColor = CloudColors.TextSecondary,
        )
    }
}

@Composable
private fun SettingsCard(
    testTag: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .clip(CloudShapes.channelCard)
            .background(CloudColors.SearchFieldFill)
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.channelCard)
            .padding(CloudDimensions.spaceL)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalArrangement = Arrangement.spacedBy(CloudDimensions.spaceM),
    ) {
        content()
    }
}

@Composable
private fun SettingsPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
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
            .clickable(onClick = onClick)
            .padding(horizontal = CloudDimensions.spaceL, vertical = CloudDimensions.spaceS)
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = CloudTypography.pillLabel,
            color = if (selected) CloudColors.TextPrimary else CloudColors.TextSecondary,
        )
    }
}
