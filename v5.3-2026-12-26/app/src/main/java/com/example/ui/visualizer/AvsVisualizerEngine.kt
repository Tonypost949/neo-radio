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
import com.example.data.VisualizerParams
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Native Winamp AVS (Advanced Visualization Studio) modular engine with 40 distinct
 * AVS preset archetypes (SuperScope, RotoBlitter, Dynamic Movement, Dot Fountain/Plane/Grid,
 * Timescope, Starfield, Water, Mirror, Interferences, Channel Shift, Mosaic, Scatter,
 * Colorfade, OscilloStar, Rotating Stars, Ring, Simple, Moving Particle, Plasma, 3D Wireframes).
 * Every preset responds to randomized [VisualizerParams] and respects [beatResponseOn].
 */
fun DrawScope.drawAvsPreset(
    presetIndex: Int,
    frame: AudioVisualFrame,
    phase: Float,
    params: VisualizerParams,
    beatResponseOn: Boolean
) {
    val t = phase * params.speedScale
    val beat = if (beatResponseOn) frame.beatPulse * params.beatKickStrength else 0f
    val bass = if (beatResponseOn) frame.bassEnergy else frame.bassEnergy * 0.35f
    val mid = frame.midEnergy
    val high = frame.highEnergy
    val sym = params.symmetryCount.coerceIn(3, 12)
    val zoom = params.zoomRate.coerceIn(0.65f, 1.6f)
    val hueBase = params.hueOffsetDeg

    // Backdrop subtly tinted by palette
    val bgTop = avsPaletteColor(params.colorMapIndex, hueBase, 0f, 0.14f)
    val bgBot = Color(0xFF030508)
    drawRect(Brush.verticalGradient(listOf(bgTop, bgBot)))

    val idx = ((presetIndex % 40) + 40) % 40
    when (idx) {
        0 -> drawAvsSuperScopeSpiral(frame, t, bass, beat, hueBase, params, sym, zoom)
        1 -> drawAvsSuperScopeRose(frame, t, bass, beat, hueBase, params, sym, zoom)
        2 -> drawAvsSuperScopeHelix(frame, t, bass, beat, hueBase, params)
        3 -> drawAvsSuperScopeOrbitals(frame, t, bass, beat, hueBase, params, sym)
        4 -> drawAvsSuperScopeTorusKnot(frame, t, bass, beat, hueBase, params, zoom)
        5 -> drawAvsRotoBlitterVortex(frame, t, bass, beat, hueBase, params, sym, zoom)
        6 -> drawAvsRotoBlitterHyperZoom(frame, t, bass, beat, hueBase, params, zoom)
        7 -> drawAvsRotoBlitterKaleido(frame, t, bass, beat, hueBase, params, sym)
        8 -> drawAvsDynMoveTunnel(frame, t, bass, beat, hueBase, params, zoom)
        9 -> drawAvsDynMoveGravityWell(frame, t, bass, beat, hueBase, params, sym)
        10 -> drawAvsDynMoveSonarRipple(frame, t, bass, beat, hueBase, params)
        11 -> drawAvsDynMoveLiquidSwirl(frame, t, bass, beat, hueBase, params, sym)
        12 -> drawAvsDotFountain(frame, t, bass, beat, hueBase, params)
        13 -> drawAvsDotPlane(frame, t, bass, beat, hueBase, params)
        14 -> drawAvsDotGrid(frame, t, bass, beat, hueBase, params)
        15 -> drawAvsTimescopeWaterfall(frame, t, bass, beat, hueBase, params)
        16 -> drawAvsTimescopeRadial(frame, t, bass, beat, hueBase, params, sym)
        17 -> drawAvsStarfieldWarp(frame, t, bass, beat, hueBase, params, zoom)
        18 -> drawAvsStarfieldNebula(frame, t, bass, beat, hueBase, params)
        19 -> drawAvsWaterCaustics(frame, t, bass, beat, hueBase, params)
        20 -> drawAvsWaterRaindrops(frame, t, bass, beat, hueBase, params)
        21 -> drawAvsMirrorMandala(frame, t, bass, beat, hueBase, params, sym)
        22 -> drawAvsMirrorPrism(frame, t, bass, beat, hueBase, params)
        23 -> drawAvsMoireInterferences(frame, t, bass, beat, hueBase, params, zoom)
        24 -> drawAvsChannelShiftGlitch(frame, t, bass, beat, hueBase, params)
        25 -> drawAvsBeatMosaic(frame, t, bass, beat, hueBase, params)
        26 -> drawAvsScatterSparks(frame, t, bass, beat, hueBase, params)
        27 -> drawAvsColorfadeAurora(frame, t, bass, beat, hueBase, params)
        28 -> drawAvsOscilloStar(frame, t, bass, beat, hueBase, params, sym)
        29 -> drawAvsRotatingStars(frame, t, bass, beat, hueBase, params, sym)
        30 -> drawAvsRingSpectrum(frame, t, bass, beat, hueBase, params, zoom)
        31 -> drawAvsSimpleDualScope(frame, t, bass, beat, hueBase, params)
        32 -> drawAvsMovingParticles(frame, t, bass, beat, hueBase, params)
        33 -> drawAvsPlasmaLattice(frame, t, bass, beat, hueBase, params)
        34 -> drawAvsWireframeTesseract(frame, t, bass, beat, hueBase, params, zoom)
        35 -> drawAvsTeslaArcs(frame, t, bass, beat, hueBase, params, sym)
        36 -> drawAvsFireworksShell(frame, t, bass, beat, hueBase, params)
        37 -> drawAvsCyberRadar(frame, t, bass, beat, hueBase, params, mid, high)
        38 -> drawAvsFractalTree(frame, t, bass, beat, hueBase, params)
        else -> drawAvsHyperdriveLayers(frame, t, bass, beat, hueBase, params, sym, zoom)
    }

    // Optional AVS Mirror post-effect overlay triggered by randomized mirrorMode
    if (params.mirrorMode == 3 && beat > 0.25f) {
        drawLine(
            color = avsPaletteColor(params.colorMapIndex, hueBase, 180f, 0.22f),
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height),
            strokeWidth = 1.5f
        )
        drawLine(
            color = avsPaletteColor(params.colorMapIndex, hueBase, 180f, 0.22f),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.5f
        )
    }
}

fun avsPaletteColor(
    mapIndex: Int,
    hueOffset: Float,
    deltaHue: Float,
    alpha: Float = 1f,
    sat: Float = 0.92f,
    light: Float = 0.58f
): Color {
    val baseShift = when (mapIndex % 6) {
        0 -> 0f
        1 -> 60f
        2 -> 140f
        3 -> 210f
        4 -> 285f
        else -> 330f
    }
    val h = ((hueOffset + baseShift + deltaHue) % 360f + 360f) % 360f
    return Color.hsl(h, sat.coerceIn(0.2f, 1f), light.coerceIn(0.1f, 0.92f), alpha.coerceIn(0f, 1f))
}

private fun DrawScope.drawAvsSuperScopeSpiral(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float,
    p: VisualizerParams, sym: Int, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.92f * zoom
    val points = (120 * p.densityScale).toInt().coerceIn(72, 180)
    val path = Path()
    for (i in 0 until points) {
        val u = i.toFloat() / points
        val wf = frame.waveform[i % frame.waveform.size]
        val spec = frame.spectrum[i % frame.spectrum.size]
        val angle = u * (sym * 2f) * PI.toFloat() + t * 1.4f
        val r = u * maxR * (0.75f + 0.3f * bass + wf * 0.25f + beat * 0.2f)
        val x = cx + cos(angle) * r
        val y = cy + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        if (i % 6 == 0) {
            drawCircle(
                color = avsPaletteColor(p.colorMapIndex, hue, u * 260f, 0.85f),
                radius = 2.5f + spec * 7f + beat * 4f,
                center = Offset(x, y)
            )
        }
    }
    drawPath(path, avsPaletteColor(p.colorMapIndex, hue, t * 40f, 0.9f), style = Stroke(2.4f + beat * 2f))
}

private fun DrawScope.drawAvsSuperScopeRose(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float,
    p: VisualizerParams, sym: Int, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.88f * zoom
    val k = sym.toFloat()
    for (layer in 0..2) {
        val path = Path()
        val steps = 140
        for (i in 0..steps) {
            val theta = (i.toFloat() / steps) * 2f * PI.toFloat()
            val wf = frame.waveform[i % frame.waveform.size]
            val r = maxR * (0.45f + layer * 0.22f + beat * 0.2f) * cos(k * theta + t * (0.6f + layer * 0.35f)) + wf * 24f
            val x = cx + cos(theta + t * 0.2f) * r
            val y = cy + sin(theta + t * 0.2f) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue, layer * 85f + t * 25f, 0.85f), style = Stroke(2.2f + bass * 2f))
    }
}

private fun DrawScope.drawAvsSuperScopeHelix(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val rungs = 34
    val cy = size.height / 2f
    val amp = size.height * (0.28f + bass * 0.14f + beat * 0.08f)
    for (i in 0 until rungs) {
        val u = i.toFloat() / (rungs - 1)
        val x = u * size.width
        val ang = u * 4.5f * PI.toFloat() + t * 2.1f
        val y1 = cy + sin(ang) * amp
        val y2 = cy + sin(ang + PI.toFloat()) * amp
        val depth = (cos(ang) + 1f) * 0.5f
        val spec = frame.spectrum[i % frame.spectrum.size]
        drawLine(
            color = avsPaletteColor(p.colorMapIndex, hue, u * 180f, 0.35f + spec * 0.55f),
            start = Offset(x, y1),
            end = Offset(x, y2),
            strokeWidth = 1.8f + spec * 3f
        )
        drawCircle(avsPaletteColor(p.colorMapIndex, hue, 0f, 0.9f), 4f + depth * 6f + beat * 3f, Offset(x, y1))
        drawCircle(avsPaletteColor(p.colorMapIndex, hue, 150f, 0.9f), 4f + (1f - depth) * 6f + beat * 3f, Offset(x, y2))
    }
}

private fun DrawScope.drawAvsSuperScopeOrbitals(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.85f
    drawCircle(
        Brush.radialGradient(
            listOf(avsPaletteColor(p.colorMapIndex, hue, 40f, 0.95f), Color.Transparent),
            center = Offset(cx, cy),
            radius = 30f + bass * 45f + beat * 35f
        ),
        radius = 30f + bass * 45f + beat * 35f,
        center = Offset(cx, cy)
    )
    for (ring in 0 until sym.coerceAtMost(8)) {
        val tilt = (ring.toFloat() / sym) * PI.toFloat() + t * 0.35f
        val path = Path()
        for (i in 0..72) {
            val a = (i / 72f) * 2f * PI.toFloat()
            val wf = frame.waveform[i % frame.waveform.size]
            val rx = maxR * (0.45f + 0.1f * (ring % 4) + wf * 0.12f)
            val ry = rx * (0.28f + 0.15f * sin(t + ring))
            val px = cos(a) * rx
            val py = sin(a) * ry
            val x = cx + px * cos(tilt) - py * sin(tilt)
            val y = cy + px * sin(tilt) + py * cos(tilt)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue, ring * 45f, 0.8f), style = Stroke(2f))
    }
}

private fun DrawScope.drawAvsSuperScopeTorusKnot(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val scale = min(cx, cy) * 0.32f * zoom * (1f + beat * 0.18f)
    val q = 3f; val rMul = (p.symmetryCount % 5 + 2).toFloat()
    val path = Path()
    val steps = 180
    for (i in 0..steps) {
        val phi = (i.toFloat() / steps) * 2f * PI.toFloat()
        val spec = frame.spectrum[i % frame.spectrum.size]
        val rad = cos(q * phi + t) + 2.0f + spec * 0.6f
        val x3 = rad * cos(rMul * phi + t * 0.5f)
        val y3 = rad * sin(rMul * phi + t * 0.5f)
        val x = cx + x3 * scale
        val y = cy + y3 * scale
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, avsPaletteColor(p.colorMapIndex, hue, t * 35f, 0.92f), style = Stroke(2.5f + bass * 2f))
}

private fun DrawScope.drawAvsRotoBlitterVortex(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float,
    p: VisualizerParams, sym: Int, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 1.08f
    val layers = 14
    for (l in 0 until layers) {
        val depth = ((l.toFloat() / layers) + (t * 0.25f % 1f)) % 1f
        val r = depth * maxR * zoom
        val rot = t * (0.8f + l * 0.08f) + beat * 0.3f
        val path = Path()
        for (s in 0..sym) {
            val a = rot + (s.toFloat() / sym) * 2f * PI.toFloat()
            val bump = frame.spectrum[(l * 3 + s) % frame.spectrum.size] * 28f
            val x = cx + cos(a) * (r + bump)
            val y = cy + sin(a) * (r + bump)
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path,
            avsPaletteColor(p.colorMapIndex, hue, depth * 280f + t * 30f, (1f - depth * 0.6f)),
            style = Stroke(1.8f + depth * 3.5f + bass * 2f)
        )
    }
}

private fun DrawScope.drawAvsRotoBlitterHyperZoom(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    for (i in 0 until 18) {
        val f = ((i / 18f) + (t * 0.55f % 1f)) % 1f
        val w = size.width * f * zoom
        val h = size.height * f * zoom
        val spec = frame.spectrum[i % frame.spectrum.size]
        drawRect(
            color = avsPaletteColor(p.colorMapIndex, hue, f * 300f, (0.25f + spec * 0.65f) * (1f - f * 0.4f)),
            topLeft = Offset(cx - w / 2f, cy - h / 2f),
            size = Size(w, h),
            style = Stroke(2f + beat * 4f + bass * 2f)
        )
    }
}

private fun DrawScope.drawAvsRotoBlitterKaleido(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.9f
    for (slice in 0 until sym) {
        val baseAngle = (slice.toFloat() / sym) * 2f * PI.toFloat() + t * 0.7f
        for (k in 0 until 10) {
            val spec = frame.spectrum[(k * 4 + slice) % frame.spectrum.size]
            val r = (k + 1) / 10f * maxR * (0.85f + beat * 0.25f)
            val a1 = baseAngle + sin(t + k) * 0.22f
            val a2 = baseAngle + 2f * PI.toFloat() / sym - sin(t + k) * 0.22f
            drawLine(
                color = avsPaletteColor(p.colorMapIndex, hue, k * 32f + slice * 18f, 0.8f),
                start = Offset(cx + cos(a1) * r, cy + sin(a1) * r),
                end = Offset(cx + cos(a2) * r, cy + sin(a2) * r),
                strokeWidth = 2f + spec * 5f + bass * 2f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawAvsDynMoveTunnel(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val cx = size.width / 2f + sin(t * 0.8f) * size.width * 0.12f
    val cy = size.height / 2f + cos(t * 0.6f) * size.height * 0.12f
    val maxR = min(size.width, size.height) * 0.75f * zoom
    for (i in 0 until 20) {
        val u = ((i / 20f) + (t * 0.45f % 1f)) % 1f
        val r = u * u * maxR
        val spec = frame.spectrum[i % frame.spectrum.size]
        drawCircle(
            color = avsPaletteColor(p.colorMapIndex, hue, u * 240f + t * 40f, 0.2f + u * 0.75f),
            radius = r + spec * 18f + beat * 14f,
            center = Offset(cx, cy),
            style = Stroke(1.5f + u * 4f + bass * 2f)
        )
    }
}

private fun DrawScope.drawAvsDynMoveGravityWell(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.95f
    val arms = sym * 2
    for (a in 0 until arms) {
        val base = (a.toFloat() / arms) * 2f * PI.toFloat()
        val path = Path()
        for (s in 0..24) {
            val u = s / 24f
            val r = (1f - u) * maxR
            val swirl = base + u * 3.8f + t * 1.1f
            val wf = frame.waveform[s % frame.waveform.size] * 18f
            val x = cx + cos(swirl) * (r + wf)
            val y = cy + sin(swirl) * (r + wf)
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue, a * 24f, 0.8f), style = Stroke(2f + beat * 2.5f + bass))
    }
}

private fun DrawScope.drawAvsDynMoveSonarRipple(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val centers = listOf(
        Offset(size.width * 0.3f, size.height * 0.45f),
        Offset(size.width * 0.7f, size.height * 0.55f)
    )
    val maxR = min(size.width, size.height) * 0.7f
    centers.forEachIndexed { idx, c ->
        for (r in 0 until 10) {
            val u = ((r / 10f) + (t * 0.35f + idx * 0.5f) % 1f) % 1f
            val spec = frame.spectrum[(r * 3 + idx * 7) % frame.spectrum.size]
            drawCircle(
                color = avsPaletteColor(p.colorMapIndex, hue, idx * 140f + u * 120f, 1f - u),
                radius = u * maxR + spec * 16f + beat * 12f,
                center = c,
                style = Stroke(2.2f + bass * 3f)
            )
        }
    }
}

private fun DrawScope.drawAvsDynMoveLiquidSwirl(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val rows = 14
    for (r in 0 until rows) {
        val path = Path()
        val yBase = (r + 0.5f) / rows * size.height
        val spec = frame.spectrum[(r * 3) % frame.spectrum.size]
        for (xStep in 0..40) {
            val u = xStep / 40f
            val x = u * size.width
            val y = yBase + sin(u * sym * PI.toFloat() + t * 2f + r * 0.5f) * (16f + spec * 44f + beat * 22f)
            if (xStep == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue, r * 24f + t * 25f, 0.85f), style = Stroke(2.4f + bass * 2f))
    }
}

private fun DrawScope.drawAvsDotFountain(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cx = size.width / 2f
    val baseY = size.height * 0.88f
    val cols = 40
    for (c in 0 until cols) {
        val angle = (c.toFloat() / cols) * 2f * PI.toFloat() + t * 0.9f
        val spec = frame.spectrum[c % frame.spectrum.size]
        for (k in 0 until 6) {
            val age = ((k / 6f) + (t * 0.7f + c * 0.03f) % 1f) % 1f
            val spread = age * size.width * 0.42f * cos(angle)
            val lift = (age * (1f - age * 0.9f)) * size.height * (1.25f + spec * 0.9f + beat * 0.4f)
            val x = cx + spread
            val y = baseY - lift
            drawCircle(
                color = avsPaletteColor(p.colorMapIndex, hue, age * 220f + c * 5f, 1f - age * 0.7f),
                radius = 3f + spec * 5f + bass * 2f,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawAvsDotPlane(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cols = 16; val rows = 14
    val cx = size.width / 2f; val horizon = size.height * 0.28f
    for (r in 1..rows) {
        val z = r.toFloat() / rows
        val yPersp = horizon + z * z * (size.height * 0.68f)
        for (c in 0 until cols) {
            val nx = (c.toFloat() / (cols - 1) - 0.5f) * 2f
            val spec = frame.spectrum[(c * 2 + r) % frame.spectrum.size]
            val wave = sin(nx * 4f + t * 2f + r * 0.5f) * 14f + spec * 48f * z + beat * 16f * z
            val x = cx + nx * size.width * 0.55f * (0.25f + z * 0.95f)
            drawCircle(
                color = avsPaletteColor(p.colorMapIndex, hue, z * 180f + spec * 140f, 0.35f + z * 0.65f),
                radius = 2f + z * 4.5f + bass * 2f,
                center = Offset(x, yPersp - wave)
            )
        }
    }
}

private fun DrawScope.drawAvsDotGrid(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cols = 14; val rows = 10
    val cw = size.width / cols; val ch = size.height / rows
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val spec = frame.spectrum[(c + r * 2) % frame.spectrum.size]
            val pulse = 0.5f + 0.5f * sin(t * 2.4f + c * 0.4f + r * 0.5f)
            val rad = min(cw, ch) * (0.14f + spec * 0.36f + beat * 0.14f * pulse)
            drawCircle(
                color = avsPaletteColor(p.colorMapIndex, hue, (c + r) * 18f + t * 30f, 0.4f + spec * 0.6f),
                radius = rad.coerceAtLeast(2f),
                center = Offset((c + 0.5f) * cw, (r + 0.5f) * ch)
            )
        }
    }
}

private fun DrawScope.drawAvsTimescopeWaterfall(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val bands = 31
    val slices = 18
    val sliceH = size.height / slices
    val barW = size.width / bands
    for (s in 0 until slices) {
        val age = s.toFloat() / slices
        for (b in 0 until bands) {
            val energy = (frame.preEqBands31[b] * (0.65f + 0.35f * sin(t * 3f - s * 0.45f + b * 0.2f)))
                .coerceIn(0.03f, 1f)
            val alpha = ((1f - age * 0.7f) * (0.25f + energy * 0.75f)).coerceIn(0.05f, 1f)
            drawRect(
                color = avsPaletteColor(p.colorMapIndex, hue, b * 10f + energy * 120f, alpha),
                topLeft = Offset(b * barW + 1f, s * sliceH + 1f),
                size = Size((barW - 2f).coerceAtLeast(2f), (sliceH - 2f).coerceAtLeast(2f))
            )
        }
    }
    if (beat > 0.3f) {
        drawRect(avsPaletteColor(p.colorMapIndex, hue, 0f, beat * 0.14f))
    }
}

private fun DrawScope.drawAvsTimescopeRadial(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.92f
    val spokes = 48
    for (i in 0 until spokes) {
        val a = (i.toFloat() / spokes) * 2f * PI.toFloat() + t * 0.5f
        val spec = frame.spectrum[i % frame.spectrum.size]
        val inner = maxR * (0.2f + beat * 0.08f)
        val outer = inner + maxR * (0.18f + spec * 0.65f + bass * 0.12f)
        drawLine(
            color = avsPaletteColor(p.colorMapIndex, hue, i * (360f / spokes) + sym * 15f, 0.9f),
            start = Offset(cx + cos(a) * inner, cy + sin(a) * inner),
            end = Offset(cx + cos(a) * outer, cy + sin(a) * outer),
            strokeWidth = 3f + spec * 4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawAvsStarfieldWarp(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val count = 90
    for (i in 0 until count) {
        val seed = (i * 9301 + p.seed * 49) % 10000
        val angle = (seed % 360) * PI.toFloat() / 180f
        val z = (((seed / 10000f) + t * (0.35f + bass * 0.5f + beat * 0.25f)) % 1f)
        val r1 = z * z * min(cx, cy) * 1.35f * zoom
        val r2 = ((z + 0.09f).coerceAtMost(1f)).let { it * it } * min(cx, cy) * 1.35f * zoom
        drawLine(
            color = avsPaletteColor(p.colorMapIndex, hue, i * 4f, z),
            start = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1),
            end = Offset(cx + cos(angle) * r2, cy + sin(angle) * r2),
            strokeWidth = 1.2f + z * 3.2f
        )
    }
}

private fun DrawScope.drawAvsStarfieldNebula(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    for (i in 0 until 7) {
        val x = size.width * (0.15f + 0.7f * ((sin(t * 0.4f + i * 1.3f) + 1f) * 0.5f))
        val y = size.height * (0.2f + 0.6f * ((cos(t * 0.35f + i * 1.7f) + 1f) * 0.5f))
        val spec = frame.spectrum[(i * 6) % frame.spectrum.size]
        val rad = min(size.width, size.height) * (0.18f + spec * 0.26f + beat * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(avsPaletteColor(p.colorMapIndex, hue, i * 52f, 0.42f + bass * 0.25f), Color.Transparent),
                center = Offset(x, y),
                radius = rad
            ),
            radius = rad,
            center = Offset(x, y)
        )
    }
    drawAvsStarfieldWarp(frame, t * 0.5f, bass, beat, hue + 90f, p, 1f)
}

private fun DrawScope.drawAvsWaterCaustics(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val lines = 16
    for (i in 0 until lines) {
        val path = Path()
        val yBase = (i.toFloat() / lines) * size.height
        val spec = frame.spectrum[(i * 2) % frame.spectrum.size]
        for (step in 0..32) {
            val u = step / 32f
            val x = u * size.width
            val ripple = sin(u * 9f + t * 2.2f + i) * 14f + cos(u * 5f - t * 1.8f + i * 0.6f) * (10f + spec * 28f + beat * 16f)
            val y = yBase + ripple
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue + 170f, i * 12f, 0.75f), style = Stroke(2.2f + bass * 2f))
    }
}

private fun DrawScope.drawAvsWaterRaindrops(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val drops = 12
    for (i in 0 until drops) {
        val life = ((t * 0.5f + i * 0.17f) % 1f)
        val cx = size.width * (((i * 37 + p.seed) % 80 + 10) / 100f)
        val cy = size.height * (((i * 53 + p.seed) % 80 + 10) / 100f)
        val spec = frame.spectrum[(i * 4) % frame.spectrum.size]
        val rad = life * min(size.width, size.height) * (0.28f + spec * 0.25f + beat * 0.15f)
        drawCircle(
            color = avsPaletteColor(p.colorMapIndex, hue, i * 28f, (1f - life) * 0.9f),
            radius = rad,
            center = Offset(cx, cy),
            style = Stroke(2f + (1f - life) * 3f + bass * 1.5f)
        )
    }
}

private fun DrawScope.drawAvsMirrorMandala(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.9f
    for (s in 0 until sym) {
        val a0 = (s.toFloat() / sym) * 2f * PI.toFloat() + t * 0.45f
        val path = Path()
        for (i in 0 until 24) {
            val u = i / 23f
            val spec = frame.spectrum[(i * 2) % frame.spectrum.size]
            val r = u * maxR * (0.85f + beat * 0.2f)
            val ang = a0 + sin(u * 4f + t * 1.6f) * (0.4f + spec * 0.6f)
            val x = cx + cos(ang) * r
            val y = cy + sin(ang) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue, s * (360f / sym), 0.88f), style = Stroke(2.4f + bass * 2f))
    }
}

private fun DrawScope.drawAvsMirrorPrism(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    for (i in 0 until 24) {
        val spec = frame.spectrum[(i * 2) % frame.spectrum.size]
        val dx = (i / 24f) * cx
        val dy = spec * cy * (0.9f + beat * 0.35f) + sin(t * 2f + i * 0.3f) * 18f
        val c = avsPaletteColor(p.colorMapIndex, hue, i * 15f, 0.85f)
        drawLine(c, Offset(cx - dx, cy - dy), Offset(cx + dx, cy - dy), 2.5f + bass * 2f)
        drawLine(c, Offset(cx - dx, cy + dy), Offset(cx + dx, cy + dy), 2.5f + bass * 2f)
    }
}

private fun DrawScope.drawAvsMoireInterferences(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val c1 = Offset(size.width * (0.5f + 0.22f * cos(t * 0.9f)), size.height * (0.5f + 0.2f * sin(t * 0.7f)))
    val c2 = Offset(size.width * (0.5f - 0.22f * cos(t * 0.9f)), size.height * (0.5f - 0.2f * sin(t * 0.7f)))
    val spacing = (14f + (1f - bass) * 8f) / zoom
    val rings = 22
    for (r in 1..rings) {
        val rad = r * spacing + beat * 12f
        drawCircle(avsPaletteColor(p.colorMapIndex, hue, r * 10f, 0.55f), rad, c1, style = Stroke(1.8f))
        drawCircle(avsPaletteColor(p.colorMapIndex, hue + 160f, r * 10f, 0.55f), rad, c2, style = Stroke(1.8f))
    }
}

private fun DrawScope.drawAvsChannelShiftGlitch(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val shift = 8f + bass * 26f + beat * 28f
    val colors = listOf(Color(0xCCFF2055), Color(0xCC00FF88), Color(0xCC00C8FF))
    colors.forEachIndexed { ch, col ->
        val path = Path()
        val dx = (ch - 1) * shift
        val dy = sin(t * 6f + ch) * (4f + beat * 10f)
        for (i in frame.waveform.indices) {
            val x = (i.toFloat() / (frame.waveform.size - 1)) * size.width + dx
            val y = size.height / 2f + frame.waveform[i] * size.height * (0.34f + bass * 0.14f) + dy
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, col, style = Stroke(3.2f))
    }
    // Horizontal glitch slices
    for (k in 0 until 6) {
        val y = ((k * 173 + (t * 90).toInt()) % 100) / 100f * size.height
        val spec = frame.spectrum[(k * 7) % frame.spectrum.size]
        drawRect(
            color = avsPaletteColor(p.colorMapIndex, hue, k * 60f, 0.25f + spec * 0.35f),
            topLeft = Offset(0f, y),
            size = Size(size.width, 3f + beat * 8f)
        )
    }
}

private fun DrawScope.drawAvsBeatMosaic(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cols = 12; val rows = 8
    val cw = size.width / cols; val ch = size.height / rows
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val spec = frame.spectrum[(c * 3 + r * 5) % frame.spectrum.size]
            val lum = (0.18f + spec * 0.55f + beat * 0.2f).coerceIn(0.15f, 0.85f)
            drawRect(
                color = avsPaletteColor(p.colorMapIndex, hue, (c * 22f + r * 30f + t * 35f), 0.78f, 0.88f, lum),
                topLeft = Offset(c * cw + 2f, r * ch + 2f),
                size = Size((cw - 4f).coerceAtLeast(2f), (ch - 4f).coerceAtLeast(2f))
            )
        }
    }
}

private fun DrawScope.drawAvsScatterSparks(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val count = 80
    for (i in 0 until count) {
        val spec = frame.spectrum[i % frame.spectrum.size]
        val a = i * 2.39996f + t * (0.5f + spec)
        val dist = sqrt(i.toFloat() / count) * min(cx, cy) * (0.85f + beat * 0.35f + bass * 0.25f)
        val jitterX = sin(t * 9f + i) * (4f + beat * 18f)
        val jitterY = cos(t * 8f + i * 1.3f) * (4f + beat * 18f)
        drawCircle(
            color = avsPaletteColor(p.colorMapIndex, hue, i * 6f, 0.85f),
            radius = 2.5f + spec * 7f,
            center = Offset(cx + cos(a) * dist + jitterX, cy + sin(a) * dist + jitterY)
        )
    }
}

private fun DrawScope.drawAvsColorfadeAurora(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val bands = 5
    for (b in 0 until bands) {
        val path = Path()
        val baseY = size.height * (0.25f + b * 0.13f)
        path.moveTo(0f, size.height)
        for (xStep in 0..32) {
            val u = xStep / 32f
            val spec = frame.spectrum[(xStep + b * 5) % frame.spectrum.size]
            val y = baseY + sin(u * 6f + t * (1.2f + b * 0.25f)) * (24f + spec * 65f + beat * 24f)
            path.lineTo(u * size.width, y)
        }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(
            path,
            Brush.verticalGradient(
                listOf(avsPaletteColor(p.colorMapIndex, hue, b * 55f + t * 20f, 0.42f + bass * 0.2f), Color.Transparent)
            )
        )
    }
}

private fun DrawScope.drawAvsOscilloStar(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.88f
    for (arm in 0 until sym) {
        val angle = (arm.toFloat() / sym) * 2f * PI.toFloat() + t * 0.85f
        val path = Path()
        for (i in 0 until 32) {
            val u = i / 31f
            val wf = frame.waveform[(i * 2) % frame.waveform.size]
            val perp = wf * (36f + beat * 28f + bass * 20f)
            val dist = u * maxR
            val x = cx + cos(angle) * dist - sin(angle) * perp
            val y = cy + sin(angle) * dist + cos(angle) * perp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue, arm * 45f + t * 30f, 0.9f), style = Stroke(2.4f))
    }
}

private fun DrawScope.drawAvsRotatingStars(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.82f
    val pts = List(sym) { i ->
        val a = (i.toFloat() / sym) * 2f * PI.toFloat() + t * 1.2f
        val spec = frame.spectrum[(i * 4) % frame.spectrum.size]
        val r = maxR * (0.45f + spec * 0.55f + beat * 0.2f)
        Offset(cx + cos(a) * r, cy + sin(a) * r)
    }
    for (i in pts.indices) {
        for (j in i + 1 until pts.size) {
            drawLine(
                color = avsPaletteColor(p.colorMapIndex, hue, (i + j) * 28f, 0.55f + bass * 0.35f),
                start = pts[i],
                end = pts[j],
                strokeWidth = 1.6f + beat * 2f
            )
        }
        drawCircle(avsPaletteColor(p.colorMapIndex, hue, i * 40f, 0.95f), 5f + beat * 5f, pts[i])
    }
}

private fun DrawScope.drawAvsRingSpectrum(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val baseR = min(cx, cy) * 0.42f * zoom
    val count = 31
    for (i in 0 until count) {
        val a = (i.toFloat() / count) * 2f * PI.toFloat() + t * 0.4f
        val lvl = frame.preEqBands31[i]
        val r1 = baseR * (0.85f - lvl * 0.25f)
        val r2 = baseR * (1.05f + lvl * 0.95f + beat * 0.25f)
        drawLine(
            color = avsPaletteColor(p.colorMapIndex, hue, i * 11f, 0.92f),
            start = Offset(cx + cos(a) * r1, cy + sin(a) * r1),
            end = Offset(cx + cos(a) * r2, cy + sin(a) * r2),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawAvsSimpleDualScope(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    // Classic Winamp AVS "Simple" module: mirrored spectrum bars + glowing center oscilloscope
    val count = 31
    val barW = size.width / count
    val cy = size.height / 2f
    for (i in 0 until count) {
        val lvl = frame.preEqBands31[i]
        val h = lvl * size.height * (0.44f + beat * 0.12f)
        drawRect(
            color = avsPaletteColor(p.colorMapIndex, hue, i * 11f, 0.72f),
            topLeft = Offset(i * barW + 2f, cy - h),
            size = Size((barW - 4f).coerceAtLeast(2f), h * 2f)
        )
    }
    val path = Path()
    for (i in frame.waveform.indices) {
        val x = (i.toFloat() / (frame.waveform.size - 1)) * size.width
        val y = cy + frame.waveform[i] * size.height * (0.32f + bass * 0.16f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, Color.White.copy(alpha = 0.95f), style = Stroke(2.6f + beat * 2f))
}

private fun DrawScope.drawAvsMovingParticles(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val count = 28
    for (i in 0 until count) {
        val spec = frame.spectrum[i % frame.spectrum.size]
        val x = size.width * (0.5f + 0.42f * sin(t * (0.8f + i * 0.05f) + i))
        val y = size.height * (0.5f + 0.42f * cos(t * (0.7f + i * 0.06f) + i * 1.4f))
        val r = 8f + spec * 26f + beat * 16f + bass * 8f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(avsPaletteColor(p.colorMapIndex, hue, i * 15f, 0.95f), Color.Transparent),
                center = Offset(x, y),
                radius = r
            ),
            radius = r,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawAvsPlasmaLattice(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val cols = 16; val rows = 10
    val cw = size.width / cols; val ch = size.height / rows
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val v = sin(c * 0.5f + t * 2f) + cos(r * 0.6f - t * 1.6f) + sin((c + r) * 0.4f + t)
            val norm = ((v + 3f) / 6f).coerceIn(0f, 1f)
            drawRect(
                color = avsPaletteColor(p.colorMapIndex, hue, norm * 320f, 0.35f + bass * 0.35f + beat * 0.2f),
                topLeft = Offset(c * cw, r * ch),
                size = Size(cw + 1f, ch + 1f)
            )
        }
    }
}

private fun DrawScope.drawAvsWireframeTesseract(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, zoom: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val scale = min(cx, cy) * 0.48f * zoom * (1f + beat * 0.22f + bass * 0.14f)
    fun projectCube(sizeMul: Float, rotOffset: Float): List<Offset> {
        val a = t * 0.9f + rotOffset; val b = t * 0.65f + rotOffset
        val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b)
        val pts = mutableListOf<Offset>()
        for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) for (sz in listOf(-1f, 1f)) {
            val x1 = sx * ca - sz * sa
            val z1 = sx * sa + sz * ca
            val y2 = sy * cb - z1 * sb
            val z2 = sy * sb + z1 * cb
            val persp = 2.6f / (3.4f - z2)
            pts.add(Offset(cx + x1 * scale * sizeMul * persp, cy + y2 * scale * sizeMul * persp))
        }
        return pts
    }
    val outer = projectCube(1.0f, 0f)
    val inner = projectCube(0.52f, 0.35f)
    val edges = listOf(0 to 1, 0 to 2, 0 to 4, 1 to 3, 1 to 5, 2 to 3, 2 to 6, 3 to 7, 4 to 5, 4 to 6, 5 to 7, 6 to 7)
    edges.forEach { (i, j) ->
        drawLine(avsPaletteColor(p.colorMapIndex, hue, 0f, 0.9f), outer[i], outer[j], 2.5f + beat * 2f)
        drawLine(avsPaletteColor(p.colorMapIndex, hue, 160f, 0.9f), inner[i], inner[j], 2f)
    }
    for (i in 0 until 8) {
        drawLine(avsPaletteColor(p.colorMapIndex, hue, 80f, 0.65f), outer[i], inner[i], 1.6f)
    }
}

private fun DrawScope.drawAvsTeslaArcs(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams, sym: Int
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.95f
    for (bolt in 0 until sym.coerceAtMost(8)) {
        val baseA = (bolt.toFloat() / sym) * 2f * PI.toFloat() + t * 0.6f
        val path = Path().apply { moveTo(cx, cy) }
        for (s in 1..14) {
            val u = s / 14f
            val spec = frame.spectrum[(bolt * 4 + s) % frame.spectrum.size]
            val jag = sin(t * 18f + s * 3.1f + bolt) * (16f + spec * 36f + beat * 26f)
            val r = u * maxR
            val x = cx + cos(baseA) * r - sin(baseA) * jag
            val y = cy + sin(baseA) * r + cos(baseA) * jag
            path.lineTo(x, y)
        }
        drawPath(path, avsPaletteColor(p.colorMapIndex, hue + 190f, bolt * 25f, 0.95f), style = Stroke(2.2f + bass * 2f))
    }
}

private fun DrawScope.drawAvsFireworksShell(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    val bursts = 3
    for (b in 0 until bursts) {
        val phaseB = ((t * 0.65f + b * 0.33f) % 1f)
        val bx = size.width * (0.25f + b * 0.25f)
        val by = size.height * (0.35f + (b % 2) * 0.25f)
        val rays = 24
        for (r in 0 until rays) {
            val a = (r.toFloat() / rays) * 2f * PI.toFloat()
            val spec = frame.spectrum[(r + b * 7) % frame.spectrum.size]
            val dist = phaseB * min(size.width, size.height) * (0.38f + spec * 0.25f + beat * 0.15f)
            val x = bx + cos(a) * dist
            val y = by + sin(a) * dist + phaseB * phaseB * 45f
            drawCircle(
                color = avsPaletteColor(p.colorMapIndex, hue, b * 110f + r * 8f, (1f - phaseB).coerceAtLeast(0.05f)),
                radius = 3.5f + bass * 3f,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawAvsCyberRadar(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float,
    p: VisualizerParams, mid: Float, high: Float
) {
    val cx = size.width / 2f; val cy = size.height / 2f
    val maxR = min(cx, cy) * 0.88f
    for (r in 1..4) {
        drawCircle(avsPaletteColor(p.colorMapIndex, hue + 120f, 0f, 0.35f), maxR * r / 4f, Offset(cx, cy), style = Stroke(1.5f))
    }
    val sweep = t * 2.2f
    drawLine(
        color = avsPaletteColor(p.colorMapIndex, hue + 120f, 0f, 0.95f),
        start = Offset(cx, cy),
        end = Offset(cx + cos(sweep) * maxR, cy + sin(sweep) * maxR),
        strokeWidth = 3f + beat * 3f
    )
    for (i in 0 until 20) {
        val spec = frame.spectrum[(i * 2) % frame.spectrum.size]
        val a = (i / 20f) * 2f * PI.toFloat()
        val r = maxR * (0.2f + spec * 0.75f)
        drawCircle(
            avsPaletteColor(p.colorMapIndex, hue + 120f, (mid + high) * 140f, 0.85f),
            3f + spec * 6f + bass * 3f,
            Offset(cx + cos(a) * r, cy + sin(a) * r)
        )
    }
}

private fun DrawScope.drawAvsFractalTree(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float, p: VisualizerParams
) {
    fun branch(x: Float, y: Float, len: Float, angle: Float, depth: Int) {
        if (depth <= 0 || len < 6f) return
        val nx = x + cos(angle) * len
        val ny = y + sin(angle) * len
        val spec = frame.spectrum[(depth * 5) % frame.spectrum.size]
        drawLine(
            color = avsPaletteColor(p.colorMapIndex, hue, depth * 45f + t * 25f, 0.88f),
            start = Offset(x, y),
            end = Offset(nx, ny),
            strokeWidth = depth * 1.2f + bass
        )
        val spread = 0.38f + spec * 0.38f + beat * 0.16f + sin(t + depth) * 0.12f
        branch(nx, ny, len * 0.72f, angle - spread, depth - 1)
        branch(nx, ny, len * 0.72f, angle + spread, depth - 1)
    }
    branch(size.width / 2f, size.height * 0.94f, size.height * 0.24f, -PI.toFloat() / 2f, 6)
}

private fun DrawScope.drawAvsHyperdriveLayers(
    frame: AudioVisualFrame, t: Float, bass: Float, beat: Float, hue: Float,
    p: VisualizerParams, sym: Int, zoom: Float
) {
    drawAvsRotoBlitterVortex(frame, t, bass, beat, hue, p, sym, zoom)
    drawAvsStarfieldWarp(frame, t * 1.3f, bass, beat, hue + 120f, p, zoom)
    drawAvsOscilloStar(frame, -t * 0.7f, bass, beat, hue + 210f, p, sym)
}
