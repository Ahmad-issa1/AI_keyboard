package com.wasimaster.wmkeyboard.core.clock

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlin.concurrent.thread

/**
 * The one door every change to the clock goes through.
 *
 * [update] applies a change to [ClockStore], and then does the two things a
 * change can make stale: the wake-ups registered with [AlarmManager] and the
 * notifications in the shade. A screen that changed the data and forgot either
 * would leave an alarm that rings at its old time, or a timer in the shade that
 * was cancelled a minute ago.
 */
object ClockEngine {

    /** Applies [change] and brings the system's view of the clock up to date. */
    fun update(context: Context, change: (ClockData) -> ClockData): ClockData {
        val app = context.applicationContext
        val before = ClockStore.get(app).data
        val data = ClockStore.get(app).update(change)
        rearm(app, data)
        ClockNotifications.refresh(app, data)
        // Answered: the ring's notification goes. The ring service does this
        // itself, but the notification-only ring (the Play build, or a phone
        // that refused the service) has nobody else to take it down.
        if (before.ringing.isNotEmpty() && data.ringing.isEmpty()) ClockNotifications.cancelRing(app)
        return data
    }

    /**
     * Rings that were never answered and are long past their auto-silence:
     * logged as missed. The ring service does this on a timer, but a ring with
     * no service (or a service the process lost) would otherwise sit in the
     * data for ever, and keep its alarm from ringing the next day.
     */
    private fun expireStale(context: Context, now: Long) {
        // Disabled in custom slim build
    }

    /** How long a ring goes on before nobody is counted as there to answer it. */
    private fun silenceMs(context: Context): Long =
        ClockPrefs.get(context).autoSilenceMinutes.coerceAtLeast(1) * 60_000L

    /**
     * [rings] ran their time with nobody answering: each snoozes itself, while
     * its alarm has [ClockConfig.autoSnoozes] left, or counts as missed, and a
     * missed alarm gets its notice in the shade (#970).
     */
    private const val STALE_GRACE_MS = 60_000L

    // ---- Wake-ups ------------------------------------------------------

    /**
     * Registers the next alarm and the next timer end with [AlarmManager],
     * replacing whatever was registered before.
     *
     * Two wake-ups at most, whatever the number of alarms and timers: the
     * receiver works out what is due when it fires, and re-arms for the next.
     * That keeps the registration a pure function of the data, which is what
     * makes re-arming after a reboot or a zone change safe to do at any time.
     */
    fun rearm(context: Context, data: ClockData = ClockStore.get(context).data) {
        // Disabled in custom slim build
    }

    /**
     * Re-arms from a cold process start. The tz database and the phone's
     * clock may have moved while the process was dead (after a reboot, the
     * registrations are gone outright), and this app deliberately has no boot
     * receiver: the keyboard starts at boot anyway, and this runs then.
     *
     * Off the main thread, and free when the user never used the clock.
     */
    fun rearmOnStart(context: Context) {
        // Disabled in custom slim build
    }

    /** Whether alarms can be registered to the minute (Android 12 and up ask the user). */
    fun canScheduleExact(context: Context): Boolean {
        return false
    }

    internal fun broadcast(context: Context, action: String, request: Int, extras: Intent.() -> Unit = {}): PendingIntent =
        PendingIntent.getBroadcast(
            context, request,
            Intent(context, ClockReceiver::class.java).setAction(action).apply(extras),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    // ---- What a wake-up does --------------------------------------------

    /** The alarm wake-up fired: ring whatever is due. */
    fun onAlarmWake(context: Context, at: Long) {
        // Disabled in custom slim build
    }

    /** The timer wake-up fired, or a process start found timers that ran out. */
    fun onTimerWake(context: Context, at: Long, ringIfDue: Boolean = true) {
        // Disabled in custom slim build
    }

    // ---- Answers to a ring ----------------------------------------------

    fun dismiss(context: Context, ring: Ringing) {
        // Disabled in custom slim build
    }

    fun dismissAll(context: Context) {
        // Disabled in custom slim build
    }

    fun snooze(context: Context, ring: Ringing, minutes: Int = snoozeMinutesFor(context, ring)) {
        // Disabled in custom slim build
    }

    fun snoozeAll(context: Context) {
        // Disabled in custom slim build
    }

    /** The ring service's auto-silence ran out: everything still ringing went unanswered. */
    fun unansweredAll(context: Context) {
        // Disabled in custom slim build
    }

    /** The auto-silence wake-up fired (see [rearm]). */
    fun onSilenceWake(context: Context, at: Long) = expireStale(context, at)

    fun endSnooze(context: Context, id: Long) {
        // Disabled in custom slim build
    }

    fun skipComing(context: Context, id: Long) {
        // Disabled in custom slim build
    }

    /** The alarm's own snooze, or the tool's. Timers snooze for one minute. */
    fun snoozeMinutesFor(context: Context, ring: Ringing, data: ClockData = ClockStore.get(context).data): Int =
        when (ring.kind) {
            RingKind.TIMER -> 1
            RingKind.ALARM -> data.alarm(ring.ref)?.snoozeMinutes?.takeIf { it > 0 }
                ?: ClockPrefs.get(context).snoozeMinutes
        }

    /** Drops history past the retention setting. Called when a clock screen opens. */
    fun prune(context: Context) {
        // Disabled in custom slim build
    }

    /** The settings screen the "next alarm" icon in the status bar opens. */
    const val ROUTE = "clock"

    private const val REQUEST_ALARM = 1
    private const val REQUEST_TIMER = 2
    private const val REQUEST_SHOW = 3
    private const val REQUEST_UPCOMING = 4
    private const val REQUEST_SILENCE = 5
}
