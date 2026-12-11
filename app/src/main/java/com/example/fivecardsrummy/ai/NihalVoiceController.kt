package com.example.fivecardsrummy.ai

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

enum class NihalVoiceMode {
    IDLE,
    WAKE_LISTENING,
    COMMAND_LISTENING,
    SPEAKING,
    UNAVAILABLE
}

/**
 * Foreground-only voice wake-word ("Hey Nihal" / "Hi Nihal"), push-to-talk speech capture,
 * and spoken reply controller for the Nihal AI agent.
 *
 * Uses strict session-ID isolation, clean SpeechRecognizer teardown cooldowns, partial-result
 * wake debouncing, health watchdogs, and half-duplex TTS coordination so the mic stays
 * reliably always-listening without ERROR_RECOGNIZER_BUSY or silent stalls.
 */
class NihalVoiceController(
    context: Context,
    private val onWakeGreetingOnly: () -> Unit,
    private val onSpokenCommand: (commandText: String, triggeredByWake: Boolean) -> Unit,
    private val onStopRequested: () -> Unit = {},
    private val onCommandSessionTimedOut: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _voiceMode = MutableStateFlow(NihalVoiceMode.IDLE)
    val voiceMode: StateFlow<NihalVoiceMode> = _voiceMode.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private var recognizer: SpeechRecognizer? = null
    private var recognizerIsOnDevice = false
    private var disableOnDeviceForSession = false

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitFailed = false
    private var pendingSpeech: Pair<String, Boolean>? = null

    private var isForeground = true
    private var wakeEnabled = false
    private var permissionGranted = false
    private var autoListenAfterSpeech = false
    private var released = false

    private var activeSessionId: Long = 0L
    private var sessionInProgress = false
    private var sessionForCommand = false
    private var lastPartialTranscript = ""
    private var speechStartedInSession = false
    private var lastDestroyElapsedMs = 0L

    private var consecutiveWakeErrors = 0
    private var consecutiveOnDeviceTimeouts = 0
    private var commandRetryCount = 0
    private var commandSilenceRetryCount = 0

    private val bgExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile
    private var cachedSpeechAvail: Boolean? = null

    @Volatile
    private var cachedOnDeviceAvail: Boolean? = null

    private var scheduledStartTask: Runnable? = null
    private var sessionWatchdogTask: Runnable? = null
    private var endOfSpeechWatchdogTask: Runnable? = null
    private var pureWakeDebounceTask: Runnable? = null
    private var ttsWatchdogTask: Runnable? = null

    init {
        bgExecutor.execute {
            if (released) return@execute
            cachedSpeechAvail = runCatching {
                SpeechRecognizer.isRecognitionAvailable(appContext)
            }.getOrDefault(false)
            cachedOnDeviceAvail = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching {
                    SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
                }.getOrDefault(false)
        }
        mainHandler.post {
            if (!released) {
                initTextToSpeech()
            }
        }
    }

    private fun initTextToSpeech() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    if (released) return@post
                    ttsReady = (status == TextToSpeech.SUCCESS)
                    ttsInitFailed = !ttsReady
                    if (ttsReady) {
                        runCatching {
                            val usage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                AudioAttributes.USAGE_ASSISTANT
                            } else {
                                AudioAttributes.USAGE_MEDIA
                            }
                            tts?.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(usage)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                            tts?.setSpeechRate(1.12f)
                            tts?.setPitch(0.92f)
                            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    mainHandler.post {
                                        if (!released) {
                                            _voiceMode.value = NihalVoiceMode.SPEAKING
                                        }
                                    }
                                }

                                override fun onDone(utteranceId: String?) {
                                    mainHandler.post { handleSpeechFinished() }
                                }

                                @Suppress("OVERRIDE_DEPRECATION")
                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    mainHandler.post { handleSpeechFinished() }
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    mainHandler.post { handleSpeechFinished() }
                                }
                            })
                            selectJarvisVoiceAsync(tts)
                        }
                        val queued = pendingSpeech
                        pendingSpeech = null
                        if (queued != null) {
                            speak(queued.first, queued.second)
                        }
                    } else {
                        val queued = pendingSpeech
                        pendingSpeech = null
                        if (queued != null) {
                            autoListenAfterSpeech = queued.second
                            handleSpeechFinished()
                        }
                    }
                }
            }
        }.onFailure {
            ttsInitFailed = true
        }
    }

    /**
     * Scans & scores device TTS voices on a background thread (avoiding synchronous
     * Binder IPC stalls on the main thread), then applies the British English Jarvis voice.
     */
    private fun selectJarvisVoiceAsync(engine: TextToSpeech?) {
        engine ?: return
        bgExecutor.execute {
            if (released) return@execute
            val voices = runCatching { engine.voices }.getOrNull().orEmpty()
            val preferred = if (voices.isEmpty()) {
                null
            } else {
                voices
                    .asSequence()
                    .filter { !it.isNetworkConnectionRequired || it.quality >= Voice.QUALITY_NORMAL }
                    .sortedByDescending { voice ->
                        var score = 0
                        val name = voice.name.lowercase()
                        val lang = voice.locale.toLanguageTag().lowercase()
                        if (lang.startsWith("en-gb")) score += 100
                        else if (lang.startsWith("en-us") || lang.startsWith("en-au")) score += 40
                        else if (lang.startsWith("en")) score += 20

                        if (name.contains("rjs") || name.contains("gbd") || name.contains("male") ||
                            name.contains("iom") || name.contains("iol") || name.contains("tpd")
                        ) {
                            score += 60
                        }
                        if (!voice.isNetworkConnectionRequired) score += 25
                        if (voice.quality >= Voice.QUALITY_HIGH) score += 20
                        score
                    }
                    .firstOrNull()
            }

            mainHandler.post {
                if (released || !ttsReady) return@post
                runCatching {
                    if (preferred != null) {
                        engine.voice = preferred
                    } else {
                        engine.language = Locale.UK
                    }
                }
            }
        }
    }

    private fun handleSpeechFinished() {
        clearTtsWatchdog()
        if (released) return
        val shouldListen = autoListenAfterSpeech
        autoListenAfterSpeech = false
        if (_voiceMode.value == NihalVoiceMode.SPEAKING) {
            _voiceMode.value = NihalVoiceMode.IDLE
        }
        if (shouldListen && isForeground && permissionGranted) {
            // Brief settle delay so speaker echo fades before mic opens
            scheduleRecognition(commandMode = true, delayMs = POST_TTS_DELAY_MS, forceFresh = true)
        } else {
            scheduleWakeIfEligible(delayMs = POST_TTS_DELAY_MS)
        }
    }

    fun updateEnvironment(
        isForeground: Boolean,
        wakeEnabled: Boolean,
        permissionGranted: Boolean
    ) {
        mainHandler.post {
            if (released) return@post
            this.isForeground = isForeground
            this.wakeEnabled = wakeEnabled
            this.permissionGranted = permissionGranted

            if (!isForeground || !permissionGranted) {
                pendingSpeech = null
                cancelScheduledStarts()
                teardownRecognizer(destroyInstance = true)
                if (!isForeground) {
                    clearTtsWatchdog()
                    if (ttsReady) {
                        runCatching { tts?.stop() }
                    }
                    autoListenAfterSpeech = false
                }
                _voiceMode.value = NihalVoiceMode.IDLE
                return@post
            }

            if (_voiceMode.value == NihalVoiceMode.SPEAKING ||
                _voiceMode.value == NihalVoiceMode.COMMAND_LISTENING ||
                (sessionInProgress && sessionForCommand)
            ) {
                return@post
            }

            if (wakeEnabled) {
                if (!sessionInProgress && scheduledStartTask == null) {
                    consecutiveWakeErrors = 0
                    scheduleWakeIfEligible(delayMs = 250L)
                }
            } else {
                cancelScheduledStarts()
                if (!sessionForCommand) {
                    teardownRecognizer(destroyInstance = true)
                    _voiceMode.value = NihalVoiceMode.IDLE
                }
            }
        }
    }

    fun startCommandListening() {
        mainHandler.post {
            if (released || !isForeground || !permissionGranted) return@post
            pendingSpeech = null
            autoListenAfterSpeech = false
            clearTtsWatchdog()
            if (ttsReady) {
                runCatching { tts?.stop() }
            }
            cancelScheduledStarts()
            commandRetryCount = 0
            commandSilenceRetryCount = 0

            val hadActiveSession = sessionInProgress || recognizer != null
            if (hadActiveSession) {
                teardownRecognizer(destroyInstance = true)
            }
            val delay = if (hadActiveSession) TEARDOWN_RECREATE_DELAY_MS else 60L
            scheduleRecognition(commandMode = true, delayMs = delay, forceFresh = true)
        }
    }

    fun stopCommandListening() {
        mainHandler.post {
            if (released) return@post
            if (_voiceMode.value == NihalVoiceMode.COMMAND_LISTENING || sessionForCommand) {
                cancelScheduledStarts()
                teardownRecognizer(destroyInstance = true)
                _voiceMode.value = NihalVoiceMode.IDLE
                scheduleWakeIfEligible(delayMs = 350L)
            }
        }
    }

    fun speak(message: String, listenAfterFinish: Boolean) {
        mainHandler.post {
            if (released) return@post
            val cleanText = message
                .replace("*", "")
                .replace("•", ",")
                .trim()
            if (cleanText.isEmpty()) {
                if (listenAfterFinish && isForeground && permissionGranted) {
                    startCommandListening()
                }
                return@post
            }

            // Pause mic cleanly before TTS speaks so TTS and SpeechRecognizer never collide
            cancelScheduledStarts()
            teardownRecognizer(destroyInstance = true)
            autoListenAfterSpeech = listenAfterFinish

            if (!ttsReady) {
                if (ttsInitFailed || tts == null) {
                    handleSpeechFinished()
                } else {
                    pendingSpeech = cleanText to listenAfterFinish
                    _voiceMode.value = NihalVoiceMode.SPEAKING
                }
                return@post
            }

            val utteranceId = "nihal_${UUID.randomUUID()}"
            val params = Bundle()
            _voiceMode.value = NihalVoiceMode.SPEAKING
            val code = runCatching {
                tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            }.getOrNull()

            if (code != TextToSpeech.SUCCESS) {
                handleSpeechFinished()
            } else {
                // Safety watchdog in case a device TTS engine drops onDone
                clearTtsWatchdog()
                val estimatedMs = (cleanText.length * 95L).coerceIn(5_000L, 25_000L)
                val watchdog = Runnable {
                    if (!released && _voiceMode.value == NihalVoiceMode.SPEAKING) {
                        Log.w(TAG, "TTS watchdog triggered after ${estimatedMs}ms")
                        runCatching { tts?.stop() }
                        handleSpeechFinished()
                    }
                }
                ttsWatchdogTask = watchdog
                mainHandler.postDelayed(watchdog, estimatedMs)
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            pendingSpeech = null
            autoListenAfterSpeech = false
            clearTtsWatchdog()
            runCatching { tts?.stop() }
            if (_voiceMode.value == NihalVoiceMode.SPEAKING) {
                _voiceMode.value = NihalVoiceMode.IDLE
                scheduleWakeIfEligible(delayMs = 350L)
            }
        }
    }

    private fun scheduleWakeIfEligible(delayMs: Long) {
        if (released || !isForeground || !wakeEnabled || !permissionGranted) return
        if (_voiceMode.value == NihalVoiceMode.SPEAKING ||
            _voiceMode.value == NihalVoiceMode.COMMAND_LISTENING ||
            (sessionInProgress && sessionForCommand)
        ) {
            return
        }
        scheduleRecognition(commandMode = false, delayMs = delayMs, forceFresh = false)
    }

    private fun scheduleRecognition(commandMode: Boolean, delayMs: Long, forceFresh: Boolean) {
        cancelScheduledStarts()
        val elapsedSinceDestroy = SystemClock.elapsedRealtime() - lastDestroyElapsedMs
        val minCooldown = if (lastDestroyElapsedMs > 0L && elapsedSinceDestroy < TEARDOWN_RECREATE_DELAY_MS) {
            TEARDOWN_RECREATE_DELAY_MS - elapsedSinceDestroy
        } else {
            0L
        }
        val effectiveDelay = maxOf(delayMs, minCooldown)
        val task = Runnable {
            scheduledStartTask = null
            beginRecognition(commandMode = commandMode, forceFresh = forceFresh)
        }
        scheduledStartTask = task
        mainHandler.postDelayed(task, effectiveDelay)
    }

    private fun cancelScheduledStarts() {
        scheduledStartTask?.let { mainHandler.removeCallbacks(it) }
        scheduledStartTask = null
        clearSessionWatchdogs()
    }

    private fun clearSessionWatchdogs() {
        sessionWatchdogTask?.let { mainHandler.removeCallbacks(it) }
        sessionWatchdogTask = null
        endOfSpeechWatchdogTask?.let { mainHandler.removeCallbacks(it) }
        endOfSpeechWatchdogTask = null
        pureWakeDebounceTask?.let { mainHandler.removeCallbacks(it) }
        pureWakeDebounceTask = null
    }

    private fun clearTtsWatchdog() {
        ttsWatchdogTask?.let { mainHandler.removeCallbacks(it) }
        ttsWatchdogTask = null
    }

    private fun createRecognizerForMode(commandMode: Boolean): Pair<SpeechRecognizer, Boolean> {
        val standardAvail = cachedSpeechAvail ?: runCatching {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        }.getOrDefault(false).also { cachedSpeechAvail = it }

        val onDeviceAvail = cachedOnDeviceAvail ?: (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }
                    .getOrDefault(false)
                    .also { cachedOnDeviceAvail = it }
            )

        // Prefer standard SpeechRecognizer when available (far more reliable across OEMs/locales for "Hi/Hey Nihal");
        // use on-device recognizer only if standard RecognitionService is unavailable.
        if (!standardAvail && !commandMode && !disableOnDeviceForSession && onDeviceAvail && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val onDevice = runCatching {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            }.getOrNull()
            if (onDevice != null) {
                return onDevice to true
            }
        }
        return SpeechRecognizer.createSpeechRecognizer(appContext) to false
    }

    private fun beginRecognition(commandMode: Boolean, forceFresh: Boolean) {
        if (released || !isForeground || !permissionGranted) return
        if (!commandMode && (!wakeEnabled || _voiceMode.value == NihalVoiceMode.SPEAKING)) return

        val available = cachedSpeechAvail ?: runCatching {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        }.getOrDefault(false).also { cachedSpeechAvail = it }

        val onDeviceAvail = cachedOnDeviceAvail ?: (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) }
                    .getOrDefault(false)
                    .also { cachedOnDeviceAvail = it }
            )

        if (!available && !onDeviceAvail) {
            _voiceMode.value = NihalVoiceMode.UNAVAILABLE
            return
        }

        if (forceFresh || sessionInProgress || (commandMode && recognizerIsOnDevice)) {
            if (recognizer != null) {
                destroyRecognizerQuietly()
                scheduleRecognition(commandMode = commandMode, delayMs = TEARDOWN_RECREATE_DELAY_MS, forceFresh = false)
                return
            }
        }

        val sr: SpeechRecognizer
        if (recognizer != null) {
            sr = recognizer!!
        } else {
            val (created, isOnDevice) = createRecognizerForMode(commandMode)
            recognizer = created
            recognizerIsOnDevice = isOnDevice
            sr = created
        }

        val sessionId = ++activeSessionId
        sessionInProgress = true
        sessionForCommand = commandMode
        lastPartialTranscript = ""
        speechStartedInSession = false
        _partialText.value = ""
        _voiceMode.value = if (commandMode) {
            NihalVoiceMode.COMMAND_LISTENING
        } else {
            NihalVoiceMode.WAKE_LISTENING
        }

        runCatching {
            sr.setRecognitionListener(createListener(sessionId, commandMode))
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                val tag = Locale.getDefault().toLanguageTag()
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                if (commandMode) {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 4_000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3_200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_400L)
                } else {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 10_000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 8_000L)
                }
            }
            sr.startListening(intent)
            armSessionWatchdog(sessionId, commandMode)
        }.onFailure { err ->
            Log.w(TAG, "startListening failed (command=$commandMode)", err)
            sessionInProgress = false
            destroyRecognizerQuietly()
            if (commandMode && commandRetryCount < MAX_COMMAND_RETRIES) {
                commandRetryCount++
                scheduleRecognition(commandMode = true, delayMs = 260L, forceFresh = true)
            } else {
                _voiceMode.value = NihalVoiceMode.IDLE
                if (commandMode) onCommandSessionTimedOut()
                scheduleWakeIfEligible(delayMs = 800L)
            }
        }
    }

    private fun armSessionWatchdog(sessionId: Long, commandMode: Boolean) {
        clearSessionWatchdogs()
        val timeoutMs = if (commandMode) COMMAND_WATCHDOG_MS else WAKE_WATCHDOG_MS
        val watchdog = Runnable {
            if (released || sessionId != activeSessionId || !sessionInProgress) return@Runnable
            Log.w(TAG, "Watchdog resetting hung SpeechRecognizer session (command=$commandMode)")
            val partial = lastPartialTranscript
            sessionInProgress = false
            destroyRecognizerQuietly()
            if (commandMode) {
                if (partial.isNotBlank()) {
                    deliverCommandResult(partial, triggeredByWake = false)
                } else {
                    _voiceMode.value = NihalVoiceMode.IDLE
                    onCommandSessionTimedOut()
                    scheduleWakeIfEligible(delayMs = 300L)
                }
            } else {
                val wakeCheck = NihalLocalFastParser.parseWakeUtterance(partial)
                if (wakeCheck.wakeDetected) {
                    handleWakeMatch(wakeCheck)
                } else {
                    scheduleWakeIfEligible(delayMs = 250L)
                }
            }
        }
        sessionWatchdogTask = watchdog
        mainHandler.postDelayed(watchdog, timeoutMs)
    }

    private fun createListener(sessionId: Long, commandMode: Boolean): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (released || sessionId != activeSessionId) return
                if (!commandMode) {
                    consecutiveWakeErrors = 0
                }
            }

            override fun onBeginningOfSpeech() {
                if (released || sessionId != activeSessionId) return
                speechStartedInSession = true
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onEndOfSpeech() {
                if (released || sessionId != activeSessionId || !sessionInProgress) return
                endOfSpeechWatchdogTask?.let { mainHandler.removeCallbacks(it) }
                val eosWatchdog = Runnable {
                    if (released || sessionId != activeSessionId || !sessionInProgress) return@Runnable
                    val partial = lastPartialTranscript
                    sessionInProgress = false
                    destroyRecognizerQuietly()
                    if (commandMode) {
                        if (partial.isNotBlank()) {
                            deliverCommandResult(partial, triggeredByWake = false)
                        } else {
                            _voiceMode.value = NihalVoiceMode.IDLE
                            onCommandSessionTimedOut()
                            scheduleWakeIfEligible(delayMs = 150L)
                        }
                    } else {
                        val wakeCheck = NihalLocalFastParser.parseWakeUtterance(partial)
                        if (wakeCheck.wakeDetected) {
                            handleWakeMatch(wakeCheck)
                        } else {
                            scheduleWakeIfEligible(delayMs = WAKE_RESTART_DELAY_MS)
                        }
                    }
                }
                endOfSpeechWatchdogTask = eosWatchdog
                mainHandler.postDelayed(eosWatchdog, END_OF_SPEECH_WATCHDOG_MS)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (released || sessionId != activeSessionId || !sessionInProgress) return
                val candidates = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val partial = candidates.firstOrNull()?.trim().orEmpty()
                if (partial.isEmpty()) return

                lastPartialTranscript = partial
                consecutiveOnDeviceTimeouts = 0

                if (candidates.any { NihalLocalFastParser.isStopUtterance(it) } ||
                    NihalLocalFastParser.isStopUtterance(partial)
                ) {
                    pureWakeDebounceTask?.let { mainHandler.removeCallbacks(it) }
                    pureWakeDebounceTask = null
                    sessionInProgress = false
                    teardownRecognizer(destroyInstance = true)
                    stopSpeaking()
                    onStopRequested()
                    scheduleWakeIfEligible(delayMs = 300L)
                    return
                }

                if (commandMode) {
                    _partialText.value = partial
                } else {
                    val wakeCheck = candidates
                        .asSequence()
                        .map { NihalLocalFastParser.parseWakeUtterance(it) }
                        .firstOrNull { it.wakeDetected }

                    if (wakeCheck != null) {
                        pureWakeDebounceTask?.let { mainHandler.removeCallbacks(it) }
                        pureWakeDebounceTask = null
                        if (wakeCheck.remainderCommand.isEmpty()) {
                            // Wait long enough for a natural pause after "Hey Nihal" before greeting
                            val wakeTimer = Runnable {
                                if (released || sessionId != activeSessionId || !sessionInProgress) return@Runnable
                                sessionInProgress = false
                                teardownRecognizer(destroyInstance = true)
                                handleWakeMatch(wakeCheck)
                            }
                            pureWakeDebounceTask = wakeTimer
                            mainHandler.postDelayed(wakeTimer, PURE_WAKE_DEBOUNCE_MS)
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (released || sessionId != activeSessionId) return
                clearSessionWatchdogs()
                sessionInProgress = false
                _partialText.value = ""

                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }

                val effectiveCandidates = if (candidates.isNotEmpty()) {
                    candidates
                } else if (lastPartialTranscript.isNotBlank()) {
                    listOf(lastPartialTranscript)
                } else {
                    emptyList()
                }
                lastPartialTranscript = ""

                if (effectiveCandidates.isEmpty()) {
                    if (commandMode) {
                        if (commandSilenceRetryCount < MAX_COMMAND_SILENCE_RETRIES) {
                            commandSilenceRetryCount++
                            scheduleRecognition(commandMode = true, delayMs = 80L, forceFresh = false)
                            return
                        }
                        _voiceMode.value = NihalVoiceMode.IDLE
                        onCommandSessionTimedOut()
                    }
                    scheduleWakeIfEligible(delayMs = WAKE_RESTART_DELAY_MS)
                    return
                }

                consecutiveOnDeviceTimeouts = 0

                if (effectiveCandidates.any { NihalLocalFastParser.isStopUtterance(it) }) {
                    stopSpeaking()
                    onStopRequested()
                    scheduleWakeIfEligible(delayMs = 250L)
                    return
                }

                if (_voiceMode.value == NihalVoiceMode.SPEAKING) {
                    return
                }

                if (commandMode) {
                    _voiceMode.value = NihalVoiceMode.IDLE
                    deliverCommandResult(effectiveCandidates.first(), triggeredByWake = false)
                } else {
                    consecutiveWakeErrors = 0
                    val matchedWake = effectiveCandidates
                        .asSequence()
                        .map { NihalLocalFastParser.parseWakeUtterance(it) }
                        .firstOrNull { it.wakeDetected }

                    if (matchedWake != null) {
                        handleWakeMatch(matchedWake)
                    } else {
                        // Normal background chatter without "Hi Nihal" / "Hey Nihal" -> ignore & keep listening
                        scheduleWakeIfEligible(delayMs = WAKE_RESTART_DELAY_MS)
                    }
                }
            }

            override fun onError(error: Int) {
                if (released || sessionId != activeSessionId) return
                clearSessionWatchdogs()
                val wasSessionActive = sessionInProgress
                sessionInProgress = false
                val recoveredPartial = lastPartialTranscript
                lastPartialTranscript = ""
                _partialText.value = ""

                if (!wasSessionActive) return

                // Recover partial transcript if Google STT dropped NO_MATCH/SPEECH_TIMEOUT right after partial
                if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    if (commandMode && recoveredPartial.isNotBlank()) {
                        _voiceMode.value = NihalVoiceMode.IDLE
                        deliverCommandResult(recoveredPartial, triggeredByWake = false)
                        return
                    }
                    if (!commandMode && recoveredPartial.isNotBlank()) {
                        val wakeCheck = NihalLocalFastParser.parseWakeUtterance(recoveredPartial)
                        if (wakeCheck.wakeDetected) {
                            handleWakeMatch(wakeCheck)
                            return
                        }
                    }
                }

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    permissionGranted = false
                    destroyRecognizerQuietly()
                    _voiceMode.value = NihalVoiceMode.IDLE
                    return
                }

                // If on-device recognizer fails or stalls repeatedly, transparently fall back to standard recognizer
                val isSilenceTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (recognizerIsOnDevice) {
                    if (isSilenceTimeout && !speechStartedInSession) {
                        consecutiveOnDeviceTimeouts++
                    } else if (!isSilenceTimeout) {
                        consecutiveOnDeviceTimeouts = 99
                    }
                    val shouldFallbackToStandard = !isSilenceTimeout || consecutiveOnDeviceTimeouts >= 4
                    if (shouldFallbackToStandard) {
                        Log.w(TAG, "On-device SpeechRecognizer failing (err=$error, timeouts=$consecutiveOnDeviceTimeouts), falling back to standard recognizer")
                        disableOnDeviceForSession = true
                        consecutiveOnDeviceTimeouts = 0
                        destroyRecognizerQuietly()
                        scheduleRecognition(commandMode = commandMode, delayMs = 200L, forceFresh = true)
                        return
                    }
                }

                if (commandMode) {
                    if (isSilenceTimeout && !speechStartedInSession && commandSilenceRetryCount < MAX_COMMAND_SILENCE_RETRIES) {
                        commandSilenceRetryCount++
                        scheduleRecognition(commandMode = true, delayMs = 80L, forceFresh = false)
                        return
                    }
                    val isStartupTransient = !speechStartedInSession && (
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == SpeechRecognizer.ERROR_CLIENT ||
                            error == SpeechRecognizer.ERROR_AUDIO
                        )
                    if (isStartupTransient && commandRetryCount < MAX_COMMAND_RETRIES) {
                        commandRetryCount++
                        destroyRecognizerQuietly()
                        scheduleRecognition(commandMode = true, delayMs = 280L, forceFresh = true)
                        return
                    }
                    destroyRecognizerQuietly()
                    _voiceMode.value = NihalVoiceMode.IDLE
                    onCommandSessionTimedOut()
                    scheduleWakeIfEligible(delayMs = 200L)
                    return
                }

                // Wake mode continuous recovery
                if (isSilenceTimeout) {
                    consecutiveWakeErrors = 0
                    scheduleWakeIfEligible(delayMs = WAKE_RESTART_DELAY_MS)
                    return
                }

                consecutiveWakeErrors++
                destroyRecognizerQuietly()

                val retryDelay = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_CLIENT -> {
                        if (consecutiveWakeErrors >= 5) 4500L else 450L
                    }
                    SpeechRecognizer.ERROR_TOO_MANY_REQUESTS,
                    SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_AUDIO -> {
                        when {
                            consecutiveWakeErrors <= 1 -> 1200L
                            consecutiveWakeErrors == 2 -> 2500L
                            consecutiveWakeErrors <= 5 -> 4500L
                            else -> 12_000L
                        }
                    }
                    else -> if (consecutiveWakeErrors >= 5) 6000L else 900L
                }
                scheduleWakeIfEligible(delayMs = retryDelay)
            }
        }
    }

    private fun handleWakeMatch(wakeCheck: WakeParseResult) {
        _voiceMode.value = NihalVoiceMode.IDLE
        _partialText.value = ""
        if (wakeCheck.remainderCommand.isEmpty()) {
            onWakeGreetingOnly()
        } else {
            onSpokenCommand(wakeCheck.remainderCommand, true)
        }
    }

    private fun deliverCommandResult(rawText: String, triggeredByWake: Boolean) {
        val wakeCheck = NihalLocalFastParser.parseWakeUtterance(rawText)
        val commandText = if (wakeCheck.wakeDetected && wakeCheck.remainderCommand.isNotEmpty()) {
            wakeCheck.remainderCommand
        } else {
            rawText
        }
        onSpokenCommand(commandText, triggeredByWake)
    }

    private fun teardownRecognizer(destroyInstance: Boolean) {
        activeSessionId++
        sessionInProgress = false
        sessionForCommand = false
        lastPartialTranscript = ""
        speechStartedInSession = false
        _partialText.value = ""
        clearSessionWatchdogs()
        if (destroyInstance) {
            destroyRecognizerQuietly()
        }
    }

    private fun destroyRecognizerQuietly() {
        val sr = recognizer ?: return
        recognizer = null
        recognizerIsOnDevice = false
        lastDestroyElapsedMs = SystemClock.elapsedRealtime()
        runCatching { sr.setRecognitionListener(null) }
        runCatching { sr.cancel() }
        runCatching { sr.destroy() }
    }

    fun release() {
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { bgExecutor.shutdownNow() }
        teardownRecognizer(destroyInstance = true)
        runCatching {
            if (ttsReady) {
                tts?.stop()
            }
            tts?.shutdown()
            tts = null
        }
    }

    companion object {
        private const val TAG = "NihalVoiceController"
        private const val TEARDOWN_RECREATE_DELAY_MS = 180L
        private const val POST_TTS_DELAY_MS = 220L
        private const val WAKE_RESTART_DELAY_MS = 45L
        private const val PURE_WAKE_DEBOUNCE_MS = 1_350L
        private const val WAKE_WATCHDOG_MS = 35_000L
        private const val COMMAND_WATCHDOG_MS = 18_000L
        private const val END_OF_SPEECH_WATCHDOG_MS = 3_500L
        private const val MAX_COMMAND_RETRIES = 2
        private const val MAX_COMMAND_SILENCE_RETRIES = 1
    }
}
