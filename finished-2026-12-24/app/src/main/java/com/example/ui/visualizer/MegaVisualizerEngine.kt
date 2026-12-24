package com.example.ui.visualizer

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AudioVisualFrame
import com.example.data.ClassicVisualizerKind
import com.example.data.UnifiedVisualizerSelection
import com.example.data.VisualizerParams
import com.example.data.VisualizerSystem
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextDim

/**
 * Unified 3-System, 451-Preset Visualization Engine:
 * 1) Winamp MilkDrop WebGL2 (Butterchurn): 395 verified unique bundled presets
 * 2) Winamp AVS Modular Engine: 40 native AVS preset engines
 * 3) Winamp Classic & Hardware Systems: 16 native 60fps Canvas systems
 *
 * Supports instant hard jumps between systems and presets, randomized [VisualizerParams],
 * independent [visualizerOn] power switch, and independent [beatResponseOn] toggle.
 */
@Composable
fun MegaVisualizerCanvas(
    selection: UnifiedVisualizerSelection,
    visualizerOn: Boolean,
    beatResponseOn: Boolean,
    audioFrame: AudioVisualFrame,
    onMilkDropStatus: (presetName: String, totalPresets: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    if (!visualizerOn) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = "Visualizer Off",
                    tint = TextDim.copy(alpha = 0.45f),
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "VISUALIZER OFF",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextDim.copy(alpha = 0.6f)
                )
            }
        }
        return
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    val spectrumPeaks = remember { FloatArray(32) }
    var webGlUnsupported by remember { mutableStateOf(false) }

    LaunchedEffect(selection.system) {
        if (selection.system != VisualizerSystem.MILKDROP || webGlUnsupported) {
            val startNanos = System.nanoTime()
            while (true) {
                withFrameNanos { frameNanos ->
                    timeSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
                }
            }
        }
    }

    val effectiveFrame = remember(audioFrame, beatResponseOn, selection.params.beatKickStrength) {
        if (beatResponseOn) {
            audioFrame.copy(
                beatPulse = (audioFrame.beatPulse * selection.params.beatKickStrength).coerceIn(0f, 1.5f)
            )
        } else {
            audioFrame.copy(
                beatPulse = 0f,
                isBeat = false
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (selection.system == VisualizerSystem.MILKDROP && !webGlUnsupported) {
            MilkDropWebViewHost(
                presetIndex = selection.milkDropIndex,
                params = selection.params,
                beatResponseOn = beatResponseOn,
                audioFrame = effectiveFrame,
                onReady = onMilkDropStatus,
                onUnsupported = { webGlUnsupported = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = selection.params
                val sx = (if (p.mirrorMode == 1 || p.mirrorMode == 3) -1f else 1f) *
                    p.zoomRate.coerceIn(0.85f, 1.25f)
                val sy = (if (p.mirrorMode == 2 || p.mirrorMode == 3) -1f else 1f) *
                    p.zoomRate.coerceIn(0.85f, 1.25f)

                when (selection.system) {
                    VisualizerSystem.AVS -> {
                        scale(scaleX = sx, scaleY = sy) {
                            drawAvsPreset(
                                presetIndex = selection.avsIndex,
                                frame = effectiveFrame,
                                phase = timeSec,
                                params = p,
                                beatResponseOn = beatResponseOn
                            )
                        }
                    }
                    VisualizerSystem.MILKDROP -> {
                        // WebGL2 fallback on older emulators/GPUs without WebGL2 support
                        scale(scaleX = sx, scaleY = sy) {
                            drawMilkDropPlasma(timeSec * p.speedScale + p.hueOffsetDeg * 0.01f, effectiveFrame)
                        }
                    }
                    VisualizerSystem.CLASSIC -> {
                        val scaledT = timeSec * p.speedScale + (p.hueOffsetDeg * 0.02f)
                        scale(scaleX = sx, scaleY = sy) {
                            when (selection.classicKind) {
                                ClassicVisualizerKind.TORNADO_VORTEX -> drawTornadoVortex(scaledT, effectiveFrame)
                                ClassicVisualizerKind.WINAMP_SPECTRUM -> drawWinampSpectrum(scaledT, effectiveFrame, spectrumPeaks)
                                ClassicVisualizerKind.CRT_OSCILLOSCOPE -> drawCrtOscilloscope(scaledT, effectiveFrame)
                                ClassicVisualizerKind.GEISS_TUNNEL -> drawGeissTunnel(scaledT, effectiveFrame)
                                ClassicVisualizerKind.ANALOG_VU_METERS -> drawAnalogVuMeters(scaledT, effectiveFrame)
                                ClassicVisualizerKind.LED_MATRIX_GRID -> drawLedMatrixGrid(scaledT, effectiveFrame)
                                ClassicVisualizerKind.SYNTHWAVE_GRID -> drawSynthwaveGrid(scaledT, effectiveFrame)
                                ClassicVisualizerKind.WARP_STARFIELD -> drawWarpStarfield(scaledT, effectiveFrame)
                                ClassicVisualizerKind.XMB_RIBBON_WAVES -> drawXmbRibbonWaves(scaledT, effectiveFrame)
                                ClassicVisualizerKind.MATRIX_RAIN -> drawMatrixRain(scaledT, effectiveFrame)
                                ClassicVisualizerKind.LISSAJOUS_HARMONICS -> drawLissajousHarmonics(scaledT, effectiveFrame)
                                ClassicVisualizerKind.SOLAR_BASS_ORB -> drawSolarBassOrb(scaledT, effectiveFrame)
                                ClassicVisualizerKind.FIRE_SPECTRUM -> drawFireSpectrum(scaledT, effectiveFrame)
                                ClassicVisualizerKind.VINYL_TURNTABLE -> drawVinylTurntable(scaledT, effectiveFrame)
                                ClassicVisualizerKind.CLUB_LASER_RIG -> drawClubLaserRig(scaledT, effectiveFrame)
                                ClassicVisualizerKind.PHASE_GONIOMETER -> drawPhaseGoniometer(scaledT, effectiveFrame)
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MilkDropWebViewHost(
    presetIndex: Int,
    params: VisualizerParams,
    beatResponseOn: Boolean,
    audioFrame: AudioVisualFrame,
    onReady: (presetName: String, totalPresets: Int) -> Unit,
    onUnsupported: () -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isReady by remember { mutableStateOf(false) }

    LaunchedEffect(presetIndex, isReady) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.loadMilkPresetHard && window.loadMilkPresetHard($presetIndex)",
                null
            )
        }
    }

    LaunchedEffect(params, isReady) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.applyMilkParams && window.applyMilkParams(${params.hueOffsetDeg}, ${params.zoomRate}, ${params.speedScale}, ${params.mirrorMode}, ${params.beatKickStrength})",
                null
            )
        }
    }

    LaunchedEffect(audioFrame.bassEnergy, audioFrame.midEnergy, audioFrame.highEnergy, audioFrame.beatPulse, beatResponseOn, isReady) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.setAudioEnergy && window.setAudioEnergy(${audioFrame.bassEnergy}, ${audioFrame.midEnergy}, ${audioFrame.highEnergy}, ${audioFrame.beatPulse}, $beatResponseOn)",
                null
            )
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                webViewClient = WebViewClient()
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onReady(total: Int, presetName: String) {
                            post {
                                isReady = true
                                onReady(presetName, total)
                            }
                        }

                        @JavascriptInterface
                        fun onPresetChanged(presetName: String) {
                            post {
                                onReady(presetName, -1)
                            }
                        }

                        @JavascriptInterface
                        fun onUnsupported() {
                            post { onUnsupported() }
                        }
                    },
                    "MilkDropBridge"
                )
                loadUrl("file:///android_asset/milkdrop.html")
                webViewRef = this
            }
        },
        onRelease = { view ->
            view.stopLoading()
            view.destroy()
            webViewRef = null
        }
    )
}
