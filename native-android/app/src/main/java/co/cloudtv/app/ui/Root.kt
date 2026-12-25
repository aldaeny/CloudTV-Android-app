package co.cloudtv.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.cloudtv.app.R
import co.cloudtv.app.data.CatalogPolicy
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.Movie
import co.cloudtv.app.data.Series
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText
import kotlinx.coroutines.flow.update

sealed interface AppScreen {
    data object Home : AppScreen
    data object Search : AppScreen
    data object Library : AppScreen
    data object Settings : AppScreen
    data object Football : AppScreen
    data class Categories(val type: String) : AppScreen
    data class CategoryItems(val type: String, val categoryId: String?, val categoryName: String? = null) : AppScreen
    data class MovieDetails(val movie: Movie) : AppScreen
    data class SeriesDetails(val series: Series) : AppScreen
    data object Downloads : AppScreen
    data object Plus : AppScreen
    data class ManageCategories(val type: String) : AppScreen
}

private data class TabItem(val screen: AppScreen, val labelRes: Int, val icon: ImageVector)

@Composable
fun CloudTvRoot(viewModel: AppViewModel, onRecreateForLanguage: () -> Unit, initialRoute: String? = null) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var showAddAccount by remember { mutableStateOf(false) }
    var addBusy by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }
    var passwordBusy by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (state.accounts.isEmpty()) {
            OnboardingScreen(onAddPlaylist = {
                addError = null
                showAddAccount = true
            })
        } else {
            AppScaffold(
                state = state,
                viewModel = viewModel,
                onAddPlaylist = {
                    addError = null
                    showAddAccount = true
                },
                onRecreateForLanguage = onRecreateForLanguage,
                initialRoute = initialRoute,
            )
        }

        if (state.locked) {
            PinLockOverlay(viewModel)
        }
    }

    if (showAddAccount) {
        AddAccountDialog(
            title = stringResource(R.string.add_playlist_title),
            busy = addBusy,
            error = addError,
            initialHost = state.settings.prefillHost,
            onDismiss = {
                showAddAccount = false
                addError = null
            },
            onSubmit = { host, username, password, name ->
                if (host.isBlank() || username.isBlank() || password.isBlank()) {
                    addError = context.getString(R.string.add_playlist_missing_fields)
                } else {
                    addBusy = true
                    addError = null
                    viewModel.addAccount(host, username, password, name) { result ->
                        addBusy = false
                        result.onSuccess {
                            showAddAccount = false
                            addError = null
                        }.onFailure { error ->
                            addError = error.message ?: context.getString(R.string.unknown_error)
                        }
                    }
                }
            },
        )
    }

    if (!state.locked) {
        state.authPrompt?.let { account ->
            val other = state.accounts.firstOrNull { it.id != account.id }
            PasswordDialog(
                title = stringResource(R.string.account_password_title),
                message = stringResource(R.string.account_password_message, account.name),
                busy = passwordBusy,
                error = passwordError,
                confirmLabel = stringResource(R.string.account_password_action),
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
                        result.onFailure { passwordError = it.message ?: context.getString(R.string.unknown_error) }
                    }
                },
            )
        }
    }
}

@Composable
private fun AppScaffold(
    state: AppUiState,
    viewModel: AppViewModel,
    onAddPlaylist: () -> Unit,
    onRecreateForLanguage: () -> Unit,
    initialRoute: String? = null,
) {
    val stack = remember(initialRoute) {
        mutableStateListOf<AppScreen>().apply { addAll(debugInitialScreens(initialRoute, state)) }
    }
    val tabs = remember(state.settings.footballApiUrl.isNotBlank()) {
        buildList {
            add(TabItem(AppScreen.Home, R.string.nav_home, Icons.Default.Home))
            add(TabItem(AppScreen.Search, R.string.nav_search, Icons.Default.Search))
            add(TabItem(AppScreen.Library, R.string.nav_library, Icons.Default.Favorite))
            add(TabItem(AppScreen.Settings, R.string.nav_settings, Icons.Default.Settings))
            if (state.settings.footballApiUrl.isNotBlank()) {
                add(TabItem(AppScreen.Football, R.string.nav_football, Icons.Default.SportsSoccer))
            }
        }
    }
    val current = stack.lastOrNull() ?: AppScreen.Home
    val isRoot = tabs.any { it.screen == current }
    BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }

    val open: (AppScreen) -> Unit = { screen ->
        if (screen is AppScreen.Home || screen is AppScreen.Search || screen is AppScreen.Library ||
            screen is AppScreen.Settings || screen is AppScreen.Football
        ) {
            stack.clear()
            stack.add(screen)
        } else {
            stack.add(screen)
        }
    }
    val back: () -> Unit = {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (isRoot) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    for (tab in tabs) {
                        NavigationBarItem(
                            selected = current == tab.screen,
                            onClick = {
                                stack.clear()
                                stack.add(tab.screen)
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes), fontSize = 11.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AccentOrange,
                                selectedTextColor = AccentOrange,
                                indicatorColor = AccentOrange.copy(alpha = 0.16f),
                                unselectedIconColor = SoftText,
                                unselectedTextColor = SoftText,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (current) {
                AppScreen.Home -> HomeScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpen = open,
                    onAddPlaylist = onAddPlaylist,
                )
                AppScreen.Search -> SearchScreenHost(state = state, viewModel = viewModel, onOpen = open)
                AppScreen.Library -> LibraryScreenHost(
                    state = state,
                    viewModel = viewModel,
                    onOpen = open,
                    initialTab = if (initialRoute == "library-history") 1 else 0,
                )
                AppScreen.Settings -> SettingsScreenHost(
                    state = state,
                    viewModel = viewModel,
                    onOpen = open,
                    onAddPlaylist = onAddPlaylist,
                    onRecreateForLanguage = onRecreateForLanguage,
                )
                AppScreen.Football -> FootballScreenHost(state = state, viewModel = viewModel, onBack = back)
                is AppScreen.Categories -> CategoriesScreen(
                    state = state,
                    viewModel = viewModel,
                    type = current.type,
                    onBack = back,
                    onOpenCategory = { category ->
                        open(AppScreen.CategoryItems(current.type, category.id, category.name))
                    },
                    onManage = { open(AppScreen.ManageCategories(current.type)) },
                )
                is AppScreen.CategoryItems -> CategoryItemsScreen(
                    state = state,
                    viewModel = viewModel,
                    type = current.type,
                    categoryId = current.categoryId,
                    categoryName = current.categoryName,
                    onBack = back,
                    onOpen = open,
                    onOpenPlus = { open(AppScreen.Plus) },
                )
                is AppScreen.MovieDetails -> MovieDetailsScreen(
                    state = state,
                    viewModel = viewModel,
                    movie = current.movie,
                    onBack = back,
                    onOpenPlus = { open(AppScreen.Plus) },
                )
                is AppScreen.SeriesDetails -> SeriesDetailsScreen(
                    state = state,
                    viewModel = viewModel,
                    series = current.series,
                    onBack = back,
                    onOpenPlus = { open(AppScreen.Plus) },
                )
                AppScreen.Downloads -> DownloadsScreen(state = state, viewModel = viewModel, onBack = back)
                AppScreen.Plus -> PlusScreen(state = state, viewModel = viewModel, onBack = back)
                is AppScreen.ManageCategories -> ManageCategoriesScreen(
                    state = state,
                    viewModel = viewModel,
                    type = current.type,
                    onBack = back,
                )
            }
        }
    }
}

private fun debugInitialScreens(route: String?, state: AppUiState): List<AppScreen> {
    val cache = (state.library as? LibraryState.Ready)?.cache
    if (route == null || cache == null) return listOf(AppScreen.Home)
    val liveCategory = cache.liveCategories.firstOrNull()
    val moviesCategory = cache.vodCategories.firstOrNull()
    val seriesCategory = cache.seriesCategories.firstOrNull()
    return when (route) {
        "search" -> listOf(AppScreen.Home, AppScreen.Search)
        "library", "library-history" -> listOf(AppScreen.Home, AppScreen.Library)
        "settings" -> listOf(AppScreen.Home, AppScreen.Settings)
        "plus" -> listOf(AppScreen.Home, AppScreen.Plus)
        "downloads" -> listOf(AppScreen.Home, AppScreen.Downloads)
        "categories-live" -> listOf(AppScreen.Home, AppScreen.Categories(CatalogPolicy.CATEGORY_LIVE))
        "categories-movies" -> listOf(AppScreen.Home, AppScreen.Categories(CatalogPolicy.CATEGORY_MOVIES))
        "items-live" -> listOf(
            AppScreen.Home,
            AppScreen.Categories(CatalogPolicy.CATEGORY_LIVE),
            AppScreen.CategoryItems(CatalogPolicy.CATEGORY_LIVE, liveCategory?.id, liveCategory?.name ?: "Live TV"),
        )
        "items-movies" -> listOf(
            AppScreen.Home,
            AppScreen.Categories(CatalogPolicy.CATEGORY_MOVIES),
            AppScreen.CategoryItems(CatalogPolicy.CATEGORY_MOVIES, moviesCategory?.id, moviesCategory?.name ?: "Movies"),
        )
        "items-series" -> listOf(
            AppScreen.Home,
            AppScreen.Categories(CatalogPolicy.CATEGORY_SERIES),
            AppScreen.CategoryItems(CatalogPolicy.CATEGORY_SERIES, seriesCategory?.id, seriesCategory?.name ?: "Series"),
        )
        "manage-categories" -> listOf(AppScreen.Home, AppScreen.ManageCategories(CatalogPolicy.CATEGORY_LIVE))
        "movie" -> cache.movies.firstOrNull()?.let { listOf(AppScreen.Home, AppScreen.MovieDetails(it)) } ?: listOf(AppScreen.Home)
        "series" -> cache.series.firstOrNull()?.let { listOf(AppScreen.Home, AppScreen.SeriesDetails(it)) } ?: listOf(AppScreen.Home)
        else -> listOf(AppScreen.Home)
    }
}

@Composable
private fun PinLockOverlay(viewModel: AppViewModel) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    BackHandler(enabled = true) { }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(enabled = false) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp).width(300.dp)) {
            AppBrandMark()
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Color(0x22F58A2E)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = AccentOrange, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.pin_enter),
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    pin = value.filter { it.isDigit() }.take(4)
                    error = null
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) {
                Spacer(Modifier.height(6.dp))
                Text(error ?: "", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    if (pin.length != 4) {
                        error = context.getString(R.string.pin_limit)
                    } else if (!viewModel.verifyPin(pin)) {
                        error = context.getString(R.string.pin_wrong)
                        pin = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange, contentColor = Color(0xFF1D0F02)),
            ) {
                Text(stringResource(R.string.action_play), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun UnlockButtonPlaceholder() {
    TextButton(onClick = { }) { Text(stringResource(R.string.action_done)) }
}
