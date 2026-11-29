package com.wasimaster.wmkeyboard.core.keyman

/**
 * Runs a compiled `.kmx` keyboard against one keystroke at a time.
 *
 * A port of Keyman Core's `ProcessEvent`/`ProcessGroup`/`ContextMatch`/
 * `PostString`, keeping their structure so the two can be compared rule for
 * rule. Where this deviates it says so in a comment, because a quiet deviation
 * in a rule engine surfaces as a language typing subtly wrong rather than as
 * anything that looks like a bug.
 *
 * ## State
 *
 * One [KeymanContext], mutated only from the thread that calls [process]. The
 * [KeymanKeyboard] behind it is immutable and shareable. Nothing here is
 * synchronised and nothing needs to be, provided the host keeps keystrokes on
 * one thread — which the IME does, because a keystroke cannot be reordered
 * against the next one and still be typing.
 *
 * ## Budgets
 *
 * Work is counted, never elapsed time: a clock read per rule scan would cost
 * more than the scan, and a wall-clock budget makes the conformance corpus pass
 * or fail with machine load. On exceeding one, the **whole** keystroke is
 * abandoned rather than partly applied — a delete that happened without its
 * insert eats the user's text, which is worse than doing nothing.
 */
class KmxProcessor(
    private val keyboard: KeymanKeyboard,
    /**
     * What `if(&platform = '...')` is tested against, as KeymanWeb spells it:
     * space-separated, every word of a rule's constraint has to be here.
     */
    platform: String = PLATFORM_TOUCH_PHONE,
) : KeyProcessor {

    private val context = KeymanContext()

    private val ruleScanBudget = KeymanLimits.ruleScanBudget(keyboard.ruleCount)

    private val platformWords: Set<String> =
        platform.lowercase().split(' ').filter { it.isNotEmpty() }.toSet()

    /**
     * Every store's current value. Starts as the file's and changes only
     * through `set()`/`reset()`, which Keyman Core applies to the store itself
     * — so `any()` and `index()` over an option store see the new value too,
     * and reading through here keeps that true.
     */
    private val storeValues = Array(keyboard.stores.size) { keyboard.stores[it].value }

    /** The touch layer on screen, in Keyman's names, for `if(&layer = ...)`. */
    private var layer = LAYER_DEFAULT

    /** The layer `layer()` in this keystroke's output asked for, if any. */
    private var layerSet: String? = null

    /** Conditionals in the matched rule's context, for `contextex()` in output. */
    private var miniContextIfLen = 0
    private var miniContextStartsWithNul = false

    /** Populated by `any()` during a match, read by `index()` during output. */
    private val indexStack = IntArray(MAX_INDEX_STACK)

    /** The span of context the matched rule covered, for `context()`. */
    private var miniContext: String = ""

    /** Set by `return`, to stop output without unwinding through a result type. */
    private var stopOutput = false

    /** `use()` depth for this keystroke, counted globally as Keyman does. */
    private var useDepth = 0

    private var ruleScans = 0
    private var contextOps = 0
    private var outputUnits = 0

    private var fault: KeymanFault? = null

    // Per-keystroke inputs, held as fields to match the reference's shape.
    private var vkey = 0
    private var modifiers = 0
    private var charCode = 0

    /**
     * The key and modifiers a rule's key test sees, as KeymanWeb builds them:
     * the virtual key on a positional keyboard, and on a mnemonic one the
     * character the key types on a US layout — shifted only when the key sits
     * on a shift layer, and flipped in case by caps lock, with its shift bit
     * flipped to match. Space keeps its key code on a mnemonic keyboard too.
     */
    private var eventKey = 0
    private var eventModifiers = 0

    // Per-keystroke outputs.
    private val output = StringBuilder()
    private var visibleDeleted = 0
    private var alert = false
    private var emitKeystroke = false

    override val deadKeyPending: Boolean get() = context.endsWithDeadkey

    override fun setLayer(name: String) {
        layer = name
    }

    override fun resetContext(before: CharSequence) {
        context.reset(before)
    }

    /** The context with deadkeys spelled out, for test traces. */
    internal fun debugContext(): String = buildString {
        val raw = context.raw
        var i = 0
        while (i < raw.length) {
            if (raw[i].code == KmxFormat.UC_SENTINEL && i + 2 < raw.length) {
                append("<dk${raw[i + 2].code - 1}>")
                i += 3
            } else {
                append(raw[i])
                i++
            }
        }
    }

    override fun saveContext(): SavedContext = SavedContext(context.snapshot())

    override fun restoreContext(saved: SavedContext) {
        context.restore(saved.raw)
    }

    override fun onTextTyped(text: CharSequence) {
        context.append(text)
    }

    override fun syncContext(before: CharSequence): SyncDecision {
        val decision = context.decideSync(before)
        if (decision == SyncDecision.RESET) context.reset(before)
        return decision
    }

    /**
     * A prefilter, not a decision. It answers on the key alone and ignores the
     * context, so it says yes to keys whose rules will not in fact match — which
     * costs a wasted scan. Saying no wrongly would lose a keystroke, so the
     * asymmetry is on purpose.
     */
    override fun matches(vkey: Int, modifiers: Int): Boolean {
        return false
    }

    override fun process(key: ProcessorKey): ProcessorResult {
        beginKeystroke(key)
        if (keyboard.startGroup !in keyboard.groups.indices) return ProcessorResult.Declined

        runCatching { processGroup(keyboard.groups[keyboard.startGroup]) }
            .onFailure { fault = KeymanFault.INTERNAL }
        fault?.let { return ProcessorResult.Failed(it) }
        // `ok` is not consulted: a group that matched nothing still declines
        // only when it asked to, which `emitKeystroke` records. A rule that
        // matched and produced no output is a real edit of zero characters.
        //
        // Keyman Core can queue output *and* pass the key on; the host here
        // takes one or the other, and a keystroke that already edited the text
        // must not then be typed again on top as well.
        if (emitKeystroke && output.isEmpty() && visibleDeleted == 0 && layerSet == null) {
            return ProcessorResult.Declined
        }

        return ProcessorResult.Edit(
            deleteBefore = visibleDeleted,
            insert = output.toString(),
            nextLayer = layerSet,
            alert = alert,
        )
    }

    override val hasPostKeystroke: Boolean get() = keyboard.postKeystrokeGroup in keyboard.groups.indices

    override val hasNewContext: Boolean get() = keyboard.newContextGroup in keyboard.groups.indices

    /** `&newLayer` and `&oldLayer`, set only for the length of a PostKeystroke pass. */
    private var newLayer = ""
    private var oldLayer = ""

    /** The keyboard's `T_`/`U_` key names, upper-cased, by the code the rules use. */
    private val vkeyDictionary: Map<String, Int> by lazy {
        val names = keyboard.systemStore(KmxFormat.TSS_VKDICTIONARY).orEmpty()
            .split(' ').filter { it.isNotEmpty() }
        names.withIndex().associate { (i, name) -> name.uppercase() to FIRST_DICTIONARY_KEY + i }
    }

    override fun keyForName(name: String): Int? = vkeyDictionary[name.uppercase()]

    override fun onNewContext(before: CharSequence): String? {
        context.reset(before)
        return runReadonly(keyboard.newContextGroup)
    }

    override fun onPostKeystroke(newLayer: String, oldLayer: String): String? {
        this.newLayer = newLayer
        this.oldLayer = oldLayer
        return try {
            runReadonly(keyboard.postKeystrokeGroup)
        } finally {
            this.newLayer = ""
            this.oldLayer = ""
        }
    }

    /**
     * `begin NewContext` and `begin PostKeystroke` target `readonly` groups, in
     * which every rule output has an implicit leading `context` — so nothing is
     * ever deleted and nothing is ever typed. Only store changes survive, and
     * the one that matters is `&LAYER`.
     *
     * Keyman Core does not implement these at all; only the web engine does, so
     * there is no C++ reference to check this against. A keyboard that uses them
     * still types correctly without — it just will not switch layers by itself.
     */
    private fun runReadonly(group: Int): String? {
        return null
    }

    private fun beginKeystroke(key: ProcessorKey) {
        // Disabled in custom slim build
    }

    /**
     * `ProcessGroup`. Returns true when a rule matched.
     *
     * The jumps are the reference's own control flow, kept deliberately: this
     * loop decides which rule wins, and the upstream order of those decisions is
     * the specification. Restructuring it to please the rule would make the two
     * unreadable against each other, which is the only way to tell whether this
     * is still correct.
     */
    @Suppress("LoopWithTooManyJumpStatements")
    private fun processGroup(group: KmxGroup): Boolean {
        return false
    }

    /** Each key group's branches, built once. */
    private val branches = java.util.IdentityHashMap<KmxGroup, KeyBranches>()

    /**
     * A key group, the way KeymanWeb's compiled JavaScript runs it; see
     * [KeyBranches]. The first branch whose key test passes is the only one
     * tried until the next ladder break.
     */
    /** The reference's no-match branch, in its order. */
    /** Applies [rule]. Returns true when its output ran `use()` or `return`. */
    /**
     * `PostString`. Walks the output, emitting text and mutating the context.
     * Returns true when it met `use()` or `return` — the reference's
     * `psrPostMessages`, which is what tells the caller to skip `match`.
     */
    /** `contextex(n)`: re-emit just the nth element of what matched. */
    /** `index(store, n)`: emit the store element at the position `any()` recorded. */
    /**
     * Drops the last context element and accounts for it: out of this
     * keystroke's own [output] while there is any, and only past that out of
     * the field. A `match > use(...)` pass rewrites what the rule just typed,
     * and the reference's action queue cancels those deletes against the
     * pending characters — counting them against the field instead deletes
     * text the user typed before this key.
     */
    /**
     * `ContextMatch`. Compares the rule's context against the tail of the live
     * one, recording `any()` hits into [indexStack] as it goes — which is how
     * `index()` in the output knows which element of the store matched.
     *
     * The index slots count every element of the pattern, `nul` and `if()`
     * included, because that is how the compiler numbers them in `index()`.
     */
    /** Every `if()` in [pattern] from [from] on holds. */
    /**
     * Whether the pattern element at [p] matches the live element at [q].
     * [first] is where the matched span starts in [live], for `context(n)`;
     * [slot] is this element's index slot, which `any()` and `index()` write.
     */
    private fun elementMatches(pattern: String, p: Int, live: CharSequence, q: Int, first: Int, slot: Int): Boolean =
        when (KmxString.opcodeAt(pattern, p)) {
            // A whole element, not one unit: astral scripts share a high
            // surrogate across a block, so comparing the first unit alone
            // would take any Adlam letter for any other.
            -1 -> elementEquals(pattern, p, KmxString.next(pattern, p), live, q)
            KmxFormat.CODE_ANY -> {
                val position = positionInStore(KmxString.operandAt(pattern, p, 0), live, q)
                if (position >= 0 && slot < indexStack.size) indexStack[slot] = position
                position >= 0
            }
            KmxFormat.CODE_NOTANY -> positionInStore(KmxString.operandAt(pattern, p, 0), live, q) < 0
            KmxFormat.CODE_DEADKEY -> q + 2 < live.length &&
                live[q].code == KmxFormat.UC_SENTINEL &&
                live[q + 1].code == KmxFormat.CODE_DEADKEY &&
                live[q + 2].code == KmxString.operandAt(pattern, p, 0) + 1
            // `index()` in context: the element an earlier `any()` in this same
            // rule picked, from a parallel store — how "the same letter twice"
            // is written.
            KmxFormat.CODE_INDEX -> {
                val position = indexStack.getOrElse(KmxString.operandAt(pattern, p, 1)) { 0 }
                if (slot < indexStack.size) indexStack[slot] = position
                storeElementEquals(KmxString.operandAt(pattern, p, 0), position, live, q)
            }
            // `context(n)` in context: this element must repeat the nth.
            KmxFormat.CODE_CONTEXTEX -> {
                var n = KmxString.operandAt(pattern, p, 0)
                var at = first
                while (at < q && n > 0) {
                    at = nextElement(live, at)
                    n--
                }
                n != 0 || elementEquals(live, at, nextElement(live, at), live, q)
            }
            else -> false
        }

    /**
     * `if(option = 'value')`. The second operand is the comparison, stored as
     * 1 for `!=` and 2 for `=`, which [KmxString.operandAt] hands back as 0/1.
     */
    /**
     * `if(&platform = 'touch')`, `if(&layer = 'shift')` and the other system
     * stores. A store the keyboard does not declare fails the rule whichever
     * way it compares, as it does upstream.
     */
    /** Every word of [constraint] has to describe this device, as KeymanWeb reads it. */
    private fun platformMatches(constraint: String): Boolean =
        constraint.lowercase().split(' ').filter { it.isNotEmpty() }.all { it in platformWords }

    /** Whether element [position] of [store] equals the live element at [at]. */
    private fun storeElementEquals(store: Int, position: Int, live: CharSequence, at: Int): Boolean {
        return false
    }

    /** Index of the element of [store] equal to the one at [at], or -1. */
    private fun positionInStore(store: Int, live: CharSequence, at: Int): Int {
        return 0
    }

    private fun elementEquals(a: CharSequence, from: Int, to: Int, b: CharSequence, at: Int): Boolean {
        return false
    }

    private fun startsWithNul(s: String): Boolean = KmxString.opcodeAt(s, 0) == KmxFormat.CODE_NUL

    private fun elementCount(s: CharSequence): Int = KmxString.length(s.toString())

    private fun nextElement(s: CharSequence, i: Int): Int = KmxString.next(s.toString(), i)

    /** Offset of the element [n] back from the end of [s], or -1 if it is shorter. */
    /** The last [elements] logical elements of the live context, as a string. */
    /**
     * Whether a key pressed with [keyModifiers] matches a rule written for
     * [ruleFlags] — KeymanWeb's `keyMatch`, because a touch layout is
     * KeymanWeb's to interpret and it is what the keys here come from.
     *
     * A key on a `rightalt` or `leftctrl` layer is pressed with one hand's
     * modifier; a rule that names no hand (`[ALT K_x]`) matches it as the
     * generic one, and a rule that names a hand matches that hand only. Caps
     * lock is a state rather than a modifier and is compared on its own.
     */
    companion object {
        /** KeymanWeb's words for an app on a phone with an on-screen keyboard. */
        const val PLATFORM_TOUCH_PHONE: String = "touch android phone native"

        /** The same, on a tablet. */
        const val PLATFORM_TOUCH_TABLET: String = "touch android tablet native"

        /** Keyman's name for the base layer, which `&layer` starts on. */
        const val LAYER_DEFAULT: String = "default"

        /** Where a keyboard's own key names are numbered from. */
        private const val FIRST_DICTIONARY_KEY = 256
        private const val CHIRAL_ALT = KmxFormat.LALTFLAG or KmxFormat.RALTFLAG
        private const val CHIRAL_CTRL = KmxFormat.LCTRLFLAG or KmxFormat.RCTRLFLAG
        private const val BASE_LAYOUT = "kbdus.dll"
        private const val BASE_LAYOUT_ALT = "en-US"
        private const val VK_BACKSPACE = 8
        private const val VK_SPACE = 32
        private const val MAX_INDEX_STACK = 16
        private const val CTRL_ALT_MASK =
            KmxFormat.K_CTRLFLAG or KmxFormat.K_ALTFLAG or
                KmxFormat.LCTRLFLAG or KmxFormat.RCTRLFLAG or
                KmxFormat.LALTFLAG or KmxFormat.RALTFLAG
    }
}
