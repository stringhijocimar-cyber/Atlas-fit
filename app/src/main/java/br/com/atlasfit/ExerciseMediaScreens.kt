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
    fun overview(page: LinearLayout, exercise: Exercise, compact: Boolean = false) {
        val guide = ExerciseGuides[exercise]
        val panel = ui.card(page, highlighted = true)
        val original=guide.id !in MotionCatalog.homeIds
        if(!original){
            ui.line(panel,guide.equipment.uppercase(ptBr),12,accentColor,bold=true)
            muscleLegend(panel,guide)
            ui.line(panel,guide.setup,13,mutedColor)
        } else if (compact) {
            val row = ui.row(panel).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(ExerciseArt.phase(ui, guide, end = true),
                LinearLayout.LayoutParams(ui.dp(105), ui.dp(105)).apply { marginEnd = ui.dp(11) })
            val labels = LinearLayout(ui).apply { orientation = LinearLayout.VERTICAL }
            row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            muscleLegend(labels, guide)
        } else {
            ui.line(panel, guide.equipment.uppercase(ptBr), 12, accentColor, bold = true)
            val row = ui.row(panel)
            listOf("INÍCIO", "FINAL").forEachIndexed { phase, title ->
                val column = LinearLayout(ui).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                row.addView(column, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (phase == 0) marginEnd = ui.dp(6)
                })
                column.addView(ExerciseArt.phase(ui, guide, end = phase == 1),
                    LinearLayout.LayoutParams(-1, ui.dp(142)))
                ui.line(column, title, 11, mutedColor, bold = true)
            }
            muscleLegend(panel, guide)
        }
        val controls = ui.row(panel)
        if(FlexibleCatalog.entries.none { it.guide.id==guide.id }) {
            ui.button(controls,"Ver poses originais",weighted=true) { movement(exercise,guide) }
        } else ui.line(panel,"Demonstração tridimensional · instruções de execução",12,mutedColor)
        if (Human3DView.supports(guide.id)) ui.button(panel,"▶  Animação 3D interativa",primary=true) { threeD(exercise,guide) }
        ExerciseGuides.apparatus(guide)?.let { apparatus ->
            ui.button(controls, "Equipamento", weighted = true) { equipment(guide, apparatus) }
        }
    }

    private fun threeD(exercise:Exercise,guide:ExerciseGuide) {
        val body=dialogBody()
        ui.line(body,"STRONGHI MOTION · PRÉVIA 3D",11,accentColor,bold=true)
        val scene=Human3DView(ui,guide.id) { ui.message("Visualizador 3D indisponível neste aparelho. Consulte as instruções e o vídeo.") }
        body.addView(scene,LinearLayout.LayoutParams(-1,ui.dp(340)))
        ui.line(body,if(guide.id=="treadmill")"Ciclo de caminhada contínuo · arraste para girar · dois dedos para ampliar" else "Arraste para girar · dois dedos para ampliar",13,mutedColor)
        val row=ui.row(body)
        var playing=true
        var slow=false
        lateinit var toggle:Button
        toggle=ui.button(row,"Pausar",weighted=true,primary=true) { playing=!playing;scene.play(playing);toggle.text=if(playing)"Pausar" else "Reproduzir" }
        ui.button(row,"Reiniciar",weighted=true) { scene.restart() }
        val phases=ui.row(body)
        for(i in 0..3)ui.button(phases,"${i+1}",weighted=true){playing=false;scene.seekPhase(i);toggle.text="Reproduzir"}
        ui.line(body,"Quatro posições · selecione 1 a 4 para examinar o gesto",12,mutedColor)
        val angles=ui.row(body)
        ui.button(angles,"Frente",weighted=true) { scene.angle(0f) }
        ui.button(angles,"Perfil",weighted=true) { scene.angle(90f) }
        ui.button(angles,"Costas",weighted=true) { scene.angle(180f) }
        lateinit var speed:Button
        speed=ui.button(body,"Velocidade: normal") { slow=!slow;scene.slow(slow);speed.text=if(slow)"Velocidade: lenta" else "Velocidade: normal" }
        var preserve=true
        lateinit var skin:Button
        skin=ui.button(body,"Malha: preservar volume") {
            preserve=!preserve;scene.preserveVolume(preserve)
            skin.text=if(preserve)"Malha: preservar volume" else "Malha: original (comparação)"
        }
        muscleLegend(body,guide)
        ui.line(body,"Modelo 3D com regiões musculares aproximadas; animação ilustrativa, não captura de movimento. Consulte o vídeo para técnica e ajuste do aparelho.",13,mutedColor)
        ui.section(body,"Execução")
        ui.line(body,guide.setup,14)
        ui.line(body,guide.execution,14)
        ui.line(body,"Respire continuamente, use amplitude confortável e evite impulsos ou dor. Equipamentos são representações simplificadas.",13,mutedColor)
        if(guide.id !in MotionCatalog.homeIds)ui.button(body,"Ver ilustrações originais") { scene.play(false);playing=false;toggle.text="Reproduzir"; movement(exercise,guide) }
        videoButton(body,exercise)
        val dlg=dialog(exercise.name,body)
        dlg.setOnDismissListener { scene.onPause() }
        dlg.show()
        scene.onResume()
    }

    private fun muscleLegend(panel: LinearLayout, guide: ExerciseGuide) {
        val mobility = guide.apparatus == null && guide.id !in MotionCatalog.homeIds
        ui.line(panel, if (mobility) "OBJETIVO" else "●  PRINCIPAIS", 10, successColor, bold = true)
            .letterSpacing = .07f
        ui.line(panel, guide.primary, 13).setPadding(0, 0, 0, ui.dp(4))
        if (guide.secondary.isNotBlank()) {
            ui.line(panel, "●  AUXILIARES", 10, secondaryColor, bold = true).letterSpacing = .07f
            ui.line(panel, guide.secondary, 13, mutedColor).setPadding(0, 0, 0, ui.dp(4))
        }
    }

    private fun continuous(exercise:Exercise,guide:ExerciseGuide) {
        val body=dialogBody()
        ui.line(body,"MODELO ANATÔMICO ORIGINAL",11,accentColor,bold=true)
        val motion=AnatomicalMotionView(ui,guide)
        body.addView(motion,LinearLayout.LayoutParams(-1,ui.dp(320)))
        val caption=ui.line(body,"Movimento ilustrativo · transição entre poses",13,mutedColor)
        val row=ui.row(body)
        var playing=true
        var slow=false
        var original=false
        lateinit var toggle:Button
        fun play(value:Boolean) { playing=value; motion.playing=value;toggle.text=if(value)"Pausar" else "Reproduzir" }
        toggle=ui.button(row,"Pausar",weighted=true,primary=true) { play(!playing) }
        ui.button(row,"Reiniciar",weighted=true) { motion.reset() }
        val phases=ui.row(body)
        ui.button(phases,"Início",weighted=true) { play(false);motion.seek(0f) }
        ui.button(phases,"Final",weighted=true) { play(false);motion.seek(1f) }
        lateinit var speed:Button
        speed=ui.button(body,"Velocidade: normal") { slow=!slow; motion.slow=slow;speed.text=if(slow)"Velocidade: lenta" else "Velocidade: normal" }
        lateinit var mode:Button
        mode=ui.button(body,"Ver apenas poses originais") {
            original=!original;motion.originalOnly=original
            mode.text=if(original)"Ativar transição anatômica" else "Ver apenas poses originais"
            caption.text=if(original)"Posições originais · sem interpolação" else "Movimento ilustrativo · transição entre poses"
        }
        muscleLegend(body,guide)
        ui.line(body,"Imagens anatômicas originais com poses intermediárias estimadas; não é uma captura 3D real. Para conferir a técnica, assista ao vídeo.",13,mutedColor)
        videoButton(body,exercise)
        val dlg=dialog(exercise.name,body)
        dlg.setOnDismissListener { motion.playing=false }
        dlg.show()
    }

    private fun phaseAssets(id:String):List<String>?=when(id){
        "treadmill"->(0..3).map { "motion_phases/treadmill_$it.webp" }
        "front_raise","incline","pec_deck"->listOf("motion_render/${id}_start.webp","motion_render/${id}_end.webp")
        else->null
    }

    private fun movement(exercise: Exercise, guide: ExerciseGuide) {
        val body = dialogBody()
        val art = ExerciseArt.phase(ui, guide)
        body.addView(art, LinearLayout.LayoutParams(-1, ui.dp(285)))
        val caption = ui.line(body, "Fase 1 de 2 · Início", 13, accentColor, bold = true)
        val desc=ui.line(body,"Poses originais. Para movimento real, veja o vídeo.",12,mutedColor)
        val phases = ui.row(body)
        lateinit var animationButton: Button
        var playing = true
        var hold = FRAME_HOLD_MS
        var enhanced=false
        var count=2
        val alt=phaseAssets(guide.id)
        val phaseButtons=mutableListOf<Button>()

        fun showFrame(phase: Int) {
            art.frame=phase
            val label=if(count==4)listOf("Contato inicial","Passagem","Contato oposto","Passagem oposta")[phase]
                else if(phase==0)"Início" else "Final"
            caption.text="Fase ${phase+1} de $count · $label"
        }
        val playback = object : Runnable {
            override fun run() {
                if (!playing || !art.isAttachedToWindow) return
                showFrame((art.frame+1)%count)
                art.postDelayed(this, hold)
            }
        }
        fun play(enabled: Boolean) {
            playing = enabled
            art.removeCallbacks(playback)
            animationButton.text = if (enabled) "Pausar" else "▶  Reproduzir"
            if (enabled) art.postDelayed(playback, hold)
        }
        fun mode(enable:Boolean){
            enhanced=enable
            count=if(enhanced)alt?.size?:2 else 2
            art.setSequence(guide.movementPath,count,if(enhanced)alt else null)
            desc.text=if(enhanced && count==4)"Quatro poses renderizadas separadamente · prévia; sem deformação de imagem."
                else if(enhanced)"Ilustrações de alta resolução recuperadas da versão 4.9." else "Poses originais preservadas. Para movimento real, veja o vídeo."
            for(i in 0..3){
                phaseButtons[i].visibility=if(i<count)android.view.View.VISIBLE else android.view.View.GONE
                phaseButtons[i].text=if(count==2)if(i==0)"Início" else "Final" else "${i+1}"
            }
            showFrame(0);play(playing)
        }
        for(i in 0..3){phaseButtons.add(ui.button(phases,"${i+1}",weighted=true){play(false);showFrame(i)})}
        animationButton=ui.button(body,"Pausar",primary=true){play(!playing)}
        val speeds=ui.row(body)
        ui.button(speeds,"Ritmo normal",weighted=true) { hold=if(count==4)520L else FRAME_HOLD_MS;play(playing) }
        ui.button(speeds,"Câmera lenta",weighted=true) { hold=if(count==4)1050L else 1800L;play(playing) }
        if(alt!=null){
            lateinit var switch:Button
            switch=ui.button(body,"Ver poses originais") {
                mode(!enhanced)
                hold=if(count==4)520L else FRAME_HOLD_MS
                switch.text=if(enhanced)"Ver poses originais" else if(alt.size==4)"Ver sequência de 4 fases" else "Ver poses HD"
                play(playing)
            }
            mode(true)
            hold=if(count==4)520L else FRAME_HOLD_MS
        } else mode(false)
        muscleLegend(body, guide)
        videoButton(body, exercise)

        val dialog = dialog(exercise.name, body)
        dialog.setOnDismissListener { art.removeCallbacks(playback) }
        dialog.show()
        play(true)
    }

    private fun equipment(guide: ExerciseGuide, apparatus: Apparatus) {
        val body = dialogBody()
        body.addView(ExerciseArt(ui, apparatus.imagePath), LinearLayout.LayoutParams(-1, ui.dp(245)))
        ui.line(body, "Modelo ilustrativo", 12, mutedColor)
        ui.section(body, "Como ajustar")
        ui.line(body, guide.setup, 15)
        dialog(apparatus.name, body).show()
    }

    fun videoButton(panel: LinearLayout, exercise: Exercise) {
        val video = ExerciseVideos[ExerciseGuides[exercise]]
        ui.button(panel, if(video.id.isBlank()) "Pesquisar execução no YouTube" else "▶  Ver execução no YouTube") { ui.video(exercise) }
        ui.line(panel, video.credit, 12, mutedColor)
    }

    private fun dialogBody() = LinearLayout(ui).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ui.dp(17), ui.dp(6), ui.dp(17), ui.dp(8))
    }

    private fun dialog(title: String, body: LinearLayout): AlertDialog =
        AlertDialog.Builder(ui).setTitle(title)
            .setView(ScrollView(ui).apply { addView(body) })
            .setNegativeButton("Fechar", null)
            .create()
            .apply {
                setOnShowListener {
                    window?.setBackgroundDrawable(ui.surface(panelColor, 22, outlineColor))
                    getButton(DialogInterface.BUTTON_NEGATIVE).setTextColor(accentColor)
                }
            }
}
