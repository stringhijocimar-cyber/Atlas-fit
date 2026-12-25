package br.com.atlasfit

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.widget.CheckBox
import android.widget.TextView
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal class BioScreen(private val ui: MainActivity) {
    private data class Metric(val key: String, val label: String, val unit: String, val max: Double? = null) {
        fun unitFor(entry: JSONObject): String = entry.optString(key + "Unit", unit)
        fun accepts(value: Double, recordedUnit: String): Boolean =
            value.isFinite() && value >= 0 && !BioRecordTools.placeholder(key,value) && (recordedUnit != "%" || value <= 100) &&
                (max == null || value <= max)
    }

    private val metrics = listOf(
        Metric("weight", "Peso", "kg"), Metric("fat", "Gordura corporal", "%", 100.0),
        Metric("fatKg", "Massa adiposa", "kg"), Metric("leanKg", "Massa livre de gordura", "kg"),
        Metric("muscle", "Massa muscular", "%"), Metric("water", "Água corporal", "%"),
        Metric("waist", "Cintura", "cm"), Metric("chest", "Peitoral", "cm"), Metric("arm", "Braço", "cm"),
        Metric("skeletalKg", "Músculo esquelético", "kg"), Metric("subcutaneousKg", "Gordura subcutânea", "kg"),
        Metric("subcutaneousPct", "Gordura subcutânea", "%"), Metric("trunkFatKg", "Gordura do tronco", "kg"),
        Metric("waterKg", "Água total", "kg"), Metric("intracellularKg", "Água intracelular", "kg"),
        Metric("extracellularKg", "Água extracelular", "kg"), Metric("whr", "Relação cintura-quadril", ""),
        Metric("heartRate", "Frequência cardíaca", "bpm"), Metric("boneKg", "Massa óssea estimada", "kg"),
        Metric("proteinKg", "Massa proteica", "kg"), Metric("musclePct", "Proporção muscular", "%"),
        Metric("armLeftFatKg", "Gordura braço esquerdo", "kg"), Metric("armRightFatKg", "Gordura braço direito", "kg"),
        Metric("legLeftFatKg", "Gordura perna esquerda", "kg"), Metric("legRightFatKg", "Gordura perna direita", "kg"),
        Metric("trunkMuscleKg", "Músculo do tronco", "kg"), Metric("armLeftMuscleKg", "Músculo braço esquerdo", "kg"),
        Metric("armRightMuscleKg", "Músculo braço direito", "kg"), Metric("legLeftMuscleKg", "Músculo perna esquerda", "kg"),
        Metric("legRightMuscleKg", "Músculo perna direita", "kg"), Metric("bmi", "IMC", ""),
        Metric("visceralLevel", "Nível de gordura visceral", ""), Metric("bmrKcal", "Metabolismo basal", "kcal"),
        Metric("ageYears", "Idade na avaliação", "anos", 120.0), Metric("heightCm", "Altura na avaliação", "cm", 250.0),
        Metric("physicalScore", "Pontuação física do aparelho", "pontos", 100.0), Metric("bodyAgeYears", "Idade corporal estimada pelo aparelho", "anos", 120.0),
        Metric("mineralKg", "Minerais", "kg"), Metric("proteinPct", "Proporção proteica", "%"),
        Metric("skeletalPct", "Taxa de músculo esquelético", "%"), Metric("adiposityIndex", "Índice de adiposidade do aparelho", "% da referência"),
        Metric("cellMassKg", "Massa celular corporal", "kg"),
        Metric("armLeftFatRefPct", "Gordura braço esquerdo · proporção de referência", "% da referência"),
        Metric("armRightFatRefPct", "Gordura braço direito · proporção de referência", "% da referência"),
        Metric("trunkFatRefPct", "Gordura do tronco · proporção de referência", "% da referência"),
        Metric("legLeftFatRefPct", "Gordura perna esquerda · proporção de referência", "% da referência"),
        Metric("legRightFatRefPct", "Gordura perna direita · proporção de referência", "% da referência"),
        Metric("armLeftMuscleRefPct", "Músculo braço esquerdo · proporção de referência", "% da referência"),
        Metric("armRightMuscleRefPct", "Músculo braço direito · proporção de referência", "% da referência"),
        Metric("trunkMuscleRefPct", "Músculo do tronco · proporção de referência", "% da referência"),
        Metric("legLeftMuscleRefPct", "Músculo perna esquerda · proporção de referência", "% da referência"),
        Metric("legRightMuscleRefPct", "Músculo perna direita · proporção de referência", "% da referência")
    )

    fun show() {
        val page = ui.screen("bio", "Bioimpedância")
        val actions=ui.row(page)
        ui.button(actions,"Importar arquivo",weighted=true,primary=true){openFile()}
        ui.button(actions,"Nova avaliação",weighted=true){form(null)}
        ui.line(page,"Imagem Unique Health, PDF, Excel .xlsx ou JSON. A leitura é feita no aparelho.",13,mutedColor)
        val reports=ui.row(page)
        ui.button(reports,"Gráficos",weighted=true){graphs()}
        ui.button(reports,"STRONGHI Coach",weighted=true){ui.openCoach()}
        ui.button(page,"Relatório analítico completo",compact=true){ui.openAnalytics()}
        val entries=BioRecordTools.newestFirst(ui.store.assessments())
        ui.section(page,"Histórico · ${entries.size} registros")
        if(entries.isEmpty()){ui.line(page,"Nenhuma avaliação registrada.",16,mutedColor);return}
        ui.button(page,"Selecionar registros",compact=true){manage(BioRecordSelection(entries))}
        recordList(page,BioRecordSelection(entries),false,0,"Ver detalhes",{_,entry->details(entry)},{})
    }

    private fun manage(state:BioRecordSelection,pageIndex:Int=0) {
        val page=ui.screen("bioForm","Selecionar registros",::show)
        ui.line(page,"Marque as avaliações que deseja excluir do histórico.",14,mutedColor)
        val remove=ui.button(page,"Excluir selecionados",primary=false){
            val selected=state.selectedRows()
            if(selected.isEmpty())return@button
            AlertDialog.Builder(ui).setTitle("Excluir ${selected.size} avaliação(ões)?")
                .setMessage("Somente as avaliações marcadas serão removidas. Os gráficos e as próximas avaliações do Coach serão atualizados com os registros restantes. Fichas, treinos e metas não serão apagados. Esta ação não pode ser desfeita sem backup.")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Excluir"){_,_->
                    val deleted=ui.store.deleteAssessments(selected)
                    if(deleted==null)ui.message("Não foi possível excluir. Confira os registros novamente.") else ui.message("$deleted avaliação(ões) excluída(s).")
                    show()
                }.show()
        }
        recordList(page,state,true,pageIndex,null,{_,_->},{count->
            remove.text="Excluir selecionados ($count)"
            remove.isEnabled=count>0
            remove.alpha=if(count>0)1f else .5f
        })
        ui.button(page,"Cancelar seleção"){show()}
    }

    private fun details(entry:JSONObject) {
        val page=ui.screen("bioForm","Detalhes da avaliação",::show)
        ui.line(page,entry.optString("date").localDate()?.br().orEmpty(),19,accentColor,bold=true)
        ui.line(page,BioRecordTools.source(entry)+(BioRecordTools.time(entry)?.let{" · $it"}?:""),14,mutedColor)
        summaryMetrics(ui.card(page,highlighted=true),entry)
        val data=ui.card(page)
        ui.section(data,"Indicadores disponíveis")
        var count=0
        for(metric in metrics){
            val value=BioRecordTools.value(entry,metric.key)?:continue
            count++
            val row=ui.row(data).apply{gravity=Gravity.CENTER_VERTICAL}
            val label=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL}
            row.addView(label,LinearLayout.LayoutParams(0,-2,1f))
            ui.line(label,metric.label,14,mutedColor)
            ui.line(row,withUnit(value,metric.unitFor(entry)),15,bold=true)
        }
        if(count==0)ui.line(data,"Nenhum indicador disponível nesta avaliação.",14,mutedColor)
        ui.button(page,"Editar avaliação",primary=true){form(entry)}
        ui.button(page,"Excluir avaliação"){manage(BioRecordSelection(BioRecordTools.newestFirst(ui.store.assessments())).also{state->
            val index=state.rows.indexOfFirst{it.toString()==entry.toString()}
            if(index>=0)state.select(index,true)
        })}
    }

    private fun summaryMetrics(parent:LinearLayout,entry:JSONObject) {
        val row=ui.row(parent).apply{gravity=Gravity.TOP}
        fun cell(label:String,key:String){
            val metric=metrics.first{it.key==key}
            val col=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL;setPadding(0,0,ui.dp(6),0)}
            row.addView(col,LinearLayout.LayoutParams(0,-2,1f))
            val value=BioRecordTools.value(entry,key)
            val unit=metric.unitFor(entry)
            val formatted=value?.let{
                val number=java.text.NumberFormat.getNumberInstance(ptBr).apply{isGroupingUsed=false;minimumFractionDigits=if(key=="weight")2 else 1;maximumFractionDigits=if(key=="weight")2 else 1}.format(it)
                if(unit.isBlank())number else "$number ${if(unit=="kg esquelética")"kg" else unit}"
            }?:"—"
            ui.line(col,formatted,17,if(value!=null)accentColor else mutedColor,bold=true)
            ui.line(col,label,12,mutedColor)
        }
        cell("Peso","weight")
        if(BioRecordTools.value(entry,"fat")==null&&BioRecordTools.value(entry,"fatKg")!=null)cell("Massa adiposa","fatKg") else cell("Gordura corporal","fat")
        when {
            BioRecordTools.value(entry,"muscle")!=null -> cell(if(entry.optString("muscleUnit")=="kg esquelética")"Músculo esquelético" else "Massa muscular","muscle")
            BioRecordTools.value(entry,"skeletalKg")!=null -> cell("Músculo esquelético","skeletalKg")
            BioRecordTools.value(entry,"musclePct")!=null -> cell("Proporção muscular","musclePct")
            else -> cell("Massa muscular","muscle")
        }
    }

    /** The same compact cards are used in review and management; only mode-specific actions differ. */
    private fun recordList(parent:LinearLayout,state:BioRecordSelection,selectable:Boolean,initialPage:Int,detailLabel:String?,
                           open:(Int,JSONObject)->Unit,onSelection:(Int)->Unit) {
        val perPage=25
        val totalPages=((state.rows.size+perPage-1)/perPage).coerceAtLeast(1)
        var current=initialPage.coerceIn(0,totalPages-1)
        val countLabel=ui.line(parent,"",14,accentColor,bold=true)
        val controls=if(selectable)ui.row(parent) else null
        val pages=ui.row(parent).apply{gravity=Gravity.CENTER_VERTICAL}
        val list=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL}
        parent.addView(list)
        fun sync(){
            countLabel.text=if(selectable)"${state.count} de ${state.rows.size} selecionados" else "${state.rows.size} registros · toque para abrir"
            onSelection(state.count)
        }
        lateinit var prev:android.widget.Button
        lateinit var next:android.widget.Button
        lateinit var indicator:TextView
        fun render(){
            list.removeAllViews()
            prev.isEnabled=current>0
            next.isEnabled=current<totalPages-1
            indicator.text="${current+1}/$totalPages"
            var lastDate:String?=null
            for(index in current*perPage until minOf((current+1)*perPage,state.rows.size)){
                val entry=state.rows[index]
                val date=entry.optString("date").localDate()?.br()?:"Data a conferir"
                if(date!=lastDate){ui.line(list,date,14,mutedColor,bold=true);lastDate=date}
                val item=ui.card(list)
                val title=BioRecordTools.source(entry)
                if(selectable){
                    val check=CheckBox(ui).apply{
                        text=title
                        textSize=15f
                        setTextColor(Color.WHITE)
                        buttonTintList=ColorStateList.valueOf(accentColor)
                        isChecked=state.checked(index)
                        contentDescription="Selecionar avaliação $date · $title ${BioRecordTools.time(entry).orEmpty()}"
                        setOnCheckedChangeListener{_,checked->state.select(index,checked);sync()}
                    }
                    item.addView(check)
                }else{
                    val header=ui.row(item).apply{gravity=Gravity.CENTER_VERTICAL}
                    val name=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL}
                    header.addView(name,LinearLayout.LayoutParams(0,-2,1f))
                    ui.line(name,title,16,bold=true)
                    ui.line(header,"›",24,accentColor)
                }
                val count=metrics.count{BioRecordTools.value(entry,it.key)!=null}
                val meta=listOfNotNull(BioRecordTools.time(entry),"$count indicador(es)").joinToString(" · ")
                ui.line(item,meta,12,mutedColor)
                summaryMetrics(item,entry)
                if(selectable&&detailLabel!=null)ui.button(item,detailLabel,compact=true){open(index,entry)}
                if(!selectable){
                    item.isFocusable=true
                    item.setOnClickListener{open(index,entry)}
                }
            }
            sync()
        }
        if(controls!=null){
            ui.button(controls,"Selecionar todos",weighted=true){state.selectAll();render()}
            ui.button(controls,"Limpar seleção",weighted=true){state.clear();render()}
        }
        prev=ui.button(pages,"‹ Anterior",weighted=true,compact=true){if(current>0){current--;render()}}
        indicator=ui.line(pages,"",13,mutedColor).apply{gravity=Gravity.CENTER;setPadding(ui.dp(6),0,ui.dp(6),0)}
        next=ui.button(pages,"Próxima ›",weighted=true,compact=true){if(current<totalPages-1){current++;render()}}
        if(totalPages==1)pages.visibility=View.GONE
        render()
    }

    private fun graphs() {
        val page=ui.screen("bioForm","Gráficos de evolução",::show)
        ui.line(page,"Compare as avaliações por data. A leitura pode variar entre equipamentos e com a hidratação.",14,mutedColor)
        val entries=ui.store.assessments()
        for (metric in metrics.filter { it.key in setOf("weight","fat","fatKg","leanKg","skeletalKg","waist","chest","arm","subcutaneousKg","trunkFatKg","visceralLevel") }) {
            val points = entries.mapNotNull { entry ->
                val value = BioRecordTools.value(entry,metric.key) ?: return@mapNotNull null
                entry.optString("date").localDate()?.let { it to value }
            }
            if (points.isEmpty()) continue
            val item = ui.card(page)
            ui.line(item, metric.label, 16, bold = true)
            val first = points.first()
            val last = points.last()
            ui.line(item, withUnit(last.second, metric.unit), 24, accentColor, bold = true)
            if (first.first != last.first) {
                val change = last.second - first.second
                val delta = (if (change > 0) "+" else "") + change.br()
                val unit = if (metric.unit == "%") "p.p." else metric.unit
                ui.line(item, "$delta $unit · ${first.first.br()} a ${last.first.br()}", 14, mutedColor)
                item.addView(TrendView(ui, points), LinearLayout.LayoutParams(-1, ui.dp(96)))
            } else ui.line(item, last.first.br(), 14, mutedColor)
        }
        if(entries.isEmpty())ui.line(page,"Nenhuma avaliação disponível.",14,mutedColor)
    }

    private fun form(previous: JSONObject?) {
        val page = ui.screen("bioForm", if (previous == null) "Nova avaliação" else "Editar avaliação", ::show)
        var date = previous?.optString("date")?.localDate() ?: LocalDate.now()
        lateinit var dateButton: android.widget.Button
        dateButton = ui.button(page, "Data · ${date.br()}") {
            ui.pickDate(date) { chosen ->
                date = chosen
                dateButton.text = "Data · ${date.br()}"
            }
        }
        val source = ui.field(page, "Equipamento ou origem (opcional)", previous?.optString("source").orEmpty(), numeric = false)
        ui.line(page, "Preencha os indicadores disponíveis no laudo.", 14, mutedColor)
        val units = mutableMapOf<String, String>()
        val fields = metrics.associateWith { metric ->
            val unit = previous?.let(metric::unitFor) ?: metric.unit
            units[metric.key] = unit
            val field = ui.field(page, caption(metric, unit), previous?.let{BioRecordTools.value(it,metric.key)}?.br().orEmpty())
            val options = when (metric.key) {
                "muscle" -> listOf("%", "kg", "kg esquelética")
                "water" -> listOf("%", "kg")
                else -> emptyList()
            }
            if (options.isNotEmpty()) {
                val group = ui.row(page)
                options.forEach { choice ->
                    ui.button(group, choice, weighted = true) {
                        units[metric.key] = choice
                        field.hint = caption(metric, choice)
                        field.contentDescription = field.hint
                    }
                }
            }
            field
        }
        ui.button(page, "Salvar avaliação") {
            if (date > LocalDate.now()) {
                ui.message("Selecione uma data de avaliação até hoje.")
                return@button
            }
            val assessment = JSONObject().put("date", date.toString())
                .put("source", source.text.toString().trim())
            for ((metric, field) in fields) {
                if (field.text.isBlank()) continue
                val value = field.text.toString().decimal()
                val unit = units.getValue(metric.key)
                if (value == null || !metric.accepts(value, unit) ||
                    (metric.key == "weight" && value == 0.0)) {
                    field.error = "Valor inválido"
                    return@button
                }
                assessment.put(metric.key, value)
                if (unit != metric.unit) assessment.put(metric.key + "Unit", unit)
            }
            if (metrics.none { assessment.has(it.key) }) {
                ui.message("Informe pelo menos um indicador.")
                return@button
            }
            if (ui.store.saveAssessment(assessment, previous)) {
                ui.message("Avaliação salva")
                show()
            } else ui.message("Não foi possível salvar. Confira se já existe uma avaliação com a mesma data e origem.")
        }
    }

    private fun caption(metric: Metric, unit: String): String =
        if (unit.isEmpty()) metric.label else "${metric.label} ($unit)"

    private fun withUnit(value: Double, unit: String): String =
        when (unit) {
            "" -> value.br()
            "%" -> "${value.br()}%"
            else -> "${value.br()} $unit"
        }

    @Suppress("DEPRECATION")
    private fun openFile() {
        try {
            ui.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, IMPORT_REQUEST)
        } catch (_: ActivityNotFoundException) {
            ui.message("Seletor de arquivos indisponível.")
        }
    }

    private data class Incoming(val rows: List<JSONObject>, val warnings: List<String> = emptyList(), val goals: JSONObject? = null, var includeGoals:Boolean=false)
    private var reading = false

    fun importFile(uri: android.net.Uri) {
        if (reading) return
        reading = true
        val page = ui.screen("bioForm", "Importar bioimpedância", ::show)
        ui.line(page, "Lendo arquivo no aparelho… Nenhum dado será enviado à internet.", 16, mutedColor)
        Thread {
            val incoming = runCatching {
                val bytes = ui.contentResolver.openInputStream(uri)?.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        require(out.size() + n <= 20_000_000) { "Arquivo excede o limite de 20 MB." }
                        out.write(buffer, 0, n)
                    }
                    out.toByteArray()
                } ?: error("Arquivo indisponível.")
                when {
                    bytes.size >= 2 && bytes[0] == 80.toByte() && bytes[1] == 75.toByte() -> {
                        val document = BioDocumentImport.excel(bytes)
                        Incoming(document.rows, document.warnings)
                    }
                    isImage(bytes) -> {
                        val document = BioOcrReader.image(bytes)
                        Incoming(document.rows, document.warnings)
                    }
                    bytes.size >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-" -> {
                        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(ui.applicationContext)
                        val pages = com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes).use { doc ->
                            require(!doc.isEncrypted) { "PDF protegido. Exporte uma cópia sem senha." }
                            require(doc.numberOfPages in 1..20) { "Use um laudo PDF de até 20 páginas." }
                            (1..doc.numberOfPages).map { pageNumber ->
                                val stripper = com.tom_roush.pdfbox.text.PDFTextStripper()
                                stripper.sortByPosition = true
                                stripper.startPage = pageNumber
                                stripper.endPage = pageNumber
                                stripper.getText(doc).also { require(it.length <= 100_000) { "Página com texto em excesso." } }
                            }
                        }
                        // For this vendor, positional OCR prevents importing the gauge's reference limits.
                        val unique = pages.any { it.contains("Unique Health", true) || it.contains("composição humana", true) }
                        val document = if (unique || pages.none { p -> p.any(Char::isLetter) }) {
                            BioOcrReader.pdf(ui.applicationContext, bytes)
                        } else runCatching { BioDocumentImport.pdfPages(pages) }.getOrElse {
                            BioOcrReader.pdf(ui.applicationContext, bytes)
                        }
                        Incoming(document.rows, document.warnings)
                    }
                    else -> parseJson(bytes)
                }
            }
            ui.runOnUiThread {
                reading = false
                if (ui.isFinishing || ui.isDestroyed || page.parent == null || !page.isShown) return@runOnUiThread
                incoming.onSuccess { result ->
                    val rows=result.rows.map(BioRecordTools::withoutPlaceholders).filter{row->metrics.any{BioRecordTools.value(row,it.key)!=null}}
                    if(rows.isEmpty()){ui.message("Nenhuma avaliação com indicadores válidos.");show()}
                    else {
                        val omitted=result.rows.size-rows.size
                        val warnings=result.warnings+if(omitted>0)listOf("$omitted avaliação(ões) sem indicadores válidos foram ignoradas.") else emptyList()
                        review(result.copy(rows=rows,warnings=warnings),BioRecordSelection(BioRecordTools.newestFirst(rows)))
                    }
                }.onFailure {
                    val reason = if (it is IllegalArgumentException || it is IllegalStateException) it.message?.take(180) else null
                    ui.message(reason ?: "Não foi possível ler o arquivo. Use imagem original Unique Health, PDF, Excel .xlsx ou JSON válido.")
                    show()
                }
            }
        }.start()
    }

    private fun isImage(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return ((bytes[0].toInt() and 255) == 0x89 && String(bytes, 1, 3, Charsets.US_ASCII) == "PNG") ||
            ((bytes[0].toInt() and 255) == 0xff && (bytes[1].toInt() and 255) == 0xd8) ||
            (String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP")
    }

    private fun parseJson(bytes: ByteArray): Incoming {
        require(bytes.size <= 1_024_000) { "JSON muito grande." }
        val content = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF").trim()
        require(content.startsWith("{") || content.startsWith("[")) { "Formato não reconhecido. Selecione .png, .jpg, .xlsx, .pdf ou .json." }
        val root = if (content.startsWith("{")) JSONObject(content) else null
        val rows = root?.getJSONArray("assessments") ?: JSONArray(content)
        val goals = root?.optJSONObject("goals")
        if (goals != null) require(ControlScreen.validGoals(goals)) { "Metas inválidas no JSON." }
        require(rows.length() in 1..500) { "O JSON deve conter entre 1 e 500 avaliações." }
        val warnings=mutableListOf<String>()
        val entries = (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            val date = row.optString("date").localDate()?.takeIf{it<=LocalDate.now()}
            if(date==null)warnings.add("Registro ${index+1}: confira a data da avaliação.")
            val entry = JSONObject().put("date", date?.toString().orEmpty()).put("source", row.optString("source").trim().take(120))
            for (metric in metrics) {
                if (row.isNull(metric.key)) continue
                val value = row.number(metric.key)
                if(value!=null&&BioRecordTools.placeholder(metric.key,value))continue
                val unit = metric.unitFor(row)
                if(value==null||unit !in acceptedUnits(metric)||!metric.accepts(value,unit)){
                    warnings.add("Registro ${index+1}: ${metric.label} inválido ou unidade não reconhecida.")
                    continue
                }
                entry.put(metric.key, value)
                if (unit != metric.unit) entry.put(metric.key + "Unit", unit)
            }
            if(metrics.none{entry.has(it.key)}) {
                warnings.add("Registro ${index+1}: nenhum indicador válido.")
                null
            } else entry
        }
        require(entries.isNotEmpty()){"Nenhum indicador reconhecido no JSON."}
        return Incoming(entries, warnings.take(30), goals)
    }

    private fun acceptedUnits(metric: Metric) = when (metric.key) {
        "muscle" -> listOf("%", "kg", "kg esquelética")
        "water" -> listOf("%", "kg")
        else -> listOf(metric.unit)
    }

    private fun validImported(entry:JSONObject):Boolean {
        val date=entry.optString("date").localDate()?:return false
        if(date>LocalDate.now())return false
        val available=metrics.filter{entry.has(it.key)&&!entry.isNull(it.key)}
        return available.isNotEmpty()&&available.all{metric->
            val value=entry.number(metric.key)
            val unit=metric.unitFor(entry)
            value!=null&&unit in acceptedUnits(metric)&&metric.accepts(value,unit)
        }
    }

    private fun review(incoming:Incoming,state:BioRecordSelection,pageIndex:Int=0) {
        val page=ui.screen("bioForm","Conferir importação",::show)
        ui.line(page,"Escolha os registros que deseja inserir. Abra os detalhes para corrigir ou excluir campos antes de confirmar.",14,mutedColor)
        if(incoming.warnings.isNotEmpty()){
            val warning=ui.card(page)
            ui.line(warning,"Campos ignorados ou ambíguos · ${incoming.warnings.size}",15,bold=true)
            incoming.warnings.take(4).forEach{ui.line(warning,it,13,mutedColor)}
            if(incoming.warnings.size>4)ui.button(warning,"Ver todos os avisos",compact=true){
                AlertDialog.Builder(ui).setTitle("Avisos de leitura").setMessage(incoming.warnings.joinToString("\n\n")).setPositiveButton("Fechar",null).show()
            }
        }
        if(incoming.goals!=null&&ui.store.controlGoals().length()==0){
            page.addView(CheckBox(ui).apply{
                text="Importar também as metas do JSON"
                setTextColor(mutedColor)
                isChecked=incoming.includeGoals
                setOnCheckedChangeListener{_,checked->incoming.includeGoals=checked}
            })
        }
        val save=ui.button(page,"Importar selecionados",primary=true){
            val accepted=state.selectedRows()
            if(accepted.isEmpty())return@button
            val invalid=state.rows.indices.firstOrNull{state.checked(it)&&!validImported(state.rows[it])}
            if(invalid!=null){
                ui.message("Confira a data e os indicadores da avaliação marcada.")
                reviewRecord(incoming,state,invalid)
                return@button
            }
            AlertDialog.Builder(ui).setTitle("Importar ${accepted.size} avaliação(ões)?")
                .setMessage("Apenas os registros e campos marcados serão inseridos. O histórico existente será preservado; uma pesagem com a mesma origem, data e horário só recebe campos adicionais que estavam vazios.")
                .setNegativeButton("Voltar",null)
                .setPositiveButton("Importar"){_,_->
                    val added=ui.store.importAssessments(accepted)
                    if(added==null){ui.message("Falha ao salvar. Tente novamente.");return@setPositiveButton}
                    if(incoming.includeGoals&&incoming.goals!=null&&ui.store.controlGoals().length()==0){
                        if(!ui.store.saveControlGoals(incoming.goals))ui.message("Avaliações salvas; falha ao importar metas.")
                    }
                    ui.message("$added avaliações novas ou complementadas · ${accepted.size-added} repetidas")
                    show()
                }.show()
        }
        recordList(page,state,true,pageIndex,"Conferir campos",{index,_->reviewRecord(incoming,state,index)},{count->
            save.text="Importar selecionados ($count)"
            save.isEnabled=count>0
            save.alpha=if(count>0)1f else .5f
        })
        ui.button(page,"Cancelar importação"){show()}
    }

    private fun reviewRecord(incoming:Incoming,state:BioRecordSelection,index:Int) {
        val backToList={review(incoming,state,index/25)}
        val page=ui.screen("bioForm","Conferir avaliação",backToList)
        val entry=state.rows[index]
        ui.line(page,"Selecione os indicadores que deseja importar. Os campos desmarcados ou apagados não serão inseridos.",14,mutedColor)
        var date=entry.optString("date").localDate()
        lateinit var dateButton:android.widget.Button
        dateButton=ui.button(page,date?.let{"Data · ${it.br()}"}?:"Selecionar data da avaliação"){
            ui.pickDate(date?:LocalDate.now()){chosen->date=chosen;dateButton.text="Data · ${chosen.br()}"}
        }
        val source=ui.field(page,"Origem do laudo",entry.optString("source"),numeric=false)
        val buttons=ui.row(page)
        val marks=mutableMapOf<Metric,CheckBox>()
        ui.button(buttons,"Todos os campos",weighted=true){marks.values.forEach{it.isChecked=true}}
        ui.button(buttons,"Limpar campos",weighted=true){marks.values.forEach{it.isChecked=false}}
        val units=mutableMapOf<String,String>()
        val fields=metrics.filter{BioRecordTools.value(entry,it.key)!=null}.associateWith{metric->
            val unit=metric.unitFor(entry)
            units[metric.key]=unit
            val card=ui.card(page)
            val mark=CheckBox(ui).apply{
                text=caption(metric,unit)
                setTextColor(Color.WHITE)
                buttonTintList=ColorStateList.valueOf(accentColor)
                isChecked=true
            }
            card.addView(mark)
            marks[metric]=mark
            val field=ui.field(card,caption(metric,unit),BioRecordTools.value(entry,metric.key)?.let{java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.',',')}.orEmpty())
            val optionButtons=mutableListOf<android.widget.Button>()
            val options=acceptedUnits(metric)
            if(options.size>1){
                val group=ui.row(card)
                options.forEach{option->
                    optionButtons+=ui.button(group,option,weighted=true){
                        units[metric.key]=option
                        field.hint=caption(metric,option)
                        field.contentDescription=field.hint
                        mark.text=caption(metric,option)
                    }
                }
            }
            mark.setOnCheckedChangeListener{_,checked->
                field.isEnabled=checked
                optionButtons.forEach{it.isEnabled=checked}
                card.alpha=if(checked)1f else .65f
            }
            field
        }
        ui.button(page,"Confirmar campos e selecionar registro",primary=true){
            val selected=date
            if(selected==null||selected>LocalDate.now()){ui.message("Informe a data correta da avaliação, até hoje.");return@button}
            val corrected=JSONObject().put("date",selected.toString()).put("source",source.text.toString().trim().take(120))
            for((metric,field) in fields){
                if(marks[metric]?.isChecked!=true||field.text.isBlank())continue
                val value=field.text.toString().decimal()
                val unit=units.getValue(metric.key)
                if(value==null||!metric.accepts(value,unit)){field.error="Valor inválido";return@button}
                corrected.put(metric.key,value)
                if(unit!=metric.unit)corrected.put(metric.key+"Unit",unit)
            }
            if(!validImported(corrected)){ui.message("Selecione pelo menos um indicador válido ou ignore o registro.");return@button}
            state.update(index,corrected)
            state.select(index,true)
            backToList()
        }
        ui.button(page,"Ignorar registro"){state.select(index,false);backToList()}
        ui.button(page,"Voltar sem alterar"){backToList()}
    }

    companion object {
        const val IMPORT_REQUEST = 31
    }
}

internal class TrendView(
    private val ui: MainActivity,
    private val points: List<Pair<LocalDate, Double>>
) : View(ui) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = ui.dp(9).toFloat()
        val plotWidth = (width - pad * 2).coerceAtLeast(1f)
        val plotHeight = (height - pad * 2).coerceAtLeast(1f)
        val min = points.minOf { it.second }
        val max = points.maxOf { it.second }
        val period = ChronoUnit.DAYS.between(points.first().first, points.last().first).coerceAtLeast(1)
        paint.strokeWidth = ui.dp(1).toFloat()
        paint.color = mutedColor
        paint.alpha = 55
        repeat(3) { i ->
            val y = pad + plotHeight * i / 2
            canvas.drawLine(pad, y, pad + plotWidth, y, paint)
        }
        paint.color = accentColor
        paint.strokeWidth = ui.dp(2).toFloat()
        val coordinates = points.map { (date, value) ->
            val x = pad + plotWidth * (ChronoUnit.DAYS.between(points.first().first, date).toFloat() / period)
            val y = if (min == max) pad + plotHeight / 2 else
                pad + plotHeight * (1 - (value - min) / (max - min)).toFloat()
            x to y
        }
        coordinates.zipWithNext().forEach { (start, end) ->
            canvas.drawLine(start.first, start.second, end.first, end.second, paint)
        }
        coordinates.forEach { (x, y) -> canvas.drawCircle(x, y, ui.dp(4).toFloat(), paint) }
    }
}

