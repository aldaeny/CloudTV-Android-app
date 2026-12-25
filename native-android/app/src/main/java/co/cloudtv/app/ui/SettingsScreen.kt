package co.cloudtv.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.data.Account
import co.cloudtv.app.data.ChannelLayout
import co.cloudtv.app.data.ThemeMode
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText
import co.cloudtv.app.util.formatDate

@Composable
fun SettingsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenAccounts: () -> Unit,
    onAddPlaylist: () -> Unit,
    onOpenManageCategories: () -> Unit,
    onOpenPinSetup: (change: Boolean) -> Unit,
    onRecreateForLanguage: () -> Unit,
) {
    val settings = state.settings
    val user = state.profile?.user
    val pinSet = settings.pinEnabled && viewModel.hasPin()
    val refreshing = (state.library as? co.cloudtv.app.data.LibraryState.Ready)?.refreshing == true ||
        state.library is co.cloudtv.app.data.LibraryState.Loading

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle(title = stringResource(R.string.settings_title))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            // 1. Account
            SettingsGroup(title = stringResource(R.string.settings_account)) {
                LabeledRow(stringResource(R.string.settings_active_account), state.activeAccount?.name ?: stringResource(R.string.settings_not_set))
                SettingsDivider()
                LabeledRow(stringResource(R.string.settings_status), user?.status?.takeIf { it.isNotBlank() } ?: stringResource(R.string.settings_not_set))
                SettingsDivider()
                LabeledRow(stringResource(R.string.settings_expires), formatDate(user?.expDate).ifBlank { stringResource(R.string.settings_not_set) })
                SettingsDivider()
                LabeledRow(stringResource(R.string.settings_connections), user?.maxConnections?.toString() ?: stringResource(R.string.settings_not_set))
                SettingsDivider()
                LabeledRow(stringResource(R.string.settings_username), state.activeAccount?.username ?: stringResource(R.string.settings_not_set))
                SettingsDivider()
                NavRow(
                    title = stringResource(R.string.settings_switch_manage),
                    onClick = onOpenAccounts,
                )
                SettingsDivider()
                NavRow(
                    title = stringResource(R.string.settings_add_playlist),
                    onClick = onAddPlaylist,
                )
                SettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !refreshing) { viewModel.refreshLibrary() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(if (refreshing) R.string.settings_refreshing else R.string.settings_refresh_library),
                        style = AppText.body,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (refreshing) {
                        CircularProgressIndicator(color = AccentOrange, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 2. Appearance
            SettingsGroup(title = stringResource(R.string.settings_appearance)) {
                Text(
                    text = stringResource(R.string.settings_channel_style),
                    style = AppText.body,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ChannelStyleCard(
                        title = stringResource(R.string.settings_style_list),
                        icon = Icons.Default.FormatListBulleted,
                        selected = settings.channelLayout == ChannelLayout.LIST,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.updateSettings { it.copy(channelLayout = ChannelLayout.LIST) } },
                    )
                    ChannelStyleCard(
                        title = stringResource(R.string.settings_style_grid),
                        icon = Icons.Default.GridView,
                        selected = settings.channelLayout == ChannelLayout.GRID,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.updateSettings { it.copy(channelLayout = ChannelLayout.GRID) } },
                    )
                }
                SettingsDivider()
                Text(
                    text = stringResource(R.string.settings_theme),
                    style = AppText.body,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                SegmentedControl(
                    options = listOf(
                        stringResource(R.string.theme_system),
                        stringResource(R.string.theme_dark),
                        stringResource(R.string.theme_light),
                    ),
                    selectedIndex = when (settings.themeMode) {
                        ThemeMode.SYSTEM -> 0
                        ThemeMode.DARK -> 1
                        ThemeMode.LIGHT -> 2
                    },
                    onSelect = { index ->
                        viewModel.updateSettings {
                            it.copy(
                                themeMode = when (index) {
                                    0 -> ThemeMode.SYSTEM
                                    1 -> ThemeMode.DARK
                                    else -> ThemeMode.LIGHT
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
                SettingsDivider()
                Text(
                    text = stringResource(R.string.settings_language),
                    style = AppText.body,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                SegmentedControl(
                    options = listOf(stringResource(R.string.language_english), stringResource(R.string.language_arabic)),
                    selectedIndex = if (settings.language == "ar") 1 else 0,
                    onSelect = { index ->
                        val tag = if (index == 1) "ar" else "en"
                        if (settings.language != tag) {
                            viewModel.setLanguage(tag)
                            onRecreateForLanguage()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
                SettingsDivider()
                SettingToggleRow(
                    title = stringResource(R.string.settings_show_numbers),
                    checked = settings.showChannelNumbers,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(showChannelNumbers = value) } },
                )
                SettingsDivider()
                SettingToggleRow(
                    title = stringResource(R.string.settings_show_programme),
                    checked = settings.showCurrentProgramme,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(showCurrentProgramme = value) } },
                )
            }

            // 3. Library
            SettingsGroup(
                title = stringResource(R.string.settings_library),
                footer = stringResource(R.string.settings_power_saving_footnote),
            ) {
                NavRow(
                    title = stringResource(R.string.settings_manage_categories),
                    onClick = onOpenManageCategories,
                )
                SettingsDivider()
                SettingToggleRow(
                    title = stringResource(R.string.settings_tv_guide),
                    checked = settings.epgEnabled,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(epgEnabled = value) } },
                )
                SettingsDivider()
                SettingToggleRow(
                    title = stringResource(R.string.settings_power_saving),
                    checked = settings.powerSaving,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(powerSaving = value) } },
                )
            }

            // 4. Security (wrapped so the footnote belongs to this group only)
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsGroup(title = stringResource(R.string.settings_security)) {
                    SettingToggleRow(
                        title = stringResource(R.string.settings_app_lock),
                        checked = pinSet,
                        onCheckedChange = { enabled ->
                            if (enabled) onOpenPinSetup(false) else viewModel.removePin()
                        },
                    )
                    if (pinSet) {
                        SettingsDivider()
                        NavRow(
                            title = stringResource(R.string.settings_change_pin),
                            onClick = { onOpenPinSetup(true) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_pin_footnote),
                    style = AppText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            // 5. About
            SettingsGroup(title = stringResource(R.string.settings_about)) {
                LabeledRow(stringResource(R.string.settings_version), BuildConfig.VERSION_NAME)
                SettingsDivider()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(stringResource(R.string.settings_privacy), style = AppText.body, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(3.dp))
                    Text(stringResource(R.string.settings_privacy_text), style = AppText.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SettingsDivider()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(stringResource(R.string.settings_support), style = AppText.body, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.height(3.dp))
                    Text(stringResource(R.string.settings_support_text), style = AppText.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                text = stringResource(R.string.settings_disclaimer),
                style = AppText.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun ChannelStyleCard(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) AccentOrange else androidx.compose.ui.graphics.Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable { onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) AccentOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = AppText.caption2,
            color = if (selected) AccentOrange else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AccountManagerOverlay(
    state: AppUiState,
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
    onAddPlaylist: () -> Unit,
) {
    BackHandler(enabled = true) { onDismiss() }
    var pendingRemove by remember { mutableStateOf<Account?>(null) }
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp)) {
                Text(
                    text = stringResource(R.string.accounts_title),
                    style = AppText.rowTitle,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center),
                )
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text(stringResource(R.string.action_done), style = AppText.body, color = AccentOrange)
                }
            }
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    state.accounts.forEachIndexed { index, account ->
                        val active = account.id == state.activeAccount?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!active) viewModel.selectAccount(account.id)
                                    onDismiss()
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (active) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(22.dp))
                            } else {
                                Spacer(Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.name,
                                    style = AppText.rowTitle,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = accountCaption(state, account),
                                    style = AppText.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { pendingRemove = account }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.accounts_remove),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (index < state.accounts.lastIndex) SettingsDivider()
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onAddPlaylist()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.accounts_add), style = AppText.body, color = AccentOrange)
                    }
                }
                Text(
                    text = stringResource(R.string.accounts_footer),
                    style = AppText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
        }
    }
    pendingRemove?.let { account ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(stringResource(R.string.accounts_remove_title)) },
            text = { Text(stringResource(R.string.accounts_remove_message, account.name)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemove = null
                    viewModel.removeAccount(account.id)
                }) { Text(stringResource(R.string.accounts_remove_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun accountCaption(state: AppUiState, account: Account): String {
    if (account.id == state.activeAccount?.id) {
        val user = state.profile?.user
        val date = formatDate(user?.expDate)
        return when {
            user == null -> stringResource(R.string.accounts_caption_host, account.host)
            user.isExpired && date.isNotBlank() -> stringResource(R.string.home_banner_expired, date)
            user.expDate != null && date.isNotBlank() && !user.isExpired ->
                stringResource(R.string.accounts_caption_active, date)
            user.status.isNotBlank() && !user.status.equals("Active", ignoreCase = true) ->
                stringResource(R.string.accounts_caption_status, user.status)
            else -> stringResource(R.string.accounts_caption_host, account.host)
        }
    }
    return stringResource(R.string.accounts_caption_host, account.host)
}
