package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Backspace
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmkeyboard.core.tools.CalcEngine
import com.wasimaster.wmkeyboard.core.tools.SymbolCatalog
import com.wasimaster.wmkeyboard.core.tools.UnicodeSearch
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.ime.CaptureTarget
import com.wasimaster.wmkeyboard.ime.FocusRegion
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import com.wasimaster.wmkeyboard.ime.PanelMode
import com.wasimaster.wmkeyboard.core.theme.FrostSurface
import com.wasimaster.wmkeyboard.ime.R
import com.wasimaster.wmkeyboard.ime.ui.kit.KitIconButton
import com.wasimaster.wmkeyboard.ime.ui.kit.LocalPanelChipSize
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelChipSize
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelField
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelFieldButton
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelHeaderChips
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelMetrics
import com.wasimaster.wmkeyboard.ime.ui.kit.panelChipHeight
import com.wasimaster.wmkeyboard.ime.ui.kit.panelHeaderField
import com.wasimaster.wmkeyboard.core.ui.DisabledReason

// Shared building blocks for the utility tool panels (symbols, calculator,
// unit & currency converters): a pill chip and a compact keypad button.

@Composable
internal fun ToolPanelChip(
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    // Drawn in place of the words, which are then what TalkBack reads.
    icon: ImageVector? = null,
    // What holding the chip says while it is greyed out; see [IconHint].
    disabledReason: DisabledReason? = null,
    // A small mark after the words, read out as [markLabel]: a model that reads pictures.
    mark: ImageVector? = null,
    markLabel: String? = null,
    onClick: () -> Unit,
) {
    val kb = LocalKbTheme.current
    // Dimmed by scaling whatever alpha the theme already chose, not by pinning
    // a new one: some themes draw chips translucent to begin with, and no theme
    // defines a "disabled" colour pair that would stay legible across all of them.
    fun Color.dim() = if (enabled) this else copy(alpha = alpha * DISABLED_ALPHA)
    val shape = kb.chipShape()
    // A fixed height with a set line height, as the clipboard's filter chips
    // have (#1536): sized by the text alone, a theme font with tall ascents
    // made these the larger of the two. Smaller while the panel is short, and
    // a header's size in a header or a row of tabs.
    val chipSize = LocalPanelChipSize.current
    val compact = chipSize == PanelChipSize.COMPACT
    val fontSize = if (compact) 11.sp else 12.sp
    val lineHeight = if (compact) 13.sp else 14.sp
    IconHint(null, modifier, disabledReason = disabledReason.takeUnless { enabled }) {
        Box(
            modifier = Modifier
                .height(panelChipHeight(chipSize))
                .widthIn(min = if (chipSize == PanelChipSize.TAB && icon == null) PanelMetrics.TabMinWidth else 0.dp)
                .clip(shape)
                .frostGlass(kb, shape, FrostSurface.CHIPS)
                .background((if (selected) kb.chipActive else kb.chip).dim())
                .chipBorder(kb, shape)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = if (compact) 8.dp else 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val content = (if (selected) kb.chipActiveText else kb.chipText).dim()
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size(if (compact) 14.dp else 16.dp))
            } else if (mark != null) {
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(
                        label,
                        color = content,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontWeight = FontWeight.Medium,
                        // No weight: in a row that scrolls sideways there is no
                        // width to share, and it would get none.
                        maxLines = 1,
                    )
                    Icon(
                        mark,
                        contentDescription = markLabel,
                        tint = content,
                        modifier = Modifier.padding(start = 4.dp).size(12.dp),
                    )
                }
            } else {
                Text(
                    label,
                    color = content,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** How far [ToolPanelChip] fades a chip that cannot be tapped. */
private const val DISABLED_ALPHA = 0.4f

/**
 * Lays out a panel whose chip rows sit over a keypad (#1536). The keypad
 * takes what the rows leave, so in a short panel (the key rows back under a
 * tool while its focus switch is on, a short keyboard, landscape) it alone
 * shrank, down to keys too small to hit, while the chips kept their size.
 * When [chrome], the room the rows above it take at full size, would leave
 * the keypad's [keypadRows] less than [KeypadRowMin] each, the chips and the
 * gaps between their rows draw compact, so the two share the squeeze.
 */
@Composable
private fun ChipsShareTheSqueeze(chrome: Dp, keypadRows: Int, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight - chrome < KeypadRowMin * keypadRows
        CompositionLocalProvider(
            LocalPanelChipSize provides if (compact) PanelChipSize.COMPACT else PanelChipSize.CHIP,
            content = content,
        )
    }
}

/** The keypad row height below which a panel's chips go compact; see [ChipsShareTheSqueeze]. */
private val KeypadRowMin = 36.dp

/** The gap above a chip row and around the amount row, smaller while the chips are compact. */
@Composable
private fun chipRowGap(): Dp = if (LocalPanelChipSize.current == PanelChipSize.COMPACT) 1.dp else 3.dp

@Composable
private fun KeypadButton(
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val kb = LocalKbTheme.current
    val feedback = LocalKeyPressFeedback.current
    // These are keys, so they dress like the key grid: the theme's key
    // shape and border, not the chip pair the panel buttons wear. With no key
    // shape that means no face, the accented = key included, the way the
    // grid's own enter key loses its colour.
    val shape = kb.keyShape()
    val lit = accent && kb.keysHaveFaces
    Box(
        modifier = modifier
            .padding(2.dp)
            .clip(shape)
            // Glass like the board's own keys, and only where those have faces.
            .then(if (kb.keysHaveFaces) Modifier.frostGlass(kb, shape, FrostSurface.KEYS) else Modifier)
            .background(if (lit) kb.toolCircleActive else kb.keyFace(kb.key))
            .panelKeyBorder(kb, shape)
            .clickable { feedback(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        val content = if (lit) kb.toolCircleActiveIcon else kb.keyText
        // The keypads spell backspace as ⌫ so their `when` can match it; drawn,
        // it is the same glyph the key grid's backspace wears.
        if (label == KEYPAD_BACKSPACE) {
            Icon(
                Icons.AutoMirrored.Outlined.Backspace,
                contentDescription = stringResource(CommonR.string.common_delete),
                tint = content,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                label,
                color = content,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** The label a keypad gives its backspace key; [KeypadButton] draws it as an icon. */
private const val KEYPAD_BACKSPACE = "⌫"

// ---- symbols tool ----

/**
 * The id of the pseudo-category that holds the symbols used most recently.
 * It is a stored selection key, never shown, and never translated.
 */
internal const val SYMBOL_RECENTS_ID = "Recents"

/** The category ids the picker shows, with Recents first when it has any. */
private fun symbolCategoryIds(hasRecents: Boolean): List<String> = buildList {
    if (hasRecents) add(SYMBOL_RECENTS_ID)
    SymbolCatalog.categories.forEach { add(it.id) }
    add(SYMBOL_UNICODE_ID)
}

/** The category that is every character there is (#1038), browsed by block. */
internal const val SYMBOL_UNICODE_ID = "Unicode"

/** [id]'s symbols: the user's own where they gave some, else the built-in ones. */
private fun symbolsOf(state: KeyboardUiState, id: String): List<String> {
    if (id == SYMBOL_RECENTS_ID) return state.settings.symbolRecents
    state.settings.symbolOverrides[id]?.let { own -> return own.split(' ').filter(String::isNotEmpty) }
    return SymbolCatalog.categories.firstOrNull { it.id == id }?.symbols.orEmpty()
}

/** The chip label for a category id. */
@Composable
private fun symbolCategoryName(id: String): String {
    if (id == SYMBOL_RECENTS_ID) return stringResource(R.string.ime_symbols_recents_label)
    if (id == SYMBOL_UNICODE_ID) return stringResource(R.string.ime_symbols_unicode_label)
    val category = SymbolCatalog.categories.firstOrNull { it.id == id } ?: return id
    return stringResource(category.nameRes)
}

/**
 * One-tap picker for the special characters people otherwise hunt down
 * online — fractions, math operators, Greek, arrows and friends. Tapping a
 * symbol types it and files it under Recents.
 */
/**
 * Category chips for the symbols tool, living in the [FullBleedTool] header
 * next to the back button (the reclaimed toolbar row's blank space does the
 * navigation work).
 */
@Composable
internal fun RowScope.SymbolCategoryChips(
    state: KeyboardUiState,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val categoryIds = symbolCategoryIds(state.settings.symbolRecents.isNotEmpty())
    val focusedChip = state.focusedIndex(FocusRegion.CHIPS)
    val shape = LocalKbTheme.current.chipShape()
    PanelHeaderChips {
        categoryIds.forEachIndexed { index, id ->
            ToolPanelChip(
                symbolCategoryName(id),
                selected = id == selected,
                modifier = Modifier.focusRing(index == focusedChip, shape),
            ) { onSelect(id) }
        }
    }
}

@Composable
internal fun SymbolsPanel(
    state: KeyboardUiState,
    onSymbol: (String) -> Unit,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit = {},
    onUnicodeSearch: () -> Unit = {},
) {
    val recents = state.settings.symbolRecents
    val symbols = symbolsOf(state, selectedCategory)

    val gridState = rememberLazyGridState()
    // The grid is Adaptive, so its width in cells is only knowable after layout.
    val columns by remember {
        derivedStateOf {
            gridState.layoutInfo.visibleItemsInfo.maxOfOrNull { it.column }?.plus(1) ?: 1
        }
    }
    PanelFocusTarget(
        panel = PanelMode.SYMBOLS,
        count = symbols.size,
        columns = columns,
        onActivate = { index -> symbols.getOrNull(index)?.let { onSymbol(SymbolCatalog.face(it)) } },
    )
    // Tab reaches the category chips, which are drawn in the panel header by
    // [SymbolCategoryChips] — the ids are recomputed here rather than hoisted,
    // so the header keeps owning its own selection.
    val categoryIds = symbolCategoryIds(recents.isNotEmpty())
    PanelFocusTarget(
        panel = PanelMode.SYMBOLS,
        region = FocusRegion.CHIPS,
        count = categoryIds.size,
        columns = categoryIds.size.coerceAtLeast(1),
        onActivate = { index -> categoryIds.getOrNull(index)?.let(onSelectCategory) },
    )
    val focused = state.focusedIndex()
    ScrollFocusIntoView(focused) { gridState.animateScrollToItem(it) }

    // A swipe sideways is the next category, and the chips follow it (#1038).
    val pager = rememberPagerState(
        initialPage = categoryIds.indexOf(selectedCategory).coerceAtLeast(0),
        pageCount = { categoryIds.size },
    )
    LaunchedEffect(selectedCategory) {
        val page = categoryIds.indexOf(selectedCategory)
        if (page >= 0 && page != pager.currentPage) pager.animateScrollToPage(page)
    }
    LaunchedEffect(pager, categoryIds) {
        snapshotFlow { pager.settledPage }.collect { page ->
            categoryIds.getOrNull(page)?.let { if (it != selectedCategory) onSelectCategory(it) }
        }
    }
    val hold = remember { SymbolHold() }
    Box(Modifier.fillMaxSize().onPlaced { hold.panel = it }) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val id = categoryIds[page]
            if (id == SYMBOL_UNICODE_ID) {
                UnicodeBrowser(state.unicodeQuery, hold, onSymbol, onUnicodeSearch)
                return@HorizontalPager
            }
            val shown = id == selectedCategory
            val pageSymbols = symbolsOf(state, id)
            LazyVerticalGrid(
                state = if (shown) gridState else rememberLazyGridState(),
                columns = GridCells.Adaptive(minSize = 44.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                itemsIndexed(pageSymbols, key = { _, symbol -> symbol }) { index, symbol ->
                    SymbolCell(symbol, shown && index == focused, hold, onSymbol)
                }
            }
        }
        SymbolHoldRow(hold)
    }
}

/** The width and height of one choice in [SymbolHoldRow]. */
private val SymbolHoldCell: Dp = 44.dp

/**
 * The symbol being held, and what it offers. [options] start with the symbol
 * itself and read away from where it sits: rightward, or leftward near the
 * panel's right edge, so the finger starts on the symbol wherever the row is.
 * Empty between holds.
 */
@Stable
private class SymbolHold {
    var options by mutableStateOf(emptyList<String>())
    var highlighted by mutableIntStateOf(0)
    var leftward by mutableStateOf(false)
    var offset by mutableStateOf(IntOffset.Zero)

    /** The held character's code and name, on the Unicode tab. */
    var caption by mutableStateOf<String?>(null)

    /** The panel, which [offset] is measured from. Written at layout, read at a hold. */
    var panel: LayoutCoordinates? = null

    /** Opens over [cell], or under it where the panel has no room above. */
    fun open(token: String, cell: LayoutCoordinates, cellPx: Int) {
        val panel = panel ?: return
        val shown = listOf(SymbolCatalog.face(token)) + SymbolCatalog.alternates(token)
        val at = panel.localPositionOf(cell, Offset.Zero)
        val rowWidth = shown.size * cellPx
        val left = at.x.toInt() - (cellPx - cell.size.width) / 2
        leftward = left + rowWidth > panel.size.width
        offset = IntOffset(
            (if (leftward) left + cellPx - rowWidth else left).coerceAtLeast(0),
            (at.y.toInt() - cellPx).takeIf { it >= 0 } ?: (at.y.toInt() + cell.size.height),
        )
        highlighted = 0
        options = shown
    }

    /** The choice under a finger [movedPx] sideways of where the hold began. */
    fun moveTo(movedPx: Float, cellPx: Int) {
        val steps = ((if (leftward) -movedPx else movedPx) / cellPx).roundToInt()
        highlighted = steps.coerceIn(0, options.lastIndex.coerceAtLeast(0))
    }

    fun close() {
        options = emptyList()
        caption = null
    }
}

/**
 * One symbol: a tap types it, and holding it opens [SymbolHoldRow] to slide
 * along (#1038). A plain flick would fight the grid, which scrolls that way and
 * pages sideways, so the row waits for the finger to stop.
 */
@Composable
private fun SymbolCell(
    token: String,
    focused: Boolean,
    hold: SymbolHold,
    onSymbol: (String) -> Unit,
    /** Whether holding it also says which character it is. */
    named: Boolean = false,
) {
    val kb = LocalKbTheme.current
    val face = SymbolCatalog.face(token)
    val type by rememberUpdatedState(onSymbol)
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .focusRing(focused)
            .onPlaced { placed[0] = it }
            .semantics {
                onClick {
                    type(face)
                    true
                }
            }
            .pointerInput(token) {
                val cellPx = SymbolHoldCell.roundToPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var finished = false
                    var up: PointerInputChange? = null
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        up = waitForUpOrCancellation()
                        finished = true
                    }
                    if (finished) {
                        // Null when the grid or the pager took the finger.
                        up?.let {
                            it.consume()
                            type(face)
                        }
                        return@awaitEachGesture
                    }
                    val cell = placed[0] ?: return@awaitEachGesture
                    hold.open(token, cell, cellPx)
                    if (named) hold.caption = UnicodeSearch.caption(face.codePointAt(0))
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) {
                            hold.options.getOrNull(hold.highlighted)?.let(type)
                            break
                        }
                        hold.moveTo(change.position.x - down.position.x, cellPx)
                    }
                    hold.close()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val label = SymbolCatalog.label(face)
        Text(
            label,
            color = kb.keyText,
            fontSize = if (label.length > 2) 11.sp else 20.sp,
        )
    }
}

/** What the held symbol offers, the one the finger is on picked out. */
@Composable
private fun BoxScope.SymbolHoldRow(hold: SymbolHold) {
    val options = hold.options
    if (options.isEmpty()) return
    val kb = LocalKbTheme.current
    hold.caption?.let { caption ->
        Text(
            caption,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(kb.popup)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            color = kb.popupText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Row(
        modifier = Modifier
            .offset { hold.offset }
            .clip(RoundedCornerShape(10.dp))
            .background(kb.popup),
    ) {
        for (i in options.indices) {
            val index = if (hold.leftward) options.lastIndex - i else i
            val picked = index == hold.highlighted
            Box(
                modifier = Modifier
                    .size(SymbolHoldCell)
                    .background(if (picked) kb.popupSelected else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                val label = SymbolCatalog.label(options[index])
                Text(
                    label,
                    color = if (picked) kb.popupSelectedText else kb.popupText,
                    fontSize = if (label.length > 2) 11.sp else 20.sp,
                )
            }
        }
    }
}

/** One Unicode block in [UnicodeBrowser]: its name, and where it starts in the list of characters. */
private class UnicodeBlockStart(val name: String, val index: Int)

private class UnicodeTable(val codePoints: IntArray, val blocks: List<UnicodeBlockStart>)

/** Every character this phone's Java knows, in order, with no controls, surrogates or private use. */
private fun unicodeTable(): UnicodeTable {
    val points = ArrayList<Int>(160_000)
    val blocks = ArrayList<UnicodeBlockStart>(340)
    var block: Character.UnicodeBlock? = null
    for (cp in 0x20..0x3FFFF) {
        if (!Character.isDefined(cp)) continue
        when (Character.getType(cp).toByte()) {
            Character.CONTROL, Character.SURROGATE, Character.PRIVATE_USE -> continue
        }
        val here = Character.UnicodeBlock.of(cp)
        if (here != null && here != block) {
            block = here
            val name = here.toString().split('_').joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }
            blocks.add(UnicodeBlockStart(name, points.size))
        }
        points.add(cp)
    }
    return UnicodeTable(points.toIntArray(), blocks)
}

/**
 * The Unicode tab: a chip per block over a grid of everything, loaded off the
 * main thread, or what [query] finds while the search is open.
 */
@Composable
private fun UnicodeBrowser(query: String?, hold: SymbolHold, onSymbol: (String) -> Unit, onSearch: () -> Unit) {
    val table by produceState<UnicodeTable?>(null) { value = withContext(Dispatchers.Default) { unicodeTable() } }
    val loaded = table ?: return
    if (query != null) {
        UnicodeResults(query, loaded, hold, onSymbol)
        return
    }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item { ToolPanelChip(stringResource(R.string.ime_symbols_unicode_search), selected = false, onClick = onSearch) }
            items(loaded.blocks.size) { i ->
                val block = loaded.blocks[i]
                ToolPanelChip(block.name, selected = false) { scope.launch { grid.scrollToItem(block.index) } }
            }
        }
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(minSize = 44.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            items(loaded.codePoints.size) { i ->
                SymbolCell(String(Character.toChars(loaded.codePoints[i])), false, hold, onSymbol, named = true)
            }
        }
    }
}

/** What the search found. Reads the names off the main thread, a moment after the last key. */
@Composable
private fun UnicodeResults(query: String, table: UnicodeTable, hold: SymbolHold, onSymbol: (String) -> Unit) {
    val found by produceState(emptyList<Int>(), query) {
        delay(UNICODE_SEARCH_DELAY_MS)
        value = withContext(Dispatchers.Default) { UnicodeSearch.search(query, table.codePoints) { ensureActive() } }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 44.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
    ) {
        items(found.size) { i ->
            SymbolCell(String(Character.toChars(found[i])), false, hold, onSymbol, named = true)
        }
    }
}

private const val UNICODE_SEARCH_DELAY_MS = 150L

/** The Unicode search's box, in the panel's header where the category chips were. */
@Composable
internal fun RowScope.UnicodeSearchBar(state: KeyboardUiState, onClose: () -> Unit) {
    val kb = LocalKbTheme.current
    PanelField(
        query = state.unicodeQuery.orEmpty(),
        placeholder = stringResource(R.string.ime_symbols_unicode_search_hint),
        active = true,
        textColor = kb.modifierKeyText,
        placeholderColor = kb.toolbarIcon,
        modifier = panelHeaderField(),
        icon = Icons.Outlined.Search,
        fill = kb.modifierKey,
        endInset = PanelMetrics.FieldButtonInset,
    ) {
        PanelFieldButton(
            Icons.Outlined.Close,
            stringResource(R.string.ime_symbols_unicode_search_close),
            tint = kb.toolbarIcon,
            onClick = onClose,
        )
    }
}

// ---- calculator tool ----

/**
 * The calculator/converter panels' service callbacks, bundled into one
 * [KeyboardScreen] parameter on purpose: its caller sits against the JVM's
 * 64K method-size ceiling, where every added parameter costs bytecode.
 */
data class ConverterCallbacks(
    /** The calculator expression changed — soft keypad edits route here. */
    val onCalcEdit: (String) -> Unit = {},
    val onCalcToggleDegrees: () -> Unit = {},
    /**
     * A key of the calculator's keypad (#1536): typed at the expression's
     * caret, over a selection if there is one, as a physical key would be.
     */
    val onCalcType: (String) -> Unit = {},
    /** The keypad's backspace: the character before the caret, or the selection. */
    val onCalcBackspace: () -> Unit = {},
    /** The calculator's equation page (#1574). */
    val onCalcSheet: (com.wasimaster.wmkeyboard.ime.calc.CalcSheetAction) -> Unit = {},
)

/**
 * Scientific calculator in the tool viewbox. The result is evaluated live
 * as the expression grows; `=` collapses the expression to its result and
 * Insert types the result at the cursor.
 *
 * The expression lives on [KeyboardUiState.calcExpression], not in panel
 * memory: a physical keyboard types into it through the service's buffer
 * routing, and the chip prefill is seeded there by the service on open.
 */
@Composable
internal fun CalculatorPanel(
    state: KeyboardUiState,
    onInsert: (String) -> Unit,
    callbacks: ConverterCallbacks = ConverterCallbacks(),
) {
    val kb = LocalKbTheme.current
    val expression = state.calcExpression
    val degrees = state.settings.calcDegrees
    val precision = state.settings.calcPrecision
    val result = remember(expression, degrees, precision) {
        if (expression.isBlank()) return@remember null
        runCatching { CalcEngine.format(CalcEngine.evaluate(expression, degrees), precision) }
    }

    // Every key goes in at the caret (#1536), the same caret a tap on the
    // display, the arrow keys or a physical keyboard moves.
    fun append(text: String) {
        callbacks.onCalcType(text)
    }

    // The keypad has no focus region on purpose — physical keys type the
    // expression directly. The ring covers the scientific row and Insert.
    val sciTokens = listOf(
        "sin(", "cos(", "tan(", "π", "e", "^", "√", "ln(", "log(", "abs(", "mod ",
    )
    PanelFocusTarget(
        panel = PanelMode.CALCULATOR,
        region = FocusRegion.CHIPS,
        count = sciTokens.size + 2,
        columns = sciTokens.size + 2,
    ) { index ->
        when {
            index == 0 -> callbacks.onCalcEdit("")
            index <= sciTokens.size -> sciTokens.getOrNull(index - 1)?.let(::append)
            else -> callbacks.onCalcToggleDegrees()
        }
    }
    PanelFocusTarget(
        panel = PanelMode.CALCULATOR,
        region = FocusRegion.ACTIONS,
        count = if (result?.isSuccess == true) 1 else 0,
        columns = 1,
    ) { result?.getOrNull()?.let(onInsert) }
    val focusedChip = state.focusedIndex(FocusRegion.CHIPS)

    // The display and the function row over four keypad rows; sideways the
    // functions are keys beside the keypad and nothing needs to share.
    ChipsShareTheSqueeze(chrome = CalcChrome, keypadRows = 4) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        // Display: expression, live result, insert.
        val displayShape = kb.cardShape()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(displayShape)
                .frostGlass(kb, displayShape, FrostSurface.CHIPS)
                .background(kb.chip)
                .chipBorder(kb, displayShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The focus switch (#665): the physical keys and the key rows type
            // into the app's field while it is on; this keypad still edits here.
            val caretHandle = LocalCaptureCaret.current
            FieldFocusSwitch(caretHandle, Modifier.padding(end = 6.dp))
            Column(Modifier.weight(1f)) {
                // The expression with its caret (#1536): a tap puts the caret
                // between two characters, so a digit early in a long sum can be
                // fixed without deleting back to it. Only while this is the
                // field with the keys; the floating box's copy just appends.
                SearchQueryText(
                    query = expression,
                    placeholder = "0",
                    active = state.panelFieldTarget() == CaptureTarget.CALC,
                    textColor = kb.chipText,
                    placeholderColor = kb.chipText,
                    fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth(),
                    alignEnd = true,
                    focusSwitch = false,
                )
                // The engine reports a failure as a string resource plus the
                // piece of the expression it names, so the wording follows the
                // language the keyboard is read in.
                val failure = result?.exceptionOrNull() as? CalcEngine.CalcException
                val failureText = failure?.let {
                    stringResource(it.messageRes, it.detail)
                }
                val resultText = result?.fold(
                    onSuccess = { "= $it" },
                    onFailure = { failureText ?: "…" },
                )
                // The line is always laid out, blank on an empty expression,
                // so the first key pressed does not grow the display and push
                // the keypad down (issue #546).
                Text(
                    resultText ?: " ",
                    color = if (result?.isSuccess == true) kb.accent else kb.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (caretHandle.toApp) Modifier.alpha(FieldToAppAlpha) else Modifier),
                )
            }
            if (result?.isSuccess == true) {
                Spacer(Modifier.width(8.dp))
                ToolPanelChip(
                    stringResource(R.string.ime_calc_insert_action),
                    modifier = Modifier.focusRing(
                        state.focusedIndex(FocusRegion.ACTIONS) == 0,
                    ),
                ) {
                    onInsert(result.getOrThrow())
                }
            }
        }
        // Tapping the unit chip flips the trig unit and persists it — the
        // same switch the tool's settings page carries, within reach of `sin(`.
        val trigUnit = if (degrees) {
            stringResource(R.string.ime_calc_degrees_label)
        } else {
            stringResource(R.string.ime_calc_radians_label)
        }
        // Keypad. Desk-calculator order by default; the phone layout puts
        // 1 2 3 on top to match the numpad's dialer order (issue #294).
        // Only the digits swap — the operator columns stay where they are.
        val phone = state.settings.calcPhoneLayout
        val rows = listOf(
            listOf(if (phone) "1" else "7", if (phone) "2" else "8", if (phone) "3" else "9", "÷", "⌫"),
            listOf("4", "5", "6", "×", "("),
            listOf(if (phone) "7" else "1", if (phone) "8" else "2", if (phone) "9" else "3", "−", ")"),
            listOf("0", ".", "%", "+", "="),
        )
        val keypad = @Composable { modifier: Modifier ->
            Column(modifier) {
                for (row in rows) {
                    Row(Modifier.weight(1f)) {
                        for (label in row) {
                            KeypadButton(
                                label,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                accent = label == "=",
                            ) {
                                when (label) {
                                    "⌫" -> callbacks.onCalcBackspace()
                                    "=" -> result?.onSuccess { callbacks.onCalcEdit(it) }
                                    else -> append(label)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (shortLandscape()) {
            // Sideways the panel is wide and short, and a row of chips over
            // the keypad cost it a row it could not spare (issue #370): the
            // functions go beside the keypad instead, as keys in rows of
            // their own. Ring indices as in the chip row: C, the tokens, then
            // the trig-unit toggle.
            val functions = listOf("C") + sciTokens + trigUnit
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 3.dp),
            ) {
                Column(Modifier.weight(CalcFunctionsWeight)) {
                    functions.chunked(CalcFunctionColumns).forEachIndexed { rowIndex, row ->
                        Row(Modifier.weight(1f)) {
                            row.forEachIndexed { column, label ->
                                val index = rowIndex * CalcFunctionColumns + column
                                KeypadButton(
                                    label.trimEnd('(', ' '),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .focusRing(focusedChip == index),
                                ) {
                                    when (index) {
                                        0 -> callbacks.onCalcEdit("")
                                        functions.lastIndex -> callbacks.onCalcToggleDegrees()
                                        else -> append(label)
                                    }
                                }
                            }
                        }
                    }
                }
                keypad(Modifier.weight(1f))
            }
        } else {
            // Scientific row. Ring indices mirror the CHIPS publisher above:
            // C, the tokens, then the trig-unit toggle.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = chipRowGap()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ToolPanelChip("C", modifier = Modifier.focusRing(focusedChip == 0)) {
                    callbacks.onCalcEdit("")
                }
                sciTokens.forEachIndexed { index, token ->
                    ToolPanelChip(
                        token.trimEnd('(', ' '),
                        modifier = Modifier.focusRing(focusedChip == index + 1),
                    ) { append(token) }
                }
                ToolPanelChip(
                    trigUnit,
                    selected = true,
                    modifier = Modifier.focusRing(focusedChip == sciTokens.size + 1),
                ) { callbacks.onCalcToggleDegrees() }
            }
            keypad(Modifier.weight(1f))
        }
    }
    }
}

/** The calculator's display and function row at full size, over its keypad. */
private val CalcChrome = 88.dp

/**
 * Sideways, the calculator's functions sit beside its keypad in rows of this
 * many — C, eleven functions and the trig unit make four rows, the keypad's
 * own four.
 */
private const val CalcFunctionColumns = 4

/** The functions' share of the row beside the keypad, whose share is 1. */
private const val CalcFunctionsWeight = 0.8f
