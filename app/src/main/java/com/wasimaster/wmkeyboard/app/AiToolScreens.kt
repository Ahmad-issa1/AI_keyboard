package com.wasimaster.wmkeyboard.app

import com.wasimaster.wmkeyboard.core.netlog.OfflineBuild
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import com.wasimaster.wmkeyboard.app.assistant.SettingsAssistantGate
import com.wasimaster.wmkeyboard.core.settings.AI_STRIP_SUGGEST_CHARS_MAX
import com.wasimaster.wmkeyboard.core.settings.AI_STRIP_SUGGEST_CHARS_MIN
import com.wasimaster.wmkeyboard.core.settings.AiStripComposingDelayRange
import com.wasimaster.wmkeyboard.core.settings.AiStripIdleRange
import com.wasimaster.wmkeyboard.core.settings.AiStripTemperatures
import com.wasimaster.wmkeyboard.core.settings.AiStripTimeoutRange
import com.wasimaster.wmkeyboard.core.settings.SettingsDefaults
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Refresh
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.wasimaster.wmkeyboard.R
import com.wasimaster.wmkeyboard.common.R as CommonR
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmkeyboard.core.tools.AiResearchDepth
import com.wasimaster.wmkeyboard.core.tools.AiActionSpec
import com.wasimaster.wmkeyboard.core.tools.AiActionSurface
import com.wasimaster.wmkeyboard.core.tools.BuiltInAiReplyTones
import com.wasimaster.wmkeyboard.core.tools.ReplyStyle
import com.wasimaster.wmkeyboard.core.tools.AiInputMode
import com.wasimaster.wmkeyboard.core.tools.AiInsertMode
import com.wasimaster.wmkeyboard.core.tools.BuiltInAiActions
import com.wasimaster.wmkeyboard.core.tools.orderedAiActions
import com.wasimaster.wmkeyboard.core.tools.visibleAiActions
import androidx.compose.ui.platform.LocalContext
import com.wasimaster.wmkeyboard.ime.wmtranslate.WmTranslateBridge
import com.wasimaster.wmkeyboard.core.providers.ProviderTool
import com.wasimaster.wmkeyboard.core.settings.AiProvider
import com.wasimaster.wmkeyboard.core.settings.AiProviders
import com.wasimaster.wmkeyboard.core.settings.aiRows
import com.wasimaster.wmkeyboard.core.settings.AiToolRoundsRange
import com.wasimaster.wmkeyboard.core.settings.ToolbarTool
import com.wasimaster.wmkeyboard.core.settings.hasSearchKey
import com.wasimaster.wmkeyboard.core.settings.toolBlocker
import com.wasimaster.wmkeyboard.core.ui.toolAccentPaint
import com.wasimaster.wmkeyboard.core.tools.AiClient
import com.wasimaster.wmkeyboard.core.tools.AiPrompts
import com.wasimaster.wmkeyboard.BuildConfig
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * The AI screen on the settings root (#759): the two AI tools, the chat and
 * the history, which were otherwise reached only through the Tools list.
 *
 * It holds doors, not settings. The provider, key and model stay on the AI
 * writing tools page, because AI reply, the chat and the settings assistant
 * all read them from there, and a second copy here would be two places to
 * keep in step.
 */
@Composable
internal fun AiHubSettings(
    repository: SettingsRepository,
    settings: LiveSettings,
    onNavigate: (String) -> Unit,
) {
    // Disabled in custom slim build
}

@Composable
private fun AiStripMsSlider(
    @StringRes title: Int,
    value: Long,
    range: LongRange,
    default: Long,
    onChange: (Long) -> Unit,
) {
    val format = stringResource(R.string.toolai_strip_suggest_ms_value)
    SliderSetting(
        title,
        value = value.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        display = { format.format((it / 50f).roundToInt() * 50) },
        default = default.toFloat(),
    ) { onChange((it / 50f).roundToInt() * 50L) }
}

/** The AI tool's settings: provider, credentials, output and prompts. */
@Composable
internal fun AiToolSettings(
    repository: SettingsRepository,
    settings: LiveSettings,
    onNavigate: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // The slider readout is a plain lambda, so its format string is resolved
    // here and captured. The format also puts the number through the locale,
    // which is what gives Bengali or Arabic digits.
    val numberFormat = stringResource(R.string.values_number)
    val assistantOn = settings.watch { SettingsAssistantGate.offered(it) }
    // What decides which groups and rows the screen holds; each row reads its
    // own value.
    val aiProvider = settings.watch { it.ai.provider }
    val diffView = settings.watch { it.ai.diffView }
    val phoneAssistant = settings.watch { it.ai.assistant }
    // Tool calling (#470). The search row only appears once a search service
    // is set up — a tool whose every answer is "search is not configured"
    // would cost tokens on every run and do nothing.
    val searchReady = settings.watch { hasSearchKey(it) }
    val toolSearch = settings.watch { it.ai.toolWebSearch }
    val toolFetch = settings.watch { it.ai.toolWebFetch }
    // MCP servers (#573): a turned-on server's tools take rounds like the
    // built-in two, so the rounds slider shows for them too.
    val mcpOn = settings.watch { s -> s.ai.mcpServers.any { it.enabled } }
    // The keyboard's own tools (#698), counted the way the runner offers them.
    val builtInsOn = settings.watch { builtInToolsOn(it.ai.toolPolicies) }
    // Where the text goes rides on the list's "?" rather than as a paragraph
    // between the controls. What each kind needs is in its own description.
    val privacyNote = stringResource(
        if (aiProvider == AiProvider.ON_DEVICE) R.string.toolai_ai_on_device_info
        else R.string.toolai_ai_cloud_info,
    )
    // The services, keys, addresses and models are a provider list, like
    // translate's and search's. One row answers at a time: the one in use.
    ProvidersGroup(
        repository,
        settings,
        ProviderTool.AI,
        titleRes = R.string.toolai_ai_providers_title,
        info = stringResource(R.string.toolai_ai_providers_info) + "\n\n" + privacyNote,
    )
    val rows = settings.watch { it.aiRows() }
    val inUse = settings.watch { it.ai.providerKey }
    if (rows.size > 1) {
        val context = LocalContext.current
        SettingsGroup {
            item {
                ChoiceSetting(
                    R.string.toolai_ai_in_use_title,
                    subtitle = stringResource(R.string.toolai_ai_in_use_subtitle),
                    options = rows.map { it.key to providerTitle(context, it) },
                    selected = inUse,
                    info = stringResource(R.string.toolai_ai_in_use_info),
                ) { key ->
                    val provider = rows.firstOrNull { it.key == key }?.let { AiProviders.of(it.typeId) } ?: return@ChoiceSetting
                    scope.launch { repository.setAiProviderKey(key, provider) }
                }
            }
            // When the one in use fails, ask the next in the list instead.
            item(level = SettingLevel.ADVANCED) {
                ToggleSetting(
                    R.string.toolai_ai_fallback_title,
                    stringResource(R.string.toolai_ai_fallback_subtitle),
                    settings.watch { it.ai.fallbackNext },
                    info = stringResource(R.string.toolai_ai_fallback_info),
                    default = SettingsDefaults.ai.fallbackNext,
                ) { scope.launch { repository.setAiFallbackNext(it) } }
            }
        }
    }
    // A model that sees, looking at pictures for one that cannot: the chat's
    // "Look at a picture" tool and the reply tool's screenshots.
    val describerContext = LocalContext.current
    // Read again only when the AI settings or the provider lists change: it
    // looks at which models are on disk.
    val describerAi = settings.watch { it.ai }
    val describerRows = settings.watch { it.providers }
    val describers = remember(describerAi, describerRows) {
        com.wasimaster.wmkeyboard.ime.aichat.PictureDescriber.candidates(describerContext, settings.value)
    }
    SettingsGroup(stringResource(R.string.toolai_ai_pictures_group_title), level = SettingLevel.STANDARD) {
        item {
            ChoiceSetting(
                R.string.toolai_ai_picture_describer_title,
                subtitle = stringResource(
                    if (describers.isEmpty()) R.string.toolai_ai_picture_describer_none else R.string.toolai_ai_picture_describer_subtitle,
                ),
                options = listOf("" to stringResource(R.string.toolai_ai_picture_describer_off)) +
                    describers.map { it.key to com.wasimaster.wmkeyboard.ime.aichat.PictureDescriber.label(describerContext, it) },
                selected = settings.watch { s -> s.ai.pictureDescriber.takeIf { key -> describers.any { it.key == key } }.orEmpty() },
                default = "",
                info = stringResource(R.string.toolai_ai_picture_describer_info),
            ) { key -> scope.launch { repository.setAiPictureDescriber(key) } }
        }
    }
    // The on-device model manager, each service's extra headers and its
    // F-Droid server address are on that provider's own screen.
    SettingsGroup(stringResource(R.string.toolai_ai_output_title)) {
        if (aiProvider != AiProvider.ON_DEVICE) {
            item(level = SettingLevel.ADVANCED) {
                TokenPresetSetting(
                    title = R.string.toolai_ai_max_tokens_title,
                    subtitle = stringResource(R.string.toolai_ai_max_tokens_subtitle),
                    value = settings.watch { it.ai.maxTokens },
                    presets = MaxTokenPresets,
                    unlimitedLabel = stringResource(R.string.toolai_ai_max_tokens_provider_label),
                    numberFormat = numberFormat,
                ) { scope.launch { repository.setAiMaxTokens(it) } }
            }
        } else {
            item(level = SettingLevel.ADVANCED) {
                TokenPresetSetting(
                    title = R.string.toolai_ai_local_context_title,
                    subtitle = stringResource(R.string.toolai_ai_local_context_subtitle),
                    value = settings.watch { it.ai.localContextTokens },
                    presets = LocalContextPresets,
                    unlimitedLabel = stringResource(R.string.toolai_ai_local_context_model_label),
                    numberFormat = numberFormat,
                ) { scope.launch { repository.setAiLocalContextTokens(it) } }
            }
        }
        item(level = SettingLevel.STANDARD) {
            TextFieldSetting(
                label = stringResource(R.string.toolai_ai_translate_to_label),
                value = settings.watch { it.ai.translateTo },
                hint = stringResource(R.string.toolai_ai_translate_to_hint),
                default = SettingsDefaults.ai.translateTo,
            ) { repository.setAiTranslateTo(it) }
        }
        item(level = SettingLevel.ADVANCED) {
            ToggleSetting(
                R.string.toolai_ai_show_thinking_title,
                stringResource(R.string.toolai_ai_show_thinking_subtitle),
                settings.watch { it.ai.showThinking },
                default = SettingsDefaults.ai.showThinking,
                info = stringResource(R.string.toolai_ai_show_thinking_info),
            ) { scope.launch { repository.setAiShowThinking(it) } }
        }
        item(level = SettingLevel.ADVANCED) {
            ToggleSetting(
                R.string.toolai_ai_model_picker_title,
                stringResource(R.string.toolai_ai_model_picker_subtitle),
                settings.watch { it.ai.panelModelPicker },
                default = SettingsDefaults.ai.panelModelPicker,
                info = stringResource(R.string.toolai_ai_model_picker_info),
            ) { scope.launch { repository.setAiPanelModelPicker(it) } }
        }
        item(level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_ai_diff_title,
                stringResource(R.string.toolai_ai_diff_subtitle),
                diffView,
                default = SettingsDefaults.ai.diffView,
                info = stringResource(R.string.toolai_ai_diff_info),
            ) { scope.launch { repository.setAiDiffView(it) } }
        }
        item(visible = diffView, level = SettingLevel.ADVANCED) {
            ToggleSetting(
                R.string.toolai_ai_diff_first_title,
                stringResource(R.string.toolai_ai_diff_first_subtitle),
                settings.watch { it.ai.diffOpensFirst },
                default = SettingsDefaults.ai.diffOpensFirst,
                info = stringResource(R.string.toolai_ai_diff_first_info),
            ) { scope.launch { repository.setAiDiffOpensFirst(it) } }
        }
    }
    // The continuation chip in the suggestion strip (#944). The one AI feature
    // that sends text without a press, so the row says what goes and where.
    val stripSuggest = settings.watch { it.ai.stripSuggest }
    val stripWordOnly = settings.watch { it.ai.stripSuggestWordOnly }
    val stripChars = settings.watch { it.ai.stripSuggestChars }
    val stripComposing = settings.watch { it.ai.stripSuggestComposing }
    SettingsGroup(
        stringResource(R.string.toolai_strip_suggest_group_title),
        info = stringResource(R.string.toolai_strip_suggest_info),
    ) {
        item {
            ToggleSetting(
                R.string.toolai_strip_suggest_title,
                when {
                    aiProvider == AiProvider.ON_DEVICE ->
                        stringResource(R.string.toolai_strip_suggest_subtitle_on_device)
                    stripWordOnly -> stringResource(R.string.toolai_strip_suggest_subtitle_word)
                    else -> stringResource(R.string.toolai_strip_suggest_subtitle_cloud, numberFormat.format(stripChars))
                },
                stripSuggest,
                default = SettingsDefaults.ai.stripSuggest,
                info = stringResource(R.string.toolai_strip_suggest_info),
            ) { scope.launch { repository.setAiStripSuggest(it) } }
        }
        item(visible = stripSuggest, level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_strip_suggest_word_only_title,
                stringResource(R.string.toolai_strip_suggest_word_only_subtitle),
                stripWordOnly,
                default = SettingsDefaults.ai.stripSuggestWordOnly,
                info = stringResource(R.string.toolai_strip_suggest_word_only_info),
            ) { scope.launch { repository.setAiStripSuggestWordOnly(it) } }
        }
        item(visible = stripSuggest && !stripWordOnly, level = SettingLevel.ADVANCED) {
            SliderSetting(
                R.string.toolai_strip_suggest_chars_title,
                subtitle = stringResource(R.string.toolai_strip_suggest_chars_subtitle),
                value = stripChars.toFloat(),
                range = AI_STRIP_SUGGEST_CHARS_MIN.toFloat()..AI_STRIP_SUGGEST_CHARS_MAX.toFloat(),
                display = { numberFormat.format((it / 10f).roundToInt() * 10) },
                default = SettingsDefaults.ai.stripSuggestChars.toFloat(),
                info = stringResource(R.string.toolai_strip_suggest_chars_info),
            ) { scope.launch { repository.setAiStripSuggestChars((it / 10f).roundToInt() * 10) } }
        }
        item(visible = stripSuggest, level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_strip_suggest_composing_title,
                stringResource(R.string.toolai_strip_suggest_composing_subtitle),
                stripComposing,
                default = SettingsDefaults.ai.stripSuggestComposing,
                info = stringResource(R.string.toolai_strip_suggest_composing_info),
            ) { scope.launch { repository.setAiStripSuggestComposing(it) } }
        }
        // Off only with the other on: both off is the main switch's job.
        item(visible = stripSuggest && stripComposing, level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_strip_suggest_after_word_title,
                stringResource(R.string.toolai_strip_suggest_after_word_subtitle),
                settings.watch { it.ai.stripSuggestAfterWord },
                default = SettingsDefaults.ai.stripSuggestAfterWord,
                info = stringResource(R.string.toolai_strip_suggest_after_word_info),
            ) { scope.launch { repository.setAiStripSuggestAfterWord(it) } }
        }
        item(visible = stripSuggest, level = SettingLevel.ADVANCED) {
            ToggleSetting(
                R.string.toolai_strip_suggest_after_words_title,
                stringResource(R.string.toolai_strip_suggest_after_words_subtitle),
                settings.watch { it.ai.stripSuggestAfterWords },
                default = SettingsDefaults.ai.stripSuggestAfterWords,
                info = stringResource(R.string.toolai_strip_suggest_after_words_info),
            ) { scope.launch { repository.setAiStripSuggestAfterWords(it) } }
        }
        item(visible = stripSuggest, level = SettingLevel.ADVANCED) {
            AiStripMsSlider(
                R.string.toolai_strip_suggest_idle_title,
                settings.watch { it.ai.stripSuggestIdleMs },
                AiStripIdleRange,
                SettingsDefaults.ai.stripSuggestIdleMs,
            ) { ms -> scope.launch { repository.setAiStripSuggestIdle(ms) } }
        }
        item(visible = stripSuggest, level = SettingLevel.ADVANCED) {
            AiStripMsSlider(
                R.string.toolai_strip_suggest_timeout_title,
                settings.watch { it.ai.stripSuggestTimeoutMs },
                AiStripTimeoutRange,
                SettingsDefaults.ai.stripSuggestTimeoutMs,
            ) { ms -> scope.launch { repository.setAiStripSuggestTimeout(ms) } }
        }
        item(visible = stripSuggest && stripComposing, level = SettingLevel.ADVANCED) {
            AiStripMsSlider(
                R.string.toolai_strip_suggest_composing_delay_title,
                settings.watch { it.ai.stripSuggestComposingDelayMs },
                AiStripComposingDelayRange,
                SettingsDefaults.ai.stripSuggestComposingDelayMs,
            ) { ms -> scope.launch { repository.setAiStripSuggestComposingDelay(ms) } }
        }
        item(visible = stripSuggest && stripComposing, level = SettingLevel.ADVANCED) {
            AiStripMsSlider(
                R.string.toolai_strip_suggest_composing_timeout_title,
                settings.watch { it.ai.stripSuggestComposingTimeoutMs },
                AiStripTimeoutRange,
                SettingsDefaults.ai.stripSuggestComposingTimeoutMs,
            ) { ms -> scope.launch { repository.setAiStripSuggestComposingTimeout(ms) } }
        }
        // #1048's extras: when to ask, whom, how freely, and where not.
        item(visible = stripSuggest, level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_strip_suggest_only_unsure_title,
                stringResource(R.string.toolai_strip_suggest_only_unsure_subtitle),
                settings.watch { it.ai.stripSuggestOnlyUnsure },
                default = SettingsDefaults.ai.stripSuggestOnlyUnsure,
                info = stringResource(R.string.toolai_strip_suggest_only_unsure_info),
            ) { scope.launch { repository.setAiStripSuggestOnlyUnsure(it) } }
        }
        item(visible = stripSuggest && rows.size > 1, level = SettingLevel.STANDARD) {
            val context = LocalContext.current
            ChoiceSetting(
                R.string.toolai_strip_suggest_provider_title,
                subtitle = stringResource(R.string.toolai_strip_suggest_provider_subtitle),
                options = listOf("" to stringResource(R.string.toolai_strip_suggest_provider_same)) +
                    rows.map { it.key to providerTitle(context, it) },
                selected = settings.watch { s -> s.ai.stripSuggestProvider.takeIf { key -> rows.any { it.key == key } }.orEmpty() },
                default = "",
                info = stringResource(R.string.toolai_strip_suggest_provider_info),
            ) { key -> scope.launch { repository.setAiStripSuggestProvider(key) } }
        }
        item(visible = stripSuggest, level = SettingLevel.ADVANCED) {
            ChoiceSetting(
                R.string.toolai_strip_suggest_temperature_title,
                subtitle = stringResource(R.string.toolai_strip_suggest_temperature_subtitle),
                options = AiStripTemperatures.map { value ->
                    value to stringResource(
                        when {
                            value < 0f -> R.string.toolai_strip_suggest_temperature_default
                            value < 0.5f -> R.string.toolai_strip_suggest_temperature_focused
                            value < 0.9f -> R.string.toolai_strip_suggest_temperature_balanced
                            else -> R.string.toolai_strip_suggest_temperature_varied
                        },
                    )
                },
                selected = settings.watch { s ->
                    AiStripTemperatures.firstOrNull { it == s.ai.stripSuggestTemperature } ?: AiStripTemperatures.first()
                },
                default = SettingsDefaults.ai.stripSuggestTemperature,
                info = stringResource(R.string.toolai_strip_suggest_temperature_info),
            ) { value -> scope.launch { repository.setAiStripSuggestTemperature(value) } }
        }
        item(visible = stripSuggest, level = SettingLevel.ADVANCED) {
            TextFieldSetting(
                label = stringResource(R.string.toolai_strip_suggest_prompt_title),
                value = settings.value.ai.stripSuggestPrompt,
                hint = stringResource(R.string.toolai_strip_suggest_prompt_hint),
                default = "",
            ) { repository.setAiStripSuggestPrompt(it) }
        }
    }
    // One switch per keyboard language, for a language the model writes
    // badly or a language the user would rather not send (#1048).
    val stripLanguages = settings.watch { s -> s.enabledLanguages.map { it.id to it.displayName.substringBefore(" · ") } }
    if (stripSuggest && stripLanguages.size > 1) {
        val off = settings.watch { it.ai.stripSuggestOffLanguages }
        SettingsGroup(
            stringResource(R.string.toolai_strip_suggest_languages_title),
            info = stringResource(R.string.toolai_strip_suggest_languages_info),
        ) {
            for ((id, name) in stripLanguages) {
                item(key = "strip_lang_$id", level = SettingLevel.ADVANCED) {
                    ToggleSetting(
                        title = name,
                        subtitle = null,
                        checked = id !in off,
                    ) { on -> scope.launch { repository.setAiStripSuggestLanguage(id, on) } }
                }
            }
        }
    }
    SettingsGroup(
        stringResource(R.string.toolai_ai_tools_group_title),
        info = stringResource(
            if (AiClient.supportsNativeTools(aiProvider)) {
                R.string.toolai_ai_tools_info
            } else {
                // Brave and an on-device model are told about tools in the
                // prompt instead, which smaller models follow badly. Say so
                // here rather than letting it read as a bug.
                R.string.toolai_ai_tools_info_fallback
            },
        ),
        level = SettingLevel.STANDARD,
    ) {
        item(visible = searchReady && !OfflineBuild.isThisBuild, waitsOnSetting = !OfflineBuild.isThisBuild) {
            ToggleSetting(
                R.string.toolai_ai_tool_search_title,
                stringResource(R.string.toolai_ai_tool_search_subtitle),
                toolSearch,
                default = SettingsDefaults.ai.toolWebSearch,
                info = stringResource(R.string.toolai_ai_tool_search_info),
            ) { scope.launch { repository.setAiToolWebSearch(it) } }
        }
        item(visible = !searchReady, waitsOnSetting = false) {
            NavRow(
                title = R.string.toolai_ai_tool_search_needs_setup_title,
                subtitle = stringResource(R.string.toolai_ai_tool_search_needs_setup_subtitle),
                onClick = { onNavigate(toolRoute(ToolbarTool.WEB_SEARCH)) },
            )
        }
        item(visible = !OfflineBuild.isThisBuild, waitsOnSetting = false) {
            ToggleSetting(
                R.string.toolai_ai_tool_fetch_title,
                stringResource(R.string.toolai_ai_tool_fetch_subtitle),
                toolFetch,
                info = stringResource(R.string.toolai_ai_tool_fetch_info),
                default = SettingsDefaults.ai.toolWebFetch,
            ) { scope.launch { repository.setAiToolWebFetch(it) } }
        }
        item {
            NavRow(
                title = R.string.toolai_ai_builtin_title,
                subtitle = stringResource(R.string.toolai_ai_builtin_subtitle),
                value = numberFormat.format(builtInsOn),
                route = AI_BUILT_IN_TOOLS_ROUTE,
                onClick = { onNavigate(AI_BUILT_IN_TOOLS_ROUTE) },
            )
        }
        // An MCP server is reached over a socket, which the offline build may not open.
        item(visible = !OfflineBuild.isThisBuild, level = SettingLevel.ADVANCED, waitsOnSetting = false) {
            // The count is of the servers that are on, which is what decides
            // whether the model is offered anything from them at all.
            val enabledServers = settings.watch { s -> s.ai.mcpServers.count { it.enabled } }
            NavRow(
                title = R.string.toolai_ai_mcp_title,
                subtitle = stringResource(R.string.toolai_ai_mcp_subtitle),
                value = numberFormat.format(enabledServers),
                route = "ai_mcp",
                onClick = { onNavigate("ai_mcp") },
            )
        }
        item(visible = toolFetch || (toolSearch && searchReady) || mcpOn || builtInsOn > 0, level = SettingLevel.ADVANCED) {
            SliderSetting(
                R.string.toolai_ai_tool_rounds_title,
                subtitle = stringResource(R.string.toolai_ai_tool_rounds_subtitle),
                value = settings.watch { it.ai.toolMaxRounds }.toFloat(),
                range = AiToolRoundsRange.first.toFloat()..AiToolRoundsRange.last.toFloat(),
                display = { numberFormat.format(it.roundToInt()) },
                info = stringResource(R.string.toolai_ai_tool_rounds_info),
                default = SettingsDefaults.ai.toolMaxRounds.toFloat(),
            ) { scope.launch { repository.setAiToolMaxRounds(it.roundToInt()) } }
        }
    }
    SettingsGroup(stringResource(R.string.toolai_ai_chat_group_title)) {
        item {
            NavRow(
                title = R.string.toolai_ai_chat_nav_title,
                subtitle = stringResource(R.string.toolai_ai_chat_nav_subtitle),
                route = "ai_chat",
                onClick = { onNavigate("ai_chat") },
            )
        }
        // Gone while the assistant is turned off (#830).
        item(visible = assistantOn, level = SettingLevel.STANDARD) {
            NavRow(
                title = R.string.settings_assistant_title,
                subtitle = stringResource(R.string.settings_assistant_nav_subtitle),
                route = "settings_assistant",
                onClick = { onNavigate("settings_assistant") },
            )
        }
        // The chat on the keyboard's AI panel (#280). Off by default: a prompt
        // is often more than one line, and the panel has a Send button.
        item(level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_chat_enter_sends_title,
                stringResource(R.string.toolai_chat_enter_sends_subtitle),
                settings.watch { it.ai.chatEnterSends },
                default = SettingsDefaults.ai.chatEnterSends,
                info = stringResource(R.string.toolai_chat_enter_sends_info),
            ) { scope.launch { repository.setAiChatEnterSends(it) } }
        }
        // The model that answered names the chat (#882), on both chats.
        item(level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_chat_auto_rename_title,
                stringResource(R.string.toolai_chat_auto_rename_subtitle),
                settings.watch { it.ai.chatAutoRename },
                default = SettingsDefaults.ai.chatAutoRename,
                info = stringResource(R.string.toolai_chat_auto_rename_info),
            ) { scope.launch { repository.setAiChatAutoRename(it) } }
        }
        // Suggested next questions under an answer, from cloud models only.
        item(level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_chat_follow_ups_title,
                stringResource(R.string.toolai_chat_follow_ups_subtitle),
                settings.watch { it.ai.chatFollowUps },
                default = SettingsDefaults.ai.chatFollowUps,
                info = stringResource(R.string.toolai_chat_follow_ups_info),
            ) { scope.launch { repository.setAiChatFollowUps(it) } }
        }
        // Answers read out like a voice assistant's (#1402).
        item(level = SettingLevel.STANDARD) {
            ChoiceSetting(
                R.string.toolai_chat_speak_title,
                subtitle = stringResource(R.string.toolai_chat_speak_subtitle),
                options = listOf(
                    com.wasimaster.wmkeyboard.core.tools.AiSpeakReplies.OFF to stringResource(R.string.toolai_chat_speak_off),
                    com.wasimaster.wmkeyboard.core.tools.AiSpeakReplies.VOICE to stringResource(R.string.toolai_chat_speak_voice),
                    com.wasimaster.wmkeyboard.core.tools.AiSpeakReplies.ALWAYS to stringResource(R.string.toolai_chat_speak_always),
                ),
                selected = settings.watch { it.ai.chatSpeak },
                default = SettingsDefaults.ai.chatSpeak,
                info = stringResource(R.string.toolai_chat_speak_info),
            ) { scope.launch { repository.setAiChatSpeak(it) } }
        }
        // The chat's Deep research mode: how far a report goes, and whether
        // its plan waits for Start. It researches the web, so not offline.
        item(visible = !OfflineBuild.isThisBuild, level = SettingLevel.STANDARD, waitsOnSetting = false) {
            ChoiceSetting(
                R.string.toolai_research_depth_title,
                subtitle = stringResource(R.string.toolai_research_depth_subtitle),
                options = listOf(
                    AiResearchDepth.QUICK to stringResource(R.string.toolai_research_depth_quick),
                    AiResearchDepth.STANDARD to stringResource(R.string.toolai_research_depth_standard),
                    AiResearchDepth.DEEP to stringResource(R.string.toolai_research_depth_deep),
                ),
                selected = settings.watch { it.ai.research.depth },
                default = SettingsDefaults.ai.research.depth,
                info = stringResource(R.string.toolai_research_depth_info),
            ) { scope.launch { repository.setAiResearchDepth(it) } }
        }
        item(visible = !OfflineBuild.isThisBuild, level = SettingLevel.ADVANCED, waitsOnSetting = false) {
            ToggleSetting(
                R.string.toolai_research_review_plan_title,
                stringResource(R.string.toolai_research_review_plan_subtitle),
                settings.watch { it.ai.research.reviewPlan },
                default = SettingsDefaults.ai.research.reviewPlan,
                info = stringResource(R.string.toolai_research_review_plan_info),
            ) { scope.launch { repository.setAiResearchReviewPlan(it) } }
        }
        // "Ask AI" in other apps' selection menus (#897). AskAiSelectionMenu
        // switches the entry from the setting, here or from a backup alike.
        item(level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_ai_selection_menu_title,
                stringResource(R.string.toolai_ai_selection_menu_subtitle),
                settings.watch { it.ai.selectionMenu },
                default = SettingsDefaults.ai.selectionMenu,
                info = stringResource(R.string.toolai_ai_selection_menu_info),
            ) { scope.launch { repository.setAiSelectionMenu(it) } }
        }
        // The phone's digital assistant (#1143). SystemVoiceComponents
        // switches the service from the setting, here or from a backup alike.
        item(level = SettingLevel.STANDARD) {
            ToggleSetting(
                R.string.toolai_assistant_title,
                stringResource(R.string.toolai_assistant_subtitle),
                phoneAssistant,
                info = stringResource(R.string.toolai_assistant_info),
                default = SettingsDefaults.ai.assistant,
            ) { scope.launch { repository.setAiAssistant(it) } }
        }
        if (phoneAssistant) item(level = SettingLevel.STANDARD) {
            val context = LocalContext.current
            NavRow(
                R.string.toolai_assistant_pick_title,
                stringResource(R.string.toolai_assistant_pick_subtitle),
            ) { openVoiceInputSettings(context, R.string.toolai_assistant_pick_hint) }
        }
    }
    SettingsGroup(stringResource(R.string.toolai_ai_actions_group_title)) {
        item {
            val visibleCount = settings.watch {
                visibleAiActions(
                    it.ai.customActions,
                    it.ai.actionOrder,
                    it.ai.hiddenActions,
                ).size
            }
            NavRow(
                title = R.string.toolai_ai_actions_title,
                subtitle = stringResource(R.string.toolai_ai_actions_subtitle),
                value = numberFormat.format(visibleCount),
                onClick = { onNavigate("ai_actions") },
            )
        }
    }
    SettingsGroup(stringResource(R.string.toolai_ai_history_group_title), level = SettingLevel.STANDARD) {
        item {
            // Always reachable, turned on or not, so "Delete all history" does
            // not disappear along with the switch that filled it.
            NavRow(
                title = R.string.toolai_ai_history_nav_title,
                subtitle = stringResource(R.string.toolai_ai_history_nav_subtitle),
                onClick = { onNavigate("ai_history") },
            )
        }
    }
}
/**
 * Response-length steps for a cloud or self-hosted service. They rise by
 * doubling rather than in even steps, because what the user is choosing between
 * is "a paragraph" and "a whole document", not 4,000 versus 5,000 tokens.
 */
private val MaxTokenPresets =
    listOf(1024, 2048, 4096, 8192, 16_384, 32_768, 65_536, 131_072)
/**
 * Context-window steps for an on-device model. Far smaller: this is the window
 * the model is loaded with, and a phone pays for every token of it in memory.
 */
private val LocalContextPresets = listOf(1024, 2048, 4096, 8192, 16_384)
/**
 * A token count picked from steps rather than dragged on a slider. `0` selects
 * [unlimitedLabel], which sends no number at all.
 *
 * A slider cannot do this job any more: the range now spans 1,024 to 131,072,
 * and no thumb lands on a useful value across that span. The steps also make
 * "no limit" selectable, which a numeric slider has nowhere to put.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TokenPresetSetting(
    @StringRes title: Int,
    subtitle: String,
    value: Int,
    presets: List<Int>,
    unlimitedLabel: String,
    numberFormat: String,
    onPick: (Int) -> Unit,
) {
    ControlSetting(title, subtitle = subtitle) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            for (preset in presets) {
                FilterChip(
                    selected = value == preset,
                    onClick = { onPick(preset) },
                    label = { Text(numberFormat.format(preset), maxLines = 1) },
                )
            }
            FilterChip(
                selected = value <= 0,
                onClick = { onPick(0) },
                label = { Text(unlimitedLabel, maxLines = 1) },
            )
        }
    }
}
/**
 * One AI action's editor, as flights name it.
 *
 * The navigation route with its argument filled in, which is what a flight is
 * keyed on: the pattern (`ai_action_edit/{actionId}`) is the same string for every
 * action and would hang one key on all of them.
 */
internal fun aiActionEditRoute(actionId: String): String = "ai_action_edit/$actionId"

// ---- AI actions ----

/**
 * The buttons on the AI panel: reorder them, turn them off, edit one, or write
 * a new one.
 *
 * A shipped action is never deleted. Editing one stores a spec under the same
 * id that shadows it, so "Reset" drops that spec and the shipped version comes
 * back; turning one off only takes it off the panel.
 */
@Composable
internal fun AiActionsSettings(
    repository: SettingsRepository,
    settings: LiveSettings,
    onNavigate: (String) -> Unit,
    // The AI tool's actions, or the AI reply tool's tones (#234): the same
    // list, editor and storage, each showing only its own surface.
    surface: AiActionSurface = AiActionSurface.TRANSFORM,
) {
    // Disabled in custom slim build
}

@Composable
internal fun aiActionName(spec: AiActionSpec): String =
    (BuiltInAiActions.labelRes(spec) ?: BuiltInAiReplyTones.labelRes(spec))?.let { stringResource(it) } ?: spec.name
/** The one-line recap under an action's name on the list screen. */
@Composable
internal fun AiActionEditor(
    repository: SettingsRepository,
    settings: LiveSettings,
    actionId: String,
    onDone: () -> Unit,
) {
    // Disabled in custom slim build
}

