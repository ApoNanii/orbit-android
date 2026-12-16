package com.aponanii.orbit.render

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

/**
 * Couche typographique native ultra-légère superposée à OpenGL ES 3.0
 * pour afficher les textes flottants projetés (+80, FRÔLEMENT !, SURCHARGE !, etc.).
 * Ne consomme aucun événement tactile et ne redessine que si des textes sont actifs.
 */
@SuppressLint("ViewConstructor")
class FloatingTextView(
    context: Context,
    private val buffer: FloatingTextBuffer
) : View(context) {

    private val density = resources.displayMetrics.density
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = 0xCC040612.toInt()
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private var lastRenderedVersion = -1L
    private var running = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val v = buffer.version
            if (v != lastRenderedVersion) {
                lastRenderedVersion = v
                invalidate()
            }
            postOnAnimation(this)
        }
    }

    fun startOverlayLoop() {
        if (running) return
        running = true
        postOnAnimation(tickRunnable)
    }

    fun stopOverlayLoop() {
        running = false
        removeCallbacks(tickRunnable)
    }

    override fun onDraw(canvas: Canvas) {
        buffer.forEachVisible { f ->
            val pxSize = 14f * f.scale * density
            val alphaInt = (f.alpha * 255f).toInt().coerceIn(0, 255)
            shadowPaint.textSize = pxSize
            shadowPaint.alpha = (alphaInt * 0.8f).toInt()
            textPaint.textSize = pxSize
            textPaint.color = (f.colorArgb and 0x00FFFFFF) or (alphaInt shl 24)

            val off = 1.5f * density
            canvas.drawText(f.text, f.x + off, f.y + off, shadowPaint)
            canvas.drawText(f.text, f.x, f.y, textPaint)
        }
    }
}
