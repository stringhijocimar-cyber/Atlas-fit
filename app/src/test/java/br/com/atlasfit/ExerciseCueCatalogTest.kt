package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test

class ExerciseCueCatalogTest {
    @Test fun coversEveryExerciseInBothPhases(){
        val ids=ExerciseGuides.exercises.map{ExerciseGuides[it].id}.filterNot{it.startsWith("extra_")}.toSet()
        assertEquals(53,ids.size)
        assertEquals(ids,ExerciseCueCatalog.entries.keys)
        for((id,guide) in ExerciseCueCatalog.entries){
            assertEquals(id,2,guide.cues.size)
            for(cue in guide.cues){
                assertTrue(id,cue.title.isNotBlank() && cue.start.isNotBlank() && cue.end.isNotBlank())
                assertEquals(id,2,cue.anchors.size)
                for(p in cue.anchors)assertTrue(id,p.x in 0..100 && p.y in 0..100)
            }
            for(i in 0..1)assertNotEquals(id,guide.cues[0].anchors[i],guide.cues[1].anchors[i])
            guide.direction?.let{
                assertNotEquals(id,it.start,it.end)
                assertTrue(id,listOf(it.start,it.end).all{p->p.x in 0..100 && p.y in 0..100})
            }
        }
        assertNull(ExerciseCueCatalog["home_plank"]?.direction)
        assertNotNull(ExerciseCueCatalog["pec_deck"]?.direction)
    }
}
