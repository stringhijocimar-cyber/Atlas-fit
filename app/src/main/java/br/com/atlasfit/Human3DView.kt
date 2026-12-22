package br.com.atlasfit

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLUtils
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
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
    fun preserveVolume(value:Boolean)=queueEvent { engine.volumeSkinning=value }
    fun restart()=queueEvent { engine.time=0f }
    fun seek(end:Boolean)=seekPhase(if(end)3 else 0)
    fun seekPhase(phase:Int)=queueEvent {
        engine.playing=false
        val p=phase.coerceIn(0,3)
        engine.time=if(engine.isGait())p*.25f else acos((1f-2f*p/3f).coerceIn(-1f,1f))/(2f*PI.toFloat())
    }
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
    companion object { fun supports(id:String)=MotionCatalog.supports(id) }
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
/** Two-link IK: joint on the circle formed by the two segment lengths. */
private fun bendJoint(start:V,end:V,first:Float,second:Float,bias:V):V {
    val delta=end-start
    val raw=delta.len()
    val axis=if(raw>.00001f)delta.unit() else V(0f,-1f,0f)
    val d=raw.coerceIn(abs(first-second)+.0001f,first+second-.0001f)
    val along=(first*first-second*second+d*d)/(2*d)
    val side=sqrt((first*first-along*along).coerceAtLeast(0f))
    var perpendicular=bias-axis*axis.dot(bias)
    if(perpendicular.len()<.00001f)perpendicular=axis.cross(if(abs(axis.y)<.8f)V(0f,1f,0f) else V(1f,0f,0f))
    return start+axis*along+perpendicular.unit()*side
}
private fun mix(a:V,b:V,t:Float)=a+(b-a)*t
private fun direction(m:FloatArray,v:V)=transform(m,v)-transform(m,V(0f,0f,0f))
private fun floats(data:FloatArray):FloatBuffer=ByteBuffer.allocateDirect(data.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data);position(0) }
private fun shorts(data:ShortArray):ShortBuffer=ByteBuffer.allocateDirect(data.size*2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(data);position(0) }

private class HumanRenderer(private val context:Context,private val exercise:String,private val failed:()->Unit):GLSurfaceView.Renderer {
    var yaw=when { exercise=="treadmill"->78f; exercise=="pec_deck"->10f; exercise in MotionCatalog.floorIds->65f; else->36f };var pitch=if(exercise in MotionCatalog.floorIds)25f else 8f;var distance=when(exercise){"treadmill","pec_deck"->3.9f;else->3.5f}
    var playing=true;var slow=false;var time=0f;var volumeSkinning=true
    private val naturalGait=exercise in setOf("treadmill","home_walk","home_march")
    private var last=0L
    private var valid=false
    private var width=1;private var height=1
    private var program=0
    private var vertex=0;private var normal=0;private var jointsAttr=0;private var weightsAttr=0;private var uvAttr=0;private var tangentAttr=0;private var materialAttr=0
    private var bonesU=0;private var vpU=0;private var modelU=0;private var modeU=0;private var colorU=0;private var exerciseU=0;private var eyeU=0;private var skinStyleU=0;private var realU=0;private var dualU=0
    private lateinit var mesh:FloatBuffer
    private var textured=false
    private var skinTex=0;private var bumpTex=0;private var specTex=0
    private var skinSampler=0;private var bumpSampler=0;private var specSampler=0;private var texturedU=0
    private lateinit var faces:ShortBuffer
    private lateinit var joints:List<V>
    private lateinit var wrists:List<V>
    private lateinit var soles:List<List<TreadmillMotion.Sole>>
    private var faceCount=0
    private lateinit var cube:FloatBuffer
    private lateinit var tube:FloatBuffer
    private var cubeCount=0;private var tubeCount=0
    private val skinMatrices=FloatArray(12*16)
    private val realQuaternions=FloatArray(12*4);private val dualQuaternions=FloatArray(12*4)
    private val projection=FloatArray(16);private val view=FloatArray(16);private val vp=FloatArray(16)
    private val neutral=matrix()
    private val metal=floatArrayOf(.29f,.35f,.39f)
    private val dark=floatArrayOf(.12f,.16f,.19f)
    private val floorColor=floatArrayOf(.08f,.12f,.14f)

    fun isGait()=exercise=="treadmill" || exercise=="bike" || exercise in setOf("home_march","home_walk","home_rope","home_jack")
    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        valid=false
        try {
            loadMesh()
            if(textured) loadAthleteTextures()
            program=link(VERTEX,FRAGMENT)
            vertex=GL.glGetAttribLocation(program,"aPosition");normal=GL.glGetAttribLocation(program,"aNormal")
            jointsAttr=GL.glGetAttribLocation(program,"aJoints");weightsAttr=GL.glGetAttribLocation(program,"aWeights")
            uvAttr=GL.glGetAttribLocation(program,"aUV");tangentAttr=GL.glGetAttribLocation(program,"aTangent");materialAttr=GL.glGetAttribLocation(program,"aMaterial")
            skinSampler=GL.glGetUniformLocation(program,"uSkin");bumpSampler=GL.glGetUniformLocation(program,"uBump");specSampler=GL.glGetUniformLocation(program,"uSpec");texturedU=GL.glGetUniformLocation(program,"uTextured")
            bonesU=GL.glGetUniformLocation(program,"uBones[0]");vpU=GL.glGetUniformLocation(program,"uVP")
            modelU=GL.glGetUniformLocation(program,"uModel");modeU=GL.glGetUniformLocation(program,"uMode")
            colorU=GL.glGetUniformLocation(program,"uColor");exerciseU=GL.glGetUniformLocation(program,"uExercise")
            eyeU=GL.glGetUniformLocation(program,"uEye")
            skinStyleU=GL.glGetUniformLocation(program,"uSkinStyle");realU=GL.glGetUniformLocation(program,"uReal[0]");dualU=GL.glGetUniformLocation(program,"uDual[0]")
            require(listOf(vertex,normal,jointsAttr,weightsAttr,bonesU,vpU,modelU,modeU,colorU,exerciseU,eyeU,skinStyleU,realU,dualU,uvAttr,tangentAttr,materialAttr,skinSampler,bumpSampler,specSampler,texturedU).all { it>=0 })
            val c=makeCube();cube=floats(c);cubeCount=c.size/6
            val cy=makeTube();tube=floats(cy);tubeCount=cy.size/6
            GL.glEnable(GL.GL_DEPTH_TEST);GL.glDisable(GL.GL_CULL_FACE)
            GL.glClearColor(.025f,.035f,.050f,1f)
            valid=true;last=0
        }catch(_:Exception){failed()}
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){width=w.coerceAtLeast(1);height=h.coerceAtLeast(1);GL.glViewport(0,0,width,height)}
    override fun onDrawFrame(gl:GL10?){
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
        if(!valid)return
        val now=SystemClock.uptimeMillis()
        val period=if(naturalGait)TreadmillMotion.strideMs*(if(slow)2f else 1f) else if(slow)7600f else 4300f
        if(playing && last!=0L)time=(time+(now-last).coerceAtMost(80).toFloat()/period)%1f
        last=now
        val t=(1f-cos(time*2f*PI.toFloat()))*.5f
        val aspect=width.toFloat()/height
        Matrix.perspectiveM(projection,0,38f,aspect,.1f,20f)
        val cx=0f;val cy=when(exercise){
            in MotionCatalog.floorIds->.40f
            "home_dbbench","home_bandrow"->.70f
            "home_pullup"->1.25f
            "bench","incline","lying_curl"->.78f
            "leg_extension","leg_press","seated_curl","adductor","calf","bike"->.80f
            "pec_deck"->1.0f
            "chest_press","shoulder_press","row_triangle","row_wide","row_machine","reverse_fly","hammer","preacher"->.90f
            else->1.02f
        };val cz=when(exercise){"pushdown"->.24f;"bench","incline"->-.22f;"overhead_triceps"->-.20f;"leg_press","row_triangle","row_wide"->.35f;"lying_curl"->.0f;else->0f}
        val a=rad(yaw);val b=rad(pitch)
        val eye=V(cx+distance*sin(a)*cos(b),cy+distance*sin(b),cz+distance*cos(a)*cos(b))
        Matrix.setLookAtM(view,0,eye.x,eye.y,eye.z,cx,cy,cz,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        GL.glUseProgram(program);GL.glUniformMatrix4fv(vpU,1,false,vp,0)
        GL.glUniform3f(eyeU,eye.x,eye.y,eye.z)
        GL.glUniform1i(texturedU,if(textured)1 else 0)
        bindTexture(skinTex,0,skinSampler);bindTexture(bumpTex,1,bumpSampler);bindTexture(specTex,2,specSampler)
        val pose=pose(t)
        pose.first.forEachIndexed { i,m->
            m.copyInto(skinMatrices,i*16)
            RigidSkinning.encode(m,realQuaternions,dualQuaternions,i*4)
        }
        GL.glUniform1i(skinStyleU,if(volumeSkinning)1 else 0)
        GL.glUniform4fv(realU,12,realQuaternions,0);GL.glUniform4fv(dualU,12,dualQuaternions,0)
        GL.glUniformMatrix4fv(bonesU,12,false,skinMatrices,0)
        GL.glUniform1i(exerciseU,if(naturalGait)18 else MotionCatalog.muscle(exercise))
        GL.glUniform1i(modeU,0);GL.glUniformMatrix4fv(modelU,1,false,neutral,0)
        GL.glUniform3f(colorU,.65f,.69f,.72f)
        attr(mesh,vertex,3,21,0);attr(mesh,normal,3,21,3);attr(mesh,jointsAttr,4,21,6);attr(mesh,weightsAttr,4,21,10)
        attr(mesh,uvAttr,2,21,14);attr(mesh,tangentAttr,4,21,16);attr(mesh,materialAttr,1,21,20)
        faces.position(0);GL.glDrawElements(GL.GL_TRIANGLES,faceCount*3,GL.GL_UNSIGNED_SHORT,faces)
        GL.glDisableVertexAttribArray(jointsAttr);GL.glDisableVertexAttribArray(weightsAttr)
        GL.glDisableVertexAttribArray(uvAttr);GL.glDisableVertexAttribArray(tangentAttr);GL.glDisableVertexAttribArray(materialAttr);GL.glVertexAttrib1f(materialAttr,0f)
        GL.glVertexAttrib2f(uvAttr,0f,0f);GL.glVertexAttrib4f(tangentAttr,1f,0f,0f,1f)
        GL.glVertexAttrib4f(jointsAttr,0f,0f,0f,0f);GL.glVertexAttrib4f(weightsAttr,1f,0f,0f,0f)
        GL.glUniform1i(modeU,1)
        box(V(0f,-.045f,.1f),V(2.1f,.06f,if(exercise.startsWith("home_"))2.8f else 2f),floorColor)
        val left=pose.second[0];val right=pose.second[1]
        when(exercise){
            in MotionCatalog.homeIds->homeEquipment(pose.first,left,right)
            "leg_extension","seated_curl","adductor","calf","leg_press","lying_curl"->legEquipment(pose.first,t)
            "pulldown","row_triangle","row_wide","row_machine","reverse_fly","preacher"->upperEquipment(pose.first,left,right)
            "shrug","hammer"->{
                if(exercise=="hammer")seat(pose.first[0],pose.first[1])
                dumbbell(left);dumbbell(right)
            }
            "bike"->bikeEquipment(pose.first,left,right)
            "pec_deck"->pecDeckEquipment(left,right,t)
            "chest_press","shoulder_press"->{
                seat(pose.first[0],pose.first[1])
                val shoulderY=transform(pose.first[1],joints[2]).y
                for(sign in listOf(-1f,1f)){
                    val hand=if(sign>0)left else right
                    val pivot=when(exercise){
                        "shoulder_press"->V(sign*.46f,shoulderY+.48f,-.15f)
                        else->V(sign*.46f,shoulderY-.11f,-.18f)
                    }
                    box(V(sign*.53f,.83f,-.25f),V(.055f,1.65f,.07f),metal)
                    box(V(sign*.53f,.04f,.05f),V(.10f,.08f,.80f),metal)
                    rod(pivot,hand,.022f,metal)
                    rod(hand+V(0f,-.055f,0f),hand+V(0f,.055f,0f),.027f,dark)
                    jointCap(pivot,.045f)
                }
                box(V(0f,.42f,-.37f),V(.30f,.69f,.15f),metal)
            }
            "bench","incline"->{
                seat(pose.first[0],pose.first[1])
                val bar=(left+right)*.5f
                rod(V(-.72f,bar.y,bar.z),V(.72f,bar.y,bar.z),.014f,metal)
                for(sign in listOf(-1f,1f)){
                    val center=V(sign*.58f,bar.y,bar.z)
                    rod(center-V(.045f,0f,0f),center+V(.045f,0f,0f),.17f,dark)
                    box(V(sign*.56f,.67f,-.66f),V(.065f,1.34f,.065f),metal)
                    box(V(sign*.56f,.04f,-.38f),V(.10f,.08f,.90f),metal)
                }
            }
            "overhead_triceps"->{
                val top=V(0f,2.05f,-.65f)
                for(sign in listOf(-1f,1f)){
                    box(V(sign*.33f,1f,-.68f),V(.065f,2f,.065f),metal)
                    box(V(sign*.33f,.04f,-.54f),V(.10f,.08f,.56f),metal)
                }
                box(V(0f,2.03f,-.68f),V(.74f,.10f,.10f),metal)
                rod(top,(left+right)*.5f,.008f,metal)
                rod(left,right,.021f,metal)
            }
            "treadmill"->treadmillEquipment()
            "pushdown"->{
                val top=V(0f,2.02f,.72f)
                for(s in listOf(-1f,1f)){
                    box(V(s*.35f,.99f,.75f),V(.065f,2.0f,.07f),metal)
                    box(V(s*.35f,.045f,.62f),V(.12f,.09f,.65f),dark)
                }
                box(V(0f,2.03f,.75f),V(.77f,.10f,.1f),metal)
                box(V(0f,.32f+t*.12f,.78f),V(.36f,.44f,.16f),dark)
                rod(top,(left+right)*.5f,.008f,metal)
                rod(left+V(.07f,0f,0f),right-V(.07f,0f,0f),.023f,metal)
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
    /** All body transforms operate on the same rest mesh. Segment lengths are
     * fixed; hands and feet are solved with two-link IK, not image interpolation. */
    private fun pose(t:Float):Pair<List<FloatArray>,List<V>>{
        if(exercise in MotionCatalog.homeIds)return homePose(t)
        val m=MutableList(12){matrix()};val hands=mutableListOf<V>()
        val squat=exercise=="squat"
        val walking=exercise=="treadmill"
        val bench=exercise=="bench" || exercise=="incline"
        val prone=exercise=="lying_curl"
        val legMachine=exercise in setOf("leg_extension","leg_press","seated_curl","adductor","calf")
        val cycling=exercise=="bike"
        val seated=bench || legMachine || cycling || exercise in setOf("pec_deck","chest_press","shoulder_press","pulldown","row_triangle","row_wide","row_machine","reverse_fly","hammer","preacher")
        val pelvis=(joints[6]+joints[9])*.5f
        val thighLength=(joints[7]-joints[6]).len()
        val shinLength=(joints[8]-joints[7]).len()
        val rootTarget=when {
            squat->{
                // Rotate the rest shin and thigh vectors in opposite directions;
                // the same hip translation is applied to the trunk and both legs.
                val shin=matrix().apply { Matrix.rotateM(this,0,25f*t,1f,0f,0f) }
                val thigh=matrix().apply { Matrix.rotateM(this,0,-65f*t,1f,0f,0f) }
                val a=joints[8]
                val knee=a+direction(shin,joints[7]-a)
                val hip=knee+direction(thigh,joints[6]-joints[7])
                pelvis+(hip-joints[6])
            }
            prone->V(pelvis.x,.63f,0f)
            seated->V(pelvis.x,when(exercise){"bike"->.92f;"leg_press"->.48f;"bench","incline"->.61f;else->.56f},pelvis.z)
            walking->pelvis+V(TreadmillMotion.sway(time),TreadmillMotion.pelvisY(time),0f)
            else->pelvis
        }
        val torsoAngle=when {
            exercise=="bench"->-90f
            exercise=="incline"->-60f
            prone->90f
            exercise=="leg_press"->-24f
            exercise=="hammer"->-25f
            cycling->15f
            squat->26f*t
            exercise=="overhead_triceps"->9f
            walking->3f
            else->0f
        }
        val torsoRotation=matrix().apply{
            if(walking)Matrix.rotateM(this,0,TreadmillMotion.torsoTwist(time),0f,1f,0f)
            Matrix.rotateM(this,0,torsoAngle,1f,0f,0f)
        }
        val pelvisRotation=if(walking)matrix().apply{
            Matrix.rotateM(this,0,TreadmillMotion.pelvisTwist(time),0f,1f,0f)
        }else if(prone)torsoRotation else matrix()
        m[0]=around(pelvis,rootTarget,pelvisRotation)
        m[1]=around(pelvis,rootTarget,torsoRotation)
        for(side in 0..1){
            val sign=if(side==0)1f else -1f
            val u=2+2*side;val l=u+1
            val shoulder=transform(m[1],joints[u])+if(exercise=="shrug")V(0f,.045f*t,0f) else V(0f,0f,0f)
            val upperRest=joints[l]-joints[u];val lowerRest=wrists[side]-joints[l]
            val ul=upperRest.len();val ll=lowerRest.len()
            var elbow:V
            var wrist:V
            fun local(v:V)=direction(torsoRotation,v)
            when(exercise){
                "pulldown"->{
                    val offset=mix(V(sign*.34f,.35f,.09f),V(sign*.34f,-.12f,.12f),t)
                    wrist=shoulder+offset.unit()*offset.len().coerceAtMost(ul+ll-.003f)
                    elbow=bendJoint(shoulder,wrist,ul,ll,V(sign,-.65f,-.12f))
                }
                "row_triangle","row_wide","row_machine"->{
                    val spread=when(exercise){"row_wide"->.24f;"row_machine"->.12f;else->-.10f}
                    val offset=mix(V(sign*spread,-.20f,.43f),V(sign*spread,-.26f,.08f),t)
                    wrist=shoulder+offset.unit()*offset.len().coerceAtMost(ul+ll-.003f)
                    elbow=bendJoint(shoulder,wrist,ul,ll,V(sign*.65f,-.4f,-1f))
                }
                "reverse_fly"->{
                    val a=rad(82f*(1-t)+8f)
                    val upper=V(sign*cos(a),-.10f,sin(a)).unit()
                    val lower=V(sign*cos(a),-.05f,sin(a+.07f)).unit()
                    elbow=shoulder+upper*ul;wrist=elbow+lower*ll
                }
                "shrug"->{
                    elbow=shoulder+V(sign*.13f,-1f,0f).unit()*ul
                    wrist=elbow+V(sign*.02f,-1f,.03f).unit()*ll
                }
                "hammer","preacher"->{
                    val upper=if(exercise=="preacher")V(sign*.07f,-.62f,.78f) else local(V(sign*.06f,-1f,0f))
                    elbow=shoulder+upper.unit()*ul
                    val a=rad(if(exercise=="preacher")40f+110f*t else 8f+126f*t)
                    wrist=elbow+V(sign*.025f,-cos(a),sin(a)).unit()*ll
                }
                "leg_extension","leg_press","seated_curl","adductor","calf","lying_curl","bike"->{
                    val offset=when(exercise){
                        "lying_curl"->V(sign*.13f,-.20f,.28f)
                        "bike"->V(sign*.06f,-.24f,.39f)
                        "leg_press"->V(sign*.14f,-.32f,.09f)
                        else->V(sign*.10f,-.38f,.12f)
                    }
                    wrist=shoulder+offset.unit()*offset.len().coerceAtMost(ul+ll-.003f)
                    elbow=bendJoint(shoulder,wrist,ul,ll,V(sign,-.3f,-.5f))
                }
                "pec_deck"->{
                    val angle=rad(10f+71f*t)
                    val upper=V(sign*cos(angle),-.08f,sin(angle)).unit()
                    val lower=V(sign*cos(angle+.08f),.05f,sin(angle+.08f)).unit()
                    elbow=shoulder+local(upper)*ul;wrist=elbow+local(lower)*ll
                }
                "chest_press","bench","incline","shoulder_press"->{
                    val offset=when(exercise){
                        "shoulder_press"->mix(V(sign*.125f,.085f,.08f),V(sign*.075f,.455f,.075f),t)
                        "chest_press"->mix(V(sign*.16f,-.13f,.18f),V(sign*.09f,-.10f,.455f),t)
                        else->mix(V(sign*.17f,-.12f,.16f),V(sign*.17f,-.035f,.447f),t)
                    }
                    val target=local(offset)
                    wrist=shoulder+target.unit()*target.len().coerceAtMost(ul+ll-.002f)
                    elbow=bendJoint(shoulder,wrist,ul,ll,local(V(sign,if(exercise=="shoulder_press")-.55f else -.30f,0f)))
                }
                "overhead_triceps"->{
                    elbow=shoulder+local(V(sign*.13f,.92f,.27f).unit())*ul
                    val angle=rad(145f-133f*t)
                    wrist=elbow+local(V(0f,cos(angle),-sin(angle)).unit())*ll
                }
                "front_raise"->{
                    val a=rad(84f*t)
                    elbow=shoulder+V(sign*.06f,-cos(a),sin(a)).unit()*ul
                    wrist=elbow+V(sign*.035f,-cos(a+rad(5f)),sin(a+rad(5f))).unit()*ll
                }
                "squat"->{
                    val upper=local(V(sign*.85f,-.38f,-.20f).unit())
                    elbow=shoulder+upper*ul
                    val wanted=transform(m[1],V(sign*.43f,joints[2].y+.035f,joints[2].z-.075f))
                    wrist=elbow+(wanted-elbow).unit()*ll
                }
                "treadmill"->{
                    // Arm counter-swing, with bent elbows following the upper arm.
                    val a=rad(TreadmillMotion.armDegrees(time,side))
                    val forearm=a+rad(TreadmillMotion.elbowDegrees(time,side))
                    elbow=shoulder+local(V(sign*.07f,-cos(a),sin(a)).unit())*ul
                    wrist=elbow+local(V(-sign*.045f,-cos(forearm),sin(forearm)).unit())*ll
                }
                else->{
                    elbow=shoulder+V(sign*.035f,-1f,.035f).unit()*ul
                    wrist=elbow+V(0f,-sin(rad(84f*t)),cos(rad(84f*t))).unit()*ll
                }
            }
            m[u]=around(joints[u],shoulder,rotation(upperRest,elbow-shoulder))
            m[l]=around(joints[l],elbow,rotation(lowerRest,wrist-elbow))
            // Grip center slightly beyond the wrist, for handles attached to the hand.
            hands.add(wrist+(wrist-elbow).unit()*.045f)
            if(squat || seated || walking || prone){
                val thigh=6+3*side;val shin=thigh+1;val foot=thigh+2
                val restAnkle=joints[foot]
                val restThigh=joints[shin]-joints[thigh];val restShin=restAnkle-joints[shin]
                val hip=transform(m[0],joints[thigh])
                val tl=restThigh.len();val sl=restShin.len()
                // Isolated machine movements use a fixed thigh and a rotating
                // shin. Adduction rotates both segments together.
                if(exercise in setOf("leg_extension","seated_curl","lying_curl","adductor","calf")){
                    val thighDir=when(exercise){
                        "lying_curl"->V(0f,0f,-1f)
                        "adductor"->V(sign*sin(rad(35f*(1-t))),0f,cos(rad(35f*(1-t))))
                        else->V(0f,0f,1f)
                    }.unit()
                    val knee=hip+thighDir*tl
                    val a=when(exercise){
                        "leg_extension"->rad(88f*t)
                        "seated_curl"->rad(25f-58f*t)
                        "lying_curl"->rad(100f*t)
                        else->0f
                    }
                    val shinDir=when(exercise){
                        "lying_curl"->V(0f,sin(a),-cos(a))
                        "leg_extension","seated_curl"->V(0f,-cos(a),sin(a))
                        "adductor"->V(sign*.07f*sin(rad(35f*(1-t))),-1f,.02f)
                        else->V(0f,-1f,.04f)
                    }.unit()
                    val ankle=knee+shinDir*sl
                    m[thigh]=around(joints[thigh],hip,rotation(restThigh,knee-hip))
                    m[shin]=around(joints[shin],knee,rotation(restShin,ankle-knee))
                    val footRot=when(exercise){
                        "lying_curl"->matrix().apply { Matrix.rotateM(this,0,90f-100f*t,1f,0f,0f) }
                        "leg_extension","seated_curl"->matrix().apply { Matrix.rotateM(this,0,-a*180f/PI.toFloat(),1f,0f,0f) }
                        "calf"->matrix().apply { Matrix.rotateM(this,0,24f*t,1f,0f,0f) }
                        else->matrix()
                    }
                    if(exercise=="calf"){
                        // Move the heel around a fixed forefoot contact point,
                        // re-solving the knee instead of stretching the shin.
                        val toe=V(0f,-.045f,.11f)
                        val raised=ankle+toe-direction(footRot,toe)
                        val corrected=bendJoint(hip,raised,tl,sl,V(0f,0f,1f))
                        m[thigh]=around(joints[thigh],hip,rotation(restThigh,corrected-hip))
                        m[shin]=around(joints[shin],corrected,rotation(restShin,raised-corrected))
                        m[foot]=around(restAnkle,raised,footRot)
                    }else m[foot]=around(restAnkle,ankle,footRot)
                    continue
                }
                val ankle=when {
                    exercise=="leg_press"->V(sign*.18f,.55f,.43f+.36f*t)
                    cycling->bikePedal(side) + V(0f,.045f,-.075f)
                    seated->V(sign*.20f,restAnkle.y,.40f)
                    walking->{
                        val step=TreadmillMotion.foot(time,side)
                        V(sign*.135f,TreadmillMotion.ankleY(step,soles[side]),restAnkle.z+step.z)
                    }
                    else->restAnkle
                }
                // Clamp to reachable ankle; avoid discontinuities from unreachable poses.
                val d=ankle-hip
                val reached=hip+d.unit()*d.len().coerceIn(abs(thighLength-shinLength)+.001f,restThigh.len()+restShin.len()-.0005f)
                val knee=bendJoint(hip,reached,restThigh.len(),restShin.len(),V(0f,0f,1f))
                m[thigh]=around(joints[thigh],hip,rotation(restThigh,knee-hip))
                m[shin]=around(joints[shin],knee,rotation(restShin,reached-knee))
                val footRot=matrix().apply { if(walking)Matrix.rotateM(this,0,TreadmillMotion.foot(time,side).pitch,1f,0f,0f) else if(exercise=="leg_press")Matrix.rotateM(this,0,-80f,1f,0f,0f) }
                m[foot]=around(restAnkle,reached,footRot)
            }
        }
        return m to hands
    }

    /** Home motions use explicit joint targets, with fixed-length IK for each
     * limb. World-space anchors keep hand and foot contacts stable where possible. */
    private fun homePose(t:Float):Pair<List<FloatArray>,List<V>>{
        val id=exercise
        val m=MutableList(12){matrix()};val hands=mutableListOf<V>()
        val pelvis=(joints[6]+joints[9])*.5f
        val cycle=time*2f*PI.toFloat()
        val squat=id in setOf("home_squat","home_goblet","home_kbsquat")
        val gait=id in setOf("home_walk","home_march")
        val push=id=="home_pushup";val plank=id=="home_plank"
        val prone=id in setOf("home_y","home_w")
        val supine=id in setOf("home_bridge","home_deadbug","home_floorpress","home_dbbench")
        val hinge=id in setOf("home_hinge","home_rdl","home_dbrow")
        val jump=id in setOf("home_jack","home_rope")
        val seated=id=="home_bandrow"
        val root=when {
            push->V(0f,.23f+.20f*t,-.09f)
            plank->V(0f,.30f,-.10f)
            prone->V(0f,.16f,0f)
            id=="home_bridge"->V(0f,.14f+.24f*t,0f)
            id=="home_dbbench"->V(0f,.58f,0f)
            supine->V(0f,.16f,0f)
            squat->pelvis+V(0f,-.32f*t,-.19f*t)
            id=="home_lunge"->pelvis+V(0f,-.12f-.22f*t,0f)
            hinge->pelvis+V(0f,-.055f*t,-.17f*t)
            id=="home_wall"->pelvis+V(0f,-.025f,.06f*(1-t))
            id=="home_calf"->pelvis+V(0f,.075f*t,.015f*t)
            gait->pelvis+V(TreadmillMotion.sway(time),TreadmillMotion.pelvisY(time)-TreadmillMotion.deckY,0f)
            jump->pelvis+V(0f,-.035f+.065f*abs(sin(cycle)),0f)
            seated->V(0f,.13f,-.28f)
            id=="home_pullup"->pelvis+V(0f,.16f+.28f*t,0f)
            else->pelvis
        }
        val angle=when {
            push->83f-9f*t
            plank->80f
            prone->90f
            id=="home_bridge"->-90f-26f*t
            supine->-90f
            squat->25f*t
            id=="home_lunge"->10f*t
            hinge->if(id=="home_dbrow")54f else 64f*t
            id=="home_wall"->13f-8f*t
            gait->3f
            else->0f
        }
        val r=matrix().apply {
            if(gait)Matrix.rotateM(this,0,TreadmillMotion.torsoTwist(time),0f,1f,0f)
            Matrix.rotateM(this,0,angle,1f,0f,0f)
        }
        val rootR=if(gait)matrix().apply{Matrix.rotateM(this,0,TreadmillMotion.pelvisTwist(time),0f,1f,0f)} else if(push||plank||prone||supine)r else matrix()
        m[0]=around(pelvis,root,rootR);m[1]=around(pelvis,root,r)
        fun solve(start:V,wanted:V,l1:Float,l2:Float,bias:V):Pair<V,V>{
            val d=wanted-start
            val axis=if(d.len()>.00001f)d.unit() else V(0f,-1f,0f)
            val reached=start+axis*d.len().coerceIn(abs(l1-l2)+.002f,l1+l2-.002f)
            return bendJoint(start,reached,l1,l2,bias) to reached
        }
        for(side in 0..1){
            val sign=if(side==0)1f else -1f
            val phase=cycle+side*PI.toFloat()
            val u=2+side*2;val l=u+1
            val shoulder=transform(m[1],joints[u])
            val ur=joints[l]-joints[u];val lr=wrists[side]-joints[l]
            val ul=ur.len();val ll=lr.len()
            val alternating=(1f+cos(phase))/2f
            var bias=V(sign,-.35f,-.2f)
            var elbow:V?=null
            var wrist:V?=null
            val target=when(id){
                "home_pushup"->V(sign*.24f,.063f,.40f)
                "home_plank"->{
                    elbow=V(sign*.18f,.065f,.37f)
                    wrist=elbow!!+V(0f,0f,ll)
                    elbow!! // direct elbow constraint is handled below
                }
                "home_wall"->V(sign*.24f,1.27f,.43f)
                "home_squat"->shoulder+V(sign*.10f,-.06f,.42f)
                "home_goblet","home_kbsquat"->transform(m[1],pelvis+V(sign*.075f,.30f,.24f))
                "home_lunge"->shoulder+V(sign*.10f,-.40f,.04f)
                "home_bridge"->shoulder+V(sign*.18f,-.015f,.40f)
                "home_hinge"->transform(m[1],pelvis+V(sign*.17f,.02f,.12f))
                "home_deadbug"->{
                    val a=rad(90f*alternating)
                    shoulder+V(sign*.055f,cos(a),-sin(a)).unit()*(ul+ll-.012f)
                }
                "home_y"->{
                    val a=rad(35f)
                    shoulder+V(sign*sin(a),.035f+.10f*t,cos(a)).unit()*(ul+ll-.018f)
                }
                "home_w"->{
                    elbow=shoulder+V(sign*.90f,.03f+.12f*t,-.26f).unit()*ul
                    wrist=elbow!!+V(sign*.05f,.10f*t,.99f).unit()*ll
                    wrist!!
                }
                "home_calf"->shoulder+V(sign*.06f,-.45f,.06f)
                "home_march","home_walk"->{
                    val a=rad(TreadmillMotion.armDegrees(time,side))
                    val fore=a+rad(TreadmillMotion.elbowDegrees(time,side))
                    elbow=shoulder+direction(r,V(sign*.07f,-cos(a),sin(a)).unit())*ul
                    wrist=elbow!!+direction(r,V(-sign*.045f,-cos(fore),sin(fore)).unit())*ll
                    wrist!!
                }
                "home_jack"->{
                    val a=rad(160f*t)
                    val d=V(sign*sin(a),-cos(a),.055f).unit()
                    elbow=shoulder+d*ul;wrist=elbow!!+d*ll;wrist!!
                }
                "home_rope"->{
                    elbow=shoulder+V(sign*.22f,-.96f,0f).unit()*ul
                    wrist=elbow!!+V(sign*.65f,-.23f,.46f+.12f*cos(phase)).unit()*ll
                    wrist!!
                }
                "home_floorpress","home_dbbench"->{
                    bias=V(sign,-.75f,0f)
                    shoulder+mix(V(sign*.14f,.10f,.09f),V(sign*.06f,.43f,.035f),t)
                }
                "home_dbrow"->{
                    if(side==0){
                        bias=V(.13f,.45f,-1f)
                        shoulder+mix(V(.07f,-.44f,.03f),V(.06f,-.18f,-.20f),t)
                    }else{
                        bias=V(-1f,-.4f,0f)
                        V(-.16f,.72f,.09f)
                    }
                }
                "home_rdl"->shoulder+V(sign*.065f,-.46f,.02f)
                "home_dbpress"->{
                    bias=V(sign,-.7f,0f)
                    shoulder+mix(V(sign*.13f,.065f,.07f),V(sign*.06f,.45f,.06f),t)
                }
                "home_dbcurl","home_bandcurl"->{
                    elbow=shoulder+V(sign*.055f,-1f,0f).unit()*ul
                    val a=rad(9f+125f*t)
                    wrist=elbow!!+V(0f,-cos(a),sin(a)).unit()*ll
                    wrist!!
                }
                "home_bandrow"->{
                    bias=V(sign*.45f,-.30f,-1f)
                    shoulder+mix(V(-sign*.035f,-.17f,.43f),V(sign*.025f,-.25f,.05f),t)
                }
                "home_pullup"->{
                    bias=V(sign,-1f,0f)
                    V(sign*.31f,2.00f,.10f)
                }
                else->shoulder+V(sign*.08f,-.45f,.05f)
            }
            if(elbow==null || wrist==null){
                val solved=solve(shoulder,target,ul,ll,bias);elbow=solved.first;wrist=solved.second
            }else if(id=="home_plank"){
                // Make elbow contact reachable without extending the humerus.
                elbow=shoulder+(elbow!!-shoulder).unit()*ul
                wrist=elbow!!+V(0f,0f,ll)
            }
            val e=requireNotNull(elbow);val w=requireNotNull(wrist)
            m[u]=around(joints[u],shoulder,rotation(ur,e-shoulder))
            m[l]=around(joints[l],e,rotation(lr,w-e))
            hands.add(w+(w-e).unit()*.045f)

            val thigh=6+side*3;val shin=thigh+1;val foot=thigh+2
            val hip=transform(m[0],joints[thigh]);val restAnkle=joints[foot]
            val tr=joints[shin]-joints[thigh];val sr=restAnkle-joints[shin]
            val tl=tr.len();val sl=sr.len()
            var kbias=V(0f,0f,1f)
            var knee:V?=null;var ankle:V?=null
            var footAngle=0f
            val desired=when {
                push||plank->{
                    kbias=V(0f,-1f,0f);footAngle=65f
                    V(sign*.12f,.13f,-.86f)
                }
                prone->{
                    footAngle=90f
                    knee=hip+V(0f,0f,-1f)*tl
                    ankle=knee!!+V(0f,0f,-1f)*sl;ankle!!
                }
                id=="home_bridge"||id=="home_floorpress"||id=="home_dbbench"->{
                    kbias=V(0f,1f,0f)
                    V(sign*.19f,restAnkle.y,if(id=="home_dbbench").60f else .49f)
                }
                id=="home_deadbug"->{
                    val a=rad(80f*(1-alternating))
                    val direction=V(0f,cos(a),sin(a)).unit()
                    knee=hip+direction*tl
                    val b=rad(90f-65f*alternating)
                    ankle=knee!!+V(0f,cos(b),sin(b)).unit()*sl
                    footAngle=-75f*alternating;ankle!!
                }
                squat->restAnkle
                id=="home_lunge"->V(restAnkle.x,restAnkle.y,if(side==0).35f else -.37f)
                hinge->restAnkle
                id=="home_wall"->V(restAnkle.x,restAnkle.y,-.10f)
                id=="home_calf"->{
                    footAngle=24f*t
                    val fr=matrix().apply{Matrix.rotateM(this,0,footAngle,1f,0f,0f)}
                    val toe=V(0f,-.04f,.11f)
                    restAnkle+toe-direction(fr,toe)
                }
                gait->{
                    val baseStep=TreadmillMotion.foot(time,side)
                    val step=if(id=="home_march")baseStep.copy(z=baseStep.z*.45f,clearance=baseStep.clearance*2.1f,pitch=baseStep.pitch*.65f) else baseStep
                    footAngle=step.pitch
                    V(sign*.135f,TreadmillMotion.ankleY(step,soles[side])-TreadmillMotion.deckY,restAnkle.z+step.z)
                }
                id=="home_jack"->V(sign*(.17f+.20f*t),restAnkle.y+.065f*abs(sin(cycle)),restAnkle.z)
                id=="home_rope"->restAnkle+V(0f,.065f*abs(sin(cycle)),0f)
                seated->{
                    kbias=V(0f,1f,0f);V(sign*.18f,.10f,.49f)
                }
                id=="home_pullup"->restAnkle+(root-pelvis)+V(0f,.03f,-.07f)
                else->restAnkle
            }
            if(knee==null||ankle==null){
                val solved=solve(hip,desired,tl,sl,kbias);knee=solved.first;ankle=solved.second
            }
            val k=requireNotNull(knee);val a=requireNotNull(ankle)
            m[thigh]=around(joints[thigh],hip,rotation(tr,k-hip))
            m[shin]=around(joints[shin],k,rotation(sr,a-k))
            val fr=matrix().apply{Matrix.rotateM(this,0,footAngle,1f,0f,0f)}
            m[foot]=around(restAnkle,a,fr)
        }
        return m to hands
    }

    private fun homeEquipment(m:List<FloatArray>,left:V,right:V){
        val center=(left+right)*.5f
        when(exercise){
            "home_wall"->box(V(0f,.94f,.49f),V(1.1f,1.88f,.075f),metal)
            "home_floorpress","home_dbbench","home_dbpress","home_dbcurl","home_rdl"->{dumbbell(left);dumbbell(right)}
            "home_dbrow"->dumbbell(left)
            "home_goblet"->dumbbell(center)
            "home_kbsquat"->{
                rod(left,right,.018f,metal)
                val weight=center+V(0f,-.11f,0f)
                jointCap(weight,.085f)
                rod(left,weight+V(.05f,.02f,0f),.016f,metal)
                rod(right,weight+V(-.05f,.02f,0f),.016f,metal)
            }
            "home_bandrow","home_bandcurl"->{
                val band=floatArrayOf(.39f,.75f,.20f)
                for(side in 0..1){
                    val foot=6+side*3+2;val hand=if(side==0)left else right
                    val anchor=transform(m[foot],joints[foot]+V(0f,-.025f,.10f))
                    rod(anchor,hand,.009f,band)
                }
            }
            "home_pullup"->{
                rod(V(-.63f,2.045f,.10f),V(.63f,2.045f,.10f),.019f,metal)
                for(s in listOf(-1f,1f)){
                    box(V(s*.63f,1.03f,.10f),V(.060f,2.06f,.060f),metal)
                    box(V(s*.63f,.035f,.10f),V(.10f,.07f,.70f),metal)
                }
            }
            "home_rope"->{
                rod(left-V(0f,.045f,0f),left+V(0f,.045f,0f),.016f,metal)
                rod(right-V(0f,.045f,0f),right+V(0f,.045f,0f),.016f,metal)
                val angle=time*2f*PI.toFloat()
                val cord=floatArrayOf(.70f,.84f,.32f)
                var prev=left
                for(i in 1..24){
                    val a=PI.toFloat()*i/24f
                    val p=mix(left,right,i/24f)+V(0f,1.03f*sin(a)*cos(angle),1.03f*sin(a)*sin(angle))
                    rod(prev,p,.006f,cord);prev=p
                }
            }
        }
        if(exercise=="home_dbbench")seat(m[0],m[1])
        if(exercise in MotionCatalog.floorIds)box(V(0f,.002f,0f),V(.82f,.008f,2.0f),dark)
    }

    private fun treadmillEquipment(){
        val base=floatArrayOf(.16f,.20f,.24f)
        val rail=floatArrayOf(.35f,.40f,.44f)
        val belt=floatArrayOf(.055f,.07f,.085f)
        box(V(0f,.035f,.04f),V(.86f,.09f,1.72f),base)
        box(V(0f,TreadmillMotion.deckY-.009f,.04f),V(.68f,.018f,1.49f),belt)
        val spacing=TreadmillMotion.travel/TreadmillMotion.stance/6f
        val offset=(time*TreadmillMotion.travel/TreadmillMotion.stance)%spacing
        for(i in 0..12){
            val z=-.70f+i*spacing-offset
            if(z>-.69f && z<.76f)box(V(0f,TreadmillMotion.deckY+.0005f,z),V(.64f,.001f,.003f),floatArrayOf(.10f,.12f,.14f))
        }
        for(sign in listOf(-1f,1f)){
            box(V(sign*.386f,.084f,.04f),V(.09f,.03f,1.66f),rail)
            box(V(sign*.35f,.018f,-.66f),V(.12f,.038f,.15f),dark)
            rod(V(sign*.39f,.11f,.77f),V(sign*.37f,1.16f,.63f),.037f,rail)
            rod(V(sign*.37f,1.16f,.63f),V(sign*.37f,1.07f,.28f),.028f,dark)
        }
        box(V(0f,.12f,.76f),V(.74f,.10f,.24f),base)
        val panel=matrix().apply {
            Matrix.translateM(this,0,0f,1.23f,.60f)
            Matrix.rotateM(this,0,-35f,1f,0f,0f)
            Matrix.scaleM(this,0,.66f,.045f,.30f)
        }
        drawObject(cube,cubeCount,panel,dark)
        val screen=matrix().apply {
            Matrix.translateM(this,0,0f,1.253f,.585f)
            Matrix.rotateM(this,0,-35f,1f,0f,0f)
            Matrix.scaleM(this,0,.34f,.008f,.16f)
        }
        drawObject(cube,cubeCount,screen,floatArrayOf(.22f,.42f,.33f))
    }
    private fun dumbbell(hand:V){
        rod(hand-V(.11f,0f,0f),hand+V(.11f,0f,0f),.018f,metal)
        for(sign in listOf(-1f,1f)){
            val center=hand+V(sign*.09f,0f,0f)
            rod(center-V(.035f,0f,0f),center+V(.035f,0f,0f),.055f,dark)
        }
    }
    private fun bikePedal(side:Int):V{
        val phase=time*2f*PI.toFloat()+side*PI.toFloat()
        return V(if(side==0).18f else -.18f,.40f+.15f*cos(phase),.22f+.15f*sin(phase))
    }
    private fun bikeEquipment(m:List<FloatArray>,left:V,right:V){
        val crank=V(0f,.40f,.22f);val hip=transform(m[0],joints[0])
        box(V(0f,.04f,.18f),V(.57f,.07f,.95f),metal)
        rod(V(0f,.12f,-.15f),V(0f,hip.y-.12f,hip.z),.033f,metal)
        box(V(0f,hip.y-.12f,hip.z),V(.27f,.07f,.26f),dark)
        rod(V(0f,.12f,.55f),(left+right)*.5f,.035f,metal)
        rod(left,right,.023f,dark)
        jointCap(crank,.16f)
        for(side in 0..1){
            val p=bikePedal(side)
            rod(V(p.x,crank.y,crank.z),p,.018f,metal)
            rod(crank,V(p.x,crank.y,crank.z),.022f,metal)
            box(p,V(.115f,.026f,.19f),dark)
        }
    }
    private fun legEquipment(m:List<FloatArray>,t:Float){
        val hip=transform(m[0],(joints[6]+joints[9])*.5f)
        if(exercise=="lying_curl"){
            box(V(0f,hip.y-.13f,.06f),V(.41f,.085f,1.32f),dark)
            for(z in listOf(-.49f,.59f))box(V(0f,.25f,z),V(.075f,.50f,.075f),metal)
        }else seat(m[0],m[1])
        for(side in 0..1){
            val index=6+side*3;val sign=if(side==0)1f else -1f
            val knee=transform(m[index],joints[index+1])
            val ankle=transform(m[index+2],joints[index+2])
            val shin=(ankle-knee).unit()
            when(exercise){
                "leg_extension","seated_curl","lying_curl"->{
                    val pivot=V(sign*.29f,knee.y,knee.z)
                    val pad=ankle-shin*.10f+V(0f,if(exercise=="lying_curl").065f else 0f,if(exercise=="leg_extension").055f else -.045f)
                    box(V(sign*.29f,pivot.y/2,pivot.z),V(.055f,pivot.y,.065f),metal)
                    rod(pivot,V(sign*.29f,pad.y,pad.z),.023f,metal)
                    rod(V(sign*.29f,pad.y,pad.z),pad,.021f,metal)
                    rod(pad-V(.095f,0f,0f),pad+V(.095f,0f,0f),.052f,dark)
                    jointCap(pivot,.040f)
                }
                "adductor"->{
                    val pad=knee+V(-sign*.075f,.04f,0f)
                    box(pad,V(.055f,.18f,.16f),dark)
                    rod(hip+V(sign*.23f,-.15f,0f),pad,.022f,metal)
                }
                "calf"->{
                    box(knee+V(0f,.085f,0f),V(.16f,.075f,.20f),dark)
                    box(V(sign*.19f,.035f,ankle.z+.11f),V(.20f,.055f,.18f),metal)
                    rod(knee+V(0f,.12f,0f),V(sign*.30f,.38f,.26f),.025f,metal)
                }
                "leg_press"->{
                    val foot=transform(m[index+2],joints[index+2]+V(0f,-.035f,.09f))
                    box(foot+V(0f,0f,.055f),V(.29f,.34f,.06f),dark)
                    box(V(sign*.37f,.30f,.68f),V(.055f,.065f,1.16f),metal)
                    rod(V(sign*.37f,.30f,foot.z),foot+V(sign*.13f,0f,.06f),.029f,metal)
                }
            }
        }
    }
    private fun upperEquipment(m:List<FloatArray>,left:V,right:V){
        seat(m[0],m[1])
        val center=(left+right)*.5f
        when(exercise){
            "pulldown"->{
                val pulley=V(0f,1.97f,.30f)
                for(s in listOf(-1f,1f))box(V(s*.48f,.98f,.40f),V(.055f,1.96f,.065f),metal)
                box(V(0f,1.97f,.40f),V(1.03f,.07f,.12f),metal)
                rod(pulley,center,.008f,metal)
                rod(V(-.66f,center.y,center.z),V(.66f,center.y,center.z),.016f,metal)
                box(V(0f,.69f,.31f),V(.42f,.08f,.14f),dark)
            }
            "row_triangle","row_wide"->{
                val pulley=V(0f,.43f,1.02f)
                box(V(0f,.50f,1.12f),V(.28f,.96f,.19f),metal)
                rod(pulley,center,.008f,metal)
                if(exercise=="row_wide")rod(left,right,.018f,metal)
                else {
                    val tip=center+V(0f,0f,.09f)
                    rod(left,tip,.018f,metal);rod(right,tip,.018f,metal);rod(left,right,.018f,metal)
                }
                for(s in listOf(-1f,1f))box(V(s*.17f,.20f,.50f),V(.16f,.29f,.08f),dark)
            }
            "row_machine","reverse_fly"->{
                val shoulder=transform(m[1],joints[2])
                box(V(0f,shoulder.y-.12f,.16f),V(.24f,.25f,.08f),dark)
                for(s in listOf(-1f,1f)){
                    val hand=if(s>0)left else right
                    val pivot=V(s*.55f,shoulder.y+.12f,.55f)
                    box(V(s*.55f,.65f,.55f),V(.06f,1.30f,.06f),metal)
                    rod(pivot,hand,.024f,metal);jointCap(pivot,.045f)
                    rod(hand-V(0f,.055f,0f),hand+V(0f,.055f,0f),.024f,dark)
                }
            }
            "preacher"->{
                val shoulders=transform(m[1],joints[2])
                val low=V(0f,shoulders.y-.24f,.35f);val high=V(0f,shoulders.y-.07f,.10f)
                val mat=rotation(V(0f,1f,0f),high-low);val mid=(low+high)*.5f
                mat[12]=mid.x;mat[13]=mid.y;mat[14]=mid.z
                Matrix.scaleM(mat,0,.48f,(high-low).len()+.08f,.075f)
                drawObject(cube,cubeCount,mat,dark)
                box(V(0f,.32f,.28f),V(.07f,.64f,.07f),metal)
                rod(left,right,.022f,metal)
                rod(V(0f,.38f,.54f),center,.028f,metal)
            }
        }
    }
    private fun jointCap(p:V,r:Float){
        rod(p-V(r*.55f,0f,0f),p+V(r*.55f,0f,0f),r,dark)
    }
    private fun seat(root:FloatArray,torso:FloatArray){
        val pelvis=(joints[6]+joints[9])*.5f
        val hip=transform(root,pelvis)
        val low=transform(torso,pelvis+V(0f,.035f,-.115f))
        val high=transform(torso,pelvis+V(0f,.48f,-.115f))
        val rotation=rotation(V(0f,1f,0f),high-low)
        val center=(low+high)*.5f
        rotation[12]=center.x;rotation[13]=center.y;rotation[14]=center.z
        Matrix.scaleM(rotation,0,.34f,(high-low).len()+.14f,.075f)
        drawObject(cube,cubeCount,rotation,dark)
        box(V(hip.x,hip.y-.105f,hip.z+.10f),V(.37f,.075f,.32f),dark)
        for(z in listOf(hip.z-.07f,hip.z+.19f)){
            box(V(0f,(hip.y-.14f)/2,z),V(.065f,hip.y-.14f,.065f),metal)
            box(V(0f,.045f,z),V(.55f,.07f,.13f),metal)
        }
    }

    private fun pecDeckEquipment(left:V,right:V,t:Float){
        val powder=floatArrayOf(.105f,.125f,.15f)
        val chrome=floatArrayOf(.42f,.47f,.53f)
        val upholstery=floatArrayOf(.06f,.075f,.087f)
        val black=floatArrayOf(.045f,.055f,.065f)
        val lime=floatArrayOf(.61f,.90f,.20f)
        for(sign in listOf(-1f,1f)){
            val hand=if(sign>0)left else right
            box(V(sign*.50f,.055f,-.09f),V(.13f,.11f,1.03f),powder)
            beam(V(sign*.50f,.105f,-.43f),V(sign*.50f,1.73f,-.43f),.10f,.12f,powder)
            beam(V(sign*.50f,1.73f,-.43f),V(sign*.43f,1.87f,-.25f),.12f,.10f,powder)
            beam(V(sign*.43f,1.87f,-.25f),V(sign*.38f,1.87f,.04f),.10f,.10f,powder)
            rod(V(sign*.38f,1.79f,.04f),V(sign*.38f,1.93f,.04f),.073f,chrome)
            val pivot=V(sign*.38f,1.79f,.04f)
            val outer=V(hand.x,1.66f,hand.z)
            val mid=(pivot+outer)*.5f+V(0f,.018f,0f)
            beam(pivot,mid,.09f,.075f,powder);beam(mid,outer,.09f,.075f,powder)
            beam(outer,hand+V(0f,.12f,0f),.058f,.055f,powder)
            rod(hand-V(0f,.13f,0f),hand+V(0f,.13f,0f),.023f,black)
            rod(hand+V(0f,.105f,0f),hand+V(0f,.14f,0f),.030f,chrome)
            rod(hand-V(0f,.14f,0f),hand-V(0f,.105f,0f),.030f,chrome)
        }
        box(V(0f,1.85f,-.36f),V(1.07f,.10f,.12f),powder)
        box(V(0f,.09f,-.46f),V(1.10f,.12f,.14f),powder)
        box(V(0f,.85f,-.135f),V(.38f,.61f,.10f),upholstery)
        box(V(0f,.445f,.08f),V(.44f,.09f,.39f),upholstery)
        box(V(0f,.24f,0f),V(.12f,.44f,.12f),powder)
        box(V(0f,.06f,.08f),V(.59f,.09f,.14f),powder)
        for(x in listOf(.41f,.56f))rod(V(x,.17f,-.38f),V(x,1.48f,-.38f),.015f,chrome)
        for(i in 0..12){
            val lift=if(i>=6)t*.12f else 0f
            box(V(.485f,.20f+.033f*i+lift,-.38f),V(.285f,.027f,.19f),powder)
        }
        box(V(.485f,.398f+.12f*t,-.27f),V(.055f,.023f,.035f),lime)
        rod(V(.485f,.63f+.12f*t,-.38f),V(.485f,1.71f,-.38f),.005f,black)
    }
    private fun beam(a:V,b:V,width:Float,depth:Float,color:FloatArray){
        val d=b-a;val m=rotation(V(0f,1f,0f),d)
        val c=(a+b)*.5f;m[12]=c.x;m[13]=c.y;m[14]=c.z
        Matrix.scaleM(m,0,width,d.len().coerceAtLeast(.001f),depth)
        drawObject(cube,cubeCount,m,color)
    }

    private fun loadMesh(){
        // Versioned assets: the anatomy and garments remain a local skinned mesh.
        fun compressed(path:String,format:Int)=runCatching {
            val inflater=Inflater(true)
            try {
                InflaterInputStream(context.assets.open(path),inflater).bufferedReader().use { readMesh(it,format) }
            } finally { inflater.end() }
        }.isSuccess
        textured=compressed("anatomy/athlete-pro.mesh.deflate",3) ||
            compressed("anatomy/athlete.mesh.deflate",2)
        if(!textured)context.assets.open("anatomy/human.mesh").bufferedReader().use { readMesh(it,1) }
    }
    private fun readMesh(r:java.io.BufferedReader,format:Int){
        val header=r.readLine().split(" ");require(header[0]=="ATLASMESH$format")
        val count=header[1].toInt();faceCount=header[2].toInt();require(count in 1..65535 && faceCount in 1..100000)
        fun readV():V { val p=r.readLine().split(" ").map(String::toFloat);return V(p[0],p[1],p[2]) }
        joints=List(12){readV()};wrists=List(2){readV()}
        val vertices=FloatArray(count*21)
        val columns=if(format==3)17 else if(format==2)16 else 14
        for(i in 0 until count){
            val row=r.readLine().split(" ");require(row.size==columns)
            for(j in 0 until minOf(columns,16))vertices[i*21+j]=row[j].toFloat()
            if(format==3)vertices[i*21+20]=row[16].toFloat().also { require(it in 0f..5f) }
        }
        val indices=ShortArray(faceCount*3)
        for(i in 0 until faceCount){val row=r.readLine().split(" ");for(j in 0..2)indices[i*3+j]=row[j].toInt().also { require(it in 0 until count) }.toShort()}
        // UV-aware tangent space for normal mapping; interpolate tangent and normal with the skin.
        MeshTangents.fill(vertices,indices,21)
        soles=List(2){ side->
            val joint=8+3*side;val ankle=joints[joint]
            val points=ArrayList<TreadmillMotion.Sole>()
            for(i in 0 until count){
                val offset=i*21
                val y=vertices[offset+1]
                if(y>ankle.y+.035f)continue
                var weight=0f
                for(k in 0..3)if(vertices[offset+6+k].toInt()==joint)weight+=vertices[offset+10+k]
                if(weight>.7f)points.add(TreadmillMotion.Sole(y-ankle.y,vertices[offset+2]-ankle.z))
            }
            points.ifEmpty { listOf(TreadmillMotion.Sole(-ankle.y,-.065f),TreadmillMotion.Sole(-ankle.y,.145f)) }
        }
        mesh=floats(vertices);faces=shorts(indices)
    }
    private fun loadAthleteTextures(){
        try {
            skinTex=loadTexture("anatomy/athlete-skin.webp")
            bumpTex=loadTexture("anatomy/athlete-normal.webp")
            specTex=loadTexture("anatomy/athlete-spec.webp")
            textured=skinTex!=0 && bumpTex!=0 && specTex!=0
        }catch(_:Exception){textured=false}
    }
    private fun loadTexture(path:String):Int{
        val bitmap=context.assets.open(path).use { BitmapFactory.decodeStream(it) } ?: return 0
        val id=IntArray(1)
        GL.glGenTextures(1,id,0)
        try {
            GL.glBindTexture(GL.GL_TEXTURE_2D,id[0])
            GL.glTexParameteri(GL.GL_TEXTURE_2D,GL.GL_TEXTURE_MIN_FILTER,GL.GL_LINEAR_MIPMAP_LINEAR)
            GL.glTexParameteri(GL.GL_TEXTURE_2D,GL.GL_TEXTURE_MAG_FILTER,GL.GL_LINEAR)
            GL.glTexParameteri(GL.GL_TEXTURE_2D,GL.GL_TEXTURE_WRAP_S,GL.GL_CLAMP_TO_EDGE)
            GL.glTexParameteri(GL.GL_TEXTURE_2D,GL.GL_TEXTURE_WRAP_T,GL.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GL.GL_TEXTURE_2D,0,bitmap,0)
            GL.glGenerateMipmap(GL.GL_TEXTURE_2D)
            if(GL.glGetError()!=GL.GL_NO_ERROR){GL.glDeleteTextures(1,id,0);return 0}
        } finally { bitmap.recycle() }
        return id[0]
    }
    private fun bindTexture(id:Int,unit:Int,uniform:Int){
        GL.glActiveTexture(GL.GL_TEXTURE0+unit)
        GL.glBindTexture(GL.GL_TEXTURE_2D,id)
        GL.glUniform1i(uniform,unit)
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
        val grid=floatArrayOf(-.5f,-.43f,.43f,.5f)
        for(n in axes){
            val u=if(abs(n.y)>.5f)V(1f,0f,0f) else V(0f,1f,0f)
            val v=n.cross(u)
            fun emit(a:Float,b:Float){
                val p=n*.5f+u*a+v*b
                val core=V(p.x.coerceIn(-.43f,.43f),p.y.coerceIn(-.43f,.43f),p.z.coerceIn(-.43f,.43f))
                val norm=(p-core).unit();val q=core+norm*.07f
                out.addAll(listOf(q.x,q.y,q.z,norm.x,norm.y,norm.z))
            }
            for(i in 0..2)for(j in 0..2){
                val a=grid[i];val b=grid[i+1];val c=grid[j];val d=grid[j+1]
                emit(a,c);emit(b,c);emit(b,d);emit(a,c);emit(b,d);emit(a,d)
            }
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
            attribute vec2 aUV;
            attribute vec4 aTangent;
            attribute float aMaterial;
            uniform mat4 uBones[12];
            uniform vec4 uReal[12];
            uniform vec4 uDual[12];
            uniform int uSkinStyle;
            uniform mat4 uVP;
            uniform mat4 uModel;
            uniform int uMode;
            uniform int uExercise;
            uniform vec3 uColor;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying mediump vec3 vWorld;
            varying mediump vec3 vMaterial;
            varying mediump vec2 vUV;
            varying mediump vec4 vTangent;
            vec3 qrotate(vec4 q,vec3 v){return v+2.0*cross(q.xyz,cross(q.xyz,v)+q.w*v);}
            vec4 qmul(vec4 a,vec4 b){return vec4(a.w*b.xyz+b.w*a.xyz+cross(a.xyz,b.xyz),a.w*b.w-dot(a.xyz,b.xyz));}
            void main(){
                vMaterial=vec3(0.0);
                vUV=vec2(aUV.x,1.0-aUV.y);
                vTangent=aTangent;
                vec4 p=vec4(aPosition,1.0);
                if(uMode==0){
                    if(uSkinStyle==1){
                        // Dual quaternion skinning retains local volume better than
                        // blending rotation matrices; align antipodal quaternion signs.
                        vec4 r0=uReal[int(aJoints.x)],r1=uReal[int(aJoints.y)],r2=uReal[int(aJoints.z)],r3=uReal[int(aJoints.w)];
                        vec4 reference=r0;
                        float largest=aWeights.x;
                        if(aWeights.y>largest){reference=r1;largest=aWeights.y;}
                        if(aWeights.z>largest){reference=r2;largest=aWeights.z;}
                        if(aWeights.w>largest){reference=r3;}
                        vec4 weights=aWeights*vec4(dot(reference,r0)<0.0?-1.0:1.0,dot(reference,r1)<0.0?-1.0:1.0,dot(reference,r2)<0.0?-1.0:1.0,dot(reference,r3)<0.0?-1.0:1.0);
                        vec4 real=weights.x*r0+weights.y*r1+weights.z*r2+weights.w*r3;
                        vec4 dual=weights.x*uDual[int(aJoints.x)]+weights.y*uDual[int(aJoints.y)]+weights.z*uDual[int(aJoints.z)]+weights.w*uDual[int(aJoints.w)];
                        float len=max(length(real),0.00001);
                        real/=len;dual/=len;dual-=real*dot(real,dual);
                        vec3 translation=2.0*qmul(dual,vec4(-real.xyz,real.w)).xyz;
                        p=vec4(qrotate(real,aPosition)+translation,1.0);
                        vNormal=normalize(qrotate(real,aNormal));
                        vTangent.xyz=normalize(qrotate(real,aTangent.xyz));
                    }else{
                        mat4 s=aWeights.x*uBones[int(aJoints.x)]+aWeights.y*uBones[int(aJoints.y)]+aWeights.z*uBones[int(aJoints.z)]+aWeights.w*uBones[int(aJoints.w)];
                        p=s*p;
                        vNormal=normalize((s*vec4(aNormal,0.0)).xyz);
                        vTangent.xyz=normalize((s*vec4(aTangent.xyz,0.0)).xyz);
                    }
                    vec3 base=vec3(0.66,0.70,0.73);
                    float x=abs(aPosition.x),y=aPosition.y,z=aPosition.z;
                    float arms=step(0.20,x)*step(1.04,y)*step(y,1.48);
                    float h=0.0;
                    if(uExercise==1)h=arms*step(z,0.085)*step(x,0.36)*step(1.19,y)*step(y,1.39);
                    if(uExercise==2)h=step(0.155,x)*step(x,0.29)*step(1.33,y)*step(y,1.49)*step(0.0,z);
                    if(uExercise==3)h=step(0.07,x)*step(x,0.27)*step(0.48,y)*step(y,0.88)*step(0.015,z);
                    if(uExercise==4)h=smoothstep(0.025,0.06,x)*(1.0-smoothstep(0.17,0.225,x))*smoothstep(1.18,1.24,y)*(1.0-smoothstep(1.38,1.44,y))*smoothstep(0.04,0.10,z);
                    if(uExercise==5)h=smoothstep(0.15,0.19,x)*(1.0-smoothstep(0.27,0.33,x))*smoothstep(1.27,1.33,y)*(1.0-smoothstep(1.43,1.49,y));
                    if(uExercise==6)h=step(0.065,x)*step(x,0.28)*step(0.16,y)*step(y,0.90);
                    if(uExercise==7)h=step(0.07,x)*step(x,0.26)*step(0.49,y)*step(y,0.91)*step(z,0.015);
                    if(uExercise==8)h=step(0.02,x)*step(x,0.13)*step(0.57,y)*step(y,0.88);
                    if(uExercise==9)h=step(0.09,x)*step(x,0.28)*step(0.15,y)*step(y,0.45)*step(z,0.025);
                    if(uExercise==10)h=step(0.06,x)*step(x,0.19)*step(1.00,y)*step(y,1.36)*step(z,0.02);
                    if(uExercise==11)h=step(0.035,x)*step(x,0.21)*step(1.18,y)*step(y,1.43)*step(z,0.02);
                    if(uExercise==12)h=step(0.16,x)*step(x,0.30)*step(1.30,y)*step(y,1.48)*step(z,0.035);
                    if(uExercise==13)h=step(0.035,x)*step(x,0.18)*step(1.34,y)*step(y,1.51)*step(z,0.035);
                    if(uExercise==14)h=arms*step(0.035,z)*step(x,0.38)*step(1.18,y)*step(y,1.39);
                    if(uExercise==15)h=step(x,0.16)*step(0.94,y)*step(y,1.22)*smoothstep(0.02,0.09,z);
                    if(uExercise==16)h=step(x,0.23)*step(0.72,y)*step(y,1.02)*step(z,0.0);
                    if(uExercise==17)h=step(0.06,x)*step(x,0.22)*step(0.95,y)*step(y,1.22)*step(z,0.015);
                    base=mix(base,vec3(0.49,0.87,0.23),h);
                    float shorts=smoothstep(0.655,0.668,y)*(1.0-smoothstep(1.018,1.026,y))*step(x,0.36);
                    float shoes=1.0-smoothstep(0.078,0.088,y);
                    vMaterial=vec3(1.0,max(shorts,shoes),h);
                    if(aMaterial>0.5)vMaterial.y=aMaterial;
                    vColor=mix(base,vec3(0.075,0.10,0.12),max(shorts,shoes));
                    if(uExercise==18){
                        // Feathered regional highlights on the anatomical model.
                        float leg=smoothstep(0.075,0.12,x)*(1.0-smoothstep(0.25,0.30,x));
                        float quad=leg*smoothstep(0.48,0.55,y)*(1.0-smoothstep(0.75,0.83,y))*smoothstep(0.01,0.075,z);
                        float calf=leg*smoothstep(0.13,0.20,y)*(1.0-smoothstep(0.39,0.47,y))*(1.0-smoothstep(-0.015,0.05,z));
                        float glute=leg*smoothstep(0.75,0.80,y)*(1.0-smoothstep(0.91,0.97,y))*(1.0-smoothstep(-0.045,0.01,z));
                        float ham=leg*smoothstep(0.49,0.57,y)*(1.0-smoothstep(0.73,0.80,y))*(1.0-smoothstep(-0.025,0.04,z));
                        float tib=leg*smoothstep(0.13,0.19,y)*(1.0-smoothstep(0.37,0.45,y))*smoothstep(0.025,0.075,z);
                        vec3 skin=vec3(0.62,0.65,0.68);
                        skin=mix(skin,vec3(0.91,0.65,0.29),max(ham,tib)*0.75);
                        skin=mix(skin,vec3(0.34,0.81,0.57),max(quad,calf)*0.88);
                        vColor=mix(skin,vec3(0.085,0.095,0.11),max(shorts,shoes));
                        vColor=mix(vColor,vec3(0.30,0.69,0.49),glute*0.58);
                        vMaterial.z=max(max(quad,calf),max(ham,tib));
                    }
                }else{
                    p=uModel*p;
                    vec3 nx=uModel[0].xyz,ny=uModel[1].xyz,nz=uModel[2].xyz;
                    vNormal=normalize(nx*aNormal.x/max(dot(nx,nx),0.000001)+ny*aNormal.y/max(dot(ny,ny),0.000001)+nz*aNormal.z/max(dot(nz,nz),0.000001));
                    vColor=uColor;
                }
                vWorld=p.xyz;
                gl_Position=uVP*p;
            }
        """.trimIndent()
        private val FRAGMENT="""
            precision mediump float;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying mediump vec3 vWorld;
            varying mediump vec3 vMaterial;
            varying mediump vec2 vUV;
            varying mediump vec4 vTangent;
            uniform vec3 uEye;
            uniform sampler2D uSkin;
            uniform sampler2D uBump;
            uniform sampler2D uSpec;
            uniform int uTextured;
            void main(){
                vec3 n=normalize(vNormal);
                vec3 material=vColor;
                float cloth=vMaterial.y;
                float specStrength=0.18;
                float gloss=28.0;
                if(vMaterial.x>0.5){
                    // Native skin color, normal detail and independent exercise overlay.
                    if(uTextured==1 && cloth<0.98){
                        vec3 tex=texture2D(uSkin,vUV).rgb*vec3(0.88,0.77,0.68);
                        material=mix(tex,vColor,clamp(vMaterial.z*0.85,0.0,0.88));
                        material=mix(material,vec3(0.055,0.067,0.078),cloth);
                        vec3 t=normalize(vTangent.xyz-n*dot(n,vTangent.xyz));
                        vec3 b=normalize(cross(n,t))*vTangent.w;
                        vec3 map=texture2D(uBump,vUV).rgb*2.0-1.0;
                        map=normalize(mix(vec3(0.0,0.0,1.0),map,0.70*(1.0-cloth)));
                        n=normalize(mat3(t,b,n)*map);
                        specStrength=mix(0.10+0.20*texture2D(uSpec,vUV).r,0.07,cloth);
                    }
                    if(cloth>=0.98){
                        material=vec3(0.055,0.065,0.078);
                        if(cloth>1.5 && cloth<2.5)material=vec3(0.075,0.083,0.091);
                        if(cloth>2.5 && cloth<3.5)material=vec3(0.25,0.27,0.29);
                        if(cloth>3.5 && cloth<4.5)material=vec3(0.088,0.055,0.035);
                        if(cloth>4.5)material=vec3(0.039,0.046,0.052);
                        float grain=0.94+0.06*sin(vUV.x*170.0)*sin(vUV.y*181.0);
                        material*=grain;specStrength=0.065;gloss=18.0;
                    }
                }
                vec3 keyDir=normalize(vec3(-0.65,0.88,0.80));
                vec3 fillDir=normalize(vec3(0.75,0.28,0.55));
                vec3 rimDir=normalize(vec3(0.20,0.65,-0.85));
                vec3 viewDir=normalize(uEye-vWorld);
                float key=max(0.0,dot(n,keyDir));
                float fill=max(0.0,dot(n,fillDir));
                float back=max(0.0,dot(n,rimDir));
                float spec=pow(max(0.0,dot(n,normalize(keyDir+viewDir))),gloss);
                float rim=pow(1.0-max(0.0,dot(n,viewDir)),3.0)*back;
                vec3 lighting=vec3(0.20)+vec3(0.94,0.83,0.73)*key+vec3(0.36,0.43,0.53)*fill+vec3(0.12,0.18,0.24)*back;
                vec3 result=material*lighting+vec3(1.0,0.91,0.80)*specStrength*spec+vec3(0.22,0.28,0.36)*rim;
                gl_FragColor=vec4(result,1.0);
            }
        """.trimIndent()
    }
}

