package com.maximasoft.kadrokur.engine

import com.maximasoft.kadrokur.data.*
import java.time.Instant
import java.time.ZoneId

object StatsEngine {
    private fun counted(matches: List<Match>) =
        matches.filter { it.status == MStatus.FINISHED && it.result != null }.sortedBy { it.startAt }

    /** Totals per player id, always recomputed from the matches so corrections never double count. */
    /** [alias] maps account ids to roster ids for people who joined some matches on their own. */
    fun totals(matches: List<Match>, alias: Map<String, String> = emptyMap()): Map<String, Stats> {
        val acc = HashMap<String, Stats>()
        counted(matches).map { rename(it, alias) }.forEach { m ->
            (m.lineup.a + m.lineup.b).distinct().forEach { id -> acc[id] = add(acc[id] ?: Stats(), m, id) }
        }
        return acc
    }

    private fun rename(m: Match, alias: Map<String, String>): Match {
        val r = m.result
        if (r == null || (m.lineup.a + m.lineup.b).none { it in alias }) return m
        fun k(id: String) = alias[id] ?: id
        return m.copy(lineup = m.lineup.copy(a = m.lineup.a.map(::k), b = m.lineup.b.map(::k)),
            result = r.copy(goals = r.goals.mapKeys { k(it.key) }, assists = r.assists.mapKeys { k(it.key) },
                ratings = r.ratings.mapKeys { k(it.key) }, mvp = r.mvp?.let(::k)))
    }

    /** One person's totals; [idOf] returns that person's player id in a match, as it can differ between matches. */
    fun personal(matches: List<Match>, idOf: (Match) -> String?): Stats = counted(matches).fold(Stats()) { s, m ->
        val id = idOf(m)
        if (id != null && (id in m.lineup.a || id in m.lineup.b)) add(s, m, id) else s
    }

    private fun add(s: Stats, m: Match, id: String): Stats {
        val r = m.result ?: return s
        val diff = if (id in m.lineup.a) r.scoreA - r.scoreB else r.scoreB - r.scoreA
        val rate = r.ratings[id]
        return s.copy(
            games = s.games + 1, wins = s.wins + (if (diff > 0) 1 else 0), draws = s.draws + (if (diff == 0) 1 else 0),
            losses = s.losses + (if (diff < 0) 1 else 0), goals = s.goals + (r.goals[id] ?: 0),
            assists = s.assists + (r.assists[id] ?: 0), mvps = s.mvps + (if (r.mvp == id) 1 else 0),
            rating = if (rate == null) s.rating else (s.rating * s.rated + rate) / (s.rated + 1),
            rated = s.rated + (if (rate == null) 0 else 1),
            form = (s.form + (if (diff > 0) 'W' else if (diff == 0) 'D' else 'L')).takeLast(5)
        )
    }

    /** Average score per player and the most voted man of the match (ties: higher average wins). */
    fun merge(result: MatchResult, scores: List<Map<String, Int>>, mvpVotes: List<String>): MatchResult {
        val avg = scores.flatMap { it.entries }.groupBy({ it.key }, { it.value })
            .mapValues { (_, v) -> Math.round(v.average() * 10) / 10.0 }
        val votes = mvpVotes.groupingBy { it }.eachCount()
        val mvp = votes.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }
            .thenByDescending { avg[it.key] ?: 0.0 }.thenBy { it.key }).firstOrNull()?.key
        return result.copy(ratings = avg, mvp = mvp ?: result.mvp)
    }

    /** First kick-off strictly after [after] on the subscription's weekday and hour, in local time (DST safe). */
    fun nextKickoff(weekday: Int, minuteOfDay: Int, after: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        var d = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        repeat(9) {
            if (d.dayOfWeek.value == weekday) {
                val t = d.atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(zone).toInstant().toEpochMilli()
                if (t > after) return t
            }
            d = d.plusDays(1)
        }
        return after + 7 * 86_400_000L
    }

    /** Monthly subscriptions: a payment made earlier in the same month still counts. */
    fun sameMonth(a: Long, b: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val x = Instant.ofEpochMilli(a).atZone(zone); val y = Instant.ofEpochMilli(b).atZone(zone)
        return x.year == y.year && x.month == y.month
    }
}
