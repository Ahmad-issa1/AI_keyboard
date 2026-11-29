package com.wasimaster.wmkeyboard.ime.ui

import com.wasimaster.wmkeyboard.core.prediction.PunctuationModel
import com.wasimaster.wmkeyboard.ime.SmartPunctuation
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import com.wasimaster.wmkeyboard.core.settings.BackspaceSwipeUnit
import com.wasimaster.wmkeyboard.core.settings.TextEditAction
import androidx.compose.ui.composed
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Backspace
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Undo
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Cloud
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.KeyboardDoubleArrowDown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FileDownload
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Keyboard
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Mic
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Settings
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SpaceBar
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.script.LanguageRegistry
import com.wasimaster.wmkeyboard.core.theme.FrostSurface
import com.wasimaster.wmkeyboard.ime.CaptureVoiceAction
import com.wasimaster.wmkeyboard.ime.EnterAction
import com.wasimaster.wmkeyboard.ime.FocusRegion
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import com.wasimaster.wmkeyboard.ime.PanelMode
import com.wasimaster.wmkeyboard.core.settings.VoiceBarSettings
import com.wasimaster.wmkeyboard.core.settings.dictationLanguages
import com.wasimaster.wmkeyboard.ime.R
import com.wasimaster.wmkeyboard.ime.VoiceBarAction
import com.wasimaster.wmkeyboard.ime.VoiceModelState
import com.wasimaster.wmkeyboard.ime.VoiceStatus
import com.wasimaster.wmkeyboard.ime.VoiceUi
import com.wasimaster.wmkeyboard.ime.clipBased
import com.wasimaster.wmkeyboard.ime.undoReady
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What every surface says while the words are on their way with the mic shut:
 * a clip being transcribed, or a phrase with the AI tool being tidied (#499).
 */
internal fun VoiceUi.transcribingLabelRes(): Int =
    if (tidying) R.string.ime_voice_status_tidying else R.string.ime_voice_status_transcribing

/**
 * The punctuation column beside the panel's action rail (#758): the marks a
 * dictation most often needs put in by hand, the keys being out of sight.
 * In the keyboard language's own writing (#1321): `。，？！` for Chinese,
 * `。、？！` for Japanese, a danda for Hindi and Bengali, the reversed comma
 * and question mark for Arabic-script languages, the same marks the smart
 * punctuation key shows.
 */
internal fun voicePanelMarks(state: KeyboardUiState): List<String> {
    when (state.language.id.substringBefore('_').substringBefore('-')) {
        "zh", "yue" -> return listOf("。", "，", "？", "！")
        "ja" -> return listOf("。", "、", "？", "！")
    }
    return listOf(
        PunctuationModel.PERIOD, PunctuationModel.COMMA, PunctuationModel.QUESTION, PunctuationModel.EXCLAIM,
    ).map { SmartPunctuation.glyph(it, state.script) }
}

/**
 * Voice input panel: a large mic button with a level-driven pulse ring and
 * the utterance in progress underneath (the same text is live in the editor
 * as composing text), plus the handwriting panel's action rail. The service
 * owns the recognizer; the panel only renders [KeyboardUiState.voice] and
 * reports taps.
 */
@Composable
internal fun VoicePanel(
    state: KeyboardUiState,
    onToggle: () -> Unit,
    onUndo: () -> Unit,
    onRequestPermission: () -> Unit,
    onDownloadModel: () -> Unit,
    onToggleTranslate: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onUseSystemEngine: () -> Unit,
    onRailKey: (VoiceBarAction) -> Unit,
    onClose: () -> Unit,
) {
    // Disabled in custom slim build
}

internal fun voiceRecentWords(text: String, step: Int = 400): String {
    val from = (text.length / step - 1) * step
    if (from <= 0) return text
    // Start on a word where one starts close by, rather than mid-word.
    val space = text.indexOf(' ', from)
    return text.substring(if (space in from until from + step / 4) space + 1 else from)
}

/**
 * The voice panel's language choice (#416), hung off its language chip in the
 * shape of the Voice tool's typing-mode menu: the choice in force is ticked.
 * [chosen] is the stored choice, empty while dictation follows the keyboard;
 * [enabled] the keyboard's languages, which are what the menu offers one tap
 * away. Any other choice, made on the Voice typing screen, is listed too so
 * it stays reachable, and the last entry opens that screen.
 */
@Composable
internal fun VoiceLanguageMenu(
    chosen: List<String>,
    enabled: List<String>,
    onDismiss: () -> Unit,
    onPick: (List<String>) -> Unit,
    onMore: () -> Unit,
) {
    val entries = buildList {
        add(emptyList<String>() to stringResource(R.string.ime_voice_language_follow))
        for (id in enabled) add(listOf(id) to LanguageRegistry.byId(id).displayName)
        if (enabled.size > 1) add(enabled to stringResource(R.string.ime_voice_language_all))
    }
    val shown = if (entries.none { it.first.toSet() == chosen.toSet() }) {
        entries + (chosen to chosen.joinToString(" + ") { LanguageRegistry.byId(it).displayName })
    } else {
        entries
    }
    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        properties = MenuPopupProperties,
    ) {
        Text(
            text = stringResource(R.string.ime_voice_language_menu_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        for ((ids, label) in shown) {
            DropdownMenuItem(
                text = { Text(label) },
                leadingIcon = {
                    // Order does not make a different choice: the keyboard's
                    // language goes first whichever way the set was picked.
                    if (ids.toSet() == chosen.toSet()) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    } else {
                        Box(Modifier.size(18.dp))
                    }
                },
                onClick = { onPick(ids) },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.ime_voice_language_more)) },
            leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onMore,
        )
    }
}

/**
 * The language chip's text: each language's short code, "EN" or "EN+BN", and
 * a count past two so the chip stays a chip.
 */
internal fun voiceLanguagesLabel(ids: List<String>): String {
    val codes = ids.map { LanguageRegistry.byId(it).localeTag.substringBefore('-').uppercase() }.distinct()
    return if (codes.size <= 2) codes.joinToString("+") else "${codes.first()}+${codes.size - 1}"
}

/** One tappable chip under the mic, with a leading icon. */
@Composable
internal fun VoiceStripBar(
    state: KeyboardUiState,
    onToggle: () -> Unit,
    onUndo: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    /** Collapse to the bar in the keyboard's place — the strip's inline mode switch. */
    onCollapse: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** The microphone switch (#581). */
    onCycleMic: () -> Unit = {},
    /** The language chip's choice (#603), the panel's [VoiceBarAction.PickLanguages]. */
    onPickLanguages: (List<String>) -> Unit = {},
) {
    val kb = LocalKbTheme.current
    val voice = state.voice
    val listening = voice.status == VoiceStatus.LISTENING
    val finishing = voice.status == VoiceStatus.FINISHING
    val transcribing = voice.status == VoiceStatus.TRANSCRIBING
    val feedback = LocalKeyPressFeedback.current
    // The microphone and the close button trade ends (#1623), so the button
    // that drops the dictation is never the one beside the microphone.
    val micAtEnd = voiceMicAtEnd(state)
    // Same as the panel, and more needed: the mic here is 30dp. While it is
    // open, everywhere on the bar that is not another button stops it (#283).
    // Only while it is open. An idle bar that opened the mic for any stray
    // touch on the way to the top row of keys would be a worse trade.
    val stopAnywhere by rememberUpdatedState(listening)
    val stop by rememberUpdatedState(onToggle)

    Row(
        modifier = modifier
            .fillMaxHeight()
            .pointerInput(Unit) { detectTapGestures(onTap = { if (stopAnywhere) stop() }) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (micAtEnd) {
            VoiceStripClose(onClose, Modifier.padding(start = 4.dp))
        } else {
            VoiceStripMic(voice, onToggle, Modifier.padding(start = 6.dp))
        }
        // Read outside the when: ifEmpty takes a plain lambda, not a composable one.
        val listeningLabel = stringResource(R.string.ime_voice_status_listening)
        // No room for the panel's toast on one line: the line itself says
        // which microphone is in use (#581), until the first words arrive.
        val micNotice = rememberVoiceMicNotice(state)
        val statusText = when {
            state.secureField -> stringResource(R.string.ime_voice_strip_secure_field)
            voice.status == VoiceStatus.NEED_PERMISSION ->
                stringResource(R.string.ime_voice_strip_permission)
            voice.status == VoiceStatus.UNAVAILABLE ->
                stringResource(R.string.ime_voice_strip_unavailable)
            voice.status == VoiceStatus.MIC_BLOCKED ->
                stringResource(R.string.ime_voice_strip_mic_blocked)
            voice.whisperNeedsModel -> stringResource(R.string.ime_voice_strip_no_model)
            voice.serverNeedsSetup -> stringResource(R.string.ime_voice_strip_no_server)
            micNotice != null && voice.partial.isEmpty() && voice.status != VoiceStatus.ERROR -> micNotice
            listening && voice.clipBased && voice.secondsLeft > 0 ->
                pluralStringResource(R.plurals.ime_voice_status_stops_in, voice.secondsLeft, voice.secondsLeft)
            listening && voice.clipBased && voice.partial.isEmpty() ->
                stringResource(R.string.ime_voice_strip_listening_hint)
            listening -> voiceLineTail(voice.partial).ifEmpty { listeningLabel }
            transcribing -> voiceLineTail(voice.partial).ifEmpty { stringResource(voice.transcribingLabelRes()) }
            finishing -> "…"
            voice.status == VoiceStatus.ERROR ->
                voice.errorMessage ?: stringResource(R.string.ime_voice_status_error)
            else -> stringResource(R.string.ime_voice_strip_idle)
        }
        Text(
            statusText,
            color = if ((listening || transcribing) && voice.partial.isNotEmpty()) kb.toolbarIcon else kb.secondaryText,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        // One action, whichever the bar's single line is asking for: grant the
        // microphone, or open the settings that hold both the model downloads and
        // the engine choice. The bar has room for one line, so unlike the panel it
        // sends people to that screen rather than offering both remedies itself.
        val action = when {
            voice.status == VoiceStatus.NEED_PERMISSION ->
                stringResource(R.string.ime_voice_strip_allow_action) to onRequestPermission
            voice.whisperNeedsModel || voice.serverNeedsSetup ->
                stringResource(R.string.ime_voice_strip_settings_action) to onOpenVoiceSettings
            else -> null
        }
        if (action != null) {
            Text(
                action.first,
                color = kb.toolCircleActiveIcon,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                    .background(kb.toolCircleActive)
                    .clickable {
                        feedback()
                        action.second()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        // The panel's language chip (#603), opt-in: same rule for when there
        // is a choice to make, same menu.
        val chosenLanguages = state.settings.whisper.languages
        val enabledLanguageIds = state.settings.enabledLanguages.map { it.id }
        if (state.settings.voiceBar.stripLanguageChip &&
            (enabledLanguageIds.size > 1 || chosenLanguages.isNotEmpty())
        ) {
            var languageMenuOpen by remember { mutableStateOf(false) }
            val pickDescription = stringResource(R.string.ime_voice_language_menu_title)
            Box {
                Text(
                    text = voiceLanguagesLabel(state.settings.whisper.dictationLanguages(state.language.id)),
                    color = if (chosenLanguages.isEmpty()) kb.secondaryText else kb.toolbarIcon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                        .frostGlass(kb, RoundedCornerShape(kb.toolRadiusDp.dp), FrostSurface.CHIPS)
                        .background(kb.chip)
                        .clickable(onClickLabel = pickDescription) {
                            feedback()
                            languageMenuOpen = true
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                if (languageMenuOpen) {
                    StripMenuScrim(onDismiss = { languageMenuOpen = false })
                    VoiceLanguageMenu(
                        chosen = chosenLanguages,
                        enabled = enabledLanguageIds,
                        onDismiss = { languageMenuOpen = false },
                        onPick = { ids ->
                            languageMenuOpen = false
                            onPickLanguages(ids)
                        },
                        onMore = {
                            languageMenuOpen = false
                            feedback()
                            onOpenVoiceSettings()
                        },
                    )
                }
            }
        }
        if (voice.undoReady()) {
            IconHint(stringResource(R.string.ime_voice_strip_undo_desc)) {
                Icon(
                    Icons.AutoMirrored.Outlined.Undo,
                    contentDescription = stringResource(R.string.ime_voice_strip_undo_desc),
                    tint = kb.toolbarIcon,
                    modifier = Modifier
                        .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                        .clickable {
                            feedback()
                            onUndo()
                        }
                        .padding(6.dp)
                        .size(20.dp),
                )
            }
        }
        if (state.voiceMicSwitchVisible()) {
            VoiceMicSwitch(
                state = state,
                onCycle = onCycleMic,
                size = 32.dp,
            )
        }
        // Collapse to the bar: same session, small pill instead of the strip;
        // persists as the voice tool's new default.
        if (!state.secureField) {
            IconHint(stringResource(R.string.ime_voice_collapse_desc)) {
                Icon(
                    Icons.Outlined.KeyboardDoubleArrowDown,
                    contentDescription = stringResource(R.string.ime_voice_collapse_desc),
                    tint = kb.toolbarIcon,
                    modifier = Modifier
                        .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                        .clickable {
                            feedback()
                            onCollapse()
                        }
                        .padding(6.dp)
                        .size(20.dp),
                )
            }
        }
        if (micAtEnd) {
            VoiceStripMic(voice, onToggle, Modifier.padding(start = 4.dp, end = 6.dp))
        } else {
            VoiceStripClose(onClose, Modifier.padding(end = 4.dp))
        }
    }
}

/**
 * Whether the compact bar's microphone, and type while you speak's mic button,
 * go at the far end of the strip ([VoiceBarSettings.stripMicRight], #1623).
 * The setting means the right edge, which is already the start of a strip
 * that runs right to left.
 */
@Composable
internal fun voiceMicAtEnd(state: KeyboardUiState): Boolean =
    state.settings.voiceBar.stripMicRight && LocalLayoutDirection.current == LayoutDirection.Ltr

/** The compact bar's microphone, with its pulse ring; a spinner while the words are on their way. */
@Composable
private fun VoiceStripMic(voice: VoiceUi, onToggle: () -> Unit, modifier: Modifier) {
    val kb = LocalKbTheme.current
    val listening = voice.status == VoiceStatus.LISTENING
    val busy = voice.status == VoiceStatus.FINISHING || voice.status == VoiceStatus.TRANSCRIBING
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        // Static under reduce motion, for the same reason as the panel's
        // ring above.
        val ringScale by animateFloatAsState(
            targetValue = when {
                !listening -> 0f
                kb.reduceMotion -> 1.15f
                else -> 1f + voice.level * 0.5f
            },
            animationSpec = if (kb.reduceMotion) snap() else spring(stiffness = 220f),
            label = "voiceStripPulse",
        )
        if (listening) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .scale(ringScale)
                    .background(kb.accent.copy(alpha = 0.25f), CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .frostGlass(kb, CircleShape, FrostSurface.CHIPS)
                .background(if (listening) kb.toolCircleActive else kb.chip)
                .clickable(enabled = !busy) { onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = kb.accent,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    Icons.Outlined.Mic,
                    contentDescription = if (listening) {
                        stringResource(R.string.ime_voice_stop_desc)
                    } else {
                        stringResource(R.string.ime_voice_start_desc)
                    },
                    modifier = Modifier.size(18.dp),
                    tint = if (listening) kb.toolCircleActiveIcon else kb.secondaryText,
                )
            }
        }
    }
}

/** The compact bar's close button: leaves voice typing and drops what was being said. */
@Composable
private fun VoiceStripClose(onClose: () -> Unit, modifier: Modifier) {
    val kb = LocalKbTheme.current
    IconHint(stringResource(R.string.ime_voice_strip_close_desc)) {
        Icon(
            Icons.Outlined.Close,
            contentDescription = stringResource(R.string.ime_voice_strip_close_desc),
            tint = kb.toolbarIcon,
            modifier = modifier
                .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                .clickable { onClose() }
                .padding(6.dp)
                .size(20.dp),
        )
    }
}

/**
 * The whole voice surface of an interactive session: one microphone, pulsing
 * while it listens.
 *
 * Interactive voice typing is used with the keys, so the suggestion strip has
 * to stay where it is. The compact bar takes the whole strip and would put the
 * candidates, the emoji row and the clipboard chip out of reach for as long as
 * the microphone is open, which is the length of the sentence being written.
 * So the strip keeps its room and dictation keeps one button at the left of it.
 *
 * A press stops the session, the same as the compact bar's microphone. A press
 * and hold on the voice tool is still how it starts.
 */
@Composable
internal fun VoiceMicChip(
    state: KeyboardUiState,
    onToggle: () -> Unit,
    /** Press and hold: the whole control bar, for what this chip has no room for (#1068). */
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kb = LocalKbTheme.current
    val voice = state.voice
    val listening = voice.status == VoiceStatus.LISTENING
    val busy = voice.status == VoiceStatus.FINISHING || voice.status == VoiceStatus.TRANSCRIBING
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.padding(start = 4.dp, end = 2.dp),
    ) {
        // Static under reduce motion, like every other mic ring here.
        val ringScale by animateFloatAsState(
            targetValue = when {
                !listening -> 0f
                kb.reduceMotion -> 1.15f
                else -> 1f + voice.level * 0.5f
            },
            animationSpec = if (kb.reduceMotion) snap() else spring(stiffness = 220f),
            label = "voiceChipPulse",
        )
        if (listening) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .scale(ringScale)
                    .background(kb.accent.copy(alpha = 0.25f), CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .frostGlass(kb, CircleShape, FrostSurface.CHIPS)
                .background(if (listening) kb.toolCircleActive else kb.chip)
                .combinedClickable(onLongClick = onHold, onClick = { if (!busy) onToggle() }),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = kb.accent,
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    Icons.Outlined.Mic,
                    contentDescription = if (listening) {
                        stringResource(R.string.ime_voice_stop_desc)
                    } else {
                        stringResource(R.string.ime_voice_start_desc)
                    },
                    modifier = Modifier.size(17.dp),
                    tint = if (listening) kb.toolCircleActiveIcon else kb.secondaryText,
                )
            }
        }
    }
}

/**
 * The microphone at the end of a keyboard-owned field's strip (#353): a tap
 * dictates into that field, and while it listens a tap finishes the phrase.
 *
 * [mine] says the session in [voice] is this field's. Only then does the button
 * pulse or spin, so a dictation that was typing into the app when the panel
 * came up is never drawn as this field listening.
 */
@Composable
internal fun FieldVoiceMic(
    voice: VoiceUi,
    mine: Boolean,
    side: androidx.compose.ui.unit.Dp = LocalKbTheme.current.fieldButtonDp.dp,
    onToggle: () -> Unit,
) {
    val kb = LocalKbTheme.current
    val listening = mine && voice.status == VoiceStatus.LISTENING
    val busy = mine && (voice.status == VoiceStatus.FINISHING || voice.status == VoiceStatus.TRANSCRIBING)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.padding(start = 2.dp, end = 6.dp),
    ) {
        // Static under reduce motion, like every other mic ring here.
        val ringScale by animateFloatAsState(
            targetValue = when {
                !listening -> 0f
                kb.reduceMotion -> 1.15f
                else -> 1f + voice.level * 0.5f
            },
            animationSpec = if (kb.reduceMotion) snap() else spring(stiffness = 220f),
            label = "fieldVoicePulse",
        )
        if (listening) {
            Box(
                modifier = Modifier
                    .size(side + 2.dp)
                    .scale(ringScale)
                    .background(kb.accent.copy(alpha = 0.25f), CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(side)
                .clip(CircleShape)
                .frostGlass(kb, CircleShape, FrostSurface.CHIPS)
                .background(if (listening) kb.toolCircleActive else kb.chip)
                // The service buzzes for this press itself.
                .clickable(enabled = !busy) { onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = kb.accent,
                    modifier = Modifier.size(side * 15 / 28),
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    Icons.Outlined.Mic,
                    contentDescription = if (listening) {
                        stringResource(R.string.ime_voice_stop_desc)
                    } else {
                        stringResource(R.string.ime_voice_start_desc)
                    },
                    modifier = Modifier.size(side * 17 / 28),
                    tint = if (listening) kb.toolCircleActiveIcon else kb.secondaryText,
                )
            }
        }
    }
}

/**
 * The line a keyboard-owned field's strip shows while a dictation into it
 * runs or has something to say (#353, see `fieldVoiceSpeaks`): the compact
 * bar's own wording, its one action where there is one, and a close button.
 * While it listens, a tap anywhere on the line that is not a button finishes
 * the phrase, as on the bar.
 */
@Composable
internal fun RowScope.FieldVoiceStatus(voice: VoiceUi, onAction: (CaptureVoiceAction) -> Unit) {
    val kb = LocalKbTheme.current
    val feedback = LocalKeyPressFeedback.current
    val listening = voice.status == VoiceStatus.LISTENING
    val stopAnywhere by rememberUpdatedState(listening)
    val act by rememberUpdatedState(onAction)
    val listeningLabel = stringResource(R.string.ime_voice_status_listening)
    val statusText = when {
        voice.status == VoiceStatus.NEED_PERMISSION -> stringResource(R.string.ime_voice_strip_permission)
        voice.status == VoiceStatus.UNAVAILABLE -> stringResource(R.string.ime_voice_strip_unavailable)
        voice.status == VoiceStatus.MIC_BLOCKED -> stringResource(R.string.ime_voice_strip_mic_blocked)
        voice.whisperNeedsModel -> stringResource(R.string.ime_voice_strip_no_model)
        voice.serverNeedsSetup -> stringResource(R.string.ime_voice_strip_no_server)
        listening && voice.clipBased && voice.secondsLeft > 0 ->
            pluralStringResource(R.plurals.ime_voice_status_stops_in, voice.secondsLeft, voice.secondsLeft)
        listening && voice.clipBased && voice.partial.isEmpty() ->
            stringResource(R.string.ime_voice_strip_listening_hint)
        listening -> voiceLineTail(voice.partial).ifEmpty { listeningLabel }
        voice.status == VoiceStatus.TRANSCRIBING ->
            voiceLineTail(voice.partial).ifEmpty { stringResource(voice.transcribingLabelRes()) }
        voice.status == VoiceStatus.FINISHING -> voice.partial.ifEmpty { "…" }
        voice.status == VoiceStatus.ERROR -> voice.errorMessage ?: stringResource(R.string.ime_voice_status_error)
        else -> ""
    }
    Text(
        statusText,
        color = if (voice.partial.isNotEmpty()) kb.toolbarIcon else kb.secondaryText,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { if (stopAnywhere) act(CaptureVoiceAction.TOGGLE) })
            }
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = 8.dp),
    )
    val action = when {
        voice.status == VoiceStatus.NEED_PERMISSION ->
            stringResource(R.string.ime_voice_strip_allow_action) to CaptureVoiceAction.PERMISSION
        voice.whisperNeedsModel || voice.serverNeedsSetup ->
            stringResource(R.string.ime_voice_strip_settings_action) to CaptureVoiceAction.SETTINGS
        else -> null
    }
    if (action != null) {
        Text(
            action.first,
            color = kb.toolCircleActiveIcon,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                .background(kb.toolCircleActive)
                .clickable {
                    feedback()
                    onAction(action.second)
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
    IconHint(stringResource(R.string.ime_voice_strip_close_desc)) {
        Icon(
            Icons.Outlined.Close,
            contentDescription = stringResource(R.string.ime_voice_strip_close_desc),
            tint = kb.toolbarIcon,
            modifier = Modifier
                .clip(RoundedCornerShape(kb.toolRadiusDp.dp))
                .clickable { onAction(CaptureVoiceAction.CLOSE) }
                .padding(6.dp)
                .size(20.dp),
        )
    }
}

internal class RailDrag(
    val stepDp: Float,
    val onEnd: () -> Unit = {},
    val onSteps: (Int) -> Unit,
)

private const val DELETE_DRAG_STEP_DP = 32f

/**
 * ⌫'s drag, on the keyboard's own delete swipe: a preview that grows and
 * shrinks with the finger and deletes on the lift, or deleting as it goes
 * where the field cannot show one.
 */
internal fun railDeleteDrag(swipe: DeleteSwipeCallbacks, byWord: Boolean, feedback: () -> Unit): RailDrag {
    var units = 0
    var previewing = true
    return RailDrag(
        stepDp = DELETE_DRAG_STEP_DP,
        onEnd = {
            if (previewing) {
                if (units > 0) swipe.onCommit() else swipe.onCancel()
            }
            units = 0
            previewing = true
        },
    ) { steps ->
        val target = (units - steps).coerceAtLeast(0)
        if (target == units) return@RailDrag
        if (previewing) {
            val covered = swipe.onSelect(target, byWord, false)
            if (covered >= 0) {
                if (covered != units) feedback()
                units = covered
                return@RailDrag
            }
            previewing = false
            units = 0
        }
        // Deleting as it goes: nothing to give back, so only leftward counts.
        repeat((target - units).coerceAtLeast(0)) {
            feedback()
            swipe.onDeleteUnit(byWord, false)
        }
        units = target
    }
}

/**
 * A rail key's press: its tap, a hold that repeats when [repeatable], and the
 * sideways [drag] when it has one (#925). Shared by the panel's rail and the
 * collapsed bar's backspace.
 */
internal fun Modifier.railKeyGestures(repeatable: Boolean, drag: RailDrag?, onAction: () -> Unit): Modifier = composed {
    val scope = rememberCoroutineScope()
    pointerInput(repeatable, drag) {
        if (drag == null) {
            detectTapGestures(
                onPress = {
                    onAction()
                    var repeat: Job? = null
                    if (repeatable) {
                        repeat = scope.launch {
                            delay(400)
                            while (true) {
                                onAction()
                                delay(120)
                            }
                        }
                    }
                    tryAwaitRelease()
                    repeat?.cancel()
                },
            )
            return@pointerInput
        }
        val slop = viewConfiguration.touchSlop
        val stepPx = drag.stepDp.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown()
            var repeated = false
            val repeat = if (repeatable) {
                scope.launch {
                    delay(400)
                    repeated = true
                    while (true) {
                        onAction()
                        delay(120)
                    }
                }
            } else {
                null
            }
            var dragging = false
            var anchor = down.position.x
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (!dragging && !repeated && kotlin.math.abs(change.position.x - down.position.x) > slop) {
                    dragging = true
                    repeat?.cancel()
                    anchor = change.position.x
                }
                if (dragging) {
                    change.consume()
                    val steps = ((change.position.x - anchor) / stepPx).toInt()
                    if (steps != 0) {
                        anchor += steps * stepPx
                        drag.onSteps(steps)
                    }
                }
            }
            repeat?.cancel()
            when {
                dragging -> drag.onEnd()
                !repeated -> onAction()
            }
        }
    }
}

internal fun voiceLineTail(text: String, max: Int = 48): String {
    if (text.length <= max) return text
    val tail = text.takeLast(max)
    // Start on a word where one starts close by, rather than mid-word.
    val space = tail.indexOf(' ')
    return "…" + if (space in 0 until max / 3) tail.substring(space + 1) else tail
}
