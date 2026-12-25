package co.cloudtv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import co.cloudtv.app.R
import co.cloudtv.app.data.FootballFixture
import co.cloudtv.app.data.FootballLeagueStandings
import co.cloudtv.app.ui.theme.AccentOrange
import co.cloudtv.app.ui.theme.SoftText
import co.cloudtv.app.util.formatClockTime
import co.cloudtv.app.util.formatDateTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FootballFilter { ALL, LIVE, UPCOMING, FINISHED }

@Composable
fun FootballScreenHost(
    state: AppUiState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var fixtures by remember { mutableStateOf<List<FootballFixture>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(FootballFilter.ALL) }
    var standings by remember { mutableStateOf<FootballLeagueStandings?>(null) }
    var standingsLoading by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }
    var selectedFixture by remember { mutableStateOf<FootballFixture?>(null) }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    LaunchedEffect(today, reloadKey) {
        loading = true
        error = null
        viewModel.loadFootballFixtures(today)
            .onSuccess { fixtures = it }
            .onFailure { error = it.message ?: context.getString(R.string.football_error) }
        loading = false
    }
    LaunchedEffect(state.settings.footballLeagueId, state.settings.footballSeason, reloadKey) {
        if (state.settings.footballLeagueId.isNotBlank() && state.settings.footballSeason.isNotBlank()) {
            standingsLoading = true
            viewModel.loadFootballStandings().onSuccess { standings = it }
            standingsLoading = false
        } else {
            standings = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = stringResource(R.string.football_title),
            onBack = onBack,
            actions = {
                IconButton(onClick = { reloadKey++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_refresh), tint = MaterialTheme.colorScheme.onBackground)
                }
            },
        )
        if (state.settings.footballApiUrl.isBlank()) {
            StateMessage(
                title = stringResource(R.string.football_title),
                message = stringResource(R.string.football_not_configured),
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill(stringResource(R.string.football_filter_all), filter == FootballFilter.ALL, { filter = FootballFilter.ALL })
            FilterPill(stringResource(R.string.football_filter_live), filter == FootballFilter.LIVE, { filter = FootballFilter.LIVE })
            FilterPill(stringResource(R.string.football_filter_upcoming), filter == FootballFilter.UPCOMING, { filter = FootballFilter.UPCOMING })
            FilterPill(stringResource(R.string.football_filter_finished), filter == FootballFilter.FINISHED, { filter = FootballFilter.FINISHED })
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                SectionHeader(title = stringResource(R.string.football_today))
            }
            if (loading) {
                item {
                    StateMessage(
                        title = stringResource(R.string.state_loading),
                        message = "",
                        loading = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (error != null) {
                item {
                    StateMessage(
                        title = stringResource(R.string.football_error),
                        message = error ?: "",
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = { reloadKey++ },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                val filtered = fixtures.filter { fixture ->
                    when (filter) {
                        FootballFilter.ALL -> true
                        FootballFilter.LIVE -> fixture.isLive
                        FootballFilter.UPCOMING -> fixture.isUpcoming
                        FootballFilter.FINISHED -> fixture.isFinished
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        StateMessage(
                            title = stringResource(R.string.football_no_matches),
                            message = "",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { fixture ->
                        FixtureCard(fixture = fixture, onClick = { selectedFixture = fixture })
                    }
                }
            }
            item {
                SectionHeader(title = stringResource(R.string.football_standings))
            }
            val table = standings
            if (table != null && table.rows.isNotEmpty()) {
                items(table.rows, key = { "standing-${it.rank}-${it.teamName}" }) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${row.rank}", color = SoftText, fontSize = 12.sp, modifier = Modifier.width(26.dp))
                        Text(row.teamName, color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${row.played}  ${row.goalsDiff}  ", color = SoftText, fontSize = 12.sp)
                        Text("${row.points}", color = AccentOrange, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                item {
                    Text(
                        if (standingsLoading) stringResource(R.string.loading) else stringResource(R.string.football_standings_unavailable),
                        color = SoftText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.football_disclaimer),
                    color = SoftText.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }

    selectedFixture?.let { fixture ->
        AlertDialog(
            onDismissRequest = { selectedFixture = null },
            title = { Text("${fixture.home.name} vs ${fixture.away.name}") },
            text = {
                Column {
                    Text(fixture.league, color = AccentOrange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (fixture.homeGoals != null || fixture.awayGoals != null) "${fixture.homeGoals ?: 0} - ${fixture.awayGoals ?: 0}" else formatClockTime(fixture.dateMs),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.football_status, fixture.statusLong.ifBlank { fixture.statusShort } + (fixture.elapsed?.let { " ($it')" } ?: "")),
                        color = SoftText,
                        fontSize = 13.sp,
                    )
                    if (fixture.dateMs > 0) {
                        Text(formatDateTime(fixture.dateMs), color = SoftText, fontSize = 13.sp)
                    }
                    if (fixture.venue.isNotBlank()) {
                        Text(stringResource(R.string.football_venue, fixture.venue), color = SoftText, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.football_disclaimer), color = SoftText, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedFixture = null }) { Text(stringResource(R.string.action_close), color = AccentOrange) }
            },
        )
    }
}

@Composable
private fun FixtureCard(fixture: FootballFixture, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fixture.league, color = SoftText, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val statusColor = when {
                fixture.isLive -> AccentOrange
                fixture.isFinished -> SoftText
                else -> Color(0xFF7FB3FF)
            }
            Text(
                when {
                    fixture.isLive -> "LIVE ${fixture.elapsed?.let { "$it'" } ?: ""}".trim()
                    fixture.isFinished -> fixture.statusShort.ifBlank { "FT" }
                    fixture.dateMs > 0 -> formatClockTime(fixture.dateMs)
                    else -> fixture.statusShort
                },
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))
        TeamScoreRow(fixture.home.name, fixture.home.logo, fixture.homeGoals)
        Spacer(Modifier.height(6.dp))
        TeamScoreRow(fixture.away.name, fixture.away.logo, fixture.awayGoals)
    }
}

@Composable
private fun TeamScoreRow(name: String, logo: String, goals: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (logo.isNotBlank()) {
            AsyncImage(model = logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(22.dp))
        } else {
            Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
        }
        Spacer(Modifier.width(8.dp))
        Text(name, color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (goals != null) {
            Text("$goals", color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
