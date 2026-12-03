package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.LevelId
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

class BackroomsAudioEngine {

    private val sampleRate = 22050
    private val bufferSamples = 1024

    @Volatile
    private var running = false
    @Volatile
    private var paused = true
    @Volatile
    private var muted = false
    @Volatile
    private var activeLevel: LevelId = LevelId.LEVEL_0
    @Volatile
    private var dangerRatio: Float = 0f
    @Volatile
    private var isMoving: Boolean = false
    @Volatile
    private var isSprinting: Boolean = false

    // One-shot SFX envelopes
    @Volatile
    private var moaiBoomEnv = 0f
    @Volatile
    private var portalEnv = 0f
    @Volatile
    private var glitchEnv = 0f
    @Volatile
    private var crashEnv = 0f
    @Volatile
    private var chimeEnv = 0f
    @Volatile
    private var jumpscareEnv = 0f
    @Volatile
    private var footstepTimer = 0f
    @Volatile
    private var footstepEnv = 0f

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
    }

    fun updateState(
        levelId: LevelId,
        danger: Float,
        moving: Boolean,
        sprinting: Boolean
    ) {
        activeLevel = levelId
        dangerRatio = danger.coerceIn(0f, 1f)
        isMoving = moving
        isSprinting = sprinting
    }

    fun playMoaiBoom() {
        moaiBoomEnv = 1.0f
    }

    fun playDoorPortal() {
        portalEnv = 1.0f
    }

    fun playGlitchTeleport() {
        glitchEnv = 1.0f
    }

    fun playObstacleCrash() {
        crashEnv = 1.0f
    }

    fun playPartypooperChime() {
        chimeEnv = 1.0f
    }

    fun playJumpscare() {
        jumpscareEnv = 1.0f
    }

    fun start() {
        if (running) {
            paused = false
            return
        }
        running = true
        paused = false

        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(bufferSamples * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        runCatching { track.play() }

        audioThread = thread(start = true, name = "BackroomsAudioThread", priority = Thread.MAX_PRIORITY) {
            val pcm = ShortArray(bufferSamples)
            val dt = 1.0 / sampleRate
            var time = 0.0
            var bassPhase = 0.0
            var leadPhase = 0.0
            var padPhase = 0.0
            var humPhase = 0.0
            var sirenPhase = 0.0
            var boomPhase = 0.0
            val rng = Random(42)

            // Level ! 170 BPM chase bass & arp note tables (Hz)
            val levelExclBassNotes = doubleArrayOf(
                82.41, 82.41, 123.47, 82.41, 98.00, 82.41, 110.00, 92.50,
                82.41, 82.41, 146.83, 123.47, 98.00, 110.00, 123.47, 73.42
            )
            val levelExclArpNotes = doubleArrayOf(
                329.63, 392.00, 493.88, 659.25, 587.33, 493.88, 392.00, 440.00,
                329.63, 493.88, 659.25, 783.99, 659.25, 587.33, 493.88, 369.99
            )
            val moaiNotes = doubleArrayOf(
                110.0, 110.0, 130.81, 146.83, 110.0, 98.0, 130.81, 164.81
            )
            val funNotes = doubleArrayOf(
                523.25, 659.25, 587.33, 493.88, 523.25, 392.00, 440.00, 493.88
            )

            while (running) {
                if (paused || muted) {
                    pcm.fill(0)
                    runCatching { track.write(pcm, 0, pcm.size) }
                    Thread.sleep(20)
                    continue
                }

                val level = activeLevel
                val danger = dangerRatio
                val moving = isMoving
                val sprinting = isSprinting

                for (i in 0 until bufferSamples) {
                    time += dt
                    var sample = 0.0

                    // 1. Footsteps
                    if (moving) {
                        val stepInterval = if (sprinting) 0.24f else 0.44f
                        footstepTimer += dt.toFloat()
                        if (footstepTimer >= stepInterval) {
                            footstepTimer = 0f
                            footstepEnv = 1.0f
                        }
                    } else {
                        footstepTimer = 0.2f
                    }
                    if (footstepEnv > 0.001f) {
                        val noise = (rng.nextFloat() * 2f - 1f)
                        val thud = sin(2.0 * PI * 95.0 * time)
                        sample += (noise * 0.16 + thud * 0.22) * footstepEnv * (if (sprinting) 1.2 else 0.8)
                        footstepEnv *= 0.992f
                    }

                    // 2. Level-specific adaptive music & ambience
                    when (level) {
                        LevelId.LEVEL_0, LevelId.LEVEL_1, LevelId.LEVEL_2, LevelId.LEVEL_4, LevelId.LEVEL_11, LevelId.LEVEL_521,
                        LevelId.LEVEL_NEGATIVE_1, LevelId.LEVEL_NEGATIVE_2 -> {
                            // Classic 60Hz + 120Hz fluorescent/industrial hum + eerie liminal drone
                            humPhase += 2.0 * PI * 60.0 * dt
                            val flickerMod = 0.85 + 0.15 * sin(time * 19.0) * sin(time * 3.7)
                            val hum = (sin(humPhase) * 0.45 + sin(humPhase * 2.0) * 0.35 + sin(humPhase * 3.0) * 0.15) * 0.11 * flickerMod
                            val droneFreq = when (level) {
                                LevelId.LEVEL_1 -> 44.0
                                LevelId.LEVEL_2 -> 38.0
                                LevelId.LEVEL_4 -> 52.0
                                LevelId.LEVEL_11 -> 58.27
                                LevelId.LEVEL_521 -> 48.99
                                LevelId.LEVEL_NEGATIVE_1 -> 46.25
                                LevelId.LEVEL_NEGATIVE_2 -> 41.20
                                else -> 55.0
                            }
                            padPhase += 2.0 * PI * droneFreq * dt
                            val drone = sin(padPhase) * 0.10 + sin(padPhase * 1.503) * 0.05
                            sample += hum + drone
                        }

                        LevelId.LEVEL_MOAI, LevelId.LEVEL_JOKE_HUB -> {
                            // Rhythmic dancing Moai 124 BPM synth groove
                            val beatPos = (time * (124.0 / 60.0)) % 4.0
                            val step = ((time * (124.0 / 60.0) * 2.0).toInt()) % moaiNotes.size
                            val beatFrac = beatPos % 1.0
                            val kickEnv = exp(-beatFrac * 12.0)
                            val kick = sin(2.0 * PI * (48.0 + 110.0 * kickEnv) * beatFrac) * kickEnv * 0.30
                            val noteFreq = moaiNotes[step]
                            bassPhase += 2.0 * PI * noteFreq * dt
                            val sub = sin(bassPhase) * 0.22 + (if (sin(bassPhase * 2.0) > 0) 0.06 else -0.06)
                            val stepFrac = (time * (124.0 / 60.0) * 2.0) % 1.0
                            val pluck = sub * exp(-stepFrac * 4.5)
                            sample += kick + pluck
                        }

                        LevelId.LEVEL_BONUS_ROOM, LevelId.LEVEL_37, LevelId.LEVEL_94, LevelId.LEVEL_3999 -> {
                            // Serene Poolrooms / Golden Bonus / Neon Arcade / Motion calm ambient chord
                            val root = when (level) {
                                LevelId.LEVEL_37 -> 146.83
                                LevelId.LEVEL_94 -> 164.81
                                LevelId.LEVEL_3999 -> 110.00
                                else -> 130.81
                            }
                            padPhase += 2.0 * PI * root * dt
                            val pad = (sin(padPhase) + sin(padPhase * 1.25) + sin(padPhase * 1.5) + sin(padPhase * 1.875)) * 0.07
                            sample += pad * (0.8 + 0.2 * sin(time * 1.5))
                        }

                        LevelId.LEVEL_EXCLAMATION, LevelId.LEVEL_EXCLAMATION_ALT -> {
                            // High-octane 170 BPM "Level ! (Remastered)" style chase soundtrack!
                            val bpm = 170.0 + danger * 14.0
                            val bps = bpm / 60.0
                            val sixteenthIdx = (time * bps * 4.0).toInt()
                            val sixteenthFrac = (time * bps * 4.0) % 1.0
                            val beatIdx = (time * bps).toInt()
                            val beatFrac = (time * bps) % 1.0

                            val kickEnv = exp(-beatFrac * 14.0)
                            val kick = sin(2.0 * PI * (46.0 + 140.0 * kickEnv) * beatFrac) * kickEnv * 0.42

                            var snare = 0.0
                            if (beatIdx % 2 == 1) {
                                val snareEnv = exp(-beatFrac * 16.0)
                                snare = (rng.nextDouble() * 2.0 - 1.0) * snareEnv * 0.28
                            }

                            val hatEnv = exp(-sixteenthFrac * 26.0)
                            val hat = if (sixteenthIdx % 2 == 1) (rng.nextDouble() * 2.0 - 1.0) * hatEnv * 0.12 else 0.0

                            val bFreq = levelExclBassNotes[sixteenthIdx % levelExclBassNotes.size]
                            bassPhase = (bassPhase + bFreq * dt) % 1.0
                            val sawBass = (bassPhase * 2.0 - 1.0)
                            val bassEnv = exp(-sixteenthFrac * 3.0)
                            val bass = tanh(sawBass * 2.4) * bassEnv * 0.24

                            val aFreq = levelExclArpNotes[sixteenthIdx % levelExclArpNotes.size]
                            leadPhase = (leadPhase + aFreq * dt) % 1.0
                            val sqLead = if (leadPhase < 0.5) 1.0 else -1.0
                            val arpEnv = exp(-sixteenthFrac * 5.0)
                            val lead = (sqLead * 0.6 + sin(2.0 * PI * leadPhase) * 0.4) * arpEnv * 0.16

                            val sirenMod = 0.5 + 0.5 * sin(time * 4.2)
                            sirenPhase += 2.0 * PI * (480.0 + 360.0 * sirenMod) * dt
                            val siren = sin(sirenPhase) * (0.04 + 0.10 * danger)

                            var heartbeat = 0.0
                            if (danger > 0.25f) {
                                val hbPeriod = (1.0 - danger * 0.55).coerceAtLeast(0.35)
                                val hbPos = (time % hbPeriod) / hbPeriod
                                val lub = if (hbPos < 0.18) sin(2.0 * PI * 52.0 * hbPos) * exp(-hbPos * 20.0) else 0.0
                                val dub = if (hbPos in 0.22..0.40) sin(2.0 * PI * 46.0 * (hbPos - 0.22)) * exp(-(hbPos - 0.22) * 22.0) else 0.0
                                heartbeat = (lub + dub) * danger * 0.45
                            }

                            sample += kick + snare + hat + bass + lead + siren + heartbeat
                        }

                        LevelId.LEVEL_FUN -> {
                            // Eerie detuned carnival music box + tension drone
                            val rate = 3.2 + danger * 2.5
                            val noteIdx = (time * rate).toInt() % funNotes.size
                            val noteFrac = (time * rate) % 1.0
                            val detune = 1.0 + 0.015 * sin(time * 2.3)
                            val freq = funNotes[noteIdx] * detune
                            leadPhase += 2.0 * PI * freq * dt
                            val bell = (sin(leadPhase) + 0.3 * sin(leadPhase * 3.0)) * exp(-noteFrac * 5.0) * 0.16
                            padPhase += 2.0 * PI * 65.4 * dt
                            val tenseDrone = sin(padPhase) * (0.08 + danger * 0.15)
                            sample += bell + tenseDrone
                        }
                    }

                    // 3. One-shot SFX layers
                    if (moaiBoomEnv > 0.002f) {
                        val f = 42.0 + 85.0 * moaiBoomEnv.toDouble().pow(2.0)
                        boomPhase += 2.0 * PI * f * dt
                        sample += tanh(sin(boomPhase) * 2.0) * moaiBoomEnv * 0.65
                        moaiBoomEnv *= 0.9985f
                    }
                    if (portalEnv > 0.002f) {
                        val sweep = 240.0 + (1.0 - portalEnv) * 620.0
                        sample += sin(2.0 * PI * sweep * time) * portalEnv * 0.30
                        portalEnv *= 0.9988f
                    }
                    if (glitchEnv > 0.002f) {
                        val buzz = ((rng.nextDouble() * 2.0 - 1.0) * 0.5 + sin(2.0 * PI * (120.0 + glitchEnv * 900.0) * time) * 0.5)
                        sample += buzz * glitchEnv * 0.55
                        glitchEnv *= 0.9980f
                    }
                    if (crashEnv > 0.002f) {
                        val clang = (rng.nextDouble() * 2.0 - 1.0) * 0.65 + sin(2.0 * PI * 210.0 * time) * 0.35
                        sample += clang * crashEnv * 0.55
                        crashEnv *= 0.9970f
                    }
                    if (chimeEnv > 0.002f) {
                        val freq = if (chimeEnv > 0.5f) 587.33 else 880.0
                        sample += sin(2.0 * PI * freq * time) * chimeEnv * 0.25
                        chimeEnv *= 0.9985f
                    }
                    if (jumpscareEnv > 0.002f) {
                        val shriek = (rng.nextDouble() * 2.0 - 1.0) * 0.6 + sin(2.0 * PI * 145.0 * time) * 0.4 + sin(2.0 * PI * 740.0 * time) * 0.35
                        sample += tanh(shriek * 2.5) * jumpscareEnv * 0.75
                        jumpscareEnv *= 0.9990f
                    }

                    // Soft clip & convert to 16-bit PCM
                    val out = tanh(sample * 0.9) * 29000.0
                    pcm[i] = out.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                runCatching { track.write(pcm, 0, pcm.size) }
            }

            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    fun pause() {
        paused = true
    }

    fun resume() {
        paused = false
    }

    fun release() {
        running = false
        paused = true
        runCatching { audioThread?.join(200) }
        audioThread = null
        audioTrack = null
    }
}
