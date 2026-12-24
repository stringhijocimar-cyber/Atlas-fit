package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.time.LocalDate

class CoachBodyCompositionTest {
    private val today=LocalDate.of(2026,12,20)
    private fun row(day:String,weight:Double,lean:Double?=null,fat:Double?=null):JSONObject =
        JSONObject().put("date",day).put("source","Unique Health · 07:00").put("weight",weight).apply{
            if(lean!=null)put("leanKg",lean);if(fat!=null)put("fat",fat)
        }
    private fun profile(goal:Int=0,bio:CoachBio=CoachBio())=CoachProfile(
        36,goal,1,0,30,true,false,
        listOf(CoachDay(0,"Academia"),CoachDay(2,"Academia"),CoachDay(4,"Academia")),
        mapOf("Academia" to CoachEngine.gearFor("Academia").toSet()),bio=bio)
    private fun groups(day:PersonalDay)=day.items.map{item->CoachEngine.catalog.first{it.exercise.name==item.name}.group}

    @Test fun recentCompositionChangesConditioningMixWhenEstimatedLeanDeclines() {
        val bio=CoachBio.from(listOf(row("2026-11-20",83.0,65.0,21.0),row("2026-12-18",82.0,64.0,20.0)),today)
        val plain=profile(goal=3)
        val withBio=plain.copy(bio=bio)
        val standard=CoachEngine.generate(plain)
        val adapted=CoachEngine.generate(withBio)
        assertTrue(CoachBodyComposition.evaluate(withBio).protectStrength)
        assertTrue(groups(standard.days[1]).all{it=="Cardio"})
        assertTrue(groups(adapted.days[1]).any{it in setOf("Peito","Pernas","Costas","Posteriores","Core","Ombros","Braços")})
        for(day in adapted.days){
            assertTrue(day.estimatedMinutes<=30)
            assertTrue(day.items.all{item->CoachEngine.available(withBio,day.location).any{it.exercise.name==item.name}})
        }
        assertTrue(adapted.notes.any{it.contains("sem aumentar carga")})
    }

    @Test fun weightOnlyAndOldReportDoNotChangeExercises() {
        val p=profile()
        val weightOnly=CoachBio.from(listOf(row("2026-12-18",80.0)),today)
        val old=CoachBio.from(listOf(row("2026-06-01",80.0,63.0,20.0)),today)
        assertFalse(CoachBodyComposition.evaluate(p.copy(bio=weightOnly)).active)
        assertFalse(CoachBodyComposition.evaluate(p.copy(bio=old)).active)
        assertEquals(CoachEngine.generate(p).days,CoachEngine.generate(p.copy(bio=weightOnly)).days)
        assertEquals(CoachEngine.generate(p).days,CoachEngine.generate(p.copy(bio=old)).days)
    }

    @Test fun laterWeightOnlyDoesNotHideLastCompositionOrCompareAgainstMissingFields() {
        val measurements=listOf(row("2026-11-15",84.0,65.0,22.0),row("2026-12-02",83.0),
            row("2026-12-10",82.0,64.5,21.0),row("2026-12-19",81.7))
        val bio=CoachBio.from(measurements,today)
        assertEquals("2026-12-10",bio.latestDate)
        assertEquals("2026-12-19",bio.newerWeightDate)
        assertEquals(81.7,bio.newerWeightKg!!,0.001)
        assertEquals("2026-11-15",bio.comparedDate)
        assertEquals(-0.5,bio.deltaLean!!,0.001)
        assertEquals(-1.0,bio.deltaFat!!,0.001)
    }

    @Test fun regionalPreferenceNeedsCompleteDataAndConsentAndDoesNotOverrideManualPriority() {
        val refs=mapOf("armLeftMuscleRefPct" to 81.0,"armRightMuscleRefPct" to 85.0,
            "trunkMuscleRefPct" to 106.0,"legLeftMuscleRefPct" to 110.0,"legRightMuscleRefPct" to 112.0)
        val b=CoachBio(latestDate="2026-12-18",segmentRefs=refs)
        val p=profile(goal=1,bio=b)
        assertEquals("Braços",CoachBodyComposition.regional(b)?.label)
        assertNull(CoachBodyComposition.evaluate(p).regional)
        assertEquals(setOf("Braços"),CoachBodyComposition.evaluate(p.copy(regionalFromBio=true)).regional?.groups)
        assertNull(CoachBodyComposition.evaluate(p.copy(regionalFromBio=true,priority=1)).regional)
        assertNull(CoachBodyComposition.regional(b.copy(segmentRefs=refs-"legLeftMuscleRefPct")))
        assertNull(CoachBodyComposition.regional(b.copy(segmentRefs=refs.mapValues{102.0})))
        assertNull(CoachBodyComposition.regional(b.copy(recent=false)))
        assertEquals("Braços",groups(CoachEngine.generate(p.copy(regionalFromBio=true)).days.first()).first())
    }
}
