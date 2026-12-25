package br.com.atlasfit

import android.content.Context

/** Two independent still poses; no mesh, morphing or GPU view. */
internal object ExerciseVisuals {
    fun hdPaths(id:String)=listOf("motion_render/${id}_start.webp","motion_render/${id}_end.webp")
    private fun exists(context:Context,path:String)=try {
        context.assets.open(path).use { true }
    } catch (_:java.io.IOException) { false }
    fun enhanced(context:Context,id:String)=hdPaths(id).takeIf { paths->paths.all { exists(context,it) } }
    fun pairedPath(id:String)="motion_render/$id.webp"
    fun hasEnhanced(context:Context,id:String)=enhanced(context,id)!=null || exists(context,pairedPath(id))
    fun asset(context:Context,guide:ExerciseGuide)=if(exists(context,pairedPath(guide.id)))pairedPath(guide.id) else guide.movementPath
    fun has(context:Context,guide:ExerciseGuide)=hasEnhanced(context,guide.id) || exists(context,guide.movementPath)
    val staticIds=setOf("home_plank","extra_wall_sit","extra_side_plank","extra_tandem","extra_single_balance","extra_side_plank_full","extra_hollow_hold","extra_hang")
    fun label(id:String,phase:Int):String=when(id){
        in staticIds->if(phase==0)"Preparação" else "Sustentação"
        "treadmill","home_walk","extra_jog","extra_heeltoe"->if(phase==0)"Contato" else "Passagem"
        "home_march"->if(phase==0)"Passada A" else "Passada B"
        "bike","extra_outdoor_bike"->if(phase==0)"Pedal A" else "Pedal B"
        "home_rope"->if(phase==0)"Preparação" else "Salto"
        else->if(phase==0)"Início" else "Final"
    }
    fun anatomyPath(region:String)="muscle_regions/$region.webp"
}

