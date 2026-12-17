package com.sonicrecomp.app

import android.content.Context

/** Ajustes guardados. Los modos de pantalla coinciden con nds::LayoutMode de C++. */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var layoutMode: Int
        get() = sp.getInt("layoutMode", 0)
        set(v) = sp.edit().putInt("layoutMode", v).apply()
    var swapped: Boolean
        get() = sp.getBoolean("swapped", false)
        set(v) = sp.edit().putBoolean("swapped", v).apply()
    /** Fraccion de la pantalla para la pantalla grande (0.50 a 0.85) */
    var bigRatio: Float
        get() = sp.getFloat("bigRatio", 0.65f)
        set(v) = sp.edit().putFloat("bigRatio", v).apply()
    var showControls: Boolean
        get() = sp.getBoolean("showControls", true)
        set(v) = sp.edit().putBoolean("showControls", v).apply()
    var controlsOpacity: Int
        get() = sp.getInt("controlsOpacity", 70)
        set(v) = sp.edit().putInt("controlsOpacity", v).apply()
    /** Resolucion interna del 3D: 1 a 4 veces. 1x por defecto: es la mas fluida en moviles. */
    var renderScale: Int
        get() = sp.getInt("renderScale", 1)
        set(v) = sp.edit().putInt("renderScale", v.coerceIn(1, 4)).apply()
    /** 0 = pixeles, 1 = suave (bilinear), 2 = nitido (bilinear nitido), 3 = muy suave (bicubico) */
    var filter: Int
        get() = sp.getInt("filter2", 3)
        set(v) = sp.edit().putInt("filter2", v.coerceIn(0, 3)).apply()
    /** Buffer de audio: 0 = bajo (~80 ms), 1 = medio (~200 ms), 2 = alto (~400 ms). Mas alto = menos cortes, mas retardo. */
    var audioBuffer: Int
        get() = sp.getInt("audioBuffer", 1)
        set(v) = sp.edit().putInt("audioBuffer", v.coerceIn(0, 2)).apply()
    /** 0 = automatica, 1 = vertical, 2 = horizontal */
    var orientation: Int
        get() = sp.getInt("orientation", 0)
        set(v) = sp.edit().putInt("orientation", v).apply()
    /** Salto de fotogramas automatico (video/3D): mas fluidez en moviles lentos. */
    var frameskip: Boolean
        get() = sp.getBoolean("frameskip", true)
        set(v) = sp.edit().putBoolean("frameskip", v).apply()

    // Posicion (fraccion de la vista) y tamano de cada control, por separado en vertical y horizontal
    private fun ck(land: Boolean, g: Int, f: String) = "c" + (if (land) "l" else "p") + g + f
    fun ctlX(land: Boolean, g: Int): Float = sp.getFloat(ck(land, g, "x"), Ctl.defX(land, g))
    fun ctlY(land: Boolean, g: Int): Float = sp.getFloat(ck(land, g, "y"), Ctl.defY(land, g))
    fun ctlS(land: Boolean, g: Int): Float = sp.getFloat(ck(land, g, "s"), Ctl.defS(land, g))
    fun setCtl(land: Boolean, g: Int, x: Float, y: Float, s: Float) {
        sp.edit().putFloat(ck(land, g, "x"), x).putFloat(ck(land, g, "y"), y).putFloat(ck(land, g, "s"), s).apply()
    }
    fun resetCtl(land: Boolean) {
        val e = sp.edit()
        for (g in 0 until Ctl.COUNT) { e.remove(ck(land, g, "x")); e.remove(ck(land, g, "y")); e.remove(ck(land, g, "s")) }
        e.apply()
    }

    /** Contador de FPS en pantalla (estilo PPSSPP). */
    var showFps: Boolean
        get() = sp.getBoolean("showFps", true)
        set(v) = sp.edit().putBoolean("showFps", v).apply()
    /** Perfil de rendimiento: 0 normal, 1 gama baja (dibuja 1 de cada 2 fotogramas), 2 extremo (1 de cada 3). */
    var performance: Int
        get() = sp.getInt("performance", 0)
        set(v) = sp.edit().putInt("performance", v.coerceIn(0, 2)).apply()
    /** Saltar cinematicas de video: 0 no, 1 solo si van lentas, 2 siempre. */
    var cutsceneSkip: Int
        get() = sp.getInt("cutsceneSkip", 1)
        set(v) = sp.edit().putInt("cutsceneSkip", v.coerceIn(0, 2)).apply()
    /** Suaviza destellos bruscos de 30 Hz (imagen que oscila cada fotograma). */
    var deflicker: Boolean
        get() = sp.getBoolean("deflicker", true)
        set(v) = sp.edit().putBoolean("deflicker", v).apply()
    /** Reproducir cinematicas HD propias (si existe el archivo en la carpeta de cinematicas). */
    var hdCutscenes: Boolean
        get() = sp.getBoolean("hdCutscenes", true)
        set(v) = sp.edit().putBoolean("hdCutscenes", v).apply()
    /** El usuario ya acepto el aviso de luces parpadeantes. */
    var flashAck: Boolean
        get() = sp.getBoolean("flashAck", false)
        set(v) = sp.edit().putBoolean("flashAck", v).apply()
    /** Cinematicas que el juego ya ha pedido (para mostrarlas en Ajustes). */
    fun noteCutscene(name: String) { val s = HashSet(sp.getStringSet("cutsDetected", emptySet()) ?: emptySet()); if (s.add(name)) sp.edit().putStringSet("cutsDetected", s).apply() }
    fun detectedCutscenes(): Set<String> = sp.getStringSet("cutsDetected", emptySet()) ?: emptySet()

    fun applyToEngine() {
        NativeBridge.engineSetLayout(layoutMode, swapped, bigRatio)
        NativeBridge.engineSetGraphics(renderScale, filter)
        NativeBridge.engineSetFrameskip(frameskip)
        NativeBridge.engineSetPerformance(performance)
        NativeBridge.engineSetCutsceneSkip(cutsceneSkip)
        NativeBridge.engineSetDeflicker(deflicker)
    }

    companion object {
        val MODES = arrayOf(
            "Dos pantallas iguales",
            "Superior grande, inferior pequeña",
            "Inferior (táctil) grande, superior pequeña",
            "Solo pantalla superior",
            "Solo pantalla inferior"
        )
        val SCALES = arrayOf("1x (nativa, la más fluida)", "2x (512×384)", "3x (768×576)", "4x (1024×768, lento)")
        val FILTERS = arrayOf("Píxeles (sin suavizar)", "Suave (bilineal)", "Nítido (bilineal nítido)", "Muy suave (bicúbico, recomendado)")
        val AUDIO_BUFFERS = arrayOf("Bajo (≈80 ms)", "Medio (≈200 ms)", "Alto (≈400 ms, menos cortes)")
        val AUDIO_MS = intArrayOf(80, 200, 400)
        val ORIENTATIONS = arrayOf("Automática (según el sensor)", "Vertical", "Horizontal")
    }
}
