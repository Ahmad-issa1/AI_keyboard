package com.wasimaster.wmkeyboard.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.wasimaster.wmkeyboard.R
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Chat
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Description
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Mic
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Translate
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import com.wasimaster.wmkeyboard.ime.aichat.AskAiLaunch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * What the assistant gesture opens (#1143): a short menu at the bottom of the
 * screen, over the app it was opened from. Every choice ends in the AI chat
 * sheet ([AskAiActivity]), which is the same chat as Tools › AI › Chat, so
 * its models, tools and history are the ones set up there:
 *
 * - **Ask about this screen**, **Explain this screen** and **Translate this
 *   screen** attach the screen's text, the last two with a question already
 *   written in the message box. Nothing is sent until the user sends it.
 * - **New chat** opens the chat with nothing attached.
 *
 * The screen actions show only when Android sent the screen's text, which
 * it does when **Use text from screen** is on in its assistant settings; a
 * line says so otherwise, with the way there.
 */
class AssistMenuActivity : ComponentActivity() {

    private lateinit var repository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        repository = SettingsRepository(applicationContext)
        val screen = intent?.getStringExtra(AskAiLaunch.EXTRA_SCREEN_TEXT).orEmpty()
        val language = Locale.getDefault().getDisplayLanguage(Locale.getDefault())
        setContent {
            val stored = repository.settings.collectAsStateWithLifecycle(null as KeyboardSettings?)
            val settings = stored.value ?: return@setContent
            AppTheme(settings) {
                AssistMenu(
                    hasScreen = screen.isNotBlank(),
                    onAsk = { draft, withScreen -> openChat(draft, withScreen) },
                    explainDraft = stringResource(R.string.assist_explain_draft),
                    translateDraft = stringResource(R.string.assist_translate_draft, language),
                    onScreenSettings = {
                        openVoiceInputSettings(this)
                        finish()
                    },
                    onClose = ::finish,
                )
            }
        }
    }

    /** The AI chat sheet, with [draft] in its message box and the screen attached when [withScreen]. */
    private fun openChat(draft: String, withScreen: Boolean) {
        val chat = Intent(this, AskAiActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (withScreen) {
            intent?.getStringExtra(AskAiLaunch.EXTRA_SCREEN_TEXT)?.let { chat.putExtra(AskAiLaunch.EXTRA_SCREEN_TEXT, it) }
            intent?.getStringExtra(AskAiLaunch.EXTRA_SCREEN_PACKAGE)?.let { chat.putExtra(AskAiLaunch.EXTRA_SCREEN_PACKAGE, it) }
        }
        if (draft.isNotBlank()) chat.putExtra(AskAiActivity.EXTRA_DRAFT, draft)
        startActivity(chat)
        finish()
    }
}

@Composable
private fun AssistMenu(
    hasScreen: Boolean,
    onAsk: (draft: String, withScreen: Boolean) -> Unit,
    explainDraft: String,
    translateDraft: String,
    onScreenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val noRipple = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = ASSIST_SCRIM_ALPHA))
            .clickable(interactionSource = noRipple, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column(Modifier.navigationBarsPadding().padding(vertical = 12.dp)) {
                if (hasScreen) {
                    AssistItem(Icons.Outlined.Visibility, stringResource(R.string.assist_ask_screen)) { onAsk("", true) }
                    AssistItem(Icons.Outlined.Description, stringResource(R.string.assist_explain_screen)) {
                        onAsk(explainDraft, true)
                    }
                    AssistItem(Icons.Outlined.Translate, stringResource(R.string.assist_translate_screen)) {
                        onAsk(translateDraft, true)
                    }
                }
                AssistItem(Icons.Outlined.Chat, stringResource(R.string.assist_new_chat)) { onAsk("", false) }
                if (!hasScreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.assist_no_screen),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onScreenSettings) { Text(stringResource(R.string.assist_no_screen_action)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistItem(icon: ImageVector, title: String, supporting: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (supporting != null) {
            { Text(supporting, color = MaterialTheme.colorScheme.error) }
        } else {
            null
        },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

private const val ASSIST_SCRIM_ALPHA = 0.32f
