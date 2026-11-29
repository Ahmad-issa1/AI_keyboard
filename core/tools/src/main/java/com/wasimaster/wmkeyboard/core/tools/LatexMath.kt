package com.wasimaster.wmkeyboard.core.tools

/**
 * LaTeX math, the part of it models write (#811): `$x^2$` in a sentence,
 * `$$\frac{a}{b}$$` on a line of its own, and the usual environments
 * (`pmatrix`, `cases`, `aligned`).
 *
 * [parse] reads the source into a tree of [Node]s. Drawing it is the caller's:
 * a chat bubble lays a display formula out in two dimensions, and everything
 * that cannot ([inline] for a run of text, [plain] for a text field) writes it
 * out on one line with Unicode, `x²` and `√(x+1)`.
 *
 * The parser never fails. An answer arrives as a stream, so half a formula is
 * the normal case: an unclosed group closes at the end, a command missing its
 * argument gets an empty one, and an unknown command is drawn as its own name
 * so nothing the model wrote disappears.
 *
 * No Compose here, so it runs on the JVM under test.
 */
object LatexMath {

    /** TeX's atom classes, as far as spacing needs them. */
    enum class Kind { ORD, OP, BIN, REL, OPEN, CLOSE, PUNCT }

    sealed interface Node

    /**
     * One run of glyphs. [italic] is TeX's variable style: a single Latin or
     * lowercase Greek letter. [large] is a big operator (`\sum`, `\int`), and
     * [limits] puts its scripts over and under it in a display formula.
     */
    data class Atom(
        val text: String,
        val kind: Kind = Kind.ORD,
        val italic: Boolean = false,
        val bold: Boolean = false,
        val large: Boolean = false,
        val limits: Boolean = false,
    ) : Node

    data class Row(val items: List<Node>) : Node

    /**
     * [rule] false is a `\binom`'s stack, with no line between. [display] is
     * `\dfrac` and `\cfrac` (true: full size wherever it sits, so a continued
     * fraction does not shrink away) or `\tfrac` (false); null follows context.
     */
    data class Frac(val num: Node, val den: Node, val rule: Boolean = true, val display: Boolean? = null) : Node

    data class Root(val body: Node, val index: Node? = null) : Node

    /**
     * [limits] forces the scripts over and under ([over] for `\overset`), or
     * beside; null leaves it to the base.
     */
    data class Scripts(val base: Node, val sup: Node?, val sub: Node?, val limits: Boolean? = null) : Node

    enum class Mark { HAT, BAR, VEC, TILDE, DOT, DDOT, CHECK, BREVE, ACUTE, GRAVE, OVERLINE, UNDERLINE }

    data class Accent(val body: Node, val mark: Mark) : Node

    /** `\left( … \right)`. An empty side is `\left.`, no delimiter at all. */
    data class Fenced(val left: String, val body: Node, val right: String) : Node

    enum class Align { START, CENTER, END }

    /**
     * A matrix, `cases` or `aligned`. [align] is per column, repeating;
     * [paired] is `aligned`'s rule that columns go right, left, right, left,
     * with no gap inside a pair, so `x &= 1` lines up on its `=`.
     */
    data class Grid(
        val rows: List<List<Node>>,
        val left: String = "",
        val right: String = "",
        val align: Align = Align.CENTER,
        val paired: Boolean = false,
        /** Cells are display style (`aligned`, `dcases`) rather than text style. */
        val display: Boolean = false,
    ) : Node

    /** Explicit space, in em. Negative for `\!`. */
    data class Space(val em: Float) : Node

    /**
     * [body] with the two places it came from in some other text: its left
     * edge is index [start] there and its right edge index [end], or -1 where
     * that edge is no place of its own. LaTeX never parses to one. The
     * calculator's paper display builds them ([MathPaper]), so that a caret
     * can stand in the drawing; everything else reads straight through it.
     */
    data class Marked(val body: Node, val start: Int, val end: Int) : Node

    // ------------------------------------------------------------------ finding

    /**
     * Inline math in a run of text: `$…$`, `\(…\)`, and `$$…$$` when
     * it sits inside a sentence. Group 1, 2 or 3 is the source. `\[…\]` is
     * display only ([displayOpen]): inside a sentence it is far more often an
     * escaped `[1]` than a formula.
     *
     * A lone `$` is money more often than math, so the pandoc rule decides: the
     * opening `$` has a non-space after it, the closing one a non-space before
     * it and no digit after it. `$5 and $10` stays text, `$x$` is math.
     */
    val INLINE = Regex(
        """\$\$(.+?)\$\$|\\\((.+?)\\\)|(?<![\\$])\$(?![\s$])((?:\\.|[^$\\\n])+?)(?<![\s\\])\$(?![\d$])""",
    )

    /** The source of an [INLINE] match. */
    fun source(match: MatchResult): String =
        (1..3).firstNotNullOf { match.groups[it]?.value }

    /** True when [text] holds anything [INLINE] or a `$$` line would read as math. */
    fun contains(text: String): Boolean =
        INLINE.containsMatchIn(text) || text.lineSequence().any { displayOpen(it) != null }

    /**
     * What opens a display formula on a line of its own, and what closes it:
     * `$$`, `\[`, or `\begin{equation}` and its kin. Null for any other line.
     */
    fun displayOpen(line: String): String? {
        return null
    }

    /**
     * A display formula read from [lines], starting at [start]. [end] is the
     * line after it. Null when the line does not open one, or when it opens
     * and closes one with more text after it (`$$a$$ and $$b$$`), which is
     * inline math in a sentence.
     *
     * A formula that has not closed yet ([closed] false) runs to a blank line
     * or the end: TeX allows no blank line inside one, and a stray `$$` must
     * not swallow the rest of an answer.
     */
    fun display(lines: List<String>, start: Int): Display? {
        return null
    }

    data class Display(val latex: String, val end: Int, val closed: Boolean)

    /** Punctuation that may follow a display formula on its closing line, and is dropped. */
    private const val TRAILING = ".,;:"

    // `\}` escaped: Android's ICU refuses a bare `}` that the JVM accepts, and
    // this object would then fail to load on a phone while every test passed.
    private val DISPLAY_ENV = Regex("""\\begin\{(equation\*?|align\*?|aligned|gather\*?|gathered|multline\*?|eqnarray\*?|cases|[pbBvV]?matrix|split)\}.*""")

    // ------------------------------------------------------------------ parsing

    fun parse(latex: String): Node = Parser(latex).top()

    private class Tok(val text: String, val command: Boolean)

    private class Parser(val s: String) {
        var i = 0

        /** How deep the parser has recursed; see [MAX_DEPTH]. */
        var depth = 0

        fun top(): Node {
            val g = grid(TOP_END)
            return when {
                g.size == 1 && g[0].size == 1 -> g[0][0]
                // `a \\ b` with no `&`: lines stacked and centred, as `gather` does.
                g.all { it.size == 1 } -> Grid(g, display = true)
                else -> Grid(g, align = Align.START, paired = true, display = true)
            }
        }

        fun peek(): Tok? {
        return null
    }

        fun next(): Tok? {
        return null
    }

        private fun isEnd(t: Tok, end: Set<String>): Boolean {
        return false
    }

        /** Rows of cells, split on `\\` and `&`, until a token in [end]. */
        fun grid(end: Set<String>): List<List<Node>> {
        return emptyList()
    }

        /** A run of atoms until a token in [end], which is left unread. */
        fun expr(end: Set<String>): Node {
            if (depth >= MAX_DEPTH) return rest()
            depth++
            try {
                return exprBody(end)
            } finally {
                depth--
            }
        }

        /**
         * Everything left, as it is written: what a formula nested past
         * [MAX_DEPTH] becomes, so `\frac\frac\frac…` cannot overflow the stack.
         */
        private fun rest(): Node {
            val tail = s.substring(i)
            i = s.length
            return if (tail.isBlank()) EMPTY else Atom(tail.trim())
        }

        private fun exprBody(end: Set<String>): Node {
            val items = ArrayList<Node>()
            while (true) {
                val t = peek() ?: break
                if (isEnd(t, end)) break
                if (!t.command && (t.text == "^" || t.text == "_")) {
                    next()
                    val arg = argument()
                    attach(items, sup = t.text == "^", arg)
                    continue
                }
                if (!t.command && t.text == "'") {
                    next()
                    var primes = "′"
                    while (i < s.length && s[i] == '\'') {
                        i++
                        primes += "′"
                    }
                    attach(items, sup = true, Atom(primes))
                    continue
                }
                if (t.command && (t.text == "limits" || t.text == "nolimits")) {
                    next()
                    val last = items.lastOrNull()
                    if (last is Atom) items[items.lastIndex] = last.copy(limits = t.text == "limits")
                    if (last is Scripts) items[items.lastIndex] = last.copy(limits = t.text == "limits")
                    continue
                }
                if (!t.command && t.text == "}") {
                    // A stray closing brace: skip it rather than stop.
                    next()
                    continue
                }
                next()
                atom(t)?.let { items += it }
            }
            return row(items)
        }

        private fun attach(items: MutableList<Node>, sup: Boolean, arg: Node) {
        // Disabled in custom slim build
    }

        /** One argument: a `{group}`, or a single token. */
        fun argument(): Node {
            if (depth >= MAX_DEPTH) return rest()
            depth++
            try {
                return argumentBody()
            } finally {
                depth--
            }
        }

        private fun argumentBody(): Node {
            val t = peek() ?: return EMPTY
            if (!t.command && t.text == "{") {
                next()
                return group()
            }
            if (!t.command && t.text == "}") return EMPTY
            next()
            return atom(t) ?: EMPTY
        }

        /** After a `{`: up to and past its `}`. */
        fun group(): Node {
            val body = expr(setOf("}"))
            if (peek()?.let { !it.command && it.text == "}" } == true) next()
            return body
        }

        /** A `{…}` taken as it is written, for `\text` and environment names. */
        fun rawGroup(): String {
        return ""
    }

        /** `[…]` straight after a command, for `\sqrt[3]{x}`. */
        /** A delimiter after `\left`, `\right` or `\big`. */
        fun atom(t: Tok): Node? {
        return null
    }

        private fun restyle(node: Node, style: String): Node = when (node) {
            is Atom -> {
                if (style == "rm") {
                    node.copy(italic = false)
                } else if (style == "bf") {
                    node.copy(bold = true, italic = false)
                } else if (style == "bsym") {
                    node.copy(bold = true)
                } else if (style == "it") {
                    node.copy(italic = true)
                } else {
                    node.copy(text = alphabet(node.text, style), italic = false)
                }
            }
            is Row -> Row(node.items.map { restyle(it, style) })
            is Scripts -> node.copy(base = restyle(node.base, style))
            is Accent -> node.copy(body = restyle(node.body, style))
            is Frac -> node.copy(num = restyle(node.num, style), den = restyle(node.den, style))
            is Fenced -> node.copy(body = restyle(node.body, style))
            is Root -> node.copy(body = restyle(node.body, style))
            is Marked -> node.copy(body = restyle(node.body, style))
            is Grid, is Space -> node
        }
    }

    /** [text] in a maths alphabet, keeping the letters that have their own BMP code point. */
    private fun alphabet(text: String, style: String): String {
        return ""
    }

    private fun row(items: List<Node>): Node {
        // Neighbouring runs of the same kind and face are one run: fewer pieces
        // to measure, and a number stays one number. Each run is built once,
        // not copied a letter at a time, so a long one stays linear.
        val merged = ArrayList<Node>()
        var run: Atom? = null
        val text = StringBuilder()
        fun close() {
            val r = run ?: return
            merged += if (text.length == r.text.length) r else r.copy(text = text.toString())
            run = null
            text.setLength(0)
        }
        for (n in items) {
            if (n is Atom && n.kind == Kind.ORD && !n.large && ' ' !in n.text) {
                val r = run
                if (r != null && r.italic == n.italic && r.bold == n.bold) {
                    text.append(n.text)
                    continue
                }
                close()
                run = n
                text.append(n.text)
                continue
            }
            close()
            merged += n
        }
        close()
        return when (merged.size) {
            0 -> EMPTY
            1 -> merged[0]
            else -> Row(merged)
        }
    }

    val EMPTY: Node = Row(emptyList())

    /**
     * Groups and arguments nest no deeper than this. A real formula never
     * comes close; ten thousand `{` or `\sqrt\sqrt…` would otherwise overflow
     * the stack, here or in whatever draws the tree.
     */
    private const val MAX_DEPTH = 40

    private val TOP_END = emptySet<String>()
    private val CELL_END = setOf("&", "\\\\", "\\cr")

    // ------------------------------------------------------------- one line

    /**
     * [latex] for a formula inside a sentence, as one of two things.
     *
     * A formula that reads on one line (`x^2`, `\alpha_i`, `\sqrt{2}`) is text
     * with spans: superscripts and subscripts as [AiMarkdownBlocks.Style.SUPERSCRIPT]
     * and `SUBSCRIPT`, variables italic, the whole run [AiMarkdownBlocks.Style.MATH].
     * That is the cheap path, and it wraps and selects like the words around it.
     *
     * One that needs two dimensions ([needsBox]: a fraction, a root over a sum,
     * a matrix) comes back as its [plain] text under one
     * [AiMarkdownBlocks.Style.FORMULA] span whose `url` is the source. A reader
     * that can draw the formula puts it in that span's place; one that cannot
     * still has the plain text, which is also what a copy of it takes.
     */
    fun inline(latex: String): AiMarkdownBlocks.Inline {
        val node = parse(latex)
        if (needsBox(node)) {
            val w = Writer(spans = false)
            w.node(node, top = true)
            val text = w.out.toString().trim()
            if (text.isEmpty()) return AiMarkdownBlocks.Inline("")
            return AiMarkdownBlocks.Inline(
                text,
                listOf(
                    AiMarkdownBlocks.Span(0, text.length, AiMarkdownBlocks.Style.FORMULA, latex),
                    AiMarkdownBlocks.Span(0, text.length, AiMarkdownBlocks.Style.MATH),
                ),
            )
        }
        val w = Writer(spans = true)
        w.node(node, top = true)
        val text = w.out.toString().trim()
        val shift = w.out.indexOf(text).coerceAtLeast(0)
        val spans = w.spansOut.mapNotNull {
            val s = (it.start - shift).coerceIn(0, text.length)
            val e = (it.end - shift).coerceIn(0, text.length)
            if (e > s) it.copy(start = s, end = e) else null
        }
        if (text.isEmpty()) return AiMarkdownBlocks.Inline("")
        return AiMarkdownBlocks.Inline(text, spans + AiMarkdownBlocks.Span(0, text.length, AiMarkdownBlocks.Style.MATH))
    }

    /**
     * True when [node] cannot be written on one line without losing its shape:
     * a fraction other than `½` and its kin, a root over more than one symbol,
     * an accent over more than one letter, limits over and under, a matrix.
     */
    fun needsBox(node: Node): Boolean = when (node) {
        is Atom, is Space -> false
        is Row -> node.items.any(::needsBox)
        is Frac -> vulgar(node) == null
        is Root -> node.body !is Atom || needsBox(node.body) || node.index?.let { flatIndex(it) !in setOf("", "2", "3", "4") } == true
        is Scripts -> node.limits == true || needsBox(node.base) ||
            node.sup?.let(::needsBox) == true || node.sub?.let(::needsBox) == true
        is Accent -> node.body !is Atom || node.body.text.codePointCount(0, node.body.text.length) != 1
        is Fenced -> (node.body is Frac && !node.body.rule) || needsBox(node.body)
        is Marked -> needsBox(node.body)
        is Grid -> true
    }

    private fun flatIndex(n: Node): String = (n as? Atom)?.text ?: if (n == EMPTY) "" else "?"

    /** `½` for `\frac12`, null for any fraction with no glyph of its own. */
    private fun vulgar(f: Frac): String? {
        return null
    }

    /**
     * [latex] as plain text, for a field that draws no spans: `x²`, `x_(ij)`,
     * `√(x+1)`, `(a+b)/c`. Rows of a matrix or an `aligned` block go on lines
     * of their own when [lines] is set.
     */
    fun plain(latex: String, lines: Boolean = false): String {
        return ""
    }

    private class Writer(
        val spans: Boolean,
        val lines: Boolean = false,
        /**
         * Each node's flat text, by identity. Shared with every nested writer:
         * a fraction looks at its parts' text before writing them, and without
         * this a formula nested d deep would be written out 2^d times.
         */
        private val flats: java.util.IdentityHashMap<Node, String> = java.util.IdentityHashMap(),
    ) {
        val out = StringBuilder()
        val spansOut = ArrayList<AiMarkdownBlocks.Span>()
        private var prev: Kind? = null

        /** The last thing written was a function name: `\sin x` needs its space back. */
        private var afterName = false

        fun node(n: Node, top: Boolean = false) {
        // Disabled in custom slim build
    }

        /** [block] written as a nested formula: spacing starts afresh inside. */
        private inline fun sub(block: () -> Unit) {
            val saved = prev
            val savedName = afterName
            prev = null
            afterName = false
            block()
            prev = saved
            afterName = savedName
        }

        private fun atom(a: Atom, top: Boolean) {
        // Disabled in custom slim build
    }

        /** [n] alone, in brackets when it is more than one term. */
        private fun grid(g: Grid) {
        // Disabled in custom slim build
    }

        private fun Node.isName() = this is Atom && kind == Kind.OP && !large

        /** [n] written out with no spans, to look at. */
        private fun flat(n: Node): String = flats.getOrPut(n) {
            val w = Writer(spans = false, flats = flats)
            w.node(n)
            w.out.toString()
        }

        private fun simple(n: Node): Boolean = when (n) {
            is Atom -> n.kind == Kind.ORD
            is Scripts -> simple(n.base)
            is Root, is Fenced, is Accent, is Grid -> true
            is Row -> n.items.isEmpty()
            else -> false
        }
    }

    // ------------------------------------------------------------------ tables

    private val GREEK: Map<String, String> = buildMap {
        val names = listOf(
            "alpha", "beta", "gamma", "delta", "epsilon", "zeta", "eta", "theta", "iota", "kappa",
            "lambda", "mu", "nu", "xi", "omicron", "pi", "rho", "sigma", "tau", "upsilon", "phi",
            "chi", "psi", "omega",
        )
        val first = 0x3B1
        names.forEachIndexed { k, name ->
            // Final sigma sits between rho and sigma, so everything from sigma on is one further.
            val cp = first + k + if (k >= 17) 1 else 0
            put(name, String(Character.toChars(cp)))
            put(name.replaceFirstChar { it.uppercaseChar() }, String(Character.toChars(cp - 0x20)))
        }
        put("epsilon", "ϵ")
        put("phi", "ϕ")
        put("varepsilon", "ε")
        put("vartheta", "ϑ")
        put("varpi", "ϖ")
        put("varrho", "ϱ")
        put("varsigma", "ς")
        put("varphi", "φ")
        put("varkappa", "ϰ")
        put("digamma", "ϝ")
    }

    private val SYMBOLS: Map<String, Pair<String, Kind>> = buildMap {
        fun k(kind: Kind, vararg pairs: Pair<String, String>) {
            for ((name, text) in pairs) put(name, text to kind)
        }
        k(
            Kind.ORD,
            "infty" to "∞", "hbar" to "ℏ", "ell" to "ℓ", "aleph" to "ℵ", "beth" to "ℶ", "nabla" to "∇",
            "partial" to "∂", "emptyset" to "∅", "varnothing" to "∅", "forall" to "∀", "exists" to "∃",
            "nexists" to "∄", "neg" to "¬", "lnot" to "¬", "top" to "⊤", "bot" to "⊥", "angle" to "∠",
            "triangle" to "△", "square" to "□", "Box" to "□", "blacksquare" to "■", "diamond" to "◇",
            "Re" to "ℜ", "Im" to "ℑ", "wp" to "℘", "prime" to "′", "degree" to "°", "circ" to "∘",
            "dots" to "…", "ldots" to "…", "cdots" to "⋯", "vdots" to "⋮", "ddots" to "⋱",
            "dag" to "†", "ddag" to "‡", "S" to "§", "P" to "¶", "checkmark" to "✓", "qed" to "∎",
            "imath" to "ı", "jmath" to "ȷ", "Finv" to "Ⅎ", "mho" to "℧", "eth" to "ð",
            "infin" to "∞", "clubsuit" to "♣", "diamondsuit" to "♢", "heartsuit" to "♡", "spadesuit" to "♠",
            "flat" to "♭", "natural" to "♮", "sharp" to "♯", "backslash" to "\\", "vert" to "|", "Vert" to "‖",
            "|" to "‖", "lbrace" to "{", "rbrace" to "}", "{" to "{", "}" to "}",
            "%" to "%", "$" to "$", "#" to "#", "&" to "&", "_" to "_",
        )
        k(Kind.OPEN, "langle" to "⟨", "lfloor" to "⌊", "lceil" to "⌈", "lvert" to "|", "lVert" to "‖")
        k(Kind.CLOSE, "rangle" to "⟩", "rfloor" to "⌋", "rceil" to "⌉", "rvert" to "|", "rVert" to "‖")
        k(
            Kind.BIN,
            "times" to "×", "cdot" to "⋅", "div" to "÷", "pm" to "±", "mp" to "∓", "ast" to "∗",
            "star" to "⋆", "bullet" to "•", "cup" to "∪", "cap" to "∩", "setminus" to "∖", "oplus" to "⊕",
            "ominus" to "⊖", "otimes" to "⊗", "oslash" to "⊘", "odot" to "⊙", "wedge" to "∧", "land" to "∧",
            "vee" to "∨", "lor" to "∨", "sqcup" to "⊔", "sqcap" to "⊓", "uplus" to "⊎", "amalg" to "⨿",
            "dagger" to "†", "ddagger" to "‡", "wr" to "≀", "bigtriangleup" to "△", "bigtriangledown" to "▽",
            "triangleleft" to "◁", "triangleright" to "▷", "lhd" to "⊲", "rhd" to "⊳", "cdotp" to "⋅",
        )
        k(
            Kind.REL,
            "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠",
            "leqslant" to "⩽", "geqslant" to "⩾", "ll" to "≪", "gg" to "≫", "lll" to "⋘", "ggg" to "⋙",
            "approx" to "≈", "equiv" to "≡", "cong" to "≅", "sim" to "∼", "simeq" to "≃", "propto" to "∝",
            "asymp" to "≍", "doteq" to "≐", "prec" to "≺", "succ" to "≻", "preceq" to "⪯", "succeq" to "⪰",
            "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂", "supset" to "⊃", "subseteq" to "⊆",
            "supseteq" to "⊇", "subsetneq" to "⊊", "supsetneq" to "⊋", "sqsubseteq" to "⊑", "sqsupseteq" to "⊒",
            "perp" to "⊥", "parallel" to "∥", "nparallel" to "∦", "mid" to "∣", "nmid" to "∤", "vdash" to "⊢",
            "dashv" to "⊣", "models" to "⊨", "vDash" to "⊨", "smile" to "⌣", "frown" to "⌢", "bowtie" to "⋈",
            "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←", "leftrightarrow" to "↔",
            "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "implies" to "⟹",
            "impliedby" to "⟸", "iff" to "⟺", "longrightarrow" to "⟶", "longleftarrow" to "⟵",
            "longleftrightarrow" to "⟷", "Longrightarrow" to "⟹", "Longleftarrow" to "⟸",
            "Longleftrightarrow" to "⟺", "mapsto" to "↦", "longmapsto" to "⟼", "hookrightarrow" to "↪",
            "hookleftarrow" to "↩", "uparrow" to "↑", "downarrow" to "↓", "updownarrow" to "↕",
            "Uparrow" to "⇑", "Downarrow" to "⇓", "nearrow" to "↗", "searrow" to "↘", "swarrow" to "↙",
            "nwarrow" to "↖", "rightleftharpoons" to "⇌", "leftrightarrows" to "⇆", "rightharpoonup" to "⇀",
            "leftharpoonup" to "↼", "nleq" to "≰", "ngeq" to "≱", "nless" to "≮", "ngtr" to "≯",
            "nsim" to "≁", "ncong" to "≇", "nsubseteq" to "⊈", "nsupseteq" to "⊉", "lesssim" to "≲",
            "gtrsim" to "≳", "approxeq" to "≊", "triangleq" to "≜", "coloneqq" to "≔", "eqqcolon" to "≕",
            "therefore" to "∴", "because" to "∵", "colon" to ":", "owns" to "∋", "leadsto" to "⇝",
        )
        k(Kind.PUNCT, "ldotp" to ".")
    }

    /** `\not` in front of these has a glyph of its own. */
    private val NEGATED = mapOf(
        "=" to "≠", "∈" to "∉", "⊂" to "⊄", "⊃" to "⊅", "⊆" to "⊈", "⊇" to "⊉", "≡" to "≢",
        "<" to "≮", ">" to "≯", "≤" to "≰", "≥" to "≱", "∼" to "≁", "≅" to "≇", "≈" to "≉", "∃" to "∄",
        "∣" to "∤", "∥" to "∦",
    )

    /** Big operators, and whether their scripts go over and under in display style. */
    private val LARGE: Map<String, Pair<String, Boolean>> = mapOf(
        "sum" to ("∑" to true), "prod" to ("∏" to true), "coprod" to ("∐" to true),
        "bigcup" to ("⋃" to true), "bigcap" to ("⋂" to true), "bigoplus" to ("⨁" to true),
        "bigotimes" to ("⨂" to true), "bigodot" to ("⨀" to true), "bigvee" to ("⋁" to true),
        "bigwedge" to ("⋀" to true), "bigsqcup" to ("⨆" to true), "biguplus" to ("⨄" to true),
        "int" to ("∫" to false), "iint" to ("∬" to false), "iiint" to ("∭" to false),
        "oint" to ("∮" to false), "oiint" to ("∯" to false), "intop" to ("∫" to true), "smallint" to ("∫" to false),
    )

    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "sec", "csc", "cot", "arcsin", "arccos", "arctan", "arcsec", "arccsc",
        "arccot", "sinh", "cosh", "tanh", "coth", "sech", "csch", "ln", "log", "lg", "exp", "lim",
        "limsup", "liminf", "max", "min", "sup", "inf", "det", "dim", "ker", "gcd", "lcm", "arg",
        "deg", "hom", "Pr", "sgn", "tr", "rank", "argmax", "argmin", "injlim", "projlim", "Tr", "id",
    )

    private val LIMIT_FUNCTIONS = setOf(
        "lim", "limsup", "liminf", "max", "min", "sup", "inf", "det", "gcd", "Pr", "argmax", "argmin",
        "injlim", "projlim",
    )

    private val SPACES = mapOf(
        "," to 3 / 18f, "thinspace" to 3 / 18f, ":" to 4 / 18f, ">" to 4 / 18f, "medspace" to 4 / 18f,
        ";" to 5 / 18f, "thickspace" to 5 / 18f, "!" to -3 / 18f, "negthinspace" to -3 / 18f,
        " " to 0.33f, "quad" to 1f, "qquad" to 2f, "enspace" to 0.5f,
    )

    private val ACCENTS = mapOf(
        "hat" to Mark.HAT, "widehat" to Mark.HAT, "bar" to Mark.BAR, "vec" to Mark.VEC,
        "overrightarrow" to Mark.VEC, "tilde" to Mark.TILDE, "widetilde" to Mark.TILDE, "dot" to Mark.DOT,
        "ddot" to Mark.DDOT, "check" to Mark.CHECK, "breve" to Mark.BREVE, "acute" to Mark.ACUTE,
        "grave" to Mark.GRAVE, "overline" to Mark.OVERLINE, "underline" to Mark.UNDERLINE,
    )

    private val COMBINING = mapOf(
        Mark.HAT to '\u0302', Mark.BAR to '\u0304', Mark.VEC to '\u20D7', Mark.TILDE to '\u0303',
        Mark.DOT to '\u0307', Mark.DDOT to '\u0308', Mark.CHECK to '\u030C', Mark.BREVE to '\u0306',
        Mark.ACUTE to '\u0301', Mark.GRAVE to '\u0300', Mark.OVERLINE to '\u0305', Mark.UNDERLINE to '\u0332',
    )

    private val STYLES = mapOf(
        "mathrm" to "rm", "rm" to "rm", "mathup" to "rm", "mathbf" to "bf", "bf" to "bf",
        "boldsymbol" to "bsym", "bm" to "bsym", "pmb" to "bsym", "mathit" to "it",
        "mathbb" to "bb", "Bbb" to "bb", "mathcal" to "cal", "mathscr" to "cal", "mathfrak" to "frak",
        "mathsf" to "sf", "mathtt" to "tt",
    )

    /** First code point of the capitals, of the small letters (-1: none), and the BMP exceptions. */
    private val ALPHABETS: Map<String, Triple<Int, Int, Map<Char, Char>>> = mapOf(
        "bb" to Triple(
            0x1D538, 0x1D552,
            mapOf('C' to 'ℂ', 'H' to 'ℍ', 'N' to 'ℕ', 'P' to 'ℙ', 'Q' to 'ℚ', 'R' to 'ℝ', 'Z' to 'ℤ'),
        ),
        "cal" to Triple(
            0x1D49C, 0x1D4B6,
            mapOf(
                'B' to 'ℬ', 'E' to 'ℰ', 'F' to 'ℱ', 'H' to 'ℋ', 'I' to 'ℐ', 'L' to 'ℒ', 'M' to 'ℳ',
                'R' to 'ℛ', 'e' to 'ℯ', 'g' to 'ℊ', 'o' to 'ℴ',
            ),
        ),
        "frak" to Triple(0x1D504, 0x1D51E, mapOf('C' to 'ℭ', 'H' to 'ℌ', 'I' to 'ℑ', 'R' to 'ℜ', 'Z' to 'ℨ')),
        "sf" to Triple(0x1D5A0, 0x1D5BA, emptyMap()),
        "tt" to Triple(0x1D670, 0x1D68A, emptyMap()),
    )

    /** Plain characters and what they are in maths: `-` is a real minus sign. */
    private val CHARS: Map<Char, Pair<String, Kind>> = mapOf(
        '+' to ("+" to Kind.BIN), '-' to ("−" to Kind.BIN), '*' to ("∗" to Kind.BIN),
        '=' to ("=" to Kind.REL), '<' to ("<" to Kind.REL), '>' to (">" to Kind.REL), ':' to (":" to Kind.REL),
        ',' to ("," to Kind.PUNCT), ';' to (";" to Kind.PUNCT),
        '(' to ("(" to Kind.OPEN), '[' to ("[" to Kind.OPEN),
        ')' to (")" to Kind.CLOSE), ']' to ("]" to Kind.CLOSE), '!' to ("!" to Kind.CLOSE), '?' to ("?" to Kind.CLOSE),
        '/' to ("/" to Kind.ORD), '|' to ("|" to Kind.ORD),
        '×' to ("×" to Kind.BIN), '÷' to ("÷" to Kind.BIN), '±' to ("±" to Kind.BIN), '·' to ("⋅" to Kind.BIN),
        '≤' to ("≤" to Kind.REL), '≥' to ("≥" to Kind.REL), '≠' to ("≠" to Kind.REL), '≈' to ("≈" to Kind.REL),
        '→' to ("→" to Kind.REL), '∈' to ("∈" to Kind.REL),
    )

    private val VULGAR = mapOf(
        "1/2" to "½", "1/3" to "⅓", "2/3" to "⅔", "1/4" to "¼", "3/4" to "¾", "1/5" to "⅕", "2/5" to "⅖",
        "3/5" to "⅗", "4/5" to "⅘", "1/6" to "⅙", "5/6" to "⅚", "1/7" to "⅐", "1/8" to "⅛", "3/8" to "⅜",
        "5/8" to "⅝", "7/8" to "⅞", "1/9" to "⅑", "1/10" to "⅒",
    )

    private val SUP: Map<Char, Char> = pairs(
        "0123456789+−-=()abcdefghijklmnoprstuvwxyzABDEGHIJKLMNOPRTUVWβγδεθιφχ′",
        "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁻⁼⁽⁾ᵃᵇᶜᵈᵉᶠᵍʰⁱʲᵏˡᵐⁿᵒᵖʳˢᵗᵘᵛʷˣʸᶻᴬᴮᴰᴱᴳᴴᴵᴶᴷᴸᴹᴺᴼᴾᴿᵀᵁⱽᵂᵝᵞᵟᵋᶿᶥᵠᵡ′",
    )

    private val SUB: Map<Char, Char> = pairs(
        "0123456789+−-=()aehijklmnoprstuvxβγρφχ",
        "₀₁₂₃₄₅₆₇₈₉₊₋₋₌₍₎ₐₑₕᵢⱼₖₗₘₙₒₚᵣₛₜᵤᵥₓᵦᵧᵨᵩᵪ",
    )

    private fun pairs(from: String, to: String): Map<Char, Char> {
        return emptyMap()
    }
}
