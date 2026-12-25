package br.com.atlasfit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class RoutineSheetsTest {
    private val profile=CoachProfile(38,1,1,1,30,true,false,
        listOf(CoachDay(0,"Calistenia em casa",15),CoachDay(2,"Calistenia ao ar livre",45)),
        mapOf("Calistenia em casa" to emptySet(),"Calistenia ao ar livre" to setOf("Barra fixa","Barras paralelas")))
    @Test fun timeBudgetAndEditsPreserveDistinctExerciseNames(){
        val ex=ExerciseGuides.exercises.first{ExerciseGuides[it].id=="home_pushup"}
        val item=RoutineSheet.fallbackItem(ex)
        val sheet=RoutineSheet("Casa","Calistenia em casa",15,listOf(item))
        assertTrue(sheet.valid())
        assertEquals(11,sheet.estimate)
        assertEquals(4,sheet.budget.remaining)
        assertEquals(sheet,RoutineSheet.fromJson(sheet.json()))
        assertFalse(sheet.copy(items=listOf(item,item)).valid())
        assertTrue(sheet.copy(items=listOf(item.copy(estimatedMinutes=15))).budget.over)
        assertFalse(sheet.copy(items=listOf(item.copy(estimatedMinutes=15))).valid())
        assertFalse(sheet.copy(items=emptyList()).valid())
    }
    @Test fun eachDayRespectsItsOwnTimeAndEquipment(){
        val result=CoachEngine.generate(profile)
        assertEquals(listOf(15,45),result.days.map{it.targetMinutes})
        assertTrue(result.days.all{it.items.isNotEmpty()&&it.estimatedMinutes<=it.targetMinutes})
        val home=result.days.first()
        assertTrue(home.items.all{item->CoachEngine.catalog.first{it.exercise.name==item.name}.gear.isEmpty()})
        val outside=CoachEngine.available(profile.copy(level=2),"Calistenia ao ar livre")
        assertTrue(outside.any{it.exercise.name=="Mergulho em barras paralelas"})
        assertFalse(CoachEngine.available(profile.copy(level=2),"Calistenia em casa").any{it.exercise.name=="Mergulho em barras paralelas"})
        assertFalse(CoachEngine.available(profile.copy(age=70,level=2),"Calistenia ao ar livre").any{it.difficulty==2})
        val roadmap=CoachRoadmap.build(profile,result.days,LocalDate.of(2026,12,28),result.notes,false)
        assertEquals(2,roadmap.optInt("sessions"))
        assertEquals(60,roadmap.optInt("plannedMinutes"))
        val phases=roadmap.getJSONArray("phases")
        assertEquals(3,phases.length())
        assertTrue(phases.getJSONObject(0).getString("date")<phases.getJSONObject(1).getString("date"))
        assertTrue(phases.getJSONObject(1).getString("date")<phases.getJSONObject(2).getString("date"))
    }
}
