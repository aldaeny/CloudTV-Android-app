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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.data.Account
import co.cloudtv.app.data.Category
import co.cloudtv.app.data.ChannelLayout
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.AppText
import kotlinx.coroutines.delay

sealed interface AppScreen {
    data object Home : AppScreen
    data object Search : AppScreen
    data object Library : AppScreen
    data object Settings : AppScreen
    data object Categories : AppScreen
    data class ChannelList(val category: Category) : AppScreen
    data class AddPlaylist(val fromOnboarding: Boolean = false) : AppScreen
}

private sealed interface Overlay {
    data object AccountManager : Overlay
    data object ManageCategories : Overlay
    data class PinSetup(val change: Boolean) : Overlay
    data class Guide(val channel: LiveChannel) : Overlay
}

private data class AppTab(val screen: AppScreen, val labelRes: Int, val icon: ImageVector)

@Composable
fun CloudTvRoot(viewModel: AppViewModel, onRecreateForLanguage: () -> Unit, initialRoute: String? = null) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val stack = remember(initialRoute) {
        mutableStateListOf<AppScreen>().apply { addAll(initialScreens(initialRoute, state)) }
    }
    var overlay by remember(initialRoute) {
        mutableStateOf<Overlay?>(
            when (initialRoute) {
                "manage-categories" -> Overlay.ManageCategories
                "accounts" -> Overlay.AccountManager
                else -> null
            }
        )
    }
    var addBusy by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }
    var passwordBusy by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialRoute) {
        if (initialRoute == "channels-grid") {
            viewModel.updateSettings { it.copy(channelLayout = ChannelLayout.GRID) }
        }
    }
    LaunchedEffect(state.accounts.isNotEmpty()) {
        if (!state.accounts.isNotEmpty() && stack.isNotEmpty() && stack.last() !is AppScreen.AddPlaylist) {
            stack.clear()
        }
    }

    val tabs = remember {
        listOf(
            AppTab(AppScreen.Home, R.string.nav_home, Icons.Default.Home),
            AppTab(AppScreen.Search, R.string.nav_search, Icons.Default.Search),
            AppTab(AppScreen.Library, R.string.nav_library, Icons.Default.Favorite),
            AppTab(AppScreen.Settings, R.string.nav_settings, Icons.Default.Settings),
        )
    }
    val current = stack.lastOrNull()
    val isRoot = current != null && tabs.any { it.screen == current }
    BackHandler(enabled = stack.size > 1 && overlay == null) { stack.removeAt(stack.lastIndex) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (state.accounts.isEmpty()) {
            if (current is AppScreen.AddPlaylist) {
                AddPlaylistScreen(
                    initialHost = state.settings.prefillHost,
                    busy = addBusy,
                    error = addError,
                    onCancel = {
                        if (!addBusy) {
                            addError = null
                            stack.removeAt(stack.lastIndex)
                        }
                    },
                    onSubmit = { host, username, password, name ->
                        addBusy = true
                        addError = null
                        viewModel.addAccount(host, username, password, name) { result ->
                            addBusy = false
                            result.onSuccess {
                                addError = null
                                stack.clear()
                                stack.add(AppScreen.Home)
                            }.onFailure { error ->
                                addError = error.message ?: context.getString(R.string.common_error)
                            }
                        }
                    },
                )
            } else {
                OnboardingScreen(onAddPlaylist = {
                    addError = null
                    stack.add(AppScreen.AddPlaylist(fromOnboarding = true))
                })
            }
        } else if (current is AppScreen.AddPlaylist) {
            AddPlaylistScreen(
                initialHost = state.settings.prefillHost,
                busy = addBusy,
                error = addError,
                onCancel = {
                    if (!addBusy) {
                        addError = null
                        if (stack.size > 1) stack.removeAt(stack.lastIndex)
                    }
                },
                onSubmit = { host, username, password, name ->
                    addBusy = true
                    addError = null
                    viewModel.addAccount(host, username, password, name) { result ->
                        addBusy = false
                        result.onSuccess {
                            addError = null
                            if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                        }.onFailure { error ->
                            addError = error.message ?: context.getString(R.string.common_error)
                        }
                    }
                },
            )
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (isRoot) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                            for (tab in tabs) {
                                NavigationBarItem(
                                    selected = current == tab.screen,
                                    onClick = {
                                        stack.clear()
                                        stack.add(tab.screen)
                                    },
                                    icon = { Icon(tab.icon, contentDescription = null) },
                                    label = { Text(stringResource(tab.labelRes), style = AppText.caption2, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AccentOrange,
                                        selectedTextColor = AccentOrange,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    when (current) {
                        AppScreen.Home, null -> HomeScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenCategories = { stack.add(AppScreen.Categories) },
                            onOpenCategory = { category -> stack.add(AppScreen.ChannelList(category)) },
                            onOpenLibrary = {
                                stack.clear()
                                stack.add(AppScreen.Library)
                            },
                            onAddPlaylist = { stack.add(AppScreen.AddPlaylist()) },
                        )
                        AppScreen.Search -> SearchScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenCategory = { category -> stack.add(AppScreen.ChannelList(category)) },
                            onOpenGuide = { channel -> overlay = Overlay.Guide(channel) },
                        )
                        AppScreen.Library -> LibraryScreen(
                            state = state,
                            viewModel = viewModel,
                            initialTab = if (initialRoute == "library-history") 1 else 0,
                        )
                        AppScreen.Settings -> SettingsScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenAccounts = { overlay = Overlay.AccountManager },
                            onAddPlaylist = { stack.add(AppScreen.AddPlaylist()) },
                            onOpenManageCategories = { overlay = Overlay.ManageCategories },
                            onOpenPinSetup = { change -> overlay = Overlay.PinSetup(change) },
                            onRecreateForLanguage = onRecreateForLanguage,
                        )
                        AppScreen.Categories -> CategoriesScreen(
                            state = state,
                            onManage = { overlay = Overlay.ManageCategories },
                            onOpenCategory = { category -> stack.add(AppScreen.ChannelList(category)) },
                        )
                        is AppScreen.ChannelList -> ChannelListScreen(
                            state = state,
                            viewModel = viewModel,
                            category = current.category,
                            onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                            onOpenGuide = { channel -> overlay = Overlay.Guide(channel) },
                        )
                        is AppScreen.AddPlaylist -> Unit
                    }
                }
            }
        }

        when (val activeOverlay = overlay) {
            is Overlay.AccountManager -> AccountManagerOverlay(
                state = state,
                viewModel = viewModel,
                onDismiss = { overlay = null },
                onAddPlaylist = { stack.add(AppScreen.AddPlaylist()) },
            )
            is Overlay.ManageCategories -> ManageCategoriesOverlay(
                state = state,
                viewModel = viewModel,
                onDismiss = { overlay = null },
            )
            is Overlay.PinSetup -> PinSetupOverlay(
                viewModel = viewModel,
                onDismiss = { overlay = null },
            )
            is Overlay.Guide -> ChannelGuideOverlay(
                channel = activeOverlay.channel,
                state = state,
                viewModel = viewModel,
                onDismiss = { overlay = null },
            )
            null -> Unit
        }

        if (!state.locked && overlay == null) {
            state.authPrompt?.let { account ->
                val other = state.accounts.firstOrNull { it.id != account.id }
                PasswordPromptDialog(
                    accountName = account.name,
                    busy = passwordBusy,
                    error = passwordError,
                    onDismiss = if (other != null) {
                        {
                            passwordError = null
                            viewModel.selectAccount(other.id)
                        }
                    } else null,
                    onSubmit = { password ->
                        passwordBusy = true
                        passwordError = null
                        viewModel.setAccountPassword(account.id, password) { result ->
                            passwordBusy = false
                            result.onFailure { passwordError = it.message ?: context.getString(R.string.common_error) }
                        }
                    },
                )
            }
        }

        if (state.locked) {
            PinLockOverlay(viewModel)
        }
    }
}

private fun initialScreens(route: String?, state: AppUiState): List<AppScreen> {
    if (state.accounts.isEmpty()) return emptyList()
    val cache = (state.library as? LibraryState.Ready)?.cache
    val firstCategory = cache?.categories?.firstOrNull()
    return when (route) {
        "categories" -> listOf(AppScreen.Home, AppScreen.Categories)
        "channels", "channels-grid" -> if (firstCategory != null) {
            listOf(AppScreen.Home, AppScreen.Categories, AppScreen.ChannelList(firstCategory))
        } else listOf(AppScreen.Home, AppScreen.Categories)
        "search" -> listOf(AppScreen.Home, AppScreen.Search)
        "library", "library-history" -> listOf(AppScreen.Home, AppScreen.Library)
        "settings" -> listOf(AppScreen.Home, AppScreen.Settings)
        "add-playlist" -> listOf(AppScreen.Home, AppScreen.AddPlaylist())
        "manage-categories" -> listOf(AppScreen.Home, AppScreen.Categories)
        "accounts" -> listOf(AppScreen.Home, AppScreen.Settings)
        else -> listOf(AppScreen.Home)
    }
}

@Composable
private fun PinLockOverlay(viewModel: AppViewModel) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var errorNonce by remember { mutableStateOf(0) }
    BackHandler(enabled = true) { }
    LaunchedEffect(errorNonce) {
        if (errorNonce > 0) {
            delay(420)
            pin = ""
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(AccentOrange.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.pin_lock_icon), tint = AccentOrange, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.pin_enter_title),
                style = AppText.title3,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            PinDots(filled = pin.length, errorNonce = errorNonce)
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (error) stringResource(R.string.pin_wrong) else "",
                style = AppText.footnote,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.height(18.dp),
            )
            Spacer(Modifier.height(8.dp))
            PinKeypad(
                onDigit = { digit ->
                    if (pin.length < 4) {
                        error = false
                        pin += digit
                        if (pin.length == 4) {
                            val candidate = pin
                            if (!viewModel.verifyPin(candidate)) {
                                error = true
                                errorNonce++
                            }
                        }
                    }
                },
                onDelete = {
                    if (pin.isNotEmpty()) {
                        pin = pin.dropLast(1)
                        error = false
                    }
                },
            )
        }
    }
}

@Composable
private fun PinSetupOverlay(viewModel: AppViewModel, onDismiss: () -> Unit) {
    BackHandler(enabled = true) { onDismiss() }
    val context = LocalContext.current
    var stage by remember { mutableStateOf(1) }
    var firstPin by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var errorNonce by remember { mutableStateOf(0) }
    LaunchedEffect(errorNonce) {
        if (errorNonce > 0) {
            delay(420)
            pin = ""
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), style = AppText.body, color = AccentOrange)
                }
            }
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(AccentOrange.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.pin_lock_icon), tint = AccentOrange, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(if (stage == 1) R.string.pin_setup_title else R.string.pin_confirm_title),
                style = AppText.title3,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            PinDots(filled = pin.length, errorNonce = errorNonce)
            Spacer(Modifier.height(10.dp))
            Text(
                text = error ?: "",
                style = AppText.footnote,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.height(20.dp),
            )
            Spacer(Modifier.height(8.dp))
            PinKeypad(
                onDigit = { digit ->
                    if (pin.length < 4) {
                        error = null
                        pin += digit
                        if (pin.length == 4) {
                            val value = pin
                            if (stage == 1) {
                                firstPin = value
                                stage = 2
                                pin = ""
                            } else if (value == firstPin) {
                                viewModel.setPin(value)
                                onDismiss()
                            } else {
                                error = context.getString(R.string.pin_mismatch)
                                errorNonce++
                                stage = 1
                                firstPin = ""
                            }
                        }
                    }
                },
                onDelete = {
                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                },
            )
        }
    }
}

@Composable
private fun PasswordPromptDialog(
    accountName: String,
    busy: Boolean,
    error: String?,
    onDismiss: (() -> Unit)?,
    onSubmit: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy && onDismiss != null) onDismiss() },
        title = { Text(stringResource(R.string.add_playlist_password_title)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.add_playlist_password_message, accountName),
                    style = AppText.footnote,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.field_password)) },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, style = AppText.footnote, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (password.isNotBlank() && !busy) onSubmit(password) },
                enabled = !busy && password.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color.White),
            ) { Text(stringResource(R.string.add_playlist_password_action)) }
        },
        dismissButton = {
            if (onDismiss != null && !busy) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}
