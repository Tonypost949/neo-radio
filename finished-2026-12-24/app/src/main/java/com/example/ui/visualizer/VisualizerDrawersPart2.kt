package com.example.ui.visualizer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.AudioVisualFrame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal fun DrawScope.drawMatrixRain(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF010803))

    val cols = 28
    val colW = w / cols
    for (c in 0 until cols) {
        val spec = f.spectrum[(c * 48 / cols).coerceIn(0, 47)]
        val speed = 0.25f + (c % 5) * 0.11f + spec * 0.35f
        val headNorm = ((c * 0.173f) + t * speed) % 1.25f
        val trailLen = 14
        val stepH = h / 26f
        for (k in 0 until trailLen) {
            val y = headNorm * h - k * stepH
            if (y < -stepH || y > h) continue
            val alpha = (1f - k / trailLen.toFloat()).coerceIn(0f, 1f)
            val color = if (k == 0) Color(0xFFD9F99D) else Color(0xFF00FF66).copy(alpha = alpha * (0.45f + spec * 0.55f))
            val glyphW = (colW * 0.55f).coerceAtLeast(3f)
            drawRect(
                color = color,
                topLeft = Offset(c * colW + (colW - glyphW) * 0.5f, y),
                size = Size(glyphW, (stepH * 0.65f).coerceAtLeast(3f))
            )
        }
    }
}

internal fun DrawScope.drawLissajousHarmonics(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val rx = w * 0.40f
    val ry = h * 0.38f
    drawRect(Color(0xFF03040A))

    val freqA = 3f + (f.bassEnergy * 2f).toInt()
    val freqB = 2f + (f.midEnergy * 3f).toInt()
    val path = Path()
    val samples = 180
    for (i in 0..samples) {
        val p = (i / samples.toFloat()) * PI.toFloat() * 2f
        val spec = f.spectrum[i % 48]
        val x = cx + sin(p * freqA + t * 1.6f) * rx * (0.72f + spec * 0.35f)
        val y = cy + sin(p * freqB + t * 1.1f) * ry * (0.72f + f.highEnergy * 0.35f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val hue = (170f + t * 38f) % 360f
    drawPath(path, hsv(hue, 0.95f, 1f, 0.25f), style = Stroke(14f))
    drawPath(path, hsv((hue + 45f) % 360f, 0.85f, 1f, 0.95f), style = Stroke(3.2f))
}

internal fun DrawScope.drawSolarBassOrb(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val baseR = min(w, h) * (0.16f + f.bassEnergy * 0.12f)
    drawRect(Color(0xFF06020A))

    // Expanding shockwaves
    for (ring in 0 until 5) {
        val prog = ((t * 0.65f) + ring * 0.2f) % 1f
        val r = baseR + prog * max(w, h) * 0.48f
        drawCircle(
            color = hsv((25f + prog * 210f) % 360f, 0.95f, 1f, (1f - prog) * (0.35f + f.bassEnergy * 0.55f)),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(2f + (1f - prog) * 6f)
        )
    }

    // Molten Solar Core
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFFBEB), Color(0xFFFACC15), Color(0xFFF97316), Color(0xFF991B1B), Color.Transparent),
            center = Offset(cx, cy),
            radius = baseR * 1.7f
        ),
        radius = baseR * 1.7f,
        center = Offset(cx, cy)
    )
}

internal fun DrawScope.drawFireSpectrum(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF0A0302))

    val tongues = 36
    val stepW = w / tongues
    for (i in 0 until tongues) {
        val spec = f.spectrum[(i * 48 / tongues).coerceIn(0, 47)]
        val flicker = 0.78f + 0.22f * sin(t * 14f + i * 1.9f)
        val flameH = (h * 0.15f + spec * h * 0.72f) * flicker
        val x = i * stepW + stepW * 0.5f
        val sway = sin(t * 7f + i * 0.7f) * 14f
        val path = Path().apply {
            moveTo(x - stepW * 0.75f, h)
            quadraticTo(x - stepW * 0.25f + sway * 0.5f, h - flameH * 0.55f, x + sway, h - flameH)
            quadraticTo(x + stepW * 0.25f + sway * 0.5f, h - flameH * 0.55f, x + stepW * 0.75f, h)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(
                listOf(Color(0xFFFEF08A), Color(0xFFF97316), Color(0xFFDC2626), Color(0xFF450A0A)),
                startY = h - flameH,
                endY = h
            )
        )
    }

    // Rising embers
    for (e in 0 until 24) {
        val prog = ((e * 0.137f) + t * 0.55f) % 1f
        val ex = ((e * 73.1f + sin(t * 3f + e) * 30f) % w + w) % w
        val ey = h * (1f - prog)
        drawCircle(
            color = Color(0xFFFDE047).copy(alpha = (1f - prog) * 0.85f),
            radius = 2f + (e % 3) * 1.4f,
            center = Offset(ex, ey)
        )
    }
}

internal fun DrawScope.drawAuroraCurtains(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF020612), Color(0xFF041426), Color(0xFF02050A)))
    )

    val curtains = 5
    for (c in 0 until curtains) {
        val strips = 40
        val stripW = w / strips
        for (i in 0 until strips) {
            val nx = i / strips.toFloat()
            val spec = f.spectrum[(i * 48 / strips).coerceIn(0, 47)]
            val topY = h * (0.12f + c * 0.08f) + sin(nx * 5f + t * (0.9f + c * 0.2f) + c) * h * 0.12f
            val ribbonH = h * (0.28f + spec * 0.34f)
            val hue = (135f + c * 32f + nx * 60f + sin(t * 0.5f) * 20f) % 360f
            drawLine(
                brush = Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        hsv(hue, 0.9f, 1f, 0.28f + spec * 0.35f),
                        hsv((hue + 45f) % 360f, 0.85f, 0.9f, 0.15f),
                        Color.Transparent
                    ),
                    startY = topY,
                    endY = topY + ribbonH
                ),
                start = Offset(i * stripW + stripW * 0.5f, topY),
                end = Offset(i * stripW + stripW * 0.5f, topY + ribbonH),
                strokeWidth = stripW * 1.15f
            )
        }
    }
}

internal fun DrawScope.drawDnaHelix(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    drawRect(Color(0xFF030712))

    val rungs = 28
    val amp = w * (0.24f + f.bassEnergy * 0.12f)
    for (i in 0 until rungs) {
        val norm = i / (rungs - 1f)
        val y = h * (0.08f + norm * 0.84f)
        val phase = norm * PI.toFloat() * 4f + t * 2.4f
        val x1 = cx + sin(phase) * amp
        val x2 = cx - sin(phase) * amp
        val depth = cos(phase)
        val spec = f.spectrum[(i * 48 / rungs).coerceIn(0, 47)]

        drawLine(
            color = hsv((170f + norm * 140f + t * 25f) % 360f, 0.85f, 1f, 0.35f + spec * 0.6f),
            start = Offset(x1, y),
            end = Offset(x2, y),
            strokeWidth = 2.5f + spec * 4f
        )
        drawCircle(
            color = Color(0xFF00FF66),
            radius = (5f + (depth + 1f) * 3.5f + spec * 4f),
            center = Offset(x1, y)
        )
        drawCircle(
            color = Color(0xFF38BDF8),
            radius = (5f + (-depth + 1f) * 3.5f + spec * 4f),
            center = Offset(x2, y)
        )
    }
}

internal fun DrawScope.drawVinylTurntable(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val platterR = min(w, h) * 0.42f
    drawRect(Color(0xFF0B0D12))

    // Strobe aluminum platter rim
    drawCircle(Color(0xFF1F242F), platterR * 1.05f, Offset(cx, cy))
    for (dot in 0 until 36) {
        val a = (dot / 36f) * PI.toFloat() * 2f + t * 2.2f
        drawCircle(
            color = Color(0xFF94A3B8),
            radius = 2.5f,
            center = Offset(cx + cos(a) * platterR * 1.01f, cy + sin(a) * platterR * 1.01f)
        )
    }

    // Black Vinyl disc + grooves
    drawCircle(Color(0xFF090A0D), platterR, Offset(cx, cy))
    for (g in 1..14) {
        val r = platterR * (0.34f + g * 0.045f)
        val spec = f.spectrum[(g * 3) % 48]
        drawCircle(
            color = Color(0xFF334155).copy(alpha = 0.25f + spec * 0.45f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(1.3f)
        )
    }

    // Specular sheen spinning with beat
    val sheenAng = t * 1.8f
    drawArc(
        color = Color.White.copy(alpha = 0.14f + f.highEnergy * 0.15f),
        startAngle = (sheenAng * 57.3f) % 360f,
        sweepAngle = 42f,
        useCenter = true,
        topLeft = Offset(cx - platterR, cy - platterR),
        size = Size(platterR * 2f, platterR * 2f)
    )

    // Pulsing center label
    val labelR = platterR * (0.31f + f.bassEnergy * 0.04f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFF10B981), Color(0xFF047857), Color(0xFF064E3B))),
        radius = labelR,
        center = Offset(cx, cy)
    )
    drawCircle(Color(0xFFF1F5F9), 8f, Offset(cx, cy))

    // Tonearm
    val pivot = Offset(cx + platterR * 0.88f, cy - platterR * 0.72f)
    val head = Offset(cx + platterR * 0.45f, cy + platterR * 0.25f)
    drawCircle(Color(0xFF475569), 18f, pivot)
    drawLine(Color(0xFFCBD5E1), pivot, head, 6f, cap = StrokeCap.Round)
    drawCircle(Color(0xFF38BDF8), 7f, head)
}

internal fun DrawScope.drawClubLaserRig(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF030208))

    val emitters = listOf(w * 0.15f, w * 0.38f, w * 0.62f, w * 0.85f)
    emitters.forEachIndexed { idx, ex ->
        val origin = Offset(ex, h * 0.04f)
        val beams = 7
        for (b in 0 until beams) {
            val sweep = sin(t * (1.8f + idx * 0.4f) + b * 0.45f) * 0.75f
            val targetX = ex + sweep * w * 0.55f + (b - 3) * w * 0.08f
            val spec = f.spectrum[(idx * 10 + b * 2) % 48]
            val hue = (120f + idx * 75f + t * 40f) % 360f
            drawLine(
                color = hsv(hue, 1f, 1f, 0.16f + spec * 0.35f),
                start = origin,
                end = Offset(targetX, h),
                strokeWidth = 14f + spec * 18f
            )
            drawLine(
                color = hsv(hue, 0.75f, 1f, 0.75f + spec * 0.25f),
                start = origin,
                end = Offset(targetX, h),
                strokeWidth = 2.5f
            )
        }
        drawCircle(Color.White, 6f + f.beatPulse * 5f, origin)
    }
}

internal fun DrawScope.drawHypercube3D(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val scale = min(w, h) * (0.26f + f.bassEnergy * 0.08f)
    drawRect(Color(0xFF04060E))

    // 16 vertices of a 4D Tesseract projected to 2D
    val pts = Array(16) { idx ->
        var x = if ((idx and 1) != 0) 1f else -1f
        var y = if ((idx and 2) != 0) 1f else -1f
        var z = if ((idx and 4) != 0) 1f else -1f
        var ww = if ((idx and 8) != 0) 1f else -1f

        val a1 = t * 0.9f
        val a2 = t * 0.65f
        // Rotate XW
        val nx = x * cos(a1) - ww * sin(a1)
        val nww = x * sin(a1) + ww * cos(a1)
        x = nx; ww = nww
        // Rotate YZ
        val ny = y * cos(a2) - z * sin(a2)
        val nz = y * sin(a2) + z * cos(a2)
        y = ny; z = nz

        val wFactor = 2.2f / (3.2f - ww)
        val zFactor = 2.4f / (3.6f - z * wFactor)
        Offset(cx + x * wFactor * zFactor * scale, cy + y * wFactor * zFactor * scale)
    }

    val hue = (185f + t * 35f) % 360f
    for (i in 0 until 16) {
        for (bit in 0 until 4) {
            val j = i xor (1 shl bit)
            if (j > i) {
                val isInner = (i and 8) == 0 && (j and 8) == 0
                drawLine(
                    color = if (isInner) hsv((hue + 110f) % 360f, 0.95f, 1f, 0.85f)
                    else hsv(hue, 0.9f, 1f, 0.78f),
                    start = pts[i],
                    end = pts[j],
                    strokeWidth = 2.4f + f.beatPulse * 2.5f
                )
            }
        }
    }
    pts.forEach { pt -> drawCircle(Color.White, 4f + f.midEnergy * 4f, pt) }
}

internal fun DrawScope.drawTeslaLightning(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF03040D))

    val leftNode = Offset(w * 0.12f, h * 0.5f)
    val rightNode = Offset(w * 0.88f, h * 0.5f)
    val arcs = 5 + (f.bassEnergy * 5).toInt()

    for (a in 0 until arcs) {
        val path = Path().apply {
            moveTo(leftNode.x, leftNode.y)
            val segs = 22
            for (s in 1 until segs) {
                val frac = s / segs.toFloat()
                val x = leftNode.x + (rightNode.x - leftNode.x) * frac
                val spec = f.spectrum[(s * 2 + a * 3) % 48]
                val env = sin(frac * PI.toFloat())
                val jitter = sin(t * 28f + s * 4.1f + a * 2.3f) * h * (0.08f + spec * 0.28f) * env
                lineTo(x, h * 0.5f + jitter)
            }
            lineTo(rightNode.x, rightNode.y)
        }
        val arcColor = if (a % 2 == 0) Color(0xFF38BDF8) else Color(0xFFC084FC)
        drawPath(path, arcColor.copy(alpha = 0.28f), style = Stroke(12f))
        drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(2.2f))
    }

    drawCircle(Color(0xFF38BDF8), 16f + f.bassEnergy * 16f, leftNode)
    drawCircle(Color(0xFFC084FC), 16f + f.bassEnergy * 16f, rightNode)
}

internal fun DrawScope.drawFireworksBurst(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF03040A))

    val bursts = 5
    for (b in 0 until bursts) {
        val cycle = ((t * 0.58f) + b * 0.21f) % 1f
        val bx = w * (0.18f + ((b * 37) % 64) / 100f)
        val by = h * (0.24f + ((b * 29) % 42) / 100f)
        val maxR = min(w, h) * (0.18f + f.bassEnergy * 0.16f)
        val hue = (b * 68f + t * 30f) % 360f
        val rays = 24
        for (r in 0 until rays) {
            val ang = (r / rays.toFloat()) * PI.toFloat() * 2f
            val dist = cycle * maxR * (0.75f + (r % 3) * 0.15f)
            val gravity = cycle * cycle * 45f
            val px = bx + cos(ang) * dist
            val py = by + sin(ang) * dist + gravity
            val alpha = (1f - cycle).coerceIn(0f, 1f)
            drawCircle(
                color = hsv((hue + r * 4f) % 360f, 0.95f, 1f, alpha),
                radius = 2.5f + alpha * 4.5f,
                center = Offset(px, py)
            )
        }
    }
}

internal fun DrawScope.drawPhaseGoniometer(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val r = min(w, h) * 0.42f
    drawRect(Color(0xFF020705))

    // Broadcast vectorscope axes (M, S, L, R)
    val guideColor = Color(0xFF065F46).copy(alpha = 0.55f)
    drawCircle(guideColor, r, Offset(cx, cy), style = Stroke(1.5f))
    drawCircle(guideColor, r * 0.5f, Offset(cx, cy), style = Stroke(1f))
    drawLine(guideColor, Offset(cx - r, cy), Offset(cx + r, cy), 1f)
    drawLine(guideColor, Offset(cx, cy - r), Offset(cx, cy + r), 1f)
    drawLine(guideColor, Offset(cx - r * 0.7f, cy - r * 0.7f), Offset(cx + r * 0.7f, cy + r * 0.7f), 1.5f)
    drawLine(guideColor, Offset(cx - r * 0.7f, cy + r * 0.7f), Offset(cx + r * 0.7f, cy - r * 0.7f), 1.5f)

    // Stereo cloud scatter plot
    val n = f.waveform.size
    val path = Path()
    for (i in 0 until n) {
        val l = f.waveform[i]
        val rSamp = f.waveform[(i + 7) % n] * (0.85f + 0.15f * sin(t * 2f))
        val mid = (l + rSamp) * 0.707f
        val side = (l - rSamp) * 0.707f
        val px = cx + side * r * 1.15f
        val py = cy - mid * r * 1.15f
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        drawCircle(Color(0xFF39FF14).copy(alpha = 0.7f), 2.5f, Offset(px, py))
    }
    drawPath(path, Color(0xFF00FF66).copy(alpha = 0.45f), style = Stroke(2f))
}
