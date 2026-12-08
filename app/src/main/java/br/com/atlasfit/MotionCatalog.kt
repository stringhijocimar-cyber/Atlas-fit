package br.com.atlasfit

/** Explicit registry of exercises with dedicated motion and equipment. */
internal object MotionCatalog {
    val ids=setOf("pec_deck","chest_press","incline","bench","shoulder_press","front_raise","pushdown","overhead_triceps","treadmill","squat",
        "leg_extension","leg_press","seated_curl","lying_curl","adductor","calf",
        "pulldown","row_triangle","row_wide","row_machine","reverse_fly","shrug","hammer","preacher","bike")
    fun supports(id:String)=id in ids
    fun muscle(id:String):Int=when(id){
        "pushdown","overhead_triceps"->1
        "front_raise"->2
        "squat","leg_extension","leg_press"->3
        "pec_deck","chest_press","incline","bench"->4
        "shoulder_press"->5
        "treadmill","bike"->6
        "seated_curl","lying_curl"->7
        "adductor"->8
        "calf"->9
        "pulldown","row_triangle"->10
        "row_wide","row_machine"->11
        "reverse_fly"->12
        "shrug"->13
        "hammer","preacher"->14
        else->0
    }
}
