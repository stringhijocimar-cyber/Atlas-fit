package br.com.atlasfit

internal data class HomeMovement(val exercise:Exercise,val guide:ExerciseGuide,val group:String,val needs:Set<String>,val impact:Boolean=false)
internal object FlexibleCatalog {
    val gear=listOf("Halteres","Banco","Elástico","Barra fixa","Kettlebell","Barra e anilhas","Rack","Polia","Máquinas de pernas","Máquinas de tronco","Esteira","Bicicleta","Corda")
    // More precise regional labels for the original home exercise catalog.
    private fun move(name:String,id:String,group:String,needs:Set<String>,muscle:String,setup:String,execution:String,cardio:Boolean=false,impact:Boolean=false):HomeMovement {
        val (primary,secondary)=when(id){
            "home_pushup","home_wall"->"Peitoral maior · tríceps" to "Deltoide anterior · serrátil anterior · core"
            "home_squat","home_goblet","home_kbsquat"->"Quadríceps · glúteo máximo" to "Adutores · estabilizadores do tronco"
            "home_lunge"->"Quadríceps · glúteo máximo" to "Adutores · panturrilhas · estabilizadores do quadril"
            "home_bridge"->"Glúteo máximo" to "Posteriores da coxa · estabilizadores do tronco"
            "home_hinge","home_rdl"->"Glúteo máximo · posteriores da coxa" to "Eretores da coluna · abdômen (estabilização)"
            "home_plank"->"Abdômen · estabilizadores do tronco" to "Glúteos · cintura escapular"
            "home_deadbug"->"Abdômen · estabilização lombopélvica" to "Flexores do quadril · estabilizadores escapulares"
            "home_y"->"Trapézio inferior" to "Deltoides · demais estabilizadores escapulares"
            "home_w"->"Romboides · trapézio médio" to "Deltoide posterior · rotadores externos do ombro"
            "home_calf"->"Gastrocnêmio · sóleo" to "Estabilizadores do tornozelo"
            "home_march","home_walk"->"Quadríceps · glúteos · panturrilhas" to "Flexores do quadril · tibial anterior"
            "home_jack"->"Quadríceps · panturrilhas · deltoides" to "Glúteos · adutores · core"
            "home_floorpress","home_dbbench"->"Peitoral maior · tríceps" to "Deltoide anterior"
            "home_dbrow","home_bandrow"->"Latíssimo do dorso · romboides" to "Trapézio médio · bíceps · deltoide posterior"
            "home_dbpress"->"Deltoides anterior e lateral" to "Tríceps · estabilizadores do tronco"
            "home_dbcurl","home_bandcurl"->"Bíceps braquial" to "Braquial · braquiorradial"
            "home_pullup"->"Latíssimo do dorso · bíceps" to "Redondo maior · braquial · estabilizadores escapulares"
            "home_rope"->"Panturrilhas · quadríceps" to "Ombros · antebraços · estabilizadores do tronco"
            else->muscle to ""
        }
        return HomeMovement(Exercise(name,cardio),ExerciseGuide(id,primary,secondary,if(needs.isEmpty())"Peso corporal" else needs.joinToString(" + "),null,setup,execution),group,needs,impact)
    }
    val entries=listOf(
        move("Flexão de braços","home_pushup","Peito",emptySet(),"Peitoral e tríceps","Mãos no chão, corpo alinhado. Apoie os joelhos se necessário.","Flexione os cotovelos em amplitude confortável e empurre sem perder o alinhamento."),
        move("Flexão na parede","home_wall","Peito",emptySet(),"Peitoral e tríceps","Apoie as mãos em parede firme; pés afastados.","Aproxime o peito e empurre a parede mantendo o tronco alinhado."),
        move("Agachamento livre","home_squat","Pernas",emptySet(),"Quadríceps e glúteos","Pés firmes, largura confortável.","Flexione quadris e joelhos e suba com controle, joelhos seguindo os pés."),
        move("Afundo estacionário","home_lunge","Pernas",emptySet(),"Quadríceps e glúteos","Pés afastados frente e atrás, tronco estável.","Desça em amplitude tolerável e retorne. Alterne os lados."),
        move("Ponte de glúteos","home_bridge","Posteriores",emptySet(),"Glúteos e posteriores","Deite com joelhos dobrados e pés no chão.","Eleve o quadril sem arquear excessivamente a lombar; desça devagar."),
        move("Bom dia sem peso","home_hinge","Posteriores",emptySet(),"Glúteos e posteriores","Em pé, joelhos relaxados, mãos no quadril.","Leve o quadril para trás mantendo a coluna confortável; retorne."),
        move("Prancha","home_plank","Core",emptySet(),"Abdômen e estabilizadores","Apoie antebraços e joelhos ou pontas dos pés.","Mantenha o tronco alinhado e respire normalmente. Encerre antes de perder a postura."),
        move("Dead bug","home_deadbug","Core",emptySet(),"Abdômen","Deite de costas, braços elevados e joelhos dobrados.","Estenda braço e perna opostos sem arquear a lombar; alterne."),
        move("Elevação em Y deitado","home_y","Costas",emptySet(),"Trapézio inferior e estabilizadores escapulares","Deite de bruços, braços em Y e testa apoiada.","Eleve levemente os braços com controle; não force pescoço ou lombar. Não equivale a uma puxada com carga."),
        move("Retração escapular deitado","home_w","Costas",emptySet(),"Romboides e trapézio","De bruços, cotovelos dobrados em W.","Aproxime suavemente as escápulas e retorne, sem levantar excessivamente o tronco."),
        move("Elevação de panturrilhas","home_calf","Pernas",emptySet(),"Panturrilhas","Em pé, perto de apoio firme para equilíbrio.","Eleve os calcanhares e desça lentamente."),
        move("Marcha estacionária","home_march","Cardio",emptySet(),"Pernas e condicionamento","Em pé, com espaço livre.","Marche em ritmo conversável, sem saltos.",true),
        move("Caminhada ao ar livre","home_walk","Cardio",emptySet(),"Pernas e condicionamento","Escolha piso seguro e calçado confortável.","Caminhe em ritmo tolerável.",true),
        move("Polichinelo","home_jack","Cardio",emptySet(),"Condicionamento geral","Espaço livre, piso regular.","Abra e feche braços e pernas com aterrissagem suave.",true,true),
        move("Supino com halteres no chão","home_floorpress","Peito",setOf("Halteres"),"Peitoral e tríceps","Deite no chão com joelhos dobrados e halteres seguros.","Empurre acima do peito e desça até os braços tocarem suavemente o chão."),
        move("Remada unilateral com halter","home_dbrow","Costas",setOf("Halteres"),"Dorsais e romboides","Apoie a mão livre na própria coxa, tronco inclinado e estável.","Traga o cotovelo para trás e desça lentamente; alterne."),
        move("Agachamento goblet com halter","home_goblet","Pernas",setOf("Halteres"),"Quadríceps e glúteos","Segure um halter junto ao peito.","Agache em amplitude confortável e suba com controle."),
        move("Levantamento romeno com halteres","home_rdl","Posteriores",setOf("Halteres"),"Glúteos e posteriores","Halteres à frente das coxas, joelhos relaxados.","Leve o quadril para trás mantendo pesos próximos ao corpo e retorne."),
        move("Desenvolvimento com halteres","home_dbpress","Ombros",setOf("Halteres"),"Deltoides e tríceps","Halteres à altura dos ombros, tronco estável.","Empurre acima da cabeça em amplitude confortável, sem arquear a lombar."),
        move("Rosca direta com halteres","home_dbcurl","Braços",setOf("Halteres"),"Bíceps","Braços próximos ao tronco, palmas para frente.","Flexione os cotovelos sem embalo e desça devagar."),
        move("Supino com halteres no banco","home_dbbench","Peito",setOf("Halteres","Banco"),"Peitoral e tríceps","Banco estável, pés firmes, halteres sobre o peito.","Desça com controle e empurre sem perder apoio."),
        move("Remada sentada com elástico","home_bandrow","Costas",setOf("Elástico"),"Dorsais e romboides","Sente-se e prenda o elástico conforme instruções do fabricante, com ancoragem segura.","Puxe os cotovelos para trás, mantendo o tronco estável."),
        move("Rosca com elástico","home_bandcurl","Braços",setOf("Elástico"),"Bíceps","Pise firmemente no elástico íntegro.","Flexione os cotovelos e retorne sem soltar a tensão abruptamente."),
        move("Barra fixa","home_pullup","Costas",setOf("Barra fixa"),"Dorsais e bíceps","Use barra instalada e dimensionada para seu peso.","Puxe o corpo sem balanço e desça com controle. Use assistência adequada se necessário."),
        move("Agachamento goblet com kettlebell","home_kbsquat","Pernas",setOf("Kettlebell"),"Quadríceps e glúteos","Segure o kettlebell junto ao peito.","Agache em amplitude confortável e retorne."),
        move("Pular corda","home_rope","Cardio",setOf("Corda"),"Condicionamento e panturrilhas","Espaço livre e piso regular.","Faça saltos baixos e controlados, com pausas.",true,true)
    )
    private data class Gym(val exercise:Exercise,val group:String,val needs:Set<String>)
    private val gym:List<Gym> by lazy {
        val a=Workout.A.exercises;val b=Workout.B.exercises;val c=Workout.C.exercises
        listOf(
            Gym(a[0],"Peito",setOf("Máquinas de tronco")),Gym(a[1],"Peito",setOf("Máquinas de tronco")),Gym(a[2],"Peito",setOf("Barra e anilhas","Banco","Rack")),
            Gym(a[3],"Peito",setOf("Barra e anilhas","Banco","Rack")),Gym(a[4],"Ombros",setOf("Máquinas de tronco")),Gym(a[5],"Ombros",setOf("Halteres")),
            Gym(a[6],"Braços",setOf("Polia")),Gym(a[7],"Braços",setOf("Polia")),Gym(a[8],"Cardio",setOf("Esteira")),
            Gym(b[0],"Pernas",setOf("Máquinas de pernas")),Gym(b[1],"Pernas",setOf("Barra e anilhas","Rack")),Gym(b[2],"Pernas",setOf("Máquinas de pernas")),
            Gym(b[3],"Posteriores",setOf("Máquinas de pernas")),Gym(b[4],"Posteriores",setOf("Máquinas de pernas")),Gym(b[5],"Pernas",setOf("Máquinas de pernas")),Gym(b[6],"Pernas",setOf("Máquinas de pernas")),
            Gym(c[0],"Costas",setOf("Polia")),Gym(c[1],"Costas",setOf("Polia")),Gym(c[2],"Costas",setOf("Polia")),Gym(c[3],"Costas",setOf("Máquinas de tronco")),
            Gym(c[4],"Costas",setOf("Máquinas de tronco")),Gym(c[5],"Costas",setOf("Halteres")),Gym(c[6],"Braços",setOf("Halteres","Banco")),Gym(c[7],"Braços",setOf("Máquinas de tronco")),Gym(c[8],"Cardio",setOf("Bicicleta"))
        )
    }
    fun group(name:String)=entries.firstOrNull { it.exercise.name==name }?.group ?: gym.firstOrNull{it.exercise.name==name}?.group
    fun required(name:String)=entries.firstOrNull { it.exercise.name==name }?.needs ?: gym.firstOrNull { it.exercise.name==name }?.needs.orEmpty()
    fun available(available:Set<String>,lowImpact:Boolean):List<Exercise> =
        (gym.filter { available.containsAll(it.needs) }.map{it.exercise}+entries.filter { available.containsAll(it.needs) && (!lowImpact || !it.impact) }.map{it.exercise}).distinctBy{it.name}
    fun substitutes(name:String,gear:Set<String>,lowImpact:Boolean)=available(gear,lowImpact).filter{it.name!=name && group(it.name)==group(name)}
    fun item(ex:Exercise,goal:Int,level:Int,minutes:Int):PersonalItem {
        val sets=if(level==0 || minutes<=20)2 else 3
        val reps=if(goal==2 && level>0 && required(ex.name).isNotEmpty())"6–10" else "8–12"
        val text=when {
            ex.cardio -> "${minOf(minutes,10)} min em ritmo confortável"
            ex.name=="Prancha" -> "$sets séries de 15–30 s · respire normalmente"
            else -> "$sets séries de $reps repetições · 60–120 s de descanso · técnica controlada"
        }
        return PersonalItem(ex.name,text)
    }
    fun generate(goal:Int,days:Int,minutes:Int,level:Int,priority:Int,gear:Set<String>,lowImpact:Boolean,label:String):List<PersonalDay>{
        require(days in 2..5 && minutes in 15..60)
        val all=available(gear,lowImpact)
        val focus=listOf("","Peito","Costas","Pernas","Ombros")[priority.coerceIn(0,4)]
        val split=if(days<=3)listOf(0,2,4).take(days).map{it to listOf("Peito","Pernas","Costas","Posteriores","Core","Ombros","Braços")}
            else listOf(0 to listOf("Peito","Costas","Ombros","Braços","Core"),1 to listOf("Pernas","Posteriores","Core"),3 to listOf("Peito","Costas","Ombros","Braços","Core"),5 to listOf("Pernas","Posteriores","Core")).let { if(days==5)(it+ (2 to listOf("Cardio"))).sortedBy{p->p.first}else it }
        val sets=if(level==0 || minutes<=20)2 else 3
        val capacity=((minutes-4)/(sets*3)).coerceIn(1,7)
        return split.mapIndexed { index,(offset,groups)->
            val ordered=groups.toMutableList()
            if(focus in ordered && ordered.size>4 && focus !in ordered.take(3)){ordered.remove(focus);ordered.add(2,focus)}
            val pool=ordered.mapNotNull { group->
                val options=all.filter { group(it.name)==group }
                val weighted=options.filter { required(it.name).isNotEmpty() }
                val choices=if(weighted.isNotEmpty() && group!="Core")weighted else options
                if(choices.isEmpty())null else choices[index%choices.size]
            }.distinctBy { it.name }
            val chosen=pool.take(capacity).ifEmpty { all.filter{!it.cardio}.take(1) }
            val items=chosen.map { ex->if(groups==listOf("Cardio"))PersonalItem(ex.name,"$minutes min em ritmo confortável") else item(ex,goal,level,minutes) }.toMutableList()
            if(goal in listOf(0,3) && minutes>=45 && groups!=listOf("Cardio") && items.size>=4 && all.any{it.cardio}){
                items.removeAt(items.lastIndex);items.add(item(all.first{it.cardio},goal,level,minutes))
            }
            val name=when { groups==listOf("Cardio")->"Cardio";days<=3->"Corpo inteiro";groups.first()=="Peito"->"Tronco";else->"Pernas" }
            PersonalDay(offset,"${label.take(40)} · $name",items)
        }
    }
}
