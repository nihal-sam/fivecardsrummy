package com.example.fivecardsrummy

import com.example.fivecardsrummy.data.DeviceIdentityBridge
import com.example.fivecardsrummy.data.DeviceMetadata
import com.example.fivecardsrummy.data.FiveCardsApiService
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.model.GameMatch
import com.example.fivecardsrummy.model.MatchPlayer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class ApiIntegrationContractTest {

    private lateinit var server: MockWebServer
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun fakeIdentity(
        localId: String = "fresh-install-uuid",
        onPersisted: (String) -> Unit = {}
    ): DeviceIdentityBridge = object : DeviceIdentityBridge {
        override suspend fun resolveLocalDeviceId(): String = localId
        override fun collectMetadata(): DeviceMetadata = DeviceMetadata(
            phoneName = "Nihal Phone",
            brand = "Samsung",
            manufacturer = "samsung",
            model = "SM-S928B",
            deviceType = "phone",
            osVersion = "15",
            sdkInt = 35,
            appVersion = "1.0.0",
            appBuildNumber = 1
        )
        override fun persistCanonicalId(canonicalId: String) {
            onPersisted(canonicalId)
        }
    }

    private fun createRepo(
        apiKey: String = "sb_publishable_test_key",
        identity: DeviceIdentityBridge = fakeIdentity()
    ): FiveCardsRemoteRepository {
        val baseUrl = server.url("/").toString()
        val api = FiveCardsApiService.create(
            baseUrl = baseUrl,
            anonKeyProvider = { apiKey }
        )
        return FiveCardsRemoteRepository(
            identityBridge = identity,
            api = api,
            supabaseUrlProvider = { baseUrl },
            supabaseAnonKeyProvider = { apiKey },
            logSink = { _, _, _ -> }
        )
    }

    @Test
    fun authHeaders_respectPublishableVsJwtAndStripQuotes() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"device_id":"canonical-1","status":"reconnected","matched_by_phone":true,"registered_at_millis":1000}"""
            )
        )
        val publishableRepo = createRepo(apiKey = "\"sb_publishable_clean_key\"")
        val res1 = publishableRepo.registerDeviceSilently()
        assertTrue(res1.isSuccess)
        val req1 = server.takeRequest()
        assertEquals("/rest/v1/rpc/register_device", req1.path)
        assertEquals("sb_publishable_clean_key", req1.getHeader("apikey"))
        assertNull(req1.getHeader("Authorization"))

        server.enqueue(
            MockResponse().setBody(
                """{"device_id":"canonical-2","status":"registered","matched_by_phone":false,"registered_at_millis":2000}"""
            )
        )
        val jwtRepo = createRepo(apiKey = "eyJhbGciOiJIUzI1NiJ9.payload.sig")
        val res2 = jwtRepo.registerDeviceSilently()
        assertTrue(res2.isSuccess)
        val req2 = server.takeRequest()
        assertEquals("eyJhbGciOiJIUzI1NiJ9.payload.sig", req2.getHeader("apikey"))
        assertEquals("Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig", req2.getHeader("Authorization"))
    }

    @Test
    fun fiveCardsFullLifecycle_allEndpointsAndCoalescedSavesWork() = runBlocking {
        val recordedPaths = CopyOnWriteArrayList<String>()
        val updateBodies = CopyOnWriteArrayList<String>()
        var persistedCanonical: String? = null

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val body = request.body.readUtf8()
                recordedPaths.add(path)
                return when (path) {
                    "/rest/v1/rpc/register_device" -> MockResponse().setBody(
                        """{"device_id":"matched-device-99","status":"reconnected","matched_by_phone":true,"registered_at_millis":1000}"""
                    )
                    "/rest/v1/rpc/create_five_card_match" -> MockResponse().setBody(
                        """{"id":"11111111-1111-1111-1111-111111111111","device_id":"matched-device-99","game_name":"5 CARDS","target_score":100,"wrong_show_points":50,"date_millis":1700000000000,"is_finished":false,"winner_name":null,"players":[]}"""
                    )
                    "/rest/v1/rpc/update_five_card_match" -> {
                        updateBodies.add(body)
                        MockResponse().setBody(
                            """{"id":"11111111-1111-1111-1111-111111111111","device_id":"matched-device-99","game_name":"5 CARDS","target_score":100,"wrong_show_points":50,"date_millis":1700000000000,"is_finished":false,"winner_name":null,"players":[{"name":"Alice","scores":["S","25",null,null,null]},{"name":"Bob","scores":["45","S",null,null,null]}]}"""
                        )
                    }
                    "/rest/v1/rpc/finish_five_card_match" -> {
                        updateBodies.add(body)
                        MockResponse().setBody(
                            """{"id":"11111111-1111-1111-1111-111111111111","device_id":"matched-device-99","game_name":"5 CARDS","target_score":100,"wrong_show_points":50,"date_millis":1700000000000,"is_finished":true,"winner_name":"Alice","players":[{"name":"Alice","scores":["S","25",null,null,null]},{"name":"Bob","scores":["105","S",null,null,null]}]}"""
                        )
                    }
                    "/rest/v1/rpc/list_five_card_matches" -> MockResponse().setBody(
                        """[{"id":"11111111-1111-1111-1111-111111111111","device_id":"matched-device-99","game_name":"5 CARDS","target_score":100,"wrong_show_points":50,"date_millis":1700000000000,"is_finished":true,"winner_name":"Alice","players":[{"name":"Alice","scores":["S","25",null,null,null]}]}]"""
                    )
                    "/rest/v1/rpc/get_five_card_match" -> MockResponse().setBody(
                        """{"id":"11111111-1111-1111-1111-111111111111","device_id":"matched-device-99","game_name":"5 CARDS","target_score":100,"wrong_show_points":50,"date_millis":1700000000000,"is_finished":true,"winner_name":"Alice","players":[{"name":"Alice","scores":["S","25",null,null,null]}]}"""
                    )
                    "/rest/v1/rpc/get_five_card_leaderboard" -> MockResponse().setBody(
                        """[{"winner_name":"Alice","wins":3}]"""
                    )
                    "/rest/v1/rpc/delete_five_card_match" -> MockResponse().setBody(
                        """{"deleted":true,"match_id":"11111111-1111-1111-1111-111111111111"}"""
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val repo = createRepo(identity = fakeIdentity { persistedCanonical = it })

        // 1. Create match (triggers silent register_device -> canonical device ID)
        val created = repo.createMatch(100).getOrThrow()
        assertEquals("matched-device-99", persistedCanonical)
        assertEquals("5 CARDS", created.gameName)

        // 2. Enqueue rapid score edits and immediately fetchMatches() -> must flush write BEFORE read!
        val updatedMatch = created.copy(
            players = listOf(
                MatchPlayer("Alice", listOf("S", "25", null, null, null)),
                MatchPlayer("Bob", listOf("45", "S", null, null, null))
            )
        )
        repo.enqueueMatchSave(updatedMatch, isFinishTransition = false)
        val fetched = repo.fetchMatches().getOrThrow()
        assertEquals(1, fetched.size)

        // Verify update_five_card_match ran BEFORE list_five_card_matches and preserved explicit JSON nulls
        val updateIdx = recordedPaths.indexOf("/rest/v1/rpc/update_five_card_match")
        val listIdx = recordedPaths.indexOf("/rest/v1/rpc/list_five_card_matches")
        assertTrue("Update must flush before list", updateIdx in 0 until listIdx)

        val updatePayload = json.parseToJsonElement(updateBodies.first()).jsonObject
        assertEquals("matched-device-99", updatePayload["p_device_id"]?.jsonPrimitive?.content)
        val firstScores = updatePayload["p_players"]!!.jsonArray[0].jsonObject["scores"]!!.jsonArray
        assertEquals(5, firstScores.size)
        assertEquals("S", firstScores[0].jsonPrimitive.content)
        assertTrue("Empty round cell must serialize as JSON null", firstScores[2] is JsonNull)

        // 3. Finish match -> then fetch leaderboard (must flush finish before reading Most Wins)
        repo.enqueueMatchSave(
            updatedMatch.copy(isFinished = true, winnerName = "Alice"),
            isFinishTransition = true
        )
        val leaderboard = repo.fetchLeaderboard(limit = 5).getOrThrow()
        assertEquals(listOf("Alice" to 3), leaderboard)
        val finishIdx = recordedPaths.indexOf("/rest/v1/rpc/finish_five_card_match")
        val lbIdx = recordedPaths.indexOf("/rest/v1/rpc/get_five_card_leaderboard")
        assertTrue("Finish must flush before leaderboard", finishIdx in 0 until lbIdx)

        // 4. Get match & delete match
        val single = repo.getMatch(created.id, isRummy = false).getOrThrow()
        assertEquals("Alice", single.winnerName)

        val deleteRes = repo.deleteMatch(created.id)
        assertTrue(deleteRes.isSuccess)
        assertTrue(repo.matches.value.isEmpty())
    }

    @Test
    fun rummyFullLifecycle_allEndpointsDropPointsAndMostWinsWork() = runBlocking {
        val recordedPaths = CopyOnWriteArrayList<String>()
        val capturedBodies = HashMap<String, String>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                val body = request.body.readUtf8()
                recordedPaths.add(path)
                capturedBodies[path] = body
                return when (path) {
                    "/rest/v1/rpc/register_device" -> MockResponse().setBody(
                        """{"device_id":"rummy-dev-1","status":"registered","matched_by_phone":false,"registered_at_millis":1000}"""
                    )
                    "/rest/v1/rpc/create_rummy_match" -> MockResponse().setBody(
                        """{"id":"22222222-2222-2222-2222-222222222222","device_id":"rummy-dev-1","game_name":"RUMMY","target_score":201,"wrong_show_points":50,"first_drop_points":20,"next_drop_points":40,"date_millis":1700000001000,"is_finished":false,"winner_name":null,"players":[]}"""
                    )
                    "/rest/v1/rpc/update_rummy_match" -> MockResponse().setBody(
                        """{"id":"22222222-2222-2222-2222-222222222222","device_id":"rummy-dev-1","game_name":"RUMMY","target_score":201,"wrong_show_points":50,"first_drop_points":25,"next_drop_points":45,"date_millis":1700000001000,"is_finished":false,"winner_name":null,"players":[{"name":"Nihal","scores":["FD","S",null,null,null]},{"name":"Sam","scores":["S","ND",null,null,null]}]}"""
                    )
                    "/rest/v1/rpc/finish_rummy_match" -> MockResponse().setBody(
                        """{"id":"22222222-2222-2222-2222-222222222222","device_id":"rummy-dev-1","game_name":"RUMMY","target_score":201,"wrong_show_points":50,"first_drop_points":25,"next_drop_points":45,"date_millis":1700000001000,"is_finished":true,"winner_name":"Nihal","players":[{"name":"Nihal","scores":["FD","S",null,null,null]},{"name":"Sam","scores":["S","ND",null,null,null]}]}"""
                    )
                    "/rest/v1/rpc/list_rummy_matches" -> MockResponse().setBody(
                        """[{"id":"22222222-2222-2222-2222-222222222222","device_id":"rummy-dev-1","game_name":"RUMMY","target_score":201,"wrong_show_points":50,"first_drop_points":25,"next_drop_points":45,"date_millis":1700000001000,"is_finished":true,"winner_name":"Nihal","players":[{"name":"Nihal","scores":["FD","S",null,null,null]}]}]"""
                    )
                    "/rest/v1/rpc/get_rummy_match" -> MockResponse().setBody(
                        """{"id":"22222222-2222-2222-2222-222222222222","device_id":"rummy-dev-1","game_name":"RUMMY","target_score":201,"wrong_show_points":50,"first_drop_points":25,"next_drop_points":45,"date_millis":1700000001000,"is_finished":true,"winner_name":"Nihal","players":[{"name":"Nihal","scores":["FD","S",null,null,null]}]}"""
                    )
                    "/rest/v1/rpc/get_rummy_leaderboard" -> MockResponse().setBody(
                        """[{"winner_name":"Nihal","wins":5}]"""
                    )
                    "/rest/v1/rpc/delete_rummy_match" -> MockResponse().setBody(
                        """{"deleted":true,"match_id":"22222222-2222-2222-2222-222222222222"}"""
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val repo = createRepo()

        // 1. Create Rummy match
        val created = repo.createRummyMatch(201).getOrThrow()
        assertEquals("RUMMY", created.gameName)
        assertEquals(20, created.firstDropPoints)
        assertEquals(40, created.nextDropPoints)

        // 2. Save Rummy in-progress match with FD/ND tokens & custom drop points
        val updated = created.copy(
            firstDropPoints = 25,
            nextDropPoints = 45,
            players = listOf(
                MatchPlayer("Nihal", listOf("FD", "S", null, null, null)),
                MatchPlayer("Sam", listOf("S", "ND", null, null, null))
            )
        )
        repo.enqueueMatchSave(updated, isFinishTransition = false)
        val listed = repo.fetchRummyMatches().getOrThrow()
        assertEquals(1, listed.size)

        val updateJson = json.parseToJsonElement(capturedBodies["/rest/v1/rpc/update_rummy_match"]!!).jsonObject
        assertEquals(25, updateJson["p_first_drop_points"]?.jsonPrimitive?.content?.toInt())
        assertEquals(45, updateJson["p_next_drop_points"]?.jsonPrimitive?.content?.toInt())

        // 3. Finish Rummy match & fetch Top 5 Rummy Wins
        repo.enqueueMatchSave(
            updated.copy(isFinished = true, winnerName = "Nihal"),
            isFinishTransition = true
        )
        val rummyLb = repo.fetchRummyLeaderboard(limit = 5).getOrThrow()
        assertEquals(listOf("Nihal" to 5), rummyLb)

        val finishIdx = recordedPaths.indexOf("/rest/v1/rpc/finish_rummy_match")
        val lbIdx = recordedPaths.indexOf("/rest/v1/rpc/get_rummy_leaderboard")
        assertTrue("Rummy finish must flush before Rummy leaderboard", finishIdx in 0 until lbIdx)

        // 4. Get Rummy match & delete Rummy match
        val loaded = repo.getMatch(created.id, isRummy = true).getOrThrow()
        assertEquals(25, loaded.firstDropPoints)
        assertEquals(45, loaded.nextDropPoints)

        val deleted = repo.deleteRummyMatch(created.id)
        assertTrue(deleted.isSuccess)
        assertTrue(repo.rummyMatches.value.isEmpty())
    }

    @Test
    fun sqlAndPostgrestErrors_neverLeakToMobileUi() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"device_id":"dev-err","status":"registered","matched_by_phone":false,"registered_at_millis":1000}"""
            )
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"code":"42883","message":"function public.list_rummy_matches(p_device_id => text) does not exist","hint":"SELECT * FROM rummy_matches"}""")
        )

        val repo = createRepo()
        val result = repo.fetchRummyMatches()
        assertTrue(result.isFailure)
        val userMessage = result.exceptionOrNull()?.localizedMessage.orEmpty()
        assertFalse("Must not leak SQL function name", userMessage.contains("list_rummy_matches", ignoreCase = true))
        assertFalse("Must not leak SQL keyword", userMessage.contains("SELECT", ignoreCase = true))
        assertFalse("Must not leak Postgres error code", userMessage.contains("42883"))
        assertFalse("Must not leak schema name", userMessage.contains("public."))
        assertTrue("Should show clean user message", userMessage.isNotBlank())
    }
}
