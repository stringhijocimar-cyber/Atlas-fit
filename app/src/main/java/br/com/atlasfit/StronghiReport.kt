package br.com.atlasfit

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.LinearLayout
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

internal class StronghiReport(private val ui:MainActivity) {
    private data class Metric(val key:String,val label:String,val unit:String,val daily:Boolean=false)
    private data class Series(val label:String,val unit:String,val points:List<Pair<LocalDate,Double>>,val target:Double?=null)
    private data class Week(val date:LocalDate,val strength:Int,val cardio:Int)
    private data class Snapshot(val start:LocalDate,val end:LocalDate,val body:List<Series>,val habits:List<Series>,
        val sessions:List<Session>,val weeks:List<Week>,val daily:List<JSONObject>,val assessments:List<JSONObject>,val goals:JSONObject)
    private val bodyMetrics=listOf(
        Metric("weight","Peso corporal","kg"),Metric("fat","Gordura corporal","%"),Metric("fatKg","Massa gorda","kg"),
        Metric("leanKg","Massa livre de gordura","kg"),Metric("muscle","Massa muscular","%"),Metric("skeletalKg","Músculo esquelético","kg"),
        Metric("waist","Cintura","cm"),Metric("chest","Peitoral","cm"),Metric("arm","Braço","cm"),
        Metric("visceralLevel","Gordura visceral","índice"),Metric("subcutaneousKg","Gordura subcutânea","kg"),
        Metric("subcutaneousPct","Gordura subcutânea","%"),Metric("trunkFatKg","Gordura do tronco","kg"),
        Metric("water","Água corporal","%"),Metric("waterKg","Água total","kg"),Metric("intracellularKg","Água intracelular","kg"),
        Metric("extracellularKg","Água extracelular","kg"),Metric("whr","Relação cintura-quadril",""),Metric("bmi","IMC",""),
        Metric("bmrKcal","Metabolismo basal estimado","kcal"),Metric("heartRate","Pulso da avaliação","bpm"),
        Metric("boneKg","Massa óssea estimada","kg"),Metric("proteinKg","Massa proteica estimada","kg"),Metric("musclePct","Proporção muscular","%"),
        Metric("armLeftFatKg","Gordura braço esquerdo","kg"),Metric("armRightFatKg","Gordura braço direito","kg"),
        Metric("legLeftFatKg","Gordura perna esquerda","kg"),Metric("legRightFatKg","Gordura perna direita","kg"),
        Metric("trunkMuscleKg","Músculo do tronco","kg"),Metric("armLeftMuscleKg","Músculo braço esquerdo","kg"),
        Metric("armRightMuscleKg","Músculo braço direito","kg"),Metric("legLeftMuscleKg","Músculo perna esquerda","kg"),Metric("legRightMuscleKg","Músculo perna direita","kg"))
    private val habitMetrics=listOf(Metric("calories","Energia alimentar","kcal",true),Metric("protein","Proteína","g",true),
        Metric("carbs","Carboidratos","g",true),Metric("fats","Gorduras alimentares","g",true),Metric("fiber","Fibras","g",true),
        Metric("water","Hidratação","L",true),Metric("sleep","Sono","h",true),Metric("energy","Energia percebida","0–10",true),
        Metric("mood","Humor","0–10",true),Metric("libido","Libido","0–10",true),Metric("hunger","Fome","0–10",true),
        Metric("pulse","Pulso em repouso","bpm",true),Metric("systolic","Pressão sistólica","mmHg",true),Metric("diastolic","Pressão diastólica","mmHg",true),
        Metric("palpitations","Palpitações relatadas","0–10",true),Metric("constipation","Constipação relatada","0–10",true))
    private var days=90
    private var pending:Snapshot?=null
    private fun fmt(x:Double)=((kotlin.math.round(x*10))/10).br()
    private fun valText(x:Double?,unit:String="")=x?.let { fmt(it)+(if(unit.isBlank())"" else " $unit") } ?: "—"
    private fun delta(s:Series):String {
        if(s.points.size<2)return "Sem comparação"
        val d=s.points.last().second-s.points.first().second
        return (if(d>0)"+" else "")+fmt(d)+(if(s.unit=="%")" p.p." else " "+s.unit)
    }
    private fun snapshot():Snapshot {
        val end=LocalDate.now()
        val rawBio=ui.store.assessments().filter { it.optString("date").localDate()?.let { d->d<=end }==true }
        val rawDaily=ui.store.dailyControls().filter { it.optString("date").localDate()?.let { d->d<=end }==true }
        val allSessions=ui.store.sessions().filter { it.date<=end }
        val allDates=rawBio.mapNotNull { it.optString("date").localDate() }+rawDaily.mapNotNull { it.optString("date").localDate() }+allSessions.map { it.date }
        val start=if(days==0)allDates.minOrNull()?:end else end.minusDays(days.toLong()-1)
        val bio=rawBio.filter { it.optString("date").localDate()!!>=start }
        val daily=rawDaily.filter { it.optString("date").localDate()!!>=start }
        val sessions=allSessions.filter { it.date>=start }.sortedBy { it.date }
        val goals=ui.store.controlGoals()
        val lean=goals.number("lean");val fat=goals.number("fat")
        val targetWeight=if(lean!=null && fat!=null && fat in 0.0..99.0)lean/(1-fat/100)else null
        fun series(metric:Metric):List<Series>{
            val source=if(metric.daily)daily else bio+if(metric.key in setOf("weight","waist","chest","arm"))daily else emptyList()
            val entries=source.mapNotNull { row->
                val value=row.number(metric.key)?.takeIf { it.isFinite() }?:return@mapNotNull null
                val date=row.optString("date").localDate()?:return@mapNotNull null
                val unit=if(metric.daily)metric.unit else row.optString(metric.key+"Unit",metric.unit).let { if(metric.key=="visceralLevel" && it.isBlank())"índice" else it }
                Triple(date,value,unit)
            }.groupBy { it.third }
            return entries.map { (unit,rows)->
                val points=rows.groupBy { it.first }.map { (date,values)->date to values.first().second }.sortedBy { it.first }
                val target=if(metric.daily)goals.number(metric.key) else if(unit!=metric.unit)null else when(metric.key){
                    "weight"->targetWeight;"fat"->fat;"leanKg"->lean;"fatKg"->if(targetWeight!=null && lean!=null)targetWeight-lean else null;else->null
                }
                Series(metric.label,unit,points,target)
            }
        }
        val firstWeek=TrainingPlan.monday(start)
        val groups=sessions.groupBy { TrainingPlan.monday(it.date) }
        val weeks=generateSequence(firstWeek){it.plusWeeks(1)}.takeWhile { it<=end }.take(1000).map { w->
            val records=groups[w].orEmpty()
            Week(w,records.filter(ui.store::hasStrength).map { it.date }.distinct().size,records.filter(ui.store::hasCardio).map { it.date }.distinct().size)
        }.toList()
        return Snapshot(start,end,bodyMetrics.flatMap(::series),habitMetrics.flatMap(::series),sessions,weeks,daily,bio,goals)
    }
    private fun sets(log:ExerciseLog)=if(log.rounds.isNotEmpty())log.rounds.size else log.sets?:0
    private fun maxLoad(log:ExerciseLog)= (log.rounds.mapNotNull { it.load }+listOfNotNull(log.load)).maxOrNull()
    private fun exerciseSeries(s:Snapshot,name:String):Series {
        val points=s.sessions.mapNotNull { session->
            session.logs.filter { it.name==name }.mapNotNull(::maxLoad).maxOrNull()?.let { session.date to it }
        }.groupBy { it.first }.map { (date,rows)->date to rows.maxOf { it.second } }.sortedBy { it.first }
        return Series(name,"kg",points)
    }
    private fun exerciseRows(s:Snapshot)=s.sessions.flatMap { it.logs }.groupBy { it.name }.toSortedMap()
    private fun chartCard(page:LinearLayout,s:Series,habit:Boolean=false){
        val c=ui.card(page)
        ui.line(c,s.label,17,bold=true)
        val current=s.points.last().second
        ui.line(c,if(habit)"Média: "+valText(s.points.map { it.second }.average(),s.unit) else valText(current,s.unit),23,accentColor,bold=true)
        ui.line(c,if(habit)"${s.points.size} dias registrados · último: ${valText(current,s.unit)}" else "Inicial: ${valText(s.points.first().second,s.unit)} · ${delta(s)} · ${s.points.size} leituras",13,mutedColor)
        s.target?.let { ui.line(c,"Meta cadastrada: ${valText(it,s.unit)}",13) }
        if(s.points.size>1)c.addView(TrendView(ui,s.points),LinearLayout.LayoutParams(-1,ui.dp(112)))
    }
    private fun findings(s:Snapshot):List<String>{
        val result=mutableListOf<String>()
        val sleep=s.habits.find { it.label=="Sono" }
        if(sleep!=null && sleep.target!=null && sleep.points.map { it.second }.average()<sleep.target)result.add("Sono médio abaixo da referência cadastrada. Priorize recuperação.")
        val protein=s.habits.find { it.label=="Proteína" }
        if(protein!=null && protein.target!=null && protein.points.map { it.second }.average()<protein.target)result.add("Proteína média registrada abaixo da referência. Revise a ingestão com seu profissional.")
        val lean=s.body.find { it.label=="Massa livre de gordura" && it.unit=="kg" }
        if(lean!=null && lean.points.size>=2 && lean.points.last().second<lean.points.first().second)result.add("Massa livre de gordura estimada caiu. Compare hidratação, alimentação, treino e técnica da medição.")
        val waist=s.body.find { it.label=="Cintura" && it.unit=="cm" }
        if(waist!=null && waist.points.size>=2 && waist.points.last().second<waist.points.first().second)result.add("Cintura diminuiu no período. Analise junto com força, energia e composição.")
        if(s.daily.any { (it.number("palpitations")?:0.0)>0 })result.add("Há palpitações relatadas no período. Sintomas novos ou persistentes merecem avaliação antes de intensificar o exercício.")
        if(s.daily.count { (it.number("constipation")?:0.0)>0 }>=2)result.add("Constipação relatada em mais de um dia. Procure avaliação se persistir.")
        if(s.sessions.isEmpty())result.add("Não há sessões registradas no período. Isso não comprova inatividade.")
        if(s.daily.isEmpty())result.add("Sem diário preenchido no período. Não é possível avaliar ingestão ou recuperação.")
        if(result.isEmpty())result.add("Sem tendência sinalizada pelas regras locais. Isso não confirma normalidade clínica.")
        return result
    }
    fun show(){
        val page=ui.screen("analytics","STRONGHI Analytics")
        ui.line(page,"Relatório gerencial · composição, performance e hábitos",14,mutedColor)
        val selector=ui.row(page)
        for((d,label) in listOf(30 to "30 dias",90 to "90 dias",0 to "Histórico"))ui.button(selector,label,weighted=true,primary=days==d){days=d;show()}
        val s=snapshot()
        val hero=ui.card(page,true)
        ui.line(hero,"${s.start.br()} a ${s.end.br()}",14,accentColor,bold=true)
        ui.line(hero,"${s.sessions.size} sessões · ${s.sessions.map { it.date }.distinct().size} dias ativos",22,bold=true)
        ui.line(hero,"${s.assessments.size} avaliações · ${s.daily.size} registros diários",14,mutedColor)
        ui.button(hero,"Exportar relatório PDF com gráficos",primary=true){pick(s)}
        ui.line(hero,"O PDF inclui os dados de saúde registrados no período. Compartilhe apenas com pessoas autorizadas.",12,mutedColor)
        ui.section(page,"Composição corporal · metas")
        if(s.body.isEmpty())ui.line(page,"Sem avaliações no período.",14,mutedColor)
        s.body.forEach { chartCard(page,it) }
        ui.section(page,"Frequência semanal")
        val weekCard=ui.card(page)
        for(w in s.weeks.takeLast(16)){
            ui.line(weekCard,"${w.date.br()} · força ${w.strength} d · cardio ${w.cardio} d",13)
            for((v,c) in listOf(w.strength to accentColor,w.cardio to successColor)){
                val bar=android.widget.ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal).apply {
                    max=7;progress=v;progressTintList=android.content.res.ColorStateList.valueOf(c)
                }
                weekCard.addView(bar,LinearLayout.LayoutParams(-1,ui.dp(8)))
            }
        }
        ui.line(weekCard,"Últimas 16 semanas na tela. O PDF contém todo o período selecionado.",12,mutedColor)
        ui.section(page,"Performance por exercício")
        for((name,logs) in exerciseRows(s)){
            val c=ui.card(page)
            ui.line(c,name,16,bold=true)
            ui.line(c,"${logs.size} registros · ${logs.sumOf(::sets)} séries · ${logs.sumOf { it.minutes?:0 }} min registrados",13,mutedColor)
            val p=exerciseSeries(s,name)
            if(p.points.isNotEmpty()){
                ui.line(c,"Maior carga por dia · última ${valText(p.points.last().second,"kg")}",14)
                if(p.points.size>1)c.addView(TrendView(ui,p.points),LinearLayout.LayoutParams(-1,ui.dp(100)))
            }
        }
        ui.section(page,"Nutrição, sono e saúde")
        if(s.habits.isEmpty())ui.line(page,"Nenhum indicador diário disponível.",14,mutedColor)
        s.habits.forEach { chartCard(page,it,true) }
        ui.section(page,"Pontos de atenção")
        findings(s).forEach { ui.line(ui.card(page),it,14) }
        ui.line(page,"Bioimpedância é uma estimativa. Cargas máximas registradas não equivalem a testes de força; compare exercícios, equipamentos e repetições semelhantes. Não é diagnóstico.",13,mutedColor)
        ui.button(page,"Exportar relatório PDF",primary=true){pick(s)}
        ui.button(page,"Guia do meu objetivo"){ui.openFuel()}
    }
    @Suppress("DEPRECATION")
    private fun pick(s:Snapshot){
        pending=s
        runCatching{ui.startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            type="application/pdf";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_TITLE,"STRONGHI-Analytics-${s.end}.pdf")
        },91)}.onFailure{pending=null;ui.message("Seletor de arquivos indisponível")}
    }
    fun export(uri:Uri){
        val s=pending?:snapshot();pending=null
        val ok=runCatching{
            val doc=PdfDocument()
            try{
                val pdf=ReportPaper(doc,"${s.start.br()} — ${s.end.br()}")
                pdf.heading("01  |  Resumo executivo")
                pdf.text("${s.sessions.size} sessões • ${s.sessions.map { it.date }.distinct().size} dias ativos • ${s.assessments.size} avaliações • ${s.daily.size} diários")
                pdf.text("Força: ${s.sessions.filter(ui.store::hasStrength).map { it.date }.distinct().size} dias | Cardio: ${s.sessions.filter(ui.store::hasCardio).map { it.date }.distinct().size} dias")
                pdf.text("Séries registradas: ${s.sessions.flatMap { it.logs }.sumOf(::sets)} | Tempo de sessões com duração informada: ${s.sessions.sumOf { it.durationSeconds?:0L }/60} min")
                pdf.text("Metas são editáveis e não constituem prescrição. Comparações consideram apenas o período e a unidade registrada.")
                pdf.heading("02  |  Composição corporal")
                if(s.body.isEmpty())pdf.text("Sem avaliações no período.")
                pdf.table(listOf("Indicador","Inicial","Atual","Variação","Meta"),s.body.map{listOf(it.label+" ("+it.unit+")",fmt(it.points.first().second),fmt(it.points.last().second),delta(it),it.target?.let(::fmt)?:"—")},floatArrayOf(184f,76f,76f,90f,93f))
                s.body.filter { it.points.size>1 }.forEach { pdf.chart(it.label,it.unit,it.points,it.target) }
                pdf.heading("03  |  Frequência e performance")
                pdf.text("Dias com registros por semana. Força e cardio podem ocorrer no mesmo dia.")
                s.weeks.chunked(13).forEach { w->
                    pdf.bars("Frequência semanal",w.map { it.date.br().take(5) },w.map { it.strength },w.map { it.cardio })
                }
                val rows=exerciseRows(s)
                pdf.table(listOf("Exercício","Registros","Séries","Carga máx.","Minutos"),rows.map{(name,logs)->listOf(name,logs.size.toString(),logs.sumOf(::sets).toString(),valText(logs.mapNotNull(::maxLoad).maxOrNull(),"kg"),logs.sumOf { it.minutes?:0 }.toString())},floatArrayOf(219f,65f,65f,100f,70f))
                rows.keys.forEach { name->val p=exerciseSeries(s,name);if(p.points.size>1)pdf.chart("Carga registrada — "+name,p.unit,p.points,null) }
                pdf.heading("04  |  Nutrição, recuperação e saúde")
                pdf.text("Médias calculadas apenas sobre dias preenchidos; ausência de dados não é zero.")
                pdf.table(listOf("Indicador","Média","Último","Registros","Meta"),s.habits.map{listOf(it.label+" ("+it.unit+")",fmt(it.points.map { p->p.second }.average()),fmt(it.points.last().second),it.points.size.toString(),it.target?.let(::fmt)?:"—")},floatArrayOf(184f,76f,76f,90f,93f))
                s.habits.filter { it.points.size>1 }.forEach { pdf.chart(it.label,it.unit,it.points,it.target) }
                pdf.heading("05  |  Tendências e pontos de atenção")
                findings(s).forEach { pdf.text("• "+it) }
                pdf.text("A análise é educacional, baseada em regras, e não substitui avaliação médica, nutricional ou de educação física.")
                pdf.heading("06  |  Histórico de treinamento")
                if(s.sessions.isEmpty())pdf.text("Nenhum treino registrado.")
                for(session in s.sessions){
                    pdf.subheading(session.date.br()+" — "+ui.store.workoutTitle(session.workout,session.full,session.date))
                    pdf.table(listOf("Exercício","Séries","Carga máx.","Reps / min"),session.logs.map{log->listOf(log.name,sets(log).toString(),valText(maxLoad(log),"kg"),if(log.minutes!=null)"${log.minutes} min" else log.rounds.mapNotNull { it.reps }.take(12).joinToString("/").ifBlank{log.reps?.toString()?:"—"})},floatArrayOf(236f,65f,105f,113f))
                }
                pdf.heading("07  |  Histórico de avaliações")
                for(entry in s.assessments){
                    pdf.subheading(entry.optString("date").localDate()?.br().orEmpty()+" · "+entry.optString("source").take(100))
                    val values=bodyMetrics.mapNotNull { metric->entry.number(metric.key)?.let { value->listOf(metric.label,valText(value,entry.optString(metric.key+"Unit",metric.unit))) } }
                    pdf.table(listOf("Indicador","Valor registrado"),values,floatArrayOf(335f,184f))
                }
                pdf.heading("08  |  Registros diários")
                for(entry in s.daily.sortedBy { it.optString("date") }){
                    pdf.subheading(entry.optString("date").localDate()?.br().orEmpty())
                    val values=habitMetrics.mapNotNull { metric->entry.number(metric.key)?.let { listOf(metric.label,valText(it,metric.unit)) } }
                    pdf.table(listOf("Indicador","Valor registrado"),values,floatArrayOf(335f,184f))
                }
                pdf.text("Notas livres, fotos e medicações relatadas não são exportadas neste relatório. Dados privados; compartilhe com critério.")
                pdf.finish()
                requireNotNull(ui.contentResolver.openOutputStream(uri)).use { doc.writeTo(it) }
            }finally{doc.close()}
        }.isSuccess
        ui.message(if(ok)"Relatório STRONGHI exportado" else "Não foi possível gerar o relatório")
    }

    private class ReportPaper(private val doc:PdfDocument,private val period:String){
        private val ink=Color.rgb(22,32,45);private val muted=Color.rgb(83,96,110);private val green=Color.rgb(63,124,34);private val teal=Color.rgb(20,116,114)
        private val p=Paint(Paint.ANTI_ALIAS_FLAG);private var page:PdfDocument.Page?=null;private var n=0;private var y=0f
        private val canvas:Canvas get()=requireNotNull(page).canvas
        private fun style(size:Float,color:Int,bold:Boolean=false){p.textSize=size;p.color=color;p.style=Paint.Style.FILL;p.typeface=if(bold)Typeface.create("sans-serif",Typeface.BOLD)else Typeface.create("sans-serif",Typeface.NORMAL)}
        private fun textAt(s:String,x:Float,y:Float,size:Float=10f,color:Int=ink,bold:Boolean=false){style(size,color,bold);canvas.drawText(s,x,y,p)}
        private fun rect(x:Float,y:Float,w:Float,h:Float,color:Int){p.color=color;p.style=Paint.Style.FILL;canvas.drawRect(x,y,x+w,y+h,p)}
        private fun line(x:Float,y:Float,x2:Float,y2:Float,color:Int,width:Float=1f){p.color=color;p.strokeWidth=width;p.style=Paint.Style.STROKE;canvas.drawLine(x,y,x2,y2,p);p.style=Paint.Style.FILL}
        private fun newPage(){
            finishPage();n++;page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,n).create())
            rect(0f,0f,595f,76f,ink);rect(0f,76f,595f,4f,Color.rgb(199,255,74))
            textAt("STRONGHI",38f,34f,24f,Color.WHITE,true);textAt("ANALYTICS  /  PERFORMANCE & SAÚDE",38f,56f,10f,Color.WHITE)
            textAt(period,38f,101f,10f,muted);y=124f
        }
        private fun finishPage(){page?.let{line(38f,800f,557f,800f,Color.LTGRAY);textAt("STRONGHI  ·  Dados pessoais / uso privado",38f,818f,9f,muted);textAt("Pág. $n",515f,818f,9f,muted);doc.finishPage(it)};page=null}
        fun finish(){finishPage()}
        private fun ensure(h:Float){if(page==null || y+h>782f)newPage()}
        private fun wrap(s:String,width:Float,size:Float,bold:Boolean=false):List<String>{
            style(size,ink,bold)
            val result=mutableListOf<String>()
            for(paragraph in s.split('\n')){
                var rest=paragraph.trim()
                if(rest.isEmpty()){result.add("");continue}
                while(rest.isNotEmpty()){
                    val count=p.breakText(rest,true,width,null).coerceAtLeast(1)
                    val end=if(count<rest.length)rest.lastIndexOf(' ',count-1).takeIf{it>0}?:count else count
                    result.add(rest.take(end));rest=rest.drop(end).trimStart()
                }
            }
            return result
        }
        fun heading(s:String){ensure(48f);rect(38f,y,4f,21f,green);textAt(s,49f,y+16f,15f,ink,true);y+=32f}
        fun subheading(s:String){val lines=wrap(s,519f,12f,true);ensure(16f*lines.size+30f);lines.forEach{textAt(it,38f,y+12f,12f,ink,true);y+=16f};y+=4f}
        fun text(s:String){for(l in wrap(s,519f,11f)){ensure(16f);textAt(l,38f,y+11f,11f);y+=16f};y+=6f}
        fun table(headers:List<String>,rows:List<List<String>>,widths:FloatArray){
            if(rows.isEmpty())return
            fun row(values:List<String>,header:Boolean,alt:Boolean):Float{
                val cells=values.mapIndexed{i,v->wrap(v,widths[i]-10,if(header)9f else 9.5f,header)}
                val h=(cells.maxOfOrNull { it.size }?:1)*13f+10f
                if(!header && (page==null || y+h>782f)){newPage();row(headers,true,false)}
                else ensure(h)
                rect(38f,y,519f,h,if(header)ink else if(alt)Color.rgb(242,246,249) else Color.WHITE)
                var x=38f
                cells.forEachIndexed{i,ls->ls.forEachIndexed{j,l->textAt(l,x+5,y+15+j*13,if(header)9f else 9.5f,if(header)Color.WHITE else ink,header)};x+=widths[i]}
                y+=h;return h
            }
            ensure(66f);row(headers,true,false)
            rows.forEachIndexed{i,r->row(r,false,i%2==0)};y+=12f
        }
        fun chart(label:String,unit:String,points:List<Pair<LocalDate,Double>>,target:Double?){
            if(points.size<2)return
            val labels=wrap(label,509f,11f,true);ensure(190f+labels.size*14)
            labels.forEach{textAt(it,38f,y+11f,11f,ink,true);y+=14}
            val left=95f;val right=545f;val top=y+17f;val bottom=y+127f
            val values=points.map{it.second}+listOfNotNull(target)
            var low=values.minOrNull()!!;var high=values.maxOrNull()!!
            if(high==low){low-=.5;high+=.5}
            val span=ChronoUnit.DAYS.between(points.first().first,points.last().first).coerceAtLeast(1)
            fun x(d:LocalDate)=left+(right-left)*ChronoUnit.DAYS.between(points.first().first,d).toFloat()/span.toFloat()
            fun py(v:Double)=bottom-(bottom-top)*((v-low)/(high-low)).toFloat()
            for(i in 0..4){val v=low+(high-low)*i/4;val pos=py(v);line(left,pos,right,pos,Color.rgb(222,229,233));textAt(String.format(java.util.Locale.forLanguageTag("pt-BR"),"%.1f",v),40f,pos+3,9f,muted)}
            if(target!=null){val yy=py(target);line(left,yy,right,yy,teal,1.3f)}
            val path=Path();points.forEachIndexed{i,pt->if(i==0)path.moveTo(x(pt.first),py(pt.second))else path.lineTo(x(pt.first),py(pt.second))}
            p.style=Paint.Style.STROKE;p.color=green;p.strokeWidth=2.2f;canvas.drawPath(path,p);p.style=Paint.Style.FILL
            p.color=green;points.forEach{canvas.drawCircle(x(it.first),py(it.second),2.2f,p)}
            textAt(points.first().first.br(),left,bottom+15,9f,muted);textAt(points.last().first.br(),right-58,bottom+15,9f,muted)
            textAt("Unidade: $unit  ·  ${points.size} registros"+if(target!=null)"  ·  linha azul: meta" else "",38f,bottom+32f,9f,muted)
            y=bottom+47
        }
        fun bars(label:String,labels:List<String>,a:List<Int>,b:List<Int>){
            if(labels.isEmpty())return
            ensure(175f);textAt(label,38f,y+13f,12f,ink,true)
            val top=y+26;val bottom=y+120;val left=62f;val width=485f/labels.size
            for(v in 0..7){val yy=bottom-(bottom-top)*v/7;line(left,yy,547f,yy,Color.rgb(229,233,238));textAt(v.toString(),40f,yy+3,8f,muted)}
            labels.forEachIndexed{i,l->
                val x=left+i*width+width*.12f;val h1=(bottom-top)*a[i]/7;val h2=(bottom-top)*b[i]/7
                rect(x,bottom-h1,width*.32f,h1,green);rect(x+width*.35f,bottom-h2,width*.32f,h2,teal)
                textAt(l,x,bottom+12,8f,muted)
            }
            rect(38f,bottom+24,10f,8f,green);textAt("Força",52f,bottom+32,9f,muted)
            rect(111f,bottom+24,10f,8f,teal);textAt("Cardio",125f,bottom+32,9f,muted)
            y=bottom+47
        }
    }
}
