package br.com.atlasfit

import org.json.JSONArray
import org.json.JSONObject

internal data class CoachAiSlot(val key:String,val day:Int,val item:Int,val group:String,val original:String,val options:Map<String,PersonalItem>)
internal data class CoachAiRequest(val body:JSONObject,val slots:List<CoachAiSlot>)

/** The model only selects from an allowlist of locally safe alternatives. No free-form prescriptions. */
internal object CoachAiPlan {
    fun make(profile:CoachProfile,days:List<PersonalDay>):CoachAiRequest {
        val slots=mutableListOf<CoachAiSlot>()
        val jsonSlots=JSONArray()
        for((dayIndex,day) in days.withIndex()){
            val dayProfile=CoachEngine.profileForDay(profile,day.offset)
            val candidates=CoachEngine.available(dayProfile,day.location)
            for((itemIndex,item) in day.items.withIndex()){
                val current=candidates.firstOrNull{it.exercise.name==item.name}?:error("Item incompatível")
                val original=ExerciseGuides[current.exercise].id
                val options=linkedMapOf(original to item)
                for(c in candidates.filter{it.group==current.group&&it.exercise.name!=item.name&&day.items.none{s->s.name==it.exercise.name}}
                    .sortedByDescending{profile.adaptation.familiar[it.exercise.name]?:0}.take(11)){
                    val new=CoachEngine.item(c,dayProfile,if(c.exercise.cardio)item.estimatedMinutes else dayProfile.minutes)
                    if(new.estimatedMinutes==item.estimatedMinutes&&c.exercise.timed==current.exercise.timed)
                        options[ExerciseGuides[c.exercise].id]=new
                }
                val key="d${dayIndex}i$itemIndex"
                val slot=CoachAiSlot(key,dayIndex,itemIndex,current.group,original,options)
                slots.add(slot)
                jsonSlots.put(JSONObject().put("key",key).put("day",dayIndex).put("group",current.group)
                    .put("current",original).put("options",JSONArray(options.map{(id,entry)->
                        JSONObject().put("id",id).put("familiar",if(profile.adaptation.considerHistory)(profile.adaptation.familiar[entry.name]?:0).coerceAtMost(4) else 0)
                    })))
            }
        }
        // No full age, names, weights, dates, assessment values, symptoms or raw session logs.
        val body=JSONObject().put("version",1).put("goal",profile.goal).put("level",profile.level)
            .put("priority",profile.priority).put("recovery",profile.adaptation.recovery)
            .put("slots",jsonSlots)
        return CoachAiRequest(body,slots)
    }
    fun apply(profile:CoachProfile,days:List<PersonalDay>,request:CoachAiRequest,response:JSONObject):List<PersonalDay>? {
        val choices=response.optJSONObject("choices")?:return null
        if(choices.keys().asSequence().toSet()!=request.slots.map{it.key}.toSet())return null
        val result=days.map{it.copy(items=it.items.toList())}.toMutableList()
        for(slot in request.slots){
            val id=choices.opt(slot.key) as? String?:return null
            val item=slot.options[id]?:return null
            val day=result.getOrNull(slot.day)?:return null
            val old=day.items.getOrNull(slot.item)?:return null
            if(old.estimatedMinutes!=item.estimatedMinutes)return null
            if(CoachEngine.available(profile,day.location).none{it.exercise.name==item.name&&it.group==slot.group})return null
            result[slot.day]=day.copy(items=day.items.toMutableList().apply{set(slot.item,item)})
        }
        if(result.any{day->day.items.map{it.name}.distinct().size!=day.items.size||4+day.items.sumOf{it.estimatedMinutes}>CoachEngine.sessionLimit(profile,day.offset)})return null
        return result
    }
}
