package com.maximasoft.kadrokur

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.maximasoft.kadrokur.ads.Ads
import com.maximasoft.kadrokur.ads.Banner
import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.ui.*
import com.maximasoft.kadrokur.work.Notifier
import com.maximasoft.kadrokur.work.ReminderWorker
import com.maximasoft.kadrokur.work.SyncWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    /** "match/CODE" or "group/CODE" requested by a link or a notification. */
    private val pending = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // edge-to-edge: bar colours come from the theme, so no API that Android 15 deprecated is called
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (savedInstanceState == null) readLink(intent)
        Notifier.createChannels(applicationContext)
        setContent {
            val mode by Prefs.theme.collectAsState()
            val dark = isDark(mode)
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
            }
            KadrokurTheme(mode) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                // side bars and camera cutouts in landscape; the screens handle top and bottom themselves
                Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) { Root(pending) }
            } }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); readLink(intent) }

    private fun readLink(i: Intent?) {
        val u = i?.data ?: return
        if (u.host != "kadrokur.github.io" && u.host != "erhancppur-oss.github.io") return
        u.getQueryParameter("m")?.let { Repo.cleanCode(it) }?.takeIf { it.length == 6 }?.let { pending.value = "match/$it"; return }
        u.getQueryParameter("g")?.let { Repo.cleanCode(it) }?.takeIf { it.length == 6 }?.let { pending.value = "group/$it" }
    }
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", R.string.tab_matches, Icons.Rounded.SportsSoccer), Tab("teams", R.string.tab_teams, Icons.Rounded.Groups),
    Tab("stats", R.string.tab_stats, Icons.Rounded.Leaderboard), Tab("profile", R.string.tab_profile, Icons.Rounded.Person))

@Composable
private fun Root(pending: MutableStateFlow<String?>) {
    val uid by Repo.uid.collectAsStateWithLifecycle()
    val profile by Repo.profile.collectAsStateWithLifecycle()
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(uid) { if (uid == null) { failed = false; failed = !Repo.signIn() } }
    when {
        uid == null && failed -> Column(Modifier.fillMaxSize().systemBarsPadding(), Arrangement.Center, Alignment.CenterHorizontally) {
            Empty(Icons.Rounded.CloudOff, s(R.string.offline_title), s(R.string.offline_first))
            Button({ scope.launch { failed = false; failed = !Repo.signIn() } }) { Text(s(R.string.retry)) }
        }
        uid == null -> Loading()
        profile == null || profile!!.name.isBlank() -> Onboarding()
        else -> Main(pending)
    }
}

@Composable
private fun Main(pending: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val snack = remember { SnackbarHostState() }
    val target by pending.collectAsState()
    val matches by remember { Repo.myMatches() }.collectAsStateWithLifecycle(null)
    val groups by remember { Repo.myGroups() }.collectAsStateWithLifecycle(null)

    LaunchedEffect(Unit) { context.activity()?.let { Ads.start(it) }; SyncWorker.schedule(context.applicationContext) }
    LaunchedEffect(target) { target?.let { nav.currentBackStackEntryFlow.first(); pending.value = null; nav.navigate(it) { launchSingleTop = true } } }
    val offline = s(R.string.err_offline); val denied = s(R.string.err_denied); val other = s(R.string.err_other)
    LaunchedEffect(offline) {
        Repo.problems.collect { p -> snack.showSnackbar(when (p) { Problem.OFFLINE -> offline; Problem.DENIED -> denied; Problem.OTHER -> other }) }
    }
    LaunchedEffect(matches) { matches?.let { ReminderWorker.schedule(context.applicationContext, it) } }
    LaunchedEffect(groups) { groups?.forEach { g -> try { Repo.ensureWeekly(g) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Repo.report(e) } } }
    OrganizerWatch(matches)

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val onTab = tabs.any { it.route == route }
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (onTab) Column {
                if (route == "home" || route == "stats") Banner()
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    tabs.forEach { t ->
                        NavigationBarItem(route == t.route, { nav.navigate(t.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            { Icon(t.icon, null) }, label = { OneLine(s(t.label)) })
                    }
                }
            }
        }
    ) { pad -> Box(Modifier.padding(pad).consumeWindowInsets(pad)) { Routes(nav, matches, groups) } }
}

@Composable
private fun Routes(nav: NavHostController, matches: List<Match>?, groups: List<Group>?) {
    val back: () -> Unit = { nav.popBackStack() }
    NavHost(nav, "home") {
        composable("home") { HomeScreen(matches, { nav.navigate("match/$it") }, { nav.navigate("create") }, { nav.navigate("group/$it") }) }
        composable("teams") { TeamsScreen(groups, { nav.navigate("group/$it") }, { nav.navigate("groupForm") }) }
        composable("stats") { StatsScreen(matches, groups) }
        composable("profile") { ProfileScreen() }
        composable("create?group={group}", listOf(navArgument("group") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
            MatchFormScreen(null, e.arguments?.getString("group"), back) { code -> nav.popBackStack(); nav.navigate("match/$code") } }
        composable("edit/{code}") { e -> MatchFormScreen(e.arguments?.getString("code"), null, back) { back() } }
        composable("match/{code}") { e -> val code = e.arguments?.getString("code").orEmpty()
            MatchScreen(code, back, { nav.navigate("edit/$code") }, { propose -> nav.navigate("lineup/$code?propose=$propose") }, { nav.navigate("group/$it") }) }
        composable("lineup/{code}?propose={propose}", listOf(navArgument("propose") { type = NavType.BoolType; defaultValue = false })) { e ->
            LineupEditor(e.arguments?.getString("code").orEmpty(), e.arguments?.getBoolean("propose") ?: false, back) }
        composable("group/{id}") { e -> val id = e.arguments?.getString("id").orEmpty()
            GroupScreen(id, back, { nav.navigate("groupForm?id=$id") }, { nav.navigate("match/$it") }, { nav.navigate("create?group=$id") }) }
        composable("groupForm?id={id}", listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
            GroupFormScreen(e.arguments?.getString("id"), back) { id, new -> nav.popBackStack(); if (new) nav.navigate("group/$id") } }
    }
}

/** While the app is open the organizer hears about payments immediately. */
@Composable
private fun OrganizerWatch(matches: List<Match>?) {
    val context = LocalContext.current.applicationContext
    val me = Repo.me
    val now = remember { System.currentTimeMillis() }
    matches.orEmpty().filter { it.isAdmin(me) && it.status == MStatus.OPEN && it.settings.payTracking && it.price > 0 && it.startAt > now - 86_400_000L }
        .sortedBy { it.startAt }.take(4).forEach { m ->
            key(m.code) {
                LaunchedEffect(m.code) {
                    val told = HashSet<String>()
                    Repo.payments(m.code).collect { all ->
                        val fresh = all.values.filter { it.status == Pay.PENDING && it.updatedAt > now && told.add(it.id + it.updatedAt) }
                        if (fresh.isNotEmpty()) try {
                            val names = Repo.getPlayers(m.code).associateBy { it.id }
                            Notifier.payment(context, m, fresh.mapNotNull { x -> names[x.id]?.takeIf { it.uid != me }?.name })
                            Prefs.markSeen(m.code)
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Repo.report(e) }
                    }
                }
            }
        }
}
