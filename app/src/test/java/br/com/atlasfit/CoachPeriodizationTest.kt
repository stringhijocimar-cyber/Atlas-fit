package br.com.atlasfit

import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CoachPeriodizationTest {
    private val anchor=LocalDate.of(2026,1,5)
    private val today=anchor.plusWeeks(2)
    private val week=ReviewWindow(anchor,anchor.plusWeeks(1),anchor.plusDays(13),today,2,false)
    private val choice=CoachEngine.catalog.first{it.exercise.name=="Fly pegada neutra"}
    private val item=PersonalItem(choice.exercise.name,"2 séries de 8–12 repetições · 60–90 s de descanso · sem falha","",5)
    private val sheet=RoutineSheet("Treino","Academia",30,listOf(item),choice.gear)
    private fun logged(date:LocalDate,effort:ExerciseEffort=ExerciseEffort.LIGHT,reps:Int=10,load:Double=20.0)=
        Session(date,Workout.PERSONAL,true,listOf(ExerciseLog(item.name,load,2,reps,rounds=listOf(SetResult(1,reps,load),SetResult(2,reps,load)),effort=effort)),900)
    private fun context(sessions:List<Session>,pastSheet:RoutineSheet=sheet,bio:CoachBio=CoachBio())=ReviewContext(week,today,JSONObject(),
        listOf(DatedRoutine(anchor.plusDays(2),pastSheet),DatedRoutine(anchor.plusDays(9),pastSheet),DatedRoutine(anchor.plusDays(11),pastSheet)),
        listOf(ReviewSlot(today.plusDays(2),sheet,sheet.json().toString(),"PERSONAL"),ReviewSlot(today.plusDays(4),sheet,sheet.json().toString(),"PERSONAL")),
        emptyList(),0,sessions,bio)

    @Test fun reviewWaitsUntilWeekClosesAndCanRenewAfterBlock(){
        val p=JSONObject().put("start",anchor.toString()).put("weeks",1)
            .put("appliedDates",JSONArray(listOf(anchor.toString(),anchor.plusDays(2).toString())))
        assertNull(ReviewWindow.from(p,anchor.plusDays(6)))
        val w=ReviewWindow.from(p,anchor.plusWeeks(1))!!
        assertTrue(w.extension)
        assertEquals(1,w.number)
        assertEquals(anchor.plusWeeks(1),w.target)
        val late=ReviewWindow.from(p,anchor.plusWeeks(6))!!
        assertEquals(anchor.plusWeeks(6),late.target)
    }

    @Test fun progressionRequiresComparableCompletedEvidenceAndOnlyChangesOneExercise(){
        val logs=listOf(logged(anchor.plusDays(9)),logged(anchor.plusDays(11)))
        val ctx=context(logs)
        val result=CoachPeriodization.propose(ctx,0,true)
        assertEquals(2,result.evidence.planned)
        assertEquals(2,result.evidence.allExercises)
        assertEquals(ReviewPhase.PROGRESS,result.phase)
        assertEquals(1,result.adjusted)
        assertTrue(result.changes.first().after!!.items.single().prescription.contains("Meta semanal: 11 repetições"))
        assertEquals(sheet,result.changes.last().after)
        assertEquals(sheet.targetMinutes,result.changes.first().after!!.targetMinutes)
        assertEquals(sheet.estimate,result.changes.first().after!!.estimate)
        assertEquals(ReviewPhase.MAINTAIN,CoachPeriodization.propose(ctx,1,true).phase)
        assertEquals(ReviewPhase.MAINTAIN,CoachPeriodization.propose(ctx,0,false).phase)
        assertEquals(ReviewPhase.MAINTAIN,CoachPeriodization.propose(context(logs.take(1)),0,true).phase)
        assertEquals(ReviewPhase.MAINTAIN,CoachPeriodization.propose(context(listOf(logged(anchor.plusDays(9),load=18.0),logged(anchor.plusDays(11)))),0,true).phase)
        assertEquals(ReviewPhase.MAINTAIN,CoachPeriodization.propose(context(logs,sheet.copy(location="Casa")),0,true).phase)
        assertEquals(ReviewPhase.MAINTAIN,CoachPeriodization.propose(context(logs).copy(today=today.plusDays(8)),0,true).phase)
    }

    @Test fun recoveryReducesSeriesAndPainRemovesOnlySignalledMovement(){
        val logs=listOf(logged(anchor.plusDays(9)),logged(anchor.plusDays(11)))
        val low=CoachPeriodization.propose(context(logs),2,true)
        assertEquals(ReviewPhase.RECOVERY,low.phase)
        assertTrue(low.changes.all{it.after!!.items.single().prescription.startsWith("1 série de")})
        val hard=CoachPeriodization.propose(context(listOf(logged(anchor.plusDays(9)),logged(anchor.plusDays(11),ExerciseEffort.HARD))),0,true)
        assertEquals(ReviewPhase.RECOVERY,hard.phase)
        assertTrue(hard.changes.all{it.after!!.items.single().prescription.startsWith("1 série de")})
        val pain=CoachPeriodization.propose(context(listOf(logged(anchor.plusDays(9)),logged(anchor.plusDays(11),ExerciseEffort.PAIN))),0,true)
        assertEquals(ReviewPhase.CAUTION,pain.phase)
        assertTrue(pain.changes.all{it.after==null})
        val absent=CoachPeriodization.propose(context(emptyList()),0,true)
        assertEquals(0,absent.evidence.registered)
        assertEquals(ReviewPhase.MAINTAIN,absent.phase)
        assertEquals(0,absent.adjusted)
    }
}
