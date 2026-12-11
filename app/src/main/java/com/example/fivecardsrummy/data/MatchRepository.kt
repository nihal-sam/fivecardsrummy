package com.example.fivecardsrummy.data

import android.content.Context
import android.content.SharedPreferences
import com.example.fivecardsrummy.model.GameMatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MatchRepository(context: Context) {

    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val prefs: SharedPreferences by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _matches = MutableStateFlow<List<GameMatch>>(emptyList())
    val matches: StateFlow<List<GameMatch>> = _matches.asStateFlow()

    private val _selectedVictorySong = MutableStateFlow(0)
    val selectedVictorySong: StateFlow<Int> = _selectedVictorySong.asStateFlow()

    init {
        ioScope.launch {
            _selectedVictorySong.value = prefs.getInt(KEY_VICTORY_SONG, 0)
            _matches.value = loadAllMatchesInternal()
        }
    }

    private fun loadAllMatchesInternal(): List<GameMatch> {
        val raw = prefs.getString(KEY_SAVED_MATCHES, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<GameMatch>>(raw)
                .sortedByDescending { it.dateMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistMatches(list: List<GameMatch>) {
        val sorted = list.sortedByDescending { it.dateMillis }
        _matches.value = sorted
        ioScope.launch {
            val encoded = json.encodeToString(sorted)
            prefs.edit().putString(KEY_SAVED_MATCHES, encoded).apply()
        }
    }

    fun saveMatch(match: GameMatch) {
        val current = _matches.value.toMutableList()
        val index = current.indexOfFirst { it.id == match.id }
        if (index != -1) {
            current[index] = match
        } else {
            current.add(0, match)
        }
        persistMatches(current)
    }

    fun deleteMatch(id: String) {
        val updated = _matches.value.filterNot { it.id == id }
        persistMatches(updated)
    }

    fun getMatchById(id: String): GameMatch? {
        return _matches.value.firstOrNull { it.id == id }
    }

    fun setSelectedVictorySong(index: Int) {
        _selectedVictorySong.value = index
        ioScope.launch {
            prefs.edit().putInt(KEY_VICTORY_SONG, index).apply()
        }
    }

    fun getTopWinners(gameName: String, limit: Int = 5): List<Pair<String, Int>> {
        val targetUpper = gameName.uppercase()
        val counts = mutableMapOf<String, Int>()
        for (match in _matches.value) {
            if (!match.isFinished) continue
            val winner = match.winnerName?.trim()
            if (winner.isNullOrEmpty() || winner.equals("No Winner", ignoreCase = true)) continue
            val matchGameUpper = match.gameName.uppercase()
            val matchesCategory = if (targetUpper == "5 CARDS") {
                matchGameUpper == "5 CARDS" || matchGameUpper == "FIVE CARDS"
            } else {
                matchGameUpper == targetUpper
            }
            if (matchesCategory) {
                counts[winner] = (counts[winner] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }
    }

    companion object {
        private const val PREFS_NAME = "five_card_rummy_prefs"
        private const val KEY_SAVED_MATCHES = "saved_matches"
        private const val KEY_VICTORY_SONG = "selected_victory_song"

        @Volatile
        private var instance: MatchRepository? = null

        fun getInstance(context: Context): MatchRepository {
            return instance ?: synchronized(this) {
                instance ?: MatchRepository(context).also { instance = it }
            }
        }
    }
}
