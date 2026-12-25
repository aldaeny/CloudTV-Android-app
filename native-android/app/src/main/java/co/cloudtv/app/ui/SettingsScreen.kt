package co.cloudtv.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.data.AppTheme
import co.cloudtv.app.data.CatalogState
import co.cloudtv.app.data.LocalStore
import co.cloudtv.app.ui.theme.AppText

@Composable
fun SettingsScreen(
    state: AppUiState,
    refreshOutcome: RefreshOutcome,
    firebaseAvailable: Boolean,
    onRefreshCatalog: () -> Unit,
    onSetTheme: (AppTheme) -> Unit,
    onSetLanguage: (String) -> Unit,
    onRecreateForLanguage: () -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetShowQuality: (Boolean) -> Unit,
    notificationsPermitted: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permitted by remember { mutableStateOf(notificationsPermitted()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permitted = notificationsPermitted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val hasRuntimePermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val blocked = hasRuntimePermission && !permitted
    val notificationsEnabled = state.settings.notificationsEnabled

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onSetNotifications(true)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenTitle(title = stringResource(R.string.settings_title))
        Spacer(Modifier.height(18.dp))

        SectionHeader(stringResource(R.string.settings_appearance))
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsChoiceRow(
                title = stringResource(R.string.settings_theme_dark),
                selected = state.settings.theme == AppTheme.DARK,
                onClick = { onSetTheme(AppTheme.DARK) },
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(R.string.settings_theme_light),
                selected = state.settings.theme == AppTheme.LIGHT,
                onClick = { onSetTheme(AppTheme.LIGHT) },
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(R.string.settings_theme_system),
                selected = state.settings.theme == AppTheme.SYSTEM,
                onClick = { onSetTheme(AppTheme.SYSTEM) },
            )
        }
        Spacer(Modifier.height(18.dp))

        SectionHeader(stringResource(R.string.settings_language))
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_language_subtitle),
            style = AppText.footnote,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsChoiceRow(
                title = stringResource(R.string.settings_language_english),
                selected = state.settings.language == LocalStore.LANGUAGE_ENGLISH,
                onClick = {
                    if (state.settings.language != LocalStore.LANGUAGE_ENGLISH) {
                        onSetLanguage(LocalStore.LANGUAGE_ENGLISH)
                        onRecreateForLanguage()
                    }
                },
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(R.string.settings_language_arabic),
                selected = state.settings.language == LocalStore.LANGUAGE_ARABIC,
                onClick = {
                    if (state.settings.language != LocalStore.LANGUAGE_ARABIC) {
                        onSetLanguage(LocalStore.LANGUAGE_ARABIC)
                        onRecreateForLanguage()
                    }
                },
            )
        }
        Spacer(Modifier.height(18.dp))

        SectionHeader(stringResource(R.string.settings_playback))
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsToggleRow(
                title = stringResource(R.string.settings_quality_title),
                subtitle = stringResource(R.string.settings_quality_subtitle),
                checked = state.settings.showQualityBadges,
                onClick = { onSetShowQuality(!state.settings.showQualityBadges) },
            )
        }
        Spacer(Modifier.height(18.dp))

        SectionHeader(stringResource(R.string.settings_notifications))
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsToggleRow(
                title = stringResource(R.string.settings_notifications),
                subtitle = when {
                    !firebaseAvailable -> stringResource(R.string.settings_notifications_unavailable)
                    blocked -> stringResource(R.string.settings_notifications_blocked)
                    notificationsEnabled -> stringResource(R.string.settings_notifications_on)
                    else -> stringResource(R.string.settings_notifications_subtitle)
                },
                checked = notificationsEnabled,
                enabled = firebaseAvailable,
                onClick = {
                    when {
                        blocked -> openNotificationSettings(context)
                        notificationsEnabled -> onSetNotifications(false)
                        !hasRuntimePermission -> permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> onSetNotifications(true)
                    }
                },
            )
        }
        Spacer(Modifier.height(18.dp))

        SectionHeader(stringResource(R.string.settings_content))
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsActionRow(
                title = stringResource(R.string.settings_refresh_title),
                subtitle = when (refreshOutcome) {
                    RefreshOutcome.REFRESHING -> stringResource(R.string.settings_refreshing)
                    RefreshOutcome.SUCCESS -> stringResource(R.string.settings_refresh_success)
                    RefreshOutcome.FAILED -> stringResource(R.string.settings_refresh_failed)
                    RefreshOutcome.IDLE -> stringResource(R.string.settings_refresh_subtitle)
                },
                showSpinner = refreshOutcome == RefreshOutcome.REFRESHING,
                enabled = refreshOutcome != RefreshOutcome.REFRESHING,
                onClick = onRefreshCatalog,
            )
        }
        Spacer(Modifier.height(18.dp))

        SectionHeader(stringResource(R.string.settings_about))
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(markSize = 30.dp)
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = AppText.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(R.string.settings_website),
                subtitle = stringResource(R.string.settings_website_subtitle),
                icon = Icons.Default.Language,
                onClick = { openUrl(context, "https://cloudtv.co") },
            )
            val supportUrl = (state.catalog as? CatalogState.Ready)?.catalog?.settings?.supportUrl
            if (!supportUrl.isNullOrBlank()) {
                SettingsDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_support_title),
                    subtitle = supportUrl,
                    icon = Icons.Default.HelpOutline,
                    onClick = { openUrl(context, supportUrl) },
                )
            }
            SettingsDivider()
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.settings_source),
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_brand),
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_disclaimer),
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    runCatching { context.startActivity(intent) }
}
