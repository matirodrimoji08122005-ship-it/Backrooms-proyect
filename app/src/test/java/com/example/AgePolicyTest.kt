package com.example

import com.example.data.AgeField
import com.example.data.AgePolicy
import com.example.data.AgeTier
import com.example.data.LevelId
import com.example.engine.LevelWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AgePolicyTest {

    @Test
    fun ageTiersAndFieldsMapCorrectly() {
        assertEquals(AgeTier.KIDS_REDACTED, AgePolicy.tierForAge(5))
        assertEquals(AgeTier.KIDS_REDACTED, AgePolicy.tierForAge(11))
        assertEquals(AgeTier.PRETEEN_REDACTED, AgePolicy.tierForAge(12))
        assertEquals(AgeTier.PRETEEN_REDACTED, AgePolicy.tierForAge(15))
        assertEquals(AgeTier.FULL_UNREDACTED, AgePolicy.tierForAge(16))
        assertEquals(AgeTier.FULL_UNREDACTED, AgePolicy.tierForAge(25))

        assertEquals(AgeField.FIELD_KIDS_5_12, AgePolicy.fieldForTier(AgeTier.KIDS_REDACTED))
        assertEquals(AgeField.FIELD_12_15, AgePolicy.fieldForTier(AgeTier.PRETEEN_REDACTED))
        assertEquals(AgeField.FIELD_16_PLUS, AgePolicy.fieldForTier(AgeTier.FULL_UNREDACTED))
    }

    @Test
    fun computeAgeRespectsBirthdayBoundary() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 12, 0, 0)
        }
        val nowMs = cal.timeInMillis
        assertEquals(15, AgePolicy.computeAge(2010, 6, 15, nowMs))
        assertEquals(16, AgePolicy.computeAge(2010, 5, 10, nowMs))
        assertEquals(9, AgePolicy.computeAge(2017, 1, 1, nowMs))
    }

    @Test
    fun passwordHashIsDeterministicSha256() {
        val h1 = AgePolicy.hashPassword("JugadorUno", "secreto123")
        val h2 = AgePolicy.hashPassword("  jugadoruno ", "secreto123")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
    }

    @Test
    fun kidsPreteenAndFullEditionsConfigureWorldScaleAndPermissions() {
        val kidsExcl = LevelWorld(LevelId.LEVEL_EXCLAMATION, AgeTier.KIDS_REDACTED)
        assertEquals(0.58f, kidsExcl.mapScale, 0.001f)
        assertEquals(2500f, kidsExcl.totalRunnerMeters, 0.1f)
        assertFalse(AgeTier.KIDS_REDACTED.canUseLevelList)
        assertFalse(AgeTier.KIDS_REDACTED.canUseMultiplayer)
        assertTrue(AgeTier.KIDS_REDACTED.requiresCreatorChatApproval)

        val preteenExcl = LevelWorld(LevelId.LEVEL_EXCLAMATION, AgeTier.PRETEEN_REDACTED)
        assertEquals(1.45f, preteenExcl.mapScale, 0.001f)
        assertEquals(10000f, preteenExcl.totalRunnerMeters, 0.1f)
        assertTrue(AgeTier.PRETEEN_REDACTED.canUseLevelList)
        assertTrue(AgeTier.PRETEEN_REDACTED.canUseMultiplayer)
        assertFalse(AgeTier.PRETEEN_REDACTED.requiresCreatorChatApproval)

        val fullZero = LevelWorld(LevelId.LEVEL_0, AgeTier.FULL_UNREDACTED)
        assertTrue(fullZero.isInfiniteExploreLevel)
        assertTrue(AgeTier.FULL_UNREDACTED.highGraphics)
        val initialBlocks = fullZero.blocks.size
        fullZero.streamInfiniteWorldAround(120f, 120f)
        assertTrue("16+ infinite world must stream new procedural chunks", fullZero.blocks.size > initialBlocks)
    }

    @Test
    fun fullEditionUncensorsRedactedLabels() {
        assertTrue(LevelId.LEVEL_0.displaySubtitle(AgeTier.KIDS_REDACTED).contains("[REDACTED]"))
        assertFalse(LevelId.LEVEL_0.displaySubtitle(AgeTier.FULL_UNREDACTED).contains("[REDACTED]"))
        val fullZero = LevelWorld(LevelId.LEVEL_0, AgeTier.FULL_UNREDACTED)
        assertTrue(fullZero.doors.none { it.label.contains("[REDACTED]") })
    }
}
