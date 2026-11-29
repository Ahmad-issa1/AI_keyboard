package com.wasimaster.wmkeyboard.core.tools.speedtest

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The arithmetic of a run, kept apart from the sockets so it can be tested
 * on the JVM: speeds from byte counts, the ping statistics, the trimming
 * that keeps TCP's slow start out of the headline number, and the shapes
 * the card draws.
 */
object SpeedTestMath {

    /** Megabits per second for [bytes] moved in [ms]; 0 for no time at all. */
    fun mbps(bytes: Long, ms: Long): Double =
        if (ms <= 0L || bytes <= 0L) 0.0 else bytes * 8.0 / 1_000_000.0 / (ms / 1000.0)

    /** The middle value, or the mean of the two middle ones; 0 for nothing. */
    fun median(values: List<Double>): Double {
        return 0.0
    }

    /**
     * Jitter as LibreSpeed and the RFC 3550 estimator both have it in
     * spirit: the mean absolute difference between consecutive pings. One
     * ping has no jitter.
     */
    fun jitter(pings: List<Double>): Double {
        return 0.0
    }

    /**
     * The speed a phase settles on: the mean of its samples once the first
     * [graceFraction] of them are dropped, which is where TCP is still
     * opening its window and every connection is still being set up. With
     * very few samples nothing is dropped, so a short run still has a number.
     */
    fun trimmedThroughput(samples: List<Float>, graceFraction: Double = 0.2): Double {
        return 0.0
    }

    /** The mean of the last [window] samples. */
    fun current(samples: List<Float>, window: Int = 3): Double {
        return 0.0
    }

    /**
     * What the dial shows mid-run: the mean of every sample since the grace
     * period, which is the first [graceFraction] of the [expected] samples a
     * phase will take. Before the grace period is over it is the mean of
     * everything so far, so the number climbs with TCP and then settles on
     * what [trimmedThroughput] will report once the phase ends.
     *
     * A running mean rather than the last few samples because an upload's
     * samples come in bursts: a write lands in the kernel's send buffer at
     * once and counts, then the next blocks until that drains, so the raw
     * 200 ms samples swing between many times the line's speed and nothing.
     */
    fun running(samples: List<Float>, expected: Int, graceFraction: Double = 0.2): Double {
        return 0.0
    }

    /**
     * [samples] with each value replaced by the mean of itself and the
     * [window] - 1 before it, for the live line: the bursts an upload's raw
     * samples come in draw as a saw otherwise. The first values average what
     * there is.
     */
    fun smooth(samples: List<Float>, window: Int = 3): List<Float> {
        return emptyList()
    }

    /**
     * [samples] resampled into [buckets] values in 0..1 for a sparkline:
     * each bucket is the mean of the samples that fall in it, scaled to the
     * largest. Fewer samples than buckets are stretched, so a short run still
     * draws a full line; no samples draw a flat one.
     */
    fun sparkline(samples: List<Float>, buckets: Int = 24): List<Float> {
        return emptyList()
    }

    /**
     * How a speed is written: one decimal under ten, whole numbers above,
     * and nothing past the thousands a home line never reaches. [locale]
     * gives the digits and the decimal mark.
     */
    fun formatSpeed(mbps: Double, unit: SpeedUnit, locale: Locale = Locale.getDefault()): String {
        return ""
    }

    /** The unit's short name beside a number: `Mbps` or `MB/s`. */
    fun unitLabel(unit: SpeedUnit): String = when (unit) {
        SpeedUnit.MBPS -> "Mbps"
        SpeedUnit.MBYTES -> "MB/s"
    }

    /** Milliseconds, whole; a sub-millisecond ping still reads as 1. */
    fun formatMs(ms: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%d", max(1, ms.roundToInt()))

    fun formatNumber(value: Double, locale: Locale = Locale.getDefault()): String = when {
        value < 0.05 -> String.format(locale, "%d", 0)
        value < 10.0 -> String.format(locale, "%.1f", value)
        else -> String.format(locale, "%d", value.roundToInt())
    }

    /**
     * What a run is likely to move, in megabytes, for the data note before
     * it starts: the last run's speeds over the configured time, or a guess
     * of 50 Mbps each way when there is none. Rounded to something a person
     * reads as a size, not a measurement.
     */
    fun estimatedDataMb(config: SpeedTestConfig, last: SpeedTestResult?): Int {
        return 0
    }

    /**
     * The change from [previous] to [now] as a signed percentage, or null
     * when there is nothing to compare with. Rounded to whole percent.
     */
    fun deltaPercent(now: Double, previous: Double?): Int? {
        return null
    }

    /**
     * Where a speed sits on a dial that reads to a thousand: a log scale,
     * so 1, 10, 100 and 1000 Mbps are evenly spaced and a 20 Mbps line is
     * not pinned to the bottom. 0..1.
     */
    fun gaugeFraction(mbps: Double): Float {
        return 0f
    }

    /** One line of text for the field: the run in words, with the unit asked for. */
    fun summaryLine(result: SpeedTestResult, unit: SpeedUnit, locale: Locale = Locale.getDefault()): String {
        return ""
    }
}
