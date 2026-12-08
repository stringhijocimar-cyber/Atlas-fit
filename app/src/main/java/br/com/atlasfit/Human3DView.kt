package br.com.atlasfit

import android.content.Context
import android.opengl.GLES20 as GL
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Local, skinned triangle mesh. No images or 2D sprites in the 3D render. */
internal class Human3DView(context:Context, id:String, failed:()->Unit):GLSurfaceView(context) {
    private val engine=HumanRenderer(context,id) { post { failed() } }
    private var lastX=0f
    private var lastY=0f
    private val pinch=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean {
            val factor=detector.scaleFactor
            queueEvent { engine.distance=(engine.distance/factor).coerceIn(2.1f,6f) }
            return true
        }
    })
    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8,8,8,8,16,0)
        preserveEGLContextOnPause=true
        setRenderer(engine)
        renderMode=RENDERMODE_CONTINUOUSLY
        contentDescription="Modelo humano tridimensional. Arraste para girar."
    }
    fun play(value:Boolean)=queueEvent { engine.playing=value }
    fun slow(value:Boolean)=queueEvent { engine.slow=value }
    fun restart()=queueEvent { engine.time=0f }
    fun angle(value:Float)=queueEvent { engine.yaw=value;engine.pitch=8f }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        parent?.requestDisallowInterceptTouchEvent(e.actionMasked!=MotionEvent.ACTION_UP && e.actionMasked!=MotionEvent.ACTION_CANCEL)
        pinch.onTouchEvent(e)
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_UP->{lastX=e.x;lastY=e.y}
            MotionEvent.ACTION_MOVE->{
                val dx=e.x-lastX;val dy=e.y-lastY
                if(e.pointerCount==1 && !pinch.isInProgress)queueEvent { engine.yaw+=dx*.38f;engine.pitch=(engine.pitch+dy*.25f).coerceIn(-10f,55f) }
                lastX=e.x;lastY=e.y
            }
            MotionEvent.ACTION_UP->performClick()
        }
        return true
    }
    override fun performClick():Boolean { super.performClick();return true }
    companion object { fun supports(id:String)=id in setOf("pushdown","front_raise","squat") }
}

private data class V(val x:Float,val y:Float,val z:Float) {
    operator fun plus(o:V)=V(x+o.x,y+o.y,z+o.z)
    operator fun minus(o:V)=V(x-o.x,y-o.y,z-o.z)
    operator fun times(s:Float)=V(x*s,y*s,z*s)
    fun dot(o:V)=x*o.x+y*o.y+z*o.z
    fun cross(o:V)=V(y*o.z-z*o.y,z*o.x-x*o.z,x*o.y-y*o.x)
    fun len()=sqrt(dot(this))
    fun unit()=this*(1f/len().coerceAtLeast(.00001f))
}
private fun rad(a:Float)=a*PI.toFloat()/180f
private fun matrix()=FloatArray(16).apply { Matrix.setIdentityM(this,0) }
private fun transform(m:FloatArray,p:V)=V(m[0]*p.x+m[4]*p.y+m[8]*p.z+m[12],m[1]*p.x+m[5]*p.y+m[9]*p.z+m[13],m[2]*p.x+m[6]*p.y+m[10]*p.z+m[14])
private fun rotation(from:V,to:V):FloatArray {
    val a=from.unit();val b=to.unit();val dot=a.dot(b).coerceIn(-1f,1f)
    val r=matrix();var axis=a.cross(b)
    if(axis.len()<.0001f){if(dot>0f)return r;axis=a.cross(if(abs(a.x)<.8f)V(1f,0f,0f) else V(0f,1f,0f))}
    axis=axis.unit();Matrix.setRotateM(r,0,acos(dot)*180f/PI.toFloat(),axis.x,axis.y,axis.z);return r
}
private fun around(rest:V,target:V,rot:FloatArray):FloatArray {
    val out=rot.copyOf();val p=transform(rot,rest);out[12]=target.x-p.x;out[13]=target.y-p.y;out[14]=target.z-p.z;return out
}
private fun floats(data:FloatArray):FloatBuffer=ByteBuffer.allocateDirect(data.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data);position(0) }
private fun shorts(data:ShortArray):ShortBuffer=ByteBuffer.allocateDirect(data.size*2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(data);position(0) }

private class HumanRenderer(private val context:Context,private val exercise:String,private val failed:()->Unit):GLSurfaceView.Renderer {
    var yaw=36f;var pitch=8f;var distance=3.5f
    var playing=true;var slow=false;var time=0f
    private var last=0L
    private var valid=false
    private var width=1;private var height=1
    private var program=0
    private var vertex=0;private var normal=0;private var jointsAttr=0;private var weightsAttr=0
    private var bonesU=0;private var vpU=0;private var modelU=0;private var modeU=0;private var colorU=0;private var exerciseU=0
    private lateinit var mesh:FloatBuffer
    private lateinit var faces:ShortBuffer
    private lateinit var joints:List<V>
    private lateinit var wrists:List<V>
    private var faceCount=0
    private lateinit var cube:FloatBuffer
    private lateinit var tube:FloatBuffer
    private var cubeCount=0;private var tubeCount=0
    private val skinMatrices=FloatArray(12*16)
    private val projection=FloatArray(16);private val view=FloatArray(16);private val vp=FloatArray(16)
    private val neutral=matrix()
    private val metal=floatArrayOf(.29f,.35f,.39f)
    private val dark=floatArrayOf(.12f,.16f,.19f)
    private val floorColor=floatArrayOf(.08f,.12f,.14f)

    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        valid=false
        try {
            loadMesh()
            program=link(VERTEX,FRAGMENT)
            vertex=GL.glGetAttribLocation(program,"aPosition");normal=GL.glGetAttribLocation(program,"aNormal")
            jointsAttr=GL.glGetAttribLocation(program,"aJoints");weightsAttr=GL.glGetAttribLocation(program,"aWeights")
            bonesU=GL.glGetUniformLocation(program,"uBones[0]");vpU=GL.glGetUniformLocation(program,"uVP")
            modelU=GL.glGetUniformLocation(program,"uModel");modeU=GL.glGetUniformLocation(program,"uMode")
            colorU=GL.glGetUniformLocation(program,"uColor");exerciseU=GL.glGetUniformLocation(program,"uExercise")
            require(listOf(vertex,normal,jointsAttr,weightsAttr,bonesU,vpU,modelU,modeU,colorU,exerciseU).all { it>=0 })
            val c=makeCube();cube=floats(c);cubeCount=c.size/6
            val cy=makeTube();tube=floats(cy);tubeCount=cy.size/6
            GL.glEnable(GL.GL_DEPTH_TEST);GL.glDisable(GL.GL_CULL_FACE)
            GL.glClearColor(.035f,.057f,.075f,1f)
            valid=true;last=0
        }catch(_:Exception){failed()}
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){width=w.coerceAtLeast(1);height=h.coerceAtLeast(1);GL.glViewport(0,0,width,height)}
    override fun onDrawFrame(gl:GL10?){
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
        if(!valid)return
        val now=SystemClock.uptimeMillis()
        if(playing && last!=0L)time=(time+(now-last).coerceAtMost(80).toFloat()/(if(slow)7600f else 4300f))%1f
        last=now
        val t=(1f-cos(time*2f*PI.toFloat()))*.5f
        val aspect=width.toFloat()/height
        Matrix.perspectiveM(projection,0,38f,aspect,.1f,20f)
        val cx=0f;val cy=1.02f;val cz=if(exercise=="pushdown").24f else 0f
        val a=rad(yaw);val b=rad(pitch)
        Matrix.setLookAtM(view,0,cx+distance*sin(a)*cos(b),cy+distance*sin(b),cz+distance*cos(a)*cos(b),cx,cy,cz,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        GL.glUseProgram(program);GL.glUniformMatrix4fv(vpU,1,false,vp,0)
        val pose=pose(t)
        pose.first.forEachIndexed { i,m->m.copyInto(skinMatrices,i*16) }
        GL.glUniformMatrix4fv(bonesU,12,false,skinMatrices,0)
        GL.glUniform1i(exerciseU,when(exercise){"pushdown"->1;"front_raise"->2;else->3})
        GL.glUniform1i(modeU,0);GL.glUniformMatrix4fv(modelU,1,false,neutral,0)
        GL.glUniform3f(colorU,.65f,.69f,.72f)
        attr(mesh,vertex,3,14,0);attr(mesh,normal,3,14,3);attr(mesh,jointsAttr,4,14,6);attr(mesh,weightsAttr,4,14,10)
        faces.position(0);GL.glDrawElements(GL.GL_TRIANGLES,faceCount*3,GL.GL_UNSIGNED_SHORT,faces)
        GL.glDisableVertexAttribArray(jointsAttr);GL.glDisableVertexAttribArray(weightsAttr)
        GL.glVertexAttrib4f(jointsAttr,0f,0f,0f,0f);GL.glVertexAttrib4f(weightsAttr,1f,0f,0f,0f)
        GL.glUniform1i(modeU,1)
        box(V(0f,-.045f,.1f),V(2.1f,.06f,2f),floorColor)
        val left=pose.second[0];val right=pose.second[1]
        when(exercise){
            "pushdown"->{
                val top=V(0f,2.02f,.72f)
                for(s in listOf(-1f,1f)){
                    box(V(s*.35f,.99f,.75f),V(.065f,2.0f,.07f),metal)
                    box(V(s*.35f,.045f,.62f),V(.12f,.09f,.65f),dark)
                }
                box(V(0f,2.03f,.75f),V(.77f,.10f,.1f),metal)
                box(V(0f,.32f+t*.12f,.78f),V(.36f,.44f,.16f),dark)
                rod(top,(left+right)*.5f,.008f,metal)
                rod(left+V(.08f,0f,0f),right-V(.08f,0f,0f),.023f,metal)
            }
            "front_raise"->{
                for(hand in listOf(left,right)){
                    rod(hand-V(.11f,0f,0f),hand+V(.11f,0f,0f),.019f,metal)
                    for(s in listOf(-1f,1f)){
                        val center=hand+V(s*.09f,0f,0f)
                        rod(center-V(.035f,0f,0f),center+V(.035f,0f,0f),.058f,dark)
                    }
                }
            }
            "squat"->{
                val shoulder=transform(pose.first[1],V(0f,joints[2].y+.015f,joints[2].z-.09f))
                val a=shoulder-V(.72f,0f,0f);val b=shoulder+V(.72f,0f,0f)
                rod(a,b,.017f,metal)
                for(s in listOf(-1f,1f)){
                    val c=shoulder+V(s*.56f,0f,0f)
                    rod(c-V(.04f,0f,0f),c+V(.04f,0f,0f),.20f,dark)
                    box(V(s*.78f,1.0f,-.35f),V(.055f,2.0f,.06f),metal)
                    box(V(s*.78f,.04f,-.13f),V(.08f,.08f,.85f),metal)
                }
                box(V(0f,2f,-.35f),V(1.62f,.06f,.06f),metal)
            }
        }
    }
    /** Joint transforms use rest pivots and normalized direction vectors, preserving segment length. */
    private fun pose(t:Float):Pair<List<FloatArray>,List<V>>{
        val m=MutableList(12){matrix()};val hands=mutableListOf<V>()
        val squat=exercise=="squat"
        val bend=if(squat)t else 0f
        val rootDelta=if(squat){
            val hip=joints[6];val knee=joints[7];val ankle=joints[8]
            val shin=(ankle-knee).len();val thigh=(knee-hip).len()
            val kneeY=ankle.y+shin*cos(rad(25f*bend));val kneeZ=ankle.z+shin*sin(rad(25f*bend))
            val hipY=kneeY+thigh*cos(rad(76f*bend));val hipZ=kneeZ-thigh*sin(rad(76f*bend))
            V(0f,(hipY-hip.y)*bend,(hipZ-hip.z)*bend)
        }else V(0f,0f,0f)
        m[0]=matrix().apply { Matrix.translateM(this,0,rootDelta.x,rootDelta.y,rootDelta.z) }
        val torsoRotation=matrix().apply { Matrix.rotateM(this,0,if(squat)28f*bend else 0f,1f,0f,0f) }
        m[1]=around(joints[1],joints[1]+rootDelta,torsoRotation)
        for(side in 0..1){
            val sign=if(side==0)1f else -1f
            val u=2+2*side;val l=u+1
            val shoulder=transform(m[1],joints[u]);val upperRest=joints[l]-joints[u];val lowerRest=wrists[side]-joints[l]
            val upperDir=when(exercise){
                "front_raise"->V(sign*.08f,-cos(rad(87f*t)),sin(rad(87f*t)))
                "squat"->V(sign*.78f,-.38f,-.25f)
                else->V(sign*.035f,-1f,.035f)
            }.unit()
            val elbow=shoulder+upperDir*upperRest.len()
            m[u]=around(joints[u],shoulder,rotation(upperRest,upperDir))
            val lowerDir=when(exercise){
                "front_raise"->V(sign*.03f,-cos(rad(82f*t+5f)),sin(rad(82f*t+5f)))
                "squat"->V(sign*.05f,.75f,-.62f)
                else->V(0f,-sin(rad(84f*t)),cos(rad(84f*t)))
            }.unit()
            m[l]=around(joints[l],elbow,rotation(lowerRest,lowerDir))
            hands.add(elbow+lowerDir*lowerRest.len())
            if(squat){
                val thigh=6+3*side;val shin=thigh+1;val foot=thigh+2
                val a=joints[foot];val oldShin=joints[foot]-joints[shin];val oldThigh=joints[shin]-joints[thigh]
                val knee=a+V(-sign*.05f,cos(rad(25f*bend)),sin(rad(25f*bend))).unit()*oldShin.len()
                val hip=knee+V(-sign*.1f,cos(rad(76f*bend)),-sin(rad(76f*bend))).unit()*oldThigh.len()
                m[thigh]=around(joints[thigh],hip,rotation(oldThigh,knee-hip))
                m[shin]=around(joints[shin],knee,rotation(oldShin,a-knee))
                m[foot]=matrix()
            }
        }
        return m to hands
    }

    private fun loadMesh(){
        context.assets.open("anatomy/human.mesh").bufferedReader().use { r->
            val header=r.readLine().split(" ");require(header[0]=="ATLASMESH1")
            val count=header[1].toInt();faceCount=header[2].toInt();require(count in 1..65535 && faceCount in 1..100000)
            fun readV():V { val p=r.readLine().split(" ").map(String::toFloat);return V(p[0],p[1],p[2]) }
            joints=List(12){readV()};wrists=List(2){readV()}
            val vertices=FloatArray(count*14)
            for(i in 0 until count){val row=r.readLine().split(" ");require(row.size==14);for(j in 0..13)vertices[i*14+j]=row[j].toFloat()}
            val indices=ShortArray(faceCount*3)
            for(i in 0 until faceCount){val row=r.readLine().split(" ");for(j in 0..2)indices[i*3+j]=row[j].toInt().also { require(it in 0 until count) }.toShort()}
            mesh=floats(vertices);faces=shorts(indices)
        }
    }
    private fun attr(data:FloatBuffer,loc:Int,size:Int,stride:Int,offset:Int){
        data.position(offset);GL.glEnableVertexAttribArray(loc);GL.glVertexAttribPointer(loc,size,GL.GL_FLOAT,false,stride*4,data)
    }
    private fun drawObject(data:FloatBuffer,count:Int,model:FloatArray,color:FloatArray){
        GL.glUniformMatrix4fv(modelU,1,false,model,0);GL.glUniform3fv(colorU,1,color,0)
        attr(data,vertex,3,6,0);attr(data,normal,3,6,3);GL.glDrawArrays(GL.GL_TRIANGLES,0,count)
    }
    private fun box(center:V,size:V,color:FloatArray){
        val m=matrix();Matrix.translateM(m,0,center.x,center.y,center.z);Matrix.scaleM(m,0,size.x,size.y,size.z);drawObject(cube,cubeCount,m,color)
    }
    private fun rod(a:V,b:V,r:Float,color:FloatArray){
        val d=b-a;val m=rotation(V(0f,1f,0f),d)
        val c=(a+b)*.5f;m[12]=c.x;m[13]=c.y;m[14]=c.z
        Matrix.scaleM(m,0,r,d.len(),r);drawObject(tube,tubeCount,m,color)
    }
    private fun makeCube():FloatArray{
        val out=ArrayList<Float>();val axes=listOf(V(1f,0f,0f),V(-1f,0f,0f),V(0f,1f,0f),V(0f,-1f,0f),V(0f,0f,1f),V(0f,0f,-1f))
        for(n in axes){
            val u=if(abs(n.y)>.5f)V(1f,0f,0f) else V(0f,1f,0f)
            val v=n.cross(u);val c=n*.5f
            val q=listOf(c-u*.5f-v*.5f,c+u*.5f-v*.5f,c+u*.5f+v*.5f,c-u*.5f+v*.5f)
            for(i in listOf(0,1,2,0,2,3)){val p=q[i];out.addAll(listOf(p.x,p.y,p.z,n.x,n.y,n.z))}
        }
        return out.toFloatArray()
    }
    private fun makeTube():FloatArray{
        val out=ArrayList<Float>()
        fun emit(p:V,n:V){out.addAll(listOf(p.x,p.y,p.z,n.x,n.y,n.z))}
        for(i in 0 until 24){
            val a=rad(i*15f);val b=rad((i+1)*15f)
            val n=V(cos(a),0f,sin(a));val q=V(cos(b),0f,sin(b))
            val p0=n+V(0f,-.5f,0f);val p1=q+V(0f,-.5f,0f);val p2=q+V(0f,.5f,0f);val p3=n+V(0f,.5f,0f)
            emit(p0,n);emit(p1,q);emit(p2,q);emit(p0,n);emit(p2,q);emit(p3,n)
            for(s in listOf(-1f,1f)){val norm=V(0f,s,0f);emit(norm*.5f,norm);emit(n+norm*.5f,norm);emit(q+norm*.5f,norm)}
        }
        return out.toFloatArray()
    }
    private fun link(v:String,f:String):Int{
        fun shader(type:Int,src:String):Int{
            val id=GL.glCreateShader(type);GL.glShaderSource(id,src);GL.glCompileShader(id)
            val ok=IntArray(1);GL.glGetShaderiv(id,GL.GL_COMPILE_STATUS,ok,0);require(ok[0]==GL.GL_TRUE){GL.glGetShaderInfoLog(id)};return id
        }
        val vert=shader(GL.GL_VERTEX_SHADER,v);val frag=shader(GL.GL_FRAGMENT_SHADER,f);val p=GL.glCreateProgram()
        GL.glAttachShader(p,vert);GL.glAttachShader(p,frag);GL.glLinkProgram(p)
        val ok=IntArray(1);GL.glGetProgramiv(p,GL.GL_LINK_STATUS,ok,0);require(ok[0]==GL.GL_TRUE){GL.glGetProgramInfoLog(p)}
        GL.glDeleteShader(vert);GL.glDeleteShader(frag);return p
    }
    companion object {
        private val VERTEX="""
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec4 aJoints;
            attribute vec4 aWeights;
            uniform mat4 uBones[12];
            uniform mat4 uVP;
            uniform mat4 uModel;
            uniform int uMode;
            uniform int uExercise;
            uniform vec3 uColor;
            varying vec3 vNormal;
            varying vec3 vColor;
            void main(){
                vec4 p=vec4(aPosition,1.0);
                if(uMode==0){
                    mat4 s=aWeights.x*uBones[int(aJoints.x)]+aWeights.y*uBones[int(aJoints.y)]+aWeights.z*uBones[int(aJoints.z)]+aWeights.w*uBones[int(aJoints.w)];
                    p=s*p;
                    vNormal=normalize((s*vec4(aNormal,0.0)).xyz);
                    vec3 base=vec3(0.66,0.70,0.73);
                    float x=abs(aPosition.x),y=aPosition.y,z=aPosition.z;
                    float arms=step(0.20,x)*step(1.04,y)*step(y,1.48);
                    float h=0.0;
                    if(uExercise==1)h=arms*step(z,0.085)*step(x,0.36)*step(1.19,y)*step(y,1.39);
                    if(uExercise==2)h=step(0.155,x)*step(x,0.29)*step(1.33,y)*step(y,1.49)*step(0.0,z);
                    if(uExercise==3)h=step(0.07,x)*step(x,0.27)*step(0.48,y)*step(y,0.88)*step(0.015,z);
                    base=mix(base,vec3(0.49,0.87,0.23),h);
                    float shorts=step(0.74,y)*step(y,0.99)*step(x,0.27);
                    float shoes=step(y,0.085);
                    vColor=mix(base,vec3(0.075,0.10,0.12),max(shorts,shoes));
                }else{
                    p=uModel*p;vNormal=normalize((uModel*vec4(aNormal,0.0)).xyz);vColor=uColor;
                }
                gl_Position=uVP*p;
            }
        """.trimIndent()
        private val FRAGMENT="""
            precision mediump float;
            varying vec3 vNormal;
            varying vec3 vColor;
            void main(){
                vec3 n=normalize(vNormal);
                float key=max(0.0,dot(n,normalize(vec3(0.6,0.9,0.7))));
                float fill=max(0.0,dot(n,normalize(vec3(-0.8,0.25,-0.3))));
                float light=0.44+0.62*key+0.23*fill;
                gl_FragColor=vec4(vColor*light,1.0);
            }
        """.trimIndent()
    }
}
