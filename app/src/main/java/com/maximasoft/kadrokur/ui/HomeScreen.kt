package com.maximasoft.kadrokur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import kotlinx.coroutines.delay

@Composable
fun rememberNow(everyMs: Long = 30_000): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(everyMs); now = System.currentTimeMillis() } }
    return now
}

@Composable
fun HomeScreen(matches: List<Match>?, onOpen: (String) -> Unit, onCreate: () -> Unit, onTeam: (String) -> Unit) {
    val now = rememberNow()
    var join by remember { mutableStateOf(false) }
    val profile by Repo.profile.collectAsState()
    val upcoming = matches.orEmpty().filter { it.status == MStatus.OPEN && it.endAt > now }.sortedBy { it.startAt }
    val waiting = matches.orEmpty().filter { it.status == MStatus.OPEN && it.endAt <= now }.sortedByDescending { it.startAt }
    val past = matches.orEmpty().filter { it.status != MStatus.OPEN }.sortedByDescending { it.startAt }
    var all by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s(R.string.hello, profile?.name?.substringBefore(' ').orEmpty()), style = MaterialTheme.typography.headlineMedium)
                    Text(s(if (upcoming.isEmpty()) R.string.home_sub_empty else R.string.home_sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Shirt(Color(0xFF2E9E5B), profile?.number?.takeIf { it > 0 }?.toString() ?: initials(profile?.name ?: ""), 52.dp)
            }
        }
        upcoming.firstOrNull()?.let { m -> item(key = "hero") { HeroCard(m, now) { onOpen(m.code) } } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton(s(R.string.create_match), Icons.Rounded.Add, Modifier.weight(1f), onClick = onCreate)
                SoftButton(s(R.string.join_code), Icons.Rounded.Key, Modifier.weight(1f).heightIn(min = 54.dp)) { join = true }
            }
        }
        if (matches == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (matches.isEmpty()) item { Empty(Icons.Rounded.SportsSoccer, s(R.string.no_matches), s(R.string.no_matches_text)) }
        if (waiting.isNotEmpty()) { item { Heading(s(R.string.waiting_result)) }; items(waiting, { "w" + it.code }) { MatchRow(it) { onOpen(it.code) } } }
        if (upcoming.size > 1) { item { Heading(s(R.string.upcoming)) }; items(upcoming.drop(1), { it.code }) { MatchRow(it) { onOpen(it.code) } } }
        if (past.isNotEmpty()) {
            item { Heading(s(R.string.past)) }
            items(if (all) past else past.take(8), { it.code }) { MatchRow(it) { onOpen(it.code) } }
            if (!all && past.size > 8) item { TextButton({ all = true }, Modifier.fillMaxWidth()) { Text(s(R.string.show_all, past.size)) } }
        }
    }
    if (join) JoinDialog({ join = false }, { join = false; onOpen(it) }, { join = false; onTeam(it) })
}

@Composable
private fun HeroCard(m: Match, now: Long, onClick: () -> Unit) {
    val c = LocalContext.current
    val players by remember(m.code) { Repo.players(m.code) }.collectAsState(emptyList())
    val roster = Roster.of(m, players)
    val mine = players.firstOrNull { it.uid == Repo.me }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).turf().clickable(onClick = onClick).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(s(R.string.next_match), Lime, Color(0xFF16240A)); Spacer(Modifier.weight(1f))
            Pill(Format.countdown(c, m.startAt, now), Color.Black.copy(alpha = .3f), Color.White, Icons.Rounded.Schedule)
        }
        Spacer(Modifier.height(14.dp))
        Text(Format.matchName(c, m), color = Color.White, style = MaterialTheme.typography.headlineMedium, maxLines = 2)
        Text(Format.date(c, m.startAt) + " · " + Format.time(c, m.startAt), color = Color.White.copy(alpha = .88f), style = MaterialTheme.typography.titleMedium)
        if (m.venue.isNotBlank() && m.title.isNotBlank()) OneLine(m.venue, color = Color.White.copy(alpha = .75f))
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                LinearProgressIndicator({ if (m.capacity == 0) 0f else roster.playing.size / m.capacity.toFloat() }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = Lime, trackColor = Color.Black.copy(alpha = .3f), drawStopIndicator = {}, gapSize = 0.dp)
                Spacer(Modifier.height(6.dp))
                Text(s(R.string.players_count, roster.playing.size, m.capacity) + " · " + m.format, color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(14.dp))
            Pill(s(when (mine?.status) { Rsvp.IN -> if (roster.waiting.any { it.id == mine.id }) R.string.you_waiting else R.string.you_in; Rsvp.OUT -> R.string.you_out; Rsvp.MAYBE -> R.string.you_maybe; else -> R.string.you_none }),
                Color.White.copy(alpha = .92f), Color(0xFF12351F))
        }
    }
}

@Composable
fun MatchRow(m: Match, onClick: () -> Unit) {
    val c = LocalContext.current
    Panel(onClick = onClick, pad = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.widthIn(min = 58.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp)).padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Format.weekday(c, m.startAt), fontSize = 11.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(Format.day(c, m.startAt), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(Format.month(c, m.startAt), fontSize = 11.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                OneLine(Format.matchName(c, m), style = MaterialTheme.typography.titleMedium)
                OneLine(Format.time(c, m.startAt) + " · " + m.format + (if (m.venue.isNotBlank()) " · " + m.venue else ""), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            when {
                m.status == MStatus.CANCELLED -> Pill(s(R.string.cancelled), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                m.status == MStatus.FINISHED && m.result != null -> Text("${m.result.scoreA}-${m.result.scoreB}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                else -> Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun JoinDialog(onClose: () -> Unit, onMatch: (String) -> Unit, onGroup: (String) -> Unit) {
    var raw by remember { mutableStateOf("") }
    val code = Repo.cleanCode(raw)
    AlertDialog(onClose, title = { Text(s(R.string.join_title)) }, text = {
        Column {
            Text(s(R.string.join_text)); Spacer(Modifier.height(12.dp))
            OutlinedTextField(raw, { raw = it.take(200) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(s(R.string.join_hint)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center, letterSpacing = 3.sp, fontWeight = FontWeight.Bold))
        }
    }, confirmButton = {
        Row {
            TextButton({ onGroup(code) }, enabled = code.length == 6) { Text(s(R.string.team_code)) }
            TextButton({ if (Regex("[?&]g=").containsMatchIn(raw)) onGroup(code) else onMatch(code) }, enabled = code.length == 6) { Text(s(R.string.match_code)) }
        }
    }, dismissButton = { TextButton(onClose) { Text(s(R.string.cancel)) } })
}
