package com.example.fivecardsrummy

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.fivecardsrummy.ai.ActionExecutionResult
import com.example.fivecardsrummy.ai.AppScreenRoute
import com.example.fivecardsrummy.ai.NihalActionType
import com.example.fivecardsrummy.ai.NihalAgentViewModel
import com.example.fivecardsrummy.ai.NihalAppBridge
import com.example.fivecardsrummy.ai.NihalConversationTurn
import com.example.fivecardsrummy.ai.NihalLlmClient
import com.example.fivecardsrummy.ai.NihalLocalFastParser
import com.example.fivecardsrummy.ai.NihalNavigationController
import com.example.fivecardsrummy.ai.NihalParsedCommand
import com.example.fivecardsrummy.ai.NihalScreenContext
import com.example.fivecardsrummy.ai.PendingGameDraft
import com.example.fivecardsrummy.data.DeviceIdentityBridge
import com.example.fivecardsrummy.data.DeviceMetadata
import com.example.fivecardsrummy.data.FiveCardsApiService
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.model.ApiMatchResponse
import com.example.fivecardsrummy.model.ApiPlayerDto
import com.example.fivecardsrummy.ui.components.NihalAgentOverlay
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class NihalAgentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var backend: AgentMockSupabaseBackend
    private lateinit var remoteRepo: FiveCardsRemoteRepository
    private lateinit var localRepo: MatchRepository
    private lateinit var context: Context

    @Before
    fun setUp() {
        backend = AgentMockSupabaseBackend()
        server = MockWebServer()
        server.dispatcher = backend
        server.start()

        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("nihal_ai_agent_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        localRepo = MatchRepository.getInstance(context)

        val baseUrl = server.url("/").toString()
        val api = FiveCardsApiService.create(
            baseUrl = baseUrl,
            anonKeyProvider = { "sb_publishable_agent_test" }
        )
        remoteRepo = FiveCardsRemoteRepository(
            identityBridge = object : DeviceIdentityBridge {
                override suspend fun resolveLocalDeviceId(): String = "user-device-alpha"
                override fun collectMetadata(): DeviceMetadata = DeviceMetadata(
                    phoneName = "Nihal Pixel",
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
            supabaseAnonKeyProvider = { "sb_publishable_agent_test" },
            logSink = { _, _, _ -> }
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun wakeWordParser_detectsPureWakeAndInlineCommands() {
        val pureHey = NihalLocalFastParser.parseWakeUtterance("Hey Nihal")
        assertTrue(pureHey.wakeDetected)
        assertEquals("", pureHey.remainderCommand)

        val pureHi = NihalLocalFastParser.parseWakeUtterance("Hi Nihal")
        assertTrue(pureHi.wakeDetected)
        assertEquals("", pureHi.remainderCommand)

        val phoneticWake = NihalLocalFastParser.parseWakeUtterance("Hey Nehal, open scoreboard")
        assertTrue(phoneticWake.wakeDetected)
        assertEquals("open scoreboard", phoneticWake.remainderCommand)

        val inlineWrongShow = NihalLocalFastParser.parseWakeUtterance("Hey Nihal put wrong show for Nihal")
        assertTrue(inlineWrongShow.wakeDetected)
        assertEquals("put wrong show for Nihal", inlineWrongShow.remainderCommand)

        val unrelated = NihalLocalFastParser.parseWakeUtterance("let us deal the cards")
        assertFalse(unrelated.wakeDetected)

        val nameWithoutGreeting = NihalLocalFastParser.parseWakeUtterance("Nihal got 30 points")
        assertFalse(nameWithoutGreeting.wakeDetected)

        assertTrue(NihalLocalFastParser.isStopUtterance("Stop Nihal"))
        assertFalse(NihalLocalFastParser.isStopUtterance("stop the game"))
    }

    @Test
    fun createGameFlow_asksMissingEliminationScore_confirms_andAutomates5Players() {
        val lobbyCtx = NihalScreenContext(route = AppScreenRoute.LOBBY, activeLobbyTab = "5 CARDS")

        // Step 1: User forgets elimination score -> Nihal asks for it!
        val step1 = NihalLocalFastParser.tryParseLocally(
            rawInput = "Hey Nihal I want to create a new game in 5 cards and add upto 5 players",
            screenContext = lobbyCtx,
            pendingDraft = null
        )
        assertNotNull(step1)
        assertEquals(NihalActionType.ASK_TARGET_SCORE, step1!!.action)
        assertTrue(step1.shouldAutoListenAfterSpeak)
        assertNotNull(step1.nextDraft)
        assertEquals("5 CARDS", step1.nextDraft!!.gameName)
        assertEquals(5, step1.nextDraft!!.playerCount)
        assertEquals(null, step1.nextDraft!!.targetScore)

        // Step 2: User provides "200" -> Nihal asks confirmation!
        val step2 = NihalLocalFastParser.tryParseLocally(
            rawInput = "200",
            screenContext = lobbyCtx,
            pendingDraft = step1.nextDraft
        )
        assertNotNull(step2)
        assertEquals(NihalActionType.ASK_CONFIRM_CREATE_GAME, step2!!.action)
        assertEquals(200, step2.nextDraft!!.targetScore)
        assertTrue(step2.nextDraft!!.awaitingConfirmation)

        // Step 3: User says "Yes" -> Nihal executes CREATE_GAME (5 CARDS, 200, 5 players)!
        val step3 = NihalLocalFastParser.tryParseLocally(
            rawInput = "Yes",
            screenContext = lobbyCtx,
            pendingDraft = step2.nextDraft
        )
        assertNotNull(step3)
        assertEquals(NihalActionType.CREATE_GAME, step3!!.action)
        assertEquals("5 CARDS", step3.gameName)
        assertEquals(200, step3.targetScore)
        assertEquals(5, step3.playerCount)
        assertTrue(step3.clearDraft)
    }

    @Test
    fun inGameVoiceCommand_putWrongShowForNihal_executesLiveAndSavesToApi() {
        val created = runBlocking { remoteRepo.createMatch(targetScore = 200).getOrThrow() }
        val appBridge = NihalAppBridge()
        appBridge.updateRoute(AppScreenRoute.GAME_SCORE)

        val stubLlm = object : NihalLlmClient {
            override suspend fun askNihal(
                userMessage: String,
                screenContext: NihalScreenContext,
                pendingDraft: PendingGameDraft?,
                recentHistory: List<NihalConversationTurn>
            ): NihalParsedCommand = NihalParsedCommand(reply = "AI fallback reply", handledLocally = false)
        }
        val agentVm = NihalAgentViewModel(
            appContext = context,
            remoteRepository = remoteRepo,
            appBridge = appBridge,
            llmClient = stubLlm
        )

        var createdFromNav: Triple<String, Int, Int?>? = null
        appBridge.navigationController = object : NihalNavigationController {
            override suspend fun createAndOpenMatch(
                gameName: String,
                targetScore: Int,
                prefillPlayerCount: Int?,
                initialPlayerNames: List<String>
            ): ActionExecutionResult {
                createdFromNav = Triple(gameName, targetScore, prefillPlayerCount)
                return ActionExecutionResult(true, "Created $gameName ($targetScore)!", "CREATE_GAME")
            }
            override fun switchLobbyTab(gameName: String) = ActionExecutionResult(true, "Switched")
            override fun navigateToLobby() = ActionExecutionResult(true, "Lobby")
            override fun navigateToSettings() = ActionExecutionResult(true, "Settings")
            override fun navigateToMostWins() = ActionExecutionResult(true, "Most Wins")
            override fun navigateToColorPalette() = ActionExecutionResult(true, "Palette")
            override fun navigateToWinnerAudio() = ActionExecutionResult(true, "Audio")
        }

        composeRule.setContent {
            FiveCardRummyTheme {
                androidx.compose.foundation.layout.Box {
                    GameScoreScreen(
                        repository = localRepo,
                        matchId = created.id,
                        maxPlayers = 15,
                        gameName = "5 CARDS",
                        remoteRepository = remoteRepo,
                        nihalAppBridge = appBridge,
                        onExitToLobby = {}
                    )
                    NihalAgentOverlay(viewModel = agentVm)
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_player_empty_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Add players Nihal & Alice via the live game controller
        val addRes = appBridge.liveGameController!!.addNamedPlayers(listOf("Nihal", "Alice"))
        assertTrue(addRes.success)
        composeRule.waitForIdle()

        // Tap bottom-right Nihal AI FAB -> send "Hey Nihal put wrong show for Nihal"
        composeRule.onNodeWithTag("nihal_agent_fab").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            agentVm.uiState.value.isSheetOpen &&
                composeRule.onAllNodesWithTag("nihal_chat_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nihal_chat_input").performTextInput("Hey Nihal put wrong show for Nihal")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nihal_send_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(agentVm.uiState.value.messages.any { it.role == "user" })

        composeRule.waitUntil(timeoutMillis = 5_000) {
            val saved = runBlocking { remoteRepo.getMatch(created.id, isRummy = false).getOrNull() }
            saved?.players?.getOrNull(0)?.scores?.getOrNull(0) == "WS"
        }

        val updated = runBlocking { remoteRepo.getMatch(created.id, isRummy = false).getOrThrow() }
        assertEquals("WS", updated.players[0].scores[0])
        assertEquals("0", updated.players[1].scores[0])
        assertEquals(50, updated.players[0].totalScore(50))

        // Verify per-device Supabase agent memory received ONLY user-device-alpha messages
        assertTrue(backend.agentMessagesByDevice["user-device-alpha"]?.isNotEmpty() == true)
        assertTrue(backend.agentMessagesByDevice["other-device-beta"].isNullOrEmpty())

        // Also test full game creation confirmation flow via UI sheet
        agentVm.submitMessage("Create new game in 5 cards elimination score 200 and add 5 players")
        composeRule.waitUntil(timeoutMillis = 4_000) {
            composeRule.onAllNodesWithTag("nihal_confirm_game_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nihal_confirm_game_button").performClick()
        composeRule.waitUntil(timeoutMillis = 4_000) { createdFromNav != null }
        assertEquals(Triple("5 CARDS", 200, 5), createdFromNav)
    }
}

private class AgentMockSupabaseBackend : Dispatcher() {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = true }
    private val matches = ConcurrentHashMap<String, ApiMatchResponse>()
    val agentMessagesByDevice = ConcurrentHashMap<String, MutableList<String>>()

    override fun dispatch(request: RecordedRequest): MockResponse {
        val path = request.path.orEmpty()
        val payload = runCatching { json.parseToJsonElement(request.body.readUtf8()).jsonObject }.getOrNull()
            ?: return MockResponse().setResponseCode(400)

        return when (path) {
            "/rest/v1/rpc/register_device" -> {
                val id = payload["p_device_id"]!!.jsonPrimitive.content
                MockResponse().setBody("""{"device_id":"$id","status":"registered","matched_by_phone":false,"registered_at_millis":1}""")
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
                matches[id] = match
                MockResponse().setBody(json.encodeToString(match))
            }
            "/rest/v1/rpc/get_five_card_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val match = matches[id] ?: return MockResponse().setResponseCode(404)
                MockResponse().setBody(json.encodeToString(match))
            }
            "/rest/v1/rpc/update_five_card_match" -> {
                val id = payload["p_match_id"]!!.jsonPrimitive.content
                val existing = matches[id] ?: return MockResponse().setResponseCode(404)
                val players = payload["p_players"]!!.jsonArray.map { elem ->
                    val obj = elem.jsonObject
                    val scores = obj["scores"]!!.jsonArray.map { s ->
                        if (s is kotlinx.serialization.json.JsonNull) null else s.jsonPrimitive.content
                    }
                    ApiPlayerDto(obj["name"]!!.jsonPrimitive.content, scores)
                }
                val updated = existing.copy(
                    targetScore = payload["p_target_score"]!!.jsonPrimitive.int,
                    wrongShowPoints = payload["p_wrong_show_points"]!!.jsonPrimitive.int,
                    players = players,
                    isFinished = payload["p_is_finished"]?.jsonPrimitive?.booleanOrNull ?: false
                )
                matches[id] = updated
                MockResponse().setBody(json.encodeToString(updated))
            }
            "/rest/v1/rpc/get_agent_profile_and_history" -> {
                val dev = payload["p_device_id"]!!.jsonPrimitive.content
                MockResponse().setBody(
                    """{"device_id":"$dev","agent_name":"Nihal","voice_wake_enabled":true,"auto_speak_enabled":true,"messages":[]}"""
                )
            }
            "/rest/v1/rpc/save_agent_message" -> {
                val dev = payload["p_device_id"]!!.jsonPrimitive.content
                val role = payload["p_role"]!!.jsonPrimitive.content
                val content = payload["p_content"]!!.jsonPrimitive.content
                agentMessagesByDevice.computeIfAbsent(dev) { mutableListOf() }.add("$role:$content")
                MockResponse().setBody(
                    """{"id":"${UUID.randomUUID()}","role":"$role","content":"${content.replace("\"", "\\\"")}","created_at_millis":${System.currentTimeMillis()}}"""
                )
            }
            "/rest/v1/rpc/update_agent_preferences" -> {
                val dev = payload["p_device_id"]!!.jsonPrimitive.content
                MockResponse().setBody(
                    """{"device_id":"$dev","agent_name":"Nihal","voice_wake_enabled":true,"auto_speak_enabled":true,"messages":[]}"""
                )
            }
            "/rest/v1/rpc/clear_agent_history" -> MockResponse().setBody("""{"cleared":true}""")
            else -> MockResponse().setResponseCode(404)
        }
    }
}
