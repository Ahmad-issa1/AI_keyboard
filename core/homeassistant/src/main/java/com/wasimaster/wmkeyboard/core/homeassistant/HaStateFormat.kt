package com.wasimaster.wmkeyboard.core.homeassistant

import java.text.NumberFormat
import java.util.Locale

/** The words a state line needs, so the keyboard can translate them and the tests can read English. */
enum class HaWord {
    ON, OFF, OPEN, CLOSED, OPENING, CLOSING, STOPPED, LOCKED, UNLOCKED, LOCKING, UNLOCKING, JAMMED,
    PLAYING, PAUSED, IDLE, STANDBY, BUFFERING, HEATING, COOLING, DRYING, FAN, HEAT, COOL, HEAT_COOL, AUTO, DRY, FAN_ONLY,
    ARMED_HOME, ARMED_AWAY, ARMED_NIGHT, ARMED_VACATION, ARMED_CUSTOM, DISARMED, ARMING, DISARMING, PENDING, TRIGGERED,
    CLEANING, DOCKED, RETURNING, ERROR, HOME, AWAY, UNAVAILABLE, UNKNOWN, DETECTED, CLEAR, SCENE, SCRIPT, RUNNING,
    ECO, PERFORMANCE, GAS, ELECTRIC, HEAT_PUMP, HIGH_DEMAND, OFF_MODE, ACTIVE, BUTTON, MUTED,
    CLEAR_NIGHT, CLOUDY, FOG, HAIL, LIGHTNING, LIGHTNING_RAINY, PARTLY_CLOUDY, POURING, RAINY, SNOWY, SNOWY_RAINY, SUNNY, WINDY, EXCEPTIONAL,
}

fun interface HaWords {
    fun word(w: HaWord): String

    companion object {
        /** English, for the tests and for a host without strings of its own. */
        val English: HaWords = HaWords { w ->
            when (w) {
                HaWord.HEAT_COOL -> "Heat/cool"
                HaWord.FAN_ONLY -> "Fan only"
                HaWord.ARMED_HOME -> "Armed home"
                HaWord.ARMED_AWAY -> "Armed away"
                HaWord.ARMED_NIGHT -> "Armed night"
                HaWord.ARMED_VACATION -> "Armed vacation"
                HaWord.ARMED_CUSTOM -> "Armed custom"
                HaWord.HEAT_PUMP -> "Heat pump"
                HaWord.HIGH_DEMAND -> "High demand"
                HaWord.OFF_MODE -> "Off"
                HaWord.CLEAR_NIGHT -> "Clear night"
                HaWord.LIGHTNING_RAINY -> "Thunderstorms"
                HaWord.PARTLY_CLOUDY -> "Partly cloudy"
                HaWord.SNOWY_RAINY -> "Sleet"
                else -> w.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
        }
    }
}

/** What a sensor tile types into the field. */
enum class HaInsertFormat(val id: String) {
    VALUE("value"),
    VALUE_UNIT("value_unit"),
    NAME_VALUE("name_value"),
    ;

    companion object {
        fun of(id: String?): HaInsertFormat = entries.firstOrNull { it.id == id } ?: VALUE_UNIT
    }
}

/**
 * The human line for a state: `On · 60 %`, `21.5 °C`, `Open`, `Playing · Title`.
 * Pure strings in, pure strings out; [words] supplies the translated vocabulary.
 */
class HaStateFormat(
    private val words: HaWords = HaWords.English,
    private val locale: Locale = Locale.getDefault(),
) {
    private fun w(word: HaWord) = words.word(word)

    private val numberFormat: NumberFormat = NumberFormat.getInstance(locale).apply {
        maximumFractionDigits = MAX_FRACTION
        isGroupingUsed = true
    }

    /** A number with sensible precision: `21.5`, `1,234`, `0.07`. */
    fun number(value: Double, step: Double? = null): String {
        return ""
    }

    /** `21.5 °C`, `42 %`, `1,234 kWh`: a space before the unit except for degrees and percent in some locales. */
    fun withUnit(value: String, unit: String?): String = when {
        unit.isNullOrBlank() -> value
        unit.startsWith("°") -> "$value $unit"
        unit == "%" -> "$value %"
        else -> "$value $unit"
    }

    /** The main state line of a tile. */
    @Suppress("detekt.CyclomaticComplexMethod", "detekt.LongMethod")
    fun state(e: HaEntity): String {
        return ""
    }

    /** The value a sensor tile shows large: the number, or the word. */
    fun value(e: HaEntity): String = when (HaDomains.kindOf(e)) {
        HaKind.SENSOR -> if (e.isUnavailable) w(HaWord.UNAVAILABLE) else e.numeric?.let { number(it) } ?: e.state.replaceFirstChar { c -> c.uppercase() }
        HaKind.WEATHER -> e.weatherTemperature?.let { number(it) } ?: state(e)
        else -> state(e)
    }

    /** What a tile types when tapped. */
    fun insert(e: HaEntity, format: HaInsertFormat, name: String = e.friendlyName): String {
        return ""
    }

    private fun onOff(state: String) = if (state == "on") w(HaWord.ON) else w(HaWord.OFF)

    private fun coverState(e: HaEntity): String {
        return ""
    }

    private fun lockState(state: String) = when (state) {
        "locked" -> w(HaWord.LOCKED)
        "unlocked" -> w(HaWord.UNLOCKED)
        "locking" -> w(HaWord.LOCKING)
        "unlocking" -> w(HaWord.UNLOCKING)
        "jammed" -> w(HaWord.JAMMED)
        "open" -> w(HaWord.OPEN)
        else -> state
    }

    private fun alarmState(state: String) = when (state) {
        "disarmed" -> w(HaWord.DISARMED)
        "armed_home" -> w(HaWord.ARMED_HOME)
        "armed_away" -> w(HaWord.ARMED_AWAY)
        "armed_night" -> w(HaWord.ARMED_NIGHT)
        "armed_vacation" -> w(HaWord.ARMED_VACATION)
        "armed_custom_bypass" -> w(HaWord.ARMED_CUSTOM)
        "arming" -> w(HaWord.ARMING)
        "disarming" -> w(HaWord.DISARMING)
        "pending" -> w(HaWord.PENDING)
        "triggered" -> w(HaWord.TRIGGERED)
        else -> state
    }

    private fun cameraState(state: String) = when (state) {
        "idle" -> w(HaWord.IDLE)
        "recording" -> w(HaWord.ACTIVE)
        "streaming" -> w(HaWord.ACTIVE)
        else -> state
    }

    /** Binary sensors read by device class: a door is open or closed, motion is detected or clear. */
    private fun personState(state: String) = when (state) {
        "home" -> w(HaWord.HOME)
        "not_home" -> w(HaWord.AWAY)
        else -> state.replaceFirstChar { it.uppercase() }
    }

    companion object {
        private const val MAX_FRACTION = 2
        private const val PERCENT = 100
        private const val BIG = 1000.0
        private const val MEDIUM = 100.0
        private const val DECIMAL = 10.0
    }
}
