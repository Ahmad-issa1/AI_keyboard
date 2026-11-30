package com.wasimaster.wmkeyboard.core.tools.calendar

import android.content.Context
import java.util.Locale

/** One holiday on one day of the Calendar tool (#1589). */
data class Holiday(
    /** In English. */
    val name: String,
    /** In the country's own language, or blank where that is English or not known. */
    val localName: String,
    /** A public holiday for the whole country; otherwise a religious or optional day. */
    val public: Boolean,
    /**
     * The date was worked out from a religious or lunar calendar, so where the
     * day is kept it can fall a day either side of it.
     */
    val mayShift: Boolean,
)

/** A country's holidays, every year the app has them for. */
class CountryHolidays(
    val country: String,
    /** The language [Holiday.localName] is in, or blank. */
    val language: String,
    val days: Map<EventDate, List<Holiday>>,
) {
    /** The last year with a public holiday in it; a few countries are only known a year ahead. */
    val lastYear: Int = days.entries.filter { (_, list) -> list.any { it.public } }.maxOfOrNull { it.key.year } ?: 0
}

/**
 * The holidays in `assets/holidays/holidays.tsv`, which
 * `scripts/build_holidays.py` builds from the MIT-licensed `holidays` package
 * and describes the format of. Nothing is fetched: the dates are in the app.
 */
object Holidays {

    const val ASSET = "holidays/holidays.tsv"

    /** The codes of every country the app has holidays for. Reads the file, so not on the main thread. */
    fun countries(context: Context): List<String> =
        context.assets.open(ASSET).bufferedReader().useLines { countriesIn(it) }

    /** [country]'s holidays, or null when the app has none for it. Reads the file, so not on the main thread. */
    fun load(context: Context, country: String): CountryHolidays? =
        context.assets.open(ASSET).bufferedReader().useLines { parse(it, country) }

    /** The country holidays are shown for: the one picked, or while none is, the phone's own region. */
    fun countryFor(picked: String, phoneRegion: String?): String =
        picked.trim().ifEmpty { phoneRegion.orEmpty() }.uppercase(Locale.ROOT)

    internal fun countriesIn(lines: Sequence<String>): List<String> =
        lines.filter { it.startsWith(COUNTRY_LINE) }.mapNotNull { it.split('\t').getOrNull(1) }.toList()

    internal fun parse(lines: Sequence<String>, country: String): CountryHolidays? {
        return null
    }

    /** `=MMDD` for a date that never moves, else an entry a year from the first one. */
    private fun datesIn(text: String, years: IntRange): List<EventDate> =
        if (text.startsWith('=')) {
            years.mapNotNull { dateOf(it, text.drop(1)) }
        } else {
            text.split(',').flatMapIndexed { index, entry ->
                val year = years.first + index
                if (entry.isEmpty() || year > years.last) emptyList() else entry.split('+').mapNotNull { dateOf(year, it) }
            }
        }

    private fun dateOf(year: Int, monthDay: String): EventDate? {
        return null
    }

    private const val COUNTRY_LINE = "C\t"
    private const val HOLIDAY_FIELDS = 4
    private const val MONTH_DAY = 4
}
