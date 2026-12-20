package com.keymorph.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

fun Long.c(): Color = Color(this.toInt())

private const val TAU = (2.0 * PI).toFloat()

/** Бесшовная анимация, зависящая от стиля. t идёт 0..1 и зацикливается. */
@Composable
fun BrandAnimation(style: Style, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "brand")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "t"
    )
    val accent = style.accent.c()
    Canvas(modifier) {
        when (style.anim) {
            AnimKind.WAVES -> waves(t, accent)
            AnimKind.BURST -> burst(t, accent)
            AnimKind.SPARKLE -> sparkle(t, accent)
            AnimKind.RING -> rings(t, accent)
            AnimKind.STREAK -> streaks(t, accent)
            AnimKind.NEURAL -> neural(t, accent)
            AnimKind.ORBIT -> orbits(t, accent)
        }
    }
}

private fun DrawScope.waves(t: Float, accent: Color) {
    for (i in 0 until 4) {
        val path = Path()
        val baseY = size.height * (0.45f + 0.12f * i)
        val amp = size.height * (0.05f + 0.01f * i)
        val dir = if (i % 2 == 0) 1f else -1f
        path.moveTo(0f, size.height)
        var x = 0f
        while (x <= size.width) {
            val phase = (x / size.width) * TAU * (1.5f + 0.5f * i) + t * TAU * (i + 1) * dir
            path.lineTo(x, baseY + amp * sin(phase))
            x += 6f
        }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(path, accent.copy(alpha = 0.16f + 0.09f * i))
    }
}

private fun DrawScope.burst(t: Float, accent: Color) {
    val m = min(size.width, size.height)
    val c = center
    val n = 14
    for (i in 0 until n) {
        val a = (i.toFloat() / n) * TAU + t * TAU
        val pulse = 0.5f + 0.5f * sin(t * TAU * 3f + i)
        val r0 = m * 0.12f
        val r1 = r0 + m * (0.08f + 0.14f * pulse)
        drawLine(
            accent.copy(alpha = 0.45f + 0.5f * pulse),
            Offset(c.x + cos(a) * r0, c.y + sin(a) * r0),
            Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
            strokeWidth = m * 0.025f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(accent, m * (0.07f + 0.012f * sin(t * TAU * 2f)), c)
}

private fun DrawScope.star(c: Offset, r: Float, color: Color) {
    val inner = r * 0.22f
    val p = Path()
    for (i in 0 until 8) {
        val rad = if (i % 2 == 0) r else inner
        val a = (i * PI / 4.0 - PI / 2.0).toFloat()
        val x = c.x + cos(a) * rad
        val y = c.y + sin(a) * rad
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}

private fun DrawScope.sparkle(t: Float, accent: Color) {
    val m = min(size.width, size.height)
    val main = m * 0.3f * (0.9f + 0.1f * sin(t * TAU * 2f))
    star(center, main, accent)
    val spots = listOf(
        Offset(0.2f, 0.25f), Offset(0.8f, 0.3f), Offset(0.7f, 0.78f),
        Offset(0.25f, 0.72f), Offset(0.5f, 0.12f), Offset(0.9f, 0.6f)
    )
    spots.forEachIndexed { i, s ->
        val tw = 0.5f + 0.5f * sin(t * TAU * 2f + i * 1.3f)
        star(Offset(size.width * s.x, size.height * s.y), m * (0.03f + 0.05f * tw), accent.copy(alpha = 0.3f + 0.6f * tw))
    }
}

private fun DrawScope.rings(t: Float, accent: Color) {
    val m = min(size.width, size.height)
    for (k in 0 until 4) {
        val r = m * (0.12f + 0.07f * k)
        val dir = if (k % 2 == 0) 1f else -1f
        drawArc(
            color = accent.copy(alpha = 0.95f - 0.17f * k),
            startAngle = t * 360f * (k + 1) * dir,
            sweepAngle = 120f + 30f * k,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = m * 0.03f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.streaks(t: Float, accent: Color) {
    for (i in 0 until 18) {
        val y = ((i * 0.137f + 0.05f) % 1f) * size.height
        val speed = (i % 3) + 1
        val len = size.width * (0.10f + 0.04f * (i % 4))
        val x = ((t * speed + i * 0.31f) % 1f) * (size.width * 1.5f) - size.width * 0.25f
        drawLine(
            accent.copy(alpha = 0.25f + 0.15f * (i % 4)),
            Offset(x, y),
            Offset(x + len, y - len * 0.25f),
            strokeWidth = 4f + 2f * (i % 3),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.neural(t: Float, accent: Color) {
    val n = 14
    val pts = (0 until n).map { i ->
        val bx = (i * 0.618f) % 1f
        val by = (i * 0.382f + 0.17f) % 1f
        Offset(
            (bx + 0.04f * sin(t * TAU + i)) * size.width,
            (by + 0.04f * cos(t * TAU + i * 1.7f)) * size.height
        )
    }
    val limit = min(size.width, size.height) * 0.45f
    for (i in 0 until n) for (j in i + 1 until n) {
        val dx = pts[i].x - pts[j].x
        val dy = pts[i].y - pts[j].y
        val d = sqrt(dx * dx + dy * dy)
        if (d < limit) drawLine(accent.copy(alpha = 0.5f * (1f - d / limit)), pts[i], pts[j], strokeWidth = 3f)
    }
    pts.forEachIndexed { i, p ->
        val pulse = 0.5f + 0.5f * sin(t * TAU * 2f + i)
        drawCircle(accent.copy(alpha = 0.5f + 0.5f * pulse), 7f + 6f * pulse, p)
    }
}

private fun DrawScope.orbits(t: Float, accent: Color) {
    val m = min(size.width, size.height)
    for (k in 0 until 3) {
        val rx = m * (0.15f + 0.1f * k)
        val ry = rx * 0.55f
        drawOval(
            accent.copy(alpha = 0.22f),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2, ry * 2),
            style = Stroke(width = 3f)
        )
        val dir = if (k % 2 == 0) 1f else -1f
        val a = t * TAU * (k + 1) * dir + k
        drawCircle(accent, m * 0.025f, Offset(center.x + cos(a) * rx, center.y + sin(a) * ry))
    }
    drawCircle(accent.copy(alpha = 0.9f), m * (0.05f + 0.008f * sin(t * TAU * 2f)), center)
}
