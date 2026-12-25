package br.com.atlasfit

import android.app.AlertDialog
import android.widget.LinearLayout
import org.json.JSONObject
import java.time.LocalDate

internal class RoutineEditor(private val ui:MainActivity){
    fun edit(slot:Session,template:Boolean,returnTo:()->Unit){
        if(!template&&(slot.date<LocalDate.now()||ui.store.sessions().any{it.date==slot.date}||Workout.entries.any{w->listOf(true,false).any{f->ui.store.draft(Session(slot.date,w,f))!=null}})){
            ui.message("Ficha registrada ou em andamento. O histórico não será alterado.");return
        }
        val existing=if(template)ui.store.sheetTemplate(slot) else ui.store.sheet(slot)
        show(existing,slot,template,false,returnTo)
    }
    fun create(date:LocalDate,returnTo:()->Unit){
        if(date<LocalDate.now()||ui.store.sessions().any{it.date==date}||Workout.entries.any{w->listOf(true,false).any{f->ui.store.draft(Session(date,w,f))!=null}}){
            ui.message("Escolha um dia futuro ou livre de registros.");return
        }
        val locations=CoachEngine.locations
        AlertDialog.Builder(ui).setTitle("Local da nova ficha").setItems(locations.toTypedArray()){_,which->
            val location=locations[which]
            val gear=SheetProfile.equipment(ui.store.objectPref("personalProfile"),location)
            show(RoutineSheet("Ficha de ${location.lowercase()}",location,30,emptyList(),gear),Session(date,Workout.PERSONAL,true),false,true,returnTo)
        }.show()
    }
    private fun show(initial:RoutineSheet,slot:Session,template:Boolean,newPlan:Boolean,returnTo:()->Unit){
        val profile=ui.store.objectPref("personalProfile")
        var current=initial
        val page=ui.screen("sheetEditor",if(newPlan)"Nova ficha" else "Editar ficha",returnTo)
        ui.line(page,if(template)"Modelo reutilizável · alterações valem para próximas sessões, não para registros anteriores." else "${slot.date.br()} · alterações somente nesta data",13,mutedColor)
        val settings=ui.card(page,highlighted=true)
        val title=ui.field(settings,"Nome da ficha",current.title,numeric=false)
        ui.line(settings,current.location,14,accentColor,bold=true)
        val time=ui.row(settings)
        lateinit var minutes:android.widget.Button
        val indicator=SheetProgress(ui,settings)
        val gearStatus=ui.line(settings,"",12,mutedColor)
        lateinit var gearButton:android.widget.Button
        val list=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL;page.addView(this)}
        fun chosenProfile()=SheetProfile.forEditing(profile,current.location,current.targetMinutes,current.equipment)
        fun choices()=CoachEngine.available(chosenProfile(),current.location)
        fun candidateItem(c:CoachChoice,budget:Int):PersonalItem{
            val p=chosenProfile()
            return CoachEngine.item(c,p,if(c.exercise.cardio)budget.coerceIn(1,15)else p.minutes)
        }
        fun selectExercise(options:List<PersonalItem>,onChosen:(PersonalItem)->Unit){
            if(options.isEmpty()){ui.message("Nenhum exercício compatível cabe neste tempo. Confira equipamentos, preferências ou duração.");return}
            val labels=options.map{"${it.name} · ${it.estimatedMinutes} min\n${it.reason}"}
            AlertDialog.Builder(ui).setTitle("Exercícios compatíveis").setItems(labels.toTypedArray()){_,i->onChosen(options[i])}.setNegativeButton("Cancelar",null).show()
        }
        lateinit var redraw:()->Unit
        redraw={
            indicator.update(current.budget,current.items.size)
            minutes.text="${current.targetMinutes} min · alterar"
            gearStatus.text=if(current.equipment.isEmpty())"Nenhum equipamento confirmado para novos exercícios." else current.equipment.joinToString(" · ")
            gearButton.text="Equipamentos · ${current.equipment.size}"
            list.removeAllViews()
            val compatible=choices()
            ui.section(list,"Exercícios · ${current.items.size}")
            current.items.forEachIndexed{index,item->
                val card=ui.card(list)
                val heading=ui.row(card)
                ui.line(heading,"${index+1}. ${item.name}",15,bold=true).apply{layoutParams=LinearLayout.LayoutParams(0,-2,1f)}
                ui.line(heading,"${item.estimatedMinutes} min",12,accentColor,bold=true)
                ui.line(card,item.prescription,13,mutedColor)
                ui.line(card,item.reason,11,mutedColor)
                if(compatible.none{it.exercise.name==item.name})ui.line(card,"Configuração atual não confirma a compatibilidade deste exercício herdado. Confira equipamento e aptidão antes de executar.",12,0xffe9bd6b.toInt())
                val actions=ui.row(card)
                ui.button(actions,"Trocar",weighted=true,compact=true){
                    val group=CoachEngine.catalog.firstOrNull{it.exercise.name==item.name}?.group
                    val available=current.targetMinutes-current.estimate+item.estimatedMinutes
                    val alternatives=compatible.filter{it.group==group&&current.items.none{s->s.name==it.exercise.name}}.map{candidateItem(it,available)}.filter{it.estimatedMinutes<=available}
                    selectExercise(alternatives){replacement->current=current.copy(items=current.items.toMutableList().apply{set(index,replacement)});redraw()}
                }
                ui.button(actions,"Retirar",weighted=true,compact=true){current=current.copy(items=current.items.filterIndexed{i,_->i!=index});redraw()}
                val move=ui.row(card)
                ui.button(move,"↑",weighted=true,compact=true){if(index>0){current=current.copy(items=current.items.toMutableList().apply{add(index-1,removeAt(index))});redraw()}}.isEnabled=index>0
                ui.button(move,"↓",weighted=true,compact=true){if(index<current.items.lastIndex){current=current.copy(items=current.items.toMutableList().apply{add(index+1,removeAt(index))});redraw()}}.isEnabled=index<current.items.lastIndex
                ui.button(move,"Ver guia",weighted=true,compact=true){ui.previewExercise(item.name){show(current.copy(title=title.text.toString().trim().ifBlank{current.title}),slot,template,newPlan,returnTo)}}
            }
            ui.button(list,"+ Acrescentar exercício",primary=true){
                val remaining=current.budget.remaining
                val options=compatible.filter{c->current.items.none{it.name==c.exercise.name}}.map{candidateItem(it,remaining)}.filter{it.estimatedMinutes<=remaining}
                selectExercise(options){item->current=current.copy(items=current.items+item);redraw()}
            }
            ui.line(list,"A barra estima preparação (4 min), execução e pausas. Não é obrigação ocupar todo o tempo.",12,mutedColor)
            ui.button(list,"Salvar ficha",primary=true){
                val final=current.copy(title=title.text.toString().trim().take(60))
                if(!final.valid()){ui.message(if(final.items.isEmpty())"Acrescente pelo menos um exercício." else if(final.budget.over)"O tempo estimado ultrapassa a duração." else "Confira os dados da ficha.");return@button}
                val incompatible=final.items.filter{item->compatible.none{it.exercise.name==item.name}}
                fun save(){
                    val done=if(template)ui.store.saveSheetTemplate(slot,final)else ui.store.saveDatedSheet(slot.date,final,newPlan)
                    if(done){ui.message("Ficha salva");returnTo()}else ui.message("Não foi possível salvar; confira se o dia ainda está livre.")
                }
                // Old, manually retained templates are never remapped silently. New items always come from the filtered pool.
                if(incompatible.isNotEmpty())AlertDialog.Builder(ui).setTitle("Revisar exercícios herdados").setMessage("Os exercícios abaixo não estão confirmados na configuração atual:\n"+incompatible.joinToString("\n"){it.name}+"\nMantenha apenas se você confirmar equipamento e aptidão. Esta ficha manual não é uma proposta validada do Coach.")
                    .setNegativeButton("Revisar",null).setPositiveButton("Manter ficha manual"){_,_->save()}.show()
                else if(newPlan&&ui.store.planned(slot.date)!=null)AlertDialog.Builder(ui).setTitle("Programar esta ficha?").setMessage("Ela substituirá o treino programado em ${slot.date.br()}, sem alterar registros.").setNegativeButton("Cancelar",null).setPositiveButton("Programar"){_,_->save()}.show()
                else save()
            }
        }
        minutes=ui.button(time,"${current.targetMinutes} min",weighted=true){
            val durations=(listOf(15,20,24,30,45,60,75,90)+current.targetMinutes).distinct().sorted().filter{template||it<=60}
            AlertDialog.Builder(ui).setTitle("Tempo disponível").setItems(durations.map{"$it min"}.toTypedArray()){_,i->current=current.copy(targetMinutes=durations[i]);redraw()}.show()
        }
        gearButton=ui.button(settings,"Equipamentos"){
            val options=CoachEngine.gearFor(current.location)
            val selected=BooleanArray(options.size){options[it] in current.equipment}
            AlertDialog.Builder(ui).setTitle("Equipamentos · ${current.location}").setMultiChoiceItems(options.toTypedArray(),selected){_,i,v->selected[i]=v}
                .setNegativeButton("Cancelar",null).setNeutralButton("Nenhum"){_,_->current=current.copy(equipment=emptySet());redraw()}
                .setPositiveButton("Confirmar"){_,_->current=current.copy(equipment=options.filterIndexed{i,_->selected[i]}.toSet());redraw()}.show()
        }
        if(!profile.has("age"))ui.line(settings,"Configure seu perfil no Coach para liberar sugestões adequadas à experiência. Até lá, novas opções são conservadoras.",12,mutedColor)
        redraw()
    }
}
