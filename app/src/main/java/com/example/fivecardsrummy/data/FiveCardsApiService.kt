package com.example.fivecardsrummy.data

import com.example.fivecardsrummy.BuildConfig
import com.example.fivecardsrummy.model.ApiMatchResponse
import com.example.fivecardsrummy.model.CreateMatchRequest
import com.example.fivecardsrummy.model.CreateRummyMatchRequest
import com.example.fivecardsrummy.model.DeleteMatchResponse
import com.example.fivecardsrummy.model.DeviceOnlyRequest
import com.example.fivecardsrummy.model.DeviceRegisterRequest
import com.example.fivecardsrummy.model.DeviceRegisterResponse
import com.example.fivecardsrummy.model.FinishMatchRequest
import com.example.fivecardsrummy.model.FinishRummyMatchRequest
import com.example.fivecardsrummy.model.LeaderboardEntryDto
import com.example.fivecardsrummy.model.LeaderboardRequest
import com.example.fivecardsrummy.model.LegacyDeviceRegisterRequest
import com.example.fivecardsrummy.model.MatchByIdRequest
import com.example.fivecardsrummy.model.AgentClearResponse
import com.example.fivecardsrummy.model.AgentHistoryRequest
import com.example.fivecardsrummy.model.AgentMessageDto
import com.example.fivecardsrummy.model.AgentProfileAndHistoryResponse
import com.example.fivecardsrummy.model.SaveAgentMessageRequest
import com.example.fivecardsrummy.model.UpdateAgentPreferencesRequest
import com.example.fivecardsrummy.model.UpdateMatchRequest
import com.example.fivecardsrummy.model.UpdateRummyMatchRequest
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface FiveCardsApiService {

    @POST("rest/v1/rpc/register_device")
    suspend fun registerDevice(
        @Body request: DeviceRegisterRequest
    ): DeviceRegisterResponse

    @POST("rest/v1/rpc/register_device")
    suspend fun registerDeviceLegacy(
        @Body request: LegacyDeviceRegisterRequest
    ): DeviceRegisterResponse

    @POST("rest/v1/rpc/list_five_card_matches")
    suspend fun listMatches(
        @Body request: DeviceOnlyRequest
    ): List<ApiMatchResponse>

    @POST("rest/v1/rpc/create_five_card_match")
    suspend fun createMatch(
        @Body request: CreateMatchRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/get_five_card_match")
    suspend fun getMatch(
        @Body request: MatchByIdRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/update_five_card_match")
    suspend fun updateMatch(
        @Body request: UpdateMatchRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/finish_five_card_match")
    suspend fun finishMatch(
        @Body request: FinishMatchRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/delete_five_card_match")
    suspend fun deleteMatch(
        @Body request: MatchByIdRequest
    ): DeleteMatchResponse

    @POST("rest/v1/rpc/get_five_card_leaderboard")
    suspend fun getLeaderboard(
        @Body request: LeaderboardRequest
    ): List<LeaderboardEntryDto>

    @POST("rest/v1/rpc/list_rummy_matches")
    suspend fun listRummyMatches(
        @Body request: DeviceOnlyRequest
    ): List<ApiMatchResponse>

    @POST("rest/v1/rpc/create_rummy_match")
    suspend fun createRummyMatch(
        @Body request: CreateRummyMatchRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/get_rummy_match")
    suspend fun getRummyMatch(
        @Body request: MatchByIdRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/update_rummy_match")
    suspend fun updateRummyMatch(
        @Body request: UpdateRummyMatchRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/finish_rummy_match")
    suspend fun finishRummyMatch(
        @Body request: FinishRummyMatchRequest
    ): ApiMatchResponse

    @POST("rest/v1/rpc/delete_rummy_match")
    suspend fun deleteRummyMatch(
        @Body request: MatchByIdRequest
    ): DeleteMatchResponse

    @POST("rest/v1/rpc/get_rummy_leaderboard")
    suspend fun getRummyLeaderboard(
        @Body request: LeaderboardRequest
    ): List<LeaderboardEntryDto>

    @POST("rest/v1/rpc/get_agent_profile_and_history")
    suspend fun getAgentProfileAndHistory(
        @Body request: AgentHistoryRequest
    ): AgentProfileAndHistoryResponse

    @POST("rest/v1/rpc/save_agent_message")
    suspend fun saveAgentMessage(
        @Body request: SaveAgentMessageRequest
    ): AgentMessageDto

    @POST("rest/v1/rpc/update_agent_preferences")
    suspend fun updateAgentPreferences(
        @Body request: UpdateAgentPreferencesRequest
    ): AgentProfileAndHistoryResponse

    @POST("rest/v1/rpc/clear_agent_history")
    suspend fun clearAgentHistory(
        @Body request: DeviceOnlyRequest
    ): AgentClearResponse

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = true
        }

        fun create(
            baseUrl: String = BuildConfig.SUPABASE_URL,
            anonKeyProvider: () -> String = { BuildConfig.SUPABASE_ANON_KEY }
        ): FiveCardsApiService {
            val authInterceptor = Interceptor { chain ->
                val apiKey = anonKeyProvider()
                    .trim()
                    .removeSurrounding("\"")
                    .removeSurrounding("'")
                    .trim()
                val reqBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                if (apiKey.isNotEmpty() && apiKey != "YOUR_SUPABASE_ANON_KEY") {
                    reqBuilder.header("apikey", apiKey)
                    if (!apiKey.startsWith("sb_publishable_")) {
                        reqBuilder.header("Authorization", "Bearer $apiKey")
                    }
                }
                chain.proceed(reqBuilder.build())
            }

            val logging = HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BASIC
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .addInterceptor(authInterceptor)
                .addInterceptor(logging)
                .build()

            val cleanedBaseUrl = baseUrl.trim().removeSurrounding("\"").removeSurrounding("'").trim()
            val normalizedBaseUrl = if (cleanedBaseUrl.endsWith("/")) cleanedBaseUrl else "$cleanedBaseUrl/"
            return Retrofit.Builder()
                .baseUrl(normalizedBaseUrl)
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(FiveCardsApiService::class.java)
        }
    }
}
