package com.example.ui

import android.Manifest
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AgeTier
import com.example.data.ChatPermissionStatus
import com.example.data.CloudUiState
import com.example.data.FsChatMessage
import com.example.data.FsChatPermissionRequest
import com.example.data.FsMultiplayerPlayer
import com.example.data.FsMultiplayerRoom
import com.example.data.LevelId
import com.example.data.LocalPlayerAccount
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.FluorescentCream
import com.example.ui.theme.LiminalSurface
import com.example.ui.theme.MutedAmber
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SodiumYellow
import com.example.ui.theme.VoidBlack

@Composable
fun SocialHubScreen(
    account: LocalPlayerAccount,
    isCloudSignedIn: Boolean,
    isCreator: Boolean,
    cloudNotice: String?,
    cloudLoading: Boolean,
    chatPermissionStatus: ChatPermissionStatus,
    chatMessagesState: CloudUiState<List<FsChatMessage>>,
    roomsState: CloudUiState<List<FsMultiplayerRoom>>,
    activeRoomId: String?,
    roomPlayersState: CloudUiState<List<FsMultiplayerPlayer>>,
    creatorRequestsState: CloudUiState<List<FsChatPermissionRequest>>,
    voiceActive: Boolean,
    voiceMicLevel: Float,
    onGoogleConnect: (Activity) -> Unit,
    onOpenCameraVerify: () -> Unit,
    onRequestKidsChatPermission: () -> Unit,
    onSendChatMessage: (String) -> Unit,
    onCreateRoom: (String) -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onLaunchMultiplayerGame: (LevelId) -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onDecideCreatorRequest: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val activity = context as? Activity

    val tabs = remember(account.ageTier, isCreator) {
        buildList {
            add("Chat (${account.ageField.label})")
            if (account.ageTier != AgeTier.KIDS_REDACTED) {
                add("Multijugador & Voz")
            }
            if (isCreator) {
                add("Panel Creador")
            }
        }
    }
    var selectedTab by remember(tabs.size) { mutableIntStateOf(0) }
    var messageInput by remember { mutableStateOf("") }
    var roomNameInput by remember { mutableStateOf("Sala ${account.username}") }

    val voicePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleVoice(true)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = SodiumYellow,
        unfocusedBorderColor = MutedAmber.copy(alpha = 0.5f),
        focusedTextColor = FluorescentCream,
        unfocusedTextColor = FluorescentCream,
        cursorColor = SodiumYellow
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0C))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .background(Color(0xFF101216))
                .border(2.dp, Color(0xFFDCDCDC))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181B21))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp).testTag("social_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                    Icon(Icons.Default.Groups, contentDescription = null, tint = SodiumYellow)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${account.username} · ${account.ageTier.editionName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${account.ageField.label} · ${if (account.ageVerifiedWithCamera) "Cámara verificada" else "Sin verificar"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (account.ageVerifiedWithCamera) SafeEmerald else MutedAmber
                        )
                    }
                }

                if (!isCloudSignedIn && activity != null) {
                    Button(
                        onClick = { onGoogleConnect(activity) },
                        enabled = !cloudLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                        modifier = Modifier.height(48.dp).testTag("social_google_connect_button")
                    ) {
                        if (cloudLoading) {
                            CircularProgressIndicator(Modifier.size(20.dp), VoidBlack, strokeWidth = 2.dp)
                        } else {
                            Text("Conectar Nube", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else if (isCloudSignedIn) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = SafeEmerald)
                        Text("En línea", style = MaterialTheme.typography.labelLarge, color = SafeEmerald)
                    }
                }
            }

            if (!cloudNotice.isNullOrBlank()) {
                Surface(
                    color = CrimsonContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cloudNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            if (!isCloudSignedIn) {
                Surface(
                    color = Color(0xFF161A22),
                    border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = SodiumYellow, modifier = Modifier.size(18.dp))
                        Text(
                            text = "MODO LOCAL / INVITADO ACTIVO (Sin Google requerido)",
                            style = MaterialTheme.typography.labelMedium,
                            color = FluorescentCream
                        )
                    }
                }
            }

            if (!account.ageVerifiedWithCamera && !isCreator) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(24.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LiminalSurface),
                        border = BorderStroke(1.dp, EmergencyCrimson),
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = EmergencyCrimson)
                                Text("Edad sin verificar con cámara", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            }
                            Text(
                                text = "Elegiste jugar sin verificar edad. Para usar Chat, Chat de Voz o Multijugador debes verificar con la cámara.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FluorescentCream
                            )
                            Button(
                                onClick = onOpenCameraVerify,
                                colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("social_verify_camera_btn")
                            ) {
                                Text("VERIFICAR CON CÁMARA", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                return@Box
            }

            TabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                containerColor = Color(0xFF15171D),
                contentColor = SodiumYellow
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF33363F))

            val currentTabTitle = tabs.getOrNull(selectedTab).orEmpty()
            when {
                currentTabTitle.startsWith("Chat") -> {
                    if (account.ageTier == AgeTier.KIDS_REDACTED && !isCreator && chatPermissionStatus != ChatPermissionStatus.APPROVED) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize().padding(20.dp)
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = LiminalSurface),
                                border = BorderStroke(1.dp, MutedAmber),
                                modifier = Modifier.widthIn(max = 480.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Text(
                                        text = "Permiso requerido del Creador (Backrooms [REDACTED])",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = SodiumYellow
                                    )
                                    Text(
                                        text = "Estado actual: ${chatPermissionStatus.label}. En la edición 5–11 años no hay multijugador ni voz, y el chat solo se habilita si el Creador acepta tu solicitud.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FluorescentCream
                                    )
                                    if (chatPermissionStatus == ChatPermissionStatus.NONE || chatPermissionStatus == ChatPermissionStatus.DENIED) {
                                        Button(
                                            onClick = onRequestKidsChatPermission,
                                            colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("request_creator_chat_btn")
                                        ) {
                                            Text("SOLICITAR PERMISO AL CREADOR", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                when (chatMessagesState) {
                                    is CloudUiState.Loading -> item {
                                        Text("Cargando mensajes del campo...", color = MutedAmber)
                                    }
                                    is CloudUiState.Error -> item {
                                        Text("Error: ${chatMessagesState.message}", color = EmergencyCrimson)
                                    }
                                    is CloudUiState.Success -> {
                                        if (chatMessagesState.data.isEmpty()) {
                                            item {
                                                Text(
                                                    "Aún no hay mensajes en ${account.ageField.label}. ¡Saluda!",
                                                    color = MutedAmber
                                                )
                                            }
                                        } else {
                                            items(chatMessagesState.data, key = { it.id }) { msg ->
                                                Surface(
                                                    color = Color(0xFF1A1D24),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Text(msg.senderName, style = MaterialTheme.typography.labelLarge, color = SodiumYellow)
                                                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = FluorescentCream)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = messageInput,
                                    onValueChange = { messageInput = it.take(300) },
                                    placeholder = { Text("Mensaje para ${account.ageField.label}...") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                                )
                                Button(
                                    onClick = {
                                        val txt = messageInput.trim()
                                        if (txt.isNotEmpty()) {
                                            onSendChatMessage(txt)
                                            messageInput = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                                    modifier = Modifier.height(52.dp).testTag("chat_send_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                                }
                            }
                        }
                    }
                }

                currentTabTitle.startsWith("Multijugador") -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    ) {
                        // Voice Chat Bar
                        Surface(
                            color = Color(0xFF161A20),
                            border = BorderStroke(1.dp, if (voiceActive) SafeEmerald else MutedAmber.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (voiceActive) "Chat de Voz ACTIVO (${account.ageField.label})" else "Chat de Voz desactivado",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (voiceActive) SafeEmerald else FluorescentCream
                                    )
                                    LinearProgressIndicator(
                                        progress = { voiceMicLevel.coerceIn(0f, 1f) },
                                        color = SafeEmerald,
                                        trackColor = VoidBlack,
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Button(
                                    onClick = {
                                        if (voiceActive) {
                                            onToggleVoice(false)
                                        } else {
                                            voicePermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (voiceActive) EmergencyCrimson else SafeEmerald,
                                        contentColor = VoidBlack
                                    ),
                                    modifier = Modifier.height(48.dp).testTag("voice_toggle_btn")
                                ) {
                                    Icon(if (voiceActive) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (voiceActive) "Silenciar" else "Hablar")
                                }
                            }
                        }

                        if (activeRoomId == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = roomNameInput,
                                    onValueChange = { roomNameInput = it.take(40) },
                                    label = { Text("Nombre de nueva sala") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f).testTag("mp_room_name_input")
                                )
                                Button(
                                    onClick = { onCreateRoom(roomNameInput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                                    modifier = Modifier.height(52.dp).testTag("mp_create_room_btn")
                                ) {
                                    Text("CREAR SALA")
                                }
                            }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                when (roomsState) {
                                    is CloudUiState.Loading -> item { Text("Buscando salas en ${account.ageField.label}...", color = MutedAmber) }
                                    is CloudUiState.Error -> item { Text("Error: ${roomsState.message}", color = EmergencyCrimson) }
                                    is CloudUiState.Success -> {
                                        if (roomsState.data.isEmpty()) {
                                            item { Text("No hay salas activas en ${account.ageField.label}. ¡Crea la primera!", color = MutedAmber) }
                                        } else {
                                            items(roomsState.data, key = { it.id }) { room ->
                                                Card(
                                                    colors = CardDefaults.cardColors(containerColor = LiminalSurface),
                                                    border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.5f))
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                                                    ) {
                                                        Column {
                                                            Text(room.roomName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                                            Text("${room.ageField} · Nivel: ${room.levelId}", style = MaterialTheme.typography.bodyMedium, color = MutedAmber)
                                                        }
                                                        Button(
                                                            onClick = { onJoinRoom(room.id) },
                                                            colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald, contentColor = VoidBlack),
                                                            modifier = Modifier.height(48.dp)
                                                        ) {
                                                            Text("UNIRSE")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { onLaunchMultiplayerGame(LevelId.LEVEL_0) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald, contentColor = VoidBlack),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("mp_enter_world_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("ENTRAR AL JUEGO EN SALA")
                                }
                                OutlinedButton(
                                    onClick = onLeaveRoom,
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Text("Salir", color = EmergencyCrimson)
                                }
                            }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                if (roomPlayersState is CloudUiState.Success) {
                                    items(roomPlayersState.data, key = { it.userId }) { pl ->
                                        Surface(
                                            color = Color(0xFF1A1D24),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Text("${pl.username} (${pl.gender})", color = Color.White)
                                                Text(
                                                    text = if (pl.voiceSpeaking) "Hablando · ${pl.levelId}" else pl.levelId,
                                                    color = if (pl.voiceSpeaking) SafeEmerald else MutedAmber
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    // Panel del Creador (matirodrimoji08122005@gmail.com)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = SafeEmerald)
                            Text(
                                "Solicitudes de chat (Backrooms [REDACTED] 5–11 años)",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            when (creatorRequestsState) {
                                is CloudUiState.Loading -> item { Text("Cargando solicitudes...", color = MutedAmber) }
                                is CloudUiState.Error -> item { Text("Error: ${creatorRequestsState.message}", color = EmergencyCrimson) }
                                is CloudUiState.Success -> {
                                    if (creatorRequestsState.data.isEmpty()) {
                                        item { Text("No hay solicitudes registradas.", color = MutedAmber) }
                                    } else {
                                        items(creatorRequestsState.data, key = { it.userId }) { req ->
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = LiminalSurface),
                                                border = BorderStroke(1.dp, SodiumYellow.copy(alpha = 0.45f))
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${req.username} (${req.age} años)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                                        Text("Estado: ${req.status}", style = MaterialTheme.typography.bodyMedium, color = MutedAmber)
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        IconButton(
                                                            onClick = { onDecideCreatorRequest(req.userId, true) },
                                                            modifier = Modifier.size(48.dp).background(EmeraldContainer, RoundedCornerShape(8.dp))
                                                        ) {
                                                            Icon(Icons.Default.Check, contentDescription = "Aprobar", tint = SafeEmerald)
                                                        }
                                                        IconButton(
                                                            onClick = { onDecideCreatorRequest(req.userId, false) },
                                                            modifier = Modifier.size(48.dp).background(CrimsonContainer, RoundedCornerShape(8.dp))
                                                        ) {
                                                            Icon(Icons.Default.Close, contentDescription = "Rechazar", tint = EmergencyCrimson)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
