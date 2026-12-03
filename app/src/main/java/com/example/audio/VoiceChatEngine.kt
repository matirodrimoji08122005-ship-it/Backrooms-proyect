package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sqrt

class VoiceChatEngine(private val context: Context) {

    private val _isTransmitting = MutableStateFlow(false)
    val isTransmitting: StateFlow<Boolean> = _isTransmitting.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @Volatile
    private var running = false
    private var captureThread: Thread? = null
    private var audioRecord: AudioRecord? = null

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startCapture(): Boolean {
        if (running) return true
        if (!hasRecordPermission()) return false

        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
        } catch (_: SecurityException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        audioRecord = recorder
        running = true
        _isTransmitting.value = true

        captureThread = thread(start = true, name = "BackroomsVoiceMic") {
            val buf = ShortArray(minBuf / 2)
            try {
                recorder.startRecording()
                while (running) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = buf[i].toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read) / 16000.0
                        val level = abs(rms).toFloat().coerceIn(0f, 1f)
                        _micLevel.value = level
                        _isSpeaking.value = level > 0.045f
                    }
                }
            } catch (_: Exception) {
                // Gracefully exit if hardware disconnects
            } finally {
                _micLevel.value = 0f
                _isSpeaking.value = false
                _isTransmitting.value = false
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
        return true
    }

    fun stopCapture() {
        running = false
        captureThread?.interrupt()
        captureThread = null
        audioRecord = null
        _isTransmitting.value = false
        _isSpeaking.value = false
        _micLevel.value = 0f
    }
}
