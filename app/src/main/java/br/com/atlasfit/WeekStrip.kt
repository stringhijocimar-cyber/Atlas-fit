package br.com.atlasfit

import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate

/** One shared weekly selector for the dashboard and calendar. */
internal object WeekStrip {
    fun show(ui:MainActivity,parent:LinearLayout,start:LocalDate,selected:LocalDate?,onDay:(LocalDate)->Unit) {
        val row=ui.row(parent)
        val today=LocalDate.now()
        val recorded=ui.store.sessions().map{it.date}.toSet()
        for(offset in 0..6) {
            val date=start.plusDays(offset.toLong())
            val done=date in recorded
            val planned=ui.store.planned(date)!=null
            val selectedDay=date==selected
            val status=if(done)"Registrado" else if(planned)"Programado" else "Descanso"
            val tile=LinearLayout(ui).apply{
                orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER
                setPadding(0,ui.dp(5),0,ui.dp(5))
                isFocusable=true;isSelected=selectedDay
                contentDescription="${date.br()}: $status"+if(date==today)" · hoje" else ""
                background=ui.surface(if(selectedDay)0xff2b3e2a.toInt() else panelColor,14,if(selectedDay)accentColor else null)
                setOnClickListener{onDay(date)}
            }
            row.addView(tile,LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=ui.dp(2)})
            ui.line(tile,listOf("S","T","Q","Q","S","S","D")[offset],11,mutedColor)
            val dot=TextView(ui).apply{
                text=date.dayOfMonth.toString();textSize=14f;gravity=Gravity.CENTER
                typeface=Typeface.DEFAULT_BOLD
                setTextColor(if(done)backgroundColor else if(planned)accentColor else mutedColor)
                background=ui.surface(if(done)accentColor else 0xff29373c.toInt(),18,if(date==today)accentColor else null)
                importantForAccessibility=android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            tile.addView(dot,LinearLayout.LayoutParams(ui.dp(29),ui.dp(29)))
            ui.line(tile,if(done)"✓" else if(planned)"•" else "–",12,if(done)successColor else if(planned)accentColor else mutedColor,bold=true)
        }
    }
}
