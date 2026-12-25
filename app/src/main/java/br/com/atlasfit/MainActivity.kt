package br.com.atlasfit

import android.app.Activity
import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val ptBr = Locale.forLanguageTag("pt-BR")
internal val backgroundColor = Color.rgb(10, 16, 25)
internal val panelColor = Color.rgb(22, 32, 45)
internal val accentColor = Color.rgb(199, 255, 74)
internal val mutedColor = Color.rgb(170, 183, 199)
internal val successColor = Color.rgb(108, 229, 189)
internal val outlineColor = Color.rgb(43, 56, 73)
internal fun LocalDate.br(): String = format(DateTimeFormatter.ofPattern("dd/MM/uuuu", ptBr))
internal fun Double.br(): String = java.text.NumberFormat.getNumberInstance(ptBr).apply {
    isGroupingUsed = false
    maximumFractionDigits = 8
}.format(this)

class MainActivity : Activity() {
    internal val store by lazy { TrainingStore(getSharedPreferences("atlas_fit", MODE_PRIVATE)) }
    private val bio by lazy { BioScreen(this) }
    private val control by lazy { ControlScreen(this) }
    private val insights by lazy { InsightsScreen(this) }
    private val planner by lazy { PersonalPlannerScreen(this) }
    private val periodization by lazy { CoachReviewScreen(this) }
    internal fun openPeriodization(){periodization.show()}
    private val analytics by lazy { StronghiReport(this) }
    private val fuel by lazy { StronghiEducation(this) }
    internal fun openCoach() { planner.show() }
    internal fun openSettings(){settings()}
    internal fun openBio(){bio.show()}
    internal fun openFuel(goal:Int? = null) { fuel.show(goal) }
    internal fun openAnalytics() { analytics.show() }
    private val training by lazy { ExerciseScreens(this) }
    private val editor by lazy { RoutineEditor(this) }
    internal fun previewExercise(name:String,returnTo:()->Unit){ExerciseGuides.exercises.firstOrNull{it.name==name}?.let{training.guide(it,returnTo)}}
    internal fun editWorkout(slot:Session,returnTo:()->Unit){editor.edit(slot,slot.workout!=Workout.PERSONAL,returnTo)}
    internal fun openConfirmedPlan(){confirmedPlan()}
    private lateinit var content: LinearLayout
    private var back: (() -> Unit)? = null
    private var reportDays = 30
    private var currentPage = "dashboard"
    private var calendarWeek: LocalDate? = null
    private var calendarDay: LocalDate? = null
    internal fun openCalendar(date:LocalDate){calendarWeek=TrainingPlan.monday(date);calendarDay=date;calendar()}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        reportDays = savedInstanceState?.getInt("reportDays", 30) ?: 30
        calendarWeek = savedInstanceState?.getString("week")?.localDate()
        when (savedInstanceState?.getString("page")) {
            "calendar" -> calendar()
            "library" -> training.library()
            "report" -> report()
            "bio" -> bio.show()
            "control", "dailyControl" -> control.show()
            "insights", "photos" -> insights.show()
            "home" -> home()
            "planner" -> planner.show()
            "settings" -> settings()
            "confirmedPlan" -> confirmedPlan()
            "periodization" -> periodization.show()
            "mySheets","sheetEditor" -> home()
            "analytics" -> analytics.show()
            "fuel" -> fuel.show()
            else -> dashboard()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("page", currentPage)
        outState.putInt("reportDays", reportDays)
        outState.putString("week", calendarWeek?.toString())
    }

    @Deprecated("Handles back on API 26–32 and legacy back dispatch on newer Android versions.")
    override fun onBackPressed() {
        back?.invoke() ?: super.onBackPressed()
    }

    internal fun screen(page: String, title: String, onBack: (() -> Unit)? = ::dashboard): LinearLayout {
        currentPage = page
        back = onBack
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
            if (Build.VERSION.SDK_INT < 30) fitsSystemWindows = true
        }
        if (Build.VERSION.SDK_INT >= 30) {
            shell.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val keyboard = insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard.bottom))
                WindowInsets.CONSUMED
            }
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(24))
            descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
            isFocusableInTouchMode = true
        }
        shell.addView(ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(content)
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        val navigation = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = surface(panelColor, 26, outlineColor)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val selected = when (page) {
            "workout", "exercise" -> "home"
            "guide", "library", "session", "report", "mySheets", "sheetEditor" -> "home"
            "planner", "confirmedPlan", "periodization" -> "settings"
            "bioForm" -> "bio"
            "dailyControl" -> "control"
            "insights", "photos", "analytics", "fuel" -> "dashboard"
            else -> page
        }
        val tabs = listOf(
            Triple("dashboard", "Início", ::dashboard),
            Triple("home", "Treino", ::home),
            Triple("calendar", "Agenda", ::calendar),
            Triple("bio", "Evolução", bio::show),
            Triple("control", "Diário", control::show),
            Triple("settings", "Ajustes", ::settings)
        )
        tabs.forEach { (key, name, action) ->
            val active = key == selected
            val color = if (active) accentColor else mutedColor
            navigation.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                if (active) background = surface(0xff2b3c29.toInt(), 20)
                isSelected = active
                contentDescription = name
                isFocusable = true
                if(key=="settings")addView(TextView(this@MainActivity).apply{text="⚙";setTextColor(color);textSize=21f;gravity=Gravity.CENTER},LinearLayout.LayoutParams(dp(23),dp(23)))
                else addView(TabIcon(this@MainActivity, key, color), LinearLayout.LayoutParams(dp(23), dp(23)))
                addView(TextView(this@MainActivity).apply {
                    text = name
                    setTextColor(color)
                    textSize = 10f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, dp(56), 1f))
        }
        shell.addView(navigation, LinearLayout.LayoutParams(-1, dp(64)).apply {
            setMargins(dp(12), dp(4), dp(12), dp(6))
        })
        setContentView(shell)
        val mast = row(content).apply { gravity = Gravity.CENTER_VERTICAL }
        if (page in setOf("workout", "exercise", "guide", "session", "bioForm", "dailyControl", "insights", "photos","sheetEditor","confirmedPlan","mySheets","planner","periodization") && onBack != null) {
            button(mast, "Voltar", compact = true, action = onBack).contentDescription = "Voltar"
        }
        val brand = BrandMark(this).apply {
            contentDescription="Símbolo STRONGHI"
            background=surface(backgroundColor,12,outlineColor)
        }
        mast.addView(brand, LinearLayout.LayoutParams(dp(38),dp(38)).apply { marginEnd=dp(10) })
        val brandText=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        mast.addView(brandText,LinearLayout.LayoutParams(0,-2,1f))
        line(brandText,"STRONGHI",16,bold=true).apply { letterSpacing=.09f; setPadding(0,0,0,0) }
        line(brandText,"HEALTH · STRENGTH · PERFORMANCE",8,accentColor).apply { letterSpacing=.1f; setPadding(0,0,0,0) }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        line(mast, "v$version", 11, mutedColor).apply {
            background=surface(panelColor,10,outlineColor); setPadding(dp(8),dp(5),dp(8),dp(5))
        }
        line(content, title, if (page in setOf("exercise", "guide")) 26 else 30, bold = true).apply {
            typeface=Typeface.create("sans-serif-black",Typeface.NORMAL)
            setPadding(0,dp(20),0,dp(8))
        }
        content.requestFocus()
        return content
    }

    private fun dashboard() {
        val page = screen("dashboard", "Sua evolução", null)
        line(page,"Sua força. Sua melhor versão.",15,mutedColor)
        line(page,LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd 'de' MMMM",ptBr)),13,mutedColor)
        val today=LocalDate.now()
        val planned=store.planned(today)
        val hero=card(page,highlighted=true)
        line(hero,"FOCO DE HOJE",11,accentColor,bold=true).letterSpacing=.12f
        line(hero,planned?.let { store.workoutTitle(it,it==TrainingPlan.complete(today)||it==Workout.PERSONAL,today) } ?: "Dia de recuperação",24,bold=true)
        line(hero,"Consistência acima da pressa.",14,mutedColor)
        val actions=row(hero)
        button(actions,"Treinar",weighted=true,primary=true,action=::home)
        button(actions,"Registrar dia",weighted=true,action=control::registerToday)
        val reviewProfile=store.objectPref("personalProfile")
        val anchor=reviewProfile.optString("start").localDate()
        if(anchor!=null&&reviewProfile.optJSONArray("appliedDates")!=null){
            val week=ReviewWindow.from(reviewProfile,today)
            val review=card(page)
            line(review,"Coach · periodização adaptativa",18,bold=true)
            line(review,when{week==null->"Primeira revisão a partir de ${anchor.plusWeeks(1).br()}"
                store.hasCoachReview(week)->"Semana ${week.number} revisada"
                else->"Semana ${week.number} encerrada · reavaliação disponível"},13,accentColor)
            button(review,"Revisão semanal",primary=week!=null&&!store.hasCoachReview(week),action=periodization::show)
        }
        val libraryCard=card(page,highlighted=true)
        line(libraryCard,"Biblioteca de exercícios",21,bold=true)
        line(libraryCard,"${ExerciseGuides.exercises.size} exercícios · academia, calistenia e mobilidade",13,mutedColor)
        button(libraryCard,"Abrir biblioteca",primary=true,action={training.library()})
        insights.overview(page)
        section(page,"Seu ecossistema STRONGHI")
        val items=listOf(
            Triple("bio","Bioimpedância",bio::show),
            Triple("control","Metas e hábitos",control::show),
            Triple("photos","Fotos corporais",insights::photos),
            Triple("dashboard","Evolution · análise corporal",insights::show),
            Triple("report","Training · histórico",::report),
            Triple("pdf","Analytics · relatório completo",analytics::show),
            Triple("control","Fuel · nutrição e recuperação",{ fuel.show() }),
            Triple("home","Biblioteca · exercícios",{training.library()})
        )
        for (pair in items.chunked(2)) {
            val group=row(page)
            for ((icon,label,action) in pair) shortcutTile(group,icon,label,action)
        }
        line(page,"Dados privados no aparelho. Importe seu histórico pela aba Evolução.",12,mutedColor)
    }

    internal fun shortcutTile(parent: LinearLayout, icon:String, label:String, action:()->Unit) {
        val tile=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(12),dp(12),dp(12),dp(12))
            background=android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x30c7ff4a),surface(panelColor,20,outlineColor),null)
            isFocusable=true
            contentDescription=label
            addView(TabIcon(this@MainActivity,icon,accentColor),LinearLayout.LayoutParams(dp(25),dp(25)))
            line(this,label,14,bold=true).apply { minLines=2; importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO }
            setOnClickListener { action() }
        }
        parent.addView(tile,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(4),dp(3),dp(4)) })
    }

    private fun home() {
        val page = screen("home", "Seu treino", ::dashboard)
        val date = LocalDate.now()
        val today = store.planned(date)
        val complete = TrainingPlan.complete(date)
        val heroPlan = today ?: complete
        val full = heroPlan == complete || heroPlan == Workout.PERSONAL
        card(page, highlighted = true).also { hero ->
            val split = row(hero).apply { gravity = Gravity.CENTER_VERTICAL }
            val intro = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            split.addView(intro, LinearLayout.LayoutParams(0, -2, 1f))
            line(intro, if (today == null) "FICHA DA SEMANA" else "PROGRAMADO PARA HOJE", 11, accentColor, bold = true).letterSpacing = .08f
            line(intro, store.workoutTitle(heroPlan,full,date), 24, bold = true)
            val items=store.items(Session(date,heroPlan,full))
            line(intro, "${items.size} exercícios  ·  ${date.br()}", 13, mutedColor)
            items.firstOrNull()?.takeIf{ExerciseVisuals.has(this,ExerciseGuides[it])}?.let { exercise -> split.addView(ExerciseArt.phase(this, ExerciseGuides[exercise], end = true), LinearLayout.LayoutParams(dp(106), dp(106))) }
            button(hero, "Abrir ficha  ›", primary = true) { workout(heroPlan, full, date) }
        }
        val shortcut = row(page)
        button(shortcut, "Biblioteca visual", weighted = true, action = {training.library()})
        button(shortcut, "Agenda semanal", weighted = true, action = ::calendar)
        button(page, "Histórico e cargas", action = ::report)
        section(page,"Fichas personalizadas")
        val upcoming=store.upcomingSheets(date,date.plusDays(6))
        line(page,"${upcoming.size} fichas nos próximos 7 dias",14,mutedColor)
        if(upcoming.isEmpty())line(page,"Crie uma ficha ou configure seu plano no STRONGHI Coach em Ajustes.",13,mutedColor)
        upcoming.forEach{(day,sheet)->sheetCard(page,day,sheet,::home)}
        val customActions=row(page)
        button(customActions,"Ver bloco",weighted=true,action=::mySheets)
        button(customActions,"+ Nova ficha",weighted=true,primary=true){pickDate(date){editor.create(it,::home)}}
        section(page, "Modelos de academia")
        for (plan in TrainingPlan.gym) {
            val item = card(page)
            val header = row(item).apply { gravity = Gravity.CENTER_VERTICAL }
            TextView(this).apply {
                text = plan.name
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(accentColor)
                gravity = Gravity.CENTER
                background = surface(0xff254259.toInt(), 13)
                header.addView(this, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(12) })
            }
            val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
            line(titles, plan.title, 20, bold = true)
            line(titles, when (plan) {
                Workout.A -> "Peito, ombros e tríceps"
                Workout.B -> "Pernas e panturrilhas"
                else -> "Costas, trapézio e bíceps"
            }, 13, mutedColor)
            val openRow = row(item)
            button(openRow, "Completa", weighted = true) { workout(plan, true, date) }
            button(openRow, "Expressa", weighted = true) { workout(plan, false, date) }
            val edit=row(item)
            button(edit,"Editar completa",weighted=true,compact=true){editor.edit(Session(date,plan,true),true,::home)}
            button(edit,"Editar expressa",weighted=true,compact=true){editor.edit(Session(date,plan,false),true,::home)}
            val a=store.sheetTemplate(Session(date,plan,true));val b=store.sheetTemplate(Session(date,plan,false))
            line(item,"${a.items.size} exercícios · ${a.estimate}/${a.targetMinutes} min completa",12,mutedColor)
            line(item,"${b.items.size} exercícios · ${b.estimate}/${b.targetMinutes} min expressa",12,mutedColor)
        }
        section(page, store.homeName())
        for(plan in listOf(Workout.CARDIO,Workout.PESOS)){
            val condo=card(page)
            val sheet=store.sheetTemplate(Session(date,plan,false))
            line(condo,sheet.title,17,bold=true)
            SheetProgress(this,condo).update(sheet.budget,sheet.items.size)
            val buttons=row(condo)
            button(buttons,"Abrir ficha",weighted=true){workout(plan,false,date)}
            button(buttons,"Editar",weighted=true,compact=true){editor.edit(Session(date,plan,false),true,::home)}
        }
        val calis=card(page,highlighted=true)
        line(calis,"Calistenia",18,bold=true)
        line(calis,"Em casa ou ar livre · peso corporal e barras fixas quando disponíveis.",13,mutedColor)
        button(calis,"Explorar calistenia",primary=true){training.library("Calistenia")}
        button(calis,"+ Criar ficha"){pickDate(date){editor.create(it,::home)}}
    }

    private fun sheetCard(page:LinearLayout,date:LocalDate,sheet:RoutineSheet,returnTo:()->Unit){
        val card=card(page,highlighted=date==LocalDate.now())
        line(card,"${date.br()} · ${sheet.location}",13,accentColor,bold=true)
        line(card,sheet.title,18,bold=true)
        SheetProgress(this,card).update(sheet.budget,sheet.items.size)
        val buttons=row(card)
        button(buttons,"Abrir ficha",weighted=true,primary=true){workout(Workout.PERSONAL,true,date,returnTo)}
        val editable=date>=LocalDate.now()&&store.sessions().none{it.date==date}&&Workout.entries.none{w->listOf(true,false).any{f->store.draft(Session(date,w,f))!=null}}
        button(buttons,"Editar",weighted=true,compact=true){editor.edit(Session(date,Workout.PERSONAL,true),false,returnTo)}.isEnabled=editable
    }
    private fun mySheets(){
        val page=screen("mySheets","Minhas fichas",::home)
        val date=LocalDate.now()
        val days=store.upcomingSheets(date,date.plusDays(27))
        line(page,"${days.size} fichas programadas · próximos 28 dias",14,mutedColor)
        days.groupingBy{it.second.location}.eachCount().forEach{(loc,count)->line(page,"$loc · $count fichas",13,accentColor)}
        days.forEach{(day,sheet)->sheetCard(page,day,sheet,::mySheets)}
        button(page,"+ Nova ficha",primary=true){pickDate(date){editor.create(it,::mySheets)}}
    }
    private fun settings(){
        val page=screen("settings","Configurações",::dashboard)
        val c=card(page,highlighted=true)
        line(c,"STRONGHI Coach",22,accentColor,bold=true)
        line(c,"Perfil, objetivos, experiência, locais, equipamentos e duração de cada ficha.",14)
        button(c,"Avaliação e plano personalizado",primary=true,action=planner::show)
        val profile=store.objectPref("personalProfile")
        if(profile.has("roadmap"))button(c,"Plano confirmado · justificativa e metas",action=::confirmedPlan)
        button(c,"Periodização · revisão semanal",action=periodization::show)
        val ai=card(page)
        section(ai,"IA conectada (opcional)")
        line(ai,"O Coach local funciona offline. Para refinamento generativo, informe o endereço do gateway próprio. O token é solicitado somente no momento da consulta.",13,mutedColor)
        val field=field(ai,"https://servidor/v1/coach/refine",store.objectPref("coachSettings").optString("endpoint"),numeric=false)
        button(ai,"Salvar endereço"){
            val url=field.text.toString().trim()
            if(url.isNotBlank()&&!CoachAiClient.validEndpoint(url))field.error="Use HTTPS e o caminho /v1/coach/refine"
            else if(store.saveCoachEndpoint(url))message("Configuração salva")else message("Não foi possível salvar")
        }
        val preferences=card(page)
        section(preferences,"Preferências")
        button(preferences,"Renomear treino em casa"){
            val edit=EditText(this).apply{setText(store.homeName());setSingleLine(true)}
            android.app.AlertDialog.Builder(this).setTitle("Nome da categoria").setView(edit).setNegativeButton("Cancelar",null)
                .setPositiveButton("Salvar"){_,_->if(store.renameHome(edit.text.toString()))settings()else message("Falha ao salvar")}.show()
        }
        button(preferences,"Metas e hábitos",action=control::show)
        button(preferences,"Bioimpedância",action=bio::show)
        button(preferences,"Guia de treino e recuperação"){fuel.show()}
        val data=card(page)
        section(data,"Dados e privacidade")
        line(data,"Treinos, avaliações e configurações ficam no aparelho. Backup privado JSON disponível no Diário. Fotos não integram esse arquivo.",13,mutedColor)
        button(data,"Backup e importação",action=control::show)
    }
    private fun confirmedPlan(){
        val page=screen("confirmedPlan","Meu plano e metas",::settings)
        val p=store.objectPref("personalProfile")
        val roadmap=p.optJSONObject("roadmap")
        if(roadmap==null){line(page,"Gere e confirme um plano no Coach para visualizar os objetivos.",14,mutedColor);button(page,"Abrir Coach",primary=true,action=planner::show);return}
        val dates=p.optJSONArray("appliedDates")
        val expected=if(dates==null)emptyList()else (0 until dates.length()).mapNotNull{dates.optString(it).localDate()}.filter{store.planned(it)==Workout.PERSONAL}
        val logged=store.sessions().filter{it.workout==Workout.PERSONAL&&it.logs.isNotEmpty()}.map{it.date}.toSet()
        val done=expected.count{it in logged};val due=expected.count{it<=LocalDate.now()}
        val overview=card(page,highlighted=true)
        line(overview,"Aderência ao bloco · $done/${expected.size} fichas",18,bold=true)
        val progress=android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=expected.size.coerceAtLeast(1);this.progress=done;progressTintList=ColorStateList.valueOf(successColor)}
        overview.addView(progress,LinearLayout.LayoutParams(-1,dp(9)))
        line(overview,"Até hoje: $due fichas previstas · registre apenas o que realizou.",13,mutedColor)
        CoachRoadmap.show(this,page,roadmap)
        line(page,"A justificativa reflete a proposta confirmada. Edições manuais das fichas podem alterar a cobertura; revise no Coach.",12,mutedColor)
        button(page,"Ver fichas do bloco",primary=true,action=::mySheets)
        button(page,"Revisão semanal · ajustes adaptativos",primary=true,action=periodization::show)
        button(page,"Alterar objetivo e preferências",action=planner::show)
    }

    private fun calendar() {
        val page=screen("calendar","Calendário")
        val today=LocalDate.now()
        val start=calendarWeek ?: TrainingPlan.monday(today)
        val date=calendarDay?.takeIf{it in start..start.plusDays(6)} ?: today.takeIf{it in start..start.plusDays(6)} ?: start
        val header=card(page)
        val picker=row(header)
        button(picker,"‹ Anterior",weighted=true,compact=true){openCalendar(start.minusWeeks(1).plusDays((date.dayOfWeek.value-1).toLong()))}
        button(picker,"Hoje",weighted=true,compact=true){openCalendar(today)}
        button(picker,"Próxima ›",weighted=true,compact=true){openCalendar(start.plusWeeks(1).plusDays((date.dayOfWeek.value-1).toLong()))}
        line(header,"${start.br()} a ${start.plusDays(6).br()}",16,bold=true)
        WeekStrip.show(this,header,start,date,::openCalendar)
        line(header,"✓ Registrado   • Programado   – Descanso",11,mutedColor)
        val count=store.plannedCounts(start,7)
        val sessions=store.sessions().filter{it.date in start..start.plusDays(6)}
        line(header,"Força: ${sessions.filter(store::hasStrength).map{it.date}.distinct().size}/${count.first} · Cardio: ${sessions.filter(store::hasCardio).map{it.date}.distinct().size}/${count.second}",13)
        val plan=store.planned(date)
        val full=plan==Workout.PERSONAL||plan==TrainingPlan.complete(date)
        val item=card(page,highlighted=date==today)
        line(item,date.format(DateTimeFormatter.ofPattern("EEEE",ptBr)).replaceFirstChar{it.titlecase(ptBr)}+" · "+date.br(),14,accentColor,bold=true)
        line(item,plan?.let{store.workoutTitle(it,full,date)} ?: "Dia de descanso",21,bold=true)
        val logged=sessions.filter{it.date==date}
        if(logged.isNotEmpty())logged.forEach{loggedSession->
            line(item,"✓ ${store.workoutTitle(loggedSession.workout,loggedSession.full,date)} · ${loggedSession.logs.size} registros",13,successColor)
            if(loggedSession.workout!=plan || loggedSession.full!=full)button(item,"Ver treino registrado"){workout(loggedSession.workout,loggedSession.full,date,::calendar)}
        }
        if(plan!=null){
            val exercises=store.items(Session(date,plan,full))
            line(item,"${exercises.size} exercícios",13,mutedColor)
            exercises.take(4).forEach{line(item,"• ${it.name}",13)}
            if(exercises.size>4)line(item,"+ ${exercises.size-4} exercícios",12,mutedColor)
            button(item,if(date>today)"Ver ficha" else "Abrir ficha",primary=true){workout(plan,full,date,::calendar)}
        }
        button(item,"Reagendar este dia"){insights.choosePlan(date){calendar()}}
        button(page,"Configurar plano no Coach",action=::settings)
        line(page,"Toque em um dia da semana para consultar o treino.",12,mutedColor)
    }

    private fun workout(plan: Workout, full: Boolean, date: LocalDate, returnTo: () -> Unit = ::home) {
        training.workout(Session(date, plan, full), returnTo)
    }

    private fun report() {
        val page = screen("report", "Relatório de treinos")
        val tabs = row(page)
        listOf(7 to "7 dias", 30 to "30 dias", 0 to "Todos").forEach { (days, label) ->
            button(tabs, if (reportDays == days) "✓ $label" else label, weighted = true) {
                reportDays = days
                report()
            }
        }
        val today = LocalDate.now()
        val since = today.minusDays((reportDays - 1).toLong())
        val sessions = store.sessions().filter { reportDays == 0 || it.date in since..today }
        val dates = sessions.map(Session::date).distinct()
        val totals = card(page)
        line(totals, "${dates.size} dias ativos · ${sessions.size} sessões", 22, bold = true)
        val complete = sessions.count { it.full && it.workout in TrainingPlan.gym }
        val express = sessions.count { !it.full && it.workout in TrainingPlan.gym }
        val personal = sessions.count { it.workout == Workout.PERSONAL }
        val condo = sessions.size - complete - express - personal
        line(totals, "$complete completas · $express expressas · $personal personalizados · $condo em casa", 14, mutedColor)
        val countBySheet = TrainingPlan.gym.joinToString(" · ") { plan ->
            "${plan.name}: ${sessions.count { it.workout == plan }}"
        }
        line(totals, countBySheet, 14, mutedColor)
        if (sessions.isEmpty()) line(page, "Nenhum treino registrado no período.", 16, mutedColor)
        else section(page, "Dias praticados")
        sessions.groupBy(Session::date).forEach { (date, day) ->
            val item = card(page)
            line(item, date.br(), 17, accentColor, bold = true)
            day.forEach { session ->
                val count = if (session.logs.isEmpty()) "presença" else "${session.logs.size} exercícios"
                button(item, "${store.workoutTitle(session.workout,session.full,session.date)} · $count") { sessionDetails(session) }
            }
        }
        val logs = sessions.flatMap(Session::logs)
        if (logs.isNotEmpty()) section(page, "Exercícios no período")
        logs.groupBy(ExerciseLog::name).toSortedMap(java.text.Collator.getInstance(ptBr))
            .forEach { (name, entries) ->
                val item = card(page)
                line(item, name, 17, bold = true)
                val totalsByExercise = mutableListOf("${entries.size} registros")
                entries.mapNotNull(ExerciseLog::load).maxOrNull()?.let { totalsByExercise.add("Maior carga ${it.br()} kg") }
                entries.mapNotNull(ExerciseLog::sets).takeIf { it.isNotEmpty() }
                    ?.sumOf(Int::toLong)?.let { totalsByExercise.add("$it séries") }
                entries.mapNotNull(ExerciseLog::minutes).takeIf { it.isNotEmpty() }
                    ?.sumOf(Int::toLong)?.let { totalsByExercise.add("$it min") }
                line(item, totalsByExercise.joinToString(" · "), 14, mutedColor)
                if (entries.any { it.load != null }) button(item, "Evolução de carga") {
                    val detail = screen("session", name, ::report)
                    addLoadHistory(detail, name)
                }
            }
        if (reportDays == 0) {
            val legacy = TrainingPlan.gym.flatMap { plan ->
                plan.exercises.mapNotNull { exercise ->
                    store.legacyLoad(plan, exercise).takeIf(String::isNotBlank)?.let {
                        "${plan.name} · ${exercise.name} · $it"
                    }
                }
            }
            if (legacy.isNotEmpty()) {
                section(page, "Cargas anteriores sem data")
                val item = card(page)
                legacy.forEach { line(item, it, 14, mutedColor) }
            }
        }
    }

    internal fun sessionDetails(session: Session) {
        val page = screen("session", store.workoutTitle(session.workout,session.full,session.date), ::report)
        line(page, session.date.br(), 16, accentColor)
        session.durationSeconds?.let { line(page, "${clockText(it)} de treino", 14, mutedColor) }
        if (session.logs.isEmpty()) line(page, "Presença registrada. Detalhes de exercícios ainda não preenchidos.", 16, mutedColor)
        session.logs.forEach {
            val item = card(page)
            line(item, it.name, 17, bold = true)
            line(item, describe(it), 14, mutedColor)
            it.effort?.let{effort->line(item,"Esforço: ${effort.label}",14,accentColor)}
            it.rounds.forEach { round ->
                val values = listOfNotNull(round.reps?.let { reps -> "$reps reps" },
                    round.load?.let { load -> "${load.br()} kg" },
                    round.restSeconds?.let { seconds -> "${seconds}s descanso" }).joinToString(" · ")
                line(item, "Série ${round.number}  ·  ${values.ifEmpty { "Concluída" }}", 14, accentColor)
            }
        }
        button(page, "Editar treino") { workout(session.workout, session.full, session.date) { sessionDetails(session) } }
        button(page, "Voltar ao relatório", action = ::report)
    }

    internal fun addLoadHistory(page: LinearLayout, name: String) {
        val points = store.sessions().mapNotNull { session ->
            session.logs.firstOrNull { it.name == name }?.load?.let { session.date to it }
        }.groupBy({ it.first }, { it.second }).map { (date, loads) -> date to loads.max() }.sortedBy { it.first }
        if (points.isEmpty()) return
        val panel = card(page)
        section(panel, "Evolução de carga")
        line(panel, "Maior carga registrada por dia", 13, mutedColor)
        line(panel, "${points.last().second.br()} kg", 23, accentColor, bold = true)
        if (points.size > 1) panel.addView(TrendView(this, points), LinearLayout.LayoutParams(-1, dp(100)))
        points.asReversed().take(15).forEach { (date, load) ->
            line(panel, "${date.br()}  ·  ${load.br()} kg", 14, mutedColor)
        }
    }

    internal fun describe(log: ExerciseLog): String = listOfNotNull(
        log.load?.let { "${it.br()} kg" }, log.sets?.let { "$it séries" },
        log.reps?.let { "$it reps/série" }, log.minutes?.let { "$it min" }
    ).joinToString(" · ").ifEmpty { "Realizado" }

    internal fun video(exercise: Exercise) {
        val demonstration = ExerciseVideos[ExerciseGuides[exercise]]
        val url = Uri.Builder().scheme("https").authority("www.youtube.com").apply {
            if(demonstration.id.isBlank()) path("results").appendQueryParameter("search_query",exercise.name+" execução educação física")
            else path("watch").appendQueryParameter("v",demonstration.id)
        }.build()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url))
        } catch (_: ActivityNotFoundException) {
            message("Abra o YouTube e pesquise por ${exercise.name}.")
        }
    }

    internal fun pickDate(date: LocalDate, selected: (LocalDate) -> Unit) {
        DatePickerDialog(this, { _, year, month, day ->
            selected(LocalDate.of(year, month + 1, day))
        }, date.year, date.monthValue - 1, date.dayOfMonth).show()
    }

    internal fun dp(value: Int): Int = (resources.displayMetrics.density * value + 0.5f).toInt()
    internal fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    internal fun section(parent: LinearLayout, text: String) = line(parent, text, 20, bold = true).apply { setPadding(0,dp(18),0,dp(7)) }

    internal fun line(parent: LinearLayout, value: String, size: Int = 16, color: Int = Color.WHITE, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, dp(4), 0, dp(5))
            parent.addView(this)
        }

    internal fun surface(color: Int, radius: Int, stroke: Int? = null, gradientEnd: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            if (gradientEnd == null) setColor(color)
            else {
                orientation = GradientDrawable.Orientation.TL_BR
                colors = intArrayOf(color, gradientEnd)
            }
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    internal fun card(parent: LinearLayout, highlighted: Boolean = false): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = if (highlighted) surface(0xff253c2a.toInt(), 24, 0xff53683b.toInt(), 0xff15212d.toInt())
            else surface(panelColor, 22, outlineColor)
        parent.addView(this, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(5)
            bottomMargin = dp(7)
        })
    }

    internal fun row(parent: LinearLayout): LinearLayout = LinearLayout(this).also { parent.addView(it) }

    internal fun button(parent: LinearLayout, title: String, weighted: Boolean = false, primary: Boolean = false,
                        compact: Boolean = false, action: () -> Unit): Button {
        val width = if (weighted) 0 else if (compact) -2 else -1
        val button = Button(this).apply {
            text = title
            isAllCaps = false
            textSize = if (compact) 13f else 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            minimumWidth = 0
            minWidth = 0
            minHeight = dp(if (compact) 44 else 50)
            setPadding(dp(if (compact) 10 else 8), dp(6), dp(if (compact) 10 else 8), dp(6))
            setTextColor(if (primary) backgroundColor else Color.WHITE)
            background = android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x30b6f670), if (primary) surface(accentColor, 16)
                else surface(0xff263445.toInt(), 16, outlineColor), null
            )
            stateListAnimator = null
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(width, -2, if (weighted) 1f else 0f).apply {
            topMargin = dp(4)
            bottomMargin = dp(3)
            if (weighted || compact) marginEnd = dp(5)
        })
        return button
    }

    internal fun field(parent: LinearLayout, hint: String, value: String = "", decimals: Boolean = true,
                       numeric: Boolean = true, weighted: Boolean = false): EditText {
        val field = EditText(this).apply {
            this.hint = hint
            contentDescription = hint
            textSize = 14f
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(mutedColor)
            minHeight=dp(50)
            background=surface(0xff101a27.toInt(),14,outlineColor)
            setPadding(dp(12),dp(9),dp(12),dp(9))
            val type = if (!numeric) InputType.TYPE_CLASS_TEXT else InputType.TYPE_CLASS_NUMBER or
                (if (decimals) InputType.TYPE_NUMBER_FLAG_DECIMAL else 0)
            inputType = type
            if (numeric && decimals) {
                keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789,.")
                setRawInputType(type)
            }
            setText(value)
        }
        parent.addView(field, LinearLayout.LayoutParams(if (weighted) 0 else -1, -2, if (weighted) 1f else 0f).apply { setMargins(dp(2),dp(4),dp(2),dp(6)) })
        return field
    }

    @Deprecated("Receives files from the Android document picker.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == BioScreen.IMPORT_REQUEST && resultCode == RESULT_OK) {
            data?.data?.let(bio::importFile)
        } else if (resultCode == RESULT_OK) {
            data?.data?.let { if (requestCode == 91) analytics.export(it) else if (requestCode in 80..89) insights.document(requestCode, it) else control.document(requestCode, it) }
        }
    }
}


