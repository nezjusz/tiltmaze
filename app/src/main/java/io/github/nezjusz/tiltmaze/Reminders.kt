package io.github.nezjusz.tiltmaze

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalTime
import java.time.ZonedDateTime

private const val CHANNEL = "streak"
private const val NOTIFICATION = 1
private val REMINDER_TIME: LocalTime = LocalTime.of(19, 0)

/** The next time to check the streak: this evening, or tomorrow if that has passed. */
fun nextReminder(now: ZonedDateTime): ZonedDateTime {
    val today = now.with(REMINDER_TIME)
    return if (today.isAfter(now)) today else now.plusDays(1).with(REMINDER_TIME)
}

/** Every check plans the next one, so a plan left far in the past means that the check never ran. */
fun missedReminder(planned: Long, now: Long) = planned > 0 && now - planned > 2 * 60 * 60 * 1000L

/** One evening reminder, shown only if there is a streak and no level was beaten that day. */
object Reminders {
    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun alarm(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun allowed(context: Context) = manager(context).areNotificationsEnabled()

    fun hide(context: Context) = manager(context).cancel(NOTIFICATION)

    private fun notes(context: Context) = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    /** Whether the last planned check never ran, because the phone stopped it. */
    fun missed(context: Context) = missedReminder(notes(context).getLong("next", 0), System.currentTimeMillis())

    /** Android may deliver this a little late, which saves battery and needs no extra permission. */
    fun update(context: Context, on: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (on) {
            val at = nextReminder(ZonedDateTime.now()).toInstant().toEpochMilli()
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(context))
            notes(context).edit().putLong("next", at).apply()
        } else {
            alarms.cancel(alarm(context))
            notes(context).edit().remove("next").apply()
            hide(context)
        }
    }

    @SuppressLint("MissingPermission") // Without the permission Android just does not show it.
    fun show(context: Context, streak: Int) {
        Texts.load(context)
        manager(context).createNotificationChannel(
            NotificationChannel(CHANNEL, t("reminders"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        manager(context).notify(NOTIFICATION, Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_streak)
            .setContentTitle(t("notification_title", "days" to days(streak)))
            .setContentText(t("notification_text"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

/** Runs in the evening, and after a restart or an update, when Android has forgotten the alarm. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context.applicationContext)
        if (!store.reminders) return
        store.settle()
        val streak = store.stats.streakOn(today())
        if (intent.action == null && streak > 0 && !store.stats.playedOn(today())) Reminders.show(context, streak)
        Reminders.update(context, true)
    }
}
