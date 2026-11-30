package com.wasimaster.wmkeyboard.core.tools

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.util.TimeZone

/**
 * One event instance read from the device calendar for a single day.
 * [begin]/[end] are epoch millis; an [allDay] event covers the whole day and
 * carries no meaningful clock time.
 */
data class DeviceCalendarEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String?,
    /** The calendar's display colour (ARGB int); 0 when the provider gives none. */
    val color: Int,
    val calendarId: Long = 0L,
    /** Part of a repeating series: the series itself or one changed occurrence of it. */
    val recurring: Boolean = false,
    /** Whether the user may change it: a calendar they can write in, and an event they organise or may edit as a guest. */
    val canModify: Boolean = false,
)

/** One calendar an event can be added to (#698). */
data class DeviceCalendarInfo(
    val id: Long,
    val name: String,
    val account: String,
    val primary: Boolean,
    /** The calendar's colour (ARGB int); 0 when it has none. */
    val color: Int = 0,
    /** The most reminders an event in it may carry; the provider's default when it does not say. */
    val maxReminders: Int = 5,
    val accountType: String = "",
)

/**
 * The device's calendar through [CalendarContract.Instances].
 * The Instances table expands recurring events, so a weekly meeting shows up
 * on every day it actually lands on. Callers must hold `READ_CALENDAR`;
 * without it the query throws and we return an empty list rather than crash.
 */
object DeviceCalendar {

    private val PROJECTION = arrayOf(
        CalendarContract.Instances.EVENT_ID,      // 0
        CalendarContract.Instances.TITLE,         // 1
        CalendarContract.Instances.BEGIN,         // 2
        CalendarContract.Instances.END,           // 3
        CalendarContract.Instances.ALL_DAY,       // 4
        CalendarContract.Instances.EVENT_LOCATION, // 5
        CalendarContract.Instances.DISPLAY_COLOR, // 6
        CalendarContract.Instances.CALENDAR_ID,   // 7
        CalendarContract.Instances.RRULE,         // 8
        CalendarContract.Instances.ORIGINAL_ID,   // 9
        CalendarContract.Instances.CALENDAR_ACCESS_LEVEL, // 10
        CalendarContract.Instances.GUESTS_CAN_MODIFY, // 11
        CalendarContract.Instances.ORGANIZER,     // 12
        CalendarContract.Instances.OWNER_ACCOUNT, // 13
    )

    /**
     * Hidden calendars stay hidden, as in the calendar app, and an occurrence
     * cancelled on its own (see [DeviceCalendarWrite]) is gone.
     */
    private val SHOWN = "${CalendarContract.Instances.VISIBLE} = 1 AND " +
        "(${CalendarContract.Instances.STATUS} IS NULL OR " +
        "${CalendarContract.Instances.STATUS} != ${CalendarContract.Events.STATUS_CANCELED})"

    /**
     * Events touching the local day [year]-[month]-[day] (month 1-12), all-day
     * first then by start time. Returns empty on any failure — no permission,
     * no provider, or a grant revoked mid-session.
     */
    fun eventsForDay(context: Context, year: Int, month: Int, day: Int): List<DeviceCalendarEvent> {
        return emptyList()
    }

    /**
     * Events touching the local span [from] until [until], all-day first then
     * by start time; what the AI's calendar tool lists (#698). An all-day
     * event counts on each local date it covers. Empty on any failure, like
     * [eventsForDay]; check [canRead] first to tell "no events" from "no
     * access".
     */
    fun eventsBetween(context: Context, from: Long, until: Long): List<DeviceCalendarEvent> {
        return emptyList()
    }

    /**
     * The days of [year]-[month] that have at least one event, for the dots
     * under the month grid. An event spanning days marks each of them.
     */
    fun busyDays(context: Context, year: Int, month: Int): Set<Int> {
        return emptySet()
    }

    /**
     * Whether an event can be changed: the calendar lets the user write, and
     * the user organises the event (or nobody is named, as on a phone-only
     * calendar) or its organiser lets guests edit.
     */
    internal fun canModify(access: Int, guestsCanModify: Boolean, organizer: String?, owner: String?): Boolean {
        return false
    }

    /** Whether the calendar may be read now. */
    fun canRead(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Whether an event may be written now, for the AI's "add directly" (#698). */
    fun canWrite(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * The calendars an event can be added to: visible ones the user may write
     * in, the primary one of each account first. Empty without READ_CALENDAR.
     */
    fun writableCalendars(context: Context): List<DeviceCalendarInfo> {
        return emptyList()
    }

    /**
     * Adds one event to [calendarId] and returns its id, or null when the
     * provider refused it. Needs WRITE_CALENDAR. An [allDay] event's [begin]
     * and [end] are UTC midnights, and it is stored in UTC as the provider
     * requires.
     */
    @Suppress("LongParameterList")
    fun insertEvent(
        context: Context,
        calendarId: Long,
        title: String,
        begin: Long,
        end: Long,
        allDay: Boolean,
        location: String?,
        description: String?,
    ): Long? = runCatching {
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DTSTART, begin)
            put(CalendarContract.Events.DTEND, end)
            put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
            put(CalendarContract.Events.EVENT_TIMEZONE, if (allDay) "UTC" else TimeZone.getDefault().id)
            location?.takeIf { it.isNotBlank() }?.let { put(CalendarContract.Events.EVENT_LOCATION, it) }
            description?.takeIf { it.isNotBlank() }?.let { put(CalendarContract.Events.DESCRIPTION, it) }
        }
        context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)?.lastPathSegment?.toLongOrNull()
    }.getOrNull()

    /** The local midnight of the date a UTC midnight names. */
    internal fun localMidnightOf(utcMidnight: Long): Long {
        return 0L
    }
}
