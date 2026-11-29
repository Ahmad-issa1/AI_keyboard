package com.wasimaster.wmkeyboard.app

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmkeyboard.R
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.VisibilityOff
import com.wasimaster.wmkeyboard.core.settings.AiProvider
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import com.wasimaster.wmkeyboard.core.tools.McpAuth
import com.wasimaster.wmkeyboard.core.tools.McpAuthState
import com.wasimaster.wmkeyboard.core.tools.McpCatalogEntry
import com.wasimaster.wmkeyboard.core.tools.McpCatalogStore
import com.wasimaster.wmkeyboard.core.tools.McpClient
import com.wasimaster.wmkeyboard.core.tools.McpConfigImport
import com.wasimaster.wmkeyboard.core.tools.McpHeader
import com.wasimaster.wmkeyboard.core.tools.McpServerSpec
import com.wasimaster.wmkeyboard.core.tools.McpTool
import com.wasimaster.wmkeyboard.core.tools.McpToolPolicy
import com.wasimaster.wmkeyboard.core.tools.McpTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---- MCP servers (#573) ----

/**
 * One MCP server's editor, as flights name it. The pattern
 * (`ai_mcp_edit/{serverId}`) is the same string for every server and would
 * hang one key on all of them; see [aiActionEditRoute].
 */
internal fun aiMcpEditRoute(serverId: String): String = "ai_mcp_edit/$serverId"

/**
 * Past this many tools on offer, the list warns. Every tool's name, description
 * and input schema go into every request, so thirty tools can cost more than
 * the text the user asked about.
 */
@Composable
internal fun AiMcpSettings(
    repository: SettingsRepository,
    settings: LiveSettings,
    onNavigate: (String) -> Unit,
) {
    // Disabled in custom slim build
}

@StringRes
private fun McpConfigImport.SkipReason.labelRes(): Int = when (this) {
    McpConfigImport.SkipReason.COMMAND -> R.string.toolai_ai_mcp_skip_command
    McpConfigImport.SkipReason.NO_URL -> R.string.toolai_ai_mcp_skip_no_url
    McpConfigImport.SkipReason.BAD_URL -> R.string.toolai_ai_mcp_skip_bad_url
}

@StringRes
private fun McpTransport.labelRes(): Int = when (this) {
    McpTransport.AUTO -> R.string.toolai_ai_mcp_transport_auto_label
    McpTransport.STREAMABLE_HTTP -> R.string.toolai_ai_mcp_transport_http_label
    McpTransport.SSE -> R.string.toolai_ai_mcp_transport_sse_label
}

@StringRes
private fun McpToolPolicy.labelRes(): Int = when (this) {
    McpToolPolicy.ALLOW -> R.string.toolai_ai_mcp_policy_allow_label
    McpToolPolicy.ASK -> R.string.toolai_ai_mcp_policy_ask_label
    McpToolPolicy.OFF -> R.string.toolai_ai_mcp_policy_off_label
}

/** What the last Connect on the editor came back with. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiMcpEditor(
    repository: SettingsRepository,
    settings: LiveSettings,
    serverId: String,
    onDone: () -> Unit,
) {
    // Disabled in custom slim build
}

@Composable
internal fun AiProviderHeadersGroup(
    repository: SettingsRepository,
    settings: LiveSettings,
    provider: AiProvider,
) {
    val scope = rememberCoroutineScope()
    val headers = remember(provider) {
        mutableStateListOf<McpHeader>().apply {
            addAll(settings.value.ai.providerHeaders[provider.name].orEmpty())
        }
    }
    fun save() {
        val snapshot = headers.toList()
        scope.launch { repository.setAiProviderHeaders(provider, snapshot) }
    }
    SettingsGroup(
        stringResource(R.string.toolai_ai_provider_headers_title),
        info = stringResource(R.string.toolai_ai_provider_headers_info),
    ) {
        headers.forEachIndexed { index, header ->
            item {
                McpHeaderRow(
                    header,
                    onChange = {
                        if (index < headers.size) {
                            headers[index] = it
                            save()
                        }
                    },
                    onDelete = {
                        if (index < headers.size) {
                            headers.removeAt(index)
                            save()
                        }
                    },
                )
            }
        }
        item {
            TextButton(
                onClick = { headers.add(McpHeader()) },
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.toolai_ai_mcp_header_add_action))
            }
        }
    }
}

/**
 * A server that starts as a program on a computer, imported from a config:
 * the line that runs it behind a bridge the keyboard can reach, to copy into
 * Termux or a computer's terminal.
 */
@Composable
private fun McpHeaderRow(
    header: McpHeader,
    onChange: (McpHeader) -> Unit,
    onDelete: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            OutlinedTextField(
                value = header.name,
                onValueChange = { onChange(header.copy(name = it)) },
                label = { Text(stringResource(R.string.toolai_ai_mcp_header_name_label)) },
                placeholder = { Text(stringResource(R.string.toolai_ai_mcp_header_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = header.value,
                onValueChange = { onChange(header.copy(value = it)) },
                label = { Text(stringResource(R.string.toolai_ai_mcp_header_value_label)) },
                placeholder = { Text(stringResource(R.string.toolai_ai_mcp_header_value_hint)) },
                singleLine = true,
                visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { shown = !shown }) {
                        Icon(
                            if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(
                                if (shown) {
                                    R.string.toolai_ai_mcp_header_hide_desc
                                } else {
                                    R.string.toolai_ai_mcp_header_show_desc
                                },
                            ),
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.toolai_ai_mcp_header_delete_desc),
            )
        }
    }
}

/**
 * One tool and its Run / Ask / Off choice. The server's own read-only and
 * destructive marks show as badges, since they are what the default was
 * decided from and what a user changing it most wants to know.
 */
@Composable
internal fun ToolPolicyChoices(
    policy: McpToolPolicy,
    onPick: (McpToolPolicy) -> Unit,
    modifier: Modifier = Modifier,
) {
    val choices = McpToolPolicy.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        choices.forEachIndexed { index, choice ->
            SegmentedButton(
                selected = policy == choice,
                onClick = { onPick(choice) },
                shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                label = { Text(stringResource(choice.labelRes()), maxLines = 1) },
            )
        }
    }
}

internal fun isPlainRemoteHttp(url: String): Boolean {
    val lower = url.trim().lowercase()
    if (!lower.startsWith("http://")) return false
    val authority = lower.removePrefix("http://")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('@')
    val host = if (authority.startsWith("[")) {
        authority.removePrefix("[").substringBefore(']')
    } else {
        authority.substringBefore(':')
    }
    return host.isNotEmpty() && !isLocalHost(host)
}

private fun isLocalHost(host: String): Boolean {
    if (host == "localhost" || host == "::1" || host.endsWith(".localhost") || host.endsWith(".local")) return true
    val parts = host.split('.').mapNotNull { it.toIntOrNull() }
    if (parts.size != 4) return false
    return when (parts[0]) {
        10, 127 -> true
        192 -> parts[1] == 168
        172 -> parts[1] in 16..31
        169 -> parts[1] == 254
        else -> false
    }
}
