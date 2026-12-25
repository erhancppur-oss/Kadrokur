package com.maximasoft.kadrokur.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.ads.Ads
import com.maximasoft.kadrokur.data.*

@Composable
fun ResultTab(ui: MatchUi) {
    val m = ui.m; val r = m.result
    val now = rememberNow()
    var edit by remember { mutableStateOf(false) }
    var cards by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            edit -> ResultEditor(ui) { edit = false }
            r == null || m.status != MStatus.FINISHED -> {
                Empty(Icons.Rounded.Scoreboard, s(R.string.no_result), s(when {
                    m.lineup.isEmpty -> R.string.no_result_lineup; now < m.startAt -> R.string.no_result_before; ui.admin -> R.string.no_result_admin; else -> R.string.no_result_player }))
                if (ui.admin && m.status == MStatus.OPEN && now >= m.startAt && !m.lineup.isEmpty) BigButton(s(R.string.enter_result), Icons.Rounded.Scoreboard) { edit = true }
            }
            else -> {
                ScoreBoard(ui, r)
                WhatsAppButton(s(R.string.share_result)) { cards = true }
                if (ui.admin) SoftButton(s(R.string.edit_result), Icons.Rounded.Edit, Modifier.fillMaxWidth()) { edit = true }
                if (m.settings.ratings && ui.mine != null && (ui.mine.id in m.lineup.a || ui.mine.id in m.lineup.b)) RateCard(ui)
                if (r.ratings.isNotEmpty()) RatingsTable(ui, r)
                else if (m.settings.ratings) Text(s(R.string.ratings_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (cards) ShareCards(ui) { cards = false }
}

@Composable
private fun ScoreBoard(ui: MatchUi, r: MatchResult) {
    val m = ui.m; val st = m.settings
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).turf(ball = false).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Shirt(Color(st.colorA.toInt()), "", 52.dp); Text(teamA(st), color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
            Text("${r.scoreA} - ${r.scoreB}", color = Color.White, style = MaterialTheme.typography.displayMedium)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Shirt(Color(st.colorB.toInt()), "", 52.dp); Text(teamB(st), color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
        }
        fun lines(t: List<String>) = t.filter { (r.goals[it] ?: 0) > 0 || (r.assists[it] ?: 0) > 0 }.sortedByDescending { (r.goals[it] ?: 0) * 10 + (r.assists[it] ?: 0) }
        val a = lines(m.lineup.a); val b = lines(m.lineup.b)
        if (a.isNotEmpty() || b.isNotEmpty()) Row(Modifier.padding(top = 12.dp)) {
            @Composable fun side(l: List<String>, al: Alignment.Horizontal) = Column(Modifier.weight(1f), horizontalAlignment = al) { l.forEach { id ->
                val g = r.goals[id] ?: 0; val x = r.assists[id] ?: 0
                Text(shortName(ui.names[id] ?: "?") + (if (g > 0) "  ⚽$g" else "") + (if (x > 0) "  👟$x" else ""), color = Color.White.copy(alpha = .92f), style = MaterialTheme.typography.bodyMedium) } }
            side(a, Alignment.Start); side(b, Alignment.End)
        }
        r.mvp?.let { ui.names[it] }?.let { Spacer(Modifier.height(12.dp)); Pill("★ " + s(R.string.mvp) + ": " + it, Color(0xFFFFC857), Color(0xFF3B2900)) }
    }
}

@Composable
private fun ResultEditor(ui: MatchUi, onDone: () -> Unit) {
    val m = ui.m; val c = LocalContext.current; val old = m.result
    var a by remember { mutableIntStateOf(old?.scoreA ?: 0) }
    var b by remember { mutableIntStateOf(old?.scoreB ?: 0) }
    val goals = remember { mutableStateMapOf<String, Int>().apply { old?.goals?.let { putAll(it) } } }
    val assists = remember { mutableStateMapOf<String, Int>().apply { old?.assists?.let { putAll(it) } } }
    val sumA = m.lineup.a.sumOf { goals[it] ?: 0 }; val sumB = m.lineup.b.sumOf { goals[it] ?: 0 }
    Panel {
        Text(s(R.string.score), style = MaterialTheme.typography.titleMedium)
        listOf(Triple(teamA(m.settings), a) { v: Int -> a = v }, Triple(teamB(m.settings), b) { v: Int -> b = v }).forEach { (n, v, set) ->
            Row(verticalAlignment = Alignment.CenterVertically) { OneLine(n, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Stepper(v, 0..99, n, onChange = set) } }
    }
    Panel {
        Text(s(R.string.goals_assists), style = MaterialTheme.typography.titleMedium)
        Text(s(R.string.goals_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf(teamA(m.settings) to m.lineup.a, teamB(m.settings) to m.lineup.b).forEachIndexed { i, (n, ids) ->
            Row(Modifier.padding(top = 12.dp)) { OneLine(n, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("⚽ " + s(R.string.goal), Modifier.width(126.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) }
            ids.forEach { id -> key(id) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) { OneLine(ui.names[id] ?: "?", Modifier.weight(1f)); Stepper(goals[id] ?: 0, 0..30, s(R.string.goal)) { v ->
                        val d = v - (goals[id] ?: 0); goals[id] = v
                        // the score follows the scorers, but never drops below them
                        if (i == 0) a = maxOf(a + (if (a == sumA) d else 0), m.lineup.a.sumOf { goals[it] ?: 0 }) else b = maxOf(b + (if (b == sumB) d else 0), m.lineup.b.sumOf { goals[it] ?: 0 }) } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("👟 " + s(R.string.assist), Modifier.weight(1f).padding(start = 14.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Stepper(assists[id] ?: 0, 0..30, s(R.string.assist)) { assists[id] = it } }
                    HorizontalDivider()
                }
            } }
        }
    }
    val bad = a < sumA || b < sumB
    if (bad) Text(s(R.string.score_low), color = MaterialTheme.colorScheme.error)
    BigButton(s(R.string.save_result), Icons.Rounded.Check, enabled = !bad) {
        Repo.saveResult(m, MatchResult(a, b, goals.filterValues { it > 0 }, assists.filterValues { it > 0 }, old?.ratings ?: emptyMap(), old?.mvp), m.lineup)
        com.maximasoft.kadrokur.kit.Sfx.whistle()
        onDone(); c.activity()?.let { Ads.maybeInterstitial(it) }
    }
    TextButton(onDone, Modifier.fillMaxWidth()) { Text(s(R.string.cancel)) }
}

@Composable
private fun RateCard(ui: MatchUi) {
    val m = ui.m
    val saved by remember(m.code) { Repo.myRating(m.code) }.collectAsState(null)
    var open by remember { mutableStateOf(false) }
    val scores = remember(saved) { mutableStateMapOf<String, Int>().apply { saved?.first?.let { putAll(it) } } }
    var mvp by remember(saved) { mutableStateOf(saved?.second) }
    val mates = (m.lineup.a + m.lineup.b).filter { it != ui.mine?.id && it in ui.names }
    Panel {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Star, null, tint = Color(0xFFFFC857)); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(s(if (saved == null) R.string.rate_title else R.string.rate_done), style = MaterialTheme.typography.titleMedium)
                Text(s(R.string.rate_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, s(if (open) R.string.collapse else R.string.expand))
        }
        if (open) {
            mates.forEach { id -> key(id) {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ mvp = if (mvp == id) null else id }) { Icon(if (mvp == id) Icons.Rounded.Star else Icons.Rounded.StarBorder, s(R.string.mvp), tint = Color(0xFFE5A100)) }
                    Column(Modifier.weight(1f)) {
                        Row { OneLine(ui.names[id] ?: "?", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(scores[id]?.toString() ?: "–", fontWeight = FontWeight.Bold) }
                        Slider((scores[id] ?: 6).toFloat(), { scores[id] = Math.round(it) }, valueRange = 1f..10f, steps = 8)
                    }
                }
            } }
            BigButton(s(R.string.send_rating), Icons.Rounded.Check, enabled = scores.isNotEmpty() || mvp != null) { Repo.rate(m.code, scores.toMap(), mvp); open = false }
        }
    }
}

@Composable
private fun RatingsTable(ui: MatchUi, r: MatchResult) {
    Panel {
        Text(s(R.string.ratings), style = MaterialTheme.typography.titleMedium)
        r.ratings.entries.sortedByDescending { it.value }.forEach { (id, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                OneLine((if (r.mvp == id) "⭐ " else "") + (ui.names[id] ?: "?"), Modifier.weight(1f))
                Pill(Format.one(v), if (v >= 7.5) Color(0xFF1F7A43) else if (v >= 5.5) Color(0xFF8A6A10) else Color(0xFF9E3A30), Color.White)
            }
        }
    }
}
