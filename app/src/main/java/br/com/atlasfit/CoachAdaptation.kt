package br.com.atlasfit

import java.time.LocalDate

/** A simple self-reported recovery signal and completion history, never a medical assessment. */
internal data class CoachAdaptation(val recovery:Int=1,val familiar:Map<String,Int> = emptyMap(),val activeDays:Int=0,val considerHistory:Boolean=true,val performance:Map<String,PerformanceSignal> = emptyMap()) {
    val lowRecovery get()=recovery==2
    companion object {
        fun from(sessions:List<Session>,today:LocalDate,recovery:Int,considerHistory:Boolean):CoachAdaptation {
            require(recovery in 0..2)
            fun completed(log:ExerciseLog)=(log.sets?:0)>0 || log.rounds.isNotEmpty() || (log.minutes?:0)>0
            val recent=if(considerHistory)sessions.filter{it.date in today.minusDays(27)..today&&it.logs.any(::completed)}else emptyList()
            val names=recent.flatMap{session->session.logs.filter(::completed).map{it.name}.distinct()}
            val performance=names.distinct().mapNotNull{name->ExercisePerformance.signal(ExercisePerformance.history(recent,name,today))?.let{name to it}}.toMap()
            return CoachAdaptation(recovery,names.groupingBy{it}.eachCount(),recent.map{it.date}.distinct().size,considerHistory,performance)
        }
    }
}

