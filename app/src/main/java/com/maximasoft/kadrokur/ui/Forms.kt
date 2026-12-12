package com.maximasoft.kadrokur.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import kotlinx.coroutines.flow.first
import java.time.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, bottom: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(topBar = { TopAppBar({ OneLine(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, s(R.string.back)) } }, actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) },
        bottomBar = { Box(Modifier.navigationBarsPadding().imePadding()) { bottom() } }, containerColor = MaterialTheme.colorScheme.background, content = content)
}

/** Fields shared by a single match and a weekly subscription. */
class Draft(g: Group) {
    var name by mutableStateOf(g.name)
    var venue by mutableStateOf(g.venue)
    var maps by mutableStateOf(g.mapsUrl)
    var sizeA by mutableIntStateOf(g.sizeA)
    var sizeB by mutableIntStateOf(g.sizeB)
    var duration by mutableIntStateOf(g.durationMin)
    var price by mutableStateOf(if (g.price > 0) g.price.toString() else "")
    var currency by mutableStateOf(g.currency)
    var monthly by mutableStateOf(g.monthlyFee)
    var note by mutableStateOf(g.note)
    var settings by mutableStateOf(g.settings)
    var minute by mutableIntStateOf(g.minuteOfDay)
    var weekday by mutableIntStateOf(g.weekday)
    var weekly by mutableStateOf(g.weekly)
    var endDate by mutableLongStateOf(g.endDate)
    var date by mutableStateOf(LocalDate.now())

    fun fields(): Map<String, Any?> = mapOf("venue" to venue.trim(), "mapsUrl" to maps.trim(), "sizeA" to sizeA, "sizeB" to sizeB, "durationMin" to duration,
        "price" to (price.toIntOrNull() ?: 0), "currency" to currency, "monthlyFee" to monthly, "note" to note.trim(), "settings" to settings.toMap())

    fun startAt(): Long = date.atTime(minute / 60, minute % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    companion object {
        fun of(m: Match) = Draft(Group("", m.title, venue = m.venue, mapsUrl = m.mapsUrl, sizeA = m.sizeA, sizeB = m.sizeB, durationMin = m.durationMin, price = m.price,
            currency = m.currency, monthlyFee = m.monthlyFee, note = m.note, settings = m.settings)).apply {
            val t = Instant.ofEpochMilli(m.startAt).atZone(ZoneId.systemDefault()); date = t.toLocalDate(); minute = t.hour * 60 + t.minute }
    }
}

@Composable
fun MatchFormScreen(code: String?, groupId: String?, onBack: () -> Unit, onDone: (String) -> Unit) {
    var d by remember { mutableStateOf(if (code == null && groupId == null) Draft(Group("")) else null) }
    var old by remember { mutableStateOf<Match?>(null) }
    var group by remember { mutableStateOf<Group?>(null) }
    var roster by remember { mutableStateOf<List<Player>>(emptyList()) }
    var playing by remember { mutableStateOf(true) }
    var leave by remember { mutableStateOf(false) }
    val c = LocalContext.current; val say = toast()
    LaunchedEffect(code, groupId) {
        if (code != null) (Repo.match(code).first { it !is Doc.Loading } as? Doc.Ok)?.value?.let { old = it; d = Draft.of(it) } ?: onBack()
        else if (groupId != null) (Repo.group(groupId).first { it !is Doc.Loading } as? Doc.Ok)?.value?.let { g ->
            group = g; d = Draft(g).apply { var x = LocalDate.now(); while (x.dayOfWeek.value != g.weekday) x = x.plusDays(1); date = x }
            roster = try { Repo.getGroupPlayers(g.id) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() }
        } ?: onBack()
    }
    val x = d
    BackHandler(x != null && code == null) { leave = true }
    val past = stringPast(); val noVenue = s(R.string.err_venue)
    Page(s(if (code == null) R.string.create_match else R.string.edit_match), { if (code == null) leave = true else onBack() }, bottom = {
        if (x != null) BigButton(s(if (code == null) R.string.create_and_share else R.string.save), Icons.Rounded.Check, Modifier.padding(16.dp, 8.dp)) {
            if (x.venue.isBlank()) { say(noVenue); return@BigButton }
            if (x.startAt() < System.currentTimeMillis() && (old == null || old!!.startAt != x.startAt())) { say(past); return@BigButton }
            val m = old
            if (m != null) {
                // a line-up made for another format would be wrong
                val extra = if (m.sizeA != x.sizeA || m.sizeB != x.sizeB) mapOf("lineup" to Lineup().toMap()) else emptyMap()
                Repo.updateMatch(m, x.fields() + mapOf("title" to x.name.trim(), "startAt" to x.startAt()) + extra); onDone(m.code)
            } else {
                val g = group
                val draft = Match("", x.name.trim(), groupId = g?.id, venue = x.venue.trim(), mapsUrl = x.maps.trim(), startAt = x.startAt(), durationMin = x.duration,
                    sizeA = x.sizeA, sizeB = x.sizeB, price = x.price.toIntOrNull() ?: 0, monthlyFee = x.monthly, currency = x.currency, note = x.note.trim(), settings = x.settings)
                val extra = if (g == null) emptyList() else roster.filter { it.regular && (playing || it.uid != Repo.me) }
                val new = Repo.createMatch(draft, playing, extra)
                if (g != null && !g.weekly) Repo.updateGroup(g.id, mapOf("nextMatch" to new, "nextMatchAt" to x.startAt()))
                Share.send(c, Share.invitation(c, draft.copy(code = new), extra.size + (if (playing && extra.none { it.uid == Repo.me }) 1 else 0)))
                onDone(new)
            }
        }
    }) { pad ->
        if (x == null) Loading() else Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel {
                DateTimeRow(x)
                Spacer(Modifier.height(12.dp))
                CommonFields(x, s(R.string.match_title_opt))
            }
            if (code == null) Panel { SwitchRow(s(R.string.i_play), s(R.string.i_play_sub), playing) { playing = it } }
            SettingsPanel(x)
        }
    }
    if (leave) Confirm(s(R.string.discard_title), s(R.string.discard_text), s(R.string.discard), true, onBack) { leave = false }
}

@Composable private fun stringPast() = s(R.string.err_past)

@Composable
fun GroupFormScreen(id: String?, onBack: () -> Unit, onDone: (String, Boolean) -> Unit) {
    var d by remember { mutableStateOf(if (id == null) Draft(Group("")) else null) }
    var old by remember { mutableStateOf<Group?>(null) }
    LaunchedEffect(id) { if (id != null) (Repo.group(id).first { it !is Doc.Loading } as? Doc.Ok)?.value?.let { old = it; d = Draft(it) } ?: onBack() }
    val x = d; val say = toast(); val noName = s(R.string.err_team_name); val noVenue = s(R.string.err_venue)
    Page(s(if (id == null) R.string.create_team else R.string.edit_team), onBack, bottom = {
        if (x != null) BigButton(s(R.string.save), Icons.Rounded.Check, Modifier.padding(16.dp, 8.dp)) {
            if (x.name.isBlank()) { say(noName); return@BigButton }
            if (x.weekly && x.venue.isBlank()) { say(noVenue); return@BigButton }
            val f = x.fields() + mapOf("name" to x.name.trim(), "weekly" to x.weekly, "weekday" to x.weekday, "minuteOfDay" to x.minute, "endDate" to x.endDate)
            val g = old
            if (g != null) { Repo.updateGroup(g.id, f); onDone(g.id, false) }
            else onDone(Repo.createGroup(Group.from("", f)), true)
        }
    }) { pad ->
        if (x == null) Loading() else Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel {
                SwitchRow(s(R.string.weekly_title), s(R.string.weekly_sub), x.weekly) { x.weekly = it }
                if (x.weekly) { Spacer(Modifier.height(8.dp)); WeeklyRow(x) }
            }
            Panel { CommonFields(x, s(R.string.team_name)) }
            if (id != null) Text(s(R.string.team_edit_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsPanel(x)
        }
    }
}

@Composable
private fun FieldButton(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedCard(onClick, modifier) { Column(Modifier.padding(12.dp, 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeRow(x: Draft) {
    var pickDate by remember { mutableStateOf(false) }
    val c = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldButton(s(R.string.date), Format.date(c, x.startAt()), Modifier.weight(1.6f)) { pickDate = true }
        TimeButton(x, Modifier.weight(1f))
    }
    if (pickDate) {
        val st = rememberDatePickerState(x.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog({ pickDate = false }, { TextButton({ st.selectedDateMillis?.let { x.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }; pickDate = false }) { Text(s(R.string.ok)) } },
            dismissButton = { TextButton({ pickDate = false }) { Text(s(R.string.cancel)) } }) { DatePicker(st) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(x: Draft, modifier: Modifier) {
    var pick by remember { mutableStateOf(false) }
    FieldButton(s(R.string.time), Format.clock(x.minute), modifier) { pick = true }
    if (pick) {
        val st = rememberTimePickerState(x.minute / 60, x.minute % 60, true)
        AlertDialog({ pick = false }, confirmButton = { TextButton({ x.minute = st.hour * 60 + st.minute; pick = false }) { Text(s(R.string.ok)) } },
            dismissButton = { TextButton({ pick = false }) { Text(s(R.string.cancel)) } }, text = { TimePicker(st) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeeklyRow(x: Draft) {
    val c = LocalContext.current
    var pick by remember { mutableStateOf(false) }
    Text(s(R.string.weekday), style = MaterialTheme.typography.labelLarge)
    Choice((1..7).map { it to Format.weekdayName(c, it) }, x.weekday) { x.weekday = it }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TimeButton(x, Modifier.weight(1f))
        FieldButton(s(R.string.end_date), if (x.endDate == 0L) s(R.string.no_end) else Format.shortDate(c, x.endDate), Modifier.weight(1.4f)) { pick = true }
    }
    if (pick) {
        val st = rememberDatePickerState(if (x.endDate > 0) x.endDate else null)
        DatePickerDialog({ pick = false }, { TextButton({ st.selectedDateMillis?.let { ms ->
            x.endDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }; pick = false }) { Text(s(R.string.ok)) } },
            dismissButton = { TextButton({ x.endDate = 0; pick = false }) { Text(s(R.string.no_end)) } }) { DatePicker(st) }
    }
}

@Composable
private fun CommonFields(x: Draft, nameLabel: String) {
    val caps = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(x.name, { x.name = it.take(60) }, Modifier.fillMaxWidth(), label = { Text(nameLabel) }, singleLine = true, keyboardOptions = caps)
        OutlinedTextField(x.venue, { x.venue = it.take(100) }, Modifier.fillMaxWidth(), label = { Text(s(R.string.venue)) }, singleLine = true, keyboardOptions = caps, leadingIcon = { Icon(Icons.Rounded.Stadium, null) })
        OutlinedTextField(x.maps, { x.maps = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(s(R.string.maps_link)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), leadingIcon = { Icon(Icons.Rounded.Place, null) })
        Text(s(R.string.format), style = MaterialTheme.typography.labelLarge)
        var custom by remember { mutableStateOf(x.sizeA != x.sizeB || x.sizeA !in 5..11) }
        Choice((5..11).map { it to "${it}v$it" } + (0 to s(R.string.custom)), if (custom) 0 else x.sizeA) { if (it == 0) custom = true else { custom = false; x.sizeA = it; x.sizeB = it } }
        if (custom) Row(verticalAlignment = Alignment.CenterVertically) {
            Stepper(x.sizeA, 2..11, s(R.string.team_a)) { x.sizeA = it }; Text("v", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleLarge)
            Stepper(x.sizeB, 2..11, s(R.string.team_b)) { x.sizeB = it }
        }
        Text(s(R.string.duration), style = MaterialTheme.typography.labelLarge)
        Choice(listOf(60, 75, 90, 120).map { it to s(R.string.minutes, it) }, x.duration) { x.duration = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(x.price, { v -> x.price = v.filter { it in '0'..'9' }.take(6) }, Modifier.weight(1f), label = { Text(s(if (x.monthly) R.string.price_month else R.string.price)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            listOf("₺", "€", "$").forEach { FilterChip(x.currency == it, { x.currency = it }, { Text(it) }) }
        }
        Choice(listOf(false to s(R.string.fee_match), true to s(R.string.fee_month)), x.monthly) { x.monthly = it }
        OutlinedTextField(x.note, { x.note = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(s(R.string.note)) }, minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    }
}

private val shirtColors = listOf(0xFFE53935, 0xFF1E88E5, 0xFFFFFFFF, 0xFF212121, 0xFFFDD835, 0xFF43A047, 0xFFFB8C00, 0xFF8E24AA)

@Composable
private fun ColorRow(selected: Long, label: String, onPick: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shirtColors.forEachIndexed { i, c ->
            Box(Modifier.weight(1f, false).size(40.dp).clip(CircleShape).clickable { onPick(c) }.semantics { contentDescription = "$label ${i + 1}" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(28.dp).background(Color(c), CircleShape).border(if (c == selected) 3.dp else 1.dp, if (c == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape))
            }
        }
    }
}

@Composable
private fun SettingsPanel(x: Draft) {
    var open by remember { mutableStateOf(false) }
    val st = x.settings
    Panel {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Tune, null); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(s(R.string.rules_title), style = MaterialTheme.typography.titleMedium)
                Text(s(R.string.rules_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, s(if (open) R.string.collapse else R.string.expand))
        }
        if (open) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(s(R.string.set_proposals), style = MaterialTheme.typography.labelLarge)
            Choice(listOf("all" to s(R.string.everyone), "selected" to s(R.string.selected_only), "off" to s(R.string.off)), st.proposals) { x.settings = st.copy(proposals = it) }
            if (st.proposals == "selected") Text(s(R.string.selected_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (st.proposals != "off") SwitchRow(s(R.string.set_voting), null, st.voting) { x.settings = st.copy(voting = it) }
            SwitchRow(s(R.string.set_pay), s(R.string.set_pay_sub), st.payTracking) { x.settings = st.copy(payTracking = it) }
            if (st.payTracking) SwitchRow(s(R.string.set_pay_visible), null, st.payVisible == "all") { x.settings = st.copy(payVisible = if (it) "all" else "admins") }
            SwitchRow(s(R.string.set_web), s(R.string.set_web_sub), st.webApproval) { x.settings = st.copy(webApproval = it) }
            SwitchRow(s(R.string.set_ratings), s(R.string.set_ratings_sub), st.ratings) { x.settings = st.copy(ratings = it) }
            Text(s(R.string.set_deadline), style = MaterialTheme.typography.labelLarge)
            Choice(listOf(0 to s(R.string.until_start), 2 to s(R.string.hours_before, 2), 6 to s(R.string.hours_before, 6), 24 to s(R.string.hours_before, 24)), st.deadlineHours) { x.settings = st.copy(deadlineHours = it) }
            Row(verticalAlignment = Alignment.CenterVertically) { Text(s(R.string.set_subs), Modifier.weight(1f)); Stepper(st.subs, 0..10, s(R.string.set_subs)) { x.settings = st.copy(subs = it) } }
            OutlinedTextField(st.nameA, { x.settings = st.copy(nameA = it.take(20)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(s(R.string.name_of, s(R.string.team_a))) })
            ColorRow(st.colorA, s(R.string.color_of, s(R.string.team_a))) { x.settings = st.copy(colorA = it) }
            OutlinedTextField(st.nameB, { x.settings = st.copy(nameB = it.take(20)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(s(R.string.name_of, s(R.string.team_b))) })
            ColorRow(st.colorB, s(R.string.color_of, s(R.string.team_b))) { x.settings = st.copy(colorB = it) }
        }
    }
}
