package com.capibaram.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.random.Random

class AnimationOverlayView(context: Context) : View(context) {

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var alpha: Int,
        val glyph: String
    )

    private val particles = mutableListOf<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private var activeType = "none"
    private var framesLeft = 0

    fun trigger(type: String) {
        if (type == "none" || type.isBlank()) return
        activeType = type
        particles.clear()
        framesLeft = 180

        val w = if (width > 0) width.toFloat() else 1080f
        val h = if (height > 0) height.toFloat() else 2200f

        val glyphs = when (type) {
            "hearts" -> listOf("💖", "❤️", "💕", "💗")
            "capybara" -> listOf("🦫", "🍊", "🌿", "✨")
            "sparkles" -> listOf("✨", "⭐", "💫", "🌟")
            "envelope" -> listOf("💌", "💖", "✨")
            else -> listOf("💖")
        }

        repeat(42) {
            val isRising = (type == "hearts" || type == "envelope")
            particles.add(
                Particle(
                    x = Random.nextFloat() * w,
                    y = if (isRising) h + Random.nextFloat() * 400f else -Random.nextFloat() * 500f,
                    vx = (Random.nextFloat() - 0.5f) * 6f,
                    vy = if (isRising) -(6f + Random.nextFloat() * 9f) else (6f + Random.nextFloat() * 10f),
                    size = 48f + Random.nextFloat() * 54f,
                    alpha = 255,
                    glyph = glyphs.random()
                )
            )
        }
        visibility = VISIBLE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (framesLeft <= 0) {
            visibility = GONE
            return
        }

        for (p in particles) {
            p.x += p.vx
            p.y += p.vy
            if (framesLeft < 40) {
                p.alpha = (p.alpha - 6).coerceAtLeast(0)
            }
            paint.textSize = p.size
            paint.alpha = p.alpha
            canvas.drawText(p.glyph, p.x, p.y, paint)
        }

        framesLeft--
        postInvalidateOnAnimation()
    }
}
