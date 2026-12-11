package com.example.fivecardsrummy.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fivecardsrummy.data.DeviceIdProvider
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.model.GameMatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface FiveCardsUiState<out T> {
    data object Loading : FiveCardsUiState<Nothing>
    data class Success<T>(val data: T) : FiveCardsUiState<T>
    data class Error(val message: String) : FiveCardsUiState<Nothing>
}

class FiveCardsViewModel(
    private val repository: FiveCardsRemoteRepository,
    val deviceId: String
) : ViewModel() {

    private val _matchesState = MutableStateFlow<FiveCardsUiState<List<GameMatch>>>(FiveCardsUiState.Loading)
    val matchesState: StateFlow<FiveCardsUiState<List<GameMatch>>> = _matchesState.asStateFlow()

    private val _rummyMatchesState = MutableStateFlow<FiveCardsUiState<List<GameMatch>>>(FiveCardsUiState.Loading)
    val rummyMatchesState: StateFlow<FiveCardsUiState<List<GameMatch>>> = _rummyMatchesState.asStateFlow()

    private val _leaderboardState = MutableStateFlow<FiveCardsUiState<List<Pair<String, Int>>>>(FiveCardsUiState.Loading)
    val leaderboardState: StateFlow<FiveCardsUiState<List<Pair<String, Int>>>> = _leaderboardState.asStateFlow()

    private val _rummyLeaderboardState = MutableStateFlow<FiveCardsUiState<List<Pair<String, Int>>>>(FiveCardsUiState.Loading)
    val rummyLeaderboardState: StateFlow<FiveCardsUiState<List<Pair<String, Int>>>> = _rummyLeaderboardState.asStateFlow()

    // Pair<message, isError>
    private val _snackbarMessage = MutableStateFlow<Pair<String, Boolean>?>(null)
    val snackbarMessage: StateFlow<Pair<String, Boolean>?> = _snackbarMessage.asStateFlow()

    private val _isCreating = MutableStateFlow(false)
    val isCreating: StateFlow<Boolean> = _isCreating.asStateFlow()

    private val _isCreatingRummy = MutableStateFlow(false)
    val isCreatingRummy: StateFlow<Boolean> = _isCreatingRummy.asStateFlow()

    private var isRefreshingFiveCards = false
    private var isRefreshingRummy = false
    private val deletingMatchIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.matches.collect { cached ->
                if (_matchesState.value is FiveCardsUiState.Success) {
                    _matchesState.value = FiveCardsUiState.Success(cached)
                }
            }
        }
        viewModelScope.launch {
            repository.rummyMatches.collect { cached ->
                if (_rummyMatchesState.value is FiveCardsUiState.Success) {
                    _rummyMatchesState.value = FiveCardsUiState.Success(cached)
                }
            }
        }
        refreshMatches()
        refreshRummyMatches()
    }

    fun refreshMatches(showLoadingIfEmpty: Boolean = _matchesState.value !is FiveCardsUiState.Success) {
        if (isRefreshingFiveCards) return
        isRefreshingFiveCards = true
        if (showLoadingIfEmpty) {
            _matchesState.value = FiveCardsUiState.Loading
        }
        viewModelScope.launch {
            try {
                val result = repository.fetchMatches()
                result.onSuccess { list ->
                    _matchesState.value = FiveCardsUiState.Success(list)
                }.onFailure { err ->
                    val message = err.localizedMessage ?: "Unable to connect right now. Please try again."
                    if (_matchesState.value !is FiveCardsUiState.Success) {
                        _matchesState.value = FiveCardsUiState.Error(message)
                    } else {
                        _snackbarMessage.value = message to true
                    }
                }
            } finally {
                isRefreshingFiveCards = false
            }
        }
    }

    fun refreshRummyMatches(showLoadingIfEmpty: Boolean = _rummyMatchesState.value !is FiveCardsUiState.Success) {
        if (isRefreshingRummy) return
        isRefreshingRummy = true
        if (showLoadingIfEmpty) {
            _rummyMatchesState.value = FiveCardsUiState.Loading
        }
        viewModelScope.launch {
            try {
                val result = repository.fetchRummyMatches()
                result.onSuccess { list ->
                    _rummyMatchesState.value = FiveCardsUiState.Success(list)
                }.onFailure { err ->
                    val message = err.localizedMessage ?: "Unable to connect right now. Please try again."
                    if (_rummyMatchesState.value !is FiveCardsUiState.Success) {
                        _rummyMatchesState.value = FiveCardsUiState.Error(message)
                    } else {
                        _snackbarMessage.value = message to true
                    }
                }
            } finally {
                isRefreshingRummy = false
            }
        }
    }

    fun refreshLeaderboard() {
        _leaderboardState.value = FiveCardsUiState.Loading
        viewModelScope.launch {
            val result = repository.fetchLeaderboard(limit = 5)
            result.onSuccess { list ->
                _leaderboardState.value = FiveCardsUiState.Success(list)
            }.onFailure { err ->
                _leaderboardState.value = FiveCardsUiState.Error(
                    err.localizedMessage ?: "Unable to load 5 Cards Most Wins right now."
                )
            }
        }
    }

    fun refreshRummyLeaderboard() {
        _rummyLeaderboardState.value = FiveCardsUiState.Loading
        viewModelScope.launch {
            val result = repository.fetchRummyLeaderboard(limit = 5)
            result.onSuccess { list ->
                _rummyLeaderboardState.value = FiveCardsUiState.Success(list)
            }.onFailure { err ->
                _rummyLeaderboardState.value = FiveCardsUiState.Error(
                    err.localizedMessage ?: "Unable to load Rummy Most Wins right now."
                )
            }
        }
    }

    fun clearSnackbarMessage() {
        _snackbarMessage.value = null
    }

    fun createMatch(targetScore: Int, onCreated: (GameMatch) -> Unit) {
        if (_isCreating.value) return
        _isCreating.value = true
        viewModelScope.launch {
            val result = repository.createMatch(targetScore)
            _isCreating.value = false
            result.onSuccess { match ->
                _matchesState.value = FiveCardsUiState.Success(repository.matches.value)
                onCreated(match)
            }.onFailure { err ->
                _snackbarMessage.value = (err.localizedMessage ?: "Could not create 5 Cards match. Please try again.") to true
            }
        }
    }

    fun createRummyMatch(targetScore: Int, onCreated: (GameMatch) -> Unit) {
        if (_isCreatingRummy.value) return
        _isCreatingRummy.value = true
        viewModelScope.launch {
            val result = repository.createRummyMatch(targetScore)
            _isCreatingRummy.value = false
            result.onSuccess { match ->
                _rummyMatchesState.value = FiveCardsUiState.Success(repository.rummyMatches.value)
                onCreated(match)
            }.onFailure { err ->
                _snackbarMessage.value = (err.localizedMessage ?: "Could not create Rummy match. Please try again.") to true
            }
        }
    }

    fun deleteMatch(matchId: String) {
        if (!deletingMatchIds.add(matchId)) return
        viewModelScope.launch {
            try {
                val result = repository.deleteMatch(matchId)
                result.onSuccess {
                    _matchesState.value = FiveCardsUiState.Success(repository.matches.value)
                    _snackbarMessage.value = "Match deleted!" to false
                }.onFailure { err ->
                    _snackbarMessage.value = (err.localizedMessage ?: "Could not delete match. Please try again.") to true
                }
            } finally {
                deletingMatchIds.remove(matchId)
            }
        }
    }

    fun deleteRummyMatch(matchId: String) {
        if (!deletingMatchIds.add(matchId)) return
        viewModelScope.launch {
            try {
                val result = repository.deleteRummyMatch(matchId)
                result.onSuccess {
                    _rummyMatchesState.value = FiveCardsUiState.Success(repository.rummyMatches.value)
                    _snackbarMessage.value = "Match deleted!" to false
                }.onFailure { err ->
                    _snackbarMessage.value = (err.localizedMessage ?: "Could not delete match. Please try again.") to true
                }
            } finally {
                deletingMatchIds.remove(matchId)
            }
        }
    }

    companion object {
        fun factory() = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                FiveCardsViewModel(
                    repository = FiveCardsRemoteRepository.getInstance(app),
                    deviceId = DeviceIdProvider.getCachedOrLocalDeviceId(app)
                )
            }
        }
    }
}
