package uz.ochilgram.app.audio

import android.content.Context
import android.net.Uri
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class VoicePlayerAndRecorder(private val context: Context) {
    private var player: MediaPlayer? = null
    private var pausedMessageId: Long? = null
    private var pausedPositionMs: Int = 0
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null

    private val _playingMessageId = MutableStateFlow<Long?>(null)
    val playingMessageId: StateFlow<Long?> = _playingMessageId.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    fun togglePlay(messageId: Long, filePath: String, onCompleted: () -> Unit = {}) {
        val current = player
        if (_playingMessageId.value == messageId && current?.isPlaying == true) {
            runCatching {
                pausedPositionMs = current.currentPosition
                pausedMessageId = messageId
                current.pause()
            }
            _playingMessageId.value = null
            return
        }
        if (pausedMessageId == messageId && current != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    current.playbackParams = current.playbackParams.setSpeed(_playbackSpeed.value)
                }
                current.start()
                _playingMessageId.value = messageId
                pausedMessageId = null
                return
            }
        }
        val resumeMs = if (pausedMessageId == messageId) pausedPositionMs else 0
        stopPlaying()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(filePath)
                prepare()
                if (resumeMs > 0 && resumeMs < duration) {
                    seekTo(resumeMs)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    playbackParams = playbackParams.setSpeed(_playbackSpeed.value)
                }
                setOnCompletionListener {
                    _playingMessageId.value = null
                    pausedMessageId = null
                    pausedPositionMs = 0
                    release()
                    player = null
                    onCompleted()
                }
                start()
            }
            player = mp
            _playingMessageId.value = messageId
            pausedMessageId = null
            pausedPositionMs = 0
        }
    }

    fun cycleSpeed(): Float {
        val next = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            2.0f -> 0.5f
            else -> 1.0f
        }
        _playbackSpeed.value = next
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                player?.let { it.playbackParams = it.playbackParams.setSpeed(next) }
            }
        }
        return next
    }

    fun seekRelative(deltaMs: Int) {
        val mp = player ?: return
        runCatching {
            val target = (mp.currentPosition + deltaMs).coerceIn(0, mp.duration)
            mp.seekTo(target)
        }
    }

    fun stopPlaying() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        pausedMessageId = null
        pausedPositionMs = 0
        _playingMessageId.value = null
    }

    fun startRecording(): Boolean {
        if (_isRecording.value) return false
        return runCatching {
            val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            recordFile = outFile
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
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            _isRecording.value = true
            true
        }.getOrDefault(false)
    }

    fun stopRecording(): File? {
        if (!_isRecording.value) return null
        return runCatching {
            recorder?.stop()
            recorder?.release()
            recorder = null
            _isRecording.value = false
            recordFile
        }.getOrElse {
            recorder = null
            _isRecording.value = false
            null
        }
    }

    fun cancelRecording() {
        if (!_isRecording.value) return
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        _isRecording.value = false
        runCatching { recordFile?.delete() }
        recordFile = null
    }

    fun startVideoRecording(): Boolean {
        if (_isRecording.value) return false
        return runCatching {
            val outFile = File(context.cacheDir, "videonote_${System.currentTimeMillis()}.mp4")
            recordFile = outFile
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
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            _isRecording.value = true
            true
        }.getOrDefault(false)
    }
}
