package br.com.atlasfit

import org.json.JSONArray
import org.json.JSONObject

internal data class SheetBudget(val planned:Int,val limit:Int){
    val remaining get()=limit-planned
    val over get()=remaining<0
    val fits get()=!over
    val percent get()=(planned*100/limit.coerceAtLeast(1)).coerceIn(0,100)
    val text get()=when{
        over->"Excede em ${-remaining} min · reduza ou ajuste o tempo"
        remaining<3->"Ficha completa no tempo previsto"
        else->"${remaining} min disponíveis · não é obrigatório preencher"
    }
}
internal data class RoutineSheet(val title:String,val location:String,val targetMinutes:Int,val items:List<PersonalItem>,val equipment:Set<String> = emptySet()){
    val estimate get()=4+items.sumOf{it.estimatedMinutes}
    val budget get()=SheetBudget(estimate,targetMinutes)
    fun valid()=title.isNotBlank()&&location in CoachEngine.locations&&targetMinutes in 15..90&&items.isNotEmpty()&&items.map{it.name}.distinct().size==items.size&&
        items.all{it.estimatedMinutes in 1..90 && ExerciseGuides.exercises.any{ex->ex.name==it.name}}&&budget.fits
    fun json()=JSONObject().put("title",title).put("location",location).put("targetMinutes",targetMinutes).put("estimatedMinutes",estimate)
        .put("items",JSONArray(items.map{it.json()})).put("equipment",JSONArray(equipment.toList()))
    companion object {
        fun fallbackItem(ex:Exercise):PersonalItem{
            val time=if(ex.cardio)10 else if(ex.timed)4 else 7
            val g=ExerciseGuides[ex]
            return PersonalItem(ex.name,if(ex.cardio)"10 min · ritmo tolerável" else if(ex.timed)"Prática controlada · pausas conforme necessário" else "Séries conforme sua capacidade · técnica controlada",
                "${g.primary} · ${g.equipment}",time)
        }
        fun fromJson(obj:JSONObject,defaultLimit:Int=30,defaultLocation:String="Academia"):RoutineSheet?{
            val items=obj.optJSONArray("items")?.objects().orEmpty().mapNotNull{row->
                val ex=ExerciseGuides.exercises.firstOrNull{it.name==row.optString("name")}?:return@mapNotNull null
                val fallback=fallbackItem(ex)
                PersonalItem(ex.name,row.optString("prescription").ifBlank{fallback.prescription},row.optString("reason").ifBlank{fallback.reason},row.optInt("estimatedMinutes").takeIf{it in 1..90}?:fallback.estimatedMinutes)
            }.distinctBy{it.name}
            if(items.isEmpty())return null
            val loc=obj.optString("location").takeIf{it in CoachEngine.locations}?:defaultLocation
            val gear=obj.optJSONArray("equipment")
            val equipment=if(gear!=null)(0 until gear.length()).map{gear.optString(it)}.filter{it in CoachEngine.gearFor(loc)}.toSet()else emptySet()
            return RoutineSheet(obj.optString("title").ifBlank{"Ficha personalizada"},loc,obj.optInt("targetMinutes").takeIf{it in 15..90}?:defaultLimit.coerceIn(15,90),items,equipment)
        }
        fun default(slot:Session):RoutineSheet {
            val loc=if(slot.workout in TrainingPlan.gym)"Academia" else "Casa"
            val target=when{slot.workout in TrainingPlan.gym&&slot.full->75;slot.workout==Workout.CARDIO->45;else->30}
            return RoutineSheet(slot.workout.title(slot.full),loc,target,slot.workout.items(slot.full).map(::fallbackItem))
        }
    }
}
internal object SheetProfile {
    fun equipment(profile:JSONObject,location:String):Set<String>{
        val a=profile.optJSONObject("gearByLocation")?.optJSONArray(location)?:return emptySet()
        return (0 until a.length()).map{a.optString(it)}.intersect(CoachEngine.gearFor(location).toSet())
    }
    fun forEditing(profile:JSONObject,location:String,minutes:Int,equipment:Set<String>):CoachProfile{
        return CoachProfile(profile.optInt("age",18).coerceIn(18,120),profile.optInt("goal",1).coerceIn(0,3),profile.optInt("level",0).coerceIn(0,2),
            profile.optInt("priority",0).coerceIn(0,4),minutes,profile.optBoolean("lowImpact",true),profile.optBoolean("avoidFloor",false),
            listOf(CoachDay(0,location),CoachDay(3,location)),mapOf(location to equipment))
    }
}
