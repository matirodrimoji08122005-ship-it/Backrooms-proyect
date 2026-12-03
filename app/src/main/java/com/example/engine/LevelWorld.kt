package com.example.engine

import com.example.data.AgePolicy
import com.example.data.AgeTier
import com.example.data.EndingType
import com.example.data.EntityKind
import com.example.data.LevelId
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class DrawShape {
    BOX,
    MOAI,
    GURNEY,
    WHEELCHAIR
}

data class WorldBlock(
    val x: Float,
    val y: Float,
    val z: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val tex: TexId,
    val solid: Boolean = true,
    val emissive: Float = 0f,
    val uScale: Float = 1f,
    val vScale: Float = 1f,
    val chunkKey: Long = Long.MIN_VALUE
)

data class DoorPortal(
    val x: Float,
    val y: Float,
    val z: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val tex: TexId,
    val label: String,
    val targetLevel: LevelId? = null,
    val targetEnding: EndingType? = null,
    val isGlitchTeleport: Boolean = false
)

data class WorldProp(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val scale: Float,
    val shape: DrawShape,
    val tex: TexId,
    val solidRadius: Float = 0.65f,
    val isObstacle: Boolean = false
)

data class WorldEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var yawDeg: Float,
    val kind: EntityKind,
    val name: String,
    val badge: String,
    val dialogueLines: List<String>,
    val homeX: Float = x,
    val homeZ: Float = z,
    var animPhase: Float = 0f,
    var lineIndex: Int = 0
)

data class LevelLighting(
    val ambientR: Float,
    val ambientG: Float,
    val ambientB: Float,
    val fogR: Float,
    val fogG: Float,
    val fogB: Float,
    val fogDensity: Float,
    val lightTintR: Float,
    val lightTintG: Float,
    val lightTintB: Float,
    val flickerMode: Int // 0 = gentle fluorescent, 1 = rhythmic moai, 2 = level ! red strobe, 3 = calm
)

class LevelWorld(
    val levelId: LevelId,
    val ageTier: AgeTier = AgeTier.FULL_UNREDACTED
) {
    val blocks = ArrayList<WorldBlock>()
    val doors = ArrayList<DoorPortal>()
    val props = ArrayList<WorldProp>()
    val entities = ArrayList<WorldEntity>()
    var lighting: LevelLighting = LevelLighting(0.32f, 0.30f, 0.22f, 0.14f, 0.13f, 0.08f, 0.045f, 1.0f, 0.96f, 0.78f, 0)

    var spawnX = 0f
    var spawnZ = 0f
    var spawnYaw = 0f

    val isRunnerLevel: Boolean
        get() = levelId == LevelId.LEVEL_EXCLAMATION || levelId == LevelId.LEVEL_EXCLAMATION_ALT

    val totalRunnerMeters: Float
        get() = when {
            ageTier == AgeTier.KIDS_REDACTED && levelId == LevelId.LEVEL_EXCLAMATION_ALT -> 2000f
            ageTier == AgeTier.KIDS_REDACTED -> 2500f
            levelId == LevelId.LEVEL_EXCLAMATION_ALT -> 5000f
            else -> 10000f
        }

    // Kids = compact 0.58x maps, Preteen = large 1.45x maps, 16+ = 1.0x hub + infinite procedural world
    val mapScale: Float
        get() = when (ageTier) {
            AgeTier.KIDS_REDACTED -> 0.58f
            AgeTier.PRETEEN_REDACTED -> 1.45f
            AgeTier.FULL_UNREDACTED -> 1.0f
        }

    val isInfiniteExploreLevel: Boolean
        get() = ageTier.isInfiniteMaps && !isRunnerLevel && (
            levelId == LevelId.LEVEL_0 ||
                levelId == LevelId.LEVEL_1 ||
                levelId == LevelId.LEVEL_4 ||
                levelId == LevelId.LEVEL_11 ||
                levelId == LevelId.LEVEL_37 ||
                levelId == LevelId.LEVEL_NEGATIVE_1 ||
                levelId == LevelId.LEVEL_NEGATIVE_2
            )

    private var nextChunkZ = 0f
    private val chunkLength = 24f
    private val corridorHalfWidth = 3.6f
    private var runRng = Random(System.nanoTime())
    private var lastHitCooldown = 0f

    // Infinite 16+ world sector streaming state
    private val infiniteChunkSize = 28f
    private val loadedInfiniteChunks = HashSet<Long>()
    private var infWallTex = TexId.WALL_YELLOW_DAMP
    private var infFloorTex = TexId.CARPET_MOIST
    private var infCeilTex = TexId.CEILING_GRID
    private var infHeight = 3.8f
    private var infCeilEmissive = 0.22f

    init {
        buildLevel()
    }

    private fun s(v: Float): Float = v * mapScale

    private fun clean(text: String): String = AgePolicy.sanitizeTextForTier(text, ageTier)

    private fun addDoor(door: DoorPortal) {
        doors.add(door.copy(label = clean(door.label)))
    }

    private fun addEntity(entity: WorldEntity) {
        entities.add(
            entity.copy(
                dialogueLines = entity.dialogueLines.map { clean(it) }
            )
        )
    }

    private fun buildLevel() {
        when (levelId) {
            LevelId.LEVEL_0 -> buildLevel0()
            LevelId.LEVEL_1 -> buildLevel1()
            LevelId.LEVEL_2 -> buildLevel2()
            LevelId.LEVEL_4 -> buildLevel4()
            LevelId.LEVEL_11 -> buildLevel11()
            LevelId.LEVEL_37 -> buildLevel37()
            LevelId.LEVEL_94 -> buildLevel94()
            LevelId.LEVEL_3999 -> buildLevel3999()
            LevelId.LEVEL_NEGATIVE_1 -> buildLevelNegative1()
            LevelId.LEVEL_NEGATIVE_2 -> buildLevelNegative2()
            LevelId.LEVEL_MOAI -> buildLevelMoai()
            LevelId.LEVEL_JOKE_HUB -> buildLevelJokeHub()
            LevelId.LEVEL_BONUS_ROOM -> buildLevelBonusRoom()
            LevelId.LEVEL_521 -> buildLevel521()
            LevelId.LEVEL_EXCLAMATION -> buildExclamationRunner(isAltHotel = false)
            LevelId.LEVEL_EXCLAMATION_ALT -> buildExclamationRunner(isAltHotel = true)
            LevelId.LEVEL_FUN -> buildLevelFun()
        }
        if (isInfiniteExploreLevel) {
            loadedInfiniteChunks.add(packChunk(0, 0))
            streamInfiniteWorldAround(spawnX, spawnZ)
        }
    }

    private fun addRoomShell(
        rawMinX: Float, rawMaxX: Float,
        rawMinZ: Float, rawMaxZ: Float,
        height: Float,
        wallTex: TexId,
        floorTex: TexId,
        ceilTex: TexId,
        ceilEmissive: Float = 0.22f
    ) {
        val minX = s(rawMinX)
        val maxX = s(rawMaxX)
        val minZ = s(rawMinZ)
        val maxZ = s(rawMaxZ)
        val w = maxX - minX
        val d = maxZ - minZ
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f

        infWallTex = wallTex
        infFloorTex = floorTex
        infCeilTex = ceilTex
        infHeight = height
        infCeilEmissive = ceilEmissive

        blocks.add(WorldBlock(cx, -0.25f, cz, w, 0.5f, d, floorTex, solid = false, uScale = (w / 10f).coerceAtLeast(1f), vScale = (d / 10f).coerceAtLeast(1f)))
        blocks.add(WorldBlock(cx, height + 0.25f, cz, w, 0.5f, d, ceilTex, solid = false, emissive = ceilEmissive, uScale = (w / 10f).coerceAtLeast(1f), vScale = (d / 10f).coerceAtLeast(1f)))

        if (isInfiniteExploreLevel) {
            // In 16+ Infinite mode, create segmented perimeter walls with wide open archways into endless adjacent Backrooms sectors
            val segW = w * 0.28f
            val segD = d * 0.28f
            blocks.add(WorldBlock(cx, height * 0.5f, minZ - 0.25f, segW, height, 0.5f, wallTex))
            blocks.add(WorldBlock(cx, height * 0.5f, maxZ + 0.25f, segW, height, 0.5f, wallTex))
            blocks.add(WorldBlock(minX - 0.25f, height * 0.5f, cz, 0.5f, height, segD, wallTex))
            blocks.add(WorldBlock(maxX + 0.25f, height * 0.5f, cz, 0.5f, height, segD, wallTex))
        } else {
            blocks.add(WorldBlock(cx, height * 0.5f, minZ - 0.25f, w + 1f, height, 0.5f, wallTex))
            blocks.add(WorldBlock(cx, height * 0.5f, maxZ + 0.25f, w + 1f, height, 0.5f, wallTex))
            blocks.add(WorldBlock(minX - 0.25f, height * 0.5f, cz, 0.5f, height, d + 1f, wallTex))
            blocks.add(WorldBlock(maxX + 0.25f, height * 0.5f, cz, 0.5f, height, d + 1f, wallTex))
        }
    }

    private fun packChunk(cx: Int, cz: Int): Long {
        return (cx.toLong() shl 32) or (cz.toLong() and 0xFFFFFFFFL)
    }

    fun streamInfiniteWorldAround(playerX: Float, playerZ: Float) {
        if (!isInfiniteExploreLevel) return
        val curCx = floor((playerX + infiniteChunkSize * 0.5f) / infiniteChunkSize).toInt()
        val curCz = floor((playerZ + infiniteChunkSize * 0.5f) / infiniteChunkSize).toInt()

        val activeKeys = HashSet<Long>()
        for (dx in -1..1) {
            for (dz in -1..1) {
                val cx = curCx + dx
                val cz = curCz + dz
                val key = packChunk(cx, cz)
                activeKeys.add(key)
                if (cx == 0 && cz == 0) continue
                if (key !in loadedInfiniteChunks) {
                    loadedInfiniteChunks.add(key)
                    generateInfiniteSector(cx, cz, key)
                }
            }
        }

        // Prune far procedural chunks to keep infinite exploration fast at 60fps
        val iterator = loadedInfiniteChunks.iterator()
        val removedKeys = HashSet<Long>()
        while (iterator.hasNext()) {
            val k = iterator.next()
            if (k != packChunk(0, 0) && k !in activeKeys) {
                iterator.remove()
                removedKeys.add(k)
            }
        }
        if (removedKeys.isNotEmpty()) {
            blocks.removeAll { it.chunkKey in removedKeys }
        }
    }

    private fun generateInfiniteSector(cx: Int, cz: Int, key: Long) {
        val centerX = cx * infiniteChunkSize
        val centerZ = cz * infiniteChunkSize
        val sectorRng = Random(
            levelId.ordinal.toLong() * 73856093L xor (cx.toLong() * 19349663L) xor (cz.toLong() * 83492791L)
        )

        blocks.add(
            WorldBlock(
                centerX, -0.25f, centerZ, infiniteChunkSize, 0.5f, infiniteChunkSize,
                infFloorTex, solid = false, uScale = 2.8f, vScale = 2.8f, chunkKey = key
            )
        )
        blocks.add(
            WorldBlock(
                centerX, infHeight + 0.25f, centerZ, infiniteChunkSize, 0.5f, infiniteChunkSize,
                infCeilTex, solid = false, emissive = infCeilEmissive, uScale = 2.8f, vScale = 2.8f, chunkKey = key
            )
        )

        // Procedural maze partitions & columns per sector
        val pattern = sectorRng.nextInt(4)
        when (pattern) {
            0 -> {
                blocks.add(WorldBlock(centerX - 6f, infHeight * 0.5f, centerZ, 1.0f, infHeight, 10f, infWallTex, chunkKey = key))
                blocks.add(WorldBlock(centerX + 6f, infHeight * 0.5f, centerZ, 1.0f, infHeight, 10f, infWallTex, chunkKey = key))
            }
            1 -> {
                blocks.add(WorldBlock(centerX, infHeight * 0.5f, centerZ - 6f, 11f, infHeight, 1.0f, infWallTex, chunkKey = key))
                blocks.add(WorldBlock(centerX, infHeight * 0.5f, centerZ + 6f, 11f, infHeight, 1.0f, infWallTex, chunkKey = key))
            }
            2 -> {
                for (px in listOf(-5.5f, 5.5f)) {
                    for (pz in listOf(-5.5f, 5.5f)) {
                        blocks.add(WorldBlock(centerX + px, infHeight * 0.5f, centerZ + pz, 1.6f, infHeight, 1.6f, infWallTex, chunkKey = key))
                    }
                }
            }
            else -> {
                blocks.add(WorldBlock(centerX - 5f, infHeight * 0.5f, centerZ - 4f, 8f, infHeight, 1.0f, infWallTex, chunkKey = key))
                blocks.add(WorldBlock(centerX + 5f, infHeight * 0.5f, centerZ + 4f, 1.0f, infHeight, 8f, infWallTex, chunkKey = key))
            }
        }
    }

    private fun buildLevel0() {
        lighting = LevelLighting(0.38f, 0.35f, 0.24f, 0.14f, 0.13f, 0.08f, 0.045f, 1.0f, 0.95f, 0.72f, 0)
        addRoomShell(-14f, 14f, -14f, 14f, 3.8f, TexId.WALL_YELLOW_DAMP, TexId.CARPET_MOIST, TexId.CEILING_GRID)

        if (ageTier != AgeTier.KIDS_REDACTED) {
            blocks.add(WorldBlock(s(-5f), 1.9f, s(-4f), 1.0f, 3.8f, s(6.0f), TexId.WALL_YELLOW_DAMP))
            blocks.add(WorldBlock(s(5f), 1.9f, s(-4f), 1.0f, 3.8f, s(6.0f), TexId.WALL_YELLOW_DAMP))
            blocks.add(WorldBlock(s(-5f), 1.9f, s(5f), s(6.0f), 3.8f, 1.0f, TexId.WALL_YELLOW_DAMP))
            blocks.add(WorldBlock(s(5f), 1.9f, s(5f), s(6.0f), 3.8f, 1.0f, TexId.WALL_YELLOW_DAMP))
            blocks.add(WorldBlock(0f, 1.9f, s(-9f), 1.4f, 3.8f, 1.4f, TexId.WALL_YELLOW_DAMP))
        } else {
            // Simple small hub pillars for Kids [REDACTED]
            blocks.add(WorldBlock(s(-4.5f), 1.9f, 0f, 1.0f, 3.8f, 2.5f, TexId.WALL_YELLOW_DAMP))
            blocks.add(WorldBlock(s(4.5f), 1.9f, 0f, 1.0f, 3.8f, 2.5f, TexId.WALL_YELLOW_DAMP))
        }

        spawnX = 0f
        spawnZ = s(10.5f).coerceAtMost(s(14f) - 2.0f)
        spawnYaw = 0f

        addDoor(DoorPortal(-s(14f) + 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_MOAI, "Puerta 🗿 → Nivel 🗿", LevelId.LEVEL_MOAI))
        addDoor(DoorPortal(0f, 1.35f, -s(14f) + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_521, "Puerta 521 → Nivel 521", LevelId.LEVEL_521))
        addDoor(DoorPortal(s(14f) - 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_FUN, "Puerta FUN =) → ¡PELIGRO! Nivel Fun", LevelId.LEVEL_FUN))
        addDoor(DoorPortal(s(3.2f), 1.35f, s(14f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L1, "Puerta Nivel 1 → Zona Habitable", LevelId.LEVEL_1))
        addDoor(DoorPortal(-s(3.2f), 1.35f, s(14f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_NEG1, "Puerta Nivel -1 → Pasillos Grises", LevelId.LEVEL_NEGATIVE_1))
        if (!isInfiniteExploreLevel) {
            addDoor(DoorPortal(-s(11.5f), 1.35f, s(14f) - 0.35f, 2.0f, 2.7f, 0.3f, TexId.GLITCH_VOID, "[ERROR] Grieta No-Clip Prohibida", targetEnding = EndingType.YOU_CHEATED))
        } else {
            addDoor(DoorPortal(-3.4f, 1.35f, 11.8f, 1.8f, 2.7f, 0.3f, TexId.GLITCH_VOID, "Grieta No-Clip Prohibida", targetEnding = EndingType.YOU_CHEATED))
        }

        addEntity(
            WorldEntity(
                x = -s(2.2f), y = 0f, z = s(5.5f), yawDeg = 25f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Agente M.E.G.",
                badge = "M.E.G. · NO HOSTIL",
                dialogueLines = listOf(
                    "Regla de oro: TODOS los niveles reales son Clase Safe, excepto los Nivel ! y el Nivel Fun.",
                    "Detrás a la derecha tienes la puerta al Nivel 1 (Zona Habitable), a la izquierda el Nivel 🗿 y al fondo el Nivel 521.",
                    "Evita la grieta No-Clip o activarás YOU CHEATED."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(3.0f), y = 0f, z = s(2.0f), yawDeg = -35f,
                kind = EntityKind.ASYNC_SCIENTIST,
                name = "Científico Async",
                badge = "ASYNC · NO HOSTIL",
                dialogueLines = listOf(
                    "Registro Async: Nivel 1, 2, 4, 11, 37 Poolrooms, 94 y 3999 son 100% seguros.",
                    "Solo los niveles ! / !~ y Nivel Fun contienen entidades hostiles."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = -s(6.5f), y = 0f, z = -s(5.0f), yawDeg = 45f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Errante",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿🗿🗿 🗿🗿", "🗿")
            )
        )
    }

    private fun buildLevel1() {
        lighting = LevelLighting(0.32f, 0.33f, 0.31f, 0.10f, 0.11f, 0.10f, 0.042f, 0.90f, 0.94f, 0.88f, 0)
        addRoomShell(-14f, 14f, -14f, 14f, 4.2f, TexId.CONCRETE_LEVEL_1, TexId.CONCRETE_LEVEL_1, TexId.CEILING_GRID)

        for (px in listOf(-s(6f), s(6f))) {
            for (pz in listOf(-s(6f), s(4f))) {
                blocks.add(WorldBlock(px, 2.1f, pz, 1.3f, 4.2f, 1.3f, TexId.CONCRETE_LEVEL_1))
            }
        }
        blocks.add(WorldBlock(-s(2.5f), 0.55f, -s(1.5f), 1.2f, 1.1f, 1.2f, TexId.CRATE_WOOD))
        blocks.add(WorldBlock(-s(1.2f), 0.45f, -s(1.5f), 1.0f, 0.9f, 1.0f, TexId.CRATE_WOOD))
        blocks.add(WorldBlock(s(3.2f), 0.6f, s(6.2f), 1.3f, 1.2f, 1.3f, TexId.CRATE_WOOD))

        spawnX = 0f
        spawnZ = s(10.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.35f, -s(14f) + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L2, "Puerta Nivel 2 → Sueños de Tuberías", LevelId.LEVEL_2))
        addDoor(DoorPortal(s(14f) - 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_L4, "Puerta Nivel 4 → Oficina Abandonada", LevelId.LEVEL_4))
        addDoor(DoorPortal(0f, 1.35f, s(14f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        addEntity(
            WorldEntity(
                x = -s(3.2f), y = 0f, z = s(5.5f), yawDeg = 35f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Base Alpha M.E.G.",
                badge = "M.E.G. · CLASE SAFE",
                dialogueLines = listOf(
                    "Estás en el Nivel 1 (Zona Habitable). Es Clase Safe, nuestro principal refugio logístico.",
                    "Al frente está el Nivel 2 (Tuberías) y a la derecha el Nivel 4 (Oficina Abandonada)."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(4.2f), y = 0f, z = -s(3.0f), yawDeg = -45f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai del Almacén",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿🗿")
            )
        )
    }

    private fun buildLevel2() {
        lighting = LevelLighting(0.30f, 0.24f, 0.18f, 0.10f, 0.06f, 0.04f, 0.052f, 1.0f, 0.72f, 0.44f, 0)
        val halfW = if (ageTier == AgeTier.KIDS_REDACTED) 4.4f else 5.5f * mapScale
        val minZ = s(-18f)
        val maxZ = s(14f)
        val w = halfW * 2f
        val d = maxZ - minZ
        val cz = (minZ + maxZ) * 0.5f
        blocks.add(WorldBlock(0f, -0.25f, cz, w, 0.5f, d, TexId.CORRIDOR_DARK_FLOOR, solid = false))
        blocks.add(WorldBlock(0f, 3.85f, cz, w, 0.5f, d, TexId.PIPES_LEVEL_2, solid = false, emissive = 0.06f))
        blocks.add(WorldBlock(0f, 1.8f, minZ - 0.25f, w + 1f, 3.6f, 0.5f, TexId.PIPES_LEVEL_2))
        blocks.add(WorldBlock(0f, 1.8f, maxZ + 0.25f, w + 1f, 3.6f, 0.5f, TexId.PIPES_LEVEL_2))
        blocks.add(WorldBlock(-halfW - 0.25f, 1.8f, cz, 0.5f, 3.6f, d + 1f, TexId.PIPES_LEVEL_2))
        blocks.add(WorldBlock(halfW + 0.25f, 1.8f, cz, 0.5f, 3.6f, d + 1f, TexId.PIPES_LEVEL_2))

        blocks.add(WorldBlock(-halfW + 0.7f, 2.9f, cz, 0.55f, 0.55f, d * 0.88f, TexId.WHEELCHAIR_METAL))
        blocks.add(WorldBlock(halfW - 0.7f, 2.9f, cz, 0.55f, 0.55f, d * 0.88f, TexId.WHEELCHAIR_METAL))
        blocks.add(WorldBlock(0f, 3.2f, cz, 0.5f, 0.45f, d * 0.88f, TexId.WHEELCHAIR_METAL, solid = false))

        spawnX = 0f
        spawnZ = s(11f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.35f, minZ + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L4, "Puerta Nivel 4 → Oficina Abandonada", LevelId.LEVEL_4))
        addDoor(DoorPortal(halfW - 0.35f, 1.35f, -s(4f), 0.3f, 2.7f, 1.8f, TexId.DOOR_EXCL_ALT, "Puerta !~ → ¡PELIGRO! Hotel Rojo", LevelId.LEVEL_EXCLAMATION_ALT))
        addDoor(DoorPortal(0f, 1.35f, maxZ - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L1, "Volver → Nivel 1", LevelId.LEVEL_1))

        addEntity(
            WorldEntity(
                x = -halfW * 0.4f, y = 0f, z = s(4.5f), yawDeg = 55f,
                kind = EntityKind.ASYNC_SCIENTIST,
                name = "Ingeniero Async",
                badge = "ASYNC · CLASE SAFE",
                dialogueLines = listOf(
                    "El Nivel 2 es seguro aquí, aunque las tuberías hacen ruido. Cuidado con la puerta roja !~ a la derecha: lleva a una variante hostil de !."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = halfW * 0.42f, y = 0f, z = -s(10.5f), yawDeg = -25f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai de Vapor",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿")
            )
        )
    }

    private fun buildLevel4() {
        lighting = LevelLighting(0.42f, 0.42f, 0.44f, 0.14f, 0.16f, 0.18f, 0.035f, 0.92f, 0.96f, 1.0f, 3)
        addRoomShell(-13f, 13f, -13f, 13f, 3.6f, TexId.OFFICE_LEVEL_4, TexId.CARPET_MOIST, TexId.CEILING_GRID)

        blocks.add(WorldBlock(-s(8f), 2.0f, -s(12.7f), 3.4f, 1.8f, 0.2f, TexId.OFFICE_WINDOW_4, solid = false, emissive = 0.35f))
        blocks.add(WorldBlock(s(8f), 2.0f, -s(12.7f), 3.4f, 1.8f, 0.2f, TexId.OFFICE_WINDOW_4, solid = false, emissive = 0.35f))

        blocks.add(WorldBlock(-s(4.5f), 0.45f, -s(2f), 2.4f, 0.9f, 1.1f, TexId.OFFICE_LEVEL_4))
        blocks.add(WorldBlock(s(4.5f), 0.45f, -s(2f), 2.4f, 0.9f, 1.1f, TexId.OFFICE_LEVEL_4))
        blocks.add(WorldBlock(-s(4.5f), 0.45f, s(4f), 2.4f, 0.9f, 1.1f, TexId.OFFICE_LEVEL_4))

        spawnX = 0f
        spawnZ = s(10f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.35f, -s(13f) + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L11, "Puerta Nivel 11 → Ciudad Infinita", LevelId.LEVEL_11))
        addDoor(DoorPortal(-s(13f) + 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_L37, "Puerta Nivel 37 → Poolrooms", LevelId.LEVEL_37))
        addDoor(DoorPortal(s(13f) - 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_FUN, "Puerta FUN =) → ¡PELIGRO! Nivel Fun", LevelId.LEVEL_FUN))
        addDoor(DoorPortal(0f, 1.35f, s(13f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L1, "Volver → Nivel 1", LevelId.LEVEL_1))

        addEntity(
            WorldEntity(
                x = s(3.2f), y = 0f, z = s(4.5f), yawDeg = -35f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guía",
                badge = "=( · GUÍA NO HOSTIL",
                dialogueLines = listOf(
                    "El Nivel 4 es completamente Safe. Si buscas paz, ve a la izquierda al Nivel 37 (Poolrooms) o al frente al Nivel 11.",
                    "No entres a la puerta FUN =) de la derecha a menos que estés listo para correr."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = -s(2.8f), y = 0f, z = -s(6.5f), yawDeg = 20f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Oficial M.E.G.",
                badge = "M.E.G. · CLASE SAFE",
                dialogueLines = listOf(
                    "En estas oficinas suele llover eternamente afuera. Toma un respiro, aquí no hay peligros."
                )
            )
        )
    }

    private fun buildLevel11() {
        lighting = LevelLighting(0.36f, 0.38f, 0.48f, 0.14f, 0.16f, 0.24f, 0.025f, 0.90f, 0.92f, 1.0f, 3)
        addRoomShell(-18f, 18f, -18f, 18f, 12f, TexId.CITY_SKYSCRAPER_11, TexId.CITY_ASPHALT_11, TexId.CITY_SKYSCRAPER_11, ceilEmissive = 0.08f)

        val bSize = if (ageTier == AgeTier.KIDS_REDACTED) 4.2f else 6.5f
        blocks.add(WorldBlock(-s(11f), 5.5f, -s(7f), bSize, 11f, bSize, TexId.CITY_SKYSCRAPER_11, emissive = 0.14f))
        blocks.add(WorldBlock(s(11f), 5.5f, -s(7f), bSize, 11f, bSize, TexId.CITY_SKYSCRAPER_11, emissive = 0.14f))
        blocks.add(WorldBlock(-s(11f), 5.5f, s(7f), bSize, 11f, bSize, TexId.CITY_SKYSCRAPER_11, emissive = 0.14f))
        blocks.add(WorldBlock(s(11f), 5.5f, s(7f), bSize, 11f, bSize, TexId.CITY_SKYSCRAPER_11, emissive = 0.14f))

        spawnX = 0f
        spawnZ = s(14f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.45f, -s(18f) + 0.35f, 2.0f, 2.9f, 0.3f, TexId.DOOR_L3999, "Puerta 3999 → El Verdadero Final", LevelId.LEVEL_3999))
        addDoor(DoorPortal(-s(18f) + 0.35f, 1.45f, 0f, 0.3f, 2.9f, 2.0f, TexId.DOOR_L37, "Puerta Nivel 37 → Poolrooms", LevelId.LEVEL_37))
        addDoor(DoorPortal(s(18f) - 0.35f, 1.45f, 0f, 0.3f, 2.9f, 2.0f, TexId.DOOR_L94, "Puerta Nivel 94 → Motion", LevelId.LEVEL_94))
        addDoor(DoorPortal(0f, 1.45f, s(18f) - 0.35f, 1.8f, 2.9f, 0.3f, TexId.DOOR_L4, "Volver → Nivel 4", LevelId.LEVEL_4))

        addEntity(
            WorldEntity(
                x = -s(3.0f), y = 0f, z = s(5.0f), yawDeg = 30f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Patrulla M.E.G. Ciudad",
                badge = "M.E.G. · CLASE SAFE",
                dialogueLines = listOf(
                    "Nivel 11 (La Ciudad Infinita): es Clase Safe. Al fondo tienes la puerta al Nivel 3999, a la izquierda los Poolrooms y a la derecha el Nivel 94."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(3.5f), y = 0f, z = -s(3.0f), yawDeg = -45f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Urbano",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿🏙️🗿")
            )
        )
    }

    private fun buildLevel37() {
        lighting = LevelLighting(0.36f, 0.56f, 0.60f, 0.16f, 0.32f, 0.36f, 0.028f, 0.72f, 0.98f, 1.0f, 3)
        addRoomShell(-14f, 14f, -14f, 14f, 5.2f, TexId.POOL_TILE_37, TexId.POOL_WATER_37, TexId.POOL_TILE_37, ceilEmissive = 0.25f)

        for (px in listOf(-s(6.5f), s(6.5f))) {
            for (pz in listOf(-s(6.5f), s(2.5f))) {
                blocks.add(WorldBlock(px, 2.6f, pz, 1.5f, 5.2f, 1.5f, TexId.POOL_TILE_37))
            }
        }
        blocks.add(WorldBlock(0f, 0.35f, -s(2f), 3.6f, 0.7f, 3.6f, TexId.POOL_TILE_37))

        spawnX = 0f
        spawnZ = s(10.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.45f, -s(14f) + 0.35f, 2.0f, 2.9f, 0.3f, TexId.DOOR_BONUS, "Puerta → BONUS ROOM", LevelId.LEVEL_BONUS_ROOM))
        addDoor(DoorPortal(-s(14f) + 0.35f, 1.45f, 0f, 0.3f, 2.9f, 2.0f, TexId.DOOR_L11, "Ir → Nivel 11", LevelId.LEVEL_11))
        addDoor(DoorPortal(s(14f) - 0.35f, 1.45f, 0f, 0.3f, 2.9f, 2.0f, TexId.DOOR_L4, "Volver → Nivel 4", LevelId.LEVEL_4))

        addEntity(
            WorldEntity(
                x = -s(2.6f), y = 0f, z = s(4.0f), yawDeg = 35f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper de Sublimidad",
                badge = "=( · GUÍA NO HOSTIL",
                dialogueLines = listOf(
                    "Los Poolrooms (Nivel 37) son 100% Safe. Disfruta el sonido del agua y cruza al fondo hacia la Bonus Room para encontrar la Salida Real."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = 0f, y = 0.7f, z = -s(2f), yawDeg = 0f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Acuático",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿💧🗿")
            )
        )
    }

    private fun buildLevel94() {
        lighting = LevelLighting(0.46f, 0.52f, 0.44f, 0.22f, 0.34f, 0.42f, 0.022f, 1.0f, 0.98f, 0.88f, 3)
        addRoomShell(-15f, 15f, -15f, 15f, 7.5f, TexId.MOTION_HOUSE_94, TexId.MOTION_GRASS_94, TexId.OFFICE_WINDOW_4, ceilEmissive = 0.40f)

        blocks.add(WorldBlock(-s(7.5f), 2.2f, -s(4f), 4.0f, 4.4f, 4.0f, TexId.MOTION_HOUSE_94))
        blocks.add(WorldBlock(s(7.5f), 2.2f, -s(4f), 4.0f, 4.4f, 4.0f, TexId.MOTION_HOUSE_94))
        blocks.add(WorldBlock(0f, 0.6f, -s(9f), 6.5f, 1.2f, 3.6f, TexId.MOTION_GRASS_94))

        spawnX = 0f
        spawnZ = s(11.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.45f, -s(15f) + 0.35f, 2.0f, 2.9f, 0.3f, TexId.DOOR_L3999, "Puerta 3999 → El Verdadero Final", LevelId.LEVEL_3999))
        addDoor(DoorPortal(0f, 1.45f, s(15f) - 0.35f, 1.8f, 2.9f, 0.3f, TexId.DOOR_L11, "Volver → Nivel 11", LevelId.LEVEL_11))

        addEntity(
            WorldEntity(
                x = -s(2.2f), y = 0f, z = s(4.5f), yawDeg = 35f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Animado",
                badge = "🗿 · CLASE SAFE",
                dialogueLines = listOf("🗿🗿🗿", "🗿🌱🗿")
            )
        )
        addEntity(
            WorldEntity(
                x = s(2.6f), y = 0f, z = s(2.0f), yawDeg = -35f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guía",
                badge = "=( · GUÍA NO HOSTIL",
                dialogueLines = listOf(
                    "Nivel 94 es Clase Safe durante el día perpetuo. Al frente llegarás al Nivel 3999 para escapar."
                )
            )
        )
    }

    private fun buildLevel3999() {
        lighting = LevelLighting(0.36f, 0.24f, 0.48f, 0.10f, 0.05f, 0.16f, 0.026f, 0.92f, 0.72f, 1.0f, 1)
        addRoomShell(-13f, 13f, -14f, 12f, 4.6f, TexId.ARCADE_NEON_3999, TexId.ARCADE_NEON_3999, TexId.CEILING_GRID, ceilEmissive = 0.28f)

        for (az in listOf(-s(6f), -s(2f), s(2f), s(6f))) {
            blocks.add(WorldBlock(-s(8.5f), 1.1f, az, 1.4f, 2.2f, 1.2f, TexId.JOKE_WALL, emissive = 0.35f))
            blocks.add(WorldBlock(s(8.5f), 1.1f, az, 1.4f, 2.2f, 1.2f, TexId.JOKE_WALL, emissive = 0.35f))
        }

        spawnX = 0f
        spawnZ = s(9f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.45f, -s(14f) + 0.35f, 2.2f, 2.9f, 0.3f, TexId.DOOR_EXIT, "EXIT → SALIR DE THE BACKROOMS [REDACTED]", targetEnding = EndingType.ESCAPED_REALITY))
        addDoor(DoorPortal(-s(13f) + 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_L11, "Volver → Nivel 11", LevelId.LEVEL_11))
        addDoor(DoorPortal(s(13f) - 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        addEntity(
            WorldEntity(
                x = -s(2.2f), y = 0f, z = -s(7.5f), yawDeg = 20f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guardián",
                badge = "=( · GUÍA HACIA LA SALIDA",
                dialogueLines = listOf(
                    "Bienvenido al Nivel 3999: El Verdadero Final (Clase Safe). Detrás de mí está la puerta EXIT a la realidad."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(2.8f), y = 0f, z = s(1.5f), yawDeg = -30f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Arcade",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿🕹️🗿")
            )
        )
    }

    private fun buildLevelNegative1() {
        lighting = LevelLighting(0.36f, 0.36f, 0.38f, 0.14f, 0.14f, 0.15f, 0.044f, 0.92f, 0.92f, 0.96f, 0)
        addRoomShell(-12f, 12f, -14f, 12f, 3.8f, TexId.NEG_WALL_1, TexId.NEG_FLOOR_1, TexId.CEILING_GRID)

        blocks.add(WorldBlock(-s(4.5f), 1.9f, -s(2f), 1.0f, 3.8f, s(7.0f), TexId.NEG_WALL_1))
        blocks.add(WorldBlock(s(4.5f), 1.9f, -s(2f), 1.0f, 3.8f, s(7.0f), TexId.NEG_WALL_1))

        spawnX = 0f
        spawnZ = s(9.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.35f, -s(14f) + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_NEG2, "Puerta Nivel -2 → Desbordamiento", LevelId.LEVEL_NEGATIVE_2))
        addDoor(DoorPortal(0f, 1.35f, s(12f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        addEntity(
            WorldEntity(
                x = -s(2.0f), y = 0f, z = s(4.5f), yawDeg = 35f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Explorador M.E.G.",
                badge = "M.E.G. · CLASE SAFE",
                dialogueLines = listOf(
                    "Nivel -1 (Pasillos Grises): es Clase Safe. Al frente está la puerta al Nivel -2."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(2.2f), y = 0f, z = -s(6.0f), yawDeg = -30f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Monocromático",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿⬜🗿")
            )
        )
    }

    private fun buildLevelNegative2() {
        lighting = LevelLighting(0.28f, 0.34f, 0.38f, 0.08f, 0.12f, 0.16f, 0.042f, 0.78f, 0.90f, 1.0f, 0)
        addRoomShell(-11f, 11f, -13f, 11f, 3.8f, TexId.PIPES_LEVEL_2, TexId.POOL_WATER_37, TexId.CEILING_GRID)

        blocks.add(WorldBlock(-s(4f), 1.0f, -s(2f), 1.5f, 2.0f, 1.5f, TexId.CONCRETE_LEVEL_1))
        blocks.add(WorldBlock(s(4f), 1.0f, -s(2f), 1.5f, 2.0f, 1.5f, TexId.CONCRETE_LEVEL_1))

        spawnX = 0f
        spawnZ = s(8.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.35f, -s(13f) + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_L37, "Puerta Nivel 37 → Poolrooms", LevelId.LEVEL_37))
        addDoor(DoorPortal(0f, 1.35f, s(11f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_NEG1, "Volver → Nivel -1", LevelId.LEVEL_NEGATIVE_1))

        addEntity(
            WorldEntity(
                x = -s(2.2f), y = 0f, z = s(2.0f), yawDeg = 35f,
                kind = EntityKind.ASYNC_SCIENTIST,
                name = "Investigador Async",
                badge = "ASYNC · CLASE SAFE",
                dialogueLines = listOf(
                    "Nivel -2 (Desbordamiento) es Clase Safe. El agua aquí conecta con el Nivel 37 (Poolrooms)."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(2.4f), y = 0f, z = -s(6.5f), yawDeg = -30f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guía",
                badge = "=( · GUÍA NO HOSTIL",
                dialogueLines = listOf(
                    "Avanza hacia la puerta del fondo para entrar a los Poolrooms y luego a la Bonus Room."
                )
            )
        )
    }

    private fun buildLevelMoai() {
        lighting = LevelLighting(0.32f, 0.34f, 0.40f, 0.08f, 0.09f, 0.12f, 0.036f, 0.85f, 0.92f, 1.0f, 1)
        addRoomShell(-13f, 13f, -13f, 13f, 4.6f, TexId.STONE_MOAI, TexId.TEMPLE_FLOOR, TexId.STONE_MOAI)

        blocks.add(WorldBlock(-s(6f), 2.3f, -s(6f), 1.4f, 4.6f, 1.4f, TexId.STONE_MOAI))
        blocks.add(WorldBlock(s(6f), 2.3f, -s(6f), 1.4f, 4.6f, 1.4f, TexId.STONE_MOAI))

        spawnX = 0f
        spawnZ = s(9.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(-s(13f) + 0.35f, 1.45f, -s(2.5f), 0.3f, 2.9f, 2.0f, TexId.DOOR_JOKE, "Salida 1 → JOKE HUB", LevelId.LEVEL_JOKE_HUB))
        addDoor(DoorPortal(s(13f) - 0.35f, 1.45f, -s(2.5f), 0.3f, 2.9f, 2.0f, TexId.DOOR_BONUS, "Salida 2 → BONUS ROOM", LevelId.LEVEL_BONUS_ROOM))
        addDoor(DoorPortal(0f, 1.45f, s(13f) - 0.35f, 1.8f, 2.9f, 0.3f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        val moaiCoords = listOf(
            Triple(0f, -s(2.5f), 0f),
            Triple(-s(3.5f), -s(4.5f), 25f),
            Triple(s(3.5f), -s(4.5f), -25f),
            Triple(-s(4.5f), s(2.0f), 65f),
            Triple(s(4.5f), s(2.0f), -65f)
        )
        moaiCoords.forEachIndexed { idx, (mx, mz, yaw) ->
            addEntity(
                WorldEntity(
                    x = mx, y = 0f, z = mz, yawDeg = yaw,
                    kind = EntityKind.MOAI_DANCING,
                    name = "Moai Danzante #${idx + 1}",
                    badge = "🗿 · CLASE SAFE",
                    dialogueLines = listOf("🗿🗿🗿", "🗿🗿🗿🗿🗿", "🗿🗿 🗿"),
                    animPhase = idx * 1.2f
                )
            )
        }
    }

    private fun buildLevelJokeHub() {
        lighting = LevelLighting(0.40f, 0.34f, 0.50f, 0.10f, 0.08f, 0.16f, 0.032f, 0.92f, 0.84f, 1.0f, 1)
        addRoomShell(-11f, 11f, -11f, 11f, 4.0f, TexId.JOKE_WALL, TexId.TEMPLE_FLOOR, TexId.CEILING_GRID)

        spawnX = 0f
        spawnZ = s(8f)
        spawnYaw = 0f

        addDoor(DoorPortal(-s(11f) + 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_MOAI, "Volver → Nivel 🗿", LevelId.LEVEL_MOAI))
        addDoor(DoorPortal(s(11f) - 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_BONUS, "Ir → BONUS ROOM", LevelId.LEVEL_BONUS_ROOM))
        addDoor(DoorPortal(0f, 1.35f, -s(11f) + 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        addEntity(
            WorldEntity(
                x = -s(2.5f), y = 0f, z = -s(2f), yawDeg = 30f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai del Joke Hub",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿🗿🗿 🗿")
            )
        )
        addEntity(
            WorldEntity(
                x = s(2.8f), y = 0f, z = -s(2.2f), yawDeg = -30f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guía",
                badge = "=( · GUÍA NO HOSTIL",
                dialogueLines = listOf(
                    "Soy un Partypooper. No te haré daño, estoy aquí para ayudarte a escapar de The Backrooms [REDACTED].",
                    "Cruza hacia la Bonus Room por la puerta derecha: allí custodiamos la Salida Real."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = 0f, y = 0f, z = s(3.0f), yawDeg = 180f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Explorador M.E.G.",
                badge = "M.E.G. · NO HOSTIL",
                dialogueLines = listOf("Bienvenido al Joke Hub. Aquí todos somos amistosos: Moais, Partypoopers y M.E.G.")
            )
        )
    }

    private fun buildLevelBonusRoom() {
        lighting = LevelLighting(0.46f, 0.40f, 0.22f, 0.16f, 0.13f, 0.06f, 0.028f, 1.0f, 0.90f, 0.56f, 3)
        addRoomShell(-10f, 10f, -12f, 10f, 4.2f, TexId.BONUS_GOLD, TexId.TEMPLE_FLOOR, TexId.CEILING_GRID)

        blocks.add(WorldBlock(-s(5.5f), 0.6f, -s(3f), 1.2f, 1.2f, 1.2f, TexId.BONUS_GOLD))
        blocks.add(WorldBlock(s(5.5f), 0.6f, -s(3f), 1.2f, 1.2f, 1.2f, TexId.BONUS_GOLD))

        spawnX = 0f
        spawnZ = s(7.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.45f, -s(12f) + 0.35f, 2.1f, 2.9f, 0.3f, TexId.DOOR_EXIT, "EXIT → ESCAPAR DE THE BACKROOMS [REDACTED]", targetEnding = EndingType.ESCAPED_REALITY))
        addDoor(DoorPortal(-s(10f) + 0.35f, 1.35f, 0f, 0.3f, 2.7f, 1.8f, TexId.DOOR_MOAI, "Volver → Nivel 🗿", LevelId.LEVEL_MOAI))

        addEntity(
            WorldEntity(
                x = -s(1.8f), y = 0f, z = -s(8.0f), yawDeg = 20f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guía",
                badge = "=( · GUÍA HACIA LA SALIDA",
                dialogueLines = listOf(
                    "Lo lograste. Detrás de mí está la salida real de The Backrooms [REDACTED].",
                    "Cruza la puerta verde EXIT para volver a salvo."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = -s(5.5f), y = 1.2f, z = -s(3f), yawDeg = 35f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Dorado",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿", "🗿✨🗿✨🗿")
            )
        )
        addEntity(
            WorldEntity(
                x = s(3.2f), y = 0f, z = s(2.0f), yawDeg = -40f,
                kind = EntityKind.ASYNC_SCIENTIST,
                name = "Investigador Async",
                badge = "ASYNC · NO HOSTIL",
                dialogueLines = listOf("Esta Bonus Room es completamente segura. El Partypooper te guiará hasta la salida.")
            )
        )
    }

    private fun buildLevel521() {
        lighting = LevelLighting(0.30f, 0.28f, 0.26f, 0.08f, 0.07f, 0.07f, 0.042f, 0.94f, 0.90f, 0.84f, 0)
        addRoomShell(-10f, 10f, -12f, 10f, 3.8f, TexId.LEVEL_521_WALL, TexId.CARPET_MOIST, TexId.CEILING_GRID)

        blocks.add(WorldBlock(0f, 0.45f, -s(3.5f), 2.2f, 0.9f, 1.3f, TexId.TABLE_EXCLAMATION, solid = true, emissive = 0.25f))
        blocks.add(WorldBlock(0f, 1.25f, -s(3.5f), 0.75f, 0.7f, 0.75f, TexId.TABLE_EXCLAMATION, solid = false, emissive = 0.85f))

        spawnX = 0f
        spawnZ = s(7.5f)
        spawnYaw = 0f

        val runKmLabel = if (ageTier == AgeTier.KIDS_REDACTED) "2.5 km" else "10 km"
        addDoor(DoorPortal(0f, 1.1f, -s(3.5f), 2.4f, 2.2f, 1.8f, TexId.TABLE_EXCLAMATION, "Mesa [!] → Teletransportarse al NIVEL ! ($runKmLabel)", LevelId.LEVEL_EXCLAMATION, isGlitchTeleport = true))
        addDoor(DoorPortal(0f, 1.35f, s(10f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        addEntity(
            WorldEntity(
                x = -s(3.4f), y = 0f, z = s(1.5f), yawDeg = 55f,
                kind = EntityKind.MEG_OPERATIVE,
                name = "Archivista M.E.G.",
                badge = "M.E.G. · CLASE SAFE",
                dialogueLines = listOf(
                    "Estás en el Nivel 521 (Clase Safe). Aquí no hay entidades hostiles.",
                    "Esa mesa en el centro tiene el signo '!'. Si la tocas, te teletransportará al Nivel !: $runKmLabel de pura persecución.",
                    "Prepárate para correr sin parar y esquivar camillas y sillas de ruedas."
                )
            )
        )
        addEntity(
            WorldEntity(
                x = s(4.5f), y = 0f, z = -s(5.5f), yawDeg = -45f,
                kind = EntityKind.MOAI_DANCING,
                name = "Moai Testigo",
                badge = "🗿 · NO HOSTIL",
                dialogueLines = listOf("🗿🗿🗿")
            )
        )
    }

    private fun buildExclamationRunner(isAltHotel: Boolean) {
        lighting = if (isAltHotel) {
            LevelLighting(0.24f, 0.06f, 0.07f, 0.14f, 0.01f, 0.02f, 0.038f, 1.0f, 0.16f, 0.18f, 2)
        } else {
            LevelLighting(0.26f, 0.23f, 0.23f, 0.07f, 0.06f, 0.06f, 0.030f, 0.85f, 0.78f, 0.78f, 2)
        }
        runRng = Random(System.nanoTime())
        spawnX = 0f
        spawnZ = 0f
        spawnYaw = 0f
        nextChunkZ = 0f

        val wallTex = if (isAltHotel) TexId.HOTEL_RED_WALL else TexId.CORRIDOR_DARK_WALL
        blocks.add(WorldBlock(0f, 1.8f, 8f, corridorHalfWidth * 2f + 1f, 3.6f, 0.5f, wallTex))

        entities.add(WorldEntity(-1.1f, 0f, 12f, 0f, EntityKind.HOSTILE_EXCLAMATION, "Entidad !", "HOSTIL", emptyList()))
        entities.add(WorldEntity(1.1f, 0f, 14f, 0f, EntityKind.HOSTILE_EXCLAMATION, "Horda !", "HOSTIL", emptyList()))

        streamCorridorAhead(0f)
    }

    fun streamCorridorAhead(playerDistanceMeters: Float) {
        if (!isRunnerLevel) return

        val isAltHotel = levelId == LevelId.LEVEL_EXCLAMATION_ALT
        val wallTex = if (isAltHotel) TexId.HOTEL_RED_WALL else TexId.CORRIDOR_DARK_WALL
        val floorTex = if (isAltHotel) TexId.HOTEL_RED_CARPET else TexId.CORRIDOR_DARK_FLOOR
        val ceilTex = if (isAltHotel) TexId.CEILING_GRID else TexId.CEILING_HOSPITAL
        val targetMeters = totalRunnerMeters

        val targetFrontZ = -(playerDistanceMeters + 140f)
        while (nextChunkZ > targetFrontZ) {
            val zStart = nextChunkZ
            val zEnd = nextChunkZ - chunkLength
            val cz = (zStart + zEnd) * 0.5f
            val distAtChunk = -cz
            val difficulty = (distAtChunk / targetMeters).coerceIn(0f, 1f)

            blocks.add(WorldBlock(0f, -0.25f, cz, corridorHalfWidth * 2f, 0.5f, chunkLength, floorTex, solid = false, uScale = 2f, vScale = 6f))
            blocks.add(WorldBlock(0f, 3.85f, cz, corridorHalfWidth * 2f, 0.5f, chunkLength, ceilTex, solid = false, emissive = 0.22f, uScale = 2f, vScale = 6f))
            blocks.add(WorldBlock(-corridorHalfWidth - 0.25f, 1.8f, cz, 0.5f, 3.6f, chunkLength, wallTex, uScale = 6f, vScale = 1f))
            blocks.add(WorldBlock(corridorHalfWidth + 0.25f, 1.8f, cz, 0.5f, 3.6f, chunkLength, wallTex, uScale = 6f, vScale = 1f))

            if (!isAltHotel) {
                blocks.add(WorldBlock(-corridorHalfWidth + 0.04f, 0.72f, cz, 0.08f, 0.14f, chunkLength, TexId.CHROME_STEEL, solid = false))
                blocks.add(WorldBlock(corridorHalfWidth - 0.04f, 0.72f, cz, 0.08f, 0.14f, chunkLength, TexId.CHROME_STEEL, solid = false))
                for (dz in listOf(-8f, 0f, 8f)) {
                    blocks.add(WorldBlock(-corridorHalfWidth + 0.06f, 1.3f, cz + dz, 0.12f, 2.55f, 1.38f, TexId.HOSPITAL_SIDE_DOOR, solid = false))
                    blocks.add(WorldBlock(corridorHalfWidth - 0.06f, 1.3f, cz + dz, 0.12f, 2.55f, 1.38f, TexId.HOSPITAL_SIDE_DOOR, solid = false))
                }
            }

            blocks.add(WorldBlock(0f, 3.48f, cz, 0.08f, 0.30f, 0.08f, TexId.CHROME_STEEL, solid = false))
            blocks.add(WorldBlock(0f, 3.12f, cz, 1.25f, 0.48f, 0.16f, TexId.SIGN_EXIT_RED, solid = false, emissive = 0.95f))

            if (distAtChunk > 30f && distAtChunk < targetMeters - 30f) {
                val lanes = floatArrayOf(-2.05f, 0f, 2.05f)
                val maxRows = if (ageTier == AgeTier.KIDS_REDACTED) 1 else if (difficulty > 0.45f) 2 else 1
                for (r in 0 until maxRows) {
                    val rowZ = cz + (if (maxRows == 2) (r * 11f - 5.5f) else 0f)
                    val blockedCount = if (ageTier != AgeTier.KIDS_REDACTED && difficulty > 0.25f && runRng.nextFloat() < (0.35f + difficulty * 0.5f)) 2 else 1
                    val chosenLanes = lanes.toList().shuffled(runRng).take(blockedCount)
                    for (lx in chosenLanes) {
                        val isGurney = runRng.nextFloat() < 0.65f
                        val yaw = if (isGurney) {
                            (if (runRng.nextBoolean()) 84f else -84f) + (runRng.nextFloat() - 0.5f) * 14f
                        } else {
                            (runRng.nextFloat() - 0.5f) * 45f
                        }
                        props.add(
                            WorldProp(
                                x = lx,
                                y = 0f,
                                z = rowZ,
                                yawDeg = yaw,
                                scale = if (isGurney) 1.15f else 1.0f,
                                shape = if (isGurney) DrawShape.GURNEY else DrawShape.WHEELCHAIR,
                                tex = if (isGurney) TexId.HOSPITAL_GURNEY else TexId.WHEELCHAIR_METAL,
                                solidRadius = if (isGurney) 0.96f else 0.72f,
                                isObstacle = true
                            )
                        )
                    }
                }
            }

            if (-zEnd >= targetMeters && doors.none { it.targetEnding == EndingType.ESCAPED_LEVEL_EXCLAMATION }) {
                val exitZ = -targetMeters
                blocks.add(WorldBlock(0f, 1.9f, exitZ - 2.2f, corridorHalfWidth * 2f + 1f, 3.8f, 0.5f, wallTex))
                addDoor(
                    DoorPortal(
                        x = 0f, y = 1.55f, z = exitZ, sx = 3.2f, sy = 3.1f, sz = 0.5f,
                        tex = TexId.DOOR_EXIT,
                        label = "SALIDA FINAL → ¡ESCAPAR!",
                        targetEnding = EndingType.ESCAPED_LEVEL_EXCLAMATION
                    )
                )
            }

            nextChunkZ = zEnd
        }

        val cullZ = -playerDistanceMeters + 55f
        blocks.removeAll { it.z > cullZ }
        props.removeAll { it.z > cullZ }
    }

    private fun buildLevelFun() {
        lighting = LevelLighting(0.42f, 0.36f, 0.26f, 0.14f, 0.10f, 0.12f, 0.040f, 1.0f, 0.88f, 0.74f, 0)
        addRoomShell(-14f, 14f, -16f, 14f, 3.8f, TexId.FUN_WALL, TexId.FUN_FLOOR, TexId.CEILING_GRID)

        blocks.add(WorldBlock(-s(5f), 1.9f, s(2f), 1.0f, 3.8f, s(8f), TexId.FUN_WALL))
        blocks.add(WorldBlock(s(5f), 1.9f, -s(2f), 1.0f, 3.8f, s(8f), TexId.FUN_WALL))
        blocks.add(WorldBlock(0f, 1.9f, -s(9f), s(7f), 3.8f, 1.0f, TexId.FUN_WALL))

        blocks.add(WorldBlock(-s(9.5f), 0.45f, -s(5f), 2.2f, 0.9f, 1.2f, TexId.FUN_WALL))
        blocks.add(WorldBlock(s(9.5f), 0.45f, s(4f), 2.2f, 0.9f, 1.2f, TexId.FUN_WALL))

        spawnX = 0f
        spawnZ = s(11.5f)
        spawnYaw = 0f

        addDoor(DoorPortal(0f, 1.45f, -s(16f) + 0.35f, 2.0f, 2.9f, 0.3f, TexId.DOOR_EXIT, "EXIT → Escapar (Guiado por Partypooper)", targetEnding = EndingType.ESCAPED_REALITY))
        addDoor(DoorPortal(0f, 1.35f, s(14f) - 0.35f, 1.8f, 2.7f, 0.3f, TexId.DOOR_BACK, "Volver → Nivel 0", LevelId.LEVEL_0))

        addEntity(
            WorldEntity(
                x = -s(2.0f), y = 0f, z = s(7.5f), yawDeg = 180f,
                kind = EntityKind.PARTYPOOPER,
                name = "Partypooper Guía",
                badge = "=( · GUÍA NO HOSTIL",
                dialogueLines = listOf(
                    "¡Rápido! Los Partygoers de amarillo son hostiles: si te atrapan activarás YOU ARE ENTITY.",
                    "Soy un Partypooper, no te atacaré. Rodea los muros hacia el fondo: ¡ahí está la puerta EXIT!"
                )
            )
        )
        addEntity(WorldEntity(-s(9.5f), 0f, -s(2.0f), 0f, EntityKind.HOSTILE_PARTYGOER, "Partygoer =)", "HOSTIL", emptyList()))
        addEntity(WorldEntity(s(9.0f), 0f, -s(6.0f), 180f, EntityKind.HOSTILE_PARTYGOER, "Partygoer =)", "HOSTIL", emptyList()))
    }

    fun resolveMovement(
        curX: Float,
        curZ: Float,
        nextX: Float,
        nextZ: Float,
        playerRadius: Float = 0.42f
    ): Pair<Float, Float> {
        var x = nextX
        var z = nextZ

        for (b in blocks) {
            if (!b.solid) continue
            val minX = b.x - b.sx * 0.5f - playerRadius
            val maxX = b.x + b.sx * 0.5f + playerRadius
            val minZ = b.z - b.sz * 0.5f - playerRadius
            val maxZ = b.z + b.sz * 0.5f + playerRadius

            if (x in minX..maxX && z in minZ..maxZ) {
                val penLeft = abs(x - minX)
                val penRight = abs(maxX - x)
                val penFront = abs(z - minZ)
                val penBack = abs(maxZ - z)
                val minPen = minOf(penLeft, penRight, penFront, penBack)
                when (minPen) {
                    penLeft -> x = minX - 0.001f
                    penRight -> x = maxX + 0.001f
                    penFront -> z = minZ - 0.001f
                    else -> z = maxZ + 0.001f
                }
            }
        }
        return x to z
    }

    fun detectSolidPenetration(x: Float, z: Float, tolerance: Float = 0.22f): Boolean {
        for (b in blocks) {
            if (!b.solid) continue
            val minX = b.x - b.sx * 0.5f + tolerance
            val maxX = b.x + b.sx * 0.5f - tolerance
            val minZ = b.z - b.sz * 0.5f + tolerance
            val maxZ = b.z + b.sz * 0.5f - tolerance
            if (minX < maxX && minZ < maxZ && x in minX..maxX && z in minZ..maxZ) {
                return true
            }
        }
        return false
    }

    fun checkObstacleCollision(playerX: Float, playerZ: Float, dt: Float): Boolean {
        if (lastHitCooldown > 0f) {
            lastHitCooldown = (lastHitCooldown - dt).coerceAtLeast(0f)
            return false
        }
        for (p in props) {
            if (!p.isObstacle) continue
            val dx = playerX - p.x
            val dz = playerZ - p.z
            val distSq = dx * dx + dz * dz
            val r = p.solidRadius + 0.32f
            if (distSq < r * r) {
                lastHitCooldown = 0.75f
                return true
            }
        }
        return false
    }

    fun findNearestDoor(playerX: Float, playerZ: Float): Pair<DoorPortal, Float>? {
        var best: DoorPortal? = null
        var bestDist = Float.MAX_VALUE
        for (d in doors) {
            val dx = playerX - d.x
            val dz = playerZ - d.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 2.65f && dist < bestDist) {
                best = d
                bestDist = dist
            }
        }
        return best?.let { it to bestDist }
    }

    fun findNearestFriendlyNpc(playerX: Float, playerZ: Float): WorldEntity? {
        var best: WorldEntity? = null
        var bestDist = 3.2f
        for (e in entities) {
            if (e.kind == EntityKind.HOSTILE_EXCLAMATION || e.kind == EntityKind.HOSTILE_PARTYGOER) continue
            val dx = playerX - e.x
            val dz = playerZ - e.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < bestDist) {
                best = e
                bestDist = dist
            }
        }
        return best
    }
}
