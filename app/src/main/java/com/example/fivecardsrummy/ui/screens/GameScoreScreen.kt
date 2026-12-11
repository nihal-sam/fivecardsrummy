package com.example.fivecardsrummy.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.audio.AppAudioManager
import com.example.fivecardsrummy.audio.ScoreboardTtsManager
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.ai.ActionExecutionResult
import com.example.fivecardsrummy.ai.ActiveMatchSnapshot
import com.example.fivecardsrummy.ai.LivePlayerSnapshot
import com.example.fivecardsrummy.ai.NihalAppBridge
import com.example.fivecardsrummy.ai.NihalLiveGameController
import com.example.fivecardsrummy.ai.PlayerNameMatcher
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.model.MatchPlayer
import com.example.fivecardsrummy.model.VictoryTracks
import com.example.fivecardsrummy.ui.components.AddPlayersOverlay
import com.example.fivecardsrummy.ui.components.ConfirmWrongShowDialog
import com.example.fivecardsrummy.ui.components.EditDropPointsDialog
import com.example.fivecardsrummy.ui.components.EditPlayerNameDialog
import com.example.fivecardsrummy.ui.components.EditPlayerSelectionDialog
import com.example.fivecardsrummy.ui.components.EditWrongShowPointsDialog
import com.example.fivecardsrummy.ui.components.MatchFinishedDialog
import com.example.fivecardsrummy.ui.components.PlayerOutWarningDialog
import com.example.fivecardsrummy.ui.components.PlayerSelectionDialog
import com.example.fivecardsrummy.ui.components.RemovePlayerConfirmDialog
import com.example.fivecardsrummy.ui.components.RoundActionType
import com.example.fivecardsrummy.ui.components.ScoreboardModalSheet
import com.example.fivecardsrummy.ui.components.ShimmerGoldText
import com.example.fivecardsrummy.ui.theme.AppColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScoreScreen(
    repository: MatchRepository,
    matchId: String,
    maxPlayers: Int,
    gameName: String,
    remoteRepository: FiveCardsRemoteRepository? = null,
    nihalAppBridge: NihalAppBridge? = null,
    onExitToLobby: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val stateHolder = remember(matchId, gameName) {
        GameScoreStateHolder(
            repository = repository,
            matchId = matchId,
            maxPlayers = maxPlayers,
            gameName = gameName,
            remoteRepository = remoteRepository,
            scope = scope
        )
    }
    val uiState by stateHolder.uiState.collectAsState()

    val ttsManager = remember { ScoreboardTtsManager(context) }
    val isSpeaking by ttsManager.isSpeaking.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    var showAddPlayersDialog by remember { mutableStateOf(false) }
    var prefillAddPlayersCount by remember { mutableStateOf<Int?>(null) }
    var selectionAction by remember { mutableStateOf<RoundActionType?>(null) }
    var confirmWrongShowPlayerIdx by remember { mutableStateOf<Int?>(null) }
    var removeConfirmPlayerIdx by remember { mutableStateOf<Int?>(null) }
    var showEditPlayerPicker by remember { mutableStateOf(false) }
    var editPlayerIdx by remember { mutableStateOf<Int?>(null) }
    var showEditWrongShowDialog by remember { mutableStateOf(false) }
    var showEditDropPointsDialog by remember { mutableStateOf(false) }
    var showLeaderboardSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val isRummy = stateHolder.isRummy

    val openRoundAction: (RoundActionType) -> Unit = { action ->
        focusManager.clearFocus()
        if (uiState.match?.isFinished == true) {
            stateHolder.showMessage("Match is finished. Tap Undo to reopen.", isError = false)
        } else {
            val eligible = stateHolder.getEligiblePlayersForRoundAction()
            when {
                eligible.isEmpty() -> {
                    stateHolder.showMessage("No active players available for this round.", isError = true)
                }
                (action == RoundActionType.FIRST_DROP || action == RoundActionType.NEXT_DROP) &&
                    eligible.size <= 1 && stateHolder.getPendingDropCount() > 0 -> {
                    stateHolder.showMessage(
                        "Only 1 active player left — tap SHOW to finish this round!",
                        isError = false
                    )
                }
                else -> {
                    selectionAction = action
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            ttsManager.shutdown()
            AppAudioManager.stopClip()
        }
    }

    // Publish live in-memory screen snapshot to Nihal AI (never queries DB score tables)
    LaunchedEffect(uiState.match, uiState.isLoading, nihalAppBridge) {
        val bridge = nihalAppBridge ?: return@LaunchedEffect
        val match = uiState.match
        if (match != null) {
            val activeCol = stateHolder.getActiveEditableColumn()
            val nextCol = stateHolder.getNextEmptyColumn()
            val livePlayers = match.players.mapIndexed { idx, p ->
                val total = p.totalScore(match.wrongShowPoints, match.firstDropPoints, match.nextDropPoints)
                val nextCell = p.scores.getOrNull(nextCol)?.trim()?.uppercase()
                LivePlayerSnapshot(
                    index = idx,
                    name = p.name,
                    totalScore = total,
                    isOut = total >= match.targetScore,
                    droppedInCurrentRound = nextCell == "FD" || nextCell == "ND"
                )
            }
            bridge.updateActiveMatch(
                ActiveMatchSnapshot(
                    matchId = match.id,
                    gameName = match.gameName,
                    targetScore = match.targetScore,
                    wrongShowPoints = match.wrongShowPoints,
                    firstDropPoints = match.firstDropPoints,
                    nextDropPoints = match.nextDropPoints,
                    currentRoundNumber = activeCol + 1,
                    isRoundUnlocked = stateHolder.isCurrentRoundUnlocked(activeCol),
                    isFinished = match.isFinished,
                    pendingDropCount = stateHolder.getPendingDropCount(),
                    maxPlayers = maxPlayers,
                    players = livePlayers
                )
            )
            // Consume auto Add Players request when Nihal created this match with player count / names
            val trigger = bridge.consumeAutoAddPlayers(match.id)
            if (trigger != null) {
                if (trigger.playerNames.isNotEmpty()) {
                    stateHolder.addPlayers(trigger.playerNames)
                } else if (trigger.playerCount != null) {
                    val available = (maxPlayers - match.players.size).coerceAtLeast(0)
                    if (available > 0) {
                        prefillAddPlayersCount = trigger.playerCount.coerceIn(1, available)
                        showAddPlayersDialog = true
                    }
                }
            }
        }
    }

    // Register live in-game automation controller for Nihal AI
    DisposableEffect(nihalAppBridge, stateHolder) {
        val bridge = nihalAppBridge
        val controller = if (bridge != null) {
            object : NihalLiveGameController {
                private fun resolveEligiblePlayer(spokenName: String): Pair<Int, String>? {
                    val match = stateHolder.uiState.value.match ?: return null
                    val snapshots = match.players.mapIndexed { idx, p ->
                        val total = p.totalScore(match.wrongShowPoints, match.firstDropPoints, match.nextDropPoints)
                        LivePlayerSnapshot(idx, p.name, total, total >= match.targetScore)
                    }
                    val idx = PlayerNameMatcher.findBestPlayerIndex(snapshots, spokenName) ?: return null
                    return idx to match.players[idx].name
                }

                override fun openAddPlayers(prefillCount: Int?): ActionExecutionResult {
                    val currentCount = stateHolder.uiState.value.players.size
                    val available = (maxPlayers - currentCount).coerceAtLeast(0)
                    if (available <= 0) {
                        return ActionExecutionResult(false, "Maximum $maxPlayers players reached in this match.")
                    }
                    prefillAddPlayersCount = prefillCount?.coerceIn(1, available)
                    showAddPlayersDialog = true
                    val note = prefillAddPlayersCount?.let { " for $it players" } ?: ""
                    return ActionExecutionResult(true, "Opened Add Players$note.", "ADD_PLAYERS")
                }

                override fun addNamedPlayers(names: List<String>): ActionExecutionResult {
                    val currentCount = stateHolder.uiState.value.players.size
                    val available = (maxPlayers - currentCount).coerceAtLeast(0)
                    if (available <= 0) {
                        return ActionExecutionResult(false, "Maximum $maxPlayers players reached in this match.")
                    }
                    val toAdd = names.take(available)
                    stateHolder.addPlayers(toAdd)
                    return ActionExecutionResult(
                        true,
                        "Added ${toAdd.joinToString(", ")} to the match!",
                        "ADD_PLAYERS"
                    )
                }

                override fun markShow(playerName: String): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    if (match.isFinished) {
                        return ActionExecutionResult(false, "This match is already finished. Say Undo to reopen it.")
                    }
                    val (idx, resolvedName) = resolveEligiblePlayer(playerName)
                        ?: return ActionExecutionResult(
                            false,
                            "I couldn't find player \"$playerName\". Active players are: ${match.players.joinToString { it.name }}."
                        )
                    val eligibleIndices = stateHolder.getEligiblePlayersForRoundAction().map { it.first }
                    if (idx !in eligibleIndices) {
                        return ActionExecutionResult(false, "$resolvedName is already out or dropped for this round.")
                    }
                    stateHolder.processShow(idx)
                    return ActionExecutionResult(true, "Marked Show (0 pts) for $resolvedName!", "MARK_SHOW")
                }

                override fun markWrongShow(playerName: String): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    if (match.isFinished) {
                        return ActionExecutionResult(false, "This match is already finished. Say Undo to reopen it.")
                    }
                    val (idx, resolvedName) = resolveEligiblePlayer(playerName)
                        ?: return ActionExecutionResult(
                            false,
                            "I couldn't find player \"$playerName\". Active players are: ${match.players.joinToString { it.name }}."
                        )
                    val eligibleIndices = stateHolder.getEligiblePlayersForRoundAction().map { it.first }
                    if (idx !in eligibleIndices) {
                        return ActionExecutionResult(false, "$resolvedName is already out or dropped for this round.")
                    }
                    stateHolder.processWrongShow(idx)
                    return ActionExecutionResult(
                        true,
                        "Marked Wrong Show (+${match.wrongShowPoints} pts) for $resolvedName!",
                        "MARK_WRONG_SHOW"
                    )
                }

                override fun markFirstDrop(playerName: String): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    if (!stateHolder.isRummy) {
                        return ActionExecutionResult(false, "First Drop is only available in Rummy matches.")
                    }
                    if (match.isFinished) {
                        return ActionExecutionResult(false, "This match is already finished. Say Undo to reopen it.")
                    }
                    val (idx, resolvedName) = resolveEligiblePlayer(playerName)
                        ?: return ActionExecutionResult(false, "I couldn't find player \"$playerName\".")
                    val eligible = stateHolder.getEligiblePlayersForRoundAction()
                    if (eligible.size <= 1 && stateHolder.getPendingDropCount() > 0) {
                        return ActionExecutionResult(false, "Only 1 active player left — call Show to finish this round!")
                    }
                    if (eligible.none { it.first == idx }) {
                        return ActionExecutionResult(false, "$resolvedName is already out or dropped for this round.")
                    }
                    stateHolder.processFirstDrop(idx)
                    return ActionExecutionResult(
                        true,
                        "Marked First Drop (+${match.firstDropPoints} pts) for $resolvedName!",
                        "MARK_FIRST_DROP"
                    )
                }

                override fun markNextDrop(playerName: String): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    if (!stateHolder.isRummy) {
                        return ActionExecutionResult(false, "Next Drop is only available in Rummy matches.")
                    }
                    if (match.isFinished) {
                        return ActionExecutionResult(false, "This match is already finished. Say Undo to reopen it.")
                    }
                    val (idx, resolvedName) = resolveEligiblePlayer(playerName)
                        ?: return ActionExecutionResult(false, "I couldn't find player \"$playerName\".")
                    val eligible = stateHolder.getEligiblePlayersForRoundAction()
                    if (eligible.size <= 1 && stateHolder.getPendingDropCount() > 0) {
                        return ActionExecutionResult(false, "Only 1 active player left — call Show to finish this round!")
                    }
                    if (eligible.none { it.first == idx }) {
                        return ActionExecutionResult(false, "$resolvedName is already out or dropped for this round.")
                    }
                    stateHolder.processNextDrop(idx)
                    return ActionExecutionResult(
                        true,
                        "Marked Next Drop (+${match.nextDropPoints} pts) for $resolvedName!",
                        "MARK_NEXT_DROP"
                    )
                }

                override fun setPlayerRoundScore(playerName: String, score: Int): ActionExecutionResult {
                    return setPlayersRoundScores(listOf(playerName to score))
                }

                override fun setPlayersRoundScores(entries: List<Pair<String, Int>>): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    if (match.isFinished) {
                        return ActionExecutionResult(false, "This match is already finished.")
                    }
                    val activeRound = stateHolder.getActiveEditableColumn()
                    if (!stateHolder.isCurrentRoundUnlocked(activeRound)) {
                        return ActionExecutionResult(false, "Call Show first to unlock Round ${activeRound + 1} score entry.")
                    }
                    val maxAllowedScore = if (stateHolder.isRummy) 80 else 50
                    val updated = mutableListOf<String>()
                    val missing = mutableListOf<String>()
                    for ((spokenName, score) in entries) {
                        val resolved = resolveEligiblePlayer(spokenName)
                        if (resolved == null) {
                            missing += spokenName
                        } else {
                            val (idx, resolvedName) = resolved
                            val clamped = score.coerceIn(0, maxAllowedScore)
                            stateHolder.updatePlayerScore(idx, activeRound, clamped.toString())
                            updated += "$clamped for $resolvedName"
                        }
                    }
                    if (updated.isEmpty()) {
                        return ActionExecutionResult(
                            false,
                            "I couldn't find ${missing.joinToString(", ")}. Active players are: ${match.players.joinToString { it.name }}."
                        )
                    }
                    val missingNote = if (missing.isNotEmpty()) " (couldn't find ${missing.joinToString(", ")})" else ""
                    return ActionExecutionResult(
                        true,
                        "Entered ${updated.joinToString(", ")} in Round ${activeRound + 1}!$missingNote",
                        "SET_SCORE"
                    )
                }

                override fun renamePlayer(oldName: String, newName: String): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    val (idx, resolvedOld) = resolveEligiblePlayer(oldName)
                        ?: return ActionExecutionResult(
                            false,
                            "I couldn't find player \"$oldName\". Players are: ${match.players.joinToString { it.name }}."
                        )
                    val cleanNew = newName.trim()
                    if (cleanNew.isEmpty()) {
                        return ActionExecutionResult(false, "What new name should I give $resolvedOld?")
                    }
                    stateHolder.renamePlayer(idx, cleanNew)
                    return ActionExecutionResult(true, "Renamed $resolvedOld to $cleanNew!", "RENAME_PLAYER")
                }

                override fun removePlayer(playerName: String): ActionExecutionResult {
                    val match = stateHolder.uiState.value.match
                        ?: return ActionExecutionResult(false, "Match is still loading.")
                    val (idx, resolvedName) = resolveEligiblePlayer(playerName)
                        ?: return ActionExecutionResult(
                            false,
                            "I couldn't find player \"$playerName\". Players are: ${match.players.joinToString { it.name }}."
                        )
                    stateHolder.removePlayer(idx)
                    return ActionExecutionResult(true, "Removed $resolvedName from the point table!", "REMOVE_PLAYER")
                }

                override fun readScoreboard(): ActionExecutionResult {
                    val speech = stateHolder.buildScoreboardSpeech(highestToLowest = false)
                        ?: return ActionExecutionResult(false, "No players are on the point table yet.")
                    return ActionExecutionResult(true, speech.trim(), "READ_SCOREBOARD")
                }

                override fun resolveOutWarning(confirmOut: Boolean): ActionExecutionResult {
                    val prompt = stateHolder.uiState.value.outWarningPrompt
                        ?: return ActionExecutionResult(false, "There is no player out confirmation open right now.")
                    val playerName = stateHolder.uiState.value.players.getOrNull(prompt.first)?.name ?: "that player"
                    return if (confirmOut) {
                        stateHolder.confirmOutWarning()
                        ActionExecutionResult(true, "Marked $playerName as out!", "RESOLVE_OUT")
                    } else {
                        stateHolder.rejectOutWarning(prompt.first, prompt.second)
                        ActionExecutionResult(true, "Kept $playerName in the match and cleared that round entry!", "RESOLVE_OUT")
                    }
                }

                override fun undoLastAction(): ActionExecutionResult {
                    stateHolder.undoLastShow()
                    return ActionExecutionResult(true, "Undid the last round action!", "UNDO")
                }

                override fun openScoreboard(): ActionExecutionResult {
                    showLeaderboardSheet = true
                    return ActionExecutionResult(true, "Opened the live scoreboard!", "OPEN_SCOREBOARD")
                }

                override fun updateWrongShowPoints(points: Int): ActionExecutionResult {
                    if (points < 0) return ActionExecutionResult(false, "Wrong Show points cannot be negative.")
                    stateHolder.updateWrongShowPoints(points)
                    return ActionExecutionResult(true, "Updated Wrong Show penalty to $points points!", "UPDATE_WS")
                }

                override fun updateDropPoints(firstDrop: Int, nextDrop: Int): ActionExecutionResult {
                    if (!stateHolder.isRummy) {
                        return ActionExecutionResult(false, "Drop points are only for Rummy matches.")
                    }
                    stateHolder.updateDropPoints(firstDrop, nextDrop)
                    return ActionExecutionResult(
                        true,
                        "Updated Rummy drops to First Drop $firstDrop and Next Drop $nextDrop!",
                        "UPDATE_DROPS"
                    )
                }

                override fun finishMatch(): ActionExecutionResult {
                    stateHolder.finishMatch()
                    return ActionExecutionResult(true, "Finished the match!", "FINISH_MATCH")
                }
            }
        } else null

        if (bridge != null && controller != null) {
            bridge.liveGameController = controller
        }
        onDispose {
            if (bridge != null && bridge.liveGameController === controller) {
                bridge.liveGameController = null
                bridge.updateActiveMatch(null)
            }
        }
    }

    LaunchedEffect(matchId, uiState.isRemoteMode) {
        if (!uiState.isRemoteMode) {
            delay(500L)
            stateHolder.checkAndTriggerAutoFinish()
        }
    }

    LaunchedEffect(uiState.showFinishedDialog, uiState.playCelebration) {
        if (uiState.showFinishedDialog && uiState.playCelebration) {
            val track = VictoryTracks.getOrDefault(stateHolder.getSelectedVictorySongIndex())
            AppAudioManager.playClip(
                context = context,
                rawResId = track.rawResId,
                startSec = track.startSec,
                durationSec = track.durationSec
            )
        }
    }

    LaunchedEffect(uiState.averagePointsNotice) {
        if (uiState.averagePointsNotice != null) {
            delay(2000L)
            stateHolder.clearAveragePointsNotice()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg.first)
        stateHolder.clearSnackbar()
    }

    val players = uiState.players
    val maxPlayer = remember(players, uiState.wrongShowPoints, uiState.firstDropPoints, uiState.nextDropPoints) {
        players.maxByOrNull { it.totalScore(uiState.wrongShowPoints, uiState.firstDropPoints, uiState.nextDropPoints) }
    }
    val minPlayer = remember(players, uiState.wrongShowPoints, uiState.firstDropPoints, uiState.nextDropPoints) {
        players.minByOrNull { it.totalScore(uiState.wrongShowPoints, uiState.firstDropPoints, uiState.nextDropPoints) }
    }

    val speakScoreboard = { highestToLowest: Boolean ->
        if (isSpeaking) {
            ttsManager.stop()
        } else {
            val speech = stateHolder.buildScoreboardSpeech(highestToLowest)
            if (speech != null) {
                ttsManager.speak(speech)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = AppColors.DeepCasino,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                val isError = uiState.snackbarMessage?.second == true
                Snackbar(
                    snackbarData = data,
                    containerColor = if (isError) AppColors.RedAccent else AppColors.GoldPrimary,
                    contentColor = if (isError) Color.White else AppColors.DarkSlate
                )
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppColors.DarkSlate,
                    titleContentColor = Color.White
                ),
                title = {
                    if (players.isEmpty()) {
                        Text(
                            text = "${uiState.match?.gameName ?: ""} SCORES",
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MAX: ${maxPlayer?.name ?: ""}",
                                color = AppColors.RedAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "TARGET: ${uiState.targetScore}",
                                color = AppColors.GoldPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Text(
                                text = "MIN: ${minPlayer?.name ?: ""}",
                                color = AppColors.GreenAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (uiState.isLoading || uiState.loadError != null) {
                // No FAB while loading or on load error
            } else if (players.isEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showAddPlayersDialog = true },
                    containerColor = AppColors.GoldPrimary,
                    contentColor = AppColors.DarkSlate,
                    modifier = Modifier.testTag("add_player_empty_fab"),
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = {
                        Text(
                            text = stringResource(R.string.add_player),
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FloatingActionButton(
                        onClick = { speakScoreboard(false) },
                        containerColor = AppColors.CardSlate,
                        contentColor = AppColors.BlueAccent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(1.dp, AppColors.BlueAccent, RoundedCornerShape(16.dp))
                            .testTag("tts_fab")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isSpeaking) "Stop reading scoreboard" else "Read scoreboard"
                        )
                    }

                    ExtendedFloatingActionButton(
                        onClick = {
                            focusManager.clearFocus()
                            showLeaderboardSheet = true
                        },
                        containerColor = AppColors.CardSlate,
                        contentColor = AppColors.GoldPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(1.dp, AppColors.GoldPrimary, RoundedCornerShape(16.dp))
                            .testTag("scoreboard_fab"),
                        icon = { Icon(Icons.Default.Leaderboard, contentDescription = null) },
                        text = {
                            Text(
                                text = stringResource(R.string.score_fab),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )

                    Box {
                        FloatingActionButton(
                            onClick = { showMoreMenu = true },
                            containerColor = AppColors.GoldPrimary,
                            contentColor = AppColors.DarkSlate,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("score_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Match options"
                            )
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = AppColors.CardSlate,
                            border = BorderStroke(1.dp, AppColors.GoldPrimary),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text("Add Player", color = Color.White, fontWeight = FontWeight.Bold)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = AppColors.GoldPrimary)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    val available = maxPlayers - players.size
                                    if (available <= 0) {
                                        stateHolder.showMessage(
                                            message = "Maximum $maxPlayers players allowed.",
                                            isError = true
                                        )
                                    } else {
                                        showAddPlayersDialog = true
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.edit_player),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = AppColors.GoldPrimary)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    focusManager.clearFocus()
                                    if (players.isNotEmpty()) {
                                        showEditPlayerPicker = true
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (uiState.isRemoveMode) "Done Removing" else "Remove Player",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.PersonRemove, contentDescription = null, tint = AppColors.RedAccent)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    stateHolder.toggleRemoveMode()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text("Edit Wrong Show Point", color = Color.White, fontWeight = FontWeight.Bold)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.EditNote, contentDescription = null, tint = AppColors.OrangeAccent)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    focusManager.clearFocus()
                                    showEditWrongShowDialog = true
                                }
                            )
                            if (isRummy) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.edit_drop_points),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Tune, contentDescription = null, tint = AppColors.GoldPrimary)
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        focusManager.clearFocus()
                                        showEditDropPointsDialog = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isRummy) "Undo Last Drop / Show" else "Undo Last Show",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = AppColors.BlueAccent)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    stateHolder.undoLastShow()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text("Finish Match", color = Color.White, fontWeight = FontWeight.Bold)
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.SportsScore, contentDescription = null, tint = AppColors.GreenAccent)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    stateHolder.finishMatch()
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AppColors.GoldPrimary)
                }
            } else if (uiState.loadError != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = uiState.loadError ?: "Unable to load match.",
                        color = AppColors.RedAccent,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = onExitToLobby) {
                            Text(
                                text = stringResource(R.string.back_to_lobby),
                                color = AppColors.TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (uiState.isRemoteMode) {
                            Button(
                                onClick = { stateHolder.retryLoad() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.GoldPrimary,
                                    contentColor = AppColors.DarkSlate
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.retry),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else if (players.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GroupAdd,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.size(80.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.no_players_yet),
                        color = AppColors.TextMuted,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.tap_add_players),
                        color = AppColors.TextSubtle,
                        fontSize = 14.sp
                    )
                }
            } else {
                val currentRound = stateHolder.getActiveEditableColumn()
                val nextRound = stateHolder.getNextEmptyColumn()
                val pendingDropCount = stateHolder.getPendingDropCount()
                val isRoundUnlocked = stateHolder.isCurrentRoundUnlocked(currentRound)

                Column(modifier = Modifier.fillMaxSize()) {
                    // Action Deck: SHOW & WRONG SHOW (plus FIRST DROP & NEXT DROP in Rummy)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { openRoundAction(RoundActionType.SHOW) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("show_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.EmeraldShow,
                                    contentColor = Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.show),
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = { openRoundAction(RoundActionType.WRONG_SHOW) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("wrong_show_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.RedAccent,
                                    contentColor = Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.wrong_show),
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        if (isRummy) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { openRoundAction(RoundActionType.FIRST_DROP) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("first_drop_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AppColors.GoldPrimary,
                                        contentColor = AppColors.DarkSlate
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "${stringResource(R.string.first_drop)} • ${uiState.firstDropPoints}",
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.6.sp,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(
                                    onClick = { openRoundAction(RoundActionType.NEXT_DROP) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("next_drop_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFEA580C),
                                        contentColor = Color.White
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "${stringResource(R.string.next_drop)} • ${uiState.nextDropPoints}",
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.6.sp,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = pendingDropCount > 0,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = AppColors.CardSlate,
                                    border = BorderStroke(1.dp, AppColors.GoldPrimary.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "Round ${nextRound + 1} • $pendingDropCount dropped — tap SHOW to finish round",
                                        color = AppColors.GoldPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        itemsIndexed(players, key = { idx, p -> "${idx}_${p.name}" }) { index, player ->
                            PlayerScoreCard(
                                player = player,
                                playerIndex = index,
                                targetScore = uiState.targetScore,
                                wrongShowPoints = uiState.wrongShowPoints,
                                firstDropPoints = uiState.firstDropPoints,
                                nextDropPoints = uiState.nextDropPoints,
                                currentRound = currentRound,
                                isCurrentRoundUnlocked = isRoundUnlocked,
                                isMatchFinished = uiState.match?.isFinished == true,
                                isRemoveMode = uiState.isRemoveMode,
                                onRequestEdit = {
                                    focusManager.clearFocus()
                                    editPlayerIdx = index
                                },
                                onRequestRemove = { removeConfirmPlayerIdx = index },
                                onScoreChanged = { roundIndex, newValue ->
                                    stateHolder.updatePlayerScore(index, roundIndex, newValue)
                                }
                            )
                        }
                    }
                }
            }

            // Average points overlay toast
            uiState.averagePointsNotice?.let { avgPts ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AppColors.CardSlate,
                        border = BorderStroke(1.dp, AppColors.GoldPrimary),
                        shadowElevation = 12.dp
                    ) {
                        Text(
                            text = "Average points ($avgPts) has been added for new player",
                            color = AppColors.GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }

        // Full-Screen Keyboard-Safe Add Players Overlay (1 to 15 players)
        if (showAddPlayersDialog) {
            val available = (maxPlayers - players.size).coerceAtLeast(0)
            if (available > 0) {
                AddPlayersOverlay(
                    maxAllowed = available,
                    totalMaxPlayers = maxPlayers,
                    initialPlayerCount = prefillAddPlayersCount,
                    onAddPlayers = { names ->
                        stateHolder.addPlayers(names)
                        showAddPlayersDialog = false
                        prefillAddPlayersCount = null
                    },
                    onDismiss = {
                        showAddPlayersDialog = false
                        prefillAddPlayersCount = null
                    }
                )
            } else {
                showAddPlayersDialog = false
                prefillAddPlayersCount = null
            }
        }
    }

    selectionAction?.let { action ->
        val eligiblePlayers = stateHolder.getEligiblePlayersForRoundAction()
        if (eligiblePlayers.isNotEmpty()) {
            PlayerSelectionDialog(
                actionType = action,
                activePlayers = eligiblePlayers,
                firstDropPoints = uiState.firstDropPoints,
                nextDropPoints = uiState.nextDropPoints,
                onSelect = { selectedIdx ->
                    selectionAction = null
                    when (action) {
                        RoundActionType.SHOW -> stateHolder.processShow(selectedIdx)
                        RoundActionType.WRONG_SHOW -> confirmWrongShowPlayerIdx = selectedIdx
                        RoundActionType.FIRST_DROP -> stateHolder.processFirstDrop(selectedIdx)
                        RoundActionType.NEXT_DROP -> stateHolder.processNextDrop(selectedIdx)
                    }
                },
                onDismiss = { selectionAction = null }
            )
        } else {
            selectionAction = null
        }
    }

    confirmWrongShowPlayerIdx?.let { idx ->
        val player = players.getOrNull(idx)
        if (player != null) {
            ConfirmWrongShowDialog(
                playerName = player.name,
                wrongShowPoints = uiState.wrongShowPoints,
                onConfirm = {
                    confirmWrongShowPlayerIdx = null
                    stateHolder.processWrongShow(idx)
                },
                onDismiss = { confirmWrongShowPlayerIdx = null }
            )
        }
    }

    uiState.outWarningPrompt?.let { (playerIdx, roundIdx) ->
        val player = players.getOrNull(playerIdx)
        if (player != null) {
            PlayerOutWarningDialog(
                playerName = player.name,
                totalScore = player.totalScore(
                    uiState.wrongShowPoints,
                    uiState.firstDropPoints,
                    uiState.nextDropPoints
                ),
                targetScore = uiState.targetScore,
                onReenter = { stateHolder.rejectOutWarning(playerIdx, roundIdx) },
                onConfirmOut = { stateHolder.confirmOutWarning() }
            )
        }
    }

    removeConfirmPlayerIdx?.let { idx ->
        val player = players.getOrNull(idx)
        if (player != null) {
            RemovePlayerConfirmDialog(
                playerName = player.name,
                onConfirm = {
                    focusManager.clearFocus()
                    removeConfirmPlayerIdx = null
                    stateHolder.removePlayer(idx)
                },
                onDismiss = { removeConfirmPlayerIdx = null }
            )
        }
    }

    if (showEditPlayerPicker) {
        val indexedPlayers = players.mapIndexed { idx, player -> idx to player }
        if (indexedPlayers.isNotEmpty()) {
            EditPlayerSelectionDialog(
                players = indexedPlayers,
                onSelect = { selectedIdx ->
                    showEditPlayerPicker = false
                    editPlayerIdx = selectedIdx
                },
                onDismiss = { showEditPlayerPicker = false }
            )
        } else {
            showEditPlayerPicker = false
        }
    }

    editPlayerIdx?.let { idx ->
        val player = players.getOrNull(idx)
        if (player != null) {
            EditPlayerNameDialog(
                currentName = player.name,
                onSave = { newName ->
                    focusManager.clearFocus()
                    editPlayerIdx = null
                    stateHolder.renamePlayer(idx, newName)
                },
                onDismiss = { editPlayerIdx = null }
            )
        } else {
            editPlayerIdx = null
        }
    }

    if (showEditWrongShowDialog) {
        EditWrongShowPointsDialog(
            currentPoints = uiState.wrongShowPoints,
            onSave = { newPts ->
                stateHolder.updateWrongShowPoints(newPts)
                showEditWrongShowDialog = false
            },
            onDismiss = { showEditWrongShowDialog = false }
        )
    }

    if (showEditDropPointsDialog) {
        EditDropPointsDialog(
            currentFirstDrop = uiState.firstDropPoints,
            currentNextDrop = uiState.nextDropPoints,
            onSave = { firstPts, nextPts ->
                stateHolder.updateDropPoints(firstPts, nextPts)
                showEditDropPointsDialog = false
            },
            onDismiss = { showEditDropPointsDialog = false }
        )
    }

    if (showLeaderboardSheet) {
        val activePlayers = players.filter {
            it.totalScore(
                uiState.wrongShowPoints,
                uiState.firstDropPoints,
                uiState.nextDropPoints
            ) < uiState.targetScore
        }
        ScoreboardModalSheet(
            players = activePlayers,
            wrongShowPoints = uiState.wrongShowPoints,
            firstDropPoints = uiState.firstDropPoints,
            nextDropPoints = uiState.nextDropPoints,
            isSpeaking = isSpeaking,
            onSpeakAscending = { speakScoreboard(false) },
            onSpeakDescending = { speakScoreboard(true) },
            onDismiss = { showLeaderboardSheet = false }
        )
    }

    if (uiState.showFinishedDialog) {
        MatchFinishedDialog(
            winnerName = uiState.finishedWinnerName,
            lowestScore = uiState.finishedLowestScore,
            playConfetti = uiState.playCelebration,
            onBackToLobby = {
                AppAudioManager.stopClip()
                stateHolder.dismissFinishedDialog()
                onExitToLobby()
            },
            onViewDetails = {
                AppAudioManager.stopClip()
                stateHolder.dismissFinishedDialog()
            }
        )
    }
}

@Composable
private fun PlayerScoreCard(
    player: MatchPlayer,
    playerIndex: Int,
    targetScore: Int,
    wrongShowPoints: Int,
    firstDropPoints: Int,
    nextDropPoints: Int,
    currentRound: Int,
    isCurrentRoundUnlocked: Boolean,
    isMatchFinished: Boolean,
    isRemoveMode: Boolean,
    onRequestEdit: () -> Unit,
    onRequestRemove: () -> Unit,
    onScoreChanged: (roundIndex: Int, newValue: String) -> Unit
) {
    val currentTotal = player.totalScore(wrongShowPoints, firstDropPoints, nextDropPoints)
    val isOut = currentTotal >= targetScore
    val rowCount = ((player.scores.size + 4) / 5).coerceAtLeast(1)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 5.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (isOut) AppColors.EliminatedRedBg else AppColors.CardSlate,
        border = BorderStroke(
            width = 1.dp,
            color = if (isOut) AppColors.RedAccent.copy(alpha = 0.5f) else AppColors.BorderSubtle
        ),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Index badge
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isOut) AppColors.RedDark else AppColors.DarkSlate)
                        .border(
                            width = 1.dp,
                            color = if (isOut) AppColors.RedAccent else AppColors.GoldPrimary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${playerIndex + 1}",
                        color = if (isOut) Color.White else AppColors.GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Name (tap to edit)
                Text(
                    text = player.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isOut) Color(0xFFFCA5A5) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isOut) TextDecoration.LineThrough else null,
                    modifier = Modifier
                        .width(56.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRequestEdit)
                        .padding(vertical = 4.dp)
                        .testTag("edit_player_name_$playerIndex")
                )

                Spacer(modifier = Modifier.width(4.dp))

                // 5-column dynamic score grid
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (rowIdx in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            for (colIdx in 0 until 5) {
                                val absIdx = rowIdx * 5 + colIdx
                                if (absIdx < player.scores.size) {
                                    ScoreRoundCell(
                                        value = player.scores[absIdx] ?: "",
                                        isCurrentRound = absIdx == currentRound,
                                        isCurrentRoundUnlocked = isCurrentRoundUnlocked,
                                        isPlayerOut = isOut,
                                        isMatchFinished = isMatchFinished,
                                        onValueChange = { next -> onScoreChanged(absIdx, next) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .testTag("score_cell_${playerIndex}_$absIdx")
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (isRemoveMode) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onRequestRemove,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("remove_player_icon_$playerIndex")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "Remove ${player.name}",
                            tint = AppColors.RedAccent.copy(alpha = 0.9f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Total Score at bottom right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, end = 8.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (isOut) {
                    Text(
                        text = "OUT ($currentTotal)",
                        color = AppColors.RedAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                } else {
                    ShimmerGoldText(
                        text = "TOTAL: $currentTotal",
                        style = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreRoundCell(
    value: String,
    isCurrentRound: Boolean,
    isCurrentRoundUnlocked: Boolean,
    isPlayerOut: Boolean,
    isMatchFinished: Boolean = false,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val upper = value.trim().uppercase()
    val isShow = upper == "S"
    val isWrongShow = upper == "WS"
    val isFirstDrop = upper == "FD"
    val isNextDrop = upper == "ND"
    val isLocked = isShow || isWrongShow || isFirstDrop || isNextDrop
    val isEditable = !isMatchFinished && !isPlayerOut && isCurrentRound && isCurrentRoundUnlocked && !isLocked

    val textColor = when {
        isShow -> AppColors.GreenAccent
        isWrongShow -> AppColors.RedAccent
        isFirstDrop -> AppColors.GoldPrimary
        isNextDrop -> AppColors.OrangeAccent
        !isEditable -> AppColors.TextSubtle
        else -> Color.White
    }

    val bgAlpha = when {
        isEditable || isLocked -> 1f
        isPlayerOut -> 0.25f
        else -> 0.55f
    }

    val borderColor = when {
        isFirstDrop -> AppColors.GoldPrimary.copy(alpha = 0.7f)
        isNextDrop -> AppColors.OrangeAccent.copy(alpha = 0.75f)
        isCurrentRound -> AppColors.BlueAccent
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AppColors.DarkSlate.copy(alpha = bgAlpha))
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.5.dp, borderColor, RoundedCornerShape(6.dp))
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = isEditable,
            readOnly = !isEditable,
            singleLine = true,
            cursorBrush = SolidColor(AppColors.GoldPrimary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number
            ),
            textStyle = TextStyle(
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = if (isLocked) 15.sp else 13.sp,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}
