package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MeshTangentsTest {
    private fun vertex(v:FloatArray,i:Int,x:Float,y:Float,u:Float,w:Float){
        val o=i*20;v[o]=x;v[o+1]=y;v[o+5]=1f;v[o+14]=u;v[o+15]=w
    }
    @Test fun triangleUsesUvAlignedTangents() {
        val v=FloatArray(60);vertex(v,0,0f,0f,0f,0f);vertex(v,1,1f,0f,1f,0f);vertex(v,2,0f,1f,0f,1f)
        MeshTangents.fill(v,shortArrayOf(0,1,2))
        for(i in 0..2){val o=i*20;assertEquals(1f,v[o+16],.0001f);assertEquals(0f,v[o+17],.0001f);assertEquals(0f,v[o+18],.0001f);assertEquals(1f,v[o+19],.0001f)}
    }
    @Test fun degenerateUvHasFiniteOrthogonalFallback(){
        val v=FloatArray(60);vertex(v,0,0f,0f,0f,0f);vertex(v,1,1f,0f,0f,0f);vertex(v,2,0f,1f,0f,0f)
        MeshTangents.fill(v,shortArrayOf(0,1,2))
        for(i in 0..2){val o=i*20;assertTrue(v.slice(o+16..o+19).all{it.isFinite()});assertEquals(0f,v[o+18],.0001f)}
    }
}
