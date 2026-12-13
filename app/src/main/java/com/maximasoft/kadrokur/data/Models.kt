package com.maximasoft.kadrokur.data

/** Playing positions. Order also drives the line-up from goal to attack. */
enum class Pos { GK, DEF, MID, FWD;
    companion object { fun of(v: Any?): Pos = entries.firstOrNull { it.name == v } ?: MID }
}

enum class Skill { SPEED, TECH, SHOT, DEFENCE, STAMINA, KEEPER;
    val key: String get() = name.lowercase(java.util.Locale.ROOT)
}

object Rsvp { const val IN = "in"; const val MAYBE = "maybe"; const val OUT = "out" }
object Pay { const val NONE = "none"; const val PENDING = "pending"; const val PAID = "paid" }
object MStatus { const val OPEN = "open"; const val FINISHED = "finished"; const val CANCELLED = "cancelled" }

private fun strings(x: Any?) = (x as? List<*>)?.filterIsInstance<String>() ?: emptyList()

data class Skills(val v: Map<Skill, Int> = emptyMap()) {
    operator fun get(s: Skill): Int = v[s] ?: 5
    fun with(s: Skill, value: Int) = Skills(v + (s to value.coerceIn(1, 10)))
    fun toMap(): Map<String, Any> = Skill.entries.associate { it.key to this[it] }
    companion object {
        fun from(m: Any?): Skills {
            val map = m as? Map<*, *> ?: return Skills()
            return Skills(Skill.entries.mapNotNull { s ->
                (map[s.key] as? Number)?.let { s to it.toInt().coerceIn(1, 10) }
            }.toMap())
        }
    }
}

/** Running totals for one player, used by the statistics screens and by the balance engine. */
data class Stats(
    val games: Int = 0, val wins: Int = 0, val draws: Int = 0, val losses: Int = 0,
    val goals: Int = 0, val assists: Int = 0, val mvps: Int = 0,
    val rating: Double = 0.0, val rated: Int = 0,
    /** Oldest to newest, at most 5 letters of W, D, L */
    val form: String = ""
) {
    val winRate: Double get() = if (games == 0) 0.0 else wins.toDouble() / games
    val points: Int get() = wins * 3 + draws
    fun toMap(): Map<String, Any> = mapOf(
        "games" to games, "wins" to wins, "draws" to draws, "losses" to losses, "goals" to goals,
        "assists" to assists, "mvps" to mvps, "rating" to rating, "rated" to rated, "form" to form
    )
    companion object {
        fun from(m: Any?): Stats {
            val x = m as? Map<*, *> ?: return Stats()
            fun i(k: String) = (x[k] as? Number)?.toInt() ?: 0
            return Stats(i("games"), i("wins"), i("draws"), i("losses"), i("goals"), i("assists"), i("mvps"),
                (x["rating"] as? Number)?.toDouble() ?: 0.0, i("rated"), x["form"] as? String ?: "")
        }
    }
}

data class Profile(
    val name: String = "", val pos: Pos = Pos.MID, val pos2: Pos? = null, val foot: String = "R",
    val age: Int = 0, val number: Int = 0, val skills: Skills = Skills()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name, "pos" to pos.name, "pos2" to pos2?.name, "foot" to foot, "age" to age,
        "number" to number, "skills" to skills.toMap()
    )
    companion object {
        fun from(m: Map<String, Any?>?): Profile? {
            m ?: return null
            return Profile(
                m["name"] as? String ?: "", Pos.of(m["pos"]), (m["pos2"] as? String)?.let { Pos.of(it) },
                m["foot"] as? String ?: "R", (m["age"] as? Number)?.toInt() ?: 0,
                (m["number"] as? Number)?.toInt() ?: 0, Skills.from(m["skills"])
            )
        }
    }
}

/** A person in a match or in a team roster. */
data class Player(
    val id: String, val name: String = "", val uid: String? = null,
    val status: String = Rsvp.IN, val source: String = "app", val approved: Boolean = true,
    val pos: Pos = Pos.MID, val pos2: Pos? = null, val foot: String = "R", val age: Int = 0, val number: Int = 0,
    val skills: Skills = Skills(), val stats: Stats = Stats(),
    val respondedAt: Long = 0L, val regular: Boolean = false,
    /** Last time the person answered, drives the organizer's notifications; [respondedAt] is the place in the queue. */
    val changedAt: Long = 0L
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name, "uid" to uid, "status" to status, "source" to source, "approved" to approved,
        "pos" to pos.name, "pos2" to pos2?.name, "foot" to foot, "age" to age, "number" to number,
        "skills" to skills.toMap(), "stats" to stats.toMap(), "respondedAt" to respondedAt, "regular" to regular, "changedAt" to changedAt
    )
    companion object {
        fun from(id: String, m: Map<String, Any?>) = Player(
            id, m["name"] as? String ?: "?", m["uid"] as? String, m["status"] as? String ?: Rsvp.IN,
            m["source"] as? String ?: "app", m["approved"] as? Boolean ?: true, Pos.of(m["pos"]),
            (m["pos2"] as? String)?.let { Pos.of(it) }, m["foot"] as? String ?: "R",
            (m["age"] as? Number)?.toInt() ?: 0, (m["number"] as? Number)?.toInt() ?: 0,
            Skills.from(m["skills"]), Stats.from(m["stats"]),
            (m["respondedAt"] as? Number)?.toLong() ?: 0L, m["regular"] as? Boolean ?: false, (m["changedAt"] as? Number)?.toLong() ?: 0L
        )
    }
}

/** Organizer's customisable rules of a match or a weekly subscription. */
data class MatchSettings(
    val proposals: String = "all",          // all | selected | off
    val voting: Boolean = true,
    val payTracking: Boolean = true,
    val payVisible: String = "all",         // all | admins
    val webApproval: Boolean = false,
    val ratings: Boolean = true,
    val deadlineHours: Int = 0,             // 0 = until kick-off
    val subs: Int = 2,                      // size of the waiting list, 0 = closed
    val nameA: String = "", val nameB: String = "",
    val colorA: Long = 0xFFE53935, val colorB: Long = 0xFF1E88E5
) {
    fun toMap(): Map<String, Any> = mapOf(
        "proposals" to proposals, "voting" to voting, "payTracking" to payTracking, "payVisible" to payVisible,
        "webApproval" to webApproval, "ratings" to ratings, "deadlineHours" to deadlineHours, "subs" to subs,
        "nameA" to nameA, "nameB" to nameB, "colorA" to colorA, "colorB" to colorB
    )
    companion object {
        fun from(x: Any?): MatchSettings {
            val m = x as? Map<*, *> ?: return MatchSettings()
            val d = MatchSettings()
            return MatchSettings(
                m["proposals"] as? String ?: d.proposals, m["voting"] as? Boolean ?: d.voting,
                m["payTracking"] as? Boolean ?: d.payTracking, m["payVisible"] as? String ?: d.payVisible,
                m["webApproval"] as? Boolean ?: d.webApproval, m["ratings"] as? Boolean ?: d.ratings,
                (m["deadlineHours"] as? Number)?.toInt() ?: d.deadlineHours, (m["subs"] as? Number)?.toInt() ?: d.subs,
                m["nameA"] as? String ?: "", m["nameB"] as? String ?: "",
                (m["colorA"] as? Number)?.toLong() ?: d.colorA, (m["colorB"] as? Number)?.toLong() ?: d.colorB
            )
        }
    }
}

/** Two sides plus the spot of every player on his own half. x: 0..1 left-right, y: 0 own goal .. 1 halfway line. */
data class Lineup(
    val a: List<String> = emptyList(), val b: List<String> = emptyList(),
    val spots: Map<String, Pair<Float, Float>> = emptyMap(),
    val formA: String = "", val formB: String = "",
    val balance: Int = 0, val by: String = ""
) {
    val isEmpty: Boolean get() = a.isEmpty() && b.isEmpty()
    fun toMap(): Map<String, Any> = mapOf(
        "a" to a, "b" to b, "formA" to formA, "formB" to formB, "balance" to balance, "by" to by,
        "spots" to spots.mapValues { listOf(it.value.first.toDouble(), it.value.second.toDouble()) }
    )
    companion object {
        fun from(x: Any?): Lineup {
            val m = x as? Map<*, *> ?: return Lineup()
            val spots = (m["spots"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                val l = (v as? List<*>)?.mapNotNull { (it as? Number)?.toFloat() }
                if (k is String && l != null && l.size == 2) k to (l[0] to l[1]) else null
            }?.toMap() ?: emptyMap()
            return Lineup(strings(m["a"]), strings(m["b"]), spots, m["formA"] as? String ?: "", m["formB"] as? String ?: "",
                (m["balance"] as? Number)?.toInt() ?: 0, m["by"] as? String ?: "")
        }
    }
}

data class MatchResult(
    val scoreA: Int = 0, val scoreB: Int = 0,
    val goals: Map<String, Int> = emptyMap(), val assists: Map<String, Int> = emptyMap(),
    val ratings: Map<String, Double> = emptyMap(), val mvp: String? = null
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "scoreA" to scoreA, "scoreB" to scoreB, "goals" to goals, "assists" to assists, "ratings" to ratings, "mvp" to mvp
    )
    companion object {
        fun from(x: Any?): MatchResult? {
            val m = x as? Map<*, *> ?: return null
            fun ints(k: String) = (m[k] as? Map<*, *>)?.mapNotNull { (a, b) ->
                if (a is String && b is Number) a to b.toInt() else null }?.toMap() ?: emptyMap()
            val r = (m["ratings"] as? Map<*, *>)?.mapNotNull { (a, b) ->
                if (a is String && b is Number) a to b.toDouble() else null }?.toMap() ?: emptyMap()
            return MatchResult((m["scoreA"] as? Number)?.toInt() ?: 0, (m["scoreB"] as? Number)?.toInt() ?: 0,
                ints("goals"), ints("assists"), r, m["mvp"] as? String)
        }
    }
}

data class Match(
    val code: String, val title: String = "", val organizerId: String = "", val organizerName: String = "",
    val adminIds: List<String> = emptyList(), val memberIds: List<String> = emptyList(),
    val proposerIds: List<String> = emptyList(),
    val groupId: String? = null, val venue: String = "", val mapsUrl: String = "",
    val startAt: Long = 0L, val durationMin: Int = 60, val sizeA: Int = 7, val sizeB: Int = 7,
    val price: Int = 0, val monthlyFee: Boolean = false, val currency: String = "₺", val note: String = "",
    val status: String = MStatus.OPEN, val settings: MatchSettings = MatchSettings(),
    val lineup: Lineup = Lineup(), val result: MatchResult? = null, val blockedIds: List<String> = emptyList()
) {
    val capacity: Int get() = sizeA + sizeB
    val format: String get() = "${sizeA}v${sizeB}"
    val endAt: Long get() = startAt + durationMin * 60_000L
    fun isAdmin(uid: String?) = uid != null && uid in adminIds
    fun deadline(): Long = startAt - settings.deadlineHours * 3_600_000L
    fun toMap(): Map<String, Any?> = mapOf(
        "title" to title, "organizerId" to organizerId, "organizerName" to organizerName, "adminIds" to adminIds,
        "memberIds" to memberIds, "proposerIds" to proposerIds, "groupId" to groupId, "venue" to venue,
        "mapsUrl" to mapsUrl, "startAt" to startAt, "durationMin" to durationMin, "sizeA" to sizeA, "sizeB" to sizeB,
        "price" to price, "monthlyFee" to monthlyFee, "currency" to currency, "note" to note, "status" to status,
        "settings" to settings.toMap(), "lineup" to lineup.toMap(), "result" to result?.toMap(), "blockedIds" to blockedIds
    )
    companion object {
        fun from(code: String, m: Map<String, Any?>) = Match(
            code, m["title"] as? String ?: "", m["organizerId"] as? String ?: "", m["organizerName"] as? String ?: "",
            strings(m["adminIds"]), strings(m["memberIds"]), strings(m["proposerIds"]), m["groupId"] as? String,
            m["venue"] as? String ?: "", m["mapsUrl"] as? String ?: "", (m["startAt"] as? Number)?.toLong() ?: 0L,
            (m["durationMin"] as? Number)?.toInt() ?: 60, (m["sizeA"] as? Number)?.toInt() ?: 7,
            (m["sizeB"] as? Number)?.toInt() ?: 7, (m["price"] as? Number)?.toInt() ?: 0,
            m["monthlyFee"] as? Boolean ?: false, m["currency"] as? String ?: "₺", m["note"] as? String ?: "",
            m["status"] as? String ?: MStatus.OPEN, MatchSettings.from(m["settings"]), Lineup.from(m["lineup"]),
            MatchResult.from(m["result"]), strings(m["blockedIds"])
        )
    }
}

/** A regular crew. With [weekly] on, the next match is opened automatically for the same pitch and hour. */
data class Group(
    val id: String, val name: String = "", val ownerId: String = "", val ownerName: String = "",
    val adminIds: List<String> = emptyList(), val memberIds: List<String> = emptyList(),
    val weekly: Boolean = false, val weekday: Int = 4 /* ISO, 1 = Monday */, val minuteOfDay: Int = 21 * 60,
    val endDate: Long = 0L, val venue: String = "", val mapsUrl: String = "", val durationMin: Int = 60,
    val sizeA: Int = 7, val sizeB: Int = 7, val price: Int = 0, val monthlyFee: Boolean = false,
    val currency: String = "₺", val note: String = "", val settings: MatchSettings = MatchSettings(),
    val nextMatch: String? = null, val nextMatchAt: Long = 0L, val blockedIds: List<String> = emptyList()
) {
    fun isAdmin(uid: String?) = uid != null && uid in adminIds
    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name, "ownerId" to ownerId, "ownerName" to ownerName, "adminIds" to adminIds, "memberIds" to memberIds,
        "weekly" to weekly, "weekday" to weekday, "minuteOfDay" to minuteOfDay, "endDate" to endDate, "venue" to venue,
        "mapsUrl" to mapsUrl, "durationMin" to durationMin, "sizeA" to sizeA, "sizeB" to sizeB, "price" to price,
        "monthlyFee" to monthlyFee, "currency" to currency, "note" to note, "settings" to settings.toMap(),
        "nextMatch" to nextMatch, "nextMatchAt" to nextMatchAt, "blockedIds" to blockedIds
    )
    companion object {
        fun from(id: String, m: Map<String, Any?>): Group {
            fun i(k: String, d: Int) = (m[k] as? Number)?.toInt() ?: d
            return Group(
                id, m["name"] as? String ?: "", m["ownerId"] as? String ?: "", m["ownerName"] as? String ?: "",
                strings(m["adminIds"]), strings(m["memberIds"]), m["weekly"] as? Boolean ?: false, i("weekday", 4),
                i("minuteOfDay", 1260), (m["endDate"] as? Number)?.toLong() ?: 0L, m["venue"] as? String ?: "",
                m["mapsUrl"] as? String ?: "", i("durationMin", 60), i("sizeA", 7), i("sizeB", 7), i("price", 0),
                m["monthlyFee"] as? Boolean ?: false, m["currency"] as? String ?: "₺", m["note"] as? String ?: "",
                MatchSettings.from(m["settings"]), m["nextMatch"] as? String, (m["nextMatchAt"] as? Number)?.toLong() ?: 0L, strings(m["blockedIds"])
            )
        }
    }
}

data class Payment(val id: String, val status: String = Pay.NONE, val method: String = "", val updatedAt: Long = 0L) {
    companion object {
        fun from(id: String, m: Map<String, Any?>) = Payment(id, m["status"] as? String ?: Pay.NONE,
            m["method"] as? String ?: "", (m["updatedAt"] as? Number)?.toLong() ?: 0L)
    }
}

data class Proposal(val uid: String, val name: String, val lineup: Lineup)

/** Confirmed players first (by answer time), the rest wait in line. */
data class Roster(val playing: List<Player>, val waiting: List<Player>, val maybe: List<Player>,
                  val out: List<Player>, val pending: List<Player>) {
    companion object {
        fun of(match: Match, players: List<Player>): Roster {
            val ok = players.filter { it.approved }
            val going = ok.filter { it.status == Rsvp.IN }.sortedWith(compareBy({ it.respondedAt }, { it.name }))
            return Roster(going.take(match.capacity), going.drop(match.capacity),
                ok.filter { it.status == Rsvp.MAYBE }.sortedBy { it.name },
                ok.filter { it.status == Rsvp.OUT }.sortedBy { it.name },
                players.filter { !it.approved }.sortedBy { it.respondedAt })
        }
    }
}
