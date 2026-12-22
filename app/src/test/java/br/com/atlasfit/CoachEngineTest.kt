package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.time.LocalDate

class CoachEngineTest {
    private fun profile(age:Int=35,goal:Int=1,level:Int=1,minutes:Int=30,low:Boolean=true,avoid:Boolean=false)=CoachProfile(age,goal,level,1,minutes,low,avoid,
        listOf(CoachDay(0,"Academia"),CoachDay(2,"Casa"),CoachDay(4,"Ar livre")),
        mapOf("Academia" to setOf("Peck deck","Leg press","Polia","Halteres","Apoio firme"),"Casa" to setOf("Elástico","Apoio firme","Ancoragem segura"),"Ar livre" to setOf("Apoio firme","Barra fixa")))
    @Test fun respectsExactEquipmentAndLocation(){
        val p=profile()
        val gym=CoachEngine.available(p,"Academia")
        assertTrue(gym.any{it.exercise.name=="Fly pegada neutra"})
        assertFalse(gym.any{it.exercise.name=="Supino convergente neutro"})
        assertFalse(gym.any{it.exercise.name=="Caminhada ao ar livre"})
        assertTrue(CoachEngine.available(p,"Ar livre").any{it.exercise.name=="Caminhada ao ar livre"})
        assertFalse(CoachEngine.available(p,"Casa").any{it.exercise.name=="Fly pegada neutra"})
        val result=CoachEngine.generate(p)
        for(d in result.days){
            assertTrue(d.items.isNotEmpty())
            assertTrue(d.estimatedMinutes<=p.minutes)
            assertTrue(d.items.all{item->CoachEngine.available(p,d.location).any{it.exercise.name==item.name}})
            assertEquals(d.items.size,d.items.map{it.name}.distinct().size)
        }
    }
    @Test fun usesSafeInitialChoicesAndRespectsTime(){
        for(age in listOf(25,68))for(goal in 0..3)for(level in 0..2)for(minutes in listOf(15,30,60)){
            val p=profile(age,goal,level,minutes,low=false,avoid=age>=65)
            val res=CoachEngine.generate(p)
            assertEquals(p.days.map{it.offset},res.days.map{it.offset})
            for(d in res.days){
                assertTrue(d.estimatedMinutes<=minutes)
                assertTrue(d.items.isNotEmpty())
                val c=d.items.map{item->CoachEngine.catalog.first{it.exercise.name==item.name}}
                if(age>=65)assertTrue(c.none{it.impact||it.floor})
                if(level==0)assertTrue(c.none{it.difficulty>0||it.impact})
            }
        }
        val elderly=profile(age=70,minutes=45)
        val res=CoachEngine.generate(elderly)
        assertTrue(res.days.flatMap{it.items}.any{item->CoachEngine.catalog.any{it.exercise.name==item.name&&it.group=="Equilíbrio"}})
    }
    @Test fun noEquipmentAndCalisthenicsDoNotBorrowGymEquipment(){
        val p=profile().copy(days=listOf(CoachDay(1,"Calistenia em casa"),CoachDay(4,"Calistenia em casa")),equipment=emptyMap())
        val res=CoachEngine.generate(p)
        assertTrue(res.days.all{it.items.isNotEmpty()})
        assertTrue(res.days.flatMap{it.items}.all{item->CoachEngine.catalog.first{it.exercise.name==item.name}.gear.isEmpty()})
        assertTrue(res.notes.any{it.contains("puxada")})
    }
    @Test fun assessmentComparesOnlyCompatiblePriorSourceAndRejectsFuture(){
        val rows=listOf(
            JSONObject("""{"date":"2026-10-01","source":"A","weight":90,"fat":25,"leanKg":67}"""),
            JSONObject("""{"date":"2026-11-01","source":"B","weight":82,"fat":15,"leanKg":70}"""),
            JSONObject("""{"date":"2026-12-01","source":"A","weight":86,"fat":23,"leanKg":66,"water":46,"waterUnit":"kg"}"""),
            JSONObject("""{"date":"2027-01-01","source":"A","weight":88,"fat":21}"""))
        val b=CoachBio.from(rows,LocalDate.of(2026,12,22))
        assertEquals("2026-12-01",b.latestDate)
        assertEquals("2026-10-01",b.comparedDate)
        assertEquals(-4.0,b.deltaWeight)
        assertEquals(-2.0,b.deltaFat)
        assertEquals(-1.0,b.deltaLean)
        assertNull(b.water)
        assertTrue(CoachEngine.generate(profile().copy(bio=b)).notes.any{it.contains("redução estimada")})
        val derived=CoachBio.from(listOf(JSONObject("""{"date":"2026-12-01","weight":80,"fat":25}""")),LocalDate.of(2026,12,22))
        assertEquals(60.0,derived.lean)
        assertTrue(derived.leanDerived)
    }
}
