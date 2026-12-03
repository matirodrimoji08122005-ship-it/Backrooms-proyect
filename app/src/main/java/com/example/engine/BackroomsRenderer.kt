package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import com.example.data.DialogueMessage
import com.example.data.EndingType
import com.example.data.EntityKind
import com.example.data.HudSnapshot
import com.example.data.LevelId
import com.example.security.HackViolationType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

class BackroomsRenderer(
    private val bridge: GameEngineBridge
) : GLSurfaceView.Renderer {

    private var programId = 0
    private val textures = TextureAtlas()
    private val meshes = MeshLibrary()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    // Uniform locations
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uTexLoc = 0
    private var uCamPosLoc = 0
    private var uCamDirLoc = 0
    private var uAmbientLoc = 0
    private var uFogColorLoc = 0
    private var uFogDensityLoc = 0
    private var uLightColorLoc = 0
    private var uFlashlightLoc = 0
    private var uEmissiveLoc = 0
    private var uSirenPosLoc = 0
    private var uSirenIntensityLoc = 0
    private var uUvScaleLoc = 0
    private var uHighGraphicsLoc = 0

    private var world = LevelWorld(LevelId.LEVEL_0, bridge.ageTier)

    // Player kinematic state
    private var playerX = 0f
    private var playerY = 1.65f
    private var playerZ = 10f
    private var playerYaw = 0f // 0 looks toward -Z
    private var playerPitch = 0f

    private var worldTime = 0f
    private var lastFrameNanos = 0L
    private var bobPhase = 0f
    private var cameraShake = 0f
    private var crashPenaltyTimer = 0f
    private var portalFlashAlpha = 0f
    private var hitFlashAlpha = 0f
    private var endingLock = false

    // Level ! chase distance behind player (starts at 48m)
    private var entityGapMeters = 48f

    // Dialogue cooldown & state
    private var activeDialogue: DialogueMessage? = null
    private var dialogueTimer = 0f
    private var autoDialogueCooldown = 0f
    private var snapshotAccum = 0f
    private var fpsFrames = 0
    private var fpsTimer = 0f
    private var currentFps = 60

    // Runtime anti-hack telemetry
    private var prevPlayerX = 0f
    private var prevPlayerZ = 10f
    private var speedStrikeCount = 0
    private var noclipStrikeCount = 0
    private var clockStrikeCount = 0
    private var clockCheckTimer = 0f
    private var lastWallNanos = 0L
    private var lastMonotonicNanos = 0L
    private var wasPausedOrLocked = false

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        programId = createShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        cacheUniforms()

        textures.loadAll()
        meshes.init()
        loadLevelInternal(world.levelId, playPortalSound = false)
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, aspect, 0.1f, 95f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = (now - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = now
        val dt = rawDt.coerceIn(0.001f, 0.05f)

        fpsFrames++
        fpsTimer += rawDt
        if (fpsTimer >= 0.5f) {
            currentFps = (fpsFrames / fpsTimer).toInt().coerceAtLeast(1)
            fpsFrames = 0
            fpsTimer = 0f
        }

        // Check requested level transitions from UI
        bridge.consumeLevelLoad()?.let { requested ->
            endingLock = false
            loadLevelInternal(requested, playPortalSound = false)
        }

        if (!bridge.isPaused && !endingLock) {
            if (wasPausedOrLocked || rawDt > 0.35f) {
                wasPausedOrLocked = false
                resetAntiCheatBaselines()
            }
            updateSimulation(dt, rawDt)
        } else {
            wasPausedOrLocked = true
        }

        renderScene()
        emitSnapshot(dt)
    }

    private fun resetAntiCheatBaselines() {
        prevPlayerX = playerX
        prevPlayerZ = playerZ
        speedStrikeCount = 0
        noclipStrikeCount = 0
        clockStrikeCount = 0
        clockCheckTimer = 0f
        lastWallNanos = System.nanoTime()
        lastMonotonicNanos = SystemClock.elapsedRealtimeNanos()
    }

    private fun loadLevelInternal(levelId: LevelId, playPortalSound: Boolean) {
        world = LevelWorld(levelId, bridge.ageTier)
        playerX = world.spawnX
        playerZ = world.spawnZ
        resetAntiCheatBaselines()
        playerY = 1.65f
        playerYaw = world.spawnYaw
        playerPitch = 0f
        crashPenaltyTimer = 0f
        cameraShake = 0f
        entityGapMeters = 48f
        activeDialogue = null
        dialogueTimer = 0f
        endingLock = false

        // In Level ! / !~, activate auto-sprint so the chase immediately launches cleanly
        if (world.isRunnerLevel) {
            val kmLabel = String.format("%.2f km", world.totalRunnerMeters / 1000f)
            bridge.sprinting = true
            portalFlashAlpha = 0.85f
            activeDialogue = DialogueMessage(
                speaker = "SOBREVIVIENTE",
                badge = "${levelId.title.uppercase()} · $kmLabel",
                text = "No- no. ¡No puedo rendirme ahora! Esquiva camillas y sillas de ruedas."
            )
            dialogueTimer = 5.5f
        } else {
            bridge.sprinting = false
            if (playPortalSound) {
                portalFlashAlpha = 0.65f
            }
        }

        bridge.onLevelEntered?.invoke(levelId)
    }

    private fun updateSimulation(dt: Float, rawDt: Float = dt) {
        worldTime += dt
        if (portalFlashAlpha > 0f) portalFlashAlpha = (portalFlashAlpha - dt * 1.4f).coerceAtLeast(0f)
        if (hitFlashAlpha > 0f) hitFlashAlpha = (hitFlashAlpha - dt * 1.8f).coerceAtLeast(0f)
        if (cameraShake > 0f) cameraShake = (cameraShake - dt * 2.5f).coerceAtLeast(0f)
        if (crashPenaltyTimer > 0f) crashPenaltyTimer = (crashPenaltyTimer - dt).coerceAtLeast(0f)
        if (autoDialogueCooldown > 0f) autoDialogueCooldown = (autoDialogueCooldown - dt).coerceAtLeast(0f)
        if (dialogueTimer > 0f) {
            dialogueTimer -= dt
            if (dialogueTimer <= 0f) activeDialogue = null
        }

        // 1. Camera Look
        val (dyaw, dpitch) = bridge.consumeLookDelta()
        playerYaw += dyaw * 0.22f
        playerPitch = (playerPitch - dpitch * 0.18f).coerceIn(-68f, 68f)

        // 2. Movement Vector
        val yawRad = Math.toRadians(playerYaw.toDouble()).toFloat()
        val fwdX = -sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        val isLevelExcl = world.isRunnerLevel
        var inputX = bridge.moveX
        var inputY = bridge.moveY

        val isMoving: Boolean
        val speed: Float
        if (isLevelExcl) {
            // In Level !: player sprints down -Z corridor. Running forward or keeping sprint active drives pace.
            val runningForward = inputY > 0.1f || bridge.sprinting
            val baseSpeed = if (!runningForward) 0f else if (bridge.sprinting) 94f else 62f
            speed = if (crashPenaltyTimer > 0f) baseSpeed * 0.34f else baseSpeed
            val nextZ = (playerZ - speed * dt).coerceAtLeast(-world.totalRunnerMeters)
            val strafe = inputX * 6.8f * dt
            val nextX = (playerX + strafe).coerceIn(-3.05f, 3.05f)
            playerX = nextX
            playerZ = nextZ
            isMoving = speed > 1f

            // Stream infinite 10 km corridor ahead
            val distMeters = (-playerZ).coerceAtLeast(0f)
            world.streamCorridorAhead(distMeters)

            // Check obstacle collisions (gurneys & wheelchairs)
            if (world.checkObstacleCollision(playerX, playerZ, dt)) {
                crashPenaltyTimer = 0.85f
                cameraShake = 0.85f
                hitFlashAlpha = 0.72f
                bridge.onPlayObstacleCrash?.invoke()
            }

            // Update pursuing hostile entities behind player
            val difficulty = (distMeters / world.totalRunnerMeters).coerceIn(0f, 1f)
            val entitySpeed = 75f + difficulty * 16.5f // Escalates from 75 m/s to 91.5 m/s!
            val netDelta = (speed - entitySpeed) * dt
            entityGapMeters = (entityGapMeters + netDelta).coerceIn(0f, 65f)

            // Position the chaser entities visibly behind the player
            world.entities.forEachIndexed { idx, e ->
                e.z = playerZ + entityGapMeters.coerceAtLeast(1.2f) + idx * 1.4f
                e.x = (sin(worldTime * 3.5f + idx) * 1.5f).coerceIn(-2.5f, 2.5f)
                e.animPhase += dt * 14f
            }

            // Caught by Level ! entity -> YOU ARE ENTITY!
            if (entityGapMeters <= 0.4f) {
                triggerEnding(EndingType.YOU_ARE_ENTITY)
                return
            }

            val danger = (1f - entityGapMeters / 42f).coerceIn(0f, 1f)
            bridge.onAudioFrameState?.invoke(world.levelId, danger, isMoving, bridge.sprinting)
        } else {
            // Standard 3D free-roam exploration
            val mag = sqrt(inputX * inputX + inputY * inputY)
            isMoving = mag > 0.08f
            speed = if (bridge.sprinting) 6.6f else 4.1f
            val moveVecX = (rightX * inputX + fwdX * inputY)
            val moveVecZ = (rightZ * inputX + fwdZ * inputY)
            val nextX = playerX + moveVecX * speed * dt
            val nextZ = playerZ + moveVecZ * speed * dt

            val (resolvedX, resolvedZ) = world.resolveMovement(playerX, playerZ, nextX, nextZ)
            playerX = resolvedX
            playerZ = resolvedZ
            if (world.isInfiniteExploreLevel) {
                world.streamInfiniteWorldAround(playerX, playerZ)
            }

            // Update Level Fun / Safe level entities
            var danger = 0f
            for (e in world.entities) {
                when (e.kind) {
                    EntityKind.MOAI_DANCING -> {
                        e.animPhase += dt * 6.5f
                        e.yawDeg = (e.yawDeg + dt * 28f) % 360f
                    }
                    EntityKind.PARTYPOOPER, EntityKind.MEG_OPERATIVE, EntityKind.ASYNC_SCIENTIST -> {
                        e.animPhase += dt * 2.8f
                        // Gently face player when nearby
                        val dx = playerX - e.x
                        val dz = playerZ - e.z
                        if (dx * dx + dz * dz < 36f) {
                            e.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                        }
                    }
                    EntityKind.HOSTILE_PARTYGOER -> {
                        e.animPhase += dt * 8.0f
                        val dx = playerX - e.x
                        val dz = playerZ - e.z
                        val dist = sqrt(dx * dx + dz * dz)
                        if (dist < 10.5f) {
                            // Chase player!
                            val chaseSpeed = 3.55f
                            val nx = e.x + (dx / dist.coerceAtLeast(0.01f)) * chaseSpeed * dt
                            val nz = e.z + (dz / dist.coerceAtLeast(0.01f)) * chaseSpeed * dt
                            val (rx, rz) = world.resolveMovement(e.x, e.z, nx, nz, 0.35f)
                            e.x = rx
                            e.z = rz
                            e.yawDeg = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                            danger = maxOf(danger, (1f - dist / 10.5f).coerceIn(0f, 1f))
                            if (dist < 1.15f) {
                                triggerEnding(EndingType.YOU_ARE_ENTITY)
                                return
                            }
                        } else {
                            // Patrol back and forth near home
                            val targetZ = e.homeZ + sin(worldTime * 0.8f) * 3.5f
                            val dzHome = targetZ - e.z
                            e.z += dzHome.coerceIn(-1.5f * dt, 1.5f * dt)
                            e.yawDeg = if (dzHome >= 0) 0f else 180f
                        }
                    }
                    EntityKind.HOSTILE_EXCLAMATION -> Unit
                }
            }
            bridge.onAudioFrameState?.invoke(world.levelId, danger, isMoving, bridge.sprinting)
        }

        // Camera head bob
        if (isMoving) {
            bobPhase += dt * (if (bridge.sprinting) 15f else 9.5f)
            playerY = 1.65f + sin(bobPhase) * (if (bridge.sprinting) 0.065f else 0.04f)
        } else {
            playerY += (1.65f - playerY) * 8f * dt
        }

        // 3. Check interactions & automatic portal walk-ins BEFORE anti-cheat so reaching the exit never false-flags
        val interactPressed = bridge.consumeInteract()
        val nearDoorPair = world.findNearestDoor(playerX, playerZ)
        if (nearDoorPair != null) {
            val (door, dist) = nearDoorPair
            val autoEnterDist = if (door.isGlitchTeleport) 1.60f else 1.25f
            if (interactPressed || dist < autoEnterDist) {
                activatePortal(door)
                return
            }
        }

        // Strict Runtime Anti-Hack Audit (Speedhack, Teleport, No-Clip, Time-Dilation)
        verifyRuntimeAntiCheat(dt, rawDt)
        prevPlayerX = playerX
        prevPlayerZ = playerZ

        // 4. Friendly NPC dialogue interaction (or auto-greeting when close to a Moai / Partypooper)
        val nearNpc = world.findNearestFriendlyNpc(playerX, playerZ)
        if (nearNpc != null && (interactPressed || (autoDialogueCooldown <= 0f && activeDialogue == null))) {
            if (nearNpc.dialogueLines.isNotEmpty()) {
                val line = nearNpc.dialogueLines[nearNpc.lineIndex % nearNpc.dialogueLines.size]
                nearNpc.lineIndex++
                activeDialogue = DialogueMessage(
                    speaker = nearNpc.name,
                    badge = nearNpc.badge,
                    text = line
                )
                dialogueTimer = 4.5f
                autoDialogueCooldown = 6.0f
                when (nearNpc.kind) {
                    EntityKind.MOAI_DANCING -> bridge.onPlayMoaiBoom?.invoke()
                    EntityKind.PARTYPOOPER -> bridge.onPlayPartypooperChime?.invoke()
                    else -> Unit
                }
            }
        }
    }

    private fun activatePortal(door: DoorPortal) {
        if (door.targetEnding != null) {
            triggerEnding(door.targetEnding)
            return
        }
        val nextLevel = door.targetLevel ?: return
        if (door.isGlitchTeleport) {
            bridge.onPlayGlitchTeleport?.invoke()
        } else {
            bridge.onPlayDoorPortal?.invoke()
        }
        loadLevelInternal(nextLevel, playPortalSound = true)
    }

    private fun triggerEnding(ending: EndingType) {
        if (endingLock) return
        endingLock = true
        if (!ending.isVictory) {
            bridge.onPlayJumpscare?.invoke()
        } else {
            bridge.onPlayPartypooperChime?.invoke()
        }
        val distKm = if (world.isRunnerLevel) {
            ((-playerZ) / 1000f).coerceIn(0f, world.totalRunnerMeters / 1000f)
        } else 0f
        bridge.onEndingTriggered?.invoke(ending, distKm)
    }

    private fun verifyRuntimeAntiCheat(dt: Float, rawDt: Float) {
        if (endingLock || rawDt > 0.25f) return

        val stepDist = hypot(playerX - prevPlayerX, playerZ - prevPlayerZ)
        val maxStepAllowed = if (world.isRunnerLevel) 118f * dt + 2.5f else 9.5f * dt + 1.2f

        if (stepDist > (if (world.isRunnerLevel) 18f else 5.5f)) {
            endingLock = true
            bridge.onSecurityViolation?.invoke(
                HackViolationType.TELEPORT_EXPLOIT,
                "Salto de posición imposible (${String.format("%.1f", stepDist)}m en un frame)."
            )
            return
        }

        if (stepDist > maxStepAllowed) {
            speedStrikeCount++
            if (speedStrikeCount >= 5) {
                endingLock = true
                bridge.onSecurityViolation?.invoke(
                    HackViolationType.SPEED_HACK,
                    "Velocidad excede el límite físico del nivel."
                )
                return
            }
        } else {
            speedStrikeCount = 0
        }

        if (world.detectSolidPenetration(playerX, playerZ)) {
            noclipStrikeCount++
            if (noclipStrikeCount >= 4) {
                endingLock = true
                bridge.onSecurityViolation?.invoke(
                    HackViolationType.NOCLIP_WALLHACK,
                    "Coordenadas detectadas dentro de geometría sólida."
                )
                return
            }
        } else {
            noclipStrikeCount = 0
        }

        clockCheckTimer += dt
        if (clockCheckTimer >= 2.0f) {
            clockCheckTimer = 0f
            val curWall = System.nanoTime()
            val curMono = SystemClock.elapsedRealtimeNanos()
            val dWall = (curWall - lastWallNanos).coerceAtLeast(1L)
            val dMono = (curMono - lastMonotonicNanos).coerceAtLeast(1L)
            lastWallNanos = curWall
            lastMonotonicNanos = curMono
            // Only compare active continuous windows (< 4s) so device sleep/pause never triggers a false speedhack ban
            if (dWall in 1_000_000_000L..4_000_000_000L && dMono in 1_000_000_000L..4_000_000_000L) {
                val ratio = dWall.toDouble() / dMono.toDouble()
                if (ratio > 2.6 || ratio < 0.32) {
                    clockStrikeCount++
                    if (clockStrikeCount >= 2) {
                        endingLock = true
                        bridge.onSecurityViolation?.invoke(
                            HackViolationType.SPEED_HACK,
                            "Desincronización de reloj del motor (Speedhack)."
                        )
                    }
                } else {
                    clockStrikeCount = 0
                }
            } else {
                clockStrikeCount = 0
            }
        }
    }

    private fun emitSnapshot(dt: Float) {
        snapshotAccum += dt
        if (snapshotAccum < 0.05f) return
        snapshotAccum = 0f

        val nearDoor = world.findNearestDoor(playerX, playerZ)?.first
        val nearNpc = world.findNearestFriendlyNpc(playerX, playerZ)
        val prompt = when {
            nearDoor != null -> nearDoor.label
            nearNpc != null -> "Hablar con ${nearNpc.name}"
            else -> null
        }

        val distMeters = if (world.isRunnerLevel) {
            (-playerZ).coerceIn(0f, world.totalRunnerMeters)
        } else 0f

        val difficultyPct = if (world.isRunnerLevel) {
            ((distMeters / world.totalRunnerMeters) * 100f).toInt().coerceIn(0, 100)
        } else 0

        val sanityScore = when (world.levelId) {
            LevelId.LEVEL_EXCLAMATION, LevelId.LEVEL_EXCLAMATION_ALT ->
                (65 + (entityGapMeters / 48f * 35f)).toInt().coerceIn(15, 100)
            LevelId.LEVEL_FUN -> 85
            else -> 100
        }

        bridge.onSnapshot?.invoke(
            HudSnapshot(
                levelId = world.levelId,
                safety = world.levelId.safety,
                distanceMeters = distMeters,
                totalRunMeters = world.totalRunnerMeters,
                entityDistanceMeters = entityGapMeters,
                speedMps = if (world.isRunnerLevel && bridge.sprinting) 94f else 4.1f,
                flashlightOn = bridge.flashlightOn,
                nearPrompt = prompt,
                activeDialogue = activeDialogue,
                portalFlashAlpha = portalFlashAlpha,
                hitFlashAlpha = hitFlashAlpha,
                fps = currentFps,
                difficultyPercent = difficultyPct,
                sanity = sanityScore,
                playerX = playerX,
                playerZ = playerZ,
                playerYawDeg = playerYaw,
                ageTier = world.ageTier
            )
        )
    }

    private fun renderScene() {
        val lig = world.lighting
        val sirenCycle = if (world.isRunnerLevel) (0.5f + 0.5f * sin(worldTime * 4.5f)) else 0f
        val redFlood = if (world.isRunnerLevel) (if (sirenCycle > 0.48f) 1f else 0f) else 0f

        val bgR = if (world.isRunnerLevel) (lig.fogR * (1f - redFlood) + 0.22f * redFlood) else lig.fogR
        val bgG = if (world.isRunnerLevel) (lig.fogG * (1f - redFlood) + 0.01f * redFlood) else lig.fogG
        val bgB = if (world.isRunnerLevel) (lig.fogB * (1f - redFlood) + 0.02f * redFlood) else lig.fogB
        GLES30.glClearColor(bgR, bgG, bgB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(programId)

        // Compute camera view matrix
        val shakeX = if (cameraShake > 0f) (sin(worldTime * 55f) * cameraShake * 0.14f) else 0f
        val shakeY = if (cameraShake > 0f) (cos(worldTime * 63f) * cameraShake * 0.12f) else 0f

        val yawRad = Math.toRadians(playerYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(playerPitch.toDouble()).toFloat()
        val dirX = -sin(yawRad) * cos(pitchRad)
        val dirY = sin(pitchRad)
        val dirZ = -cos(yawRad) * cos(pitchRad)

        val camX = playerX + shakeX
        val camY = playerY + shakeY
        val camZ = playerZ
        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            camX + dirX, camY + dirY, camZ + dirZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Dynamic flicker calculation per level
        val flickerFactor = when (lig.flickerMode) {
            0 -> {
                val n = sin(worldTime * 27f) * sin(worldTime * 7.3f)
                if (n > 0.88f) 0.35f else 1.0f
            }
            1 -> 0.82f + 0.18f * sin(worldTime * 6.5f)
            2 -> if (redFlood > 0.5f) 1.25f else 0.72f
            else -> 1.0f
        }

        // Upload shared lighting uniforms (alternating dim hospital grey <-> saturated red strobe)
        GLES30.glUniform3f(uCamPosLoc, camX, camY, camZ)
        GLES30.glUniform3f(uCamDirLoc, dirX, dirY, dirZ)
        if (world.isRunnerLevel && redFlood > 0.5f) {
            GLES30.glUniform3f(uAmbientLoc, 0.42f, 0.03f, 0.04f)
            GLES30.glUniform3f(uLightColorLoc, 1.0f, 0.06f, 0.08f)
        } else {
            GLES30.glUniform3f(uAmbientLoc, lig.ambientR, lig.ambientG, lig.ambientB)
            GLES30.glUniform3f(
                uLightColorLoc,
                lig.lightTintR * flickerFactor,
                lig.lightTintG * flickerFactor,
                lig.lightTintB * flickerFactor
            )
        }
        GLES30.glUniform3f(uFogColorLoc, bgR, bgG, bgB)
        GLES30.glUniform1f(uFogDensityLoc, lig.fogDensity)
        GLES30.glUniform1f(uFlashlightLoc, if (bridge.flashlightOn) 1.0f else 0.0f)

        // Level ! / !~ sweeping red emergency siren point light ahead of player
        GLES30.glUniform3f(uSirenPosLoc, 0f, 3.1f, playerZ - 8f)
        GLES30.glUniform1f(uSirenIntensityLoc, if (world.isRunnerLevel) (0.35f + redFlood * 1.45f) else 0f)
        GLES30.glUniform1f(uHighGraphicsLoc, if (bridge.highGraphics) 1.0f else 0.0f)
        GLES30.glUniform1i(uTexLoc, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        // 1. Draw static & streamed blocks
        for (b in world.blocks) {
            if (abs(b.z - playerZ) > 95f) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
            Matrix.scaleM(modelMatrix, 0, b.sx, b.sy, b.sz)
            drawMesh(meshes.unitBox, b.tex, b.emissive, b.uScale, b.vScale)
        }

        // 2. Draw Doors / Portals
        for (d in world.doors) {
            if (abs(d.z - playerZ) > 95f) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, d.x, d.y, d.z)
            Matrix.scaleM(modelMatrix, 0, d.sx, d.sy, d.sz)
            val pulse = 0.25f + 0.15f * sin(worldTime * 3.5f)
            drawMesh(meshes.unitBox, d.tex, pulse)
        }

        // 3. Draw Multi-Part 3D Props (Hospital Gurneys, Wheelchairs, etc.)
        for (p in world.props) {
            if (abs(p.z - playerZ) > 95f) continue
            when (p.shape) {
                DrawShape.GURNEY -> drawGurney3D(p)
                DrawShape.WHEELCHAIR -> drawWheelchair3D(p)
                DrawShape.BOX -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                    Matrix.rotateM(modelMatrix, 0, p.yawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, p.scale, p.scale, p.scale)
                    drawMesh(meshes.unitBox, p.tex, 0.05f)
                }
                DrawShape.MOAI -> {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                    Matrix.rotateM(modelMatrix, 0, p.yawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, p.scale, p.scale, p.scale)
                    drawMesh(meshes.moaiMesh, p.tex, 0.05f)
                }
            }
        }

        // 4. Draw 3D Entities & Friendly NPCs
        for (e in world.entities) {
            if (abs(e.z - playerZ) > 85f) continue
            when (e.kind) {
                EntityKind.MOAI_DANCING -> {
                    val bounce = abs(sin(e.animPhase)) * 0.24f
                    val tilt = sin(e.animPhase * 0.5f) * 10f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, e.x, e.y + bounce, e.z)
                    Matrix.rotateM(modelMatrix, 0, e.yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, tilt, 0f, 0f, 1f)
                    drawMesh(meshes.moaiMesh, TexId.STONE_MOAI, 0.08f)
                }
                EntityKind.PARTYPOOPER -> drawHumanoid(e, TexId.NPC_PARTYPOOPER, isWaving = true, emissive = 0.22f)
                EntityKind.MEG_OPERATIVE -> drawHumanoid(e, TexId.NPC_MEG, isWaving = false, emissive = 0.10f)
                EntityKind.ASYNC_SCIENTIST -> drawHumanoid(e, TexId.NPC_ASYNC, isWaving = false, emissive = 0.12f)
                EntityKind.HOSTILE_EXCLAMATION -> drawHumanoid(e, TexId.ENTITY_CHASER, isWaving = true, emissive = 0.65f, tallScale = 1.25f)
                EntityKind.HOSTILE_PARTYGOER -> drawHumanoid(e, TexId.ENTITY_PARTYGOER, isWaving = true, emissive = 0.35f, tallScale = 1.12f)
            }
        }

        // 5. Draw live Multiplayer teammates in the same level & age field
        for (remote in bridge.remotePlayers) {
            if (remote.levelId != world.levelId) continue
            if (abs(remote.z - playerZ) > 90f) continue
            val avatarTex = if (remote.gender == com.example.data.PlayerGender.HOMBRE) TexId.NPC_ASYNC else TexId.NPC_PARTYPOOPER
            val avatarEntity = WorldEntity(
                x = remote.x,
                y = if (remote.voiceSpeaking) abs(sin(worldTime * 10f)) * 0.08f else 0f,
                z = remote.z,
                yawDeg = remote.yawDeg,
                kind = EntityKind.MEG_OPERATIVE,
                name = remote.username,
                badge = "",
                dialogueLines = emptyList(),
                animPhase = worldTime * 4f
            )
            drawHumanoid(
                e = avatarEntity,
                tex = avatarTex,
                isWaving = remote.voiceSpeaking,
                emissive = if (remote.voiceSpeaking) 0.42f else 0.14f,
                tallScale = 1.0f
            )
        }
    }

    private fun drawHumanoid(
        e: WorldEntity,
        tex: TexId,
        isWaving: Boolean,
        emissive: Float,
        tallScale: Float = 1.0f
    ) {
        val walkSwing = sin(e.animPhase) * 24f
        val waveAngle = if (isWaving) 135f + sin(worldTime * 7f) * 28f else walkSwing

        // Torso
        drawLimb(e.x, e.y + 1.05f * tallScale, e.z, e.yawDeg, 0f, 0.54f * tallScale, 0.72f * tallScale, 0.30f * tallScale, tex, emissive)
        // Head
        drawLimb(e.x, e.y + 1.68f * tallScale, e.z, e.yawDeg, 0f, 0.42f * tallScale, 0.42f * tallScale, 0.42f * tallScale, tex, emissive + 0.12f)
        // Left & Right Legs
        drawLimb(e.x - 0.14f * tallScale, e.y + 0.38f * tallScale, e.z, e.yawDeg, walkSwing, 0.20f * tallScale, 0.72f * tallScale, 0.22f * tallScale, tex, emissive)
        drawLimb(e.x + 0.14f * tallScale, e.y + 0.38f * tallScale, e.z, e.yawDeg, -walkSwing, 0.20f * tallScale, 0.72f * tallScale, 0.22f * tallScale, tex, emissive)
        // Left & Right Arms
        drawLimb(e.x - 0.38f * tallScale, e.y + 1.10f * tallScale, e.z, e.yawDeg, -walkSwing, 0.17f * tallScale, 0.64f * tallScale, 0.18f * tallScale, tex, emissive)
        drawLimb(e.x + 0.38f * tallScale, e.y + 1.10f * tallScale, e.z, e.yawDeg, waveAngle, 0.17f * tallScale, 0.64f * tallScale, 0.18f * tallScale, tex, emissive)
    }

    private fun drawLimb(
        wx: Float, wy: Float, wz: Float,
        yaw: Float, swingDeg: Float,
        sx: Float, sy: Float, sz: Float,
        tex: TexId, emissive: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, wx, wy, wz)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(meshes.unitBox, tex, emissive)
    }

    private fun drawPropPart(
        p: WorldProp,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        tex: TexId,
        emissive: Float = 0.04f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
        Matrix.rotateM(modelMatrix, 0, p.yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, p.scale, p.scale, p.scale)
        Matrix.translateM(modelMatrix, 0, lx, ly, lz)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(meshes.unitBox, tex, emissive)
    }

    private fun drawGurney3D(p: WorldProp) {
        // Dark lower draped body / padded chassis (matches dark blocking gurneys in Level !)
        drawPropPart(p, 0f, 0.56f, 0f, 0.90f, 0.62f, 1.94f, TexId.DARK_FABRIC)
        // White top mattress sheet & raised pillow
        drawPropPart(p, 0f, 0.92f, 0f, 0.88f, 0.14f, 1.90f, TexId.WHITE_SHEET)
        drawPropPart(p, 0f, 1.03f, -0.70f, 0.64f, 0.10f, 0.36f, TexId.WHITE_SHEET)
        // Chrome side guard rails (left/right top bars + posts + end push-bars)
        drawPropPart(p, -0.47f, 1.12f, 0f, 0.05f, 0.05f, 1.56f, TexId.CHROME_STEEL)
        drawPropPart(p, 0.47f, 1.12f, 0f, 0.05f, 0.05f, 1.56f, TexId.CHROME_STEEL)
        drawPropPart(p, 0f, 1.12f, -0.98f, 0.94f, 0.06f, 0.06f, TexId.CHROME_STEEL)
        drawPropPart(p, 0f, 1.12f, 0.98f, 0.94f, 0.06f, 0.06f, TexId.CHROME_STEEL)
        for (sx in listOf(-0.47f, 0.47f)) {
            for (sz in listOf(-0.62f, 0f, 0.62f)) {
                drawPropPart(p, sx, 0.96f, sz, 0.045f, 0.30f, 0.045f, TexId.CHROME_STEEL)
            }
        }
        // 4 Chrome legs + 4 Black Rubber Caster Wheels
        for (lx in listOf(-0.38f, 0.38f)) {
            for (lz in listOf(-0.80f, 0.80f)) {
                drawPropPart(p, lx, 0.22f, lz, 0.07f, 0.34f, 0.07f, TexId.CHROME_STEEL)
                drawPropPart(p, lx, 0.09f, lz, 0.09f, 0.18f, 0.18f, TexId.BLACK_RUBBER)
            }
        }
    }

    private fun drawWheelchair3D(p: WorldProp) {
        // Dark padded seat cushion & angled backrest
        drawPropPart(p, 0f, 0.54f, 0.04f, 0.60f, 0.09f, 0.54f, TexId.DARK_FABRIC)
        drawPropPart(p, 0f, 0.88f, -0.22f, 0.58f, 0.62f, 0.08f, TexId.DARK_FABRIC)
        // Chrome tubular frame, armrests, push-handles & footrest
        drawPropPart(p, -0.32f, 0.74f, 0.04f, 0.06f, 0.06f, 0.52f, TexId.CHROME_STEEL)
        drawPropPart(p, 0.32f, 0.74f, 0.04f, 0.06f, 0.06f, 0.52f, TexId.CHROME_STEEL)
        drawPropPart(p, -0.28f, 1.18f, -0.34f, 0.05f, 0.05f, 0.24f, TexId.CHROME_STEEL)
        drawPropPart(p, 0.28f, 1.18f, -0.34f, 0.05f, 0.05f, 0.24f, TexId.CHROME_STEEL)
        drawPropPart(p, 0f, 0.20f, 0.36f, 0.50f, 0.05f, 0.20f, TexId.CHROME_STEEL)
        // 2 Large rear wheels + chrome hubs + 2 front casters
        for (wx in listOf(-0.39f, 0.39f)) {
            drawPropPart(p, wx, 0.37f, -0.08f, 0.07f, 0.72f, 0.72f, TexId.BLACK_RUBBER)
            drawPropPart(p, wx * 1.06f, 0.37f, -0.08f, 0.04f, 0.24f, 0.24f, TexId.CHROME_STEEL)
        }
        drawPropPart(p, -0.28f, 0.14f, 0.28f, 0.06f, 0.24f, 0.24f, TexId.BLACK_RUBBER)
        drawPropPart(p, 0.28f, 0.14f, 0.28f, 0.06f, 0.24f, 0.24f, TexId.BLACK_RUBBER)
    }

    private fun drawMesh(
        mesh: GpuMesh,
        tex: TexId,
        emissive: Float,
        uScale: Float = 1f,
        vScale: Float = 1f
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES30.glUniform1f(uEmissiveLoc, emissive)
        GLES30.glUniform2f(uUvScaleLoc, uScale, vScale)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.get(tex))
        mesh.draw()
    }

    private fun cacheUniforms() {
        uMvpLoc = GLES30.glGetUniformLocation(programId, "uMVP")
        uModelLoc = GLES30.glGetUniformLocation(programId, "uModel")
        uTexLoc = GLES30.glGetUniformLocation(programId, "uTex")
        uCamPosLoc = GLES30.glGetUniformLocation(programId, "uCamPos")
        uCamDirLoc = GLES30.glGetUniformLocation(programId, "uCamDir")
        uAmbientLoc = GLES30.glGetUniformLocation(programId, "uAmbientColor")
        uFogColorLoc = GLES30.glGetUniformLocation(programId, "uFogColor")
        uFogDensityLoc = GLES30.glGetUniformLocation(programId, "uFogDensity")
        uLightColorLoc = GLES30.glGetUniformLocation(programId, "uLightColor")
        uFlashlightLoc = GLES30.glGetUniformLocation(programId, "uFlashlightOn")
        uEmissiveLoc = GLES30.glGetUniformLocation(programId, "uEmissive")
        uSirenPosLoc = GLES30.glGetUniformLocation(programId, "uSirenPos")
        uSirenIntensityLoc = GLES30.glGetUniformLocation(programId, "uSirenIntensity")
        uUvScaleLoc = GLES30.glGetUniformLocation(programId, "uUvScale")
        uHighGraphicsLoc = GLES30.glGetUniformLocation(programId, "uHighGraphics")
    }

    fun release() {
        textures.release()
        meshes.release()
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
    }

    private fun createShaderProgram(vSrc: String, fSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES30.glCreateShader(type)
        GLES30.glShaderSource(id, src)
        GLES30.glCompileShader(id)
        return id
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec2 aUV;

            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform vec2 uUvScale;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec2 vUV;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vUV = aUV * uUvScale;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """#version 300 es
            precision mediump float;

            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec2 vUV;

            uniform sampler2D uTex;
            uniform vec3 uCamPos;
            uniform vec3 uCamDir;
            uniform vec3 uAmbientColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uLightColor;
            uniform float uFlashlightOn;
            uniform float uEmissive;
            uniform vec3 uSirenPos;
            uniform float uSirenIntensity;
            uniform float uHighGraphics;

            out vec4 fragColor;

            void main() {
                vec4 albedo = texture(uTex, vUV);
                vec3 N = normalize(vNormal);
                vec3 toCam = uCamPos - vWorldPos;
                float camDist = length(toCam);
                vec3 V = toCam / max(camDist, 0.001);

                // High Graphics (16+ Full Unredacted): micro-bump & wet floor specular reflection sheen
                float microGrain = 1.0;
                if (uHighGraphics > 0.5) {
                    float wave = sin(vWorldPos.x * 14.0 + vWorldPos.z * 11.0) * cos(vWorldPos.y * 9.0);
                    microGrain = 0.94 + 0.08 * wave;
                }

                // Overhead fluorescent / directional fill lighting
                vec3 upDir = normalize(vec3(0.2, 1.0, 0.15));
                float ceilDiff = max(dot(N, upDir), 0.18);
                vec3 totalLight = uAmbientColor + uLightColor * (ceilDiff * (uHighGraphics > 0.5 ? 0.54 : 0.45));

                if (uHighGraphics > 0.5) {
                    vec3 Htop = normalize(upDir + V);
                    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                    float floorSpec = pow(max(dot(N, Htop), 0.0), 32.0) * 0.28;
                    totalLight += uLightColor * (floorSpec + fresnel * 0.14);
                }

                // Player Headlamp / Flashlight cone
                if (uFlashlightOn > 0.5) {
                    vec3 lightToFrag = normalize(vWorldPos - uCamPos);
                    float spotCos = dot(lightToFrag, normalize(uCamDir));
                    float spot = smoothstep(0.78, 0.96, spotCos);
                    float atten = 1.0 / (1.0 + 0.055 * camDist + 0.012 * camDist * camDist);
                    float ndotl = max(dot(N, -lightToFrag), 0.2);
                    vec3 H = normalize(-lightToFrag + V);
                    float specPow = uHighGraphics > 0.5 ? 40.0 : 24.0;
                    float specMul = uHighGraphics > 0.5 ? 0.42 : 0.25;
                    float spec = pow(max(dot(N, H), 0.0), specPow) * specMul;
                    totalLight += vec3(1.0, 0.96, 0.84) * (spot * atten * (ndotl * 1.35 + spec));
                }

                // Level ! Red Emergency Siren Point Light
                if (uSirenIntensity > 0.01) {
                    vec3 sVec = uSirenPos - vWorldPos;
                    float sDist = length(sVec);
                    float sAtten = uSirenIntensity / (1.0 + 0.08 * sDist * sDist);
                    float sDiff = max(dot(N, normalize(sVec)), 0.25);
                    totalLight += vec3(1.0, 0.08, 0.10) * (sAtten * sDiff);
                }

                vec3 litColor = (albedo.rgb * microGrain) * totalLight + albedo.rgb * uEmissive;

                // Exponential atmospheric distance fog
                float fogFactor = exp(-camDist * uFogDensity);
                fogFactor = clamp(fogFactor, 0.0, 1.0);
                vec3 finalRgb = mix(uFogColor, litColor, fogFactor);

                fragColor = vec4(finalRgb, 1.0);
            }
        """
    }
}
