package br.com.atlasfit

import android.widget.LinearLayout
import android.content.Intent
import android.net.Uri

internal data class GoalGuide(val title:String,val short:String,val art:String,val strategy:String,val training:String,val nutrition:String,val check:String)
internal class StronghiEducation(private val ui:MainActivity) {
    companion object {
        val goals=listOf(
            GoalGuide("Recomposição","Menos gordura, preservar músculos","front_raise","Combine força, alimentação suficiente e redução gradual de gordura, sem dietas extremas.","Treine os principais grupos musculares 2–3 vezes por semana conforme experiência. Mantenha a carga e caminhe em ritmo tolerável.","Priorize proteína, legumes, feijão, frutas e carboidratos para sustentar o treino. Um pequeno déficit energético pode ser adequado se houver indicação; evite cortar refeições ou perder força.","Cintura, tendência de gordura, força e energia. Peso estável não significa ausência de progresso."),
            GoalGuide("Hipertrofia","Construir volume muscular","bench","Ganhe massa com estímulo progressivo, energia adequada e recuperação. Não há garantia de ganho mensal.","Comece com volume tolerável. Distribua os grupos pela semana; aumente repetições ou carga quando a execução estiver estável. Volumes próximos de 10 séries semanais por músculo podem favorecer hipertrofia em adultos treináveis, sem obrigação de atingir isso de imediato.","Evite déficit agressivo. Para muitos adultos saudáveis que treinam, 1,4–2,0 g/kg/dia de proteína é referência geral. Distribua proteína nas refeições e mantenha carboidratos suficientes. Necessidades renais e clínicas exigem individualização.","Cargas para repetições comparáveis, séries realizadas, medidas de peitoral e braços, cintura e recuperação."),
            GoalGuide("Força","Melhorar desempenho","squat","Construa força por técnica e sobrecarga gradual; não é preciso testar o máximo.","Priorize movimentos multiarticulares com supervisão quando necessário. Descanso suficiente, cargas submáximas, progressão conservadora. Evite falha frequente e tentativas máximas sem experiência.","Energia adequada, proteína distribuída, carboidratos próximos aos treinos conforme tolerância. Não use estimulantes para mascarar fadiga.","Repetições e carga no mesmo exercício, técnica, desconforto e recuperação."),
            GoalGuide("Condicionamento","Mais resistência e disposição","treadmill","Eleve a capacidade aeróbica gradualmente e mantenha força muscular.","Comece com caminhadas ou bicicleta em ritmo conversável, aumente a duração antes da intensidade. Inclua força e dias de recuperação.","Alimentação variada, água conforme sede e suor, energia suficiente. Em sessões longas, intensas ou em calor, a estratégia pode precisar de carboidratos e eletrólitos individualizados.","Minutos ativos, percepção de esforço, recuperação e regularidade; sem perseguir frequência cardíaca máxima.")
        )
    }
    private fun block(page:LinearLayout,title:String,body:String) {
        val card=ui.card(page)
        ui.line(card,title,18,accentColor,bold=true)
        ui.line(card,body,15)
    }
    fun show(initial:Int?=null) {
        val page=ui.screen("fuel","STRONGHI Fuel")
        ui.line(page,"Guia educacional de treino, alimentação e recuperação para adultos. Não é dieta individual nem prescrição médica.",14,mutedColor)
        val chosen=(initial ?: ui.store.objectPref("personalProfile").optInt("goal",0)).coerceIn(0,3)
        val g=goals[chosen]
        val row1=ui.row(page);val row2=ui.row(page)
        goals.forEachIndexed { i,item->ui.button(if(i<2)row1 else row2,item.title,weighted=true,primary=i==chosen){ show(i) } }
        val hero=ui.card(page,true)
        val ex=ExerciseGuides.exercises.first { ExerciseGuides[it].id==g.art }
        hero.addView(ExerciseArt.phase(ui,ExerciseGuides[ex],true),LinearLayout.LayoutParams(-1,ui.dp(200)))
        ui.line(hero,g.title,24,bold=true);ui.line(hero,g.strategy,15)
        block(page,"01 · Treinamento",g.training)
        block(page,"02 · Alimentação diária",g.nutrition)
        ui.section(page,"Nutrição em torno do treino")
        val timing=ui.card(page)
        val phases=listOf("Pré-treino","Durante","Pós-treino")
        val nav=ui.row(timing)
        val panel=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL }
        val tabs=mutableListOf<android.widget.Button>()
        fun renderPhase(index:Int){
            panel.removeAllViews()
            tabs.forEachIndexed { i,button ->
                button.setTextColor(if(i==index)backgroundColor else accentColor)
                button.background=ui.surface(if(i==index)accentColor else panelColor,16,outlineColor)
                button.isSelected=i==index
            }
            panel.addView(FuelArt(ui,index),LinearLayout.LayoutParams(-1,ui.dp(170)))
            val title=listOf("Energia e conforto","Hidratação e desempenho","Recuperação muscular")[index]
            val descriptions=listOf(
                "1–3 h antes, conforme tolerância. Refeições maiores podem exigir mais tempo. Evite refeições volumosas se causam náusea.",
                "Água costuma bastar para sessões habituais de musculação de 20–60 min. Ajuste pela sede, temperatura e suor; não force ingestão excessiva.",
                "Nas horas seguintes, combine proteína e carboidrato. O total diário importa mais que uma janela rígida."
            )
            val examples=listOf(
                listOf("Banana + aveia + iogurte","Arroz + frango + legumes","Pão integral + ovos"),
                listOf("Água durante o treino habitual","Em treinos prolongados e intensos: avaliar carboidratos e eletrólitos individualmente"),
                listOf("Frango + arroz + feijão + vegetais","Ovos + batata","Iogurte + fruta + aveia")
            )
            ui.line(panel,title,20,bold=true)
            examples[index].forEach { ui.line(panel,"•  "+it,15) }
            ui.line(panel,descriptions[index],14,mutedColor)
            ui.line(panel,"Ilustração de exemplos alimentares, não porções prescritas.",12,mutedColor)
        }
        phases.forEachIndexed { i,label->tabs.add(ui.button(nav,label,weighted=true,compact=true){renderPhase(i)}) }
        timing.addView(panel)
        renderPhase(0)
        block(page,"Prato do dia","Fontes proteicas: ovos, peixe, frango, iogurte, tofu, feijão. Energia: arroz, batata, aveia, frutas. Fibras: feijão, hortaliças, frutas e grãos integrais. Gorduras: azeite e castanhas. Ajuste por tolerância e condições clínicas.")
        block(page,"Sono e recuperação","Para a maioria dos adultos, 7–9 h de sono é uma referência útil. Inclua descanso, mantenha horários regulares e reduza a intensidade se a recuperação estiver ruim. Dor articular ou sintomas novos não devem ser ignorados.")
        block(page,"Como medir resultados",g.check)
        block(page,"Plano em etapas","Primeiro mês: adaptação e técnica. Até 90 dias: consistência, progressão tolerável e reavaliação. Depois: ajuste metas pela evolução real. Não há prazo garantido.")
        block(page,"Segurança","Palpitações novas ou persistentes precisam de avaliação antes de intensificar o exercício. Dor no peito, falta de ar importante, desmaio ou dor abdominal intensa: procure atendimento imediato. Não há recomendação de medicamentos ou estimulantes. Dietas e metas individualizadas com profissionais.")
        ui.section(page,"Fontes e leitura")
        for((title,url) in listOf("ACSM · Treinamento de força, 2026" to "https://pubmed.ncbi.nlm.nih.gov/41843416/","ISSN · Proteína e exercício" to "https://pubmed.ncbi.nlm.nih.gov/28642676/","ISSN · Nutrição ao redor do treino" to "https://pubmed.ncbi.nlm.nih.gov/28919842/")) {
            ui.button(page,title){runCatching{ui.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}.onFailure{ui.message("Navegador indisponível")}}
        }
        ui.button(page,"Voltar à avaliação de objetivos",primary=true){ui.openCoach()}
        ui.button(page,"Meu relatório de evolução"){ui.openAnalytics()}
    }
}
