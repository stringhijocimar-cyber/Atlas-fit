package br.com.atlasfit

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.Shader
import android.view.View
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal class MiniTrendView(private val ui:MainActivity,private val points:List<Pair<LocalDate,Double>>):View(ui) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        if(points.size<2)return
        val low=points.minOf { it.second }; val high=points.maxOf { it.second }
        val span=ChronoUnit.DAYS.between(points.first().first,points.last().first).coerceAtLeast(1)
        val pad=ui.dp(3).toFloat(); val w=(width-2*pad).coerceAtLeast(1f); val h=(height-2*pad).coerceAtLeast(1f)
        val coords=points.map { (date,value) ->
            (pad+w*(ChronoUnit.DAYS.between(points.first().first,date).toFloat()/span)) to
            (if(high==low) pad+h/2 else pad+h*(1-((value-low)/(high-low)).toFloat()))
        }
        val path=Path().apply { moveTo(coords.first().first,coords.first().second); coords.drop(1).forEach { lineTo(it.first,it.second) } }
        val area=Path(path).apply { lineTo(coords.last().first,height.toFloat());lineTo(coords.first().first,height.toFloat());close() }
        paint.style=Paint.Style.FILL
        paint.shader=LinearGradient(0f,0f,0f,height.toFloat(),0x55b6f670,0x00b6f670,Shader.TileMode.CLAMP)
        canvas.drawPath(area,paint);paint.shader=null
        paint.style=Paint.Style.STROKE;paint.strokeWidth=ui.dp(2).toFloat();paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND;paint.color=accentColor
        canvas.drawPath(path,paint)
        paint.style=Paint.Style.FILL
        canvas.drawCircle(coords.last().first,coords.last().second,pad,paint)
    }
}
