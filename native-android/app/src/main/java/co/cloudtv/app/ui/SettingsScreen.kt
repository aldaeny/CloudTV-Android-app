package co.cloudtv.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.data.Account
import co.cloudtv.app.data.AppBackup
import co.cloudtv.app.data.BackupCodec
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.ChannelLayout
import co.cloudtv.app.data.ThemeMode
import co.cloudtv.app.data.TitleLayout
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText

@Composable
fun SettingsScreenHost(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpen: (AppScreen) -> Unit,
    onAddPlaylist: () -> Unit,
    onRecreateForLanguage: () -> Unit,
) {
    val context = LocalContext.current
    var removeAccount by remember { mutableStateOf<Account?>(null) }
    var pinStage by remember { mutableStateOf(0) }
    var firstPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var confirmRemovePin by remember { mutableStateOf(false) }
    var showRelayConsent by remember { mutableStateOf(false) }
    var lookupBusy by remember { mutableStateOf(false) }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var pendingBackup by remember { mutableStateOf<AppBackup?>(null) }
    val pinSet = state.settings.pinEnabled && viewModel.hasPin()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val backup = text?.let { viewModel.decodeBackup(it) }
            if (backup == null) {
                Toast.makeText(context, context.getString(R.string.backup_failed, context.getString(R.string.unknown_error)), Toast.LENGTH_LONG).show()
            } else {
                pendingBackup = backup
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(R.string.settings_title))
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {

            // ----- Playlists -----
            SettingsCard(title = stringResource(R.string.settings_accounts)) {
                for (account in state.accounts) {
                    val active = account.id == state.activeAccount?.id
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(account.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                if (active) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x33F58A2E)).padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(stringResource(R.string.settings_account_active), color = AccentOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(account.host, color = SoftText, fontSize = 12.sp)
                        }
                        if (!active) {
                            TextButton(onClick = { viewModel.selectAccount(account.id) }) {
                                Text(stringResource(R.string.menu_switch_account), color = AccentOrange, fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = { removeAccount = account }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.settings_account_remove), tint = SoftText)
                        }
                    }
                }
                SettingsNavRow(
                    title = stringResource(R.string.settings_accounts_add),
                    onClick = onAddPlaylist,
                )
            }

            // ----- Appearance -----
            SettingsCard(title = stringResource(R.string.settings_appearance)) {
                Text(stringResource(R.string.settings_language), color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill(stringResource(R.string.language_english), state.settings.language != "ar", {
                        if (state.settings.language != "en") {
                            viewModel.setLanguage("en")
                            onRecreateForLanguage()
                        }
                    })
                    FilterPill(stringResource(R.string.language_arabic), state.settings.language == "ar", {
                        if (state.settings.language != "ar") {
                            viewModel.setLanguage("ar")
                            onRecreateForLanguage()
                        }
                    })
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settings_theme), color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill(stringResource(R.string.theme_system), state.settings.themeMode == ThemeMode.SYSTEM, { viewModel.updateSettings { it.copy(themeMode = ThemeMode.SYSTEM) } })
                    FilterPill(stringResource(R.string.theme_dark), state.settings.themeMode == ThemeMode.DARK, { viewModel.updateSettings { it.copy(themeMode = ThemeMode.DARK) } })
                    FilterPill(stringResource(R.string.theme_light), state.settings.themeMode == ThemeMode.LIGHT, { viewModel.updateSettings { it.copy(themeMode = ThemeMode.LIGHT) } })
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.settings_layout_titles), color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                TitleLayoutPicker(selected = state.settings.titleLayout, onSelect = { layout -> viewModel.updateSettings { it.copy(titleLayout = layout) } })
                Text(stringResource(R.string.settings_layout_channels), color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                ChannelLayoutPicker(selected = state.settings.channelLayout, onSelect = { layout -> viewModel.updateSettings { it.copy(channelLayout = layout) } })
                SettingSwitchRow(
                    title = stringResource(R.string.settings_show_titles),
                    checked = state.settings.showPosterTitles,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(showPosterTitles = value) } },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.settings_poster_shadow),
                    checked = state.settings.posterShadow,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(posterShadow = value) } },
                )
            }

            // ----- Categories -----
            SettingsCard(title = stringResource(R.string.settings_categories)) {
                SettingsNavRow(stringResource(R.string.catalog_live_title), stringResource(R.string.catalog_manage_categories_title)) { onOpen(AppScreen.ManageCategories(CatalogPolicy.CATEGORY_LIVE)) }
                SettingsNavRow(stringResource(R.string.catalog_movies_title), stringResource(R.string.catalog_manage_categories_title)) { onOpen(AppScreen.ManageCategories(CatalogPolicy.CATEGORY_MOVIES)) }
                SettingsNavRow(stringResource(R.string.catalog_series_title), stringResource(R.string.catalog_manage_categories_title)) { onOpen(AppScreen.ManageCategories(CatalogPolicy.CATEGORY_SERIES)) }
            }

            // ----- Playback -----
            SettingsCard(title = stringResource(R.string.settings_playback)) {
                SettingSwitchRow(
                    title = stringResource(R.string.settings_autoplay_next),
                    checked = state.settings.autoplayNextEpisode,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(autoplayNextEpisode = value) } },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.settings_background_audio),
                    checked = state.settings.backgroundAudio,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(backgroundAudio = value) } },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.settings_pip),
                    checked = state.settings.pipEnabled,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(pipEnabled = value) } },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.settings_epg),
                    checked = state.settings.epgEnabled,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(epgEnabled = value) } },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.settings_metadata),
                    subtitle = stringResource(R.string.settings_metadata_summary),
                    checked = state.settings.metadataEnabled,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(metadataEnabled = value) } },
                )
                SettingSwitchRow(
                    title = stringResource(R.string.settings_battery_saver),
                    subtitle = stringResource(R.string.settings_battery_saver_summary),
                    checked = state.settings.batterySaver,
                    onCheckedChange = { value -> viewModel.updateSettings { it.copy(batterySaver = value) } },
                )
            }

            // ----- Security -----
            SettingsCard(title = stringResource(R.string.settings_security)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_pin), color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
                        Text(stringResource(R.string.settings_pin_summary), color = SoftText, fontSize = 12.sp)
                    }
                    if (pinSet) {
                        TextButton(onClick = {
                            pinError = null
                            pinStage = 1
                        }) { Text(stringResource(R.string.settings_pin_change), color = AccentOrange, fontSize = 12.sp) }
                        TextButton(onClick = { confirmRemovePin = true }) { Text(stringResource(R.string.settings_pin_remove), color = SoftText, fontSize = 12.sp) }
                    } else {
                        TextButton(onClick = {
                            pinError = null
                            pinStage = 1
                        }) { Text(stringResource(R.string.settings_pin_set), color = AccentOrange) }
                    }
                }
                if (pinSet) {
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_pin_summary),
                        checked = state.settings.pinLockOnBackground,
                        onCheckedChange = { value -> viewModel.updateSettings { it.copy(pinLockOnBackground = value) } },
                    )
                }
            }

            // ----- Plus & downloads -----
            SettingsCard(title = stringResource(R.string.settings_plus)) {
                SettingsNavRow(
                    title = stringResource(R.string.plus_title),
                    subtitle = when {
                        state.plusPurchased -> stringResource(R.string.plus_active)
                        state.settings.localTrialActive -> stringResource(R.string.plus_trial_active)
                        state.settings.localTrialExpired -> stringResource(R.string.plus_trial_expired)
                        else -> stringResource(R.string.plus_free) + " · " + stringResource(R.string.plus_price)
                    },
                    onClick = { onOpen(AppScreen.Plus) },
                )
                SettingsNavRow(
                    title = stringResource(R.string.settings_downloads),
                    subtitle = stringResource(R.string.downloads_title),
                    onClick = { onOpen(AppScreen.Downloads) },
                )
            }

            // ----- Optional services -----
            SettingsCard(title = stringResource(R.string.settings_services)) {
                Text(stringResource(R.string.services_provider_code), color = AccentOrange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                SettingsTextField(state.settings.providerCodeUrl, { value -> viewModel.updateSettings { it.copy(providerCodeUrl = value) } }, stringResource(R.string.services_provider_code_url))
                SettingsTextField(state.settings.providerCode, { value -> viewModel.updateSettings { it.copy(providerCode = value) } }, stringResource(R.string.services_provider_code_label))
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            lookupBusy = true
                            lookupError = null
                            viewModel.lookupProviderCode(state.settings.providerCode) { result ->
                                lookupBusy = false
                                lookupError = result.exceptionOrNull()?.message
                            }
                        },
                        enabled = !lookupBusy && state.settings.providerCode.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                    ) { Text(stringResource(R.string.services_provider_code_lookup)) }
                    Spacer(Modifier.width(10.dp))
                    if (!lookupError.isNullOrBlank()) {
                        Text(lookupError ?: "", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
                state.providerCodeProfile?.let { profile ->
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.services_provider_code_result, profile.providerName.ifBlank { profile.host }),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                        if (profile.host.isNotBlank()) {
                            Text(profile.host, color = SoftText, fontSize = 12.sp)
                        }
                        if (profile.message.isNotBlank()) {
                            Text(profile.message, color = SoftText, fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (profile.plusIncluded) {
                                Text(stringResource(R.string.services_provider_code_plus), color = AccentOrange, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                            }
                            if (profile.host.isNotBlank()) {
                                TextButton(onClick = {
                                    viewModel.updateSettings { it.copy(prefillHost = profile.host) }
                                    Toast.makeText(context, context.getString(R.string.services_provider_code_use_host), Toast.LENGTH_SHORT).show()
                                }) { Text(stringResource(R.string.services_provider_code_use_host), color = AccentOrange, fontSize = 12.sp) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.services_relay), color = AccentOrange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Text(stringResource(R.string.services_relay_consent_summary), color = SoftText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                SettingsTextField(state.settings.relayUrl, { value -> viewModel.updateSettings { it.copy(relayUrl = value) } }, stringResource(R.string.services_relay_url))
                SettingsTextField(state.settings.relayCode, { value -> viewModel.updateSettings { it.copy(relayCode = value) } }, stringResource(R.string.services_relay_code))
                val activeId = state.activeAccount?.id
                val relayOn = activeId != null && state.settings.relayEnabledAccounts.contains(activeId)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(if (relayOn) R.string.services_relay_active else R.string.services_relay_inactive),
                        color = if (relayOn) AccentOrange else SoftText,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (activeId == null) return@Button
                            if (relayOn) {
                                viewModel.updateSettings { it.copy(relayEnabledAccounts = it.relayEnabledAccounts.filterNot { id -> id == activeId }) }
                            } else if (state.settings.relayConsent) {
                                viewModel.updateSettings { it.copy(relayEnabledAccounts = (it.relayEnabledAccounts + activeId).distinct()) }
                            } else {
                                showRelayConsent = true
                            }
                        },
                        enabled = state.settings.relayUrl.isNotBlank() && state.settings.relayCode.isNotBlank() && activeId != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (relayOn) MaterialTheme.colorScheme.surfaceVariant else AccentOrange,
                            contentColor = if (relayOn) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF1D0F02),
                        ),
                    ) {
                        Text(stringResource(R.string.services_relay_consent))
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.services_football), color = AccentOrange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                SettingsTextField(state.settings.footballApiUrl, { value -> viewModel.updateSettings { it.copy(footballApiUrl = value) } }, stringResource(R.string.services_api_url))
                SettingsTextField(state.settings.footballApiKey, { value -> viewModel.updateSettings { it.copy(footballApiKey = value) } }, stringResource(R.string.services_api_key))
                SettingsTextField(state.settings.footballLeagueId, { value -> viewModel.updateSettings { it.copy(footballLeagueId = value) } }, stringResource(R.string.services_league_id))
                SettingsTextField(state.settings.footballSeason, { value -> viewModel.updateSettings { it.copy(footballSeason = value) } }, stringResource(R.string.services_season))

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settings_metadata), color = AccentOrange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                SettingsTextField(state.settings.tmdbApiKey, { value -> viewModel.updateSettings { it.copy(tmdbApiKey = value) } }, stringResource(R.string.services_tmdb_key))
                SettingsTextField(state.settings.mdblistApiKey, { value -> viewModel.updateSettings { it.copy(mdblistApiKey = value) } }, stringResource(R.string.services_mdblist_key))
                SettingsTextField(state.settings.xmltvUrl, { value -> viewModel.updateSettings { it.copy(xmltvUrl = value) } }, stringResource(R.string.services_xmltv_url))

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.services_backup), color = AccentOrange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Text(stringResource(R.string.backup_note), color = SoftText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                SettingsTextField(state.settings.backupUrl, { value -> viewModel.updateSettings { it.copy(backupUrl = value) } }, stringResource(R.string.services_backup_url))
                SettingsTextField(state.settings.backupApiKey, { value -> viewModel.updateSettings { it.copy(backupApiKey = value) } }, stringResource(R.string.services_backup_key))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val file = viewModel.exportBackup()
                            Toast.makeText(context, context.getString(R.string.backup_exported, file.absolutePath), Toast.LENGTH_LONG).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                    ) { Text(stringResource(R.string.backup_export), fontSize = 12.sp) }
                    Button(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    ) { Text(stringResource(R.string.backup_import_file), fontSize = 12.sp) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            viewModel.uploadBackup { result ->
                                result.onSuccess { Toast.makeText(context, context.getString(R.string.action_done), Toast.LENGTH_SHORT).show() }
                                    .onFailure { Toast.makeText(context, context.getString(R.string.backup_failed, it.message ?: ""), Toast.LENGTH_LONG).show() }
                            }
                        },
                        enabled = state.settings.backupUrl.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    ) { Text(stringResource(R.string.backup_upload_remote), fontSize = 12.sp) }
                    Button(
                        onClick = {
                            viewModel.fetchRemoteBackup { result ->
                                result.onSuccess { pendingBackup = it }
                                    .onFailure { Toast.makeText(context, context.getString(R.string.backup_failed, it.message ?: ""), Toast.LENGTH_LONG).show() }
                            }
                        },
                        enabled = state.settings.backupUrl.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    ) { Text(stringResource(R.string.backup_import_remote), fontSize = 12.sp) }
                }
            }

            // ----- About -----
            SettingsCard(title = stringResource(R.string.settings_about)) {
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    color = SoftText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                Text(stringResource(R.string.about_privacy), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Text(stringResource(R.string.about_privacy_text), color = SoftText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                Text(stringResource(R.string.about_support), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Text(stringResource(R.string.about_support_text), color = SoftText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                Text(stringResource(R.string.about_disclaimer), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                Text(stringResource(R.string.about_disclaimer_text), color = SoftText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 8.dp))
            }
        }
    }

    if (removeAccount != null) {
        val account = removeAccount
        ConfirmDialog(
            title = stringResource(R.string.settings_account_remove),
            message = stringResource(R.string.settings_account_remove_confirm, account?.name ?: ""),
            confirmLabel = stringResource(R.string.settings_account_remove),
            onConfirm = { account?.let { viewModel.removeAccount(it.id) } },
            onDismiss = { removeAccount = null },
        )
    }

    if (confirmRemovePin) {
        ConfirmDialog(
            title = stringResource(R.string.settings_pin_remove),
            message = stringResource(R.string.settings_pin_summary),
            confirmLabel = stringResource(R.string.settings_pin_remove),
            onConfirm = {
                viewModel.removePin()
                Toast.makeText(context, context.getString(R.string.settings_pin_removed), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { confirmRemovePin = false },
        )
    }

    if (pinStage != 0) {
        PinDialog(
            title = stringResource(if (pinStage == 1) R.string.pin_setup_title else R.string.pin_confirm_title),
            error = pinError,
            onDismiss = {
                pinStage = 0
                pinError = null
                firstPin = ""
            },
            onSubmit = { value ->
                if (pinStage == 1) {
                    firstPin = value
                    pinError = null
                    pinStage = 2
                } else {
                    if (value == firstPin) {
                        viewModel.setPin(value)
                        pinStage = 0
                        firstPin = ""
                        pinError = null
                        Toast.makeText(context, context.getString(R.string.settings_pin_saved), Toast.LENGTH_SHORT).show()
                    } else {
                        firstPin = ""
                        pinStage = 1
                        pinError = context.getString(R.string.pin_mismatch)
                    }
                }
            },
        )
    }

    if (showRelayConsent) {
        AlertDialog(
            onDismissRequest = { showRelayConsent = false },
            title = { Text(stringResource(R.string.services_relay_consent_title)) },
            text = { Text(stringResource(R.string.services_relay_consent_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRelayConsent = false
                        val id = state.activeAccount?.id ?: return@Button
                        viewModel.updateSettings {
                            it.copy(relayConsent = true, relayEnabledAccounts = (it.relayEnabledAccounts + id).distinct())
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                ) { Text(stringResource(R.string.services_relay_consent_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showRelayConsent = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    pendingBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingBackup = null },
            title = { Text(stringResource(R.string.backup_conflict_title)) },
            text = { Text(stringResource(R.string.backup_conflict_message)) },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        pendingBackup = null
                        viewModel.importBackup(backup, BackupCodec.MergeMode.PREFER_LOCAL)
                        Toast.makeText(context, context.getString(R.string.backup_imported), Toast.LENGTH_SHORT).show()
                    }) { Text(stringResource(R.string.backup_keep_local)) }
                    TextButton(onClick = {
                        pendingBackup = null
                        viewModel.importBackup(backup, BackupCodec.MergeMode.PREFER_BACKUP)
                        Toast.makeText(context, context.getString(R.string.backup_imported), Toast.LENGTH_SHORT).show()
                    }) { Text(stringResource(R.string.backup_use_backup)) }
                    Button(
                        onClick = {
                            pendingBackup = null
                            viewModel.importBackup(backup, BackupCodec.MergeMode.MERGE)
                            Toast.makeText(context, context.getString(R.string.backup_imported), Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                    ) { Text(stringResource(R.string.backup_merge)) }
                }
            },
        )
    }
}

@Composable
private fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
private fun SettingsNavRow(title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = SoftText, fontSize = 12.sp)
            }
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SoftText)
    }
}

@Composable
fun PlusScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    LaunchedEffect(state.billingMessage) {
        state.billingMessage?.takeIf { it.isNotBlank() }?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearBillingMessage()
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(title = stringResource(R.string.plus_title), onBack = onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(Color(0x33F58A2E)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.plus_title), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.plus_subtitle), color = SoftText, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            val statusText = when {
                state.plusPurchased -> stringResource(R.string.plus_active)
                state.settings.localTrialActive -> stringResource(R.string.plus_trial_active)
                state.settings.localTrialExpired -> stringResource(R.string.plus_trial_expired)
                else -> stringResource(R.string.plus_free)
            }
            Text(
                statusText,
                color = if (state.plusActive) AccentOrange else SoftText,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(18.dp))
            Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp)) {
                PlusFeature(stringResource(R.string.plus_feature_ordering))
                PlusFeature(stringResource(R.string.plus_feature_multiview))
                PlusFeature(stringResource(R.string.plus_feature_metadata))
                PlusFeature(stringResource(R.string.plus_feature_downloads))
                PlusFeature(stringResource(R.string.plus_feature_pip))
                PlusFeature(stringResource(R.string.plus_feature_backup))
            }
            Spacer(Modifier.height(18.dp))
            if (!state.plusPurchased) {
                Button(
                    onClick = {
                        val launched = activity != null && viewModel.subscribe(activity)
                        if (!launched) {
                            Toast.makeText(context, context.getString(R.string.plus_billing_connecting), Toast.LENGTH_SHORT).show()
                            viewModel.refreshBilling()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
                ) {
                    Text(
                        stringResource(R.string.plus_subscribe) + (state.plusProductPrice?.let { " · $it" } ?: ""),
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (state.productsUnavailable && state.settings.plusLocalTrialStart == null) {
                    Text(stringResource(R.string.plus_trial_note), color = SoftText, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.startLocalTrial()
                            Toast.makeText(context, context.getString(R.string.plus_trial_active), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                    ) { Text(stringResource(R.string.plus_trial_start)) }
                    Spacer(Modifier.height(8.dp))
                }
                TextButton(onClick = {
                    viewModel.restorePurchases()
                    Toast.makeText(context, context.getString(R.string.plus_restore_message), Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.plus_restore), color = AccentOrange) }
            }
        }
    }
}

@Composable
private fun PlusFeature(text: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Check, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
