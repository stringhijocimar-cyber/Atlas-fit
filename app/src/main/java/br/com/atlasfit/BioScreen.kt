package br.com.atlasfit

import android.content.ActivityNotFoundException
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
            value.isFinite() && value >= 0 && (recordedUnit != "%" || value <= 100) &&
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
        ui.line(page, "Compare as avaliações por data. A leitura pode variar entre equipamentos e com a hidratação.", 15, mutedColor)
        ui.button(page, "Registrar avaliação") { form(null) }
        ui.button(page,"Avaliação de objetivos · STRONGHI Coach",primary=true) { ui.openCoach() }
        ui.button(page,"Relatório analítico completo") { ui.openAnalytics() }
        ui.button(page, "Importar laudo de bioimpedância", primary = true) { openFile() }
        ui.line(page, "Unique Health: imagem original (PNG/JPG) ou PDF, Excel .xlsx e JSON. Campos ausentes não entram na avaliação. Leitura no aparelho.", 14, mutedColor)
        val entries = ui.store.assessments()
        if (entries.isEmpty()) {
            ui.line(page, "Nenhuma avaliação registrada.", 16, mutedColor)
            return
        }
        ui.section(page, "Evolução por indicador")
        for (metric in metrics.filter { it.key in setOf("weight","fat","fatKg","leanKg","skeletalKg","waist","chest","arm","subcutaneousKg","trunkFatKg","visceralLevel") }) {
            val points = entries.mapNotNull { entry ->
                val value = entry.number(metric.key) ?: return@mapNotNull null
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
        ui.section(page, "Avaliações · ${entries.size}")
        for (entry in entries.asReversed()) {
            val item = ui.card(page)
            ui.line(item, entry.optString("date").localDate()?.br().orEmpty(), 19, accentColor, bold = true)
            val source = entry.optString("source")
            if (source.isNotBlank()) ui.line(item, source, 14, mutedColor)
            for (metric in metrics) {
                val value = entry.number(metric.key) ?: continue
                ui.line(item, "${metric.label} · ${withUnit(value, metric.unitFor(entry))}", 14)
            }
            ui.button(item, "Editar avaliação") { form(entry) }
        }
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
            val field = ui.field(page, caption(metric, unit), previous?.number(metric.key)?.br().orEmpty())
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
            } else ui.message("Falha ao salvar. Tente novamente.")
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

    private data class Incoming(val rows: List<JSONObject>, val warnings: List<String> = emptyList(), val goals: JSONObject? = null)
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
                incoming.onSuccess { review(it, 0, emptyList()) }.onFailure {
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
        val entries = (0 until rows.length()).map { index ->
            val row = rows.getJSONObject(index)
            val date = requireNotNull(row.optString("date").localDate()) { "Data inválida no JSON." }
            require(date <= LocalDate.now()) { "Data futura no JSON." }
            val entry = JSONObject().put("date", date.toString()).put("source", row.optString("source").trim().take(120))
            for (metric in metrics) {
                if (row.isNull(metric.key)) continue
                val value = requireNotNull(row.number(metric.key))
                val unit = metric.unitFor(row)
                require(unit in acceptedUnits(metric) && metric.accepts(value, unit))
                require(metric.key != "weight" || value > 0)
                entry.put(metric.key, value)
                if (unit != metric.unit) entry.put(metric.key + "Unit", unit)
            }
            require(metrics.any { entry.has(it.key) })
            entry
        }
        return Incoming(entries, goals = goals)
    }

    private fun acceptedUnits(metric: Metric) = when (metric.key) {
        "muscle" -> listOf("%", "kg", "kg esquelética")
        "water" -> listOf("%", "kg")
        else -> listOf(metric.unit)
    }

    private fun review(incoming: Incoming, index: Int, accepted: List<JSONObject>) {
        val page = ui.screen("bioForm", "Conferir importação", ::show)
        if (index == incoming.rows.size) {
            ui.line(page, "${accepted.size} de ${incoming.rows.size} avaliações conferidas.", 20, accentColor, bold = true)
            ui.line(page, "O histórico existente será preservado. A mesma pesagem Unique Health só recebe campos adicionais que estavam vazios.", 14, mutedColor)
            val importGoals = android.widget.CheckBox(ui).apply {
                text = "Importar também metas do JSON (se não houver metas cadastradas)"
                setTextColor(mutedColor)
                isChecked = false
            }
            if (incoming.goals != null && ui.store.controlGoals().length() == 0) page.addView(importGoals)
            if (accepted.isNotEmpty()) ui.button(page, "Confirmar e salvar histórico", primary = true) {
                val added = ui.store.importAssessments(accepted)
                if (added == null) { ui.message("Falha ao salvar. Tente novamente."); return@button }
                if (importGoals.isChecked && incoming.goals != null && ui.store.controlGoals().length() == 0) {
                    if (!ui.store.saveControlGoals(incoming.goals)) ui.message("Avaliações salvas; falha ao importar metas.")
                }
                ui.message("$added avaliações novas ou complementadas · ${accepted.size - added} repetidas")
                show()
            }
            ui.button(page, "Cancelar sem salvar") { show() }
            return
        }
        val entry = incoming.rows[index]
        ui.line(page, "Avaliação ${index + 1} de ${incoming.rows.size}", 20, accentColor, bold = true)
        ui.line(page, "Confira com o laudo, corrija ou apague valores incorretos. Somente os campos confirmados serão salvos. Campos sem leitura não são preenchidos.", 14, mutedColor)
        if (incoming.warnings.isNotEmpty()) {
            val warning = ui.card(page)
            ui.line(warning, "Atenção · campos ignorados ou ambíguos", 16, bold = true)
            incoming.warnings.take(12).forEach { ui.line(warning, it, 13, mutedColor) }
        }
        var date = entry.optString("date").localDate()
        lateinit var dateButton: android.widget.Button
        dateButton = ui.button(page, date?.let { "Data · ${it.br()}" } ?: "Selecionar data da avaliação") {
            ui.pickDate(date ?: LocalDate.now()) { chosen -> date = chosen; dateButton.text = "Data · ${chosen.br()}" }
        }
        val source = ui.field(page, "Origem do laudo", entry.optString("source"), numeric = false)
        val units = mutableMapOf<String, String>()
        val fields = metrics.filter { entry.has(it.key) }.associateWith { metric ->
            val unit = metric.unitFor(entry)
            units[metric.key] = unit
            ui.line(page, caption(metric, unit), 14, mutedColor)
            val field = ui.field(page, caption(metric, unit), entry.number(metric.key)?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',') }.orEmpty())
            val options = acceptedUnits(metric)
            if (options.size > 1) {
                val group = ui.row(page)
                options.forEach { option ->
                    ui.button(group, option, weighted = true) {
                        units[metric.key] = option
                        field.hint = caption(metric, option)
                        field.contentDescription = field.hint
                    }
                }
            }
            field
        }
        ui.button(page, "Conferido · continuar", primary = true) {
            val selected = date
            if (selected == null || selected > LocalDate.now()) {
                ui.message("Informe a data correta da avaliação, até hoje."); return@button
            }
            val corrected = JSONObject().put("date", selected.toString()).put("source", source.text.toString().trim().take(120))
            for ((metric, field) in fields) {
                if (field.text.isBlank()) continue
                val value = field.text.toString().decimal()
                val unit = units.getValue(metric.key)
                if (value == null || !metric.accepts(value, unit) || metric.key == "weight" && value <= 0) {
                    field.error = "Valor inválido"; return@button
                }
                corrected.put(metric.key, value)
                if (unit != metric.unit) corrected.put(metric.key + "Unit", unit)
            }
            if (metrics.none { corrected.has(it.key) }) { ui.message("Informe pelo menos um indicador ou ignore a avaliação."); return@button }
            review(incoming, index + 1, accepted + corrected)
        }
        ui.button(page, "Ignorar esta avaliação") { review(incoming, index + 1, accepted) }
        ui.button(page, "Cancelar tudo sem salvar") { show() }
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

