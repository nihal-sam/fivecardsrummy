package com.example.fivecardsrummy.ai

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class NihalChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" or "assistant"
    val text: String,
    val actionTag: String? = null,
    val isError: Boolean = false,
    val isFastPath: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class NihalSpeakRequest(
    val text: String,
    val autoListenAfter: Boolean
)

data class NihalAgentUiState(
    val isSheetOpen: Boolean = false,
    val isThinking: Boolean = false,
    val isVoiceSessionActive: Boolean = false,
    val messages: List<NihalChatMessage> = emptyList(),
    val pendingDraft: PendingGameDraft? = null,
    val voiceWakeEnabled: Boolean = true,
    val autoSpeakEnabled: Boolean = true,
    val hasMicPermission: Boolean = false,
    val floatingBanner: String? = null
)

class NihalAgentViewModel(
    private val appContext: Context,
    private val remoteRepository: FiveCardsRemoteRepository,
    val appBridge: NihalAppBridge,
    private val llmClient: NihalLlmClient = FirebaseNihalGeminiClient()
) : ViewModel() {

    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _uiState = MutableStateFlow(
        NihalAgentUiState(messages = listOf(defaultWelcomeMessage()))
    )
    val uiState: StateFlow<NihalAgentUiState> = _uiState.asStateFlow()

    private val _speakEvents = MutableSharedFlow<NihalSpeakRequest>(extraBufferCapacity = 8)
    val speakEvents: SharedFlow<NihalSpeakRequest> = _speakEvents.asSharedFlow()

    private var activeAskJob: Job? = null
    private var bannerJob: Job? = null
    private var syncJob: Job? = null

    init {
        loadLocalAndSyncFromSupabase()
    }

    private fun loadLocalAndSyncFromSupabase() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val local = withContext(Dispatchers.IO) {
                val wakeEnabled = prefs.getBoolean(KEY_VOICE_WAKE, true)
                val autoSpeak = prefs.getBoolean(KEY_AUTO_SPEAK, true)
                val rawHistory = prefs.getString(KEY_LOCAL_MESSAGES, null)
                val cached = rawHistory?.let {
                    runCatching { json.decodeFromString<List<NihalChatMessage>>(it) }.getOrNull()
                }.orEmpty()
                Triple(wakeEnabled, autoSpeak, cached)
            }
            _uiState.update { current ->
                val mergedMessages = if (local.third.isNotEmpty() && current.messages.size <= 1) {
                    local.third
                } else {
                    current.messages
                }
                current.copy(
                    messages = mergedMessages,
                    voiceWakeEnabled = local.first,
                    autoSpeakEnabled = local.second
                )
            }
            remoteRepository.fetchAgentProfileAndHistory(limit = 30).onSuccess { remote ->
                val remoteMessages = remote.messages.map { dto ->
                    NihalChatMessage(
                        id = dto.id.ifBlank { UUID.randomUUID().toString() },
                        role = if (dto.role == "user") "user" else "assistant",
                        text = dto.content,
                        actionTag = dto.actionTag,
                        timestampMillis = dto.createdAtMillis
                    )
                }
                _uiState.update { current ->
                    val merged = if (remoteMessages.isNotEmpty()) remoteMessages else current.messages
                    persistLocalCache(merged, remote.voiceWakeEnabled, remote.autoSpeakEnabled)
                    current.copy(
                        messages = merged,
                        voiceWakeEnabled = remote.voiceWakeEnabled,
                        autoSpeakEnabled = remote.autoSpeakEnabled
                    )
                }
            }
        }
    }

    private fun defaultWelcomeMessage(): NihalChatMessage = NihalChatMessage(
        role = "assistant",
        text = "Hi! I'm Nihal, your personal Five Card Rummy assistant. Say \"Hey Nihal\" or type to create matches, add players, mark Show / Wrong Show / Drops, or ask anything about the app!",
        actionTag = "WELCOME"
    )

    private fun persistLocalCache(messages: List<NihalChatMessage>, wake: Boolean, autoSpeak: Boolean) {
        val trimmed = messages.takeLast(50)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                prefs.edit()
                    .putBoolean(KEY_VOICE_WAKE, wake)
                    .putBoolean(KEY_AUTO_SPEAK, autoSpeak)
                    .putString(KEY_LOCAL_MESSAGES, json.encodeToString(trimmed))
                    .apply()
            }
        }
    }

    fun openSheet() {
        _uiState.update { it.copy(isSheetOpen = true, floatingBanner = null) }
    }

    fun closeSheet() {
        _uiState.update { it.copy(isSheetOpen = false) }
    }

    fun updateMicPermission(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted) }
    }

    fun toggleVoiceWake(enabled: Boolean) {
        val currentSpeak = _uiState.value.autoSpeakEnabled
        _uiState.update { it.copy(voiceWakeEnabled = enabled) }
        persistLocalCache(_uiState.value.messages, enabled, currentSpeak)
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            remoteRepository.updateAgentPreferences(
                voiceWakeEnabled = enabled,
                autoSpeakEnabled = currentSpeak
            )
        }
    }

    fun toggleAutoSpeak(enabled: Boolean) {
        val currentWake = _uiState.value.voiceWakeEnabled
        _uiState.update { it.copy(autoSpeakEnabled = enabled) }
        persistLocalCache(_uiState.value.messages, currentWake, enabled)
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            remoteRepository.updateAgentPreferences(
                voiceWakeEnabled = currentWake,
                autoSpeakEnabled = enabled
            )
        }
    }

    fun clearConversation() {
        val fresh = listOf(defaultWelcomeMessage())
        _uiState.update {
            it.copy(
                messages = fresh,
                pendingDraft = null,
                isThinking = false
            )
        }
        persistLocalCache(fresh, _uiState.value.voiceWakeEnabled, _uiState.value.autoSpeakEnabled)
        activeAskJob?.cancel()
        activeAskJob = null
        viewModelScope.launch {
            remoteRepository.clearAgentHistory()
        }
    }

    fun handleWakeGreetingOnly() {
        val activeMatch = appBridge.context.value.activeMatch
        val greeting = if (activeMatch != null) {
            "Hi! I'm Nihal on your ${activeMatch.gameName} point table. What help can I do?"
        } else {
            "Hi! I'm Nihal. What help can I do?"
        }
        _uiState.update { it.copy(isVoiceSessionActive = true) }
        if (!_uiState.value.isSheetOpen) {
            showTemporaryBanner("Nihal awake — listening...")
        }
        appendAssistantMessage(
            text = greeting,
            actionTag = "WAKE_GREETING",
            isFastPath = true,
            speak = true,
            autoListenAfter = true,
            persistToSupabase = false
        )
    }

    fun handleStopRequested() {
        activeAskJob?.cancel()
        activeAskJob = null
        _uiState.update { it.copy(isThinking = false, isVoiceSessionActive = false) }
        if (!_uiState.value.isSheetOpen) {
            showTemporaryBanner("Stopped — say \"Hey Nihal\" anytime")
        }
    }

    fun handleCommandSessionTimedOut() {
        _uiState.update { state ->
            state.copy(
                isVoiceSessionActive = false,
                floatingBanner = if (state.floatingBanner?.contains("listening", ignoreCase = true) == true) {
                    null
                } else {
                    state.floatingBanner
                }
            )
        }
    }

    fun confirmPendingGame() {
        if (_uiState.value.pendingDraft == null || _uiState.value.isThinking) return
        submitMessage("Yes, confirm", fromVoice = false)
    }

    fun cancelPendingGame() {
        if (_uiState.value.pendingDraft == null || _uiState.value.isThinking) return
        submitMessage("Cancel", fromVoice = false)
    }

    fun submitMessage(rawText: String, fromVoice: Boolean = false, triggeredByWake: Boolean = false) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        val currentDraft = _uiState.value.pendingDraft
        if (fromVoice && (
                NihalLocalFastParser.isStopUtterance(trimmed) ||
                    (_uiState.value.isVoiceSessionActive &&
                        NihalLocalFastParser.isEndOfSessionDecline(trimmed, currentDraft != null))
                )
        ) {
            activeAskJob?.cancel()
            activeAskJob = null
            _uiState.update { it.copy(isThinking = false, isVoiceSessionActive = false) }
            val bye = "Okay, I'll stay listening. Just say Hey Nihal whenever you need me!"
            appendAssistantMessage(
                text = bye,
                actionTag = "VOICE_STOP",
                isFastPath = true,
                speak = true,
                autoListenAfter = false,
                persistToSupabase = false
            )
            if (!_uiState.value.isSheetOpen) {
                showTemporaryBanner("Stopped — say \"Hey Nihal\" anytime")
            }
            return
        }

        val userMsg = NihalChatMessage(
            role = "user",
            text = trimmed
        )
        val screenContext = appBridge.context.value

        _uiState.update { current ->
            val updated = (current.messages + userMsg).takeLast(60)
            persistLocalCache(updated, current.voiceWakeEnabled, current.autoSpeakEnabled)
            current.copy(
                messages = updated,
                isThinking = true,
                isVoiceSessionActive = current.isVoiceSessionActive || triggeredByWake
            )
        }

        // Persist user message independently so active AI execution never cancels DB persistence
        viewModelScope.launch {
            remoteRepository.saveAgentMessage(
                role = "user",
                content = trimmed,
                actionTag = when {
                    triggeredByWake -> "WAKE_VOICE"
                    fromVoice -> "VOICE"
                    else -> "CHAT"
                },
                createdAtMillis = userMsg.timestampMillis
            )
        }

        activeAskJob?.cancel()
        activeAskJob = viewModelScope.launch {
            try {
                // Step 1 (Option A Fast-Path): Instant zero-token local execution for clear commands & slot-filling
                val localParsed = NihalLocalFastParser.tryParseLocally(
                    rawInput = trimmed,
                    screenContext = screenContext,
                    pendingDraft = currentDraft
                )

                val parsed = if (localParsed != null) {
                    localParsed
                } else {
                    // Step 2 (Option A Gemini AI Logic): Natural language, multi-turn Q&A, complex phrasing
                    val history = _uiState.value.messages
                        .dropLast(1)
                        .filter { !it.isError && it.actionTag != "WELCOME" && it.actionTag != "WAKE_GREETING" }
                        .takeLast(10)
                        .map { NihalConversationTurn(role = it.role, text = it.text) }

                    llmClient.askNihal(
                        userMessage = trimmed,
                        screenContext = screenContext,
                        pendingDraft = currentDraft,
                        recentHistory = history
                    )
                }

                // Update pending draft state if slot-filling or confirming
                _uiState.update { state ->
                    val nextDraft = when {
                        parsed.clearDraft -> null
                        parsed.nextDraft != null -> parsed.nextDraft
                        parsed.action == NihalActionType.ASK_TARGET_SCORE ||
                            parsed.action == NihalActionType.ASK_CONFIRM_CREATE_GAME -> state.pendingDraft
                        else -> state.pendingDraft
                    }
                    state.copy(pendingDraft = nextDraft)
                }

                // Execute real app action if requested
                val execResult = executeAction(parsed, screenContext)
                val finalReply = execResult?.feedback ?: parsed.reply

                val shouldSpeak = _uiState.value.autoSpeakEnabled || fromVoice
                val expectsFollowUp = parsed.shouldAutoListenAfterSpeak ||
                    parsed.action == NihalActionType.ASK_TARGET_SCORE ||
                    parsed.action == NihalActionType.ASK_CONFIRM_CREATE_GAME
                val keepConversing = fromVoice && (_uiState.value.isVoiceSessionActive || triggeredByWake)

                // If we just created/opened a match or executed a hands-free in-game action, keep UI super clean
                val shouldCloseSheetAfterAction = execResult?.success == true && (
                    parsed.action == NihalActionType.CREATE_GAME ||
                        parsed.action == NihalActionType.ADD_PLAYERS ||
                        parsed.action == NihalActionType.OPEN_SCOREBOARD
                    )

                _uiState.update { state ->
                    state.copy(
                        isThinking = false,
                        isSheetOpen = when {
                            shouldCloseSheetAfterAction -> false
                            expectsFollowUp && !keepConversing -> true
                            else -> state.isSheetOpen
                        }
                    )
                }

                val spokenOrDisplayedReply = if (keepConversing && !expectsFollowUp) {
                    "$finalReply Anything else I can help you with?"
                } else {
                    finalReply
                }

                // Keep active voice conversation open ("Anything else?") until user says "Ok stop Nihal"
                appendAssistantMessage(
                    text = spokenOrDisplayedReply,
                    actionTag = execResult?.actionTag ?: parsed.action.name.takeIf { it != "NONE" },
                    isError = execResult?.success == false,
                    isFastPath = parsed.handledLocally,
                    speak = shouldSpeak,
                    autoListenAfter = fromVoice && (expectsFollowUp || keepConversing),
                    persistToSupabase = true
                )

                // Show compact gold toast banner above the Nihal orb if answered while sheet is collapsed
                if (!_uiState.value.isSheetOpen) {
                    showTemporaryBanner(finalReply)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Nihal Gemini request timed out", e)
                val timeoutReply = "Nihal took too long to reach Gemini. Please check your internet connection and try again."
                _uiState.update { it.copy(isThinking = false, isSheetOpen = true) }
                appendAssistantMessage(
                    text = timeoutReply,
                    actionTag = "TIMEOUT",
                    isError = true,
                    isFastPath = false,
                    speak = fromVoice,
                    autoListenAfter = false,
                    persistToSupabase = false
                )
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isThinking = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Nihal AI failed", e)
                val (displayError, spokenError) = formatAiFailure(e)
                _uiState.update { it.copy(isThinking = false, isSheetOpen = true) }
                appendAssistantMessage(
                    text = displayError,
                    actionTag = "ERROR",
                    isError = true,
                    isFastPath = false,
                    speak = fromVoice,
                    autoListenAfter = false,
                    persistToSupabase = false
                )
                if (!fromVoice && !_uiState.value.isSheetOpen) {
                    showTemporaryBanner(spokenError)
                }
            }
        }
    }

    private fun formatAiFailure(e: Exception): Pair<String, String> {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "403" in lower -> {
                "Gemini requires Firebase App Check authorization for this debug device. Register this device's DebugAppCheckProvider token in Firebase Console → App Check → Manage debug tokens." to
                    "Gemini requires App Check debug token setup for this device."
            }
            "permission_denied" in lower || "permission denied" in lower || "firebase ai logic" in lower -> {
                "Firebase AI Logic API is not enabled for this Firebase project yet. Run `npx -y firebase-tools@latest init ailogic` and verify your Firebase setup." to
                    "Firebase AI Logic needs to be enabled in the Firebase project."
            }
            "unable to resolve host" in lower || "network" in lower || "connect" in lower -> {
                "Nihal couldn't reach Gemini because the network is unavailable. Offline match commands like Create Game, Show, Wrong Show, and Drops still work!" to
                    "No internet connection for Gemini right now, though offline game commands still work."
            }
            else -> {
                val safe = raw.take(200).ifBlank { "Nihal couldn't reach Gemini right now. Please try again." }
                safe to "Nihal couldn't reach Gemini right now. Please try again."
            }
        }
    }

    private suspend fun executeAction(
        parsed: NihalParsedCommand,
        screenContext: NihalScreenContext
    ): ActionExecutionResult? {
        val nav = appBridge.navigationController
        val game = appBridge.liveGameController

        return when (parsed.action) {
            NihalActionType.NONE,
            NihalActionType.ASK_TARGET_SCORE,
            NihalActionType.ASK_CONFIRM_CREATE_GAME -> null

            NihalActionType.CREATE_GAME -> {
                val target = parsed.targetScore
                    ?: return ActionExecutionResult(
                        success = false,
                        feedback = "What elimination score would you like for this match?",
                        actionTag = "ASK_TARGET_SCORE"
                    )
                val room = parsed.gameName ?: screenContext.activeLobbyTab
                nav?.createAndOpenMatch(
                    gameName = room,
                    targetScore = target,
                    prefillPlayerCount = parsed.playerCount,
                    initialPlayerNames = parsed.playerNames
                ) ?: ActionExecutionResult(
                    success = false,
                    feedback = "Please open the Lobby screen first so I can create your match."
                )
            }

            NihalActionType.ADD_PLAYERS -> {
                if (game == null) {
                    return ActionExecutionResult(
                        success = false,
                        feedback = "Open a match first, or ask me to create a new 5 Cards or Rummy match!"
                    )
                }
                if (parsed.playerNames.isNotEmpty()) {
                    game.addNamedPlayers(parsed.playerNames)
                } else {
                    game.openAddPlayers(parsed.playerCount)
                }
            }

            NihalActionType.MARK_SHOW -> {
                val player = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player made the Show?")
                game?.markShow(player)
                    ?: ActionExecutionResult(false, "Open an active match first to mark a Show.")
            }

            NihalActionType.MARK_WRONG_SHOW -> {
                val player = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player made the Wrong Show?")
                game?.markWrongShow(player)
                    ?: ActionExecutionResult(false, "Open an active match first to mark a Wrong Show.")
            }

            NihalActionType.MARK_FIRST_DROP -> {
                val player = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player is taking First Drop?")
                game?.markFirstDrop(player)
                    ?: ActionExecutionResult(false, "Open a Rummy match first to mark First Drop.")
            }

            NihalActionType.MARK_NEXT_DROP -> {
                val player = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player is taking Next Drop?")
                game?.markNextDrop(player)
                    ?: ActionExecutionResult(false, "Open a Rummy match first to mark Next Drop.")
            }

            NihalActionType.SET_SCORE -> {
                val player = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player should I enter that score for?")
                val pts = parsed.scoreValue
                    ?: return ActionExecutionResult(false, "What score should I enter for $player?")
                game?.setPlayerRoundScore(player, pts)
                    ?: ActionExecutionResult(false, "Open an active match first to enter scores.")
            }

            NihalActionType.SET_MULTIPLE_SCORES -> {
                if (parsed.playerScores.isEmpty()) {
                    return ActionExecutionResult(false, "Which players and scores should I enter?")
                }
                game?.setPlayersRoundScores(parsed.playerScores)
                    ?: ActionExecutionResult(false, "Open an active match first to enter scores.")
            }

            NihalActionType.RENAME_PLAYER -> {
                val oldName = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player would you like to rename?")
                val newName = parsed.newPlayerName
                    ?: return ActionExecutionResult(false, "What new name should I give $oldName?")
                game?.renamePlayer(oldName, newName)
                    ?: ActionExecutionResult(false, "Open an active match first to rename players.")
            }

            NihalActionType.REMOVE_PLAYER -> {
                val player = parsed.playerName
                    ?: return ActionExecutionResult(false, "Which player should I remove?")
                game?.removePlayer(player)
                    ?: ActionExecutionResult(false, "Open an active match first to remove players.")
            }

            NihalActionType.READ_SCOREBOARD -> {
                game?.readScoreboard()
                    ?: ActionExecutionResult(false, "Open an active match first to read its scoreboard.")
            }

            NihalActionType.RESOLVE_OUT_WARNING -> {
                val confirm = parsed.confirmOut
                    ?: return ActionExecutionResult(false, "Should I mark the player out or re-enter them?")
                game?.resolveOutWarning(confirm)
                    ?: ActionExecutionResult(false, "Open an active match first.")
            }

            NihalActionType.UNDO -> {
                game?.undoLastAction()
                    ?: ActionExecutionResult(false, "Open a match first to undo the last round.")
            }

            NihalActionType.OPEN_SCOREBOARD -> {
                game?.openScoreboard()
                    ?: ActionExecutionResult(false, "Open a match first to view its scoreboard.")
            }

            NihalActionType.UPDATE_WRONG_SHOW_POINTS -> {
                val pts = parsed.scoreValue
                    ?: return ActionExecutionResult(false, "What Wrong Show penalty points would you like to set?")
                game?.updateWrongShowPoints(pts)
                    ?: ActionExecutionResult(false, "Open a match first to update Wrong Show points.")
            }

            NihalActionType.UPDATE_DROP_POINTS -> {
                val first = parsed.firstDropPoints ?: screenContext.activeMatch?.firstDropPoints ?: 20
                val next = parsed.nextDropPoints ?: screenContext.activeMatch?.nextDropPoints ?: 40
                game?.updateDropPoints(first, next)
                    ?: ActionExecutionResult(false, "Open a Rummy match first to update Drop points.")
            }

            NihalActionType.FINISH_MATCH -> {
                game?.finishMatch()
                    ?: ActionExecutionResult(false, "Open a match first to finish it.")
            }

            NihalActionType.SWITCH_TAB -> {
                val targetGame = parsed.gameName ?: "5 CARDS"
                nav?.switchLobbyTab(targetGame)
                    ?: ActionExecutionResult(false, "Switching to $targetGame.")
            }

            NihalActionType.NAVIGATE_SETTINGS -> {
                nav?.navigateToSettings() ?: ActionExecutionResult(false, "Unable to open Settings.")
            }

            NihalActionType.NAVIGATE_MOST_WINS -> {
                nav?.navigateToMostWins() ?: ActionExecutionResult(false, "Unable to open Most Wins.")
            }

            NihalActionType.NAVIGATE_COLOR_PALETTE -> {
                nav?.navigateToColorPalette() ?: ActionExecutionResult(false, "Unable to open Color Palette.")
            }

            NihalActionType.NAVIGATE_WINNER_AUDIO -> {
                nav?.navigateToWinnerAudio() ?: ActionExecutionResult(false, "Unable to open Winner Audio.")
            }

            NihalActionType.NAVIGATE_LOBBY -> {
                nav?.navigateToLobby() ?: ActionExecutionResult(false, "Unable to return to Lobby.")
            }
        }
    }

    private fun appendAssistantMessage(
        text: String,
        actionTag: String?,
        isError: Boolean = false,
        isFastPath: Boolean = false,
        speak: Boolean,
        autoListenAfter: Boolean,
        persistToSupabase: Boolean
    ) {
        val msg = NihalChatMessage(
            role = "assistant",
            text = text,
            actionTag = actionTag,
            isError = isError,
            isFastPath = isFastPath
        )
        _uiState.update { state ->
            val updated = (state.messages + msg).takeLast(60)
            persistLocalCache(updated, state.voiceWakeEnabled, state.autoSpeakEnabled)
            state.copy(messages = updated)
        }
        if (speak) {
            _speakEvents.tryEmit(NihalSpeakRequest(text = text, autoListenAfter = autoListenAfter))
        }
        if (persistToSupabase && !isError) {
            viewModelScope.launch {
                remoteRepository.saveAgentMessage(
                    role = "assistant",
                    content = text,
                    actionTag = actionTag,
                    createdAtMillis = msg.timestampMillis
                )
            }
        }
    }

    private fun showTemporaryBanner(message: String) {
        _uiState.update { it.copy(floatingBanner = message) }
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(3600L)
            _uiState.update { current ->
                if (current.floatingBanner == message) current.copy(floatingBanner = null) else current
            }
        }
    }

    companion object {
        private const val TAG = "NihalAgentVM"
        private const val PREFS_NAME = "nihal_ai_agent_prefs"
        private const val KEY_VOICE_WAKE = "voice_wake_enabled"
        private const val KEY_AUTO_SPEAK = "auto_speak_enabled"
        private const val KEY_LOCAL_MESSAGES = "local_messages_json"

        fun factory(
            context: Context,
            remoteRepository: FiveCardsRemoteRepository,
            appBridge: NihalAppBridge
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NihalAgentViewModel(
                    appContext = context.applicationContext,
                    remoteRepository = remoteRepository,
                    appBridge = appBridge
                ) as T
            }
        }
    }
}
