package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class RigidSkinningTest {
    @Test fun encodesRotationAndTranslationAsUnitDualQuaternion() {
        val angle=PI.toFloat()/3f
        val c=cos(angle);val s=sin(angle)
        val m=floatArrayOf(c,s,0f,0f,-s,c,0f,0f,0f,0f,1f,0f,.2f,-.3f,.4f,1f)
        val real=FloatArray(4);val dual=FloatArray(4)
        RigidSkinning.encode(m,real,dual,0)
        assertEquals(1f,real.sumOf { (it*it).toDouble() }.toFloat(),.0001f)
        assertEquals(sin(angle/2f),real[2],.0001f)
        assertEquals(cos(angle/2f),real[3],.0001f)
        assertEquals(0f,real.indices.sumOf { (real[it]*dual[it]).toDouble() }.toFloat(),.0001f)
        val x=2f*(-dual[3]*real[0]+dual[0]*real[3]-dual[1]*real[2]+dual[2]*real[1])
        val y=2f*(-dual[3]*real[1]+dual[1]*real[3]-dual[2]*real[0]+dual[0]*real[2])
        val z=2f*(-dual[3]*real[2]+dual[2]*real[3]-dual[0]*real[1]+dual[1]*real[0])
        assertEquals(.2f,x,.0001f);assertEquals(-.3f,y,.0001f);assertEquals(.4f,z,.0001f)
    }
    @Test fun stableForHalfTurn() {
        val m=floatArrayOf(1f,0f,0f,0f,0f,-1f,0f,0f,0f,0f,-1f,0f,0f,0f,0f,1f)
        val real=FloatArray(4);val dual=FloatArray(4)
        RigidSkinning.encode(m,real,dual,0)
        assertEquals(1f,abs(real[0]),.0001f)
        assertEquals(0f,real[3],.0001f)
        assertTrue(dual.all { it==0f })
    }
}
