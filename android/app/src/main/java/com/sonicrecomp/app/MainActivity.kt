package com.sonicrecomp.app

import android.content.DialogInterface
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import kotlin.concurrent.thread

/** Menu principal: titulo a la izquierda y botones en pastilla a la derecha (apilados en vertical), con boton Salir y apagado animado. */
class MainActivity : AppCompatActivity() {
    private var status: TextView? = null
    private var bar: ProgressBar? = null
    private var busy = false
    private var closing = false
    private var lastMsg = ""
    private val gameDir by lazy { File(filesDir, "game") }
    private val okMarker by lazy { File(gameDir, ".extracted_ok") }
    private val prefs by lazy { Prefs(this) }

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importRom(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!closing) buildUi()
    }

    override fun onResume() {
        super.onResume()
        if (!busy && !closing) buildUi()                       // por si cambio el estado de la ROM
    }

    private fun dp(v: Int): Int = Ui.dp(this, v)

    private fun buildUi() {
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val ready = okMarker.exists()
        window.statusBarColor = Ui.BG_C
        window.navigationBarColor = Ui.BG_C
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

        val root = FrameLayout(this)
        root.background = Ui.screenBackground()

        // ---- panel izquierdo: titulo ----
        val title = TextView(this).apply {
            text = "Sonic Colors"
            textSize = if (land) 44f else 38f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(Ui.YELLOW)
            setShadowLayer(10f, 0f, 4f, Color.parseColor("#66000000"))
        }
        val subtitle = TextView(this).apply {
            text = "DS RECOMP · ANDROID EDITION"
            textSize = 13f
            letterSpacing = 0.22f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.parseColor("#7FB6FF"))
            setPadding(0, dp(6), 0, dp(14))
        }
        val divider = View(this).apply { setBackgroundColor(Ui.ACCENT) }
        val st = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(16), 0, 0)
            if (busy) { text = lastMsg; setTextColor(Ui.ORANGE_A) }
            else if (ready) { text = "✓ Juego listo — ¡a jugar!"; setTextColor(Ui.OK) }
            else { text = "▲ Falta la ROM — toca ELEGIR ROM para empezar"; setTextColor(Ui.ORANGE_A) }
        }
        status = st
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = if (busy) View.VISIBLE else View.GONE
        }
        bar = pb
        val left = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (land) (Gravity.CENTER_VERTICAL or Gravity.START) else Gravity.CENTER_HORIZONTAL
            addView(title)
            addView(subtitle)
            addView(divider, LinearLayout.LayoutParams(dp(120), dp(3)))
            addView(st)
            addView(pb, LinearLayout.LayoutParams(dp(220), wrap))
        }

        // ---- panel derecho: botones ----
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        fun addBtn(v: View) {
            val lp = LinearLayout.LayoutParams(match, wrap)
            lp.bottomMargin = dp(10)
            right.addView(v, lp)
        }
        if (ready) addBtn(Ui.pill(this, "Jugar", 0, !busy) { onPlay() })
        else addBtn(Ui.pill(this, "Elegir ROM (.nds)", 0, !busy) { picker.launch(arrayOf("*/*")) })
        addBtn(Ui.pill(this, "Ajustes", 1, !busy) { startActivity(Intent(this, SettingsActivity::class.java)) })
        addBtn(Ui.pill(this, "Trucos", 1, !busy) { startActivity(Intent(this, CheatsActivity::class.java)) })
        if (ready) addBtn(Ui.pill(this, "Elegir otra ROM", 1, !busy) { picker.launch(arrayOf("*/*")) })
        addBtn(Ui.pill(this, "Salir", 2, !busy) { exitWithAnimation() })

        val panel = LinearLayout(this).apply {
            orientation = if (land) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(36), dp(20), dp(36), dp(44))
        }
        if (land) {
            panel.addView(left, LinearLayout.LayoutParams(0, wrap, 1f))
            val lp = LinearLayout.LayoutParams(0, wrap, 1f)
            lp.leftMargin = dp(48)
            panel.addView(right, lp)
        } else {
            val lpL = LinearLayout.LayoutParams(match, wrap)
            lpL.bottomMargin = dp(32)
            panel.addView(left, lpL)
            panel.addView(right, LinearLayout.LayoutParams(match, wrap))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(panel, ViewGroup.LayoutParams(match, match)) }
        root.addView(scroll, FrameLayout.LayoutParams(match, match))
        val footer = TextView(this).apply {
            text = "v1.4.3 · Sonic Colors DS Recomp — necesitas tu propia ROM"
            textSize = 11f
            setTextColor(Color.parseColor("#6B7A99"))
        }
        root.addView(footer, FrameLayout.LayoutParams(wrap, wrap, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(14) })
        setContentView(root)
    }

    /** Muestra el aviso de luces parpadeantes la primera vez (o hasta que el usuario marque "no volver a mostrar") y luego inicia el juego. */
    private fun onPlay() {
        if (prefs.flashAck) { startGame(); return }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(22), dp(20), dp(22), dp(6))
        box.addView(TextView(this).apply {
            text = "⚠ Aviso de luces parpadeantes"
            textSize = 19f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(Ui.YELLOW)
        })
        box.addView(TextView(this).apply {
            text = "Este juego contiene luces intermitentes y cambios bruscos de brillo (por ejemplo en las pantallas de logos del inicio y en algunas cinemáticas) " +
                "que pueden provocar convulsiones en personas con epilepsia fotosensible.\n\n" +
                "Si tú o alguien de tu familia tiene antecedentes, consulta a un médico antes de jugar. Deja de jugar si sientes mareo, " +
                "alteraciones de la visión o movimientos involuntarios.\n\n" +
                "En Ajustes puedes activar «Reducir parpadeos bruscos» y «Saltar cinemáticas»."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, dp(12), 0, dp(8))
        })
        val cb = CheckBox(this).apply { text = "No volver a mostrar este aviso"; setTextColor(Ui.MUTED) }
        box.addView(cb)
        val dlg = AlertDialog.Builder(this)
            .setView(box)
            .setPositiveButton("Entendido, jugar") { _, _ -> if (cb.isChecked) prefs.flashAck = true; startGame() }
            .setNegativeButton("Cancelar", null)
            .create()
        dlg.window?.setBackgroundDrawable(Ui.rounded(this, Ui.CARD, 22, Ui.CARD_STROKE, 1))
        dlg.show()
        dlg.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(Ui.YELLOW)
        dlg.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(Ui.MUTED)
    }

    private fun startGame() { startActivity(Intent(this, GameActivity::class.java)) }

    /** Apagado estilo consola portatil: destello blanco, linea, punto y fin. */
    private fun exitWithAnimation() {
        if (closing) return
        closing = true
        val sv = ShutdownView(this) { finishAffinity() }
        (window.decorView as ViewGroup).addView(sv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        sv.start()
    }

    private fun importRom(uri: Uri) {
        busy = true; lastMsg = "Copiando ROM…"
        buildUi()
        thread {
            val tmp = File(cacheDir, "rom.nds")
            var err = ""
            try {
                contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                val sav = File(gameDir, "save.sav"); val savBytes = if (sav.exists()) sav.readBytes() else null   // no perder la partida
                gameDir.deleteRecursively(); okMarker.delete()
                err = NativeBridge.extractRom(tmp.absolutePath, gameDir.absolutePath, object : ProgressCallback {
                    override fun onProgress(percent: Int, msg: String) = runOnUiThread {
                        lastMsg = msg
                        bar?.progress = percent; status?.text = msg
                    }
                })
                if (err.isEmpty()) {
                    // El juego lee overlays del "cartucho" mientras corre: se guarda una copia PRIVADA de tu ROM
                    // en el almacenamiento interno de la app (nadie mas puede leerla; se borra al desinstalar).
                    tmp.copyTo(File(gameDir, "rom.nds"), overwrite = true)
                    savBytes?.let { File(gameDir, "save.sav").writeBytes(it) }
                    okMarker.writeText("ok")
                }
            } catch (e: Exception) {
                err = e.message ?: "Error leyendo la ROM"
            } finally {
                tmp.delete()   // no dejamos copias sueltas en la cache
            }
            runOnUiThread {
                busy = false
                buildUi()
                if (err.isNotEmpty()) { status?.text = "Error: $err"; status?.setTextColor(Ui.DANGER) }
            }
        }
    }
}
