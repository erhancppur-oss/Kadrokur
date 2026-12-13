package com.maximasoft.kadrokur.data

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.*
import com.maximasoft.kadrokur.engine.StatsEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/** Result of listening to one document. */
sealed interface Doc<out T> {
    data object Loading : Doc<Nothing>
    data object Missing : Doc<Nothing>
    data class Failed(val offline: Boolean) : Doc<Nothing>
    data class Ok<T>(val value: T) : Doc<T>
}

enum class Problem { OFFLINE, DENIED, OTHER }

/**
 * All Firebase access. Writes go to the local cache at once and reach the server when there is a connection,
 * so screens never wait for the network; refused writes are reported through [problems].
 */
object Repo {
    private const val TAG = "Kadrokur"
    // no 0/O, 1/I/L so that a code can be read out loud
    private const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val random = SecureRandom()
    private lateinit var prefs: android.content.SharedPreferences

    private val _uid = MutableStateFlow<String?>(null)
    val uid: StateFlow<String?> = _uid
    private val _google = MutableStateFlow<String?>(null)
    /** E-mail of the linked Google account, or null for a guest. */
    val googleAccount: StateFlow<String?> = _google
    private val _profile = MutableStateFlow<Profile?>(null)
    val profile: StateFlow<Profile?> = _profile

    val problems = MutableSharedFlow<Problem>(extraBufferCapacity = 8)
    private var profileListener: ListenerRegistration? = null

    val me: String? get() = _uid.value
    suspend fun awaitUid(): String? = withTimeoutOrNull(5000) { uid.filterNotNull().first() }

    fun init(context: Context) {
        prefs = context.getSharedPreferences("kadrokur", Context.MODE_PRIVATE)
        _profile.value = Profile.from(readLocalProfile())
        auth.addAuthStateListener { a ->
            val u = a.currentUser
            _google.value = u?.providerData?.firstOrNull { it.providerId == "google.com" }?.email
            if (_uid.value != u?.uid) {
                _uid.value = u?.uid
                profileListener?.remove(); profileListener = null
                if (u != null) listenProfile(u.uid)
            }
        }
    }

    // ---- account ---------------------------------------------------------------------------------------------------

    suspend fun signIn(): Boolean {
        if (auth.currentUser != null) return true
        return try { auth.signInAnonymously().await(); true } catch (e: Exception) { rethrowCancel(e); report(e); false }
    }

    private fun listenProfile(id: String) {
        profileListener = db.document("users/$id").addSnapshotListener { s, _ ->
            val p = Profile.from(s?.data)
            if (p != null && p.name.isNotBlank()) { _profile.value = p; writeLocalProfile(p) }
            else if (s != null && !s.exists() && !s.metadata.isFromCache) _profile.value?.let { saveProfile(it) }
        }
    }

    fun saveProfile(p: Profile) {
        _profile.value = p; writeLocalProfile(p)
        me?.let { db.document("users/$it").set(p.toMap()).watch() }
    }

    /** Links the guest account with Google; if that Google account was used before, switches to it. */
    suspend fun linkGoogle(idToken: String): Boolean {
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        return try {
            val user = auth.currentUser
            if (user == null) auth.signInWithCredential(cred).await()
            else try { user.linkWithCredential(cred).await() }
            catch (e: FirebaseAuthUserCollisionException) { auth.signInWithCredential(e.updatedCredential ?: cred).await() }
            auth.currentUser?.reload()?.await()
            _google.value = auth.currentUser?.providerData?.firstOrNull { it.providerId == "google.com" }?.email
            true
        } catch (e: Exception) { rethrowCancel(e); report(e); false }
    }

    /** Removes the profile, every trace in other people's matches, own matches and teams, then the account itself. */
    suspend fun deleteAccount(): Boolean {
        val id = me ?: return false
        return try {
            withTimeout(60_000) {
                for (d in db.collection("matches").whereArrayContains("memberIds", id).get(Source.SERVER).await()) {
                    if (d.getString("organizerId") == id) deleteMatchNow(d.id) else {
                        val mine = d.reference.collection("players").whereEqualTo("uid", id).get(Source.SERVER).await()
                        val finished = d.getString("status") == MStatus.FINISHED
                        for (p in mine) {
                            runCatching { d.reference.collection("payments").document(p.id).delete().await() }
                            // a finished line-up keeps an anonymous entry so that the other players' totals stay right
                            if (finished) p.reference.update(mapOf("name" to "—", "skills" to emptyMap<String, Any>(), "age" to 0, "number" to 0)).await()
                            else p.reference.delete().await()
                        }
                        for (c in listOf("proposals", "votes", "ratings")) runCatching { d.reference.collection(c).document(id).delete().await() }
                        if (d.getString("organizerId") != id && (d.get("adminIds") as? List<*>)?.contains(id) == true)
                            d.reference.update("adminIds", FieldValue.arrayRemove(id)).await()
                        d.reference.update("memberIds", FieldValue.arrayRemove(id)).await()
                    }
                }
                for (d in db.collection("groups").whereArrayContains("memberIds", id).get(Source.SERVER).await()) {
                    if (d.getString("ownerId") == id) deleteGroupNow(d.id) else {
                        for (p in d.reference.collection("players").whereEqualTo("uid", id).get(Source.SERVER).await()) p.reference.delete().await()
                        if ((d.get("adminIds") as? List<*>)?.contains(id) == true) d.reference.update("adminIds", FieldValue.arrayRemove(id)).await()
                        d.reference.update("memberIds", FieldValue.arrayRemove(id)).await()
                    }
                }
                profileListener?.remove(); profileListener = null
                db.document("users/$id").delete().await()
            }
            prefs.edit().clear().apply(); _profile.value = null
            try { auth.currentUser?.delete()?.await() } catch (e: Exception) { rethrowCancel(e); Log.w(TAG, "auth delete", e) }
            auth.signOut()
            true
        } catch (e: Exception) { if (e !is TimeoutCancellationException) rethrowCancel(e); report(e); false }
    }

    // ---- matches ---------------------------------------------------------------------------------------------------

    fun match(code: String): Flow<Doc<Match>> = doc("matches/$code") { Match.from(code, it) }
    fun players(code: String): Flow<List<Player>> = list(db.collection("matches/$code/players")) { Player.from(it.id, it.data) }
    fun proposals(code: String): Flow<List<Proposal>> = list(db.collection("matches/$code/proposals")) {
        Proposal(it.id, it.getString("name") ?: "?", Lineup.from(it.get("lineup"))) }
    /** voter -> proposal owner */
    fun votes(code: String): Flow<Map<String, String>> = list(db.collection("matches/$code/votes")) { it.id to (it.getString("p") ?: "") }.map { it.toMap() }
    fun payments(code: String): Flow<Map<String, Payment>> = list(db.collection("matches/$code/payments"), quiet = true) { Payment.from(it.id, it.data) }
        .map { l -> l.associateBy { it.id } }
    fun payment(code: String, pid: String): Flow<Payment?> = doc("matches/$code/payments/$pid") { Payment.from(pid, it) }.map { (it as? Doc.Ok)?.value }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun myMatches(): Flow<List<Match>?> = uid.flatMapLatest { id ->
        if (id == null) flowOf(null)
        else list(db.collection("matches").whereArrayContains("memberIds", id)) { Match.from(it.id, it.data) }
    }

    suspend fun getMatch(code: String): Match? = db.document("matches/$code").get().await().let { s -> s.data?.let { Match.from(code, it) } }
    suspend fun getPlayers(code: String): List<Player> = db.collection("matches/$code/players").get().await().map { Player.from(it.id, it.data) }

    fun newCode(): String = String(CharArray(6) { ALPHABET[random.nextInt(ALPHABET.length)] })
    fun cleanCode(s: String): String {
        val t = s.trim()
        Regex("[?&][mg]=([A-Za-z0-9]{6})").find(t)?.let { return it.groupValues[1].uppercase(java.util.Locale.ROOT) }
        return t.uppercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() && it.code < 128 }.take(6)
    }

    /** Saves a new match. The organizer is added as a player when [playing]. Returns the code at once. */
    fun createMatch(draft: Match, playing: Boolean, extra: List<Player> = emptyList()): String {
        val id = me ?: error("not signed in"); val p = _profile.value ?: Profile()
        val code = newCode()
        val m = draft.copy(code = code, organizerId = id, organizerName = p.name, adminIds = listOf(id), memberIds = listOf(id))
        val now = System.currentTimeMillis()
        val b = db.batch()
        b.set(db.document("matches/$code"), m.toMap() + ("createdAt" to now))
        if (playing && extra.none { it.uid == id }) b.set(db.document("matches/$code/players/$id"), asPlayer(id, p, now).toMap())
        extra.forEachIndexed { i, x -> b.set(db.document("matches/$code/players/${x.id}"), x.copy(status = Rsvp.IN, approved = true, respondedAt = now + 1 + i).toMap()) }
        b.commit().watch()
        return code
    }

    fun asPlayer(id: String, p: Profile, at: Long, status: String = Rsvp.IN) = Player(
        id, p.name, id, status, "app", true, p.pos, p.pos2, p.foot, p.age, p.number, p.skills, personalStats, at)

    /** Own totals, kept up to date by the statistics screen and sent along when joining one-off matches. */
    @Volatile var personalStats: Stats = Stats()

    fun updateMatch(m: Match, fields: Map<String, Any?>) { db.document("matches/${m.code}").update(fields).watch() }

    suspend fun answer(m: Match, mine: Player?, status: String) {
        val id = me ?: return; val p = _profile.value ?: return
        val now = System.currentTimeMillis()
        val ref = db.document("matches/${m.code}")
        if (mine != null) {
            val f = HashMap<String, Any?>(); f["status"] = status; f["changedAt"] = now
            // coming back to the list means going to the end of the line
            if (status == Rsvp.IN && mine.status != Rsvp.IN) f["respondedAt"] = now
            ref.collection("players").document(mine.id).update(f).watch()
        } else {
            // regular crews keep one id per person, so that statistics add up over the season
            val own = m.groupId?.let { g -> try { withTimeoutOrNull(4000) { groupPlayerOf(g, id) } } catch (e: Exception) { rethrowCancel(e); null } }
            val pl = asPlayer(id, p, now, status).copy(changedAt = now).let { if (own != null) it.copy(stats = own.stats) else it }
            ref.collection("players").document(id).set(pl.toMap()).watch()
        }
        if (id !in m.memberIds) ref.update("memberIds", FieldValue.arrayUnion(id)).watch()
    }

    fun claim(m: Match, pid: String) {
        val id = me ?: return
        val b = db.batch()
        b.update(db.document("matches/${m.code}/players/$pid"), mapOf("uid" to id, "source" to "app"))
        if (id !in m.memberIds) b.update(db.document("matches/${m.code}"), "memberIds", FieldValue.arrayUnion(id))
        b.commit().watch()
        rememberPid(m.code, pid)
    }

    fun remember(m: Match) { val id = me ?: return
        if (id !in m.memberIds) db.document("matches/${m.code}").update("memberIds", FieldValue.arrayUnion(id)).watch() }

    fun leaveMatch(m: Match, mine: Player?) {
        val id = me ?: return
        if (mine != null && m.status == MStatus.OPEN) db.document("matches/${m.code}/players/${mine.id}").delete().watch()
        db.document("matches/${m.code}").update("memberIds", FieldValue.arrayRemove(id)).watch()
    }

    fun setStatus(code: String, p: Player, status: String) {
        val f = HashMap<String, Any?>(); f["status"] = status
        if (status == Rsvp.IN && p.status != Rsvp.IN) f["respondedAt"] = System.currentTimeMillis()
        db.document("matches/$code/players/${p.id}").update(f).watch()
    }

    fun approve(code: String, p: Player) { db.document("matches/$code/players/${p.id}").update("approved", true).watch() }
    fun savePlayer(code: String, p: Player) { db.document("matches/$code/players/${p.id}").set(p.toMap()).watch() }
    fun releaseClaim(code: String, p: Player) { db.document("matches/$code/players/${p.id}").update("uid", null).watch() }

    /** Takes the person out of the match and, for a regular crew, out of the team; the rules refuse further answers. */
    fun blockPlayer(m: Match, p: Player) {
        val uid = p.uid ?: return
        val out = mapOf("blockedIds" to FieldValue.arrayUnion(uid), "memberIds" to FieldValue.arrayRemove(uid))
        val b = db.batch()
        b.update(db.document("matches/${m.code}"), out + ("proposerIds" to FieldValue.arrayRemove(uid)))
        b.delete(db.document("matches/${m.code}/players/${p.id}"))
        b.delete(db.document("matches/${m.code}/payments/${p.id}"))
        b.delete(db.document("matches/${m.code}/proposals/$uid"))
        b.commit().watch()
        m.groupId?.let { g ->
            db.batch().update(db.document("groups/$g"), out).delete(db.document("groups/$g/players/${p.id}")).commit()
                .addOnFailureListener { Log.w(TAG, "block in team", it) } // not an organizer of the team
        }
    }

    fun unblockAll(m: Match) {
        db.document("matches/${m.code}").update("blockedIds", emptyList<String>()).watch()
        m.groupId?.let { g -> db.document("groups/$g").update("blockedIds", emptyList<String>()).addOnFailureListener { Log.w(TAG, "unblock in team", it) } }
    }

    suspend fun reportContent(code: String, reason: String, text: String): Boolean = try {
        withTimeout(10_000) { db.collection("reports").add(mapOf("code" to code, "reason" to reason, "text" to text.take(500), "at" to FieldValue.serverTimestamp())).await() }; true
    } catch (e: TimeoutCancellationException) { false } catch (e: Exception) { rethrowCancel(e); Log.w(TAG, "report", e); false }

    fun removePlayer(m: Match, p: Player) {
        val b = db.batch()
        b.delete(db.document("matches/${m.code}/players/${p.id}"))
        b.delete(db.document("matches/${m.code}/payments/${p.id}"))
        b.commit().watch()
    }

    fun addManual(code: String, names: List<String>) {
        val now = System.currentTimeMillis(); val b = db.batch()
        names.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(30).forEachIndexed { i, n ->
            val ref = db.collection("matches/$code/players").document()
            b.set(ref, Player(ref.id, n, null, Rsvp.IN, "manual", true, respondedAt = now + i).toMap())
        }
        b.commit().watch()
    }

    fun setPayment(code: String, pid: String, status: String, method: String) {
        db.document("matches/$code/payments/$pid")
            .set(mapOf("status" to status, "method" to method, "updatedAt" to System.currentTimeMillis())).watch()
    }

    fun saveLineup(code: String, l: Lineup) { db.document("matches/$code").update("lineup", l.toMap()).watch() }
    fun propose(code: String, l: Lineup) {
        val id = me ?: return
        db.document("matches/$code/proposals/$id").set(mapOf("name" to (_profile.value?.name ?: "?"), "lineup" to l.toMap())).watch()
    }
    fun deleteProposal(code: String, owner: String) { db.document("matches/$code/proposals/$owner").delete().watch() }
    fun vote(code: String, owner: String?) {
        val ref = db.document("matches/$code/votes/${me ?: return}")
        (if (owner == null) ref.delete() else ref.set(mapOf("p" to owner))).watch()
    }

    // ---- result and statistics -------------------------------------------------------------------------------------

    fun saveResult(m: Match, r: MatchResult, lineup: Lineup) {
        val done = m.copy(result = r, lineup = lineup, status = MStatus.FINISHED)
        db.document("matches/${m.code}").update(mapOf("result" to r.toMap(), "lineup" to lineup.toMap(), "status" to MStatus.FINISHED)).watch()
        m.groupId?.let { g -> scope.launch { guarded { refreshGroupStats(g, done) } } }
    }

    fun myRating(code: String): Flow<Pair<Map<String, Int>, String?>?> = uid.flatMapLatestDoc({ id -> "matches/$code/ratings/$id" }) { d ->
        val s = (d["scores"] as? Map<*, *>)?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toInt() else null }?.toMap() ?: emptyMap()
        s to (d["mvp"] as? String)
    }

    fun rate(code: String, scores: Map<String, Int>, mvp: String?) {
        db.document("matches/$code/ratings/${me ?: return}").set(mapOf("scores" to scores, "mvp" to mvp)).watch()
    }

    /** Organizer's phone folds the players' scores into the result. Nothing is written when nothing changed. */
    suspend fun mergeRatings(m: Match) {
        val r = m.result ?: return
        if (!m.isAdmin(me)) return
        val all = db.collection("matches/${m.code}/ratings").get().await()
        if (all.isEmpty) return
        val scores = all.map { d -> (d.get("scores") as? Map<*, *>)?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toInt() else null }?.toMap() ?: emptyMap() }
        val merged = StatsEngine.merge(r, scores, all.mapNotNull { it.getString("mvp") })
        if (merged == r) return
        db.document("matches/${m.code}").update("result", merged.toMap()).watch()
        m.groupId?.let { refreshGroupStats(it, m.copy(result = merged)) }
    }

    private suspend fun refreshGroupStats(gid: String, latest: Match) {
        val id = me ?: return
        val matches = db.collection("matches").whereEqualTo("groupId", gid).whereArrayContains("memberIds", id).get().await()
            .map { Match.from(it.id, it.data) }.filter { it.code != latest.code } + latest
        val people = db.collection("groups/$gid/players").get().await().map { Player.from(it.id, it.data) }
        val totals = StatsEngine.totals(matches, people.filter { it.uid != null && it.uid != it.id }.associate { it.uid!! to it.id })
        val b = db.batch(); var n = 0
        people.forEach { p -> val s = totals[p.id] ?: Stats()
            if (s != p.stats) { b.update(db.document("groups/$gid/players/${p.id}"), "stats", s.toMap()); n++ } }
        if (n > 0) b.commit().watch()
    }

    /** Finds the own player id of a finished match; remembered on the phone, looked up once when unknown. */
    suspend fun myPid(m: Match): String? {
        val id = me ?: return null
        prefs.getString("pid_${m.code}", null)?.let { return it.ifEmpty { null } }
        val all = m.lineup.a + m.lineup.b
        if (id in all) return id
        val found = try { db.collection("matches/${m.code}/players").whereEqualTo("uid", id).limit(1).get().await().firstOrNull()?.id }
        catch (e: Exception) { rethrowCancel(e); return null }
        if (m.status == MStatus.FINISHED) rememberPid(m.code, found ?: "")
        return found
    }
    private fun rememberPid(code: String, pid: String) { prefs.edit().putString("pid_$code", pid).apply() }

    // ---- teams and weekly subscriptions ----------------------------------------------------------------------------

    fun group(id: String): Flow<Doc<Group>> = doc("groups/$id") { Group.from(id, it) }
    fun groupPlayers(id: String): Flow<List<Player>> = list(db.collection("groups/$id/players")) { Player.from(it.id, it.data) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun myGroups(): Flow<List<Group>?> = uid.flatMapLatest { id ->
        if (id == null) flowOf(null)
        else list(db.collection("groups").whereArrayContains("memberIds", id)) { Group.from(it.id, it.data) }
    }

    suspend fun getGroupPlayers(id: String): List<Player> = db.collection("groups/$id/players").get().await().map { Player.from(it.id, it.data) }
    private suspend fun groupPlayerOf(gid: String, id: String): Player? =
        db.collection("groups/$gid/players").whereEqualTo("uid", id).limit(1).get().await().firstOrNull()?.let { Player.from(it.id, it.data) }

    fun createGroup(g: Group): String {
        val id = me ?: error("not signed in"); val p = _profile.value ?: Profile(); val gid = newCode()
        val b = db.batch()
        b.set(db.document("groups/$gid"), g.copy(id = gid, ownerId = id, ownerName = p.name, adminIds = listOf(id), memberIds = listOf(id)).toMap())
        b.set(db.document("groups/$gid/players/$id"), asPlayer(id, p, 0).copy(regular = true, stats = Stats()).toMap())
        b.commit().watch()
        return gid
    }

    fun updateGroup(id: String, fields: Map<String, Any?>) { db.document("groups/$id").update(fields).watch() }

    fun joinGroup(g: Group, claimPid: String? = null) {
        val id = me ?: return; val p = _profile.value ?: return
        val b = db.batch()
        if (claimPid != null) b.update(db.document("groups/${g.id}/players/$claimPid"), "uid", id)
        else b.set(db.document("groups/${g.id}/players/$id"), asPlayer(id, p, 0).copy(stats = Stats()).toMap())
        if (id !in g.memberIds) b.update(db.document("groups/${g.id}"), "memberIds", FieldValue.arrayUnion(id))
        b.commit().watch()
    }

    fun leaveGroup(g: Group, mine: Player?) {
        val id = me ?: return
        if (mine != null) db.document("groups/${g.id}/players/${mine.id}").delete().watch()
        db.document("groups/${g.id}").update("memberIds", FieldValue.arrayRemove(id)).watch()
    }

    fun saveGroupPlayer(gid: String, p: Player) { db.document("groups/$gid/players/${p.id}").set(p.toMap()).watch() }
    fun removeGroupPlayer(gid: String, p: Player) { db.document("groups/$gid/players/${p.id}").delete().watch() }
    fun addGroupNames(gid: String, names: List<String>) {
        val b = db.batch()
        names.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(40).forEach { n ->
            val ref = db.collection("groups/$gid/players").document()
            b.set(ref, Player(ref.id, n, null, source = "manual", regular = true).toMap())
        }
        b.commit().watch()
    }

    /** Opens the next weekly match when the previous one is over. Needs a connection; returns the new code. */
    suspend fun ensureWeekly(g: Group): String? {
        if (!g.weekly || !g.isAdmin(me)) return null
        val now = System.currentTimeMillis()
        if (g.nextMatch != null && g.nextMatchAt + g.durationMin * 60_000L + 3_600_000L > now) return null
        return openNext(g, maxOf(now, g.nextMatchAt))
    }

    /** "No match this week": cancels the open match and prepares the following week. */
    suspend fun skipWeek(g: Group): String? {
        g.nextMatch?.let { db.document("matches/$it").update("status", MStatus.CANCELLED).await() }
        return openNext(g, maxOf(System.currentTimeMillis(), g.nextMatchAt))
    }

    suspend fun openNext(g: Group, after: Long): String? {
        val id = me ?: return null
        // a team that was just created or edited has to reach the server first
        withTimeoutOrNull(20_000) { db.waitForPendingWrites().await(); true } ?: return null
        val at = StatsEngine.nextKickoff(g.weekday, g.minuteOfDay, after)
        if (g.endDate in 1 until at) return null
        val roster = db.collection("groups/${g.id}/players").get(Source.SERVER).await().map { Player.from(it.id, it.data) }
        val last = g.nextMatch?.let { c -> try { getMatch(c) } catch (e: Exception) { rethrowCancel(e); null } }
        val lastPlayers = last?.let { getPlayers(it.code) } ?: emptyList()
        val lastPay = if (g.monthlyFee && last != null && StatsEngine.sameMonth(last.startAt, at))
            db.collection("matches/${last.code}/payments").get().await().map { Payment.from(it.id, it.data) } else emptyList()
        val links = lastPlayers.filter { it.uid != null }.associate { it.id to it.uid }
        // somebody took over a name in the last match: keep the link in the team as well
        val relinked = roster.map { p -> if (p.uid == null && links[p.id] != null) p.copy(uid = links[p.id]) else p }
        val regulars = relinked.filter { it.regular }.sortedBy { it.name }
        val code = newCode()
        val m = Match(code, g.name, g.ownerId, g.ownerName, g.adminIds, (g.memberIds + relinked.mapNotNull { it.uid }).distinct().take(300),
            groupId = g.id, venue = g.venue, mapsUrl = g.mapsUrl, startAt = at, durationMin = g.durationMin, sizeA = g.sizeA, sizeB = g.sizeB,
            price = g.price, monthlyFee = g.monthlyFee, currency = g.currency, note = g.note, settings = g.settings, blockedIds = g.blockedIds)
        return db.runTransaction { t ->
            val ref = db.document("groups/${g.id}")
            val cur = t.get(ref)
            if (cur.getString("nextMatch") != g.nextMatch) return@runTransaction null // another organizer was faster
            t.set(db.document("matches/$code"), m.toMap() + ("createdAt" to System.currentTimeMillis()))
            regulars.forEachIndexed { i, p ->
                t.set(db.document("matches/$code/players/${p.id}"), p.copy(status = Rsvp.IN, approved = true, respondedAt = 1L + i, regular = true).toMap()) }
            lastPay.filter { pay -> regulars.any { it.id == pay.id } }.forEach { pay ->
                t.set(db.document("matches/$code/payments/${pay.id}"), mapOf("status" to pay.status, "method" to pay.method, "updatedAt" to pay.updatedAt)) }
            relinked.zip(roster).filter { it.first.uid != it.second.uid }.forEach { (n, _) -> t.update(db.document("groups/${g.id}/players/${n.id}"), "uid", n.uid) }
            t.update(ref, mapOf("nextMatch" to code, "nextMatchAt" to at))
            code
        }.await()
    }

    fun deleteMatch(code: String) { scope.launch { guarded { deleteMatchNow(code) } } }
    fun deleteGroup(id: String) { scope.launch { guarded { deleteGroupNow(id) } } }

    private suspend fun deleteMatchNow(code: String) {
        for (c in listOf("players", "payments", "proposals", "votes", "ratings"))
            for (d in db.collection("matches/$code/$c").get(Source.SERVER).await()) d.reference.delete().await()
        db.document("matches/$code").delete().await()
    }
    private suspend fun deleteGroupNow(id: String) {
        for (d in db.collection("groups/$id/players").get(Source.SERVER).await()) d.reference.delete().await()
        db.document("groups/$id").delete().await()
    }

    // ---- background checks and remote settings ---------------------------------------------------------------------

    suspend fun cachedMyMatches(): List<Match> {
        val id = me ?: return emptyList()
        return db.collection("matches").whereArrayContains("memberIds", id).get(Source.CACHE).await().map { Match.from(it.id, it.data) }
    }
    suspend fun cachedMyGroups(): List<Group> {
        val id = me ?: return emptyList()
        return db.collection("groups").whereArrayContains("memberIds", id).get(Source.CACHE).await().map { Group.from(it.id, it.data) }
    }
    suspend fun paymentsSince(code: String, t: Long): List<Payment> =
        db.collection("matches/$code/payments").whereGreaterThan("updatedAt", t).get(Source.SERVER).await().map { Payment.from(it.id, it.data) }
    suspend fun answersSince(code: String, t: Long): List<Player> =
        db.collection("matches/$code/players").whereGreaterThan("changedAt", t).get(Source.SERVER).await().map { Player.from(it.id, it.data) }
    suspend fun remoteConfig(): Map<String, Any> = try { db.document("config/ai").get().await().data ?: emptyMap() } catch (e: Exception) { rethrowCancel(e); emptyMap() }

    // ---- plumbing --------------------------------------------------------------------------------------------------

    private fun <T> doc(path: String, f: (Map<String, Any?>) -> T): Flow<Doc<T>> = callbackFlow {
        val reg = db.document(path).addSnapshotListener { s, e ->
            when {
                e != null -> { Log.w(TAG, "listen $path", e); trySend(Doc.Failed(e.code == FirebaseFirestoreException.Code.UNAVAILABLE)) }
                s == null -> {}
                s.exists() -> trySend(try { Doc.Ok(f(s.data ?: emptyMap())) } catch (x: Exception) { report(x); Doc.Failed(false) })
                // an empty cache while offline says nothing about the server
                s.metadata.isFromCache -> trySend(Doc.Failed(true))
                else -> trySend(Doc.Missing)
            }
        }
        awaitClose { reg.remove() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> Flow<String?>.flatMapLatestDoc(path: (String) -> String, f: (Map<String, Any?>) -> T): Flow<T?> =
        flatMapLatest { id -> if (id == null) flowOf(null) else doc(path(id), f).map { (it as? Doc.Ok)?.value } }

    /** An empty answer from the cache only means "not loaded yet": it is held back until the server answers or a few seconds pass. */
    private fun <T> list(q: Query, quiet: Boolean = false, f: (QueryDocumentSnapshot) -> T): Flow<List<T>> = callbackFlow {
        var wait: Job? = null
        val reg = q.addSnapshotListener(MetadataChanges.INCLUDE) { s, e ->
            wait?.cancel()
            if (e != null) { if (!quiet) Log.w(TAG, "listen", e); trySend(emptyList()) }
            else if (s != null && s.isEmpty && s.metadata.isFromCache) wait = launch { delay(4000); send(emptyList()) }
            else if (s != null) trySend(s.mapNotNull { try { f(it) } catch (x: Exception) { report(x); null } })
        }
        awaitClose { reg.remove() }
    }.distinctUntilChanged()

    private fun Task<*>.watch() { addOnFailureListener { report(it) } }

    private suspend fun guarded(block: suspend () -> Unit) { try { block() } catch (e: Exception) { rethrowCancel(e); report(e) } }

    private fun rethrowCancel(e: Exception) { if (e is CancellationException) throw e }

    fun report(e: Exception) {
        Log.w(TAG, "operation failed", e)
        val p = when {
            e is com.google.firebase.FirebaseNetworkException || e is TimeoutCancellationException -> Problem.OFFLINE
            e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE -> Problem.OFFLINE
            e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> Problem.DENIED
            else -> Problem.OTHER
        }
        if (p != Problem.OFFLINE) FirebaseCrashlytics.getInstance().recordException(e)
        problems.tryEmit(p)
    }

    private fun readLocalProfile(): Map<String, Any?>? {
        val name = prefs.getString("name", null) ?: return null
        return mapOf("name" to name, "pos" to prefs.getString("pos", "MID"), "pos2" to prefs.getString("pos2", null),
            "foot" to prefs.getString("foot", "R"), "age" to prefs.getInt("age", 0), "number" to prefs.getInt("number", 0),
            "skills" to Skill.entries.associate { it.key to prefs.getInt("s_${it.key}", 5) })
    }
    private fun writeLocalProfile(p: Profile) {
        prefs.edit().apply {
            putString("name", p.name); putString("pos", p.pos.name); putString("pos2", p.pos2?.name); putString("foot", p.foot)
            putInt("age", p.age); putInt("number", p.number); Skill.entries.forEach { putInt("s_${it.key}", p.skills[it]) }
        }.apply()
    }
}
