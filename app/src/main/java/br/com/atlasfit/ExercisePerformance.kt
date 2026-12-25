package br.com.atlasfit

import java.time.LocalDate

internal enum class ExerciseEffort(val label:String) {
    LIGHT("Leve · 4 ou mais repetições em reserva"),
    MODERATE("Moderado · 2–3 repetições em reserva"),
    HARD("Difícil · 0–1 repetição em reserva"),
    PAIN("Dor ou desconforto preocupante");
    companion object {
        fun parse(raw:String):ExerciseEffort?=entries.firstOrNull { it.name==raw }
    }
}

internal enum class PerformanceSignal { REVIEW, HOLD, DISCUSS }

internal data class RecordedExercise(val session:Session,val log:ExerciseLog)

/** Uses actual completed sets, not legacy aggregate estimates or predicted loads. */
internal object ExercisePerformance {
    fun history(sessions:List<Session>,name:String,today:LocalDate,exclude:Session?=null):List<RecordedExercise> =
        sessions.filter { it.date in today.minusDays(27)..today && (exclude==null||!it.sameSlot(exclude)) }
            .flatMap { session->session.logs.filter { it.name==name&&((it.sets?:0)>0||it.rounds.isNotEmpty()) }.map { RecordedExercise(session,it) } }
            .sortedWith(compareByDescending<RecordedExercise>{it.session.date}.thenByDescending{it.log.effort==ExerciseEffort.PAIN})

    private fun measured(log:ExerciseLog):List<Pair<Int,Double>>? {
        val rounds=log.rounds.sortedBy{it.number}
        if(rounds.isEmpty()||rounds.any{it.reps==null||it.reps !in 1..999||it.load==null||!it.load.isFinite()||it.load !in 0.0..9999.0})return null
        return rounds.map{it.reps!! to it.load!!}
    }

    fun signal(history:List<RecordedExercise>):PerformanceSignal? {
        val first=history.firstOrNull()?:return null
        val sameDate=history.filter{it.session.date==first.session.date}
        val lastRated=history.firstOrNull{it.log.effort!=null}?.session?.date
        val rated=history.filter{it.session.date==lastRated}
        if(rated.any{it.log.effort==ExerciseEffort.PAIN})return PerformanceSignal.REVIEW
        if(rated.any{it.log.effort==ExerciseEffort.HARD})return PerformanceSignal.HOLD
        if(first.log.effort!=ExerciseEffort.LIGHT||sameDate.size!=1)return null
        val second=history.firstOrNull{it.session.date<first.session.date}?:return null
        if(history.count{it.session.date==second.session.date}!=1||second.log.effort!=ExerciseEffort.LIGHT||
            first.session.workout!=second.session.workout||first.session.full!=second.session.full)return null
        val a=measured(first.log)?:return null
        val b=measured(second.log)?:return null
        return if(a==b)PerformanceSignal.DISCUSS else null
    }

    fun message(signal:PerformanceSignal):String=when(signal){
        PerformanceSignal.REVIEW->"Dor informada na última avaliação recente. Não repita o movimento doloroso sem avaliação e orientação."
        PerformanceSignal.HOLD->"Esforço alto na última avaliação recente. Revise recuperação e técnica antes de progredir."
        PerformanceSignal.DISCUSS->"Dois registros recentes equivalentes com esforço leve. Se o equipamento, a técnica e a recuperação forem comparáveis, avalie uma progressão com orientação. Nenhuma carga será alterada."
    }
}
