package com.sonicrecomp.app

import android.content.Context
import java.io.File

/**
 * Cinematicas HD propias. El juego tiene 6 videos (los archivos movie/xxx.mods). Para reemplazar uno, copia un video con el MISMO nombre base
 * (por ejemplo opening.mp4) en la carpeta de cinematicas; al empezar esa cinematica el port pausa el juego, reproduce el video
 * a pantalla completa y, al terminar (o al tocar la pantalla), reanuda el juego saltando el video original.
 */
object CutsceneLibrary {
    /** Nombre base del archivo -> descripcion. */
    val KNOWN: LinkedHashMap<String, String> = linkedMapOf(
        "opening" to "Apertura del juego (opening.mods)",
        "dsev1010" to "Historia: llegada al parque de Eggman (dsev1010.mods)",
        "dsev4020" to "Cinemática dsev4020",
        "dsev4040" to "Cinemática dsev4040",
        "dsev4070" to "Cinemática dsev4070",
        "dsev5021" to "Cinemática dsev5021"
    )
    private val EXT = arrayOf("mp4", "webm", "mkv", "m4v", "3gp")

    /** Carpetas donde se buscan los videos: la del almacenamiento de la app visible desde el gestor de archivos, y la interna. */
    fun dirs(ctx: Context): List<File> {
        val l = ArrayList<File>()
        ctx.getExternalFilesDir(null)?.let { l.add(File(it, "cinematics")) }
        l.add(File(ctx.filesDir, "cinematics"))
        return l
    }

    fun ensureDirs(ctx: Context) { for (d in dirs(ctx)) try { d.mkdirs() } catch (_: Exception) {} }

    fun baseName(gameFile: String): String = gameFile.substringAfterLast('/').substringBeforeLast('.')

    fun find(ctx: Context, gameFile: String): File? {
        val base = baseName(gameFile)
        for (d in dirs(ctx)) for (e in EXT) {
            val f = File(d, "$base.$e")
            if (f.isFile && f.length() > 0) return f
        }
        return null
    }
}
