package com.example.data.service

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class RecordedAudioResult(
    val filePath: String,
    val durationMs: Long,
    val waveformCsv: String
)

class AudioRecorderManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var samplingJob: Job? = null
    private val collectedAmplitudes = mutableListOf<Float>()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _liveAmplitudes = MutableStateFlow<List<Float>>(emptyList())
    val liveAmplitudes: StateFlow<List<Float>> = _liveAmplitudes.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun startRecording(scope: CoroutineScope): Boolean {
        stopAndDiscard()
        _errorMessage.value = null
        return try {
            val dir = File(context.filesDir, "memories_media").apply { mkdirs() }
            val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
            outputFile = file

            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            startedAtMs = System.currentTimeMillis()
            collectedAmplitudes.clear()
            _liveAmplitudes.value = emptyList()
            _elapsedMs.value = 0L
            _isRecording.value = true

            samplingJob = scope.launch(Dispatchers.Main) {
                while (isActive && _isRecording.value) {
                    val rawAmp = try {
                        recorder?.maxAmplitude ?: 0
                    } catch (_: Exception) {
                        0
                    }
                    val normalized = (rawAmp / 22000f).coerceIn(0.12f, 1.0f)
                    collectedAmplitudes.add(normalized)
                    _liveAmplitudes.value = collectedAmplitudes.takeLast(32)
                    _elapsedMs.value = System.currentTimeMillis() - startedAtMs
                    delay(90)
                }
            }
            true
        } catch (e: Exception) {
            _errorMessage.value = "Could not start microphone: ${e.localizedMessage ?: "Permission or hardware unavailable"}"
            stopAndDiscard()
            false
        }
    }

    fun stopAndSave(): RecordedAudioResult? {
        if (!_isRecording.value) return null
        samplingJob?.cancel()
        val duration = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(400L)
        return try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            _isRecording.value = false
            val file = outputFile
            if (file != null && file.exists() && file.length() > 0L) {
                val compressed = downsampleWaveform(collectedAmplitudes, 28)
                RecordedAudioResult(
                    filePath = file.absolutePath,
                    durationMs = duration,
                    waveformCsv = compressed.joinToString(",") { "%.2f".format(it) }
                )
            } else {
                null
            }
        } catch (e: Exception) {
            _errorMessage.value = "Recording too short or interrupted."
            stopAndDiscard()
            null
        }
    }

    fun stopAndDiscard() {
        samplingJob?.cancel()
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        _isRecording.value = false
        _elapsedMs.value = 0L
        _liveAmplitudes.value = emptyList()
        outputFile?.let {
            if (it.exists() && _elapsedMs.value == 0L) {
                // Keep cleanup safe
            }
        }
        outputFile = null
    }

    private fun downsampleWaveform(source: List<Float>, targetCount: Int): List<Float> {
        if (source.isEmpty()) return List(targetCount) { 0.25f + (it % 4) * 0.14f }
        if (source.size <= targetCount) return source
        val step = source.size.toFloat() / targetCount
        return List(targetCount) { i ->
            val start = (i * step).toInt()
            val end = ((i + 1) * step).toInt().coerceAtLeast(start + 1).coerceAtMost(source.size)
            source.subList(start, end).average().toFloat().coerceIn(0.15f, 1.0f)
        }
    }
}

class AudioPlayerManager {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _playingId = MutableStateFlow<String?>(null)
    val playingId: StateFlow<String?> = _playingId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    fun togglePlay(blockId: String, filePath: String, scope: CoroutineScope) {
        if (_playingId.value == blockId && _isPlaying.value) {
            pause()
            return
        }
        if (_playingId.value == blockId && mediaPlayer != null) {
            mediaPlayer?.start()
            applySpeed(_playbackSpeed.value)
            _isPlaying.value = true
            startProgressTicker(scope)
            return
        }
        stop()
        try {
            val player = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                setOnCompletionListener {
                    _isPlaying.value = false
                    _progress.value = 0f
                    progressJob?.cancel()
                }
                start()
            }
            mediaPlayer = player
            _playingId.value = blockId
            _isPlaying.value = true
            applySpeed(_playbackSpeed.value)
            startProgressTicker(scope)
        } catch (_: Exception) {
            stop()
        }
    }

    fun cycleSpeed(): Float {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
        val next = speeds[(speeds.indexOf(_playbackSpeed.value) + 1) % speeds.size]
        _playbackSpeed.value = next
        applySpeed(next)
        return next
    }

    private fun applySpeed(speed: Float) {
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    val params: PlaybackParams = mp.playbackParams
                    params.speed = speed
                    mp.playbackParams = params
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun startProgressTicker(scope: CoroutineScope) {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive && _isPlaying.value) {
                val mp = mediaPlayer
                if (mp != null && mp.duration > 0) {
                    _progress.value = (mp.currentPosition.toFloat() / mp.duration.toFloat()).coerceIn(0f, 1f)
                }
                delay(80)
            }
        }
    }

    fun pause() {
        try {
            mediaPlayer?.pause()
        } catch (_: Exception) {
        }
        _isPlaying.value = false
        progressJob?.cancel()
    }

    fun stop() {
        progressJob?.cancel()
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playingId.value = null
        _isPlaying.value = false
        _progress.value = 0f
    }
}
