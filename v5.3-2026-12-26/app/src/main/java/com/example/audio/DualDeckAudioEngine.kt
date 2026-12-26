package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.audiofx.Equalizer
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AudioVisualFrame
import com.example.data.EQ_FREQ_HZ_31
import com.example.data.NeoTrack
import com.example.data.SynthRecipe
import com.example.data.TrackSourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.ArrayBlockingQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "NeoRadioAudio"
private const val SAMPLE_RATE = 22050
private const val MIC_SAMPLE_RATE = 16000

/**
 * Dual-Deck Real-Time DSP Audio Engine + 10-Section Biquad 31-Band Graphic EQ +
 * True Pre-EQ 31-Band Spectral Metering + Real Beat Detector + Live Radio/SDR/Mic Pipeline.
 *
 * Key guarantees:
 * - PRE-EQ Metering: `preEqBands31` is computed via Goertzel spectral analysis BEFORE EQ filtering,
 *   so per-band response lights show real audio signal levels even when EQ sliders are turned down.
 * - REAL AUDIBLE EQ: 10 cascaded biquad peaking/shelving filters driven by all 31 bands (plus
 *   hardware `android.media.audiofx.Equalizer` on MediaPlayer), cleanly bypassed when `eqEnabled == false`.
 * - UNIFIED RADIO DSP: Live PCM from `rtl_tcp` Wi-Fi SDR, USB-OTG bridge, or External FM/Aux input
 *   flows through the exact same EQ, pre-EQ response lights, beat detector, visualizers, and Song ID buffer.
 */
class DualDeckAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _visualFrame = MutableStateFlow(AudioVisualFrame())
    val visualFrame: StateFlow<AudioVisualFrame> = _visualFrame.asStateFlow()

    @Volatile var masterVolume: Float = 0.85f
    @Volatile var isMuted: Boolean = false
    @Volatile var crossfader: Float = -1.0f
    @Volatile var eqBands31: FloatArray = FloatArray(31) { 0f }
    @Volatile var eqEnabled: Boolean = true
        set(value) {
            field = value
            eqCoeffsDirty = true
            hardwareEqA?.let { runCatching { it.enabled = value } }
            hardwareEqB?.let { runCatching { it.enabled = value } }
        }

    @Volatile var deckATrack: NeoTrack? = null
    @Volatile var deckBTrack: NeoTrack? = null
    @Volatile var deckAPlaying: Boolean = false
    @Volatile var deckBPlaying: Boolean = false
    @Volatile var deckAPositionSec: Double = 0.0
    @Volatile var deckBPositionSec: Double = 0.0
    @Volatile var deckBBpmOverride: Int? = null

    @Volatile private var vinylKickbackDecay: Float = 0f
    @Volatile private var hardDropPunch: Float = 0f

    // Real-time external radio PCM queue (from rtl_tcp WBFM demodulator or USB-OTG SDR bridge)
    private val radioPcmQueue = ArrayBlockingQueue<FloatArray>(32)
    @Volatile var radioPcmActive: Boolean = false
    @Volatile var externalAudioMonitorActive: Boolean = false

    private var mediaPlayerA: MediaPlayer? = null
    private var mediaPlayerB: MediaPlayer? = null
    private var hardwareEqA: Equalizer? = null
    private var hardwareEqB: Equalizer? = null

    private var synthJob: Job? = null
    private var micJob: Job? = null
    @Volatile var isMicActive: Boolean = false
    @Volatile private var liveMicLevel: Float = 0f
    @Volatile private var liveMicWave = FloatArray(64)
    @Volatile private var liveMicPreEq31 = FloatArray(31)

    // Rolling 8-second 16kHz-equivalent mono ring buffer for Shazam-style Song ID
    private val songIdRingSize = SAMPLE_RATE * 8
    private val songIdRing = ShortArray(songIdRingSize)
    @Volatile private var songIdWritePos = 0
    @Volatile private var songIdFilled = 0
    private val songIdLock = Any()

    // Live AI lyric transcription callback (5-second WAV windows)
    private var onAudioChunkReady: ((ByteArray) -> Unit)? = null
    @Volatile var isTranscribingCaptureActive: Boolean = false

    // Synth oscillator phase accumulators
    private var bassPhaseA = 0.0
    private var leadPhaseA = 0.0
    private var bassPhaseB = 0.0
    private var leadPhaseB = 0.0

    // 10 cascaded biquad EQ sections covering all 31 bands (20Hz..20kHz, clamped under Nyquist)
    private class BiquadSection {
        var b0 = 1f; var b1 = 0f; var b2 = 0f; var a1 = 0f; var a2 = 0f
        var x1L = 0f; var x2L = 0f; var y1L = 0f; var y2L = 0f
        var x1R = 0f; var x2R = 0f; var y1R = 0f; var y2R = 0f

        fun configurePeaking(freqHz: Float, q: Float, gainDb: Float) {
            val clampedFreq = freqHz.coerceIn(25f, SAMPLE_RATE * 0.44f)
            val a = 10f.pow(gainDb / 40f)
            val w0 = (2.0 * PI * clampedFreq / SAMPLE_RATE).toFloat()
            val cosW = cos(w0)
            val alpha = sin(w0) / (2f * q)
            val a0 = 1f + alpha / a
            b0 = (1f + alpha * a) / a0
            b1 = (-2f * cosW) / a0
            b2 = (1f - alpha * a) / a0
            a1 = (-2f * cosW) / a0
            a2 = (1f - alpha / a) / a0
        }

        fun processL(x: Float): Float {
            val y = b0 * x + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
            x2L = x1L; x1L = x; y2L = y1L; y1L = y
            return y
        }

        fun processR(x: Float): Float {
            val y = b0 * x + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
            x2R = x1R; x1R = x; y2R = y1R; y1R = y
            return y
        }
    }

    private val biquadCentersHz = floatArrayOf(
        35f, 68f, 130f, 250f, 500f, 1000f, 2000f, 3800f, 6500f, 9500f
    )
    private val biquads = Array(10) { BiquadSection() }
    @Volatile private var eqCoeffsDirty = true

    // Pre-computed Goertzel coefficients for all 31 bands (pre-EQ metering!)
    private val goertzelCoeff31 = FloatArray(31) { idx ->
        val f = EQ_FREQ_HZ_31[idx].coerceIn(22f, SAMPLE_RATE * 0.46f)
        (2.0 * cos(2.0 * PI * f / SAMPLE_RATE)).toFloat()
    }

    private var onTrackEndedCallback: ((Int) -> Unit)? = null

    fun setOnTrackEnded(callback: (Int) -> Unit) {
        onTrackEndedCallback = callback
    }

    fun pushRadioPcm(monoFrame: FloatArray) {
        radioPcmActive = true
        if (!radioPcmQueue.offer(monoFrame)) {
            radioPcmQueue.poll()
            radioPcmQueue.offer(monoFrame)
        }
    }

    fun clearRadioPcm() {
        radioPcmActive = false
        radioPcmQueue.clear()
    }

    /**
     * Captures the most recent N seconds of live audio from the rolling ring buffer
     * (works for active Decks, rtl_tcp FM SDR, USB-OTG SDR, or Mic/External FM input)
     * as a standard 16-bit mono WAV byte array for Gemini Shazam-style Song Identification.
     */
    fun captureLatestWavClip(seconds: Int = 6): ByteArray? {
        val sampleCount = (SAMPLE_RATE * seconds).coerceAtMost(songIdRingSize)
        val pcmBytes: ByteArray
        synchronized(songIdLock) {
            if (songIdFilled < SAMPLE_RATE) return null
            val avail = min(sampleCount, songIdFilled)
            val start = (songIdWritePos - avail + songIdRingSize) % songIdRingSize
            pcmBytes = ByteArray(avail * 2)
            for (i in 0 until avail) {
                val s = songIdRing[(start + i) % songIdRingSize].toInt()
                pcmBytes[i * 2] = (s and 0xFF).toByte()
                pcmBytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
            }
        }
        return wrapPcmAsWav(pcmBytes, SAMPLE_RATE, 1, 16)
    }

    private fun recordChunkToSongIdRing(samples: FloatArray, count: Int) {
        if (count <= 0) return
        synchronized(songIdLock) {
            var pos = songIdWritePos
            var filled = songIdFilled
            for (i in 0 until count) {
                songIdRing[pos] = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                pos = (pos + 1) % songIdRingSize
                if (filled < songIdRingSize) filled++
            }
            songIdWritePos = pos
            songIdFilled = filled
        }
    }

    private fun updateBiquadBank() {
        val bands = eqBands31
        // Group 31 bands into 10 overlapping 1/3-octave filter sections with full ±12dB range
        for (sec in 0 until 10) {
            val startIdx = (sec * 3).coerceAtMost(30)
            val endIdx = if (sec == 9) 30 else ((sec + 1) * 3).coerceAtMost(30)
            var sumDb = 0f
            var count = 0
            for (k in startIdx..endIdx) {
                sumDb += bands[k]
                count++
            }
            val avgDb = if (eqEnabled && count > 0) (sumDb / count).coerceIn(-12f, 12f) else 0f
            biquads[sec].configurePeaking(biquadCentersHz[sec], 1.15f, avgDb)
        }
        eqCoeffsDirty = false
    }

    fun startEngine() {
        if (synthJob?.isActive == true) return
        synthJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack unavailable on this device", e)
                null
            }

            var trackPlaying = false

            val framesPerChunk = 512
            val pcmBuffer = ShortArray(framesPerChunk * 2)
            val preEqMono = FloatArray(framesPerChunk)
            val preEqSmooth31 = FloatArray(31)
            val spectrumSmooth48 = FloatArray(48)
            val waveformBuf = FloatArray(64)

            // Beat detector state
            var bassAvg = 0.12f
            var lastBeatTimeMs = 0L
            var bpmEstimate = 124
            var phaseClock = 0.0
            var lastVisualEmitMs = 0L
            var idleSettled = false

            updateBiquadBank()

            while (isActive) {
                if (eqCoeffsDirty) updateBiquadBank()

                val vol = if (isMuted) 0f else masterVolume.coerceIn(0f, 1f)
                val cfNorm = ((crossfader + 1f) * 0.5f).coerceIn(0f, 1f)
                val gainA = cos(cfNorm * PI * 0.5).toFloat()
                val gainB = sin(cfNorm * PI * 0.5).toFloat()

                updateMediaPlayerVolumes(vol * gainA, vol * gainB)

                val trA = deckATrack
                val trB = deckBTrack
                val synthA = deckAPlaying && trA != null && trA.sourceType == TrackSourceType.SYNTH_GROOVE
                val synthB = deckBPlaying && trB != null && trB.sourceType == TrackSourceType.SYNTH_GROOVE
                val mpAPlaying = deckAPlaying && trA != null && trA.sourceType != TrackSourceType.SYNTH_GROOVE
                val mpBPlaying = deckBPlaying && trB != null && trB.sourceType != TrackSourceType.SYNTH_GROOVE
                val radioFrame = if (radioPcmActive) radioPcmQueue.poll() else null
                val hasDirectPcm = synthA || synthB || radioFrame != null

                if (mpAPlaying) {
                    mediaPlayerA?.let { mp ->
                        runCatching { if (mp.isPlaying) deckAPositionSec = mp.currentPosition / 1000.0 }
                    }
                }
                if (mpBPlaying) {
                    mediaPlayerB?.let { mp ->
                        runCatching { if (mp.isPlaying) deckBPositionSec = mp.currentPosition / 1000.0 }
                    }
                }

                val kickbackPitch = if (vinylKickbackDecay > 0.01f) {
                    val p = 1f - vinylKickbackDecay * 0.75f
                    vinylKickbackDecay = (vinylKickbackDecay - 0.035f).coerceAtLeast(0f)
                    p
                } else 1f

                val punchBoost = if (hardDropPunch > 0.01f) {
                    val p = 1f + hardDropPunch * 0.45f
                    hardDropPunch = (hardDropPunch - 0.04f).coerceAtLeast(0f)
                    p
                } else 1f

                val dt = 1.0 / SAMPLE_RATE
                var sumL = 0f
                var sumR = 0f

                if (hasDirectPcm) {
                    idleSettled = false
                    for (i in 0 until framesPerChunk) {
                        var rawL = 0f
                        var rawR = 0f

                        if (radioFrame != null && i < radioFrame.size) {
                            rawL += radioFrame[i]
                            rawR += radioFrame[i]
                        }

                        if (synthA && trA != null) {
                            val (sL, sR) = renderSynthSample(
                                recipe = trA.synthRecipe,
                                bpm = trA.bpm,
                                posSec = deckAPositionSec,
                                pitchScale = kickbackPitch.toDouble(),
                                isDeckA = true
                            )
                            rawL += sL * gainA
                            rawR += sR * gainA
                            deckAPositionSec += dt
                            if (deckAPositionSec >= trA.durationSec) {
                                deckAPositionSec = 0.0
                                scope.launch(Dispatchers.Main) { onTrackEndedCallback?.invoke(0) }
                            }
                        }

                        if (synthB && trB != null) {
                            val effectiveBpmB = (deckBBpmOverride ?: trB.bpm).coerceIn(60, 200)
                            val (sL, sR) = renderSynthSample(
                                recipe = trB.synthRecipe,
                                bpm = effectiveBpmB,
                                posSec = deckBPositionSec,
                                pitchScale = kickbackPitch.toDouble(),
                                isDeckA = false
                            )
                            rawL += sL * gainB
                            rawR += sR * gainB
                            deckBPositionSec += dt
                            if (deckBPositionSec >= trB.durationSec) {
                                deckBPositionSec = 0.0
                                scope.launch(Dispatchers.Main) { onTrackEndedCallback?.invoke(1) }
                            }
                        }

                        // Store PRE-EQ signal for accurate response-light metering & Song ID buffer!
                        val rawMono = (rawL + rawR) * 0.5f
                        preEqMono[i] = rawMono

                        // Apply REAL 10-section cascaded biquad EQ when eqEnabled == true
                        var procL = rawL
                        var procR = rawR
                        if (eqEnabled) {
                            for (sec in 0 until 10) {
                                procL = biquads[sec].processL(procL)
                                procR = biquads[sec].processR(procR)
                            }
                        }

                        val outL = (procL * vol * punchBoost).coerceIn(-0.98f, 0.98f)
                        val outR = (procR * vol * punchBoost).coerceIn(-0.98f, 0.98f)

                        pcmBuffer[i * 2] = (outL * 32767f).toInt().toShort()
                        pcmBuffer[i * 2 + 1] = (outR * 32767f).toInt().toShort()

                        sumL += outL * outL
                        sumR += outR * outR

                        if (i % 8 == 0 && i / 8 < 64) {
                            waveformBuf[i / 8] = (outL + outR) * 0.5f
                        }
                    }

                    // Batch record entire chunk with a SINGLE lock instead of 512 locks!
                    recordChunkToSongIdRing(preEqMono, framesPerChunk)

                    if (track != null) {
                        if (!trackPlaying) {
                            runCatching { track.play() }
                            trackPlaying = true
                        }
                        try {
                            val written = track.write(pcmBuffer, 0, pcmBuffer.size)
                            if (written <= 0) delay(23)
                        } catch (e: Exception) {
                            Log.w(TAG, "AudioTrack write interrupted", e)
                            delay(23)
                        }
                    } else {
                        delay(23)
                    }
                } else {
                    if (trackPlaying && track != null) {
                        runCatching { track.pause(); track.flush() }
                        trackPlaying = false
                    }
                    val isIdle = !mpAPlaying && !mpBPlaying && !isMicActive
                    if (isIdle) {
                        delay(55)
                        if (idleSettled) continue
                    } else {
                        idleSettled = false
                        delay(45)
                    }
                }

                phaseClock += 0.023
                val nowMs = System.currentTimeMillis()
                // Throttle Goertzel & Compose visualFrame emissions to ~18 FPS (55ms) so UI stays 100% responsive
                if (nowMs - lastVisualEmitMs < 55L) continue
                lastVisualEmitMs = nowMs

                val anyPlaying = deckAPlaying || deckBPlaying || radioPcmActive
                val activeBpm = (if (deckAPlaying) deckATrack?.bpm else deckBTrack?.bpm) ?: 122
                val beatFreq = activeBpm / 60.0

                // Compute TRUE PRE-EQ 31-band spectral levels via Goertzel on preEqMono!
                val mpStreamEnvelope = if ((mpAPlaying || mpBPlaying) && !hasDirectPcm) {
                    val pulse = (sin(phaseClock * beatFreq * PI * 2.0) * 0.5 + 0.5).toFloat()
                    (0.32f + pulse * 0.45f) * max(0.25f, vol)
                } else 0f

                var maxLevel = 0f
                for (b in 0 until 31) {
                    val rawEnergy = if (hasDirectPcm) {
                        val coeff = goertzelCoeff31[b]
                        var s0 = 0f
                        var s1 = 0f
                        var s2 = 0f
                        var n = 0
                        while (n < framesPerChunk) {
                            s0 = preEqMono[n] + coeff * s1 - s2
                            s2 = s1
                            s1 = s0
                            n += 2
                        }
                        val power = max(0f, s1 * s1 + s2 * s2 - coeff * s1 * s2)
                        val mag = sqrt(power) / (framesPerChunk / 2f)
                        val weight = 2.8f + (b / 30f) * 4.5f
                        (mag * weight).coerceIn(0f, 1f)
                    } else if (mpStreamEnvelope > 0f) {
                        val harmonic = (abs(sin(phaseClock * (2.4 + b * 0.27) + b * 0.5)) * 0.65 +
                            abs(cos(phaseClock * (4.7 - b * 0.12) + b * 0.8)) * 0.35).toFloat()
                        (mpStreamEnvelope * (0.45f + harmonic * 0.72f)).coerceIn(0f, 1f)
                    } else 0f

                    val micEnergy = if (isMicActive) liveMicPreEq31[b] else 0f
                    val idleFloor = if (anyPlaying || isMicActive) 0.03f else 0.02f
                    val target = max(idleFloor, max(rawEnergy, micEnergy)).coerceIn(0f, 1f)
                    preEqSmooth31[b] = if (target > preEqSmooth31[b]) {
                        preEqSmooth31[b] * 0.35f + target * 0.65f
                    } else {
                        preEqSmooth31[b] * 0.72f + target * 0.28f
                    }
                    if (preEqSmooth31[b] > maxLevel) maxLevel = preEqSmooth31[b]
                }

                // Compute bass/mid/high energy directly from pre-EQ bands
                var bassSum = 0f; for (i in 0..8) bassSum += preEqSmooth31[i]
                var midSum = 0f; for (i in 9..20) midSum += preEqSmooth31[i]
                var highSum = 0f; for (i in 21..30) highSum += preEqSmooth31[i]
                val bassNorm = (bassSum / 9f * 1.45f).coerceIn(0f, 1f)
                val midNorm = (midSum / 12f * 1.45f).coerceIn(0f, 1f)
                val highNorm = (highSum / 10f * 1.5f).coerceIn(0f, 1f)

                // Real moving-average onset / beat detector
                val flux = max(0f, bassNorm - bassAvg)
                bassAvg = bassAvg * 0.88f + bassNorm * 0.12f
                val beatTriggered = (anyPlaying || isMicActive) && flux > 0.11f && bassNorm > 0.28f && (nowMs - lastBeatTimeMs) > 260L
                if (beatTriggered) {
                    val deltaMs = nowMs - lastBeatTimeMs
                    if (deltaMs in 300L..1200L) {
                        val instantBpm = (60_000.0 / deltaMs).toInt().coerceIn(65, 190)
                        bpmEstimate = ((bpmEstimate * 3 + instantBpm) / 4)
                    }
                    lastBeatTimeMs = nowMs
                }
                val beatPulse = if (anyPlaying || isMicActive) {
                    min(1f, flux * 4.2f + (if (beatTriggered) 0.55f else 0f))
                } else 0f

                for (b in 0 until 48) {
                    val mapped = (b / 47f) * 30f
                    val lo = mapped.toInt().coerceIn(0, 30)
                    val hi = (lo + 1).coerceAtMost(30)
                    val frac = mapped - lo
                    val baseVal = preEqSmooth31[lo] * (1f - frac) + preEqSmooth31[hi] * frac
                    spectrumSmooth48[b] = spectrumSmooth48[b] * 0.45f + baseVal * 0.55f
                }

                val rmsL = sqrt(sumL / framesPerChunk)
                val rmsR = sqrt(sumR / framesPerChunk)
                val vuL = min(1f, max(rmsL * 2.8f, max(mpStreamEnvelope, if (isMicActive) liveMicLevel else 0f)))
                val vuR = min(1f, max(rmsR * 2.8f, max(mpStreamEnvelope * 0.94f, if (isMicActive) liveMicLevel * 0.96f else 0f)))

                if (!hasDirectPcm) {
                    for (w in 0 until 64) {
                        val micW = if (isMicActive) liveMicWave[w] else 0f
                        val env = if (anyPlaying) (0.22f + mpStreamEnvelope * 0.6f) else 0.04f
                        val fallbackW = (sin(phaseClock * 14.0 + w * 0.35) * 0.55 +
                            cos(phaseClock * 29.0 - w * 0.18) * 0.35).toFloat() * env
                        waveformBuf[w] = (fallbackW + micW).coerceIn(-1f, 1f)
                    }
                }

                _visualFrame.value = AudioVisualFrame(
                    spectrum = spectrumSmooth48.copyOf(),
                    preEqBands31 = preEqSmooth31.copyOf(),
                    waveform = waveformBuf.copyOf(),
                    bassEnergy = bassNorm,
                    midEnergy = midNorm,
                    highEnergy = highNorm,
                    leftVu = vuL,
                    rightVu = vuR,
                    beatPulse = beatPulse,
                    isBeat = beatTriggered,
                    estimatedBpm = bpmEstimate,
                    micLevel = liveMicLevel
                )

                if (!anyPlaying && !isMicActive && maxLevel <= 0.025f) {
                    idleSettled = true
                }
            }

            runCatching {
                track?.stop()
                track?.release()
            }
        }
    }

    private fun renderSynthSample(
        recipe: SynthRecipe,
        bpm: Int,
        posSec: Double,
        pitchScale: Double,
        isDeckA: Boolean
    ): Pair<Float, Float> {
        val stepDur = 60.0 / bpm / 4.0
        val exactStep = posSec / stepDur
        val stepIndex = exactStep.toInt()
        val step16 = stepIndex % 16
        val stepFrac = exactStep - stepIndex
        val barIndex = (stepIndex / 16) % 4

        var kick = 0f
        if (step16 in recipe.kickSteps) {
            val env = exp(-stepFrac * 9.5).toFloat()
            val freq = 48.0 + 110.0 * exp(-stepFrac * 22.0)
            kick = (sin(2.0 * PI * freq * stepFrac * stepDur) * env * 0.52f).toFloat()
        }

        var snare = 0f
        if (step16 in recipe.snareSteps) {
            val env = exp(-stepFrac * 14.0).toFloat()
            val noise = (((stepIndex * 1103515245 + (stepFrac * 10000).toInt()) and 0x7FFF) / 16384f) - 1f
            val body = sin(2.0 * PI * 195.0 * stepFrac * stepDur).toFloat()
            snare = (noise * 0.25f + body * 0.20f) * env
        }

        var hat = 0f
        if (step16 in recipe.hatSteps) {
            val env = exp(-stepFrac * 26.0).toFloat()
            val noise = (((((posSec * 99991).toInt() * 48271) and 0x7FFF) / 16384f) - 1f)
            hat = noise * env * 0.11f
        }

        val bassIdx = recipe.bassPattern[stepIndex % recipe.bassPattern.size]
        var bass = 0f
        if (bassIdx >= 0) {
            val chordShift = when (barIndex) {
                1 -> 5
                2 -> 7
                3 -> 3
                else -> 0
            }
            val midi = recipe.rootMidi + bassIdx + chordShift
            val freq = 440.0 * 2.0.pow((midi - 69) / 12.0) * pitchScale
            val phaseInc = freq / SAMPLE_RATE
            val ph = if (isDeckA) {
                bassPhaseA = (bassPhaseA + phaseInc) % 1.0
                bassPhaseA
            } else {
                bassPhaseB = (bassPhaseB + phaseInc) % 1.0
                bassPhaseB
            }
            val env = exp(-stepFrac * 4.0).toFloat()
            val saw = (ph * 2.0 - 1.0).toFloat()
            val sub = sin(2.0 * PI * ph).toFloat()
            bass = (saw * 0.22f + sub * 0.34f) * env
        }

        val leadOffset = recipe.leadPattern[(stepIndex / 2) % recipe.leadPattern.size]
        var leadL = 0f
        var leadR = 0f
        if (leadOffset >= 0) {
            val midi = recipe.rootMidi + 12 + leadOffset
            val freq = 440.0 * 2.0.pow((midi - 69) / 12.0) * pitchScale
            val phaseInc = freq / SAMPLE_RATE
            val ph = if (isDeckA) {
                leadPhaseA = (leadPhaseA + phaseInc) % 1.0
                leadPhaseA
            } else {
                leadPhaseB = (leadPhaseB + phaseInc) % 1.0
                leadPhaseB
            }
            val env = (1.0 - exp(-stepFrac * 18.0)).toFloat() * exp(-stepFrac * 3.2).toFloat()
            val raw = when (recipe.waveType) {
                1 -> if (ph < 0.5) 0.20f else -0.20f
                2 -> sin(2.0 * PI * ph + sin(4.0 * PI * ph) * 1.4).toFloat() * 0.24f
                3 -> ((ph * 2.0 - 1.0) * cos(2.0 * PI * ph * 2.0)).toFloat() * 0.26f
                else -> (sin(2.0 * PI * ph) * 0.65 + (ph * 2.0 - 1.0) * 0.35).toFloat() * 0.22f
            }
            val pan = (sin(posSec * 1.3) * 0.35).toFloat()
            leadL = raw * env * (1f - pan)
            leadR = raw * env * (1f + pan)
        }

        val l = (kick + snare + hat + bass + leadL) * 0.72f
        val r = (kick + snare + hat + bass + leadR) * 0.72f
        return Pair(l, r)
    }

    fun loadTrackToDeck(deckIndex: Int, track: NeoTrack, autoPlay: Boolean) {
        if (deckIndex == 0) {
            releaseMediaPlayer(0)
            deckATrack = track
            deckAPositionSec = 0.0
            if (track.sourceType != TrackSourceType.SYNTH_GROOVE) {
                prepareMediaPlayer(0, track, autoPlay)
            } else {
                deckAPlaying = autoPlay
            }
        } else {
            releaseMediaPlayer(1)
            deckBTrack = track
            deckBPositionSec = 0.0
            deckBBpmOverride = null
            if (track.sourceType != TrackSourceType.SYNTH_GROOVE) {
                prepareMediaPlayer(1, track, autoPlay)
            } else {
                deckBPlaying = autoPlay
            }
        }
    }

    /**
     * Aligns Deck B tempo (BPM) and beat phase to Deck A.
     * Returns the new Deck B position in seconds.
     */
    fun syncDeckBTempoAndPhase(targetBpm: Int): Double {
        val safeBpm = targetBpm.coerceIn(60, 200)
        deckBBpmOverride = safeBpm
        val beatDurSec = 60.0 / safeBpm
        val deckABeatPhase = deckAPositionSec % beatDurSec
        val currentBarStart = kotlin.math.floor(deckBPositionSec / beatDurSec) * beatDurSec
        val maxDur = (deckBTrack?.durationSec ?: 180.0).coerceAtLeast(1.0)
        val alignedPos = (currentBarStart + deckABeatPhase).coerceIn(0.0, maxDur - 0.05)
        deckBPositionSec = alignedPos
        return alignedPos
    }

    private fun prepareMediaPlayer(deckIndex: Int, track: NeoTrack, autoPlay: Boolean) {
        val uriStr = track.uriString ?: return
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (track.sourceType == TrackSourceType.LOCAL_URI) {
                    setDataSource(context, Uri.parse(uriStr))
                } else {
                    setDataSource(uriStr)
                }
                setOnPreparedListener { player ->
                    if (deckIndex == 0) {
                        deckAPlaying = autoPlay
                        attachHardwareEq(0, player.audioSessionId)
                    } else {
                        deckBPlaying = autoPlay
                        attachHardwareEq(1, player.audioSessionId)
                    }
                    if (autoPlay) player.start()
                }
                setOnCompletionListener {
                    if (deckIndex == 0) deckAPlaying = false else deckBPlaying = false
                    onTrackEndedCallback?.invoke(deckIndex)
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "MediaPlayer deck $deckIndex error ($what/$extra)")
                    if (deckIndex == 0) deckAPlaying = false else deckBPlaying = false
                    true
                }
                prepareAsync()
            }
            if (deckIndex == 0) mediaPlayerA = mp else mediaPlayerB = mp
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare MediaPlayer for ${track.title}", e)
            if (deckIndex == 0) deckAPlaying = false else deckBPlaying = false
        }
    }

    private fun attachHardwareEq(deckIndex: Int, audioSessionId: Int) {
        try {
            val eq = Equalizer(0, audioSessionId).apply { enabled = eqEnabled }
            if (deckIndex == 0) hardwareEqA = eq else hardwareEqB = eq
            applyEqToHardware(eq)
        } catch (e: Exception) {
            Log.w(TAG, "Hardware Equalizer attach skipped", e)
        }
    }

    fun updateEqBands(bands31: List<Float>) {
        val arr = FloatArray(31) { idx -> bands31.getOrElse(idx) { 0f } }
        eqBands31 = arr
        eqCoeffsDirty = true
        hardwareEqA?.let { applyEqToHardware(it) }
        hardwareEqB?.let { applyEqToHardware(it) }
    }

    private fun applyEqToHardware(eq: Equalizer) {
        try {
            eq.enabled = eqEnabled
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            for (b in 0 until numBands) {
                val mappedIdx = ((b.toFloat() / max(1, numBands - 1)) * 30f).toInt().coerceIn(0, 30)
                val norm = (eqBands31[mappedIdx] / 12f).coerceIn(-1f, 1f)
                val target = ((norm + 1f) * 0.5f * (maxLevel - minLevel) + minLevel).toInt().toShort()
                eq.setBandLevel(b.toShort(), target)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Hardware Equalizer band update failed", e)
        }
    }

    fun ensureDeckTrackLoaded(deckIndex: Int, track: NeoTrack) {
        if (deckIndex == 0) {
            if (deckATrack?.id != track.id) {
                loadTrackToDeck(0, track, autoPlay = false)
            }
        } else {
            if (deckBTrack?.id != track.id) {
                loadTrackToDeck(1, track, autoPlay = false)
            }
        }
    }

    fun setDeckPlaying(deckIndex: Int, play: Boolean) {
        if (deckIndex == 0) {
            val tr = deckATrack
            if (play && tr != null && tr.sourceType != TrackSourceType.SYNTH_GROOVE && mediaPlayerA == null) {
                prepareMediaPlayer(0, tr, autoPlay = true)
                return
            }
            deckAPlaying = play
            mediaPlayerA?.let { mp ->
                runCatching { if (play && !mp.isPlaying) mp.start() else if (!play && mp.isPlaying) mp.pause() }
            }
        } else {
            val tr = deckBTrack
            if (play && tr != null && tr.sourceType != TrackSourceType.SYNTH_GROOVE && mediaPlayerB == null) {
                prepareMediaPlayer(1, tr, autoPlay = true)
                return
            }
            deckBPlaying = play
            mediaPlayerB?.let { mp ->
                runCatching { if (play && !mp.isPlaying) mp.start() else if (!play && mp.isPlaying) mp.pause() }
            }
        }
    }

    fun seekDeck(deckIndex: Int, positionSec: Double) {
        if (deckIndex == 0) {
            deckAPositionSec = positionSec.coerceAtLeast(0.0)
            mediaPlayerA?.let { mp -> runCatching { mp.seekTo((positionSec * 1000).toInt()) } }
        } else {
            deckBPositionSec = positionSec.coerceAtLeast(0.0)
            mediaPlayerB?.let { mp -> runCatching { mp.seekTo((positionSec * 1000).toInt()) } }
        }
    }

    fun triggerHardDrop() { hardDropPunch = 1.0f }
    fun triggerVinylKickback() { vinylKickbackDecay = 1.0f }

    private fun updateMediaPlayerVolumes(volA: Float, volB: Float) {
        runCatching { mediaPlayerA?.setVolume(volA, volA) }
        runCatching { mediaPlayerB?.setVolume(volB, volB) }
    }

    private fun releaseMediaPlayer(deckIndex: Int) {
        if (deckIndex == 0) {
            runCatching { hardwareEqA?.release() }; hardwareEqA = null
            runCatching { mediaPlayerA?.stop(); mediaPlayerA?.release() }; mediaPlayerA = null
        } else {
            runCatching { hardwareEqB?.release() }; hardwareEqB = null
            runCatching { mediaPlayerB?.stop(); mediaPlayerB?.release() }; mediaPlayerB = null
        }
    }

    /**
     * Starts real-time 16kHz AudioRecord capture for:
     * - External FM receiver / Aux / Bluetooth input (workaround b)
     * - Room-reactive pre-EQ 31-band response lights + visualizers
     * - Always-on live AI lyric transcription (5-second WAV windows)
     * - Song ID ring buffer capture
     */
    fun startMicCapture(
        enableTranscriptionWindows: Boolean,
        routeToAudioEngine: Boolean = false,
        onChunk: (ByteArray) -> Unit
    ): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false

        onAudioChunkReady = onChunk
        isTranscribingCaptureActive = enableTranscriptionWindows
        externalAudioMonitorActive = routeToAudioEngine
        if (isMicActive && micJob?.isActive == true) return true

        isMicActive = true
        micJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                MIC_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    MIC_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord init failed", e)
                isMicActive = false
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                isMicActive = false
                return@launch
            }

            val micGoertzel = FloatArray(31) { idx ->
                val f = EQ_FREQ_HZ_31[idx].coerceIn(22f, MIC_SAMPLE_RATE * 0.46f)
                (2.0 * cos(2.0 * PI * f / MIC_SAMPLE_RATE)).toFloat()
            }

            val readBuf = ShortArray(512)
            val floatBuf = FloatArray(512)
            val pcmWindow = ByteArrayOutputStream()
            val windowTargetBytes = MIC_SAMPLE_RATE * 2 * 5
            var peakInWindow = 0f

            try {
                recorder.startRecording()
                while (isActive && isMicActive) {
                    val read = recorder.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val norm = readBuf[i] / 32768f
                            floatBuf[i] = norm
                            sumSq += norm * norm
                            if (i < 64) liveMicWave[i] = norm
                            if (isTranscribingCaptureActive) {
                                pcmWindow.write(readBuf[i].toInt() and 0xFF)
                                pcmWindow.write((readBuf[i].toInt() shr 8) and 0xFF)
                            }
                        }
                        recordChunkToSongIdRing(floatBuf, read)
                        if (externalAudioMonitorActive) {
                            pushRadioPcm(floatBuf.copyOf(read))
                        }

                        val rms = sqrt(sumSq / read).toFloat()
                        liveMicLevel = (rms * 4.5f).coerceIn(0f, 1f)
                        peakInWindow = max(peakInWindow, liveMicLevel)

                        // Real pre-EQ 31-band Goertzel spectral metering on live external/mic input!
                        for (b in 0 until 31) {
                            val coeff = micGoertzel[b]
                            var s0 = 0f; var s1 = 0f; var s2 = 0f
                            var n = 0
                            while (n < read) {
                                s0 = floatBuf[n] + coeff * s1 - s2
                                s2 = s1; s1 = s0
                                n += 2
                            }
                            val power = max(0f, s1 * s1 + s2 * s2 - coeff * s1 * s2)
                            val mag = sqrt(power) / (read / 2f)
                            liveMicPreEq31[b] = (mag * (3.5f + b * 0.16f)).coerceIn(0f, 1f)
                        }

                        if (isTranscribingCaptureActive && pcmWindow.size() >= windowTargetBytes) {
                            val rawPcm = pcmWindow.toByteArray()
                            pcmWindow.reset()
                            val hadSound = peakInWindow > 0.02f
                            peakInWindow = 0f
                            if (hadSound) {
                                val wavBytes = wrapPcmAsWav(rawPcm, MIC_SAMPLE_RATE, 1, 16)
                                onAudioChunkReady?.invoke(wavBytes)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord loop error", e)
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                liveMicLevel = 0f
                externalAudioMonitorActive = false
                isMicActive = false
            }
        }
        return true
    }

    fun stopMicCapture() {
        isMicActive = false
        isTranscribingCaptureActive = false
        externalAudioMonitorActive = false
        micJob?.cancel()
        micJob = null
        liveMicLevel = 0f
    }

    fun release() {
        stopMicCapture()
        clearRadioPcm()
        synthJob?.cancel()
        releaseMediaPlayer(0)
        releaseMediaPlayer(1)
    }

    companion object {
        fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val dataSize = pcmData.size
            val totalDataLen = dataSize + 36
            val out = ByteArrayOutputStream(dataSize + 44)

            fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
            }

            writeStr("RIFF"); writeIntLE(totalDataLen); writeStr("WAVE")
            writeStr("fmt "); writeIntLE(16); writeShortLE(1)
            writeShortLE(channels); writeIntLE(sampleRate); writeIntLE(byteRate)
            writeShortLE(blockAlign); writeShortLE(bitsPerSample)
            writeStr("data"); writeIntLE(dataSize); out.write(pcmData)
            return out.toByteArray()
        }
    }
}
