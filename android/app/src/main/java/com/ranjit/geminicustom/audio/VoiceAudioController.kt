package com.ranjit.geminicustom.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.ranjit.geminicustom.data.remote.GatewayApiClient
import com.ranjit.geminicustom.domain.voice.SpokenAstMapper
import com.ranjit.geminicustom.domain.voice.SpokenChunk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

data class AudioPlayerState(
    val activeNodeId: String? = null,
    val isPlaying: Boolean = false,
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val activeTextPreview: String = "",
    val speed: Float = 1.0f,
    val engineLabel: String = "Neural",
)

/**
 * Dual-engine gapless neural audio reader with 3-sentence lookahead prefetch cache:
 * 1) Streams Gateway TTS (Gemini 3.8 Flash TTS / Windows SAPI WAV)
 * 2) Automatically falls back to on-device Android neural TextToSpeech offline.
 */
class VoiceAudioController(
    private val context: Context,
    private val api: GatewayApiClient,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var localTts: TextToSpeech? = null
    private var ttsReady = false

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    init {
        localTts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                localTts?.language = Locale.getDefault()
            }
        }
    }

    fun playMarkdown(
        nodeId: String,
        markdown: String,
        startChunk: Int = 0,
        gatewayUrl: String,
        bearerToken: String,
        temperamentId: String,
    ) {
        stop()
        val chunks = SpokenAstMapper.mapToChunks(markdown)
        if (chunks.isEmpty()) return

        playJob = scope.launch {
            val cacheDir = File(context.cacheDir, "tts_chunks").apply { mkdirs() }
            val start = startChunk.coerceIn(0, chunks.lastIndex)

            _state.value = _state.value.copy(
                activeNodeId = nodeId,
                isPlaying = true,
                currentChunkIndex = start,
                totalChunks = chunks.size,
                activeTextPreview = chunks[start].text,
            )

            // Launch 2-chunk lookahead prefetch into disk cache
            val prefetch = launch {
                for (c in chunks.drop(start)) {
                    val f = File(cacheDir, "${nodeId}_${c.index}_$temperamentId.wav")
                    if (!f.exists() && gatewayUrl.isNotBlank() && bearerToken.isNotBlank()) {
                        api.synthesizeTtsWav(gatewayUrl, bearerToken, c.text, temperamentId)
                            .onSuccess { bytes -> if (bytes.size > 44) f.writeBytes(bytes) }
                    }
                }
            }

            try {
                for (i in start until chunks.size) {
                    val chunk = chunks[i]
                    _state.value = _state.value.copy(
                        currentChunkIndex = i,
                        activeTextPreview = chunk.text,
                    )

                    val f = File(cacheDir, "${nodeId}_${chunk.index}_$temperamentId.wav")
                    var playedGateway = false
                    if (f.exists() && f.length() > 44) {
                        _state.value = _state.value.copy(engineLabel = "Gateway Neural")
                        playedGateway = playWavFile(f, _state.value.speed)
                    } else if (gatewayUrl.isNotBlank() && bearerToken.isNotBlank()) {
                        val bytes = api.synthesizeTtsWav(gatewayUrl, bearerToken, chunk.text, temperamentId).getOrNull()
                        if (bytes != null && bytes.size > 44) {
                            f.writeBytes(bytes)
                            _state.value = _state.value.copy(engineLabel = "Gateway Neural")
                            playedGateway = playWavFile(f, _state.value.speed)
                        }
                    }

                    if (!playedGateway) {
                        _state.value = _state.value.copy(engineLabel = "Device Voice")
                        speakLocalTts(chunk, _state.value.speed)
                    }
                }
            } finally {
                prefetch.cancel()
                _state.value = _state.value.copy(isPlaying = false)
            }
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 2.5f)
        _state.value = _state.value.copy(speed = clamped)
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.playbackParams = mp.playbackParams.setSpeed(clamped)
                }
            }
        }
        localTts?.setSpeechRate(clamped)
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { localTts?.stop() }
        _state.value = _state.value.copy(isPlaying = false)
    }

    private suspend fun playWavFile(file: File, speed: Float): Boolean = suspendCancellableCoroutine { cont ->
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    it.release()
                    if (mediaPlayer === it) mediaPlayer = null
                    if (cont.isActive) cont.resume(true)
                }
                setOnErrorListener { player, _, _ ->
                    player.release()
                    if (mediaPlayer === player) mediaPlayer = null
                    if (cont.isActive) cont.resume(false)
                    true
                }
                prepare()
                playbackParams = playbackParams.setSpeed(speed)
                start()
            }
            mediaPlayer = mp
            cont.invokeOnCancellation {
                runCatching { mp.stop(); mp.release() }
                if (mediaPlayer === mp) mediaPlayer = null
            }
        }.onFailure {
            if (cont.isActive) cont.resume(false)
        }
    }

    private suspend fun speakLocalTts(chunk: SpokenChunk, speed: Float) = suspendCancellableCoroutine { cont ->
        val engine = localTts
        if (!ttsReady || engine == null) {
            if (cont.isActive) cont.resume(Unit)
            return@suspendCancellableCoroutine
        }
        val uid = "gc_${chunk.index}_${System.nanoTime()}"
        engine.setSpeechRate(speed)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == uid && cont.isActive) cont.resume(Unit)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == uid && cont.isActive) cont.resume(Unit)
            }
        })
        engine.speak(chunk.text, TextToSpeech.QUEUE_FLUSH, null, uid)
        cont.invokeOnCancellation { runCatching { engine.stop() } }
    }
}
