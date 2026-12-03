package com.example

import com.example.data.LevelId
import com.example.engine.LevelWorld
import com.example.security.AntiCheatEngine
import com.example.security.BanTier
import com.example.security.HackViolationType
import com.example.security.SecurityRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiCheatEngineTest {

    @Test
    fun firstHackBansForOneDayBlocksLevelListAndAllowsAppealAfterOneDay() {
        val t0 = 1_700_000_000_000L
        val clean = SecurityRecord()

        val ban1 = AntiCheatEngine.applyViolation(clean, HackViolationType.SPEED_HACK, "Velocidad ilegal", t0)
        assertEquals(BanTier.TEMP_1_DAY, ban1.banTier)
        assertTrue(ban1.isCurrentlyBanned(t0))
        assertFalse(ban1.canEnterViaLevelList(t0))
        assertFalse(ban1.canAppealNow(t0 + AntiCheatEngine.ONE_HOUR_MS))
        assertTrue(ban1.canAppealNow(t0 + AntiCheatEngine.ONE_DAY_MS))

        // Appeal before 1 day is rejected
        val premature = AntiCheatEngine.submitAppeal(ban1, acceptedFairPlayRules = true, hasUnbanBypassAttempt = false, nowMs = t0 + AntiCheatEngine.ONE_HOUR_MS)
        assertTrue(premature.isCurrentlyBanned(t0 + AntiCheatEngine.ONE_HOUR_MS))

        // Appeal after 1 day lifts game ban, BUT Level List remains prohibited!
        val afterDay = t0 + AntiCheatEngine.ONE_DAY_MS + 1000L
        val appealed = AntiCheatEngine.submitAppeal(ban1, acceptedFairPlayRules = true, hasUnbanBypassAttempt = false, nowMs = afterDay)
        assertFalse(appealed.isCurrentlyBanned(afterDay))
        assertTrue(appealed.levelListBlockedByHack)
        assertFalse(appealed.canEnterViaLevelList(afterDay))
    }

    @Test
    fun ignoringRulesCausesPermanentBanWithOneHourAppealThenFinalPermanent() {
        val t0 = 1_700_000_000_000L
        val ban1 = AntiCheatEngine.applyViolation(SecurityRecord(), HackViolationType.NOCLIP_WALLHACK, "No-clip", t0)
        val tDay = t0 + AntiCheatEngine.ONE_DAY_MS + 1000L
        val afterFirstAppeal = AntiCheatEngine.submitAppeal(ban1, acceptedFairPlayRules = true, hasUnbanBypassAttempt = false, nowMs = tDay)

        // Second offense -> Permanent ban ("no podrás jugar para siempre") + 1-hour appeal window
        val ban2 = AntiCheatEngine.applyViolation(afterFirstAppeal, HackViolationType.SPEED_HACK, "Reincidencia", tDay + 5000L)
        assertEquals(BanTier.PERMANENT_1_HOUR_APPEAL, ban2.banTier)
        assertEquals(Long.MAX_VALUE, ban2.banUntilMs)
        assertTrue(ban2.isCurrentlyBanned(tDay + 5000L))
        assertFalse(ban2.canAppealNow(tDay + 5000L + 30 * 60_000L))
        assertTrue(ban2.canAppealNow(tDay + 5000L + AntiCheatEngine.ONE_HOUR_MS))

        val tHour = tDay + 5000L + AntiCheatEngine.ONE_HOUR_MS
        val lastChance = AntiCheatEngine.submitAppeal(ban2, acceptedFairPlayRules = true, hasUnbanBypassAttempt = false, nowMs = tHour)
        assertFalse(lastChance.isCurrentlyBanned(tHour))
        assertTrue(lastChance.usedHourAppeal)

        // Third offense -> Permanent final with zero appeals left
        val ban3 = AntiCheatEngine.applyViolation(lastChance, HackViolationType.TELEPORT_EXPLOIT, "Tercera falta", tHour + 10_000L)
        assertEquals(BanTier.PERMANENT_FINAL, ban3.banTier)
        assertTrue(ban3.isCurrentlyBanned(tHour + AntiCheatEngine.ONE_MONTH_MS * 12L))
        assertFalse(ban3.canAppealNow(tHour + AntiCheatEngine.ONE_MONTH_MS * 12L))
    }

    @Test
    fun unbanHackOrSignatureTamperForcesOneMonthBan() {
        val t0 = 1_700_000_000_000L
        val ban1 = AntiCheatEngine.applyViolation(SecurityRecord(), HackViolationType.SPEED_HACK, "Speed", t0)

        // Attempt unban hack during appeal -> immediate 1-month ban
        val unbanAttempt = AntiCheatEngine.submitAppeal(ban1, acceptedFairPlayRules = true, hasUnbanBypassAttempt = true, nowMs = t0 + 1000L)
        assertEquals(BanTier.UNBAN_HACK_1_MONTH, unbanAttempt.banTier)
        assertTrue(unbanAttempt.isCurrentlyBanned(t0 + AntiCheatEngine.ONE_DAY_MS * 29L))
        assertFalse(unbanAttempt.canAppealNow(t0 + AntiCheatEngine.ONE_DAY_MS * 29L))
        assertTrue(unbanAttempt.canAppealNow(t0 + AntiCheatEngine.ONE_MONTH_MS + 2000L))

        // Tampering DataStore signature to fake NONE -> caught and banned for 1 month
        val tampered = ban1.copy(banTier = BanTier.NONE, banUntilMs = 0L)
        val verified = AntiCheatEngine.verifyRecordIntegrity(tampered, nowMs = t0 + 5000L)
        assertEquals(BanTier.UNBAN_HACK_1_MONTH, verified.banTier)
        assertTrue(verified.isCurrentlyBanned(t0 + AntiCheatEngine.ONE_DAY_MS * 20L))

        // Injecting an unban token key -> caught and banned for 1 month even from clean state
        val keyTamper = AntiCheatEngine.verifyRecordIntegrity(SecurityRecord(), nowMs = t0, unbanHackKeyDetected = true)
        assertEquals(BanTier.UNBAN_HACK_1_MONTH, keyTamper.banTier)
        assertTrue(keyTamper.levelListBlockedByHack)
    }

    @Test
    fun solidWallPenetrationDetectsNoclipInsideWalls() {
        val world = LevelWorld(LevelId.LEVEL_0)
        // Spawn point is walkable
        assertFalse(world.detectSolidPenetration(world.spawnX, world.spawnZ))
        // Inside outer boundary wall (-14.25, 0) is solid penetration
        assertTrue(world.detectSolidPenetration(-14.25f, 0f))
    }

    @Test
    fun levelExclamationExitAt10kmIsSafeFromFalseWallPenetration() {
        val world = LevelWorld(LevelId.LEVEL_EXCLAMATION)
        world.streamCorridorAhead(9995f)
        // At 99.9% and 100% exit portal Z (-9990f and -10000f), player must never collide with solid end wall
        assertFalse(world.detectSolidPenetration(0f, -9990f))
        assertFalse(world.detectSolidPenetration(0f, -10000f))
    }

    @Test
    fun accidentalPermanentBanAllowsOneCleanDeviceFalsePositiveReview() {
        val t0 = 1_700_000_000_000L
        val firstFlag = AntiCheatEngine.applyViolation(SecurityRecord(), HackViolationType.SPEED_HACK, "Lag", t0)
        val permBan = AntiCheatEngine.applyViolation(firstFlag, HackViolationType.NOCLIP_WALLHACK, "Colisión final Nivel !", t0 + 10_000L)
        assertEquals(BanTier.PERMANENT_1_HOUR_APPEAL, permBan.banTier)
        assertTrue(permBan.canRequestFalsePositiveReview(t0 + 11_000L))

        // If environment is dirty (hacks detected), review fails & triggers 1-month ban
        val dirtyAttempt = AntiCheatEngine.submitFalsePositiveReview(
            current = permBan,
            environmentClean = false,
            explanation = "Estaba en nivel ! al 99.9%",
            nowMs = t0 + 12_000L
        )
        assertEquals(BanTier.UNBAN_HACK_1_MONTH, dirtyAttempt.banTier)

        // On clean device, 1-time accidental ban review lifts the permanent ban & restores Level List
        val restored = AntiCheatEngine.submitFalsePositiveReview(
            current = permBan,
            environmentClean = true,
            explanation = "Estaba en nivel ! al 99.9% sin hacks",
            nowMs = t0 + 12_000L
        )
        assertEquals(BanTier.NONE, restored.banTier)
        assertFalse(restored.isCurrentlyBanned(t0 + 12_000L))
        assertFalse(restored.levelListBlockedByHack)
        assertTrue(restored.usedFalsePositiveReview)

        // Cannot abuse false-positive review a second time
        val laterBan = AntiCheatEngine.applyViolation(restored, HackViolationType.SPEED_HACK, "Nuevo hack", t0 + 50_000L)
        assertFalse(laterBan.canRequestFalsePositiveReview(t0 + 51_000L))
    }
}
