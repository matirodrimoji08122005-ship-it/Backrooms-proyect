package com.example.security

import android.os.Debug
import java.io.File
import java.security.MessageDigest

enum class BanTier(val title: String) {
    NONE("SIN SANCIONES"),
    TEMP_1_DAY("BAN POR HACKS · 1 DÍA"),
    PERMANENT_1_HOUR_APPEAL("BAN PERMANENTE · REGLAS VIOLADAS"),
    PERMANENT_FINAL("BAN PERMANENTE DEFINITIVO"),
    UNBAN_HACK_1_MONTH("BAN DE 1 MES · HACK UNBAN DETECTADO")
}

enum class HackViolationType(val label: String) {
    SPEED_HACK("Speedhack / Alteración de velocidad"),
    NOCLIP_WALLHACK("No-Clip / Atravesar paredes"),
    TELEPORT_EXPLOIT("Teletransporte / Salto ilegal de coordenadas"),
    MEMORY_HOOK_INJECTION("Inyección de hooks o memoria (Frida/Xposed/GG)"),
    DEBUGGER_ATTACHED("Depurador externo adjunto"),
    DATA_TAMPERING("Manipulación de archivos de seguridad"),
    CLOCK_ROLLBACK("Alteración de reloj del sistema"),
    UNBAN_HACK("Uso de Hack Unban / Bypass prohibido"),
    RULE_VIOLATION("Incumplimiento reiterado de las reglas")
}

data class SecurityRecord(
    val banTier: BanTier = BanTier.NONE,
    val reason: String = "",
    val violationCount: Int = 0,
    val banStartedMs: Long = 0L,
    val banUntilMs: Long = 0L,
    val appealUnlockAtMs: Long = 0L,
    val usedHourAppeal: Boolean = false,
    val levelListBlockedByHack: Boolean = false,
    val lastKnownEpochMs: Long = 0L,
    val lastViolationType: HackViolationType? = null,
    val usedFalsePositiveReview: Boolean = false,
    val signature: String = ""
) {
    fun isCurrentlyBanned(nowMs: Long): Boolean {
        if (banTier == BanTier.NONE) return false
        if (banTier == BanTier.PERMANENT_1_HOUR_APPEAL || banTier == BanTier.PERMANENT_FINAL) return true
        return nowMs < banUntilMs
    }

    fun canAppealNow(nowMs: Long): Boolean {
        return when (banTier) {
            BanTier.NONE -> false
            BanTier.TEMP_1_DAY -> nowMs >= appealUnlockAtMs
            BanTier.PERMANENT_1_HOUR_APPEAL -> !usedHourAppeal && nowMs >= appealUnlockAtMs
            BanTier.PERMANENT_FINAL -> false
            BanTier.UNBAN_HACK_1_MONTH -> nowMs >= appealUnlockAtMs
        }
    }

    fun canRequestFalsePositiveReview(nowMs: Long): Boolean {
        if (!isCurrentlyBanned(nowMs) || usedFalsePositiveReview) return false
        if (banTier == BanTier.UNBAN_HACK_1_MONTH) return false
        return when (lastViolationType) {
            HackViolationType.UNBAN_HACK,
            HackViolationType.DATA_TAMPERING,
            HackViolationType.CLOCK_ROLLBACK,
            HackViolationType.MEMORY_HOOK_INJECTION,
            HackViolationType.DEBUGGER_ATTACHED -> false
            else -> true
        }
    }

    fun remainingBanMs(nowMs: Long): Long {
        if (!isCurrentlyBanned(nowMs)) return 0L
        if (banTier == BanTier.PERMANENT_1_HOUR_APPEAL || banTier == BanTier.PERMANENT_FINAL) {
            return Long.MAX_VALUE
        }
        return (banUntilMs - nowMs).coerceAtLeast(0L)
    }

    fun remainingAppealMs(nowMs: Long): Long {
        return when (banTier) {
            BanTier.NONE, BanTier.PERMANENT_FINAL -> Long.MAX_VALUE
            BanTier.PERMANENT_1_HOUR_APPEAL -> if (usedHourAppeal) Long.MAX_VALUE else (appealUnlockAtMs - nowMs).coerceAtLeast(0L)
            BanTier.TEMP_1_DAY, BanTier.UNBAN_HACK_1_MONTH -> (appealUnlockAtMs - nowMs).coerceAtLeast(0L)
        }
    }

    fun canEnterViaLevelList(nowMs: Long): Boolean {
        return !isCurrentlyBanned(nowMs) && !levelListBlockedByHack
    }
}

object AntiCheatEngine {

    const val ONE_HOUR_MS: Long = 60L * 60L * 1000L
    const val ONE_DAY_MS: Long = 24L * 60L * 60L * 1000L
    const val ONE_MONTH_MS: Long = 30L * 24L * 60L * 60L * 1000L

    private const val INTEGRITY_SALT = "BR_REDACTED_SEC_V9_99148_NO_UNBAN"

    fun computeSignature(record: SecurityRecord): String {
        val payload = listOf(
            INTEGRITY_SALT,
            record.banTier.name,
            record.reason,
            record.violationCount.toString(),
            record.banStartedMs.toString(),
            record.banUntilMs.toString(),
            record.appealUnlockAtMs.toString(),
            record.usedHourAppeal.toString(),
            record.levelListBlockedByHack.toString(),
            record.lastKnownEpochMs.toString(),
            record.lastViolationType?.name ?: "NONE",
            record.usedFalsePositiveReview.toString()
        ).joinToString("|")

        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sign(record: SecurityRecord): SecurityRecord {
        return record.copy(signature = computeSignature(record))
    }

    fun verifyRecordIntegrity(
        record: SecurityRecord,
        nowMs: Long,
        unbanHackKeyDetected: Boolean = false
    ): SecurityRecord {
        if (unbanHackKeyDetected) {
            return applyUnbanHackViolation(
                current = record,
                nowMs = nowMs,
                detail = "Token o parche de Unban Hack detectado en almacenamiento."
            )
        }

        // Check cryptographic signature tampering
        if (record.signature.isNotEmpty() && record.signature != computeSignature(record)) {
            return applyUnbanHackViolation(
                current = record,
                nowMs = nowMs,
                detail = "Firma de seguridad alterada para forzar unban."
            )
        }

        // Check backwards clock tampering while a ban or appeal timer is pending
        val hasTimedLock = record.banTier == BanTier.TEMP_1_DAY ||
            record.banTier == BanTier.PERMANENT_1_HOUR_APPEAL ||
            record.banTier == BanTier.UNBAN_HACK_1_MONTH
        if (hasTimedLock && record.lastKnownEpochMs > 0L && nowMs + 60_000L < record.lastKnownEpochMs) {
            return applyUnbanHackViolation(
                current = record,
                nowMs = record.lastKnownEpochMs,
                detail = "Reloj del dispositivo retrocedido para evadir el temporizador."
            )
        }

        // Update monotonic timestamp cleanly
        val updated = record.copy(lastKnownEpochMs = maxOf(record.lastKnownEpochMs, nowMs))
        return if (updated.signature.isEmpty()) sign(updated) else sign(updated)
    }

    /**
     * Applies escalating anti-hack punishment:
     * - Hack Unban -> immediate 1 MONTH (30 days) ban, overriding any unban flag.
     * - 1st offense -> 1 DAY ban + 1 DAY appeal + Level List entry prohibited.
     * - 2nd offense / rule violation -> PERMANENT ban ("no podrás jugar para siempre") with 1 HOUR appeal.
     * - 3rd offense after 1-hour appeal -> PERMANENT_FINAL (no further appeals).
     */
    fun applyViolation(
        current: SecurityRecord,
        type: HackViolationType,
        detail: String,
        nowMs: Long
    ): SecurityRecord {
        if (type == HackViolationType.UNBAN_HACK ||
            type == HackViolationType.DATA_TAMPERING ||
            type == HackViolationType.CLOCK_ROLLBACK
        ) {
            return applyUnbanHackViolation(current, nowMs, detail)
        }

        val nextCount = current.violationCount + 1
        val nextRecord = when {
            // Already used final 1-hour appeal or already permanently finalized -> permanent forever with zero appeals
            current.banTier == BanTier.PERMANENT_FINAL ||
                (current.usedHourAppeal && current.violationCount >= 2) -> {
                current.copy(
                    banTier = BanTier.PERMANENT_FINAL,
                    reason = "${type.label}: $detail. Incumpliste las reglas tras tu última apelación: bloqueo permanente definitivo.",
                    violationCount = nextCount,
                    banStartedMs = nowMs,
                    banUntilMs = Long.MAX_VALUE,
                    appealUnlockAtMs = Long.MAX_VALUE,
                    levelListBlockedByHack = true,
                    lastViolationType = type,
                    lastKnownEpochMs = maxOf(current.lastKnownEpochMs, nowMs)
                )
            }

            // Second offense or violating while already restricted -> Permanent ban with 1-hour appeal window
            current.violationCount >= 1 || current.levelListBlockedByHack -> {
                current.copy(
                    banTier = BanTier.PERMANENT_1_HOUR_APPEAL,
                    reason = "${type.label}: $detail. No seguiste las reglas: ban permanente (esta vez podrás apelar en 1 hora).",
                    violationCount = nextCount,
                    banStartedMs = nowMs,
                    banUntilMs = Long.MAX_VALUE,
                    appealUnlockAtMs = nowMs + ONE_HOUR_MS,
                    levelListBlockedByHack = true,
                    lastViolationType = type,
                    lastKnownEpochMs = maxOf(current.lastKnownEpochMs, nowMs)
                )
            }

            // First offense -> 1-day ban, appeal in 1 day, Level List prohibited when ban expires
            else -> {
                current.copy(
                    banTier = BanTier.TEMP_1_DAY,
                    reason = "${type.label}: $detail. Ban por hacks: podrás apelar en 1 día y se prohibirán las entradas por Level List.",
                    violationCount = nextCount,
                    banStartedMs = nowMs,
                    banUntilMs = nowMs + ONE_DAY_MS,
                    appealUnlockAtMs = nowMs + ONE_DAY_MS,
                    levelListBlockedByHack = true,
                    lastViolationType = type,
                    lastKnownEpochMs = maxOf(current.lastKnownEpochMs, nowMs)
                )
            }
        }
        return sign(nextRecord)
    }

    fun applyUnbanHackViolation(
        current: SecurityRecord,
        nowMs: Long,
        detail: String
    ): SecurityRecord {
        val safeNow = maxOf(nowMs, current.lastKnownEpochMs)
        val next = current.copy(
            banTier = BanTier.UNBAN_HACK_1_MONTH,
            reason = "HACK UNBAN DETECTADO: $detail. Aunque intentes usar unban, quedarás baneado durante 1 mes.",
            violationCount = current.violationCount + 1,
            banStartedMs = safeNow,
            banUntilMs = safeNow + ONE_MONTH_MS,
            appealUnlockAtMs = safeNow + ONE_MONTH_MS,
            levelListBlockedByHack = true,
            lastViolationType = HackViolationType.UNBAN_HACK,
            lastKnownEpochMs = safeNow
        )
        return sign(next)
    }

    fun submitAppeal(
        current: SecurityRecord,
        acceptedFairPlayRules: Boolean,
        hasUnbanBypassAttempt: Boolean,
        nowMs: Long
    ): SecurityRecord {
        if (hasUnbanBypassAttempt) {
            return applyUnbanHackViolation(
                current = current,
                nowMs = nowMs,
                detail = "Intento de hack unban durante la apelación."
            )
        }
        if (!acceptedFairPlayRules || !current.canAppealNow(nowMs)) {
            return current
        }

        val cleared = when (current.banTier) {
            BanTier.TEMP_1_DAY, BanTier.UNBAN_HACK_1_MONTH -> {
                current.copy(
                    banTier = BanTier.NONE,
                    banUntilMs = 0L,
                    appealUnlockAtMs = 0L,
                    // Level List remains prohibited for accounts sanctioned by hacks!
                    levelListBlockedByHack = true,
                    lastKnownEpochMs = maxOf(current.lastKnownEpochMs, nowMs)
                )
            }
            BanTier.PERMANENT_1_HOUR_APPEAL -> {
                current.copy(
                    banTier = BanTier.NONE,
                    banUntilMs = 0L,
                    appealUnlockAtMs = 0L,
                    usedHourAppeal = true,
                    levelListBlockedByHack = true,
                    lastKnownEpochMs = maxOf(current.lastKnownEpochMs, nowMs)
                )
            }
            BanTier.PERMANENT_FINAL, BanTier.NONE -> current
        }
        return sign(cleared)
    }

    /**
     * One-time accidental / false-positive ban review for clean devices.
     * Verifies environment is clean and ban was caused by gameplay heuristics (not unban hacks, memory hooks, or tampering).
     */
    fun submitFalsePositiveReview(
        current: SecurityRecord,
        environmentClean: Boolean,
        explanation: String,
        nowMs: Long
    ): SecurityRecord {
        if (!environmentClean) {
            return applyUnbanHackViolation(
                current = current,
                nowMs = nowMs,
                detail = "Se detectaron herramientas de hack o manipulación durante la revisión de falso positivo."
            )
        }
        if (!current.canRequestFalsePositiveReview(nowMs) || explanation.trim().length < 8) {
            return current
        }
        val restored = current.copy(
            banTier = BanTier.NONE,
            reason = "",
            violationCount = 0,
            banStartedMs = 0L,
            banUntilMs = 0L,
            appealUnlockAtMs = 0L,
            usedHourAppeal = false,
            levelListBlockedByHack = false,
            lastViolationType = null,
            usedFalsePositiveReview = true,
            lastKnownEpochMs = maxOf(current.lastKnownEpochMs, nowMs)
        )
        return sign(restored)
    }

    fun formatDuration(ms: Long): String {
        if (ms == Long.MAX_VALUE) return "PERMANENTE"
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val days = totalSec / 86400L
        val hours = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (days > 0) {
            String.format("%dd %02dh %02dm %02ds", days, hours, mins, secs)
        } else {
            String.format("%02d:%02d:%02d", hours, mins, secs)
        }
    }
}

object RuntimeIntegrityScanner {
    private val suspiciousLibraries = listOf(
        "frida",
        "xposed",
        "lsposed",
        "edxposed",
        "substrate",
        "gameguardian",
        "cheatengine",
        "libgg_",
        "speedhack",
        "unban"
    )

    private val hookClasses = listOf(
        "de.robv.android.xposed.XposedBridge",
        "io.frida.Agent",
        "com.saurik.substrate.MS"
    )

    fun scanEnvironment(): Pair<HackViolationType, String>? {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return HackViolationType.DEBUGGER_ATTACHED to "Se detectó un depurador externo conectado al proceso."
        }

        for (cls in hookClasses) {
            val loaded = runCatching { Class.forName(cls) }.isSuccess
            if (loaded) {
                return HackViolationType.MEMORY_HOOK_INJECTION to "Framework de hooks detectado ($cls)."
            }
        }

        val mapsHit = runCatching {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.exists()) return@runCatching null
            mapsFile.useLines { lines ->
                lines.firstNotNullOfOrNull { line ->
                    val lower = line.lowercase()
                    suspiciousLibraries.firstOrNull { sig -> lower.contains(sig) }
                }
            }
        }.getOrNull()

        if (mapsHit != null) {
            val type = if (mapsHit == "unban") HackViolationType.UNBAN_HACK else HackViolationType.MEMORY_HOOK_INJECTION
            return type to "Módulo sospechoso en memoria: $mapsHit"
        }

        return null
    }
}
