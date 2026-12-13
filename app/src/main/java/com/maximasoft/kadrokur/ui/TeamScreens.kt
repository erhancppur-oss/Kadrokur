package com.maximasoft.kadrokur.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.engine.Balance
import com.maximasoft.kadrokur.engine.StatsEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun TeamsScreen(groups: List<Group>?, onOpen: (String) -> Unit, onNew: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(s(R.string.tab_teams), style = MaterialTheme.typography.headlineMedium); Text(s(R.string.teams_sub), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { BigButton(s(R.string.create_team), Icons.Rounded.GroupAdd, onClick = onNew) }
        if (groups == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (groups.isEmpty()) item { Empty(Icons.Rounded.EventRepeat, s(R.string.no_teams), s(R.string.no_teams_text)) }
        else items(groups.sortedBy { it.name }, { it.id }) { g ->
            val c = LocalContext.current
            Panel(onClick = { onOpen(g.id) }) { Row(verticalAlignment = Alignment.CenterVertically) {
                Shirt(Color(g.settings.colorA.toInt()), initials(g.name), 52.dp); Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    OneLine(g.name, style = MaterialTheme.typography.titleLarge)
                    OneLine(if (g.weekly) "🔁 " + s(R.string.every_week, Format.weekdayName(c, g.weekday), Format.clock(g.minuteOfDay)) else s(R.string.no_weekly), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ChevronRight, null)
            } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(id: String, onBack: () -> Unit, onEdit: () -> Unit, onMatch: (String) -> Unit, onNewMatch: () -> Unit) {
    val doc by remember(id) { Repo.group(id) }.collectAsState(Doc.Loading)
    val players by remember(id) { Repo.groupPlayers(id) }.collectAsState(null)
    when (val x = doc) {
        Doc.Loading -> { Loading(); return }
        Doc.Missing -> { Page(id, onBack) { p -> Empty(Icons.Rounded.SearchOff, s(R.string.team_missing), s(R.string.match_missing_text), Modifier.padding(p)) }; return }
        is Doc.Failed -> { Page(id, onBack) { p -> Empty(Icons.Rounded.CloudOff, s(R.string.offline_title), s(R.string.offline_text), Modifier.padding(p)) }; return }
        is Doc.Ok -> Group(x.value, players, onBack, onEdit, onMatch, onNewMatch)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Group(g: Group, list: List<Player>?, onBack: () -> Unit, onEdit: () -> Unit, onMatch: (String) -> Unit, onNewMatch: () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val me = Repo.me
    val players = list ?: emptyList()
    val admin = g.isAdmin(me); val member = me in g.memberIds; val mine = players.firstOrNull { it.uid == me }
    var menu by remember { mutableStateOf(false) }; var ask by remember { mutableStateOf<String?>(null) }
    var add by remember { mutableStateOf(false) }; var edit by remember { mutableStateOf<String?>(null) }; var claim by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun run(f: suspend () -> Unit) { busy = true; scope.launch { try { f() } catch (e: CancellationException) { throw e } catch (e: Exception) { Repo.report(e) } finally { busy = false } } }
    Page(g.name, onBack, actions = {
        IconButton({ Share.send(c, Share.groupInvitation(c, g)) }) { Icon(Icons.Rounded.Share, s(R.string.share)) }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, s(R.string.menu)) }
            DropdownMenu(menu, { menu = false }) {
                if (admin) DropdownMenuItem({ Text(s(R.string.edit_team)) }, { menu = false; onEdit() }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                DropdownMenuItem({ Text(s(R.string.report)) }, { menu = false; ask = "report" }, leadingIcon = { Icon(Icons.Rounded.Flag, null) })
                if (g.ownerId == me) DropdownMenuItem({ Text(s(R.string.delete_team)) }, { menu = false; ask = "delete" }, leadingIcon = { Icon(Icons.Rounded.Delete, null) })
                else if (!admin && member) DropdownMenuItem({ Text(s(R.string.leave_team)) }, { menu = false; ask = "leave" }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, null) })
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).turf().padding(20.dp)) {
                Row { Pill("${g.sizeA}v${g.sizeB}", Lime, Color(0xFF16240A)); Spacer(Modifier.weight(1f)); Pill(g.id, Color.Black.copy(alpha = .3f), Color.White, Icons.Rounded.Key) }
                Spacer(Modifier.height(10.dp))
                if (g.weekly) { Text(Format.clock(g.minuteOfDay), color = Color.White, style = MaterialTheme.typography.displayMedium)
                    Text(s(R.string.every, Format.weekdayName(c, g.weekday)), color = Color.White, style = MaterialTheme.typography.titleMedium) }
                else Text(s(R.string.no_weekly), color = Color.White, style = MaterialTheme.typography.titleLarge)
                if (g.venue.isNotBlank()) Text(g.venue, color = Color.White.copy(alpha = .85f))
                if (g.nextMatch != null && g.nextMatchAt + g.durationMin * 60_000L > System.currentTimeMillis()) {
                    Spacer(Modifier.height(14.dp))
                    BigButton(s(R.string.open_next, Format.dayMonth(c, g.nextMatchAt)), Icons.Rounded.SportsSoccer) { onMatch(g.nextMatch) }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (list != null && mine == null) Panel {
                Text(s(R.string.join_team_title), style = MaterialTheme.typography.titleMedium); Text(s(R.string.join_team_text), color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(10.dp))
                BigButton(s(R.string.join_team), Icons.Rounded.GroupAdd) { if (players.any { it.uid == null }) claim = true else Repo.joinGroup(g) }
            }
            if (admin) {
                if (g.weekly) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton(s(R.string.skip_week), Icons.Rounded.EventBusy, Modifier.weight(1f), !busy && g.nextMatch != null) { ask = "skip" }
                        SoftButton(s(R.string.extra_match), Icons.Rounded.Add, Modifier.weight(1f), onClick = onNewMatch)
                    }
                    Text(s(R.string.weekly_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else BigButton(s(R.string.new_team_match), Icons.Rounded.Add, onClick = onNewMatch)
            }
            WhatsAppButton(s(R.string.share_team)) { Share.send(c, Share.groupInvitation(c, g)) }
            Heading(s(R.string.squad, players.size)) { if (admin) TextButton({ add = true }) { Icon(Icons.Rounded.PersonAdd, null); Spacer(Modifier.width(6.dp)); Text(s(R.string.add)) } }
            players.sortedWith(compareByDescending<Player> { it.regular }.thenBy { it.name }).forEach { p -> key(p.id) {
                Surface({ if (admin || p.uid == me) edit = p.id }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) { OneLine(p.name + (if (p.uid == me) " (" + s(R.string.you) + ")" else ""), style = MaterialTheme.typography.titleMedium)
                            OneLine(posName(p.pos) + " · " + s(R.string.games_n, p.stats.games), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (p.regular) Pill(s(R.string.regular), icon = Icons.Rounded.PushPin)
                    }
                }
            } }
            if (admin) Text(s(R.string.regular_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (ask) {
        "report" -> ReportDialog(g.id) { ask = null }
        "skip" -> Confirm(s(R.string.skip_week), s(R.string.skip_week_text), s(R.string.skip_week), true, { run { Repo.skipWeek(g) } }) { ask = null }
        "delete" -> Confirm(s(R.string.delete_team), s(R.string.delete_team_text), s(R.string.delete), true, { Repo.deleteGroup(g.id); onBack() }) { ask = null }
        "leave" -> Confirm(s(R.string.leave_team), s(R.string.leave_match_text), s(R.string.leave), true, { Repo.leaveGroup(g, mine); onBack() }) { ask = null }
    }
    if (add) AddPlayers({ add = false }) { Repo.addGroupNames(g.id, it); add = false }
    if (claim) AlertDialog({ claim = false }, title = { Text(s(R.string.which_one)) }, text = { Column(Modifier.verticalScroll(rememberScrollState())) {
        players.filter { it.uid == null }.forEach { p -> Text(p.name, Modifier.fillMaxWidth().clickable { Repo.joinGroup(g, p.id); claim = false }.padding(14.dp), style = MaterialTheme.typography.titleMedium) } } },
        confirmButton = { TextButton({ Repo.joinGroup(g); claim = false }) { Text(s(R.string.not_in_list)) } }, dismissButton = { TextButton({ claim = false }) { Text(s(R.string.cancel)) } })
    edit?.let { id -> players.firstOrNull { it.id == id }?.let { p ->
        var d by remember(id) { mutableStateOf(p) }; var del by remember { mutableStateOf(false) }
        ModalBottomSheet({ edit = null }, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Avatar(p, 48.dp); Spacer(Modifier.width(12.dp)); Text(p.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall); Pill(s(R.string.power, Balance.strength(d).toInt())) }
                if (admin) {
                    SwitchRow(s(R.string.regular), s(R.string.regular_sub), d.regular) { d = d.copy(regular = it) }
                    val u = p.uid
                    if (u != null && u != g.ownerId) SwitchRow(s(R.string.helper), s(R.string.helper_sub), u in g.adminIds) { on ->
                        Repo.updateGroup(g.id, mapOf("adminIds" to (if (on) (g.adminIds + u).distinct().take(10) else g.adminIds - u), "memberIds" to (g.memberIds + u).distinct())) }
                }
                PersonEditor(d) { d = it }
                BigButton(s(R.string.save), Icons.Rounded.Check, enabled = d.name.isNotBlank()) { Repo.saveGroupPlayer(g.id, d.copy(name = d.name.trim(), uid = p.uid, stats = p.stats)); edit = null }
                if (admin && p.uid != g.ownerId) TextButton({ del = true }, Modifier.fillMaxWidth()) { Text(s(R.string.remove_player), color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(16.dp))
            }
        }
        if (del) Confirm(s(R.string.remove_player), s(R.string.remove_player_text, p.name), s(R.string.delete), true, { Repo.removeGroupPlayer(g.id, p); edit = null }) { del = false }
    } }
}

// ---- statistics ----------------------------------------------------------------------------------------------------

@Composable
fun StatsScreen(matches: List<Match>?, groups: List<Group>?) {
    var sel by remember { mutableStateOf<String?>(null) }
    var mine by remember { mutableStateOf<Stats?>(null) }
    var pids by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val done = matches.orEmpty().filter { it.status == MStatus.FINISHED }
    LaunchedEffect(done) {
        if (matches == null) return@LaunchedEffect
        val ids = HashMap<String, String>(); for (m in done) Repo.myPid(m)?.let { ids[m.code] = it }
        pids = ids; mine = StatsEngine.personal(done) { ids[it.code] }.also { Repo.personalStats = it }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(s(R.string.tab_stats), style = MaterialTheme.typography.headlineMedium)
        if (!groups.isNullOrEmpty()) Choice(listOf<Pair<String?, String>>(null to s(R.string.personal)) + groups.sortedBy { it.name }.map { it.id to it.name }, sel) { sel = it }
        val g = sel
        if (g == null) {
            val st = mine
            if (st == null) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else if (st.games == 0) Empty(Icons.Rounded.Leaderboard, s(R.string.no_stats), s(R.string.no_stats_text)) else Personal(st, done, pids)
        } else key(g) { Table(g) }
    }
}

@Composable
private fun Personal(st: Stats, done: List<Match>, pids: Map<String, String>) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).turf().padding(20.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${st.goals}", color = Color.White, style = MaterialTheme.typography.displayMedium); Spacer(Modifier.width(8.dp)); Text(s(R.string.goals), color = Color.White, modifier = Modifier.padding(bottom = 10.dp)); Spacer(Modifier.weight(1f))
            Text("${st.assists}", color = Color.White, style = MaterialTheme.typography.displayMedium); Spacer(Modifier.width(8.dp)); Text(s(R.string.assists), color = Color.White, modifier = Modifier.padding(bottom = 10.dp))
        }
        Spacer(Modifier.height(8.dp)); Text(s(R.string.last5), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelMedium); Spacer(Modifier.height(4.dp)); FormDots(st.form)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tile(s(R.string.games), "${st.games}", Modifier.weight(1f)); Tile(s(R.string.win_rate), s(R.string.percent_fmt, (st.winRate * 100).toInt()), Modifier.weight(1f)); Tile(s(R.string.mvp_short), "${st.mvps}", Modifier.weight(1f)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tile(s(R.string.wdl), "${st.wins}-${st.draws}-${st.losses}", Modifier.weight(1f)); Tile(s(R.string.avg_rating), if (st.rated > 0) Format.one(st.rating) else "–", Modifier.weight(1f)); Tile(s(R.string.goals_per_game), Format.one(st.goals.toDouble() / st.games), Modifier.weight(1f)) }
    val rated = done.sortedBy { it.startAt }.mapNotNull { m -> pids[m.code]?.let { m.result?.ratings?.get(it) } }.takeLast(12)
    if (rated.size >= 2) Panel { Text(s(R.string.rating_chart), style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(12.dp)); RatingChart(rated) }
}

@Composable
private fun RatingChart(v: List<Double>) {
    val bar = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        v.forEach { x -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Format.one(x), style = MaterialTheme.typography.labelSmall, maxLines = 1); Spacer(Modifier.height(2.dp))
            Surface(Modifier.widthIn(max = 28.dp).fillMaxWidth().height((x * 9.5).dp), shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp), color = bar) {} } }
    }
}

@Composable
private fun Tile(label: String, v: String, modifier: Modifier) = Surface(modifier, RoundedCornerShape(18.dp), MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.padding(8.dp, 14.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(v, style = MaterialTheme.typography.headlineSmall, maxLines = 1); Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) } }

@Composable
private fun Table(gid: String) {
    val players by remember(gid) { Repo.groupPlayers(gid) }.collectAsState(null)
    var by by remember { mutableStateOf("points") }
    val all = players
    if (all == null) { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    val l = all.filter { it.stats.games > 0 }
    if (l.isEmpty()) { Empty(Icons.Rounded.Leaderboard, s(R.string.no_stats), s(R.string.no_team_stats_text)); return }
    Choice(listOf("points" to s(R.string.points), "goals" to s(R.string.goals), "assists" to s(R.string.assists), "games" to s(R.string.attendance), "rating" to s(R.string.rating), "mvp" to s(R.string.mvp_short)), by) { by = it }
    fun v(p: Player): Double = with(p.stats) { when (by) { "goals" -> goals.toDouble(); "assists" -> assists.toDouble(); "games" -> games.toDouble(); "rating" -> rating; "mvp" -> mvps.toDouble(); else -> points.toDouble() } }
    val sorted = l.sortedWith(compareByDescending<Player> { v(it) }.thenBy { it.stats.games }.thenBy { it.name })
    Panel(pad = 8.dp) {
        sorted.forEachIndexed { i, p ->
            Row(Modifier.fillMaxWidth().padding(8.dp, 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(listOf("🥇", "🥈", "🥉").getOrNull(i) ?: "${i + 1}", Modifier.width(32.dp), textAlign = TextAlign.Center)
                Avatar(p, 34.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { OneLine(p.name, style = MaterialTheme.typography.titleSmall); Spacer(Modifier.height(3.dp)); FormDots(p.stats.form) }
                Column(horizontalAlignment = Alignment.End) { Text(if (by == "rating") (if (p.stats.rated > 0) Format.one(p.stats.rating) else "–") else "${v(p).toInt()}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text(s(R.string.games_n, p.stats.games), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (i < sorted.lastIndex) HorizontalDivider()
        }
    }
}
