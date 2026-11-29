package com.wasimaster.wmkeyboard.core.keyman

import com.wasimaster.wmkeyboard.core.layout.FlickDirection
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.layout.KeymanTarget
import com.wasimaster.wmkeyboard.core.layout.LayerSpec
import com.wasimaster.wmkeyboard.core.layout.LayoutLayer
import com.wasimaster.wmkeyboard.core.layout.LayoutMessage
import com.wasimaster.wmkeyboard.core.layout.LayoutSpec
import com.wasimaster.wmkeyboard.core.layout.repair

/**
 * Turns a Keyman touch layout into a [LayoutSpec].
 *
 * The grid, and every key's Keyman identity. What each key *types* comes from
 * the keyboard's rules, which is why an ordinary key converts to
 * [KeyAction.KeymanKey] carrying the key the rules know it as rather than to a
 * text key carrying its cap: the cap and the output agree on a positional
 * keyboard and disagree on a mnemonic one, and only the engine knows which this
 * is. The same goes for the keys behind a long press, a flick or a repeated tap — in Keyman
 * those are keys too, with their own ids and layers.
 *
 * ## Layers
 *
 * Every layer is kept, under the name [KeymanLayers.specKey] gives it: Keyman's
 * `default`, `numeric` and `symbol` become our letters and two symbol pages,
 * and everything else keeps its own id behind a prefix, so a keyboard that
 * calls a layer `symbols` or `number` cannot land on one of ours.
 *
 * Keyman's `shift` and `caps` layers stay whole rather than being folded into
 * per-key shift labels. A shift layer is its own set of keys — in a good third
 * of the corpus with different ids, layers, long presses and flicks from the
 * keys under them — so the keyboard shows the author's shift grid while shift
 * is on, and our shift and caps-lock keys are what reach it.
 */
object TouchLayoutConverter {

    /**
     * Converts [doc], binding the result to [keyboardId] so the runtime can find
     * the rules. Never throws; an unusable document comes back as a fault.
     */
    fun convert(
        doc: KeymanTouchLayout,
        keyboardId: String,
        displayName: String,
    ): KeymanResult<ConvertedKeymanLayout> {
        val platform = doc.preferred()
            ?: return KeymanResult.Failure(KeymanFault.TOUCH_LAYOUT_EMPTY)
        if (platform.layer.isEmpty()) return KeymanResult.Failure(KeymanFault.TOUCH_LAYOUT_EMPTY)

        val report = Report()
        val converted = LinkedHashMap<String, LayerSpec>()
        val layerNames = platform.layer.map { it.id.lowercase() }.toSet() + MODIFIER_LAYER_NAMES
        for (layer in platform.layer) {
            val name = KeymanLayers.specKey(layer.id)
            // A second layer under one id is a file error upstream; the first
            // one is what KeymanWeb finds when it looks the id up.
            if (name in converted) continue
            val rows = layer.row.map { row -> convertRow(row, layer.id, layerNames, report) }
                .filter { it.isNotEmpty() }
            if (rows.isEmpty()) continue
            converted[name] = LayerSpec(rows = rows, keymanFrames = framesOf(layer))
        }
        if (LayoutLayer.LETTERS.key !in converted) {
            // Everything downstream assumes a letters layer exists: `compile`
            // falls back to it and `repair` guarantees delete, space and enter
            // on it. A Keyman layout whose base layer is called something else
            // would otherwise convert into a grid with no way in.
            return KeymanResult.Failure(KeymanFault.TOUCH_LAYOUT_EMPTY)
        }

        val spec = LayoutSpec(
            id = "asset_kmn_$keyboardId",
            name = displayName.ifBlank { keyboardId },
            langId = "",
            layers = retargetShiftKeys(converted),
        )

        // Repair here rather than leaving it to the loader, the same way
        // `ForeignLayouts.finish` does. Some Keyman keyboards genuinely ship a
        // symbols layer with no key back to the letters, and a few ship no
        // spacebar; both are fine under Keyman's own renderer, which always
        // draws its own frame, and both strand the user under ours. Running the
        // existing pass reuses rules that are already tested instead of
        // reimplementing them, and it makes "a converted layout never needs
        // repair" true by construction — which is the invariant every committed
        // asset is held to.
        val repaired = spec.repair()
        return KeymanResult.Success(
            ConvertedKeymanLayout(repaired.spec, report.toReport(), repaired.repairNotes),
        )
    }

    /**
     * Turns the keys that switch to Keyman's `shift` and `caps` layers into our
     * own shift and caps-lock keys, and the keys on those layers that lead back
     * to the letters into our shift key.
     *
     * Shift here is state, not a place: the service draws the `shift` grid
     * while shift is on, releases it after a key the way every other layout
     * does, and locks it on a double tap. A Keyman layer switch left pointing at
     * `shift` would bypass all of that and strand the user on a grid our shift
     * key does not know it is on.
     */
    private fun retargetShiftKeys(layers: Map<String, LayerSpec>): Map<String, LayerSpec> {
        return emptyMap()
    }

    private fun convertRow(
        row: TouchRow,
        layerId: String,
        layerNames: Set<String>,
        report: Report,
    ): List<Key> {
        return emptyList()
    }

    /**
     * [convertShape], and the count of repeated-tap cycles it could not keep.
     * Counted here rather than on each path because most paths lose a cycle
     * without meaning to: a frame key or a layer switch returns before the
     * cycle is looked at. Those are mostly `*123*` keys that cycle through the
     * symbol pages, which KeymanWeb credits to the first key even after its tap
     * has put another page under the finger, and ours cannot.
     */
    private fun convertKey(k: TouchKey, layerId: String, layerNames: Set<String>, report: Report): Key? {
        return null
    }

    /**
     * What this layer's space, backspace and enter say beyond being ours: the
     * modifiers their `layer` gives them where that differs from the layer's
     * own, and their `nextlayer`. Null when none says anything, which is most.
     */
    private fun framesOf(layer: TouchLayer): Map<String, KeymanTarget>? {
        return null
    }

    /** The names a cap may not be printed as, for [convertKeyForTest]. */
    internal fun layerNamesOf(platform: TouchPlatform): Set<String> =
        platform.layer.map { it.id.lowercase() }.toSet() + MODIFIER_LAYER_NAMES

    /** One touch key as [convert] makes it, before the shift retargeting. For the KeymanWeb conformance harness. */
    internal fun convertKeyForTest(k: TouchKey, layerId: String, layerNames: Set<String>): Key? =
        convertKey(k, layerId, layerNames, Report())

    /** A layer's frame-key metadata as [convert] records it. For the KeymanWeb conformance harness. */
    internal fun framesForTest(layer: TouchLayer): Map<String, KeymanTarget> = framesOf(layer).orEmpty()

    /** One long-press or flick subkey as [convert] makes it. For the KeymanWeb conformance harness. */
    internal fun convertGestureForTest(sub: TouchKey, layerId: String): Pair<String, KeymanTarget?>? =
        gestureKey(sub, layerId)

    /**
     * Whether pressing [k] can type anything in KeymanWeb, which runs every key
     * through the rules and its default output before any layer switch. A `U_`
     * key types its code points and a `T_` key whatever a rule says, so either
     * can be a key that types and then switches — `U_0073` with a `nextlayer`
     * back to the letters. Only a `K_` key with no US character (shift, the
     * option keys, the layer-switch codes) is a layer switch and nothing else.
     */
    /** True for the `sp` values KeymanWeb draws as frame keys. */
    /**
     * The Keyman key [k] is, as the rules will see it: a US virtual key, or the
     * author's own `T_`/`U_` name for the engine to look up. The modifiers are
     * those of the key's `layer` attribute, else of the layer it sits on — both
     * read the way KeymanWeb reads a layer name. Null for a key with no id.
     */
    private class LongPress(val labels: List<String>, val targets: List<KeymanTarget>)

    private class Flicks(val labels: Map<FlickDirection, String>, val targets: Map<FlickDirection, KeymanTarget>)

    /**
     * Long-press subkeys, each as the text to show and the key it is. Entries
     * with nothing to show are dropped together with their key, so the two
     * lists stay parallel — that alignment is how a pick finds its key.
     */
    /**
     * A key's repeated-tap cycle, each step as the text to show and the key it
     * is, parallel like [convertGestures]. All or nothing: a step with nothing
     * to show dropped on its own would move every later step onto the wrong
     * tap, so the whole cycle goes, and [convertKey] counts it.
     */
    /**
     * Keyman's eight compass flicks map one to one onto [FlickDirection] since
     * the diagonals arrived (issue #410). A name that is none of the eight is
     * dropped and counted rather than rounded to a neighbour — a flick the
     * user aims one way landing on another key's output is a worse outcome
     * than the gesture doing nothing.
     */
    /**
     * A gesture's subkey as (what to show, the key it is). The key carries its
     * own no-rules fallback in [KeymanTarget.text] where that is not simply what
     * it shows, since a popup entry has no [Key.output] of its own. Null when
     * there is nothing to show.
     */
    private fun gestureKey(sub: TouchKey, layerId: String): Pair<String, KeymanTarget?>? {
        return null
    }

    /** What a modifier cap we have no key for reads as on a layer switch: `*AltGr*` as "AltGr". */
    private fun switchCap(text: String?): String =
        text?.trim('*')?.takeIf { it.isNotBlank() && it.lowercase() !in MODIFIER_LAYER_NAMES } ?: "⌨"

    /** `U_0259` or `U_0041_0301` to the text it emits, or null. */
    /**
     * The [Special] a cap names, whether or not the author starred it.
     *
     * The format documents these as `*ZWNJ*`, but a good number of keyboards in
     * the corpus write plain `ZWNJ`, `rlm` or `LRM` instead. Unrecognised, those
     * become the key's visible label — a word sitting on a key where a character
     * belongs, and no zero-width joiner actually typed.
     */
    private class Special(
        val label: String,
        val action: KeyAction?,
        /** What the key commits, when that differs from its cap. */
        val output: String? = null,
    )

    private class Frame(val label: String, val action: KeyAction)

    /** The frame keys a layer may say more about; see [framesOf]. */
    private val FRAME_IDS = setOf("K_SPACE", "K_BKSP", "K_ENTER")

    /** Frame keys that are a layer switch when the author gave them a target. */
    private val LAYER_FRAME_IDS = setOf("K_SHIFT", "K_CAPS", "K_LOPT", "K_ROPT", "K_NUMLOCK")

    /**
     * Keys whose identity is their id, whatever cap the author gave them. These
     * are the ones `repair` insists a layout has, so getting one wrong does not
     * produce a slightly odd keyboard — it produces one that cannot be enabled.
     */
    private val FRAME_KEYS: Map<String, Frame> = mapOf(
        "K_SPACE" to Frame(" ", KeyAction.Space),
        "K_BKSP" to Frame("⌫", KeyAction.Delete),
        "K_ENTER" to Frame("⏎", KeyAction.Enter),
        "K_SHIFT" to Frame("⇧", KeyAction.Shift),
        "K_CAPS" to Frame("⇪", KeyAction.CapsLock),
        "K_LOPT" to Frame("🌐", KeyAction.LanguageSwitch),
        "K_TAB" to Frame("⇥", KeyAction.SendKey(KEYCODE_TAB)),
    )

    /** `KeyEvent.KEYCODE_TAB`, spelled out so this module needs no Android import. */
    private const val KEYCODE_TAB = 61

    /** Layer ids Keyman defines that a key may also be capped with. */
    private val MODIFIER_LAYER_NAMES = setOf(
        "default", "shift", "caps", "ctrl", "alt", "ctrlshift", "altshift",
        "ctrlalt", "ctrlaltshift", "rightalt", "rightalt-shift", "numeric", "symbol",
    )

    /**
     * The `*Special*` labels, which Keyman renders from a private-use icon font
     * we do not ship. Each maps to our own action and our own cap, so a
     * converted keyboard's shift key looks like every other shift key here.
     *
     * A null action means we have no equivalent; the key becomes a spacer and
     * is counted, rather than being drawn with a label the user cannot act on.
     */
    private val SPECIAL_KEYS: Map<String, Special> = buildMap {
        for (t in listOf("*Shift*", "*Shifted*")) put(t, Special("⇧", KeyAction.Shift))
        for (t in listOf("*ShiftLock*", "*ShiftedLock*", "*Caps*")) {
            put(t, Special("⇪", KeyAction.CapsLock))
        }
        for (t in listOf("*BkSp*", "*LTRBkSp*", "*RTLBkSp*")) put(t, Special("⌫", KeyAction.Delete))
        for (t in listOf("*Enter*", "*LTREnter*", "*RTLEnter*")) put(t, Special("⏎", KeyAction.Enter))
        put("*Menu*", Special("🌐", KeyAction.LanguageSwitch))
        put("*ABC*", Special("ABC", KeyAction.Letters))
        put("*abc*", Special("abc", KeyAction.Letters))
        put("*123*", Special("?123", KeyAction.Symbols))
        put("*Numeral*", Special("?123", KeyAction.Symbols))
        put("*Symbol*", Special("=\\<", KeyAction.Symbols))
        put("*Currency*", Special("$", KeyAction.Symbols))
        // Invisible and width-varying characters. Each commits its own code
        // point, not a plain space: an earlier version routed every one of
        // these to KeyAction.Space, so a no-break space key typed U+0020 and the
        // distinction the key exists for was silently lost.
        //
        // Caps follow the convention the shipped layouts already use for
        // joiners — a dotted circle either side of the mark — rather than
        // spelling the name out, which reads as a word on a key.
        put("*Sp*", Special(" ", KeyAction.Space))
        put("*NBSp*", Special("⍽", KeyAction.Text, output = "\u00A0"))
        put("*NarNBSp*", Special("⍽", KeyAction.Text, output = "\u202F"))
        put("*EnQ*", Special("␣", KeyAction.Text, output = "\u2000"))
        put("*EmQ*", Special("␣", KeyAction.Text, output = "\u2001"))
        put("*EnSp*", Special("␣", KeyAction.Text, output = "\u2002"))
        put("*EmSp*", Special("␣", KeyAction.Text, output = "\u2003"))
        put("*PunctSp*", Special("␣", KeyAction.Text, output = "\u2008"))
        put("*ThSp*", Special("␣", KeyAction.Text, output = "\u2009"))
        put("*HSp*", Special("␣", KeyAction.Text, output = "\u200A"))
        put("*ZWSp*", Special("␣", KeyAction.Text, output = "\u200B"))
        for (t in listOf("*ZWNJ*", "*ZWNJiOS*", "*ZWNJAndroid*", "*ZWNJGeneric*")) {
            put(t, Special("◌│◌", KeyAction.Text, output = "\u200C"))
        }
        put("*ZWJ*", Special("◌‿◌", KeyAction.Text, output = "\u200D"))
        put("*WJ*", Special("◌⁀◌", KeyAction.Text, output = "\u2060"))
        put("*CGJ*", Special("◌⌇◌", KeyAction.Text, output = "\u034F"))
        put("*LTRM*", Special("◌→", KeyAction.Text, output = "\u200E"))
        put("*RTLM*", Special("←◌", KeyAction.Text, output = "\u200F"))
        put("*SH*", Special("◌-◌", KeyAction.Text, output = "\u00AD"))
        put("*HTab*", Special("⇥", KeyAction.SendKey(KEYCODE_TAB)))
        // No equivalent: hiding the keyboard is the system's gesture here, and
        // the desktop modifier caps have no meaning on a touch grid.
        for (t in listOf("*Hide*", "*Tab*", "*TabLeft*", "*AltGr*", "*Alt*", "*Ctrl*",
            "*LAlt*", "*RAlt*", "*LCtrl*", "*RCtrl*")) {
            put(t, Special("", null))
        }
    }

    /**
     * Bare spellings the corpus uses for keys the format wants starred, keyed
     * lowercase. Only the unambiguous ones: a cap of "shift" could plausibly be
     * a word someone meant to show, while "zwnj" could not.
     */
    private val SPECIAL_BY_BARE_NAME: Map<String, Special> by lazy {
        // Only names no language writes on a key. `sh` is a digraph before it
        // is the soft hyphen's name, `sp` a syllable, `abc` and `123` plausible
        // caps — reading those as specials put a soft hyphen on a key that
        // types "sh".
        buildMap {
            for (name in listOf("*ZWNJ*", "*ZWNJiOS*", "*ZWNJAndroid*", "*ZWNJGeneric*", "*ZWJ*", "*ZWSp*",
                "*NBSp*", "*NarNBSp*", "*LTRM*", "*RTLM*", "*BkSp*", "*Shift*", "*Enter*")) {
                put(name.trim('*').lowercase(), SPECIAL_KEYS.getValue(name))
            }
            put("lrm", SPECIAL_KEYS.getValue("*LTRM*"))
            put("rlm", SPECIAL_KEYS.getValue("*RTLM*"))
        }
    }

    /** The `sp` values that mean "leave a gap here" rather than "type". */
    private val HOLLOW_KEYS = setOf(KeymanKeySp.SPACER, KeymanKeySp.BLANK)

    private const val DEFAULT_PAD = 5f
    private const val MIN_WIDTH = 0.1f
    private const val MAX_WIDTH = 12f

    private class Report {
        var droppedMultitaps = 0
        var droppedFlicks = 0
        var droppedSpecial = 0
        var droppedUnknown = 0
        var unmappedIds = 0

        fun toReport() = KeymanConversionReport(
            droppedMultitaps = droppedMultitaps,
            droppedDiagonalFlicks = droppedFlicks,
            droppedSpecialKeys = droppedSpecial,
            droppedBlankKeys = droppedUnknown,
            keysWithoutVirtualKey = unmappedIds,
        )
    }
}

/** A converted layout and an honest account of what did not survive. */
data class ConvertedKeymanLayout(
    /** [LayoutSpec.langId] is deliberately blank; the caller assigns it. */
    val layout: LayoutSpec,
    val report: KeymanConversionReport,
    /**
     * What the repair pass had to add - typically a way back from a symbols
     * layer, or a spacebar. Worth showing on import: it means the upstream
     * keyboard leaned on Keyman's own frame for something ours expects the
     * layout to carry.
     */
    val repairNotes: List<LayoutMessage> = emptyList(),
)

/**
 * What the conversion could not carry across. Every field is a count rather
 * than a flag so the import screen can say how much, not just whether — a
 * keyboard that lost one diagonal flick and one that lost forty are different
 * situations for the person deciding whether to keep it.
 */
data class KeymanConversionReport(
    /**
     * Keys whose repeated-tap cycle did not survive: a cycle on a frame key or
     * a layer switch, or one with a step that has nothing to show. Cycles on
     * keys that type are kept.
     */
    val droppedMultitaps: Int = 0,
    /**
     * Flicks whose direction name is none of Keyman's eight compass points.
     * The diagonals used to land here too, until [FlickDirection] grew them
     * (issue #410); the field keeps its name so the import report and its
     * strings stay where they were.
     */
    val droppedDiagonalFlicks: Int = 0,
    /** Frame keys with no counterpart here, e.g. hide-keyboard. */
    val droppedSpecialKeys: Int = 0,
    /** Keys with neither a cap nor an id we could use. */
    val droppedBlankKeys: Int = 0,
    /** Keys that type their cap because their id named no virtual key. */
    val keysWithoutVirtualKey: Int = 0,
) {
    val isClean: Boolean
        get() = droppedMultitaps == 0 && droppedDiagonalFlicks == 0 &&
            droppedSpecialKeys == 0 && droppedBlankKeys == 0 && keysWithoutVirtualKey == 0
}
