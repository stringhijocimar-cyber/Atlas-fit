package br.com.atlasfit

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.widget.LinearLayout
import org.json.JSONObject
import java.time.LocalDate

internal class ControlScreen(private val ui: MainActivity) {
    private data class Field(val key: String, val label: String, val max: Double)
    private val habitFields = listOf(
        Field("calories", "Energia alimentar (kcal)", 15000.0), Field("carbs", "Carboidratos (g)", 1500.0), Field("fats", "Gorduras (g)", 600.0),
        Field("protein", "Proteína (g)", 500.0), Field("fiber", "Fibras (g)", 150.0),
        Field("water", "Água (L)", 12.0), Field("sleep", "Sono (h)", 24.0),
        Field("weight", "Peso (kg)", 400.0), Field("waist", "Cintura (cm)", 300.0),
        Field("chest", "Peitoral (cm)", 300.0), Field("arm", "Braço (cm)", 150.0),
        Field("pulse", "Pulso em repouso (bpm)", 250.0), Field("systolic", "Pressão sistólica (mmHg)", 300.0),
        Field("diastolic", "Pressão diastólica (mmHg)", 200.0), Field("energy", "Energia (0–10)", 10.0),
        Field("mood", "Humor (0–10)", 10.0), Field("libido", "Libido (0–10)", 10.0),
        Field("hunger", "Fome (0–10)", 10.0), Field("palpitations", "Palpitações (0–10)", 10.0), Field("constipation", "Constipação (0–10)", 10.0)
    )
    fun registerToday() { dailyForm(LocalDate.now()) }
    fun show() {
        val page = ui.screen("control", "Projeto corporal")
        ui.line(page, "Consistência acima da pressa. Metas editáveis, dados locais e projeções não garantidas.", 14, mutedColor)
        val goals = ui.store.controlGoals()
        val entries = ui.store.assessments()
        val latest = entries.lastOrNull()
        val lean = goals.number("lean")
        val fat = goals.number("fat")
        val targetWeight = if (lean != null && fat != null && fat < 100) lean / (1 - fat / 100) else null
        val summary = ui.card(page, highlighted = true)
        ui.line(summary, "Composição corporal", 20, bold = true)
        listOf("weight" to "Peso (kg)", "fat" to "Gordura (%)", "leanKg" to "Massa magra (kg)", "fatKg" to "Massa gorda (kg)", "chest" to "Peitoral (cm)", "waist" to "Cintura (cm)").forEach { (key,label) ->
            val actual = entries.asReversed().firstNotNullOfOrNull { it.number(key) }
            val target = when(key) { "weight" -> targetWeight; "fat" -> fat; "leanKg" -> lean; "fatKg" -> if (targetWeight != null && lean != null) targetWeight - lean else null; else -> null }
            ui.line(summary, "$label · ${actual?.br() ?: "—"} → ${target?.let { rounded(it) } ?: "—"}", 15)
        }
        latest?.optString("date")?.localDate()?.let { ui.line(summary,"Última avaliação: ${it.br()}",13,mutedColor) }
        ui.line(summary, "Massa magra inclui água e outros tecidos. A bioimpedância é uma estimativa.", 13, mutedColor)
        ui.button(summary, "Editar metas", primary = true) { editGoals() }
        val week = TrainingPlan.monday(LocalDate.now())
        val end = LocalDate.now()
        val sessions = ui.store.sessions().filter { it.date in week..end }
        val daily = ui.store.dailyControls().filter { it.optString("date").localDate()?.let { d -> d in week..end } == true }
        val panel = ui.card(page)
        ui.line(panel,"Consistência semanal · ${week.br()}",19,bold=true)
        val strength = sessions.filter { it.workout in TrainingPlan.gym || (it.workout == Workout.PERSONAL && ui.store.items(it).any { ex -> !ex.cardio }) }.map { it.date }.distinct().size
        val cardio = sessions.filter { it.workout in listOf(Workout.CARDIO, Workout.PESOS) || (it.workout == Workout.PERSONAL && ui.store.items(it).any { ex -> ex.cardio }) }.map { it.date }.distinct().size
        val counts = mutableListOf<Pair<Int,Int>>()
        val elapsed = mutableListOf<Pair<Int,Int>>()
        val days = end.dayOfWeek.value
        val planned = (0 until days).map { ui.store.planned(week.plusDays(it.toLong())) }
        fun progress(label:String, current:Int, goal:Int, due:Int = goal) {
            ui.line(panel,"$label · $current/$goal",15)
            counts.add(current.coerceAtMost(goal) to goal)
            if (due > 0) elapsed.add(current.coerceAtMost(due) to due)
        }
        progress("Musculação (dias)",strength,3,(0 until days).count { offset -> val date=week.plusDays(offset.toLong()); val p=ui.store.planned(date); p in TrainingPlan.gym || (p==Workout.PERSONAL && ui.store.items(Session(date,Workout.PERSONAL,true)).any { !it.cardio }) })
        progress("Cardio/condomínio (dias)",cardio,2,planned.count { it == Workout.CARDIO || it == Workout.PESOS })
        for ((key,label) in listOf("protein" to "Proteína","fiber" to "Fibras","water" to "Água","sleep" to "Sono")) {
            val target = goals.number(key) ?: continue
            progress(label,daily.count { (it.number(key) ?: -1.0) >= target },7,days)
        }
        val percent = (counts.map { it.first.toDouble()/it.second }.average()*100).toInt()
        ui.line(panel,"$percent% da meta semanal registrada",23,accentColor,bold=true)
        if (elapsed.isNotEmpty()) ui.line(panel,"Até hoje: ${(elapsed.map { it.first.toDouble()/it.second }.average()*100).toInt()}% do previsto",17,accentColor)
        ui.line(panel,"Dias sem registros não contam como concluídos. Meta proposta: 85% de aderência.",13,mutedColor)
        ui.button(page,"Registrar dia",primary=true) { dailyForm(LocalDate.now()) }
        ui.section(page,"Prioridade: peitoral e força")
        val chest = ui.card(page)
        ui.line(chest,"3 treinos A/B/C por semana, com rodízio de uma ficha completa e duas expressas. Complemento no condomínio conforme recuperação e liberação clínica.",14)
        ui.line(chest,"Supino inclinado, reto, convergente e fly: acompanhe cargas, séries e repetições no histórico. Progressão gradual; preservar execução.",14,mutedColor)
        for (name in listOf("Supino barra banco inclinado","Supino reto barra","Supino convergente neutro","Fly pegada neutra")) ui.addLoadHistory(page,name)
        ui.section(page,"Etapas")
        ui.line(page,"0–30 dias: regularidade, sono e avaliação de sintomas. 30–90 dias: força e cintura. 3–6 meses: hipertrofia e reavaliação. Depois: decidir se deseja reduzir mais gordura, sem prazo obrigatório.",14)
        ui.section(page,"Histórico diário")
        ui.store.dailyControls().take(30).forEach { item ->
            val date = item.optString("date").localDate() ?: return@forEach
            val card = ui.card(page)
            ui.line(card,date.br(),17,accentColor,bold=true)
            habitFields.forEach { f -> item.number(f.key)?.let { ui.line(card,"${f.label}: ${it.br()}",14) } }
            item.optString("medication").takeIf { it.isNotBlank() }?.let { ui.line(card,"Medicação relatada: $it · ${item.optString("medicationTime")}",14,mutedColor) }
            item.optString("notes").takeIf { it.isNotBlank() }?.let { ui.line(card,it,14,mutedColor) }
            ui.button(card,"Editar dia") { dailyForm(date) }
        }
        ui.section(page,"Segurança e dados")
        ui.line(page,"Palpitações ou constipação persistente: procure avaliação médica antes de nova aplicação de substância experimental e antes de intensificar os treinos. Dor no peito, falta de ar importante, desmaio, dor abdominal intensa ou vômitos persistentes: atendimento imediato.",14,mutedColor)
        ui.line(page,"O aplicativo não prescreve medicamentos, doses ou metas clínicas. Orientação informativa.",13,mutedColor)
        ui.button(page,"Exportar backup privado") { pick(EXPORT,true) }
        ui.button(page,"Mesclar registros do backup") { pick(RESTORE,false) }
        ui.line(page,"A restauração mantém os valores existentes em conflitos, recupera registros e campos ausentes. Fotos não fazem parte do JSON. Guarde o arquivo em local privado.",13,mutedColor)
    }
    private fun rounded(v:Double) = (kotlin.math.round(v*10)/10).br()
    private fun editGoals() {
        val page = ui.screen("dailyControl","Metas do projeto",::show)
        val goals = ui.store.controlGoals()
        val fields = goalFields.associateWith { f -> ui.field(page,f.label,goals.number(f.key)?.br().orEmpty()) }
        ui.line(page,"Valores opcionais e editáveis; gordura muito baixa não é necessária para saúde. Ajuste referências nutricionais com seu profissional.",14,mutedColor)
        ui.button(page,"Salvar metas",primary=true) {
            val obj = JSONObject()
            for ((f,field) in fields) {
                if (field.text.isBlank()) continue
                val value = field.text.toString().decimal()
                if (value == null || value <= 0 || value > f.max) { field.error = "Valor inválido"; return@button }
                obj.put(f.key,value)
            }
            if (ui.store.saveControlGoals(obj)) show() else ui.message("Falha ao salvar")
        }
    }
    private fun dailyForm(initial:LocalDate) {
        val page = ui.screen("dailyControl","Registro diário",::show)
        ui.button(page,"Data · ${initial.br()}") { ui.pickDate(initial) { if (it <= LocalDate.now()) dailyForm(it) else ui.message("Data futura") } }
        val previous = ui.store.dailyControls().firstOrNull { it.optString("date") == initial.toString() }
        val fields = habitFields.associateWith { f -> ui.field(page,f.label,previous?.number(f.key)?.br().orEmpty()) }
        val medication = ui.field(page,"Medicação relatada (nome e dose já utilizada)",previous?.optString("medication").orEmpty(),numeric=false)
        val medicationTime = ui.field(page,"Horário da utilização (opcional)",previous?.optString("medicationTime").orEmpty(),numeric=false)
        val notes = ui.field(page,"Sintomas ou observações",previous?.optString("notes").orEmpty(),numeric=false)
        ui.button(page,"Salvar dia",primary=true) {
            val obj = JSONObject().put("date",initial.toString())
            for ((f,field) in fields) {
                if (field.text.isBlank()) continue
                val value = field.text.toString().decimal()
                if (value == null || value < 0 || value > f.max) { field.error = "Valor inválido"; return@button }
                obj.put(f.key,value)
            }
            obj.put("medication",medication.text.toString().take(500))
            obj.put("medicationTime",medicationTime.text.toString().take(100))
            obj.put("notes",notes.text.toString().take(2000))
            if (ui.store.saveDailyControl(obj)) show() else ui.message("Falha ao salvar")
        }
    }
    @Suppress("DEPRECATION")
    private fun pick(request:Int, create:Boolean) {
        runCatching {
            ui.startActivityForResult(Intent(if (create) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = if (create) "application/json" else "*/*"
                if (create) putExtra(Intent.EXTRA_TITLE,"atlas-fit-backup.json")
            },request)
        }.onFailure { ui.message("Seletor de arquivos indisponível") }
    }
    fun document(request:Int, uri:Uri) {
        if (request == EXPORT) {
            val ok = runCatching {
                val stream = requireNotNull(ui.contentResolver.openOutputStream(uri))
                stream.bufferedWriter().use { it.write(JSONObject().put("format","atlas-fit-backup-v1").put("data",ui.store.backup()).toString()) }
            }.isSuccess
            ui.message(if (ok) "Backup exportado" else "Falha ao exportar")
        } else if (request == RESTORE) {
            val data = runCatching {
                val raw = requireNotNull(ui.contentResolver.openInputStream(uri)).bufferedReader().use { r ->
                    val buf = CharArray(4096); val text = StringBuilder()
                    while (true) { val n = r.read(buf); if (n < 0) break; require(text.length + n <= 10_000_000); text.append(buf,0,n) }
                    text.toString()
                }
                val obj = JSONObject(raw); require(obj.optString("format") == "atlas-fit-backup-v1"); obj.getJSONObject("data")
            }.getOrElse { ui.message("Backup inválido"); return }
            AlertDialog.Builder(ui).setTitle("Restaurar backup?").setMessage("Registros e campos ausentes serão recuperados. Valores existentes têm prioridade em conflitos.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Restaurar") { _,_ ->
                    val n = ui.store.restoreMissing(data)
                    ui.message(if (n == null) "Falha ao restaurar" else "$n registros ou campos recuperados"); show()
                }.show()
        }
    }
    companion object {
        private const val EXPORT = 71
        private const val RESTORE = 72
        private val goalFields = listOf(Field("stage1","Etapa 1 · gordura (%)",99.0),Field("stage2","Etapa 2 · gordura (%)",99.0),Field("lean","Massa magra desejada (kg)",250.0),Field("fat","Gordura desejada (%)",99.0),Field("protein","Proteína de referência (g)",500.0),Field("fiber","Fibras de referência (g)",150.0),Field("water","Água de referência (L)",12.0),Field("sleep","Sono de referência (h)",24.0))
        fun validGoals(obj:JSONObject):Boolean = obj.keys().asSequence().all { key ->
            val field = goalFields.find { it.key == key } ?: return@all false
            val value = obj.number(key) ?: return@all false
            value > 0 && value <= field.max
        }
    }
}
