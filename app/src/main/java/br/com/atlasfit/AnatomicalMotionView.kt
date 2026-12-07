package br.com.atlasfit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.pow

/** Landmark-driven deformation of the existing anatomy illustrations.
 *  Both original poses are exact at the endpoints. The middle is an illustration,
 *  not motion capture. Static equipment and background are pinned by anchors. */
internal class AnatomicalMotionView(context:Context,private val guide:ExerciseGuide):View(context) {
    private data class Anchor(val x0:Float,val y0:Float,val x1:Float,val y1:Float,val mx:Float=(x0+x1)/2,val my:Float=(y0+y1)/2)
    private data class Mesh(val start:FloatArray,val middle:FloatArray,val end:FloatArray)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val n=36
    private val count=(n+1)*(n+1)
    private val sheet:Bitmap?=runCatching { context.assets.open(guide.movementPath).use { BitmapFactory.decodeStream(it) } }.getOrNull()
    private val poses:List<Bitmap> = sheet?.let { bitmap ->
        val half=bitmap.width/2
        listOf(Bitmap.createBitmap(bitmap,0,0,half,bitmap.height),Bitmap.createBitmap(bitmap,half,0,half,bitmap.height))
    }.orEmpty()
    private val controls=anchors(guide.id)
    private val meshes=if(poses.size==2) listOf(makeMesh(0),makeMesh(1)) else emptyList()
    private val vertices=FloatArray(count*2)
    private var elapsed=0f
    private var last=0L
    private var manual:Float?=null
    var playing=true
        set(value){field=value;last=0L;if(value)manual=null;invalidate()}
    var slow=false
    var originalOnly=false
        set(value){field=value;invalidate()}
    fun seek(value:Float){manual=value.coerceIn(0f,1f);elapsed=if(value>=.5f).5f else 0f;last=0;invalidate()}
    fun reset(){elapsed=0f;manual=if(playing)null else 0f;last=0;invalidate()}
    init { contentDescription="Animação anatômica ilustrativa de ${guide.primary}" }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        canvas.drawColor(0xff111b29.toInt())
        if(poses.size!=2 || width==0 || height==0)return
        val now=SystemClock.uptimeMillis()
        if(playing && last!=0L)elapsed=(elapsed+(now-last).coerceAtMost(100).toFloat()/(if(slow)8000f else 4800f))%1f
        last=now
        // The cycle has short endpoint holds, then controlled acceleration and deceleration.
        val phase=elapsed
        val p=manual ?: when {
            phase<.07f->0f
            phase<.47f->ease((phase-.07f)/.40f)
            phase<.57f->1f
            phase<.97f->1-ease((phase-.57f)/.40f)
            else->0f
        }
        val w=poses[0].width.toFloat();val h=poses[0].height.toFloat()
        val scale=minOf(width/w,height/h);val left=(width-w*scale)/2;val top=(height-h*scale)/2
        canvas.save();canvas.translate(left,top);canvas.scale(scale,scale);canvas.clipRect(0f,0f,w,h)
        paint.alpha=255
        if(originalOnly || p<.005f || p>.995f){
            canvas.drawBitmap(poses[if(p<.5f)0 else 1],null,RectF(0f,0f,w,h),paint)
        }else{
            canvas.drawBitmapMesh(poses[0],n,n,verticesFor(meshes[0],p,w,h),0,null,0,paint)
            // The second pose is warped to the same estimated joint locations, then blended.
            paint.alpha=(ease(p)*255).toInt().coerceIn(0,255)
            canvas.drawBitmapMesh(poses[1],n,n,verticesFor(meshes[1],p,w,h),0,null,0,paint)
            paint.alpha=255
        }
        canvas.restore()
        if(playing && isAttachedToWindow)postInvalidateOnAnimation()
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();last=0;invalidate()}
    override fun onDetachedFromWindow(){last=0;super.onDetachedFromWindow()}
    private fun ease(v:Float)=((1-cos(v.coerceIn(0f,1f)*PI))/2).toFloat()
    private fun verticesFor(mesh:Mesh,t:Float,w:Float,h:Float):FloatArray{
        val u=1-t
        // Quadratic through the authored midpoint; exact original pose endpoints.
        for(i in vertices.indices){
            val value=u*u*mesh.start[i]+2*u*t*(2*mesh.middle[i]-(mesh.start[i]+mesh.end[i])/2)+t*t*mesh.end[i]
            vertices[i]=value*(if(i%2==0)w else h)/450f
        }
        return vertices
    }
    private fun makeMesh(side:Int):Mesh{
        val start=FloatArray(count*2);val middle=FloatArray(count*2);val end=FloatArray(count*2)
        for(y in 0..n)for(x in 0..n){
            val i=(y*(n+1)+x)*2
            val px=x*450f/n;val py=y*450f/n
            if(x==0||x==n||y==0||y==n){start[i]=px;middle[i]=px;end[i]=px;start[i+1]=py;middle[i+1]=py;end[i+1]=py;continue}
            var sum=0.0;var dx0=0.0;var dy0=0.0;var dxm=0.0;var dym=0.0;var dx1=0.0;var dy1=0.0
            for(a in controls){
                val ax=if(side==0)a.x0 else a.x1;val ay=if(side==0)a.y0 else a.y1
                val d=(px-ax)*(px-ax)+(py-ay)*(py-ay)
                val weight=1.0/(d+100).toDouble().pow(1.7)
                sum+=weight
                dx0+=weight*(a.x0-ax);dy0+=weight*(a.y0-ay)
                dxm+=weight*(a.mx-ax);dym+=weight*(a.my-ay)
                dx1+=weight*(a.x1-ax);dy1+=weight*(a.y1-ay)
            }
            start[i]=px+(dx0/sum).toFloat();start[i+1]=py+(dy0/sum).toFloat()
            middle[i]=px+(dxm/sum).toFloat();middle[i+1]=py+(dym/sum).toFloat()
            end[i]=px+(dx1/sum).toFloat();end[i+1]=py+(dy1/sum).toFloat()
        }
        return Mesh(start,middle,end)
    }
    private fun anchors(id:String):List<Anchor>{
        val a=mutableListOf<Anchor>()
        fun pin(x:Int,y:Int){a.add(Anchor(x.toFloat(),y.toFloat(),x.toFloat(),y.toFloat()))}
        fun move(x:Int,y:Int,X:Int,Y:Int,mx:Int=(x+X)/2,my:Int=(y+Y)/2){a.add(Anchor(x.toFloat(),y.toFloat(),X.toFloat(),Y.toFloat(),mx.toFloat(),my.toFloat()))}
        // Coordinates reference each 450×450 cell of the original artwork.
        for(x in listOf(15,435))for(y in listOf(15,110,225,340,435))pin(x,y)
        for(x in listOf(110,225,340)) {pin(x,15);pin(x,435)}
        when(id){
            "pushdown"->{
                for(p in listOf(180 to 75,180 to 115,178 to 140,170 to 198,170 to 240,158 to 300,155 to 365,151 to 409,185 to 400,279 to 23,325 to 75,320 to 170,320 to 270,320 to 390,395 to 420,95 to 220,250 to 310,270 to 210))pin(p.first,p.second)
                move(145,128,146,128);move(142,155,150,156);move(145,183,160,188,151,185)
                move(170,180,173,217,177,202);move(197,175,192,242,204,216)
                move(220,170,210,251,231,218);move(235,170,223,248,239,214)
                move(222,154,213,232,229,195)
            }
            "front_raise"->{
                for(p in listOf(211 to 30,213 to 65,220 to 107,217 to 148,217 to 179,215 to 248,205 to 300,198 to 385,236 to 404,175 to 412,110 to 200,320 to 300,350 to 150))pin(p.first,p.second)
                move(183,96,181,89);move(190,155,219,90,200,125);move(211,215,275,87,254,168)
                move(215,228,282,86,270,170);move(254,108,252,86);move(266,164,301,86,288,130)
                move(282,218,354,87,334,160);move(299,220,366,86,352,162)
            }
            "leg_extension"->{
                for(p in listOf(121 to 57,123 to 98,127 to 157,153 to 207,124 to 251,118 to 283,183 to 214,240 to 33,290 to 40,285 to 130,310 to 175,75 to 105,76 to 230,70 to 332,71 to 395,190 to 394,230 to 410))pin(p.first,p.second)
                move(231,240,237,239);move(257,248,264,236);move(231,286,286,257,267,275)
                move(274,285,320,254,307,276);move(248,342,335,276,299,318)
                move(285,338,367,263,337,308);move(273,384,376,286,329,350)
                move(302,380,402,275,364,337);move(280,346,352,270,325,311)
            }
            "bench","incline"->{
                val inc=id=="incline";val dy=if(inc)-40 else 0
                for(p in listOf(55 to 63,55 to 125,55 to 300,55 to 375,300 to 64,300 to 150,300 to 330,300 to 395,200 to 285,259 to 285,290 to 330,294 to 410,376 to 310,400 to 405,177 to 360))pin(p.first,p.second)
                pin(185,190+if(inc)-50 else 0);pin(230,239+if(inc)-40 else 0)
                move(80,205+dy,76,116+dy,78,160+dy)
                move(145,205+dy,147,110+dy);move(308,195+dy,306,106+dy)
                move(370,196+dy,370,104+dy)
                move(138,266+dy,152,185+dy,137,223+dy);move(306,246+dy,291,184+dy,308,215+dy)
                move(161,250+dy,166,220+dy);move(282,234+dy,278,212+dy)
                move(45,210+dy,29,118+dy);move(417,195+dy,416,106+dy)
            }
            "squat"->{
                for(p in listOf(90 to 15,90 to 220,90 to 360,60 to 395,350 to 25,350 to 240,350 to 360,395 to 390,190 to 409,276 to 407,125 to 430,340 to 420))pin(p.first,p.second)
                move(239,45,250,143);move(233,85,246,177);move(219,126,225,221);move(234,175,232,265)
                move(166,90,175,180);move(165,141,167,227);move(285,98,298,192);move(283,138,294,229)
                move(109,84,110,177);move(332,106,350,202);move(56,82,66,176);move(375,114,390,201)
                move(215,216,200,286,202,249);move(253,216,247,290,250,251)
                move(209,258,218,306,215,286);move(268,259,291,307,282,286)
                move(200,301,217,335);move(261,301,296,328)
                move(197,354,207,365);move(264,350,276,364)
            }
        }
        return a
    }
    companion object { fun supports(id:String)=id in setOf("pushdown","front_raise","leg_extension","bench","incline","squat") }
}
