package com.example.fivecardsrummy.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeviceRegisterRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_platform") val platform: String = "android",
    @SerialName("p_app_version") val appVersion: String? = null,
    @SerialName("p_brand") val brand: String? = null,
    @SerialName("p_manufacturer") val manufacturer: String? = null,
    @SerialName("p_model") val model: String? = null,
    @SerialName("p_phone_name") val phoneName: String? = null,
    @SerialName("p_device_type") val deviceType: String? = null,
    @SerialName("p_os_version") val osVersion: String? = null,
    @SerialName("p_sdk_int") val sdkInt: Int? = null,
    @SerialName("p_app_build_number") val appBuildNumber: Int? = null
)

@Serializable
data class LegacyDeviceRegisterRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_platform") val platform: String = "android",
    @SerialName("p_app_version") val appVersion: String? = null,
    @SerialName("p_brand") val brand: String? = null,
    @SerialName("p_manufacturer") val manufacturer: String? = null,
    @SerialName("p_model") val model: String? = null,
    @SerialName("p_device_type") val deviceType: String? = null,
    @SerialName("p_os_version") val osVersion: String? = null,
    @SerialName("p_sdk_int") val sdkInt: Int? = null,
    @SerialName("p_app_build_number") val appBuildNumber: Int? = null
)

@Serializable
data class DeviceOnlyRequest(
    @SerialName("p_device_id") val deviceId: String
)

@Serializable
data class DeviceRegisterResponse(
    @SerialName("device_id") val deviceId: String,
    @SerialName("status") val status: String,
    @SerialName("matched_by_phone") val matchedByPhone: Boolean = false,
    @SerialName("registered_at_millis") val registeredAtMillis: Long
)

@Serializable
data class ApiPlayerDto(
    @SerialName("name") val name: String,
    @SerialName("scores") val scores: List<String?> = emptyList()
) {
    fun toMatchPlayer(): MatchPlayer = MatchPlayer(
        name = name,
        scores = scores.map { it?.ifBlank { null } }
    )

    companion object {
        fun fromMatchPlayer(player: MatchPlayer): ApiPlayerDto = ApiPlayerDto(
            name = player.name.trim().take(50).ifEmpty { "Player" },
            scores = player.scores.take(100).map { it?.trim()?.ifBlank { null } }
        )
    }
}

@Serializable
data class CreateMatchRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_target_score") val targetScore: Int,
    @SerialName("p_wrong_show_points") val wrongShowPoints: Int = 50,
    @SerialName("p_date_millis") val dateMillis: Long
)

@Serializable
data class MatchByIdRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_match_id") val matchId: String
)

@Serializable
data class UpdateMatchRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_match_id") val matchId: String,
    @SerialName("p_target_score") val targetScore: Int,
    @SerialName("p_wrong_show_points") val wrongShowPoints: Int,
    @SerialName("p_players") val players: List<ApiPlayerDto>,
    @SerialName("p_is_finished") val isFinished: Boolean = false,
    @SerialName("p_winner_name") val winnerName: String? = null
)

@Serializable
data class FinishMatchRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_match_id") val matchId: String,
    @SerialName("p_wrong_show_points") val wrongShowPoints: Int,
    @SerialName("p_players") val players: List<ApiPlayerDto>,
    @SerialName("p_winner_name") val winnerName: String? = null
)

@Serializable
data class CreateRummyMatchRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_target_score") val targetScore: Int,
    @SerialName("p_wrong_show_points") val wrongShowPoints: Int = 50,
    @SerialName("p_first_drop_points") val firstDropPoints: Int = 20,
    @SerialName("p_next_drop_points") val nextDropPoints: Int = 40,
    @SerialName("p_date_millis") val dateMillis: Long
)

@Serializable
data class UpdateRummyMatchRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_match_id") val matchId: String,
    @SerialName("p_target_score") val targetScore: Int,
    @SerialName("p_wrong_show_points") val wrongShowPoints: Int,
    @SerialName("p_first_drop_points") val firstDropPoints: Int,
    @SerialName("p_next_drop_points") val nextDropPoints: Int,
    @SerialName("p_players") val players: List<ApiPlayerDto>,
    @SerialName("p_is_finished") val isFinished: Boolean = false,
    @SerialName("p_winner_name") val winnerName: String? = null
)

@Serializable
data class FinishRummyMatchRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_match_id") val matchId: String,
    @SerialName("p_wrong_show_points") val wrongShowPoints: Int,
    @SerialName("p_first_drop_points") val firstDropPoints: Int,
    @SerialName("p_next_drop_points") val nextDropPoints: Int,
    @SerialName("p_players") val players: List<ApiPlayerDto>,
    @SerialName("p_winner_name") val winnerName: String? = null
)

@Serializable
data class LeaderboardRequest(
    @SerialName("p_device_id") val deviceId: String,
    @SerialName("p_limit") val limit: Int = 5
)

@Serializable
data class ApiMatchResponse(
    @SerialName("id") val id: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("game_name") val gameName: String = "5 CARDS",
    @SerialName("target_score") val targetScore: Int,
    @SerialName("wrong_show_points") val wrongShowPoints: Int = 50,
    @SerialName("first_drop_points") val firstDropPoints: Int = 20,
    @SerialName("next_drop_points") val nextDropPoints: Int = 40,
    @SerialName("date_millis") val dateMillis: Long,
    @SerialName("players") val players: List<ApiPlayerDto> = emptyList(),
    @SerialName("is_finished") val isFinished: Boolean = false,
    @SerialName("winner_name") val winnerName: String? = null
) {
    fun toGameMatch(): GameMatch = GameMatch(
        id = id,
        gameName = gameName.ifBlank { "5 CARDS" },
        targetScore = targetScore,
        wrongShowPoints = wrongShowPoints,
        firstDropPoints = firstDropPoints,
        nextDropPoints = nextDropPoints,
        dateMillis = dateMillis,
        players = players.map { it.toMatchPlayer() },
        isFinished = isFinished,
        winnerName = winnerName
    )
}

@Serializable
data class DeleteMatchResponse(
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("match_id") val matchId: String
)

@Serializable
data class LeaderboardEntryDto(
    @SerialName("winner_name") val winnerName: String,
    @SerialName("wins") val wins: Int
)
