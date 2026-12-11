package com.example.fivecardsrummy.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppScreenRoute {
    SPLASH,
    LOBBY,
    GAME_SCORE,
    SETTINGS,
    COLOR_PALETTE,
    WINNER_AUDIO,
    LEADERBOARD
}

data class LivePlayerSnapshot(
    val index: Int,
    val name: String,
    val totalScore: Int,
    val isOut: Boolean,
    val droppedInCurrentRound: Boolean = false
)

data class ActiveMatchSnapshot(
    val matchId: String,
    val gameName: String,
    val targetScore: Int,
    val wrongShowPoints: Int,
    val firstDropPoints: Int,
    val nextDropPoints: Int,
    val currentRoundNumber: Int,
    val isRoundUnlocked: Boolean,
    val isFinished: Boolean,
    val pendingDropCount: Int,
    val maxPlayers: Int,
    val players: List<LivePlayerSnapshot>
)

data class NihalScreenContext(
    val route: AppScreenRoute = AppScreenRoute.SPLASH,
    val activeLobbyTab: String = "5 CARDS",
    val activeMatch: ActiveMatchSnapshot? = null
)

data class ActionExecutionResult(
    val success: Boolean,
    val feedback: String,
    val actionTag: String? = null
)

interface NihalNavigationController {
    suspend fun createAndOpenMatch(
        gameName: String,
        targetScore: Int,
        prefillPlayerCount: Int? = null,
        initialPlayerNames: List<String> = emptyList()
    ): ActionExecutionResult

    fun switchLobbyTab(gameName: String): ActionExecutionResult
    fun navigateToLobby(): ActionExecutionResult
    fun navigateToSettings(): ActionExecutionResult
    fun navigateToMostWins(): ActionExecutionResult
    fun navigateToColorPalette(): ActionExecutionResult
    fun navigateToWinnerAudio(): ActionExecutionResult
}

interface NihalLiveGameController {
    fun openAddPlayers(prefillCount: Int? = null): ActionExecutionResult
    fun addNamedPlayers(names: List<String>): ActionExecutionResult
    fun markShow(playerName: String): ActionExecutionResult
    fun markWrongShow(playerName: String): ActionExecutionResult
    fun markFirstDrop(playerName: String): ActionExecutionResult
    fun markNextDrop(playerName: String): ActionExecutionResult
    fun setPlayerRoundScore(playerName: String, score: Int): ActionExecutionResult
    fun setPlayersRoundScores(entries: List<Pair<String, Int>>): ActionExecutionResult
    fun renamePlayer(oldName: String, newName: String): ActionExecutionResult
    fun removePlayer(playerName: String): ActionExecutionResult
    fun readScoreboard(): ActionExecutionResult
    fun resolveOutWarning(confirmOut: Boolean): ActionExecutionResult
    fun undoLastAction(): ActionExecutionResult
    fun openScoreboard(): ActionExecutionResult
    fun updateWrongShowPoints(points: Int): ActionExecutionResult
    fun updateDropPoints(firstDrop: Int, nextDrop: Int): ActionExecutionResult
    fun finishMatch(): ActionExecutionResult
}

/**
 * In-memory bridge connecting the Nihal AI agent to the currently active UI screen
 * and navigation graph. Strictly holds live screen state only—never queries DB score tables.
 */
class NihalAppBridge {
    private val _context = MutableStateFlow(NihalScreenContext())
    val context: StateFlow<NihalScreenContext> = _context.asStateFlow()

    private val _pendingAutoAddPlayers = MutableStateFlow<PendingAddPlayersTrigger?>(null)
    val pendingAutoAddPlayers: StateFlow<PendingAddPlayersTrigger?> = _pendingAutoAddPlayers.asStateFlow()

    @Volatile
    var navigationController: NihalNavigationController? = null

    @Volatile
    var liveGameController: NihalLiveGameController? = null

    fun updateRoute(route: AppScreenRoute) {
        _context.update { current ->
            current.copy(
                route = route,
                activeMatch = if (route == AppScreenRoute.GAME_SCORE) current.activeMatch else null
            )
        }
    }

    fun updateLobbyTab(gameName: String) {
        _context.update { it.copy(activeLobbyTab = gameName) }
    }

    fun updateActiveMatch(snapshot: ActiveMatchSnapshot?) {
        _context.update { current ->
            current.copy(
                route = if (snapshot != null) AppScreenRoute.GAME_SCORE else current.route,
                activeMatch = snapshot
            )
        }
    }

    fun requestAutoAddPlayers(matchId: String, count: Int?, names: List<String> = emptyList()) {
        if (count != null || names.isNotEmpty()) {
            _pendingAutoAddPlayers.value = PendingAddPlayersTrigger(
                matchId = matchId,
                playerCount = count?.coerceIn(1, 15),
                playerNames = names
            )
        }
    }

    fun consumeAutoAddPlayers(matchId: String): PendingAddPlayersTrigger? {
        val current = _pendingAutoAddPlayers.value
        if (current != null && current.matchId == matchId) {
            _pendingAutoAddPlayers.value = null
            return current
        }
        return null
    }
}

data class PendingAddPlayersTrigger(
    val matchId: String,
    val playerCount: Int? = null,
    val playerNames: List<String> = emptyList()
)

object PlayerNameMatcher {
    fun findBestPlayerIndex(players: List<LivePlayerSnapshot>, spokenName: String): Int? {
        val cleaned = spokenName
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty() || players.isEmpty()) return null

        // 1. Exact case-insensitive match
        players.firstOrNull { it.name.trim().lowercase() == cleaned }?.let { return it.index }

        // 2. Starts-with or contains match
        players.firstOrNull {
            val n = it.name.trim().lowercase()
            n.startsWith(cleaned) || cleaned.startsWith(n)
        }?.let { return it.index }

        players.firstOrNull {
            val n = it.name.trim().lowercase()
            n.contains(cleaned) || cleaned.contains(n)
        }?.let { return it.index }

        // 3. Edit-distance tolerance (handles slight STT phonetic drift like "Nihal" -> "Nehal")
        var bestIdx: Int? = null
        var bestDist = Int.MAX_VALUE
        for (p in players) {
            val target = p.name.trim().lowercase()
            val dist = levenshtein(cleaned, target)
            val maxAllowed = if (target.length <= 4) 1 else 2
            if (dist <= maxAllowed && dist < bestDist) {
                bestDist = dist
                bestIdx = p.index
            }
        }
        return bestIdx
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }
}
