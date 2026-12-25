package com.maximasoft.kadrokur.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.provider.CalendarContract
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import java.io.File

/** Everything that leaves the app: texts and picture cards for WhatsApp, calendar entries, map links. */
object Share {
    private const val BASE = "https://kadrokur.github.io/m/"
    fun matchLink(code: String) = "$BASE?m=$code"
    fun groupLink(id: String) = "$BASE?g=$id"

    fun invitation(c: Context, m: Match, going: Int): String = buildString {
        append("⚽ *").append(Format.matchName(c, m)).append("*\n")
        append("📅 ").append(Format.date(c, m.startAt)).append(" · ").append(Format.time(c, m.startAt)).append("\n")
        if (m.venue.isNotBlank()) append("🏟️ ").append(m.venue).append("\n")
        append("👥 ").append(c.getString(R.string.share_count, going.coerceAtMost(m.capacity), m.capacity, m.format)).append("\n")
        if (m.price > 0) append("💰 ").append(c.getString(if (m.monthlyFee) R.string.share_price_month else R.string.share_price, Format.money(m.price, m.currency))).append("\n")
        if (m.note.isNotBlank()) append("📝 ").append(m.note).append("\n")
        append("🔑 ").append(c.getString(R.string.share_code)).append(" *").append(m.code).append("*\n")
        if (m.mapsUrl.startsWith("http")) append("📍 ").append(m.mapsUrl).append("\n")
        append("\n👉 ").append(c.getString(R.string.share_join)).append("\n").append(matchLink(m.code))
    }

    fun groupInvitation(c: Context, g: Group): String = buildString {
        append("⚽ *").append(g.name).append("*\n")
        if (g.weekly) append("🔁 ").append(c.getString(R.string.share_weekly, Format.weekdayName(c, g.weekday), Format.clock(g.minuteOfDay))).append("\n")
        if (g.venue.isNotBlank()) append("🏟️ ").append(g.venue).append("\n")
        append("🔑 ").append(c.getString(R.string.share_team_code)).append(" *").append(g.id).append("*\n\n")
        append("📌 ").append(c.getString(R.string.share_pin)).append("\n").append(groupLink(g.id))
    }

    fun payReminder(c: Context, m: Match, names: List<String>): String = buildString {
        append("💰 *").append(Format.matchName(c, m)).append("*\n")
        append(c.getString(R.string.share_pay_reminder, Format.money(m.price, m.currency))).append("\n")
        names.forEach { append("• ").append(it).append("\n") }
        append("\n👉 ").append(c.getString(R.string.share_pay_link)).append("\n").append(matchLink(m.code))
    }

    fun lineupText(c: Context, m: Match, names: Map<String, String>, a: String, b: String): String = buildString {
        append("⚽ *").append(Format.matchName(c, m)).append("*\n📅 ").append(Format.date(c, m.startAt)).append(" · ").append(Format.time(c, m.startAt))
        append("\n\n🅰️ *").append(a).append("*\n"); m.lineup.a.forEach { append("• ").append(names[it] ?: "?").append("\n") }
        append("\n🅱️ *").append(b).append("*\n"); m.lineup.b.forEach { append("• ").append(names[it] ?: "?").append("\n") }
        append("\n").append(matchLink(m.code))
    }

    /** Opens WhatsApp directly when it is installed, otherwise the system share sheet. */
    fun send(c: Context, text: String, image: File? = null) {
        val i = Intent(Intent.ACTION_SEND)
        if (image != null) {
            val u = FileProvider.getUriForFile(c, c.packageName + ".files", image)
            i.type = "image/png"; i.putExtra(Intent.EXTRA_STREAM, u); i.clipData = ClipData.newRawUri("", u)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) try {
            c.startActivity(Intent(i).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
        } catch (_: ActivityNotFoundException) { }
        c.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun open(c: Context, url: String) {
        try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: ActivityNotFoundException) { android.widget.Toast.makeText(c, R.string.no_app, android.widget.Toast.LENGTH_SHORT).show() }
    }

    fun openMap(c: Context, m: Match) = open(c, if (m.mapsUrl.startsWith("http")) m.mapsUrl else "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(m.venue))

    fun calendar(c: Context, m: Match) {
        val i = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, m.startAt).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, m.endAt)
            .putExtra(CalendarContract.Events.TITLE, Format.matchName(c, m)).putExtra(CalendarContract.Events.EVENT_LOCATION, m.venue)
            .putExtra(CalendarContract.Events.DESCRIPTION, matchLink(m.code))
        try { c.startActivity(i) } catch (_: ActivityNotFoundException) { android.widget.Toast.makeText(c, R.string.no_app, android.widget.Toast.LENGTH_SHORT).show() }
    }

    // ---- picture cards ---------------------------------------------------------------------------------------------

    data class Look(val top: Int, val bottom: Int, val accent: Int, val turfA: Int, val turfB: Int)
    val looks = listOf(
        Look(0xFF0F3D24.toInt(), 0xFF07140D.toInt(), 0xFFC8F250.toInt(), 0xFF2B8A4B.toInt(), 0xFF257C43.toInt()),
        Look(0xFF2A1B5A.toInt(), 0xFF0C0820.toInt(), 0xFFFFC857.toInt(), 0xFF3B3F9E.toInt(), 0xFF34388F.toInt()),
        Look(0xFF6B1420.toInt(), 0xFF1B0509.toInt(), 0xFFFFD9A0.toInt(), 0xFF2E6E4E.toInt(), 0xFF286345.toInt())
    )

    private val bold = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val black = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private fun text(size: Float, color: Int, tf: Typeface = bold, align: Paint.Align = Paint.Align.CENTER) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color; typeface = tf; textAlign = align }
    private fun fit(s: String, p: TextPaint, w: Float) = TextUtils.ellipsize(s, p, w, TextUtils.TruncateAt.END).toString()

    fun card(c: Context, m: Match, players: List<Player>, nameA: String, nameB: String, look: Look): File {
        val w = 1080; val h = 1620
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val g = Canvas(bmp)
        g.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), look.top, look.bottom, Shader.TileMode.CLAMP) })
        val byId = players.associateBy { it.id }
        val soft = 0xCCFFFFFF.toInt()
        g.drawText(fit(Format.matchName(c, m), text(62f, look.accent), 980f), 540f, 92f, text(62f, look.accent))
        val sub = Format.date(c, m.startAt) + " · " + Format.time(c, m.startAt) + (if (m.venue.isNotBlank() && m.title.isNotBlank()) " · " + m.venue else "")
        g.drawText(fit(sub, text(36f, soft), 980f), 540f, 146f, text(36f, soft))

        val r = m.result.takeIf { m.status == MStatus.FINISHED }
        val ca = m.settings.colorA.toInt(); val cb = m.settings.colorB.toInt()
        var top = 182f
        // team strip
        val strip = RectF(50f, top, 1030f, top + 118f)
        g.drawRoundRect(strip, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 })
        shirt(c, g, 64f, top + 18f, 84f, ca, ""); shirt(c, g, 932f, top + 18f, 84f, cb, "")
        val np = text(44f, Color.WHITE, align = Paint.Align.LEFT)
        g.drawText(fit(nameA, np, 250f), 164f, top + 75f, np)
        val np2 = text(44f, Color.WHITE, align = Paint.Align.RIGHT)
        g.drawText(fit(nameB, np2, 250f), 916f, top + 75f, np2)
        if (r != null) g.drawText("${r.scoreA} - ${r.scoreB}", 540f, top + 90f, text(88f, look.accent, black))
        else g.drawText(m.format, 540f, top + 78f, text(54f, look.accent, black))
        top += 146f

        // pitch, B attacks from the top, A from the bottom
        val bottom = if (r != null) 1270f else 1500f
        val f = RectF(50f, top, 1030f, bottom)
        g.save(); g.clipPath(Path().apply { addRoundRect(f, 36f, 36f, Path.Direction.CW) })
        val n = 12; val sh = f.height() / n
        val grass = BitmapFactory.decodeResource(c.resources, R.drawable.grass)
        g.drawBitmap(grass, null, f, Paint(Paint.FILTER_BITMAP_FLAG).apply { if (look !== looks[0]) colorFilter = tinted(look.turfA) })
        if (grass == null) for (i in 0 until n) g.drawRect(f.left, f.top + i * sh, f.right, f.top + (i + 1) * sh + 1, Paint().apply { color = if (i % 2 == 0) look.turfA else look.turfB })
        val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xBBFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f }
        val q = RectF(f.left + 26, f.top + 26, f.right - 26, f.bottom - 26)
        g.drawRect(q, ln); g.drawLine(q.left, q.centerY(), q.right, q.centerY(), ln); g.drawCircle(q.centerX(), q.centerY(), 120f, ln)
        g.drawRect(q.centerX() - 240, q.top, q.centerX() + 240, q.top + 120, ln); g.drawRect(q.centerX() - 240, q.bottom - 120, q.centerX() + 240, q.bottom, ln)
        g.drawRect(q.centerX() - 120, q.top, q.centerX() + 120, q.top + 48, ln); g.drawRect(q.centerX() - 120, q.bottom - 48, q.centerX() + 120, q.bottom, ln)
        g.restore()
        val size = if (m.lineup.a.size > 8) 78f else 94f
        fun put(id: String, isA: Boolean) {
            val p = byId[id]; val s = m.lineup.spots[id] ?: (.5f to .5f)
            val x = f.left + f.width() * (if (isA) s.first else 1 - s.first)
            val half = f.height() / 2
            val y = if (isA) f.bottom - 70 - s.second * (half - 130) else f.top + 62 + s.second * (half - 130)
            shirt(c, g, x - size / 2, y - size / 2, size, if (isA) ca else cb, p?.number?.takeIf { it > 0 }?.toString() ?: initials(p?.name ?: "?"))
            val t = text(30f, Color.WHITE); val label = shortName(p?.name ?: "?")
            val tw = t.measureText(label)
            g.drawRoundRect(x - tw / 2 - 12, y + size / 2 + 4, x + tw / 2 + 12, y + size / 2 + 42, 19f, 19f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() })
            g.drawText(label, x, y + size / 2 + 33, t)
        }
        m.lineup.a.forEach { put(it, true) }; m.lineup.b.forEach { put(it, false) }

        if (r != null) {
            val lp = text(34f, Color.WHITE, align = Paint.Align.LEFT); val rp = text(34f, Color.WHITE, align = Paint.Align.RIGHT)
            fun scorers(t: List<String>) = t.filter { (r.goals[it] ?: 0) > 0 }.sortedByDescending { r.goals[it] }.take(4)
                .map { shortName(byId[it]?.name ?: "?") + (if (r.goals[it]!! > 1) " ×${r.goals[it]}" else "") }
            scorers(m.lineup.a).forEachIndexed { i, t -> g.drawText("⚽ $t", 60f, 1325f + i * 44, lp) }
            scorers(m.lineup.b).forEachIndexed { i, t -> g.drawText("$t ⚽", 1020f, 1325f + i * 44, rp) }
            r.mvp?.let { byId[it] }?.let { g.drawText(fit("⭐ " + c.getString(R.string.mvp) + ": " + it.name, text(42f, look.accent), 960f), 540f, 1514f, text(42f, look.accent)) }
        }
        g.drawText("KADROKUR", 540f, 1566f, text(36f, look.accent, black))
        g.drawText(c.getString(R.string.card_code, m.code), 540f, 1603f, text(28f, soft))
        val dir = File(c.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 3_600_000) it.delete() }
        return File(dir, "kadrokur-${m.code}-${System.currentTimeMillis()}.png").also { o -> o.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }; bmp.recycle() }
    }

    /** Brightness of the picture times [color]. */
    private fun tinted(color: Int) = ColorMatrixColorFilter(ColorMatrix(FloatArray(20).also { m ->
        for ((row, v) in listOf(Color.red(color), Color.green(color), Color.blue(color)).withIndex()) { m[row * 5] = v / 255f * .9f; m[row * 5 + 1] = v / 255f * 1.5f; m[row * 5 + 2] = v / 255f * .3f }
        m[18] = 1f
    }))

    private var cloth: Bitmap? = null
    private fun shirt(c: Context, g: Canvas, x: Float, y: Float, s: Float, color: Int, label: String) {
        val b = cloth ?: BitmapFactory.decodeResource(c.resources, R.drawable.shirt).also { cloth = it }
        g.save(); g.translate(x, y)
        val q = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        q.colorFilter = PorterDuffColorFilter(0x66000000, PorterDuff.Mode.SRC_IN); g.drawBitmap(b, null, RectF(0f, s * .05f, s, s * 1.05f), q)
        fun soft(v: Int) = v + (255 - v) * 7 / 100
        q.colorFilter = PorterDuffColorFilter(Color.rgb(soft(Color.red(color)), soft(Color.green(color)), soft(Color.blue(color))), PorterDuff.Mode.MULTIPLY); g.drawBitmap(b, null, RectF(0f, 0f, s, s), q)
        val lum = (Color.red(color) * .299 + Color.green(color) * .587 + Color.blue(color) * .114) / 255
        if (label.isNotEmpty()) g.drawText(label, s / 2, s * .70f, text(s * .38f, if (lum > .65) 0xFF10160F.toInt() else Color.WHITE, black))
        g.restore()
    }
}
