package com.wasimaster.wmkeyboard.core.clock

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.wasimaster.wmkeyboard.app.MainActivityContract
import com.wasimaster.wmkeyboard.core.notify.NotificationIds
import com.wasimaster.wmkeyboard.core.notify.NotificationSubChannel
import com.wasimaster.wmkeyboard.core.notify.WmNotifications
import com.wasimaster.wmkeyboard.tools.R
import com.wasimaster.wmkeyboard.common.R as CommonR

/**
 * The clock's notifications: one per running timer, one for the stopwatch,
 * and the ring itself.
 *
 * Timers and the stopwatch are an ongoing [NotificationKind.CLOCK] entry each,
 * drawn by the system's own chronometer so nothing has to stay awake to tick
 * them. Their buttons go to [ClockReceiver]. Running ones need no service: the
 * time is in the data, and the wake-up for the end is registered with the
 * alarm manager.
 *
 * Ringing has two channels of its own, made here rather than as a
 * [NotificationKind] because they cannot be switched off from this app: an
 * alarm the user set rings. The quiet one carries the ring service's
 * notification while the service plays the sound; the loud one is the
 * fallback when Android would not let the service start, and plays the
 * system's alarm sound itself, over and over, until it is answered.
 */
object ClockNotifications {

    const val CHANNEL_RING = "clock_ring"
    const val CHANNEL_RING_SOUND = "clock_ring_sound"

    // A group each (#970): Android bundles an app's loose notifications into
    // one, which hid the timer, stopwatch and alarm icons behind a single one
    // in the status bar. Each kind in a group of its own stays apart.
    private const val GROUP_TIMERS = "clock_timers"
    private const val GROUP_STOPWATCH = "clock_stopwatch"
    private const val GROUP_ALARMS = "clock_alarms"
    private const val GROUP_MISSED = "clock_missed"
    private const val GROUP_SNOOZED = "clock_snoozed"

    /** The ring screen, in `:app`, named as a string like the settings activity. */
    const val RING_ACTIVITY = "com.wasimaster.wmkeyboard.app.clock.ClockRingActivity"

    /** Brings the shade in line with [data]: posts what runs, takes down what stopped. */
    fun refresh(context: Context, data: ClockData) {
        // Disabled in custom slim build
    }

    /**
     * The clock's three groups, each with a summary of its own (#970). Android
     * 16 bundles every notification whose group has no summary into one for
     * the whole app, which is what One UI 8.5 showed: the timer, the stopwatch
     * and an alarm under a single icon, where other clock apps keep them
     * apart. A summary is what a group needs to stand on its own.
     */
    private enum class Summary(
        val group: String,
        val id: Int,
        val icon: Int,
        val title: Int,
        val tab: String,
        val channel: NotificationSubChannel?,
    ) {
        TIMERS(GROUP_TIMERS, NotificationIds.CLOCK_TIMERS_SUMMARY, R.drawable.core_tools_ic_timer, R.string.core_tools_clock_timer, "timers", null),
        STOPWATCH(
            GROUP_STOPWATCH, NotificationIds.CLOCK_STOPWATCH_SUMMARY, R.drawable.core_tools_ic_stopwatch,
            R.string.core_tools_clock_stopwatch, "stopwatch", NotificationSubChannel.CLOCK_STOPWATCH,
        ),
        ALARMS(
            GROUP_ALARMS, NotificationIds.CLOCK_ALARMS_SUMMARY, R.drawable.core_tools_ic_alarm_on,
            R.string.core_tools_clock_alarm, "alarms", NotificationSubChannel.CLOCK_ALARMS,
        ),

        // Missed alarms apart from the ones still to come (#970): a channel,
        // a group and a status bar icon of their own, as other clock apps do.
        MISSED(
            GROUP_MISSED, NotificationIds.CLOCK_MISSED_SUMMARY, R.drawable.core_tools_ic_alarm_off,
            R.string.core_tools_clock_alarm, "history", NotificationSubChannel.CLOCK_MISSED,
        ),

        // Snoozed alarms apart from the ones still to come (#970): their own
        // channel and group, so each can be set, and bundled, on its own.
        SNOOZED(
            GROUP_SNOOZED, NotificationIds.CLOCK_SNOOZED_SUMMARY, R.drawable.core_tools_ic_snooze,
            R.string.core_tools_clock_alarm, "alarms", NotificationSubChannel.CLOCK_SNOOZED,
        ),
    }

    /** Posts [summary] while its group has [children], and takes it down once it has none. */
    /**
     * An alarm's notice (#970): while it is snoozed, the time it rings again
     * and a button that ends the snooze; in the minutes before it rings, when
     * [ClockConfig.upcomingNoticeMinutes] asks, the time and a button that
     * skips it. With that set to [ClockConfig.UPCOMING_ALWAYS], the alarm that
     * rings next has its notice from the moment it is set, the way alarm apps
     * keep one in the shade, so an alarm set and forgotten does not come as a
     * surprise. Not while it rings: the ring has a notification of its own.
     *
     * A snoozed alarm's notice goes in a channel and group apart from the ones
     * to come (#970); its id goes in [snoozedIds] as well as [wanted], so the
     * summaries know which group has children. One alarm keeps one id either
     * way, and a repost moves it between the two.
     */
    /** An alarm that rang with nobody there (#970): it stays in the shade until it is swiped away. */
    fun postMissed(context: Context, ring: Ringing) {
        // Disabled in custom slim build
    }

    /**
     * The ring's notification: what rings, Snooze and Dismiss, and the ring
     * screen as its full-screen intent so a locked phone lights up with it.
     */
    fun ringNotification(context: Context, ringing: List<Ringing>, loud: Boolean, timeoutMs: Long? = null): Notification {
        ensureRingChannels(context)
        val first = ringing.firstOrNull()
        val title = when {
            first == null -> context.getString(R.string.core_tools_clock_alarm)
            first.label.isNotEmpty() -> first.label
            first.kind == RingKind.TIMER -> context.getString(R.string.core_tools_clock_timer_done)
            else -> context.getString(R.string.core_tools_clock_alarm)
        }
        val text = ClockFormats.time(
            first?.since ?: System.currentTimeMillis(),
            java.util.TimeZone.getDefault(),
            android.text.format.DateFormat.is24HourFormat(context),
        )
        val more = ringing.size - 1
        val ring = ringScreen(context)
        return NotificationCompat.Builder(context, if (loud) CHANNEL_RING_SOUND else CHANNEL_RING)
            .setSmallIcon(if (first?.kind == RingKind.TIMER) R.drawable.core_tools_ic_timer else R.drawable.core_tools_ic_alarm)
            .setContentTitle(title)
            .setContentText(
                if (more > 0) context.resources.getQuantityString(R.plurals.core_tools_clock_ring_more, more, text, more) else text,
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setShowWhen(false)
            .setContentIntent(ring)
            .setFullScreenIntent(ring, true)
            .addAction(0, context.getString(R.string.core_tools_clock_snooze), action(context, ClockReceiver.ACTION_SNOOZE_ALL))
            .addAction(0, context.getString(R.string.core_tools_clock_dismiss), action(context, ClockReceiver.ACTION_DISMISS_ALL))
            // Swiped away while it still rings (#970): Android 14 lets a
            // service's notification go, and with it the only way back to
            // the ring screen. It comes straight back; see [reshowRing].
            .setDeleteIntent(action(context, ClockReceiver.ACTION_RING_SWIPED))
            .apply { if (timeoutMs != null) setTimeoutAfter(timeoutMs) }
            .build()
            .apply { if (loud) flags = flags or Notification.FLAG_INSISTENT }
    }

    /** The ring without a service: the loud channel plays the sound itself. */
    fun postFallbackRing(context: Context, ringing: List<Ringing>) {
        // Disabled in custom slim build
    }

    fun cancelRing(context: Context) = WmNotifications.cancel(context, NotificationIds.CLOCK_RING)

    /**
     * Puts the ring's notification back after it was swiped away while
     * something still rings (#970), so Snooze, Dismiss and the ring screen
     * are in reach again. Quietly: the ring service, where there is one, is
     * still playing the sound, and where there is none the swipe was the
     * user silencing it.
     */
    fun reshowRing(context: Context) {
        // Disabled in custom slim build
    }

    /** Whether Android will let the ring screen take over a locked phone (asked from Android 14). */
    fun canUseFullScreen(context: Context): Boolean {
        return false
    }

    /**
     * After an update (#1287): Android can hand the full-screen grant back on
     * a reinstall or an upgrade (Samsung's One UI does on every one), and the
     * ring screen then never lights up a locked phone. With an alarm set, a
     * notice says so, and its tap opens the switch. Taken down once the grant
     * is back or no alarm is on.
     */
    fun checkFullScreenAfterUpdate(context: Context, data: ClockData) {
        // Disabled in custom slim build
    }

    fun ringScreen(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, REQUEST_RING_SCREEN,
            Intent().setClassName(context, RING_ACTIVITY)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun openClock(context: Context, tab: String): PendingIntent =
        PendingIntent.getActivity(
            context, REQUEST_OPEN + tab.hashCode() % 64,
            MainActivityContract.intent(context, ClockEngine.ROUTE).putExtra(EXTRA_TAB, tab),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Which tab the Clock screen opens on, from a notification. */
    const val EXTRA_TAB = "clock_tab"

    private fun action(context: Context, action: String, id: Long = -1): PendingIntent =
        ClockEngine.broadcast(context, action, REQUEST_ACTION_BASE + (action.hashCode() and 0xFFF) + (id and 0xFFFF).toInt() * 4096) {
            putExtra(ClockReceiver.EXTRA_ID, id)
        }

    /** Makes the two ring channels, so their system settings page exists to open. */
    fun ensureRingChannels(context: Context) {
        // Disabled in custom slim build
    }

    fun phaseRes(phase: PomodoroPhase): Int = when (phase) {
        PomodoroPhase.FOCUS -> R.string.core_tools_clock_focus
        PomodoroPhase.SHORT_BREAK -> R.string.core_tools_clock_short_break
        PomodoroPhase.LONG_BREAK -> R.string.core_tools_clock_long_break
    }

    private const val PROGRESS_MAX = 1000
    private const val TIMEOUT_GRACE_MS = 5 * 60_000L
    private const val REQUEST_RING_SCREEN = 10
    private const val REQUEST_FULL_SCREEN = 11
    private const val REQUEST_OPEN = 20
    private const val REQUEST_ACTION_BASE = 100
}
