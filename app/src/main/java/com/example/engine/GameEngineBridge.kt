package com.example.engine

import com.example.data.AgeTier
import com.example.data.EndingType
import com.example.data.HudSnapshot
import com.example.data.LevelId
import com.example.data.PlayerGender
import com.example.security.HackViolationType

data class RemoteAvatarPose(
    val userId: String,
    val username: String,
    val gender: PlayerGender,
    val levelId: LevelId,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val voiceSpeaking: Boolean
)

class GameEngineBridge {
    // Controls written by Compose UI, read by GL render thread
    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f
    @Volatile var sprinting: Boolean = false
    @Volatile var flashlightOn: Boolean = true
    @Volatile var lookSensitivity: Float = 1.0f
    @Volatile var ageTier: AgeTier = AgeTier.FULL_UNREDACTED
    @Volatile var highGraphics: Boolean = true
    @Volatile var remotePlayers: List<RemoteAvatarPose> = emptyList()

    @Volatile private var pendingYawDelta: Float = 0f
    @Volatile private var pendingPitchDelta: Float = 0f
    @Volatile private var pendingInteract: Boolean = false
    @Volatile private var pendingLevelLoad: LevelId? = null
    @Volatile var isPaused: Boolean = false

    // Callback hooks into ViewModel / AudioEngine
    var onSnapshot: ((HudSnapshot) -> Unit)? = null
    var onLevelEntered: ((LevelId) -> Unit)? = null
    var onEndingTriggered: ((EndingType, Float) -> Unit)? = null
    var onSecurityViolation: ((HackViolationType, String) -> Unit)? = null
    var onPlayMoaiBoom: (() -> Unit)? = null
    var onPlayDoorPortal: (() -> Unit)? = null
    var onPlayGlitchTeleport: (() -> Unit)? = null
    var onPlayObstacleCrash: (() -> Unit)? = null
    var onPlayPartypooperChime: (() -> Unit)? = null
    var onPlayJumpscare: (() -> Unit)? = null
    var onAudioFrameState: ((LevelId, Float, Boolean, Boolean) -> Unit)? = null

    private val lock = Any()

    fun addLookDelta(dx: Float, dy: Float) {
        synchronized(lock) {
            pendingYawDelta += dx * lookSensitivity
            pendingPitchDelta += dy * lookSensitivity
        }
    }

    fun consumeLookDelta(): Pair<Float, Float> {
        synchronized(lock) {
            val out = pendingYawDelta to pendingPitchDelta
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
            return out
        }
    }

    fun requestInteract() {
        pendingInteract = true
    }

    fun consumeInteract(): Boolean {
        if (pendingInteract) {
            pendingInteract = false
            return true
        }
        return false
    }

    fun requestLoadLevel(levelId: LevelId) {
        pendingLevelLoad = levelId
    }

    fun consumeLevelLoad(): LevelId? {
        val next = pendingLevelLoad
        pendingLevelLoad = null
        return next
    }
}
