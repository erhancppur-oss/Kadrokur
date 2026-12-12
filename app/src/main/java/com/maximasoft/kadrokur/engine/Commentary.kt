package com.maximasoft.kadrokur.engine

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.Repo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/** Short match preview. Gemini receives team averages only, never names; the phone writes its own text as a fallback. */
object Commentary {
    private const val MODEL = "gemini-3.5-flash-lite"

    fun local(c: Context, r: BalanceReport, nameA: String, nameB: String): String {
        val out = ArrayList<String>()
        val facts = listOf(R.string.ai_fast to (r.a.speed - r.b.speed), R.string.ai_fit to (r.a.stamina - r.b.stamina),
            R.string.ai_solid to (r.a.defence - r.b.defence), R.string.ai_attack to (r.a.attack - r.b.attack),
            R.string.ai_keeper to (r.a.keeper - r.b.keeper))
        val a = facts.filter { it.second >= .25 }.maxByOrNull { it.second }
        val b = facts.filter { it.second <= -.25 }.minByOrNull { it.second }
        if (a != null) out += c.getString(a.first, nameA)
        if (b != null) out += c.getString(b.first, nameB)
        if (out.isEmpty()) out += c.getString(R.string.ai_equal)
        out += if (abs(r.winA - 50) <= 2) c.getString(R.string.ai_close)
               else c.getString(R.string.ai_favourite, if (r.winA > 50) nameA else nameB, maxOf(r.winA, r.winB))
        return out.joinToString(" ")
    }

    suspend fun gemini(c: Context, r: BalanceReport, nameA: String, nameB: String, formA: String, formB: String): String? = try {
        withTimeoutOrNull(12_000) {
            val cfg = Repo.remoteConfig()
            if (cfg["enabled"] == false) return@withTimeoutOrNull null
            val lang = c.getString(R.string.ai_language)
            fun t(x: TeamReport, f: String) = "strength ${x.strength.toInt()}/100, speed %.1f/10, stamina %.1f/10, defence %.1f/10, attack %.1f/10, keeper %.1f/10, average age %.0f, formation $f"
                .format(java.util.Locale.ROOT, x.speed, x.stamina, x.defence, x.attack, x.keeper, x.age)
            val prompt = "You are a friendly amateur football pundit. Write a match preview in $lang: 2 short sentences, at most 45 words, plain text, " +
                "no markdown, no emoji. Call the teams exactly TEAM1 and TEAM2. Mention one real strength of each team and the prediction. " +
                "Use only these numbers, invent nothing.\nTEAM1: ${t(r.a, formA)}\nTEAM2: ${t(r.b, formB)}\nPrediction: TEAM1 ${r.winA}%, TEAM2 ${r.winB}%."
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                cfg["model"] as? String ?: MODEL, generationConfig { temperature = 0.8f; maxOutputTokens = 400 })
            model.generateContent(prompt).text?.trim()?.replace("TEAM1", nameA)?.replace("TEAM2", nameB)
                ?.takeIf { it.length in 15..500 }
        }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.i("AI", "using the built-in text: ${e.message}"); null }
}
