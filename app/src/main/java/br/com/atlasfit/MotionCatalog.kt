package br.com.atlasfit

/** Explicit registry of exercises with dedicated motion and equipment. */
internal object MotionCatalog {
    val homeIds=setOf("home_pushup","home_wall","home_squat","home_lunge","home_bridge","home_hinge","home_plank","home_deadbug","home_y","home_w","home_calf","home_march","home_walk","home_jack","home_floorpress","home_dbrow","home_goblet","home_rdl","home_dbpress","home_dbcurl","home_dbbench","home_bandrow","home_bandcurl","home_pullup","home_kbsquat","home_rope")
    val floorIds=setOf("home_pushup","home_bridge","home_plank","home_deadbug","home_y","home_w","home_floorpress")
    val ids=setOf("pec_deck","chest_press","incline","bench","shoulder_press","front_raise","pushdown","overhead_triceps","treadmill","squat",
        "leg_extension","leg_press","seated_curl","lying_curl","adductor","calf",
        "pulldown","row_triangle","row_wide","row_machine","reverse_fly","shrug","hammer","preacher","bike")+homeIds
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
        "home_pushup","home_wall","home_floorpress","home_dbbench"->4
        "home_squat","home_lunge","home_goblet","home_kbsquat"->3
        "home_bridge"->16
        "home_hinge","home_rdl"->7
        "home_plank","home_deadbug"->15
        "home_y","home_w"->11
        "home_calf"->9
        "home_march","home_walk","home_jack","home_rope"->6
        "home_dbrow","home_bandrow","home_pullup"->10
        "home_dbpress"->5
        "home_dbcurl","home_bandcurl"->14
        else->0
    }
}
