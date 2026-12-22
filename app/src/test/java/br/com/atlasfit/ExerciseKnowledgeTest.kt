package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExerciseKnowledgeTest {
    @Test fun allExercisesHaveIndividualTechnicalGuidance(){
        val guides=ExerciseGuides.exercises.map{ExerciseGuides[it]}.distinctBy{it.id}
        assertEquals(93,guides.size)
        assertEquals(guides.map{it.id}.toSet(),ExerciseKnowledgeBase.entries.keys+ExpandedCatalog.entries.map{it.movement.guide.id})
        for(g in guides){
            val data=ExerciseKnowledgeBase[g.id]
            assertTrue(g.id,data.purpose.isNotBlank() && data.benefit.isNotBlank() && data.avoid.isNotBlank())
            assertTrue(g.id,data.regions.isNotEmpty() && data.regions.all{it in ExerciseKnowledgeBase.regionNames})
            assertTrue(g.id,g.primary.isNotBlank())
        }
        assertEquals("Condicionamento",ExerciseKnowledgeBase["treadmill"].category)
        assertEquals("Estabilidade e controle",ExerciseKnowledgeBase["home_plank"].category)
    }
    @Test fun muscleRegionIllustrationsAndExercisePosesArePackaged(){
        val assets=listOf(File("src/main/assets"),File("app/src/main/assets")).first{it.isDirectory}
        for(region in ExerciseKnowledgeBase.regionNames.keys)assertTrue(region,File(assets,"muscle_regions/$region.webp").isFile)
        for(guide in ExerciseGuides.exercises.map{ExerciseGuides[it]}.distinctBy{it.id}.filterNot{it.id.startsWith("extra_")}){
            val hd=ExerciseVisuals.hdPaths(guide.id).all{File(assets,it).isFile}
            val pair=File(assets,ExerciseVisuals.pairedPath(guide.id)).isFile
            assertTrue("Missing realistic poses: ${guide.id}",hd || pair)
        }
    }
}
