package br.com.atlasfit

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONObject

internal data class ReviewWindow(val anchor:LocalDate,val start:LocalDate,val end:LocalDate,val target:LocalDate,val number:Int,val extension:Boolean,val cycleId:String=anchor.toString()){
    val id get()="$cycleId:${start}"
    val targetEnd get()=target.plusDays(6)
    companion object {
        fun from(profile:JSONObject,today:LocalDate):ReviewWindow? {
            val anchor=profile.optString("start").localDate()?:return null
            val applied=profile.optJSONArray("appliedDates")?:return null
            val dates=(0 until applied.length()).mapNotNull{applied.optString(it).localDate()}.filter{it>=anchor}
            fun index(d:LocalDate)=ChronoUnit.DAYS.between(anchor,d)/7L
            val lastClosed=dates.map(::index).distinct().filter{anchor.plusWeeks(it).plusDays(6)<today}.maxOrNull()?:return null
            val targetIndex=maxOf(lastClosed+1,index(today.plusDays(1)))
            val prepared=maxOf((profile.optInt("weeks",1).coerceIn(1,4)-1).toLong(),dates.maxOfOrNull(::index)?:0L)
            val start=anchor.plusWeeks(lastClosed)
            return ReviewWindow(anchor,start,start.plusDays(6),anchor.plusWeeks(targetIndex),(lastClosed+1).toInt(),targetIndex>prepared,profile.optString("coachCycleId").ifBlank{anchor.toString()})
        }
    }
}

internal data class DatedRoutine(val date:LocalDate,val sheet:RoutineSheet)
internal data class ReviewSlot(val date:LocalDate,val sheet:RoutineSheet,val rawPlan:String?,val override:String?)
internal data class ReviewContext(val window:ReviewWindow,val today:LocalDate,val profile:JSONObject,
    val past:List<DatedRoutine>,val future:List<ReviewSlot>,val extensionRest:List<LocalDate>,val skipped:Int,
    val sessions:List<Session>,val bio:CoachBio)
internal data class WeekEvidence(val planned:Int,val registered:Int,val allExercises:Int,val exercisesDone:Int,val exercisesPlanned:Int,
    val effortLight:Int,val effortModerate:Int,val effortHard:Int,val effortPain:Int,val minutes:Long?)
internal enum class ReviewPhase(val label:String){
    MAINTAIN("Consolidação · manter"),RECOVERY("Recuperação · reduzir estímulo"),
    PROGRESS("Progressão gradual"),CAUTION("Revisão preventiva")
}
internal data class ReviewChange(val slot:ReviewSlot,val after:RoutineSheet?,val reasons:List<String>)
internal data class ReviewProposal(val context:ReviewContext,val evidence:WeekEvidence,val phase:ReviewPhase,val recovery:Int,
    val notes:List<String>,val changes:List<ReviewChange>){
    val adjusted get()=changes.count{it.after!=it.slot.sheet}
    fun json()=JSONObject().put("week",context.window.number).put("start",context.window.start.toString())
        .put("end",context.window.end.toString()).put("target",context.window.target.toString()).put("acceptedAt",context.today.toString())
        .put("phase",phase.name).put("recovery",recovery).put("planned",evidence.planned).put("registered",evidence.registered)
        .put("allExercises",evidence.allExercises).put("notes",JSONArray(notes)).put("extension",context.window.extension)
        .put("changes",JSONArray(changes.map{change->JSONObject().put("date",change.slot.date.toString())
            .put("before",change.slot.sheet.json()).put("after",change.after?.json()?:JSONObject.NULL).put("reasons",JSONArray(change.reasons))}))
}

/** Heuristics for cautious, user-approved review; no diagnosis or automatic load recommendation. */
internal object CoachPeriodization {
    private val strength=Regex("^(\\d+) séries? de (\\d+)[–-](\\d+)(?: repetições)?")
    private val weeklyGoal=Regex(" · Meta semanal: \\d+ repetições por série")
    private fun logged(log:ExerciseLog)=(log.sets?:0)>0||log.rounds.isNotEmpty()||(log.minutes?:0)>0

    fun evidence(context:ReviewContext):WeekEvidence {
        val week=context.past.filter{it.date in context.window.start..context.window.end}
        var registered=0;var full=0;var done=0;var total=0
        var light=0;var moderate=0;var hard=0;var pain=0
        val durations=mutableListOf<Long>()
        for(day in week){
            val names=day.sheet.items.map{it.name}.toSet()
            total+=names.size
            val sessions=context.sessions.filter{it.date==day.date&&it.workout==Workout.PERSONAL}
            val logs=sessions.flatMap{it.logs}.filter{it.name in names&&logged(it)}.distinctBy{it.name}
            if(logs.isNotEmpty()){
                registered++
                done+=logs.size
                if(logs.size==names.size)full++
                sessions.mapNotNull{it.durationSeconds?.takeIf{n->n>0}}.maxOrNull()?.let{durations.add(it)}
            }
            for(log in logs) when(log.effort){
                ExerciseEffort.LIGHT->light++;ExerciseEffort.MODERATE->moderate++
                ExerciseEffort.HARD->hard++;ExerciseEffort.PAIN->pain++;null->Unit
            }
        }
        return WeekEvidence(week.size,registered,full,done,total,light,moderate,hard,pain,durations.takeIf{it.isNotEmpty()}?.sum()?.div(60))
    }

    private fun reduce(item:PersonalItem):PersonalItem? {
        val base=weeklyGoal.replace(item.prescription,"")
        val match=strength.find(base)
        if(match!=null){
            val count=match.groupValues[1].toIntOrNull()?:return null
            if(count in 2..9){
                val text=base.replaceFirst(Regex("^$count séries? de"),"${count-1} ${if(count==2)"série" else "séries"} de")
                // Keep estimate conservative; allow only reduction, never assume unused time should be filled.
                return item.copy(prescription=text.removeSuffix(" · recuperação · sem falha")+" · recuperação · sem falha")
            }
        }
        val choice=CoachEngine.catalog.firstOrNull{it.exercise.name==item.name}
        if(choice?.exercise?.cardio==true&&item.estimatedMinutes>=10){
            val m=item.estimatedMinutes-5
            return item.copy(prescription="$m min · ritmo tolerável, interrompa se houver mal-estar",estimatedMinutes=m)
        }
        return if(base!=item.prescription)item.copy(prescription=base) else null
    }

    /** Require identical measured rounds in two different dates, plus a matching planned environment. */
    private fun progress(item:PersonalItem,target:RoutineSheet,context:ReviewContext):PersonalItem? {
        val match=strength.find(item.prescription)?:return null
        val sets=match.groupValues[1].toIntOrNull()?:return null
        val lo=match.groupValues[2].toIntOrNull()?:return null
        val hi=match.groupValues[3].toIntOrNull()?:return null
        if(sets !in 1..5||lo !in 1..30||hi !in lo..30)return null
        val choice=CoachEngine.catalog.firstOrNull{it.exercise.name==item.name}?:return null
        if(choice.exercise.timed||!target.equipment.containsAll(choice.gear))return null
        val past=context.past.filter{it.sheet.location==target.location&&it.sheet.equipment==target.equipment&&it.sheet.items.any{p->p.name==item.name}}
            .map{it.date}.toSet()
        val sessions=context.sessions.filter{it.date in past&&it.workout==Workout.PERSONAL&&it.date in context.window.end.minusDays(27)..context.window.end}
        val history=ExercisePerformance.history(sessions,item.name,context.window.end)
        val a=history.getOrNull(0)?:return null
        val b=history.getOrNull(1)?:return null
        if(a.session.date<context.window.start||a.session.date==b.session.date||ExercisePerformance.signal(history)!=PerformanceSignal.DISCUSS)return null
        if(a.log.rounds.size!=sets||b.log.rounds.size!=sets)return null
        val reps=a.log.rounds.map{it.reps}.distinct().singleOrNull()?:return null
        val load=a.log.rounds.map{it.load}.distinct().singleOrNull()?:return null
        if(!load.isFinite()||load<0||reps !in lo until hi)return null
        val next=reps+1
        val before=weeklyGoal.find(item.prescription)?.value?.let{Regex("\\d+").find(it)?.value?.toIntOrNull()}
        if(before!=null&&next<=before)return null
        return item.copy(prescription=weeklyGoal.replace(item.prescription,"")+" · Meta semanal: $next repetições por série")
    }

    fun propose(context:ReviewContext,recovery:Int,techniqueConfirmed:Boolean):ReviewProposal {
        require(recovery in 0..2)
        val evidence=evidence(context)
        val recent=CoachAdaptation.from(context.sessions,context.today,recovery,true)
        val pain=recent.performance.filterValues{it==PerformanceSignal.REVIEW}.keys
        val hard=recent.performance.filterValues{it==PerformanceSignal.HOLD}.keys
        val notes=mutableListOf<String>()
        val fresh=ChronoUnit.DAYS.between(context.window.end,context.today)<=7
        val allowProgress=fresh&&recovery==0&&techniqueConfirmed&&evidence.planned>=2&&
            evidence.allExercises*100>=evidence.planned*80&&evidence.effortHard==0&&evidence.effortPain==0&&pain.isEmpty()&&hard.isEmpty()
        val reduceAll=recovery==2
        val recentPain=pain.isNotEmpty()||evidence.effortPain>0
        val caution=recentPain
        var progressed=false;var reduced=false
        if(!fresh)notes.add("Semana revisada há mais de 7 dias: não é evidência recente para elevar o estímulo.")
        if(evidence.planned==0||evidence.registered==0)notes.add("Registros insuficientes: não aumentar o estímulo. Ausência de registro não significa ausência de treino.")
        if(evidence.allExercises<evidence.planned)notes.add("Fichas parciais: priorize consistência e ajuste disponibilidade. Registro de exercício não comprova execução de todas as séries previstas.")
        if(recovery==2)notes.add("Recuperação baixa informada: proposta de menos séries ou minutos, sem aumento de carga. Descanse se necessário.")
        if(hard.isNotEmpty())notes.add("Esforço alto recente: revisar ${hard.joinToString()}; sem progressão nesta revisão.")
        if(caution)notes.add("Dor informada no histórico: interrompa movimentos dolorosos e procure avaliação. O Coach só retira movimentos sinalizados, não prescreve substituições terapêuticas.")
        if(context.profile.optBoolean("useBio",false)&&context.bio.compositionAvailable()){
            if(context.bio.recent){
                val b=context.bio
                val metrics=listOfNotNull(b.deltaFat?.let{"gordura ${it.br()} p.p."},
                    b.deltaLean?.takeUnless{b.leanDerived}?.let{"massa livre de gordura ${it.br()} kg"},b.deltaMuscle?.let{"músculo esquelético ${it.br()} kg"})
                notes.add("Bioimpedância de ${b.latestDate.localDate()?.br()}: "+if(metrics.isEmpty())"sem comparação válida da mesma origem." else metrics.joinToString(" · ")+" na comparação da mesma origem.")
                notes.add("Composição corporal é contexto para revisar objetivos, não sinal isolado para elevar intensidade; confirme medições em condições semelhantes.")
            }else notes.add("Bioimpedância antiga: apenas referência histórica.")
        }
        val changes=context.future.sortedBy{it.date}.map{slot->
            val reasons=mutableListOf<String>()
            val items=slot.sheet.items.mapNotNull{item->
                if(item.name in pain){
                    reasons.add("${item.name}: retirado por dor registrada.")
                    null
                }else if(reduceAll||item.name in hard){
                    val next=reduce(item)
                    if(next!=null&&next!=item){
                        reduced=true
                        reasons.add("${item.name}: estímulo reduzido; confira recuperação.")
                        next
                    }else{
                        reasons.add("${item.name}: sem redução estruturada disponível; reveja manualmente ou descanse.")
                        item
                    }
                }else if(allowProgress&&!progressed){
                    val next=progress(item,slot.sheet,context)
                    if(next!=null){
                        progressed=true
                        reasons.add("${item.name}: uma repetição adicional na meta, dentro da faixa, condicionada à técnica e à mesma carga confortável.")
                        next
                    }else item
                }else item
            }
            val next=if(items.isEmpty())null else slot.sheet.copy(items=items)
            if(next==null)reasons.add("Sem exercícios remanescentes: sugerir descanso no dia.")
            ReviewChange(slot,next,reasons)
        }
        if(progressed)notes.add("Progressão limitada a um único exercício nesta semana, com dois registros comparáveis e esforço leve. A carga não é modificada.")
        else if(allowProgress)notes.add("Não há dois registros de séries equivalentes, no mesmo ambiente e dentro da faixa, que justifiquem uma nova meta de repetições.")
        if(!progressed&&!reduced&&!caution)notes.add("Manter a estrutura atual, sem aumentar carga ou volume por calendário.")
        if(context.skipped>0)notes.add("${context.skipped} dia(s) indisponível(is) ou protegidos serão preservados.")
        val phase=when{caution->ReviewPhase.CAUTION;reduceAll||hard.isNotEmpty()||reduced->ReviewPhase.RECOVERY;progressed->ReviewPhase.PROGRESS;else->ReviewPhase.MAINTAIN}
        return ReviewProposal(context,evidence,phase,recovery,notes.distinct(),changes)
    }
}
