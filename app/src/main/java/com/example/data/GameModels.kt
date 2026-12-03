package com.example.data

import androidx.annotation.Keep
import com.example.security.SecurityRecord
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale

enum class PlayerGender(val displayName: String) {
    HOMBRE("Hombre"),
    MUJER("Mujer");

    companion object {
        fun safeFrom(raw: String?): PlayerGender =
            entries.firstOrNull { it.name == raw } ?: HOMBRE
    }
}

enum class AgeField(val label: String) {
    FIELD_KIDS_5_12("Campo 5–12 años"),
    FIELD_12_15("Campo 12–15 años"),
    FIELD_16_PLUS("Campo 16+ años");

    companion object {
        fun safeFrom(raw: String?): AgeField =
            entries.firstOrNull { it.name == raw } ?: FIELD_KIDS_5_12
    }
}

enum class AgeTier(
    val editionName: String,
    val menuHeadline: String,
    val menuSubline: String,
    val ageRangeLabel: String,
    val canUseLevelList: Boolean,
    val canUseMultiplayer: Boolean,
    val canUseVoiceChat: Boolean,
    val requiresCreatorChatApproval: Boolean,
    val highGraphics: Boolean,
    val isInfiniteMaps: Boolean,
    val mapScale: Float,
    val exclamationMeters: Float
) {
    KIDS_REDACTED(
        editionName = "Backrooms [REDACTED]",
        menuHeadline = "THE BACKROOMS",
        menuSubline = "[REDACTED]",
        ageRangeLabel = "5–11 años",
        canUseLevelList = false,
        canUseMultiplayer = false,
        canUseVoiceChat = false,
        requiresCreatorChatApproval = true,
        highGraphics = false,
        isInfiniteMaps = false,
        mapScale = 0.58f,
        exclamationMeters = 2500f
    ),
    PRETEEN_REDACTED(
        editionName = "Backrooms: The Endless Escape [REDACTED]",
        menuHeadline = "BACKROOMS: THE ENDLESS ESCAPE",
        menuSubline = "[REDACTED]",
        ageRangeLabel = "12–15 años",
        canUseLevelList = true,
        canUseMultiplayer = true,
        canUseVoiceChat = true,
        requiresCreatorChatApproval = false,
        highGraphics = false,
        isInfiniteMaps = false,
        mapScale = 1.45f,
        exclamationMeters = 10000f
    ),
    FULL_UNREDACTED(
        editionName = "Backrooms: The Endless Escape",
        menuHeadline = "BACKROOMS: THE ENDLESS ESCAPE",
        menuSubline = "Juego Completo · Gráficos Altos",
        ageRangeLabel = "16+ años",
        canUseLevelList = true,
        canUseMultiplayer = true,
        canUseVoiceChat = true,
        requiresCreatorChatApproval = false,
        highGraphics = true,
        isInfiniteMaps = true,
        mapScale = 1.55f,
        exclamationMeters = 10000f
    );

    companion object {
        fun safeFrom(raw: String?): AgeTier =
            entries.firstOrNull { it.name == raw } ?: KIDS_REDACTED
    }
}

enum class ChatPermissionStatus(val label: String) {
    NONE("Sin solicitar"),
    PENDING("Pendiente de aprobación del Creador"),
    APPROVED("Aprobado por el Creador"),
    DENIED("Rechazado por el Creador");

    companion object {
        fun safeFrom(raw: String?): ChatPermissionStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

object AgePolicy {
    const val CREATOR_EMAIL = "matirodrimoji08122005@gmail.com"
    const val MIN_AGE_ALLOWED = 5
    const val MAX_AGE_ALLOWED = 120

    fun computeAge(
        birthYear: Int,
        birthMonth: Int,
        birthDay: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val curYear = cal.get(Calendar.YEAR)
        val curMonth = cal.get(Calendar.MONTH) + 1
        val curDay = cal.get(Calendar.DAY_OF_MONTH)
        var age = curYear - birthYear
        if (curMonth < birthMonth || (curMonth == birthMonth && curDay < birthDay)) {
            age -= 1
        }
        return age.coerceAtLeast(0)
    }

    fun isValidBirthDate(year: Int, month: Int, day: Int): Boolean {
        if (year !in 1910..2025 || month !in 1..12) return false
        val maxDay = when (month) {
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        return day in 1..maxDay
    }

    fun tierForAge(age: Int): AgeTier = when {
        age < 12 -> AgeTier.KIDS_REDACTED
        age <= 15 -> AgeTier.PRETEEN_REDACTED
        else -> AgeTier.FULL_UNREDACTED
    }

    fun fieldForTier(tier: AgeTier): AgeField = when (tier) {
        AgeTier.KIDS_REDACTED -> AgeField.FIELD_KIDS_5_12
        AgeTier.PRETEEN_REDACTED -> AgeField.FIELD_12_15
        AgeTier.FULL_UNREDACTED -> AgeField.FIELD_16_PLUS
    }

    fun hashPassword(username: String, rawPassword: String): String {
        val normalized = "${username.trim().lowercase(Locale.ROOT)}::$rawPassword::backrooms_vhs"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sanitizeTextForTier(text: String, tier: AgeTier): String {
        if (tier != AgeTier.FULL_UNREDACTED) return text
        return text
            .replace(" [REDACTED]", "")
            .replace("[REDACTED] ", "")
            .replace("[REDACTED]", "")
            .replace("  ", " ")
            .trim()
    }
}

data class LocalPlayerAccount(
    val accountKey: String = "",
    val username: String = "",
    val passwordHash: String = "",
    val gender: PlayerGender = PlayerGender.HOMBRE,
    val birthYear: Int = 2010,
    val birthMonth: Int = 1,
    val birthDay: Int = 1,
    val age: Int = 16,
    val ageTier: AgeTier = AgeTier.FULL_UNREDACTED,
    val ageField: AgeField = AgeField.FIELD_16_PLUS,
    val ageVerifiedWithCamera: Boolean = false,
    val playedWithoutVerification: Boolean = false,
    val chatApprovedByCreator: Boolean = false,
    val firebaseUid: String = ""
) {
    val canAccessChat: Boolean
        get() = when (ageTier) {
            AgeTier.KIDS_REDACTED -> ageVerifiedWithCamera && chatApprovedByCreator
            AgeTier.PRETEEN_REDACTED, AgeTier.FULL_UNREDACTED -> ageVerifiedWithCamera
        }

    val canAccessVoiceAndMultiplayer: Boolean
        get() = ageVerifiedWithCamera && ageTier.canUseMultiplayer && ageTier.canUseVoiceChat

    val canAccessLevelList: Boolean
        get() = ageTier.canUseLevelList
}

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class FsPlayerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val passwordHash: String = "",
    val gender: String = PlayerGender.HOMBRE.name,
    val birthYear: Int = 2010,
    val birthMonth: Int = 1,
    val birthDay: Int = 1,
    val age: Int = 16,
    val ageTier: String = AgeTier.FULL_UNREDACTED.name,
    val ageField: String = AgeField.FIELD_16_PLUS.name,
    val ageVerifiedWithCamera: Boolean = false,
    val chatApprovedByCreator: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsChatPermissionRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val age: Int = 8,
    val ageField: String = AgeField.FIELD_KIDS_5_12.name,
    val status: String = ChatPermissionStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val ageField: String = AgeField.FIELD_16_PLUS.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMultiplayerRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val roomName: String = "",
    val ageField: String = AgeField.FIELD_16_PLUS.name,
    val levelId: String = LevelId.LEVEL_0.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMultiplayerPlayer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val gender: String = PlayerGender.HOMBRE.name,
    val ageField: String = AgeField.FIELD_16_PLUS.name,
    val levelId: String = LevelId.LEVEL_0.name,
    val x: Double = 0.0,
    val z: Double = 0.0,
    val yawDeg: Double = 0.0,
    val voiceSpeaking: Boolean = false,
    val voiceMicLevel: Double = 0.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class LevelSafety(val badgeLabel: String) {
    SAFE("CLASE: SAFE · SIN ENTIDADES HOSTILES"),
    HOSTILE("CLASE: PELIGRO · ENTIDADES HOSTILES")
}

enum class LevelCategory(val label: String, val subtitle: String) {
    POSITIVES("Positives", "Niveles 0, 1, 2, 4, 11, 37, 94, 521, 3999"),
    NEGATIVES("Negatives", "Niveles -1 y -2 (Clase Safe)"),
    SUB_LEVELS("Sub-Levels", "Nivel !, Nivel !~ y Nivel Fun =)"),
    ENIGMATIC("Enigmatic", "Nivel 🗿, Joke Hub y Bonus Room")
}

enum class LevelId(
    val title: String,
    val subtitle: String,
    val safety: LevelSafety,
    val category: LevelCategory,
    val description: String
) {
    LEVEL_0(
        title = "Nivel 0",
        subtitle = "El Vestíbulo [REDACTED]",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Laberinto infinito de paredes amarillas húmedas y luces fluorescentes. Clase Safe: conecta con Nivel 1, Nivel -1, Nivel 🗿, Nivel 521 y Nivel Fun =)."
    ),
    LEVEL_1(
        title = "Nivel 1",
        subtitle = "Zona Habitable",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Almacén brutalista de concreto húmedo con pilares, cajas de suministros y Base Alpha del M.E.G. Clase Safe sin entidades hostiles."
    ),
    LEVEL_2(
        title = "Nivel 2",
        subtitle = "Sueños de Tuberías",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Túnel industrial estrecho cubierto de tuberías de vapor y lámparas cálidas. Clase Safe: conecta con Nivel 1, Nivel 4 y Nivel !~."
    ),
    LEVEL_4(
        title = "Nivel 4",
        subtitle = "Oficina Abandonada",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Oficinas corporativas vacías bajo lluvia eterna tras las ventanas. Clase Safe con agentes M.E.G., Async y Partypoopers guías."
    ),
    LEVEL_11(
        title = "Nivel 11",
        subtitle = "La Ciudad Infinita",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Metrópolis liminal infinita bajo un cielo crepuscular inmóvil. Clase Safe con patrullas M.E.G., Async y Moais."
    ),
    LEVEL_37(
        title = "Nivel 37",
        subtitle = "Poolrooms · Sublimidad",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Piscinas infinitas de azulejo blanco y agua turquesa brillante con eco relajante. Clase Safe guiado por Partypoopers hacia el Bonus Room."
    ),
    LEVEL_94(
        title = "Nivel 94",
        subtitle = "Motion",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Colinas verdes surrealistas y casas estilo animación clásica. Clase Safe con Moais danzantes y Partypoopers amistosos."
    ),
    LEVEL_521(
        title = "Nivel 521",
        subtitle = "Sala del Signo !",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Sector silencioso de clase Safe. En su sala central reposa una mesa con el signo ! que teletransporta directamente al Nivel !."
    ),
    LEVEL_3999(
        title = "Nivel 3999",
        subtitle = "El Verdadero Final",
        safety = LevelSafety.SAFE,
        category = LevelCategory.POSITIVES,
        description = "Salón arcade de neón púrpura y cristal considerado el fin de los Backrooms. Clase Safe con acceso directo a la salida real."
    ),
    LEVEL_NEGATIVE_1(
        title = "Nivel -1",
        subtitle = "Pasillos Grises Infinitos",
        safety = LevelSafety.SAFE,
        category = LevelCategory.NEGATIVES,
        description = "Corredores monocromáticos de concreto blanco-grisáceo en silencio absoluto. Clase Safe con agentes M.E.G., Moais y puerta al Nivel -2."
    ),
    LEVEL_NEGATIVE_2(
        title = "Nivel -2",
        subtitle = "Desbordamiento",
        safety = LevelSafety.SAFE,
        category = LevelCategory.NEGATIVES,
        description = "Pasadizos húmedos cubiertos de agua poco profunda y cableado industrial. Clase Safe con investigadores Async y Partypoopers."
    ),
    LEVEL_MOAI(
        title = "Nivel 🗿",
        subtitle = "Santuario Moai",
        safety = LevelSafety.SAFE,
        category = LevelCategory.ENIGMATIC,
        description = "Cámara megalítica donde los Moais bailan sin parar y se comunican con 🗿🗿🗿. Posee 2 salidas principales: Joke Hub y Bonus Room."
    ),
    LEVEL_JOKE_HUB(
        title = "Joke Hub",
        subtitle = "Nexo Absurdo",
        safety = LevelSafety.SAFE,
        category = LevelCategory.ENIGMATIC,
        description = "Zona segura repleta de anomalías cómicas, Moais danzantes, investigadores M.E.G. y un Partypooper guía."
    ),
    LEVEL_BONUS_ROOM(
        title = "Bonus Room",
        subtitle = "Sala Secreta Dorada",
        safety = LevelSafety.SAFE,
        category = LevelCategory.ENIGMATIC,
        description = "Bóveda segura iluminada en oro. Un Partypooper amistoso custodia la puerta de salida real de The Backrooms [REDACTED]."
    ),
    LEVEL_EXCLAMATION(
        title = "Nivel !",
        subtitle = "¡Corre por tu vida! (10 km)",
        safety = LevelSafety.HOSTILE,
        category = LevelCategory.SUB_LEVELS,
        description = "Pasillo rojo oscuro de 10 km de longitud. Esquiva camillas y sillas de ruedas dinámicas bajo luces rojas de EXIT antes de que las entidades te atrapen."
    ),
    LEVEL_EXCLAMATION_ALT(
        title = "Nivel !~",
        subtitle = "Hotel Rojo Infinito (5 km)",
        safety = LevelSafety.HOSTILE,
        category = LevelCategory.SUB_LEVELS,
        description = "Subnivel variante de ! con alfombra carmesí y obstáculos dinámicos. Corre 5 km sin detenerte bajo luces de emergencia antes de ser asimilado."
    ),
    LEVEL_FUN(
        title = "Nivel Fun =)",
        subtitle = "La Fiesta Interminable",
        safety = LevelSafety.HOSTILE,
        category = LevelCategory.SUB_LEVELS,
        description = "Peligro extremo. Partygoers hostiles patrullan los salones. Busca al Partypooper =( de azul: es amistoso y te guiará hacia la salida."
    );

    fun displaySubtitle(tier: AgeTier): String = AgePolicy.sanitizeTextForTier(subtitle, tier)
    fun displayDescription(tier: AgeTier): String = AgePolicy.sanitizeTextForTier(description, tier)
}

enum class EntityKind {
    MOAI_DANCING,
    PARTYPOOPER,
    MEG_OPERATIVE,
    ASYNC_SCIENTIST,
    HOSTILE_EXCLAMATION,
    HOSTILE_PARTYGOER
}

enum class EndingType(
    val title: String,
    val subtitle: String,
    val description: String,
    val isVictory: Boolean
) {
    ESCAPED_REALITY(
        title = "ESCAPASTE DE LOS BACKROOMS",
        subtitle = "FINAL VERDADERO · SALIDA [REDACTED]",
        description = "Seguiste las indicaciones del Partypooper y cruzaste el umbral final hacia la realidad. Has sobrevivido a The Backrooms [REDACTED].",
        isVictory = true
    ),
    ESCAPED_LEVEL_EXCLAMATION(
        title = "¡SOBREVIVISTE AL NIVEL !",
        subtitle = "PERSECUCIÓN COMPLETADA",
        description = "Cruzaste todo el pasillo de emergencia esquivando camillas, sillas de ruedas y la horda bajo las luces rojas de EXIT.",
        isVictory = true
    ),
    YOU_ARE_ENTITY(
        title = "YOU ARE ENTITY",
        subtitle = "FINAL HOSTIL · ASIMILADO",
        description = "Una entidad hostil de los niveles ! o del Nivel Fun te alcanzó antes de escapar. Ahora eres parte del pasillo para siempre.",
        isVictory = false
    ),
    YOU_CHEATED(
        title = "YOU CHEATED",
        subtitle = "ANOMALÍA NO-CLIP DETECTADA",
        description = "Intentaste romper los límites de The Backrooms [REDACTED] cruzando una grieta prohibida. El sistema te expulsó al vacío.",
        isVictory = false
    );

    fun displaySubtitle(tier: AgeTier): String = AgePolicy.sanitizeTextForTier(subtitle, tier)
    fun displayDescription(tier: AgeTier): String = AgePolicy.sanitizeTextForTier(description, tier)
}

data class DialogueMessage(
    val speaker: String,
    val badge: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class HudSnapshot(
    val levelId: LevelId = LevelId.LEVEL_0,
    val safety: LevelSafety = LevelSafety.SAFE,
    val distanceMeters: Float = 0f,
    val totalRunMeters: Float = 10000f,
    val entityDistanceMeters: Float = 45f,
    val speedMps: Float = 0f,
    val flashlightOn: Boolean = true,
    val nearPrompt: String? = null,
    val activeDialogue: DialogueMessage? = null,
    val triggeredEnding: EndingType? = null,
    val portalFlashAlpha: Float = 0f,
    val hitFlashAlpha: Float = 0f,
    val fps: Int = 60,
    val difficultyPercent: Int = 0,
    val sanity: Int = 100,
    val playerX: Float = 0f,
    val playerZ: Float = 10.5f,
    val playerYawDeg: Float = 0f,
    val ageTier: AgeTier = AgeTier.FULL_UNREDACTED
)

data class GameProgress(
    val unlockedEndings: Set<EndingType> = emptySet(),
    val discoveredLevels: Set<LevelId> = setOf(LevelId.LEVEL_0),
    val bestExclamationKm: Float = 0f,
    val audioMuted: Boolean = false,
    val vhsFilterEnabled: Boolean = true,
    val lookSensitivity: Float = 1.0f,
    val highGraphicsOverride: Boolean? = null,
    val securityRecord: SecurityRecord = SecurityRecord(),
    val activeAccount: LocalPlayerAccount? = null,
    val savedAccounts: List<LocalPlayerAccount> = emptyList()
)
