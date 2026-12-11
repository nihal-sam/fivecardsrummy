package com.example.fivecardsrummy.ai

enum class NihalActionType {
    NONE,
    CREATE_GAME,
    ASK_TARGET_SCORE,
    ASK_CONFIRM_CREATE_GAME,
    ADD_PLAYERS,
    MARK_SHOW,
    MARK_WRONG_SHOW,
    MARK_FIRST_DROP,
    MARK_NEXT_DROP,
    SET_SCORE,
    SET_MULTIPLE_SCORES,
    RENAME_PLAYER,
    REMOVE_PLAYER,
    READ_SCOREBOARD,
    RESOLVE_OUT_WARNING,
    UNDO,
    OPEN_SCOREBOARD,
    SWITCH_TAB,
    NAVIGATE_SETTINGS,
    NAVIGATE_MOST_WINS,
    NAVIGATE_COLOR_PALETTE,
    NAVIGATE_WINNER_AUDIO,
    NAVIGATE_LOBBY,
    UPDATE_WRONG_SHOW_POINTS,
    UPDATE_DROP_POINTS,
    FINISH_MATCH
}

data class PendingGameDraft(
    val gameName: String = "5 CARDS",
    val targetScore: Int? = null,
    val playerCount: Int? = null,
    val playerNames: List<String> = emptyList(),
    val awaitingConfirmation: Boolean = false
)

data class NihalParsedCommand(
    val reply: String,
    val action: NihalActionType = NihalActionType.NONE,
    val gameName: String? = null,
    val targetScore: Int? = null,
    val playerCount: Int? = null,
    val playerName: String? = null,
    val newPlayerName: String? = null,
    val playerNames: List<String> = emptyList(),
    val scoreValue: Int? = null,
    val playerScores: List<Pair<String, Int>> = emptyList(),
    val confirmOut: Boolean? = null,
    val firstDropPoints: Int? = null,
    val nextDropPoints: Int? = null,
    val shouldAutoListenAfterSpeak: Boolean = false,
    val nextDraft: PendingGameDraft? = null,
    val clearDraft: Boolean = false,
    val handledLocally: Boolean = true
)

data class WakeParseResult(
    val wakeDetected: Boolean,
    val remainderCommand: String
)

/**
 * Option A Local Fast-Path Parser.
 * Executes clear in-app commands, slot-filling (missing elimination score), confirmations,
 * and wake-word stripping instantaneously at 0 Gemini tokens.
 * Returns null for open-ended questions or complex natural phrasing so Gemini AI Logic handles them.
 */
object NihalLocalFastParser {

    private val NIHAL_NAME_VARIANTS = "(?:nihal|nehal|nihaal|nihall|niall|nihar|nyhal)"

    private val WAKE_REGEX = Regex(
        pattern = "^(?:(?:ok|okay)\\s+)?(?:hey|hi|hai|hay|high)\\s*,?\\s*$NIHAL_NAME_VARIANTS[\\s,!.?:;-]*",
        option = RegexOption.IGNORE_CASE
    )

    private val MID_WAKE_REGEX = Regex(
        pattern = "\\b(?:hey|hi|hai|hay|high)\\s*,?\\s*$NIHAL_NAME_VARIANTS\\b[\\s,!.?:;-]*",
        option = RegexOption.IGNORE_CASE
    )

    private val PURE_WAKE_PHRASES = setOf(
        "hey nihal", "hi nihal", "hai nihal", "hay nihal", "high nihal",
        "hey nehal", "hi nehal", "hai nehal",
        "hey nihaal", "hi nihaal",
        "hey nihall", "hi nihall",
        "hey niall", "hi niall",
        "hey nihar", "hi nihar",
        "hey nyhal", "hi nyhal"
    )

    private val STOP_PHRASE_REGEX = Regex(
        pattern = "(?:\\b(?:ok|okay)?\\s*stop\\s*,?\\s*$NIHAL_NAME_VARIANTS\\b|\\b(?:ok|okay)?\\s*$NIHAL_NAME_VARIANTS\\s*,?\\s*stop\\b|\\b(?:stop\\s+listening|cancel\\s+$NIHAL_NAME_VARIANTS|bye\\s+$NIHAL_NAME_VARIANTS|sleep\\s+$NIHAL_NAME_VARIANTS)\\b)",
        option = RegexOption.IGNORE_CASE
    )

    private val END_SESSION_DECLINES = setOf(
        "no", "nope", "nothing", "no nothing", "nothing else", "no thanks", "no thank you",
        "thats all", "that's all", "im good", "i'm good", "all good", "done", "no more",
        "nah", "not now", "leave it"
    )

    private val YES_WORDS = setOf(
        "yes", "yeah", "yep", "yup", "confirm", "confirmed", "ok", "okay", "sure",
        "go ahead", "do it", "create", "create it", "start", "start it", "proceed", "ha", "haan"
    )

    private val NO_WORDS = setOf(
        "no", "nope", "cancel", "stop", "never mind", "nevermind", "abort", "dont", "don't"
    )

    private val NUMBER_WORDS = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
        "hundred" to 100, "two hundred" to 200, "three hundred" to 300,
        "five hundred" to 500
    )

    fun isStopUtterance(rawSpeech: String): Boolean {
        val cleaned = rawSpeech.trim()
        if (cleaned.isEmpty()) return false
        return STOP_PHRASE_REGEX.containsMatchIn(cleaned)
    }

    fun isEndOfSessionDecline(rawSpeech: String, hasPendingDraft: Boolean): Boolean {
        if (hasPendingDraft) return false
        val cleaned = rawSpeech.trim().lowercase()
            .replace(Regex("[^a-z' ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return false
        return cleaned in END_SESSION_DECLINES
    }

    fun parseWakeUtterance(rawSpeech: String): WakeParseResult {
        val cleaned = rawSpeech.trim()
        if (cleaned.isEmpty()) return WakeParseResult(false, "")
        val normalized = cleaned.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized in PURE_WAKE_PHRASES) {
            return WakeParseResult(wakeDetected = true, remainderCommand = "")
        }

        val wakeMatch = WAKE_REGEX.find(cleaned)
        if (wakeMatch != null) {
            val remainder = cleaned.substring(wakeMatch.range.last + 1).trim()
            return WakeParseResult(wakeDetected = true, remainderCommand = remainder)
        }

        // Also detect "hey nihal" / "hi nihal" appearing mid-sentence
        val midMatch = MID_WAKE_REGEX.find(cleaned)
        if (midMatch != null) {
            val remainder = cleaned.substring(midMatch.range.last + 1).trim()
            return WakeParseResult(wakeDetected = true, remainderCommand = remainder)
        }

        return WakeParseResult(wakeDetected = false, remainderCommand = cleaned)
    }

    fun stripLeadingWakeWord(input: String): String {
        val trimmed = input.trim()
        val match = WAKE_REGEX.find(trimmed) ?: return trimmed
        val rest = trimmed.substring(match.range.last + 1).trim()
        return rest.ifEmpty { trimmed }
    }

    /**
     * Attempts to parse direct commands and ongoing multi-turn game-setup drafts locally.
     * Returns null when the input should be routed to Gemini (Firebase AI Logic).
     */
    fun tryParseLocally(
        rawInput: String,
        screenContext: NihalScreenContext,
        pendingDraft: PendingGameDraft?
    ): NihalParsedCommand? {
        val cleaned = stripLeadingWakeWord(rawInput).trim()
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase().replace(Regex("\\s+"), " ").trim()

        // 1. Handle ongoing multi-turn draft (waiting for elimination score OR confirmation)
        if (pendingDraft != null) {
            if (isNegative(lower)) {
                return NihalParsedCommand(
                    reply = "No problem, cancelled that game setup. Let me know whenever you're ready!",
                    action = NihalActionType.NONE,
                    clearDraft = true
                )
            }

            if (pendingDraft.awaitingConfirmation) {
                if (isAffirmative(lower)) {
                    val score = pendingDraft.targetScore ?: 100
                    val playerPart = pendingDraft.playerCount?.let { " and opening Add Players for $it players" } ?: ""
                    return NihalParsedCommand(
                        reply = "Creating your ${pendingDraft.gameName} match with elimination score $score$playerPart!",
                        action = NihalActionType.CREATE_GAME,
                        gameName = pendingDraft.gameName,
                        targetScore = score,
                        playerCount = pendingDraft.playerCount,
                        playerNames = pendingDraft.playerNames,
                        clearDraft = true
                    )
                }
                // User might adjust the target score right at confirmation (e.g., "make it 250")
                val revisedScore = extractStandaloneTargetScore(lower)
                if (revisedScore != null) {
                    val updated = pendingDraft.copy(targetScore = revisedScore, awaitingConfirmation = true)
                    return buildConfirmPrompt(updated)
                }
            } else if (pendingDraft.targetScore == null) {
                // Waiting for elimination score
                val score = extractTargetScore(lower) ?: extractStandaloneTargetScore(lower)
                if (score != null && score in 1..100000) {
                    val maybePlayers = extractPlayerCount(lower) ?: pendingDraft.playerCount
                    val updated = pendingDraft.copy(
                        targetScore = score,
                        playerCount = maybePlayers,
                        awaitingConfirmation = true
                    )
                    return buildConfirmPrompt(updated)
                }
            }
        }

        // 2. Pure greeting wake-up
        if (lower in PURE_WAKE_PHRASES || lower == "hi" || lower == "hello" || lower == "hey") {
            return NihalParsedCommand(
                reply = "Hi! I'm Nihal. What can I help you with?",
                action = NihalActionType.NONE,
                shouldAutoListenAfterSpeak = true
            )
        }

        // 3. Create new game command (works from Lobby or anywhere!)
        if (isCreateGameIntent(lower)) {
            val gameName = detectGameName(lower) ?: screenContext.activeLobbyTab
            val targetScore = extractTargetScore(lower)
            val playerCount = extractPlayerCount(lower)
            val draft = PendingGameDraft(
                gameName = gameName,
                targetScore = targetScore,
                playerCount = playerCount,
                awaitingConfirmation = targetScore != null
            )
            return if (targetScore == null) {
                val playersNote = if (playerCount != null) " with $playerCount players" else ""
                NihalParsedCommand(
                    reply = "Sure! What elimination score would you like for your $gameName match$playersNote? For example, 100 or 200.",
                    action = NihalActionType.ASK_TARGET_SCORE,
                    gameName = gameName,
                    playerCount = playerCount,
                    shouldAutoListenAfterSpeak = true,
                    nextDraft = draft
                )
            } else {
                buildConfirmPrompt(draft)
            }
        }

        // 4. Live Match Commands (instant, 0 tokens!)
        val activeMatch = screenContext.activeMatch
        if (activeMatch != null) {
            // Undo
            if (Regex("^undo(\\s+(last\\s+)?(round|show|wrong\\s+show|drop|action))?$").matches(lower)) {
                return NihalParsedCommand(
                    reply = "Undoing the last action.",
                    action = NihalActionType.UNDO
                )
            }

            // Open Scoreboard
            if (Regex("^(open|show)\\s+(the\\s+)?scoreboard$").matches(lower)) {
                return NihalParsedCommand(
                    reply = "Opening the live scoreboard.",
                    action = NihalActionType.OPEN_SCOREBOARD
                )
            }

            // Wrong Show (check BEFORE Show!)
            extractPlayerForAction(
                lower,
                listOf(
                    Regex("(?:put|mark|give|set|add|do)?\\s*(?:a\\s+)?wrong\\s+show\\s+(?:for|to|on)\\s+([a-z0-9 ]{1,30})"),
                    Regex("wrong\\s+show\\s+([a-z0-9 ]{1,30})"),
                    Regex("([a-z0-9 ]{1,30})\\s+(?:made|got|did|had)?\\s*(?:a\\s+)?wrong\\s+show")
                )
            )?.let { spoken ->
                return NihalParsedCommand(
                    reply = "Marking Wrong Show for $spoken.",
                    action = NihalActionType.MARK_WRONG_SHOW,
                    playerName = spoken
                )
            }

            // First Drop (Rummy)
            extractPlayerForAction(
                lower,
                listOf(
                    Regex("(?:put|mark|give|set|take)?\\s*(?:a\\s+)?(?:first|1st)\\s+drop\\s+(?:for|to|on)\\s+([a-z0-9 ]{1,30})"),
                    Regex("(?:first|1st)\\s+drop\\s+([a-z0-9 ]{1,30})"),
                    Regex("([a-z0-9 ]{1,30})\\s+(?:took|takes|wants|did)?\\s*(?:a\\s+)?(?:first|1st)\\s+drop")
                )
            )?.let { spoken ->
                return NihalParsedCommand(
                    reply = "Marking First Drop for $spoken.",
                    action = NihalActionType.MARK_FIRST_DROP,
                    playerName = spoken
                )
            }

            // Next / Second / Middle Drop (Rummy)
            extractPlayerForAction(
                lower,
                listOf(
                    Regex("(?:put|mark|give|set|take)?\\s*(?:a\\s+)?(?:next|second|2nd|middle)\\s+drop\\s+(?:for|to|on)\\s+([a-z0-9 ]{1,30})"),
                    Regex("(?:next|second|2nd|middle)\\s+drop\\s+([a-z0-9 ]{1,30})"),
                    Regex("([a-z0-9 ]{1,30})\\s+(?:took|takes|wants|did)?\\s*(?:a\\s+)?(?:next|second|2nd|middle)\\s+drop")
                )
            )?.let { spoken ->
                return NihalParsedCommand(
                    reply = "Marking Next Drop for $spoken.",
                    action = NihalActionType.MARK_NEXT_DROP,
                    playerName = spoken
                )
            }

            // Show (only if NOT asking a question like "how does show work")
            if (!lower.startsWith("how") && !lower.startsWith("what") && !lower.startsWith("why")) {
                extractPlayerForAction(
                    lower,
                    listOf(
                        Regex("(?:put|mark|give|set|do)?\\s*(?:a\\s+)?show\\s+(?:for|to|by)\\s+([a-z0-9 ]{1,30})"),
                        Regex("([a-z0-9 ]{1,30})\\s+(?:made|got|did|called)?\\s*(?:a\\s+)?show$")
                    )
                )?.let { spoken ->
                    if (spoken != "me" && spoken != "scoreboard" && spoken != "wrong") {
                        return NihalParsedCommand(
                            reply = "Marking Show for $spoken.",
                            action = NihalActionType.MARK_SHOW,
                            playerName = spoken
                        )
                    }
                }
            }

            // Enter multiple or single player scores (e.g. "put 25 for Rahul and 30 for Amit", "Rahul 25, Amit 30")
            extractMultipleScores(lower)?.let { entries ->
                return if (entries.size == 1) {
                    val (player, pts) = entries.first()
                    NihalParsedCommand(
                        reply = "Entering $pts points for $player.",
                        action = NihalActionType.SET_SCORE,
                        playerName = player,
                        scoreValue = pts
                    )
                } else {
                    NihalParsedCommand(
                        reply = "Entering scores for ${entries.joinToString(", ") { "${it.first} (${it.second})" }}.",
                        action = NihalActionType.SET_MULTIPLE_SCORES,
                        playerScores = entries
                    )
                }
            }

            // Rename player (e.g. "rename Rahul to Rohit")
            Regex("^(?:rename|change)\\s+(?:player\\s+)?([a-z0-9 ]{1,30})\\s+(?:to|as)\\s+([a-z0-9 ]{1,30})$")
                .find(lower)?.let { m ->
                    val oldName = cleanSpokenName(m.groupValues[1])
                    val newName = cleanSpokenName(m.groupValues[2])
                    if (oldName.isNotEmpty() && newName.isNotEmpty()) {
                        return NihalParsedCommand(
                            reply = "Renaming $oldName to $newName.",
                            action = NihalActionType.RENAME_PLAYER,
                            playerName = oldName,
                            newPlayerName = newName
                        )
                    }
                }

            // Remove player (e.g. "remove Rahul", "delete player Rahul")
            Regex("^(?:remove|delete)\\s+(?:player\\s+)?([a-z0-9 ]{1,30})$")
                .find(lower)?.let { m ->
                    val target = cleanSpokenName(m.groupValues[1])
                    if (target.isNotEmpty() && target != "round" && target != "score") {
                        return NihalParsedCommand(
                            reply = "Removing $target from the point table.",
                            action = NihalActionType.REMOVE_PLAYER,
                            playerName = target
                        )
                    }
                }

            // Read / announce scoreboard
            if (Regex("^(?:read|announce|tell\\s+me|speak)\\s+(?:the\\s+)?(?:scoreboard|scores|all\\s+scores|points)$").matches(lower)) {
                return NihalParsedCommand(
                    reply = "Reading the scoreboard.",
                    action = NihalActionType.READ_SCOREBOARD
                )
            }

            // Out warning resolution ("confirm out", "yes out him", "re-enter", "keep playing")
            if (Regex("^(?:yes\\s+)?(?:out\\s+(?:him|her|player)|confirm\\s+out)$").matches(lower)) {
                return NihalParsedCommand(
                    reply = "Confirming player out.",
                    action = NihalActionType.RESOLVE_OUT_WARNING,
                    confirmOut = true
                )
            }
            if (Regex("^(?:no\\s+)?(?:re-?enter(?:\\s+player)?|keep\\s+playing)$").matches(lower)) {
                return NihalParsedCommand(
                    reply = "Re-entering the player.",
                    action = NihalActionType.RESOLVE_OUT_WARNING,
                    confirmOut = false
                )
            }

            // Finish match
            if (Regex("^(?:finish|end|complete)\\s+(?:the\\s+|this\\s+)?(?:match|game)$").matches(lower)) {
                return NihalParsedCommand(
                    reply = "Finishing this match.",
                    action = NihalActionType.FINISH_MATCH
                )
            }

            // Add players by count ("add 5 players") or names ("add Rahul, Amit and Priya")
            if (Regex("^(?:add|join)\\s+(?:up\\s*to\\s+)?(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen)\\s+players?$").matches(lower)) {
                val count = extractPlayerCount(lower)
                if (count != null) {
                    return NihalParsedCommand(
                        reply = "Opening Add Players for $count players.",
                        action = NihalActionType.ADD_PLAYERS,
                        playerCount = count
                    )
                }
            }
            Regex("^(?:add|join)(?:\\s+players?)?\\s+(.+)$").find(cleaned)?.let { m ->
                val rawList = m.groupValues[1]
                    .split(Regex("\\s*(?:,|\\band\\b)\\s*", RegexOption.IGNORE_CASE))
                    .map { cleanSpokenName(it) }
                    .filter { it.isNotEmpty() && !it.equals("players", ignoreCase = true) && !it.equals("player", ignoreCase = true) }
                if (rawList.isNotEmpty() && rawList.none { it.all(Char::isDigit) }) {
                    return NihalParsedCommand(
                        reply = "Adding ${rawList.joinToString(", ")} to the point table.",
                        action = NihalActionType.ADD_PLAYERS,
                        playerNames = rawList
                    )
                }
            }
        }

        // 5. Simple direct navigation commands
        if (Regex("^(?:open|go\\s+to|switch\\s+to)\\s+(?:the\\s+)?rummy(?:\\s+room|\\s+tab)?$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Switching to the Rummy room.",
                action = NihalActionType.SWITCH_TAB,
                gameName = "RUMMY"
            )
        }
        if (Regex("^(?:open|go\\s+to|switch\\s+to)\\s+(?:the\\s+)?(?:5|five)\\s*cards?(?:\\s+room|\\s+tab)?$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Switching to the 5 Cards room.",
                action = NihalActionType.SWITCH_TAB,
                gameName = "5 CARDS"
            )
        }
        if (Regex("^(?:open|go\\s+to)\\s+settings$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Opening Settings.",
                action = NihalActionType.NAVIGATE_SETTINGS
            )
        }
        if (Regex("^(?:open|show|go\\s+to)\\s+(?:most\\s+wins|leaderboard|top\\s+5\\s+wins)$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Opening the Most Wins leaderboard.",
                action = NihalActionType.NAVIGATE_MOST_WINS
            )
        }
        if (Regex("^(?:open|go\\s+to)\\s+(?:color\\s+palette|themes?|colors?)$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Opening Color Palette.",
                action = NihalActionType.NAVIGATE_COLOR_PALETTE
            )
        }
        if (Regex("^(?:open|go\\s+to)\\s+(?:winner\\s+audio|victory\\s+song|music|audio)$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Opening Winner Audio.",
                action = NihalActionType.NAVIGATE_WINNER_AUDIO
            )
        }
        if (Regex("^(?:go\\s+)?back\\s+to\\s+(?:lobby|home)$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Taking you back to the Lobby.",
                action = NihalActionType.NAVIGATE_LOBBY
            )
        }

        // 6. Instant offline answers for live match standings & core app rules
        if (activeMatch != null) {
            if (Regex(".*\\b(?:who\\s+is\\s+(?:winning|leading)|who'?s\\s+(?:winning|leading)|leader|standings?|scores?)\\b.*").matches(lower)) {
                val activePlayers = activeMatch.players.filter { !it.isOut }
                if (activePlayers.isEmpty()) {
                    return NihalParsedCommand(
                        reply = "There are no active players in this ${activeMatch.gameName} match yet.",
                        action = NihalActionType.NONE
                    )
                }
                val leader = activePlayers.minByOrNull { it.totalScore }!!
                val closestToOut = activePlayers.maxByOrNull { it.totalScore }!!
                val summary = if (leader.index == closestToOut.index) {
                    "${leader.name} has ${leader.totalScore} of ${activeMatch.targetScore} points."
                } else {
                    "${leader.name} is leading with ${leader.totalScore} points, while ${closestToOut.name} is closest to out at ${closestToOut.totalScore} of ${activeMatch.targetScore}."
                }
                return NihalParsedCommand(reply = summary, action = NihalActionType.NONE)
            }

            if (Regex(".*\\b(?:closest\\s+to\\s+out|almost\\s+out|about\\s+to\\s+out|danger)\\b.*").matches(lower)) {
                val activePlayers = activeMatch.players.filter { !it.isOut }
                val closest = activePlayers.maxByOrNull { it.totalScore }
                val reply = if (closest != null) {
                    "${closest.name} is closest to elimination with ${closest.totalScore} out of ${activeMatch.targetScore} points."
                } else {
                    "No active players are on the table right now."
                }
                return NihalParsedCommand(reply = reply, action = NihalActionType.NONE)
            }

            // Single player score / remaining points query ("what is Rahul's score", "how many points left for Rahul")
            val singleScoreQ = Regex("(?:what\\s+is|tell\\s+me|check)?\\s*([a-z0-9 ]{1,25})'?s?\\s+(?:total\\s+)?(?:score|points)$")
            val leftQ = Regex("(?:how\\s+many\\s+)?points?\\s+(?:left|remaining|to\\s+out)\\s+(?:for\\s+)?([a-z0-9 ]{1,25})")
            val spokenTarget = (singleScoreQ.find(lower) ?: leftQ.find(lower))
                ?.groupValues?.getOrNull(1)?.let { cleanSpokenName(it) }
            if (!spokenTarget.isNullOrEmpty()) {
                val idx = PlayerNameMatcher.findBestPlayerIndex(activeMatch.players, spokenTarget)
                val player = idx?.let { i -> activeMatch.players.firstOrNull { it.index == i } }
                if (player != null) {
                    val remaining = (activeMatch.targetScore - player.totalScore).coerceAtLeast(0)
                    val msg = if (player.isOut) {
                        "${player.name} is out with ${player.totalScore} of ${activeMatch.targetScore} points."
                    } else {
                        "${player.name} has ${player.totalScore} of ${activeMatch.targetScore} points, with $remaining points before elimination."
                    }
                    return NihalParsedCommand(reply = msg, action = NihalActionType.NONE)
                }
            }
        }

        if (Regex(".*\\b(?:rummy\\s+drops?|how\\s+(?:do|does)\\s+(?:rummy\\s+)?drops?\\s+work)\\b.*").matches(lower)) {
            return NihalParsedCommand(
                reply = "In Rummy, First Drop adds 20 points and Next Drop adds 40 points by default, both customizable in the match menu before someone calls Show.",
                action = NihalActionType.NONE
            )
        }

        if (Regex(".*\\b(?:wrong\\s+show\\s+(?:work|mean|points?|rule)|how\\s+(?:does|do)\\s+wrong\\s+show)\\b.*").matches(lower)) {
            return NihalParsedCommand(
                reply = "Wrong Show gives the player 50 penalty points by default and auto-fills 0 for all other active players in that round.",
                action = NihalActionType.NONE
            )
        }

        if (Regex("^(?:what\\s+can\\s+you\\s+do|help|commands)$").matches(lower)) {
            return NihalParsedCommand(
                reply = "Say Hey Nihal to create 5 Cards or Rummy matches, add players, mark Show, Wrong Show, or Drops, enter scores, undo, or ask who is leading.",
                action = NihalActionType.NONE,
                shouldAutoListenAfterSpeak = true
            )
        }

        // Everything else -> Gemini (Firebase AI Logic) handles naturally!
        return null
    }

    private fun buildConfirmPrompt(draft: PendingGameDraft): NihalParsedCommand {
        val score = draft.targetScore ?: 100
        val playerNote = draft.playerCount?.let { " with $it players" } ?: ""
        return NihalParsedCommand(
            reply = "Got it! Confirm creating a new ${draft.gameName} match with elimination score $score$playerNote? Say Yes or tap Confirm.",
            action = NihalActionType.ASK_CONFIRM_CREATE_GAME,
            gameName = draft.gameName,
            targetScore = score,
            playerCount = draft.playerCount,
            shouldAutoListenAfterSpeak = true,
            nextDraft = draft.copy(awaitingConfirmation = true)
        )
    }

    private fun isAffirmative(lower: String): Boolean {
        val clean = lower.replace(Regex("[^a-z ]"), "").trim()
        return clean in YES_WORDS || YES_WORDS.any { clean.startsWith("$it ") }
    }

    private fun isNegative(lower: String): Boolean {
        val clean = lower.replace(Regex("[^a-z' ]"), "").trim()
        return clean in NO_WORDS || NO_WORDS.any { clean.startsWith("$it ") }
    }

    private fun isCreateGameIntent(lower: String): Boolean {
        if (lower.startsWith("how") || lower.startsWith("what") || lower.startsWith("can you explain")) {
            return false
        }
        return Regex("\\b(?:create|start|new|make|begin|setup|set\\s+up)\\b.*\\b(?:game|match|room|5\\s*cards?|five\\s*cards?|rummy)\\b")
            .containsMatchIn(lower)
    }

    private fun detectGameName(lower: String): String? {
        return when {
            lower.contains("rummy") -> "RUMMY"
            lower.contains("5 card") || lower.contains("five card") || lower.contains("5card") -> "5 CARDS"
            else -> null
        }
    }

    private fun extractTargetScore(lower: String): Int? {
        val patterns = listOf(
            Regex("(?:elimination|target|out|max|point|points|score)\\s*(?:score|point|points|limit)?\\s*(?:will\\s+be|is|of|to|at|=|:)?\\s*(\\d{2,5})"),
            Regex("(\\d{2,5})\\s*(?:points?|pts?|elimination|target)"),
            Regex("(?:5\\s*cards?|five\\s*cards?|rummy)\\s+(?:at|for|with|of)?\\s*(\\d{2,5})\\b")
        )
        for (regex in patterns) {
            regex.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
                if (n in 1..100000) return n
            }
        }
        return null
    }

    private fun extractStandaloneTargetScore(lower: String): Int? {
        val digits = Regex("\\b(\\d{1,5})\\b").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (digits != null && digits in 1..100000) return digits
        for ((word, value) in NUMBER_WORDS) {
            if (lower.contains(word) && value >= 10) return value
        }
        return null
    }

    private fun extractPlayerCount(lower: String): Int? {
        val digitPattern = Regex("(?:add|with|up\\s*to|upto|for)?\\s*(\\d{1,2})\\s*players?")
        digitPattern.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { n ->
            if (n in 1..15) return n
        }
        val wordPattern = Regex("(?:add|with|up\\s*to|upto|for)?\\s*(one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen)\\s*players?")
        wordPattern.find(lower)?.groupValues?.getOrNull(1)?.let { w ->
            NUMBER_WORDS[w]?.let { if (it in 1..15) return it }
        }
        return null
    }

    private fun extractPlayerForAction(lower: String, patterns: List<Regex>): String? {
        for (regex in patterns) {
            val match = regex.find(lower)
            if (match != null) {
                val name = cleanSpokenName(match.groupValues[1])
                if (name.isNotEmpty()) return name
            }
        }
        return null
    }

    private fun extractMultipleScores(lower: String): List<Pair<String, Int>>? {
        if (lower.contains("wrong show") || lower.contains("target") || lower.contains("elimination") ||
            lower.contains("drop") || lower.contains("create") || lower.contains("new game")
        ) {
            return null
        }
        val stripped = lower
            .replace(Regex("^(?:put|enter|add|give|set|score|scores)\\s+"), "")
            .trim()
        val segments = stripped.split(Regex("\\s*(?:,|\\band\\b)\\s*"))
        val pairs = mutableListOf<Pair<String, Int>>()
        val p1 = Regex("^(?:put|enter|add|give|set)?\\s*(\\d{1,2})\\s*(?:points?|pts?)?\\s*(?:for|to)\\s+([a-z0-9 ]{1,30})$")
        val p2 = Regex("^(?:put|enter|add|give|set)?\\s*([a-z0-9 ]{1,30})\\s+(?:score|points?|got)?\\s*(\\d{1,2})\\s*(?:points?|pts?)?$")
        for (seg in segments) {
            val s = seg.trim()
            if (s.isEmpty()) continue
            val m1 = p1.find(s)
            if (m1 != null) {
                val pts = m1.groupValues[1].toIntOrNull()
                val name = cleanSpokenName(m1.groupValues[2])
                if (pts != null && name.isNotEmpty()) {
                    pairs += name to pts
                    continue
                }
            }
            val m2 = p2.find(s)
            if (m2 != null) {
                val name = cleanSpokenName(m2.groupValues[1])
                val pts = m2.groupValues[2].toIntOrNull()
                if (pts != null && name.isNotEmpty()) {
                    pairs += name to pts
                    continue
                }
            }
            return null
        }
        return pairs.takeIf { it.isNotEmpty() }
    }

    private fun cleanSpokenName(raw: String): String {
        return raw
            .replace(Regex("\\b(please|now|player|in this round|this round|right now)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[^a-zA-Z0-9 ]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
