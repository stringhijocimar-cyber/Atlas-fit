package br.com.atlasfit

import java.time.LocalDate
import org.json.JSONObject
import kotlin.math.roundToInt

internal data class CoachDay(val offset:Int,val location:String,val minutes:Int?=null)
internal data class CoachProfile(val age:Int,val goal:Int,val level:Int,val priority:Int,val minutes:Int,val lowImpact:Boolean,val avoidFloor:Boolean,
    val days:List<CoachDay>,val equipment:Map<String,Set<String>>,val name:String="",val bio:CoachBio=CoachBio(),val adaptation:CoachAdaptation=CoachAdaptation(),
    val regionalFromBio:Boolean=false)
internal data class CoachBio(val latestDate:String="",val source:String="",val weight:Double?=null,val fat:Double?=null,val lean:Double?=null,
    val leanDerived:Boolean=false,val muscle:Double?=null,val waist:Double?=null,val visceral:Double?=null,val water:Double?=null,
    val deltaWeight:Double?=null,val deltaFat:Double?=null,val deltaLean:Double?=null,val comparedDate:String="",val deltaMuscle:Double?=null,
    val ageYears:Double?=null,val heightCm:Double?=null,val waterKg:Double?=null,
    val totalMuscleKg:Double?=null,val fatKg:Double?=null,
    val segmentRefs:Map<String,Double> = emptyMap(),val recent:Boolean=true,val newerWeightDate:String="",val newerWeightKg:Double?=null) {
    fun compositionAvailable() = latestDate.isNotBlank() && (fat!=null || fatKg!=null || (lean!=null&&!leanDerived) || muscle!=null || totalMuscleKg!=null || segmentRefs.isNotEmpty())
    companion object {
        private fun valid(row:JSONObject,key:String,max:Double=500.0)=row.number(key)?.takeIf{it.isFinite()&&it>0&&it<=max}
        private fun vendorSource(row:JSONObject):String {
            val value=row.optString("source").trim()
            return if(value.equals("Unique Health",true)||value.startsWith("Unique Health · ",true))"Unique Health" else value
        }
        private fun lean(row:JSONObject):Pair<Double?,Boolean>{
            val w=valid(row,"weight");val recorded=valid(row,"leanKg")?.takeIf{w==null||it<=w}
            if(recorded!=null)return recorded to false
            if(vendorSource(row)=="Unique Health")return null to false
            val fat=valid(row,"fat",100.0)?.takeIf{it<100}
            return if(w!=null&&fat!=null)(w*(1-fat/100)) to true else null to false
        }
        private val segmentKeys=listOf("armLeftMuscleRefPct","armRightMuscleRefPct","trunkMuscleRefPct","legLeftMuscleRefPct","legRightMuscleRefPct")
        private fun measuredMuscle(row:JSONObject)=valid(row,"muscle")?.takeIf{row.optString("muscleUnit","%")=="kg"}
        private fun composition(row:JSONObject)=valid(row,"fat",100.0)!=null || valid(row,"fatKg")!=null ||
            valid(row,"leanKg")!=null || valid(row,"skeletalKg")!=null || measuredMuscle(row)!=null || segmentKeys.any{valid(row,it,300.0)!=null}
        fun from(rows:List<JSONObject>,today:LocalDate):CoachBio {
            val ordered=rows.filter{it.optString("date").localDate()?.let{d->d<=today}==true}.sortedWith(compareBy<JSONObject>{it.optString("date")}.thenBy{it.optString("source")})
            val lastRelevant=ordered.lastOrNull{row->composition(row)||listOf("weight","waist","water","visceralLevel").any{valid(row,it)!=null}}?:return CoachBio()
            // A newer weight-only entry must not hide or falsely update the last composition assessment.
            val last=ordered.lastOrNull(::composition)?:lastRelevant
            val latestWeight=ordered.lastOrNull{valid(it,"weight")!=null}
            val source=last.optString("source").trim()
            val vendor=vendorSource(last)
            val comparable=ordered.filter{it.optString("date")<last.optString("date")&&vendor.isNotBlank()&&vendorSource(it).equals(vendor,true)}
            val comparableKeys=listOf("fat","leanKg","skeletalKg")
            val prior=comparable.lastOrNull{row->comparableKeys.any{key->valid(row,key,if(key=="fat")100.0 else 500.0)!=null&&valid(last,key,if(key=="fat")100.0 else 500.0)!=null}}
                ?:comparable.lastOrNull()
            fun delta(key:String,max:Double=500.0):Double? {
                val a=valid(last,key,max);val b=prior?.let{valid(it,key,max)}
                return if(a!=null&&b!=null)a-b else null
            }
            val (l,derived)=lean(last)
            val old=prior?.let(::lean)
            val dl=if(l!=null&&old?.first!=null&&old.second==derived)l-old.first!! else null
            return CoachBio(last.optString("date"),source,valid(last,"weight"),valid(last,"fat",100.0),l,derived,
                valid(last,"skeletalKg"),valid(last,"waist"),valid(last,"visceralLevel"),valid(last,"water",100.0)?.takeIf{last.optString("waterUnit","%")=="%"},
                delta("weight"),delta("fat",100.0),dl,prior?.optString("date").orEmpty(),delta("skeletalKg"),
                valid(last,"ageYears",120.0)?.takeIf{it>=18},valid(last,"heightCm",250.0),valid(last,"waterKg",200.0),
                measuredMuscle(last),valid(last,"fatKg"),segmentKeys.mapNotNull{key->valid(last,key,300.0)?.let{key to it}}.toMap(),
                last.optString("date").localDate()?.let{!it.isBefore(today.minusDays(90))}==true,
                latestWeight?.optString("date")?.takeIf{it>last.optString("date")}.orEmpty(),
                latestWeight?.let{row->valid(row,"weight")?.takeIf{row.optString("date")>last.optString("date")}})
        }
    }
}
/**
 * Composition is a planning context, never a test of strength, readiness, diagnosis or load.
 * A conservative 90-day freshness window and a 15-point regional contrast are UI heuristics,
 * not clinical thresholds. Regional preference requires confirmation and only breaks coverage ties.
 */
internal object CoachBodyComposition {
    data class Regional(val label:String,val groups:Set<String>,val proportions:Map<String,Double>)
    data class Decision(val active:Boolean,val protectStrength:Boolean,val regional:Regional?,val reasons:List<String>)
    fun regional(bio:CoachBio):Regional? {
        if(!bio.recent||!bio.compositionAvailable())return null
        val v=bio.segmentRefs
        val leftArm=v["armLeftMuscleRefPct"]?:return null
        val rightArm=v["armRightMuscleRefPct"]?:return null
        val trunk=v["trunkMuscleRefPct"]?:return null
        val leftLeg=v["legLeftMuscleRefPct"]?:return null
        val rightLeg=v["legRightMuscleRefPct"]?:return null
        if(listOf(leftArm,rightArm,trunk,leftLeg,rightLeg).any{!it.isFinite()||it<=0||it>300})return null
        val regions=linkedMapOf("Braços" to (leftArm+rightArm)/2,"Tronco" to trunk,"Pernas" to (leftLeg+rightLeg)/2)
        val sorted=regions.entries.sortedBy{it.value}
        val first=sorted.first()
        // Avoid overinterpreting small differences or a relative ordering of values all near/above device reference.
        if(first.value>=100.0||sorted[1].value-first.value<15.0)return null
        val groups=when(first.key){"Braços"->setOf("Braços");"Pernas"->setOf("Pernas","Posteriores");else->setOf("Peito","Costas","Core")}
        return Regional(first.key,groups,regions)
    }
    fun evaluate(p:CoachProfile):Decision {
        val b=p.bio
        if(!b.compositionAvailable())return Decision(false,false,null,
            listOf(if(b.latestDate.isBlank())"Sem bioimpedância utilizada: o plano segue seus objetivos e capacidades informadas." else "A avaliação não contém medidas de composição utilizáveis; nenhum campo ausente foi presumido."))
        if(!b.recent)return Decision(false,false,null,listOf("Avaliação de composição com mais de 90 dias: apenas referência histórica. Atualize o laudo para adaptar a distribuição."))
        val decline=(!b.leanDerived&&b.deltaLean?.let{it<0}==true)||b.deltaMuscle?.let{it<0}==true
        // In recomposition, emphasize whole-body strength before optional cardio;
        // with an estimated decline, avoid dedicating an available resistance day solely to cardio.
        val protect=p.goal==0||decline
        val reasons=mutableListOf("Bioimpedância recente considerada como estimativa; objetivo, aptidão, experiência, recuperação e equipamentos continuam determinantes.")
        if(protect)reasons.add("Composição da ficha: preservar exercícios de força dos grandes grupos antes do cardio complementar, sem aumentar carga, séries ou tempo por causa do laudo.")
        if(decline)reasons.add("A última comparação mostra redução estimada de massa livre de gordura ou músculo. Confirme em condições semelhantes; não é prova de perda muscular.")
        if(p.goal in 1..2&&!protect)reasons.add("Objetivo de hipertrofia/força mantido; a bioimpedância acompanha a composição, sem definir sua carga ou capacidade.")
        if(p.goal==3&&!protect)reasons.add("Condicionamento mantido conforme a aptidão informada, sem inferir capacidade aeróbica pela bioimpedância.")
        val available=regional(b)
        val chosen=available?.takeIf{p.regionalFromBio&&p.priority==0}
        if(chosen!=null)reasons.add("Ênfase de preferência confirmada: ${chosen.label}. A proporção relativa do aparelho só desempata grupos com cobertura equivalente, sem diagnóstico de fraqueza e sem treino unilateral corretivo.")
        else if(available!=null&&p.priority!=0)reasons.add("Sua prioridade muscular escolhida prevalece sobre a sugestão regional do laudo.")
        return Decision(true,protect,chosen,reasons)
    }
}
internal data class CoachChoice(val exercise:Exercise,val group:String,val gear:Set<String>,val difficulty:Int,val floor:Boolean,val impact:Boolean)
internal data class CoachResult(val days:List<PersonalDay>,val notes:List<String>,val uncovered:List<String>)
internal object CoachEngine {
    val locations=listOf("Academia","Casa","Ar livre","Calistenia em casa","Calistenia ao ar livre")
    private val supports=listOf("Apoio firme","Cadeira firme","Degrau firme")
    private val portable=listOf("Halteres","Banco","Elástico","Ancoragem segura","Barra fixa","Barra baixa fixa","Barras paralelas","Kettlebell","Corda")
    private val gym=listOf("Barra e anilhas","Rack","Banco inclinado","Banco inclinado com suporte","Banco reto com suporte","Polia","Peck deck","Supino máquina","Desenvolvimento máquina","Cadeira extensora","Leg press","Cadeira flexora","Mesa flexora","Cadeira adutora","Banco sóleo","Remada máquina","Fly inverso máquina","Rosca Scott máquina","Esteira","Bicicleta")
    fun gearFor(location:String):List<String> = when(location){
        "Academia","Casa"->(supports+portable+gym).distinct()
        "Ar livre"->supports+portable.filter{it!="Banco"}+"Bicicleta externa"
        else->supports+listOf("Barra fixa","Barra baixa fixa","Barras paralelas")
    }
    private val specific=mapOf(
        "pec_deck" to setOf("Peck deck"),"chest_press" to setOf("Supino máquina"),
        "incline" to setOf("Barra e anilhas","Banco inclinado com suporte"),"bench" to setOf("Barra e anilhas","Banco reto com suporte"),
        "shoulder_press" to setOf("Desenvolvimento máquina"),"leg_extension" to setOf("Cadeira extensora"),
        "leg_press" to setOf("Leg press"),"seated_curl" to setOf("Cadeira flexora"),"lying_curl" to setOf("Mesa flexora"),
        "adductor" to setOf("Cadeira adutora"),"calf" to setOf("Banco sóleo"),"row_machine" to setOf("Remada máquina"),
        "reverse_fly" to setOf("Fly inverso máquina"),"preacher" to setOf("Rosca Scott máquina"),"hammer" to setOf("Halteres","Banco inclinado"),
        "home_wall" to setOf("Apoio firme"),"home_calf" to setOf("Apoio firme"),"home_bandrow" to setOf("Elástico","Ancoragem segura"))
    private val advanced=setOf("squat","bench","incline","home_pullup","home_rdl","home_lunge","home_goblet","home_kbsquat","hammer")
    private val floorIds=setOf("home_pushup","home_bridge","home_plank","home_deadbug","home_y","home_w","home_floorpress")
    private val impactIds=setOf("home_jack","home_rope")
    val catalog:List<CoachChoice> by lazy {
        ExerciseGuides.exercises.mapNotNull{ex->
            val extra=ExpandedCatalog.byName(ex.name)
            if(extra!=null)CoachChoice(ex,extra.movement.group,extra.movement.needs,extra.difficulty,extra.floor,extra.movement.impact)
            else {
                val group=FlexibleCatalog.group(ex.name)?:return@mapNotNull null
                val id=ExerciseGuides[ex].id
                CoachChoice(ex,group,specific[id]?:FlexibleCatalog.required(ex.name),if(id=="home_pullup")2 else if(id in advanced||id=="home_pushup")1 else 0,id in floorIds,id in impactIds)
            }
        }
    }
    fun available(profile:CoachProfile,location:String):List<CoachChoice> {
        val equipment=profile.equipment[location].orEmpty().intersect(gearFor(location).toSet())
        return catalog.filter{c->
            val id=ExerciseGuides[c.exercise].id
            val outdoorOnly=id in setOf("home_walk","extra_outdoor_bike","extra_jog")
            profile.adaptation.performance[c.exercise.name]!=PerformanceSignal.REVIEW && equipment.containsAll(c.gear) && (!outdoorOnly || location in listOf("Ar livre","Calistenia ao ar livre")) &&
                (!profile.avoidFloor||!c.floor) && (!(profile.lowImpact||profile.age>=65||profile.level==0||profile.adaptation.lowRecovery)||!c.impact) &&
                c.difficulty<=(if(profile.adaptation.lowRecovery)0 else if(profile.age>=65)profile.level.coerceIn(0,1) else profile.level.coerceIn(0,2)) &&
                !((location.startsWith("Calistenia"))&&c.gear.any{it !in supports+listOf("Barra fixa","Barra baixa fixa","Barras paralelas")})
        }
    }
    private val essentials=listOf("Peito","Pernas","Costas","Posteriores","Core","Ombros","Braços")
    private fun conservative(p:CoachProfile)=p.level==0||p.age>=65||p.adaptation.lowRecovery
    fun profileForDay(p:CoachProfile,offset:Int)=p.copy(minutes=p.days.firstOrNull{it.offset==offset}?.minutes?:p.minutes)
    fun sessionLimit(p:CoachProfile,offset:Int)=sessionLimit(profileForDay(p,offset))
    fun sessionLimit(p:CoachProfile)=if(p.adaptation.lowRecovery)minOf(p.minutes,24) else p.minutes
    fun item(c:CoachChoice,p:CoachProfile,minutes:Int=p.minutes):PersonalItem {
        val sets=if(p.adaptation.lowRecovery)1 else if(conservative(p)||minutes<=30||p.goal==3)2 else 3
        val reps=when{p.goal==2&&p.level>0&&p.age<65&&!p.adaptation.lowRecovery->"6–10";p.goal==3->"10–15";else->"8–12"}
        val id=ExerciseGuides[c.exercise].id
        val timed=id in setOf("home_plank","extra_wall_sit","extra_side_plank")||c.group=="Equilíbrio"
        val cost=when{c.exercise.cardio->minutes.coerceAtLeast(1);c.group in listOf("Equilíbrio","Mobilidade")->3;c.exercise.timed->4;sets==1->4;sets==2->5;else->8}
        val text=when{
            c.exercise.cardio->"$cost min · ritmo conversável, ajuste à tolerância"
            c.group in listOf("Equilíbrio","Mobilidade")->"3 min · prática suave, com apoio quando necessário"
            c.exercise.timed->"$cost min no total · sustentações breves de 10–20 s com pausas"
            timed->"$sets séries de 10–20 s · respire · 60–90 s de descanso"
            else->"$sets séries de $reps repetições · ${if(p.goal==2)"90–120" else "60–90"} s de descanso · sem falha"+if(p.adaptation.lowRecovery)" · sessão leve" else ""
        }
        val reason=c.group+" · "+(if(c.gear.isEmpty())"peso corporal" else c.gear.joinToString(" + "))+" · "+ExerciseKnowledgeBase[ExerciseGuides[c.exercise].id].purpose
        return PersonalItem(c.exercise.name,text,reason,cost)
    }
    fun generate(p:CoachProfile):CoachResult {
        require(p.age in 18..120&&p.minutes in 15..60&&p.days.size in 2..6)
        require(p.days.map{it.offset}.distinct().size==p.days.size&&p.days.all{it.offset in 0..6&&it.location in locations&&(it.minutes==null||it.minutes in 15..60)})
        val focus=listOf("","Peito","Costas","Pernas","Ombros")[p.priority.coerceIn(0,4)]
        val body=CoachBodyComposition.evaluate(p)
        val counts=mutableMapOf<String,Int>();val used=mutableMapOf<String,Int>()
        val sorted=p.days.sortedBy{it.offset}
        val notes=body.reasons.toMutableList()
        val result=mutableListOf<PersonalDay>()
        var previousStrength=emptySet<String>();var previousOffset=-5
        for((index,day) in sorted.withIndex()){
            val q=profileForDay(p,day.offset)
            val pool=available(q,day.location)
            val selected=mutableListOf<PersonalItem>()
            val selectedGroups=mutableSetOf<String>()
            var remaining=sessionLimit(q)-4
            val availableTime=remaining
            val cost=if(conservative(q)||q.minutes<=30||p.goal==3)5 else 8
            val scheduledCardioDay=(p.goal==3&&sorted.size>=3&&index%2==1)||(p.goal!=3&&sorted.size>=5&&index==2)
            val canStrength=pool.any{it.group in essentials}
            val cardioDay=scheduledCardioDay&&(!body.protectStrength||!canStrength)
            val consecutive=day.offset==previousOffset+1
            fun choose(group:String):CoachChoice? {
                val choices=pool.filter{it.group==group&&selected.none{s->s.name==it.exercise.name}}
                return choices.minWithOrNull(compareBy<CoachChoice>{used[it.exercise.name]?:0}
                    .thenBy{if(p.goal in 1..2&&p.level>0&&group in essentials&&it.gear.isEmpty())1 else 0}
                    .thenBy{if(p.adaptation.considerHistory)-(p.adaptation.familiar[it.exercise.name]?:0).coerceAtMost(4) else 0}
                    .thenBy{it.difficulty}.thenBy{if(ExpandedCatalog.byName(it.exercise.name)==null)0 else 1})
            }
            fun add(c:CoachChoice,m:Int=q.minutes):Boolean {
                val entry=item(c,q,m)
                if(entry.estimatedMinutes>remaining||selected.any{it.name==entry.name})return false
                selected.add(entry);remaining-=entry.estimatedMinutes
                counts[c.group]=(counts[c.group]?:0)+1;used[c.exercise.name]=(used[c.exercise.name]?:0)+1
                selectedGroups.add(c.group);return true
            }
            if(cardioDay)choose("Cardio")?.let{add(it,remaining.coerceAtMost(if(q.minutes>=45)30 else q.minutes-4))}
            if(!cardioDay||selected.isEmpty()){
                val groups=essentials.sortedWith(compareBy<String>{if(consecutive&&it in previousStrength)1 else 0}
                    .thenBy{counts[it]?:0}.thenBy{if(it==focus)0 else 1}
                    .thenBy{if(it in body.regional?.groups.orEmpty())0 else 1}.thenBy{essentials.indexOf(it)})
                val balanceReserve=if(p.age>=65&&choose("Equilíbrio")!=null&&remaining>=8)3 else 0
                val reserveForAerobic=if(body.protectStrength&&p.goal==0&&sorted.size>=3) index%2==1 else true
                val cardioReserve=if(reserveForAerobic&&((p.goal==3&&remaining>=10)||(p.goal==0&&remaining>=18)||(body.protectStrength&&scheduledCardioDay))&&choose("Cardio")!=null)5 else 0
                for(group in groups){
                    if(remaining<cost+balanceReserve+cardioReserve || (p.adaptation.lowRecovery&&selected.size>=3))break
                    // Do not place the same strength group on adjacent scheduled days unless only a partial plan is possible.
                    if(consecutive&&group in previousStrength)continue
                    choose(group)?.let{add(it)}
                }
                if(remaining>=cost&&selected.isEmpty())groups.firstNotNullOfOrNull{choose(it)}?.let{add(it)}
                if(p.age>=65)choose("Equilíbrio")?.let{add(it)}
                if((p.goal in listOf(0,3)||body.protectStrength&&scheduledCardioDay)&&remaining>=5)choose("Cardio")?.let{add(it,minOf(remaining,15))}
            }
            if(cardioDay&&p.age>=65)choose("Equilíbrio")?.let{add(it)}
            if(remaining>=3&&selectedGroups.none{it=="Equilíbrio"}&&p.age>=65)choose("Equilíbrio")?.let{add(it)}
            if(remaining>=3&&p.age>=65)choose("Mobilidade")?.let{add(it)}
            if(selected.isEmpty())choose("Cardio")?.let{add(it,minOf(remaining,15))}
            if(selected.isEmpty())notes.add("${day.location}, dia ${day.offset+1}: nenhuma opção compatível. Revise equipamento, restrições ou dias.")
            val strength=selectedGroups.filter{it in essentials}.toSet()
            previousStrength=strength;previousOffset=day.offset
            val label=when{strength.isEmpty()&&"Cardio" in selectedGroups->"Cardio e controle";strength.all{it in listOf("Pernas","Posteriores","Core")}&&strength.isNotEmpty()->"Pernas e estabilidade";strength.all{it in listOf("Peito","Costas","Ombros","Braços","Core")}&&strength.isNotEmpty()->"Tronco e estabilidade";else->"Corpo inteiro"}
            result.add(PersonalDay(day.offset,"${p.name.take(30).ifBlank{day.location}} · $label",selected,day.location,4+availableTime-remaining,sessionLimit(q)))
        }
        val essentialCoverage=listOf("Peito","Pernas","Costas","Posteriores","Core")
        val uncovered=essentialCoverage.filter{(counts[it]?:0)==0}
        if(uncovered.isNotEmpty())notes.add("Cobertura parcial: ${uncovered.joinToString()}. Aumente tempo ou confirme equipamentos para uma combinação mais completa.")
        if(p.age>=65&&(counts["Equilíbrio"]?:0)==0)notes.add("Não há prática de equilíbrio selecionada; confirme um apoio firme para incluí-la.")
        if(p.goal in listOf(0,3)&&(counts["Cardio"]?:0)==0)notes.add("Cardio não coube na disponibilidade. Adapte a rotina para incluí-lo conforme capacidade.")
        if(p.days.any{d->available(p,d.location).filter{it.group=="Costas"}.all{it.gear.isEmpty()||ExerciseGuides[it.exercise].id=="extra_hang"}})notes.add("Sem resistência de puxada em pelo menos um local: exercícios escapulares não substituem uma remada com carga.")
        if(p.age>=65)notes.add("Proposta inicial conservadora: força, equilíbrio com apoio e cardio tolerável; ajuste à capacidade, não apenas à idade.")
        if(p.adaptation.considerHistory&&p.adaptation.activeDays>0)notes.add("Histórico de 28 dias: ${p.adaptation.activeDays} dias registrados. Entre opções compatíveis, o Coach favorece movimentos já praticados para manter continuidade. Ausência de registro não significa falta de treino.")
        val review=p.adaptation.performance.filterValues{it==PerformanceSignal.REVIEW}.keys
        if(review.isNotEmpty())notes.add("Exercícios excluídos da proposta por dor informada na última avaliação recente: "+review.joinToString()+". Não execute movimentos dolorosos sem avaliação; as alternativas não são tratamento.")
        val hold=p.adaptation.performance.count{it.value==PerformanceSignal.HOLD}
        val discuss=p.adaptation.performance.count{it.value==PerformanceSignal.DISCUSS}
        if(hold>0||discuss>0)notes.add("Feedback de esforço: $hold exercício(s) com esforço alto para revisar e $discuss com registros leves equivalentes para discutir progressão. Nenhuma carga foi alterada.")
        if(p.adaptation.lowRecovery)notes.add("Recuperação baixa informada: menos séries, menor complexidade e sem saltos. Se houver dor, mal-estar ou restrição não avaliada, não execute o plano; descanse e procure orientação.")
        if(p.level==0)notes.add("Iniciante ou retorno: técnica, esforço moderado e progressão gradual; não testar cargas máximas.")
        if(sorted.zipWithNext().any{(a,b)->b.offset==a.offset+1})notes.add("Dias consecutivos: o motor tenta alternar grupos. Se houver fadiga ou dor, reprograme o treino.")
        return CoachResult(result,notes.distinct(),uncovered)
    }
}



