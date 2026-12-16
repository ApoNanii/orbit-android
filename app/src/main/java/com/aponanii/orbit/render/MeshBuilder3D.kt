package com.aponanii.orbit.render

import android.opengl.GLES30
import com.aponanii.orbit.engine.OrbitMath
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Générateur procédural de géométries 3D (zéro fichier .obj/.glb externe) :
 * sphères, tores, tétraèdres, octaèdres, icosaèdres, cônes, boîtes, nœuds toriques,
 * disques d'onde, grille polaire et wireframes.
 */
object MeshBuilder3D {

    fun createSphere(radius: Float, rings: Int, sectors: Int): Mesh3D {
        val verts = FloatArray((rings + 1) * (sectors + 1) * 6)
        val inds = ShortArray(rings * sectors * 6)
        var v = 0
        for (r in 0..rings) {
            val phi = OrbitMath.PI_F * r / rings
            val sinP = sin(phi)
            val cosP = cos(phi)
            for (s in 0..sectors) {
                val theta = OrbitMath.TAU_F * s / sectors
                val nx = sinP * cos(theta)
                val ny = cosP
                val nz = sinP * sin(theta)
                verts[v++] = nx * radius
                verts[v++] = ny * radius
                verts[v++] = nz * radius
                verts[v++] = nx
                verts[v++] = ny
                verts[v++] = nz
            }
        }
        var idx = 0
        val row = sectors + 1
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val a = (r * row + s).toShort()
                val b = ((r + 1) * row + s).toShort()
                val c = ((r + 1) * row + s + 1).toShort()
                val d = (r * row + s + 1).toShort()
                inds[idx++] = a; inds[idx++] = b; inds[idx++] = d
                inds[idx++] = b; inds[idx++] = c; inds[idx++] = d
            }
        }
        return Mesh3D(verts, inds)
    }

    /**
     * Tore couché dans le plan XZ (autour de l'axe Y).
     */
    fun createTorusXZ(majorR: Float, minorR: Float, majorSegs: Int, minorSegs: Int): Mesh3D {
        val verts = FloatArray((majorSegs + 1) * (minorSegs + 1) * 6)
        val inds = ShortArray(majorSegs * minorSegs * 6)
        var v = 0
        for (i in 0..majorSegs) {
            val u = OrbitMath.TAU_F * i / majorSegs
            val cu = cos(u)
            val su = sin(u)
            for (j in 0..minorSegs) {
                val w = OrbitMath.TAU_F * j / minorSegs
                val cw = cos(w)
                val sw = sin(w)
                val rad = majorR + minorR * cw
                verts[v++] = rad * cu
                verts[v++] = minorR * sw
                verts[v++] = rad * su
                verts[v++] = cw * cu
                verts[v++] = sw
                verts[v++] = cw * su
            }
        }
        var idx = 0
        val row = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * row + j).toShort()
                val b = ((i + 1) * row + j).toShort()
                val c = ((i + 1) * row + j + 1).toShort()
                val d = (i * row + j + 1).toShort()
                inds[idx++] = a; inds[idx++] = b; inds[idx++] = d
                inds[idx++] = b; inds[idx++] = c; inds[idx++] = d
            }
        }
        return Mesh3D(verts, inds)
    }

    fun createOctahedron(radius: Float): Mesh3D {
        val pts = arrayOf(
            floatArrayOf(0f, radius, 0f),
            floatArrayOf(radius, 0f, 0f),
            floatArrayOf(0f, 0f, radius),
            floatArrayOf(-radius, 0f, 0f),
            floatArrayOf(0f, 0f, -radius),
            floatArrayOf(0f, -radius, 0f)
        )
        val faces = arrayOf(
            intArrayOf(0, 2, 1), intArrayOf(0, 3, 2), intArrayOf(0, 4, 3), intArrayOf(0, 1, 4),
            intArrayOf(5, 1, 2), intArrayOf(5, 2, 3), intArrayOf(5, 3, 4), intArrayOf(5, 4, 1)
        )
        return buildFacetedMesh(pts, faces)
    }

    fun createTetrahedron(radius: Float): Mesh3D {
        val s = radius / sqrt(3f)
        val pts = arrayOf(
            floatArrayOf(s, s, s),
            floatArrayOf(-s, -s, s),
            floatArrayOf(-s, s, -s),
            floatArrayOf(s, -s, -s)
        )
        val faces = arrayOf(
            intArrayOf(0, 1, 2),
            intArrayOf(0, 3, 1),
            intArrayOf(0, 2, 3),
            intArrayOf(1, 3, 2)
        )
        return buildFacetedMesh(pts, faces)
    }

    fun createIcosahedron(radius: Float): Mesh3D {
        val t = (1f + sqrt(5f)) * 0.5f
        val norm = radius / sqrt(1f + t * t)
        val a = norm
        val b = t * norm
        val pts = arrayOf(
            floatArrayOf(-a, b, 0f), floatArrayOf(a, b, 0f), floatArrayOf(-a, -b, 0f), floatArrayOf(a, -b, 0f),
            floatArrayOf(0f, -a, b), floatArrayOf(0f, a, b), floatArrayOf(0f, -a, -b), floatArrayOf(0f, a, -b),
            floatArrayOf(b, 0f, -a), floatArrayOf(b, 0f, a), floatArrayOf(-b, 0f, -a), floatArrayOf(-b, 0f, a)
        )
        val faces = arrayOf(
            intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
            intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
            intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
            intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1)
        )
        return buildFacetedMesh(pts, faces)
    }

    fun createCone(radius: Float, height: Float, sides: Int): Mesh3D {
        val halfH = height * 0.5f
        val verts = ArrayList<Float>(sides * 36)
        val inds = ArrayList<Short>(sides * 6)
        var base = 0
        for (i in 0 until sides) {
            val a0 = OrbitMath.TAU_F * i / sides
            val a1 = OrbitMath.TAU_F * (i + 1) / sides
            val x0 = cos(a0) * radius
            val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius
            val z1 = sin(a1) * radius

            val p0 = floatArrayOf(0f, halfH, 0f)
            val p1 = floatArrayOf(x1, -halfH, z1)
            val p2 = floatArrayOf(x0, -halfH, z0)
            base = appendTriangle(verts, inds, p0, p1, p2, base)

            // Base inférieure
            val c = floatArrayOf(0f, -halfH, 0f)
            base = appendTriangle(verts, inds, c, p2, p1, base)
        }
        return Mesh3D(verts.toFloatArray(), inds.toShortArray())
    }

    fun createBox(w: Float, h: Float, d: Float): Mesh3D {
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = d * 0.5f
        val pts = arrayOf(
            floatArrayOf(-hx, -hy, hz), floatArrayOf(hx, -hy, hz),
            floatArrayOf(hx, hy, hz), floatArrayOf(-hx, hy, hz),
            floatArrayOf(-hx, -hy, -hz), floatArrayOf(hx, -hy, -hz),
            floatArrayOf(hx, hy, -hz), floatArrayOf(-hx, hy, -hz)
        )
        val faces = arrayOf(
            intArrayOf(0, 1, 2), intArrayOf(0, 2, 3), // front
            intArrayOf(5, 4, 7), intArrayOf(5, 7, 6), // back
            intArrayOf(4, 0, 3), intArrayOf(4, 3, 7), // left
            intArrayOf(1, 5, 6), intArrayOf(1, 6, 2), // right
            intArrayOf(3, 2, 6), intArrayOf(3, 6, 7), // top
            intArrayOf(4, 5, 1), intArrayOf(4, 1, 0)  // bottom
        )
        return buildFacetedMesh(pts, faces)
    }

    /**
     * Nœud torique (2,3) pour les météores magnétiques 3D.
     */
    fun createTorusKnot(radius: Float = 0.62f, tube: Float = 0.21f, tubularSegs: Int = 36, radialSegs: Int = 6): Mesh3D {
        val p = 2f
        val q = 3f
        val verts = FloatArray((tubularSegs + 1) * (radialSegs + 1) * 6)
        val inds = ShortArray(tubularSegs * radialSegs * 6)

        fun knotPos(u: Float, out: FloatArray) {
            val qu = q * u
            val pu = p * u
            val r = radius * (2f + cos(qu)) * 0.5f
            out[0] = r * cos(pu)
            out[1] = radius * sin(qu) * 0.5f
            out[2] = r * sin(pu)
        }

        val cPos = FloatArray(3)
        val nPos = FloatArray(3)
        var v = 0
        for (i in 0..tubularSegs) {
            val u = OrbitMath.TAU_F * i / tubularSegs
            knotPos(u, cPos)
            knotPos(u + 0.01f, nPos)
            var tx = nPos[0] - cPos[0]
            var ty = nPos[1] - cPos[1]
            var tz = nPos[2] - cPos[2]
            val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
            tx /= tLen; ty /= tLen; tz /= tLen

            // Repère orthogonal
            var nx = -tz
            var ny = 0f
            var nz = tx
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            if (nLen < 1e-4f) {
                nx = 1f; ny = 0f; nz = 0f
            } else {
                nx /= nLen; nz /= nLen
            }
            val bx = ty * nz - tz * ny
            val by = tz * nx - tx * nz
            val bz = tx * ny - ty * nx

            for (j in 0..radialSegs) {
                val w = OrbitMath.TAU_F * j / radialSegs
                val cw = cos(w)
                val sw = sin(w)
                val dx = nx * cw + bx * sw
                val dy = ny * cw + by * sw
                val dz = nz * cw + bz * sw
                verts[v++] = cPos[0] + dx * tube
                verts[v++] = cPos[1] + dy * tube
                verts[v++] = cPos[2] + dz * tube
                verts[v++] = dx
                verts[v++] = dy
                verts[v++] = dz
            }
        }

        var idx = 0
        val row = radialSegs + 1
        for (i in 0 until tubularSegs) {
            for (j in 0 until radialSegs) {
                val a = (i * row + j).toShort()
                val b = ((i + 1) * row + j).toShort()
                val c = ((i + 1) * row + j + 1).toShort()
                val d = (i * row + j + 1).toShort()
                inds[idx++] = a; inds[idx++] = b; inds[idx++] = d
                inds[idx++] = b; inds[idx++] = c; inds[idx++] = d
            }
        }
        return Mesh3D(verts, inds)
    }

    /**
     * Anneau plat dans le plan XZ pour le disque interne de l'onde de choc.
     */
    fun createFlatRingXZ(innerR: Float, outerR: Float, segs: Int): Mesh3D {
        val verts = FloatArray((segs + 1) * 2 * 6)
        val inds = ShortArray(segs * 6)
        var v = 0
        for (i in 0..segs) {
            val a = OrbitMath.TAU_F * i / segs
            val ca = cos(a)
            val sa = sin(a)
            verts[v++] = ca * innerR; verts[v++] = 0f; verts[v++] = sa * innerR
            verts[v++] = 0f; verts[v++] = 1f; verts[v++] = 0f
            verts[v++] = ca * outerR; verts[v++] = 0f; verts[v++] = sa * outerR
            verts[v++] = 0f; verts[v++] = 1f; verts[v++] = 0f
        }
        var idx = 0
        for (i in 0 until segs) {
            val a = (i * 2).toShort()
            val b = (a + 1).toShort()
            val c = (a + 2).toShort()
            val d = (a + 3).toShort()
            inds[idx++] = a; inds[idx++] = b; inds[idx++] = c
            inds[idx++] = b; inds[idx++] = d; inds[idx++] = c
        }
        return Mesh3D(verts, inds)
    }

    /**
     * Grille polaire subtile sous les 3 orbites (GL_LINES).
     */
    fun createPolarGridXZ(maxR: Float, radials: Int = 12, circles: Int = 3, segsPerCircle: Int = 64): Mesh3D {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        var idx = 0

        for (r in 0 until radials) {
            val a = OrbitMath.TAU_F * r / radials
            val x = cos(a) * maxR
            val z = sin(a) * maxR
            verts.add(0f); verts.add(0f); verts.add(0f); verts.add(0f); verts.add(1f); verts.add(0f)
            verts.add(x); verts.add(0f); verts.add(z); verts.add(0f); verts.add(1f); verts.add(0f)
            inds.add(idx++.toShort())
            inds.add(idx++.toShort())
        }

        for (c in 1..circles) {
            val rad = maxR * c / circles
            for (s in 0 until segsPerCircle) {
                val a0 = OrbitMath.TAU_F * s / segsPerCircle
                val a1 = OrbitMath.TAU_F * (s + 1) / segsPerCircle
                verts.add(cos(a0) * rad); verts.add(0f); verts.add(sin(a0) * rad)
                verts.add(0f); verts.add(1f); verts.add(0f)
                verts.add(cos(a1) * rad); verts.add(0f); verts.add(sin(a1) * rad)
                verts.add(0f); verts.add(1f); verts.add(0f)
                inds.add(idx++.toShort())
                inds.add(idx++.toShort())
            }
        }
        return Mesh3D(verts.toFloatArray(), inds.toShortArray(), GLES30.GL_LINES)
    }

    /**
     * Dérive les arêtes wireframe (GL_LINES) à partir d'un maillage triangulé (ex. cage du cœur, bulle bouclier).
     */
    fun toWireframe(source: Mesh3D): Mesh3D {
        val srcInd = source.indices
        val edgeCount = srcInd.size / 3
        val lineInds = ShortArray(edgeCount * 6)
        var out = 0
        var i = 0
        while (i + 2 < srcInd.size) {
            val a = srcInd[i]
            val b = srcInd[i + 1]
            val c = srcInd[i + 2]
            lineInds[out++] = a; lineInds[out++] = b
            lineInds[out++] = b; lineInds[out++] = c
            lineInds[out++] = c; lineInds[out++] = a
            i += 3
        }
        return Mesh3D(source.vertices.copyOf(), lineInds, GLES30.GL_LINES)
    }

    private fun buildFacetedMesh(pts: Array<FloatArray>, faces: Array<IntArray>): Mesh3D {
        val verts = ArrayList<Float>(faces.size * 18)
        val inds = ArrayList<Short>(faces.size * 3)
        var base = 0
        for (f in faces) {
            base = appendTriangle(verts, inds, pts[f[0]], pts[f[1]], pts[f[2]], base)
        }
        return Mesh3D(verts.toFloatArray(), inds.toShortArray())
    }

    private fun appendTriangle(
        verts: ArrayList<Float>,
        inds: ArrayList<Short>,
        p0: FloatArray,
        p1: FloatArray,
        p2: FloatArray,
        baseIndex: Int
    ): Int {
        val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
        val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len

        for (p in arrayOf(p0, p1, p2)) {
            verts.add(p[0]); verts.add(p[1]); verts.add(p[2])
            verts.add(nx); verts.add(ny); verts.add(nz)
        }
        inds.add(baseIndex.toShort())
        inds.add((baseIndex + 1).toShort())
        inds.add((baseIndex + 2).toShort())
        return baseIndex + 3
    }
}
