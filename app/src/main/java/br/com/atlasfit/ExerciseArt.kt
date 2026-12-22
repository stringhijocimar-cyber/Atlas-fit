package br.com.atlasfit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.view.View
import java.io.IOException
import kotlin.math.min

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
