package br.com.atlasfit

import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

/** Milestones express review and adherence, never guaranteed body outcomes. */
internal object CoachRoadmap {
    private val goalNames=listOf("Recomposição","Hipertrofia","Força","Condicionamento")
    private val reasons=listOf(
        "Combinar força e atividades toleráveis, acompanhar cintura, composição corporal e desempenho sem metas agressivas.",
        "Distribuir estímulos de força e recuperação para favorecer o desenvolvimento muscular, com progressões graduais.",
        "Priorizar técnica, movimentos de força e descanso; acompanhar desempenho em condições comparáveis.",
        "Combinar atividade aeróbica tolerável e força, monitorando minutos ativos, disposição e recuperação."
    )
    fun build(p:CoachProfile,days:List<PersonalDay>,start:LocalDate,notes:List<String>,connected:Boolean):JSONObject {
        val groups=days.flatMap{day->day.items.mapNotNull{item->CoachEngine.catalog.firstOrNull{it.exercise.name==item.name}?.group}}.distinct()
        val absent=listOf("Peito","Pernas","Costas","Posteriores","Core","Ombros","Braços").filter{it !in groups}
        val locations=days.groupingBy{it.location}.eachCount()
        val actual=days.sumOf{it.estimatedMinutes}
        val planned=days.sumOf{if(it.targetMinutes>0)it.targetMinutes else CoachEngine.sessionLimit(p,it.offset)}
        val goal=p.goal.coerceIn(0,3)
        val body=CoachBodyComposition.evaluate(p)
        val shortReview=if(body.active)" Compare apenas indicadores presentes no laudo, preferencialmente no mesmo equipamento e em condições semelhantes; confira também execução e recuperação." else ""
        val indicator=when(goal){
            0->"Compare cintura, força e tendência de medidas pelo mesmo método, sem promessa de perda mensal."
            1->"Compare séries e repetições em exercícios conhecidos; acompanhe medidas e recuperação."
            2->"Compare carga, repetições e execução no mesmo movimento; não teste cargas máximas."
            else->"Compare minutos ativos e esforço percebido em ritmos semelhantes; preserve dias de recuperação."
        }
        val phases=listOf(
            JSONObject().put("title","Curto prazo · semanas 1–4").put("date",start.plusWeeks(4).minusDays(1).toString()).put("objective","Estabelecer a rotina de ${days.size} fichas por semana e praticar técnica confortável. Revise qualquer exercício incompatível.").put("indicator","Fichas registradas / planejadas, recuperação e técnica. Revisão ao fim do primeiro bloco."+shortReview),
            JSONObject().put("title","Médio prazo · semanas 5–12").put("date",start.plusWeeks(12).minusDays(1).toString()).put("objective","Reavaliar a rotina com o Coach após cada bloco. Ajustar dificuldade ou volume somente se a recuperação e a execução forem estáveis.").put("indicator",indicator),
            JSONObject().put("title","Longo prazo · semanas 13–24").put("date",start.plusWeeks(24).minusDays(1).toString()).put("objective","Consolidar consistência; revisar objetivo, disponibilidade e novas avaliações. Manter o plano sustentável.").put("indicator","Compare o histórico de 12–24 semanas e a evolução individual, não um resultado corporal prometido.")
        )
        return JSONObject().put("goal",goalNames[goal]).put("reason",reasons[goal])
            .put("priority",body.regional?.label?.let{"$it · preferência regional confirmada"}?:listOf("Equilibrado","Peitoral","Costas","Pernas","Ombros")[p.priority.coerceIn(0,4)])
            .put("bodyCompositionUsed",body.active).apply{if(body.active)put("bioDate",p.bio.latestDate)}
            .put("source",if(connected)"Híbrido · seleção generativa validada" else "Coach local · regras adaptativas")
            .put("sessions",days.size).put("estimated",actual).put("plannedMinutes",planned)
            .put("locations",JSONObject(locations)).put("coverage",JSONArray(groups))
            .put("uncovered",JSONArray(absent)).put("notes",JSONArray(notes.distinct()))
            .put("phases",JSONArray(phases)).put("start",start.toString())
    }
    fun show(ui:MainActivity,parent:android.widget.LinearLayout,roadmap:JSONObject){
        ui.section(parent,"Justificativa e metas")
        ui.line(parent,roadmap.optString("goal")+" · "+roadmap.optString("priority"),18,accentColor,bold=true)
        ui.line(parent,roadmap.optString("reason"),14)
        if(roadmap.optBoolean("bodyCompositionUsed"))ui.line(parent,"Composição corporal de ${roadmap.optString("bioDate").localDate()?.br()} considerada; confirme novas avaliações antes de revisar a ficha.",13,mutedColor)
        ui.line(parent,"${roadmap.optInt("sessions")} fichas por semana · ${roadmap.optInt("estimated")}/${roadmap.optInt("plannedMinutes")} min planejados",13,mutedColor)
        val locations=roadmap.optJSONObject("locations")
        if(locations!=null)ui.line(parent,locations.keys().asSequence().joinToString(" · "){key->"${locations.optInt(key)} $key"},13,successColor)
        val absent=roadmap.optJSONArray("uncovered")
        if(absent!=null&&absent.length()>0)ui.line(parent,"Cobertura a revisar: "+(0 until absent.length()).joinToString(" · "){absent.optString(it)}+". A seleção não substitui avaliação profissional.",13,0xffe9bd6b.toInt())
        roadmap.optJSONArray("notes")?.let{a->for(i in 0 until a.length())ui.line(parent,"• "+a.optString(i),12,mutedColor)}
        for(phase in roadmap.optJSONArray("phases")?.objects().orEmpty()){
            val card=ui.card(parent)
            ui.line(card,phase.optString("title"),15,accentColor,bold=true)
            phase.optString("date").localDate()?.let{ui.line(card,"Revisão até ${it.br()}",12,mutedColor)}
            ui.line(card,phase.optString("objective"),14)
            ui.line(card,phase.optString("indicator"),13,mutedColor)
        }
        ui.line(parent,"Horizonte de acompanhamento, não promessa de resultados. Só o bloco confirmado entra na agenda; revise antes de prolongar.",12,mutedColor)
    }
}

