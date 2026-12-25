package br.com.atlasfit

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class AtlasFitTest {
    @Test fun rotatesCompleteSheetAndKeepsOriginalExpressExercises() {
        val start = TrainingPlan.start
        assertEquals(null, TrainingPlan.planned(start.minusDays(1)))
        assertEquals(listOf(Workout.A, Workout.B, Workout.C, Workout.A),
            (0L..3L).map { TrainingPlan.complete(start.plusWeeks(it).plusDays(6)) })
        assertEquals(listOf(Workout.A, Workout.CARDIO, Workout.B, null, Workout.C, Workout.PESOS, null),
            (0L..6L).map { TrainingPlan.planned(start.plusDays(it)) })
        assertEquals(listOf(9, 8, 9), TrainingPlan.gym.map { it.items(true).size })
        TrainingPlan.gym.forEach {
            assertEquals(4, it.items(false).size)
            assertTrue(it.items(true).containsAll(it.items(false)))
        }
    }

    @Test fun preservesLegacyAttendanceAndReplacesSavedSessionWithoutDuplicating() {
        val prefs = preferences(mutableMapOf(
            "sessions" to """[{"date":"2026-11-09","sheet":"A","full":true}]""",
            "A-Fly pegada neutra" to "30 kg / 3x10"
        ))
        val store = TrainingStore(prefs)
        val old = store.sessions().single()
        val exercise = Workout.A.exercises.first()
        assertTrue(old.logs.isEmpty())
        assertEquals("30 kg / 3x10", store.legacyLoad(Workout.A, exercise))
        val updated = old.copy(logs = listOf(ExerciseLog(exercise.name, 32.5, 3, 10)))
        assertTrue(store.save(updated))
        assertTrue(store.save(updated))
        val condo = Session(LocalDate.parse("2026-11-09"), Workout.CARDIO, false,
            listOf(ExerciseLog("Bicicleta", minutes = 20)))
        assertTrue(store.save(condo))
        assertEquals(setOf(updated, condo), store.sessions().toSet())
        assertEquals(1, store.sessions().map(Session::date).distinct().size)
    }

    @Test fun retainsMeasurementUnitsAndAvoidsReimportingLegacyReading() {
        val prefs = preferences(mutableMapOf(
            "bio" to """[{"date":"2025-04-09","weight":90,"fat":24,"muscle":66,"water":52}]""",
            "last" to "02/11/2026", "weight" to "85,5", "waist" to "90"
        ))
        val store = TrainingStore(prefs)
        val historical = JSONObject("""{"date":"2025-04-09","source":"Histórico","weight":90,"fat":24}""")
        val new = JSONObject("""{"date":"2026-11-07","source":"Balança","weight":85,"muscle":40,"muscleUnit":"kg esquelética","water":51,"waterUnit":"kg"}""")
        assertEquals(1, store.importAssessments(listOf(historical, new)))
        assertEquals(0, store.importAssessments(listOf(historical, new)))
        val entries = store.assessments()
        assertEquals(3, entries.size)
        assertEquals(85.5, entries[1].number("weight"))
        assertEquals("kg esquelética", entries[2].optString("muscleUnit"))
        assertEquals("kg", entries[2].optString("waterUnit"))
    }

    @Test fun keepsSeparateSeriesAndRestAfterResumingDraft() {
        val store = TrainingStore(preferences(mutableMapOf()))
        val slot = Session(TrainingPlan.start, Workout.A, true)
        val exercise = slot.workout.exercises.first()
        val draft = WorkoutDraft(startedAt = 1000L, restSeconds = 60, restUntil = 65000L)
        draft.exercises[exercise.name] = ExerciseDraft(
            mutableListOf(SetEntry("12", "35,5", true, 60), SetEntry("8", "42", true, 90), SetEntry("9", "99")),
            changed = true
        )
        store.saveDraft(slot, draft)
        val resumed = requireNotNull(store.draft(slot))
        assertEquals(10L, resumed.elapsed(11000L))
        assertEquals(54L, resumed.remaining(11000L))
        val log = requireNotNull(resumed.exercises.getValue(exercise.name).log(exercise, null))
        assertEquals(listOf(SetResult(1, 12, 35.5, 60), SetResult(2, 8, 42.0, 90)), log.rounds)
        assertEquals(42.0, log.load)
        val session = slot.copy(logs = listOf(log), durationSeconds = 90)
        assertTrue(store.save(session))
        assertEquals(session, store.sessions().single())
        assertEquals(null, store.draft(slot))
    }

    @Test fun libraryHasOfflineGuidesForEveryExercise() {
        assertEquals(125, ExerciseGuides.exercises.size)
        Workout.entries.flatMap(Workout::exercises).forEach { exercise ->
            val guide = ExerciseGuides[exercise]
            assertTrue(guide.target.isNotBlank() && guide.setup.isNotBlank() && guide.execution.isNotBlank())
        }
    }

    @Test fun mergesBackupRowsWithoutOverwritingExistingValues() {
        val a = JSONObject("""{"date":"2026-12-01","weight":82.6}""")
        val b = JSONObject("""{"date":"2026-12-01","weight":90,"waist":85}""")
        val c = JSONObject("""{"date":"2026-12-02","weight":82.5}""")
        val (rows,count) = mergeRecords("dailyControl",listOf(a),listOf(b,c,b))
        assertEquals(2,count)
        assertEquals(2,rows.size)
        assertEquals(82.6,rows.first().number("weight"))
        assertEquals(85.0,rows.first().number("waist"))
        assertEquals(0,mergeRecords("dailyControl",rows,listOf(b,c)).second)
        assertTrue(a.isNull("waist"))
    }

    @Test fun restoresMeasurementTogetherWithItsUnitAndKeepsLocalConflict() {
        val current = JSONObject("""{"date":"2026-12-01","source":"Balança","water":55}""")
        val incoming = JSONObject("""{"date":"2026-12-01","source":"Balança","water":45,"waterUnit":"kg","muscle":61.5,"muscleUnit":"kg"}""")
        val row = mergeRecords("bio",listOf(current),listOf(incoming)).first.single()
        assertEquals(55.0,row.number("water"))
        assertTrue(row.isNull("waterUnit"))
        assertEquals(61.5,row.number("muscle"))
        assertEquals("kg",row.optString("muscleUnit"))
    }

    @Test fun generatedTrainingUsesKnownExercisesAndRespectsDays() {
        for (days in 2..5) for (goal in 0..3) for (equipment in 0..1) {
            val plan = PersonalPlanner.generate(goal,days,30,0,1,equipment)
            assertEquals(days,plan.size)
            assertEquals(days,plan.map { it.offset }.distinct().size)
            assertTrue(plan.all { it.offset in 0..6 && it.items.isNotEmpty() })
            assertTrue(plan.flatMap { it.items }.all { item -> ExerciseGuides.exercises.any { it.name==item.name } })
        }
    }

    @Test fun homePlansRespectEquipmentAndLowImpact() {
        for (days in 2..5) for (gear in listOf(emptySet<String>(),setOf("Halteres"),setOf("Elástico","Banco"),FlexibleCatalog.gear.toSet())) {
            val plan=FlexibleCatalog.generate(1,days,30,0,1,gear,true,"Casa")
            assertEquals(days,plan.size)
            assertTrue(plan.all { it.items.isNotEmpty() })
            assertTrue(plan.flatMap { it.items }.all { gear.containsAll(FlexibleCatalog.required(it.name)) })
            assertTrue(plan.flatMap { it.items }.all { item -> FlexibleCatalog.available(gear,true).any { it.name==item.name } })
        }
    }

    @Test fun motionCatalogCoversAllThreeGymSheetsWithoutClaimingUnsupportedMovements() {
        assertEquals(51,MotionCatalog.ids.size)
        assertTrue(listOf(Workout.A,Workout.B,Workout.C).flatMap { it.exercises }.all { MotionCatalog.supports(ExerciseGuides[it].id) })
        assertTrue(MotionCatalog.supports("squat"))
        assertTrue(FlexibleCatalog.entries.all { MotionCatalog.supports(it.guide.id) })
        assertTrue(!MotionCatalog.supports("mobility"))
        assertEquals(26,MotionCatalog.homeIds.size)
        assertTrue(MotionCatalog.ids.all { MotionCatalog.muscle(it)>0 })
        assertTrue(MotionCatalog.ids.all { id->ExerciseGuides.exercises.any { ExerciseGuides[it].id==id } })
    }

    @Test fun repeatsCoachBlockWithoutOverwritingSessionsOrDrafts(){
        val store=TrainingStore(preferences(mutableMapOf()))
        val start=LocalDate.now().plusDays(1)
        val recorded=Session(start,Workout.A,true,listOf(ExerciseLog("Fly pegada neutra",sets=2,reps=8)))
        assertTrue(store.save(recorded))
        val draftSlot=Session(start.plusDays(7),Workout.B,false)
        store.saveDraft(draftSlot,WorkoutDraft())
        val days=listOf(PersonalDay(0,"Casa",listOf(PersonalItem("Agachamento livre","2 séries"))),PersonalDay(3,"Casa",listOf(PersonalItem("Flexão com joelhos apoiados","2 séries"))))
        assertEquals(26,store.savePersonalWeeks(start,days,JSONObject(),4))
        assertEquals(recorded,store.sessions().single())
        assertTrue(store.draft(draftSlot)!=null)
        assertEquals(null,store.personalPlan(start))
        assertEquals(null,store.personalPlan(start.plusDays(7)))
        for(w in 0..3){
            val date=start.plusDays(w*7L+3)
            assertEquals(Workout.PERSONAL,store.planned(date))
            assertEquals("Flexão com joelhos apoiados",store.items(Session(date,Workout.PERSONAL,true)).single().name)
        }
    }

    @Test fun preservesOptionalEffortInDraftSessionAndReopenedRecord() {
        val store=TrainingStore(preferences(mutableMapOf()))
        val slot=Session(TrainingPlan.start,Workout.A,true)
        val e=slot.workout.exercises.first()
        val draft=WorkoutDraft()
        draft.exercises[e.name]=ExerciseDraft(mutableListOf(SetEntry("10","20",true)),changed=true,effort=ExerciseEffort.MODERATE)
        store.saveDraft(slot,draft)
        val entry=store.draft(slot)!!.exercises.getValue(e.name)
        assertEquals(ExerciseEffort.MODERATE,entry.effort)
        val log=entry.log(e,null)!!
        assertTrue(store.save(slot.copy(logs=listOf(log))))
        val persisted=store.sessions().single().logs.single()
        assertEquals(ExerciseEffort.MODERATE,persisted.effort)
        assertEquals(ExerciseEffort.MODERATE,ExerciseDraft.fromLog(persisted).effort)
        assertEquals(null,ExerciseDraft.fromJson(JSONObject("""{"rounds":[]}""")).effort)
        assertEquals(null,ExerciseEffort.parse("unknown"))
    }

    @Test fun performanceRequiresTwoDistinctComparableMeasuredSessionsAndExplicitEffort() {
        val today=LocalDate.parse("2026-12-24")
        val name=Workout.A.exercises.first().name
        val log=ExerciseLog(name,20.0,2,10,rounds=listOf(SetResult(1,10,20.0),SetResult(2,10,20.0)),effort=ExerciseEffort.LIGHT)
        fun session(offset:Long,record:ExerciseLog=log,full:Boolean=true)=Session(today.minusDays(offset),Workout.A,full,listOf(record))
        fun signal(vararg records:Session)=ExercisePerformance.signal(ExercisePerformance.history(records.toList(),name,today))
        assertEquals(PerformanceSignal.DISCUSS,signal(session(1),session(4)))
        assertEquals(null,signal(session(1),session(1,full=false)))
        assertEquals(null,signal(session(1),session(4,full=false)))
        assertEquals(null,signal(session(1),session(4,log.copy(rounds=emptyList()))))
        assertEquals(null,signal(session(1),session(4,log.copy(effort=null))))
        assertEquals(null,signal(session(1),session(29)))
        assertEquals(null,signal(session(-1),session(4)))
        assertEquals(PerformanceSignal.HOLD,signal(session(1,log.copy(effort=ExerciseEffort.HARD)),session(4)))
        assertEquals(PerformanceSignal.REVIEW,signal(session(1,log.copy(effort=null)),session(4,log.copy(effort=ExerciseEffort.PAIN))))
        assertEquals(null,signal(session(1,log.copy(effort=ExerciseEffort.MODERATE)),session(4,log.copy(effort=ExerciseEffort.PAIN))))
        val history=listOf(session(1,log.copy(effort=ExerciseEffort.PAIN)),session(4))
        val adaptation=CoachAdaptation.from(history,today,1,true)
        assertEquals(PerformanceSignal.REVIEW,adaptation.performance[name])
        assertTrue(CoachAdaptation.from(history,today,1,false).performance.isEmpty())
        val p=CoachProfile(39,1,2,0,45,false,false,listOf(CoachDay(0,"Academia")),mapOf("Academia" to CoachEngine.gearFor("Academia").toSet()),adaptation=adaptation)
        assertTrue(CoachEngine.available(p.copy(adaptation=CoachAdaptation()),"Academia").any{it.exercise.name==name})
        assertTrue(CoachEngine.available(p,"Academia").none{it.exercise.name==name})
    }

    @Test fun bioSelectionImportsOnlyChosenRowsAndConfirmedFields() {
        val store=TrainingStore(preferences(mutableMapOf()))
        val first=JSONObject("""{"date":"2026-12-19","source":"Unique Health · 05:56","weight":81.9,"fat":19,"muscle":61.8,"muscleUnit":"kg"}""")
        val second=JSONObject("""{"date":"2026-12-19","source":"Unique Health · 22:19","weight":82.1,"fat":0,"muscle":0,"muscleUnit":"kg"}""")
        val state=BioRecordSelection(BioRecordTools.newestFirst(listOf(first,second)))
        assertEquals(0,state.count)
        state.selectAll()
        assertEquals(2,state.count)
        state.clear()
        assertTrue(state.selectedRows().isEmpty())
        assertEquals("22:19",BioRecordTools.time(state.rows[0]))
        val amended=JSONObject(state.rows[1].toString()).apply{remove("muscle");remove("muscleUnit");remove("fat")}
        state.update(1,amended)
        state.select(1,true)
        assertEquals(1,store.importAssessments(state.selectedRows()))
        val saved=store.assessments().single()
        assertEquals(81.9,saved.number("weight"))
        assertTrue(saved.isNull("fat")&&saved.isNull("muscle")&&saved.isNull("muscleUnit"))
        assertEquals(1,store.importAssessments(listOf(first)))
        assertEquals(61.8,store.assessments().single().number("muscle"))
        assertEquals(1,store.importAssessments(listOf(second)))
        val newest=store.assessments().last()
        assertEquals("22:19",BioRecordTools.time(newest))
        assertTrue(newest.isNull("fat")&&newest.isNull("muscle")&&newest.isNull("muscleUnit"))
        assertEquals("Unique Health",BioRecordTools.source(newest))
    }

    @Test fun bioBatchDeleteUsesExactMeasurementsAndPreservesOtherData() {
        val raw=mutableMapOf("sessions" to """[{"date":"2026-12-19","sheet":"A","full":true}]""","controlGoals" to """{"weight":82}""",
            "last" to "18/12/2026","weight" to "82","waist" to "90")
        val store=TrainingStore(preferences(raw))
        val rows=listOf(
            JSONObject("""{"date":"2026-12-19","source":"Unique Health · 05:56","weight":81.9}"""),
            JSONObject("""{"date":"2026-12-19","source":"Unique Health · 22:19","weight":82.1}"""),
            JSONObject("""{"date":"2026-12-18","source":"Registro de medidas anterior","weight":82,"waist":90}"""))
        assertEquals(3,store.importAssessments(rows))
        assertEquals(3,store.assessments().size)
        val selected=store.assessments().filter{it.optString("source") in listOf("Unique Health · 05:56","Registro de medidas anterior")}
        assertEquals(null,store.deleteAssessments(selected+JSONObject("""{"date":"2026-12-20","weight":90}""")))
        assertEquals(3,store.assessments().size)
        assertEquals(2,store.deleteAssessments(selected))
        assertEquals(1,store.assessments().size)
        assertEquals("Unique Health · 22:19",store.assessments().single().optString("source"))
        assertEquals(null,store.legacyMeasures())
        assertEquals(1,store.sessions().size)
        assertEquals(82.0,store.controlGoals().number("weight"))
        assertEquals(0,store.deleteAssessments(emptyList()))
    }

    @Test fun bioEditCollisionDoesNotDeleteOtherMeasurementAndZeroCanBeComplemented() {
        val raw=mutableMapOf("bio" to """[{"date":"2026-12-19","source":"Excel · 06:05:13","weight":82,"fat":0,"muscle":0,"muscleUnit":"%"},
        {"date":"2026-12-19","source":"Excel · 20:15:20","weight":81.5}]""")
        val store=TrainingStore(preferences(raw))
        val a=store.assessments().first()
        val b=store.assessments().last()
        assertEquals("06:05:13",BioRecordTools.time(a))
        assertEquals(null,BioRecordTools.value(a,"muscle"))
        assertEquals(false,store.saveAssessment(JSONObject(a.toString()).put("source",b.optString("source")),a))
        assertEquals(2,store.assessments().size)
        val next=JSONObject("""{"date":"2026-12-19","source":"Excel · 06:05:13","weight":88,"fat":19,"muscle":61.8,"muscleUnit":"kg"}""")
        assertEquals(1,store.importAssessments(listOf(next)))
        assertEquals(0,store.importAssessments(listOf(next)))
        val result=store.assessments().first()
        assertEquals(82.0,result.number("weight"))
        assertEquals(19.0,result.number("fat"))
        assertEquals("kg",result.optString("muscleUnit"))
        assertEquals(61.8,result.number("muscle"))
    }

    @Test fun weeklyAdjustmentProtectsTodayFrozenSlotsDraftsAndEarlierPlans(){
        val start=LocalDate.of(2026,1,5)
        val today=start.plusWeeks(1)
        val name=Workout.A.exercises.first().name
        val sheet=RoutineSheet("Treino","Academia",30,listOf(PersonalItem(name,"2 séries de 8–12 repetições · sem falha","",5)),CoachEngine.catalog.first{it.exercise.name==name}.gear)
        val dates=listOf(start,start.plusDays(2),today,today.plusDays(2),today.plusDays(4))
        val profile=JSONObject().put("start",start.toString()).put("weeks",4).put("appliedDates",org.json.JSONArray(dates.map{it.toString()}))
        val raw=mutableMapOf("personalProfile" to profile.toString(),"personalPlans" to JSONObject(dates.associate{it.toString() to sheet.json()}).toString(),
            "scheduleOverrides" to JSONObject(dates.associate{it.toString() to "PERSONAL"}).toString(),
            "routineSnapshots" to JSONObject().put("${today.plusDays(2)}:PERSONAL:true",sheet.json()).toString())
        val store=TrainingStore(preferences(raw))
        val context=store.reviewContext(today)!!
        assertEquals(listOf(today.plusDays(4)),context.future.map{it.date})
        val proposal=CoachPeriodization.propose(context,2,false)
        val slot=Session(today.plusDays(4),Workout.PERSONAL,true)
        store.saveDraft(slot,WorkoutDraft())
        assertEquals(null,store.applyCoachReview(proposal,today))
        assertEquals(sheet.prescriptionForTest(),store.personalPrescription(slot.date,name))
        raw.remove("draft:${slot.date}:PERSONAL:true")
        val fresh=CoachPeriodization.propose(store.reviewContext(today)!!,2,false)
        assertEquals(1,store.applyCoachReview(fresh,today))
        assertTrue(store.personalPrescription(slot.date,name)!!.startsWith("1 série de"))
        assertEquals(sheet.prescriptionForTest(),store.personalPrescription(today,name))
        assertEquals(sheet.prescriptionForTest(),store.personalPrescription(start,name))
        assertEquals(sheet.prescriptionForTest(),store.personalPrescription(today.plusDays(2),name))
        assertTrue(store.hasCoachReview(context.window))
        assertEquals(1,store.coachReviews().size)
        assertEquals(null,store.applyCoachReview(fresh,today))
    }

    private fun RoutineSheet.prescriptionForTest()=items.single().prescription

    @Test fun weeklyExtensionOnlySchedulesFreeFutureDaysAndRestPreservesOverrides(){
        val start=LocalDate.of(2026,1,5)
        val today=start.plusWeeks(1)
        val name=Workout.A.exercises.first().name
        val sheet=RoutineSheet("Treino","Academia",30,listOf(PersonalItem(name,"2 séries de 8–12 repetições · sem falha","",5)),CoachEngine.catalog.first{it.exercise.name==name}.gear)
        val dates=listOf(start,start.plusDays(2),start.plusDays(4))
        val manual=today.plusDays(4)
        val profile=JSONObject().put("start",start.toString()).put("weeks",1).put("appliedDates",org.json.JSONArray(dates.map{it.toString()}))
        val raw=mutableMapOf("personalProfile" to profile.toString(),"personalPlans" to JSONObject(dates.associate{it.toString() to sheet.json()}).toString(),
            "scheduleOverrides" to JSONObject(dates.associate{it.toString() to "PERSONAL"}).put(manual.toString(),"B").toString())
        val store=TrainingStore(preferences(raw))
        val context=store.reviewContext(today)!!
        assertTrue(context.window.extension)
        assertEquals(listOf(today.plusDays(2)),context.future.map{it.date})
        assertFalse(context.extensionRest.contains(manual))
        val proposal=CoachPeriodization.propose(context,1,false)
        assertEquals(1,store.applyCoachReview(proposal,today))
        assertEquals(Workout.PERSONAL,store.planned(today.plusDays(2)))
        assertEquals(Workout.B,store.planned(manual))
        assertEquals(null,store.planned(today.plusDays(1)))
        assertEquals(sheet.prescriptionForTest(),store.personalPrescription(start,name))
        assertEquals(4,store.objectPref("personalProfile").optJSONArray("appliedDates")!!.length())
    }

    private fun preferences(data: MutableMap<String, String>): SharedPreferences {
        fun editor(): SharedPreferences.Editor = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(SharedPreferences.Editor::class.java)
        ) { instance, method, args ->
            when (method.name) {
                "putString" -> instance.also { data[args[0] as String] = args[1] as String }
                "remove" -> instance.also { data.remove(args[0] as String) }
                "commit" -> true
                "apply" -> null
                else -> error(method.name)
            }
        } as SharedPreferences.Editor

        return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
            when (method.name) {
                "getString" -> data[args[0] as String] ?: args[1]
                "edit" -> editor()
                else -> error(method.name)
            }
        } as SharedPreferences
    }
}


