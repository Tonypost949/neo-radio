package com.example.ui.visualizer

import android.annotation.SuppressLint
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AudioVisualFrame
import com.example.data.ClassicVisualizerKind
import com.example.data.UnifiedVisualizerSelection
import com.example.data.VisualizerParams
import com.example.data.VisualizerSystem
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextDim
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive

/**
 * Detects software-WebGL Android emulators where Chromium's WebView renderer process
 * crashes on heavy Butterchurn WebGL2 shader compilation. On real GPU devices this returns false.
 */
internal fun isSoftwareWebGlEmulator(): Boolean {
    val fp = Build.FINGERPRINT.lowercase()
    val hw = Build.HARDWARE.lowercase()
    val model = Build.MODEL.lowercase()
    val product = Build.PRODUCT.lowercase()
    return fp.startsWith("generic") ||
        fp.contains("emulator") ||
        hw.contains("goldfish") ||
        hw.contains("ranchu") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        product.contains("sdk_gphone") ||
        product.contains("emulator")
}

/**
 * Process-level guard so once WebView WebGL2 fails or is unsupported on this device/emulator,
 * both in-app and lock-screen visualizers immediately render native presets with zero black frames or crashes.
 */
private object MilkDropRendererGuard {
    @Volatile
    var permanentlyFallbackToNative: Boolean = isSoftwareWebGlEmulator()
}

/**
 * Unified 3-System, 451-Preset Visualization Engine:
 * 1) Winamp MilkDrop WebGL2 (Butterchurn): 395 verified unique bundled presets
 * 2) Winamp AVS Modular Engine: 40 native AVS preset engines
 * 3) Winamp Classic & Hardware Systems: 16 native Canvas systems
 *
 * Non-blocking UI design:
 * - Reads [visualFrameFlow] in draw phase / throttled loop so parent composables NEVER recompose.
 * - Defers MilkDrop WebView mount briefly so first interactive frame and touch input stay instant.
 * - Handles WebView renderer process crashes + slow WebGL fallback cleanly without ever freezing.
 */
@Composable
fun MegaVisualizerCanvas(
    selection: UnifiedVisualizerSelection,
    visualizerOn: Boolean,
    beatResponseOn: Boolean,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onMilkDropStatus: (presetName: String, totalPresets: Int) -> Unit = { _, _ -> },
    onMilkDropFallback: () -> Unit = {},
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
    var webGlUnsupported by remember { mutableStateOf(MilkDropRendererGuard.permanentlyFallbackToNative) }
    var allowWebViewMount by remember { mutableStateOf(false) }
    var milkDropWebViewReady by remember { mutableStateOf(false) }

    // Defer WebView/Chromium startup slightly so first interactive frame & touch input are never blocked
    LaunchedEffect(selection.system, webGlUnsupported) {
        if (selection.system == VisualizerSystem.MILKDROP && !webGlUnsupported) {
            allowWebViewMount = false
            milkDropWebViewReady = false
            delay(400L)
            allowWebViewMount = true
        } else {
            allowWebViewMount = false
            milkDropWebViewReady = false
        }
    }

    // Native Canvas draw-phase clock throttled to ~24 FPS (40ms); stays active whenever WebView isn't ready
    LaunchedEffect(selection.system, webGlUnsupported, milkDropWebViewReady) {
        val showWebView = selection.system == VisualizerSystem.MILKDROP && !webGlUnsupported && milkDropWebViewReady
        if (!showWebView) {
            val startNanos = System.nanoTime()
            var lastEmitNanos = 0L
            while (isActive) {
                withFrameNanos { frameNanos ->
                    if (frameNanos - lastEmitNanos >= 40_000_000L) {
                        lastEmitNanos = frameNanos
                        timeSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. ALWAYS render native Canvas underneath unless MilkDrop WebGL2 is actively ready — NEVER black!
        val showNativeCanvas = selection.system != VisualizerSystem.MILKDROP || webGlUnsupported || !milkDropWebViewReady
        if (showNativeCanvas) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = timeSec
                val rawFrame = visualFrameFlow.value
                val p = selection.params
                val effectiveFrame = if (beatResponseOn) {
                    rawFrame.copy(
                        beatPulse = (rawFrame.beatPulse * p.beatKickStrength).coerceIn(0f, 1.5f)
                    )
                } else {
                    rawFrame.copy(beatPulse = 0f, isBeat = false)
                }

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
                                phase = t,
                                params = p,
                                beatResponseOn = beatResponseOn
                            )
                        }
                    }
                    VisualizerSystem.MILKDROP -> {
                        // Native procedural MilkDrop fallback uniquely seeded by milkDropIndex (#1..#395)
                        val seedIdx = selection.milkDropIndex.coerceAtLeast(0)
                        val presetParams = p.copy(
                            hueOffsetDeg = (p.hueOffsetDeg + (seedIdx * 37f)) % 360f,
                            symmetryCount = 4 + (seedIdx % 9),
                            speedScale = (p.speedScale * (0.85f + (seedIdx % 5) * 0.1f)).coerceIn(0.6f, 2.2f)
                        )
                        scale(scaleX = sx, scaleY = sy) {
                            drawMilkDropPlasma(t * presetParams.speedScale + seedIdx * 0.73f, effectiveFrame)
                            drawAvsPreset(
                                presetIndex = seedIdx % 40,
                                frame = effectiveFrame,
                                phase = t + seedIdx * 0.41f,
                                params = presetParams,
                                beatResponseOn = beatResponseOn
                            )
                        }
                    }
                    VisualizerSystem.CLASSIC -> {
                        val scaledT = t * p.speedScale + (p.hueOffsetDeg * 0.02f)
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

        // 2. Real Butterchurn WebGL2 overlay on supported hardware GPUs (stays invisible until ready)
        if (selection.system == VisualizerSystem.MILKDROP && !webGlUnsupported && allowWebViewMount) {
            MilkDropWebViewHost(
                presetIndex = selection.milkDropIndex,
                params = selection.params,
                beatResponseOn = beatResponseOn,
                visualFrameFlow = visualFrameFlow,
                onReady = { name, total ->
                    milkDropWebViewReady = true
                    onMilkDropStatus(name, total)
                },
                onUnsupported = {
                    MilkDropRendererGuard.permanentlyFallbackToNative = true
                    webGlUnsupported = true
                    milkDropWebViewReady = false
                    onMilkDropFallback()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (milkDropWebViewReady) 1f else 0f)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MilkDropWebViewHost(
    presetIndex: Int,
    params: VisualizerParams,
    beatResponseOn: Boolean,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onReady: (presetName: String, totalPresets: Int) -> Unit,
    onUnsupported: () -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isReady by remember { mutableStateOf(false) }
    var fallbackDispatched by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    fun triggerImmediateFallback(reason: String) {
        if (fallbackDispatched) return
        Log.w("NeoRadioViz", "MilkDrop WebView falling back immediately ($reason)")
        isReady = false
        fallbackDispatched = true
        onUnsupported()
    }

    // Lifecycle-safe pause/resume so backgrounding stops WebGL shader work cleanly
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    runCatching { webViewRef?.onPause() }
                        .onFailure { Log.w("NeoRadioViz", "WebView onPause warning", it) }
                }
                Lifecycle.Event.ON_RESUME -> {
                    runCatching { webViewRef?.onResume() }
                        .onFailure { Log.w("NeoRadioViz", "WebView onResume warning", it) }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            val wv = webViewRef
            webViewRef = null
            if (wv != null) {
                runCatching {
                    wv.onPause()
                    wv.stopLoading()
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    wv.destroy()
                }.onFailure { Log.w("NeoRadioViz", "WebView dispose warning", it) }
            }
        }
    }

    // Fast 3-second readiness watchdog so WebGL never hangs or stays black
    LaunchedEffect(isReady) {
        if (!isReady && !fallbackDispatched) {
            delay(3_000L)
            if (!isReady && !fallbackDispatched) {
                triggerImmediateFallback("WebGL load timeout")
            }
        }
    }

    LaunchedEffect(presetIndex, isReady) {
        if (isReady) {
            runCatching {
                webViewRef?.evaluateJavascript(
                    "window.loadMilkPresetHard && window.loadMilkPresetHard($presetIndex)",
                    null
                )
            }.onFailure { Log.w("NeoRadioViz", "Failed evaluating loadMilkPresetHard", it) }
        }
    }

    LaunchedEffect(params, isReady) {
        if (isReady) {
            runCatching {
                webViewRef?.evaluateJavascript(
                    "window.applyMilkParams && window.applyMilkParams(${params.hueOffsetDeg}, ${params.zoomRate}, ${params.speedScale}, ${params.mirrorMode}, ${params.beatKickStrength})",
                    null
                )
            }.onFailure { Log.w("NeoRadioViz", "Failed evaluating applyMilkParams", it) }
        }
    }

    // Single throttled loop (~6.5 Hz) instead of 45Hz per-frame LaunchedEffect churn on Main Thread
    LaunchedEffect(isReady, beatResponseOn, params.beatKickStrength) {
        if (!isReady) return@LaunchedEffect
        while (isActive) {
            val f = visualFrameFlow.value
            val pulse = if (beatResponseOn) (f.beatPulse * params.beatKickStrength).coerceIn(0f, 1.5f) else 0f
            runCatching {
                webViewRef?.evaluateJavascript(
                    "window.setAudioEnergy && window.setAudioEnergy(${f.bassEnergy}, ${f.midEnergy}, ${f.highEnergy}, $pulse, $beatResponseOn)",
                    null
                )
            }.onFailure { Log.w("NeoRadioViz", "Failed evaluating setAudioEnergy", it) }
            delay(150L)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                @SuppressLint("ClickableViewAccessibility")
                setOnTouchListener { _, _ -> false }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                webViewClient = object : WebViewClient() {
                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        val didCrash = detail?.didCrash() ?: true
                        Log.w("NeoRadioViz", "Renderer process gone (didCrash=$didCrash)")
                        if (view === webViewRef) {
                            webViewRef = null
                        }
                        runCatching {
                            (view?.parent as? ViewGroup)?.removeView(view)
                            view?.destroy()
                        }.onFailure { Log.w("NeoRadioViz", "Failed destroying crashed WebView", it) }
                        triggerImmediateFallback("Renderer process gone (didCrash=$didCrash)")
                        return true
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            triggerImmediateFallback("Main frame WebView error: ${error?.description}")
                        }
                    }
                }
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
                            post {
                                triggerImmediateFallback("WebGL2 unsupported or slow software renderer")
                            }
                        }
                    },
                    "MilkDropBridge"
                )
                loadUrl("file:///android_asset/milkdrop.html")
                webViewRef = this
            }
        },
        onRelease = { view ->
            if (webViewRef === view) {
                webViewRef = null
            }
            runCatching {
                view.stopLoading()
                view.destroy()
            }
        }
    )
}
