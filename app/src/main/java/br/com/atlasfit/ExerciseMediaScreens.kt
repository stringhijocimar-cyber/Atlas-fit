package br.com.atlasfit

import android.app.AlertDialog
import android.content.DialogInterface
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView

private val secondaryColor = 0xffedbf71.toInt()
private const val FRAME_HOLD_MS = 1050L

internal class ExerciseMediaScreens(private val ui: MainActivity) {
    fun overview(page:LinearLayout,exercise:Exercise,compact:Boolean=false) {
        val guide=ExerciseGuides[exercise]
        val panel=ui.card(page,highlighted=true)
        val has=ExerciseVisuals.has(ui,guide)
        if(compact && has){
            val row=ui.row(panel).apply { gravity=Gravity.CENTER_VERTICAL }
            row.addView(ExerciseArt.phase(ui,guide,end=true),
                LinearLayout.LayoutParams(ui.dp(105),ui.dp(105)).apply { marginEnd=ui.dp(11) })
            val labels=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL }
            row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            muscleLegend(labels,guide)
        }else{
            ui.line(panel,guide.equipment.uppercase(ptBr),12,accentColor,bold=true)
            if(has){
                val row=ui.row(panel)
                for(i in 0..1){
                    val column=LinearLayout(ui).apply { orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL }
                    row.addView(column,LinearLayout.LayoutParams(0,-2,1f).apply { if(i==0)marginEnd=ui.dp(6) })
                    column.addView(ExerciseArt.phase(ui,guide,end=i==1),LinearLayout.LayoutParams(-1,ui.dp(142)))
                    ui.line(column,ExerciseVisuals.label(guide.id,i).uppercase(ptBr),11,mutedColor,bold=true)
                }
            }else ui.line(panel,"Poses em revisão. Consulte a ficha técnica e o vídeo.",12,mutedColor)
            muscleLegend(panel,guide)
        }
        if(has) {
            ui.button(panel,"▶  Movimento em 2 fases",primary=true){movement(exercise,guide)}
            ui.button(panel,"Guia visual de execução"){visualTechnique(exercise,guide)}
        }
        val controls=ui.row(panel)
        ui.button(controls,"Ficha técnica e músculos",weighted=true){technical(exercise,guide)}
        ExerciseGuides.apparatus(guide)?.let { app ->
            ui.button(controls,"Equipamento",weighted=true){equipment(guide,app)}
        }
        if(!has)videoButton(panel,exercise)
    }

    private fun muscleLegend(panel:LinearLayout,guide:ExerciseGuide){
        ui.line(panel,"●  PRINCIPAIS",10,successColor,bold=true).letterSpacing=.07f
        ui.line(panel,guide.primary,13).setPadding(0,0,0,ui.dp(4))
        if(guide.secondary.isNotBlank()){
            ui.line(panel,"●  AUXILIARES",10,secondaryColor,bold=true).letterSpacing=.07f
            ui.line(panel,guide.secondary,13,mutedColor).setPadding(0,0,0,ui.dp(4))
        }
    }

    private fun movement(exercise:Exercise,guide:ExerciseGuide) {
        val body=dialogBody()
        val art=ExerciseArt.phase(ui,guide)
        body.addView(art,LinearLayout.LayoutParams(-1,ui.dp(320)))
        val caption=ui.line(body,"Fase 1 de 2 · ${ExerciseVisuals.label(guide.id,0)}",13,accentColor,bold=true)
        ui.line(body,if(ExerciseVisuals.hasEnhanced(ui,guide.id))
            "Duas poses realistas · ilustração educativa" else "Duas poses ilustrativas originais",12,mutedColor)
        val phases=ui.row(body)
        lateinit var toggle:Button
        var playing=guide.id !in setOf("home_plank","extra_wall_sit","extra_side_plank","extra_tandem","extra_single_balance")
        var hold=FRAME_HOLD_MS
        fun showFrame(phase:Int){
            art.frame=phase
            caption.text="Fase ${phase+1} de 2 · ${ExerciseVisuals.label(guide.id,phase)}"
        }
        val playback=object:Runnable{
            override fun run(){
                if(!playing || !art.isAttachedToWindow)return
                showFrame((art.frame+1)%2)
                art.postDelayed(this,hold)
            }
        }
        fun play(value:Boolean){
            playing=value;art.removeCallbacks(playback)
            toggle.text=if(value)"Pausar" else "▶  Reproduzir"
            if(value)art.postDelayed(playback,hold)
        }
        for(i in 0..1)ui.button(phases,ExerciseVisuals.label(guide.id,i),weighted=true){play(false);showFrame(i)}
        toggle=ui.button(body,if(playing)"Pausar" else "▶  Reproduzir",primary=true){play(!playing)}
        val speeds=ui.row(body)
        ui.button(speeds,"Ritmo normal",weighted=true){hold=FRAME_HOLD_MS;play(playing)}
        ui.button(speeds,"Câmera lenta",weighted=true){hold=1800L;play(playing)}
        if(guide.id in setOf("home_plank","extra_wall_sit","extra_side_plank","extra_tandem","extra_single_balance")){
            ui.line(body,"Este exercício é uma sustentação. As poses mostram preparação e postura final. Não execute como repetição veloz.",12,mutedColor)
        }
        muscleLegend(body,guide)
        ui.button(body,"Guia visual de execução"){play(false);visualTechnique(exercise,guide)}
        ui.button(body,"Ficha técnica e músculos"){play(false);technical(exercise,guide)}
        videoButton(body,exercise)
        val dlg=dialog(exercise.name,body)
        dlg.setOnDismissListener { playing=false;art.removeCallbacks(playback) }
        dlg.show()
        // Start after the view is attached. The play button and manual phases remain usable.
        art.post { if(art.isAttachedToWindow && playing)play(true) }
    }

    private fun visualTechnique(exercise:Exercise,guide:ExerciseGuide){
        val visual=ExerciseCueCatalog[guide.id] ?: return
        val body=dialogBody()
        val art=ExerciseArt.phase(ui,guide).apply { visualGuide=visual }
        body.addView(art,LinearLayout.LayoutParams(-1,ui.dp(320)))
        val caption=ui.line(body,"Fase 1 de 2 · ${ExerciseVisuals.label(guide.id,0)}",13,accentColor,bold=true)
        val controls=ui.row(body)
        val phaseButtons=mutableListOf<Button>()
        val details=mutableListOf<android.widget.TextView>()
        val directionHint=ui.line(body,"",12,mutedColor)
        fun showFrame(i:Int){
            art.frame=i
            caption.text="Fase ${i+1} de 2 · ${ExerciseVisuals.label(guide.id,i)}"
            phaseButtons.forEachIndexed{index,button->
                button.isSelected=index==i
                button.text=(if(index==i)"✓  " else "")+ExerciseVisuals.label(guide.id,index)
            }
            details.forEachIndexed{index,detail->detail.text=if(i==0)visual.cues[index].start else visual.cues[index].end}
            directionHint.text=if(i==0 && visual.direction!=null)
                "A seta indica o sentido ilustrativo do movimento." else
                "Os números indicam os pontos de atenção desta postura."
        }
        for(i in 0..1)phaseButtons.add(ui.button(controls,ExerciseVisuals.label(guide.id,i),weighted=true){showFrame(i)})
        visual.cues.forEachIndexed{index,cue->
            val panel=ui.card(body)
            ui.line(panel,"${index+1} · ${cue.title}",15,if(index==0)successColor else accentColor,bold=true)
            details.add(ui.line(panel,cue.start,14))
        }
        ui.section(body,"O que evitar")
        ui.line(body,ExerciseKnowledgeBase[guide.id].avoid,14)
        ui.line(body,"Marcações ilustrativas de postura e direção; não medem ângulos nem substituem avaliação profissional. Respeite uma amplitude confortável.",12,mutedColor)
        videoButton(body,exercise)
        showFrame(0)
        dialog("Guia visual · ${exercise.name}",body).show()
    }

    private fun technical(exercise:Exercise,guide:ExerciseGuide){
        val knowledge=ExerciseKnowledgeBase[guide.id]
        val body=dialogBody()
        ui.line(body,knowledge.category.uppercase(ptBr),11,accentColor,bold=true)
        muscleLegend(body,guide)
        ui.section(body,"Onde o exercício atua")
        val image=ExerciseArt(ui,ExerciseVisuals.anatomyPath(knowledge.regions.first()))
        body.addView(image,LinearLayout.LayoutParams(-1,ui.dp(245)))
        val regionCaption=ui.line(body,ExerciseKnowledgeBase.regionNames.getValue(knowledge.regions.first()),13,successColor,bold=true)
        if(knowledge.regions.size>1){
            ui.line(body,"Selecione uma região muscular",12,mutedColor)
            for(group in knowledge.regions.chunked(2)){
                val row=ui.row(body)
                for(region in group)ui.button(row,ExerciseKnowledgeBase.regionNames.getValue(region),weighted=true){
                    image.setSequence(ExerciseVisuals.anatomyPath(region),1)
                    regionCaption.text=ExerciseKnowledgeBase.regionNames.getValue(region)
                }
            }
        }
        ui.line(body,"Ilustração anatômica gerada; destaque regional aproximado, não medição da ativação nem diagnóstico.",12,mutedColor)
        ui.section(body,"Por que fazer?")
        ui.line(body,knowledge.purpose,14)
        ui.section(body,"Benefícios para o treino")
        ui.line(body,knowledge.benefit,14)
        if(ExerciseVisuals.has(ui,guide))ui.button(body,"Guia visual de execução"){visualTechnique(exercise,guide)}
        ui.section(body,"Preparação")
        ui.line(body,guide.setup,14)
        ui.section(body,"Execução")
        ui.line(body,guide.execution,14)
        ui.section(body,"Erros a evitar")
        ui.line(body,knowledge.avoid,14)
        ui.line(body,if(knowledge.category=="Força e hipertrofia")
            "O ganho muscular depende de estímulo progressivo, volume adequado, consistência e recuperação; nenhum exercício isolado garante hipertrofia."
            else "Adapte a duração, intensidade e amplitude ao seu nível. Este objetivo não equivale a um treino de hipertrofia.",12,mutedColor)
        ui.line(body,ExerciseKnowledgeBase.sourceText,11,mutedColor)
        videoButton(body,exercise)
        dialog("Ficha técnica · ${exercise.name}",body).show()
    }

    private fun equipment(guide:ExerciseGuide,apparatus:Apparatus){
        val body=dialogBody()
        body.addView(ExerciseArt(ui,apparatus.imagePath),LinearLayout.LayoutParams(-1,ui.dp(245)))
        ui.line(body,"Modelo ilustrativo",12,mutedColor)
        ui.section(body,"Como ajustar")
        ui.line(body,guide.setup,15)
        dialog(apparatus.name,body).show()
    }
    fun videoButton(panel:LinearLayout,exercise:Exercise){
        val video=ExerciseVideos[ExerciseGuides[exercise]]
        ui.button(panel,if(video.id.isBlank())"Pesquisar execução no YouTube" else "▶  Ver execução no YouTube"){ui.video(exercise)}
        ui.line(panel,video.credit,12,mutedColor)
    }
    private fun dialogBody()=LinearLayout(ui).apply {
        orientation=LinearLayout.VERTICAL;setPadding(ui.dp(17),ui.dp(6),ui.dp(17),ui.dp(8))
    }
    private fun dialog(title:String,body:LinearLayout):AlertDialog=
        AlertDialog.Builder(ui).setTitle(title)
            .setView(ScrollView(ui).apply { addView(body) })
            .setNegativeButton("Fechar",null).create().apply {
                setOnShowListener {
                    window?.setBackgroundDrawable(ui.surface(panelColor,22,outlineColor))
                    getButton(DialogInterface.BUTTON_NEGATIVE).setTextColor(accentColor)
                }
            }
}

