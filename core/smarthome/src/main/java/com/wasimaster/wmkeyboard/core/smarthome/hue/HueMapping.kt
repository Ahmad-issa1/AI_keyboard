package com.wasimaster.wmkeyboard.core.smarthome.hue

import com.wasimaster.wmkeyboard.core.homeassistant.HaArea
import com.wasimaster.wmkeyboard.core.homeassistant.HaDevice
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntity
import com.wasimaster.wmkeyboard.core.homeassistant.HaEntityEntry
import com.wasimaster.wmkeyboard.core.homeassistant.HaRegistry
import com.wasimaster.wmkeyboard.core.homeassistant.HaServiceCall
import com.wasimaster.wmkeyboard.core.homeassistant.HaTime
import com.wasimaster.wmkeyboard.core.smarthome.HomeJson
import com.wasimaster.wmkeyboard.core.smarthome.arr
import com.wasimaster.wmkeyboard.core.smarthome.bool
import com.wasimaster.wmkeyboard.core.smarthome.int
import com.wasimaster.wmkeyboard.core.smarthome.num
import com.wasimaster.wmkeyboard.core.smarthome.obj
import com.wasimaster.wmkeyboard.core.smarthome.objects
import com.wasimaster.wmkeyboard.core.smarthome.prim
import com.wasimaster.wmkeyboard.core.smarthome.slug
import com.wasimaster.wmkeyboard.core.smarthome.str
import com.wasimaster.wmkeyboard.core.smarthome.strings
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Everything the bridge lists, joined: lights to their devices, devices to
 * rooms, scenes to their rooms, sensors to their devices. CLIP v2 resources
 * carry an `owner` (the device) and rooms carry `children` (devices), which
 * is how an entity finds its area.
 */
class HueModel(
    val lights: Map<String, JsonObject> = emptyMap(),
    val groupedLights: Map<String, JsonObject> = emptyMap(),
    val devices: Map<String, JsonObject> = emptyMap(),
    val rooms: Map<String, JsonObject> = emptyMap(),
    val scenes: Map<String, JsonObject> = emptyMap(),
    val sensors: Map<String, JsonObject> = emptyMap(),
) {
    /** Device id to room id, from every room's children. */
    val roomOfDevice: Map<String, String> = buildMap {
        for ((roomId, room) in rooms) {
            room.objects("children").forEach { c -> if (c.str("rtype") == "device") c.str("rid")?.let { put(it, roomId) } }
        }
    }

    /** The room a grouped light controls, from its owner. */
    fun roomOfGroupedLight(id: String): String? = groupedLights[id]?.obj("owner")?.takeIf { it.str("rtype") == "room" }?.str("rid")

    fun ownerDevice(resource: JsonObject): String? = resource.obj("owner")?.takeIf { it.str("rtype") == "device" }?.str("rid")

    /** With [resource] replaced or added in whichever map holds its type. */
    fun with(type: String, id: String, resource: JsonObject): HueModel = when (type) {
        "light" -> HueModel(lights + (id to resource), groupedLights, devices, rooms, scenes, sensors)
        "grouped_light" -> HueModel(lights, groupedLights + (id to resource), devices, rooms, scenes, sensors)
        "device" -> HueModel(lights, groupedLights, devices + (id to resource), rooms, scenes, sensors)
        "room" -> HueModel(lights, groupedLights, devices, rooms + (id to resource), scenes, sensors)
        "scene" -> HueModel(lights, groupedLights, devices, rooms, scenes + (id to resource), sensors)
        in HueMapping.SENSOR_TYPES -> HueModel(lights, groupedLights, devices, rooms, scenes, sensors + (id to resource))
        else -> this
    }

    fun without(type: String, id: String): HueModel = when (type) {
        "light" -> HueModel(lights - id, groupedLights, devices, rooms, scenes, sensors)
        "grouped_light" -> HueModel(lights, groupedLights - id, devices, rooms, scenes, sensors)
        "device" -> HueModel(lights, groupedLights, devices - id, rooms, scenes, sensors)
        "room" -> HueModel(lights, groupedLights, devices, rooms - id, scenes, sensors)
        "scene" -> HueModel(lights, groupedLights, devices, rooms, scenes - id, sensors)
        in HueMapping.SENSOR_TYPES -> HueModel(lights, groupedLights, devices, rooms, scenes, sensors - id)
        else -> this
    }

    /** The resource an event names, so a partial update can be merged over it. */
    fun find(type: String, id: String): JsonObject? = when (type) {
        "light" -> lights[id]
        "grouped_light" -> groupedLights[id]
        "device" -> devices[id]
        "room" -> rooms[id]
        "scene" -> scenes[id]
        else -> sensors[id]
    }
}

/**
 * Hue's CLIP v2 resources onto Home Assistant's domains, and a service call
 * back onto a `PUT`. Pure, like the SmartThings one.
 */
@Suppress("detekt.TooManyFunctions")
object HueMapping {

    val SENSOR_TYPES = setOf("motion", "temperature", "light_level", "device_power", "contact")

    /** The resource types a session loads, in the order it asks. */
    val LOADED_TYPES = listOf("device", "room", "light", "grouped_light", "scene") + SENSOR_TYPES

    fun entityId(type: String, id: String): String = when (type) {
        "light", "grouped_light" -> "light.hue_" + slug(id)
        "scene" -> "scene.hue_" + slug(id)
        "motion", "contact" -> "binary_sensor.hue_" + slug(id)
        else -> "sensor.hue_" + slug(id)
    }

    /** `(type, id)` of the resource an entity id came from, by looking the model up. */
    fun resourceOf(model: HueModel, entityId: String): Pair<String, String>? {
        return null
    }

    fun registry(model: HueModel): HaRegistry {
        val areas = model.rooms.map { (id, r) -> HaArea(id, r.obj("metadata")?.str("name") ?: "Room") }
        val devices = model.devices.map { (id, d) -> HaDevice(id, model.roomOfDevice[id], d.obj("metadata")?.str("name")) }
        val entries = buildList {
            for ((id, l) in model.lights) add(HaEntityEntry(entityId("light", id), deviceId = model.ownerDevice(l)))
            for ((id, _) in model.groupedLights) add(HaEntityEntry(entityId("grouped_light", id), areaId = model.roomOfGroupedLight(id)))
            for ((id, s) in model.scenes) add(HaEntityEntry(entityId("scene", id), areaId = s.obj("group")?.takeIf { it.str("rtype") == "room" }?.str("rid")))
            for ((id, s) in model.sensors) add(HaEntityEntry(entityId(s.str("type") ?: "sensor", id), deviceId = model.ownerDevice(s)))
        }
        return HaRegistry(areas = areas, devices = devices, entries = entries)
    }

    /** Every entity of the model. */
    fun entities(model: HueModel, nowSeconds: Double = HaTime.nowSeconds()): Map<String, HaEntity> = buildMap {
        for ((id, l) in model.lights) light(model, "light", id, l, nowSeconds)?.let { put(it.entityId, it) }
        for ((id, g) in model.groupedLights) {
            // Only rooms get a group light; zones and the whole-house group would double every lamp.
            if (model.roomOfGroupedLight(id) == null) continue
            light(model, "grouped_light", id, g, nowSeconds)?.let { put(it.entityId, it) }
        }
        for ((id, s) in model.scenes) scene(model, id, s, nowSeconds).let { put(it.entityId, it) }
        for ((id, s) in model.sensors) sensor(model, id, s, nowSeconds)?.let { put(it.entityId, it) }
    }

    private fun nameOf(model: HueModel, resource: JsonObject, fallback: String): String =
        resource.obj("metadata")?.str("name")
            ?: model.ownerDevice(resource)?.let { model.devices[it]?.obj("metadata")?.str("name") }
            ?: fallback

    @Suppress("detekt.CyclomaticComplexMethod")
    fun light(model: HueModel, type: String, id: String, l: JsonObject, nowSeconds: Double): HaEntity? {
        return null
    }

    private fun scene(model: HueModel, id: String, s: JsonObject, nowSeconds: Double): HaEntity {
        val room = s.obj("group")?.takeIf { it.str("rtype") == "room" }?.str("rid")?.let { model.rooms[it]?.obj("metadata")?.str("name") }
        val name = s.obj("metadata")?.str("name") ?: "Scene"
        val active = s.obj("status")?.str("active")
        return HaEntity(
            entityId = entityId("scene", id),
            state = if (active == "static" || active == "dynamic_palette") "on" else "unknown",
            attributes = JsonObject(
                buildMap {
                    put("friendly_name", JsonPrimitive(if (room != null) "$room · $name" else name))
                    room?.let { put("room", JsonPrimitive(it)) }
                },
            ),
            lastChanged = nowSeconds,
            lastUpdated = nowSeconds,
        )
    }

    @Suppress("detekt.ReturnCount")
    private fun sensor(model: HueModel, id: String, s: JsonObject, nowSeconds: Double): HaEntity? {
        return null
    }

    /** A partial update event over the resource it names: CLIP sends only the fields that changed. */
    fun merged(current: JsonObject, update: JsonObject): JsonObject {
        val out = LinkedHashMap<String, JsonElement>(current)
        for ((k, v) in update) {
            val old = out[k]
            out[k] = if (old is JsonObject && v is JsonObject) merged(old, v) else v
        }
        return JsonObject(out)
    }

    // ---- Service calls to PUT bodies --------------------------------------------

    /** The body `PUT /clip/v2/resource/light/{id}` takes for [call], or null when the call has no equivalent. */
    @Suppress("detekt.CyclomaticComplexMethod")
    fun lightBody(call: HaServiceCall, current: HaEntity?): String? {
        return null
    }

    fun sceneBody(): String = """{"recall":{"action":"active"}}"""

    private fun pctToByte(pct: Double): Int = ((pct.coerceIn(0.0, PERCENT_D) * BYTE_MAX) / PERCENT_D).roundToInt()
    private fun byteToPct(b: Double): Double = (b.coerceIn(0.0, BYTE_MAX.toDouble()) * PERCENT_D) / BYTE_MAX

    private const val PERCENT_D = 100.0
    private const val BYTE_MAX = 255
    private const val TENTH = 10.0
    private const val MIREK_MIN = 153
    private const val MIREK_MAX = 500
    private const val LUX_SCALE = 10_000.0
}
