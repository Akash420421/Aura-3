package ai.antigem.ui.voice

import ai.antigem.theme.AppColors
import ai.antigem.theme.ChatType
import ai.antigem.ui.components.uiSurfacePanel
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ai.skydive.agent.DeepxVoiceHost
import ai.skydive.agent.accessibility.SkydiveAccessibilityService
import ai.skydive.agent.core.AgentPrefs
import ai.skydive.agent.core.BrainProviderType
import ai.skydive.agent.core.VoiceLanguagePref
import ai.skydive.agent.service.McpState
import ai.skydive.agent.service.VoiceOrbState
import ai.skydive.agent.voice.JarvisSessionManager
import ai.skydive.agent.voice.SmartVoiceKeyHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Aura Voice mode page:
 * - Layout matches Screenshot 2 (greeting, 3D particle orb, bottom Screen / Start / Language bar)
 * - Styling uses AntiGem v3.0.0-beta.11 Liquid Glass surfaces & active MaterialTheme colors
 * - Powered 100% by Dipeshkrydv/deepx-jarvis (VoiceAssistantEngine + JarvisLiveAudioEngine)
 */
@Composable
internal fun AuraVoicePage(
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f

    val isInCall by McpState.isInLiveCall.collectAsState()
    val orbState by McpState.orbState.collectAsState()
    val speakAmp by McpState.speakAmplitude.collectAsState()
    val micRmsDb by McpState.micRmsDb.collectAsState()
    val callMuted by McpState.callMuted.collectAsState()
    val caption by McpState.caption.collectAsState()
    val liveModeLabel by McpState.liveModeLabel.collectAsState()
    val sessionState by JarvisSessionManager.state.collectAsState()
    val accessibilityOn by McpState.accessibilityConnected.collectAsState()
    val pendingConfirm by McpState.pendingConfirmation.collectAsState()

    var languagePref by remember { mutableStateOf(AgentPrefs.getVoiceLanguage(context)) }
    var userName by remember { mutableStateOf(AgentPrefs.getUserName(context).ifBlank { "Akash" }) }
    var showKeyDialog by remember { mutableStateOf(false) }

    val hasGeminiKey = remember(showKeyDialog, isVisible) {
        AgentPrefs.getEffectiveGeminiApiKey(context).isNotBlank()
    }
    val audioLevel = remember(orbState, speakAmp, micRmsDb, isInCall) {
        when {
            !isInCall -> 0f
            orbState == VoiceOrbState.SPEAKING -> speakAmp.coerceIn(0f, 1f)
            orbState == VoiceOrbState.LISTENING -> ((micRmsDb + 45f) / 45f).coerceIn(0f, 1f)
            else -> 0.12f
        }
    }

    fun startVoiceCall() {
        if (AgentPrefs.getEffectiveGeminiApiKey(context).isBlank()) {
            showKeyDialog = true
            return
        }
        val (_, engine) = DeepxVoiceHost.getOrCreateSharedVoice(context)
        engine.startLiveCall()
    }

    fun stopVoiceCall() {
        val (_, engine) = DeepxVoiceHost.getOrCreateSharedVoice(context)
        engine.endLiveCall(speakGoodbye = false)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCall()
        } else {
            Toast.makeText(context, "Microphone permission is required for Voice mode", Toast.LENGTH_SHORT).show()
        }
    }

    fun onStartOrStopClicked() {
        if (isInCall) {
            stopVoiceCall()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startVoiceCall()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun onScreenClicked() {
        val enabled = accessibilityOn || SkydiveAccessibilityService.instance != null
        if (!enabled) {
            Toast.makeText(
                context,
                "Enable \"Aura Voice Screen Control\" in Accessibility for live screen reading",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        } else {
            Toast.makeText(context, "Live screen vision is enabled for Voice mode", Toast.LENGTH_SHORT).show()
        }
    }

    fun cycleLanguage() {
        val next = when (languagePref) {
            VoiceLanguagePref.AUTO -> VoiceLanguagePref.HI_IN
            VoiceLanguagePref.HI_IN -> VoiceLanguagePref.EN_IN
            VoiceLanguagePref.EN_IN -> VoiceLanguagePref.AUTO
        }
        languagePref = next
        AgentPrefs.setVoiceLanguage(context, next)
        McpState.setVoiceLanguage(next)
        runCatching {
            val (_, engine) = DeepxVoiceHost.getOrCreateSharedVoice(context)
            engine.onVoiceLanguageChanged()
        }
    }

    val langBadge = when (languagePref) {
        VoiceLanguagePref.HI_IN -> "हिन्दी"
        VoiceLanguagePref.EN_IN -> "English"
        VoiceLanguagePref.AUTO -> "Auto"
    }

    val heading = remember(userName) {
        "How are you\n${userName.trim().ifBlank { "Akash" }}"
    }

    val statusText = when {
        isInCall && callMuted -> "Muted"
        isInCall && caption.isNotBlank() -> caption
        isInCall -> sessionState.label.ifBlank { liveModeLabel }
        !hasGeminiKey -> "Tap Start to add Gemini API key"
        else -> ""
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.55f))

            Text(
                text = heading,
                color = colors.onSurface,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            AnimatedContent(
                targetState = statusText,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                label = "Voice status"
            ) { text ->
                if (text.isNotBlank()) {
                    Text(
                        text = text,
                        style = ChatType.subtitle,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 10.dp, start = 12.dp, end = 12.dp)
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            // Aura-NextGen-2 3D particle orb (drag to rotate, tap to start/stop)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.9f),
                contentAlignment = Alignment.Center
            ) {
                AuraOrbView(
                    modifier = Modifier.size(300.dp),
                    orbState = if (isInCall) orbState else VoiceOrbState.IDLE,
                    audioLevel = audioLevel,
                    isPaused = !isVisible,
                    onOrbTapped = ::onStartOrStopClicked
                )
            }

            Spacer(Modifier.height(16.dp))

            // Subtle API key / mute helper row above bottom controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                if (isInCall) {
                    val muteBg = if (callMuted) colors.errorContainer else AppColors.card.copy(alpha = if (dark) 0.55f else 0.75f)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .uiSurfacePanel(CircleShape)
                            .background(muteBg)
                            .clickable(role = Role.Button) {
                                DeepxVoiceHost.getOrCreateSharedVoice(context).second.toggleCallMute()
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (callMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (callMuted) "Unmute" else "Mute",
                            modifier = Modifier.size(15.dp),
                            tint = if (callMuted) colors.onErrorContainer else colors.onSurface
                        )
                        Text(
                            if (callMuted) "Unmute" else "Mute",
                            style = ChatType.effort,
                            color = if (callMuted) colors.onErrorContainer else colors.onSurface
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .uiSurfacePanel(CircleShape)
                        .clickable(role = Role.Button) { showKeyDialog = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Outlined.Key,
                        contentDescription = "Voice API Key",
                        modifier = Modifier.size(14.dp),
                        tint = if (hasGeminiKey) colors.onSurfaceVariant else colors.primary
                    )
                    Text(
                        if (hasGeminiKey) "DeepX Key" else "Set API Key",
                        style = ChatType.effort,
                        color = if (hasGeminiKey) colors.onSurfaceVariant else colors.primary
                    )
                }
            }

            // Bottom control row matching Screenshot 2 layout with AntiGem liquid glass styling
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                // Screen button
                val screenReady = accessibilityOn || SkydiveAccessibilityService.instance != null
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .uiSurfacePanel(CircleShape)
                            .then(
                                if (screenReady) Modifier.border(1.dp, colors.primary.copy(alpha = 0.55f), CircleShape)
                                else Modifier
                            )
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = ::onScreenClicked),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.DesktopWindows,
                            contentDescription = "Screen",
                            modifier = Modifier.size(24.dp),
                            tint = if (screenReady) colors.primary else colors.onSurface
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Screen",
                        style = ChatType.subtitle,
                        color = if (screenReady) colors.primary else colors.onSurfaceVariant
                    )
                }

                // Start / Stop pill button
                val pillColor by animateColorAsState(
                    if (isInCall) colors.errorContainer else Color.Transparent,
                    tween(180),
                    label = "Voice call pill"
                )
                val pillInk = if (isInCall) colors.onErrorContainer else colors.primary
                Box(
                    modifier = Modifier
                        .height(58.dp)
                        .widthIn(min = 148.dp)
                        .uiSurfacePanel(RoundedCornerShape(29.dp))
                        .background(pillColor, RoundedCornerShape(29.dp))
                        .clip(RoundedCornerShape(29.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = ::onStartOrStopClicked
                        )
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (isInCall) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isInCall) "Stop" else "Start",
                            modifier = Modifier.size(20.dp),
                            tint = pillInk
                        )
                        Text(
                            if (isInCall) "Stop" else "Start",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillInk
                        )
                    }
                }

                // Language button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .uiSurfacePanel(CircleShape)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = ::cycleLanguage),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Language,
                            contentDescription = "Language",
                            modifier = Modifier.size(24.dp),
                            tint = colors.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        langBadge,
                        style = ChatType.subtitle,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showKeyDialog) {
        DeepxApiKeyDialog(
            initialGeminiKey = AgentPrefs.getDedicatedGeminiApiKey(context),
            initialCartesiaKey = AgentPrefs.getCartesiaApiKey(context),
            initialCartesiaVoiceId = AgentPrefs.getCartesiaVoiceId(context),
            initialName = userName,
            onDismiss = { showKeyDialog = false },
            onSave = { gemini, cartesiaKey, cartesiaVoice, name ->
                val cleanedGemini = SmartVoiceKeyHub.cleanPastedKey(gemini)
                AgentPrefs.setDedicatedGeminiApiKey(context, cleanedGemini)
                if (cleanedGemini.isNotBlank()) {
                    AgentPrefs.setBrainProvider(context, BrainProviderType.GEMINI_FREE)
                    AgentPrefs.setBrainApiKey(context, cleanedGemini)
                }
                val cKey = cartesiaKey.trim()
                val cVoice = cartesiaVoice.trim()
                AgentPrefs.setCartesiaApiKey(context, cKey)
                AgentPrefs.setCartesiaVoiceId(context, cVoice)
                AgentPrefs.setCartesiaEnabled(context, cKey.isNotBlank() && cVoice.isNotBlank())
                val cleanName = name.trim().ifBlank { "Akash" }
                AgentPrefs.setUserName(context, cleanName)
                userName = cleanName
                showKeyDialog = false
                Toast.makeText(context, "Saved DeepX voice settings", Toast.LENGTH_SHORT).show()
            }
        )
    }

    pendingConfirm?.let { confirm ->
        AlertDialog(
            onDismissRequest = {
                McpState.clearConfirmation()
            },
            title = { Text(confirm.title) },
            text = { Text(confirm.detail) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!McpState.consumeConfirmation(confirm)) return@TextButton
                        scope.launch(Dispatchers.IO) {
                            val (backend, _) = DeepxVoiceHost.getOrCreateSharedVoice(context)
                            val res = backend.call(confirm.toolName, confirm.confirmedArgs)
                            val reply = res.payload["detail"]?.jsonPrimitive?.contentOrNull
                                ?: res.payload["error"]?.jsonPrimitive?.contentOrNull
                                ?: if (res.isError) "Couldn't complete that right now." else "Done!"
                            McpState.sendAgentReply(reply, speak = true)
                        }
                    }
                ) { Text(confirm.confirmLabel) }
            },
            dismissButton = {
                TextButton(onClick = { McpState.clearConfirmation() }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DeepxApiKeyDialog(
    initialGeminiKey: String,
    initialCartesiaKey: String,
    initialCartesiaVoiceId: String,
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (geminiKey: String, cartesiaKey: String, cartesiaVoiceId: String, name: String) -> Unit
) {
    var geminiKey by remember { mutableStateOf(initialGeminiKey) }
    var cartesiaKey by remember { mutableStateOf(initialCartesiaKey) }
    var cartesiaVoice by remember { mutableStateOf(initialCartesiaVoiceId) }
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("DeepX Voice Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it },
                    label = { Text("Gemini API key (required)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cartesiaKey,
                    onValueChange = { cartesiaKey = it },
                    label = { Text("Cartesia API key (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cartesiaVoice,
                    onValueChange = { cartesiaVoice = it },
                    label = { Text("Cartesia Voice ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(geminiKey, cartesiaKey, cartesiaVoice, name) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
