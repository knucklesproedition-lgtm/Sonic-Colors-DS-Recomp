package com.sonicrecomp.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

/** Ajustes agrupados en tarjetas: pantalla, rendimiento y calidad, audio, controles y cinematicas. */
class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Ajustes"
        val prefs = Prefs(this)
        CutsceneLibrary.ensureDirs(this)
        val col = Ui.column(this)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        fun label(card: LinearLayout, s: String, hint: String? = null) {
            card.addView(Ui.text(this, s, 15f, Color.WHITE, true))
            if (hint != null) card.addView(Ui.muted(this, hint))
        }
        fun gap(card: LinearLayout) { card.addView(Ui.spacer(this, 10)) }

        // ---------------- PANTALLA ----------------
        col.addView(Ui.sectionHeader(this, "Pantalla"))
        val screen = Ui.card(this)
        label(screen, "Orientación del juego")
        screen.addView(Ui.chips(this, arrayOf("Automática", "Vertical", "Horizontal"), prefs.orientation) { prefs.orientation = it })
        gap(screen)
        label(screen, "Disposición de las pantallas")
        screen.addView(Ui.chips(this, arrayOf("Iguales", "Superior grande", "Táctil grande", "Solo superior", "Solo inferior"), prefs.layoutMode) { prefs.layoutMode = it })
        gap(screen)
        screen.addView(Ui.switchRow(this, "Intercambiar pantallas", "Arriba ↔ abajo (o izquierda ↔ derecha). También con el botón ⇄ del juego.", prefs.swapped) { prefs.swapped = it })
        screen.addView(Ui.sliderRow(this, { p -> "Tamaño de la pantalla grande: ${50 + p}%" }, 35, ((prefs.bigRatio - 0.5f) * 100).toInt().coerceIn(0, 35)) { p -> prefs.bigRatio = 0.5f + p / 100f })
        col.addView(screen)

        // ---------------- RENDIMIENTO Y CALIDAD ----------------
        col.addView(Ui.sectionHeader(this, "Rendimiento y calidad"))
        val perf = Ui.card(this)
        label(perf, "Perfil de rendimiento", "Gama baja dibuja 1 de cada 2 fotogramas y Extremo 1 de cada 3. El juego, el sonido y los controles siguen a velocidad completa.")
        perf.addView(Ui.chips(this, arrayOf("Normal", "Gama baja", "Extremo"), prefs.performance) { prefs.performance = it })
        gap(perf)
        perf.addView(Ui.switchRow(this, "Contador de FPS", "Arriba a la derecha, como en PPSSPP: FPS, velocidad, mínimo/máximo y tiempos. Tócalo en el juego para reiniciar el mínimo y el máximo.", prefs.showFps) { prefs.showFps = it })
        gap(perf)
        perf.addView(Ui.switchRow(this, "Salto de fotogramas automático", "Si un fotograma tarda demasiado, omite el siguiente para mantener la velocidad.", prefs.frameskip) { prefs.frameskip = it })
        gap(perf)
        label(perf, "Resolución interna del 3D", "Solo mejora los modelos 3D y cuesta CPU. En móviles modestos usa 1x.")
        perf.addView(Ui.chips(this, arrayOf("1x", "2x", "3x", "4x"), prefs.renderScale - 1) { prefs.renderScale = it + 1 })
        gap(perf)
        label(perf, "Filtro de imagen", "El 2D del juego es de 256×192: el bicúbico lo suaviza sin emborronar.")
        perf.addView(Ui.chips(this, arrayOf("Píxeles", "Suave", "Nítido", "Bicúbico"), prefs.filter) { prefs.filter = it })
        gap(perf)
        perf.addView(Ui.switchRow(this, "Reducir parpadeos bruscos", "Suaviza los destellos de 30 Hz (por ejemplo en los logos del inicio).", prefs.deflicker) { prefs.deflicker = it })
        col.addView(perf)

        // ---------------- AUDIO ----------------
        col.addView(Ui.sectionHeader(this, "Audio"))
        val audio = Ui.card(this)
        label(audio, "Búfer de audio", "Si el sonido se corta, sube el búfer (más retardo, menos cortes).")
        audio.addView(Ui.chips(this, arrayOf("80 ms", "200 ms", "400 ms"), prefs.audioBuffer) { prefs.audioBuffer = it })
        col.addView(audio)

        // ---------------- CONTROLES ----------------
        col.addView(Ui.sectionHeader(this, "Controles en pantalla"))
        val ctl = Ui.card(this)
        ctl.addView(Ui.switchRow(this, "Mostrar botones en pantalla", null, prefs.showControls) { prefs.showControls = it })
        ctl.addView(Ui.sliderRow(this, { p -> "Opacidad de los botones: ${20 + p}%" }, 80, prefs.controlsOpacity.coerceIn(20, 100) - 20) { p -> prefs.controlsOpacity = 20 + p })
        gap(ctl)
        ctl.addView(Ui.pill(this, "Editar controles · horizontal", 1) { startActivity(Intent(this, ControlsEditorActivity::class.java).putExtra("land", true)) }, LinearLayout.LayoutParams(match, wrap))
        ctl.addView(Ui.spacer(this, 8))
        ctl.addView(Ui.pill(this, "Editar controles · vertical", 1) { startActivity(Intent(this, ControlsEditorActivity::class.java).putExtra("land", false)) }, LinearLayout.LayoutParams(match, wrap))
        ctl.addView(Ui.spacer(this, 8))
        ctl.addView(Ui.pill(this, "Restablecer controles", 2) { prefs.resetCtl(true); prefs.resetCtl(false) }, LinearLayout.LayoutParams(match, wrap))
        col.addView(ctl)

        // ---------------- CINEMATICAS ----------------
        col.addView(Ui.sectionHeader(this, "Cinemáticas"))
        val cut = Ui.card(this)
        label(cut, "Saltar cinemáticas e intro", "Incluye los vídeos y la mini cinemática 3D del inicio (antes del título). Pueden ir lentas en móviles modestos.")
        cut.addView(Ui.chips(this, arrayOf("No", "Si van lentas", "Siempre"), prefs.cutsceneSkip) { prefs.cutsceneSkip = it })
        gap(cut)
        cut.addView(Ui.switchRow(this, "Cinemáticas HD propias", "Si hay un vídeo con el mismo nombre en la carpeta de abajo, se reproduce en lugar del original.", prefs.hdCutscenes) { prefs.hdCutscenes = it })
        gap(cut)
        label(cut, "Carpeta de cinemáticas")
        cut.addView(Ui.muted(this, CutsceneLibrary.dirs(this)[0].absolutePath))
        gap(cut)
        val seen = prefs.detectedCutscenes()
        for ((base, desc) in CutsceneLibrary.KNOWN) {
            val has = CutsceneLibrary.find(this, "movie/$base.mods") != null
            val was = seen.contains("movie/$base.mods")
            cut.addView(Ui.text(this, (if (has) "✓ " else "— ") + desc + (if (was) "  · ya visto" else ""), 13f, if (has) Ui.OK else Ui.MUTED))
        }
        cut.addView(Ui.muted(this, "Nombres de archivo: opening.mp4, dsev1010.mp4, dsev4020.mp4, dsev4040.mp4, dsev4070.mp4 y dsev5021.mp4 (también .webm, .mkv, .m4v o .3gp)."))
        col.addView(cut)

        setContentView(Ui.scaffold(this, "Ajustes", col))
    }
}
