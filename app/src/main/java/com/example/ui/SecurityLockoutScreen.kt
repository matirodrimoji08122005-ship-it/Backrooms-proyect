package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.security.AntiCheatEngine
import com.example.security.BanTier
import com.example.security.SecurityRecord
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmergencyCrimson
import com.example.ui.theme.FluorescentCream
import com.example.ui.theme.LiminalSurface
import com.example.ui.theme.MutedAmber
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SodiumYellow
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay

@Composable
fun SecurityLockoutScreen(
    record: SecurityRecord,
    onSubmitAppeal: (Boolean) -> Unit,
    onSubmitFalsePositiveReview: (String) -> Unit,
    onReturnToMenu: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var acceptedRules by remember { mutableStateOf(false) }
    var falsePositiveNote by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    BackHandler(onBack = onReturnToMenu)

    val isBanned = record.isCurrentlyBanned(nowMs)
    val canAppeal = record.canAppealNow(nowMs)
    val remainingBan = record.remainingBanMs(nowMs)
    val remainingAppeal = record.remainingAppealMs(nowMs)

    val accentColor = when (record.banTier) {
        BanTier.NONE -> SafeEmerald
        BanTier.TEMP_1_DAY -> SodiumYellow
        BanTier.PERMANENT_1_HOUR_APPEAL, BanTier.PERMANENT_FINAL, BanTier.UNBAN_HACK_1_MONTH -> EmergencyCrimson
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF140608), VoidBlack, Color(0xFF1A070A))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .background(LiminalSurface)
                .border(2.dp, accentColor)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1A0D10))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = onReturnToMenu,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("security_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver al menú", tint = Color.White)
                }
                Icon(
                    imageVector = if (isBanned) Icons.Default.Lock else Icons.Default.Shield,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "SISTEMA ANTI-HACKS [REDACTED]",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (isBanned) CrimsonContainer else Color(0xFF123624),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = if (isBanned) "BLOQUEADO" else "ACTIVO",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = accentColor.copy(alpha = 0.6f))

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Active Ban Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF191214)),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isBanned) Icons.Default.Warning else Icons.Default.Security,
                                contentDescription = null,
                                tint = accentColor
                            )
                            Text(
                                text = record.banTier.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = accentColor
                            )
                        }

                        if (record.reason.isNotEmpty()) {
                            Text(
                                text = record.reason,
                                style = MaterialTheme.typography.bodyLarge,
                                color = FluorescentCream
                            )
                        } else {
                            Text(
                                text = "Protección estricta en tiempo real contra speedhacks, no-clip, inyección de memoria, teletransporte y hacks de unban.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = FluorescentCream
                            )
                        }

                        if (isBanned) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = VoidBlack.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("DURACIÓN DEL BAN", style = MaterialTheme.typography.labelSmall, color = MutedAmber)
                                        Text(
                                            text = if (remainingBan == Long.MAX_VALUE) "PARA SIEMPRE" else AntiCheatEngine.formatDuration(remainingBan),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmergencyCrimson
                                        )
                                    }
                                }
                                Surface(
                                    color = VoidBlack.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("APELACIÓN DISPONIBLE", style = MaterialTheme.typography.labelSmall, color = MutedAmber)
                                        val appealText = when {
                                            record.banTier == BanTier.PERMANENT_FINAL -> "SIN APELACIONES"
                                            canAppeal -> "DISPONIBLE AHORA"
                                            else -> AntiCheatEngine.formatDuration(remainingAppeal)
                                        }
                                        Text(
                                            text = appealText,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (canAppeal) SafeEmerald else SodiumYellow
                                        )
                                    }
                                }
                            }
                        }

                        if (record.levelListBlockedByHack) {
                            Surface(
                                color = CrimsonContainer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, EmergencyCrimson.copy(alpha = 0.75f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "PROHIBICIÓN ACTIVA: Las entradas por Lista de Niveles están bloqueadas permanentemente para esta cuenta por infracción de hacks.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FluorescentCream,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Rules & Escalation Summary
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131518)),
                    border = BorderStroke(1.dp, Color(0xFF3A3F47)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "REGLAS ESTRICTAS DE SEGURIDAD",
                            style = MaterialTheme.typography.titleMedium,
                            color = SodiumYellow
                        )
                        Text(
                            text = "1. Si juegas con hacks serás bloqueado al instante incluso en el menú (apelación disponible en 1 día) y se prohibirán las entradas por Lista de Niveles.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FluorescentCream.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "2. Si no sigues las reglas tras una sanción, no podrás jugar para siempre (esta vez tendrás 1 última oportunidad de apelar en 1 hora).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FluorescentCream.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "3. Si usas o inyectas un hack de Unban o alteras archivos/reloj, recibirás un ban automático de 1 mes aunque tengas unban.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmergencyCrimson
                        )
                        Text(
                            text = "4. ¿Ban por accidente sin usar hacks? Si fuiste sancionado por error (lag o choque cerca de la salida en Nivel !), puedes pedir 1 revisión de dispositivo limpio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SafeEmerald
                        )
                    }
                }

                // Appeal Section when banned
                if (isBanned && record.banTier != BanTier.PERMANENT_FINAL) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF15181C)),
                        border = BorderStroke(1.dp, if (canAppeal) SafeEmerald else MutedAmber.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = acceptedRules,
                                    onCheckedChange = { acceptedRules = it },
                                    colors = CheckboxDefaults.colors(checkedColor = SafeEmerald),
                                    modifier = Modifier.testTag("appeal_rules_checkbox")
                                )
                                Text(
                                    text = "Acepto seguir estrictamente las reglas y no usar hacks ni hacks de unban.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FluorescentCream
                                )
                            }

                            Button(
                                onClick = { onSubmitAppeal(acceptedRules) },
                                enabled = canAppeal && acceptedRules,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SafeEmerald,
                                    contentColor = VoidBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("submit_appeal_button")
                            ) {
                                Icon(Icons.Default.Gavel, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                val btnText = if (canAppeal) {
                                    "ENVIAR APELACIÓN"
                                } else {
                                    "APELAR DISPONIBLE EN ${AntiCheatEngine.formatDuration(remainingAppeal)}"
                                }
                                Text(btnText, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Accidental / False-Positive Ban Review Section (when device is clean and not a hard unban/injection flag)
                if (isBanned && record.canRequestFalsePositiveReview(nowMs)) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF101C19)),
                        border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = SafeEmerald)
                                Text(
                                    text = "¿BAN POR ACCIDENTE? REVISIÓN DE FALSO POSITIVO",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SafeEmerald
                                )
                            }
                            Text(
                                text = "Si te banearon sin usar hacks (ej. lag o bug cerca del final del Nivel !), describe lo ocurrido. El sistema escaneará tu dispositivo en vivo para verificar que está 100% limpio (solo 1 uso).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FluorescentCream.copy(alpha = 0.9f)
                            )
                            OutlinedTextField(
                                value = falsePositiveNote,
                                onValueChange = { falsePositiveNote = it },
                                label = { Text("Describe qué pasó (mín. 8 caracteres)") },
                                placeholder = { Text("Ej: Estaba en Nivel ! al 99.9% sin hacks y hubo lag") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = FluorescentCream,
                                    focusedBorderColor = SafeEmerald,
                                    unfocusedBorderColor = MutedAmber.copy(alpha = 0.5f),
                                    focusedLabelColor = SafeEmerald,
                                    unfocusedLabelColor = MutedAmber
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("false_positive_input")
                            )
                            Button(
                                onClick = { onSubmitFalsePositiveReview(falsePositiveNote) },
                                enabled = falsePositiveNote.trim().length >= 8,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SafeEmerald,
                                    contentColor = VoidBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("false_positive_submit_button")
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("VERIFICAR DISPOSITIVO Y REVISAR BAN", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onReturnToMenu,
                    border = BorderStroke(1.dp, MutedAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("security_return_menu_button")
                ) {
                    Text("VOLVER AL MENÚ", style = MaterialTheme.typography.labelLarge, color = FluorescentCream)
                }
            }
        }
    }
}
