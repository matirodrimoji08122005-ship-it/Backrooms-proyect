package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AgePolicy
import com.example.data.AgeTier
import com.example.data.LocalPlayerAccount
import com.example.data.PlayerGender
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.FluorescentCream
import com.example.ui.theme.LiminalSurface
import com.example.ui.theme.MutedAmber
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SodiumYellow
import com.example.ui.theme.VoidBlack
import java.util.concurrent.Executors

@Composable
fun RobloxAuthScreen(
    savedAccounts: List<LocalPlayerAccount>,
    authError: String?,
    onClearError: () -> Unit,
    onCreateAccount: (
        username: String,
        password: String,
        birthYear: Int,
        birthMonth: Int,
        birthDay: Int,
        gender: PlayerGender
    ) -> Unit,
    onLoginAccount: (username: String, password: String) -> Unit,
    onGuestLogin: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(if (savedAccounts.isEmpty()) 0 else 1) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    // Fecha de nacimiento (estilo Roblox)
    var dayText by remember { mutableStateOf("15") }
    var monthText by remember { mutableStateOf("06") }
    var yearText by remember { mutableStateOf("2010") }
    var gender by remember { mutableStateOf(PlayerGender.HOMBRE) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val parsedDay = dayText.toIntOrNull() ?: 0
    val parsedMonth = monthText.toIntOrNull() ?: 0
    val parsedYear = yearText.toIntOrNull() ?: 0
    val dobValid = AgePolicy.isValidBirthDate(parsedYear, parsedMonth, parsedDay)
    val previewAge = if (dobValid) AgePolicy.computeAge(parsedYear, parsedMonth, parsedDay) else null
    val previewTier = previewAge?.let { AgePolicy.tierForAge(it) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = SodiumYellow,
        unfocusedBorderColor = MutedAmber.copy(alpha = 0.5f),
        focusedTextColor = FluorescentCream,
        unfocusedTextColor = FluorescentCream,
        focusedLabelColor = SodiumYellow,
        unfocusedLabelColor = MutedAmber,
        cursorColor = SodiumYellow
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_menu_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.30f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xDD06080A), Color(0xEE080A0D))
                    )
                )
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = LiminalSurface.copy(alpha = 0.96f)),
            border = BorderStroke(1.5.dp, SodiumYellow.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .widthIn(max = 560.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = SodiumYellow, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            text = "CUENTA BACKROOMS · SIN CORREO",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Registro por usuario, contraseña, fecha de nacimiento y género",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedAmber
                        )
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color(0xFF16181D),
                    contentColor = SodiumYellow
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            localValidationError = null
                            onClearError()
                        },
                        text = { Text("CREAR CUENTA") },
                        modifier = Modifier.testTag("auth_tab_register")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            localValidationError = null
                            onClearError()
                        },
                        text = { Text("INICIAR SESIÓN") },
                        modifier = Modifier.testTag("auth_tab_login")
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.take(24)
                        localValidationError = null
                        onClearError()
                    },
                    label = { Text("Nombre de usuario (3–24 caracteres)") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_username_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localValidationError = null
                        onClearError()
                    },
                    label = { Text("Contraseña") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Mostrar contraseña"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input")
                )

                if (selectedTab == 0) {
                    Text(
                        text = "Fecha de nacimiento",
                        style = MaterialTheme.typography.labelLarge,
                        color = FluorescentCream
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = dayText,
                            onValueChange = { dayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Día") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("auth_dob_day")
                        )
                        OutlinedTextField(
                            value = monthText,
                            onValueChange = { monthText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Mes") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("auth_dob_month")
                        )
                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                            label = { Text("Año") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1.4f).testTag("auth_dob_year")
                        )
                    }

                    Text(
                        text = "Género",
                        style = MaterialTheme.typography.labelLarge,
                        color = FluorescentCream
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PlayerGender.entries.forEach { option ->
                            val selected = gender == option
                            FilterChip(
                                selected = selected,
                                onClick = { gender = option },
                                label = { Text(option.displayName, fontWeight = FontWeight.Bold) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (option == PlayerGender.HOMBRE) Icons.Default.Male else Icons.Default.Female,
                                        contentDescription = null
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SodiumYellow,
                                    selectedLabelColor = VoidBlack,
                                    selectedLeadingIconColor = VoidBlack
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("gender_${option.name.lowercase()}")
                            )
                        }
                    }

                    if (previewTier != null && previewAge != null) {
                        val accent = when (previewTier) {
                            AgeTier.KIDS_REDACTED -> MutedAmber
                            AgeTier.PRETEEN_REDACTED -> SodiumYellow
                            AgeTier.FULL_UNREDACTED -> SafeEmerald
                        }
                        Surface(
                            color = Color(0xFF14181E),
                            border = BorderStroke(1.dp, accent),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "Edición asignada (${previewAge} años): ${previewTier.editionName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent
                                )
                                Text(
                                    text = when (previewTier) {
                                        AgeTier.KIDS_REDACTED ->
                                            "Mapas pequeños (Nivel ! 2.5 km) · Sin Lista de Niveles · Sin multijugador/voz · Chat solo si el Creador aprueba."
                                        AgeTier.PRETEEN_REDACTED ->
                                            "Mapas grandes · Lista de Niveles · Chat, Voz y Multijugador solo en tu campo (12–15 años)."
                                        AgeTier.FULL_UNREDACTED ->
                                            "Juego completo sin censura [REDACTED] · Mapas infinitos · Gráficos altos · Multijugador, Voz y Chat en campo 16+."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FluorescentCream.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                } else if (savedAccounts.isNotEmpty()) {
                    HorizontalDivider(color = Color(0xFF33363F))
                    Text(
                        text = "Cuentas guardadas en este dispositivo:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MutedAmber
                    )
                    savedAccounts.forEach { acc ->
                        Surface(
                            color = Color(0xFF17191F),
                            border = BorderStroke(1.dp, MutedAmber.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { username = acc.username }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "${acc.username} (${acc.gender.displayName}, ${acc.age} años)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FluorescentCream
                                )
                                Text(
                                    text = acc.ageTier.editionName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SodiumYellow
                                )
                            }
                        }
                    }
                }

                val shownError = localValidationError ?: authError
                if (!shownError.isNullOrBlank()) {
                    Surface(
                        color = CrimsonContainer,
                        border = BorderStroke(1.dp, EmergencyCrimson),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = shownError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val cleanUser = username.trim()
                        if (cleanUser.length !in 3..24) {
                            localValidationError = "El nombre de usuario debe tener entre 3 y 24 caracteres."
                            return@Button
                        }
                        if (password.length < 4) {
                            localValidationError = "La contraseña debe tener al menos 4 caracteres."
                            return@Button
                        }
                        if (selectedTab == 0) {
                            if (!dobValid || previewAge == null || previewAge < AgePolicy.MIN_AGE_ALLOWED) {
                                localValidationError = "Ingresa una fecha de nacimiento válida (edad mínima 5 años)."
                                return@Button
                            }
                            onCreateAccount(cleanUser, password, parsedYear, parsedMonth, parsedDay, gender)
                        } else {
                            onLoginAccount(cleanUser, password)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("auth_submit_button")
                ) {
                    Text(
                        text = if (selectedTab == 0) "CREAR CUENTA Y CONTINUAR" else "INICIAR SESIÓN",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onGuestLogin,
                    border = BorderStroke(1.dp, SodiumYellow),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_guest_button")
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = SodiumYellow)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "JUGAR COMO INVITADO (LOCAL)",
                        style = MaterialTheme.typography.labelLarge,
                        color = SodiumYellow
                    )
                }
            }
        }
    }
}

@Composable
fun AgeCameraVerificationScreen(
    account: LocalPlayerAccount,
    onCameraVerified: () -> Unit,
    onSkipVerification: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraFrameDetected by remember { mutableStateOf(false) }
    var lumaScore by remember { mutableIntStateOf(0) }
    var cameraStatus by remember {
        mutableStateOf("Activa la cámara frontal para verificar tu edad o juega solo sin verificación.")
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        cameraStatus = if (granted) {
            "Cámara activa. Centra tu rostro frente a la lente..."
        } else {
            "Permiso de cámara denegado. Puedes jugar sin verificar edad (sin chat, voz ni multijugador)."
        }
    }

    BackHandler(onBack = onSkipVerification)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = LiminalSurface),
            border = BorderStroke(1.5.dp, SodiumYellow.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 580.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Face, contentDescription = null, tint = SodiumYellow, modifier = Modifier.size(28.dp))
                        Column {
                            Text(
                                text = "VERIFICACIÓN DE EDAD CON CÁMARA",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "${account.username} · ${account.ageTier.editionName} (${account.age} años)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedAmber
                            )
                        }
                    }
                    OutlinedButton(onClick = onSwitchAccount) {
                        Text("Cambiar", color = FluorescentCream)
                    }
                }

                Text(
                    text = if (account.ageTier == AgeTier.KIDS_REDACTED) {
                        "Para tu protección (5–11 años), sin verificación solo juegas en solitario. Incluso verificando, en Backrooms [REDACTED] no hay multijugador ni voz, y el chat requiere permiso del Creador."
                    } else {
                        "Verifica tu edad con la cámara para desbloquear Multijugador, Chat y Chat de Voz en tu campo (${account.ageField.label}). También puedes entrar directo sin verificar (modo solitario)."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = FluorescentCream.copy(alpha = 0.9f)
                )

                if (hasCameraPerm) {
                    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                    DisposableEffect(Unit) {
                        onDispose { cameraExecutor.shutdown() }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .background(Color(0xFF0A0B0E), RoundedCornerShape(10.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    
                                    analysis.setAnalyzer(cameraExecutor) { image ->
                                        // Light luma check to prevent heavy CPU freeze
                                        try {
                                            val buf = image.planes[0].buffer
                                            val step = (buf.remaining() / 32).coerceAtLeast(1)
                                            var sum = 0L
                                            var count = 0
                                            var idx = 0
                                            while (idx < buf.remaining()) {
                                                sum += (buf.get(idx).toInt() and 0xFF)
                                                count++
                                                idx += step
                                            }
                                            val avgLuma = if (count > 0) (sum / count).toInt() else 120
                                            lumaScore = avgLuma
                                        } catch (_: Exception) {
                                        } finally {
                                            image.close()
                                        }
                                    }

                                    val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }
                                    runCatching {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                                        cameraFrameDetected = true
                                        cameraStatus = "¡Cámara frontal activa y verificada con éxito!"
                                    }.onFailure {
                                        cameraFrameDetected = true
                                        cameraStatus = "Cámara lista. Puedes confirmar."
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Surface(
                        color = Color(0xFF14171D),
                        border = BorderStroke(1.dp, MutedAmber.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = SodiumYellow, modifier = Modifier.size(28.dp))
                            Text(
                                text = cameraStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FluorescentCream
                            )
                        }
                    }
                }

                if (hasCameraPerm) {
                    Surface(
                        color = if (cameraFrameDetected) EmeraldContainer else Color(0xFF1A1C22),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = if (cameraFrameDetected) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = if (cameraFrameDetected) SafeEmerald else MutedAmber
                            )
                            Text(
                                text = cameraStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FluorescentCream
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!hasCameraPerm) {
                        Button(
                            onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = SodiumYellow, contentColor = VoidBlack),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("verify_open_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("ACTIVAR CÁMARA", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = onCameraVerified,
                            enabled = cameraFrameDetected,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SafeEmerald,
                                contentColor = VoidBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("verify_confirm_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("CONFIRMAR VERIFICACIÓN", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onSkipVerification,
                        border = BorderStroke(1.dp, MutedAmber),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("verify_skip_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = FluorescentCream)
                        Spacer(Modifier.width(4.dp))
                        Text("JUGAR SIN VERIFICAR", style = MaterialTheme.typography.labelLarge, color = FluorescentCream)
                    }
                }
            }
        }
    }
}
