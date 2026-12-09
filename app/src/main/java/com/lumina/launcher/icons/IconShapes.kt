package com.lumina.launcher.icons

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import com.lumina.launcher.model.IconShape
import kotlin.math.*

fun iconClipShape(shape: IconShape): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val p = Path()
    when (shape) {
        IconShape.CIRCLE -> p.addOval(Rect(0f, 0f, w, h))
        IconShape.ROUNDED_SQUARE -> p.addRoundRect(RoundRect(Rect(0f, 0f, w, h), CornerRadius(w * 0.22f, h * 0.22f)))
        IconShape.SQUARE -> p.addRect(Rect(0f, 0f, w, h))
        IconShape.SQUIRCLE -> squircle(p, w, h, 0.6f)
        IconShape.TEARDROP -> {
            p.moveTo(w / 2, 0f)
            p.cubicTo(w, 0f, w, h * 0.55f, w, h * 0.65f)
            p.cubicTo(w, h, w * 0.78f, h, w / 2, h)
            p.cubicTo(w * 0.22f, h, 0f, h, 0f, h * 0.65f)
            p.cubicTo(0f, h * 0.55f, 0f, 0f, w / 2, 0f)
            p.close()
        }
        IconShape.HEXAGON -> polygon(p, w, h, 6)
        IconShape.DIAMOND -> {
            p.moveTo(w / 2, 0f); p.lineTo(w, h / 2); p.lineTo(w / 2, h); p.lineTo(0f, h / 2); p.close()
        }
        IconShape.STAR -> star(p, w, h, 5, 0.45f)
        IconShape.TRIANGLE -> {
            p.moveTo(w / 2, 0f); p.lineTo(w, h); p.lineTo(0f, h); p.close()
        }
        IconShape.PILL -> p.addRoundRect(RoundRect(Rect(0f, h * 0.25f, w, h * 0.75f), CornerRadius(h * 0.25f, h * 0.25f)))
        IconShape.CLOUD -> {
            p.addOval(Rect(w * 0.10f, h * 0.38f, w * 0.55f, h * 0.88f))
            p.addOval(Rect(w * 0.42f, h * 0.18f, w * 0.86f, h * 0.80f))
            p.addRoundRect(RoundRect(Rect(w * 0.18f, h * 0.46f, w * 0.82f, h * 0.86f), CornerRadius(h * 0.18f, h * 0.18f)))
        }
        IconShape.THREE_D -> {
            p.addRoundRect(RoundRect(Rect(0f, 0f, w, h), CornerRadius(w * 0.18f, h * 0.18f)))
        }
        IconShape.GLASS, IconShape.GRADIENT, IconShape.NEON, IconShape.OUTLINE ->
            p.addRoundRect(RoundRect(Rect(0f, 0f, w, h), CornerRadius(w * 0.28f, h * 0.28f)))
    }
}

private fun squircle(p: Path, w: Float, h: Float, power: Float) {
    val steps = 64
    val cx = w / 2f; val cy = h / 2f
    val rx = w / 2f; val ry = h / 2f
    for (i in 0..steps) {
        val t = i.toFloat() / steps * 2f * PI.toFloat()
        val ct = cos(t); val st = sin(t)
        val x = cx + rx * sign(ct) * abs(ct).pow(power)
        val y = cy + ry * sign(st) * abs(st).pow(power)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

private fun polygon(p: Path, w: Float, h: Float, sides: Int) {
    for (i in 0 until sides) {
        val a = (i.toFloat() / sides) * 2f * PI.toFloat() - PI.toFloat() / 2f
        val x = w / 2f + w / 2f * cos(a)
        val y = h / 2f + h / 2f * sin(a)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

private fun star(p: Path, w: Float, h: Float, points: Int, innerRatio: Float) {
    for (i in 0 until points * 2) {
        val a = (i.toFloat() / (points * 2)) * 2f * PI.toFloat() - PI.toFloat() / 2f
        val r = if (i % 2 == 0) 1f else innerRatio
        val x = w / 2f + w / 2f * r * cos(a)
        val y = h / 2f + h / 2f * r * sin(a)
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
}

/** Pollinations.ai generates images with no account or API key. */
object ImageGenerator {
    fun url(prompt: String, seed: Int = (Math.random() * 100000).toInt()): String {
        val encoded = java.net.URLEncoder.encode(prompt, "UTF-8")
        return "https://image.pollinations.ai/prompt/$encoded?width=256&height=256&seed=$seed&nologo=true&enhance=true"
    }

    fun iconPrompts(appName: String) = listOf(
        "minimal elegant app icon representing $appName, flat vector, vibrant gradient, no text",
        "3d glossy app icon symbol for $appName, studio lighting, no text",
        "modern outline icon for $appName, clean monochrome, no text",
        "cute playful mascot icon for $appName, bold colors, no text"
    )
}
