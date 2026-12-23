package br.com.atlasfit

import android.content.res.ColorStateList
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

internal class SheetProgress(private val ui:MainActivity,parent:LinearLayout){
    private val label=ui.line(parent,"",14,accentColor,bold=true)
    private val bar=ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal).apply{
        max=100;progressBackgroundTintList=ColorStateList.valueOf(outlineColor)
    }
    private val status:TextView
    init{
        parent.addView(bar,LinearLayout.LayoutParams(-1,ui.dp(9)).apply{bottomMargin=ui.dp(6)})
        status=ui.line(parent,"",12,mutedColor)
    }
    fun update(budget:SheetBudget,count:Int){
        label.text="Tempo estimado · ${budget.planned}/${budget.limit} min · $count exercícios"
        bar.progress=budget.percent
        val color=if(budget.over)0xffe9bd6b.toInt() else successColor
        bar.progressTintList=ColorStateList.valueOf(color)
        status.text=budget.text;status.setTextColor(color)
        bar.contentDescription=label.text
    }
}
