package com.ranjit.geminicustom.audio

import android.content.Context
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.ranjit.geminicustom.data.remote.DirectProviderClient
import com.ranjit.geminicustom.data.remote.GatewayApiClient
import com.ranjit.geminicustom.domain.voice.SpokenAstMapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class AudioPlayerState(
    val activeNodeId: String? = null,
    val clipTitle: String = "",
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val voiceId: String = "puck",
    val engineLabel: String = "Gemini Voice",
    val error: String? = null,
) {
    val isActive: Boolean get() = activeNodeId != null && (isLoading || isPlaying || isPaused)
}

/**
 * Studio Neural Media3 ExoPlayer audio engine:
 * - Synthesizes natural 24kHz neural MP3 (edge-tts) or Gemini 3.8 Flash TTS WAV via Gateway.
 * - Disk-caches clips so re-playing / seeking is instant.
 * - Supports true Pause / Resume at the exact millisecond offset (never restarts from 0:00),
 *   drag-to-seek timeline scrubbing, -10s / +10s skip, and speed changes 0.75x..2.0x.
 * - Falls back cleanly to highest-quality device neural TextToSpeech when offline.
 *
 * All ExoPlayer calls are strictly confined to Dispatchers.Main.immediate.
 */
class VoiceAudioController(
    private val context: Context,
    private val api: GatewayApiClient,
) {
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var localTts: TextToSpeech? = null
    private var ttsReady = false
    private val directClient = DirectProviderClient()

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    init {
        // Purge legacy robotic pre-v2.4 chunks cache
        runCatching { File(context.cacheDir, "tts_chunks").takeIf { it.exists() }?.deleteRecursively() }
        // Explicitly prefer Google Speech Services ("com.google.android.tts") over vendor robotic engines
        val initListener = TextToSpeech.OnInitListener { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                runCatching {
                    val locale = Locale.getDefault()
                    localTts?.language = locale
                    val bestVoice = localTts?.voices
                        ?.filter { it.locale.language == locale.language }
                        ?.maxByOrNull { (if (!it.isNetworkConnectionRequired) 10 else 5) + it.quality }
                    if (bestVoice != null) localTts?.voice = bestVoice
                }
            }
        }
        localTts = runCatching {
            TextToSpeech(context.applicationContext, initListener, "com.google.android.tts")
        }.getOrElse {
            TextToSpeech(context.applicationContext, initListener)
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing
        val created = ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        created.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val cur = _state.value
                val ended = created.playbackState == Player.STATE_ENDED
                _state.value = cur.copy(
                    isPlaying = isPlaying,
                    isPaused = !isPlaying && !ended && created.mediaItemCount > 0 && !cur.isLoading,
                    positionMs = created.currentPosition.coerceAtLeast(0L),
                    durationMs = created.duration.coerceAtLeast(0L),
                )
                if (isPlaying) startTicker() else stopTicker()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = created.duration.coerceAtLeast(0L)
                if (playbackState == Player.STATE_READY && dur > 0L) {
                    _state.value = _state.value.copy(durationMs = dur, isLoading = false)
                } else if (playbackState == Player.STATE_ENDED) {
                    stopTicker()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isPaused = true,
                        positionMs = dur,
                        durationMs = dur,
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                stopTicker()
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = false,
                    isPaused = false,
                    error = error.localizedMessage ?: "Audio playback error",
                )
            }
        })
        exoPlayer = created
        return created
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = mainScope.launch {
            while (true) {
                val p = exoPlayer ?: break
                _state.value = _state.value.copy(
                    positionMs = p.currentPosition.coerceAtLeast(0L),
                    durationMs = p.duration.coerceAtLeast(_state.value.durationMs),
                )
                delay(80L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun playMarkdown(
        nodeId: String,
        markdown: String,
        startChunk: Int = 0,
        gatewayUrl: String,
        bearerToken: String,
        temperamentId: String,
        voiceId: String = _state.value.voiceId,
        clipTitle: String = "Full response",
        localGeminiKey: String = "",
    ) {
        val text = if (startChunk > 0) {
            val chunks = SpokenAstMapper.mapToChunks(markdown)
            if (startChunk < chunks.size) chunks.drop(startChunk).joinToString(" ") { it.text } else markdown
        } else {
            markdown
        }
        playText(
            nodeId = nodeId,
            rawText = text,
            clipTitle = clipTitle,
            gatewayUrl = gatewayUrl,
            bearerToken = bearerToken,
            temperamentId = temperamentId,
            voiceId = voiceId,
            localGeminiKey = localGeminiKey,
        )
    }

    private fun toGeminiVoiceName(voiceId: String): String = when (voiceId.lowercase()) {
        "kore", "ava" -> "Kore"
        "fola", "aoede", "emma" -> "Aoede"
        "charon", "brian" -> "Charon"
        "sulafat", "sonia" -> "Sulafat"
        "fenrir" -> "Fenrir"
        "despina" -> "Despina"
        "achird", "neerja" -> "Achird"
        "gacrux" -> "Gacrux"
        else -> "Puck"
    }

    fun playText(
        nodeId: String,
        rawText: String,
        clipTitle: String = "Full response",
        gatewayUrl: String,
        bearerToken: String,
        temperamentId: String,
        voiceId: String = _state.value.voiceId,
        localGeminiKey: String = "",
    ) {
        val clean = SpokenAstMapper.cleanForSpeech(rawText)
        if (clean.isBlank()) return

        loadJob?.cancel()
        stopTicker()
        runCatching { localTts?.stop() }

        val currentSpeed = _state.value.speed
        _state.value = _state.value.copy(
            activeNodeId = nodeId,
            clipTitle = clipTitle,
            isLoading = true,
            isPlaying = false,
            isPaused = false,
            positionMs = 0L,
            durationMs = 0L,
            voiceId = voiceId,
            error = null,
        )

        loadJob = mainScope.launch {
            val cached = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "tts_v24").apply { mkdirs() }
                val gVoice = toGeminiVoiceName(voiceId)
                val key = sha1("v24_${voiceId}_${gVoice}_$clean").take(24)
                val mp3 = File(dir, "$key.mp3")
                val wav = File(dir, "$key.wav")
                when {
                    localGeminiKey.isNotBlank() && wav.exists() && wav.length() > 44 -> wav to "Gemini 3.8 TTS ($gVoice)"
                    mp3.exists() && mp3.length() > 256 -> mp3 to "Gemini Voice ($gVoice)"
                    wav.exists() && wav.length() > 44 -> wav to "Gemini 3.8 TTS ($gVoice)"
                    // Path 1: Direct official Google Gemini 3.8 Flash TTS when API key is configured on phone
                    localGeminiKey.isNotBlank() -> {
                        val directWav = directClient.synthesizeDirectGeminiTts(localGeminiKey, clean, gVoice).getOrNull()
                        if (directWav != null && directWav.size > 44) {
                            wav.writeBytes(directWav)
                            wav to "Gemini 3.8 TTS ($gVoice)"
                        } else if (gatewayUrl.isNotBlank() && bearerToken.isNotBlank()) {
                            val fetched = api.synthesizeTtsAudio(gatewayUrl, bearerToken, clean, temperamentId, voiceId).getOrNull()
                            if (fetched != null && fetched.first.size > 256) {
                                val (bytes, ctype) = fetched
                                val isWav = ctype.contains("wav", ignoreCase = true) ||
                                    (bytes.size >= 4 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte())
                                val target = if (isWav) wav else mp3
                                target.writeBytes(bytes)
                                target to (if (isWav) "Gemini 3.8 TTS ($gVoice)" else "Neural Voice ($gVoice)")
                            } else null
                        } else null
                    }
                    // Path 2: Gateway official Gemini 3.8 TTS or zero-key neural stream
                    gatewayUrl.isNotBlank() && bearerToken.isNotBlank() -> {
                        val fetched = api.synthesizeTtsAudio(gatewayUrl, bearerToken, clean, temperamentId, voiceId).getOrNull()
                        if (fetched != null && fetched.first.size > 256) {
                            val (bytes, ctype) = fetched
                            val isWav = ctype.contains("wav", ignoreCase = true) ||
                                (bytes.size >= 4 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte())
                            val target = if (isWav) wav else mp3
                            target.writeBytes(bytes)
                            target to (if (isWav) "Gemini 3.8 TTS ($gVoice)" else "Neural Voice ($gVoice)")
                        } else {
                            null
                        }
                    }
                    else -> null
                }
            }

            if (cached != null) {
                val (file, engine) = cached
                _state.value = _state.value.copy(
                    engineLabel = engine,
                    isLoading = true,
                )
                val player = ensurePlayer()
                player.stop()
                player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                player.playbackParameters = PlaybackParameters(currentSpeed)
                player.prepare()
                player.play()
                startTicker()
            } else {
                // Offline fallback to highest-quality device neural TextToSpeech
                _state.value = _state.value.copy(
                    engineLabel = "Device Voice",
                    isLoading = false,
                    isPlaying = true,
                    isPaused = false,
                )
                speakLocalFallback(clean, currentSpeed)
            }
        }
    }

    fun togglePlayPause(nodeId: String, fallbackPlay: () -> Unit) {
        val cur = _state.value
        if (cur.activeNodeId != nodeId) {
            fallbackPlay()
            return
        }
        mainScope.launch {
            val player = exoPlayer
            if (player != null && player.mediaItemCount > 0) {
                when {
                    player.playbackState == Player.STATE_ENDED -> {
                        player.seekTo(0L)
                        player.play()
                    }
                    player.isPlaying -> {
                        player.pause()
                    }
                    else -> {
                        player.play()
                    }
                }
            } else if (cur.isPlaying || cur.isPaused) {
                fallbackPlay()
            } else {
                fallbackPlay()
            }
        }
    }

    fun pause() {
        mainScope.launch {
            exoPlayer?.pause()
            runCatching { localTts?.stop() }
        }
    }

    fun resume() {
        mainScope.launch {
            val player = exoPlayer ?: return@launch
            if (player.mediaItemCount > 0) {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                player.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        mainScope.launch {
            val player = exoPlayer ?: return@launch
            val dur = player.duration.coerceAtLeast(0L)
            val target = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
            player.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        }
    }

    fun seekBy(deltaMs: Long) {
        val target = (_state.value.positionMs + deltaMs).coerceAtLeast(0L)
        seekTo(target)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 2.0f)
        _state.value = _state.value.copy(speed = clamped)
        mainScope.launch {
            exoPlayer?.playbackParameters = PlaybackParameters(clamped)
        }
        runCatching { localTts?.setSpeechRate(clamped) }
    }

    fun stop() {
        loadJob?.cancel()
        loadJob = null
        stopTicker()
        mainScope.launch {
            runCatching { exoPlayer?.stop() }
            runCatching { localTts?.stop() }
            _state.value = _state.value.copy(
                activeNodeId = null,
                clipTitle = "",
                isLoading = false,
                isPlaying = false,
                isPaused = false,
                positionMs = 0L,
                durationMs = 0L,
                error = null,
            )
        }
    }

    private fun speakLocalFallback(text: String, speed: Float) {
        val engine = localTts
        if (!ttsReady || engine == null) {
            _state.value = _state.value.copy(isPlaying = false, isPaused = false, error = "Offline voice engine unavailable.")
            return
        }
        val uid = "gc_${System.nanoTime()}"
        engine.setSpeechRate(speed)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == uid) {
                    _state.value = _state.value.copy(isPlaying = false, isPaused = false)
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == uid) {
                    _state.value = _state.value.copy(isPlaying = false, isPaused = false)
                }
            }
        })
        engine.speak(text.take(3900), TextToSpeech.QUEUE_FLUSH, null, uid)
    }

    private fun sha1(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
