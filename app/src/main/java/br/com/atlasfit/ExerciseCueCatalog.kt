package br.com.atlasfit

/** Anchors are percentages of the source illustration, not joint-angle measurements. */
internal data class CuePoint(val x:Int,val y:Int)
internal data class ExecutionCue(val title:String,val start:String,val end:String,val anchors:List<CuePoint>)
internal data class CueArrow(val start:CuePoint,val end:CuePoint)
internal data class VisualGuide(val cues:List<ExecutionCue>,val direction:CueArrow?=null)

internal object ExerciseCueCatalog {
    private fun cue(title:String,start:String,end:String,x1:Int,y1:Int,x2:Int,y2:Int)=
        ExecutionCue(title,start,end,listOf(CuePoint(x1,y1),CuePoint(x2,y2)))
    private fun arrow(x1:Int,y1:Int,x2:Int,y2:Int)=CueArrow(CuePoint(x1,y1),CuePoint(x2,y2))
    private fun g(a:ExecutionCue,b:ExecutionCue,direction:CueArrow?=null)=VisualGuide(listOf(a,b),direction)
    private val original=mapOf(
        "pec_deck" to g(
            cue("Apoio do tronco","Costas apoiadas e pés firmes.","Mantenha o tronco no encosto.",47,59,46,56),
            cue("Trajetória dos braços","Abra com controle e cotovelos suavemente flexionados.","Aproxime as mãos sem elevar os ombros.",17,38,62,40),arrow(13,25,37,25)),
        "chest_press" to g(
            cue("Tronco estável","Apoie as costas e mantenha os pés no chão.","Não tire as costas do encosto.",48,52,48,51),
            cue("Pegada e empurrão","Alinhe os punhos aos antebraços.","Empurre à frente com controle, sem travar os cotovelos.",66,43,72,37)),
        "incline" to g(
            cue("Apoio no banco","Mantenha os pés firmes e as costas apoiadas.","Preserve o apoio durante a subida.",56,56,56,54),
            cue("Trajetória da barra","Desça com controle em direção ao peitoral superior.","Suba sem perder o alinhamento dos punhos.",51,37,52,21),arrow(73,36,73,13)),
        "bench" to g(
            cue("Apoio e escápulas","Estabilize as escápulas e os pés.","Mantenha os apoios enquanto empurra.",46,57,49,55),
            cue("Controle da barra","Desça com controle, punhos alinhados.","Empurre a barra sem perder o alinhamento.",53,43,51,24),arrow(73,43,73,18)),
        "shoulder_press" to g(
            cue("Tronco","Apoie o tronco sem exagerar a curvatura lombar.","Evite projetar as costelas para frente.",53,52,53,52),
            cue("Empurrão vertical","Mantenha os punhos alinhados aos antebraços.","Eleve as mãos com controle.",73,25,69,5),arrow(83,28,83,10)),
        "front_raise" to g(
            cue("Estabilidade","Fique de pé com tronco estável.","Não balance o tronco para elevar a carga.",47,46,47,45),
            cue("Elevação","Comece com os halteres próximos às coxas.","Eleve até uma amplitude confortável, sem encolher os ombros.",61,51,76,24),arrow(70,57,70,24)),
        "pushdown" to g(
            cue("Cotovelos","Mantenha os cotovelos junto ao tronco.","Evite deslocá-los durante a extensão.",35,38,36,37),
            cue("Trajetória da barra","Comece com os braços flexionados.","Estenda os cotovelos para baixo com controle.",46,39,44,60),arrow(61,39,61,64)),
        "overhead_triceps" to g(
            cue("Tronco estável","Mantenha abdômen firme e pés estáveis.","Evite arquear a lombar.",38,51,38,51),
            cue("Extensão","Flexione os cotovelos atrás da cabeça com controle.","Estenda os cotovelos sem deslocar demais os braços.",34,10,34,5),arrow(49,25,49,7)),
        "treadmill" to g(
            cue("Postura","Mantenha olhar à frente e tronco ereto.","Relaxe os ombros mantendo o equilíbrio.",47,23,47,23),
            cue("Passada","Apoie o pé com controle, sem exagerar o passo.","Transfira o peso e alterne as pernas naturalmente.",64,75,45,73)),
        "leg_extension" to g(
            cue("Ajuste do assento","Apoie costas e alinhe o joelho ao eixo da máquina.","Mantenha o quadril no assento.",51,50,49,51),
            cue("Extensão do joelho","Posicione o rolo acima dos tornozelos.","Eleve os pés com controle, sem chutar.",56,77,76,60),arrow(74,80,74,51)),
        "squat" to g(
            cue("Tronco e barra","Estabilize a barra e firme o abdômen.","Mantenha o tronco firme durante a descida.",52,34,52,48),
            cue("Joelhos e pés","Firme os pés no chão.","Flexione quadris e joelhos, acompanhando a direção dos pés.",46,62,48,73),arrow(87,33,87,66)),
        "leg_press" to g(
            cue("Quadril e encosto","Mantenha o quadril e as costas no apoio.","Não arredonde a lombar ao movimentar a plataforma.",30,57,31,57),
            cue("Joelhos e pés","Mantenha os pés apoiados e joelhos alinhados.","Estenda com controle, sem travar os joelhos.",50,32,57,47),arrow(57,66,84,66)),
        "seated_curl" to g(
            cue("Ajuste","Apoie o tronco e fixe as coxas no assento.","Mantenha o quadril firme.",33,57,33,57),
            cue("Flexão do joelho","Posicione o rolo próximo aos tornozelos.","Flexione os joelhos sem levantar o quadril.",79,72,58,86),arrow(86,63,86,86)),
        "lying_curl" to g(
            cue("Quadril","Mantenha o quadril apoiado na mesa.","Evite elevar o quadril ao flexionar.",53,46,45,46),
            cue("Flexão dos joelhos","Comece com as pernas alongadas.","Conduza os calcanhares para cima, com controle.",82,53,78,22),arrow(91,57,91,25)),
        "adductor" to g(
            cue("Apoio","Sente-se com o tronco apoiado.","Evite inclinar o corpo ou se impulsionar.",61,37,55,37),
            cue("Aproximação das coxas","Abra as pernas na amplitude confortável.","Aproxime as coxas sem bater as placas.",34,56,43,56),arrow(16,67,41,67)),
        "calf" to g(
            cue("Apoio das coxas","Ajuste o acolchoado sobre as coxas.","Mantenha os joelhos e o quadril estáveis.",46,50,47,50),
            cue("Calcanhares","Posicione a parte anterior dos pés na plataforma.","Eleve os calcanhares com controle.",53,86,50,81),arrow(67,91,67,72)),
        "pulldown" to g(
            cue("Apoio","Firme as coxas sob o apoio e mantenha o tronco estável.","Evite inclinar demais o tronco.",46,67,46,67),
            cue("Puxada","Segure a barra com pegada aberta confortável.","Conduza os cotovelos para baixo e a barra à frente do corpo.",66,13,63,39),arrow(82,20,82,48)),
        "row_triangle" to g(
            cue("Tronco","Sente-se firme com pés apoiados e coluna neutra.","Não balance o tronco para trás.",23,47,23,47),
            cue("Puxada","Comece com os braços à frente.","Traga a pegada em direção ao abdômen, com cotovelos próximos.",49,49,34,55),arrow(58,37,34,37)),
        "row_wide" to g(
            cue("Postura","Firme os pés e mantenha o tronco estável.","Evite jogar o tronco para trás.",24,46,24,46),
            cue("Cotovelos","Segure a barra com braços à frente.","Puxe com controle, conduzindo os cotovelos para trás.",59,42,37,48),arrow(72,32,43,32)),
        "row_machine" to g(
            cue("Apoio do peito","Ajuste o banco e apoie o peito, se houver encosto.","Mantenha o tronco firme.",40,34,40,34),
            cue("Trajetória","Comece com braços estendidos sem forçar.","Puxe as alças conduzindo os cotovelos para trás.",74,35,47,41),arrow(78,24,53,24)),
        "reverse_fly" to g(
            cue("Tronco","Ajuste o assento e mantenha o tronco firme.","Evite usar balanço.",33,48,34,48),
            cue("Abertura dos braços","Comece com os braços à frente.","Abra lateralmente com cotovelos suavemente flexionados.",63,30,67,33),arrow(55,21,78,21)),
        "shrug" to g(
            cue("Postura","Mantenha o corpo ereto, pescoço neutro.","Evite projetar a cabeça à frente.",48,16,49,16),
            cue("Elevação","Deixe os braços ao lado do corpo.","Eleve os ombros sem girá-los.",43,22,43,18),arrow(29,34,29,15)),
        "hammer" to g(
            cue("Apoio","Apoie as costas no banco inclinado.","Mantenha os braços próximos ao corpo.",26,43,26,43),
            cue("Flexão","Segure os halteres com pegada neutra.","Flexione os cotovelos sem balançar os ombros.",22,66,35,29),arrow(13,65,13,25)),
        "preacher" to g(
            cue("Braços apoiados","Ajuste o banco e apoie os braços no suporte.","Mantenha os braços apoiados durante a flexão.",37,39,37,39),
            cue("Rosca","Comece com cotovelos quase estendidos, sem forçar.","Flexione os cotovelos sem tirar o braço do apoio.",54,51,51,19),arrow(71,52,71,21)),
        "bike" to g(
            cue("Ajuste do selim","Sente-se firme e ajuste a altura do selim.","Mantenha o quadril estável ao pedalar.",34,44,34,44),
            cue("Pedalada","Mantenha os pés bem posicionados nos pedais.","Alterne as pernas em um ciclo contínuo e confortável.",45,64,44,81)),
        "mobility" to g(
            cue("Postura","Comece estável e relaxe os ombros.","Mantenha a postura sem compensar com a lombar.",49,33,50,34),
            cue("Exemplo de movimento","Movimente a articulação dentro de uma amplitude confortável.","Eleve o braço suavemente, sem forçar. Adapte ao exercício de mobilidade escolhido.",41,46,29,13)),
        "dumbbell_curl" to g(
            cue("Tronco","Fique de pé com postura estável.","Não use impulso do quadril.",47,50,48,50),
            cue("Exemplo de rosca","Segure os halteres com os braços ao lado do corpo.","Flexione os cotovelos com controle; ajuste a técnica ao exercício escolhido.",37,51,43,27),arrow(22,60,22,28)),
        "home_pushup" to g(
            cue("Alinhamento","Mantenha cabeça, tronco e quadril alinhados.","Evite deixar o quadril cair durante a descida.",47,57,47,69),
            cue("Mãos e cotovelos","Apoie as mãos ao chão e estabilize os ombros.","Flexione os cotovelos sem abri-los excessivamente.",59,82,51,71),arrow(88,46,88,70)),
        "home_wall" to g(
            cue("Corpo alinhado","Mantenha pés firmes e corpo alinhado.","Aproxime o corpo como uma unidade.",44,47,45,53),
            cue("Apoio das mãos","Coloque as mãos na parede em altura confortável.","Flexione os cotovelos com controle.",86,25,85,32),arrow(54,15,75,15)),
        "home_squat" to g(
            cue("Postura","Firme os pés e mantenha o abdômen ativo.","Mantenha o tronco estável enquanto flexiona.",46,42,45,46),
            cue("Quadris e joelhos","Prepare-se para flexionar quadris e joelhos.","Mantenha joelhos na direção dos pés e calcanhares apoiados.",43,71,54,65),arrow(17,36,17,66)),
        "home_lunge" to g(
            cue("Equilíbrio","Posicione os pés em base afastada.","Mantenha o tronco estável durante a descida.",49,40,52,39),
            cue("Flexão de joelhos","Distribua o apoio entre os pés.","Flexione ambos os joelhos, sem forçar o joelho de trás contra o chão.",61,68,68,66),arrow(83,32,83,72)),
        "home_bridge" to g(
            cue("Apoio","Deite-se com pés no chão e joelhos flexionados.","Mantenha os pés apoiados e os ombros no chão.",78,80,76,80),
            cue("Elevação do quadril","Prepare o abdômen e os glúteos.","Eleve o quadril sem hiperestender a lombar.",57,79,53,68),arrow(50,68,50,45)),
        "home_hinge" to g(
            cue("Coluna neutra","Comece ereto, mantendo o abdômen firme.","Incline o tronco sem arredondar as costas.",52,29,63,33),
            cue("Quadril","Deixe os joelhos suavemente flexionados.","Leve o quadril para trás antes de retornar.",48,45,36,48),arrow(49,61,24,61)),
        "home_plank" to g(
            cue("Antebraços","Apoie antebraços, cotovelos próximos à linha dos ombros.","Mantenha os antebraços firmes no chão.",75,67,78,67),
            cue("Alinhamento do tronco","Prepare-se com abdômen firme e joelhos apoiados.","Sustente ombros, quadris e pernas alinhados, sem deixar a lombar cair.",49,63,48,60)),
        "home_deadbug" to g(
            cue("Tronco","Deite-se e estabilize a região abdominal.","Mantenha a lombar estável, sem arquear.",49,65,45,65),
            cue("Braço e perna opostos","Comece com braços elevados e joelhos flexionados.","Estenda braço e perna opostos de forma controlada; alterne os lados.",32,43,84,61)),
        "home_y" to g(
            cue("Cabeça e tronco","Deite-se de bruços com pescoço neutro.","Evite levantar a cabeça e arquear a lombar.",50,62,51,62),
            cue("Elevação em Y","Posicione os braços em Y.","Eleve suavemente os braços sem encolher os ombros.",19,75,17,65)),
        "home_w" to g(
            cue("Tronco","Mantenha o tronco apoiado e o pescoço relaxado.","Evite compensação na lombar.",50,49,50,49),
            cue("Escápulas e braços","Posicione os cotovelos flexionados em W.","Aproxime suavemente as escápulas, sem forçar os ombros.",28,66,24,61)),
        "home_calf" to g(
            cue("Equilíbrio","Use a parede como apoio leve.","Mantenha o corpo ereto sem se impulsionar com as mãos.",52,26,52,26),
            cue("Calcanhares","Apoie os pés no chão.","Eleve os calcanhares e retorne devagar.",48,91,47,86),arrow(64,92,64,76)),
        "home_march" to g(
            cue("Postura","Mantenha-se ereto, com olhar à frente.","Evite inclinar o corpo a cada passo.",49,26,49,26),
            cue("Alternância","Eleve um joelho em amplitude confortável.","Apoie o pé e alterne a perna, coordenando os braços.",54,43,46,43)),
        "home_walk" to g(
            cue("Tronco","Mantenha o olhar à frente e ombros relaxados.","Mantenha o movimento natural dos braços.",46,20,46,20),
            cue("Passo","Pise sem exagerar o comprimento da passada.","Transfira o peso suavemente e alterne os pés.",73,84,46,81)),
        "home_jack" to g(
            cue("Postura","Comece com o tronco ereto e pés próximos.","Mantenha o equilíbrio e absorva o impacto suavemente.",50,48,49,48),
            cue("Coordenação","Braços ao lado do corpo.","Abra os pés enquanto eleva os braços, depois retorne.",60,47,65,12),arrow(74,52,74,16)),
        "home_floorpress" to g(
            cue("Apoio no chão","Deite-se com pés firmes e costas apoiadas.","Mantenha os apoios sem arquear excessivamente a lombar.",55,71,55,71),
            cue("Empurrão","Mantenha os halteres sobre os antebraços, com cotovelos próximos ao chão.","Estenda os braços sobre o peito com controle.",30,52,28,25),arrow(46,50,46,22)),
        "home_dbrow" to g(
            cue("Base e tronco","Firme os pés e apoie a mão livre, com coluna neutra.","Não gire o tronco ao levantar o halter.",55,33,60,27),
            cue("Puxada","Deixe o braço com halter apontar ao chão.","Puxe o cotovelo em direção ao quadril.",56,62,45,31),arrow(68,62,68,34)),
        "home_goblet" to g(
            cue("Carga e tronco","Segure o halter junto ao peito.","Mantenha o halter próximo ao peito e tronco firme.",59,25,58,45),
            cue("Agachamento","Apoie os pés inteiros no chão.","Flexione quadris e joelhos mantendo os joelhos alinhados aos pés.",45,57,39,66),arrow(15,36,15,66)),
        "home_rdl" to g(
            cue("Coluna e quadril","Comece ereto, joelhos suavemente flexionados.","Leve o quadril para trás e preserve a coluna neutra.",49,35,45,43),
            cue("Halteres","Mantenha os halteres próximos às coxas.","Desça com a carga próxima às pernas até uma amplitude controlável.",53,54,60,70),arrow(83,46,83,74)),
        "home_dbpress" to g(
            cue("Tronco","Estabilize o abdômen e firme os pés.","Evite arquear a lombar durante a elevação.",52,45,50,45),
            cue("Empurrão vertical","Segure os halteres à altura dos ombros.","Eleve os halteres com controle sem forçar os cotovelos.",75,16,65,6),arrow(88,28,88,7)),
        "home_dbcurl" to g(
            cue("Postura","Mantenha tronco firme e cotovelos próximos ao corpo.","Evite usar impulsos ou balançar os ombros.",52,39,52,40),
            cue("Rosca","Comece com halteres junto às coxas.","Flexione os cotovelos com controle.",72,52,77,22),arrow(88,55,88,21)),
        "home_dbbench" to g(
            cue("Apoios","Apoie as costas no banco e os pés no chão.","Mantenha os apoios durante o empurrão.",46,59,46,59),
            cue("Halteres","Posicione os halteres próximos ao peito com punhos alinhados.","Eleve as cargas com controle sem bater os halteres.",67,34,57,17),arrow(88,35,88,12)),
        "home_bandrow" to g(
            cue("Apoio e segurança","Sente-se firme e confira se o elástico está bem preso aos pés.","Mantenha o tronco estável e os pés firmes.",24,46,24,46),
            cue("Remada","Comece com braços à frente e elástico sob controle.","Puxe as mãos ao abdômen sem balançar o tronco.",56,52,33,52),arrow(65,42,32,42)),
        "home_bandcurl" to g(
            cue("Base","Firme o elástico sob os pés antes de iniciar.","Mantenha pés firmes e tronco estável.",49,93,49,93),
            cue("Flexão","Comece com braços junto ao corpo.","Flexione os cotovelos sem mover os ombros.",65,52,65,20),arrow(80,58,80,20)),
        "home_pullup" to g(
            cue("Pegada e tronco","Segure uma barra bem fixada e estabilize o corpo.","Evite balançar as pernas ou impulsionar o tronco.",49,56,49,49),
            cue("Puxada","Comece de forma controlada, sem soltar os ombros bruscamente.","Puxe o corpo para cima com os cotovelos descendo.",67,19,67,16),arrow(88,64,88,28)),
        "home_kbsquat" to g(
            cue("Carga","Segure o kettlebell perto do peito.","Mantenha a carga próxima ao tronco.",50,22,50,50),
            cue("Flexão","Mantenha os pés firmes.","Flexione quadris e joelhos sem deixar os joelhos cederem para dentro.",43,61,37,65),arrow(22,31,22,66)),
        "home_rope" to g(
            cue("Braços","Mantenha os cotovelos próximos ao corpo.","Gire a corda com movimentos controlados dos punhos.",68,39,68,38),
            cue("Salto","Apoie os pés em uma base estável.","Faça saltos baixos e aterrise suavemente.",50,86,50,76),arrow(65,90,65,74))
    )
    val entries:Map<String,VisualGuide> = original+ExtraVisualCues.entries+CalisthenicsCues.entries
    operator fun get(id:String):VisualGuide?=entries[id]
}

