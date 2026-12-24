package br.com.atlasfit

import android.app.AlertDialog
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt

internal data class PersonalItem(val name:String,val prescription:String,val reason:String="",val estimatedMinutes:Int=0) {
    fun json()=JSONObject().put("name",name).put("prescription",prescription).put("reason",reason).put("estimatedMinutes",estimatedMinutes)
}
internal data class PersonalDay(val offset:Int,val title:String,val items:List<PersonalItem>,val location:String="",val estimatedMinutes:Int=0,val targetMinutes:Int=0) {
    fun json()=JSONObject().put("title",title).put("items",JSONArray(items.map { it.json() })).put("location",location).put("estimatedMinutes",estimatedMinutes).put("targetMinutes",targetMinutes)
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
    private var draftProfile:JSONObject?=null
    private var coachEndpoint=""
    private val goals=StronghiEducation.goals.map{it.title}
    private val priorities=listOf("Equilibrado","Peitoral","Costas","Pernas","Ombros")
    private val durations=listOf(15,20,30,45,60)
    private val weekdays=listOf("Segunda","Terça","Quarta","Quinta","Sexta","Sábado","Domingo")
    private fun spinner(values:List<String>,selected:Int)=Spinner(ui).apply{
        adapter=ArrayAdapter(ui,android.R.layout.simple_spinner_dropdown_item,values)
        background=ui.surface(panelColor,12,outlineColor)
        setPadding(ui.dp(10),0,ui.dp(10),0);setSelection(selected.coerceIn(0,values.lastIndex))
    }
    private fun select(parent:LinearLayout,label:String,values:List<String>,selected:Int=0):Spinner{
        ui.line(parent,label,13,mutedColor,bold=true)
        return spinner(values,selected).also{parent.addView(it,LinearLayout.LayoutParams(-1,ui.dp(52)).apply{bottomMargin=ui.dp(6)})}
    }
    private fun check(parent:LinearLayout,label:String,selected:Boolean=false)=android.widget.CheckBox(ui).apply{
        text=label;setTextColor(android.graphics.Color.WHITE);isChecked=selected
        minHeight=ui.dp(44);parent.addView(this)
    }
    private fun refreshDayCounts(label:android.widget.TextView,selected:List<android.widget.CheckBox>,spinners:List<Spinner>,locations:List<String>){
        val groups=selected.indices.filter{selected[it].isChecked&&it<spinners.size}.map{locations[spinners[it].selectedItemPosition.coerceIn(0,locations.lastIndex)]}.groupingBy{it}.eachCount()
        label.text="${groups.values.sum()} fichas/semana"+if(groups.isEmpty())"" else " · "+groups.entries.joinToString(" · "){"${it.value} ${it.key}"}
    }
    private fun bioDetails(parent:LinearLayout,bio:CoachBio){
        if(bio.latestDate.isBlank()){
            ui.line(parent,"Nenhuma avaliação de composição corporal registrada. Você pode montar um plano e adicionar os dados depois.",13,mutedColor);return
        }
        ui.line(parent,"Última avaliação: ${bio.latestDate.localDate()?.br()}"+if(bio.source.isNotBlank())" · ${bio.source}" else "",14,accentColor,bold=true)
        val values=listOf("Peso na avaliação" to bio.weight?.let{"${fmt(it)} kg"},"Gordura corporal" to bio.fat?.let{"${fmt(it)}%"},
            "Massa gorda" to bio.fatKg?.let{"${fmt(it)} kg"},"Massa muscular total" to bio.totalMuscleKg?.let{"${fmt(it)} kg"},
            (if(bio.leanDerived)"Massa livre de gordura (calculada)" else "Massa livre de gordura") to bio.lean?.let{"${fmt(it)} kg"},
            "Músculo esquelético" to bio.muscle?.let{"${fmt(it)} kg"},"Cintura" to bio.waist?.let{"${fmt(it)} cm"},
            "Água corporal" to (bio.water?.let{"${fmt(it)}%"}?:bio.waterKg?.let{"${fmt(it)} kg"}),"Nível visceral (escala do aparelho)" to bio.visceral?.let{fmt(it)})
        values.forEach{(label,value)->if(value!=null)ui.line(parent,"$label · $value",13)}
        if(bio.newerWeightDate.isNotBlank()&&bio.newerWeightKg!=null)ui.line(parent,"Pesagem posterior: ${fmt(bio.newerWeightKg)} kg · ${bio.newerWeightDate.localDate()?.br()} (não altera a data da composição)",13,mutedColor)
        if(!bio.recent)ui.line(parent,"Laudo de composição com mais de 90 dias: referência histórica, sem ajuste automático da ficha.",13,mutedColor)
        if(bio.comparedDate.isNotBlank()){
            ui.line(parent,"Comparação com ${bio.comparedDate.localDate()?.br()} · mesma origem registrada",12,accentColor,bold=true)
            listOf("Peso" to bio.deltaWeight?.let{"${signed(it)} kg"},"Gordura" to bio.deltaFat?.let{"${signed(it)} p.p."},
                "Massa livre de gordura" to bio.deltaLean?.let{"${signed(it)} kg"},"Músculo esquelético" to bio.deltaMuscle?.let{"${signed(it)} kg"}).forEach{(k,v)->if(v!=null)ui.line(parent,"$k · $v",13)}
        }else ui.line(parent,"Sem comparação da mesma origem em data anterior.",12,mutedColor)
        ui.line(parent,"Estimativas variam com hidratação e equipamento. Não são diagnóstico e não determinam carga nem intensidade automaticamente.",12,mutedColor)
    }
    private fun fmt(value:Double)=((value*10).roundToInt()/10.0).br()
    private fun signed(value:Double)=(if(value>0)"+" else "")+fmt(value)
    fun show(){
        val page=ui.screen("planner","STRONGHI Coach",ui::openSettings)
        ui.line(page,"Avaliação, rotina e proposta de treino. Coach adaptativo funciona offline; IA conectada é opcional e exige sua autorização.",14,mutedColor)
        val old=draftProfile?:ui.store.objectPref("personalProfile")
        val bio=CoachBio.from(ui.store.assessments(),LocalDate.now())
        val basics=ui.card(page,highlighted=true)
        ui.section(basics,"Seu perfil")
        val age=ui.field(basics,"Idade em anos (18+)",old.optString("age").takeIf{it!="0"&&it.isNotBlank()}?:bio.ageYears?.toInt()?.toString().orEmpty(),decimals=false)
        val measures=ui.row(basics)
        val height=ui.field(measures,"Altura (cm) · opcional",old.optString("height").takeIf{it.isNotBlank()}?:bio.heightCm?.br().orEmpty(),weighted=true)
        val weight=ui.field(measures,"Peso (kg) · opcional",old.number("weight")?.br()?:(bio.newerWeightKg?:bio.weight)?.br().orEmpty(),weighted=true)
        val level=select(basics,"Experiência",listOf("Iniciante / retorno","Intermediário","Experiente"),old.optInt("level"))
        val goal=select(basics,"Objetivo principal",goals,old.optInt("goal"))
        val priority=select(basics,"Grupo prioritário",priorities,old.optInt("priority"))
        ui.line(basics,"Confira idade e altura sugeridas pelo laudo, quando disponíveis. Objetivos, experiência e idade orientam a progressão inicial.",12,mutedColor)
        val bioCard=ui.card(page)
        ui.section(bioCard,"Composição corporal")
        bioDetails(bioCard,bio)
        val useBio=check(bioCard,"Usar composição corporal para adaptar a ficha",old.optBoolean("useBio",true)&&bio.compositionAvailable()&&bio.recent)
        useBio.isEnabled=bio.compositionAvailable()&&bio.recent
        ui.line(bioCard,"Quando disponível, a avaliação orienta a distribuição de força e cardio conforme o objetivo. Não altera cargas automaticamente e não é obrigatória.",12,mutedColor)
        val suggestion=CoachBodyComposition.regional(bio)
        val regional=if(suggestion!=null){
            ui.line(bioCard,"Proporções musculares do aparelho · ${suggestion.proportions.entries.joinToString(" · "){(k,v)->"$k: ${fmt(v)}%"}}",13)
            ui.line(bioCard,"Possível preferência: ${suggestion.label}. É uma observação relativa do aparelho, não diagnóstico. O critério de contraste é conservador e não clínico; só será usado com foco Equilibrado e sua confirmação.",12,mutedColor)
            check(bioCard,"Aceitar preferência regional sugerida",old.optBoolean("regionalFromBio",false)&&useBio.isChecked).apply{
                isEnabled=useBio.isChecked
                useBio.setOnCheckedChangeListener{_,checked->isEnabled=checked;if(!checked)isChecked=false}
            }
        }else{
            if(bio.compositionAvailable()&&bio.recent)ui.line(bioCard,"Segmentos incompletos ou sem contraste suficiente para sugerir preferência; escolha seu foco se desejar.",12,mutedColor)
            null
        }
        ui.button(bioCard,"Registrar ou consultar bioimpedância"){ui.openBio()}
        val routine=ui.card(page)
        ui.section(routine,"Disponibilidade semanal")
        ui.line(routine,"Marque os dias que consegue treinar e escolha o local de cada um.",13,mutedColor)
        val minuteIndex=if(old.has("minutes"))durations.indexOf(old.optInt("minutes")).coerceAtLeast(0) else durations.indexOf(listOf(20,30,45,60,15)[old.optInt("minutesIndex",1).coerceIn(0,4)])
        val mins=select(routine,"Tempo por sessão",durations.map{"$it min"},minuteIndex)
        val oldDays=old.optJSONObject("dayLocations")
        val oldLocation=when(old.optInt("location",0)){0->"Academia";3->"Ar livre";else->"Casa"}
        val locations=CoachEngine.locations
        val selectedDays=mutableListOf<android.widget.CheckBox>()
        val dayLocations=mutableListOf<Spinner>()
        val dayMinutes=mutableListOf<Spinner>()
        val oldMinutes=old.optJSONObject("dayMinutes")
        val counts=ui.line(routine,"",13,accentColor,bold=true)
        for(i in weekdays.indices){
            val row=ui.row(routine).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
            val saved=oldDays?.optString(i.toString()).orEmpty()
            val chosen=android.widget.CheckBox(ui).apply{
                text=weekdays[i];setTextColor(android.graphics.Color.WHITE);isChecked=if(oldDays!=null)saved.isNotBlank() else i in listOf(0,2,4)
                minHeight=ui.dp(50)
            }
            row.addView(chosen,LinearLayout.LayoutParams(0,ui.dp(52),.9f))
            val sp=spinner(locations,locations.indexOf(saved.ifBlank{oldLocation}).coerceAtLeast(0))
            row.addView(sp,LinearLayout.LayoutParams(0,ui.dp(52),1.3f))
            val duration=spinner(listOf("Padrão")+durations.map{"$it min"},durations.indexOf(oldMinutes?.optInt(i.toString(),0)?:0)+1)
            val durationRow=ui.row(routine).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
            ui.line(durationRow,"Duração",12,mutedColor).apply{layoutParams=LinearLayout.LayoutParams(0,-2,.9f)}
            durationRow.addView(duration,LinearLayout.LayoutParams(0,ui.dp(48),1.3f));duration.isEnabled=chosen.isChecked
            sp.isEnabled=chosen.isChecked
            selectedDays.add(chosen);dayLocations.add(sp);dayMinutes.add(duration)
            chosen.setOnCheckedChangeListener{_,checked->sp.isEnabled=checked;duration.isEnabled=checked;refreshDayCounts(counts,selectedDays,dayLocations,locations)}
            sp.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onNothingSelected(parent:android.widget.AdapterView<*>?){};override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:android.view.View?,position:Int,id:Long){refreshDayCounts(counts,selectedDays,dayLocations,locations)}}
        }
        refreshDayCounts(counts,selectedDays,dayLocations,locations)
        ui.line(routine,"Cada dia marcado cria uma ficha. Padrão usa o tempo geral; você pode definir 15–60 minutos por dia.",12,mutedColor)
        val weeks=select(routine,"Duração do bloco",listOf("1 semana","4 semanas"),if(old.optInt("weeks",4)==1)0 else 1)
        val planName=ui.field(routine,"Nome do plano (opcional)",old.optString("planName"),numeric=false)
        val gearCard=ui.card(page)
        ui.section(gearCard,"Equipamentos por local")
        ui.line(gearCard,"Confirme equipamentos específicos em cada ambiente. Sem confirmação, o gerador usa apenas opções de peso corporal compatíveis. Ausência de equipamento de puxada limita o trabalho de costas.",13,mutedColor)
        val oldGear=old.optJSONObject("gearByLocation")
        val legacy=old.optJSONArray("gear")?.let{arr->(0 until arr.length()).map{arr.optString(it)}.toSet()}.orEmpty()
        val gear=locations.associateWith{location->
            val saved=oldGear?.optJSONArray(location)?.let{arr->(0 until arr.length()).map{arr.optString(it)}.toSet()}
            (saved?:if(location==oldLocation)legacy else emptySet()).intersect(CoachEngine.gearFor(location).toSet()).toMutableSet()
        }
        for(location in locations){
            val summary=ui.line(gearCard,"",12,mutedColor)
            lateinit var selectGear:android.widget.Button
            fun refresh(){val chosen=gear.getValue(location);summary.text=if(chosen.isEmpty())"Nenhum equipamento confirmado" else chosen.joinToString(" · ");selectGear.text="$location · ${chosen.size} itens"}
            selectGear=ui.button(gearCard,location){
                val options=CoachEngine.gearFor(location)
                val checked=BooleanArray(options.size){options[it] in gear.getValue(location)}
                AlertDialog.Builder(ui).setTitle("Equipamentos · $location")
                    .setMultiChoiceItems(options.toTypedArray(),checked){_,which,value->checked[which]=value}
                    .setNegativeButton("Cancelar",null).setNeutralButton("Sem equipamento"){_,_->gear.getValue(location).clear();refresh()}
                    .setPositiveButton("Confirmar"){_,_->gear.getValue(location).apply{clear();addAll(options.filterIndexed{index,_->checked[index]})};refresh()}.show()
            }
            refresh()
        }
        val safety=ui.card(page)
        ui.section(safety,"Preferências e aptidão")
        val recovery=select(safety,"Como está sua recuperação hoje?",listOf("Boa","Normal","Baixa · quero treino leve"),1)
        val adaptiveHistory=check(safety,"Considerar exercícios registrados nos últimos 28 dias",old.optBoolean("adaptiveHistory",true))
        ui.line(safety,"O Coach favorece movimentos familiares, usa a avaliação de esforço e exclui da nova proposta exercícios com dor na última avaliação recente. Não altera cargas automaticamente. Recuperação baixa reduz o estímulo e a complexidade.",12,mutedColor)
        val low=check(safety,"Preferir exercícios sem saltos / baixo impacto",old.optBoolean("lowImpact",true))
        val noFloor=check(safety,"Evitar exercícios no chão",old.optBoolean("avoidFloor",false))
        ui.line(safety,"Se há lesão, dor importante, sintomas agudos, gestação/pós-parto ou restrição clínica sem orientação, este planejador geral não deve prescrever sua rotina. Procure avaliação individual.",13,mutedColor)
        val ready=check(safety,"Sou adulto(a) apto(a) para atividade física geral, sem restrição não avaliada.")
        var start=old.optString("start").localDate()?.takeIf{it>=LocalDate.now()}?:LocalDate.now()
        lateinit var startButton:android.widget.Button
        startButton=ui.button(routine,"Início · ${start.br()}"){ui.pickDate(start){if(it>=LocalDate.now()){start=it;startButton.text="Início · ${start.br()}"}else ui.message("Escolha hoje ou uma data futura")}}
        ui.button(page,"Gerar proposta personalizada",primary=true){
            val years=age.text.toString().trim().toIntOrNull()
            if(years==null||years !in 18..120){age.error="Informe idade adulta entre 18 e 120";return@button}
            if(!ready.isChecked){ui.message("Confirme sua aptidão antes de gerar.");return@button}
            val h=height.text.toString().decimal()
            val w=weight.text.toString().decimal()
            if(height.text.isNotBlank()&&(h==null||h !in 100.0..250.0)){height.error="Confira a altura em cm";return@button}
            if(weight.text.isNotBlank()&&(w==null||w<=0||w>500)){weight.error="Confira o peso em kg";return@button}
            val days=selectedDays.indices.filter{selectedDays[it].isChecked}
            if(days.size !in 2..6){ui.message("Escolha entre 2 e 6 dias, reservando recuperação.");return@button}
            val mapping=days.associateWith{locations[dayLocations[it].selectedItemPosition]}
            val customMinutes=days.associateWith{i->durations.getOrNull(dayMinutes[i].selectedItemPosition-1)}
            val scheduled=mapping.map{(i,location)->CoachDay((i-(start.dayOfWeek.value-1)+7)%7,location,customMinutes[i])}
            val g=gear.mapValues{it.value.toSet()}
            val adaptation=CoachAdaptation.from(ui.store.sessions(),LocalDate.now(),recovery.selectedItemPosition,adaptiveHistory.isChecked)
            val p=CoachProfile(years,goal.selectedItemPosition,level.selectedItemPosition,priority.selectedItemPosition,durations[mins.selectedItemPosition],low.isChecked,noFloor.isChecked,scheduled,g,planName.text.toString().trim(),if(useBio.isChecked)bio else CoachBio(),adaptation,regional?.isChecked==true&&useBio.isChecked)
            val profile=JSONObject().put("age",years).put("goal",p.goal).put("level",p.level).put("priority",p.priority).put("minutes",p.minutes)
                .put("days",days.size).put("weeks",if(weeks.selectedItemPosition==0)1 else 4).put("planName",p.name.take(40)).put("lowImpact",p.lowImpact)
                .put("avoidFloor",p.avoidFloor).put("useBio",useBio.isChecked).put("regionalFromBio",p.regionalFromBio).put("adaptiveHistory",adaptiveHistory.isChecked).put("dayLocations",JSONObject(mapping.mapKeys{it.key.toString()}))
                .put("gearByLocation",JSONObject(g.mapValues{JSONArray(it.value.toList())})).put("dayMinutes",JSONObject(customMinutes.filterValues{it!=null}.mapKeys{it.key.toString()}))
            if(h!=null)profile.put("height",h);if(w!=null)profile.put("weight",w)
            if(p.bio.latestDate.isNotBlank())profile.put("bioDate",p.bio.latestDate)
            profile.put("start",start.toString());draftProfile=profile
            preview(start,p,profile,CoachEngine.generate(p))
        }
    }

    private fun preview(start:LocalDate,p:CoachProfile,profile:JSONObject,result:CoachResult,connected:Boolean=false){
        val page=ui.screen("planner","Seu plano",::show)
        val blockWeeks=profile.optInt("weeks",1)
        val summary=ui.card(page,highlighted=true)
        ui.line(summary,if(connected)"COACH HÍBRIDO · SUGESTÃO VALIDADA" else "COACH ADAPTATIVO · OFFLINE",12,accentColor,bold=true)
        ui.line(summary,"${goals[p.goal]} · ${p.days.size} dias/semana",21,accentColor,bold=true)
        ui.line(summary,"${start.br()} a ${start.plusDays(blockWeeks*7L-1).br()} · tempos por ficha",14)
        val bioDecision=CoachBodyComposition.evaluate(p)
        ui.line(summary,"Foco: ${bioDecision.regional?.label?.let{"$it · preferência do laudo"}?:priorities[p.priority]} · ${p.age} anos",13,mutedColor)
        ui.line(summary,if(bioDecision.active)"Composição corporal aplicada ao planejamento" else "Planejamento pelo perfil e disponibilidade",12,accentColor)
        val anthropometry=listOfNotNull(profile.number("height")?.let{"Altura: ${fmt(it)} cm"},profile.number("weight")?.let{"Peso: ${fmt(it)} kg"})
        if(anthropometry.isNotEmpty())ui.line(summary,anthropometry.joinToString(" · ")+" · dados de acompanhamento, não cálculo de carga",12,mutedColor)
        val eligible=p.days.flatMap{CoachEngine.available(p,it.location)}.distinctBy{it.exercise.name}.size
        ui.line(summary,"$eligible opções compatíveis nos locais selecionados",14,successColor,bold=true)
        if(p.bio.latestDate.isNotBlank())bioDetails(summary,p.bio)
        ui.line(summary,"Comece com carga confortável, técnica controlada e 2–3 repetições em reserva. A estimativa inclui 4 min de preparação; ajuste o aquecimento e o tempo real conforme necessário.",12,mutedColor)
        val edited=result.days.toMutableList()
        val rationale=ui.card(page)
        ui.section(rationale,"Critérios da proposta inicial")
        ui.line(rationale,"Distribuição por grupos, objetivo, experiência, tempo, locais, equipamentos e composição corporal (quando disponível e confirmada). A ficha é uma sugestão geral, não uma prescrição clínica. A IA conectada só escolhe alternativas validadas localmente.",13)
        result.notes.forEach{ui.line(rationale,"• $it",13,mutedColor)}
        val coverage=ui.line(rationale,"",14,accentColor,bold=true)
        val roadmapPanel=ui.card(page)
        fun refreshCoverage(){
            val groups=edited.flatMap{it.items}.mapNotNull{item->CoachEngine.catalog.firstOrNull{it.exercise.name==item.name}?.group}.distinct()
            coverage.text="Grupos/padrões selecionados: "+groups.joinToString(" · ")
            roadmapPanel.removeAllViews();CoachRoadmap.show(ui,roadmapPanel,CoachRoadmap.build(p,edited,start,result.notes,connected))
        }
        val remote=ui.card(page)
        ui.section(remote,"IA conectada (opcional)")
        ui.line(remote,"Refine a seleção de exercícios com um serviço generativo. Ele recebe apenas os IDs das opções compatíveis, objetivo, experiência, recuperação e um indicador de familiaridade. Não envia peso, bioimpedância, idade exata, datas ou registros brutos. Séries, duração, grupos e limites continuam locais.",12,mutedColor)
        lateinit var aiButton:android.widget.Button
        aiButton=ui.button(remote,"Solicitar sugestão da IA"){
            val snapshot=edited.toList()
            val request=runCatching{CoachAiPlan.make(p,snapshot)}.getOrNull()
            if(request==null||request.slots.isEmpty()||request.slots.none{it.options.size>1}){
                ui.message("Nenhuma alternativa adicional compatível nesta proposta.");return@button
            }
            val body=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL;setPadding(ui.dp(16),ui.dp(8),ui.dp(16),ui.dp(8))}
            ui.line(body,"Configure o endereço HTTPS do gateway STRONGHI. O serviço deve estar publicado e possuir uma chave de API no servidor.",14)
            val endpoint=ui.field(body,"https://seu-servidor/v1/coach/refine",coachEndpoint.ifBlank{ui.store.objectPref("coachSettings").optString("endpoint")},numeric=false)
            val token=ui.field(body,"Token de acesso ao gateway",numeric=false).apply{
                inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            ui.line(body,"A solicitação pode ter custo de API. O token não é salvo no aparelho. Não insira a chave da OpenAI aqui.",12,mutedColor)
            val consent=check(body,"Autorizo o envio dos dados mínimos descritos para esta solicitação.")
            val dialog=AlertDialog.Builder(ui).setTitle("Coach híbrido").setView(android.widget.ScrollView(ui).apply{addView(body)})
                .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar e consultar",null).create()
            dialog.setOnShowListener{
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                    val url=endpoint.text.toString().trim()
                    val secret=token.text.toString().trim()
                    if(!CoachAiClient.validEndpoint(url)){endpoint.error="Use HTTPS e o caminho /v1/coach/refine";return@setOnClickListener}
                    if(secret.length !in 16..512||secret.any{it.isWhitespace()}){token.error="Informe o token do gateway";return@setOnClickListener}
                    if(!consent.isChecked){ui.message("O envio precisa de autorização.");return@setOnClickListener}
                    coachEndpoint=url;token.text.clear();dialog.dismiss()
                    aiButton.isEnabled=false;aiButton.text="Consultando IA…"
                    Thread{
                        val refined=runCatching{CoachAiPlan.apply(p,snapshot,request,CoachAiClient.refine(url,secret,request))}.getOrNull()
                        ui.runOnUiThread{
                            if(ui.isFinishing||ui.isDestroyed||!aiButton.isAttachedToWindow)return@runOnUiThread
                            aiButton.isEnabled=true;aiButton.text="Solicitar sugestão da IA"
                            if(refined==null){ui.message("Serviço indisponível ou resposta incompatível. Plano offline preservado.");return@runOnUiThread}
                            if(edited.toList()!=snapshot){ui.message("A ficha foi alterada durante a consulta. Solicite outra sugestão.");return@runOnUiThread}
                            val changes=snapshot.zip(refined).flatMap{(old,new)->old.items.zip(new.items).filter{(a,b)->a.name!=b.name}.map{(a,b)->"${a.name} → ${b.name}"}}
                            if(changes.isEmpty()){ui.message("A IA manteve a combinação atual.");return@runOnUiThread}
                            AlertDialog.Builder(ui).setTitle("Revisar sugestão · ${changes.size} alterações")
                                .setMessage(changes.joinToString("\n"))
                                .setNegativeButton("Manter plano",null).setPositiveButton("Usar na proposta"){_,_->
                                    preview(start,p,profile,result.copy(days=refined,notes=result.notes+"Alternativas sugeridas pela IA conectada, verificadas localmente. Revise a ficha antes de aplicar."),true)
                                }.show()
                        }
                    }.start()
                }
            }
            dialog.show()
        }
        for(dayIndex in edited.indices){
            val day=edited[dayIndex]
            val panel=ui.card(page)
            ui.line(panel,"${start.plusDays(day.offset.toLong()).br()} · ${day.location}",14,accentColor,bold=true)
            ui.line(panel,day.title,18,bold=true)
            val time=SheetProgress(ui,panel)
            val list=LinearLayout(ui).apply{orientation=LinearLayout.VERTICAL;panel.addView(this)}
            val dayProfile=CoachEngine.profileForDay(p,day.offset)
            val limit=CoachEngine.sessionLimit(dayProfile)
            val candidates=CoachEngine.available(dayProfile,day.location)
            fun redraw(){
                list.removeAllViews()
                val current=edited[dayIndex]
                time.update(SheetBudget(current.estimatedMinutes,limit),current.items.size)
                fun update(items:List<PersonalItem>){edited[dayIndex]=current.copy(items=items,estimatedMinutes=4+items.sumOf{it.estimatedMinutes});redraw();refreshCoverage()}
                for((index,item) in current.items.withIndex()){
                    ui.line(list,item.name,15,bold=true);ui.line(list,item.prescription,12,mutedColor)
                    ui.line(list,item.reason,11,successColor)
                    val guide=ExerciseGuides[Exercise(item.name)]
                    if(!ExerciseVisuals.has(ui,guide))ui.line(list,"Guia textual · poses em revisão",11,mutedColor)
                    val actions=ui.row(list)
                    ui.button(actions,"Trocar",weighted=true,compact=true){
                        val group=candidates.firstOrNull{it.exercise.name==item.name}?.group
                        val options=candidates.filter{it.group==group&&current.items.none{s->s.name==it.exercise.name}}
                            .map{CoachEngine.item(it,dayProfile,if(it.exercise.cardio)item.estimatedMinutes else dayProfile.minutes)}
                            .filter{current.estimatedMinutes-item.estimatedMinutes+it.estimatedMinutes<=limit}
                        if(options.isEmpty())ui.message("Sem alternativa compatível para este grupo.")
                        else AlertDialog.Builder(ui).setTitle("Alternativas do mesmo grupo").setItems(options.map{it.name}.toTypedArray()){_,i->update(current.items.toMutableList().apply{set(index,options[i])})}.show()
                    }
                    ui.button(actions,"Retirar",weighted=true,compact=true){
                        if(current.items.size<=1)ui.message("Mantenha ao menos um exercício.") else update(current.items.filterIndexed{i,_->i!=index})
                    }
                }
                ui.button(list,"+ Acrescentar exercício"){
                    val remaining=limit-current.estimatedMinutes
                    val choices=candidates.filter{c->current.items.none{it.name==c.exercise.name}}.map{CoachEngine.item(it,dayProfile,if(it.exercise.cardio)remaining.coerceIn(1,15) else dayProfile.minutes)}
                        .filter{it.estimatedMinutes<=remaining}
                    if(choices.isEmpty())ui.message("Nenhuma alternativa cabe no tempo disponível.")
                    else AlertDialog.Builder(ui).setTitle("Exercícios disponíveis neste local").setItems(choices.map{it.name}.toTypedArray()){_,index->update(current.items+choices[index])}.show()
                }
            }
            redraw()
        }
        refreshCoverage()
        ui.line(page,"Ao aplicar, o bloco será repetido nos dias selecionados por $blockWeeks semana(s). Dias com registros ou rascunhos serão preservados. Após o bloco, revise o Coach; a agenda original continua fora do período.",13,mutedColor)
        ui.button(page,"Aplicar plano à agenda",primary=true){
            if(edited.any{it.items.isEmpty()}){ui.message("Há dias sem exercícios compatíveis. Ajuste as preferências.");return@button}
            AlertDialog.Builder(ui).setTitle("Aplicar $blockWeeks semana(s)?")
                .setMessage("Os dias livres do bloco serão reprogramados, preservando treinos salvos, rascunhos e fichas A/B/C.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Aplicar"){_,_->
                    profile.put("roadmap",CoachRoadmap.build(p,edited,start,result.notes,connected))
                    val count=ui.store.savePersonalWeeks(start,edited,profile,blockWeeks)
                    if(count==null)ui.message("Falha ao salvar") else if(count==0)ui.message("Nenhum dia livre para atualizar.") else {draftProfile=null;ui.message("$count dias atualizados");ui.openConfirmedPlan()}
                }.show()
        }
        ui.button(page,"Alterar preferências",action=::show)
    }
}



