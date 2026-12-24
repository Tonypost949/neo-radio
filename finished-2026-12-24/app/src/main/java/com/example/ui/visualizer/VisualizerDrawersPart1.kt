package com.example.ui.visualizer

import androidx.compose.ui.geometry.CornerRadius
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

internal fun hsv(hue: Float, sat: Float, value: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    return Color.hsv(h, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f), alpha.coerceIn(0f, 1f))
}

internal fun DrawScope.drawTornadoVortex(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val energy = 0.35f + f.bassEnergy * 0.9f + f.beatPulse * 0.45f

    // Stormy atmospheric backdrop
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF040914), Color(0xFF081422), Color(0xFF030508))
        )
    )

    // Swirling 3D Tornado Funnel rings from bottom (narrow) to top (wide)
    val rings = 34
    for (i in 0 until rings) {
        val norm = i / (rings - 1f) // 0 = bottom tip, 1 = wide storm cloud top
        val y = h * (0.94f - norm * 0.86f)
        val sway = sin(t * 2.1f + norm * 5.2f) * w * (0.04f + norm * 0.08f)
        val spec = f.spectrum[(i * 48 / rings).coerceIn(0, 47)]
        val rx = w * (0.04f + norm * norm * 0.40f) * (0.85f + spec * 0.45f)
        val ry = rx * 0.24f
        val ringCx = cx + sway
        val hue = (155f + norm * 90f + t * 28f) % 360f

        drawOval(
            color = hsv(hue, 0.9f, 0.95f, (0.22f + spec * 0.55f).coerceIn(0.15f, 0.85f)),
            topLeft = Offset(ringCx - rx, y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = (1.5f + spec * 4f) * (0.6f + norm * 0.6f))
        )

        // Orbiting debris / plasma sparks along each tornado ring
        val sparks = 6
        for (s in 0 until sparks) {
            val ang = t * (3.2f + (1f - norm) * 4.5f) + i * 0.55f + s * (PI.toFloat() * 2f / sparks)
            val px = ringCx + cos(ang) * rx
            val py = y + sin(ang) * ry
            val r = (1.8f + spec * 4.5f) * (0.5f + 0.5f * sin(ang))
            drawCircle(
                color = hsv((hue + 35f) % 360f, 0.85f, 1f, 0.85f),
                radius = r.coerceAtLeast(1.2f),
                center = Offset(px, py)
            )
        }
    }

    // Core eye lightning flash on beat
    if (f.beatPulse > 0.35f) {
        val bolt = Path().apply {
            moveTo(cx + sin(t * 7f) * 30f, h * 0.08f)
            for (step in 1..10) {
                val py = h * (0.08f + step * 0.082f)
                val jitter = sin(t * 42f + step * 3.7f) * (24f + energy * 28f)
                lineTo(cx + jitter, py)
            }
        }
        drawPath(bolt, Color(0xFF7DD3FC).copy(alpha = 0.7f * f.beatPulse), style = Stroke(3.5f))
    }
}

internal fun DrawScope.drawWinampSpectrum(t: Float, f: AudioVisualFrame, peaks: FloatArray) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF040608))

    val bars = 32
    val gap = 3f
    val barW = (w - gap * (bars + 1)) / bars
    val segments = 24
    val segH = (h * 0.86f) / segments

    for (i in 0 until bars) {
        val specIdx = (i * 48 / bars).coerceIn(0, 47)
        val level = f.spectrum[specIdx].coerceIn(0.02f, 1f)
        if (level > peaks[i]) peaks[i] = level else peaks[i] = max(level, peaks[i] - 0.015f)

        val litSegs = (level * segments).toInt().coerceIn(1, segments)
        val x = gap + i * (barW + gap)

        for (s in 0 until litSegs) {
            val ratio = s / segments.toFloat()
            val segColor = when {
                ratio > 0.80f -> Color(0xFFEF4444)
                ratio > 0.55f -> Color(0xFFFACC15)
                else -> Color(0xFF00FF66)
            }
            val y = h * 0.94f - (s + 1) * segH
            drawRect(
                color = segColor,
                topLeft = Offset(x, y + 1.5f),
                size = Size(barW, (segH - 3f).coerceAtLeast(2f))
            )
        }

        // Falling white peak cap
        val peakY = h * 0.94f - peaks[i] * (h * 0.86f)
        drawRect(
            color = Color(0xFFF8FAFC),
            topLeft = Offset(x, peakY.coerceIn(4f, h - 6f)),
            size = Size(barW, 3.5f)
        )
    }

    // Subtle scanline overlay
    var sy = 0f
    while (sy < h) {
        drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, sy), Offset(w, sy), 1f)
        sy += 6f
    }
}

internal fun DrawScope.drawCrtOscilloscope(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF010B05))

    // CRT Graticule Grid
    val gridColor = Color(0xFF064E3B).copy(alpha = 0.45f)
    for (gx in 1..9) {
        val x = w * gx / 10f
        drawLine(gridColor, Offset(x, 0f), Offset(x, h), 1f)
    }
    for (gy in 1..7) {
        val y = h * gy / 8f
        drawLine(gridColor, Offset(0f, y), Offset(w, y), 1f)
    }

    // Dual phosphor traces
    val path1 = Path()
    val path2 = Path()
    val n = f.waveform.size
    for (i in 0 until n) {
        val x = (i / (n - 1f)) * w
        val sample = f.waveform[i]
        val y1 = h * 0.5f + sample * h * 0.36f
        val y2 = h * 0.5f + cos(sample * 3.1f + t * 3f) * f.midEnergy * h * 0.24f
        if (i == 0) {
            path1.moveTo(x, y1)
            path2.moveTo(x, y2)
        } else {
            path1.lineTo(x, y1)
            path2.lineTo(x, y2)
        }
    }

    drawPath(path2, Color(0xFF38BDF8).copy(alpha = 0.35f), style = Stroke(8f, cap = StrokeCap.Round))
    drawPath(path2, Color(0xFF38BDF8), style = Stroke(2.5f, cap = StrokeCap.Round))
    drawPath(path1, Color(0xFF00FF66).copy(alpha = 0.28f), style = Stroke(12f, cap = StrokeCap.Round))
    drawPath(path1, Color(0xFF39FF14), style = Stroke(3.2f, cap = StrokeCap.Round))
}

internal fun DrawScope.drawMilkDropPlasma(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val minDim = min(w, h)

    drawRect(
        Brush.radialGradient(
            listOf(
                hsv((t * 32f) % 360f, 0.85f, 0.28f + f.bassEnergy * 0.3f),
                hsv((t * 32f + 130f) % 360f, 0.9f, 0.12f),
                Color(0xFF04030A)
            ),
            center = Offset(cx, cy),
            radius = max(w, h) * 0.75f
        )
    )

    // Swirling organic MilkDrop feedback ribbons
    for (layer in 0 until 7) {
        val path = Path()
        val steps = 72
        val baseR = minDim * (0.10f + layer * 0.068f) * (1f + f.bassEnergy * 0.25f)
        for (i in 0..steps) {
            val ang = (i.toFloat() / steps) * PI.toFloat() * 2f
            val spec = f.spectrum[(i * 48 / steps).coerceIn(0, 47)]
            val warp = sin(ang * (3 + layer % 3) + t * (1.8f + layer * 0.25f)) * 28f * (0.4f + spec) +
                cos(ang * 5f - t * 2.6f) * 18f * (0.4f + f.midEnergy)
            val r = baseR + warp + spec * 36f
            val px = cx + cos(ang + t * 0.35f * (if (layer % 2 == 0) 1 else -1)) * r
            val py = cy + sin(ang + t * 0.35f * (if (layer % 2 == 0) 1 else -1)) * r
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        val hue = (t * 48f + layer * 48f) % 360f
        drawPath(path, hsv(hue, 0.95f, 1f, 0.25f), style = Stroke(10f))
        drawPath(path, hsv((hue + 20f) % 360f, 0.9f, 1f, 0.88f), style = Stroke(2.5f))
    }
}

internal fun DrawScope.drawGeissTunnel(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    drawRect(Color(0xFF03020A))

    val rings = 26
    val maxR = max(w, h) * 0.78f
    for (i in 0 until rings) {
        val z = ((i / rings.toFloat()) + (t * (0.45f + f.bassEnergy * 0.45f))) % 1f
        val scale = z * z
        val r = 14f + scale * maxR
        val offsetX = sin(t * 1.4f + (1f - z) * 4f) * w * 0.14f * (1f - z)
        val offsetY = cos(t * 1.1f + (1f - z) * 3.5f) * h * 0.12f * (1f - z)
        val spec = f.spectrum[(i * 48 / rings).coerceIn(0, 47)]
        val hue = (180f + z * 190f + t * 40f) % 360f

        val path = Path()
        val sides = 24
        for (s in 0..sides) {
            val a = (s / sides.toFloat()) * PI.toFloat() * 2f + t * 0.7f * (1f - z)
            val wobble = 1f + sin(a * 6f + t * 4f) * 0.08f * (0.5f + spec)
            val px = cx + offsetX + cos(a) * r * wobble
            val py = cy + offsetY + sin(a) * r * wobble
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path,
            color = hsv(hue, 0.92f, 1f, (0.15f + z * 0.85f).coerceIn(0f, 1f)),
            style = Stroke(width = 1.5f + z * (4.5f + f.beatPulse * 4f))
        )
    }
}

internal fun DrawScope.drawRadialSunburst(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val baseR = min(w, h) * (0.17f + f.bassEnergy * 0.06f)

    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFF0A1628), Color(0xFF05070D), Color.Black),
            center = Offset(cx, cy),
            radius = max(w, h) * 0.7f
        )
    )

    val spokes = 64
    for (i in 0 until spokes) {
        val ang = (i.toFloat() / spokes) * PI.toFloat() * 2f + t * 0.4f
        val spec = f.spectrum[(i * 48 / spokes).coerceIn(0, 47)]
        val len = 18f + spec * min(w, h) * 0.30f
        val r1 = baseR + 6f
        val r2 = r1 + len
        val hue = (185f + i * 5.6f + t * 30f) % 360f
        drawLine(
            color = hsv(hue, 0.92f, 1f, 0.9f),
            start = Offset(cx + cos(ang) * r1, cy + sin(ang) * r1),
            end = Offset(cx + cos(ang) * r2, cy + sin(ang) * r2),
            strokeWidth = 4.2f,
            cap = StrokeCap.Round
        )
    }

    drawCircle(
        color = Color(0xFF38BDF8).copy(alpha = 0.8f),
        radius = baseR,
        center = Offset(cx, cy),
        style = Stroke(4f)
    )
    drawCircle(
        color = Color(0xFF00FF66).copy(alpha = 0.35f + f.beatPulse * 0.45f),
        radius = baseR * 0.72f,
        center = Offset(cx, cy)
    )
}

internal fun DrawScope.drawAnalogVuMeters(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF0B0C10))

    val isTall = h > w * 1.1f
    val meterRects = if (isTall) {
        listOf(
            Pair(Offset(w * 0.08f, h * 0.14f), Size(w * 0.84f, h * 0.32f)),
            Pair(Offset(w * 0.08f, h * 0.54f), Size(w * 0.84f, h * 0.32f))
        )
    } else {
        listOf(
            Pair(Offset(w * 0.05f, h * 0.16f), Size(w * 0.42f, h * 0.68f)),
            Pair(Offset(w * 0.53f, h * 0.16f), Size(w * 0.42f, h * 0.68f))
        )
    }

    val levels = listOf(f.leftVu, f.rightVu)
    meterRects.forEachIndexed { idx, (topLeft, sz) ->
        // Warm vintage amber VU meter glass
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF452408), Color(0xFF783B0B), Color(0xFF2E1705)),
                startY = topLeft.y,
                endY = topLeft.y + sz.height
            ),
            topLeft = topLeft,
            size = sz,
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = Color(0xFF475569),
            topLeft = topLeft,
            size = sz,
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(4f)
        )

        val pivot = Offset(topLeft.x + sz.width * 0.5f, topLeft.y + sz.height * 0.92f)
        val radius = min(sz.width * 0.44f, sz.height * 0.78f)

        // Scale ticks (-20dB to +3dB)
        for (tick in 0..16) {
            val frac = tick / 16f
            val ang = (-140f + frac * 100f) * PI.toFloat() / 180f
            val isRed = frac > 0.72f
            val p1 = Offset(pivot.x + cos(ang) * (radius * 0.82f), pivot.y + sin(ang) * (radius * 0.82f))
            val p2 = Offset(pivot.x + cos(ang) * radius, pivot.y + sin(ang) * radius)
            drawLine(
                color = if (isRed) Color(0xFFEF4444) else Color(0xFFFEF08A),
                start = p1,
                end = p2,
                strokeWidth = if (tick % 4 == 0) 4f else 2f
            )
        }

        // Needle
        val level = levels[idx].coerceIn(0f, 1f)
        val needleAng = (-140f + level * 100f) * PI.toFloat() / 180f
        val tip = Offset(pivot.x + cos(needleAng) * (radius * 0.95f), pivot.y + sin(needleAng) * (radius * 0.95f))
        drawLine(Color.Black.copy(alpha = 0.5f), pivot + Offset(3f, 3f), tip + Offset(3f, 3f), 5f)
        drawLine(Color(0xFFFFFBEB), pivot, tip, 4f, cap = StrokeCap.Round)
        drawCircle(Color(0xFF1E293B), 12f, pivot)

        // Peak Clip LED
        val peakActive = level > 0.82f
        drawCircle(
            color = if (peakActive) Color(0xFFEF4444) else Color(0xFF450A0A),
            radius = 8f,
            center = Offset(topLeft.x + sz.width - 24f, topLeft.y + 24f)
        )
    }
}

internal fun DrawScope.drawLedMatrixGrid(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFF05070A))

    val cols = 20
    val rows = 14
    val cellW = w / cols
    val cellH = h / rows

    for (c in 0 until cols) {
        val spec = f.spectrum[(c * 48 / cols).coerceIn(0, 47)]
        val activeRows = (spec * rows).toInt().coerceIn(0, rows)
        for (r in 0 until rows) {
            val fromBottom = rows - 1 - r
            val isOn = fromBottom < activeRows
            val hue = (140f + c * 8f - fromBottom * 9f + t * 18f) % 360f
            val color = if (isOn) hsv(hue, 0.95f, 1f, 0.92f) else Color(0xFF111827)
            drawRoundRect(
                color = color,
                topLeft = Offset(c * cellW + 3f, r * cellH + 3f),
                size = Size((cellW - 6f).coerceAtLeast(2f), (cellH - 6f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

internal fun DrawScope.drawKaleidoscopeMandala(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val maxR = min(w, h) * 0.46f
    drawRect(Color(0xFF04020B))

    val mirrors = 12
    for (m in 0 until mirrors) {
        val baseAng = (m.toFloat() / mirrors) * PI.toFloat() * 2f + t * 0.45f
        for (ring in 1..6) {
            val spec = f.spectrum[(ring * 7 + m) % 48]
            val r = maxR * (ring / 6f) * (0.75f + spec * 0.35f)
            val ang2 = baseAng + sin(t * 2f + ring) * 0.25f
            val px = cx + cos(ang2) * r
            val py = cy + sin(ang2) * r
            val hue = (t * 50f + ring * 45f + m * 15f) % 360f
            drawCircle(
                color = hsv(hue, 0.95f, 1f, 0.72f),
                radius = 5f + spec * 18f,
                center = Offset(px, py),
                style = Stroke(2.5f)
            )
            drawLine(
                color = hsv((hue + 40f) % 360f, 0.85f, 1f, 0.45f),
                start = Offset(cx, cy),
                end = Offset(px, py),
                strokeWidth = 1.6f
            )
        }
    }
}

internal fun DrawScope.drawSynthwaveGrid(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.52f

    // Retrowave sky
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF090418), Color(0xFF240B36), Color(0xFF6D1A5B), Color(0xFF0A0614)),
            startY = 0f,
            endY = horizonY
        ),
        size = Size(w, horizonY)
    )
    drawRect(Color(0xFF070412), topLeft = Offset(0f, horizonY), size = Size(w, h - horizonY))

    // Striped Retrowave Sun
    val sunR = min(w, h) * (0.18f + f.bassEnergy * 0.035f)
    val sunCenter = Offset(w * 0.5f, horizonY - sunR * 0.45f)
    drawCircle(
        Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFFF97316), Color(0xFFEC4899))),
        radius = sunR,
        center = sunCenter
    )
    // Cut horizontal scan bars across lower sun
    for (cut in 0..5) {
        val cy = sunCenter.y + sunR * (0.12f + cut * 0.14f)
        drawRect(
            color = Color(0xFF240B36),
            topLeft = Offset(sunCenter.x - sunR, cy),
            size = Size(sunR * 2f, 2.5f + cut * 1.4f)
        )
    }

    // Audio-reactive neon mountain silhouette along horizon
    val mtnPath = Path().apply {
        moveTo(0f, horizonY)
        val pts = 32
        for (i in 0..pts) {
            val x = (i / pts.toFloat()) * w
            val spec = f.spectrum[(i * 48 / (pts + 1)).coerceIn(0, 47)]
            val edgeBoost = abs(i / pts.toFloat() - 0.5f) * 2f
            val peak = spec * h * 0.16f * (0.4f + edgeBoost)
            lineTo(x, horizonY - peak)
        }
        lineTo(w, horizonY)
        close()
    }
    drawPath(mtnPath, Color(0xFF130722))
    drawPath(mtnPath, Color(0xFF38BDF8), style = Stroke(2.2f))

    // Scrolling 3D perspective floor grid
    val gridLines = 14
    for (i in 1..gridLines) {
        val frac = ((i / gridLines.toFloat()) + (t * 0.55f)) % 1f
        val y = horizonY + frac * frac * (h - horizonY)
        drawLine(Color(0xFFEC4899).copy(alpha = 0.25f + frac * 0.7f), Offset(0f, y), Offset(w, y), 1.8f)
    }
    for (v in -8..8) {
        val topX = w * 0.5f + v * (w * 0.045f)
        val botX = w * 0.5f + v * (w * 0.18f)
        drawLine(Color(0xFF38BDF8).copy(alpha = 0.55f), Offset(topX, horizonY), Offset(botX, h), 1.6f)
    }
}

internal fun DrawScope.drawWarpStarfield(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    drawRect(Color(0xFF02040A))

    val speed = 0.45f + f.bassEnergy * 1.4f + f.beatPulse * 0.8f
    val starCount = 140
    for (i in 0 until starCount) {
        val angle = (i * 2.39996f)
        val distBase = ((i * 0.0713f) + t * speed * (0.3f + (i % 7) * 0.12f)) % 1f
        val r = distBase * distBase * max(w, h) * 0.72f
        val rPrev = max(0f, (distBase - 0.045f * speed) * (distBase - 0.045f * speed) * max(w, h) * 0.72f)
        val x1 = cx + cos(angle) * rPrev
        val y1 = cy + sin(angle) * rPrev
        val x2 = cx + cos(angle) * r
        val y2 = cy + sin(angle) * r
        val hue = (195f + (i % 60) * 2.5f + t * 20f) % 360f
        drawLine(
            color = hsv(hue, 0.55f, 1f, distBase.coerceIn(0.1f, 1f)),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = 1.2f + distBase * 3.5f,
            cap = StrokeCap.Round
        )
    }
}

internal fun DrawScope.drawXmbRibbonWaves(t: Float, f: AudioVisualFrame) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF04101F), Color(0xFF0B2239), Color(0xFF040911))
        )
    )

    val ribbons = 6
    for (r in 0 until ribbons) {
        val path = Path()
        val steps = 48
        val baseY = h * (0.32f + r * 0.075f)
        val amp = h * (0.06f + f.bassEnergy * 0.14f + f.spectrum[(r * 7) % 48] * 0.08f)
        for (i in 0..steps) {
            val x = (i / steps.toFloat()) * w
            val nx = i / steps.toFloat() * PI.toFloat() * 2f
            val y = baseY + sin(nx * 1.4f + t * (1.2f + r * 0.22f) + r) * amp +
                cos(nx * 2.5f - t * 0.9f) * (amp * 0.4f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val hue = (175f + r * 22f + sin(t * 0.4f) * 25f) % 360f
        drawPath(path, hsv(hue, 0.8f, 1f, 0.22f), style = Stroke(24f, cap = StrokeCap.Round))
        drawPath(path, hsv(hue, 0.65f, 1f, 0.85f), style = Stroke(3.2f, cap = StrokeCap.Round))
    }
}
