package com.example.fivecardsrummy

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.fivecardsrummy.data.DeviceIdentityBridge
import com.example.fivecardsrummy.data.DeviceMetadata
import com.example.fivecardsrummy.data.FiveCardsApiService
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.model.ApiMatchResponse
import com.example.fivecardsrummy.model.ApiPlayerDto
import com.example.fivecardsrummy.model.LeaderboardEntryDto
import com.example.fivecardsrummy.ui.screens.GameScoreScreen
import com.example.fivecardsrummy.ui.theme.FiveCardRummyTheme
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class AutomatedGameplayCujTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var remoteRepo: FiveCardsRemoteRepository
    private lateinit var localRepo: MatchRepository
    private lateinit var backend: InMemorySupabaseBackend

    @Before
    fun setUp() {
        backend = InMemorySupabaseBackend()
        server = MockWebServer()
        server.dispatcher = backend
        server.start()

        val context = ApplicationProvider.getApplicationContext<Context>()
        localRepo = MatchRepository.getInstance(context)

        val baseUrl = server.url("/").toString()
        val api = FiveCardsApiService.create(
            baseUrl = baseUrl,
            anonKeyProvider = { "sb_publishable_auto_test_key" }
        )
        remoteRepo = FiveCardsRemoteRepository(
            identityBridge = object : DeviceIdentityBridge {
                override suspend fun resolveLocalDeviceId(): String = "auto-device-001"
                override fun collectMetadata(): DeviceMetadata = DeviceMetadata(
                    phoneName = "QA Test Phone",
                    brand = "Google",
                    manufacturer = "Google",
                    model = "Pixel 9",
                    deviceType = "phone",
                    osVersion = "15",
                    sdkInt = 35,
                    appVersion = "1.0.0",
                    appBuildNumber = 1
                )
                override fun persistCanonicalId(canonicalId: String) {}
            },
            api = api,
            supabaseUrlProvider = { baseUrl },
            supabaseAnonKeyProvider = { "sb_publishable_auto_test_key" },
            logSink = { _, _, _ -> }
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fiveCards_target200_5Players_wrongShowAndShowsUntilWinner_andApiSaves() {
        // Step 1: Create new 5 Cards match with target score = 200 via real API
        val created = runBlocking { remoteRepo.createMatch(targetScore = 200).getOrThrow() }
        assertEquals("5 CARDS", created.gameName)
        assertEquals(200, created.targetScore)

        var exitedToLobby = false
        composeRule.setContent {
            FiveCardRummyTheme {
                GameScoreScreen(
                    repository = localRepo,
                    matchId = created.id,
                    maxPlayers = 15,
                    gameName = "5 CARDS",
                    remoteRepository = remoteRepo,
                    onExitToLobby = { exitedToLobby = true }
                )
            }
        }

        // Wait for remote match load to finish and empty-state Add Players FAB to appear
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_player_empty_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Step 2: Add 5 players via the full-screen AddPlayersOverlay
        composeRule.onNodeWithTag("add_player_empty_fab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_count_input").performTextInput("5")
        composeRule.onNodeWithTag("continue_player_count_button").performClick()
        composeRule.waitForIdle()

        val players = listOf("Alice", "Bob", "Charlie", "David", "Eve")
        players.forEachIndexed { idx, name ->
            composeRule.onNodeWithTag("player_name_input_$idx").performScrollTo()
            composeRule.onNodeWithTag("player_name_input_$idx").performTextInput(name)
        }
        composeRule.onNodeWithTag("confirm_add_players_button").performClick()
        composeRule.waitForIdle()

        // Verify TARGET: 200 and all 5 players visible
        composeRule.onNodeWithText("TARGET: 200").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_player_name_0").assertIsDisplayed()

        // Round 1 (col 0): Alice SHOW -> Bob=45, Charlie=50, David=40, Eve=35
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 1, roundIdx = 0, value = "45")
        enterScore(playerIdx = 2, roundIdx = 0, value = "50")
        enterScore(playerIdx = 3, roundIdx = 0, value = "40")
        enterScore(playerIdx = 4, roundIdx = 0, value = "35")
        // Totals: Alice=0, Bob=45, Charlie=50, David=40, Eve=35

        // Round 2 (col 1): Charlie WRONG SHOW (+50 -> 100), everyone else gets 0
        triggerWrongShow(playerIndex = 2)
        // Totals: Alice=0, Bob=45, Charlie=100, David=40, Eve=35

        // Round 3 (col 2): Bob SHOW -> Alice=30, Charlie=50, David=50, Eve=50
        triggerShow(playerIndex = 1)
        enterScore(playerIdx = 0, roundIdx = 2, value = "30")
        enterScore(playerIdx = 2, roundIdx = 2, value = "50")
        enterScore(playerIdx = 3, roundIdx = 2, value = "50")
        enterScore(playerIdx = 4, roundIdx = 2, value = "50")
        // Totals: Alice=30, Bob=45, Charlie=150, David=90, Eve=85

        // Round 4 (col 3): Alice SHOW -> Charlie=50 (Total=200 -> OUT!), Bob=50, David=50, Eve=50
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 2, roundIdx = 3, value = "50")
        confirmPlayerOut()
        enterScore(playerIdx = 1, roundIdx = 3, value = "50")
        enterScore(playerIdx = 3, roundIdx = 3, value = "50")
        enterScore(playerIdx = 4, roundIdx = 3, value = "50")
        // Totals: Alice=30, Bob=95, Charlie=200 (OUT), David=140, Eve=135

        // Round 5 (col 4): Alice SHOW -> Bob=50, David=50, Eve=50
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 1, roundIdx = 4, value = "50")
        enterScore(playerIdx = 3, roundIdx = 4, value = "50")
        enterScore(playerIdx = 4, roundIdx = 4, value = "50")
        // Totals: Alice=30, Bob=145, Charlie=200 (OUT), David=190, Eve=185

        // Round 6 (col 5 — expands grid to 10 cols): Alice SHOW -> Bob=50, David=20 (OUT), Eve=25 (OUT)
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 1, roundIdx = 5, value = "50")
        enterScore(playerIdx = 3, roundIdx = 5, value = "20")
        confirmPlayerOut()
        enterScore(playerIdx = 4, roundIdx = 5, value = "25")
        confirmPlayerOut()
        // Totals: Alice=30, Bob=195, Charlie=200 (OUT), David=210 (OUT), Eve=210 (OUT)

        // Round 7 (col 6): Alice SHOW -> Bob=10 (Total=205 >= 200 -> OUT -> AUTO FINISH!)
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 1, roundIdx = 6, value = "10")
        confirmPlayerOut()

        // Verify Match Finished dialog displays ALICE as winner with Score: 30
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("MATCH FINISHED").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("ALICE").assertIsDisplayed()
        composeRule.onNodeWithText("Score: 30").assertIsDisplayed()

        // Tap Back to Lobby
        composeRule.onNodeWithTag("back_to_lobby_button").performClick()
        composeRule.waitForIdle()
        assertTrue("Should exit back to lobby", exitedToLobby)

        // Verify API backend persisted finished match, all 5 players, WS/S scores, and Most Wins
        val syncedMatches = runBlocking { remoteRepo.fetchMatches().getOrThrow() }
        assertEquals(1, syncedMatches.size)
        val savedMatch = syncedMatches.first()
        assertTrue("Match must be marked finished in API", savedMatch.isFinished)
        assertEquals("Alice", savedMatch.winnerName)
        assertEquals(5, savedMatch.players.size)
        assertEquals("WS", savedMatch.players[2].scores[1])
        assertEquals(30, savedMatch.players[0].totalScore(50))
        assertEquals(205, savedMatch.players[1].totalScore(50))
        assertEquals(200, savedMatch.players[2].totalScore(50))
        assertEquals(210, savedMatch.players[3].totalScore(50))
        assertEquals(210, savedMatch.players[4].totalScore(50))

        val leaderboard = runBlocking { remoteRepo.fetchLeaderboard(limit = 5).getOrThrow() }
        assertEquals(listOf("Alice" to 1), leaderboard)
    }

    @Test
    fun rummy_target200_5Players_dropsWrongShowAndShowsUntilWinner_andApiSaves() {
        // Step 1: Create new Rummy match with target score = 200 via real API
        val created = runBlocking { remoteRepo.createRummyMatch(targetScore = 200).getOrThrow() }
        assertEquals("RUMMY", created.gameName)
        assertEquals(200, created.targetScore)
        assertEquals(20, created.firstDropPoints)
        assertEquals(40, created.nextDropPoints)

        var exitedToLobby = false
        composeRule.setContent {
            FiveCardRummyTheme {
                GameScoreScreen(
                    repository = localRepo,
                    matchId = created.id,
                    maxPlayers = 15,
                    gameName = "RUMMY",
                    remoteRepository = remoteRepo,
                    onExitToLobby = { exitedToLobby = true }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_player_empty_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Step 2: Add 5 Rummy players
        composeRule.onNodeWithTag("add_player_empty_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_count_chip_5").performClick()
        composeRule.onNodeWithTag("continue_player_count_button").performClick()
        composeRule.waitForIdle()

        val players = listOf("Nihal", "Aarav", "Diya", "Rohan", "Meera")
        players.forEachIndexed { idx, name ->
            composeRule.onNodeWithTag("player_name_input_$idx").performScrollTo()
            composeRule.onNodeWithTag("player_name_input_$idx").performTextInput(name)
        }
        composeRule.onNodeWithTag("confirm_add_players_button").performClick()
        composeRule.waitForIdle()

        // Verify Rummy First Drop & Next Drop buttons are visible
        composeRule.onNodeWithTag("first_drop_button").assertIsDisplayed()
        composeRule.onNodeWithTag("next_drop_button").assertIsDisplayed()

        // Round 1 (col 0): Aarav First Drop (+20), Diya Next Drop (+40), Nihal SHOW, Rohan=80, Meera=75
        triggerFirstDrop(playerIndex = 1)
        triggerNextDrop(playerIndex = 2)
        composeRule.onNodeWithText("Round 1 • 2 dropped — tap SHOW to finish round").assertIsDisplayed()
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 3, roundIdx = 0, value = "80")
        enterScore(playerIdx = 4, roundIdx = 0, value = "75")
        // Totals: Nihal=0, Aarav=20, Diya=40, Rohan=80, Meera=75

        // Round 2 (col 1): Rohan WRONG SHOW (+50 -> 130), others get 0
        triggerWrongShow(playerIndex = 3)
        // Totals: Nihal=0, Aarav=20, Diya=40, Rohan=130, Meera=75

        // Round 3 (col 2): Aarav First Drop (+20 -> 40), Nihal SHOW, Rohan=75 (205 -> OUT), Diya=80 (120), Meera=75 (150)
        triggerFirstDrop(playerIndex = 1)
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 3, roundIdx = 2, value = "75")
        confirmPlayerOut()
        enterScore(playerIdx = 2, roundIdx = 2, value = "80")
        enterScore(playerIdx = 4, roundIdx = 2, value = "75")
        // Totals: Nihal=0, Aarav=40, Diya=120, Rohan=205 (OUT), Meera=150

        // Round 4 (col 3): Nihal SHOW -> Diya=80 (200 -> OUT), Meera=60 (210 -> OUT), Aarav=80 (120)
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 2, roundIdx = 3, value = "80")
        confirmPlayerOut()
        enterScore(playerIdx = 4, roundIdx = 3, value = "60")
        confirmPlayerOut()
        enterScore(playerIdx = 1, roundIdx = 3, value = "80")
        // Totals: Nihal=0, Aarav=120, Diya=200 (OUT), Rohan=205 (OUT), Meera=210 (OUT)

        // Round 5 (col 4): Nihal SHOW -> Aarav=80 (200 -> OUT -> AUTO FINISH!)
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 1, roundIdx = 4, value = "80")
        confirmPlayerOut()

        // Verify Match Finished dialog shows NIHAL with Score: 0
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("MATCH FINISHED").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("NIHAL").assertIsDisplayed()
        composeRule.onNodeWithText("Score: 0").assertIsDisplayed()

        composeRule.onNodeWithTag("back_to_lobby_button").performClick()
        composeRule.waitForIdle()
        assertTrue(exitedToLobby)

        // Verify API backend saved Rummy finished match, FD/ND/WS/S scores, and Top 5 Rummy Wins
        val rummyMatches = runBlocking { remoteRepo.fetchRummyMatches().getOrThrow() }
        assertEquals(1, rummyMatches.size)
        val saved = rummyMatches.first()
        assertTrue("Rummy match must be finished in API", saved.isFinished)
        assertEquals("Nihal", saved.winnerName)
        assertEquals("FD", saved.players[1].scores[0])
        assertEquals("ND", saved.players[2].scores[0])
        assertEquals("WS", saved.players[3].scores[1])
        assertEquals(0, saved.players[0].totalScore(50, 20, 40))
        assertEquals(200, saved.players[1].totalScore(50, 20, 40))
        assertEquals(200, saved.players[2].totalScore(50, 20, 40))
        assertEquals(205, saved.players[3].totalScore(50, 20, 40))
        assertEquals(210, saved.players[4].totalScore(50, 20, 40))

        val rummyLeaderboard = runBlocking { remoteRepo.fetchRummyLeaderboard(limit = 5).getOrThrow() }
        assertEquals(listOf("Nihal" to 1), rummyLeaderboard)
    }

    @Test
    fun regression_wrongShowRejectCleanup_negativeScoreBlocked_finishedMatchLocked() {
        val created = runBlocking { remoteRepo.createMatch(targetScore = 50).getOrThrow() }

        composeRule.setContent {
            FiveCardRummyTheme {
                GameScoreScreen(
                    repository = localRepo,
                    matchId = created.id,
                    maxPlayers = 15,
                    gameName = "5 CARDS",
                    remoteRepository = remoteRepo,
                    onExitToLobby = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_player_empty_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_player_empty_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_count_input").performTextInput("2")
        composeRule.onNodeWithTag("continue_player_count_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_name_input_0").performTextInput("Kiran")
        composeRule.onNodeWithTag("player_name_input_1").performTextInput("Riya")
        composeRule.onNodeWithTag("confirm_add_players_button").performClick()
        composeRule.waitForIdle()

        // 1. Wrong Show hits target 50 immediately -> tap "No (Re-enter)" -> must clear BOTH "WS" and Kiran's auto-filled "0"
        triggerWrongShow(playerIndex = 1)
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("No (Re-enter)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("No (Re-enter)").performClick()
        composeRule.waitForIdle()

        val afterReject = runBlocking { remoteRepo.getMatch(created.id, isRummy = false).getOrThrow() }
        assertEquals(null, afterReject.players[0].scores[0])
        assertEquals(null, afterReject.players[1].scores[0])

        // 2. Round 1 (col 0): Kiran SHOW -> try entering negative "-5" on Riya (must be rejected), then valid "50" -> OUT -> Kiran wins!
        triggerShow(playerIndex = 0)
        enterScore(playerIdx = 1, roundIdx = 0, value = "-5")
        val afterNegative = runBlocking { remoteRepo.getMatch(created.id, isRummy = false).getOrThrow() }
        assertEquals(0, afterNegative.players[1].totalScore(50))

        enterScore(playerIdx = 1, roundIdx = 0, value = "50")
        confirmPlayerOut()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("MATCH FINISHED").fetchSemanticsNodes().isNotEmpty()
        }

        // 3. Tap "VIEW MATCH DETAILS" -> tapping SHOW must NOT open PlayerSelectionDialog or mutate the finished match
        composeRule.onNodeWithTag("view_match_details_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("show_button").performClick()
        composeRule.waitForIdle()

        assertTrue(
            "Player selection dialog must not open on a finished match",
            composeRule.onAllNodesWithTag("select_player_0").fetchSemanticsNodes().isEmpty()
        )
        val afterBlockedShow = runBlocking { remoteRepo.getMatch(created.id, isRummy = false).getOrThrow() }
        assertTrue(afterBlockedShow.isFinished)
        assertEquals("Kiran", afterBlockedShow.winnerName)
        assertEquals(null, afterBlockedShow.players[0].scores[1])
    }

    private fun triggerShow(playerIndex: Int) {
        composeRule.onNodeWithTag("show_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("select_player_$playerIndex").performClick()
        composeRule.waitForIdle()
    }

    private fun triggerWrongShow(playerIndex: Int) {
        composeRule.onNodeWithTag("wrong_show_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("select_player_$playerIndex").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("YES").performClick()
        composeRule.waitForIdle()
    }

    private fun triggerFirstDrop(playerIndex: Int) {
        composeRule.onNodeWithTag("first_drop_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("select_player_$playerIndex").performClick()
        composeRule.waitForIdle()
    }

    private fun triggerNextDrop(playerIndex: Int) {
        composeRule.onNodeWithTag("next_drop_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("select_player_$playerIndex").performClick()
        composeRule.waitForIdle()
    }

    private fun enterScore(playerIdx: Int, roundIdx: Int, value: String) {
        composeRule.onNodeWithTag("score_cell_${playerIdx}_$roundIdx").performScrollTo()
        composeRule.onNodeWithTag("score_cell_${playerIdx}_$roundIdx").onChild().performTextInput(value)
        composeRule.waitForIdle()
    }

    private fun confirmPlayerOut() {
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Yes (Out)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Yes (Out)").performClick()
        composeRule.waitForIdle()
    }
}

/**
 * Stateful in-memory Supabase RPC simulator mirroring backend/supabase_schema.sql
 * so automated tests verify full client <-> API persistence for both 5 Cards and Rummy.
 */
private class InMemorySupabaseBackend : Dispatcher() {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    private val fiveCardMatches = ConcurrentHashMap<String, ApiMatchResponse>()
    private val rummyMatches = ConcurrentHashMap<String, ApiMatchResponse>()

    override fun dispatch(request: RecordedRequest): MockResponse {
        val path = request.path.orEmpty()
        val bodyText = request.body.readUtf8()
        val payload = runCatching { json.parseToJsonElement(bodyText).jsonObject }.getOrNull()
            ?: return MockResponse().setResponseCode(400).setBody("""{"message":"invalid json"}""")

        return when (path) {
            "/rest/v1/rpc/register_device" -> {
                val deviceId = payload["p_device_id"]?.jsonPrimitive?.content.orEmpty()
                MockResponse().setBody(
                    """{"device_id":"$deviceId","status":"registered","matched_by_phone":false,"registered_at_millis":${System.currentTimeMillis()}}"""
                )
            }
            "/rest/v1/rpc/create_five_card_match" -> {
                val id = UUID.randomUUID().toString()
                val match = ApiMatchResponse(
                    id = id,
                    deviceId = payload["p_device_id"]!!.jsonPrimitive.content,
                    gameName = "5 CARDS",
                    targetScore = payload["p_target_score"]!!.jsonPrimitive.int,
                    wrongShowPoints = payload["p_wrong_show_points"]?.jsonPrimitive?.int ?: 50,
                    dateMillis = payload["p_date_millis"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis(),
                    players = emptyList(),
                    isFinished = false,
                    winnerName = null
                )
                fiveCardMatches[id] = match
                MockResponse().setBody(json.encodeToString(match))
            }
            "/rest/v1/rpc/list_five_card_matches" -> {
                val deviceId = payload["p_device_id"]!!.jsonPrimitive.content
                val list = fiveCardMatches.values.filter { it.deviceId == deviceId }.sortedByDescending { it.dateMillis }
                MockResponse().setBody(json.encodeToString(list))
            }
            "/rest/v1/rpc/get_five_card_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val match = fiveCardMatches[id] ?: return MockResponse().setResponseCode(404)
                MockResponse().setBody(json.encodeToString(match))
            }
            "/rest/v1/rpc/update_five_card_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val existing = fiveCardMatches[id] ?: return MockResponse().setResponseCode(404)
                val updated = existing.copy(
                    targetScore = payload["p_target_score"]!!.jsonPrimitive.int,
                    wrongShowPoints = payload["p_wrong_show_points"]!!.jsonPrimitive.int,
                    players = parsePlayers(payload["p_players"]!!.jsonArray),
                    isFinished = payload["p_is_finished"]?.jsonPrimitive?.booleanOrNull ?: false,
                    winnerName = payload["p_winner_name"]?.jsonPrimitive?.content?.takeIf { it != "null" }
                )
                fiveCardMatches[id] = updated
                MockResponse().setBody(json.encodeToString(updated))
            }
            "/rest/v1/rpc/finish_five_card_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val existing = fiveCardMatches[id] ?: return MockResponse().setResponseCode(404)
                val finished = existing.copy(
                    wrongShowPoints = payload["p_wrong_show_points"]!!.jsonPrimitive.int,
                    players = parsePlayers(payload["p_players"]!!.jsonArray),
                    isFinished = true,
                    winnerName = payload["p_winner_name"]?.jsonPrimitive?.content?.takeIf { it != "null" } ?: "No Winner"
                )
                fiveCardMatches[id] = finished
                MockResponse().setBody(json.encodeToString(finished))
            }
            "/rest/v1/rpc/delete_five_card_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                fiveCardMatches.remove(id)
                MockResponse().setBody("""{"deleted":true,"match_id":"$id"}""")
            }
            "/rest/v1/rpc/get_five_card_leaderboard" -> {
                val deviceId = payload["p_device_id"]!!.jsonPrimitive.content
                val limit = payload["p_limit"]?.jsonPrimitive?.int ?: 5
                MockResponse().setBody(json.encodeToString(computeLeaderboard(fiveCardMatches.values, deviceId, limit)))
            }
            "/rest/v1/rpc/create_rummy_match" -> {
                val id = UUID.randomUUID().toString()
                val match = ApiMatchResponse(
                    id = id,
                    deviceId = payload["p_device_id"]!!.jsonPrimitive.content,
                    gameName = "RUMMY",
                    targetScore = payload["p_target_score"]!!.jsonPrimitive.int,
                    wrongShowPoints = payload["p_wrong_show_points"]?.jsonPrimitive?.int ?: 50,
                    firstDropPoints = payload["p_first_drop_points"]?.jsonPrimitive?.int ?: 20,
                    nextDropPoints = payload["p_next_drop_points"]?.jsonPrimitive?.int ?: 40,
                    dateMillis = payload["p_date_millis"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis(),
                    players = emptyList(),
                    isFinished = false,
                    winnerName = null
                )
                rummyMatches[id] = match
                MockResponse().setBody(json.encodeToString(match))
            }
            "/rest/v1/rpc/list_rummy_matches" -> {
                val deviceId = payload["p_device_id"]!!.jsonPrimitive.content
                val list = rummyMatches.values.filter { it.deviceId == deviceId }.sortedByDescending { it.dateMillis }
                MockResponse().setBody(json.encodeToString(list))
            }
            "/rest/v1/rpc/get_rummy_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val match = rummyMatches[id] ?: return MockResponse().setResponseCode(404)
                MockResponse().setBody(json.encodeToString(match))
            }
            "/rest/v1/rpc/update_rummy_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val existing = rummyMatches[id] ?: return MockResponse().setResponseCode(404)
                val updated = existing.copy(
                    targetScore = payload["p_target_score"]!!.jsonPrimitive.int,
                    wrongShowPoints = payload["p_wrong_show_points"]!!.jsonPrimitive.int,
                    firstDropPoints = payload["p_first_drop_points"]!!.jsonPrimitive.int,
                    nextDropPoints = payload["p_next_drop_points"]!!.jsonPrimitive.int,
                    players = parsePlayers(payload["p_players"]!!.jsonArray),
                    isFinished = payload["p_is_finished"]?.jsonPrimitive?.booleanOrNull ?: false,
                    winnerName = payload["p_winner_name"]?.jsonPrimitive?.content?.takeIf { it != "null" }
                )
                rummyMatches[id] = updated
                MockResponse().setBody(json.encodeToString(updated))
            }
            "/rest/v1/rpc/finish_rummy_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val existing = rummyMatches[id] ?: return MockResponse().setResponseCode(404)
                val finished = existing.copy(
                    wrongShowPoints = payload["p_wrong_show_points"]!!.jsonPrimitive.int,
                    firstDropPoints = payload["p_first_drop_points"]!!.jsonPrimitive.int,
                    nextDropPoints = payload["p_next_drop_points"]!!.jsonPrimitive.int,
                    players = parsePlayers(payload["p_players"]!!.jsonArray),
                    isFinished = true,
                    winnerName = payload["p_winner_name"]?.jsonPrimitive?.content?.takeIf { it != "null" } ?: "No Winner"
                )
                rummyMatches[id] = finished
                MockResponse().setBody(json.encodeToString(finished))
            }
            "/rest/v1/rpc/delete_rummy_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                rummyMatches.remove(id)
                MockResponse().setBody("""{"deleted":true,"match_id":"$id"}""")
            }
            "/rest/v1/rpc/get_rummy_leaderboard" -> {
                val deviceId = payload["p_device_id"]!!.jsonPrimitive.content
                val limit = payload["p_limit"]?.jsonPrimitive?.int ?: 5
                MockResponse().setBody(json.encodeToString(computeLeaderboard(rummyMatches.values, deviceId, limit)))
            }
            else -> MockResponse().setResponseCode(404)
        }
    }

    private fun parsePlayers(arr: kotlinx.serialization.json.JsonArray): List<ApiPlayerDto> {
        return arr.map { elem ->
            val obj = elem.jsonObject
            val name = obj["name"]!!.jsonPrimitive.content
            val scores = obj["scores"]!!.jsonArray.map { s ->
                if (s is kotlinx.serialization.json.JsonNull) null else s.jsonPrimitive.content
            }
            ApiPlayerDto(name = name, scores = scores)
        }
    }

    private fun computeLeaderboard(
        matches: Collection<ApiMatchResponse>,
        deviceId: String,
        limit: Int
    ): List<LeaderboardEntryDto> {
        return matches
            .filter {
                it.deviceId == deviceId &&
                    it.isFinished &&
                    !it.winnerName.isNullOrBlank() &&
                    !it.winnerName.equals("No Winner", ignoreCase = true)
            }
            .groupBy { it.winnerName!!.trim().lowercase() }
            .values
            .map { group ->
                LeaderboardEntryDto(
                    winnerName = group.minOf { it.winnerName!!.trim() },
                    wins = group.size
                )
            }
            .sortedWith(compareByDescending<LeaderboardEntryDto> { it.wins }.thenBy { it.winnerName })
            .take(limit)
    }
}
