package br.com.atlasfit

import android.app.AlertDialog
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

internal data class PersonalItem(val name:String,val prescription:String) {
    fun json()=JSONObject().put("name",name).put("prescription",prescription)
}
internal data class PersonalDay(val offset:Int,val title:String,val items:List<PersonalItem>) {
    fun json()=JSONObject().put("title",title).put("items",JSONArray(items.map { it.json() }))
}
internal object PersonalPlanner {
    fun generate(goal:Int,days:Int,minutes:Int,level:Int,priority:Int,equipment:Int):List<PersonalDay> {
        require(days in 2..5 && minutes in 20..60)
        val a=Workout.A.exercises; val b=Workout.B.exercises; val c=Workout.C.exercises
        val chest=if(equipment==1) a[1] else a[2]
        val legs=if(equipment==1) b[2] else b[1]
        val pull=c[0]; val row=c[1]; val ham=b[3]; val shoulders=a[4]; val arms=c[7]
        val press=a[1]; val cardio=Workout.CARDIO.exercises[0]
        val upper=listOf(chest,row,shoulders,pull,arms,a[6],a[0])
        val lower=listOf(legs,ham,b[0],b[6],b[4])
        val full1=listOf(chest,legs,row,ham,shoulders,pull)
        val full2=listOf(pull,legs,press,ham,shoulders,arms)
        val full3=listOf(press,b[2],row,ham,a[0],b[6])
        val templates=when(days) {
            2->listOf(0 to full1,3 to full2)
            3->listOf(0 to full1,2 to full2,4 to full3)
            4->listOf(0 to upper,1 to lower,3 to upper,5 to lower)
            else->listOf(0 to upper,1 to lower,2 to listOf(cardio),3 to upper,5 to lower)
        }
        val sets=if(level==0 || minutes==20)2 else 3
        val reps=if(goal==2 && level>0) "6–10" else if(goal==3) "10–15" else "8–12"
        val capacity=(minutes/(sets*3+1)).coerceIn(3,7)
        return templates.map { (offset,raw) ->
            val ordered=raw.toMutableList()
            val focus=when(priority){1->chest;2->pull;3->legs;4->shoulders;else->null}
            // Reorder a movement already in this day's split, without adding volume or changing the split.
            if(focus!=null && ordered.remove(focus))ordered.add(0,focus)
            val selected=ordered.take(capacity).toMutableList()
            if(goal in listOf(0,3) && minutes>=45 && selected.none { it.cardio } && selected.size>=4) {
                selected.removeAt(selected.lastIndex);selected.add(cardio)
            }
            val items=selected.map { ex -> PersonalItem(ex.name,if(ex.cardio) "${if(raw.size==1)minutes else 10} min em ritmo confortável" else "$sets séries de $reps · técnica controlada · descanso 90–120 s") }
            PersonalDay(offset,if(raw.size==1)"Cardio leve" else if(days>=4 && raw==upper)"Tronco" else if(days>=4)"Pernas" else "Corpo inteiro",items)
        }
    }
}
internal class PersonalPlannerScreen(private val ui:MainActivity) {
    private val goals=StronghiEducation.goals.map { it.title }
    private val priorities=listOf("Equilibrado","Peitoral","Costas","Pernas","Ombros")
    private fun select(parent:LinearLayout,label:String,values:List<String>,selected:Int=0):Spinner {
        ui.line(parent,label,14,mutedColor,bold=true)
        return Spinner(ui).apply {
            adapter=ArrayAdapter(ui,android.R.layout.simple_spinner_dropdown_item,values)
            background=ui.surface(panelColor,12,outlineColor)
            setPadding(ui.dp(10),0,ui.dp(10),0);setSelection(selected.coerceIn(0,values.lastIndex))
            parent.addView(this,LinearLayout.LayoutParams(-1,ui.dp(52)).apply { bottomMargin=ui.dp(8) })
        }
    }
    fun show() {
        val page=ui.screen("planner","STRONGHI Coach")
        ui.line(page,"Planejamento personalizado por regras locais. Não é IA generativa nem avaliação clínica. As fichas A/B/C originais permanecem disponíveis.",14,mutedColor)
        val old=ui.store.objectPref("personalProfile")
        val form=ui.card(page)
        ui.section(form,"01 · Sua próxima evolução")
        ui.line(form,"Selecione o caminho que combina com você.",14,mutedColor)
        var selectedGoal=old.optInt("goal").coerceIn(0,3)
        val goalGrid=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL;form.addView(this) }
        val goalDetail=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL;form.addView(this) }
        fun renderGoals() {
            goalGrid.removeAllViews();goalDetail.removeAllViews()
            StronghiEducation.goals.chunked(2).forEachIndexed { rowIndex, choices ->
                val row=ui.row(goalGrid)
                choices.forEachIndexed { index,g ->
                    val id=rowIndex*2+index
                    val tile=LinearLayout(ui).apply {
                        orientation=LinearLayout.VERTICAL
                        setPadding(ui.dp(10),ui.dp(10),ui.dp(10),ui.dp(10))
                        background=ui.surface(panelColor,18,if(id==selectedGoal)accentColor else outlineColor)
                        isFocusable=true;isSelected=id==selectedGoal
                        contentDescription=g.title
                        setOnClickListener { selectedGoal=id;renderGoals() }
                    }
                    row.addView(tile,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(ui.dp(3),ui.dp(3),ui.dp(3),ui.dp(3)) })
                    val ex=ExerciseGuides.exercises.first { ExerciseGuides[it].id==g.art }
                    tile.addView(ExerciseArt.phase(ui,ExerciseGuides[ex],true),LinearLayout.LayoutParams(-1,ui.dp(132)))
                    ui.line(tile,if(id==selectedGoal)"●  SELECIONADO" else "0"+(id+1)+"  /  OBJETIVO",10,if(id==selectedGoal)accentColor else mutedColor,bold=true)
                    ui.line(tile,g.title,15,if(id==selectedGoal)accentColor else android.graphics.Color.WHITE,bold=true)
                    ui.line(tile,g.short,12,mutedColor)
                }
            }
            val g=StronghiEducation.goals[selectedGoal]
            ui.line(goalDetail,g.strategy,14)
            ui.button(goalDetail,"Como atingir este objetivo") { ui.openFuel(selectedGoal) }
        }
        renderGoals()
        ui.section(form,"02 · Sua rotina")
        val days=select(form,"Dias disponíveis por semana",listOf("2","3","4","5"),old.optInt("days",3)-2)
        val mins=select(form,"Tempo por sessão",listOf("20 min","30 min","45 min","60 min","15 min"),old.optInt("minutesIndex",1))
        val level=select(form,"Experiência",listOf("Iniciante / retorno","Intermediário","Experiente"),old.optInt("level"))
        val priority=select(form,"Grupo prioritário",priorities,old.optInt("priority"))
        val locations=listOf("Academia","Casa","Condomínio","Ar livre","Viagem")
        val location=select(form,"Local de treino",locations,old.optInt("location",0))
        val planName=ui.field(form,"Nome da ficha (opcional)",old.optString("planName"),numeric=false)
        ui.section(form,"Equipamentos realmente disponíveis")
        ui.line(form,"Sem equipamento? Deixe todas as caixas vazias. Marque apenas o que existe no local.",13,mutedColor)
        val savedGear=old.optJSONArray("gear")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.toSet() }
        val checks=FlexibleCatalog.gear.associateWith { gear ->
            android.widget.CheckBox(ui).apply {
                text=gear;setTextColor(android.graphics.Color.WHITE)
                isChecked=if(savedGear!=null)gear in savedGear else false
                form.addView(this)
            }
        }
        val buttons=ui.row(form)
        ui.button(buttons,"Marcar todos",weighted=true){checks.values.forEach{it.isChecked=true}}
        ui.button(buttons,"Sem equipamento",weighted=true){checks.values.forEach{it.isChecked=false}}
        val avoidImpact=android.widget.CheckBox(ui).apply {
            text="Preferir baixo impacto";setTextColor(android.graphics.Color.WHITE);isChecked=old.optBoolean("lowImpact",true);form.addView(this)
        }
        ui.line(form,"Lesão, dor ou restrição clínica não avaliada: obtenha orientação profissional. O filtro não substitui essa avaliação.",13,mutedColor)
        ui.section(form,"03 · Metas corporais (opcionais)")
        val goalsNow=ui.store.controlGoals()
        val fat=ui.field(form,"Meta opcional de gordura (%)",goalsNow.number("fat")?.br().orEmpty())
        val lean=ui.field(form,"Meta opcional de massa magra (kg)",goalsNow.number("lean")?.br().orEmpty())
        ui.line(form,"Metas estéticas não são obrigatórias; devem ser individualizadas. Não treine com sintomas que exigem avaliação médica.",13,mutedColor)
        val ready=android.widget.CheckBox(ui).apply { text="Estou apto a treinar, sem sintomas agudos ou restrição médica não avaliada."; setTextColor(android.graphics.Color.WHITE);form.addView(this) }
        var start=LocalDate.now()
        lateinit var startButton:android.widget.Button
        startButton=ui.button(form,"Começar em ${start.br()}") { ui.pickDate(start) { if(it>=LocalDate.now()) { start=it;startButton.text="Começar em ${start.br()}" } else ui.message("Escolha hoje ou data futura") } }
        ui.button(form,"Gerar proposta",primary=true) {
            if(!ready.isChecked) { ui.message("Avalie sua aptidão e sintomas antes de planejar.");return@button }
            val obj=JSONObject(goalsNow.toString())
            for((key,field) in listOf("fat" to fat,"lean" to lean)) {
                if(field.text.isBlank())continue
                val value=field.text.toString().decimal()
                if(value==null || value<=0 || value>(if(key=="fat")99.0 else 250.0)) { field.error="Valor inválido";return@button }
                obj.put(key,value)
            }
            val profile=JSONObject().put("goal",selectedGoal).put("days",days.selectedItemPosition+2)
                .put("minutesIndex",mins.selectedItemPosition).put("level",level.selectedItemPosition).put("priority",priority.selectedItemPosition)
                .put("location",location.selectedItemPosition).put("planName",planName.text.toString().trim().take(40))
                .put("lowImpact",avoidImpact.isChecked)
            val gear=checks.filterValues { it.isChecked }.keys
            profile.put("gear",JSONArray(gear.toList()))
            val plan=FlexibleCatalog.generate(selectedGoal,days.selectedItemPosition+2,listOf(20,30,45,60,15)[mins.selectedItemPosition],level.selectedItemPosition,priority.selectedItemPosition,gear,avoidImpact.isChecked,profile.optString("planName").ifBlank { locations[location.selectedItemPosition] })
            preview(start,plan,profile,obj)
        }
    }
    private fun preview(start:LocalDate,plan:List<PersonalDay>,profile:JSONObject,goals:JSONObject) {
        val page=ui.screen("planner","Seu plano",::show)
        ui.line(page,"${this.goals[profile.optInt("goal")]} · ${plan.size} dias · foco: ${priorities[profile.optInt("priority")]}",16,accentColor,bold=true)
        ui.button(page,"Guia alimentar e estratégia deste objetivo") { ui.openFuel(profile.optInt("goal")) }
        ui.line(page,"Comece com cargas confortáveis e 2–3 repetições em reserva. Faça aquecimento e ajuste a amplitude. Prioridade reorganiza a ordem dos exercícios, sem sobrecarregar o grupo.",14,mutedColor)
        val edited=plan.toMutableList()
        val gear=profile.optJSONArray("gear")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.toSet() }.orEmpty()
        for((dayIndex,day) in plan.withIndex()) {
            val panel=ui.card(page)
            ui.line(panel,"${start.plusDays(day.offset.toLong()).br()} · ${day.title}",18,bold=true)
            val itemList=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL;panel.addView(this) }
            fun drawItems() {
                itemList.removeAllViews()
                val current=edited[dayIndex]
                current.items.forEachIndexed { itemIndex,item ->
                    ui.line(itemList,item.name,15,bold=true);ui.line(itemList,item.prescription,12,mutedColor)
                    val actions=ui.row(itemList)
                    ui.button(actions,"Trocar",weighted=true,compact=true){
                        val choices=FlexibleCatalog.substitutes(item.name,gear,profile.optBoolean("lowImpact",true)).filter { ex->current.items.none { it.name==ex.name } }
                        if(choices.isEmpty())ui.message("Nenhuma alternativa compatível. Revise os equipamentos.")
                        else AlertDialog.Builder(ui).setTitle("Alternativas compatíveis").setItems(choices.map { it.name }.toTypedArray()){_,index->
                            val newItems=current.items.toMutableList();newItems[itemIndex]=item.copy(name=choices[index].name)
                            edited[dayIndex]=current.copy(items=newItems);drawItems()
                        }.show()
                    }
                    ui.button(actions,"Retirar",weighted=true,compact=true){
                        if(current.items.size<=1)ui.message("Mantenha pelo menos um exercício.")
                        else { edited[dayIndex]=current.copy(items=current.items.filterIndexed { i,_->i!=itemIndex });drawItems() }
                    }
                }
                ui.button(itemList,"+ Acrescentar exercício"){
                    val choices=FlexibleCatalog.available(gear,profile.optBoolean("lowImpact",true)).filter { ex->current.items.none { it.name==ex.name } }
                    if(choices.isEmpty())ui.message("Todos os exercícios compatíveis já foram incluídos.")
                    else AlertDialog.Builder(ui).setTitle("Adicionar exercício").setItems(choices.map { it.name }.toTypedArray()){_,index->
                        val ex=choices[index]
                        val item=FlexibleCatalog.item(ex,profile.optInt("goal"),profile.optInt("level"),listOf(20,30,45,60,15)[profile.optInt("minutesIndex",1).coerceIn(0,4)])
                        edited[dayIndex]=current.copy(items=current.items+item);drawItems()
                    }.show()
                }
            }
            drawItems()
            ui.line(panel,"Ao acrescentar exercícios, confira se o tempo e a recuperação continuam adequados.",12,mutedColor)
        }
        ui.line(page,"Ao aplicar, a agenda dos próximos sete dias a partir da data escolhida será substituída, exceto dias com treinos salvos ou em andamento. O treino personalizado pode ser aberto na Agenda.",13,mutedColor)
        ui.button(page,"Aplicar à agenda",primary=true) {
            AlertDialog.Builder(ui).setTitle("Aplicar plano de sete dias?").setMessage("Preservaremos as fichas originais e os dias com registros ou rascunhos. Os dias restantes serão reprogramados.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Aplicar") { _,_->
                    val count=ui.store.savePersonalWeek(start,edited,profile)
                    if(count==null)ui.message("Falha ao salvar") else { val ok=ui.store.saveControlGoals(goals);ui.message("$count dias atualizados.${if(!ok) " Falha ao salvar metas." else ""}");show() }
                }.show()
        }
        ui.button(page,"Alterar preferências",action=::show)
    }
}
