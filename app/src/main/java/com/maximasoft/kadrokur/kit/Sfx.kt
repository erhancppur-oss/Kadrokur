package com.maximasoft.kadrokur.kit

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.maximasoft.kadrokur.Prefs
import com.maximasoft.kadrokur.R

/** Two short sounds: a whistle for a finished match and a kick when a line-up is ready. Silent while the phone is muted. */
object Sfx {
    private var pool: SoundPool? = null
    private var whistle = 0
    private var kick = 0

    fun init(c: Context) {
        val p = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        whistle = p.load(c, R.raw.whistle, 1); kick = p.load(c, R.raw.kick, 1); pool = p
    }

    fun whistle() = play(whistle, .55f)
    fun kick() = play(kick, .9f)
    private fun play(id: Int, v: Float) { if (Prefs.sounds) pool?.play(id, v, v, 1, 0, 1f) }
}
