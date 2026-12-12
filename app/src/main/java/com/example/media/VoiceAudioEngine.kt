package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val liveAmplitudes: List<Int> = emptyList(),
    val errorMessage: String? = null
)

data class VoicePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f
)

data class RecordedVoiceClip(
    val mediaUri: String,
    val durationMs: Long,
    val waveformCsv: String
)

class VoiceAudioEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var recordingStartTimeMs: Long = 0L
    private var recordingTickerJob: Job? = null
    private val capturedSamples = mutableListOf<Int>()

    private var player: MediaPlayer? = null
    private var playbackTickerJob: Job? = null

    fun startRecording(): Boolean {
        stopPlayback()
        cleanupRecorder(deleteFile = true)

        return try {
            val dir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(dir, "voice_${UUID.randomUUID()}.m4a")
            currentRecordingFile = outFile
            capturedSamples.clear()

            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(48_000)
                setAudioSamplingRate(24_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }

            recorder = rec
            recordingStartTimeMs = System.currentTimeMillis()
            _recordingState.value = VoiceRecordingState(
                isRecording = true,
                elapsedMs = 0L,
                liveAmplitudes = emptyList(),
                errorMessage = null
            )

            recordingTickerJob = scope.launch {
                while (isActive && _recordingState.value.isRecording) {
                    val amp = try {
                        recorder?.maxAmplitude ?: 0
                    } catch (_: Exception) {
                        0
                    }
                    val normalized = ((amp / 32767f) * 85f + 15f).roundToInt().coerceIn(15, 100)
                    capturedSamples.add(normalized)
                    val elapsed = System.currentTimeMillis() - recordingStartTimeMs
                    _recordingState.value = _recordingState.value.copy(
                        elapsedMs = elapsed,
                        liveAmplitudes = capturedSamples.takeLast(36)
                    )
                    delay(65L)
                }
            }
            true
        } catch (e: Exception) {
            cleanupRecorder(deleteFile = true)
            _recordingState.value = VoiceRecordingState(
                isRecording = false,
                errorMessage = e.localizedMessage ?: "Microphone unavailable"
            )
            false
        }
    }

    fun cancelRecording() {
        cleanupRecorder(deleteFile = true)
        _recordingState.value = VoiceRecordingState()
    }

    fun stopAndFinishRecording(): RecordedVoiceClip? {
        val file = currentRecordingFile
        val elapsed = (System.currentTimeMillis() - recordingStartTimeMs).coerceAtLeast(800L)
        val rawSamples = capturedSamples.toList()

        recordingTickerJob?.cancel()
        recordingTickerJob = null

        val stoppedCleanly = try {
            recorder?.stop()
            true
        } catch (_: Exception) {
            false
        } finally {
            try {
                recorder?.reset()
                recorder?.release()
            } catch (_: Exception) {
            }
            recorder = null
        }

        _recordingState.value = VoiceRecordingState()
        currentRecordingFile = null

        if (!stoppedCleanly || file == null || !file.exists() || file.length() == 0L) {
            file?.delete()
            return null
        }

        val normalizedBars = resampleWaveform(rawSamples, targetBars = 28)
        return RecordedVoiceClip(
            mediaUri = Uri.fromFile(file).toString(),
            durationMs = elapsed,
            waveformCsv = normalizedBars.joinToString(",")
        )
    }

    fun togglePlayback(messageId: String, mediaUri: String?, fallbackDurationMs: Long) {
        if (mediaUri.isNullOrBlank()) return
        val current = _playbackState.value
        if (current.activeMessageId == messageId && player != null) {
            if (current.isPlaying) {
                player?.pause()
                playbackTickerJob?.cancel()
                _playbackState.value = current.copy(isPlaying = false)
            } else {
                player?.start()
                applySpeed(current.playbackSpeed)
                startPlaybackTicker()
                _playbackState.value = current.copy(isPlaying = true)
            }
            return
        }

        stopPlayback()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.parse(mediaUri))
                prepare()
            }
            val duration = mp.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(1000L)
            mp.setOnCompletionListener {
                playbackTickerJob?.cancel()
                _playbackState.value = VoicePlaybackState(playbackSpeed = _playbackState.value.playbackSpeed)
                try {
                    it.release()
                } catch (_: Exception) {
                }
                if (player === it) player = null
            }
            player = mp
            mp.start()
            applySpeed(_playbackState.value.playbackSpeed)
            _playbackState.value = VoicePlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                positionMs = 0L,
                durationMs = duration,
                playbackSpeed = _playbackState.value.playbackSpeed
            )
            startPlaybackTicker()
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun seekTo(messageId: String, fraction: Float) {
        val mp = player ?: return
        if (_playbackState.value.activeMessageId != messageId) return
        val dur = mp.duration.coerceAtLeast(1)
        val targetMs = (dur * fraction.coerceIn(0f, 1f)).toInt()
        mp.seekTo(targetMs)
        _playbackState.value = _playbackState.value.copy(
            progress = fraction.coerceIn(0f, 1f),
            positionMs = targetMs.toLong()
        )
    }

    fun cycleSpeed() {
        val next = when (_playbackState.value.playbackSpeed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackState.value = _playbackState.value.copy(playbackSpeed = next)
        applySpeed(next)
    }

    private fun applySpeed(speed: Float) {
        val mp = player ?: return
        try {
            if (mp.isPlaying) {
                mp.playbackParams = mp.playbackParams.setSpeed(speed)
            }
        } catch (_: Exception) {
        }
    }

    private fun startPlaybackTicker() {
        playbackTickerJob?.cancel()
        playbackTickerJob = scope.launch {
            while (isActive && player != null) {
                val mp = player ?: break
                if (mp.isPlaying) {
                    val dur = mp.duration.toLong().coerceAtLeast(1L)
                    val pos = mp.currentPosition.toLong().coerceIn(0L, dur)
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = true,
                        positionMs = pos,
                        durationMs = dur,
                        progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    )
                }
                delay(50L)
            }
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playbackState.value = VoicePlaybackState(playbackSpeed = _playbackState.value.playbackSpeed)
    }

    private fun cleanupRecorder(deleteFile: Boolean) {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        if (deleteFile) {
            currentRecordingFile?.delete()
        }
        currentRecordingFile = null
    }

    private fun resampleWaveform(samples: List<Int>, targetBars: Int): List<Int> {
        if (samples.isEmpty()) {
            return List(targetBars) { i -> 25 + ((i * 19) % 55) }
        }
        if (samples.size <= targetBars) {
            return List(targetBars) { idx ->
                val mapped = (idx.toFloat() / targetBars * samples.size).toInt().coerceIn(0, samples.lastIndex)
                samples[mapped]
            }
        }
        val bucketSize = samples.size.toFloat() / targetBars
        return List(targetBars) { i ->
            val start = (i * bucketSize).toInt().coerceIn(0, samples.lastIndex)
            val end = (((i + 1) * bucketSize).toInt()).coerceIn(start + 1, samples.size)
            samples.subList(start, end).average().roundToInt().coerceIn(15, 100)
        }
    }

    fun clearError() {
        _recordingState.value = _recordingState.value.copy(errorMessage = null)
    }
}
