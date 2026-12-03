package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.sin
import kotlin.random.Random

enum class TexId {
    WALL_YELLOW_DAMP,
    CARPET_MOIST,
    CEILING_GRID,
    STONE_MOAI,
    TEMPLE_FLOOR,
    LEVEL_521_WALL,
    TABLE_EXCLAMATION,
    CORRIDOR_DARK_WALL,
    CORRIDOR_DARK_FLOOR,
    HOSPITAL_SIDE_DOOR,
    CEILING_HOSPITAL,
    SIGN_EXIT_RED,
    HOSPITAL_GURNEY,
    WHEELCHAIR_METAL,
    CHROME_STEEL,
    DARK_FABRIC,
    WHITE_SHEET,
    BLACK_RUBBER,
    FUN_WALL,
    FUN_FLOOR,
    JOKE_WALL,
    BONUS_GOLD,
    CONCRETE_LEVEL_1,
    CRATE_WOOD,
    PIPES_LEVEL_2,
    OFFICE_LEVEL_4,
    OFFICE_WINDOW_4,
    CITY_SKYSCRAPER_11,
    CITY_ASPHALT_11,
    POOL_TILE_37,
    POOL_WATER_37,
    MOTION_GRASS_94,
    MOTION_HOUSE_94,
    ARCADE_NEON_3999,
    HOTEL_RED_WALL,
    HOTEL_RED_CARPET,
    NEG_WALL_1,
    NEG_FLOOR_1,
    DOOR_MOAI,
    DOOR_521,
    DOOR_FUN,
    DOOR_JOKE,
    DOOR_BONUS,
    DOOR_EXIT,
    DOOR_BACK,
    DOOR_L1,
    DOOR_L2,
    DOOR_L4,
    DOOR_L11,
    DOOR_L37,
    DOOR_L94,
    DOOR_L3999,
    DOOR_EXCL_ALT,
    DOOR_NEG1,
    DOOR_NEG2,
    NPC_PARTYPOOPER,
    NPC_MEG,
    NPC_ASYNC,
    ENTITY_CHASER,
    ENTITY_PARTYGOER,
    GLITCH_VOID
}

class TextureAtlas {
    private val textureMap = HashMap<TexId, Int>()

    fun loadAll() {
        TexId.entries.forEach { id ->
            val bmp = generateBitmap(id)
            val texHandle = uploadTexture(bmp)
            bmp.recycle()
            textureMap[id] = texHandle
        }
    }

    fun get(id: TexId): Int = textureMap[id] ?: 0

    fun release() {
        val ids = textureMap.values.toIntArray()
        if (ids.isNotEmpty()) {
            GLES30.glDeleteTextures(ids.size, ids, 0)
        }
        textureMap.clear()
    }

    private fun uploadTexture(bitmap: Bitmap): Int {
        val handles = IntArray(1)
        GLES30.glGenTextures(1, handles, 0)
        val handle = handles[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, handle)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return handle
    }

    private fun generateBitmap(id: TexId): Bitmap {
        val size = if (id == TexId.CORRIDOR_DARK_WALL || id == TexId.CORRIDOR_DARK_FLOOR || id == TexId.HOSPITAL_SIDE_DOOR || id == TexId.CEILING_HOSPITAL || id == TexId.SIGN_EXIT_RED) 512 else 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(id.ordinal * 997 + 13)

        when (id) {
            TexId.WALL_YELLOW_DAMP -> {
                c.drawColor(Color.rgb(198, 178, 102))
                p.color = Color.rgb(180, 158, 86)
                p.strokeWidth = 4f
                for (x in 0 until size step 32) {
                    c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), p)
                    for (y in 0 until size step 32) {
                        c.drawLine(x + 4f, y + 8f, x + 16f, y + 18f, p)
                        c.drawLine(x + 28f, y + 8f, x + 16f, y + 18f, p)
                    }
                }
                p.shader = LinearGradient(0f, 190f, 0f, 256f, Color.TRANSPARENT, Color.argb(120, 72, 60, 28), Shader.TileMode.CLAMP)
                c.drawRect(0f, 190f, 256f, 256f, p)
                p.shader = null
                p.color = Color.rgb(92, 82, 54)
                c.drawRect(0f, 238f, 256f, 256f, p)
            }

            TexId.CARPET_MOIST -> {
                c.drawColor(Color.rgb(138, 120, 74))
                for (i in 0 until 2400) {
                    val shade = 105 + rng.nextInt(45)
                    p.color = Color.rgb(shade, (shade * 0.86f).toInt(), (shade * 0.54f).toInt())
                    val x = rng.nextInt(size).toFloat()
                    val y = rng.nextInt(size).toFloat()
                    c.drawRect(x, y, x + 3f, y + 2f, p)
                }
                p.color = Color.argb(55, 58, 48, 25)
                c.drawCircle(80f, 100f, 44f, p)
                c.drawCircle(190f, 200f, 36f, p)
            }

            TexId.CEILING_GRID -> {
                c.drawColor(Color.rgb(205, 198, 174))
                p.color = Color.rgb(142, 136, 120)
                p.strokeWidth = 6f
                for (i in 0..size step 64) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
                p.color = Color.rgb(255, 250, 224)
                c.drawRect(72f, 72f, 184f, 184f, p)
                p.color = Color.rgb(225, 220, 196)
                p.strokeWidth = 3f
                c.drawLine(72f, 128f, 184f, 128f, p)
            }

            TexId.STONE_MOAI -> {
                c.drawColor(Color.rgb(112, 118, 124))
                for (i in 0 until 2200) {
                    val v = 84 + rng.nextInt(60)
                    p.color = Color.rgb(v, v + 3, v + 7)
                    val x = rng.nextInt(size).toFloat()
                    val y = rng.nextInt(size).toFloat()
                    c.drawRect(x, y, x + 4f, y + 3f, p)
                }
                p.color = Color.rgb(66, 70, 75)
                p.strokeWidth = 3f
                c.drawLine(15f, 90f, 120f, 110f, p)
                c.drawLine(140f, 190f, 240f, 175f, p)
            }

            TexId.TEMPLE_FLOOR -> {
                c.drawColor(Color.rgb(74, 78, 84))
                p.color = Color.rgb(52, 56, 62)
                p.strokeWidth = 5f
                for (i in 0..size step 64) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
                p.color = Color.rgb(98, 104, 110)
                c.drawRect(18f, 18f, 46f, 46f, p)
                c.drawRect(146f, 146f, 174f, 174f, p)
            }

            TexId.LEVEL_521_WALL -> {
                c.drawColor(Color.rgb(115, 108, 96))
                p.color = Color.rgb(88, 80, 70)
                p.strokeWidth = 4f
                for (x in 0 until size step 64) {
                    c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), p)
                }
                p.color = Color.rgb(68, 60, 52)
                c.drawRect(0f, 224f, 256f, 256f, p)
                p.color = Color.rgb(148, 140, 126)
                c.drawRect(12f, 24f, 52f, 200f, p)
                c.drawRect(140f, 24f, 180f, 200f, p)
            }

            TexId.TABLE_EXCLAMATION -> {
                c.drawColor(Color.rgb(98, 64, 42))
                p.color = Color.rgb(132, 88, 58)
                for (y in 0 until size step 16) {
                    c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
                }
                p.color = Color.rgb(25, 10, 12)
                c.drawRect(44f, 44f, 212f, 212f, p)
                p.color = Color.rgb(255, 36, 48)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 8f
                c.drawRect(48f, 48f, 208f, 208f, p)
                p.style = Paint.Style.FILL
                p.textSize = 136f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("!", 128f, 176f, p)
            }

            TexId.CORRIDOR_DARK_WALL -> {
                // 512x512 photorealistic pale-grey hospital plaster with subtle grime, AO, and lower bumper stripe
                c.drawColor(Color.rgb(176, 170, 166))
                p.shader = LinearGradient(0f, 0f, 0f, size.toFloat(), Color.rgb(138, 132, 130), Color.rgb(184, 178, 174), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
                p.shader = null
                for (i in 0 until 4500) {
                    val v = 152 + rng.nextInt(34)
                    p.color = Color.argb(42, v, v - 4, v - 6)
                    val x = rng.nextInt(size).toFloat()
                    val y = rng.nextInt(size).toFloat()
                    c.drawRect(x, y, x + 3f, y + 3f, p)
                }
                // Subtle top ceiling AO shadow & floor baseboard AO
                p.shader = LinearGradient(0f, 0f, 0f, 52f, Color.argb(95, 20, 16, 16), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, size.toFloat(), 52f, p)
                p.shader = null
                p.color = Color.rgb(92, 86, 84)
                c.drawRect(0f, 392f, size.toFloat(), 428f, p)
                p.color = Color.rgb(58, 54, 52)
                c.drawRect(0f, 478f, size.toFloat(), size.toFloat(), p)
            }

            TexId.CORRIDOR_DARK_FLOOR -> {
                // 512x512 dark taupe-grey hospital linoleum with realistic scuff grain & specular strip
                c.drawColor(Color.rgb(66, 60, 58))
                for (i in 0 until 5000) {
                    val v = 50 + rng.nextInt(32)
                    p.color = Color.rgb(v + 4, v, v - 1)
                    val x = rng.nextInt(size).toFloat()
                    val y = rng.nextInt(size).toFloat()
                    c.drawRect(x, y, x + 4f, y + 2f, p)
                }
                p.color = Color.rgb(48, 44, 42)
                p.strokeWidth = 3f
                for (i in 0..size step 128) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
                p.shader = LinearGradient(128f, 0f, 384f, 0f, Color.TRANSPARENT, Color.argb(50, 235, 228, 224), Shader.TileMode.MIRROR)
                c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
                p.shader = null
            }

            TexId.HOSPITAL_SIDE_DOOR -> {
                // 512x512 recessed hospital door with narrow dark vertical glass slit & metal lever handle
                c.drawColor(Color.rgb(74, 68, 66))
                p.color = Color.rgb(138, 132, 128)
                c.drawRect(24f, 18f, 488f, 512f, p)
                p.color = Color.rgb(54, 48, 46)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 14f
                c.drawRect(24f, 18f, 488f, 508f, p)
                p.style = Paint.Style.FILL
                // Kickplate at bottom
                p.color = Color.rgb(98, 94, 92)
                c.drawRect(36f, 428f, 476f, 504f, p)
                // Narrow vertical dark glass window slit
                p.color = Color.rgb(10, 8, 10)
                c.drawRect(334f, 76f, 414f, 232f, p)
                p.color = Color.argb(50, 200, 210, 220)
                c.drawLine(344f, 88f, 368f, 218f, p)
                // Curved metallic lever handle
                p.color = Color.rgb(38, 36, 36)
                c.drawRect(376f, 286f, 450f, 306f, p)
                c.drawRect(432f, 286f, 450f, 344f, p)
            }

            TexId.CEILING_HOSPITAL -> {
                // 512x512 acoustic tile grid with recessed ceiling fluorescent light panel
                c.drawColor(Color.rgb(152, 146, 142))
                for (i in 0 until 2500) {
                    val v = 128 + rng.nextInt(32)
                    p.color = Color.argb(45, v, v - 4, v - 6)
                    val x = rng.nextInt(size).toFloat()
                    val y = rng.nextInt(size).toFloat()
                    c.drawRect(x, y, x + 2f, y + 2f, p)
                }
                p.color = Color.rgb(98, 92, 90)
                p.strokeWidth = 6f
                for (i in 0..size step 128) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
                p.color = Color.rgb(248, 242, 236)
                c.drawRect(172f, 168f, 340f, 344f, p)
                p.color = Color.rgb(210, 204, 198)
                p.strokeWidth = 4f
                c.drawRect(172f, 168f, 340f, 344f, p)
            }

            TexId.SIGN_EXIT_RED -> {
                c.drawColor(Color.rgb(24, 14, 16))
                p.color = Color.rgb(176, 14, 20)
                c.drawRect(28f, 52f, 484f, 460f, p)
                p.color = Color.rgb(255, 56, 62)
                p.textSize = 172f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("EXIT", 256f, 312f, p)
            }

            TexId.CHROME_STEEL -> {
                p.shader = LinearGradient(0f, 0f, 256f, 256f, Color.rgb(165, 174, 184), Color.rgb(230, 236, 242), Shader.TileMode.MIRROR)
                c.drawRect(0f, 0f, 256f, 256f, p)
                p.shader = null
            }

            TexId.DARK_FABRIC -> {
                c.drawColor(Color.rgb(34, 28, 30))
                for (i in 0 until 1800) {
                    val v = 24 + rng.nextInt(22)
                    p.color = Color.rgb(v + 4, v, v + 2)
                    val x = rng.nextInt(256).toFloat()
                    val y = rng.nextInt(256).toFloat()
                    c.drawRect(x, y, x + 3f, y + 3f, p)
                }
            }

            TexId.WHITE_SHEET -> {
                c.drawColor(Color.rgb(228, 230, 232))
                p.color = Color.rgb(200, 204, 210)
                p.strokeWidth = 4f
                for (y in 24 until 256 step 48) {
                    c.drawLine(0f, y.toFloat(), 256f, (y + 12).toFloat(), p)
                }
            }

            TexId.BLACK_RUBBER -> {
                c.drawColor(Color.rgb(20, 20, 22))
                p.color = Color.rgb(52, 54, 58)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 10f
                c.drawCircle(128f, 128f, 92f, p)
                p.style = Paint.Style.FILL
            }

            TexId.HOSPITAL_GURNEY -> {
                c.drawColor(Color.rgb(218, 224, 228))
                p.color = Color.rgb(120, 134, 144)
                p.strokeWidth = 6f
                c.drawRect(4f, 4f, 252f, 252f, p)
                p.color = Color.rgb(168, 40, 48)
                c.drawRect(0f, 160f, 256f, 256f, p)
            }

            TexId.WHEELCHAIR_METAL -> {
                c.drawColor(Color.rgb(140, 150, 162))
                p.color = Color.rgb(38, 42, 48)
                c.drawRect(32f, 32f, 224f, 224f, p)
                p.color = Color.rgb(190, 200, 212)
                p.strokeWidth = 6f
                p.style = Paint.Style.STROKE
                c.drawCircle(128f, 128f, 92f, p)
                p.style = Paint.Style.FILL
            }

            TexId.FUN_WALL -> {
                c.drawColor(Color.rgb(245, 218, 92))
                val colors = intArrayOf(
                    Color.rgb(236, 72, 153),
                    Color.rgb(59, 130, 246),
                    Color.rgb(16, 185, 129),
                    Color.rgb(239, 68, 68)
                )
                for (i in 0 until 24) {
                    p.color = colors[i % colors.size]
                    c.drawCircle(rng.nextInt(size).toFloat(), rng.nextInt(size).toFloat(), 14f, p)
                }
                p.color = Color.rgb(42, 32, 14)
                p.textSize = 52f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("=)", 128f, 145f, p)
            }

            TexId.FUN_FLOOR -> {
                val cell = 64
                for (y in 0 until 4) {
                    for (x in 0 until 4) {
                        p.color = if ((x + y) % 2 == 0) Color.rgb(240, 236, 220) else Color.rgb(44, 38, 52)
                        c.drawRect((x * cell).toFloat(), (y * cell).toFloat(), ((x + 1) * cell).toFloat(), ((y + 1) * cell).toFloat(), p)
                    }
                }
            }

            TexId.JOKE_WALL -> {
                c.drawColor(Color.rgb(66, 48, 120))
                p.color = Color.rgb(112, 82, 198)
                p.strokeWidth = 5f
                for (i in 0..size step 32) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
                p.color = Color.rgb(255, 220, 90)
                p.textSize = 40f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("🗿 JOKE", 128f, 136f, p)
            }

            TexId.BONUS_GOLD -> {
                c.drawColor(Color.rgb(212, 168, 62))
                p.color = Color.rgb(248, 218, 118)
                p.strokeWidth = 6f
                p.style = Paint.Style.STROKE
                c.drawRect(14f, 14f, 242f, 242f, p)
                c.drawRect(36f, 36f, 220f, 220f, p)
                p.style = Paint.Style.FILL
            }

            TexId.CONCRETE_LEVEL_1 -> {
                c.drawColor(Color.rgb(104, 106, 102))
                for (i in 0 until 2000) {
                    val v = 82 + rng.nextInt(44)
                    p.color = Color.rgb(v, v + 2, v)
                    c.drawRect(rng.nextInt(size).toFloat(), rng.nextInt(size).toFloat(), rng.nextInt(size).toFloat() + 2f, rng.nextInt(size).toFloat() + 2f, p)
                }
                p.color = Color.rgb(198, 170, 56)
                c.drawRect(0f, 216f, 256f, 232f, p)
                p.color = Color.rgb(64, 66, 62)
                c.drawRect(0f, 232f, 256f, 256f, p)
            }

            TexId.CRATE_WOOD -> {
                c.drawColor(Color.rgb(138, 98, 56))
                p.color = Color.rgb(92, 62, 32)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 10f
                c.drawRect(10f, 10f, 246f, 246f, p)
                c.drawLine(10f, 10f, 246f, 246f, p)
                c.drawLine(246f, 10f, 10f, 246f, p)
                p.style = Paint.Style.FILL
            }

            TexId.PIPES_LEVEL_2 -> {
                c.drawColor(Color.rgb(58, 54, 52))
                p.color = Color.rgb(120, 114, 108)
                c.drawRect(0f, 34f, 256f, 64f, p)
                c.drawRect(0f, 120f, 256f, 152f, p)
                p.color = Color.rgb(176, 118, 52)
                c.drawRect(0f, 190f, 256f, 216f, p)
                p.color = Color.rgb(34, 30, 28)
                for (x in 0 until size step 64) {
                    c.drawRect(x.toFloat(), 0f, x + 8f, size.toFloat(), p)
                }
            }

            TexId.OFFICE_LEVEL_4 -> {
                c.drawColor(Color.rgb(176, 174, 166))
                p.color = Color.rgb(132, 134, 128)
                for (x in 0 until size step 64) {
                    c.drawRect(x.toFloat(), 0f, x + 4f, 256f, p)
                }
                p.color = Color.rgb(96, 102, 112)
                c.drawRect(0f, 218f, 256f, 256f, p)
            }

            TexId.OFFICE_WINDOW_4 -> {
                c.drawColor(Color.rgb(36, 48, 62))
                p.color = Color.rgb(72, 92, 114)
                c.drawRect(14f, 14f, 242f, 242f, p)
                p.color = Color.rgb(120, 148, 178)
                p.strokeWidth = 3f
                for (i in 0 until 18) {
                    val rx = rng.nextInt(220) + 18f
                    val ry = rng.nextInt(200) + 18f
                    c.drawLine(rx, ry, rx - 4f, ry + 18f, p)
                }
                p.color = Color.rgb(42, 46, 52)
                c.drawRect(120f, 0f, 136f, 256f, p)
                c.drawRect(0f, 120f, 256f, 136f, p)
            }

            TexId.CITY_SKYSCRAPER_11 -> {
                c.drawColor(Color.rgb(48, 56, 72))
                for (y in 20 until 236 step 36) {
                    for (x in 20 until 236 step 36) {
                        val lit = rng.nextFloat() < 0.35f
                        p.color = if (lit) Color.rgb(245, 224, 148) else Color.rgb(28, 34, 46)
                        c.drawRect(x.toFloat(), y.toFloat(), x + 22f, y + 24f, p)
                    }
                }
            }

            TexId.CITY_ASPHALT_11 -> {
                c.drawColor(Color.rgb(42, 44, 48))
                p.color = Color.rgb(218, 186, 68)
                c.drawRect(118f, 0f, 138f, 96f, p)
                c.drawRect(118f, 148f, 138f, 244f, p)
            }

            TexId.POOL_TILE_37 -> {
                c.drawColor(Color.rgb(228, 242, 244))
                p.color = Color.rgb(154, 198, 206)
                p.strokeWidth = 4f
                for (i in 0..size step 32) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
            }

            TexId.POOL_WATER_37 -> {
                c.drawColor(Color.rgb(46, 198, 212))
                p.color = Color.argb(95, 168, 246, 255)
                p.strokeWidth = 5f
                for (y in 16 until size step 32) {
                    c.drawLine(0f, y.toFloat(), 128f, (y + 12).toFloat(), p)
                    c.drawLine(128f, (y + 12).toFloat(), 256f, y.toFloat(), p)
                }
            }

            TexId.MOTION_GRASS_94 -> {
                c.drawColor(Color.rgb(86, 196, 102))
                p.color = Color.rgb(68, 164, 82)
                for (i in 0 until 600) {
                    val x = rng.nextInt(size).toFloat()
                    val y = rng.nextInt(size).toFloat()
                    c.drawRect(x, y, x + 4f, y + 8f, p)
                }
            }

            TexId.MOTION_HOUSE_94 -> {
                c.drawColor(Color.rgb(238, 232, 214))
                p.color = Color.rgb(92, 152, 232)
                c.drawRect(0f, 0f, 256f, 44f, p)
                c.drawRect(44f, 84f, 104f, 148f, p)
                c.drawRect(152f, 84f, 212f, 148f, p)
            }

            TexId.ARCADE_NEON_3999 -> {
                c.drawColor(Color.rgb(18, 12, 32))
                p.color = Color.rgb(218, 44, 216)
                p.strokeWidth = 4f
                for (i in 0..size step 32) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                }
                p.color = Color.rgb(34, 218, 238)
                for (i in 0..size step 32) {
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
            }

            TexId.HOTEL_RED_WALL -> {
                c.drawColor(Color.rgb(72, 14, 18))
                p.color = Color.rgb(118, 22, 28)
                for (x in 0 until size step 32) {
                    c.drawRect(x.toFloat(), 0f, x + 10f, 256f, p)
                }
                p.color = Color.rgb(34, 10, 12)
                c.drawRect(0f, 216f, 256f, 256f, p)
            }

            TexId.HOTEL_RED_CARPET -> {
                c.drawColor(Color.rgb(98, 14, 20))
                p.color = Color.rgb(168, 124, 48)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 4f
                c.drawRect(24f, 24f, 232f, 232f, p)
                p.style = Paint.Style.FILL
            }

            TexId.NEG_WALL_1 -> {
                c.drawColor(Color.rgb(186, 186, 188))
                p.color = Color.rgb(154, 154, 158)
                for (x in 0 until size step 64) {
                    c.drawRect(x.toFloat(), 0f, x + 6f, 256f, p)
                }
                p.color = Color.rgb(112, 112, 116)
                c.drawRect(0f, 220f, 256f, 256f, p)
            }

            TexId.NEG_FLOOR_1 -> {
                c.drawColor(Color.rgb(92, 96, 102))
                p.color = Color.rgb(74, 78, 84)
                p.strokeWidth = 3f
                for (i in 0..size step 32) {
                    c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
                    c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
                }
            }

            TexId.DOOR_MOAI -> drawDoor(c, p, Color.rgb(86, 94, 102), Color.rgb(220, 230, 240), "🗿", "NIVEL MOAI")
            TexId.DOOR_521 -> drawDoor(c, p, Color.rgb(78, 66, 54), Color.rgb(255, 196, 86), "521", "SECTOR !")
            TexId.DOOR_FUN -> drawDoor(c, p, Color.rgb(190, 58, 120), Color.rgb(255, 240, 110), "FUN =)", "PELIGRO")
            TexId.DOOR_JOKE -> drawDoor(c, p, Color.rgb(74, 52, 138), Color.rgb(255, 224, 102), "JOKE", "HUB")
            TexId.DOOR_BONUS -> drawDoor(c, p, Color.rgb(168, 128, 34), Color.rgb(255, 244, 184), "BONUS", "ROOM")
            TexId.DOOR_EXIT -> drawDoor(c, p, Color.rgb(16, 112, 68), Color.rgb(160, 255, 200), "EXIT", "SALIDA REAL")
            TexId.DOOR_BACK -> drawDoor(c, p, Color.rgb(92, 84, 62), Color.rgb(245, 232, 185), "VOLVER", "NIVEL 0")
            TexId.DOOR_L1 -> drawDoor(c, p, Color.rgb(86, 88, 84), Color.rgb(236, 202, 72), "NIVEL 1", "HABITABLE")
            TexId.DOOR_L2 -> drawDoor(c, p, Color.rgb(66, 56, 48), Color.rgb(245, 158, 66), "NIVEL 2", "TUBERÍAS")
            TexId.DOOR_L4 -> drawDoor(c, p, Color.rgb(104, 110, 118), Color.rgb(218, 234, 248), "NIVEL 4", "OFICINA")
            TexId.DOOR_L11 -> drawDoor(c, p, Color.rgb(46, 56, 76), Color.rgb(255, 214, 102), "NIVEL 11", "CIUDAD")
            TexId.DOOR_L37 -> drawDoor(c, p, Color.rgb(34, 148, 168), Color.rgb(218, 250, 255), "NIVEL 37", "POOLROOMS")
            TexId.DOOR_L94 -> drawDoor(c, p, Color.rgb(68, 152, 84), Color.rgb(236, 252, 220), "NIVEL 94", "MOTION")
            TexId.DOOR_L3999 -> drawDoor(c, p, Color.rgb(88, 28, 142), Color.rgb(72, 242, 255), "3999", "NEÓN ARCADE")
            TexId.DOOR_EXCL_ALT -> drawDoor(c, p, Color.rgb(138, 14, 22), Color.rgb(255, 220, 220), "!~", "PELIGRO ROJO")
            TexId.DOOR_NEG1 -> drawDoor(c, p, Color.rgb(132, 134, 138), Color.rgb(240, 240, 245), "NIVEL -1", "PASILLOS")
            TexId.DOOR_NEG2 -> drawDoor(c, p, Color.rgb(74, 88, 98), Color.rgb(190, 232, 248), "NIVEL -2", "OVERFLOW")

            TexId.NPC_PARTYPOOPER -> {
                c.drawColor(Color.rgb(34, 72, 148))
                p.color = Color.rgb(18, 24, 42)
                c.drawCircle(128f, 96f, 52f, p)
                p.color = Color.rgb(130, 195, 255)
                p.textSize = 52f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("=(", 128f, 112f, p)
            }

            TexId.NPC_MEG -> {
                c.drawColor(Color.rgb(52, 64, 58))
                p.color = Color.rgb(218, 188, 72)
                c.drawRect(36f, 148f, 220f, 186f, p)
                p.color = Color.BLACK
                p.textSize = 36f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("M.E.G.", 128f, 178f, p)
            }

            TexId.NPC_ASYNC -> {
                c.drawColor(Color.rgb(220, 196, 56))
                p.color = Color.rgb(34, 38, 44)
                c.drawRect(42f, 64f, 214f, 126f, p)
                p.color = Color.BLACK
                p.textSize = 34f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                c.drawText("ASYNC", 128f, 186f, p)
            }

            TexId.ENTITY_CHASER -> {
                c.drawColor(Color.rgb(14, 8, 10))
                p.color = Color.rgb(255, 255, 255)
                c.drawCircle(92f, 96f, 14f, p)
                c.drawCircle(164f, 96f, 14f, p)
                p.color = Color.rgb(255, 34, 44)
                p.strokeWidth = 7f
                p.style = Paint.Style.STROKE
                c.drawArc(70f, 110f, 186f, 180f, 15f, 150f, false, p)
                p.style = Paint.Style.FILL
            }

            TexId.ENTITY_PARTYGOER -> {
                c.drawColor(Color.rgb(228, 188, 42))
                p.color = Color.rgb(138, 14, 24)
                c.drawCircle(90f, 92f, 14f, p)
                c.drawCircle(166f, 92f, 14f, p)
                p.strokeWidth = 10f
                p.style = Paint.Style.STROKE
                c.drawArc(64f, 108f, 192f, 192f, 15f, 150f, false, p)
                p.style = Paint.Style.FILL
            }

            TexId.GLITCH_VOID -> {
                c.drawColor(Color.rgb(8, 4, 12))
                for (y in 0 until size step 12) {
                    val wave = ((sin(y * 0.4) + 1.0) * 127).toInt()
                    p.color = if (y % 24 == 0) Color.rgb(255, 0, 110) else Color.rgb(0, wave, 220)
                    c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 4).toFloat(), p)
                }
                p.color = Color.WHITE
                p.textSize = 26f
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.MONOSPACE
                c.drawText("NO-CLIP // !", 128f, 134f, p)
            }
        }
        return bmp
    }

    private fun drawDoor(
        c: Canvas,
        p: Paint,
        doorColor: Int,
        accentColor: Int,
        mainText: String,
        subText: String
    ) {
        c.drawColor(Color.rgb(34, 32, 28))
        p.color = doorColor
        c.drawRect(18f, 14f, 238f, 252f, p)
        p.color = Color.argb(90, 0, 0, 0)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        c.drawRect(36f, 34f, 220f, 124f, p)
        c.drawRect(36f, 140f, 220f, 232f, p)
        p.style = Paint.Style.FILL
        p.color = accentColor
        c.drawCircle(206f, 138f, 9f, p)
        p.color = Color.argb(210, 12, 12, 14)
        c.drawRect(30f, 52f, 226f, 114f, p)
        p.color = accentColor
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = when {
            mainText.length <= 4 -> 42f
            mainText.length <= 7 -> 34f
            else -> 28f
        }
        c.drawText(mainText, 128f, 94f, p)
        p.textSize = 18f
        c.drawText(subText, 128f, 186f, p)
    }
}
