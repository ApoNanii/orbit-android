package com.aponanii.orbit.render

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

/**
 * Maillage 3D indexé (position vec3 + normale vec3) résidant en VRAM (VBO + IBO).
 */
class Mesh3D(
    val vertices: FloatArray,
    val indices: ShortArray,
    val drawMode: Int = GLES30.GL_TRIANGLES
) {
    private var vboId: Int = 0
    private var iboId: Int = 0
    val indexCount: Int = indices.size

    fun uploadToGpu() {
        val ids = IntArray(2)
        GLES30.glGenBuffers(2, ids, 0)
        vboId = ids[0]
        iboId = ids[1]

        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(vertices)
                position(0)
            }

        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(indices)
                position(0)
            }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun draw(aPosLoc: Int, aNormLoc: Int) {
        if (vboId == 0 || iboId == 0) return
        val stride = 6 * 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glVertexAttribPointer(aPosLoc, 3, GLES30.GL_FLOAT, false, stride, 0)
        if (aNormLoc >= 0) {
            GLES30.glVertexAttribPointer(aNormLoc, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES30.glDrawElements(drawMode, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    fun release() {
        if (vboId != 0 || iboId != 0) {
            val ids = intArrayOf(vboId, iboId)
            GLES30.glDeleteBuffers(2, ids, 0)
            vboId = 0
            iboId = 0
        }
    }
}
