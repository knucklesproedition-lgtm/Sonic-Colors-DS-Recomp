package com.sonicrecomp.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Pantalla de juego. Vertical: pantallas arriba y botones abajo. Horizontal: pantallas una al lado de la otra
 * a pantalla completa y botones encima (posicion y tamano configurables en Ajustes).
 */
class GameActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private lateinit var gl: GLSurfaceView
    private lateinit var holder: FrameLayout
    private var controls: ControlsView? = null
    private var fpsView: TextView? = null                // contador de FPS estilo PPSSPP
    private var statsTick = 0
    private var hdOverlay: FrameLayout? = null          // cinematica HD en reproduccion (el juego esta en pausa)
    private val audio = AudioPlayer()

    @Volatile private var viewW = 1
    @Volatile private var viewH = 1
    @Volatile private var layoutDirty = true
    private var layoutArr = FloatArray(10)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = Prefs(this)
        requestedOrientation = when (prefs.orientation) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
        prefs.applyToEngine()
        CheatStore(this).pushToEngine()                 // trucos activados en el menu
        NativeBridge.engineInit(File(filesDir, "game").absolutePath)

        gl = object : GLSurfaceView(this) {
            override fun onTouchEvent(e: MotionEvent): Boolean {
                val down = e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL
                NativeBridge.engineTouchView(viewW.toFloat(), viewH.toFloat(), e.x, e.y, down)
                return true
            }
        }.apply {
            setEGLContextClientVersion(3)
            setRenderer(object : GLSurfaceView.Renderer {
                override fun onSurfaceCreated(unused: GL10?, c: EGLConfig?) { NativeBridge.engineGlInit() }
                override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
                    viewW = width; viewH = height; layoutDirty = true
                    NativeBridge.engineSetViewport(width, height)
                    GLES30.glViewport(0, 0, width, height)
                }
                override fun onDrawFrame(unused: GL10?) {
                    if (layoutDirty) {
                        layoutArr = NativeBridge.engineGetLayout(viewW.toFloat(), viewH.toFloat())
                        layoutDirty = false
                    }
                    GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
                    GLES30.glClearColor(0.02f, 0.03f, 0.08f, 1f)
                    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
                    if (!NativeBridge.engineIsRunning()) {          // sin ROM cargada: marcadores de posicion
                        fill(0, 0.10f, 0.25f, 0.55f)
                        fill(5, 0.10f, 0.45f, 0.30f)
                    }
                    NativeBridge.engineFrame()                      // ejecuta un fotograma y dibuja las dos pantallas
                    val cut = NativeBridge.enginePollCutscene()     // el juego acaba de empezar a leer un video de cinematica?
                    if (cut.isNotEmpty()) onCutscene(cut)
                    if (++statsTick >= 30) { statsTick = 0; updateFps() }      // cada ~0,5 s
                }
            })
        }
        holder = FrameLayout(this)
        fpsView = TextView(this).apply {
            setTextColor(Color.WHITE)
            setShadowLayer(4f, 1f, 1f, Color.BLACK)
            typeface = Typeface.MONOSPACE
            textSize = 12f
            gravity = Gravity.END
            setPadding(12, 6, 12, 6)
            setOnClickListener { NativeBridge.engineResetStats() }   // tocar reinicia el minimo/maximo de la sesion
        }
        setContentView(holder)
        buildLayout()
        hideSystemBars()
    }

    private fun buildLayout() {
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        (gl.parent as? ViewGroup)?.removeView(gl)
        controls?.let { (it.parent as? ViewGroup)?.removeView(it) }
        val keepHd = hdOverlay
        holder.removeAllViews()
        controls = if (prefs.showControls) ControlsView(this).apply {
            landscapeMode = land
            loadFrom(prefs)
            opacity = prefs.controlsOpacity
            onKeys = { mask -> NativeBridge.engineSetKeys(mask) }
            onSwap = {
                prefs.swapped = !prefs.swapped
                prefs.applyToEngine()
                layoutDirty = true
            }
        } else null
        val mp = ViewGroup.LayoutParams.MATCH_PARENT
        if (land) {
            holder.addView(gl, FrameLayout.LayoutParams(mp, mp))
            controls?.let { holder.addView(it, FrameLayout.LayoutParams(mp, mp)) }
        } else {
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(gl, LinearLayout.LayoutParams(mp, 0, 3f))
            controls?.let { col.addView(it, LinearLayout.LayoutParams(mp, 0, 2f)) }
            holder.addView(col, FrameLayout.LayoutParams(mp, mp))
        }
        fpsView?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            v.visibility = if (prefs.showFps) android.view.View.VISIBLE else android.view.View.GONE
            holder.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END))
        }
        keepHd?.let { holder.addView(it, FrameLayout.LayoutParams(mp, mp)) }
        layoutDirty = true
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        buildLayout()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** Rellena el rectangulo del arreglo de layout en la posicion [off] (0 = superior, 5 = inferior). */
    private fun fill(off: Int, r: Float, g: Float, b: Float) {
        if (layoutArr[off + 4] < 0.5f) return
        val x = layoutArr[off].toInt(); val w = layoutArr[off + 2].toInt(); val h = layoutArr[off + 3].toInt()
        val glY = (viewH - (layoutArr[off + 1] + layoutArr[off + 3])).toInt()   // GL cuenta desde abajo
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        GLES30.glScissor(x, glY, w, h)
        GLES30.glClearColor(r, g, b, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
    }

    /** Lee las estadisticas del motor (hilo GL) y actualiza el contador de FPS en el hilo de la interfaz. */
    private fun updateFps() {
        if (!prefs.showFps) return
        val s = NativeBridge.engineGetStats()
        if (s.size < 10) return
        val fps = s[0]
        val l1 = "FPS: " + String.format("%.0f", fps) + "  (Velocidad: " + String.format("%.0f", fps / 60f * 100f) + "%)"
        val l2 = "Mín " + String.format("%.0f", s[3]) + " · Máx " + String.format("%.0f", s[4]) + "  (10 s: " + String.format("%.0f", s[1]) + "-" + String.format("%.0f", s[2]) + ")"
        val l3 = String.format("%.1f", s[5]) + " ms = emu " + String.format("%.1f", s[6]) + " + dibujo " + String.format("%.1f", s[7]) + " · peor " + String.format("%.0f", s[8])
        val l4 = "Saltados: " + String.format("%.0f", s[9]) + "%"
        runOnUiThread { fpsView?.text = l1 + "\n" + l2 + "\n" + l3 + "\n" + l4 }
    }

    /** Llamado desde el hilo GL cuando el juego empieza a leer un video de cinematica (los archivos movie/xxx.mods). */
    private fun onCutscene(name: String) {
        prefs.noteCutscene(name)
        if (!prefs.hdCutscenes) return
        val f = CutsceneLibrary.find(this, name) ?: return
        NativeBridge.engineSetPaused(true)                  // pausa inmediata: el video original no avanza
        runOnUiThread { playHd(f) }
    }

    private fun playHd(f: File) {
        if (hdOverlay != null) return
        audio.stop()
        val overlay = FrameLayout(this)
        overlay.setBackgroundColor(Color.BLACK)
        overlay.isClickable = true
        val vv = VideoView(this)
        vv.setVideoPath(f.absolutePath)
        vv.setOnCompletionListener { endHd() }
        vv.setOnErrorListener { _, _, _ -> endHd(); true }
        overlay.setOnClickListener { endHd() }              // tocar la pantalla salta la cinematica
        overlay.addView(vv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
        holder.addView(overlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        hdOverlay = overlay
        vv.start()
    }

    /** Fin de la cinematica HD: se quita el video, el juego reanuda y salta su propio video pulsando START unos segundos. */
    private fun endHd() {
        val o = hdOverlay ?: return
        hdOverlay = null
        holder.removeView(o)
        NativeBridge.engineSkipVideo(900)
        NativeBridge.engineSetPaused(false)
        audio.start(Prefs.AUDIO_MS[prefs.audioBuffer.coerceIn(0, 2)])
    }

    override fun onPause() {
        super.onPause()
        audio.stop()
        gl.onPause()
        NativeBridge.engineSetKeys(0)
        NativeBridge.engineFlush()
    }

    override fun onResume() {
        super.onResume()
        gl.onResume()
        audio.start(Prefs.AUDIO_MS[prefs.audioBuffer.coerceIn(0, 2)])
        hideSystemBars()
    }

    override fun onDestroy() {
        NativeBridge.engineFlush()
        super.onDestroy()
    }
}
