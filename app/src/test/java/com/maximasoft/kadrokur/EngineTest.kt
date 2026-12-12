package com.maximasoft.kadrokur

import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.random.Random

class EngineTest {
    private fun squad(n: Int, seed: Int = 1): List<Player> {
        val r = Random(seed)
        return List(n) { i ->
            Player("p%02d".format(i), "Oyuncu $i", pos = if (i < 2) Pos.GK else Pos.entries[1 + i % 3], age = r.nextInt(18, 45),
                skills = Skills(Skill.entries.associateWith { r.nextInt(2, 11) }))
        }
    }

    @Test fun everyFormatGivesCompleteDistinctTeams() {
        for (side in 4..11) {
            val p = squad(side * 2, side)
            val t = System.currentTimeMillis()
            val s = Balance.suggest(p, side)
            println("$side v $side: ${System.currentTimeMillis() - t} ms, balance ${s.map { it.report.balance }}")
            assertEquals(3, s.size)
            s.forEach {
                assertEquals(side, it.lineup.a.size); assertEquals(side, it.lineup.b.size)
                assertEquals(p.map { x -> x.id }.toSet(), (it.lineup.a + it.lineup.b).toSet())
                assertEquals(p.size, it.lineup.spots.size)
                it.lineup.spots.values.forEach { (x, y) -> assertTrue("$x,$y", x in 0.03f..0.97f && y in 0f..1f) }
                assertTrue(Formations.fits(it.lineup.formA, side))
            }
            assertEquals(3, s.map { it.lineup.a.toSet() }.distinct().size)
        }
    }

    @Test fun allPresetFormationsFitTheirSize() {
        for (n in 2..12) for (f in Formations.options(n)) assertTrue("$n: $f", Formations.fits(f, n))
    }

    @Test fun keepersAreSplitAndStrengthIsClose() {
        repeat(20) { seed ->
            val best = Balance.suggest(squad(14, seed), 7).first()
            assertEquals(1, best.lineup.a.count { it == "p00" || it == "p01" })
            assertTrue(abs(best.report.a.strength - best.report.b.strength) < 4)
        }
    }

    @Test fun rulesAreRespected() {
        val s = Balance.suggest(squad(14), 7, listOf(Rule("p03", "p04", true), Rule("p05", "p06", false)), 5)
        assertEquals(5, s.size)
        s.forEach {
            assertEquals("p03" in it.lineup.a, "p04" in it.lineup.a)
            assertNotEquals("p05" in it.lineup.a, "p06" in it.lineup.a)
        }
    }

    @Test fun oddAndTinySquads() {
        val s = Balance.suggest(squad(13), 7)
        assertEquals(7, s[0].lineup.a.size); assertEquals(6, s[0].lineup.b.size)
        assertEquals(1, Balance.suggest(squad(2), 1).size)
        assertTrue(Balance.suggest(squad(1)).isEmpty())
    }

    @Test fun statisticsShiftStrengthGradually() {
        val p = Player("x", skills = Skills(Skill.entries.associateWith { 5 }))
        val star = Stats(games = 30, wins = 25, goals = 40, rating = 9.0, rated = 30, form = "WWWWW")
        assertTrue(Balance.strength(p.copy(stats = star)) > Balance.strength(p) + 10)
        val once = Stats(games = 1, wins = 1, goals = 3, form = "W")
        assertTrue(Balance.strength(p.copy(stats = once)) - Balance.strength(p) < 4)
    }

    @Test fun totalsFormAndMvp() {
        fun m(t: Long, a: Int, b: Int, g: Map<String, Int>) = Match("M$t", startAt = t, status = MStatus.FINISHED,
            lineup = Lineup(listOf("x"), listOf("y")), result = MatchResult(a, b, g, ratings = mapOf("x" to 8.0), mvp = "x"))
        val s = StatsEngine.totals(listOf(m(2, 1, 1, emptyMap()), m(1, 3, 0, mapOf("x" to 2)), m(3, 0, 1, mapOf("y" to 1))))
        assertEquals("WDL", s["x"]!!.form); assertEquals("LDW", s["y"]!!.form)
        assertEquals(2, s["x"]!!.goals); assertEquals(4, s["x"]!!.points)
        assertEquals(8.0, s["x"]!!.rating, .001); assertEquals(3, s["x"]!!.mvps)
        val r = StatsEngine.merge(MatchResult(), listOf(mapOf("x" to 8, "y" to 6), mapOf("x" to 9)), listOf("x", "y"))
        assertEquals(8.5, r.ratings["x"]!!, .001); assertEquals("x", r.mvp)
    }

    @Test fun weeklyKickoffKeepsLocalHourOverDst() {
        val z = ZoneId.of("Europe/Berlin")
        val start = LocalDateTime.of(2026, 3, 26, 21, 0).atZone(z).toInstant().toEpochMilli() // Thursday before DST
        val next = StatsEngine.nextKickoff(4, 21 * 60, start, z)
        assertEquals(LocalDateTime.of(2026, 4, 2, 21, 0), Instant.ofEpochMilli(next).atZone(z).toLocalDateTime())
        val sameDay = LocalDateTime.of(2026, 3, 26, 9, 0).atZone(z).toInstant().toEpochMilli()
        assertEquals(start, StatsEngine.nextKickoff(4, 21 * 60, sameDay, z))
    }

    @Test fun waitingListFollowsAnswerOrder() {
        val m = Match("A", sizeA = 1, sizeB = 1)
        val l = listOf(Player("c", respondedAt = 3), Player("a", respondedAt = 1), Player("b", respondedAt = 2),
            Player("d", respondedAt = 0, approved = false))
        val r = Roster.of(m, l)
        assertEquals(listOf("a", "b"), r.playing.map { it.id })
        assertEquals(listOf("c"), r.waiting.map { it.id })
        assertEquals(1, r.pending.size)
    }

    @Test fun mapsRoundTrip() {
        val l = Balance.suggest(squad(10), 5).first().lineup
        assertEquals(l, Lineup.from(l.toMap()))
        val m = Match("Q", startAt = 5, sizeA = 8, sizeB = 8, settings = MatchSettings(proposals = "off", subs = 3), lineup = l,
            result = MatchResult(2, 1, mapOf("p01" to 2)))
        assertEquals(m, Match.from("Q", m.toMap()))
        val p = squad(1)[0]
        assertEquals(p, Player.from(p.id, p.toMap()))
        val g = Group("G", "Perşembe", weekly = true, nextMatch = "Q")
        assertEquals(g, Group.from("G", g.toMap()))
    }
}
