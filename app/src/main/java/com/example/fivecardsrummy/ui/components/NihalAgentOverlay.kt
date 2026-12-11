package com.example.fivecardsrummy.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fivecardsrummy.ai.AppScreenRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.fivecardsrummy.ai.NihalAgentViewModel
import com.example.fivecardsrummy.ai.NihalChatMessage
import com.example.fivecardsrummy.ai.NihalScreenContext
import com.example.fivecardsrummy.ai.NihalVoiceController
import com.example.fivecardsrummy.ai.NihalVoiceMode
import com.example.fivecardsrummy.ui.theme.AppColors

@Composable
fun NihalAgentOverlay(
    viewModel: NihalAgentViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val screenContext by viewModel.appBridge.context.collectAsStateWithLifecycle()

    // Hide on Splash screen
    if (screenContext.route == AppScreenRoute.SPLASH) return

    var isForeground by remember { mutableStateOf(true) }
    var pendingMicAction by remember { mutableStateOf<String?>(null) }
    var showVoiceEnablePrompt by remember { mutableStateOf(false) }

    val voiceController = remember(context) {
        NihalVoiceController(
            context = context,
            onWakeGreetingOnly = { viewModel.handleWakeGreetingOnly() },
            onSpokenCommand = { spoken, byWake ->
                viewModel.submitMessage(spoken, fromVoice = true, triggeredByWake = byWake)
            },
            onStopRequested = { viewModel.handleStopRequested() },
            onCommandSessionTimedOut = { viewModel.handleCommandSessionTimedOut() }
        )
    }

    val voiceMode by voiceController.voiceMode.collectAsStateWithLifecycle()
    val partialText by voiceController.partialText.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        isForeground = true
        viewModel.updateMicPermission(granted)
        if (granted) {
            voiceController.updateEnvironment(
                isForeground = true,
                wakeEnabled = uiState.voiceWakeEnabled || pendingMicAction == "WAKE",
                permissionGranted = true
            )
            when (pendingMicAction) {
                "COMMAND" -> voiceController.startCommandListening()
                "WAKE" -> viewModel.toggleVoiceWake(true)
            }
        }
        pendingMicAction = null
    }

    // Check existing RECORD_AUDIO permission on mount and prompt once when entering the app
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updateMicPermission(granted)
        if (!granted) {
            val alreadyPrompted = withContext(Dispatchers.IO) {
                context.getSharedPreferences("nihal_agent_prefs", Context.MODE_PRIVATE)
                    .getBoolean("voice_enable_prompted", false)
            }
            if (!alreadyPrompted) {
                showVoiceEnablePrompt = true
            }
        }
    }

    if (showVoiceEnablePrompt) {
        AlertDialog(
            onDismissRequest = {
                context.getSharedPreferences("nihal_agent_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("voice_enable_prompted", true)
                    .apply()
                showVoiceEnablePrompt = false
            },
            containerColor = AppColors.CardSlate,
            titleContentColor = AppColors.GoldPrimary,
            textContentColor = Color.White,
            title = {
                Text(
                    text = "Enable Nihal Voice?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Allow microphone so Nihal listens silently for \"Hi Nihal\" or \"Hey Nihal\" without opening chat, and stops answering when you say \"Stop Nihal\"."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        context.getSharedPreferences("nihal_agent_prefs", Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean("voice_enable_prompted", true)
                            .apply()
                        showVoiceEnablePrompt = false
                        pendingMicAction = "WAKE"
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.GoldPrimary,
                        contentColor = Color.Black
                    )
                ) {
                    Text("Enable Voice", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        context.getSharedPreferences("nihal_agent_prefs", Context.MODE_PRIVATE)
                            .edit()
                            .putBoolean("voice_enable_prompted", true)
                            .apply()
                        showVoiceEnablePrompt = false
                        viewModel.toggleVoiceWake(false)
                    }
                ) {
                    Text("Not Now", color = Color.LightGray)
                }
            }
        )
    }

    // Strictly foreground-only wake listening (Play Policy compliant)
    DisposableEffect(lifecycleOwner, voiceController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isForeground = true
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.updateMicPermission(granted)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            voiceController.release()
        }
    }

    LaunchedEffect(isForeground, uiState.voiceWakeEnabled, uiState.hasMicPermission) {
        voiceController.updateEnvironment(
            isForeground = isForeground,
            wakeEnabled = uiState.voiceWakeEnabled,
            permissionGranted = uiState.hasMicPermission
        )
    }

    // Speak assistant replies when requested
    LaunchedEffect(voiceController) {
        viewModel.speakEvents.collect { req ->
            voiceController.speak(req.text, listenAfterFinish = req.autoListenAfter)
        }
    }

    val requestMicForCommand: () -> Unit = {
        if (uiState.hasMicPermission) {
            if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                voiceController.stopCommandListening()
            } else {
                voiceController.startCommandListening()
            }
        } else {
            pendingMicAction = "COMMAND"
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val toggleWakeWithPermission: () -> Unit = {
        if (uiState.voiceWakeEnabled) {
            viewModel.toggleVoiceWake(false)
        } else if (uiState.hasMicPermission) {
            viewModel.toggleVoiceWake(true)
        } else {
            pendingMicAction = "WAKE"
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Keep clear of GameScoreScreen's bottom-right Score/Add Player FAB row
    val bottomOffset = if (screenContext.route == AppScreenRoute.GAME_SCORE) 82.dp else 18.dp

    if (!uiState.isSheetOpen) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = bottomOffset),
            contentAlignment = Alignment.BottomEnd
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact floating status pill when hands-free "Hey Nihal" is active while sheet is closed
                AnimatedVisibility(
                    visible = uiState.floatingBanner != null ||
                        uiState.isVoiceSessionActive ||
                        voiceMode == NihalVoiceMode.COMMAND_LISTENING,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AppColors.CardSlate.copy(alpha = 0.96f),
                        border = BorderStroke(
                            1.dp,
                            if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                                AppColors.GreenAccent.copy(alpha = 0.85f)
                            } else {
                                AppColors.GoldPrimary.copy(alpha = 0.7f)
                            }
                        ),
                        shadowElevation = 10.dp,
                        modifier = Modifier.widthIn(max = 260.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                                    Icons.Default.GraphicEq
                                } else {
                                    Icons.Default.AutoAwesome
                                },
                                contentDescription = null,
                                tint = if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                                    AppColors.GreenAccent
                                } else {
                                    AppColors.GoldPrimary
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    voiceMode == NihalVoiceMode.COMMAND_LISTENING ->
                                        partialText.ifBlank { "Listening... (say \"Ok stop Nihal\" to stop)" }
                                    uiState.floatingBanner != null ->
                                        uiState.floatingBanner.orEmpty()
                                    else ->
                                        "Nihal is awake..."
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Floating Bottom-Right Live Animated Shinobi Cloud Mascot ("Nihal")
                NihalFloatingShinobiMascot(
                    voiceMode = voiceMode,
                    isThinking = uiState.isThinking,
                    wakeActive = uiState.voiceWakeEnabled && uiState.hasMicPermission,
                    onClick = { viewModel.openSheet() }
                )
            }
        }
    }

    BackHandler(enabled = uiState.isSheetOpen) {
        viewModel.closeSheet()
    }

    AnimatedVisibility(
        visible = uiState.isSheetOpen,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { viewModel.closeSheet() }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .background(AppColors.DarkSlate, sheetShape)
                    .border(1.dp, AppColors.GoldPrimary.copy(alpha = 0.35f), sheetShape)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }
            ) {
                NihalChatSheetContent(
                    uiState = uiState,
                    screenContext = screenContext,
                    voiceMode = voiceMode,
                    partialText = partialText,
                    onSend = { text -> viewModel.submitMessage(text, fromVoice = false) },
                    onMicClick = requestMicForCommand,
                    onStopSpeaking = { voiceController.stopSpeaking() },
                    onToggleWake = toggleWakeWithPermission,
                    onToggleAutoSpeak = { viewModel.toggleAutoSpeak(!uiState.autoSpeakEnabled) },
                    onConfirmDraft = { viewModel.confirmPendingGame() },
                    onCancelDraft = { viewModel.cancelPendingGame() },
                    onClearChat = { viewModel.clearConversation() },
                    onClose = { viewModel.closeSheet() }
                )
            }
        }
    }
}

@Composable
private fun NihalChatSheetContent(
    uiState: com.example.fivecardsrummy.ai.NihalAgentUiState,
    screenContext: NihalScreenContext,
    voiceMode: NihalVoiceMode,
    partialText: String,
    onSend: (String) -> Unit,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleWake: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onConfirmDraft: () -> Unit,
    onCancelDraft: () -> Unit,
    onClearChat: () -> Unit,
    onClose: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isThinking) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val statusText = when {
        uiState.isThinking -> "Nihal is thinking..."
        voiceMode == NihalVoiceMode.COMMAND_LISTENING -> "Listening to you..."
        voiceMode == NihalVoiceMode.SPEAKING -> "Speaking..."
        voiceMode == NihalVoiceMode.WAKE_LISTENING -> "Listening for \"Hi Nihal\" / \"Hey Nihal\""
        voiceMode == NihalVoiceMode.UNAVAILABLE -> "Speech recognizer unavailable on this device"
        uiState.voiceWakeEnabled && !uiState.hasMicPermission -> "Tap Mic to enable \"Hi Nihal\" voice"
        else -> "Personal In-App AI Agent"
    }

    val quickChips = remember(screenContext) {
        val match = screenContext.activeMatch
        if (match != null && !match.isFinished) {
            val activePlayer = match.players.firstOrNull { !it.isOut }?.name
            buildList {
                if (activePlayer != null) {
                    add("Put wrong show for $activePlayer")
                    add("Show for $activePlayer")
                    if (match.gameName.equals("RUMMY", ignoreCase = true)) {
                        add("First drop for $activePlayer")
                    }
                } else {
                    add("Add 5 players")
                }
                add("Who is closest to out?")
                add("Undo last round")
            }
        } else {
            listOf(
                "Create new game in 5 cards 200 and add 5 players",
                "Create new Rummy match",
                "How do Rummy drops work?"
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.84f)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Luxury Gold Header Bar
        val headerShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.CardSlate, headerShape)
                .border(1.dp, AppColors.GoldPrimary.copy(alpha = 0.25f), headerShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NihalShinobiHeaderAvatar(
                    voiceMode = voiceMode,
                    isThinking = uiState.isThinking,
                    size = 46.dp,
                    modifier = Modifier.border(
                        width = 1.5.dp,
                        color = if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                            AppColors.GreenAccent
                        } else {
                            AppColors.GoldPrimary
                        },
                        shape = CircleShape
                    )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "NIHAL AI",
                            color = AppColors.GoldPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AppColors.GoldPrimary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "HYBRID",
                                color = AppColors.GoldPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = statusText,
                        color = if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                            AppColors.GreenAccent
                        } else {
                            AppColors.TextSecondary
                        },
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (voiceMode == NihalVoiceMode.SPEAKING) {
                    IconButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop Speaking",
                            tint = AppColors.RedAccent
                        )
                    }
                }

                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nihal_clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear Chat",
                        tint = AppColors.TextMuted
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nihal_close_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Nihal",
                        tint = Color.White
                    )
                }
            }
        }

        // Voice Wake & Auto-Speak Toggle Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.DarkSlate)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val wakeOn = uiState.voiceWakeEnabled && uiState.hasMicPermission
            Surface(
                onClick = onToggleWake,
                shape = RoundedCornerShape(20.dp),
                color = if (wakeOn) AppColors.GreenAccent.copy(alpha = 0.14f) else AppColors.CardSlate,
                border = BorderStroke(
                    1.dp,
                    if (wakeOn) AppColors.GreenAccent.copy(alpha = 0.6f) else AppColors.BorderSubtle
                ),
                modifier = Modifier.testTag("nihal_wake_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Hearing,
                        contentDescription = null,
                        tint = if (wakeOn) AppColors.GreenAccent else AppColors.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (wakeOn) "\"Hey Nihal\" ON" else "Enable \"Hey Nihal\"",
                        color = if (wakeOn) AppColors.GreenAccent else AppColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                onClick = onToggleAutoSpeak,
                shape = RoundedCornerShape(20.dp),
                color = if (uiState.autoSpeakEnabled) AppColors.GoldPrimary.copy(alpha = 0.14f) else AppColors.CardSlate,
                border = BorderStroke(
                    1.dp,
                    if (uiState.autoSpeakEnabled) AppColors.GoldPrimary.copy(alpha = 0.6f) else AppColors.BorderSubtle
                ),
                modifier = Modifier.testTag("nihal_speak_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.autoSpeakEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = null,
                        tint = if (uiState.autoSpeakEnabled) AppColors.GoldPrimary else AppColors.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (uiState.autoSpeakEnabled) "Voice Reply ON" else "Voice Muted",
                        color = if (uiState.autoSpeakEnabled) AppColors.GoldPrimary else AppColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Chat Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(uiState.messages, key = { it.id }) { msg ->
                NihalMessageBubble(message = msg)
            }

            if (uiState.isThinking) {
                item(key = "thinking_indicator") {
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = AppColors.GoldPrimary,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Nihal is thinking...",
                            color = AppColors.GoldPrimary,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }
            }
        }

        // Live speech transcript bar when listening
        if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
            Surface(
                color = AppColors.GreenAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, AppColors.GreenAccent.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = AppColors.GreenAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = partialText.ifBlank { "Speak now..." },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic
                    )
                }
            }
        }

        // Interactive Slot-Fill / Confirmation Bar for Pending Game Creation
        val draft = uiState.pendingDraft
        if (draft != null && !uiState.isThinking) {
            Surface(
                color = AppColors.CardSlate,
                border = BorderStroke(1.dp, AppColors.GoldPrimary.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                if (draft.targetScore == null) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Pick Elimination Score for ${draft.gameName}:",
                            color = AppColors.GoldPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(100, 200, 201, 300).forEach { pts ->
                                Surface(
                                    onClick = { onSend(pts.toString()) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = AppColors.GoldPrimary.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, AppColors.GoldPrimary),
                                    modifier = Modifier.testTag("nihal_quick_score_$pts")
                                ) {
                                    Text(
                                        text = "$pts",
                                        color = AppColors.GoldPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (draft.awaitingConfirmation) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onConfirmDraft,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.GoldPrimary,
                                contentColor = AppColors.DarkSlate
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("nihal_confirm_game_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CONFIRM & CREATE", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onCancelDraft,
                            border = BorderStroke(1.dp, AppColors.BorderSubtle),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("nihal_cancel_game_button")
                        ) {
                            Text("Cancel", color = AppColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Context-aware Quick Command Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickChips) { suggestion ->
                Surface(
                    onClick = { onSend(suggestion) },
                    shape = RoundedCornerShape(18.dp),
                    color = AppColors.CardSlate,
                    border = BorderStroke(1.dp, AppColors.GoldPrimary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = suggestion,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Bottom Input Bar + Glowing Mic Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.CardSlate)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = AppColors.DarkSlate,
                border = BorderStroke(
                    1.dp,
                    if (inputText.isNotBlank()) AppColors.GoldPrimary else AppColors.BorderSubtle
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "Ask Nihal or give a command...",
                            color = AppColors.TextSubtle,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 14.sp
                        ),
                        cursorBrush = SolidColor(AppColors.GoldPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSend(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nihal_chat_input")
                    )
                }
            }

            IconButton(
                onClick = {
                    val toSend = inputText.trim()
                    if (toSend.isNotEmpty()) {
                        onSend(toSend)
                        inputText = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(if (inputText.isNotBlank()) AppColors.GoldPrimary else AppColors.DarkSlate)
                    .border(1.dp, AppColors.GoldPrimary.copy(alpha = 0.5f), CircleShape)
                    .testTag("nihal_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send message to Nihal",
                    tint = if (inputText.isNotBlank()) AppColors.DarkSlate else AppColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onMicClick,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                            AppColors.GreenAccent
                        } else {
                            AppColors.GoldPrimary
                        }
                    )
                    .testTag("nihal_mic_button")
            ) {
                Icon(
                    imageVector = if (voiceMode == NihalVoiceMode.COMMAND_LISTENING) {
                        Icons.Default.GraphicEq
                    } else {
                        Icons.Default.Mic
                    },
                    contentDescription = "Speak to Nihal",
                    tint = AppColors.DarkSlate,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun NihalMessageBubble(message: NihalChatMessage) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = when {
                isUser -> AppColors.GoldPrimary.copy(alpha = 0.18f)
                message.isError -> AppColors.RedAccent.copy(alpha = 0.16f)
                else -> AppColors.CardSlate
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isUser -> AppColors.GoldPrimary.copy(alpha = 0.55f)
                    message.isError -> AppColors.RedAccent.copy(alpha = 0.6f)
                    else -> AppColors.BorderSubtle
                }
            ),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(bottom = 3.dp)
                    ) {
                        Icon(
                            imageVector = if (message.isFastPath) Icons.Default.Bolt else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (message.isError) AppColors.RedAccent else AppColors.GoldPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (message.isFastPath) "Nihal • Instant" else "Nihal • AI",
                            color = if (message.isError) AppColors.RedAccent else AppColors.GoldPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = message.text,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
