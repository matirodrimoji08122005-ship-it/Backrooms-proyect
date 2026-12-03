package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.VerifiedUser
import com.example.R
import com.example.data.AgePolicy
import com.example.data.AgeTier
import com.example.data.EndingType
import com.example.data.GameProgress
import com.example.data.LevelCategory
import com.example.data.LevelId
import com.example.data.LevelSafety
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
fun MenuScreen(
    progress: GameProgress,
    securityNotice: String?,
    onDismissNotice: () -> Unit,
    onEnterBackrooms: () -> Unit,
    onEnterBonusRoom: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenSocial: () -> Unit,
    onOpenCameraVerify: () -> Unit,
    onSwitchAccount: () -> Unit,
    onOpenSecurity: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleVhs: () -> Unit,
    onToggleHighGraphics: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit
) {
    var showUpdateLog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val isBanned = progress.securityRecord.isCurrentlyBanned(System.currentTimeMillis())
    val levelListBlockedByHack = progress.securityRecord.levelListBlockedByHack
    val account = progress.activeAccount
    val tier = account?.ageTier ?: AgeTier.FULL_UNREDACTED
    val levelListBlockedByAge = account != null && !account.canAccessLevelList
    val highGraphicsActive = progress.highGraphicsOverride ?: tier.highGraphics

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1114))
    ) {
        // User-provided Main Menu image
        Image(
            painter = painterResource(id = R.drawable.img_menu_hero),
            contentDescription = "The Backrooms Menu",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Left & top atmospheric scrim keeping menu text crisp while showcasing the full landscape Poolrooms scene
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xDC06080A),
                        0.26f to Color(0xAA06080A),
                        0.45f to Color(0x220A0E12),
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xD006080A),
                            Color(0x6606080A),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Centered Title tailored to player Age Tier (5-11 [REDACTED], 12-15 Endless [REDACTED], 16+ Endless Uncensored + High Graphics)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                Text(
                    text = tier.menuHeadline,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (tier == AgeTier.KIDS_REDACTED) 28.sp else 23.sp,
                        letterSpacing = 1.5.sp
                    ),
                    color = Color.White
                )
                Text(
                    text = buildAnnotatedString {
                        if (tier != AgeTier.FULL_UNREDACTED) {
                            withStyle(SpanStyle(color = EmergencyCrimson, fontWeight = FontWeight.Bold)) {
                                append(tier.menuSubline)
                            }
                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                append(if (tier == AgeTier.KIDS_REDACTED) " Survival · Mapas Pequeños" else " · Mapas Grandes")
                            }
                        } else {
                            withStyle(SpanStyle(color = SafeEmerald, fontWeight = FontWeight.Bold)) {
                                append("JUEGO COMPLETO · MAPAS INFINITOS · GRÁFICOS ALTOS")
                            }
                        }
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                if (account != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = Color(0xCC11151B),
                        border = BorderStroke(
                            1.dp,
                            if (account.ageVerifiedWithCamera) SafeEmerald.copy(alpha = 0.7f) else MutedAmber.copy(alpha = 0.7f)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .clickable(onClick = onOpenCameraVerify)
                            .testTag("menu_account_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = if (account.ageVerifiedWithCamera) SafeEmerald else MutedAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${account.username} (${account.gender.displayName}, ${account.age}a) · " +
                                    if (account.ageVerifiedWithCamera) "Verificado" else "Sin verificar (Toca)",
                                style = MaterialTheme.typography.labelMedium,
                                color = FluorescentCream
                            )
                        }
                    }
                }
            }

            if (!securityNotice.isNullOrBlank()) {
                Surface(
                    color = CrimsonContainer.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, SodiumYellow),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .clickable(onClick = onDismissNotice)
                ) {
                    Text(
                        text = securityNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Left-aligned Menu Options (Start Game, Multijugador/Chat, Update Log, Level List, Bonus Room)
            Column(
                verticalArrangement = Arrangement.spacedBy(0.dp),
                horizontalAlignment = Alignment.Start,
                modifier = Modifier
                    .widthIn(max = 350.dp)
                    .padding(start = 4.dp)
            ) {
                if (isBanned) {
                    Surface(
                        color = CrimsonContainer.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, EmergencyCrimson),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSecurity)
                            .padding(bottom = 4.dp)
                            .testTag("menu_ban_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = EmergencyCrimson, modifier = Modifier.size(18.dp))
                            Text(
                                text = "BANEADO POR HACKS · TOCA PARA APELAR",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
                MenuTextOption(
                    text = if (isBanned) "Start Game [BLOQUEADO]" else "Start Game",
                    fontSize = 21,
                    color = if (isBanned) EmergencyCrimson.copy(alpha = 0.85f) else Color.White,
                    testTag = "enter_backrooms_button",
                    onClick = if (isBanned) onOpenSecurity else onEnterBackrooms
                )
                MenuTextOption(
                    text = if (tier == AgeTier.KIDS_REDACTED) "Chat (Permiso Creador)" else "Chat, Voz y Multijugador",
                    fontSize = 20,
                    color = SodiumYellow,
                    testTag = "social_hub_button",
                    onClick = if (isBanned) onOpenSecurity else onOpenSocial
                )
                MenuTextOption(
                    text = "Update Log",
                    fontSize = 20,
                    testTag = "update_log_button",
                    onClick = { showUpdateLog = true }
                )
                MenuTextOption(
                    text = when {
                        isBanned -> "Level List [BLOQUEADO]"
                        levelListBlockedByHack -> "Level List [PROHIBIDO]"
                        levelListBlockedByAge -> "Level List [SOLO +12]"
                        else -> "Level List"
                    },
                    fontSize = 20,
                    color = if (isBanned || levelListBlockedByHack || levelListBlockedByAge) MutedAmber else Color.White,
                    testTag = "level_archive_button",
                    onClick = if (isBanned) onOpenSecurity else onOpenLevels
                )
                if (!levelListBlockedByAge) {
                    MenuTextOption(
                        text = if (isBanned) "Bonus Room [BLOQUEADO]" else "Bonus Room",
                        fontSize = 15,
                        color = if (isBanned) EmergencyCrimson.copy(alpha = 0.7f) else FluorescentCream.copy(alpha = 0.88f),
                        testTag = "bonus_room_button",
                        onClick = if (isBanned) onOpenSecurity else onEnterBonusRoom
                    )
                }
            }

            // Bottom Footer: v 1.5.5 + Audio left, Security + Settings gear right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "v 1.5.5",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("menu_mute_button")
                    ) {
                        Icon(
                            imageVector = if (progress.audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Audio",
                            tint = Color.White
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onOpenSecurity,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("menu_security_button")
                    ) {
                        Icon(
                            imageVector = if (isBanned) Icons.Default.Lock else Icons.Default.Shield,
                            contentDescription = "Seguridad Anti-Hacks",
                            tint = if (isBanned) EmergencyCrimson else SafeEmerald,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("menu_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Ajustes",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }

        // Update Log Modal
        if (showUpdateLog) {
            BackHandler { showUpdateLog = false }
            MenuPopupDialog(
                title = "Update Log · v 1.5.5",
                onDismiss = { showUpdateLog = false }
            ) {
                Text(
                    text = "• Texturas reales del Nivel ! (pasillo de hospital, puertas laterales, camillas y luces rojas de EXIT + barra SANITY - 100).",
                    style = MaterialTheme.typography.bodyLarge,
                    color = FluorescentCream
                )
                Text(
                    text = "• Nuevos niveles reales: Positives (0, 1, 2, 4, 11, 37 Poolrooms, 94, 521, 3999), Negatives (-1, -2), Sub-Levels (!, !~, Fun) y Enigmatic (🗿, Joke Hub, Bonus Room).",
                    style = MaterialTheme.typography.bodyLarge,
                    color = FluorescentCream
                )
                Text(
                    text = "• Regla de oro: TODOS los niveles son Clase Safe con Moais (🗿🗿🗿), Partypoopers, M.E.G. y Async — excepto los ! y Nivel Fun =).",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SafeEmerald
                )
            }
        }

        // Settings Modal
        if (showSettings) {
            BackHandler { showSettings = false }
            MenuPopupDialog(
                title = "Ajustes",
                onDismiss = { showSettings = false }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sonido del juego", style = MaterialTheme.typography.bodyLarge, color = FluorescentCream)
                    Switch(
                        checked = !progress.audioMuted,
                        onCheckedChange = { onToggleMute() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filtro VHS / Scanlines", style = MaterialTheme.typography.bodyLarge, color = FluorescentCream)
                    Switch(
                        checked = progress.vhsFilterEnabled,
                        onCheckedChange = { onToggleVhs() }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gráficos Altos (Reflejos 3D)", style = MaterialTheme.typography.bodyLarge, color = SafeEmerald)
                    Switch(
                        checked = highGraphicsActive,
                        onCheckedChange = onToggleHighGraphics
                    )
                }
                Column {
                    Text(
                        text = String.format("Sensibilidad cámara: %.1fx", progress.lookSensitivity),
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
                    onClick = {
                        showSettings = false
                        onSwitchAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonContainer, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Cambiar Cuenta / Cerrar Sesión")
                }
            }
        }
    }
}

@Composable
private fun MenuTextOption(
    text: String,
    fontSize: Int,
    color: Color = Color.White,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = fontSize.sp,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
    }
}

@Composable
private fun MenuPopupDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .clickable(onClick = onDismiss)
            .padding(20.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 500.dp)
                .background(Color(0xFF121212))
                .border(2.dp, Color(0xFFD0D0D0))
                .clickable(enabled = false, onClick = {})
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                }
            }
            HorizontalDivider(color = Color(0xFF444444))
            content()
        }
    }
}

@Composable
fun LevelArchiveScreen(
    progress: GameProgress,
    onSelectLevel: (LevelId) -> Unit,
    onOpenEndings: () -> Unit,
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<LevelCategory?>(null) }

    BackHandler {
        if (selectedCategory != null) {
            selectedCategory = null
        } else {
            onBack()
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        // Framed Level List Panel matching reference screenshot
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .background(Color(0xFF101010))
                .border(2.dp, Color(0xFFDCDCDC))
        ) {
            // Header bar with Clipboard icon + "Level List"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181818))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        if (selectedCategory != null) selectedCategory = null else onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("levels_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Assignment,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = selectedCategory?.let { "Level List · ${it.label}" } ?: "Level List",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
            }

            HorizontalDivider(thickness = 2.dp, color = Color(0xFF888888))

            val levelListProhibited = !progress.securityRecord.canEnterViaLevelList(System.currentTimeMillis())
            if (levelListProhibited) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CrimsonContainer)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = EmergencyCrimson, modifier = Modifier.size(18.dp))
                    Text(
                        text = "ENTRADAS POR LISTA DE NIVELES PROHIBIDAS POR HACKS",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            val activeCat = selectedCategory
            if (activeCat == null) {
                // 5-Category Stack: Positives, Negatives, Sub-Levels, Enigmatic, Endings
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    CategoryBannerRow(
                        title = "Positives",
                        subtitle = "0, 1, 2, 4, 11, 37 Poolrooms, 94, 521, 3999",
                        previewKind = CategoryPreviewKind.POSITIVES,
                        modifier = Modifier.weight(1f),
                        testTag = "cat_positives",
                        onClick = { selectedCategory = LevelCategory.POSITIVES }
                    )
                    HorizontalDivider(thickness = 1.5.dp, color = Color(0xFF2D2D2D))
                    CategoryBannerRow(
                        title = "Negatives",
                        subtitle = "Nivel -1, Nivel -2 (Clase Safe)",
                        previewKind = CategoryPreviewKind.NEGATIVES,
                        modifier = Modifier.weight(1f),
                        testTag = "cat_negatives",
                        onClick = { selectedCategory = LevelCategory.NEGATIVES }
                    )
                    HorizontalDivider(thickness = 1.5.dp, color = Color(0xFF2D2D2D))
                    CategoryBannerRow(
                        title = "Sub-Levels",
                        subtitle = "Nivel ! (10 km), Nivel !~ (5 km), Nivel Fun =)",
                        previewKind = CategoryPreviewKind.SUB_LEVELS,
                        modifier = Modifier.weight(1f),
                        testTag = "cat_sublevels",
                        onClick = { selectedCategory = LevelCategory.SUB_LEVELS }
                    )
                    HorizontalDivider(thickness = 1.5.dp, color = Color(0xFF2D2D2D))
                    CategoryBannerRow(
                        title = "Enigmatic",
                        subtitle = "Nivel 🗿, Joke Hub, Bonus Room",
                        previewKind = CategoryPreviewKind.ENIGMATIC,
                        modifier = Modifier.weight(1f),
                        testTag = "cat_enigmatic",
                        onClick = { selectedCategory = LevelCategory.ENIGMATIC }
                    )
                    HorizontalDivider(thickness = 1.5.dp, color = Color(0xFF2D2D2D))
                    CategoryBannerRow(
                        title = "Endings",
                        subtitle = "Desbloqueados: ${progress.unlockedEndings.size}/${EndingType.entries.size}",
                        previewKind = CategoryPreviewKind.ENDINGS,
                        modifier = Modifier.weight(1f),
                        testTag = "endings_archive_button",
                        onClick = onOpenEndings
                    )
                }
            } else {
                // Levels inside selected category
                val categoryLevels = LevelId.entries.filter { it.category == activeCat }
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                items(categoryLevels) { level ->
                        val isSafe = level.safety == LevelSafety.SAFE
                        val discovered = level in progress.discoveredLevels
                        val activeTier = progress.activeAccount?.ageTier ?: AgeTier.FULL_UNREDACTED
                        Card(
                            colors = CardDefaults.cardColors(containerColor = LiminalSurface),
                            border = BorderStroke(
                                1.dp,
                                if (isSafe) SafeEmerald.copy(alpha = 0.45f) else EmergencyCrimson.copy(alpha = 0.75f)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${level.title} — ${level.displaySubtitle(activeTier)}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = if (isSafe) EmeraldContainer else CrimsonContainer,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSafe) Icons.Default.Shield else Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = if (isSafe) SafeEmerald else EmergencyCrimson,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isSafe) "SAFE" else "HOSTIL",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSafe) SafeEmerald else EmergencyCrimson
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = level.displayDescription(activeTier),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FluorescentCream.copy(alpha = 0.85f)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (discovered) "EXPLORADO" else "DISPONIBLE",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (discovered) SafeEmerald else MutedAmber
                                    )
                                    val canEnterFromList = progress.securityRecord.canEnterViaLevelList(System.currentTimeMillis())
                                    Button(
                                        onClick = { onSelectLevel(level) },
                                        enabled = canEnterFromList,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSafe) SodiumYellow else EmergencyCrimson,
                                            contentColor = if (isSafe) VoidBlack else Color.White,
                                            disabledContainerColor = CrimsonContainer,
                                            disabledContentColor = EmergencyCrimson
                                        ),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("play_level_${level.name.lowercase()}")
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                !canEnterFromList -> Icons.Default.Lock
                                                level == LevelId.LEVEL_EXCLAMATION || level == LevelId.LEVEL_EXCLAMATION_ALT ->
                                                    Icons.AutoMirrored.Filled.DirectionsRun
                                                else -> Icons.Default.PlayArrow
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (canEnterFromList) "ENTRAR" else "PROHIBIDO",
                                            style = MaterialTheme.typography.labelLarge
                                        )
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

private enum class CategoryPreviewKind {
    POSITIVES,
    NEGATIVES,
    SUB_LEVELS,
    ENIGMATIC,
    ENDINGS
}

@Composable
private fun CategoryBannerRow(
    title: String,
    subtitle: String,
    previewKind: CategoryPreviewKind,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(Color(0xFF0A0A0A))
            .testTag(testTag)
    ) {
        // Right-aligned bespoke 3D perspective miniature illustration
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCategoryScenePreview(previewKind)
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to Color(0xFF0B0B0B),
                    0.42f to Color(0xFA0B0B0B),
                    0.66f to Color(0x550B0B0B),
                    1.0f to Color.Transparent
                )
            )
        }

        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.74f)
            )
        }
    }
}

private fun DrawScope.drawCategoryScenePreview(kind: CategoryPreviewKind) {
    val w = size.width
    val h = size.height
    val x0 = w * 0.42f
    val pw = w - x0

    when (kind) {
        CategoryPreviewKind.POSITIVES -> {
            // Level 0 damp yellow wallpaper corner + ceiling tiles
            drawRect(Color(0xFF8A7A34), Offset(x0, 0f), Size(pw, h))
            val rightWall = Path().apply {
                moveTo(x0 + pw * 0.56f, 0f)
                lineTo(w, 0f)
                lineTo(w, h)
                lineTo(x0 + pw * 0.56f, h)
                close()
            }
            drawPath(rightWall, Color(0xFFBBA446))
            val carpet = Path().apply {
                moveTo(x0 + pw * 0.14f, h * 0.74f)
                lineTo(x0 + pw * 0.56f, h * 0.74f)
                lineTo(x0 + pw * 0.42f, h)
                lineTo(x0, h)
                close()
            }
            drawPath(carpet, Color(0xFF5D4E23))
            // Wall vertical seams
            for (i in 1..4) {
                val sx = x0 + pw * (0.14f * i)
                drawLine(Color(0x55423718), Offset(sx, 0f), Offset(sx, h * 0.74f), strokeWidth = 2f)
            }
            drawLine(Color(0xFF423718), Offset(x0 + pw * 0.56f, 0f), Offset(x0 + pw * 0.56f, h), strokeWidth = 3f)
        }

        CategoryPreviewKind.NEGATIVES -> {
            // Grey monochrome perspective corridor vanishing to a centered doorway
            drawRect(Color(0xFF989CA2), Offset(x0, 0f), Size(pw, h))
            val vx = x0 + pw * 0.56f
            val vy = h * 0.46f
            // Floor trapezoid
            drawPath(
                Path().apply {
                    moveTo(vx - pw * 0.08f, vy + h * 0.20f)
                    lineTo(vx + pw * 0.08f, vy + h * 0.20f)
                    lineTo(w, h)
                    lineTo(x0 + pw * 0.18f, h)
                    close()
                },
                Color(0xFF282B30)
            )
            // Vanishing doorway
            drawRect(Color(0xFF1B1D21), Offset(vx - pw * 0.09f, h * 0.16f), Size(pw * 0.18f, h * 0.54f))
            drawRect(Color(0xFF555960), Offset(vx - pw * 0.06f, h * 0.22f), Size(pw * 0.12f, h * 0.45f))
            drawLine(Color(0xFF202226), Offset(x0, h * 0.38f), Offset(vx - pw * 0.09f, h * 0.40f), strokeWidth = 3f)
            drawLine(Color(0xFF202226), Offset(w, h * 0.38f), Offset(vx + pw * 0.09f, h * 0.40f), strokeWidth = 3f)
        }

        CategoryPreviewKind.SUB_LEVELS -> {
            // Level ! dark hospital hallway with red emergency glow + industrial stairwell rail
            drawRect(Color(0xFF242628), Offset(x0, 0f), Size(pw, h))
            val hx = x0 + pw * 0.42f
            drawRect(Color(0xFF52565A), Offset(hx, h * 0.18f), Size(pw * 0.28f, h * 0.62f))
            drawRect(Color(0xFF9B1B24), Offset(hx + pw * 0.07f, h * 0.06f), Size(pw * 0.14f, h * 0.08f))
            drawRect(Color(0xFF561015), Offset(x0 + pw * 0.20f, h * 0.78f), Size(pw * 0.65f, h * 0.22f))
            // Metal stairs / railing silhouette on far right
            val rx = x0 + pw * 0.76f
            drawLine(Color(0xFF111214), Offset(rx, h), Offset(rx + pw * 0.12f, 0f), strokeWidth = 6f)
            drawLine(Color(0xFF111214), Offset(rx + pw * 0.10f, h), Offset(w, 0f), strokeWidth = 6f)
            for (step in 1..4) {
                val sy = h * (step * 0.2f)
                drawLine(Color(0xFF151618), Offset(rx, sy), Offset(w, sy), strokeWidth = 4f)
            }
        }

        CategoryPreviewKind.ENIGMATIC -> {
            // Atmospheric twilight skyline & reflective lake (Enigmatic / Moai island)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF6B7884), Color(0xFF9EAAB4), Color(0xFF434C54))
                ),
                topLeft = Offset(x0, 0f),
                size = Size(pw, h * 0.65f)
            )
            drawRect(Color(0xFF2C343D), Offset(x0, h * 0.65f), Size(pw, h * 0.35f))
            val ridge = Path().apply {
                moveTo(x0, h * 0.66f)
                lineTo(x0 + pw * 0.28f, h * 0.36f)
                lineTo(x0 + pw * 0.48f, h * 0.54f)
                lineTo(x0 + pw * 0.72f, h * 0.42f)
                lineTo(w, h * 0.62f)
                lineTo(w, h * 0.68f)
                close()
            }
            drawPath(ridge, Color(0xFF262D34))
            // Subtle Moai silhouette crest on mountain
            drawRect(Color(0xFF1A1F24), Offset(x0 + pw * 0.48f, h * 0.34f), Size(pw * 0.05f, h * 0.20f))
        }

        CategoryPreviewKind.ENDINGS -> {
            // Crimson-pink glass partition corridor & bright perspective exit wall
            drawRect(Color(0xFF7B2B4B), Offset(x0, 0f), Size(pw, h))
            val wallX = x0 + pw * 0.48f
            drawPath(
                Path().apply {
                    moveTo(wallX, h * 0.12f)
                    lineTo(w, 0f)
                    lineTo(w, h)
                    lineTo(wallX, h * 0.90f)
                    close()
                },
                Color(0xFFC28AA4)
            )
            // Glass window mullions on left side
            drawRect(
                Color(0xFF4A182D),
                Offset(x0 + pw * 0.12f, h * 0.10f),
                Size(pw * 0.30f, h * 0.76f),
                style = Stroke(width = 4f)
            )
            drawLine(Color(0xFF4A182D), Offset(x0 + pw * 0.27f, h * 0.10f), Offset(x0 + pw * 0.27f, h * 0.86f), strokeWidth = 3f)
            drawLine(Color(0xFF4A182D), Offset(x0 + pw * 0.12f, h * 0.48f), Offset(x0 + pw * 0.42f, h * 0.48f), strokeWidth = 3f)
        }
    }
}

@Composable
fun EndingsArchiveScreen(
    progress: GameProgress,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0A))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .background(Color(0xFF101010))
                .border(2.dp, Color(0xFFDCDCDC))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF181818))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("endings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Endings", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(
                        "Desbloqueados: ${progress.unlockedEndings.size}/${EndingType.entries.size} · Récord !: ${String.format("%.2f km", progress.bestExclamationKm)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedAmber
                    )
                }
            }

            HorizontalDivider(thickness = 2.dp, color = Color(0xFF888888))

            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(EndingType.entries) { ending ->
                    val unlocked = ending in progress.unlockedEndings
                    val accent = when {
                        !unlocked -> MutedAmber.copy(alpha = 0.45f)
                        ending.isVictory -> SafeEmerald
                        else -> EmergencyCrimson
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LiminalSurface),
                        border = BorderStroke(1.dp, accent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val activeTier = progress.activeAccount?.ageTier ?: AgeTier.FULL_UNREDACTED
                                Text(
                                    text = ending.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (unlocked) Color.White else MutedAmber
                                )
                                Text(
                                    text = ending.displaySubtitle(activeTier),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent
                                )
                                Text(
                                    text = ending.displayDescription(activeTier),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FluorescentCream.copy(alpha = if (unlocked) 0.9f else 0.55f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
