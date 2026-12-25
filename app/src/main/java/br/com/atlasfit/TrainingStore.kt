package br.com.atlasfit

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class ExerciseLog(
    val name: String,
    val load: Double? = null,
    val sets: Int? = null,
    val reps: Int? = null,
    val minutes: Int? = null,
    val rounds: List<SetResult> = emptyList(),
    val effort: ExerciseEffort? = null
) {
    fun json() = JSONObject().put("name", name).put("load", load).put("sets", sets)
        .put("reps", reps).put("minutes", minutes).put("rounds", JSONArray(rounds.map(SetResult::json))).put("effort", effort?.name)
}

internal data class Session(
    val date: LocalDate,
    val workout: Workout,
    val full: Boolean,
    val logs: List<ExerciseLog> = emptyList(),
    val durationSeconds: Long? = null
) {
    fun json() = JSONObject().put("date", date.toString()).put("sheet", workout.name)
        .put("full", full).put("logs", JSONArray(logs.map(ExerciseLog::json)))
        .put("duration", durationSeconds)

    fun sameSlot(other: Session): Boolean =
        date == other.date && workout == other.workout && full == other.full
}

internal class TrainingStore(private val prefs: SharedPreferences) {
    fun sessions(): List<Session> = records("sessions").mapNotNull { row ->
        val date = row.optString("date").localDate() ?: return@mapNotNull null
        val workout = Workout.entries.find { it.name == row.optString("sheet") }
            ?: return@mapNotNull null
        val logs = row.optJSONArray("logs")?.objects().orEmpty().map { item ->
            ExerciseLog(item.optString("name"), item.number("load"), item.number("sets")?.toInt(),
                item.number("reps")?.toInt(), item.number("minutes")?.toInt(),
                item.optJSONArray("rounds")?.objects().orEmpty().map(SetResult::fromJson), ExerciseEffort.parse(item.optString("effort")))
        }
        Session(date, workout, row.optBoolean("full"), logs, row.number("duration")?.toLong())
    }.sortedByDescending { it.date }

    fun save(session: Session): Boolean {
        val rows = records("sessions").filterNot { row ->
            row.optString("date") == session.date.toString() &&
                row.optString("sheet") == session.workout.name && row.optBoolean("full") == session.full
        }
        return prefs.edit().putString("sessions", JSONArray(rows + session.json()).toString())
            .remove(draftKey(session)).commit()
    }

    fun draft(slot: Session): WorkoutDraft? = runCatching {
        prefs.getString(draftKey(slot), null)?.let { WorkoutDraft.fromJson(JSONObject(it)) }
    }.getOrNull()

    fun saveDraft(slot: Session, draft: WorkoutDraft) {
        prefs.edit().putString(draftKey(slot), draft.json().toString()).apply()
    }

    private fun draftKey(slot: Session) = "draft:${slot.date}:${slot.workout.name}:${slot.full}"

    fun legacyLoad(workout: Workout, exercise: Exercise): String =
        prefs.getString("${workout.name}-${exercise.name}", "").orEmpty()

    fun legacyMeasures(): JSONObject? {
        val rawDate = prefs.getString("last", null) ?: return null
        val date = runCatching { LocalDate.parse(rawDate, DateTimeFormatter.ofPattern("dd/MM/uuuu")) }
            .getOrNull() ?: return null
        val weight = prefs.getString("weight", null)?.decimal()?.takeIf { it > 0 }
        val waist = prefs.getString("waist", null)?.decimal()?.takeIf { it > 0 }
        if (weight == null && waist == null) return null
        return JSONObject().put("date", date.toString()).put("source", "Registro de medidas anterior")
            .put("weight", weight).put("waist", waist)
    }

    fun assessments(): List<JSONObject> {
        val rows = records("bio").filter { it.optString("date").localDate() != null }
        val old = legacyMeasures()?.takeUnless { legacy -> rows.any { sameAssessment(it, legacy) } }
        return (rows + listOfNotNull(old)).sortedWith(compareBy<JSONObject>{it.optString("date")}.thenBy{BioRecordTools.time(it).orEmpty()})
    }

    fun saveAssessment(assessment: JSONObject, previous: JSONObject?): Boolean {
        val rows=records("bio").toMutableList()
        val legacy=legacyMeasures()
        val oldIndex=previous?.let{snapshot->rows.indexOfFirst{it.toString()==snapshot.toString()}}?:-1
        val editingLegacy=previous!=null&&oldIndex<0&&legacy?.toString()==previous.toString()
        if(previous!=null&&oldIndex<0&&!editingLegacy)return false
        if(rows.indices.any{it!=oldIndex&&sameAssessment(rows[it],assessment)})return false
        if(legacy!=null&&!editingLegacy&&sameAssessment(legacy,assessment)&&
            (oldIndex<0||!sameAssessment(legacy,rows[oldIndex])))return false
        val removeLegacy=editingLegacy||(oldIndex>=0&&legacy!=null&&sameAssessment(legacy,rows[oldIndex]))
        if(oldIndex>=0)rows[oldIndex]=assessment else rows.add(assessment)
        val editor=prefs.edit().putString("bio",JSONArray(rows).toString())
        if(removeLegacy)editor.remove("last").remove("weight").remove("waist")
        return editor.commit()
    }

    /** Delete exact snapshots in one commit. Never delete all measurements from the same date. */
    fun deleteAssessments(selected: List<JSONObject>): Int? {
        if (selected.isEmpty()) return 0
        val rows = records("bio").toMutableList()
        val legacy = legacyMeasures()
        var removeLegacy = false
        for (entry in selected) {
            val match = rows.indexOfFirst { it.toString() == entry.toString() }
            if (match >= 0) {
                val removed = rows.removeAt(match)
                // A legacy mirror hidden by this record must not reappear after deletion.
                if (legacy != null && sameAssessment(legacy, removed)) removeLegacy = true
            } else if (!removeLegacy && legacy?.toString() == entry.toString()) {
                removeLegacy = true
            } else return null // stale selection: no write, ask the user to refresh
        }
        val editor = prefs.edit().putString("bio", JSONArray(rows).toString())
        if (removeLegacy) editor.remove("last").remove("weight").remove("waist")
        return if (editor.commit()) selected.size else null
    }

    fun importAssessments(incoming: List<JSONObject>): Int? {
        val rows = records("bio").toMutableList()
        var added = 0
        for (candidate in incoming) {
            val assessment = BioRecordTools.withoutPlaceholders(candidate)
            if (assessment.keys().asSequence().none { it !in setOf("date","source") && !it.endsWith("Unit") && assessment.number(it)!=null }) continue
            val match = rows.indexOfFirst { sameAssessment(it, assessment) }
            if (match >= 0 && BioRecordTools.time(assessment)!=null) {
                val existing = rows[match]
                val merged = JSONObject(existing.toString())
                var changed = false
                for (key in assessment.keys().asSequence()) {
                    val missing=existing.isNull(key)||existing.number(key)?.let{BioRecordTools.placeholder(key,it)}==true
                    if (key in setOf("date", "source") || key.endsWith("Unit") || !missing || assessment.isNull(key)) continue
                    val value = assessment.number(key) ?: continue
                    merged.put(key, value)
                    if (assessment.has(key+"Unit")) merged.put(key+"Unit", assessment.optString(key+"Unit")) else merged.remove(key+"Unit")
                    changed = true
                }
                if (changed) { rows[match] = merged; added++ }
                continue
            }
            if (rows.any {
                sameAssessment(it, assessment) ||
                    (it.optString("date") == assessment.optString("date") &&
                        it.optString("source").isBlank() &&
                        (assessment.number("weight")!=null||assessment.number("fat")!=null) &&
                        it.number("weight") == assessment.number("weight") &&
                        it.number("fat") == assessment.number("fat"))
            }) continue
            rows.add(assessment)
            added++
        }
        return if (added == 0 || write("bio", rows)) added else null
    }

    fun controlGoals(): JSONObject = runCatching { JSONObject(prefs.getString("controlGoals", "{}") ?: "{}") }.getOrDefault(JSONObject())
    fun saveControlGoals(goals: JSONObject): Boolean = prefs.edit().putString("controlGoals", goals.toString()).commit()
    fun dailyControls(): List<JSONObject> = records("dailyControl").filter { it.optString("date").localDate() != null }.sortedByDescending { it.optString("date") }
    fun saveDailyControl(entry: JSONObject): Boolean = write("dailyControl", dailyControls().filterNot { it.optString("date") == entry.optString("date") } + entry)
    fun backup(): JSONObject = JSONObject().apply { prefs.all.forEach { (key, value) -> if (value is String) put(key, value) } }
    fun hasStrength(session:Session): Boolean = if(session.logs.isEmpty())session.workout in TrainingPlan.gym else session.logs.any { log -> ExerciseGuides.exercises.any { it.name==log.name && !it.timed } }
    fun hasCardio(session:Session): Boolean = if(session.logs.isEmpty())session.workout in listOf(Workout.CARDIO,Workout.PESOS) else session.logs.any { log -> ExerciseGuides.exercises.any { it.name==log.name && it.cardio } }
    fun plannedCounts(start:LocalDate,days:Int):Pair<Int,Int> {
        var strength=0;var cardio=0
        for(offset in 0 until days) {
            val date=start.plusDays(offset.toLong());val workout=planned(date)
            if(workout!=null){
                val items=items(Session(date,workout,workout==Workout.PERSONAL||workout==TrainingPlan.complete(date)))
                if(items.any{!it.timed})strength++
                if(items.any{it.cardio})cardio++
            }
        }
        return strength to cardio
    }
    fun saveCoachEndpoint(url:String):Boolean=prefs.edit().putString("coachSettings",JSONObject().put("endpoint",url).toString()).commit()
    fun homeName():String = objectPref("workoutNames").optString("home").trim().ifBlank { "Treino em casa" }
    fun renameHome(name:String):Boolean = prefs.edit().putString("workoutNames",JSONObject().put("home",name.trim().take(40).ifBlank { "Treino em casa" }).toString()).commit()
    fun workoutTitle(workout:Workout,full:Boolean,date:LocalDate):String = when(workout) {
        Workout.CARDIO -> if(objectPref("routineTemplates").has(templateKey(Session(date,workout,full))))sheet(Session(date,workout,full)).title else homeName()+" · cardio"
        Workout.PESOS -> if(objectPref("routineTemplates").has(templateKey(Session(date,workout,full))))sheet(Session(date,workout,full)).title else homeName()+" · cardio e pesos"
        Workout.PERSONAL -> sheet(Session(date,workout,full)).title
        else -> sheet(Session(date,workout,full)).title
    }
    fun personalPlan(date: LocalDate): JSONObject? = objectPref("personalPlans").optJSONObject(date.toString())
    private fun templateKey(slot:Session)="${slot.workout.name}:${slot.full}"
    private fun slotPlanKey(slot:Session)="${slot.date}:${templateKey(slot)}"
    fun sheetTemplate(slot:Session):RoutineSheet =
        objectPref("routineTemplates").optJSONObject(templateKey(slot))?.let{RoutineSheet.fromJson(it)}?:RoutineSheet.default(slot)
    fun sheet(slot:Session):RoutineSheet {
        val frozen=objectPref("routineSnapshots").optJSONObject(slotPlanKey(slot))?.let{RoutineSheet.fromJson(it)}
        if(frozen!=null)return frozen
        val historic=sessions().firstOrNull(slot::sameSlot)
        val draft=draft(slot)
        if(slot.workout==Workout.PERSONAL){
            val p=objectPref("personalProfile")
            val base=personalPlan(slot.date)?.let{RoutineSheet.fromJson(it,p.optInt("minutes",30),"Casa")}
                ?:RoutineSheet("Treino personalizado","Casa",30,emptyList())
            val extra=(historic?.logs.orEmpty().map{it.name}+draft?.exercises.orEmpty().keys).filter{name->base.items.none{it.name==name}}.distinct()
                .mapNotNull{name->ExerciseGuides.exercises.firstOrNull{it.name==name}?.let{ex->RoutineSheet.fallbackItem(ex)}}
            return base.copy(items=base.items+extra)
        }
        // Existing records and in-flight drafts from older versions keep their original items.
        val base=if(historic!=null||draft!=null)RoutineSheet.default(slot) else sheetTemplate(slot)
        val extra=(historic?.logs.orEmpty().map{it.name}+draft?.exercises.orEmpty().keys).filter{name->base.items.none{it.name==name}}.distinct()
            .mapNotNull{name->ExerciseGuides.exercises.firstOrNull{it.name==name}?.let{ex->RoutineSheet.fallbackItem(ex)}}
        return base.copy(items=base.items+extra)
    }
    fun freezeSheet(slot:Session):Boolean {
        val snapshots=objectPref("routineSnapshots")
        val key=slotPlanKey(slot)
        if(snapshots.has(key))return true
        val selected=sheet(slot)
        if(selected.items.isEmpty())return false
        snapshots.put(key,selected.json())
        return prefs.edit().putString("routineSnapshots",snapshots.toString()).commit()
    }
    fun saveSheetTemplate(slot:Session,sheet:RoutineSheet):Boolean {
        if(slot.workout==Workout.PERSONAL||!sheet.valid())return false
        val templates=objectPref("routineTemplates").put(templateKey(slot),sheet.json())
        return prefs.edit().putString("routineTemplates",templates.toString()).commit()
    }
    fun saveDatedSheet(date:LocalDate,sheet:RoutineSheet,newPlan:Boolean=false):Boolean {
        if(date<LocalDate.now()||!sheet.valid()||sessions().any{it.date==date}||Workout.entries.any{w->listOf(true,false).any{full->draft(Session(date,w,full))!=null}})return false
        if(!newPlan&&personalPlan(date)==null)return false
        val plans=objectPref("personalPlans").put(date.toString(),sheet.json())
        val overrides=objectPref("scheduleOverrides").put(date.toString(),"PERSONAL")
        return prefs.edit().putString("personalPlans",plans.toString()).putString("scheduleOverrides",overrides.toString()).commit()
    }
    fun upcomingSheets(start:LocalDate,end:LocalDate):List<Pair<LocalDate,RoutineSheet>> {
        return objectPref("personalPlans").keys().asSequence().mapNotNull{it.localDate()}.filter{it in start..end&&planned(it)==Workout.PERSONAL}
            .sorted().mapNotNull{date->personalPlan(date)?.let{RoutineSheet.fromJson(it,objectPref("personalProfile").optInt("minutes",30),"Casa")}?.let{date to it}}.toList()
    }
    fun items(slot: Session): List<Exercise> =
        sheet(slot).items.mapNotNull{item->ExerciseGuides.exercises.firstOrNull{it.name==item.name}}
    fun personalPrescription(date: LocalDate, name: String): String? = sheet(Session(date,Workout.PERSONAL,true)).items.firstOrNull{it.name==name}?.prescription
    fun savePersonalWeek(start: LocalDate, plans: List<PersonalDay>, profile: JSONObject): Int? = savePersonalWeeks(start,plans,profile,1)
    fun savePersonalWeeks(start: LocalDate, plans: List<PersonalDay>, profile: JSONObject,weeks:Int): Int? {
        require(weeks in 1..4)
        val snapshots = objectPref("personalPlans"); val agenda = objectPref("scheduleOverrides")
        var count = 0
        val scheduled=mutableListOf<String>()
        for (offset in 0 until weeks*7) {
            val date = start.plusDays(offset.toLong()); val key = date.toString()
            if (date < LocalDate.now() || sessions().any { it.date == date } || Workout.entries.any { w -> listOf(true,false).any { full -> draft(Session(date,w,full)) != null } }) continue
            val plan = plans.firstOrNull { it.offset == offset%7 }
            if (plan == null) agenda.put(key,"REST") else { snapshots.put(key,plan.json().put("equipment",JSONArray(SheetProfile.equipment(profile,plan.location).toList()))); agenda.put(key,"PERSONAL");scheduled.add(key) }
            count++
        }
        if(scheduled.isEmpty())return 0
        val confirmed=JSONObject(profile.toString()).put("confirmedAt",LocalDate.now().toString()).put("coachCycleId",java.util.UUID.randomUUID().toString()).put("appliedDates",JSONArray(scheduled))
        return if(prefs.edit().putString("personalPlans",snapshots.toString()).putString("scheduleOverrides",agenda.toString()).putString("personalProfile",confirmed.toString()).commit()) count else null
    }
    private fun reviewProtected(date:LocalDate,logged:Set<LocalDate>,frozen:JSONObject):Boolean =
        date in logged || frozen.keys().asSequence().any{it.startsWith("$date:")} ||
            Workout.entries.any{w->listOf(true,false).any{full->prefs.getString(draftKey(Session(date,w,full)),null)!=null}}

    fun reviewContext(today:LocalDate=LocalDate.now()):ReviewContext? {
        val profile=objectPref("personalProfile")
        val window=ReviewWindow.from(profile,today)?:return null
        val applied=profile.optJSONArray("appliedDates")?.let{a->(0 until a.length()).mapNotNull{a.optString(it).localDate()}.toSet()}.orEmpty()
        val plans=objectPref("personalPlans")
        val agenda=objectPref("scheduleOverrides")
        val frozen=objectPref("routineSnapshots")
        val allSessions=sessions()
        val logged=allSessions.map{it.date}.toSet()
        val past=applied.filter{it<=window.end&&it>=window.end.minusDays(27)&&planned(it)==Workout.PERSONAL}
            .sorted().mapNotNull{date->
                val raw=frozen.optJSONObject(slotPlanKey(Session(date,Workout.PERSONAL,true)))?:plans.optJSONObject(date.toString())
                raw?.let{RoutineSheet.fromJson(it,profile.optInt("minutes",30),"Casa")}?.let{DatedRoutine(date,it)}
            }
        val future=mutableListOf<ReviewSlot>();val rest=mutableListOf<LocalDate>()
        var skipped=0
        val previous=if(window.extension)past.filter{it.date in window.start..window.end}.associateBy{java.time.temporal.ChronoUnit.DAYS.between(window.start,it.date).toInt()}else emptyMap()
        for(offset in 0..6){
            val date=window.target.plusDays(offset.toLong());val key=date.toString()
            val raw=plans.optJSONObject(key)
            val override=agenda.optString(key).takeIf{agenda.has(key)}
            val existing=if(window.extension)previous[offset]?.sheet else if(date in applied&&planned(date)==Workout.PERSONAL)
                raw?.let{RoutineSheet.fromJson(it,profile.optInt("minutes",30),"Casa")} else null
            val locked=date<=today||reviewProtected(date,logged,frozen)
            if(existing!=null){
                if(locked||!existing.valid()||window.extension&&(raw!=null||override!=null)){skipped++;continue}
                future.add(ReviewSlot(date,existing,raw?.toString(),override))
            }else if(window.extension&&offset !in previous&&date>today&&!locked&&raw==null&&override==null)rest.add(date)
        }
        return ReviewContext(window,today,profile,past,future,rest,skipped,allSessions,
            if(profile.optBoolean("useBio",false))CoachBio.from(assessments(),today)else CoachBio())
    }

    fun coachReviews():List<JSONObject> = objectPref("coachReviews").let{obj->obj.keys().asSequence().mapNotNull{obj.optJSONObject(it)}.sortedByDescending{it.optString("acceptedAt")+it.optString("start")}.toList()}
    fun hasCoachReview(window:ReviewWindow):Boolean=objectPref("coachReviews").has(window.id)

    /** Apply a reviewed week atomically and only to unchanged, future, unlocked dates. */
    fun applyCoachReview(proposal:ReviewProposal,today:LocalDate=LocalDate.now()):Int? {
        val context=proposal.context
        if(context.today!=today||context.future.isEmpty()||hasCoachReview(context.window))return null
        val current=reviewContext(today)?:return null
        if(current.window!=context.window||current.profile.toString()!=context.profile.toString()||
            current.future!=context.future||current.extensionRest!=context.extensionRest||current.past!=context.past||
            current.sessions!=context.sessions||current.bio!=context.bio)return null
        if(proposal.changes.map{it.slot}!=context.future.sortedBy{it.date})return null
        if(proposal.changes.any{change->change.after?.let{sheet->
                !sheet.valid()||sheet.location!=change.slot.sheet.location||sheet.equipment!=change.slot.sheet.equipment||
                    sheet.title!=change.slot.sheet.title||sheet.targetMinutes!=change.slot.sheet.targetMinutes||
                    sheet.estimate>change.slot.sheet.estimate||sheet.items.any{item->change.slot.sheet.items.none{it.name==item.name}}
            }==true})return null
        val plans=objectPref("personalPlans");val agenda=objectPref("scheduleOverrides")
        val profile=JSONObject(current.profile.toString());val reviews=objectPref("coachReviews")
        val ids=profile.optJSONArray("appliedDates")?.let{a->(0 until a.length()).map{a.optString(it)}.toMutableSet()}?:mutableSetOf()
        var count=0
        for(change in proposal.changes){
            val key=change.slot.date.toString()
            if(change.after==null){
                agenda.put(key,"REST")
                count++
            }else if(context.window.extension||change.after!=change.slot.sheet){
                plans.put(key,change.after.json());agenda.put(key,"PERSONAL")
                ids.add(key);count++
            }
        }
        for(date in context.extensionRest){
            agenda.put(date.toString(),"REST")
        }
        profile.put("appliedDates",JSONArray(ids.sorted())).put("lastReviewDate",today.toString())
        reviews.put(context.window.id,proposal.json())
        return if(prefs.edit().putString("personalPlans",plans.toString()).putString("scheduleOverrides",agenda.toString())
            .putString("personalProfile",profile.toString()).putString("coachReviews",reviews.toString()).commit())count else null
    }

    fun planned(date: LocalDate): Workout? {
        val override = objectPref("scheduleOverrides").optString(date.toString())
        return if (override == "REST") null else if (override == "PERSONAL" && personalPlan(date) == null) null else Workout.entries.find { it.name == override } ?: TrainingPlan.planned(date)
    }
    fun setPlan(date: LocalDate, value: String): Boolean {
        val obj = objectPref("scheduleOverrides")
        if (value == "DEFAULT") obj.remove(date.toString()) else obj.put(date.toString(), value)
        return prefs.edit().putString("scheduleOverrides", obj.toString()).commit()
    }
    fun objectPref(key: String): JSONObject = runCatching { JSONObject(prefs.getString(key, "{}") ?: "{}") }.getOrDefault(JSONObject())
    fun restoreMissing(backup: JSONObject): Int? {
        val editor = prefs.edit()
        var count = 0
        val arrays = setOf("sessions", "bio", "dailyControl")
        val objects = setOf("controlGoals", "scheduleOverrides", "personalPlans", "personalProfile", "workoutNames", "routineTemplates", "routineSnapshots", "coachSettings", "coachReviews")
        for (key in backup.keys()) {
            val incoming = backup.opt(key) as? String ?: continue
            if (key !in arrays && key !in objects && key !in setOf("last","weight","waist") &&
                !key.startsWith("draft:") && !key.matches(Regex("[ABC]-.*"))) continue
            if (key in arrays) {
                val newRows = runCatching { JSONArray(incoming).objects() }.getOrElse { return null }
                val oldRaw = prefs.getString(key, "[]") ?: "[]"
                val oldRows = runCatching { JSONArray(oldRaw).objects() }.getOrElse { return null }
                val (merged, added) = mergeRecords(key, oldRows, newRows)
                if (added > 0) { editor.putString(key, JSONArray(merged).toString()); count += added }
            } else if (key in objects) {
                val obj = runCatching { JSONObject(incoming) }.getOrElse { return null }
                val old = objectPref(key)
                var added = 0
                for (field in obj.keys()) if (!old.has(field)) { old.put(field,obj.get(field)); added++ }
                if (added > 0) { editor.putString(key,old.toString()); count += added }
            } else if (prefs.getString(key,null) == null) {
                editor.putString(key,incoming); count++
            }
        }
        return if (editor.commit()) count else null
    }

    private fun sameAssessment(a: JSONObject, b: JSONObject): Boolean =
        a.optString("date") == b.optString("date") &&
            a.optString("source").trim().equals(b.optString("source").trim(), ignoreCase = true)

    private fun records(key: String): List<JSONObject> =
        runCatching { JSONArray(prefs.getString(key, "[]")).objects() }.getOrDefault(emptyList())

    private fun write(key: String, records: List<JSONObject>): Boolean =
        prefs.edit().putString(key, JSONArray(records).toString()).commit()
}

internal fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull(::optJSONObject)

internal fun JSONObject.number(key: String): Double? = optDouble(key).takeIf(Double::isFinite)

/** Existing values win conflicts; missing rows and missing fields are recovered. */
internal fun mergeRecords(key: String, current: List<JSONObject>, incoming: List<JSONObject>): Pair<List<JSONObject>, Int> {
    fun identity(row: JSONObject): String? {
        val date = row.optString("date").localDate() ?: return null
        return when (key) {
            "sessions" -> {
                val sheet = row.optString("sheet")
                if (Workout.entries.none { it.name == sheet }) null else "$date|$sheet|${row.optBoolean("full")}"
            }
            "bio" -> "$date|${row.optString("source").trim().lowercase(java.util.Locale.ROOT)}"
            "dailyControl" -> date.toString()
            else -> null
        }
    }
    val rows = current.map { JSONObject(it.toString()) }.toMutableList()
    var changes = 0
    for (entry in incoming) {
        val id = identity(entry) ?: continue
        val match = rows.indexOfFirst { identity(it) == id }
        if (match < 0) { rows.add(JSONObject(entry.toString())); changes++; continue }
        val existing = rows[match]
        var changed = false
        for (field in entry.keys()) {
            // A measurement and its unit are inseparable; keep the local unit on conflicts.
            if (field.endsWith("Unit")) continue
            if (existing.isNull(field) && !entry.isNull(field)) {
                existing.put(field,entry.get(field))
                if (key == "bio") {
                    val unitKey = field + "Unit"
                    if (!entry.isNull(unitKey)) existing.put(unitKey,entry.get(unitKey))
                    else existing.remove(unitKey)
                }
                changed = true
            }
        }
        // Legacy attendance may have no exercise details; restore them only if local details are empty.
        if (key == "sessions" && (existing.optJSONArray("logs")?.length() ?: 0) == 0 &&
            (entry.optJSONArray("logs")?.length() ?: 0) > 0) {
            existing.put("logs",entry.getJSONArray("logs"))
            changed = true
        }
        if (changed) changes++
    }
    return rows to changes
}



