package br.com.atlasfit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.view.View
import java.io.IOException
import kotlin.math.min
import kotlin.math.hypot

internal class ExerciseArt(
    context: Context,
    private var asset: String,
    private var frameCount: Int = 1,
    firstFrame: Int = 0
) : View(context) {
    private var separateFrames:List<String>?=null
    fun setSequence(assetPath:String,count:Int,paths:List<String>?=null){
        require(count>0 && (paths==null || paths.size==count))
        asset=assetPath;frameCount=count;separateFrames=paths;frame=0;invalidate()
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val target = RectF()
    private val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    var visualGuide: VisualGuide? = null
        set(value) { field=value;invalidate() }
    var frame: Int = firstFrame
        set(value) {
            require(value in 0 until frameCount)
            if (field == value) return
            field = value
            invalidate()
        }

    init {
        background = GradientDrawable().apply {
            setColor(0xff15202f.toInt())
            cornerRadius = 12 * resources.displayMetrics.density
        }
        clipToOutline = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val sample = if (min(width, height) <= 220) 2 else 1
        val bitmap = load(sample)
        if(bitmap==null) {
            paint.color=0xffaab7c7.toInt();paint.textAlign=Paint.Align.CENTER
            paint.textSize=(width*.085f).coerceIn(11f,24f)
            canvas.drawText("GUIA",width/2f,height/2f-3f,paint)
            canvas.drawText("TEXTUAL",width/2f,height/2f+paint.textSize+4f,paint)
            paint.textAlign=Paint.Align.LEFT;return
        }
        val cellWidth = if(separateFrames==null)bitmap.width / frameCount else bitmap.width
        val ratio = min(width / cellWidth.toFloat(), height / bitmap.height.toFloat())
        val drawWidth = cellWidth * ratio
        val drawHeight = bitmap.height * ratio
        val left = (width - drawWidth) / 2
        val top = (height - drawHeight) / 2
        val cell=if(separateFrames==null)frame else 0
        source.set(cell * cellWidth, 0, (cell + 1) * cellWidth, bitmap.height)
        target.set(left, top, left + drawWidth, top + drawHeight)
        canvas.drawBitmap(bitmap, source, target, paint)
        visualGuide?.let { drawGuide(canvas,it) }
    }

    private fun drawGuide(canvas:Canvas,guide:VisualGuide) {
        val density=resources.displayMetrics.density
        val radius=min(12f*density,target.width()*.065f)
        val dark=0xff0c141e.toInt()
        val colors=intArrayOf(0xff61dcc4.toInt(),0xffc8fc49.toInt())
        fun px(p:CuePoint)=target.left+target.width()*p.x/100f
        fun py(p:CuePoint)=target.top+target.height()*p.y/100f
        fun stroke(color:Int,width:Float){
            cuePaint.style=Paint.Style.STROKE;cuePaint.color=color
            cuePaint.strokeWidth=width;cuePaint.strokeCap=Paint.Cap.ROUND
            cuePaint.strokeJoin=Paint.Join.ROUND
        }
        fun fill(color:Int){cuePaint.style=Paint.Style.FILL;cuePaint.color=color}
        canvas.save();canvas.clipRect(target)
        // A direction arrow is shown only on the starting pose, never on a static hold.
        if(frame==0)guide.direction?.let { a ->
            val x=px(a.start);val y=py(a.start);val ex=px(a.end);val ey=py(a.end)
            val dx=ex-x;val dy=ey-y;val len=hypot(dx,dy)
            if(len>radius){
                val ux=dx/len;val uy=dy/len;val head=min(radius,len*.38f)
                val path=Path().apply{
                    moveTo(x,y);lineTo(ex,ey)
                    moveTo(ex-head*ux-head*.52f*uy,ey-head*uy+head*.52f*ux)
                    lineTo(ex,ey);lineTo(ex-head*ux+head*.52f*uy,ey-head*uy-head*.52f*ux)
                }
                stroke(dark,5f*density);canvas.drawPath(path,cuePaint)
                stroke(colors[1],2.5f*density);canvas.drawPath(path,cuePaint)
            }
        }
        val padding=radius+2f*density
        val placed=mutableListOf<Pair<Float,Float>>()
        guide.cues.forEachIndexed { index,cue ->
            val point=cue.anchors[frame];val x=px(point);val y=py(point)
            val offset=radius*2.5f
            val prefer=if(index==0)-1f else 1f
            val candidates=listOf(prefer to -1f,prefer to 1f,-prefer to -1f,-prefer to 1f,0f to -1f,0f to 1f)
            val labels=candidates.map{(sx,sy)->
                (x+sx*offset).coerceIn(target.left+padding,target.right-padding) to
                    (y+sy*offset*.65f).coerceIn(target.top+padding,target.bottom-padding)
            }
            val (bx,by)=labels.firstOrNull{(cx,cy)->
                placed.all{(lx,ly)->hypot(cx-lx,cy-ly)>radius*2.5f} &&
                    hypot(cx-x,cy-y)>radius*1.3f
            }?:labels.first()
            placed.add(bx to by)
            val color=colors[index%colors.size]
            stroke(dark,4f*density);canvas.drawLine(x,y,bx,by,cuePaint)
            stroke(color,1.7f*density);canvas.drawLine(x,y,bx,by,cuePaint)
            fill(dark);canvas.drawCircle(x,y,4f*density,cuePaint)
            fill(color);canvas.drawCircle(x,y,2.4f*density,cuePaint)
            fill(dark);canvas.drawCircle(bx,by,radius+2f*density,cuePaint)
            fill(color);canvas.drawCircle(bx,by,radius,cuePaint)
            fill(dark);cuePaint.typeface=Typeface.DEFAULT_BOLD
            cuePaint.textAlign=Paint.Align.CENTER;cuePaint.textSize=radius*1.28f
            canvas.drawText((index+1).toString(),bx,by-(cuePaint.ascent()+cuePaint.descent())/2f,cuePaint)
        }
        canvas.restore()
    }

    private fun load(sample: Int): Bitmap? {
        val path=separateFrames?.getOrNull(frame) ?: asset
        val key = "$path/$sample"
        cache.get(key)?.let { return it }
        return try {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                })
            }?.also { cache.put(key, it) }
        } catch (_: IOException) {
            null
        }
    }

    companion object {
        private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
        }

        fun phase(context: Context, guide: ExerciseGuide, end: Boolean = false):ExerciseArt {
            val path=ExerciseVisuals.asset(context,guide)
            val art=ExerciseArt(context,path,2)
            art.setSequence(path,2,ExerciseVisuals.enhanced(context,guide.id))
            art.frame=if(end)1 else 0
            return art
        }
    }
}
