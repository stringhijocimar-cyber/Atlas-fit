package br.com.atlasfit

import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import java.io.File
import java.time.LocalDate

internal class InsightsScreen(private val ui: MainActivity) {
    private data class Metric(val key: String, val label: String, val unit: String)
    private val metrics = listOf(Metric("weight","Peso","kg"),Metric("fat","Gordura corporal","%"),Metric("fatKg","Massa gorda","kg"),
        Metric("leanKg","Massa magra","kg"),Metric("skeletalKg","Músculo esquelético","kg"),Metric("visceralLevel","Gordura visceral","índice"),
        Metric("waist","Cintura","cm"),Metric("chest","Peitoral","cm"),Metric("arm","Braço","cm"),Metric("subcutaneousKg","Gordura subcutânea","kg"))
    private fun points(key: String): List<Pair<LocalDate,Double>> {
        val combined = ui.store.assessments() + if (key in setOf("weight","waist","chest","arm")) ui.store.dailyControls() else emptyList()
        return combined.mapNotNull { row -> row.optString("date").localDate()?.let { d -> row.number(key)?.let { d to it } } }
            .groupBy { it.first }.map { (d,rows) -> d to rows.first().second }.sortedBy { it.first }
    }
    private fun rounded(v:Double) = (kotlin.math.round(v*10)/10).br()
    fun overview(page:LinearLayout) {
        val goals = ui.store.controlGoals()
        ui.section(page,"Composição corporal")
        val keyMetrics = listOf("weight","fat","leanKg","visceralLevel")
        for (pair in keyMetrics.chunked(2)) {
            val row=ui.row(page)
            for (key in pair) {
                val metric=metrics.first { it.key==key }
                val column=LinearLayout(ui).apply {
                    orientation=LinearLayout.VERTICAL
                    setPadding(ui.dp(12),ui.dp(10),ui.dp(12),ui.dp(10))
                    background=ui.surface(panelColor,20,outlineColor)
                }
                row.addView(column,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(ui.dp(3),ui.dp(4),ui.dp(3),ui.dp(4)) })
                val p=points(key)
                val latest=p.lastOrNull()
                ui.line(column,metric.label,12,mutedColor)
                ui.line(column,latest?.let { rounded(it.second) } ?: "—",29,bold=true).apply {
                    typeface=android.graphics.Typeface.create("sans-serif-black",android.graphics.Typeface.NORMAL)
                    setPadding(0,0,0,0)
                }
                ui.line(column,metric.unit,12,mutedColor)
                if(p.size>1) {
                    val delta=p.last().second-p.first().second
                    ui.line(column,"${if(delta>0) "+" else ""}${rounded(delta)} ${if(key=="fat") "p.p." else metric.unit}",13,accentColor,bold=true)
                    column.addView(MiniTrendView(ui,p.takeLast(12)),LinearLayout.LayoutParams(-1,ui.dp(40)))
                } else {
                    ui.line(column,latest?.first?.br() ?: "Sem registro",12,mutedColor)
                    column.addView(android.view.View(ui),LinearLayout.LayoutParams(-1,ui.dp(40)))
                }
            }
        }
        val goalPanel = ui.card(page)
        ui.line(goalPanel,"Metas corporais",19,bold=true)
        for ((key,goalKey,label) in listOf(Triple("fat","fat","Gordura corporal (%)"),Triple("leanKg","lean","Massa magra (kg)"))) {
            val p = points(key)
            val goal = goals.number(goalKey)
            ui.line(goalPanel,"$label · ${p.lastOrNull()?.let { rounded(it.second) } ?: "—"} → ${goal?.let { rounded(it) } ?: "Definir"}",14)
            if (p.isNotEmpty() && goal != null && goal != p.first().second) {
                val value = ((p.last().second-p.first().second)/(goal-p.first().second)*100).coerceIn(0.0,100.0)
                val bar = android.widget.ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal).apply {
                    max=100; progress=value.toInt(); progressTintList=android.content.res.ColorStateList.valueOf(successColor)
                }
                goalPanel.addView(bar,LinearLayout.LayoutParams(-1,ui.dp(12)))
                ui.line(goalPanel,"${rounded(value)}% desde a primeira leitura",12,mutedColor)
            }
        }
        val week=TrainingPlan.monday(LocalDate.now())
        val now=LocalDate.now()
        val sessions=ui.store.sessions().filter { it.date in week..now }
        val strength=sessions.filter { it.workout in TrainingPlan.gym || (it.workout == Workout.PERSONAL && ui.store.items(it).any { ex -> !ex.cardio }) }.map { it.date }.distinct().size
        val cardio=sessions.filter { it.workout in listOf(Workout.CARDIO, Workout.PESOS) || (it.workout == Workout.PERSONAL && ui.store.items(it).any { ex -> ex.cardio }) }.map { it.date }.distinct().size
        val activity=ui.card(page)
        ui.line(activity,"Semana atual",19,bold=true)
        val strip=ui.row(activity)
        for (offset in 0..6) {
            val date=week.plusDays(offset.toLong())
            val done=sessions.any { it.date==date }
            val day=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL; gravity=android.view.Gravity.CENTER }
            strip.addView(day,LinearLayout.LayoutParams(0,-2,1f))
            ui.line(day,listOf("S","T","Q","Q","S","S","D")[offset],11,mutedColor)
            val dot=android.widget.TextView(ui).apply {
                text=if(done) "✓" else if(date==now) "•" else "–"
                textSize=15f; gravity=android.view.Gravity.CENTER
                setTextColor(if(done) backgroundColor else mutedColor)
                background=ui.surface(if(done) accentColor else 0xff29373c.toInt(),14,if(date==now) accentColor else null)
                contentDescription="${date.br()}: ${if(done) "treino registrado" else "sem treino registrado"}"
            }
            day.addView(dot,LinearLayout.LayoutParams(ui.dp(29),ui.dp(29)))
        }
        ui.line(activity,"Musculação: $strength/3 dias  ·  Condomínio: $cardio/2 dias",14)
        val today=ui.store.dailyControls().firstOrNull { it.optString("date")==now.toString() }
        ui.line(activity,if(today==null) "Registro diário ainda não preenchido." else "Registro diário disponível.",13,mutedColor)
    }
    fun reportPicker() { pick(83,"application/pdf",true) }
    fun homeSummary(page:LinearLayout) {
        val card = ui.card(page, highlighted=true)
        ui.line(card,"Painel de evolução",20,bold=true)
        for (metric in metrics.take(4)) {
            val p = points(metric.key)
            if (p.isNotEmpty()) ui.line(card,"${metric.label}: ${rounded(p.last().second)} ${metric.unit}",15)
        }
        ui.button(card,"Dashboard completo",primary=true) { show() }
    }
    fun show() {
        val page=ui.screen("insights","Dashboard")
        ui.line(page,"Dados registrados no aparelho. Não é diagnóstico; compare avaliações em condições semelhantes.",14,mutedColor)
        val goals=ui.store.controlGoals()
        val fat=goals.number("fat")
        val lean=goals.number("lean")
        val targetWeight=if(fat!=null && lean!=null && fat<100) lean/(1-fat/100) else null
        ui.section(page,"Planejado × realizado")
        val stages=ui.card(page)
        for ((key,label) in listOf("stage1" to "Etapa 1","stage2" to "Etapa 2","fat" to "Objetivo avançado")) {
            val target=goals.number(key)
            val actual=points("fat").lastOrNull()?.second
            ui.line(stages,"$label · ${target?.let { rounded(it)+"%" } ?: "Definir"} · ${if (actual!=null && target!=null && actual<=target) "atingido na última leitura" else "em acompanhamento"}",15)
        }
        ui.line(stages,"0–30 dias: rotina; 30–90 dias: consistência; depois: reavaliar composição e força. Sem prazo obrigatório.",13,mutedColor)
        for (metric in metrics) {
            val p=points(metric.key)
            if(p.isEmpty())continue
            val panel=ui.card(page)
            val first=p.first(); val last=p.last()
            ui.line(panel,metric.label,17,bold=true)
            ui.line(panel,"${rounded(last.second)} ${metric.unit} · ${last.first.br()}",20,accentColor,bold=true)
            val change=last.second-first.second
            ui.line(panel,"Inicial: ${rounded(first.second)} · variação: ${if(change>0) "+" else ""}${rounded(change)} ${if(metric.unit=="%") "p.p." else metric.unit}",14,mutedColor)
            val target=when(metric.key) { "fat"->fat; "leanKg"->lean; "weight"->targetWeight; "fatKg"->if(targetWeight!=null && lean!=null) targetWeight-lean else null; else->null }
            if(target!=null) {
                ui.line(panel,"Meta: ${rounded(target)} ${metric.unit} · diferença: ${rounded(target-last.second)}",14)
                if(metric.key!="weight" && target!=first.second) {
                    val progress=((last.second-first.second)/(target-first.second)*100).coerceIn(0.0,100.0)
                    ui.line(panel,"Progresso desde a primeira leitura: ${rounded(progress)}%",14,accentColor)
                }
            }
            if(p.size>1) panel.addView(TrendView(ui,p),LinearLayout.LayoutParams(-1,ui.dp(100)))
        }
        ui.section(page,"Desempenho muscular · últimos 7 dias")
        val sessions=ui.store.sessions().filter { it.date in LocalDate.now().minusDays(6)..LocalDate.now() }
        val groups=listOf("Peitoral" to listOf("Fly pegada neutra","Supino convergente neutro","Supino barra banco inclinado","Supino reto barra"),
            "Ombros" to listOf("Desenvolvimento máquina","Elevação frontal halter","Fly inverso"),
            "Costas" to Workout.C.exercises.take(4).map { it.name },
            "Pernas" to Workout.B.exercises.filterNot { it.cardio }.map { it.name },
            "Bíceps" to Workout.C.exercises.filter { it.name.startsWith("Rosca") }.map { it.name },
            "Tríceps" to Workout.A.exercises.filter { it.name.startsWith("Tríceps") }.map { it.name })
        for((name,exercises) in groups) {
            val logs=sessions.flatMap { it.logs }.filter { it.name in exercises }
            val days=sessions.filter { s -> s.logs.any { it.name in exercises } }.map { it.date }.distinct()
            val sets=logs.sumOf { if(it.rounds.isNotEmpty())it.rounds.size else it.sets ?: 0 }
            val volume=logs.sumOf { it.rounds.sumOf { r -> (r.load ?: 0.0)*(r.reps ?: 0) } }
            val panel=ui.card(page)
            ui.line(panel,name,18,bold=true)
            ui.line(panel,"${days.size} dias · $sets séries registradas",15)
            ui.line(panel,"Volume externo nas séries detalhadas: ${rounded(volume)} kg×rep",13,mutedColor)
            days.maxOrNull()?.let { ui.line(panel,"Último estímulo: ${it.br()}",13,mutedColor) }
        }
        ui.line(page,"Grupos primários aproximados; séries sem registro não são estimadas. Volume não compara exercícios ou máquinas diferentes.",13,mutedColor)
        ui.section(page,"Tendências e recuperação")
        val daily=ui.store.dailyControls().filter { it.optString("date").localDate()?.let { d -> d in LocalDate.now().minusDays(6)..LocalDate.now() } == true }
        val panel=ui.card(page)
        val sleep=daily.mapNotNull { it.number("sleep") }
        if(sleep.isNotEmpty()) ui.line(panel,"Sono médio registrado: ${rounded(sleep.average())} h (${sleep.size} dias).",15)
        if(sleep.isNotEmpty() && goals.number("sleep")?.let { sleep.average()<it }==true) ui.line(panel,"Sono abaixo da referência cadastrada: atenção à recuperação.",14,mutedColor)
        if(daily.any { (it.number("palpitations") ?: 0.0)>0 }) ui.line(panel,"Palpitações registradas: procure avaliação médica antes de intensificar o treino.",15)
        if(daily.count { (it.number("constipation") ?: 0.0)>0 }>=2) ui.line(panel,"Constipação em mais de um dia registrado: converse com seu médico se persistir.",15)
        val waist=points("waist"); val weight=points("weight")
        if(waist.size>=2 && weight.size>=2 && waist.last().second<waist.first().second) ui.line(panel,"Cintura menor em relação à primeira medida. Observe também força e massa magra.",14)
        val mass=points("leanKg")
        if(mass.size>=2 && mass.last().second<mass.first().second) ui.line(panel,"Massa magra estimada menor: revise condições de medição, alimentação e recuperação.",14)
        ui.line(panel,"Tendências são regras locais, não IA clínica. Dados ausentes não significam normalidade.",13,mutedColor)
        ui.button(page,"Galeria privada de fotos") { photos() }
        ui.button(page,"Exportar relatório PDF") { pick(83,"application/pdf",true) }
    }
    fun choosePlan(date:LocalDate, done:()->Unit) {
        val values=listOf("DEFAULT","REST","A","B","C","CARDIO","PESOS")
        val labels=arrayOf("Agenda original","Descanso","Ficha A","Ficha B","Ficha C","Cardio","Cardio e pesos")
        AlertDialog.Builder(ui).setTitle("Agenda · ${date.br()}").setItems(labels) { _,i ->
            if(ui.store.setPlan(date,values[i]))done() else ui.message("Falha ao salvar")
        }.setNegativeButton("Cancelar",null).show()
    }
    private val photoDir get()=File(ui.filesDir,"progressPhotos").apply { mkdirs() }
    private var photoDate=LocalDate.now()
    private val photoAngles=listOf("Frente","Perfil","Costas")
    fun photos() {
        val page=ui.screen("photos","Galeria privada",::show)
        ui.line(page,"Fotos copiadas para armazenamento interno. Não são publicadas nem incluídas no backup JSON. Guarde os originais.",14,mutedColor)
        ui.button(page,"Data: ${photoDate.br()}") { ui.pickDate(photoDate) { if(it<=LocalDate.now()) { photoDate=it; photos() } } }
        photoAngles.forEachIndexed { i, label ->
            ui.button(page,"Importar $label") { pick(80+i,"image/*",false) }
            val files=photoDir.listFiles()?.filter { it.name.endsWith("-$i.jpg") }?.sortedBy { it.name }.orEmpty()
            if(files.isNotEmpty()) {
                val panel=ui.card(page)
                ui.line(panel,"$label · primeira × última",17,bold=true)
                val row=ui.row(panel)
                listOf(files.first(),files.last()).distinct().forEach { file ->
                    val column=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL }
                    row.addView(column,LinearLayout.LayoutParams(0,-2,1f))
                    val bmp=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply { inSampleSize=2 })
                    if(bmp!=null) column.addView(ImageView(ui).apply { setImageBitmap(bmp); scaleType=ImageView.ScaleType.FIT_CENTER },LinearLayout.LayoutParams(-1,ui.dp(210)))
                    ui.line(column,file.name.take(10).localDate()?.br().orEmpty(),13)
                    ui.button(column,"Excluir",compact=true) { AlertDialog.Builder(ui).setMessage("Excluir esta foto local?").setNegativeButton("Cancelar",null).setPositiveButton("Excluir") { _,_ -> file.delete(); photos() }.show() }
                }
                ui.line(panel,"${files.size} fotos guardadas neste ângulo.",13,mutedColor)
            }
        }
    }
    @Suppress("DEPRECATION")
    private fun pick(request:Int,mime:String,create:Boolean) {
        runCatching { ui.startActivityForResult(Intent(if(create)Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type=mime
            if(create)putExtra(Intent.EXTRA_TITLE,"atlas-fit-relatorio.pdf")
        },request) }.onFailure { ui.message("Seletor indisponível") }
    }
    fun document(request:Int,uri:Uri) {
        if(request==83) { exportPdf(uri); return }
        if(request !in 80..82)return
        val target=File(photoDir,"${photoDate}-${request-80}.jpg")
        val save = {
            val ok=runCatching {
                val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                requireNotNull(ui.contentResolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it,null,opts) }
                require(opts.outWidth>0 && opts.outHeight>0)
                var sample=1
                while(maxOf(opts.outWidth,opts.outHeight)/sample>1600)sample*=2
                val bmp=requireNotNull(requireNotNull(ui.contentResolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inSampleSize=sample }) })
                val temp=File(photoDir,"pending.jpg")
                try { temp.outputStream().use { require(bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it)) }; require(temp.renameTo(target)) } finally { bmp.recycle(); temp.delete() }
            }.isSuccess
            ui.message(if(ok)"Foto salva" else "Falha ao importar foto"); photos()
        }
        if(target.exists())AlertDialog.Builder(ui).setMessage("Substituir a foto desta data e ângulo?").setNegativeButton("Cancelar",null).setPositiveButton("Substituir") { _,_->save() }.show()
        else save()
    }
    private fun exportPdf(uri:Uri) {
        val ok=runCatching {
            val doc=PdfDocument()
            try {
                val lines=mutableListOf("ATLAS FIT | Relatório de evolução", "Data: ${LocalDate.now().br()}","Composição corporal — primeira e última leitura por indicador")
                for(m in metrics) { val p=points(m.key); if(p.isNotEmpty()) lines.add("${m.label}: ${rounded(p.first().second)} → ${rounded(p.last().second)} ${m.unit} | ${p.last().first.br()}") }
                lines.add("");lines.add("Treinos registrados nos últimos 30 dias")
                val sessions=ui.store.sessions().filter { it.date in LocalDate.now().minusDays(29)..LocalDate.now() }
                lines.add("${sessions.size} sessões em ${sessions.map { it.date }.distinct().size} dias.")
                sessions.forEach { s->lines.add("${s.date.br()} | ${s.workout.title(s.full)} | ${s.logs.size} exercícios") }
                lines.add("");lines.add("Bioimpedância estimada; relatório informativo, não diagnóstico.")
                lines.chunked(43).forEachIndexed { index,chunk ->
                    val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,index+1).create())
                    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=12f; color=android.graphics.Color.BLACK }
                    chunk.forEachIndexed { i,line -> page.canvas.drawText(line,35f,45f+i*17f,paint) }
                    page.canvas.drawText("Atlas Fit · página ${index+1}",35f,810f,paint)
                    doc.finishPage(page)
                }
                requireNotNull(ui.contentResolver.openOutputStream(uri)).use { doc.writeTo(it) }
            } finally { doc.close() }
        }.isSuccess
        ui.message(if(ok)"PDF exportado" else "Falha ao gerar PDF")
    }
}
