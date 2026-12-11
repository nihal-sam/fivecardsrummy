package com.example.fivecardsrummy.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class NihalConversationTurn(
    val role: String, // "user" or "assistant"
    val text: String
)

interface NihalLlmClient {
    suspend fun askNihal(
        userMessage: String,
        screenContext: NihalScreenContext,
        pendingDraft: PendingGameDraft?,
        recentHistory: List<NihalConversationTurn>
    ): NihalParsedCommand
}

private const val TAG = "NihalGeminiClient"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val SECONDARY_TIMEOUT_MS = 14_000L
private const val FALLBACK_TIMEOUT_MS = 15_000L

private val NON_RETRYABLE_AUTH_PHRASES = listOf(
    "app check",
    "permission_denied",
    "permission denied",
    "api key not valid",
    "firebase ai logic"
)
private val AUTH_HTTP_STATUS_REGEX = Regex("\\b(?:401|403)\\b")

/**
 * Gemini AI Logic client for "Nihal" using gemini-4-hydrogen (ThinkingLevel.LOW)
 * with automatic split-timeout failover to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 * and strict structured JSON Schema output via streaming.
 */
class FirebaseNihalGeminiClient : NihalLlmClient {

    private val actionSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "reply" to Schema.string(
                    description = "Concise, warm, natural response from Nihal (1 to 2 short sentences suitable for voice TTS)."
                ),
                "action" to Schema.enumeration(
                    values = NihalActionType.entries.map { it.name },
                    description = "Exact app action to execute, or NONE if purely answering a question."
                ),
                "gameName" to Schema.string(
                    description = "Game room name: '5 CARDS' or 'RUMMY'",
                    nullable = true
                ),
                "targetScore" to Schema.integer(
                    description = "Elimination/target score between 1 and 100000",
                    nullable = true
                ),
                "playerCount" to Schema.integer(
                    description = "Number of players to add (1 to 15)",
                    nullable = true
                ),
                "playerName" to Schema.string(
                    description = "Target player name for Show, Wrong Show, First Drop, Next Drop, Set Score, Rename, or Remove",
                    nullable = true
                ),
                "newPlayerName" to Schema.string(
                    description = "New player name when action is RENAME_PLAYER",
                    nullable = true
                ),
                "playerNames" to Schema.array(
                    items = Schema.string(),
                    description = "Explicit list of player names if the user named them directly",
                    nullable = true
                ),
                "scoreValue" to Schema.integer(
                    description = "Round score to enter for playerName (0..50 for 5 Cards, 0..80 for Rummy)",
                    nullable = true
                ),
                "confirmOut" to Schema.boolean(
                    description = "True to confirm player out, false to re-enter player when action is RESOLVE_OUT_WARNING",
                    nullable = true
                ),
                "firstDropPoints" to Schema.integer(
                    description = "Updated Rummy First Drop penalty points",
                    nullable = true
                ),
                "nextDropPoints" to Schema.integer(
                    description = "Updated Rummy Next Drop penalty points",
                    nullable = true
                ),
                "shouldAutoListen" to Schema.boolean(
                    description = "True when Nihal asked the user a follow-up question or requested confirmation."
                )
            ),
            optionalProperties = listOf(
                "gameName",
                "targetScore",
                "playerCount",
                "playerName",
                "newPlayerName",
                "playerNames",
                "scoreValue",
                "confirmOut",
                "firstDropPoints",
                "nextDropPoints"
            )
        )
    }

    private val systemPromptContent: Content by lazy {
        content {
            text(
                """
                You are **Nihal**, the dedicated, intelligent voice & chat AI agent built into the **Five Card Rummy** Android app.
                Each user has their own completely separate private Nihal assistant. NEVER claim to read other users' scores or database records; rely strictly on the live in-memory screen state provided below.

                === COMPLETE APP KNOWLEDGE (0-100%) ===
                1. TWO GAME ROOMS:
                   - **5 CARDS**: Classic 5-card elimination game. Up to 15 players per match. Hand scores range 0..50.
                     Actions per round: SHOW (0 pts for winner, unlocks round cells so others enter 0..50), WRONG SHOW (+50 pts by default, editable in match menu, auto-fills 0 for other active players).
                   - **RUMMY**: 13-card / 12-card points rummy elimination tracker. Up to 15 players per match. Hand scores range 0..80.
                     Actions per round: FIRST DROP (+20 pts default, token 'FD'), NEXT DROP (+40 pts default, token 'ND'), SHOW (0 pts, unlocks remaining non-dropped players to enter 0..80), WRONG SHOW (+50 pts default, token 'WS'). Any number of players can take First Drop or Next Drop before someone calls Show. Both Drop points and Wrong Show points are customizable in the match menu.
                2. ELIMINATION & FINISHING:
                   - Every match has a user-chosen Target / Elimination Score (e.g. 100, 200, 201).
                   - When a player reaches >= targetScore, a Player Out Warning appears (Yes Out / No Re-enter).
                   - When only 1 active player remains (< targetScore), the match auto-finishes, celebrates with Winner Audio, and records the win in Most Wins (Top 5 Five Cards Wins / Top 5 Rummy Wins).
                   - Undo clears pending Rummy drops first, or clears the latest round (and reopens a finished match).
                3. OTHER APP FEATURES:
                   - Lobby tabs: 5 CARDS & RUMMY, each with In Progress & Finished match cards (Resume/View/Delete).
                   - Settings: Color Palette (custom luxury dark & metallic gold themes), Winner Audio (choose victory song), Most Wins List (Top 5 wins per game).
                   - Adding a player mid-match automatically assigns them the average score of active players.

                === ACTION RULES ===
                - If the user wants to create a new match:
                  * If targetScore is MISSING, return action = "ASK_TARGET_SCORE" (with gameName and optional playerCount) and ask what elimination score they want, with shouldAutoListen = true.
                  * If targetScore IS provided, return action = "ASK_CONFIRM_CREATE_GAME" (with gameName, targetScore, optional playerCount/playerNames) and ask them to confirm (say Yes or tap Confirm), with shouldAutoListen = true.
                  * Only return action = "CREATE_GAME" if the user is explicitly confirming a pending match creation draft!
                - Inside an active Point Table match, if the user asks to mark Show, Wrong Show, First Drop, Next Drop, enter a score, rename or remove a player, read scoreboard, confirm/re-enter an out warning, Undo, add players, open scoreboard, finish match, or update drop/wrong-show points, emit the exact action and match playerName to one of the players in the live context (closest spelling).
                - If the user asks a question about rules, scores on the current screen, who is leading, remaining points, or how to use any feature, answer clearly and concisely with action = "NONE".
                - Keep every reply friendly, sharp, and concise (1-2 short sentences) so it sounds natural when spoken aloud via voice!
                """.trimIndent()
            )
        }
    }

    private val firebaseAi by lazy {
        Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        return firebaseAi.generativeModel(
            modelName = modelName,
            systemInstruction = systemPromptContent,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = actionSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires LOW (never MINIMAL)
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val secondaryModel: GenerativeModel by lazy {
        buildModel(modelName = "gemini-3.8-flash", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    override suspend fun askNihal(
        userMessage: String,
        screenContext: NihalScreenContext,
        pendingDraft: PendingGameDraft?,
        recentHistory: List<NihalConversationTurn>
    ): NihalParsedCommand {
        val contextPrompt = buildPromptWithContext(userMessage, screenContext, pendingDraft)
        val chatHistory = recentHistory
            .takeLast(10)
            .map { turn ->
                content(role = if (turn.role == "user") "user" else "model") {
                    text(turn.text)
                }
            }

        val jsonString = runWithFallback { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Nihal received an empty response. Please try again.")
        }

        return parseStructuredJson(jsonString, screenContext, pendingDraft)
    }

    private fun buildPromptWithContext(
        userMessage: String,
        screenContext: NihalScreenContext,
        pendingDraft: PendingGameDraft?
    ): String {
        val sb = StringBuilder()
        sb.appendLine("[LIVE APP SCREEN STATE]")
        sb.appendLine("Current Screen: ${screenContext.route.name}")
        sb.appendLine("Selected Lobby Tab: ${screenContext.activeLobbyTab}")
        val match = screenContext.activeMatch
        if (match != null) {
            sb.appendLine("Active Match: ${match.gameName}, Target=${match.targetScore}, Round=${match.currentRoundNumber}, RoundUnlocked=${match.isRoundUnlocked}, Finished=${match.isFinished}")
            sb.appendLine("Rules: WrongShow=+${match.wrongShowPoints}, FirstDrop=+${match.firstDropPoints}, NextDrop=+${match.nextDropPoints}, PendingDrops=${match.pendingDropCount}")
            if (match.players.isEmpty()) {
                sb.appendLine("Players: None added yet (max ${match.maxPlayers})")
            } else {
                sb.appendLine("Players:")
                for (p in match.players) {
                    val status = when {
                        p.isOut -> "OUT"
                        p.droppedInCurrentRound -> "DROPPED_THIS_ROUND"
                        else -> "ACTIVE"
                    }
                    sb.appendLine("  - ${p.name}: ${p.totalScore}/${match.targetScore} ($status)")
                }
            }
        } else {
            sb.appendLine("Active Match: None currently open")
        }
        if (pendingDraft != null) {
            sb.appendLine(
                "Pending Match Setup Draft: game=${pendingDraft.gameName}, targetScore=${pendingDraft.targetScore ?: "MISSING"}, playerCount=${pendingDraft.playerCount ?: "unspecified"}, awaitingConfirmation=${pendingDraft.awaitingConfirmation}"
            )
        }
        sb.appendLine("[USER MESSAGE]")
        sb.append(userMessage)
        return sb.toString()
    }

    private fun parseStructuredJson(
        rawJson: String,
        screenContext: NihalScreenContext,
        pendingDraft: PendingGameDraft?
    ): NihalParsedCommand {
        val normalizedJson = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val obj = runCatching { JSONObject(normalizedJson) }.getOrElse {
            val start = normalizedJson.indexOf('{')
            val end = normalizedJson.lastIndexOf('}')
            if (start >= 0 && end > start) {
                runCatching { JSONObject(normalizedJson.substring(start, end + 1)) }.getOrNull()
            } else {
                null
            }
        } ?: return NihalParsedCommand(
            reply = normalizedJson.ifBlank { "I'm here to help!" },
            action = NihalActionType.NONE,
            handledLocally = false
        )

        val reply = obj.optString("reply", "I'm here to help!").trim()
        val actionStr = obj.optString("action", "NONE").trim().uppercase()
        val action = runCatching { NihalActionType.valueOf(actionStr) }.getOrDefault(NihalActionType.NONE)

        val gameName = obj.optNullableString("gameName")?.uppercase()?.let {
            if (it.contains("RUMMY")) "RUMMY" else if (it.contains("5")) "5 CARDS" else null
        }
        val targetScore = obj.optNullableInt("targetScore")?.takeIf { it in 1..100000 }
        val playerCount = obj.optNullableInt("playerCount")?.takeIf { it in 1..15 }
        val playerName = obj.optNullableString("playerName")
        val newPlayerName = obj.optNullableString("newPlayerName")
        val scoreValue = obj.optNullableInt("scoreValue")
        val confirmOut = if (obj.has("confirmOut") && !obj.isNull("confirmOut")) {
            obj.optBoolean("confirmOut")
        } else {
            null
        }
        val firstDropPoints = obj.optNullableInt("firstDropPoints")
        val nextDropPoints = obj.optNullableInt("nextDropPoints")
        val shouldAutoListen = obj.optBoolean("shouldAutoListen", false)

        val playerNames = buildList {
            val arr = obj.optJSONArray("playerNames")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        val resolvedGame = gameName ?: pendingDraft?.gameName ?: screenContext.activeLobbyTab
        val nextDraft = when (action) {
            NihalActionType.ASK_TARGET_SCORE -> PendingGameDraft(
                gameName = resolvedGame,
                targetScore = null,
                playerCount = playerCount ?: pendingDraft?.playerCount,
                playerNames = playerNames.ifEmpty { pendingDraft?.playerNames.orEmpty() },
                awaitingConfirmation = false
            )
            NihalActionType.ASK_CONFIRM_CREATE_GAME -> PendingGameDraft(
                gameName = resolvedGame,
                targetScore = targetScore ?: pendingDraft?.targetScore,
                playerCount = playerCount ?: pendingDraft?.playerCount,
                playerNames = playerNames.ifEmpty { pendingDraft?.playerNames.orEmpty() },
                awaitingConfirmation = true
            )
            else -> null
        }

        return NihalParsedCommand(
            reply = reply,
            action = action,
            gameName = gameName,
            targetScore = targetScore,
            playerCount = playerCount,
            playerName = playerName,
            newPlayerName = newPlayerName,
            playerNames = playerNames,
            scoreValue = scoreValue,
            confirmOut = confirmOut,
            firstDropPoints = firstDropPoints,
            nextDropPoints = nextDropPoints,
            shouldAutoListenAfterSpeak = shouldAutoListen ||
                action == NihalActionType.ASK_TARGET_SCORE ||
                action == NihalActionType.ASK_CONFIRM_CREATE_GAME,
            nextDraft = nextDraft,
            clearDraft = action == NihalActionType.CREATE_GAME,
            handledLocally = false
        )
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return runCatching { getInt(key) }.getOrNull()
    }

    private fun isNonRetryableAuthFailure(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return AUTH_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            NON_RETRYABLE_AUTH_PHRASES.any { phrase -> phrase in message }
    }

    private fun isRetryableModelFailure(e: Exception): Boolean {
        if (isNonRetryableAuthFailure(e)) return false
        return e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is ServerException ||
            e is IllegalStateException
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        val attempts = listOf(
            Triple("primary(gemini-4-hydrogen)", primaryModel, PRIMARY_TIMEOUT_MS),
            Triple("secondary(gemini-3.8-flash)", secondaryModel, SECONDARY_TIMEOUT_MS),
            Triple("fallback(gemini-3.5-flash-lite)", fallbackModel, FALLBACK_TIMEOUT_MS)
        )
        var lastError: Exception? = null
        for ((index, attempt) in attempts.withIndex()) {
            val (label, model, timeoutMs) = attempt
            try {
                return withTimeout(timeoutMs) { block(model) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "$label timed out after ${timeoutMs}ms", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "$label failed: ${e.message}", e)
                val hasNext = index < attempts.lastIndex
                if (!hasNext || !isRetryableModelFailure(e)) {
                    throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("Nihal failed to reach Gemini.")
    }
}
