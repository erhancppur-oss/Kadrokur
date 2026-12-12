package com.maximasoft.kadrokur.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.maximasoft.kadrokur.MainActivity
import com.maximasoft.kadrokur.Prefs
import com.maximasoft.kadrokur.R
import com.maximasoft.kadrokur.data.*
import com.maximasoft.kadrokur.ui.Format
import com.maximasoft.kadrokur.ui.Share
import com.maximasoft.kadrokur.ui.localized
import java.util.concurrent.TimeUnit

object Notifier {
    private const val REMIND = "reminder"
    private const val ORGANIZER = "organizer"

    fun createChannels(app: Context) {
        val c = app.localized()
        val nm = app.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(REMIND, c.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(ORGANIZER, c.getString(R.string.channel_organizer), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun allowed(c: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun post(c: Context, channel: String, id: Int, title: String, text: String, code: String) {
        if (!allowed(c)) return
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(Share.matchLink(code)), c, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(c, code.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, channel).setSmallIcon(R.drawable.ic_stat_ball).setColor(0xFF2E7D4F.toInt())
            .setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(c).notify(id, n) } catch (_: SecurityException) { }
    }

    fun payment(app: Context, m: Match, names: List<String>) {
        if (names.isEmpty() || !Prefs.notifyPayments) return
        val c = app.localized()
        post(c, ORGANIZER, ("p" + m.code).hashCode(), c.getString(R.string.notif_payment_title),
            c.getString(R.string.notif_payment_text, names.joinToString(), Format.matchName(c, m)), m.code)
    }

    fun answers(app: Context, m: Match, l: List<Player>) {
        if (l.isEmpty() || !Prefs.notifyAnswers) return
        val c = app.localized()
        val text = l.joinToString { p -> p.name + " " + (if (!p.approved) "⏳" else when (p.status) { Rsvp.IN -> "✅"; Rsvp.OUT -> "❌"; else -> "🤔" }) }
        post(c, ORGANIZER, ("a" + m.code).hashCode(), c.getString(R.string.notif_answers_title, Format.matchName(c, m)), text, m.code)
    }

    fun reminder(app: Context, m: Match) {
        val c = app.localized()
        post(c, REMIND, ("r" + m.code).hashCode(), c.getString(R.string.notif_reminder_title, Format.time(c, m.startAt)),
            Format.matchName(c, m) + " · " + m.venue, m.code)
    }
}

/** Every quarter of an hour at best (the system may stretch it): organizer news and the next weekly match. */
class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val me = Repo.awaitUid() ?: return Result.success()
        return try {
            val now = System.currentTimeMillis()
            for (m in Repo.cachedMyMatches()) {
                if (!m.isAdmin(me) || m.status != MStatus.OPEN || m.startAt < now - 86_400_000L || m.startAt > now + 8 * 86_400_000L) continue
                val since = Prefs.seen(m.code)
                if (since == 0L) { Prefs.markSeen(m.code); continue }
                val pays = if (m.settings.payTracking && Prefs.notifyPayments) Repo.paymentsSince(m.code, since).filter { it.status == Pay.PENDING } else emptyList()
                val news = if (Prefs.notifyAnswers) Repo.answersSince(m.code, since).filter { it.uid != me && it.source != "manual" } else emptyList()
                if (pays.isNotEmpty()) {
                    val names = Repo.getPlayers(m.code).associateBy { it.id }
                    Notifier.payment(applicationContext, m, pays.mapNotNull { x -> names[x.id]?.takeIf { it.uid != me }?.name })
                }
                Notifier.answers(applicationContext, m, news)
                Prefs.markSeen(m.code, now)
            }
            for (g in Repo.cachedMyGroups()) Repo.ensureWeekly(g)
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Result.success() }
    }

    companion object {
        fun schedule(c: Context) {
            val r = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("sync", ExistingPeriodicWorkPolicy.KEEP, r)
        }
    }
}

class ReminderWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val code = inputData.getString("code") ?: return Result.success()
        val me = Repo.awaitUid() ?: return Result.success()
        return try {
            val m = Repo.getMatch(code) ?: return Result.success()
            val mine = Repo.getPlayers(code).firstOrNull { it.uid == me }
            if (m.status == MStatus.OPEN && m.startAt > System.currentTimeMillis() && mine != null && mine.status != Rsvp.OUT)
                Notifier.reminder(applicationContext, m)
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Result.success() }
    }

    companion object {
        fun schedule(c: Context, matches: List<Match>) {
            val wm = WorkManager.getInstance(c); val now = System.currentTimeMillis(); val h = Prefs.reminderHours
            for (m in matches) {
                if (m.startAt < now) continue
                val at = m.startAt - h * 3_600_000L
                if (h == 0 || m.status != MStatus.OPEN || at <= now) { wm.cancelUniqueWork("rem_${m.code}"); continue }
                wm.enqueueUniqueWork("rem_${m.code}", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(at - now, TimeUnit.MILLISECONDS).setInputData(workDataOf("code" to m.code)).build())
            }
        }
    }
}
