package com.example.fivecardsrummy.model

import androidx.annotation.RawRes
import com.example.fivecardsrummy.R
import kotlinx.serialization.Serializable

@Serializable
data class MatchPlayer(
    val name: String,
    val scores: List<String?> = emptyList()
) {
    fun totalScore(
        wrongShowPoints: Int = 50,
        firstDropPoints: Int = 20,
        nextDropPoints: Int = 40
    ): Int {
        var total = 0
        for (s in scores) {
            val trimmed = s?.trim() ?: continue
            if (trimmed.isEmpty()) continue
            val upper = trimmed.uppercase()
            total += when (upper) {
                "S" -> 0
                "WS" -> wrongShowPoints
                "FD" -> firstDropPoints
                "ND" -> nextDropPoints
                else -> trimmed.toIntOrNull() ?: 0
            }
        }
        return total
    }
}

@Serializable
data class GameMatch(
    val id: String,
    val gameName: String,
    val targetScore: Int,
    val wrongShowPoints: Int = 50,
    val firstDropPoints: Int = 20,
    val nextDropPoints: Int = 40,
    val dateMillis: Long,
    val players: List<MatchPlayer> = emptyList(),
    val isFinished: Boolean = false,
    val winnerName: String? = null
)

data class VictoryTrack(
    val index: Int,
    val title: String,
    @RawRes val rawResId: Int,
    val startSec: Int,
    val durationSec: Int
)

object VictoryTracks {
    val all = listOf(
        VictoryTrack(
            index = 0,
            title = "Victory Song 1",
            rawResId = R.raw.victory_song,
            startSec = 26,
            durationSec = 20
        ),
        VictoryTrack(
            index = 1,
            title = "Victory Song 2",
            rawResId = R.raw.victory_song,
            startSec = 99,
            durationSec = 16
        ),
        VictoryTrack(
            index = 2,
            title = "Intro Theme",
            rawResId = R.raw.intro_audio,
            startSec = 0,
            durationSec = 15
        )
    )

    fun getOrDefault(index: Int): VictoryTrack = all.getOrElse(index) { all.first() }
}
