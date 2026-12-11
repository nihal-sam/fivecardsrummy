package com.example.fivecardsrummy.data

import android.content.Context
import android.util.Log
import com.example.fivecardsrummy.BuildConfig
import com.example.fivecardsrummy.model.ApiPlayerDto
import com.example.fivecardsrummy.model.CreateMatchRequest
import com.example.fivecardsrummy.model.CreateRummyMatchRequest
import com.example.fivecardsrummy.model.DeviceOnlyRequest
import com.example.fivecardsrummy.model.DeviceRegisterRequest
import com.example.fivecardsrummy.model.FinishMatchRequest
import com.example.fivecardsrummy.model.FinishRummyMatchRequest
import com.example.fivecardsrummy.model.GameMatch
import com.example.fivecardsrummy.model.LeaderboardRequest
import com.example.fivecardsrummy.model.LegacyDeviceRegisterRequest
import com.example.fivecardsrummy.model.MatchByIdRequest
import com.example.fivecardsrummy.model.AgentHistoryRequest
import com.example.fivecardsrummy.model.AgentMessageDto
import com.example.fivecardsrummy.model.AgentProfileAndHistoryResponse
import com.example.fivecardsrummy.model.SaveAgentMessageRequest
import com.example.fivecardsrummy.model.UpdateAgentPreferencesRequest
import com.example.fivecardsrummy.model.UpdateMatchRequest
import com.example.fivecardsrummy.model.UpdateRummyMatchRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException

internal interface DeviceIdentityBridge {
    suspend fun resolveLocalDeviceId(): String
    fun collectMetadata(): DeviceMetadata
    fun persistCanonicalId(canonicalId: String)
}

private class AndroidDeviceIdentityBridge(context: Context) : DeviceIdentityBridge {
    private val appContext = context.applicationContext
    override suspend fun resolveLocalDeviceId(): String = DeviceIdProvider.resolveFirebaseDeviceId(appContext)
    override fun collectMetadata(): DeviceMetadata = DeviceIdProvider.collectDeviceMetadata(appContext)
    override fun persistCanonicalId(canonicalId: String) {
        DeviceIdProvider.persistCanonicalDeviceId(appContext, canonicalId)
    }
}

private class ApiNotConfiguredException(message: String) : IllegalStateException(message)

private data class PendingMatchSave(
    val match: GameMatch,
    val isFinishTransition: Boolean,
    val version: Long,
    val onError: ((String) -> Unit)?
)

class FiveCardsRemoteRepository internal constructor(
    private val identityBridge: DeviceIdentityBridge,
    apiProvider: () -> FiveCardsApiService,
    private val supabaseUrlProvider: () -> String = { BuildConfig.SUPABASE_URL },
    private val supabaseAnonKeyProvider: () -> String = { BuildConfig.SUPABASE_ANON_KEY },
    private val logSink: (level: String, msg: String, err: Throwable?) -> Unit = { level, msg, err ->
        when (level) {
            "W" -> Log.w(TAG, msg, err)
            else -> Log.e(TAG, msg, err)
        }
    }
) {
    internal constructor(
        identityBridge: DeviceIdentityBridge,
        api: FiveCardsApiService,
        supabaseUrlProvider: () -> String = { BuildConfig.SUPABASE_URL },
        supabaseAnonKeyProvider: () -> String = { BuildConfig.SUPABASE_ANON_KEY },
        logSink: (level: String, msg: String, err: Throwable?) -> Unit = { level, msg, err ->
            when (level) {
                "W" -> Log.w(TAG, msg, err)
                else -> Log.e(TAG, msg, err)
            }
        }
    ) : this(
        identityBridge = identityBridge,
        apiProvider = { api },
        supabaseUrlProvider = supabaseUrlProvider,
        supabaseAnonKeyProvider = supabaseAnonKeyProvider,
        logSink = logSink
    )

    constructor(context: Context) : this(
        identityBridge = AndroidDeviceIdentityBridge(context),
        apiProvider = { FiveCardsApiService.create() }
    )

    constructor(
        context: Context,
        api: FiveCardsApiService
    ) : this(
        identityBridge = AndroidDeviceIdentityBridge(context),
        apiProvider = { api }
    )

    private val api: FiveCardsApiService by lazy { apiProvider() }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val registrationMutex = Mutex()
    private val syncMutex = Mutex()

    private val pendingLock = Any()
    private val pendingSaves = LinkedHashMap<String, PendingMatchSave>()
    private var saveSequence: Long = 0L

    @Volatile
    private var canonicalDeviceId: String? = null

    @Volatile
    private var isDeviceSynced: Boolean = false

    private val _matches = MutableStateFlow<List<GameMatch>>(emptyList())
    val matches: StateFlow<List<GameMatch>> = _matches.asStateFlow()

    private val _rummyMatches = MutableStateFlow<List<GameMatch>>(emptyList())
    val rummyMatches: StateFlow<List<GameMatch>> = _rummyMatches.asStateFlow()

    private fun GameMatch.isRummyMatch(): Boolean =
        gameName.equals("RUMMY", ignoreCase = true)

    /**
     * Coalesces rapid edits per match and persists on an application-scoped background
     * coroutine so saves never cancel on navigation and older edits can never overwrite
     * newer edits out of order.
     */
    fun enqueueMatchSave(
        match: GameMatch,
        isFinishTransition: Boolean = false,
        onError: ((String) -> Unit)? = null
    ) {
        if (match.isRummyMatch()) {
            upsertLocalRummyCache(match)
        } else {
            upsertLocalCache(match)
        }

        synchronized(pendingLock) {
            saveSequence++
            val existing = pendingSaves[match.id]
            val mergedFinish = if (!match.isFinished) {
                false
            } else {
                isFinishTransition || (existing?.isFinishTransition == true)
            }
            pendingSaves[match.id] = PendingMatchSave(
                match = match,
                isFinishTransition = mergedFinish,
                version = saveSequence,
                onError = onError ?: existing?.onError
            )
        }

        repoScope.launch {
            syncMutex.withLock {
                flushPendingSavesLocked()
            }
        }
    }

    /**
     * Drains all queued match saves in strict latest-version order while holding [syncMutex].
     */
    private suspend fun flushPendingSavesLocked() {
        while (true) {
            val next = synchronized(pendingLock) {
                val entry = pendingSaves.entries.firstOrNull() ?: return@synchronized null
                pendingSaves.remove(entry.key)
                entry.value
            } ?: break

            val isRummy = next.match.isRummyMatch()
            val result = when {
                isRummy && next.isFinishTransition -> finishRummyMatchInternal(next.match, next.version)
                isRummy -> updateRummyMatchInternal(next.match, next.version)
                next.isFinishTransition -> finishMatchInternal(next.match, next.version)
                else -> updateMatchInternal(next.match, next.version)
            }

            result.onFailure { err ->
                // Only surface error if a newer save for the same match isn't already queued
                val hasNewerQueued = synchronized(pendingLock) { pendingSaves.containsKey(next.match.id) }
                if (!hasNewerQueued) {
                    next.onError?.invoke(err.localizedMessage ?: "Unable to sync changes right now.")
                }
            }
        }
    }

    private fun hasNewerPendingSave(matchId: String, version: Long): Boolean {
        return synchronized(pendingLock) {
            val pending = pendingSaves[matchId]
            pending != null && pending.version > version
        }
    }

    suspend fun registerDeviceSilently(): Result<String> {
        return registrationMutex.withLock {
            try {
                requireSupabaseConfigured()
                val localDeviceId = identityBridge.resolveLocalDeviceId()
                val meta = identityBridge.collectMetadata()
                val response = try {
                    api.registerDevice(
                        DeviceRegisterRequest(
                            deviceId = localDeviceId,
                            platform = "android",
                            appVersion = meta.appVersion,
                            brand = meta.brand,
                            manufacturer = meta.manufacturer,
                            model = meta.model,
                            phoneName = meta.phoneName,
                            deviceType = meta.deviceType,
                            osVersion = meta.osVersion,
                            sdkInt = meta.sdkInt,
                            appBuildNumber = meta.appBuildNumber
                        )
                    )
                } catch (httpErr: HttpException) {
                    if (httpErr.code() == 404) {
                        api.registerDeviceLegacy(
                            LegacyDeviceRegisterRequest(
                                deviceId = localDeviceId,
                                platform = "android",
                                appVersion = meta.appVersion,
                                brand = meta.brand,
                                manufacturer = meta.manufacturer,
                                model = meta.model,
                                deviceType = meta.deviceType,
                                osVersion = meta.osVersion,
                                sdkInt = meta.sdkInt,
                                appBuildNumber = meta.appBuildNumber
                            )
                        )
                    } else {
                        throw httpErr
                    }
                }

                val resolvedId = response.deviceId.trim().ifEmpty { localDeviceId }
                canonicalDeviceId = resolvedId
                isDeviceSynced = true
                identityBridge.persistCanonicalId(resolvedId)
                Result.success(resolvedId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("W", "Silent device registration deferred: ${extractLogDetail(e)}", null)
                Result.failure(formatUserFriendlyException(e, "Unable to connect right now."))
            }
        }
    }

    private suspend fun resolveCanonicalDeviceId(): String {
        val cached = canonicalDeviceId
        if (isDeviceSynced && !cached.isNullOrBlank()) {
            return cached
        }
        val registered = registerDeviceSilently().getOrNull()
        if (!registered.isNullOrBlank()) {
            return registered
        }
        return canonicalDeviceId ?: identityBridge.resolveLocalDeviceId()
    }

    suspend fun fetchMatches(): Result<List<GameMatch>> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val list = api.listMatches(DeviceOnlyRequest(deviceId))
                    .map { it.toGameMatch() }
                    .sortedByDescending { it.dateMillis }
                _matches.value = list
                Result.success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to fetch matches: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Unable to load 5 Cards matches. Please try again.")
                )
            }
        }
    }

    suspend fun createMatch(targetScore: Int): Result<GameMatch> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val created = api.createMatch(
                    CreateMatchRequest(
                        deviceId = deviceId,
                        targetScore = targetScore.coerceIn(1, 100000),
                        wrongShowPoints = 50,
                        dateMillis = System.currentTimeMillis()
                    )
                ).toGameMatch()
                _matches.value = (listOf(created) + _matches.value.filterNot { it.id == created.id })
                    .sortedByDescending { it.dateMillis }
                Result.success(created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to create match: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Could not create match. Please try again.")
                )
            }
        }
    }

    suspend fun getMatch(matchId: String, isRummy: Boolean = false): Result<GameMatch> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val request = MatchByIdRequest(deviceId = deviceId, matchId = matchId)
                val match = if (isRummy) {
                    api.getRummyMatch(request).toGameMatch().also { upsertLocalRummyCache(it) }
                } else {
                    api.getMatch(request).toGameMatch().also { upsertLocalCache(it) }
                }
                Result.success(match)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to load match $matchId: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Could not open match. Please try again.")
                )
            }
        }
    }

    suspend fun updateMatch(match: GameMatch): Result<GameMatch> {
        return syncMutex.withLock {
            val version = synchronized(pendingLock) {
                pendingSaves.remove(match.id)
                ++saveSequence
            }
            if (match.isRummyMatch()) {
                updateRummyMatchInternal(match, version)
            } else {
                updateMatchInternal(match, version)
            }
        }
    }

    private suspend fun updateMatchInternal(match: GameMatch, version: Long): Result<GameMatch> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val updated = api.updateMatch(
                UpdateMatchRequest(
                    deviceId = deviceId,
                    matchId = match.id,
                    targetScore = match.targetScore.coerceIn(1, 100000),
                    wrongShowPoints = match.wrongShowPoints.coerceIn(0, 1000),
                    players = match.players.take(15).map { ApiPlayerDto.fromMatchPlayer(it) },
                    isFinished = match.isFinished,
                    winnerName = match.winnerName?.trim()?.take(60)?.ifBlank { null }
                )
            ).toGameMatch()
            if (!hasNewerPendingSave(match.id, version)) {
                upsertLocalCache(updated)
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("E", "Failed to update match ${match.id}: ${extractLogDetail(e)}", e)
            Result.failure(
                formatUserFriendlyException(e, "Could not save match changes. Please try again.")
            )
        }
    }

    suspend fun finishMatch(match: GameMatch): Result<GameMatch> {
        return syncMutex.withLock {
            val version = synchronized(pendingLock) {
                pendingSaves.remove(match.id)
                ++saveSequence
            }
            if (match.isRummyMatch()) {
                finishRummyMatchInternal(match, version)
            } else {
                finishMatchInternal(match, version)
            }
        }
    }

    private suspend fun finishMatchInternal(match: GameMatch, version: Long): Result<GameMatch> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val finished = api.finishMatch(
                FinishMatchRequest(
                    deviceId = deviceId,
                    matchId = match.id,
                    wrongShowPoints = match.wrongShowPoints.coerceIn(0, 1000),
                    players = match.players.take(15).map { ApiPlayerDto.fromMatchPlayer(it) },
                    winnerName = match.winnerName?.trim()?.take(60)?.ifBlank { "No Winner" } ?: "No Winner"
                )
            ).toGameMatch()
            if (!hasNewerPendingSave(match.id, version)) {
                upsertLocalCache(finished)
            }
            Result.success(finished)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("E", "Failed to finish match ${match.id}: ${extractLogDetail(e)}", e)
            Result.failure(
                formatUserFriendlyException(e, "Could not save finished match. Please try again.")
            )
        }
    }

    suspend fun deleteMatch(matchId: String): Result<Unit> {
        synchronized(pendingLock) {
            pendingSaves.remove(matchId)
        }
        return syncMutex.withLock {
            synchronized(pendingLock) {
                pendingSaves.remove(matchId)
            }
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                api.deleteMatch(MatchByIdRequest(deviceId = deviceId, matchId = matchId))
                _matches.value = _matches.value.filterNot { it.id == matchId }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to delete match $matchId: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Could not delete match. Please try again.")
                )
            }
        }
    }

    suspend fun fetchLeaderboard(limit: Int = 5): Result<List<Pair<String, Int>>> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val rows = api.getLeaderboard(
                    LeaderboardRequest(deviceId = deviceId, limit = limit)
                ).map { it.winnerName to it.wins }
                Result.success(rows)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to fetch leaderboard: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Unable to load Most Wins right now.")
                )
            }
        }
    }

    // Rummy Remote API Operations ------------------------------------------------

    suspend fun fetchRummyMatches(): Result<List<GameMatch>> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val list = api.listRummyMatches(DeviceOnlyRequest(deviceId))
                    .map { it.toGameMatch() }
                    .sortedByDescending { it.dateMillis }
                _rummyMatches.value = list
                Result.success(list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to fetch Rummy matches: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Unable to load Rummy matches. Please try again.")
                )
            }
        }
    }

    suspend fun createRummyMatch(targetScore: Int): Result<GameMatch> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val created = api.createRummyMatch(
                    CreateRummyMatchRequest(
                        deviceId = deviceId,
                        targetScore = targetScore.coerceIn(1, 100000),
                        wrongShowPoints = 50,
                        firstDropPoints = 20,
                        nextDropPoints = 40,
                        dateMillis = System.currentTimeMillis()
                    )
                ).toGameMatch()
                _rummyMatches.value = (listOf(created) + _rummyMatches.value.filterNot { it.id == created.id })
                    .sortedByDescending { it.dateMillis }
                Result.success(created)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to create Rummy match: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Could not create match. Please try again.")
                )
            }
        }
    }

    private suspend fun updateRummyMatchInternal(match: GameMatch, version: Long): Result<GameMatch> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val updated = api.updateRummyMatch(
                UpdateRummyMatchRequest(
                    deviceId = deviceId,
                    matchId = match.id,
                    targetScore = match.targetScore.coerceIn(1, 100000),
                    wrongShowPoints = match.wrongShowPoints.coerceIn(0, 1000),
                    firstDropPoints = match.firstDropPoints.coerceIn(0, 1000),
                    nextDropPoints = match.nextDropPoints.coerceIn(0, 1000),
                    players = match.players.take(15).map { ApiPlayerDto.fromMatchPlayer(it) },
                    isFinished = match.isFinished,
                    winnerName = match.winnerName?.trim()?.take(60)?.ifBlank { null }
                )
            ).toGameMatch()
            if (!hasNewerPendingSave(match.id, version)) {
                upsertLocalRummyCache(updated)
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("E", "Failed to update Rummy match ${match.id}: ${extractLogDetail(e)}", e)
            Result.failure(
                formatUserFriendlyException(e, "Could not save match changes. Please try again.")
            )
        }
    }

    private suspend fun finishRummyMatchInternal(match: GameMatch, version: Long): Result<GameMatch> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val finished = api.finishRummyMatch(
                FinishRummyMatchRequest(
                    deviceId = deviceId,
                    matchId = match.id,
                    wrongShowPoints = match.wrongShowPoints.coerceIn(0, 1000),
                    firstDropPoints = match.firstDropPoints.coerceIn(0, 1000),
                    nextDropPoints = match.nextDropPoints.coerceIn(0, 1000),
                    players = match.players.take(15).map { ApiPlayerDto.fromMatchPlayer(it) },
                    winnerName = match.winnerName?.trim()?.take(60)?.ifBlank { "No Winner" } ?: "No Winner"
                )
            ).toGameMatch()
            if (!hasNewerPendingSave(match.id, version)) {
                upsertLocalRummyCache(finished)
            }
            Result.success(finished)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("E", "Failed to finish Rummy match ${match.id}: ${extractLogDetail(e)}", e)
            Result.failure(
                formatUserFriendlyException(e, "Could not save finished match. Please try again.")
            )
        }
    }

    suspend fun deleteRummyMatch(matchId: String): Result<Unit> {
        synchronized(pendingLock) {
            pendingSaves.remove(matchId)
        }
        return syncMutex.withLock {
            synchronized(pendingLock) {
                pendingSaves.remove(matchId)
            }
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                api.deleteRummyMatch(MatchByIdRequest(deviceId = deviceId, matchId = matchId))
                _rummyMatches.value = _rummyMatches.value.filterNot { it.id == matchId }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to delete Rummy match $matchId: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Could not delete match. Please try again.")
                )
            }
        }
    }

    suspend fun fetchRummyLeaderboard(limit: Int = 5): Result<List<Pair<String, Int>>> {
        return syncMutex.withLock {
            flushPendingSavesLocked()
            try {
                requireSupabaseConfigured()
                val deviceId = resolveCanonicalDeviceId()
                val rows = api.getRummyLeaderboard(
                    LeaderboardRequest(deviceId = deviceId, limit = limit)
                ).map { it.winnerName to it.wins }
                Result.success(rows)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logSink("E", "Failed to fetch Rummy leaderboard: ${extractLogDetail(e)}", e)
                Result.failure(
                    formatUserFriendlyException(e, "Unable to load Rummy Most Wins right now.")
                )
            }
        }
    }

    suspend fun fetchAgentProfileAndHistory(limit: Int = 30): Result<AgentProfileAndHistoryResponse> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val response = api.getAgentProfileAndHistory(
                AgentHistoryRequest(deviceId = deviceId, limit = limit.coerceIn(1, 60))
            )
            Result.success(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("W", "Agent history sync unavailable: ${extractLogDetail(e)}", null)
            Result.failure(formatUserFriendlyException(e, "Unable to load assistant history."))
        }
    }

    suspend fun saveAgentMessage(
        role: String,
        content: String,
        actionTag: String? = null,
        createdAtMillis: Long = System.currentTimeMillis()
    ): Result<AgentMessageDto> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val saved = api.saveAgentMessage(
                SaveAgentMessageRequest(
                    deviceId = deviceId,
                    role = role,
                    content = content.trim().take(2000),
                    actionTag = actionTag?.take(64),
                    createdAtMillis = createdAtMillis
                )
            )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("W", "Agent message save skipped: ${extractLogDetail(e)}", null)
            Result.failure(formatUserFriendlyException(e, "Unable to sync message."))
        }
    }

    suspend fun updateAgentPreferences(
        voiceWakeEnabled: Boolean,
        autoSpeakEnabled: Boolean
    ): Result<AgentProfileAndHistoryResponse> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val updated = api.updateAgentPreferences(
                UpdateAgentPreferencesRequest(
                    deviceId = deviceId,
                    voiceWakeEnabled = voiceWakeEnabled,
                    autoSpeakEnabled = autoSpeakEnabled
                )
            )
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("W", "Agent preferences sync skipped: ${extractLogDetail(e)}", null)
            Result.failure(formatUserFriendlyException(e, "Unable to save preferences."))
        }
    }

    suspend fun clearAgentHistory(): Result<Boolean> {
        return try {
            requireSupabaseConfigured()
            val deviceId = resolveCanonicalDeviceId()
            val response = api.clearAgentHistory(DeviceOnlyRequest(deviceId))
            Result.success(response.cleared)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSink("W", "Agent history clear skipped: ${extractLogDetail(e)}", null)
            Result.failure(formatUserFriendlyException(e, "Unable to clear history."))
        }
    }

    private fun requireSupabaseConfigured() {
        val url = supabaseUrlProvider().trim().removeSurrounding("\"").removeSurrounding("'").trim()
        val key = supabaseAnonKeyProvider().trim().removeSurrounding("\"").removeSurrounding("'").trim()
        if (!url.startsWith("https://") && !url.startsWith("http://localhost") && !url.startsWith("http://127.0.0.1")) {
            throw ApiNotConfiguredException("Cloud sync is not configured yet.")
        }
        if (key.isBlank() || key == "YOUR_SUPABASE_ANON_KEY") {
            throw ApiNotConfiguredException("Cloud sync is not configured yet.")
        }
    }

    private fun extractLogDetail(e: Exception): String {
        if (e is HttpException) {
            val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
            return "HTTP ${e.code()}: ${body.take(300)}"
        }
        return e.localizedMessage ?: e.javaClass.simpleName
    }

    /**
     * Never expose raw SQL, Postgres, or PostgREST technical errors to the mobile UI.
     */
    private fun formatUserFriendlyException(e: Exception, fallback: String): Exception {
        return when (e) {
            is ApiNotConfiguredException -> IllegalStateException(e.message ?: "Cloud sync is not configured yet.", e)
            is IOException -> IllegalStateException("Network unavailable. Check your internet connection.", e)
            is HttpException -> when (e.code()) {
                401, 403 -> IllegalStateException("Unable to authenticate with server.", e)
                404 -> IllegalStateException("Server sync needs an update. Please try again.", e)
                in 500..599 -> IllegalStateException("Server is temporarily busy. Please try again.", e)
                else -> IllegalStateException(fallback, e)
            }
            else -> IllegalStateException(fallback, e)
        }
    }

    private fun upsertLocalCache(match: GameMatch) {
        val current = _matches.value.toMutableList()
        val idx = current.indexOfFirst { it.id == match.id }
        if (idx >= 0) {
            current[idx] = match
        } else {
            current.add(0, match)
        }
        _matches.value = current.sortedByDescending { it.dateMillis }
    }

    private fun upsertLocalRummyCache(match: GameMatch) {
        val current = _rummyMatches.value.toMutableList()
        val idx = current.indexOfFirst { it.id == match.id }
        if (idx >= 0) {
            current[idx] = match
        } else {
            current.add(0, match)
        }
        _rummyMatches.value = current.sortedByDescending { it.dateMillis }
    }

    companion object {
        private const val TAG = "FiveCardsRemoteRepo"

        @Volatile
        private var instance: FiveCardsRemoteRepository? = null

        fun getInstance(context: Context): FiveCardsRemoteRepository {
            return instance ?: synchronized(this) {
                instance ?: FiveCardsRemoteRepository(context).also { instance = it }
            }
        }
    }
}
