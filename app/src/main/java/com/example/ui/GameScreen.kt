package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.example.data.AgeTier
import com.example.data.CloudUiState
import com.example.data.EndingType
import com.example.data.FsChatMessage
import com.example.data.GameProgress
import com.example.data.HudSnapshot
import com.example.data.LevelId
import com.example.data.LevelSafety
import com.example.engine.BackroomsRenderer
import com.example.engine.GameEngineBridge
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.FluorescentCream
import com.example.ui.theme.GlitchMagenta
import com.example.ui.theme.LiminalSurface
import com.example.ui.theme.MutedAmber
import com.example.ui.theme.PartypooperBlue
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SodiumYellow
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameScreen(
    bridge: GameEngineBridge,
    hud: HudSnapshot,
    progress: GameProgress,
    isPaused: Boolean,
    activeEnding: EndingType?,
    endingDistanceKm: Float,
    isCloudSignedIn: Boolean,
    chatMessagesState: CloudUiState<List<FsChatMessage>>,
    voiceActive: Boolean,
    onToggleVoice: (Boolean) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onReturnToMenu: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleVhs: () -> Unit,
    onSensitivityChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val renderer = remember(bridge) { BackroomsRenderer(bridge) }
    var flashlightUi by remember { mutableStateOf(bridge.flashlightOn) }
    var sprintUi by remember { mutableStateOf(bridge.sprinting) }
    var showInGameChat by remember { mutableStateOf(false) }
    var quickChatInput by remember { mutableStateOf("") }
    val voicePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleVoice(true)
    }

    // Keep sprint UI synced when entering Level ! / !~
    val isLevelExcl = hud.levelId == LevelId.LEVEL_EXCLAMATION || hud.levelId == LevelId.LEVEL_EXCLAMATION_ALT
    if (isLevelExcl && !sprintUi && bridge.sprinting) {
        sprintUi = true
    }

    BackHandler {
        when {
            activeEnding != null -> onReturnToMenu()
            isPaused -> onResume()
            else -> onPause()
        }
    }

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        // 1. Live OpenGL ES 3.0 3D Viewport
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Touch-look drag surface covering right side & upper viewport
        if (!isPaused && activeEnding == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            bridge.addLookDelta(-dragAmount.x, dragAmount.y)
                        }
                    }
            )
        }

        // 3. Optional VHS Scanlines + Camcorder Frame + Danger Vignette
        if (progress.vhsFilterEnabled) {
            VhsScanlineOverlay(
                dangerAlpha = if (isLevelExcl) {
                    (1f - hud.entityDistanceMeters / 30f).coerceIn(0f, 0.7f)
                } else 0f
            )
        }

        // Portal & Hit Flashes
        if (hud.portalFlashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SodiumYellow.copy(alpha = (hud.portalFlashAlpha * 0.45f).coerceIn(0f, 0.5f)))
            )
        }
        if (hud.hitFlashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EmergencyCrimson.copy(alpha = (hud.hitFlashAlpha * 0.55f).coerceIn(0f, 0.6f)))
            )
        }

        // 4. Center Crosshair
        if (!isPaused && activeEnding == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(6.dp)
                    .background(FluorescentCream.copy(alpha = 0.7f), CircleShape)
            )
        }

        // 5. Top Tactical HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Level & Safety Badge
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = VoidBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hud.safety == LevelSafety.SAFE) SafeEmerald.copy(alpha = 0.6f)
                            else EmergencyCrimson.copy(alpha = 0.85f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "● REC  ${hud.fps} FPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmergencyCrimson
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${hud.levelId.title} · ${hud.levelId.displaySubtitle(hud.ageTier)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FluorescentCream
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = hud.safety.badgeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (hud.safety == LevelSafety.SAFE) SafeEmerald else EmergencyCrimson
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "SANITY - ${hud.sanity}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (hud.sanity > 55) SafeEmerald else EmergencyCrimson
                                )
                                LinearProgressIndicator(
                                    progress = { (hud.sanity / 100f).coerceIn(0f, 1f) },
                                    color = if (hud.sanity > 55) SafeEmerald else EmergencyCrimson,
                                    trackColor = VoidBlack,
                                    modifier = Modifier
                                        .width(96.dp)
                                        .height(6.dp)
                                )
                            }
                        }
                    }
                }

                // Voice, Chat, Audio & Pause buttons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val acc = progress.activeAccount
                    if (isCloudSignedIn && acc != null && acc.canAccessVoiceAndMultiplayer) {
                        Surface(
                            color = if (voiceActive) EmeraldContainer else VoidBlack.copy(alpha = 0.72f),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = {
                                    if (voiceActive) onToggleVoice(false)
                                    else voicePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier.size(48.dp).testTag("hud_voice_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceActive) Icons.Default.Mic else Icons.Default.MicOff,
                                    contentDescription = "Chat de Voz",
                                    tint = if (voiceActive) SafeEmerald else FluorescentCream
                                )
                            }
                        }
                    }
                    if (isCloudSignedIn && acc != null && acc.canAccessChat) {
                        Surface(
                            color = if (showInGameChat) SodiumYellow else VoidBlack.copy(alpha = 0.72f),
                            shape = CircleShape
                        ) {
                            IconButton(
                                onClick = { showInGameChat = !showInGameChat },
                                modifier = Modifier.size(48.dp).testTag("hud_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "Chat",
                                    tint = if (showInGameChat) VoidBlack else FluorescentCream
                                )
                            }
                        }
                    }
                    Surface(
                        color = VoidBlack.copy(alpha = 0.72f),
                        shape = CircleShape
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("hud_mute_button")
                        ) {
                            Icon(
                                imageVector = if (progress.audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Audio",
                                tint = FluorescentCream
                            )
                        }
                    }
                    Surface(
                        color = VoidBlack.copy(alpha = 0.72f),
                        shape = CircleShape
                    ) {
                        IconButton(
                            onClick = onPause,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("hud_pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = "Pausa",
                                tint = SodiumYellow
                            )
                        }
                    }
                }
            }

            if (showInGameChat && !isPaused && activeEnding == null) {
                Surface(
                    color = VoidBlack.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.65f)),
                    modifier = Modifier.widthIn(max = 380.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        val msgs = (chatMessagesState as? CloudUiState.Success)?.data.orEmpty().takeLast(4)
                        msgs.forEach { m ->
                            Text(
                                text = "${m.senderName}: ${m.text}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FluorescentCream
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = quickChatInput,
                                onValueChange = { quickChatInput = it.take(300) },
                                placeholder = { Text("Escribe en tu campo...") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SodiumYellow,
                                    unfocusedBorderColor = MutedAmber,
                                    focusedTextColor = FluorescentCream,
                                    unfocusedTextColor = FluorescentCream
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val txt = quickChatInput.trim()
                                    if (txt.isNotEmpty()) {
                                        onSendChatMessage(txt)
                                        quickChatInput = ""
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = SodiumYellow)
                            }
                        }
                    }
                }
            }

            // Level ! / !~ Progress & Entity Distance Bar
            if (isLevelExcl) {
                val distKm = hud.distanceMeters / 1000f
                val totalKm = hud.totalRunMeters / 1000f
                val frac = (hud.distanceMeters / hud.totalRunMeters).coerceIn(0f, 1f)
                Surface(
                    color = CrimsonContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmergencyCrimson)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = String.format("META EXIT: %.2f / %.2f km", distKm, totalKm),
                                style = MaterialTheme.typography.labelLarge,
                                color = FluorescentCream
                            )
                            Text(
                                text = String.format("ENTIDADES: %.1f m · DIF: %d%%", hud.entityDistanceMeters, hud.difficultyPercent),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hud.entityDistanceMeters < 15f) SodiumYellow else EmergencyCrimson
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = SodiumYellow,
                            trackColor = VoidBlack.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                    }
                }
            }
        }

        // 6. Dialogue & Controls Footer
        if (!isPaused && activeEnding == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Active Dialogue Bubble (Moais "🗿🗿🗿", Partypoopers, M.E.G., Async)
                AnimatedVisibility(
                    visible = hud.activeDialogue != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    hud.activeDialogue?.let { dlg ->
                        Surface(
                            color = LiminalSurface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.7f)),
                            modifier = Modifier.widthIn(max = 520.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(dlg.speaker, style = MaterialTheme.typography.titleMedium, color = SodiumYellow)
                                    Surface(
                                        color = PartypooperBlue.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = dlg.badge,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = FluorescentCream,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(dlg.text, style = MaterialTheme.typography.bodyLarge, color = FluorescentCream)
                            }
                        }
                    }
                }

                // Controls Row: Left Virtual Joystick + Right Action Cluster
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    VirtualJoystick(
                        onMove = { x, y ->
                            bridge.moveX = x
                            bridge.moveY = y
                        }
                    )

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Context-sensitive Interact Prompt Button
                        if (hud.nearPrompt != null) {
                            Button(
                                onClick = { bridge.requestInteract() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SodiumYellow,
                                    contentColor = VoidBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("interact_button")
                            ) {
                                Icon(Icons.Default.TouchApp, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = hud.nearPrompt,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Flashlight toggle
                            Surface(
                                color = if (flashlightUi) SodiumYellow.copy(alpha = 0.9f) else LiminalSurface.copy(alpha = 0.85f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.6f))
                            ) {
                                IconButton(
                                    onClick = {
                                        flashlightUi = !flashlightUi
                                        bridge.flashlightOn = flashlightUi
                                    },
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("flashlight_button")
                                ) {
                                    Icon(
                                        imageVector = if (flashlightUi) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                        contentDescription = "Linterna",
                                        tint = if (flashlightUi) VoidBlack else FluorescentCream
                                    )
                                }
                            }

                            // Sprint toggle
                            Surface(
                                color = if (sprintUi) EmergencyCrimson else LiminalSurface.copy(alpha = 0.85f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, if (sprintUi) FluorescentCream else MutedAmber)
                            ) {
                                IconButton(
                                    onClick = {
                                        sprintUi = !sprintUi
                                        bridge.sprinting = sprintUi
                                    },
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("sprint_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                                        contentDescription = "Correr",
                                        tint = FluorescentCream
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Pause Overlay
        if (isPaused && activeEnding == null) {
            PauseOverlay(
                progress = progress,
                onResume = onResume,
                onRetry = onRetry,
                onReturnToMenu = onReturnToMenu,
                onToggleVhs = onToggleVhs,
                onSensitivityChange = onSensitivityChange
            )
        }

        // 8. Ending Overlay (YOU ARE ENTITY, YOU CHEATED, ESCAPED)
        if (activeEnding != null) {
            EndingOverlay(
                ending = activeEnding,
                ageTier = progress.activeAccount?.ageTier ?: AgeTier.FULL_UNREDACTED,
                totalGoalKm = hud.totalRunMeters / 1000f,
                distanceKm = endingDistanceKm,
                onRetry = onRetry,
                onReturnToMenu = onReturnToMenu
            )
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit
) {
    val maxRadiusPx = with(LocalDensity.current) { 46.dp.toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(128.dp)
            .background(VoidBlack.copy(alpha = 0.42f), CircleShape)
            .border(1.5.dp, SodiumYellow.copy(alpha = 0.55f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val candidate = knobOffset + dragAmount
                    val len = sqrt(candidate.x * candidate.x + candidate.y * candidate.y)
                    val clamped = if (len > maxRadiusPx) {
                        Offset(candidate.x / len * maxRadiusPx, candidate.y / len * maxRadiusPx)
                    } else {
                        candidate
                    }
                    knobOffset = clamped
                    onMove(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                }
            }
            .testTag("virtual_joystick")
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(48.dp)
                .background(SodiumYellow.copy(alpha = 0.88f), CircleShape)
                .border(2.dp, VoidBlack, CircleShape)
        )
    }
}

@Composable
private fun VhsScanlineOverlay(dangerAlpha: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        // Horizontal VHS scanlines
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = Color.Black.copy(alpha = 0.12f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5f
            )
            y += 6f
        }
        // Subtle danger vignette when entities are close
        if (dangerAlpha > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        EmergencyCrimson.copy(alpha = dangerAlpha)
                    ),
                    radius = size.maxDimension * 0.65f
                )
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    progress: GameProgress,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onReturnToMenu: () -> Unit,
    onToggleVhs: () -> Unit,
    onSensitivityChange: (Float) -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.82f))
            .padding(24.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = LiminalSurface),
            border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("PAUSA // CINTA VHS", style = MaterialTheme.typography.headlineMedium, color = SodiumYellow)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filtro VHS / Scanlines", style = MaterialTheme.typography.bodyLarge, color = FluorescentCream)
                    Switch(
                        checked = progress.vhsFilterEnabled,
                        onCheckedChange = { onToggleVhs() },
                        modifier = Modifier.testTag("vhs_switch")
                    )
                }

                Column {
                    Text(
                        text = String.format("Sensibilidad de cámara: %.1fx", progress.lookSensitivity),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedAmber
                    )
                    Slider(
                        value = progress.lookSensitivity,
                        onValueChange = onSensitivityChange,
                        valueRange = 0.4f..2.2f,
                        colors = SliderDefaults.colors(
                            thumbColor = SodiumYellow,
                            activeTrackColor = SodiumYellow
                        )
                    )
                }

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_resume_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("REANUDAR", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, MutedAmber),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_retry_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("REINTENTAR NIVEL", style = MaterialTheme.typography.labelLarge, color = FluorescentCream)
                }

                OutlinedButton(
                    onClick = onReturnToMenu,
                    border = BorderStroke(1.dp, EmergencyCrimson.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_menu_button")
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = EmergencyCrimson)
                    Spacer(Modifier.width(6.dp))
                    Text("VOLVER AL MENÚ", style = MaterialTheme.typography.labelLarge, color = EmergencyCrimson)
                }
            }
        }
    }
}

@Composable
private fun EndingOverlay(
    ending: EndingType,
    ageTier: AgeTier,
    totalGoalKm: Float,
    distanceKm: Float,
    onRetry: () -> Unit,
    onReturnToMenu: () -> Unit
) {
    val accent = when {
        ending.isVictory -> SafeEmerald
        ending == EndingType.YOU_CHEATED -> GlitchMagenta
        else -> EmergencyCrimson
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        val artRes = when (ending) {
            EndingType.YOU_ARE_ENTITY -> R.drawable.img_ending_entity
            EndingType.YOU_CHEATED -> R.drawable.img_ending_cheated
            else -> R.drawable.img_menu_hero
        }
        Image(
            painter = painterResource(id = artRes),
            contentDescription = ending.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.42f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(VoidBlack.copy(alpha = 0.65f), VoidBlack.copy(alpha = 0.92f))
                    )
                )
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = LiminalSurface.copy(alpha = 0.94f)),
            border = BorderStroke(1.5.dp, accent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 480.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Icon(
                    imageVector = if (ending.isVictory) Icons.Default.EmojiEvents else Icons.Default.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = ending.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = ending.displaySubtitle(ageTier),
                    style = MaterialTheme.typography.labelLarge,
                    color = FluorescentCream,
                    textAlign = TextAlign.Center
                )
                if (distanceKm > 0f) {
                    Surface(
                        color = if (ending.isVictory) EmeraldContainer else CrimsonContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = String.format("Distancia alcanzada: %.2f / %.2f km", distanceKm, totalGoalKm),
                            style = MaterialTheme.typography.titleMedium,
                            color = FluorescentCream,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                Text(
                    text = ending.displayDescription(ageTier),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FluorescentCream.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("ending_retry_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("REINTENTAR", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onReturnToMenu,
                    border = BorderStroke(1.dp, MutedAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ending_menu_button")
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = FluorescentCream)
                    Spacer(Modifier.width(8.dp))
                    Text("MENÚ PRINCIPAL", style = MaterialTheme.typography.labelLarge, color = FluorescentCream)
                }
            }
        }
    }
}
