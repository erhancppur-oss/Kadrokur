package com.maximasoft.kadrokur.engine

import com.maximasoft.kadrokur.data.Player
import com.maximasoft.kadrokur.data.Pos
import com.maximasoft.kadrokur.data.Skill
import kotlin.math.abs

/** Formation strings list the outfield lines from defence to attack; the goalkeeper is implied. */
object Formations {
    private val presets: Map<Int, List<String>> = mapOf(
        4 to listOf("1-1-1", "2-1", "1-2"),
        5 to listOf("2-2", "1-2-1", "2-1-1", "3-1"),
        6 to listOf("2-2-1", "2-1-2", "3-1-1", "1-3-1"),
        7 to listOf("2-3-1", "3-2-1", "2-2-2", "3-1-2"),
        8 to listOf("3-3-1", "3-2-2", "2-4-1", "2-3-2"),
        9 to listOf("3-3-2", "3-4-1", "4-3-1", "3-2-3"),
        10 to listOf("4-3-2", "3-4-2", "4-4-1", "3-3-3"),
        11 to listOf("4-4-2", "4-3-3", "4-2-3-1", "3-5-2")
    )

    fun options(size: Int): List<String> = presets[size] ?: listOf(generic(size))
    fun lines(f: String): List<Int> = f.split('-').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
    fun fits(f: String, size: Int): Boolean = lines(f).sum() == size - 1

    private fun generic(size: Int): String {
        val out = size - 1
        return when {
            out <= 0 -> ""
            out <= 2 -> "$out"
            else -> { val d = out / 3 + (if (out % 3 == 2) 1 else 0); val f = out / 3; "$d-${out - d - f}-$f" }
        }
    }

    /** Picks the preset which suits the natural positions of the squad best. */
    fun bestFor(t: List<Player>): String {
        val want = listOf(Pos.DEF, Pos.MID, Pos.FWD).map { p -> t.count { it.pos == p } }
        return options(t.size).minByOrNull { f ->
            val l = lines(f)
            if (l.size < 2) 0 else {
                val mid = l.drop(1).dropLast(1).sum()
                abs(l.first() - want[0]) + abs(mid - want[1]) + abs(l.last() - want[2])
            }
        } ?: generic(t.size)
    }

    /** Spots for one side: goalkeeper first, then each line filled with the players who fit it best. */
    fun place(t: List<Player>, f: String): Map<String, Pair<Float, Float>> {
        if (t.isEmpty()) return emptyMap()
        val left = t.toMutableList()
        val res = LinkedHashMap<String, Pair<Float, Float>>()
        val gk = left.maxWith(compareBy({ if (it.pos == Pos.GK) 2 else if (it.pos2 == Pos.GK) 1 else 0 },
            { it.skills[Skill.KEEPER] }, { -Balance.strength(it) }))
        left.remove(gk); res[gk.id] = 0.5f to 0f
        val lines = if (fits(f, t.size)) lines(f) else lines(generic(t.size))
        val groups = arrayOfNulls<List<Player>>(lines.size)
        // defence and attack choose first, midfield takes the rest
        val order = lines.indices.sortedBy { if (it == 0) 0 else if (it == lines.lastIndex) 1 else 2 }
        for (li in order) {
            val target = when {
                lines.size == 1 -> Pos.MID
                li == 0 -> Pos.DEF
                li == lines.lastIndex -> Pos.FWD
                else -> Pos.MID
            }
            val pick = left.sortedWith(compareByDescending<Player> { fit(it, target) }
                .thenByDescending { Balance.strength(it, target) }).take(lines[li])
            left.removeAll(pick.toSet()); groups[li] = pick
        }
        val top = 0.96f; val bottom = (1f / lines.size).coerceIn(0.28f, 0.45f)
        groups.forEachIndexed { li, g ->
            val y = if (lines.size == 1) 0.55f else bottom + (top - bottom) * li / (lines.size - 1)
            // left-footers go to the left side
            val line = (g ?: emptyList()).sortedBy { if (it.foot == "L") 0 else if (it.foot == "B") 1 else 2 }
            line.forEachIndexed { i, p ->
                val x = (i + 1f) / (line.size + 1f)
                res[p.id] = (0.5f + (x - 0.5f) * 1.18f) to y
            }
        }
        return res
    }

    private fun fit(p: Player, target: Pos): Int = when {
        p.pos == target -> 5
        p.pos2 == target -> 4
        p.pos == Pos.MID -> 2
        p.pos == Pos.GK -> if (target == Pos.DEF) 1 else 0
        else -> if (target == Pos.MID) 2 else 0
    }
}
