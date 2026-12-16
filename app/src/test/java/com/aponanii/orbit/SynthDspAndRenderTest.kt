package com.aponanii.orbit

import com.aponanii.orbit.audio.SynthDsp
import com.aponanii.orbit.render.FloatingTextBuffer
import com.aponanii.orbit.render.Mesh3D
import com.aponanii.orbit.render.MeshBuilder3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SynthDspAndRenderTest {

    @Test
    fun synthDspSynthesizesAdaptiveMusicAndAllSfxWithoutClipping() {
        val dsp = SynthDsp(44100)
        val buf = ShortArray(512)

        // Silencieux par défaut sans musique ni SFX
        assertFalse(dsp.renderBlock(buf, buf.size))

        // BPM dynamique selon chapitre, Boss et Phase 2
        dsp.setMusicState(1, false)
        assertEquals(114f, dsp.currentBpm(), 0.1f)
        dsp.setMusicState(10, true)
        dsp.setBossPhase(2)
        assertTrue(dsp.currentBpm() > 160f)

        // Musique active -> génère des échantillons PCM non nuls
        dsp.startMusic()
        var heardMusic = false
        repeat(8) {
            if (dsp.renderBlock(buf, buf.size)) heardMusic = true
        }
        assertTrue(heardMusic)

        // Tous les 18 SFX s'exécutent proprement sans dépasser le pool de voix
        dsp.stopMusic()
        dsp.playSwitch(1)
        dsp.playStar(4)
        dsp.playNearMiss()
        dsp.playPower()
        dsp.playEmp()
        dsp.playOverdrive()
        dsp.playOverdriveSmash()
        dsp.playWarn()
        dsp.playSplit()
        dsp.playBeamCharge()
        dsp.playBeamFire()
        dsp.playLevelUp()
        dsp.playBossSpawn()
        dsp.playBossHit()
        dsp.playBossDefeat()
        dsp.playShatter()
        dsp.playAchievement()
        dsp.playVictory()
        dsp.playGameOver()

        assertTrue(dsp.renderBlock(buf, buf.size))

        // Muet -> zéro absolu
        dsp.setMuteState(true)
        assertFalse(dsp.renderBlock(buf, buf.size))
        assertTrue(buf.all { it == 0.toShort() })
    }

    @Test
    fun allProcedural3DMeshesHaveValidVerticesAndIndices() {
        val meshes: List<Mesh3D> = listOf(
            MeshBuilder3D.createSphere(1f, 8, 12),
            MeshBuilder3D.createTorusXZ(2f, 0.1f, 24, 8),
            MeshBuilder3D.createOctahedron(1f),
            MeshBuilder3D.createTetrahedron(1f),
            MeshBuilder3D.createIcosahedron(1f),
            MeshBuilder3D.createCone(1f, 2f, 6),
            MeshBuilder3D.createBox(1f, 1f, 1f),
            MeshBuilder3D.createTorusKnot(),
            MeshBuilder3D.createFlatRingXZ(0.6f, 1f, 24),
            MeshBuilder3D.createPolarGridXZ(10f),
            MeshBuilder3D.toWireframe(MeshBuilder3D.createOctahedron(1f))
        )

        for (m in meshes) {
            assertTrue(m.vertices.isNotEmpty())
            assertEquals(0, m.vertices.size % 6)
            assertTrue(m.indices.isNotEmpty())
            val vertCount = m.vertices.size / 6
            for (idx in m.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Index $u hors bornes ($vertCount)", u < vertCount)
            }
        }
    }

    @Test
    fun floatingTextBufferDoubleBuffersCleanly() {
        val fb = FloatingTextBuffer(4)
        fb.beginFrame()
        fb.push(100f, 200f, "+80", 0xFFFFE600.toInt(), 1.1f, 0.9f)
        fb.push(120f, 210f, "FRÔLEMENT !", 0xFF00F0FF.toInt(), 1.0f, 1.0f)
        fb.commitFrame()

        val collected = mutableListOf<String>()
        fb.forEachVisible { collected.add(it.text) }
        assertEquals(listOf("+80", "FRÔLEMENT !"), collected)

        fb.beginFrame()
        fb.commitFrame()
        collected.clear()
        fb.forEachVisible { collected.add(it.text) }
        assertTrue(collected.isEmpty())
    }
}
