package com.maximasoft.kadrokur.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.ads.Ads
import com.maximasoft.kadrokur.ads.adsRemoved
import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Portrait pitch: side A defends the bottom goal, side B the top one. */
@Composable
fun Pitch(lineup: Lineup, players: Map<String, Player>, st: MatchSettings, modifier: Modifier = Modifier, highlight: String? = null, onDrop: ((String, Boolean, Float, Float) -> Unit)? = null) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(.64f).clip(RoundedCornerShape(22.dp))) {
        PitchPicture(Modifier.fillMaxSize())
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val most = maxOf(lineup.a.size, lineup.b.size)
        // scaled with the pitch, so the rows never overlap on small phones
        val size: Dp = (when { most <= 7 -> 44.dp; most <= 9 -> 40.dp; else -> 36.dp }) * (maxWidth / 372.dp).coerceIn(.6f, 1.25f)
        val px = with(LocalDensity.current) { size.toPx() }
        val nameSize = with(LocalDensity.current) { (if (most > 8) 9.dp else 10.dp).toSp() }; val nameLine = with(LocalDensity.current) { 13.dp.toSp() }
        val topPad = px * .62f; val bottomPad = px * .95f; val half = h / 2
        fun screen(isA: Boolean, p: Pair<Float, Float>): Offset {
            val x = (if (isA) p.first else 1 - p.first) * w
            val y = if (isA) h - bottomPad - p.second * (half - bottomPad - px * .55f) else topPad + p.second * (half - topPad - px * .85f)
            return Offset(x, y)
        }
        fun side(o: Offset): Triple<Boolean, Float, Float> {
            val isA = o.y > half
            val y = if (isA) (h - bottomPad - o.y) / (half - bottomPad - px * .55f) else (o.y - topPad) / (half - topPad - px * .85f)
            return Triple(isA, (if (isA) o.x / w else 1 - o.x / w).coerceIn(.07f, .93f), y.coerceIn(0f, 1f))
        }
        for ((ids, isA) in listOf(lineup.a to true, lineup.b to false)) ids.forEachIndexed { i, id ->
            key(id) {
                val base = screen(isA, lineup.spots[id] ?: ((i + 1f) / (ids.size + 1f) to .5f))
                var drag by remember(id) { mutableStateOf(Offset.Zero) }
                var active by remember(id) { mutableStateOf(false) }
                val p = players[id]; val haptic = LocalHapticFeedback.current
                val curBase by rememberUpdatedState(base); val curDrop by rememberUpdatedState(onDrop)
                val color = Color((if (isA) st.colorA else st.colorB).toInt())
                val nm = p?.name ?: "?"
                Column(Modifier.zIndex(if (active) 2f else 0f).offset { IntOffset((base.x + drag.x - px * .8f).roundToInt(), (base.y + drag.y - px / 2).roundToInt()) }
                    .width(size * 1.6f).semantics { contentDescription = nm }
                    .then(if (onDrop == null) Modifier else Modifier.pointerInput(id) {
                        detectDragGesturesAfterLongPress(onDragStart = { active = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragEnd = { val (a, x, y) = side(curBase + drag); active = false; drag = Offset.Zero; curDrop?.invoke(id, a, x, y) },
                            onDragCancel = { active = false; drag = Offset.Zero }) { ch, d -> ch.consume(); drag += d }
                    }), horizontalAlignment = Alignment.CenterHorizontally) {
                    Shirt(color, p?.number?.takeIf { it > 0 }?.toString() ?: initials(nm), if (active) size * 1.15f else size, glow = active || id == highlight)
                    Box(Modifier.background(Color.Black.copy(alpha = .58f), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp)) {
                        OneLine(shortName(nm), style = MaterialTheme.typography.labelSmall.copy(fontSize = nameSize, lineHeight = nameLine, fontWeight = FontWeight.Bold), color = Color.White) }
                }
            }
        }
    } }
}

@Composable
fun TeamsBar(st: MatchSettings, l: Lineup) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Shirt(Color(st.colorA.toInt()), "", 30.dp); Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) { OneLine(teamA(st), style = MaterialTheme.typography.titleMedium); Text(l.formA, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { OneLine(teamB(st), style = MaterialTheme.typography.titleMedium); Text(l.formB, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.width(6.dp)); Shirt(Color(st.colorB.toInt()), "", 30.dp)
    }
}

// ---- line-up tab of a match ----------------------------------------------------------------------------------------

@Composable
fun LineupTab(ui: MatchUi, onEditor: (Boolean) -> Unit) {
    val m = ui.m; val st = m.settings; val c = LocalContext.current
    val proposals by remember(m.code) { Repo.proposals(m.code) }.collectAsState(emptyList())
    val votes by remember(m.code) { Repo.votes(m.code) }.collectAsState(emptyMap())
    val mayPropose = m.status == MStatus.OPEN && ui.mine != null && (st.proposals == "all" || (st.proposals == "selected" && ui.me in m.proposerIds))
    val l = m.lineup
    var cards by remember { mutableStateOf(false) }
    val stale = !l.isEmpty && m.status == MStatus.OPEN && (l.a + l.b).toSet() != ui.roster.playing.map { it.id }.toSet()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (l.isEmpty) Panel { Empty(Icons.Rounded.AutoAwesome, s(R.string.no_lineup), s(if (ui.admin) R.string.no_lineup_admin else R.string.no_lineup_player)) }
        else {
            if (stale) Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(14.dp)) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.onTertiaryContainer); Spacer(Modifier.width(10.dp)); Text(s(R.string.lineup_stale), color = MaterialTheme.colorScheme.onTertiaryContainer) } }
            TeamsBar(st, l)
            Pitch(l, ui.byId, st, highlight = ui.mine?.id)
            ReportCard(ui, l)
            WhatsAppButton(s(R.string.share_lineup)) { cards = true }
            if (l.by.isNotBlank()) Text(s(R.string.lineup_by, l.by), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ui.admin && m.status == MStatus.OPEN) BigButton(s(if (l.isEmpty) R.string.build_ai else R.string.edit_lineup), Icons.Rounded.AutoAwesome, enabled = ui.roster.playing.size >= 2) { onEditor(false) }
        if (mayPropose) SoftButton(s(if (proposals.any { it.uid == ui.me }) R.string.edit_proposal else R.string.propose_lineup), Icons.Rounded.Lightbulb, Modifier.fillMaxWidth(), ui.roster.playing.size >= 2) { onEditor(true) }
        if (m.status == MStatus.OPEN && ui.roster.playing.size < 2) Text(s(R.string.need_players), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (proposals.isNotEmpty() && st.proposals != "off") {
            Heading(s(R.string.proposals))
            val count = votes.values.groupingBy { it }.eachCount(); val my = votes[ui.me]
            proposals.sortedByDescending { count[it.uid] ?: 0 }.forEach { p -> key(p.uid) { ProposalCard(ui, p, count[p.uid] ?: 0, my == p.uid) } }
        }
    }
    if (cards) ShareCards(ui) { cards = false }
}

@Composable
private fun ReportCard(ui: MatchUi, l: Lineup) {
    val c = LocalContext.current
    val a = l.a.mapNotNull { ui.byId[it] }; val b = l.b.mapNotNull { ui.byId[it] }
    if (a.isEmpty() || b.isEmpty()) return
    val r = remember(a, b) { Balance.report(a, b) }
    val na = teamA(ui.m.settings); val nb = teamB(ui.m.settings)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { BalanceGauge(r.balance, 96.dp); Text(s(R.string.balance), style = MaterialTheme.typography.labelMedium) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) { WinBar(r, ui.m.settings); Spacer(Modifier.height(8.dp)); Text(Commentary.local(c, r, na, nb), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
fun WinBar(r: BalanceReport, st: MatchSettings) {
    Row(Modifier.fillMaxWidth()) { Text("%${r.winA}".let { if (s(R.string.percent_first) == "1") it else "${r.winA}%" }, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f))
        Text("%${r.winB}".let { if (s(R.string.percent_first) == "1") it else "${r.winB}%" }, fontWeight = FontWeight.Bold) }
    Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)) {
        Box(Modifier.weight(r.winA.toFloat()).fillMaxHeight().background(Color(st.colorA.toInt()))); Spacer(Modifier.width(2.dp))
        Box(Modifier.weight(r.winB.toFloat()).fillMaxHeight().background(Color(st.colorB.toInt())))
    }
}

@Composable
private fun ProposalCard(ui: MatchUi, p: Proposal, votes: Int, voted: Boolean) {
    var open by remember { mutableStateOf(false) }
    val m = ui.m
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(s(R.string.proposal_of, p.name), style = MaterialTheme.typography.titleMedium)
                Text(s(R.string.balance) + " ${p.lineup.balance} · " + s(R.string.votes, votes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (m.settings.voting && m.status == MStatus.OPEN) FilterChip(voted, { Repo.vote(m.code, if (voted) null else p.uid) }, { Text("$votes") }, leadingIcon = { Icon(Icons.Rounded.ThumbUp, s(R.string.vote), Modifier.size(18.dp)) })
            IconButton({ open = !open }) { Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, s(if (open) R.string.collapse else R.string.expand)) }
        }
        AnimatedVisibility(open) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(4.dp)); Pitch(p.lineup, ui.byId, m.settings)
            if (ui.admin && m.status == MStatus.OPEN) BigButton(s(R.string.use_this), Icons.Rounded.Check) { Repo.saveLineup(m.code, p.lineup.copy(by = p.name)) }
            if (ui.admin || p.uid == ui.me) TextButton({ Repo.deleteProposal(m.code, p.uid) }) { Text(s(R.string.delete), color = MaterialTheme.colorScheme.error) }
        } }
    }
}

// ---- share cards ---------------------------------------------------------------------------------------------------

private val unlocked = mutableStateOf(false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCards(ui: MatchUi, onClose: () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val m = ui.m
    val a = teamA(m.settings); val b = teamB(m.settings)
    var look by remember { mutableIntStateOf(0) }
    val noAds = adsRemoved()
    var file by remember { mutableStateOf<java.io.File?>(null) }
    var bmp by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(look, m, ui.players) {
        bmp = null
        val (f, i) = withContext(Dispatchers.Default) { val f = Share.card(c, m, ui.players, a, b, Share.looks[look])
            f to android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }) }
        file = f; bmp = i?.let { it.asImageBitmap() }
    }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.height(400.dp), contentAlignment = Alignment.Center) { bmp?.let { androidx.compose.foundation.Image(it, s(R.string.card_preview), Modifier.fillMaxHeight().aspectRatio(it.width / it.height.toFloat()).clip(RoundedCornerShape(18.dp))) } ?: CircularProgressIndicator() }
            Choice(Share.looks.indices.map { it to (s(listOf(R.string.look_turf, R.string.look_night, R.string.look_derby)[it]) + (if (it > 0 && !unlocked.value && !noAds) " 🎬" else "")) }, look) { i ->
                if (i == 0 || unlocked.value) look = i else c.activity()?.let { Ads.rewarded(it) { unlocked.value = true; look = i } } }
            WhatsAppButton(s(R.string.share_picture)) { file?.let { Share.send(c, Format.matchName(c, m) + "\n" + Share.matchLink(m.code), it) } }
            SoftButton(s(R.string.share_text), Icons.AutoMirrored.Rounded.Notes, Modifier.fillMaxWidth()) { Share.send(c, Share.lineupText(c, m, ui.names, a, b)) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---- editor --------------------------------------------------------------------------------------------------------

@Composable
fun LineupEditor(code: String, propose: Boolean, onBack: () -> Unit) {
    val doc by remember(code) { Repo.match(code) }.collectAsState(Doc.Loading)
    val players by remember(code) { Repo.players(code) }.collectAsState(null)
    val proposals by remember(code) { Repo.proposals(code) }.collectAsState(null)
    val m = (doc as? Doc.Ok)?.value; val pl = players; val pr = proposals
    if (m == null || pl == null || pr == null || (pl.isEmpty())) { Loading(); return }
    key(m.code) { Editor(m, pl, if (propose) pr.firstOrNull { it.uid == Repo.me }?.lineup else m.lineup, propose, onBack) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(m: Match, all: List<Player>, saved: Lineup?, propose: Boolean, onBack: () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    val byId = all.associateBy { it.id }
    val playing = Roster.of(m, all).playing
    val st = m.settings; val na = teamA(st); val nb = teamB(st)
    val rules = remember { mutableStateListOf<Rule>() }
    var list by remember { mutableStateOf<List<Suggestion>>(emptyList()) }
    var extra by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var dirty by remember { mutableStateOf(false) }
    var leave by remember { mutableStateOf(false) }
    var ruleSheet by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf<String?>(null) }
    var thinking by remember { mutableStateOf(false) }

    /** Side A gets its full size only when enough people are coming; otherwise both sides shrink together. */
    fun sideA(n: Int) = if (m.sizeA == m.sizeB) (n + 1) / 2 else (n * m.sizeA / m.capacity.toFloat()).roundToInt().coerceIn(1, n - 1)
    var l by remember { mutableStateOf(run {
        val ids = playing.map { it.id }.toSet()
        // drop the people who left, put the newcomers into the smaller side
        if (saved == null || saved.isEmpty) Lineup() else {
            val a = saved.a.filter { it in ids }.toMutableList(); val b = saved.b.filter { it in ids }.toMutableList()
            val new = playing.filter { it.id !in a && it.id !in b }
            if (new.isEmpty() && a.size + b.size == saved.a.size + saved.b.size) saved
            else { new.forEach { if (a.size <= b.size) a += it.id else b += it.id }; Balance.build(a.mapNotNull { byId[it] }, b.mapNotNull { byId[it] }).lineup }
        }
    }) }
    fun comment(x: Lineup) {
        val rep = Balance.report(x.a.mapNotNull { byId[it] }, x.b.mapNotNull { byId[it] })
        text = Commentary.local(c, rep, na, nb); thinking = true
        scope.launch { val t = Commentary.gemini(c, rep, na, nb, x.formA, x.formB); if (l === x) { if (t != null) text = t; thinking = false } }
    }
    fun pick(x: Suggestion) { l = x.lineup; dirty = true; comment(x.lineup) }
    fun suggest() {
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.Default) { Balance.suggest(playing, sideA(playing.size), rules.toList(), if (extra) 6 else 3) }
            list = r; busy = false; com.maximasoft.kadrokur.kit.Sfx.kick(); r.firstOrNull()?.let { pick(it) }
        }
    }
    LaunchedEffect(Unit) { if (l.isEmpty && playing.size >= 2) suggest() }
    val a = l.a.mapNotNull { byId[it] }; val b = l.b.mapNotNull { byId[it] }
    val rep = remember(l.a, l.b, all) { Balance.report(a, b) }

    fun drop(id: String, toA: Boolean, x: Float, y: Float) {
        val fromA = id in l.a
        // dropped on somebody: they trade places
        val other = (if (toA) l.a else l.b).filter { it != id }.minByOrNull { o -> l.spots[o]?.let { hypot(it.first - x, (it.second - y) * .72f) } ?: 9f }
            ?.takeIf { o -> l.spots[o]?.let { hypot(it.first - x, (it.second - y) * .72f) < .10f } ?: false }
        val spots = l.spots.toMutableMap(); var na2 = l.a; var nb2 = l.b
        if (other != null) {
            val mine = spots[id]; spots[id] = spots.getValue(other); if (mine != null) spots[other] = mine
            if (fromA != toA) { na2 = l.a.map { if (it == id) other else if (it == other) id else it }; nb2 = l.b.map { if (it == id) other else if (it == other) id else it } }
        } else {
            if (fromA != toA) { if ((if (fromA) l.a else l.b).size <= 1) return
                if (toA) { nb2 = l.b - id; na2 = l.a + id } else { na2 = l.a - id; nb2 = l.b + id } }
            spots[id] = x to y
        }
        val r = Balance.report(na2.mapNotNull { byId[it] }, nb2.mapNotNull { byId[it] })
        l = l.copy(a = na2, b = nb2, spots = spots, balance = r.balance, formA = if (na2.size == l.a.size) l.formA else "", formB = if (nb2.size == l.b.size) l.formB else "")
        dirty = true; thinking = false
        if (fromA != toA) text = Commentary.local(c, r, na, nb)
    }
    BackHandler(dirty) { leave = true }
    Page(s(if (propose) R.string.propose_lineup else R.string.build_lineup), { if (dirty) leave = true else onBack() }, bottom = {
        BigButton(s(if (propose) R.string.send_proposal else R.string.save_lineup), Icons.Rounded.Check, Modifier.padding(16.dp, 8.dp), !l.isEmpty && !busy) {
            val done = l.copy(balance = rep.balance, by = Repo.profile.value?.name ?: "")
            if (propose) Repo.propose(m.code, done) else Repo.saveLineup(m.code, done)
            onBack()
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (playing.size < 2) { Empty(Icons.Rounded.Groups, s(R.string.no_lineup), s(R.string.need_players)); return@Column }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BalanceGauge(rep.balance, 92.dp); Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) { Text(s(R.string.balance) + " · " + s(if (rep.balance >= 85) R.string.bal_great else if (rep.balance >= 65) R.string.bal_ok else R.string.bal_bad), style = MaterialTheme.typography.titleMedium); WinBar(rep, st) }
            }
            if (list.size > 1) Choice(list.indices.map { it to s(R.string.option_n, it + 1) + " · ${list[it].report.balance}" }, list.indexOfFirst { it.lineup.a.toSet() == l.a.toSet() }) { i -> pick(list[i]) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(s(if (list.isEmpty()) R.string.ai_build else R.string.ai_again), Icons.Rounded.AutoAwesome, Modifier.weight(1f), !busy) { suggest() }
                SoftButton(s(R.string.rules) + (if (rules.isNotEmpty()) " (${rules.size})" else ""), Icons.Rounded.Link, Modifier.weight(1f)) { ruleSheet = true }
            }
            if (!extra && list.isNotEmpty()) TextButton({ c.activity()?.let { Ads.rewarded(it) { extra = true; suggest() } } }, Modifier.fillMaxWidth()) { Text((if (adsRemoved()) "" else "🎬 ") + s(R.string.more_options)) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            TeamsBar(st, l)
            if (!l.isEmpty) Pitch(l, byId, st) { id, toA, x, y -> drop(id, toA, x, y) }
            Text(s(R.string.drag_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            text?.let { t -> Panel { Row { Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(10.dp)); Column {
                Text(s(R.string.ai_comment), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t); if (thinking) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth()) } } } } }
            if (a.isNotEmpty() && b.isNotEmpty()) {
                FormationRow(na, a.size, l.formA) { f -> l = l.copy(formA = f, spots = l.spots + Formations.place(a, f)); dirty = true }
                FormationRow(nb, b.size, l.formB) { f -> l = l.copy(formB = f, spots = l.spots + Formations.place(b, f)); dirty = true }
                Compare(rep)
            }
        }
    }
    if (leave) Confirm(s(R.string.discard_title), s(R.string.discard_text), s(R.string.discard), true, onBack) { leave = false }
    if (ruleSheet) RulesSheet(playing, rules, { ruleSheet = false }) { ruleSheet = false; suggest() }
}

@Composable
private fun FormationRow(name: String, n: Int, f: String, onPick: (String) -> Unit) {
    Column { Text(s(R.string.formation_of, name), style = MaterialTheme.typography.labelLarge); Choice(Formations.options(n).filter { it.isNotEmpty() }.map { it to it }, f, onSelect = onPick) }
}

@Composable
private fun Compare(r: BalanceReport) {
    Panel {
        Text(s(R.string.comparison), style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(6.dp))
        @Composable fun row(label: String, x: Double, y: Double, max: Double) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Format.one(x), Modifier.width(42.dp), fontWeight = FontWeight.Bold)
                LinearProgressIndicator({ (x / max).toFloat().coerceIn(0f, 1f) }, Modifier.weight(1f).height(6.dp).scale(-1f, 1f), gapSize = 0.dp, drawStopIndicator = {})
                Text(label, Modifier.width(92.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                LinearProgressIndicator({ (y / max).toFloat().coerceIn(0f, 1f) }, Modifier.weight(1f).height(6.dp), gapSize = 0.dp, drawStopIndicator = {})
                Text(Format.one(y), Modifier.width(42.dp), fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
        row(s(R.string.strength), r.a.strength, r.b.strength, 100.0); row(s(R.string.skill_speed), r.a.speed, r.b.speed, 10.0); row(s(R.string.skill_stamina), r.a.stamina, r.b.stamina, 10.0)
        row(s(R.string.skill_defence), r.a.defence, r.b.defence, 10.0); row(s(R.string.attack), r.a.attack, r.b.attack, 10.0); row(s(R.string.skill_keeper), r.a.keeper, r.b.keeper, 10.0)
        if (r.a.age > 0 && r.b.age > 0) row(s(R.string.age), r.a.age, r.b.age, 60.0)
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RulesSheet(players: List<Player>, rules: MutableList<Rule>, onClose: () -> Unit, onApply: () -> Unit) {
    var p1 by remember { mutableStateOf<String?>(null) }; var p2 by remember { mutableStateOf<String?>(null) }
    val names = players.associate { it.id to it.name }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s(R.string.rules), style = MaterialTheme.typography.headlineSmall); Text(s(R.string.rules_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
            rules.toList().forEach { r -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (r.together) Icons.Rounded.Link else Icons.Rounded.LinkOff, null); Spacer(Modifier.width(8.dp))
                Text(s(if (r.together) R.string.rule_together else R.string.rule_apart, names[r.p1] ?: "?", names[r.p2] ?: "?"), Modifier.weight(1f)); IconButton({ rules.remove(r) }) { Icon(Icons.Rounded.Close, s(R.string.delete)) } } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { players.forEach { p -> FilterChip(p.id == p1 || p.id == p2, {
                when { p.id == p1 -> { p1 = p2; p2 = null }; p.id == p2 -> p2 = null; p1 == null -> p1 = p.id; else -> p2 = p.id } }, { Text(p.name) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun add(t: Boolean) { val x = p1; val y = p2; if (x != null && y != null) { rules.removeAll { setOf(it.p1, it.p2) == setOf(x, y) }; rules.add(Rule(x, y, t)); p1 = null; p2 = null } }
                SoftButton(s(R.string.together), Icons.Rounded.Link, Modifier.weight(1f), p2 != null) { add(true) }; SoftButton(s(R.string.apart), Icons.Rounded.LinkOff, Modifier.weight(1f), p2 != null) { add(false) }
            }
            BigButton(s(R.string.ai_again), Icons.Rounded.AutoAwesome, onClick = onApply); Spacer(Modifier.height(16.dp))
        }
    }
}
