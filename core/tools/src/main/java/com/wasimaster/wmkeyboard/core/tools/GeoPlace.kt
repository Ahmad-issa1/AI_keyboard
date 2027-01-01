package com.wasimaster.wmkeyboard.core.tools

/** One geocoding hit: a place the user can pick, with its own time zone when the geocoder names one. */
data class GeoPlace(
    val name: String,
    /** Region + country for disambiguation, e.g. "Dhaka Division, Bangladesh". */
    val region: String,
    val latitude: Float,
    val longitude: Float,
    /** The place's tz id ("Asia/Dhaka"), when the geocoder names one; the world clock's online search needs it. */
    val timezone: String? = null,
)
