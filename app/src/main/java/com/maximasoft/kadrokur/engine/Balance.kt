package com.maximasoft.kadrokur.engine

import com.maximasoft.kadrokur.data.*
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/** "Keep these two together" / "keep these two apart". */
data class Rule(val p1: String, val p2: String, val together: Boolean)

data class TeamReport(
    val strength: Double, val speed: Double, val stamina: Double, val defence: Double, val attack: Double,
    val keeper: Double, val age: Double, val positions: Map<Pos, Int>
)

data class BalanceReport(val balance: Int, val winA: Int, val a: TeamReport, val b: TeamReport) {
    val winB: Int get() = 100 - winA
}

data class Suggestion(val lineup: Lineup, val report: BalanceReport)

/**
 * Builds even teams. Every possible split is scored (22 players = 352,716 splits), so the first suggestion is
 * the best one for the cost function below and not a lucky draft.
 */
object Balance {

    /** Overall 0..100. Declared skills dominate at first, match statistics take over as games are played. */
    fun strength(p: Player, pos: Pos = p.pos): Double {
        val s = p.skills
        val w = when (pos) {
            Pos.GK -> mapOf(Skill.KEEPER to 6.0, Skill.DEFENCE to 1.5, Skill.TECH to 1.0, Skill.STAMINA to .5, Skill.SPEED to .5, Skill.SHOT to .5)
            Pos.DEF -> mapOf(Skill.DEFENCE to 4.0, Skill.STAMINA to 2.0, Skill.SPEED to 2.0, Skill.TECH to 1.5, Skill.SHOT to .5)
            Pos.MID -> mapOf(Skill.TECH to 3.5, Skill.STAMINA to 2.5, Skill.SPEED to 1.5, Skill.DEFENCE to 1.25, Skill.SHOT to 1.25)
            Pos.FWD -> mapOf(Skill.SHOT to 4.0, Skill.SPEED to 2.5, Skill.TECH to 2.5, Skill.STAMINA to 1.0)
        }
        val declared = w.entries.sumOf { s[it.key] * it.value } / w.values.sum() * 10
        val st = p.stats
        if (st.games == 0) return declared
        val perGame = (st.goals + st.assists * .7) / st.games
        var sum = 40 + 30 * st.winRate + 15.0 * (st.draws.toDouble() / st.games)
        var weight = 1.0
        if (st.rated > 0) { sum += st.rating * 10 * 2.5; weight += 2.5 }
        if (pos != Pos.GK) { sum += (45 + perGame * 22).coerceAtMost(100.0) * .8; weight += .8 }
        val form = st.form.sumOf { when (it) { 'W' -> 1.0; 'D' -> .5; else -> 0.0 } } / max(1, st.form.length)
        sum += (40 + 35 * form) * .5; weight += .5
        val trust = st.games / (st.games + 8.0) * .7
        return declared * (1 - trust) + (sum / weight) * trust
    }

    private fun keeping(p: Player): Double =
        if (p.pos == Pos.GK) 4.0 + p.skills[Skill.KEEPER] else p.skills[Skill.KEEPER] * (if (p.pos2 == Pos.GK) .9 else .55)

    /**
     * @param sizeA players on side A; side B gets the rest
     * @param count how many different suggestions to return
     */
    fun suggest(players: List<Player>, sizeA: Int = (players.size + 1) / 2, rules: List<Rule> = emptyList(),
                count: Int = 3, formA: String? = null, formB: String? = null): List<Suggestion> {
        val n = players.size
        if (n < 2 || n > 24) return emptyList()
        val k = sizeA.coerceIn(1, n - 1)
        val ps = players.sortedBy { it.id }
        val idx = ps.withIndex().associate { it.value.id to it.index }
        val together = rules.filter { it.together }.mapNotNull { pair(idx, it) }.toTypedArray()
        val apart = rules.filter { !it.together }.mapNotNull { pair(idx, it) }.toTypedArray()

        val str = DoubleArray(n) { strength(ps[it]) }
        val speed = DoubleArray(n) { ps[it].skills[Skill.SPEED].toDouble() }
        val stam = DoubleArray(n) { ps[it].skills[Skill.STAMINA].toDouble() }
        val keep = DoubleArray(n) { keeping(ps[it]) }
        val age = DoubleArray(n) { if (ps[it].age > 0) ps[it].age.toDouble() else 30.0 }
        val pos = IntArray(n) { ps[it].pos.ordinal }
        val full = (1 shl n) - 1
        val equal = k * 2 == n
        val pool = max(60, count * 40)
        val bestMask = IntArray(pool)
        val bestCost = DoubleArray(pool) { Double.MAX_VALUE }
        var filled = 0

        var mask = (1 shl k) - 1
        while (mask and full.inv() == 0) {
            // equal sides: mirrored splits are the same match, keep only those with player 0 in A
            if (!equal || mask and 1 == 1) {
                val c = cost(mask, n, k, str, speed, stam, keep, age, pos, together, apart)
                if (filled < pool || c < bestCost[filled - 1]) {
                    var i = if (filled < pool) filled++ else filled - 1
                    while (i > 0 && bestCost[i - 1] > c) { bestCost[i] = bestCost[i - 1]; bestMask[i] = bestMask[i - 1]; i-- }
                    bestCost[i] = c; bestMask[i] = mask
                }
            }
            // next subset with the same number of bits (Gosper's hack)
            val low = mask and -mask
            val r = mask + low
            if (r <= 0) break
            mask = (((r xor mask) ushr 2) / low) or r
        }

        // Prefer suggestions which really differ: at least two players changed sides.
        val chosen = ArrayList<Int>()
        for (minDiff in intArrayOf(2, 1)) {
            for (i in 0 until filled) {
                if (chosen.size >= count) break
                val m = bestMask[i]
                val far = chosen.all { c ->
                    val d = Integer.bitCount(m and c.inv())
                    (if (equal) minOf(d, k - d) else d) >= minDiff
                }
                if (far) chosen += m
            }
        }
        return chosen.map { m ->
            val a = ps.filterIndexed { i, _ -> m shr i and 1 == 1 }
            val b = ps.filterIndexed { i, _ -> m shr i and 1 == 0 }
            build(a, b, formA, formB)
        }
    }

    /** Line-up and report for two given squads, e.g. after a player was swapped by hand. */
    fun build(a: List<Player>, b: List<Player>, formA: String? = null, formB: String? = null): Suggestion {
        val fa = formA?.takeIf { Formations.fits(it, a.size) } ?: Formations.bestFor(a)
        val fb = formB?.takeIf { Formations.fits(it, b.size) } ?: Formations.bestFor(b)
        val rep = report(a, b)
        return Suggestion(Lineup(a.map { it.id }, b.map { it.id }, Formations.place(a, fa) + Formations.place(b, fb), fa, fb, rep.balance), rep)
    }

    private fun pair(idx: Map<String, Int>, r: Rule): IntArray? {
        val i = idx[r.p1] ?: return null
        val j = idx[r.p2] ?: return null
        return if (i == j) null else intArrayOf(i, j)
    }

    private fun cost(mask: Int, n: Int, k: Int, str: DoubleArray, speed: DoubleArray, stam: DoubleArray, keep: DoubleArray,
                     age: DoubleArray, pos: IntArray, together: Array<IntArray>, apart: Array<IntArray>): Double {
        var sa = 0.0; var sb = 0.0; var va = 0.0; var vb = 0.0; var ta = 0.0; var tb = 0.0
        var ka = 0.0; var kb = 0.0; var ga = 0.0; var gb = 0.0
        var gkA = 0; var gkB = 0; var dA = 0; var dB = 0; var mA = 0; var mB = 0; var fA = 0; var fB = 0
        for (i in 0 until n) {
            if (mask shr i and 1 == 1) {
                sa += str[i]; va += speed[i]; ta += stam[i]; ga += age[i]; if (keep[i] > ka) ka = keep[i]
                when (pos[i]) { 0 -> gkA++; 1 -> dA++; 2 -> mA++; else -> fA++ }
            } else {
                sb += str[i]; vb += speed[i]; tb += stam[i]; gb += age[i]; if (keep[i] > kb) kb = keep[i]
                when (pos[i]) { 0 -> gkB++; 1 -> dB++; 2 -> mB++; else -> fB++ }
            }
        }
        val na = k.toDouble(); val nb = (n - k).toDouble()
        var c = abs(sa / na - sb / nb) * 4.0
        c += abs(va / na - vb / nb) * 1.6
        c += abs(ta / na - tb / nb) * 1.6
        c += abs(ga / na - gb / nb) * .25
        c += abs(ka - kb) * .9
        c += spread(gkA, gkB) * 9.0
        c += spread(dA, dB) * 2.4 + spread(mA, mB) * 1.8 + spread(fA, fB) * 2.4
        for (r in together) if ((mask shr r[0] and 1) != (mask shr r[1] and 1)) c += 1000.0
        for (r in apart) if ((mask shr r[0] and 1) == (mask shr r[1] and 1)) c += 1000.0
        return c
    }

    /** A one-player difference is unavoidable with an odd count, so it is free. */
    private fun spread(x: Int, y: Int): Int = max(0, abs(x - y) - (x + y) % 2)

    fun report(a: List<Player>, b: List<Player>): BalanceReport {
        val ra = team(a); val rb = team(b)
        if (a.isEmpty() || b.isEmpty()) return BalanceReport(0, 50, ra, rb)
        var penalty = abs(ra.strength - rb.strength) * 3.2
        penalty += abs(ra.speed - rb.speed) * 1.6 + abs(ra.stamina - rb.stamina) * 1.6
        penalty += abs(ra.keeper - rb.keeper) * 1.1
        penalty += Pos.entries.sumOf { spread(ra.positions[it] ?: 0, rb.positions[it] ?: 0) } * 1.4
        penalty += abs(a.size - b.size) * 4.0
        val diff = (ra.strength - rb.strength) + (ra.keeper - rb.keeper) * .8 + (a.size - b.size) * 5.0
        val win = 100 / (1 + exp(-diff / 9.0))
        return BalanceReport((100 - penalty).roundToInt().coerceIn(1, 100), win.roundToInt().coerceIn(3, 97), ra, rb)
    }

    private fun team(t: List<Player>): TeamReport {
        if (t.isEmpty()) return TeamReport(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, emptyMap())
        val known = t.filter { it.age > 0 }
        return TeamReport(
            t.map { strength(it) }.average(), t.map { it.skills[Skill.SPEED] }.average(), t.map { it.skills[Skill.STAMINA] }.average(),
            t.map { it.skills[Skill.DEFENCE] }.average(), t.map { (it.skills[Skill.SHOT] + it.skills[Skill.TECH]) / 2.0 }.average(),
            t.maxOf { keeping(it) } / 1.4, if (known.isEmpty()) 0.0 else known.map { it.age }.average(),
            t.groupingBy { it.pos }.eachCount()
        )
    }
}
