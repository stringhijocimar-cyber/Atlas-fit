package br.com.atlasfit

/** Explicit registry: only movements with dedicated trajectories are exposed. */
internal object MotionCatalog {
    val ids=setOf("pec_deck","chest_press","incline","bench","shoulder_press","front_raise","pushdown","overhead_triceps","treadmill","squat")
    fun supports(id:String)=id in ids
    fun muscle(id:String):Int=when(id){
        "pushdown","overhead_triceps"->1
        "front_raise"->2
        "squat"->3
        "pec_deck","chest_press","incline","bench"->4
        "shoulder_press"->5
        "treadmill"->6
        else->0
    }
}
