package com.example.fivecardsrummy.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.RawRes
import com.example.fivecardsrummy.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

object AppAudioManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var introPlayer: MediaPlayer? = null
    private var introStopJob: Job? = null

    private var clipPlayer: MediaPlayer? = null
    private var clipStopJob: Job? = null

    private var cardSoundPool: SoundPool? = null
    private var cardFlickSoundId: Int = 0
    @Volatile
    private var cardSoundLoaded: Boolean = false
    private var cardDealJob: Job? = null

    fun preloadCardSound(context: Context) {
        if (cardSoundPool != null) return
        val appContext = context.applicationContext
        scope.launch(Dispatchers.IO) {
            if (cardSoundPool != null) return@launch
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0 && sampleId == cardFlickSoundId) {
                        cardSoundLoaded = true
                    }
                }
                val loadedId = pool.load(appContext, R.raw.card_flick, 1)
                cardFlickSoundId = loadedId
                cardSoundPool = pool
            } catch (_: Exception) {
                cardSoundPool = null
                cardSoundLoaded = false
            }
        }
    }

    fun playCardDealSequence(
        context: Context,
        cardCount: Int,
        initialDelayMs: Long = 160L
    ) {
        if (cardCount <= 0) return
        stopCardDeal()
        preloadCardSound(context)

        cardDealJob = scope.launch {
            var waited = 0L
            while (!cardSoundLoaded && waited < 400L) {
                delay(20L)
                waited += 20L
            }
            val pool = cardSoundPool ?: return@launch
            val soundId = cardFlickSoundId
            if (!cardSoundLoaded || soundId == 0) return@launch

            val remainingInitialDelay = (initialDelayMs - waited).coerceAtLeast(0L)
            if (remainingInitialDelay > 0L) {
                delay(remainingInitialDelay)
            }

            // Match exact staggered dealing cadence of AnimatedCardHand
            val totalSpreadMs = if (cardCount <= 5) 500L else 1000L
            val stepMs = (totalSpreadMs / cardCount).coerceAtLeast(65L)

            for (index in 0 until cardCount) {
                val progressFrac = if (cardCount > 1) index.toFloat() / (cardCount - 1) else 0.5f
                val pitch = 0.94f + (progressFrac * 0.14f)
                val volume = 0.88f + (if (index == cardCount - 1) 0.12f else 0f)
                pool.play(soundId, volume, volume, 1, 0, pitch)
                if (index < cardCount - 1) {
                    delay(stepMs)
                }
            }
        }
    }

    fun stopCardDeal() {
        cardDealJob?.cancel()
        cardDealJob = null
    }

    fun playIntro(context: Context) {
        stopIntro()
        val appContext = context.applicationContext
        introStopJob = scope.launch {
            try {
                val mp = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    val afd = appContext.resources.openRawResourceFd(R.raw.intro_audio) ?: return@withContext null
                    MediaPlayer().apply {
                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                    }
                } ?: return@launch

                introPlayer = mp
                mp.setOnPreparedListener { player ->
                    if (introPlayer === player) {
                        runCatching { player.start() }
                    }
                }
                mp.setOnCompletionListener {
                    stopIntro()
                }
                mp.setOnErrorListener { _, _, _ ->
                    stopIntro()
                    true
                }
                mp.prepareAsync()
                delay(15_000L)
                stopIntro()
            } catch (_: Exception) {
                stopIntro()
            }
        }
    }

    fun stopIntro() {
        introStopJob?.cancel()
        introStopJob = null
        val mp = introPlayer ?: return
        introPlayer = null
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (mp.isPlaying) {
                    mp.stop()
                }
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }

    fun playClip(
        context: Context,
        @RawRes rawResId: Int,
        startSec: Int,
        durationSec: Int,
        onComplete: () -> Unit = {}
    ) {
        stopClip()
        try {
            val afd = context.resources.openRawResourceFd(rawResId) ?: return
            val mp = MediaPlayer()
            clipPlayer = mp
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnPreparedListener { player ->
                try {
                    if (startSec > 0) {
                        player.seekTo(startSec * 1000)
                    }
                    player.start()
                    clipStopJob = scope.launch {
                        delay(durationSec * 1000L)
                        stopClip()
                        onComplete()
                    }
                } catch (_: Exception) {
                    stopClip()
                    onComplete()
                }
            }
            mp.setOnCompletionListener {
                stopClip()
                onComplete()
            }
            mp.setOnErrorListener { _, _, _ ->
                stopClip()
                onComplete()
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            stopClip()
            onComplete()
        }
    }

    fun stopClip() {
        clipStopJob?.cancel()
        clipStopJob = null
        val mp = clipPlayer ?: return
        clipPlayer = null
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (mp.isPlaying) {
                    mp.stop()
                }
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
    }
}

class ScoreboardTtsManager(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val indianEnglish = Locale("en", "IN")
                val result = tts?.setLanguage(indianEnglish)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setPitch(1.0f)
                tts?.setSpeechRate(1.0f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                    }
                })
                isReady = true
            }
        }
    }

    fun speak(text: String) {
        if (!isReady) return
        _isSpeaking.value = true
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "scoreboard_readout")
    }

    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _isSpeaking.value = false
    }
}
