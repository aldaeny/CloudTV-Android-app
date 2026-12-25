package co.cloudtv.app.ui.mobile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.ui.CatalogViewModel
import co.cloudtv.app.ui.components.CloudTvButton
import co.cloudtv.app.ui.components.CloudTvButtonStyle
import co.cloudtv.app.ui.components.CloudTvMark
import co.cloudtv.app.ui.theme.CloudTvColors

@Composable
fun MobileSettingsScreen(
    viewModel: CatalogViewModel,
    pushAvailable: Boolean,
    onLanguageSelected: (String) -> Unit,
    onImmersiveChange: (Boolean) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val immersiveEnabled by viewModel.immersiveEnabled.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val refreshFailed by viewModel.refreshFailed.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsPermitted by remember { mutableStateOf(areNotificationsPermitted(context)) }
    var permissionAsked by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsPermitted = areNotificationsPermitted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionAsked = true
        notificationsPermitted = granted && areNotificationsPermitted(context)
        onNotificationsChange(granted && notificationsPermitted)
    }

    var refreshTapped by remember { mutableStateOf(false) }
    var sawRefreshing by remember { mutableStateOf(false) }
    var refreshOutcome by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(refreshing) {
        if (refreshing) {
            sawRefreshing = true
        } else if (refreshTapped && sawRefreshing) {
            refreshOutcome = !refreshFailed
            refreshTapped = false
            sawRefreshing = false
            if (refreshFailed) viewModel.clearRefreshFailure()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "settings-header") {
            Column {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = CloudTvColors.TextPrimary,
                )
                Box(Modifier.size(4.dp))
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudTvColors.TextTertiary,
                )
            }
        }

        item(key = "language") {
            SettingsCard(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.settings_language_title),
                subtitle = stringResource(R.string.settings_language_subtitle),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CloudTvButton(
                        text = stringResource(R.string.settings_language_english),
                        onClick = { onLanguageSelected("en") },
                        style = if (language == "en") CloudTvButtonStyle.PRIMARY else CloudTvButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    CloudTvButton(
                        text = stringResource(R.string.settings_language_arabic),
                        onClick = { onLanguageSelected("ar") },
                        style = if (language == "ar") CloudTvButtonStyle.PRIMARY else CloudTvButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "notifications") {
            SettingsCard(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.settings_notifications_title),
                subtitle = stringResource(R.string.settings_notifications_subtitle),
            ) {
                Text(
                    text = stringResource(
                        if (notificationsEnabled && notificationsPermitted) {
                            R.string.settings_notifications_enabled
                        } else {
                            R.string.settings_notifications_disabled
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (notificationsEnabled && notificationsPermitted) {
                        CloudTvColors.Success
                    } else {
                        CloudTvColors.TextSecondary
                    },
                )
                if (!pushAvailable) {
                    Box(Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.settings_notifications_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudTvColors.TextTertiary,
                    )
                } else if (notificationsEnabled && notificationsPermitted) {
                    Box(Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.settings_notifications_registered),
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudTvColors.TextTertiary,
                    )
                } else if (permissionAsked && !notificationsPermitted) {
                    Box(Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.settings_notifications_blocked),
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudTvColors.Warning,
                    )
                }
                Box(Modifier.size(12.dp))
                CloudTvButton(
                    text = stringResource(
                        if (notificationsEnabled) {
                            R.string.settings_notifications_disable
                        } else {
                            R.string.settings_notifications_enable
                        },
                    ),
                    onClick = {
                        if (notificationsEnabled) {
                            onNotificationsChange(false)
                        } else if (!pushAvailable) {
                            Unit
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!areNotificationsPermitted(context)) {
                            permissionAsked = true
                            notificationsPermitted = false
                        } else {
                            notificationsPermitted = true
                            onNotificationsChange(true)
                        }
                    },
                    style = if (notificationsEnabled) CloudTvButtonStyle.SECONDARY else CloudTvButtonStyle.PRIMARY,
                    enabled = pushAvailable || notificationsEnabled,
                    icon = Icons.Rounded.Notifications,
                )
            }
        }

        item(key = "display") {
            SettingsCard(
                icon = Icons.Rounded.Fullscreen,
                title = stringResource(R.string.settings_display_title),
                subtitle = null,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_immersive_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = CloudTvColors.TextPrimary,
                        )
                        Box(Modifier.size(3.dp))
                        Text(
                            text = stringResource(R.string.settings_immersive_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudTvColors.TextTertiary,
                        )
                    }
                    Box(Modifier.size(12.dp))
                    Switch(
                        checked = immersiveEnabled,
                        onCheckedChange = onImmersiveChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CloudTvColors.Red,
                            uncheckedThumbColor = CloudTvColors.TextSecondary,
                            uncheckedTrackColor = CloudTvColors.SurfaceHigh,
                            uncheckedBorderColor = CloudTvColors.Border,
                        ),
                    )
                }
            }
        }

        item(key = "content") {
            SettingsCard(
                icon = Icons.Rounded.Refresh,
                title = stringResource(R.string.settings_content_title),
                subtitle = null,
            ) {
                Text(
                    text = stringResource(R.string.settings_refresh_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = CloudTvColors.TextPrimary,
                )
                Box(Modifier.size(3.dp))
                Text(
                    text = stringResource(R.string.settings_refresh_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudTvColors.TextTertiary,
                )
                Box(Modifier.size(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CloudTvButton(
                        text = if (refreshing) {
                            stringResource(R.string.settings_refreshing)
                        } else {
                            stringResource(R.string.action_refresh_catalog)
                        },
                        onClick = {
                            refreshTapped = true
                            sawRefreshing = false
                            refreshOutcome = null
                            viewModel.clearRefreshFailure()
                            viewModel.refreshCatalog()
                        },
                        style = CloudTvButtonStyle.SECONDARY,
                        icon = Icons.Rounded.Refresh,
                        enabled = !refreshing,
                    )
                    if (refreshing) {
                        Box(Modifier.size(12.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = CloudTvColors.Red,
                            strokeWidth = 2.dp,
                        )
                    }
                }
                refreshOutcome?.let { success ->
                    Box(Modifier.size(8.dp))
                    Text(
                        text = stringResource(
                            if (success) R.string.settings_refresh_success else R.string.settings_refresh_failed,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (success) CloudTvColors.Success else CloudTvColors.Warning,
                    )
                }
            }
        }

        item(key = "about") {
            SettingsCard(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_about_title),
                subtitle = null,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CloudTvMark(modifier = Modifier.size(44.dp))
                    Box(Modifier.size(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                            color = CloudTvColors.TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudTvColors.TextTertiary,
                        )
                    }
                }
                Box(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.settings_about_source),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CloudTvColors.TextSecondary,
                )
                Box(Modifier.size(4.dp))
                Text(
                    text = stringResource(R.string.settings_about_brand),
                    style = MaterialTheme.typography.bodySmall,
                    color = CloudTvColors.TextTertiary,
                )
                Box(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CloudTvButton(
                        text = stringResource(R.string.settings_about_website),
                        onClick = { onOpenUrl("https://cloudtv.co") },
                        style = CloudTvButtonStyle.SECONDARY,
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        modifier = Modifier.weight(1f),
                    )
                    CloudTvButton(
                        text = stringResource(R.string.settings_about_privacy),
                        onClick = { onOpenUrl("https://cloudtv.co/privacy") },
                        style = CloudTvButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CloudTvColors.Surface)
            .border(1.dp, CloudTvColors.BorderSoft, shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CloudTvColors.Red.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CloudTvColors.Red,
                    modifier = Modifier.size(19.dp),
                )
            }
            Box(Modifier.size(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = CloudTvColors.TextPrimary,
                    modifier = Modifier.heightIn(min = 20.dp),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudTvColors.TextTertiary,
                    )
                }
            }
        }
        Box(Modifier.size(14.dp))
        content()
    }
}

private fun areNotificationsPermitted(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
        return false
    }
    return NotificationManagerCompat.from(context).areNotificationsEnabled()
}
