package com.sonicrecomp.app

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** Kit de diseno comun (azul noche + acento amarillo/azul) para que menu, ajustes y trucos combinen. */
object Ui {
    val BG_A = Color.parseColor("#0C1C42")
    val BG_B = Color.parseColor("#08122B")
    val BG_C = Color.parseColor("#040813")
    val CARD = Color.parseColor("#0E1B3C")
    val CARD_STROKE = Color.parseColor("#1D3570")
    val ACCENT = Color.parseColor("#2F6BFF")
    val YELLOW = Color.parseColor("#FFD21F")
    val ORANGE_A = Color.parseColor("#FFC93A")
    val ORANGE_B = Color.parseColor("#FF9D00")
    val MUTED = Color.parseColor("#9DB0D6")
    val OK = Color.parseColor("#7CFFB2")
    val DANGER = Color.parseColor("#FF5A5F")
    val NAVY_TEXT = Color.parseColor("#1B2440")

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun screenBackground(): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(BG_A, BG_B, BG_C))

    fun rounded(c: Context, fill: Int, radiusDp: Int, stroke: Int = 0, strokeDp: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(fill)
        g.cornerRadius = dp(c, radiusDp).toFloat()
        if (strokeDp > 0) g.setStroke(dp(c, strokeDp), stroke)
        return g
    }

    fun ripple(bg: Drawable): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(Color.parseColor("#44FFFFFF")), bg, null)

    fun lp(w: Int, h: Int): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h)

    /** Barra superior con flecha de volver y titulo, y el contenido desplazable debajo. */
    fun scaffold(act: Activity, title: String, content: View): View {
        act.window.statusBarColor = BG_C
        act.window.navigationBarColor = BG_C
        val root = LinearLayout(act)
        root.orientation = LinearLayout.VERTICAL
        root.background = screenBackground()
        val bar = LinearLayout(act)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(act, 8), dp(act, 8), dp(act, 16), dp(act, 4))
        val back = TextView(act)
        back.text = "‹"
        back.textSize = 34f
        back.setTextColor(Color.WHITE)
        back.gravity = Gravity.CENTER
        back.setPadding(dp(act, 14), 0, dp(act, 14), dp(act, 4))
        back.setOnClickListener { act.finish() }
        val t = TextView(act)
        t.text = title
        t.textSize = 24f
        t.setTextColor(YELLOW)
        t.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        bar.addView(back)
        bar.addView(t)
        root.addView(bar, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val sv = ScrollView(act)
        sv.isFillViewport = true
        sv.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(sv, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0).also { it.weight = 1f })
        return root
    }

    fun column(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 32))
        return l
    }

    fun sectionHeader(c: Context, text: String): TextView {
        val t = TextView(c)
        t.text = text.uppercase()
        t.textSize = 12f
        t.letterSpacing = 0.18f
        t.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        t.setTextColor(Color.parseColor("#7FB6FF"))
        t.setPadding(dp(c, 4), dp(c, 20), 0, dp(c, 8))
        return t
    }

    fun card(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        l.background = rounded(c, CARD, 18, CARD_STROKE, 1)
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
        return l
    }

    fun text(c: Context, s: String, size: Float = 15f, color: Int = Color.WHITE, bold: Boolean = false): TextView {
        val t = TextView(c)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        return t
    }

    fun muted(c: Context, s: String): TextView {
        val t = text(c, s, 13f, MUTED)
        t.setPadding(0, dp(c, 2), 0, dp(c, 2))
        return t
    }

    /** kind: 0 principal (naranja), 1 secundario (borde azul), 2 peligro (borde rojo). */
    fun pill(c: Context, label: String, kind: Int, enabled: Boolean = true, onClick: () -> Unit): TextView {
        val bg = GradientDrawable()
        bg.cornerRadius = dp(c, 28).toFloat()
        if (kind == 0) {
            bg.orientation = GradientDrawable.Orientation.TOP_BOTTOM
            bg.colors = intArrayOf(ORANGE_A, ORANGE_B)
            bg.setStroke(dp(c, 2), Color.parseColor("#FFE9A6"))
        } else {
            bg.setColor(Color.parseColor("#0D1A3A"))
            bg.setStroke(dp(c, 2), if (kind == 2) DANGER else ACCENT)
        }
        val t = TextView(c)
        t.text = label
        t.gravity = Gravity.CENTER
        t.textSize = 15f
        t.isAllCaps = true
        t.letterSpacing = 0.07f
        t.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        t.setTextColor(if (kind == 0) NAVY_TEXT else Color.WHITE)
        t.background = ripple(bg)
        t.alpha = if (enabled) 1f else 0.4f
        t.isClickable = enabled
        t.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
        if (enabled) t.setOnClickListener { onClick() }
        return t
    }

    fun spacer(c: Context, h: Int): View {
        val v = View(c)
        v.layoutParams = lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, h))
        return v
    }

    /** Fila "titulo + descripcion" con un interruptor a la derecha. */
    fun switchRow(c: Context, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LinearLayout(c)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(c, 6), 0, dp(c, 6))
        val col = LinearLayout(c)
        col.orientation = LinearLayout.VERTICAL
        col.addView(text(c, title, 15f))
        if (subtitle != null) col.addView(muted(c, subtitle))
        row.addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.weight = 1f })
        val sw = Switch(c)
        sw.isChecked = checked
        sw.setOnCheckedChangeListener { _: CompoundButton, on: Boolean -> onChange(on) }
        row.addView(sw)
        return row
    }

    /** Fila de opciones tipo "chip" (una seleccionada). */
    fun chips(c: Context, items: Array<String>, selected: Int, onPick: (Int) -> Unit): View {
        val sv = HorizontalScrollView(c)
        sv.isHorizontalScrollBarEnabled = false
        val row = LinearLayout(c)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, dp(c, 4), 0, dp(c, 4))
        val views = ArrayList<TextView>()
        fun paint(sel: Int) {
            for (i in views.indices) {
                val on = i == sel
                views[i].background = ripple(if (on) rounded(c, ACCENT, 20, Color.parseColor("#7FA6FF"), 1) else rounded(c, Color.parseColor("#0D1A3A"), 20, CARD_STROKE, 1))
                views[i].setTextColor(if (on) Color.WHITE else MUTED)
            }
        }
        for (i in items.indices) {
            val t = TextView(c)
            t.text = items[i]
            t.textSize = 14f
            t.gravity = Gravity.CENTER
            t.setPadding(dp(c, 16), dp(c, 9), dp(c, 16), dp(c, 9))
            t.setOnClickListener { paint(i); onPick(i) }
            val p = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            p.rightMargin = dp(c, 8)
            row.addView(t, p)
            views.add(t)
        }
        paint(selected.coerceIn(0, items.size - 1))
        sv.addView(row)
        return sv
    }

    /** Deslizador con etiqueta que muestra el valor. */
    fun sliderRow(c: Context, label: (Int) -> String, max: Int, progress: Int, onChange: (Int) -> Unit): View {
        val col = LinearLayout(c)
        col.orientation = LinearLayout.VERTICAL
        val l = text(c, label(progress), 15f)
        val sb = SeekBar(c)
        sb.max = max
        sb.progress = progress
        sb.progressTintList = ColorStateList.valueOf(ACCENT)
        sb.thumbTintList = ColorStateList.valueOf(YELLOW)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { l.text = label(p); onChange(p) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        col.addView(l)
        col.addView(sb)
        return col
    }
}
