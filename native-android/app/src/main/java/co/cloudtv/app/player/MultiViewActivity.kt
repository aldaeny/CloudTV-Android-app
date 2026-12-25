@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package co.cloudtv.app.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import co.cloudtv.app.AppContainer
import co.cloudtv.app.CloudTvApp
import co.cloudtv.app.R
import co.cloudtv.app.data.LibraryState
import co.cloudtv.app.data.LiveChannel
import co.cloudtv.app.data.PlaybackItem
import co.cloudtv.app.ui.theme.CloudTvTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class MultiViewTile(
    val channel: LiveChannel,
    val isBuffering: Boolean = true,
    val error: String? = null,
)

class MultiViewActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private val players = LinkedHashMap<String, ExoPlayer>()
    private val tilesFlow = MutableStateFlow<List<MultiViewTile>>(emptyList())
    private val activeFlow = MutableStateFlow<String?>(null)
    private var maxTiles = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = (application as CloudTvApp).container
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        val maxConnections = container.repository.profile.value?.user?.maxConnections ?: 1
        maxTiles = maxConnections.coerceIn(1, 4)
        setContent {
            BackHandler { finish() }
            val tiles by tilesFlow.collectAsState()
            val activeId by activeFlow.collectAsState()
            CloudTvTheme(darkTheme = true) {
                MultiViewScreen(
                    tiles = tiles,
                    activeId = activeId,
                    maxTiles = maxTiles,
                    players = players,
                    repositoryData = { (container.repository.library.value as? LibraryState.Ready)?.cache?.liveChannels.orEmpty() },
                    favoriteIds = container.repository.prefs.value.favorites.filter { it.type == "live" }.map { it.id }.toSet(),
                    onAdd = { channel -> addChannel(channel) },
                    onRemove = { channel -> removeChannel(channel) },
                    onActivate = { channel -> setActive(channel.id) },
                    onClose = { finish() },
                )
            }
        }
    }

    private fun addChannel(channel: LiveChannel) {
        if (players.size >= maxTiles || players.containsKey(channel.id)) return
        val account = container.repository.activeAccount.value ?: return
        val password = container.repository.passwordFor(account.id) ?: return
        val url = container.repository.resolveStreamUrl(PlaybackItem.live(channel), account, password) ?: run {
            tilesFlow.update { it + MultiViewTile(channel, isBuffering = false, error = "No stream link") }
            return
        }
        val player = ExoPlayer.Builder(this).build()
        player.volume = 0f
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> updateTile(channel.id) { it.copy(isBuffering = true) }
                    Player.STATE_READY -> updateTile(channel.id) { it.copy(isBuffering = false, error = null) }
                    else -> updateTile(channel.id) { it.copy(isBuffering = false) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                updateTile(channel.id) { it.copy(isBuffering = false, error = getString(R.string.player_error_generic)) }
            }
        })
        player.setMediaItem(MediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
        players[channel.id] = player
        tilesFlow.update { it + MultiViewTile(channel) }
        if (activeFlow.value == null) setActive(channel.id)
    }

    private fun removeChannel(channel: LiveChannel) {
        players.remove(channel.id)?.release()
        tilesFlow.update { list -> list.filterNot { it.channel.id == channel.id } }
        if (activeFlow.value == channel.id) {
            val nextId = tilesFlow.value.firstOrNull()?.channel?.id
            activeFlow.value = nextId
            setActive(nextId)
        }
    }

    private fun setActive(channelId: String?) {
        activeFlow.value = channelId
        for ((id, player) in players) {
            player.volume = if (id == channelId) 1f else 0f
        }
    }

    private fun updateTile(channelId: String, transform: (MultiViewTile) -> MultiViewTile) {
        tilesFlow.update { list -> list.map { if (it.channel.id == channelId) transform(it) else it } }
    }

    override fun onStop() {
        super.onStop()
        players.values.forEach { it.pause() }
    }

    override fun onStart() {
        super.onStart()
        players.values.forEach { it.play() }
    }

    override fun onDestroy() {
        players.values.forEach { it.release() }
        players.clear()
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, MultiViewActivity::class.java)
    }
}

@Composable
private fun MultiViewScreen(
    tiles: List<MultiViewTile>,
    activeId: String?,
    maxTiles: Int,
    players: Map<String, ExoPlayer>,
    repositoryData: () -> List<LiveChannel>,
    favoriteIds: Set<String>,
    onAdd: (LiveChannel) -> Unit,
    onRemove: (LiveChannel) -> Unit,
    onActivate: (LiveChannel) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    val isPlus = containerIsPlus(context)

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF06070A))) {
        if (!isPlus) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(context.getString(R.string.multiview_plus_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                Text(context.getString(R.string.multiview_plus_message), color = Color(0xFFB9C0CC))
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onClose) { Text(context.getString(R.string.action_close), color = Color(0xFFF58A2E)) }
            }
        } else if (maxTiles < 2) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(context.getString(R.string.multiview_connection_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                Text(context.getString(R.string.multiview_connection_message), color = Color(0xFFB9C0CC))
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onClose) { Text(context.getString(R.string.action_close), color = Color(0xFFF58A2E)) }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        context.getString(R.string.multiview_title, tiles.size, maxTiles),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (tiles.size < maxTiles) {
                        TextButton(onClick = { showPicker = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFFF58A2E))
                            Spacer(Modifier.width(4.dp))
                            Text(context.getString(R.string.multiview_add_channel), color = Color(0xFFF58A2E))
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = context.getString(R.string.action_close), tint = Color.White)
                    }
                }
                val columns = if (maxTiles <= 2) 1 else 2
                if (tiles.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(context.getString(R.string.multiview_empty_title), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(context.getString(R.string.multiview_empty_message), color = Color(0xFFB9C0CC))
                        Spacer(Modifier.height(16.dp))
                        TextButton(onClick = { showPicker = true }) {
                            Text(context.getString(R.string.multiview_add_channel), color = Color(0xFFF58A2E))
                        }
                    }
                } else {
                    val rows = tiles.chunked(if (maxTiles <= 2) 1 else 2)
                    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (row in rows) {
                            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (tile in row) {
                                    TileView(
                                        tile = tile,
                                        isActiveAudio = tile.channel.id == activeId,
                                        player = players[tile.channel.id],
                                        modifier = Modifier.weight(1f).fillMaxSize(),
                                        onActivate = { onActivate(tile.channel) },
                                        onRemove = { onRemove(tile.channel) },
                                    )
                                }
                                if (row.size < columns && tiles.size < maxTiles) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF12151C))
                                            .clickable { showPicker = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFFF58A2E))
                                            Spacer(Modifier.width(6.dp))
                                            Text(context.getString(R.string.multiview_add_channel), color = Color(0xFFF58A2E))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showPicker) {
            ChannelPicker(
                channels = repositoryData(),
                favoriteIds = favoriteIds,
                excludedIds = tiles.map { it.channel.id }.toSet(),
                onPick = {
                    showPicker = false
                    onAdd(it)
                },
                onDismiss = { showPicker = false },
            )
        }
    }
}

private fun containerIsPlus(context: Context): Boolean {
    val app = context.applicationContext as? CloudTvApp ?: return true
    val container = app.container
    return container.billing.plus.value || container.repository.settings.value.localTrialActive
}

@Composable
private fun TileView(
    tile: MultiViewTile,
    isActiveAudio: Boolean,
    player: ExoPlayer?,
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val targetPlayer = player
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .clickable { onActivate() },
    ) {
        if (targetPlayer != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        this.player = targetPlayer
                    }
                },
                update = { view -> if (view.player !== targetPlayer) view.player = targetPlayer },
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x99000000))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isActiveAudio) {
                Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color(0xFFF58A2E), modifier = Modifier.width(18.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                tile.channel.name,
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = context.getString(R.string.action_close), tint = Color.White)
            }
        }
        if (tile.isBuffering && tile.error == null) {
            CircularProgressIndicator(color = Color(0xFFF58A2E), modifier = Modifier.align(Alignment.Center))
        }
        if (tile.error != null) {
            Text(tile.error, color = Color(0xFFFF6B6B), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center).padding(8.dp))
        }
    }
}

@Composable
private fun ChannelPicker(
    channels: List<LiveChannel>,
    favoriteIds: Set<String>,
    excludedIds: Set<String>,
    onPick: (LiveChannel) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(channels, query, favoriteIds) {
        channels.filter { it.name.lowercase().contains(query.trim().lowercase()) }
            .sortedByDescending { it.id in favoriteIds }
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xDD000000)).clickable { onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF12151C))
                .padding(16.dp)
                .clickable(enabled = false) { },
        ) {
            Text(context.getString(R.string.multiview_pick_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(context.getString(R.string.catalog_search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.height(360.dp)) {
                items(filtered.filterNot { it.id in excludedIds }, key = { it.id }) { channel ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(channel) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(channel.name, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (channel.id in favoriteIds) {
                            Text("★", color = Color(0xFFF58A2E))
                        }
                    }
                }
            }
        }
    }
}
