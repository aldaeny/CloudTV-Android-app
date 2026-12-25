package co.cloudtv.app.ui.tv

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.cloudtv.app.BuildConfig
import co.cloudtv.app.R
import co.cloudtv.app.ui.CatalogViewModel
import co.cloudtv.app.ui.components.CloudTvMark
import co.cloudtv.app.ui.theme.CloudTvColors
import kotlinx.coroutines.delay

@Composable
fun TvSettingsScreen(
    viewModel: CatalogViewModel,
    pushAvailable: Boolean,
    onLanguageSelected: (String) -> Unit,
    onImmersiveChange: (Boolean) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    focusRestoreTick: Int = 0,
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val immersiveEnabled by viewModel.immersiveEnabled.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val refreshFailed by viewModel.refreshFailed.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsPermitted by remember { mutableStateOf(tvAreNotificationsPermitted(context)) }
    var permissionAsked by remember { mutableStateOf(false) }
    val initialFocus = remember { FocusRequester() }
    val windowFocused by rememberWindowIsFocused()
    var initialFocusApplied by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsPermitted = tvAreNotificationsPermitted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(windowFocused) {
        if (!windowFocused) {
            initialFocusApplied = false
            return@LaunchedEffect
        }
        if (initialFocusApplied) return@LaunchedEffect
        delay(250)
        repeat(15) {
            if (runCatching { initialFocus.requestFocus() }.isSuccess) {
                initialFocusApplied = true
                return@LaunchedEffect
            }
            delay(80)
        }
    }

    LaunchedEffect(focusRestoreTick) {
        if (focusRestoreTick > 0) {
            withFrameNanos { }
            repeat(10) {
                if (runCatching { initialFocus.requestFocus() }.isSuccess) {
                    return@LaunchedEffect
                }
                delay(60)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionAsked = true
        notificationsPermitted = granted && tvAreNotificationsPermitted(context)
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
        contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "tv-settings-header") {
            Column {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = CloudTvColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = CloudTvColors.TextTertiary,
                )
            }
        }

        item(key = "tv-language") {
            TvSettingsCard(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.settings_language_title),
                subtitle = stringResource(R.string.settings_language_subtitle),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvActionButton(
                        text = stringResource(R.string.settings_language_english),
                        onClick = { onLanguageSelected("en") },
                        primary = language == "en",
                        modifier = Modifier
                            .weight(1f)
                            .then(if (language == "en") Modifier.focusRequester(initialFocus) else Modifier),
                    )
                    TvActionButton(
                        text = stringResource(R.string.settings_language_arabic),
                        onClick = { onLanguageSelected("ar") },
                        primary = language == "ar",
                        modifier = Modifier
                            .weight(1f)
                            .then(if (language != "en") Modifier.focusRequester(initialFocus) else Modifier),
                    )
                }
            }
        }

        item(key = "tv-notifications") {
            TvSettingsCard(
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
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                    color = if (notificationsEnabled && notificationsPermitted) {
                        CloudTvColors.Success
                    } else {
                        CloudTvColors.TextSecondary
                    },
                )
                if (!pushAvailable) {
                    Box(Modifier.size(5.dp))
                    Text(
                        text = stringResource(R.string.settings_notifications_unavailable),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = CloudTvColors.TextTertiary,
                    )
                } else if (notificationsEnabled && notificationsPermitted) {
                    Box(Modifier.size(5.dp))
                    Text(
                        text = stringResource(R.string.settings_notifications_registered),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = CloudTvColors.TextTertiary,
                    )
                } else if (permissionAsked && !notificationsPermitted) {
                    Box(Modifier.size(5.dp))
                    Text(
                        text = stringResource(R.string.settings_notifications_blocked),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = CloudTvColors.Warning,
                    )
                }
                Box(Modifier.size(12.dp))
                TvActionButton(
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
                        } else if (!tvAreNotificationsPermitted(context)) {
                            permissionAsked = true
                            notificationsPermitted = false
                        } else {
                            notificationsPermitted = true
                            onNotificationsChange(true)
                        }
                    },
                    icon = Icons.Rounded.Notifications,
                    primary = !notificationsEnabled,
                    enabled = pushAvailable || notificationsEnabled,
                )
            }
        }

        item(key = "tv-display") {
            TvSettingsCard(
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
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = CloudTvColors.TextPrimary,
                        )
                        Box(Modifier.size(3.dp))
                        Text(
                            text = stringResource(R.string.settings_immersive_subtitle),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = CloudTvColors.TextTertiary,
                        )
                    }
                    Box(Modifier.size(16.dp))
                    TvActionButton(
                        text = stringResource(
                            if (immersiveEnabled) R.string.settings_immersive_on else R.string.settings_immersive_off,
                        ),
                        onClick = { onImmersiveChange(!immersiveEnabled) },
                        primary = false,
                    )
                }
            }
        }

        item(key = "tv-content") {
            TvSettingsCard(
                icon = Icons.Rounded.Refresh,
                title = stringResource(R.string.settings_content_title),
                subtitle = null,
            ) {
                Text(
                    text = stringResource(R.string.settings_refresh_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = CloudTvColors.TextPrimary,
                )
                Box(Modifier.size(3.dp))
                Text(
                    text = stringResource(R.string.settings_refresh_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = CloudTvColors.TextTertiary,
                )
                Box(Modifier.size(12.dp))
                TvActionButton(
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
                    icon = Icons.Rounded.Refresh,
                    primary = false,
                    enabled = !refreshing,
                )
                refreshOutcome?.let { success ->
                    Box(Modifier.size(8.dp))
                    Text(
                        text = stringResource(
                            if (success) R.string.settings_refresh_success else R.string.settings_refresh_failed,
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = if (success) CloudTvColors.Success else CloudTvColors.Warning,
                    )
                }
            }
        }

        item(key = "tv-about") {
            TvSettingsCard(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_about_title),
                subtitle = null,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CloudTvMark(modifier = Modifier.size(54.dp))
                    Box(Modifier.size(14.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                            ),
                            color = CloudTvColors.TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = CloudTvColors.TextTertiary,
                        )
                    }
                }
                Box(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.settings_about_source),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = CloudTvColors.TextSecondary,
                )
                Box(Modifier.size(3.dp))
                Text(
                    text = stringResource(R.string.settings_about_brand),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = CloudTvColors.TextTertiary,
                )
                Box(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvActionButton(
                        text = stringResource(R.string.settings_about_website),
                        onClick = { onOpenUrl("https://cloudtv.co") },
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        primary = false,
                        modifier = Modifier.weight(1f),
                    )
                    TvActionButton(
                        text = stringResource(R.string.settings_about_privacy),
                        onClick = { onOpenUrl("https://cloudtv.co/privacy") },
                        primary = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSettingsCard(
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
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvRoundIconBadge(icon = icon, size = 42)
            Box(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = CloudTvColors.TextPrimary,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = CloudTvColors.TextTertiary,
                    )
                }
            }
        }
        Box(Modifier.size(12.dp))
        content()
    }
}

private fun tvAreNotificationsPermitted(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
        return false
    }
    return NotificationManagerCompat.from(context).areNotificationsEnabled()
}
