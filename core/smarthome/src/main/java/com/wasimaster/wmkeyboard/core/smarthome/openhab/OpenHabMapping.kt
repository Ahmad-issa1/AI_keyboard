package com.wasimaster.wmkeyboard.core.smarthome.openhab

import com.wasimaster.wmkeyboard.core.homeassistant.HaArea
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntityEntry
import com.wasimaster.wmkeyboard.core.homeassistant.HaFeatures
import com.wasimaster.wmkeyboard.core.homeassistant.HaFloor
import com.wasimaster.wmkeyboard.core.homeassistant.HaRegistry
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.HaTime
import com.wasimaster.wmkeyboard.core.smarthome.arr
import com.wasimaster.wmkeyboard.core.smarthome.bool
import com.wasimaster.wmkeyboard.core.smarthome.num
import com.wasimaster.wmkeyboard.core.smarthome.obj
import com.wasimaster.wmkeyboard.core.smarthome.objects
import com.wasimaster.wmkeyboard.core.smarthome.parseJson
import com.wasimaster.wmkeyboard.core.smarthome.prim
import com.wasimaster.wmkeyboard.core.smarthome.slug
import com.wasimaster.wmkeyboard.core.smarthome.str
import com.wasimaster.wmkeyboard.core.smarthome.strings
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.roundToInt

/** One openHAB item as `GET /rest/items` lists it. */
data class OhItem(
    val name: String,
    val label: String?,
    /** `Switch`, `Dimmer`, `Color`, `Rollershutter`, `Contact`, `Number`, `Number:Temperature`, `String`, `Player`, `Group`… */
    val type: String,
    val state: String,
    val tags: Set<String>,
    val groupNames: List<String>,
    val category: String?,
    /** `stateDescription`: pattern, readOnly, min/max/step, options. */
    val stateDescription: JsonObject?,
    val commandOptions: List<Pair<String, String>>,
) {
    val displayName: String get() = label?.takeIf { it.isNotBlank() } ?: name
    val baseType: String get() = type.substringBefore(':')
    val isGroup: Boolean get() = baseType == "Group"
    val readOnly: Boolean get() = stateDescription?.bool("readOnly") == true
    val options: List<Pair<String, String>>
        get() = stateDescription?.objects("options")?.mapNotNull { o -> o.str("value")?.let { it to (o.str("label") ?: it) } }
            ?.takeIf { it.isNotEmpty() } ?: commandOptions

    fun hasTag(vararg names: String): Boolean = names.any { n -> tags.any { it.equals(n, ignoreCase = true) } }

    companion object {
        fun parse(o: JsonObject): OhItem? {
        return null
    }
    }
}

/**
 * openHAB items onto Home Assistant's domains, by item type and semantic
 * tag, and a service call back onto the command the item takes. Rooms come
 * from the semantic model: a Group tagged as a Location is an area, and an
 * item is in the first Location found walking up its groups.
 */
@Suppress("detekt.TooManyFunctions")
object OpenHabMapping {

    fun parseItems(body: String): List<OhItem> = parseJson(body).arr()?.mapNotNull { it.obj()?.let(OhItem::parse) }.orEmpty()

    fun entityId(item: OhItem): String? = domainOf(item)?.let { "$it.oh_" + slug(item.name) }

    /** The item an entity id names, from the list. */
    fun itemOf(items: Collection<OhItem>, entityId: String): OhItem? {
        return null
    }

    @Suppress("detekt.CyclomaticComplexMethod", "detekt.ReturnCount")
    fun domainOf(item: OhItem): String? {
        return null
    }

    // ---- Rooms -----------------------------------------------------------------

    /** The semantic Location tags openHAB ships, lower-cased; a group with one is a room (or a floor). */
    private val FLOOR_TAGS = setOf("floor", "groundfloor", "firstfloor", "secondfloor", "thirdfloor", "attic", "basement")
    private val BUILDING_TAGS = setOf("location", "indoor", "outdoor", "building", "house", "apartment", "summerhouse", "shed", "garage", "carport")
    private val ROOM_TAGS = setOf(
        "room", "bedroom", "kitchen", "livingroom", "bathroom", "office", "corridor", "cellar", "garden", "terrace", "patio",
        "porch", "driveway", "guestroom", "diningroom", "familyroom", "boilerroom", "laundryroom", "entry", "hall", "lobby",
        "stairway", "loft", "veranda", "garage", "basement", "attic",
    )

    private fun OhItem.locationTag(): String? = tags.map { it.lowercase() }.firstOrNull { it in ROOM_TAGS || it in FLOOR_TAGS || it in BUILDING_TAGS }

    /** Areas, floors, and each item's area. */
    fun registry(items: List<OhItem>): HaRegistry {
        val byName = items.associateBy { it.name }
        val groups = items.filter { it.isGroup }
        val rooms = groups.filter { g -> g.locationTag()?.let { it in ROOM_TAGS } == true }
        val floors = groups.filter { g -> g.locationTag()?.let { it in FLOOR_TAGS && it !in ROOM_TAGS } == true }
        val roomIds = rooms.map { it.name }.toSet()
        fun roomOf(item: OhItem, depth: Int = 0): String? {
            if (depth > MAX_GROUP_DEPTH) return null
            for (g in item.groupNames) {
                if (g in roomIds) return g
            }
            for (g in item.groupNames) {
                val parent = byName[g] ?: continue
                roomOf(parent, depth + 1)?.let { return it }
            }
            return null
        }
        fun floorOf(room: OhItem): String? = room.groupNames.firstOrNull { g -> floors.any { it.name == g } }
        return HaRegistry(
            areas = rooms.map { HaArea(it.name, it.displayName, floorId = floorOf(it)) },
            floors = floors.mapIndexed { i, f -> HaFloor(f.name, f.displayName, level = i) },
            entries = items.mapNotNull { item -> entityId(item)?.let { HaEntityEntry(it, areaId = roomOf(item)) } },
        )
    }

    // ---- Items to entities ---------------------------------------------------------

    fun entities(items: List<OhItem>, nowSeconds: Double = HaTime.nowSeconds()): Map<String, HaEntity> =
        items.mapNotNull { entity(it, nowSeconds) }.associateBy { it.entityId }

    @Suppress("detekt.CyclomaticComplexMethod", "detekt.LongMethod", "detekt.ReturnCount")
    fun entity(item: OhItem, nowSeconds: Double = HaTime.nowSeconds()): HaEntity? {
        return null
    }

    private fun deviceClassOf(item: OhItem): String? = when {
        item.hasTag("Temperature") || item.type == "Number:Temperature" -> "temperature"
        item.hasTag("Humidity") -> "humidity"
        item.hasTag("Power") || item.type == "Number:Power" -> "power"
        item.hasTag("Energy") || item.type == "Number:Energy" -> "energy"
        item.hasTag("Light") && item.baseType == "Number" -> "illuminance"
        item.hasTag("Pressure") -> "pressure"
        item.hasTag("CO2") -> "carbon_dioxide"
        item.hasTag("Voltage") -> "voltage"
        item.hasTag("Current") -> "current"
        else -> null
    }

    /** `21.5 °C` as openHAB states a quantity: the number and the unit. */
    fun splitUnit(raw: String): Pair<String, String?> {
        val trimmed = raw.trim()
        val space = trimmed.indexOf(' ')
        if (space < 0) return trimmed to null
        val value = trimmed.substring(0, space)
        if (value.toDoubleOrNull() == null) return trimmed to null
        return value to trimmed.substring(space + 1).trim().ifEmpty { null }
    }

    /** The unit a state pattern like `%.1f °C` or `%d %%` carries. */
    fun unitOfPattern(item: OhItem): String? {
        return null
    }

    // ---- Service calls to commands -------------------------------------------------

    /** The command text `POST /rest/items/{name}` takes for [call], or null for a call the item cannot take. */
    @Suppress("detekt.CyclomaticComplexMethod", "detekt.ReturnCount")
    fun command(call: HaServiceCall, item: OhItem, current: HaEntity?): String? {
        return null
    }

    /** The `openhab/items/{name}/statechanged` payload: the new state as text. */
    fun stateOfEvent(topic: String, payload: String): Pair<String, String>? {
        return null
    }

    private fun trim(v: Double): String = if (v == v.roundToInt().toDouble()) v.roundToInt().toString() else ((v * TENTH).roundToInt() / TENTH).toString()
    private fun pctToByte(pct: Double): Int = ((pct.coerceIn(0.0, PERCENT.toDouble()) * BYTE_MAX) / PERCENT).roundToInt()
    private fun byteToPct(b: Double): Double = (b.coerceIn(0.0, BYTE_MAX.toDouble()) * PERCENT) / BYTE_MAX

    private const val PERCENT = 100
    private const val BYTE_MAX = 255
    private const val TENTH = 10.0
    private const val TEXT_MAX = 255
    private const val MAX_GROUP_DEPTH = 6
}
