package com.maximasoft.kadrokur.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.maximasoft.kadrokur.BuildConfig
import com.maximasoft.kadrokur.Prefs
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.ads.Ads
import com.maximasoft.kadrokur.ads.adsRemoved
import com.maximasoft.kadrokur.kit.RemoveAds
import com.maximasoft.kadrokur.kit.Sfx
import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.work.Notifier
import com.maximasoft.kadrokur.work.ReminderWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val PRIVACY = "https://kadrokur.github.io/privacy.html"

@Composable
private fun LanguagePick() {
    val lang = LocalConfiguration.current.locales[0].language
    Choice(listOf("tr" to "Türkçe", "en" to "English"), if (lang == "tr") "tr" else "en") { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) }
}

@Composable
fun Onboarding() {
    var name by remember { mutableStateOf("") }
    var pos by remember { mutableStateOf(Pos.MID) }
    val google = rememberGoogleSignIn()
    val c = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).turf().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) { Shirt(Color(0xFFE53935), "9", 58.dp); Shirt(Color(0xFFC8F250), "10", 84.dp); Shirt(Color(0xFF1E88E5), "7", 58.dp) }
            Spacer(Modifier.height(12.dp)); Text("Kadrokur", color = Color.White, style = MaterialTheme.typography.displaySmall)
            Text(s(R.string.slogan), color = Color.White.copy(alpha = .88f), textAlign = TextAlign.Center)
        }
        LanguagePick()
        Text(s(R.string.welcome_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(s(R.string.your_name)) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        Text(s(R.string.position), style = MaterialTheme.typography.labelLarge)
        Choice(Pos.entries.map { it to posName(it) }, pos) { pos = it }
        BigButton(s(R.string.start), Icons.Rounded.SportsSoccer, enabled = name.isNotBlank()) { Repo.saveProfile(Profile(name.trim(), pos)) }
        TextButton(google, Modifier.fillMaxWidth()) { Text(s(R.string.have_account)) }
        Text(s(R.string.terms_note), Modifier.fillMaxWidth().clickable { Share.open(c, PRIVACY) }.padding(8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun rememberGoogleSignIn(): () -> Unit {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val say = toast()
    val ok = s(R.string.google_ok); val bad = s(R.string.google_failed); val client = s(R.string.default_web_client_id)
    return { scope.launch {
        val a = c.activity() ?: return@launch
        try {
            val req = GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(client).build()).build()
            val cred = CredentialManager.create(a).getCredential(a, req).credential
            say(if (Repo.linkGoogle(GoogleIdTokenCredential.createFrom(cred.data).idToken)) ok else bad)
        } catch (e: CancellationException) { throw e } catch (_: GetCredentialCancellationException) { } catch (e: Exception) { Log.w("Google", "sign in", e); say(bad) }
    } }
}

@Composable
fun ProfileScreen() {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val say = toast()
    val saved by Repo.profile.collectAsState(); val mail by Repo.googleAccount.collectAsState(); val theme by Prefs.theme.collectAsState()
    var p by remember(saved) { mutableStateOf(saved ?: Profile()) }
    var edit by remember { mutableStateOf(false) }; var del by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }
    val google = rememberGoogleSignIn()
    val failed = s(R.string.delete_failed); val recommend = s(R.string.share_app_text)
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(s(R.string.tab_profile), style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).turf().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Shirt(posColor(p.pos), if (p.number > 0) "${p.number}" else initials(p.name), 72.dp); Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) { Text(p.name, color = Color.White, style = MaterialTheme.typography.headlineSmall); Text(posName(p.pos) + (p.pos2?.let { " / " + posName(it) } ?: ""), color = Color.White.copy(alpha = .85f)) }
        }
        Panel {
            Row(Modifier.fillMaxWidth().clickable { edit = !edit }, verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Edit, null); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { Text(s(R.string.edit_profile), style = MaterialTheme.typography.titleMedium); Text(s(R.string.edit_profile_sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Icon(if (edit) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, s(if (edit) R.string.collapse else R.string.expand)) }
            if (edit) { Spacer(Modifier.height(10.dp))
                PersonFields(p.name, { p = p.copy(name = it) }, p.pos, { p = p.copy(pos = it, pos2 = if (p.pos2 == it) null else p.pos2) }, p.pos2, { p = p.copy(pos2 = it) }, p.foot, { p = p.copy(foot = it) },
                    p.age, { p = p.copy(age = it) }, p.number, { p = p.copy(number = it) }, p.skills) { p = p.copy(skills = it) }
                BigButton(s(R.string.save), Icons.Rounded.Check, enabled = p.name.isNotBlank()) { Repo.saveProfile(p.copy(name = p.name.trim())); edit = false } }
        }
        Panel {
            Text(s(R.string.account), style = MaterialTheme.typography.titleMedium)
            if (mail == null) { Text(s(R.string.guest_text), color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(8.dp)); SoftButton(s(R.string.link_google), Icons.Rounded.AccountCircle, Modifier.fillMaxWidth(), onClick = google) }
            else Text(s(R.string.linked_as, mail!!), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Panel {
            Text(s(R.string.notifications), style = MaterialTheme.typography.titleMedium)
            if (!Notifier.allowed(c)) TextButton({ c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) }) { Text(s(R.string.enable_notifications)) }
            var rem by remember { mutableIntStateOf(Prefs.reminderHours) }; var pay by remember { mutableStateOf(Prefs.notifyPayments) }; var ans by remember { mutableStateOf(Prefs.notifyAnswers) }
            Text(s(R.string.reminder), style = MaterialTheme.typography.labelLarge)
            Choice(listOf(0 to s(R.string.off), 1 to s(R.string.hours_before, 1), 3 to s(R.string.hours_before, 3), 6 to s(R.string.hours_before, 6), 24 to s(R.string.hours_before, 24)), rem) { v ->
                rem = v; Prefs.reminderHours = v
                scope.launch { try { ReminderWorker.schedule(c.applicationContext, Repo.cachedMyMatches()) } catch (e: CancellationException) { throw e } catch (e: Exception) { Repo.report(e) } } }
            SwitchRow(s(R.string.notify_pay), s(R.string.notify_pay_sub), pay) { pay = it; Prefs.notifyPayments = it }
            var snd by remember { mutableStateOf(Prefs.sounds) }
            SwitchRow(s(R.string.sounds), s(R.string.sounds_sub), snd) { snd = it; Prefs.sounds = it; Sfx.kick() }
            SwitchRow(s(R.string.notify_answers), null, ans) { ans = it; Prefs.notifyAnswers = it }
        }
        Panel {
            Text(s(R.string.language), style = MaterialTheme.typography.titleMedium); LanguagePick()
            Text(s(R.string.theme), style = MaterialTheme.typography.titleMedium)
            Choice(listOf("dark" to s(R.string.theme_dark), "light" to s(R.string.theme_light), "system" to s(R.string.theme_system)), theme) { Prefs.setTheme(it) }
        }
        adsRemoved() // redraws the label after the purchase
        Panel {
            @Composable fun link(t: Int, f: () -> Unit) = Text(s(t), Modifier.fillMaxWidth().clickable(onClick = f).padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
            Text("⭐ " + RemoveAds.label(c), Modifier.fillMaxWidth().clickable { c.activity()?.let { RemoveAds.open(it) } }.padding(vertical = 12.dp),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            link(R.string.privacy) { Share.open(c, PRIVACY) }
            if (Ads.privacyOptionsRequired(c)) link(R.string.ad_choices) { c.activity()?.let { Ads.showPrivacyOptions(it) } }
            link(R.string.share_app) { Share.send(c, recommend + "\nhttps://play.google.com/store/apps/details?id=com.maximasoft.kadrokur") }
            Text(s(R.string.delete_account), Modifier.fillMaxWidth().clickable { del = true }.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.error)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Text("Kadrokur ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (del) Confirm(s(R.string.delete_account), s(R.string.delete_account_text), s(R.string.delete), true, { busy = true; scope.launch { if (!Repo.deleteAccount()) say(failed); busy = false } }) { del = false }
}
