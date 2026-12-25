package br.com.atlasfit

import kotlin.math.*

/** UV-derived orthonormal tangent frames for the skinned surface. */
internal object MeshTangents {
    fun fill(v: FloatArray, faces: ShortArray, stride: Int = 20) {
        require(stride>=20 && v.size%stride==0 && faces.size%3==0)
        val count=v.size/stride
        val tan=FloatArray(count*3);val bitan=FloatArray(count*3)
        for(i in faces.indices step 3){
            val a=faces[i].toInt() and 65535;val b=faces[i+1].toInt() and 65535;val c=faces[i+2].toInt() and 65535
            require(a<count && b<count && c<count)
            val ia=a*stride;val ib=b*stride;val ic=c*stride
            val u1=v[ib+14]-v[ia+14];val w1=v[ib+15]-v[ia+15]
            val u2=v[ic+14]-v[ia+14];val w2=v[ic+15]-v[ia+15]
            val det=u1*w2-u2*w1
            if(abs(det)<1e-9f)continue
            val r=1f/det
            for(j in 0..2){
                val p=v[ib+j]-v[ia+j];val q=v[ic+j]-v[ia+j]
                val t=(p*w2-q*w1)*r;val bt=(q*u1-p*u2)*r
                tan[a*3+j]+=t;tan[b*3+j]+=t;tan[c*3+j]+=t
                bitan[a*3+j]+=bt;bitan[b*3+j]+=bt;bitan[c*3+j]+=bt
            }
        }
        for(i in 0 until count){
            val o=i*stride;val p=i*3
            val nx=v[o+3];val ny=v[o+4];val nz=v[o+5]
            val d=nx*tan[p]+ny*tan[p+1]+nz*tan[p+2]
            var x=tan[p]-d*nx;var y=tan[p+1]-d*ny;var z=tan[p+2]-d*nz
            var length=sqrt(x*x+y*y+z*z)
            if(length<1e-6f || !length.isFinite()){
                if(abs(nx)<.85f){x=1f-nx*nx;y=-nx*ny;z=-nx*nz}
                else{x=-ny*nx;y=1f-ny*ny;z=-ny*nz}
                length=sqrt(x*x+y*y+z*z).coerceAtLeast(1e-6f)
            }
            x/=length;y/=length;z/=length
            val bx=ny*z-nz*y;val by=nz*x-nx*z;val bz=nx*y-ny*x
            v[o+16]=x;v[o+17]=y;v[o+18]=z
            v[o+19]=if(bx*bitan[p]+by*bitan[p+1]+bz*bitan[p+2]<0f)-1f else 1f
        }
    }
}
