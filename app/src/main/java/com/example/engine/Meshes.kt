package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

class GpuMesh(
    vertices: FloatArray,
    indices: ShortArray
) {
    private val vboId: Int
    private val iboId: Int
    private val vaoId: Int
    val indexCount: Int = indices.size

    init {
        val vaos = IntArray(1)
        val buffers = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, buffers, 0)
        vaoId = vaos[0]
        vboId = buffers[0]
        iboId = buffers[1]

        val vb: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(vertices); position(0) }

        val ib: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply { put(indices); position(0) }

        GLES30.glBindVertexArray(vaoId)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, ib, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4 // pos(3) + norm(3) + uv(2)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)

        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)

        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
        GLES30.glDeleteBuffers(2, intArrayOf(vboId, iboId), 0)
    }
}

class MeshLibrary {
    lateinit var unitBox: GpuMesh
    lateinit var moaiMesh: GpuMesh
    lateinit var gurneyMesh: GpuMesh
    lateinit var wheelchairMesh: GpuMesh

    fun init() {
        unitBox = createBoxMesh()
        moaiMesh = createMoaiMesh()
        gurneyMesh = createGurneyMesh()
        wheelchairMesh = createWheelchairMesh()
    }

    fun release() {
        unitBox.release()
        moaiMesh.release()
        gurneyMesh.release()
        wheelchairMesh.release()
    }

    private class MeshBuilder {
        private val verts = ArrayList<Float>()
        private val inds = ArrayList<Short>()

        fun addBox(
            cx: Float, cy: Float, cz: Float,
            sx: Float, sy: Float, sz: Float,
            uScale: Float = 1f, vScale: Float = 1f
        ) {
            val hx = sx * 0.5f
            val hy = sy * 0.5f
            val hz = sz * 0.5f

            // Front (+Z)
            addQuad(
                cx - hx, cy - hy, cz + hz,
                cx + hx, cy - hy, cz + hz,
                cx + hx, cy + hy, cz + hz,
                cx - hx, cy + hy, cz + hz,
                0f, 0f, 1f, uScale, vScale
            )
            // Back (-Z)
            addQuad(
                cx + hx, cy - hy, cz - hz,
                cx - hx, cy - hy, cz - hz,
                cx - hx, cy + hy, cz - hz,
                cx + hx, cy + hy, cz - hz,
                0f, 0f, -1f, uScale, vScale
            )
            // Right (+X)
            addQuad(
                cx + hx, cy - hy, cz + hz,
                cx + hx, cy - hy, cz - hz,
                cx + hx, cy + hy, cz - hz,
                cx + hx, cy + hy, cz + hz,
                1f, 0f, 0f, uScale, vScale
            )
            // Left (-X)
            addQuad(
                cx - hx, cy - hy, cz - hz,
                cx - hx, cy - hy, cz + hz,
                cx - hx, cy + hy, cz + hz,
                cx - hx, cy + hy, cz - hz,
                -1f, 0f, 0f, uScale, vScale
            )
            // Top (+Y)
            addQuad(
                cx - hx, cy + hy, cz + hz,
                cx + hx, cy + hy, cz + hz,
                cx + hx, cy + hy, cz - hz,
                cx - hx, cy + hy, cz - hz,
                0f, 1f, 0f, uScale, vScale
            )
            // Bottom (-Y)
            addQuad(
                cx - hx, cy - hy, cz - hz,
                cx + hx, cy - hy, cz - hz,
                cx + hx, cy - hy, cz + hz,
                cx - hx, cy - hy, cz + hz,
                0f, -1f, 0f, uScale, vScale
            )
        }

        private fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            uMax: Float, vMax: Float
        ) {
            val base = (verts.size / 8).toShort()
            verts.addAll(listOf(x0, y0, z0, nx, ny, nz, 0f, vMax))
            verts.addAll(listOf(x1, y1, z1, nx, ny, nz, uMax, vMax))
            verts.addAll(listOf(x2, y2, z2, nx, ny, nz, uMax, 0f))
            verts.addAll(listOf(x3, y3, z3, nx, ny, nz, 0f, 0f))

            inds.add(base)
            inds.add((base + 1).toShort())
            inds.add((base + 2).toShort())
            inds.add(base)
            inds.add((base + 2).toShort())
            inds.add((base + 3).toShort())
        }

        fun build(): GpuMesh = GpuMesh(verts.toFloatArray(), inds.toShortArray())
    }

    private fun createBoxMesh(): GpuMesh = MeshBuilder().apply {
        addBox(0f, 0f, 0f, 1f, 1f, 1f)
    }.build()

    // Sculpted 3D Moai Statue (head + brow + tall nose + chin + ears + pedestal torso)
    private fun createMoaiMesh(): GpuMesh = MeshBuilder().apply {
        // Base torso
        addBox(0f, 0.35f, 0f, 0.85f, 0.70f, 0.58f)
        // Neck & Head main block
        addBox(0f, 1.18f, 0.02f, 0.66f, 1.04f, 0.60f)
        // Heavy brow ridge
        addBox(0f, 1.56f, 0.30f, 0.68f, 0.18f, 0.18f)
        // Prominent carved Moai nose
        addBox(0f, 1.24f, 0.37f, 0.20f, 0.48f, 0.22f)
        // Chin / Jawline
        addBox(0f, 0.80f, 0.20f, 0.58f, 0.20f, 0.32f)
        // Stern carved lips
        addBox(0f, 0.94f, 0.33f, 0.38f, 0.07f, 0.10f)
        // Ears (Left & Right)
        addBox(-0.37f, 1.18f, 0f, 0.10f, 0.52f, 0.22f)
        addBox(0.37f, 1.18f, 0f, 0.10f, 0.52f, 0.22f)
    }.build()

    // 3D Hospital Gurney (camilla de hospital)
    private fun createGurneyMesh(): GpuMesh = MeshBuilder().apply {
        // Mattress
        addBox(0f, 0.82f, 0f, 0.92f, 0.16f, 1.96f)
        // Pillow
        addBox(0f, 0.94f, -0.72f, 0.66f, 0.10f, 0.36f)
        // Lower metal frame
        addBox(0f, 0.46f, 0f, 0.80f, 0.08f, 1.76f)
        // Side rails
        addBox(-0.48f, 0.98f, 0f, 0.05f, 0.22f, 1.35f)
        addBox(0.48f, 0.98f, 0f, 0.05f, 0.22f, 1.35f)
        // 4 Legs + Wheels
        val lx = 0.36f
        val lz = 0.78f
        addBox(-lx, 0.40f, -lz, 0.08f, 0.76f, 0.08f)
        addBox(lx, 0.40f, -lz, 0.08f, 0.76f, 0.08f)
        addBox(-lx, 0.40f, lz, 0.08f, 0.76f, 0.08f)
        addBox(lx, 0.40f, lz, 0.08f, 0.76f, 0.08f)
    }.build()

    // 3D Wheelchair (silla de ruedas)
    private fun createWheelchairMesh(): GpuMesh = MeshBuilder().apply {
        // Seat cushion
        addBox(0f, 0.52f, 0.04f, 0.62f, 0.08f, 0.56f)
        // Backrest
        addBox(0f, 0.86f, -0.22f, 0.60f, 0.62f, 0.08f)
        // Push handles
        addBox(-0.28f, 1.16f, -0.34f, 0.06f, 0.06f, 0.22f)
        addBox(0.28f, 1.16f, -0.34f, 0.06f, 0.06f, 0.22f)
        // Armrests
        addBox(-0.32f, 0.72f, 0.04f, 0.07f, 0.07f, 0.52f)
        addBox(0.32f, 0.72f, 0.04f, 0.07f, 0.07f, 0.52f)
        // Footrests
        addBox(0f, 0.20f, 0.36f, 0.52f, 0.05f, 0.20f)
        // Two large rear wheels (left & right)
        addBox(-0.39f, 0.36f, -0.08f, 0.07f, 0.72f, 0.72f)
        addBox(0.39f, 0.36f, -0.08f, 0.07f, 0.72f, 0.72f)
        // Front caster forks
        addBox(-0.28f, 0.24f, 0.26f, 0.06f, 0.44f, 0.14f)
        addBox(0.28f, 0.24f, 0.26f, 0.06f, 0.44f, 0.14f)
    }.build()
}
