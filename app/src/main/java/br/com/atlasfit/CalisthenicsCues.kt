package br.com.atlasfit

/** Two posture cues and approximate landmarks on each original still pose. */
internal object CalisthenicsCues {
    private fun c(t:String,a:String,b:String,x:Int,y:Int,u:Int,v:Int)=ExecutionCue(t,a,b,listOf(CuePoint(x,y),CuePoint(u,v)))
    private fun g(a:ExecutionCue,b:ExecutionCue)=VisualGuide(listOf(a,b))
    val entries=mapOf(
        "extra_ab_reach" to g(c("Pescoço e tronco","Relaxe o pescoço no chão.","Eleve suavemente as escápulas, sem puxar a cabeça.",17,75,22,63),c("Pernas","Joelhos dobrados a 90°.","Mantenha as pernas estáveis.",63,48,63,48)),
        "extra_crunch" to g(c("Abdômen","Comece com costas apoiadas.","Eleve as escápulas com controle.",37,73,37,68),c("Apoio","Pés firmes e joelhos dobrados.","Não use impulso das pernas.",70,52,70,52)),
        "extra_reverse_crunch" to g(c("Quadril","Mantenha a pelve apoiada.","Enrole a pelve suavemente, sem embalo.",57,76,52,68),c("Pernas","Flexione os joelhos.","Aproxime os joelhos do tronco.",63,45,50,37)),
        "extra_bicycle_crunch" to g(c("Rotação","Gire o tórax sem puxar a cabeça.","Alterne o lado com controle.",27,64,28,62),c("Pernas","Aproxime um joelho.","Alterne sem arquear a lombar.",50,50,51,48)),
        "extra_standing_cross" to g(c("Tronco","Fique de pé com equilíbrio.","Gire levemente o tronco.",50,28,51,30),c("Joelho","Pés apoiados.","Eleve o joelho oposto ao cotovelo sem forçar.",45,70,60,43)),
        "extra_shoulder_tap" to g(c("Apoio","Mãos sob os ombros.","Mantenha o braço de apoio estável.",61,83,82,83),c("Quadril","Alinhe tronco e quadril.","Evite girar a pelve ao tocar.",39,43,40,45)),
        "extra_mountain_climber" to g(c("Mãos","Mantenha mãos sob os ombros.","Preserve a base de apoio.",75,80,77,80),c("Joelho","Comece em prancha alta.","Traga um joelho à frente com controle.",27,61,48,57)),
        "extra_plank_updown" to g(c("Apoio","Antebraços apoiados.","Suba uma mão de cada vez.",73,75,77,84),c("Tronco","Mantenha abdômen firme.","Evite rodar o quadril.",43,48,45,45)),
        "extra_push_diamond" to g(c("Mãos","Mãos próximas e apoio firme.","Mantenha os punhos confortáveis.",66,88,66,87),c("Tronco","Corpo alinhado.","Desça sem perder o alinhamento.",45,43,45,67)),
        "extra_push_wide" to g(c("Mãos","Mãos um pouco além dos ombros.","Evite abertura excessiva dos cotovelos.",74,86,76,86),c("Tronco","Mantenha o core firme.","Desça com controle.",46,45,46,63)),
        "extra_push_pike" to g(c("Quadril","Eleve o quadril.","Mantenha o quadril elevado.",45,15,44,28),c("Braços","Mãos firmes.","Flexione os braços com amplitude confortável.",77,81,66,71)),
        "extra_push_scapula" to g(c("Escápulas","Braços estendidos, aproxime levemente as escápulas.","Empurre o chão afastando as escápulas.",67,32,67,29),c("Cotovelos","Mantenha braços estendidos.","Não transforme em flexão de cotovelos.",62,63,66,62)),
        "extra_sumo_squat" to g(c("Base","Pés afastados, pontas levemente para fora.","Mantenha os pés firmes.",35,90,35,90),c("Joelhos","Alinhe joelhos e pés.","Flexione quadril e joelhos de forma confortável.",40,65,36,69)),
        "extra_reverse_lunge" to g(c("Tronco","Comece em pé com equilíbrio.","Preserve o tronco estável.",50,31,51,34),c("Passo","Pés firmes.","Leve uma perna para trás e dobre os joelhos.",48,84,44,81)),
        "extra_walk_lunge" to g(c("Joelho","Dê um passo controlado.","Retorne ao apoio estável.",65,57,51,65),c("Tronco","Mantenha a postura ereta.","Não balance ao avançar.",51,30,50,30)),
        "extra_squat_calf" to g(c("Quadril","Flexione quadril e joelhos.","Estenda quadril e joelhos.",48,60,47,53),c("Pés","Apoie toda a planta dos pés.","Eleve os calcanhares de forma controlada.",55,87,49,88)),
        "extra_side_plank_full" to g(c("Ombro","Apoie o cotovelo sob o ombro.","Mantenha o ombro estável.",16,52,20,44),c("Quadril","Prepare o alinhamento lateral.","Eleve o quadril, sem rodar o tronco.",48,75,48,64)),
        "extra_hollow_hold" to g(c("Lombar","Mantenha contato confortável com o solo.","Sustente sem arquear a lombar.",48,80,47,81),c("Pernas","Joelhos dobrados.","Mantenha a posição e respire.",66,47,64,47)),
        "extra_clamshell" to g(c("Pelve","Quadril empilhado e tronco estável.","Não role a pelve para trás.",48,69,49,70),c("Joelhos","Joelhos dobrados e pés juntos.","Abra o joelho superior sem separar os pés.",70,70,71,52)),
        "extra_side_leg_raise" to g(c("Pelve","Deite de lado com quadril estável.","Não gire a pelve ao elevar.",48,72,49,66),c("Perna","Perna superior alinhada.","Eleve com controle e sem impulso.",80,80,80,52)),
        "extra_bridge_march" to g(c("Pelve","Eleve o quadril sem arquear a lombar.","Mantenha a pelve nivelada.",49,61,49,60),c("Pernas","Pés apoiados.","Eleve um pé alternadamente.",74,47,65,35)),
        "extra_ham_walkout" to g(c("Quadril","Comece em ponte.","Mantenha a altura do quadril que for tolerável.",53,65,49,67),c("Calcanhares","Pés próximos ao corpo.","Afaste os calcanhares em pequenos passos.",80,83,90,82)),
        "extra_singleleg_hinge" to g(c("Quadril","Equilibre-se sobre uma perna.","Incline pelo quadril, sem curvar a coluna.",50,43,53,52),c("Perna de apoio","Joelho levemente flexionado.","Mantenha pé e joelho estáveis.",50,80,55,81)),
        "extra_bulgarian" to g(c("Apoio traseiro","Confirme a estabilidade do banco.","Mantenha o pé apoiado atrás.",28,67,26,65),c("Perna da frente","Pé firme.","Flexione o joelho alinhado ao pé.",58,67,68,66)),
        "extra_hang" to g(c("Pegada","Confirme a resistência da barra.","Sustente com pegada firme, sem balanço.",42,8,42,8),c("Ombros","Use apoio para alcançar a barra.","Mantenha ombros confortáveis e respire.",48,30,48,30)),
        "extra_scapular_pull" to g(c("Ombros","Comece em suspensão controlada.","Ative as escápulas sem encolher o pescoço.",46,30,46,27),c("Cotovelos","Braços estendidos.","Não flexione os cotovelos.",40,18,40,18)),
        "extra_chinup" to g(c("Pegada","Palmas voltadas para você.","Mantenha os punhos alinhados.",42,8,42,8),c("Tronco","Estabilize o corpo.","Puxe sem balanço, sem forçar o pescoço.",50,37,50,20)),
        "extra_negative_pull" to g(c("Apoio","Use degrau firme para alcançar a posição alta.","Use o degrau para terminar com segurança.",50,74,50,86),c("Braços","Comece com controle.","Desça devagar, sem soltar a barra.",41,16,43,21)),
        "extra_parallel_dip" to g(c("Pegada","Barras firmes e punhos estáveis.","Mantenha o apoio durante a descida.",42,53,43,53),c("Ombros","Comece com braços estendidos.","Flexione os cotovelos em amplitude confortável.",47,26,47,34)),
        "extra_bear_crawl" to g(c("Apoio","Mãos e pontas dos pés no chão.","Alterne mão e pé opostos.",71,81,72,80),c("Quadril","Joelhos próximos do chão.","Evite elevar e girar o quadril.",50,43,46,42)),
        "extra_step_burpee" to g(c("Tronco","Comece de pé.","Desça as mãos com controle.",49,32,74,48),c("Pés","Base firme.","Recue um pé por vez para a prancha; retorne pela mesma sequência.",49,89,34,83)),
        "extra_decline_push" to g(c("Apoio","Pés em degrau estável.","Preserve o apoio dos pés.",17,40,17,40),c("Tronco","Mantenha o corpo alinhado.","Flexione braços sem arquear a lombar.",53,46,53,57))
    )
}
