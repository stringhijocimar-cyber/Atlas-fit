package br.com.atlasfit

import kotlin.math.sqrt

/** Rigid transforms encoded as real + dual quaternions (x,y,z,w). */
internal object RigidSkinning {
    fun encode(matrix: FloatArray, real: FloatArray, dual: FloatArray, offset: Int) {
        // OpenGL column-major rotation. Branch on the largest diagonal for stability.
        val m00=matrix[0];val m11=matrix[5];val m22=matrix[10]
        val trace=m00+m11+m22
        val x:Float;val y:Float;val z:Float;val w:Float
        if(trace>0f){
            val s=2f*sqrt(trace+1f)
            w=.25f*s;x=(matrix[6]-matrix[9])/s;y=(matrix[8]-matrix[2])/s;z=(matrix[1]-matrix[4])/s
        }else if(m00>m11 && m00>m22){
            val s=2f*sqrt(1f+m00-m11-m22)
            w=(matrix[6]-matrix[9])/s;x=.25f*s;y=(matrix[4]+matrix[1])/s;z=(matrix[8]+matrix[2])/s
        }else if(m11>m22){
            val s=2f*sqrt(1f+m11-m00-m22)
            w=(matrix[8]-matrix[2])/s;x=(matrix[4]+matrix[1])/s;y=.25f*s;z=(matrix[9]+matrix[6])/s
        }else{
            val s=2f*sqrt(1f+m22-m00-m11)
            w=(matrix[1]-matrix[4])/s;x=(matrix[8]+matrix[2])/s;y=(matrix[9]+matrix[6])/s;z=.25f*s
        }
        val norm=sqrt(x*x+y*y+z*z+w*w).coerceAtLeast(.000001f)
        val qx=x/norm;val qy=y/norm;val qz=z/norm;val qw=w/norm
        real[offset]=qx;real[offset+1]=qy;real[offset+2]=qz;real[offset+3]=qw
        val tx=matrix[12];val ty=matrix[13];val tz=matrix[14]
        dual[offset]=.5f*(tx*qw+ty*qz-tz*qy)
        dual[offset+1]=.5f*(ty*qw+tz*qx-tx*qz)
        dual[offset+2]=.5f*(tz*qw+tx*qy-ty*qx)
        dual[offset+3]=-.5f*(tx*qx+ty*qy+tz*qz)
    }
}
