package com.maximasoft.kadrokur.ui

import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.ui.platform.LocalDensity
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import java.text.SimpleDateFormat
import kotlin.math.roundToInt
import java.util.*

// ---- theme ---------------------------------------------------------------------------------------------------------

val Lime = Color(0xFFC8F250)
val PitchGreen = Color(0xFF2B8A4B)
val PitchGreen2 = Color(0xFF257C43)

private val Dark = darkColorScheme(
    primary = Lime, onPrimary = Color(0xFF16240A), primaryContainer = Color(0xFF2C4A1E), onPrimaryContainer = Color(0xFFE3FBA6),
    secondary = Color(0xFF5FD68A), onSecondary = Color(0xFF00391A), secondaryContainer = Color(0xFF1D4A30), onSecondaryContainer = Color(0xFFC4F5D3),
    tertiary = Color(0xFFFFC857), onTertiary = Color(0xFF3B2900), tertiaryContainer = Color(0xFF4A3A10), onTertiaryContainer = Color(0xFFFFE3A6),
    background = Color(0xFF0B1611), onBackground = Color(0xFFE9F2EB), surface = Color(0xFF0B1611), onSurface = Color(0xFFE9F2EB),
    surfaceVariant = Color(0xFF1C3026), onSurfaceVariant = Color(0xFFA9BDB0), outline = Color(0xFF54705F), outlineVariant = Color(0xFF294034),
    surfaceContainerLowest = Color(0xFF07100C), surfaceContainerLow = Color(0xFF101E17), surfaceContainer = Color(0xFF14241C),
    surfaceContainerHigh = Color(0xFF1A2D23), surfaceContainerHighest = Color(0xFF21372B),
    error = Color(0xFFFF8A80), onError = Color(0xFF4E0905), errorContainer = Color(0xFF5C1D18), onErrorContainer = Color(0xFFFFDAD5)
)
private val Light = lightColorScheme(
    primary = Color(0xFF1B7441), onPrimary = Color.White, primaryContainer = Color(0xFFC9F0D6), onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF2E7D4F), onSecondary = Color.White, secondaryContainer = Color(0xFFD7EFDF), onSecondaryContainer = Color(0xFF0A2917),
    tertiary = Color(0xFF8A5A00), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFE2B0), onTertiaryContainer = Color(0xFF2B1B00),
    background = Color(0xFFF3F7F2), onBackground = Color(0xFF15201A), surface = Color(0xFFF3F7F2), onSurface = Color(0xFF15201A),
    surfaceVariant = Color(0xFFDDE8DF), onSurfaceVariant = Color(0xFF45564B), outline = Color(0xFF75877B), outlineVariant = Color(0xFFC6D4CA),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFBFDFB), surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEAF1EB), surfaceContainerHighest = Color(0xFFE1EAE3)
)

private val Sport = FontFamily(Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Bold),
    Font(DeviceFontFamilyName("sans-serif-condensed"), weight = FontWeight.Normal))

private val Type = Typography().let { t ->
    fun TextStyle.sport(size: Int) = copy(fontFamily = Sport, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size * 1.15).sp, letterSpacing = 0.sp)
    t.copy(displayMedium = t.displayMedium.sport(52), displaySmall = t.displaySmall.sport(38), headlineLarge = t.headlineLarge.sport(32),
        headlineMedium = t.headlineMedium.sport(28), headlineSmall = t.headlineSmall.sport(24), titleLarge = t.titleLarge.sport(21),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Bold), titleSmall = t.titleSmall.copy(fontWeight = FontWeight.Bold))
}

@Composable
fun KadrokurTheme(mode: String, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
}

@Composable fun isDark(mode: String) = when (mode) { "light" -> false; "system" -> isSystemInDarkTheme(); else -> true }

// ---- text helpers --------------------------------------------------------------------------------------------------

@Composable fun s(id: Int): String = stringResource(id)
@Composable fun s(id: Int, vararg a: Any): String = stringResource(id, *a)

/** The language picked in the app, for code which runs without a screen. */
fun Context.localized(): Context {
    val l = AppCompatDelegate.getApplicationLocales()[0] ?: return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocale(l) })
}

fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

object Format {
    private fun loc(c: Context): Locale = c.resources.configuration.locales[0]
    private fun f(c: Context, p: String, t: Long) = SimpleDateFormat(p, loc(c)).format(Date(t))
    fun date(c: Context, t: Long): String = f(c, if (loc(c).language == "tr") "d MMMM EEEE" else "EEEE, d MMMM", t)
    fun dayMonth(c: Context, t: Long): String = f(c, "d MMMM", t)
    fun shortDate(c: Context, t: Long): String = f(c, "d MMM yyyy", t)
    fun day(c: Context, t: Long): String = f(c, "d", t)
    fun month(c: Context, t: Long): String = f(c, "MMM", t).uppercase(loc(c))
    fun weekday(c: Context, t: Long): String = f(c, "EEE", t).uppercase(loc(c))
    fun time(@Suppress("UNUSED_PARAMETER") c: Context, t: Long): String = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(t))
    fun clock(minuteOfDay: Int): String = "%02d:%02d".format(Locale.ROOT, minuteOfDay / 60, minuteOfDay % 60)
    fun weekdayName(c: Context, iso: Int): String = java.time.DayOfWeek.of(iso.coerceIn(1, 7)).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, loc(c))
        .replaceFirstChar { it.titlecase(loc(c)) }
    fun money(v: Int, currency: String): String = if (currency.length == 1 && currency != "₺") "$currency$v" else "$v $currency"
    fun matchName(c: Context, m: Match): String = m.title.ifBlank { c.getString(R.string.match_default_name, m.venue.ifBlank { m.format }) }
    fun one(v: Double): String = "%.1f".format(androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()[0] ?: Locale.getDefault(), v)

    fun countdown(c: Context, t: Long, now: Long): String {
        val d = t - now
        val min = d / 60_000
        return when {
            d <= 0 -> c.getString(R.string.started)
            min < 60 -> c.getString(R.string.in_minutes, min.toInt().coerceAtLeast(1))
            min < 48 * 60 -> c.getString(R.string.in_hours, (min / 60).toInt())
            else -> c.getString(R.string.in_days, java.time.temporal.ChronoUnit.DAYS.between(
                java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
                java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate()).toInt())
        }
    }
}

@Composable fun posName(p: Pos) = s(when (p) { Pos.GK -> R.string.pos_gk; Pos.DEF -> R.string.pos_def; Pos.MID -> R.string.pos_mid; Pos.FWD -> R.string.pos_fwd })
@Composable fun posShort(p: Pos) = s(when (p) { Pos.GK -> R.string.pos_gk_s; Pos.DEF -> R.string.pos_def_s; Pos.MID -> R.string.pos_mid_s; Pos.FWD -> R.string.pos_fwd_s })
fun posColor(p: Pos) = when (p) { Pos.GK -> Color(0xFFFFB300); Pos.DEF -> Color(0xFF4FA3FF); Pos.MID -> Color(0xFF4CD07D); Pos.FWD -> Color(0xFFFF6B5E) }
@Composable fun skillName(k: Skill) = s(when (k) { Skill.SPEED -> R.string.skill_speed; Skill.TECH -> R.string.skill_tech; Skill.SHOT -> R.string.skill_shot
    Skill.DEFENCE -> R.string.skill_defence; Skill.STAMINA -> R.string.skill_stamina; Skill.KEEPER -> R.string.skill_keeper })

@Composable fun teamA(m: MatchSettings) = m.nameA.ifBlank { s(R.string.team_a) }
@Composable fun teamB(m: MatchSettings) = m.nameB.ifBlank { s(R.string.team_b) }

// ---- building blocks -----------------------------------------------------------------------------------------------

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, pad: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val m = modifier.fillMaxWidth()
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
    val shape = RoundedCornerShape(20.dp)
    if (onClick == null) Surface(m, shape, MaterialTheme.colorScheme.surfaceContainer, border = border) { Column(Modifier.padding(pad), content = content) }
    else Surface(onClick, m, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, border = border) { Column(Modifier.padding(pad), content = content) }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        trailing?.invoke()
    }
}

@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.secondaryContainer, on: Color = MaterialTheme.colorScheme.onSecondaryContainer, icon: ImageVector? = null) {
    Row(Modifier.background(color, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, Modifier.size(14.dp), tint = on); Spacer(Modifier.width(4.dp)) }
        Text(text, color = on, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun BigButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = RoundedCornerShape(16.dp)) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun SoftButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
fun WhatsAppButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FAF57), contentColor = Color.White)) {
        Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_share_chat), null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

/** Single choice; wraps on narrow phones and with large text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choice(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) -> FilterChip(v == selected, { onSelect(v) }, { Text(label) }) }
    }
}

@Composable
fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange)
    }
}

@Composable
fun Stepper(value: Int, range: IntRange, label: String, step: Int = 1, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onChange((value - step).coerceIn(range)) }, enabled = value > range.first) { Icon(Icons.Rounded.Remove, s(R.string.less) + " " + label) }
        Text("$value", Modifier.widthIn(min = 30.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        IconButton({ onChange((value + step).coerceIn(range)) }, enabled = value < range.last) { Icon(Icons.Rounded.Add, s(R.string.more) + " " + label) }
    }
}

@Composable
fun Empty(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun Loading() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

@Composable
fun Confirm(title: String, text: String, yes: String, danger: Boolean = false, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(onNo, confirmButton = { TextButton({ onNo(); onYes() }) { Text(yes, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) } },
        dismissButton = { TextButton(onNo) { Text(s(R.string.cancel)) } }, title = { Text(title) }, text = { Text(text) })
}

/** Lets anybody tell the developer about an offensive name or text, or a wrong AI comment. */
@Composable
fun ReportDialog(code: String, onClose: () -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf("user") }; var text by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    val ok = s(R.string.report_sent); val bad = s(R.string.report_failed)
    AlertDialog({ if (!busy) onClose() }, title = { Text(s(R.string.report)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(s(R.string.report_text), style = MaterialTheme.typography.bodyMedium)
            listOf("user" to R.string.report_user, "ai" to R.string.report_ai, "other" to R.string.report_other).forEach { (k, t) ->
                Row(Modifier.fillMaxWidth().clickable { reason = k }, verticalAlignment = Alignment.CenterVertically) { RadioButton(reason == k, { reason = k }); Text(s(t)) }
            }
            OutlinedTextField(text, { text = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(s(R.string.report_detail)) }, minLines = 2, maxLines = 4)
        }
    }, confirmButton = { TextButton({ busy = true; scope.launch { val sent = Repo.reportContent(code, reason, text.trim()); busy = false
        Toast.makeText(c, if (sent) ok else bad, Toast.LENGTH_LONG).show(); if (sent) onClose() } }, enabled = !busy) { Text(s(R.string.send)) } },
        dismissButton = { TextButton(onClose, enabled = !busy) { Text(s(R.string.cancel)) } })
}

// ---- football drawings ---------------------------------------------------------------------------------------------

fun onColor(c: Color) = if (c.luminance() > .42f) Color(0xFF10160F) else Color.White

@Composable
fun Shirt(color: Color, label: String, size: Dp, modifier: Modifier = Modifier, glow: Boolean = false) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val cloth = painterResource(R.drawable.shirt)
        Canvas(Modifier.fillMaxSize()) {
            if (glow) drawCircle(Brush.radialGradient(listOf(Lime.copy(alpha = .85f), Lime.copy(alpha = 0f)), center, this.size.width * .72f), this.size.width * .72f)
            with(cloth) {
                translate(0f, this@Canvas.size.height * .045f) { draw(this@Canvas.size, .38f, ColorFilter.tint(Color.Black)) }
                // white cloth multiplied by the team colour; never completely black, so that folds stay visible
                draw(this@Canvas.size, 1f, ColorFilter.tint(lerp(color, Color.White, .07f), BlendMode.Modulate))
            }
        }
        Text(label, color = onColor(color), fontSize = with(LocalDensity.current) { (size * .34f).toSp() }, fontWeight = FontWeight.Black, fontFamily = Sport, maxLines = 1, modifier = Modifier.padding(top = size * .06f))
    }
}

/** Grass pitch with markings (tools/art: own render). Goals are at the top and the bottom. */
@Composable
fun PitchPicture(modifier: Modifier = Modifier) = Image(painterResource(R.drawable.pitch), null, modifier, contentScale = ContentScale.FillBounds)

/** Header card: floodlit grass and a ball, darker on the text side. Without the ball where text also stands on the right. */
@Composable
fun Modifier.turf(ball: Boolean = true): Modifier {
    val pic = ImageBitmap.imageResource(R.drawable.header)
    return drawBehind {
        val k = maxOf(size.width / pic.width, size.height / pic.height)
        val w = (size.width / k).roundToInt().coerceAtMost(pic.width); val h = (size.height / k).roundToInt().coerceAtMost(pic.height)
        drawImage(pic, IntOffset(if (ball) pic.width - w else 0, ((pic.height - h) * .62f).roundToInt()), IntSize(w, h), IntOffset.Zero, IntSize(size.width.roundToInt(), size.height.roundToInt()))
        drawRect(if (ball) Brush.horizontalGradient(0f to Color(0xC8041509), .78f to Color(0xA0041509), 1f to Color(0x38041509)) else SolidColor(Color(0xA8041509)))
    }
}

/** Semicircle gauge for the balance score. */
@Composable
fun BalanceGauge(value: Int, size: Dp, modifier: Modifier = Modifier) {
    val color = when { value >= 85 -> Color(0xFF4CD07D); value >= 65 -> Color(0xFFFFC857); else -> Color(0xFFFF7A6B) }
    val track = MaterialTheme.colorScheme.outlineVariant
    val d = s(R.string.balance) + " $value"
    Box(modifier.size(size, size * .62f).semantics { contentDescription = d }, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width * .11f
            val r = Rect(w / 2, w / 2, this.size.width - w / 2, this.size.width - w / 2)
            drawArc(track, 180f, 180f, false, r.topLeft, r.size, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(color, 180f, 180f * value / 100f, false, r.topLeft, r.size, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$value", style = MaterialTheme.typography.headlineMedium.copy(fontSize = (size.value * .27f).sp), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun FormDots(form: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        form.forEach { c ->
            val (col, t) = when (c) { 'W' -> Color(0xFF2FA35B) to s(R.string.win_s); 'D' -> Color(0xFF8B978F) to s(R.string.draw_s); else -> Color(0xFFD64B3F) to s(R.string.loss_s) }
            Box(Modifier.size(20.dp).background(col, CircleShape), contentAlignment = Alignment.Center) {
                Text(t, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 10.sp) }
        }
    }
}

@Composable
fun Avatar(p: Player, size: Dp = 40.dp) {
    val c = posColor(p.pos)
    Box(Modifier.size(size).background(c.copy(alpha = .22f), CircleShape).border(2.dp, c, CircleShape), contentAlignment = Alignment.Center) {
        Text(if (p.number > 0) "${p.number}" else initials(p.name), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Black, fontSize = (size.value * .36f).sp, fontFamily = Sport)
    }
}

fun initials(n: String): String = n.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { w ->
    if (w.isEmpty()) "?" else (w.first().take(1) + (if (w.size > 1) w.last().take(1) else "")).uppercase() }

/** "Mehmet Yılmaz" -> "Mehmet Y." so that labels fit on the pitch. */
fun shortName(n: String): String = n.trim().split(Regex("\\s+")).let { w ->
    val first = w.first().let { if (it.length > 10) it.take(9) + "…" else it }
    if (w.size < 2 || first.length > 7) first else "$first ${w.last().take(1).uppercase()}." }

@Composable
fun toast(): (String) -> Unit {
    val c = LocalContext.current
    return remember(c) { { t: String -> android.widget.Toast.makeText(c, t, android.widget.Toast.LENGTH_SHORT).show() } }
}

@Composable
fun OneLine(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified) =
    Text(text, modifier, color = color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
