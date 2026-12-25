package com.maximasoft.kadrokur

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

/** Settings of this phone. Match rules live in the match itself. */
object Prefs {
    private lateinit var p: SharedPreferences
    val theme = MutableStateFlow("dark")

    fun init(c: Context) {
        p = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
        theme.value = p.getString("theme", "dark") ?: "dark"
    }

    fun setTheme(v: String) { theme.value = v; p.edit().putString("theme", v).apply() }

    var reminderHours: Int
        get() = p.getInt("reminder", 3)
        set(v) = p.edit().putInt("reminder", v).apply()
    var notifyPayments: Boolean
        get() = p.getBoolean("n_pay", true)
        set(v) = p.edit().putBoolean("n_pay", v).apply()
    var sounds: Boolean
        get() = p.getBoolean("sounds", true)
        set(v) = p.edit().putBoolean("sounds", v).apply()
    var notifyAnswers: Boolean
        get() = p.getBoolean("n_ans", true)
        set(v) = p.edit().putBoolean("n_ans", v).apply()

    /** Changes up to this moment were already shown to the organizer. */
    fun seen(code: String): Long = p.getLong("seen_$code", 0L)
    fun markSeen(code: String, t: Long = System.currentTimeMillis()) { p.edit().putLong("seen_$code", t).apply() }

    fun flag(k: String) = p.getBoolean(k, false)
    fun setFlag(k: String) = p.edit().putBoolean(k, true).apply()

    /** At most [max] per calendar day for the counter [k]. */
    fun takeDaily(k: String, max: Int): Boolean {
        val day = System.currentTimeMillis() / 86_400_000L
        val n = if (p.getLong("${k}_day", -1) == day) p.getInt("${k}_n", 0) else 0
        if (n >= max) return false
        p.edit().putLong("${k}_day", day).putInt("${k}_n", n + 1).apply()
        return true
    }
}
