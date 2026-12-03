package com.example

import com.example.data.EndingType
import com.example.data.EntityKind
import com.example.data.LevelId
import com.example.data.LevelSafety
import com.example.engine.LevelWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelWorldTest {

    @Test
    fun goldenRuleAllLevelsSafeExceptExclamationAndFun() {
        val hostileIds = setOf(
            LevelId.LEVEL_EXCLAMATION,
            LevelId.LEVEL_EXCLAMATION_ALT,
            LevelId.LEVEL_FUN
        )
        for (id in LevelId.entries) {
            val world = LevelWorld(id)
            val hostiles = world.entities.filter {
                it.kind == EntityKind.HOSTILE_EXCLAMATION || it.kind == EntityKind.HOSTILE_PARTYGOER
            }
            if (id in hostileIds) {
                assertEquals(LevelSafety.HOSTILE, id.safety)
                assertTrue("Hostile level $id should contain hostile entities", hostiles.isNotEmpty())
            } else {
                assertEquals("Level $id must be SAFE by golden rule", LevelSafety.SAFE, id.safety)
                assertTrue("Safe level $id must have zero hostile entities", hostiles.isEmpty())
            }
        }
    }

    @Test
    fun levelMoaiHasDancingMoaisAndTwoExits() {
        val world = LevelWorld(LevelId.LEVEL_MOAI)
        val moais = world.entities.filter { it.kind == EntityKind.MOAI_DANCING }
        assertTrue(moais.isNotEmpty())
        assertTrue(moais.all { it.dialogueLines.any { line -> line.contains("🗿") } })

        val targets = world.doors.mapNotNull { it.targetLevel }.toSet()
        assertTrue(LevelId.LEVEL_JOKE_HUB in targets)
        assertTrue(LevelId.LEVEL_BONUS_ROOM in targets)
    }

    @Test
    fun level521TableTeleportsToExclamation() {
        val world = LevelWorld(LevelId.LEVEL_521)
        val tablePortal = world.doors.firstOrNull { it.targetLevel == LevelId.LEVEL_EXCLAMATION }
        assertTrue(tablePortal != null)
        assertTrue(tablePortal!!.isGlitchTeleport)
    }

    @Test
    fun levelExclamationStreams10KmWithDynamicObstaclesAndFinalExit() {
        val world = LevelWorld(LevelId.LEVEL_EXCLAMATION)
        assertEquals(LevelSafety.HOSTILE, world.levelId.safety)
        assertEquals(10000f, world.totalRunnerMeters, 0.1f)

        var d = 0f
        var sawObstacles = false
        var sawGurney = false
        while (d <= 10000f) {
            world.streamCorridorAhead(d)
            if (world.props.any { it.isObstacle }) {
                sawObstacles = true
            }
            if (world.props.any { it.shape == com.example.engine.DrawShape.GURNEY }) {
                sawGurney = true
            }
            d += 500f
        }
        assertTrue(sawObstacles)
        assertTrue(sawGurney)
        assertTrue(world.blocks.any { it.tex == com.example.engine.TexId.HOSPITAL_SIDE_DOOR })
        assertTrue(world.blocks.any { it.tex == com.example.engine.TexId.CHROME_STEEL })
        assertTrue(world.doors.any { it.targetEnding == EndingType.ESCAPED_LEVEL_EXCLAMATION })
    }

    @Test
    fun levelExclamationAltStreams5Km() {
        val world = LevelWorld(LevelId.LEVEL_EXCLAMATION_ALT)
        assertEquals(LevelSafety.HOSTILE, world.levelId.safety)
        assertEquals(5000f, world.totalRunnerMeters, 0.1f)

        var d = 0f
        while (d <= 5000f) {
            world.streamCorridorAhead(d)
            d += 500f
        }
        assertTrue(world.doors.any { it.targetEnding == EndingType.ESCAPED_LEVEL_EXCLAMATION })
    }

    @Test
    fun levelFunHasHostilePartygoersAndFriendlyPartypooper() {
        val world = LevelWorld(LevelId.LEVEL_FUN)
        assertEquals(LevelSafety.HOSTILE, world.levelId.safety)
        assertTrue(world.entities.any { it.kind == EntityKind.HOSTILE_PARTYGOER })
        assertTrue(world.entities.any { it.kind == EntityKind.PARTYPOOPER })
        assertTrue(world.doors.any { it.targetEnding == EndingType.ESCAPED_REALITY })
    }

    @Test
    fun realSafeLevelsAreInterconnected() {
        val l1Targets = LevelWorld(LevelId.LEVEL_1).doors.mapNotNull { it.targetLevel }.toSet()
        assertTrue(LevelId.LEVEL_2 in l1Targets)
        assertTrue(LevelId.LEVEL_4 in l1Targets)

        val l4Targets = LevelWorld(LevelId.LEVEL_4).doors.mapNotNull { it.targetLevel }.toSet()
        assertTrue(LevelId.LEVEL_11 in l4Targets)
        assertTrue(LevelId.LEVEL_37 in l4Targets)

        val l3999Endings = LevelWorld(LevelId.LEVEL_3999).doors.mapNotNull { it.targetEnding }.toSet()
        assertTrue(EndingType.ESCAPED_REALITY in l3999Endings)
    }
}
