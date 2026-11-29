package com.sonicrecomp.app

import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Menu de trucos Action Replay: importar archivo, anadir a mano, activar/desactivar y borrar, con el mismo estilo que el resto de menus. */
class CheatsActivity : AppCompatActivity() {
    private lateinit var store: CheatStore
    private lateinit var list: LinearLayout

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFile(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Trucos"
        store = CheatStore(this)
        val col = Ui.column(this)
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        val lpA = LinearLayout.LayoutParams(0, wrap)
        lpA.weight = 1f
        lpA.rightMargin = Ui.dp(this, 6)
        val lpB = LinearLayout.LayoutParams(0, wrap)
        lpB.weight = 1f
        lpB.leftMargin = Ui.dp(this, 6)
        actions.addView(Ui.pill(this, "Importar archivo", 0) { picker.launch(arrayOf("*/*")) }, lpA)
        actions.addView(Ui.pill(this, "Añadir truco", 1) { addDialog() }, lpB)
        col.addView(actions, LinearLayout.LayoutParams(match, wrap))

        val info = Ui.card(this)
        info.addView(Ui.text(this, "Códigos Action Replay", 15f, Ui.YELLOW, true))
        info.addView(Ui.muted(this, "Son los mismos que en DraStic. Funcionan los que cambian datos (vidas, anillos, vida…) y el parche de pantalla única. Los cambios se aplican al iniciar el juego."))
        val lpI = LinearLayout.LayoutParams(match, wrap)
        lpI.topMargin = Ui.dp(this, 16)
        col.addView(info, lpI)

        col.addView(Ui.sectionHeader(this, "Tus trucos"))
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        col.addView(list)
        setContentView(Ui.scaffold(this, "Trucos", col))
        refresh()
    }

    private fun refresh() {
        list.removeAllViews()
        if (store.items.isEmpty()) {
            list.addView(Ui.muted(this, "Aún no hay trucos. Importa un archivo o añade uno a mano."))
            return
        }
        for (item in ArrayList(store.items)) {
            val card = Ui.card(this)
            val firstLine = item.code.lines().firstOrNull() ?: ""
            val preview = if (item.code.lines().size > 1) "$firstLine … (${item.code.lines().size} líneas)" else firstLine
            card.addView(Ui.switchRow(this, item.name, preview, item.enabled) { on -> item.enabled = on; store.save() })
            val del = TextView(this)
            del.text = "Borrar"
            del.textSize = 13f
            del.setTextColor(Ui.DANGER)
            del.gravity = Gravity.END
            del.setPadding(0, Ui.dp(this, 6), 0, 0)
            del.setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle("¿Borrar \"${item.name}\"?")
                    .setPositiveButton("Borrar") { _, _ -> store.items.remove(item); store.save(); refresh() }
                    .setNegativeButton("Cancelar", null).show()
            }
            card.addView(del)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = Ui.dp(this, 10)
            list.addView(card, lp)
        }
    }

    private fun addDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 0) }
        val name = EditText(this).apply { hint = "Nombre del truco" }
        val code = EditText(this).apply {
            hint = "94000130 FFFB0000\n02000000 00000063"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            minLines = 4
        }
        box.addView(name); box.addView(code)
        AlertDialog.Builder(this).setTitle("Nuevo truco").setView(box)
            .setPositiveButton("Añadir") { _, _ ->
                val c = code.text.toString()
                if (!NativeBridge.cheatsValidate(c)) {
                    Toast.makeText(this, "Código no válido: cada línea son 2 bloques de 8 dígitos hexadecimales", Toast.LENGTH_LONG).show()
                } else {
                    val n = name.text.toString().ifBlank { "Truco ${store.items.size + 1}" }
                    store.add(CheatItem(n, c.trim(), false)); refresh()
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun importFile(uri: Uri) {
        try {
            val limit = 2 * 1024 * 1024   // los archivos de trucos de texto son pequenos
            val buf = java.io.ByteArrayOutputStream()
            contentResolver.openInputStream(uri)!!.use { ins ->
                val tmp = ByteArray(8192)
                while (buf.size() < limit) {
                    val n = ins.read(tmp, 0, minOf(tmp.size, limit - buf.size()))
                    if (n < 0) break
                    buf.write(tmp, 0, n)
                }
            }
            val bytes = buf.toByteArray()
            val arr = NativeBridge.cheatsParseFile(String(bytes, Charsets.UTF_8))
            var added = 0
            for (i in 0 until arr.size step 3) if (store.add(CheatItem(arr[i], arr[i + 1], arr[i + 2] == "1"))) added++
            Toast.makeText(this,
                if (arr.isEmpty()) "No se encontraron trucos en ese archivo (¿es de texto?)" else "Importados $added trucos",
                Toast.LENGTH_LONG).show()
            refresh()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo leer el archivo", Toast.LENGTH_LONG).show()
        }
    }
}
