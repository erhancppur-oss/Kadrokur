package com.maximasoft.kadrokur.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maximasoft.kadrokur.Prefs
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.work.Notifier
import kotlinx.coroutines.launch

/** Everything the tabs of one match need. */
class MatchUi(val m: Match, val players: List<Player>, val payments: Map<String, Payment>, val myPayment: Payment?) {
    val me = Repo.me
    val admin = m.isAdmin(me)
    val mine = players.firstOrNull { it.uid == me }
    val roster = Roster.of(m, players)
    val names = players.associate { it.id to it.name }
    val byId = players.associateBy { it.id }
    val seesPayments = m.settings.payTracking && m.price > 0 && (admin || m.settings.payVisible == "all")
}

@Composable
fun MatchScreen(code: String, onBack: () -> Unit, onEdit: () -> Unit, onLineup: (Boolean) -> Unit, onGroup: (String) -> Unit) {
    val doc by remember(code) { Repo.match(code) }.collectAsState(Doc.Loading)
    when (val x = doc) {
        Doc.Loading -> Loading()
        Doc.Missing -> Page(code, onBack) { p -> Empty(Icons.Rounded.SearchOff, s(R.string.match_missing), s(R.string.match_missing_text), Modifier.padding(p)) }
        is Doc.Failed -> Page(code, onBack) { p -> Empty(Icons.Rounded.CloudOff, s(R.string.offline_title), s(R.string.offline_text), Modifier.padding(p)) }
        is Doc.Ok -> MatchLoaded(x.value, onBack, onEdit, onLineup, onGroup)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchLoaded(m: Match, onBack: () -> Unit, onEdit: () -> Unit, onLineup: (Boolean) -> Unit, onGroup: (String) -> Unit) {
    val c = LocalContext.current
    val players by remember(m.code) { Repo.players(m.code) }.collectAsState(null)
    val admin = m.isAdmin(Repo.me)
    val seesAll = admin || m.settings.payVisible == "all"
    val payments by remember(m.code, seesAll) { if (seesAll) Repo.payments(m.code) else kotlinx.coroutines.flow.flowOf(emptyMap()) }.collectAsState(emptyMap())
    val myId = players?.firstOrNull { it.uid == Repo.me }?.id
    val myPay by remember(m.code, myId) { if (myId != null) Repo.payment(m.code, myId) else kotlinx.coroutines.flow.flowOf(null) }.collectAsState(null)
    val ui = remember(m, players, payments, myPay) { MatchUi(m, players ?: emptyList(), payments, myPay) }
    var tab by rememberSaveable { mutableIntStateOf(if (m.status == MStatus.FINISHED) 3 else 0) }
    var menu by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(m.code, players, payments) { if (admin) Prefs.markSeen(m.code) }
    LaunchedEffect(m.code, m.status) { if (admin && m.status == MStatus.FINISHED && m.settings.ratings)
        try { Repo.mergeRatings(m) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Repo.report(e) } }

    Page(Format.matchName(c, m), onBack, actions = {
        IconButton({ Share.send(c, Share.invitation(c, m, ui.roster.playing.size)) }) { Icon(Icons.Rounded.Share, s(R.string.share)) }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, s(R.string.menu)) }
            DropdownMenu(menu, { menu = false }) {
                @Composable fun item(t: Int, i: ImageVector, f: () -> Unit) = DropdownMenuItem({ Text(s(t)) }, { menu = false; f() }, leadingIcon = { Icon(i, null) })
                m.groupId?.let { g -> item(R.string.open_team, Icons.Rounded.Groups) { onGroup(g) } }
                item(R.string.add_calendar, Icons.Rounded.Event) { Share.calendar(c, m) }
                if (admin) {
                    if (m.status != MStatus.FINISHED) item(R.string.edit_match, Icons.Rounded.Edit, onEdit)
                    if (m.status == MStatus.OPEN) item(R.string.cancel_match, Icons.Rounded.EventBusy) { ask = "cancel" }
                    if (m.status == MStatus.CANCELLED) item(R.string.reopen_match, Icons.Rounded.EventAvailable) { Repo.updateMatch(m, mapOf("status" to MStatus.OPEN)) }
                }
                if (admin && m.blockedIds.isNotEmpty()) item(R.string.unblock_all, Icons.Rounded.LockOpen) { Repo.unblockAll(m) }
                item(R.string.report, Icons.Rounded.Flag) { ask = "report" }
                if (m.organizerId == Repo.me) item(R.string.delete_match, Icons.Rounded.Delete) { ask = "delete" }
                else if (!admin && Repo.me in m.memberIds) item(R.string.leave_match, Icons.AutoMirrored.Rounded.Logout) { ask = "leave" }
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val tabs: @Composable () -> Unit = {
                listOf(R.string.tab_info, R.string.tab_players, R.string.tab_lineup, R.string.tab_result).forEachIndexed { i, t ->
                    Tab(tab == i, { tab = i }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, text = { OneLine(s(t), style = MaterialTheme.typography.labelLarge) }) }
            }
            // four equal tabs need about 350 dp at the normal text size; otherwise they scroll
            if (LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale >= 350) PrimaryTabRow(tab, containerColor = MaterialTheme.colorScheme.background, tabs = tabs)
            else PrimaryScrollableTabRow(tab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 0.dp, minTabWidth = 72.dp, tabs = tabs)
            if (players == null) Loading() else when (tab) {
                0 -> InfoTab(ui)
                1 -> PlayersTab(ui)
                2 -> LineupTab(ui, onLineup)
                else -> ResultTab(ui)
            }
        }
    }
    when (ask) {
        "report" -> ReportDialog(m.code) { ask = null }
        "cancel" -> Confirm(s(R.string.cancel_match), s(R.string.cancel_match_text), s(R.string.cancel_match), true, { Repo.updateMatch(m, mapOf("status" to MStatus.CANCELLED)) }) { ask = null }
        "delete" -> Confirm(s(R.string.delete_match), s(R.string.delete_match_text), s(R.string.delete), true, { Repo.deleteMatch(m.code); onBack() }) { ask = null }
        "leave" -> Confirm(s(R.string.leave_match), s(R.string.leave_match_text), s(R.string.leave), true, { Repo.leaveMatch(m, ui.mine); onBack() }) { ask = null }
    }
}

// ---- information ---------------------------------------------------------------------------------------------------

@Composable
private fun InfoTab(ui: MatchUi) {
    val m = ui.m; val c = LocalContext.current; val now = rememberNow()
    val clip = c.getSystemService(android.content.ClipboardManager::class.java)
    val say = toast(); val copied = s(R.string.copied)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).turf().padding(20.dp)) {
            Row { Pill(m.format, Lime, Color(0xFF16240A)); Spacer(Modifier.weight(1f))
                Pill(when (m.status) { MStatus.CANCELLED -> s(R.string.cancelled); MStatus.FINISHED -> s(R.string.finished); else -> Format.countdown(c, m.startAt, now) }, Color.Black.copy(alpha = .3f), Color.White) }
            Spacer(Modifier.height(12.dp))
            Text(Format.time(c, m.startAt), color = Color.White, style = MaterialTheme.typography.displayMedium)
            Text(Format.date(c, m.startAt), color = Color.White, style = MaterialTheme.typography.titleMedium)
            if (m.venue.isNotBlank()) Text(m.venue, color = Color.White.copy(alpha = .85f))
            Text(s(R.string.organizer_is, m.organizerName), color = Color.White.copy(alpha = .7f), style = MaterialTheme.typography.bodySmall)
        }
        if (m.status == MStatus.OPEN) AnswerCard(ui, now)
        Panel(onClick = { clip.setPrimaryClip(android.content.ClipData.newPlainText("code", m.code)); say(copied) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s(R.string.match_code), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(m.code, style = MaterialTheme.typography.displaySmall, letterSpacing = 4.sp, color = MaterialTheme.colorScheme.primary)
                }
                Icon(Icons.Rounded.ContentCopy, s(R.string.copy))
            }
        }
        WhatsAppButton(s(R.string.share_whatsapp)) { Share.send(c, Share.invitation(c, m, ui.roster.playing.size)) }
        if (m.settings.payTracking && m.price > 0 && ui.mine != null && ui.mine.status == Rsvp.IN) PayCard(ui)
        Panel {
            InfoRow(Icons.Rounded.Place, s(R.string.venue), m.venue.ifBlank { "—" }, s(R.string.open_map)) { Share.openMap(c, m) }
            InfoRow(Icons.Rounded.Event, s(R.string.date), Format.date(c, m.startAt) + " " + Format.time(c, m.startAt), s(R.string.add_calendar)) { Share.calendar(c, m) }
            InfoRow(Icons.Rounded.Timer, s(R.string.duration), s(R.string.minutes, m.durationMin))
            if (m.price > 0) InfoRow(Icons.Rounded.Payments, s(if (m.monthlyFee) R.string.price_month else R.string.price), Format.money(m.price, m.currency))
            if (m.settings.deadlineHours > 0) InfoRow(Icons.Rounded.HourglassBottom, s(R.string.set_deadline), Format.date(c, m.deadline()) + " " + Format.time(c, m.deadline()))
            if (m.note.isNotBlank()) InfoRow(Icons.AutoMirrored.Rounded.StickyNote2, s(R.string.note), m.note)
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.secondary); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
        if (action != null) TextButton(onAction) { Text(action) }
    }
}

@Composable
private fun AnswerCard(ui: MatchUi, now: Long) {
    val m = ui.m; val scope = rememberCoroutineScope(); val say = toast(); val c = LocalContext.current
    val open = now < m.deadline(); val fullText = s(R.string.list_full)
    val full = ui.roster.playing.size >= m.capacity && ui.roster.waiting.size >= m.settings.subs && ui.mine?.status != Rsvp.IN
    var who by remember { mutableStateOf(false) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val free = ui.players.filter { it.uid == null && it.source == "manual" }
    fun answer(st: String) {
        if (st == Rsvp.IN && full) { say(fullText); return }
        scope.launch { Repo.answer(m, ui.mine, st) }
        if (st == Rsvp.IN && Build.VERSION.SDK_INT >= 33 && !Notifier.allowed(c) && !Prefs.flag("asked_notif")) { Prefs.setFlag("asked_notif"); askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    Panel {
        val mine = ui.mine
        Text(s(when {
            !open -> R.string.answers_closed
            mine == null -> R.string.are_you_coming
            !mine.approved -> R.string.waiting_approval
            mine.status == Rsvp.IN && ui.roster.waiting.any { it.id == mine.id } -> R.string.on_waiting_list
            else -> R.string.your_answer }), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnswerButton(s(R.string.coming), Icons.Rounded.CheckCircle, Color(0xFF2FA35B), mine?.status == Rsvp.IN, open, Modifier.weight(1f)) { answer(Rsvp.IN) }
            AnswerButton(s(R.string.maybe), Icons.AutoMirrored.Rounded.Help, Color(0xFFC98A12), mine?.status == Rsvp.MAYBE, open, Modifier.weight(1f)) { answer(Rsvp.MAYBE) }
            AnswerButton(s(R.string.not_coming), Icons.Rounded.Cancel, Color(0xFFD0483D), mine?.status == Rsvp.OUT, open, Modifier.weight(1f)) { answer(Rsvp.OUT) }
        }
        if (mine == null && open && free.isNotEmpty()) TextButton({ who = true }, Modifier.align(Alignment.CenterHorizontally)) { Text(s(R.string.already_listed)) }
    }
    if (who) AlertDialog({ who = false }, confirmButton = { TextButton({ who = false }) { Text(s(R.string.cancel)) } }, title = { Text(s(R.string.which_one)) }, text = {
        LazyColumn { items(free, { it.id }) { p -> Text(p.name, Modifier.fillMaxWidth().clickable { Repo.claim(m, p.id); who = false }.padding(14.dp), style = MaterialTheme.typography.titleMedium) } } })
}

@Composable
private fun AnswerButton(text: String, icon: ImageVector, color: Color, on: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick, modifier.heightIn(min = 76.dp), enabled = enabled, shape = RoundedCornerShape(16.dp), color = if (on) color else color.copy(alpha = .14f), contentColor = if (on) Color.White else MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(6.dp).then(if (enabled || on) Modifier else Modifier), Arrangement.Center, Alignment.CenterHorizontally) {
            Icon(icon, null, tint = if (on) Color.White else if (enabled) color else MaterialTheme.colorScheme.outline); Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, color = if (on || enabled) Color.Unspecified else MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun PayCard(ui: MatchUi) {
    val m = ui.m; val mine = ui.mine ?: return
    val st = ui.myPayment?.status ?: Pay.NONE
    var ask by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s(R.string.my_payment), style = MaterialTheme.typography.titleMedium)
                Text(Format.money(m.price, m.currency), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
            PayPill(st)
        }
        if (st == Pay.NONE) { Spacer(Modifier.height(10.dp)); BigButton(s(R.string.i_paid), Icons.Rounded.Payments) { ask = true } }
        if (st == Pay.PENDING) TextButton({ Repo.setPayment(m.code, mine.id, Pay.NONE, "") }) { Text(s(R.string.undo)) }
        Text(s(R.string.pay_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (ask) MethodDialog({ ask = false }) { Repo.setPayment(m.code, mine.id, if (ui.admin) Pay.PAID else Pay.PENDING, it); ask = false }
}

@Composable
private fun MethodDialog(onClose: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(onClose, confirmButton = { TextButton(onClose) { Text(s(R.string.cancel)) } }, title = { Text(s(R.string.pay_how)) }, text = {
        Column { listOf("cash" to R.string.pay_cash, "bank" to R.string.pay_bank, "other" to R.string.pay_other).forEach { (k, t) ->
            Text(s(t), Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(k) }.padding(14.dp), style = MaterialTheme.typography.titleMedium) } } })
}

@Composable
private fun PayPill(st: String) = when (st) {
    Pay.PAID -> Pill(s(R.string.paid), Color(0xFF1F7A43), Color.White, Icons.Rounded.Check)
    Pay.PENDING -> Pill(s(R.string.pay_pending), Color(0xFFFFC857), Color(0xFF3B2900), Icons.Rounded.HourglassTop)
    else -> Pill(s(R.string.not_paid), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
}

// ---- players -------------------------------------------------------------------------------------------------------

@Composable
private fun PlayersTab(ui: MatchUi) {
    val m = ui.m; val r = ui.roster; val c = LocalContext.current
    var add by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<String?>(null) }
    val onTap: (Player) -> Unit = { if (ui.admin || it.uid == ui.me) edit = it.id }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 90.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Count(s(R.string.coming), "${r.playing.size}/${m.capacity}", Color(0xFF2FA35B), Modifier.weight(1f))
                Count(s(R.string.reserves), "${r.waiting.size}", Color(0xFF4FA3FF), Modifier.weight(1f))
                Count(s(R.string.maybe), "${r.maybe.size}", Color(0xFFC98A12), Modifier.weight(1f))
                Count(s(R.string.not_coming_short), "${r.out.size}", Color(0xFFD0483D), Modifier.weight(1f))
            }
        }
        if (ui.admin && m.status == MStatus.OPEN) item { SoftButton(s(R.string.add_players), Icons.Rounded.PersonAdd, Modifier.fillMaxWidth()) { add = true } }
        if (ui.admin && m.settings.payTracking && m.price > 0 && r.playing.isNotEmpty()) item { PaySummary(ui) }
        if (r.pending.isNotEmpty()) {
            item { Heading(s(R.string.needs_approval)) }
            items(r.pending, { "n" + it.id }) { p -> PlayerRow(ui, p, null, onTap) { if (ui.admin) Row {
                IconButton({ Repo.approve(m.code, p) }) { Icon(Icons.Rounded.Check, s(R.string.approve), tint = Color(0xFF2FA35B)) }
                IconButton({ Repo.removePlayer(m, p) }) { Icon(Icons.Rounded.Close, s(R.string.reject), tint = MaterialTheme.colorScheme.error) } } } }
        }
        if (r.playing.isNotEmpty()) { item { Heading(s(R.string.coming)) }; itemsIndexed(r.playing, { _, p -> p.id }) { i, p -> PlayerRow(ui, p, i + 1, onTap) } }
        else item { Empty(Icons.Rounded.Groups, s(R.string.no_players), s(R.string.no_players_text)) }
        if (r.waiting.isNotEmpty()) { item { Heading(s(R.string.reserves)) }; itemsIndexed(r.waiting, { _, p -> p.id }) { i, p -> PlayerRow(ui, p, i + 1, onTap) } }
        if (r.maybe.isNotEmpty()) { item { Heading(s(R.string.maybe)) }; items(r.maybe, { it.id }) { PlayerRow(ui, it, null, onTap) } }
        if (r.out.isNotEmpty()) { item { Heading(s(R.string.not_coming)) }; items(r.out, { it.id }) { PlayerRow(ui, it, null, onTap) } }
        if (ui.admin) item { Text(s(R.string.tap_player_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (add) AddPlayers({ add = false }) { Repo.addManual(m.code, it); add = false }
    edit?.let { id -> ui.byId[id]?.let { p -> PlayerSheet(ui, p) { edit = null } } }
}

@Composable
private fun Count(label: String, v: String, color: Color, modifier: Modifier) {
    Column(modifier.background(color.copy(alpha = .16f), RoundedCornerShape(16.dp)).padding(2.dp, 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible); OneLine(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun PaySummary(ui: MatchUi) {
    val m = ui.m; val c = LocalContext.current
    val due = ui.roster.playing
    fun st(p: Player) = ui.payments[p.id]?.status ?: Pay.NONE
    val paid = due.count { st(it) == Pay.PAID }
    val open = due.filter { st(it) == Pay.NONE }
    val pending = due.filter { st(it) == Pay.PENDING }
    Panel {
        Text(s(R.string.pay_summary), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator({ paid / due.size.toFloat() }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), gapSize = 0.dp, drawStopIndicator = {})
        Spacer(Modifier.height(8.dp))
        Row {
            Text(s(R.string.collected, Format.money(paid * m.price, m.currency)), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text(s(R.string.remaining, Format.money((due.size - paid) * m.price, m.currency)), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        pending.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s(R.string.says_paid, p.name, s(when (ui.payments[p.id]?.method) { "cash" -> R.string.pay_cash; "bank" -> R.string.pay_bank; else -> R.string.pay_other })), Modifier.weight(1f))
                IconButton({ Repo.setPayment(m.code, p.id, Pay.PAID, ui.payments[p.id]?.method ?: "") }) { Icon(Icons.Rounded.Check, s(R.string.approve), tint = Color(0xFF2FA35B)) }
                IconButton({ Repo.setPayment(m.code, p.id, Pay.NONE, "") }) { Icon(Icons.Rounded.Close, s(R.string.not_received), tint = MaterialTheme.colorScheme.error) }
            }
        }
        if (open.isNotEmpty()) { Spacer(Modifier.height(10.dp)); WhatsAppButton(s(R.string.remind_unpaid, open.size)) { Share.send(c, Share.payReminder(c, m, open.map { it.name })) } }
    }
}

@Composable
private fun PlayerRow(ui: MatchUi, p: Player, no: Int?, onTap: (Player) -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Surface({ onTap(p) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (no != null) Text("$no", Modifier.width(26.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Avatar(p); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                OneLine(p.name + (if (p.uid == ui.me) " (" + s(R.string.you) + ")" else ""), style = MaterialTheme.typography.titleMedium)
                OneLine(posName(p.pos) + (if (p.source == "web") " · 🌐 web" else "") + (if (p.uid != null && p.uid in ui.m.adminIds) " · " + s(R.string.organizer) else ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (trailing != null) trailing()
            else if (ui.seesPayments && p.status == Rsvp.IN) PayPill(ui.payments[p.id]?.status ?: Pay.NONE)
        }
    }
}

@Composable
fun AddPlayers(onClose: () -> Unit, onAdd: (List<String>) -> Unit) {
    var t by remember { mutableStateOf("") }
    val names = t.split('\n', ',').map { it.trim().trimStart('-', '•', '*').replace(Regex("^\\d+[.)]\\s*"), "").trim() }.filter { it.isNotEmpty() }
    AlertDialog(onClose, title = { Text(s(R.string.add_players)) }, text = {
        Column {
            Text(s(R.string.add_players_text)); Spacer(Modifier.height(8.dp))
            OutlinedTextField(t, { t = it.take(1500) }, Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 280.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        }
    }, confirmButton = { TextButton({ onAdd(names) }, enabled = names.isNotEmpty()) { Text(s(R.string.add_n, names.size)) } }, dismissButton = { TextButton(onClose) { Text(s(R.string.cancel)) } })
}

/** Position, foot, age and skills; used for the own profile, match players and team players. */
@Composable
fun PersonFields(name: String, onName: (String) -> Unit, pos: Pos, onPos: (Pos) -> Unit, pos2: Pos?, onPos2: (Pos?) -> Unit, foot: String, onFoot: (String) -> Unit,
                 age: Int, onAge: (Int) -> Unit, number: Int, onNumber: (Int) -> Unit, skills: Skills, onSkills: (Skills) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { onName(it.take(40)) }, Modifier.fillMaxWidth(), label = { Text(s(R.string.name)) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        Text(s(R.string.position), style = MaterialTheme.typography.labelLarge)
        Choice(Pos.entries.map { it to posName(it) }, pos) { onPos(it); if (pos2 == it) onPos2(null) }
        Text(s(R.string.position2), style = MaterialTheme.typography.labelLarge)
        Choice(listOf<Pair<Pos?, String>>(null to s(R.string.none)) + Pos.entries.filter { it != pos }.map { it to posName(it) }, pos2) { onPos2(it) }
        Text(s(R.string.foot), style = MaterialTheme.typography.labelLarge)
        Choice(listOf("R" to s(R.string.right), "L" to s(R.string.left), "B" to s(R.string.both)), foot, onSelect = onFoot)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val num = KeyboardOptions(keyboardType = KeyboardType.Number)
            OutlinedTextField(if (age > 0) "$age" else "", { v -> onAge(v.filter { it in '0'..'9' }.take(2).toIntOrNull() ?: 0) }, Modifier.weight(1f), label = { Text(s(R.string.age)) }, singleLine = true, keyboardOptions = num)
            OutlinedTextField(if (number > 0) "$number" else "", { v -> onNumber(v.filter { it in '0'..'9' }.take(2).toIntOrNull() ?: 0) }, Modifier.weight(1f), label = { Text(s(R.string.shirt_number)) }, singleLine = true, keyboardOptions = num)
        }
        Text(s(R.string.skills), style = MaterialTheme.typography.labelLarge)
        Skill.entries.forEach { k ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(skillName(k), Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium)
                Slider(skills[k].toFloat(), { onSkills(skills.with(k, Math.round(it))) }, Modifier.weight(1f), valueRange = 1f..10f, steps = 8)
                Text("${skills[k]}", Modifier.width(30.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun PersonEditor(p: Player, onChange: (Player) -> Unit) = PersonFields(p.name, { onChange(p.copy(name = it)) }, p.pos, { onChange(p.copy(pos = it, pos2 = if (p.pos2 == it) null else p.pos2)) }, p.pos2, { if (it != p.pos2) onChange(p.copy(pos2 = it)) },
    p.foot, { onChange(p.copy(foot = it)) }, p.age, { onChange(p.copy(age = it)) }, p.number, { onChange(p.copy(number = it)) }, p.skills) { onChange(p.copy(skills = it)) }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlayerSheet(ui: MatchUi, p: Player, onClose: () -> Unit) {
    val m = ui.m
    var d by remember(p.id) { mutableStateOf(p) }
    var del by remember { mutableStateOf(false) }
    var block by remember { mutableStateOf(false) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Avatar(p, 48.dp); Spacer(Modifier.width(12.dp)); Text(p.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Pill(s(R.string.power, com.maximasoft.kadrokur.engine.Balance.strength(d).toInt())) }
            if (ui.admin) {
                if (m.status == MStatus.OPEN) Choice(listOf(Rsvp.IN to s(R.string.coming), Rsvp.MAYBE to s(R.string.maybe), Rsvp.OUT to s(R.string.not_coming)), ui.byId[p.id]?.status ?: p.status) { Repo.setStatus(m.code, p, it); d = d.copy(status = it) }
                if (m.settings.payTracking && m.price > 0) {
                    Text(s(R.string.payment), style = MaterialTheme.typography.labelLarge)
                    Choice(listOf(Pay.NONE to s(R.string.not_paid), Pay.PENDING to s(R.string.pay_pending), Pay.PAID to s(R.string.paid)), ui.payments[p.id]?.status ?: Pay.NONE) { Repo.setPayment(m.code, p.id, it, ui.payments[p.id]?.method ?: "") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val u = p.uid
                    if (u != null && u != m.organizerId) FilterChip(u in m.adminIds, {
                        if (u in m.adminIds) Repo.updateMatch(m, mapOf("adminIds" to m.adminIds - u)) else if (m.adminIds.size < 10) Repo.updateMatch(m, mapOf("adminIds" to m.adminIds + u, "memberIds" to (m.memberIds + u).distinct())) }, { Text(s(R.string.helper)) })
                    if (u != null && m.settings.proposals == "selected") FilterChip(u in m.proposerIds, { Repo.updateMatch(m, mapOf("proposerIds" to (if (u in m.proposerIds) m.proposerIds - u else m.proposerIds + u))) }, { Text(s(R.string.may_propose)) })
                    if (u != null && p.source != "app" || (u != null && p.id != u)) AssistChip({ Repo.releaseClaim(m.code, p); onClose() }, { Text(s(R.string.release_claim)) })
                }
            }
            PersonEditor(d) { d = it }
            BigButton(s(R.string.save), Icons.Rounded.Check, enabled = d.name.isNotBlank()) {
                val now = ui.byId[p.id] ?: p // keep answers which arrived while the sheet was open
                Repo.savePlayer(m.code, d.copy(name = d.name.trim(), status = now.status, respondedAt = now.respondedAt, changedAt = now.changedAt, approved = now.approved, uid = now.uid, source = now.source, regular = now.regular)); onClose() }
            if (ui.admin && m.status == MStatus.OPEN) TextButton({ del = true }, Modifier.fillMaxWidth()) { Text(s(R.string.remove_player), color = MaterialTheme.colorScheme.error) }
            if (ui.admin && p.uid != null && p.uid != Repo.me && p.uid !in m.adminIds) TextButton({ block = true }, Modifier.fillMaxWidth()) { Text(s(R.string.block_player), color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (del) Confirm(s(R.string.remove_player), s(R.string.remove_player_text, p.name), s(R.string.delete), true, { Repo.removePlayer(m, p); onClose() }) { del = false }
    if (block) Confirm(s(R.string.block_player), s(R.string.block_player_text, p.name), s(R.string.block), true, { Repo.blockPlayer(m, p); onClose() }) { block = false }
}
