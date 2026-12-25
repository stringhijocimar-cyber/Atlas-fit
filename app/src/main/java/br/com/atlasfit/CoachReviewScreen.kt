package br.com.atlasfit

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.CheckBox
import java.time.LocalDate

internal class CoachReviewScreen(private val ui:MainActivity) {
    private fun check(parent:LinearLayout,label:String)=CheckBox(ui).apply {
        text=label;setTextColor(android.graphics.Color.WHITE);buttonTintList=ColorStateList.valueOf(accentColor)
        minHeight=ui.dp(48);parent.addView(this)
    }

    private fun evidence(parent:LinearLayout,value:WeekEvidence){
        val panel=ui.card(parent,highlighted=true)
        ui.line(panel,"Fichas com registro",13,mutedColor)
        ui.line(panel,"${value.registered} / ${value.planned}",26,accentColor,bold=true)
        panel.addView(ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=value.planned.coerceAtLeast(1);progress=value.registered
            progressTintList=ColorStateList.valueOf(successColor)
        },LinearLayout.LayoutParams(-1,ui.dp(9)))
        ui.line(panel,"${value.allExercises} ficha(s) com todos os exercícios registrados · ${value.exercisesDone}/${value.exercisesPlanned} exercícios",13)
        value.minutes?.let{ui.line(panel,"Tempo registrado: $it min",13,mutedColor)}
        ui.line(panel,"Esforço registrado · leve ${value.effortLight} · moderado ${value.effortModerate} · difícil ${value.effortHard} · dor ${value.effortPain}",13,mutedColor)
        ui.line(panel,"Registro parcial não equivale a concluir todas as séries. Sem registro não significa que você não treinou.",12,mutedColor)
    }

    fun show(){
        val page=ui.screen("periodization","Revisão semanal",ui::openConfirmedPlan)
        val today=LocalDate.now()
        val profile=ui.store.objectPref("personalProfile")
        val anchor=profile.optString("start").localDate()
        if(anchor==null||profile.optJSONArray("appliedDates")==null){
            ui.line(page,"Confirme primeiro uma ficha personalizada para acompanhar sua evolução por semanas.",15,mutedColor)
            ui.button(page,"Configurar STRONGHI Coach",primary=true,action=ui::openCoach)
            return
        }
        val context=ui.store.reviewContext(today)
        if(context==null){
            val card=ui.card(page,highlighted=true)
            ui.line(card,"Primeiro ciclo em andamento",20,accentColor,bold=true)
            ui.line(card,"Primeira revisão a partir de ${anchor.plusWeeks(1).br()}. Registre séries, repetições, cargas e esforço na rotina até lá.",14)
            ui.button(page,"Ver plano confirmado",action=ui::openConfirmedPlan)
            history(page)
            return
        }
        val w=context.window
        val summary=ui.card(page)
        ui.line(summary,"Semana ${w.number} · ${w.start.br()} a ${w.end.br()}",19,bold=true)
        ui.line(summary,"Próxima etapa: ${w.target.br()} a ${w.targetEnd.br()} · somente datas futuras não iniciadas",13,accentColor)
        if(w.extension)ui.line(summary,"Bloco anterior encerrado. A proposta pode renovar uma semana, copiando as fichas do último ciclo e preservando alterações manuais.",13,mutedColor)
        evidence(page,CoachPeriodization.evidence(context))
        if(w.number>1){
            val prior=context.copy(window=w.copy(start=w.start.minusWeeks(1),end=w.end.minusWeeks(1)))
            val previous=CoachPeriodization.evidence(prior)
            if(previous.planned>0)ui.line(page,"Semana anterior: ${previous.registered}/${previous.planned} fichas com registro · ${previous.allExercises} com todos os exercícios registrados.",13,mutedColor)
        }
        if(ui.store.hasCoachReview(w)){
            ui.line(page,"Revisão desta semana já confirmada. Próxima revisão após o encerramento do próximo ciclo de sete dias.",15,successColor,bold=true)
            ui.button(page,"Ver fichas na agenda",primary=true){ui.openCalendar(today)}
            history(page);return
        }
        if(context.future.isEmpty()){
            ui.line(page,"Não há fichas futuras livres para ajustar nesta janela. Treinos já iniciados e alterações manuais não serão sobrescritos.",15,mutedColor)
            ui.button(page,"Reconfigurar plano",action=ui::openCoach)
            history(page);return
        }
        val assessment=ui.card(page)
        ui.section(assessment,"Como você está hoje?")
        val recovery=RadioGroup(ui).apply{orientation=LinearLayout.VERTICAL}
        assessment.addView(recovery)
        listOf("Boa recuperação","Recuperação normal","Recuperação baixa · treino leve ou descanso").forEachIndexed{i,label->
            recovery.addView(RadioButton(ui).apply{
                id=1001+i;text=label;setTextColor(android.graphics.Color.WHITE)
                buttonTintList=ColorStateList.valueOf(accentColor);minHeight=ui.dp(44)
            })
        }
        val technique=check(assessment,"Confirmo que os registros comparáveis usaram o mesmo equipamento, carga e boa técnica, sem dor.")
        val ready=check(assessment,"Estou apto(a) para atividade geral, sem sintomas ou restrições não avaliados.")
        ui.line(assessment,"O Coach usa o histórico local nesta revisão. Se houver dor, mal-estar ou restrições não avaliadas, não execute o movimento e procure orientação.",12,mutedColor)
        ui.button(page,"Gerar proposta da próxima semana",primary=true){
            val selected=recovery.checkedRadioButtonId-1001
            if(selected !in 0..2){ui.message("Informe como está sua recuperação.");return@button}
            if(!ready.isChecked){ui.message("Confirme a aptidão antes de gerar ajustes de treino.");return@button}
            preview(CoachPeriodization.propose(context,selected,technique.isChecked))
        }
        history(page)
    }

    private fun preview(proposal:ReviewProposal){
        val page=ui.screen("periodization","Proposta de ajuste",::show)
        val context=proposal.context
        val w=context.window
        val card=ui.card(page,highlighted=true)
        ui.line(card,proposal.phase.label,21,accentColor,bold=true)
        ui.line(card,"${w.target.br()} a ${w.targetEnd.br()} · ${proposal.adjusted} ficha(s) com ajuste",14)
        if(w.extension)ui.line(card,"${proposal.changes.count{it.after!=null}} ficha(s) serão programadas e ${context.extensionRest.size} dia(s) livres sem ficha serão de descanso.",13,mutedColor)
        proposal.notes.forEach{ui.line(card,"• $it",13,mutedColor)}
        for(change in proposal.changes){
            val item=ui.card(page)
            ui.line(item,"${change.slot.date.br()} · ${change.slot.sheet.location}",15,accentColor,bold=true)
            ui.line(item,change.slot.sheet.title,17,bold=true)
            if(change.after==null)ui.line(item,"Proposta: dia de descanso",15,successColor,bold=true)
            else if(change.after==change.slot.sheet)ui.line(item,if(w.extension)"Repetir a ficha sem aumento"else "Manter ficha atual",14,mutedColor)
            else {
                ui.line(item,"${change.slot.sheet.items.size} → ${change.after.items.size} exercícios · tempo estimado ${change.slot.sheet.estimate} → ${change.after.estimate} min",13,mutedColor)
                for(before in change.slot.sheet.items){
                    val after=change.after.items.firstOrNull{it.name==before.name}
                    if(after==before)continue
                    ui.line(item,before.name,14,bold=true)
                    ui.line(item,"Antes: ${before.prescription}",12,mutedColor)
                    ui.line(item,if(after==null)"Proposta: retirar da ficha" else "Proposta: ${after.prescription}",13,successColor)
                }
            }
            change.reasons.forEach{ui.line(item,it,12,mutedColor)}
        }
        ui.line(page,"A carga não é modificada. O registro da revisão entra no histórico; fichas realizadas, rascunhos, dias de hoje e alterações manuais conflitantes permanecem intactos. Se as condições mudarem, reavalie.",13,mutedColor)
        ui.button(page,if(w.extension)"Confirmar próxima semana" else if(proposal.adjusted==0)"Registrar revisão e manter fichas" else "Aplicar ajustes futuros",primary=true){
            AlertDialog.Builder(ui).setTitle("Confirmar revisão semanal?")
                .setMessage(if(w.extension)"Programar somente as datas futuras livres exibidas e os dias de descanso previstos. Nenhum treino iniciado será alterado." else "Alterar somente as fichas futuras exibidas. Nenhuma carga ou registro de treino será alterado.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Confirmar"){_,_->
                    val count=ui.store.applyCoachReview(proposal)
                    if(count==null){ui.message("A agenda ou os registros mudaram. Gere a revisão novamente.");show()}
                    else{ui.message(if(count==0)"Revisão registrada. Fichas mantidas." else "$count dia(s) com ficha atualizada.");show()}
                }.show()
        }
        ui.button(page,"Voltar sem aplicar",action=::show)
    }

    private fun history(page:LinearLayout){
        val reviews=ui.store.coachReviews()
        if(reviews.isEmpty())return
        ui.section(page,"Histórico de revisões")
        reviews.take(12).forEach{review->
            val item=ui.card(page)
            val phase=ReviewPhase.entries.firstOrNull{it.name==review.optString("phase")}?.label?:"Revisão"
            ui.line(item,phase,16,accentColor,bold=true)
            ui.line(item,"Semana ${review.optInt("week")} · ${review.optString("start").localDate()?.br()} a ${review.optString("end").localDate()?.br()}",13)
            ui.line(item,"${review.optInt("registered")}/${review.optInt("planned")} fichas com registro · confirmada em ${review.optString("acceptedAt").localDate()?.br()}",12,mutedColor)
            val notes=review.optJSONArray("notes")
            if(notes!=null)ui.button(item,"Ver justificativa",compact=true){
                val changes=review.optJSONArray("changes")?.objects().orEmpty().flatMap{entry->
                    entry.optJSONArray("reasons")?.let{a->(0 until a.length()).map{"${entry.optString("date").localDate()?.br()} · ${a.optString(it)}"}}.orEmpty()
                }
                AlertDialog.Builder(ui).setTitle(phase).setMessage(((0 until notes.length()).map{notes.optString(it)}+changes).joinToString("\n\n"))
                    .setPositiveButton("Fechar",null).show()
            }
        }
    }
}
