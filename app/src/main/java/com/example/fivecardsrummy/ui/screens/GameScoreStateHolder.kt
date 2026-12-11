package com.example.fivecardsrummy.ui.screens

import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.model.GameMatch
import com.example.fivecardsrummy.model.MatchPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class GameScoreUiState(
    val match: GameMatch? = null,
    val maxPlayers: Int = 15,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val isRemoteMode: Boolean = false,
    val isRemoveMode: Boolean = false,
    val matchFinishedShown: Boolean = false,
    val showFinishedDialog: Boolean = false,
    val finishedWinnerName: String? = null,
    val finishedLowestScore: Int = 0,
    val playCelebration: Boolean = false,
    val outWarningPrompt: Pair<Int, Int>? = null, // playerIndex to roundIndex
    val averagePointsNotice: Int? = null,
    val snackbarMessage: Pair<String, Boolean>? = null // message to isError
) {
    val players: List<MatchPlayer> get() = match?.players ?: emptyList()
    val targetScore: Int get() = match?.targetScore ?: 100
    val wrongShowPoints: Int get() = match?.wrongShowPoints ?: 50
    val firstDropPoints: Int get() = match?.firstDropPoints ?: 20
    val nextDropPoints: Int get() = match?.nextDropPoints ?: 40
}

class GameScoreStateHolder(
    private val repository: MatchRepository,
    private val matchId: String,
    private val maxPlayers: Int,
    private val gameName: String,
    private val remoteRepository: FiveCardsRemoteRepository? = null,
    private val scope: CoroutineScope
) {
    private val warnedOutKeys = mutableSetOf<String>()
    val isRummy: Boolean = gameName.equals("RUMMY", ignoreCase = true)
    private val isRemoteMatch: Boolean =
        remoteRepository != null && (gameName == "5 CARDS" || isRummy)
    private val maxRoundScore: Int = if (isRummy) 80 else 50

    private val _uiState = MutableStateFlow(
        GameScoreUiState(
            maxPlayers = maxPlayers,
            isLoading = isRemoteMatch,
            isRemoteMode = isRemoteMatch
        )
    )
    val uiState: StateFlow<GameScoreUiState> = _uiState.asStateFlow()

    init {
        if (isRemoteMatch) {
            loadRemoteMatch()
        } else {
            val loaded = repository.getMatchById(matchId)
            if (loaded != null) {
                val normalizedMatch = normalizeLoadedMatch(loaded)
                _uiState.value = GameScoreUiState(
                    match = normalizedMatch,
                    maxPlayers = maxPlayers,
                    isRemoteMode = false
                )
                repository.saveMatch(normalizedMatch)
            } else {
                _uiState.value = GameScoreUiState(
                    maxPlayers = maxPlayers,
                    loadError = "Match not found."
                )
            }
        }
    }

    private fun MatchPlayer.scoreFor(match: GameMatch): Int =
        totalScore(
            wrongShowPoints = match.wrongShowPoints,
            firstDropPoints = match.firstDropPoints,
            nextDropPoints = match.nextDropPoints
        )

    fun retryLoad() {
        if (isRemoteMatch) {
            loadRemoteMatch()
        }
    }

    private fun loadRemoteMatch() {
        val apiRepo = remoteRepository ?: return
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        scope.launch {
            val result = apiRepo.getMatch(matchId, isRummy = isRummy)
            result.onSuccess { loaded ->
                val normalizedMatch = normalizeLoadedMatch(loaded)
                val alreadyFinished = normalizedMatch.isFinished
                _uiState.update {
                    it.copy(
                        match = normalizedMatch,
                        isLoading = false,
                        loadError = null,
                        matchFinishedShown = alreadyFinished
                    )
                }
                if (!alreadyFinished) {
                    checkAndTriggerAutoFinish()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = err.localizedMessage ?: "Failed to load match from server."
                    )
                }
            }
        }
    }

    private fun normalizeLoadedMatch(loaded: GameMatch): GameMatch {
        warnedOutKeys.clear()
        val normalizedPlayers = loaded.players.map { player ->
            val padded = ensureMultipleOf5(player.scores)
            val updated = player.copy(scores = padded)
            if (updated.scoreFor(loaded) >= loaded.targetScore) {
                padded.forEachIndexed { idx, value ->
                    if (!value.isNullOrBlank()) {
                        warnedOutKeys.add("${updated.name}_$idx")
                    }
                }
            }
            updated
        }
        return loaded.copy(players = normalizedPlayers)
    }

    fun getSelectedVictorySongIndex(): Int = repository.selectedVictorySong.value

    fun getActiveEditableColumn(): Int {
        val players = _uiState.value.players
        if (players.isEmpty()) return 0
        val maxRounds = players.maxOfOrNull { it.scores.size } ?: 5
        var lastShowCol = -1
        for (i in (maxRounds - 1) downTo 0) {
            val hasShow = players.any { p ->
                val txt = p.scores.getOrNull(i)?.trim()?.uppercase()
                txt == "S" || txt == "WS"
            }
            if (hasShow) {
                lastShowCol = i
                break
            }
        }
        return if (lastShowCol == -1) 0 else lastShowCol
    }

    fun getNextEmptyColumn(): Int {
        val players = _uiState.value.players
        if (players.isEmpty()) return 0
        val maxRounds = players.maxOfOrNull { it.scores.size } ?: 5
        var lastShowCol = -1
        for (i in (maxRounds - 1) downTo 0) {
            val hasShow = players.any { p ->
                val txt = p.scores.getOrNull(i)?.trim()?.uppercase()
                txt == "S" || txt == "WS"
            }
            if (hasShow) {
                lastShowCol = i
                break
            }
        }
        return if (lastShowCol == -1) 0 else lastShowCol + 1
    }

    fun getPendingDropCount(): Int {
        if (!isRummy) return 0
        val players = _uiState.value.players
        if (players.isEmpty()) return 0
        val nextCol = getNextEmptyColumn()
        return players.count { p ->
            val txt = p.scores.getOrNull(nextCol)?.trim()?.uppercase()
            txt == "FD" || txt == "ND"
        }
    }

    fun getEligiblePlayersForRoundAction(): List<Pair<Int, MatchPlayer>> {
        val match = _uiState.value.match ?: return emptyList()
        val nextCol = getNextEmptyColumn()
        return match.players.mapIndexedNotNull { idx, p ->
            val isActive = p.scoreFor(match) < match.targetScore
            val cellInNextCol = p.scores.getOrNull(nextCol)?.trim()?.uppercase()
            val alreadyDropped = cellInNextCol == "FD" || cellInNextCol == "ND"
            if (isActive && !alreadyDropped) idx to p else null
        }
    }

    fun isCurrentRoundUnlocked(currentRound: Int): Boolean {
        val players = _uiState.value.players
        return players.any { p ->
            val txt = p.scores.getOrNull(currentRound)?.trim()?.uppercase()
            txt == "S" || txt == "WS"
        }
    }

    fun processFirstDrop(playerIndex: Int) {
        if (!isRummy) return
        processDrop(playerIndex, token = "FD", label = "First Drop")
    }

    fun processNextDrop(playerIndex: Int) {
        if (!isRummy) return
        processDrop(playerIndex, token = "ND", label = "Next Drop")
    }

    private fun processDrop(playerIndex: Int, token: String, label: String) {
        val currentMatch = _uiState.value.match ?: return
        if (currentMatch.isFinished) {
            showMessage("Match is finished. Tap Undo to reopen.", isError = false)
            return
        }
        val nextCol = getNextEmptyColumn()
        if (isRemoteMatch && nextCol >= MAX_REMOTE_ROUNDS) {
            showMessage("Maximum $MAX_REMOTE_ROUNDS rounds reached for a match.", isError = true)
            return
        }
        val player = currentMatch.players.getOrNull(playerIndex) ?: return
        if (player.scoreFor(currentMatch) >= currentMatch.targetScore) return
        val existingCell = player.scores.getOrNull(nextCol)?.trim()?.uppercase()
        if (existingCell == "FD" || existingCell == "ND") return

        val updatedPlayers = currentMatch.players.mapIndexed { idx, p ->
            val padded = ensureRoundExists(p.scores, nextCol).toMutableList()
            if (idx == playerIndex) {
                padded[nextCol] = token
            }
            p.copy(scores = padded)
        }
        val saved = saveUpdatedMatch(currentMatch.copy(players = updatedPlayers))
        val dropPts = if (token == "FD") saved.firstDropPoints else saved.nextDropPoints
        val targetPlayer = saved.players.getOrNull(playerIndex) ?: return
        if (targetPlayer.scoreFor(saved) >= saved.targetScore) {
            checkPlayerOutThreshold(playerIndex, nextCol, saved)
        } else {
            showMessage("${targetPlayer.name} took $label (+$dropPts pts)", isError = false)
            checkAndTriggerAutoFinish()
        }
    }

    fun processShow(playerIndex: Int) {
        val currentMatch = _uiState.value.match ?: return
        if (currentMatch.isFinished) {
            showMessage("Match is finished. Tap Undo to reopen.", isError = false)
            return
        }
        val nextCol = getNextEmptyColumn()
        if (isRemoteMatch && nextCol >= MAX_REMOTE_ROUNDS) {
            showMessage("Maximum $MAX_REMOTE_ROUNDS rounds reached for a match.", isError = true)
            return
        }
        val updatedPlayers = currentMatch.players.mapIndexed { idx, p ->
            val padded = ensureRoundExists(p.scores, nextCol).toMutableList()
            if (idx == playerIndex) {
                padded[nextCol] = "S"
            }
            p.copy(scores = padded)
        }
        saveUpdatedMatch(currentMatch.copy(players = updatedPlayers))
    }

    fun processWrongShow(playerIndex: Int) {
        val currentMatch = _uiState.value.match ?: return
        if (currentMatch.isFinished) {
            showMessage("Match is finished. Tap Undo to reopen.", isError = false)
            return
        }
        val nextCol = getNextEmptyColumn()
        if (isRemoteMatch && nextCol >= MAX_REMOTE_ROUNDS) {
            showMessage("Maximum $MAX_REMOTE_ROUNDS rounds reached for a match.", isError = true)
            return
        }
        val updatedPlayers = currentMatch.players.mapIndexed { idx, p ->
            val padded = ensureRoundExists(p.scores, nextCol).toMutableList()
            if (idx == playerIndex) {
                padded[nextCol] = "WS"
            } else if (p.scoreFor(currentMatch) < currentMatch.targetScore && padded[nextCol].isNullOrBlank()) {
                padded[nextCol] = "0"
            }
            p.copy(scores = padded)
        }
        val saved = saveUpdatedMatch(currentMatch.copy(players = updatedPlayers))
        val targetPlayer = saved.players.getOrNull(playerIndex) ?: return
        if (targetPlayer.scoreFor(saved) >= saved.targetScore) {
            checkPlayerOutThreshold(playerIndex, nextCol, saved)
        } else {
            checkAndTriggerAutoFinish()
        }
    }

    fun updatePlayerScore(playerIndex: Int, roundIndex: Int, rawInput: String) {
        val currentMatch = _uiState.value.match ?: return
        if (currentMatch.isFinished) return
        if (isRemoteMatch && roundIndex >= MAX_REMOTE_ROUNDS) return
        val formatted = formatScoreInput(rawInput) ?: return
        val updatedPlayers = currentMatch.players.mapIndexed { idx, p ->
            if (idx == playerIndex) {
                val mutable = ensureRoundExists(p.scores, roundIndex).toMutableList()
                mutable[roundIndex] = formatted.ifBlank { null }
                p.copy(scores = mutable)
            } else {
                p
            }
        }
        val saved = saveUpdatedMatch(currentMatch.copy(players = updatedPlayers))
        checkPlayerOutThreshold(playerIndex, roundIndex, saved)
    }

    private fun formatScoreInput(newValue: String): String? {
        if (newValue.isEmpty()) return ""
        val trimmed = newValue.trim().uppercase()
        if (trimmed == "S" || trimmed == "WS" || trimmed == "-") {
            return if (trimmed.length <= 2) trimmed else trimmed.take(2)
        }
        if (trimmed.length > 2) {
            val numeric = trimmed.toIntOrNull()
            return if (numeric != null && numeric > maxRoundScore) maxRoundScore.toString() else null
        }
        val parsed = trimmed.toIntOrNull() ?: return null
        if (parsed < 0) return null
        return if (parsed > maxRoundScore) maxRoundScore.toString() else trimmed
    }

    private fun checkPlayerOutThreshold(playerIndex: Int, roundIndex: Int, match: GameMatch) {
        val player = match.players.getOrNull(playerIndex) ?: return
        val key = "${player.name}_$roundIndex"
        if (player.scoreFor(match) >= match.targetScore) {
            if (!warnedOutKeys.contains(key)) {
                warnedOutKeys.add(key)
                _uiState.update { it.copy(outWarningPrompt = playerIndex to roundIndex) }
            }
        } else {
            warnedOutKeys.remove(key)
        }
    }

    fun rejectOutWarning(playerIndex: Int, roundIndex: Int) {
        val currentMatch = _uiState.value.match ?: return
        val player = currentMatch.players.getOrNull(playerIndex) ?: return
        warnedOutKeys.remove("${player.name}_$roundIndex")
        val wasWrongShow = player.scores.getOrNull(roundIndex)?.trim()?.uppercase() == "WS"
        val updatedPlayers = currentMatch.players.mapIndexed { idx, p ->
            val mutable = p.scores.toMutableList()
            if (idx == playerIndex) {
                if (roundIndex < mutable.size) {
                    mutable[roundIndex] = null
                }
                p.copy(scores = mutable)
            } else if (wasWrongShow && roundIndex < mutable.size && mutable[roundIndex]?.trim() == "0") {
                mutable[roundIndex] = null
                p.copy(scores = mutable)
            } else {
                p
            }
        }
        saveUpdatedMatch(currentMatch.copy(players = updatedPlayers))
        _uiState.update { it.copy(outWarningPrompt = null) }
    }

    fun confirmOutWarning() {
        _uiState.update { it.copy(outWarningPrompt = null) }
        checkAndTriggerAutoFinish()
    }

    fun addPlayers(newNames: List<String>) {
        val currentMatch = _uiState.value.match ?: return
        val currentRound = getActiveEditableColumn()
        val activePlayers = currentMatch.players.filter {
            it.scoreFor(currentMatch) < currentMatch.targetScore
        }
        val avgPoints = if (activePlayers.isNotEmpty()) {
            (activePlayers.sumOf { it.scoreFor(currentMatch) }.toFloat() / activePlayers.size).roundToInt()
        } else {
            0
        }

        val existingMaxRounds = currentMatch.players.maxOfOrNull { it.scores.size } ?: 5
        val updatedList = currentMatch.players.toMutableList()
        var addedCount = 0
        for (rawName in newNames) {
            val trimmed = rawName.trim().take(50)
            if (trimmed.isNotEmpty() && updatedList.size < maxPlayers) {
                val baseRounds = if (currentRound >= 5) ((currentRound / 5) + 1) * 5 else 5
                val rawRoundsCount = maxOf(baseRounds, existingMaxRounds)
                val roundsCount = if (isRemoteMatch) rawRoundsCount.coerceAtMost(MAX_REMOTE_ROUNDS) else rawRoundsCount
                val scores = MutableList<String?>(roundsCount) { null }
                if (avgPoints > 0 && currentRound < scores.size) {
                    scores[currentRound] = avgPoints.toString()
                }
                updatedList.add(MatchPlayer(name = trimmed, scores = scores))
                addedCount++
            }
        }

        if (addedCount > 0) {
            saveUpdatedMatch(currentMatch.copy(players = updatedList))
            val message = if (addedCount == 1) "Player added!" else "$addedCount players added!"
            _uiState.update {
                it.copy(
                    averagePointsNotice = if (avgPoints > 0) avgPoints else it.averagePointsNotice,
                    snackbarMessage = message to false
                )
            }
        }
    }

    fun renamePlayer(index: Int, newName: String) {
        val currentMatch = _uiState.value.match ?: return
        if (index !in currentMatch.players.indices) return
        val trimmed = newName.trim().take(50)
        if (trimmed.isEmpty()) return

        val oldPlayer = currentMatch.players[index]
        val oldName = oldPlayer.name
        if (oldName == trimmed) return

        val updatedWarnKeys = warnedOutKeys.map { key ->
            if (key.startsWith("${oldName}_")) {
                "${trimmed}_${key.removePrefix("${oldName}_")}"
            } else {
                key
            }
        }
        warnedOutKeys.clear()
        warnedOutKeys.addAll(updatedWarnKeys)

        val updatedPlayers = currentMatch.players.mapIndexed { idx, p ->
            if (idx == index) p.copy(name = trimmed) else p
        }
        val updatedWinner = if (currentMatch.winnerName.equals(oldName, ignoreCase = true)) {
            trimmed
        } else {
            currentMatch.winnerName
        }

        saveUpdatedMatch(
            updated = currentMatch.copy(
                players = updatedPlayers,
                winnerName = updatedWinner
            ),
            isFinishTransition = currentMatch.isFinished
        )
        _uiState.update {
            it.copy(
                finishedWinnerName = if (it.finishedWinnerName.equals(oldName, ignoreCase = true)) trimmed else it.finishedWinnerName,
                snackbarMessage = "Player updated!" to false
            )
        }
    }

    fun clearAveragePointsNotice() {
        _uiState.update { it.copy(averagePointsNotice = null) }
    }

    fun toggleRemoveMode() {
        _uiState.update { it.copy(isRemoveMode = !it.isRemoveMode) }
    }

    fun removePlayer(index: Int) {
        val currentMatch = _uiState.value.match ?: return
        if (index !in currentMatch.players.indices) return
        val updatedPlayers = currentMatch.players.toMutableList().apply { removeAt(index) }
        _uiState.update {
            it.copy(
                isRemoveMode = false,
                snackbarMessage = "Player removed!" to false
            )
        }
        saveUpdatedMatch(currentMatch.copy(players = updatedPlayers))
        checkAndTriggerAutoFinish()
    }

    fun updateWrongShowPoints(newPoints: Int) {
        val currentMatch = _uiState.value.match ?: return
        if (newPoints < 0) return
        saveUpdatedMatch(currentMatch.copy(wrongShowPoints = newPoints))
        _uiState.update {
            it.copy(snackbarMessage = "Wrong show point updated to $newPoints!" to false)
        }
        checkAndTriggerAutoFinish()
    }

    fun updateDropPoints(newFirstDrop: Int, newNextDrop: Int) {
        val currentMatch = _uiState.value.match ?: return
        if (newFirstDrop < 0 || newNextDrop < 0) return
        saveUpdatedMatch(
            currentMatch.copy(
                firstDropPoints = newFirstDrop,
                nextDropPoints = newNextDrop
            )
        )
        _uiState.update {
            it.copy(
                snackbarMessage = "Drop points updated: First Drop $newFirstDrop, Next Drop $newNextDrop!" to false
            )
        }
        checkAndTriggerAutoFinish()
    }

    fun undoLastShow() {
        val currentMatch = _uiState.value.match ?: return
        val players = currentMatch.players

        // If Rummy has pending drops in the upcoming unshown round, clear those first
        if (isRummy) {
            val nextCol = getNextEmptyColumn()
            val hasPendingDrops = players.any { p ->
                val txt = p.scores.getOrNull(nextCol)?.trim()?.uppercase()
                txt == "FD" || txt == "ND"
            }
            if (hasPendingDrops) {
                val updatedPlayers = players.map { p ->
                    val mutable = p.scores.toMutableList()
                    if (nextCol < mutable.size) {
                        mutable[nextCol] = null
                    }
                    warnedOutKeys.remove("${p.name}_$nextCol")
                    p.copy(scores = mutable)
                }
                _uiState.update {
                    it.copy(
                        matchFinishedShown = false,
                        showFinishedDialog = false,
                        playCelebration = false,
                        snackbarMessage = "Undo successful! Pending round drops cleared." to false
                    )
                }
                saveUpdatedMatch(
                    currentMatch.copy(
                        players = updatedPlayers,
                        isFinished = false,
                        winnerName = null
                    )
                )
                return
            }
        }

        val maxCols = players.maxOfOrNull { it.scores.size } ?: 0
        var lastShowCol = -1
        for (c in (maxCols - 1) downTo 0) {
            val hasShow = players.any { p ->
                val txt = p.scores.getOrNull(c)?.trim()?.uppercase()
                txt == "S" || txt == "WS"
            }
            if (hasShow) {
                lastShowCol = c
                break
            }
        }

        if (lastShowCol != -1) {
            val updatedPlayers = players.map { p ->
                val mutable = p.scores.toMutableList()
                if (lastShowCol < mutable.size) {
                    mutable[lastShowCol] = null
                }
                warnedOutKeys.remove("${p.name}_$lastShowCol")
                p.copy(scores = mutable)
            }
            _uiState.update {
                it.copy(
                    matchFinishedShown = false,
                    showFinishedDialog = false,
                    playCelebration = false,
                    snackbarMessage = "Undo successful! Round completely cleared." to false
                )
            }
            saveUpdatedMatch(
                currentMatch.copy(
                    players = updatedPlayers,
                    isFinished = false,
                    winnerName = null
                )
            )
        } else {
            val emptyMsg = if (isRummy) {
                "No Drop, Show, or Wrong Show to undo."
            } else {
                "No Show or Wrong Show to undo."
            }
            _uiState.update {
                it.copy(snackbarMessage = emptyMsg to true)
            }
        }
    }

    fun shouldAutoFinishOnStartOrUpdate(): Boolean {
        val state = _uiState.value
        val match = state.match ?: return false
        if (state.matchFinishedShown) return false
        val outCount = match.players.count { it.scoreFor(match) >= match.targetScore }
        return match.isFinished || (match.players.size > 1 && outCount >= match.players.size - 1)
    }

    fun checkAndTriggerAutoFinish() {
        if (shouldAutoFinishOnStartOrUpdate()) {
            finishMatch()
        }
    }

    fun finishMatch() {
        val state = _uiState.value
        if (state.matchFinishedShown) {
            showMessage("Match is already finished.", isError = false)
            return
        }
        val currentMatch = state.match ?: return

        var winner: MatchPlayer? = null
        var lowestScore = Int.MAX_VALUE
        for (p in currentMatch.players) {
            val total = p.scoreFor(currentMatch)
            if (total < currentMatch.targetScore && total < lowestScore) {
                lowestScore = total
                winner = p
            }
        }

        val finishedMatch = currentMatch.copy(
            isFinished = true,
            winnerName = winner?.name ?: "No Winner"
        )
        saveUpdatedMatch(finishedMatch, isFinishTransition = true)

        _uiState.update {
            it.copy(
                matchFinishedShown = true,
                showFinishedDialog = true,
                finishedWinnerName = winner?.name,
                finishedLowestScore = if (lowestScore == Int.MAX_VALUE) 0 else lowestScore,
                playCelebration = winner != null,
                isRemoveMode = false
            )
        }
    }

    fun dismissFinishedDialog() {
        _uiState.update {
            it.copy(showFinishedDialog = false, playCelebration = false)
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(snackbarMessage = message to isError) }
    }

    fun buildScoreboardSpeech(highestToLowest: Boolean): String? {
        val currentMatch = _uiState.value.match ?: return null
        if (currentMatch.players.isEmpty()) return null
        val sorted = if (highestToLowest) {
            currentMatch.players.sortedByDescending { it.scoreFor(currentMatch) }
        } else {
            currentMatch.players.sortedBy { it.scoreFor(currentMatch) }
        }
        val sb = StringBuilder("Current scoreboard. ")
        for (p in sorted) {
            val score = p.scoreFor(currentMatch)
            if (score >= currentMatch.targetScore) {
                sb.append("${p.name} is out with $score points. ")
            } else {
                sb.append("${p.name} has $score points. ")
            }
        }
        return sb.toString()
    }

    private fun saveUpdatedMatch(updated: GameMatch, isFinishTransition: Boolean = false): GameMatch {
        _uiState.update { it.copy(match = updated) }
        if (isRemoteMatch && remoteRepository != null) {
            remoteRepository.enqueueMatchSave(
                match = updated,
                isFinishTransition = isFinishTransition,
                onError = { friendlyError ->
                    _uiState.update {
                        it.copy(snackbarMessage = friendlyError to true)
                    }
                }
            )
        } else {
            repository.saveMatch(updated)
        }
        return updated
    }

    private fun ensureMultipleOf5(scores: List<String?>): List<String?> {
        val list = scores.toMutableList()
        val limit = if (isRemoteMatch) MAX_REMOTE_ROUNDS else Int.MAX_VALUE
        while ((list.isEmpty() || list.size % 5 != 0) && list.size < limit) {
            list.add(null)
        }
        return if (isRemoteMatch && list.size > MAX_REMOTE_ROUNDS) {
            list.take(MAX_REMOTE_ROUNDS)
        } else {
            list
        }
    }

    private fun ensureRoundExists(scores: List<String?>, roundIndex: Int): List<String?> {
        val list = scores.toMutableList()
        val limit = if (isRemoteMatch) MAX_REMOTE_ROUNDS else Int.MAX_VALUE
        val targetIndex = roundIndex.coerceAtMost(limit - 1)
        while (list.size <= targetIndex) {
            list.add(null)
        }
        return ensureMultipleOf5(list)
    }

    companion object {
        private const val MAX_REMOTE_ROUNDS = 100
    }
}
