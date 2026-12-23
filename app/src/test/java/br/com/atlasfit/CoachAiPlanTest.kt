package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.time.LocalDate

class CoachAiPlanTest {
    private val p=CoachProfile(42,1,1,1,30,false,false,
        listOf(CoachDay(0,"Academia"),CoachDay(2,"Casa")),
        mapOf("Academia" to setOf("Peck deck","Halteres","Polia","Apoio firme"),"Casa" to setOf("Elástico","Apoio firme","Ancoragem segura")),
        name="Nome privado",bio=CoachBio(weight=86.5,lean=64.0))
    @Test fun preservesLimitsAndRejectsUnapprovedOrMissingChoices(){
        val days=CoachEngine.generate(p).days
        val req=CoachAiPlan.make(p,days)
        assertTrue(req.slots.isNotEmpty())
        assertTrue(req.slots.any{it.options.size>1})
        val choices=JSONObject()
        req.slots.forEach{choices.put(it.key,it.original)}
        val valid=JSONObject().put("choices",choices)
        assertEquals(days,CoachAiPlan.apply(p,days,req,valid))
        val snapshot=JSONObject(valid.toString())
        val k=req.slots.first().key
        snapshot.getJSONObject("choices").put(k,"invented_exercise")
        assertNull(CoachAiPlan.apply(p,days,req,snapshot))
        snapshot.getJSONObject("choices").remove(k)
        assertNull(CoachAiPlan.apply(p,days,req,snapshot))
        assertFalse(req.body.toString().contains("Nome privado"))
        assertFalse(req.body.toString().contains("86.5"))
        assertFalse(req.body.has("age"))
        assertEquals(setOf("version","goal","level","priority","recovery","slots"),req.body.keys().asSequence().toSet())
        val slot=req.slots.first{it.options.size>1}
        choices.put(slot.key,slot.options.keys.first{it!=slot.original})
        val swapped=CoachAiPlan.apply(p,days,req,valid)
        assertNotNull(swapped)
        assertEquals(days.map{it.estimatedMinutes},swapped!!.map{it.estimatedMinutes})
    }
    @Test fun endpointRequiresAuthenticatedHttpsAndExplicitPath(){
        assertTrue(CoachAiClient.validEndpoint("https://coach.example.org/v1/coach/refine"))
        for(url in listOf("http://coach.example.org/v1/coach/refine","https://someone@coach.example.org/v1/coach/refine",
            "https://coach.example.org/other","https://coach.example.org/v1/coach/refine?token=x"))assertFalse(url,CoachAiClient.validEndpoint(url))
    }
    @Test fun recoveryAndCompletedHistoryAreConservative(){
        val now=LocalDate.of(2026,12,22)
        val good=ExerciseLog("Fly pegada neutra",sets=2)
        val draft=ExerciseLog("Rascunho")
        val history=listOf(Session(now,Workout.A,true,listOf(good,good,draft)),
            Session(now.minusDays(27),Workout.A,true,listOf(good)),
            Session(now.minusDays(28),Workout.A,true,listOf(good)),
            Session(now.plusDays(1),Workout.A,true,listOf(good)),
            Session(now.minusDays(1),Workout.A,true,listOf(draft)))
        val adaptation=CoachAdaptation.from(history,now,2,true)
        assertEquals(2,adaptation.activeDays)
        assertEquals(mapOf(good.name to 2),adaptation.familiar)
        assertEquals(emptyMap<String,Int>(),CoachAdaptation.from(history,now,2,false).familiar)
        val low=p.copy(minutes=60,level=2,adaptation=adaptation)
        val days=CoachEngine.generate(low).days
        assertTrue(days.all{it.estimatedMinutes<=24})
        assertTrue(days.flatMap{it.items}.all{item->CoachEngine.catalog.any{it.exercise.name==item.name&&it.difficulty==0&&!it.impact}})
        assertFalse(days.flatMap{it.items}.any{it.prescription.startsWith("2 séries")||it.prescription.startsWith("3 séries")})
    }
}
