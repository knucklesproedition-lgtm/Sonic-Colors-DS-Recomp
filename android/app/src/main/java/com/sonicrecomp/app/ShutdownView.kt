package com.sonicrecomp.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Animacion de apagado de consola portatil: destello blanco, la imagen se aplasta en una linea horizontal,
 * la linea se encoge hasta un punto y el punto se apaga. Al terminar llama a onDone.
 */
class ShutdownView(ctx: Context, private val onDone: () -> Unit) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var t = 0f
    private val anim: ValueAnimator = ValueAnimator.ofFloat(0f, 1f)

    init {
        isClickable = true                                  // bloquea toques mientras dura la animacion
        anim.duration = 1200L
        anim.interpolator = LinearInterpolator()
        anim.addUpdateListener { t = it.animatedValue as Float; invalidate() }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) { onDone() }
        })
    }

    fun start() { anim.start() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val line = 3f * resources.displayMetrics.density
        when {
            t < 0.22f -> {                                   // 1) destello: la pantalla se va a blanco
                val a = (t / 0.22f * 255f).toInt().coerceIn(0, 255)
                c.drawColor(Color.argb(a, 255, 255, 255))
            }
            t < 0.58f -> {                                   // 2) colapso vertical: el blanco se aplasta en una linea
                val v = (t - 0.22f) / 0.36f
                val hh = maxOf(line, h * (1f - v * v))
                c.drawColor(Color.BLACK)
                paint.color = Color.WHITE
                rect.set(0f, (h - hh) / 2f, w, (h + hh) / 2f)
                c.drawRect(rect, paint)
            }
            t < 0.86f -> {                                   // 3) colapso horizontal: la linea se encoge hasta un punto
                val v = (t - 0.58f) / 0.28f
                val ww = maxOf(line * 2f, w * (1f - v * v))
                c.drawColor(Color.BLACK)
                paint.color = Color.WHITE
                rect.set((w - ww) / 2f, (h - line) / 2f, (w + ww) / 2f, (h + line) / 2f)
                c.drawRoundRect(rect, line, line, paint)
            }
            else -> {                                        // 4) el punto se apaga
                val v = (t - 0.86f) / 0.14f
                c.drawColor(Color.BLACK)
                paint.color = Color.argb(((1f - v) * 255f).toInt().coerceIn(0, 255), 255, 255, 255)
                c.drawCircle(w / 2f, h / 2f, line * (1.6f - v), paint)
            }
        }
    }
}
