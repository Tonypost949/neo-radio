package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.AudioVisualFrame
import com.example.data.DeckState
import com.example.data.EQ_FREQUENCIES_31
import com.example.data.EqPreset
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeoColors
import com.example.ui.theme.OrbitronFont
import com.example.viewmodel.NeoRadioUiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun formatTimeSec(sec: Double): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

/**
 * Top Quick-Action Pocket HUD Bar — faithful to original NeoRadio APK.
 */
@Composable
fun TopPocketHudBar(
    isPlaying: Boolean,
    shuffleOn: Boolean,
    radioModeOn: Boolean,
    lockEnabled: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRadioToggle: () -> Unit,
    onLock: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NeoColors.HudBarBg, RoundedCornerShape(8.dp))
            .border(1.5.dp, NeoColors.SteelBorder, RoundedCornerShape(8.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        HudMetalButton(
            label = "PREV",
            icon = Icons.Default.SkipPrevious,
            modifier = Modifier.weight(1f).testTag("hud_prev_button"),
            onClick = onPrev
        )
        HudMetalButton(
            label = if (isPlaying) "PAUSE" else "PLAY",
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            topColor = NeoColors.EmeraldPlay,
            bottomColor = NeoColors.EmeraldDark,
            borderColor = NeoColors.EmeraldLight,
            textColor = Color.White,
            modifier = Modifier.weight(1.25f).testTag("hud_play_button"),
            onClick = onPlayPause
        )
        HudMetalButton(
            label = "NEXT",
            icon = Icons.Default.SkipNext,
            modifier = Modifier.weight(1f).testTag("hud_next_button"),
            onClick = onNext
        )
        HudMetalButton(
            label = "SHUF",
            icon = Icons.Default.Shuffle,
            topColor = if (shuffleOn) NeoColors.VfdBorder else NeoColors.ButtonTop,
            bottomColor = if (shuffleOn) Color(0xFF042F24) else NeoColors.ButtonBottom,
            borderColor = if (shuffleOn) NeoColors.EmeraldPlay else NeoColors.GunmetalBorder,
            textColor = if (shuffleOn) NeoColors.EmeraldLight else NeoColors.TextPrimary,
            modifier = Modifier.weight(0.95f).testTag("hud_shuffle_button"),
            onClick = onShuffle
        )
        HudMetalButton(
            label = "RADIO",
            icon = Icons.Default.Radio,
            topColor = if (radioModeOn) Color(0xFF78350F) else NeoColors.ButtonTop,
            bottomColor = if (radioModeOn) Color(0xFF451A03) else NeoColors.ButtonBottom,
            borderColor = if (radioModeOn) NeoColors.CueAmber else NeoColors.GunmetalBorder,
            textColor = if (radioModeOn) NeoColors.LockGold else NeoColors.TextPrimary,
            modifier = Modifier.weight(0.95f).testTag("hud_radio_button"),
            onClick = onRadioToggle
        )
        HudMetalButton(
            label = "LOCK",
            icon = Icons.Default.Lock,
            topColor = if (lockEnabled) Color(0xFF374151) else Color(0xFF1A1D24),
            bottomColor = Color(0xFF1F2937),
            borderColor = if (lockEnabled) NeoColors.LockGold else NeoColors.SteelBorder,
            textColor = if (lockEnabled) NeoColors.LockGold else NeoColors.TextMuted,
            modifier = Modifier.weight(1f).testTag("hud_lock_button"),
            onClick = onLock
        )
    }
}

@Composable
private fun HudMetalButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    topColor: Color = NeoColors.ButtonTop,
    bottomColor: Color = NeoColors.ButtonBottom,
    borderColor: Color = NeoColors.GunmetalBorder,
    textColor: Color = NeoColors.TextPrimary,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = textColor, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            color = textColor,
            fontFamily = JetBrainsMonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

/**
 * Main Car Stereo DIN-Chassis Head Unit preserving the authentic NeoRadio aesthetic,
 * upgraded with:
 * - Master Bass / Mid / High Response Light Bar (respects responseLightsOn)
 * - Real 31-Band Graphic Equalizer with TRUE PRE-EQ Per-Band LED Response Lights
 *   (bass side bumps when bass bumps, even if bass EQ sliders are pulled down!)
 * - Auto-Tune EQ & EQ Bypass indicators
 * - Account Sign-Out button
 */
@Composable
fun StereoHeadUnitChassis(
    state: NeoRadioUiState,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onStopAll: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onSignOut: () -> Unit,
    onSeekDeckA: (Float) -> Unit,
    onSeekDeckB: (Float) -> Unit,
    onSetCueDeckB: () -> Unit,
    onJumpCueDeckB: () -> Unit,
    onSyncDeckB: () -> Unit,
    onSetVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCrossfaderChange: (Float) -> Unit,
    onHardDrop: () -> Unit,
    onVinylKickback: () -> Unit,
    onBeatBlend: () -> Unit,
    onTogglePlayDeck: (Int) -> Unit,
    onEqPreset: (EqPreset) -> Unit,
    onToggleEqEnabled: () -> Unit,
    onToggleAutoTuneEq: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit
) {
    val activeTrack = if (state.crossfader <= 0f) state.deckA.track else state.deckB.track
    val activeQueue = state.selectedPlaylistId?.let { plId ->
        state.playlists.firstOrNull { it.id == plId }?.trackIds
            ?.mapNotNull { tid -> state.tracks.firstOrNull { it.id == tid } }
            ?.takeIf { it.isNotEmpty() }
    } ?: state.tracks
    val nextTracks = activeQueue.filter { it.id != activeTrack?.id }.take(3)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(NeoColors.ChassisTop, NeoColors.ChassisMid, NeoColors.ChassisBottom)),
                RoundedCornerShape(12.dp)
            )
            .border(2.5.dp, Color(0xFF2A2E38), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Stereo Top Trim Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StereoHeaderBrandAndBpm(
                userDisplayName = state.userDisplayName,
                beatResponseOn = state.toggles.beatResponseOn,
                visualFrameFlow = visualFrameFlow
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onOpenAiStudio,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF3B0764),
                        contentColor = Color(0xFFE9D5FF)
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .border(1.dp, NeoColors.ElectricViolet, RoundedCornerShape(6.dp))
                        .testTag("open_ai_studio_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "NEO AI Studio", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI STUDIO", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onStopAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B), contentColor = Color.White),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(48.dp).testTag("stereo_stop_button")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop playback", modifier = Modifier.size(16.dp))
                }
                Button(
                    onClick = onSignOut,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeoColors.ButtonTop, contentColor = NeoColors.TextSecondary),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = if (state.isGuestMode) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                        contentDescription = if (state.isGuestMode) "Sign in with Google" else "Sign out",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Master Bass / Mid / Treble Response Lights Strip (real pre-EQ signal metering!)
        if (state.toggles.responseLightsOn) {
            MasterResponseLightsStrip(
                visualFrameFlow = visualFrameFlow,
                beatResponseOn = state.toggles.beatResponseOn
            )
        }

        // Green VFD Vacuum Tube Stereo Display
        val vfdTitle = when {
            state.toggles.radioModeOn && state.radioState.identifiedSong != null ->
                "RADIO ID: ${state.radioState.identifiedSong.title} — ${state.radioState.identifiedSong.artist}"
            state.toggles.radioModeOn ->
                "RADIO [${state.radioState.source.shortLabel}] ${"%.1f".format(state.radioState.frequencyMhz)} MHz"
            else -> activeTrack?.title ?: "STANDBY"
        }
        VfdVacuumDisplay(
            nowPlaying = vfdTitle,
            deckStatus = if (state.toggles.radioModeOn) "FM / SDR RADIO"
            else if (state.deckA.isPlaying && state.deckB.isPlaying) "DUAL DECK A+B"
            else if (state.crossfader <= 0f) "STEREO CH-A" else "STEREO CH-B",
            next1 = nextTracks.getOrNull(0)?.title ?: "--",
            next2 = nextTracks.getOrNull(1)?.title ?: "--",
            next3 = nextTracks.getOrNull(2)?.title ?: "--",
            fxBanner = state.toastBanner.orEmpty(),
            liveAudioListening = state.isLiveTranscribing
        )

        // Numark Dual Waveform Visual Matching Deck
        DualWaveformDeck(
            deckA = state.deckA,
            deckB = state.deckB,
            visualFrameFlow = visualFrameFlow,
            onSeekLive = onSeekDeckA,
            onScrubCue = onSeekDeckB,
            onSetCue = onSetCueDeckB,
            onJumpCue = onJumpCueDeckB
        )

        // Rotary Volume Knob + Crossfader
        RotaryAndCrossfaderRow(
            volume = state.masterVolume,
            isMuted = state.isMuted,
            crossfader = state.crossfader,
            onSetVolume = onSetVolume,
            onToggleMute = onToggleMute,
            onCrossfaderChange = onCrossfaderChange
        )

        // 3 Analog Turntable Transition Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TransitionHardwareButton(
                title = "HARD DROP",
                accent = NeoColors.CrimsonRed,
                bgTop = Color(0xFF5A1616),
                bgBottom = Color(0xFF2B0A0A),
                modifier = Modifier.weight(1f).testTag("btn_hard_drop"),
                onClick = onHardDrop
            )
            TransitionHardwareButton(
                title = "VINYL KICKBACK",
                accent = NeoColors.ElectricViolet,
                bgTop = Color(0xFF3B1A63),
                bgBottom = Color(0xFF1E0B36),
                modifier = Modifier.weight(1f).testTag("btn_vinyl_kickback"),
                onClick = onVinylKickback
            )
            TransitionHardwareButton(
                title = "BEAT BLEND",
                accent = NeoColors.LiveCyan,
                bgTop = Color(0xFF0C3B59),
                bgBottom = Color(0xFF061E2E),
                modifier = Modifier.weight(1f).testTag("btn_beat_blend"),
                onClick = onBeatBlend
            )
        }

        // Dual DJ Decks (Deck A & Deck B + Real BPM/Phase SYNC)
        DualDjDecksSection(
            deckA = state.deckA,
            deckB = state.deckB,
            onTogglePlayDeck = onTogglePlayDeck,
            onSyncDeckB = onSyncDeckB
        )

        // Real 31-Band Hardware Graphic Equalizer Rack + True Pre-EQ Response Lights
        GraphicEqualizer31Rack(
            activePreset = state.eqPreset,
            eqEnabled = state.toggles.eqEnabled,
            autoTuneOn = state.toggles.autoTuneEqOn,
            responseLightsOn = state.toggles.responseLightsOn,
            bands31 = state.eqBands31,
            visualFrameFlow = visualFrameFlow,
            onPresetSelected = onEqPreset,
            onToggleEq = onToggleEqEnabled,
            onToggleAutoTune = onToggleAutoTuneEq,
            onBandChange = onEqBandChange
        )
    }
}

@Composable
private fun StereoHeaderBrandAndBpm(
    userDisplayName: String,
    beatResponseOn: Boolean,
    visualFrameFlow: StateFlow<AudioVisualFrame>
) {
    val audioFrame by visualFrameFlow.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(
                    if (beatResponseOn && audioFrame.isBeat) NeoColors.LockGold else NeoColors.EmeraldPlay,
                    CircleShape
                )
        )
        Column {
            Text(
                text = "NEO RADIO v${BuildConfig.VERSION_NAME}",
                fontFamily = OrbitronFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 1.5.sp,
                color = Color(0xFFE2E8F0)
            )
            Text(
                text = "${userDisplayName.uppercase()} • ${audioFrame.estimatedBpm} BPM",
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                letterSpacing = 0.8.sp,
                color = NeoColors.TextMuted
            )
        }
    }
}

/**
 * Full-width Bass / Mid / High Response Light Strip reacting to true Pre-EQ signal levels.
 * When bass is bumping, the left bass LEDs pulse crimson/amber brightly even if bass EQ sliders are at -12dB!
 */
@Composable
private fun MasterResponseLightsStrip(
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    beatResponseOn: Boolean
) {
    val audioFrame by visualFrameFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF05070B), RoundedCornerShape(8.dp))
            .border(1.dp, NeoColors.SteelBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "BASS ${(audioFrame.bassEnergy * 100).toInt()}%",
                fontFamily = JetBrainsMonoFont,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = HotMagenta
            )
            Text(
                text = "MID ${(audioFrame.midEnergy * 100).toInt()}%",
                fontFamily = JetBrainsMonoFont,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = NeoColors.VfdPhosphor
            )
            Text(
                text = "HIGH ${(audioFrame.highEnergy * 100).toInt()}%${if (beatResponseOn && audioFrame.isBeat) "  ● BEAT" else ""}",
                fontFamily = JetBrainsMonoFont,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = NeoColors.LiveCyan
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val leds = 31
            val gap = 2.5f
            val ledW = (size.width - gap * (leds - 1)) / leds
            for (i in 0 until leds) {
                val lvl = audioFrame.preEqBands31.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                val baseColor = when {
                    i < 10 -> HotMagenta // Bass side
                    i < 21 -> NeoColors.VfdPhosphor // Mid range
                    else -> NeoColors.LiveCyan // Treble side
                }
                val glowAlpha = (0.14f + lvl * 0.86f).coerceIn(0.14f, 1f)
                val barH = size.height * (0.28f + lvl * 0.72f)
                drawRoundRect(
                    color = baseColor.copy(alpha = glowAlpha),
                    topLeft = Offset(i * (ledW + gap), size.height - barH),
                    size = Size(ledW.coerceAtLeast(2f), barH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

@Composable
private fun VfdVacuumDisplay(
    nowPlaying: String,
    deckStatus: String,
    next1: String,
    next2: String,
    next3: String,
    fxBanner: String,
    liveAudioListening: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(NeoColors.VfdBezel, RoundedCornerShape(6.dp))
            .border(2.dp, Color(0xFF1A1E27), RoundedCornerShape(6.dp))
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NeoColors.VfdGlass, RoundedCornerShape(4.dp))
                .border(1.dp, NeoColors.VfdBorder, RoundedCornerShape(4.dp))
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                var y = 0f
                while (y < size.height) {
                    drawLine(Color.Black.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += 4f
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (liveAudioListening) "● VFD • LIVE AI CAPTIONING ACTIVE" else "● VFD STEREO TELEMETRY",
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (liveAudioListening) NeoColors.LiveCyan else NeoColors.VfdDim
                    )
                    Text(
                        text = deckStatus,
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = NeoColors.VfdDim
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NeoColors.VfdBorder))
                Text(
                    text = "▶ $nowPlaying",
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = NeoColors.VfdBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("⏭ 1: $next1", fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = NeoColors.VfdPhosphor.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("⏭ 2: $next2   •   3: $next3", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = NeoColors.VfdPhosphor.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis)

                if (fxBanner.isNotBlank()) {
                    Text(
                        text = fxBanner,
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = NeoColors.LockGold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DualWaveformDeck(
    deckA: DeckState,
    deckB: DeckState,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onSeekLive: (Float) -> Unit,
    onScrubCue: (Float) -> Unit,
    onSetCue: () -> Unit,
    onJumpCue: () -> Unit
) {
    val audioFrame by visualFrameFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black, RoundedCornerShape(8.dp))
            .border(1.5.dp, Color(0xFF1A1E27), RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("DECK A (LIVE)", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = NeoColors.LiveCyan)
            Text("${formatTimeSec(deckA.positionSec)} / ${formatTimeSec(deckA.durationSec)}", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.TextSecondary)
        }
        WaveformStripCanvas(
            peaks = deckA.peaks,
            progress = (deckA.positionSec / deckA.durationSec.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f),
            waveColor = NeoColors.LiveCyan,
            playheadColor = Color.White,
            energyBoost = audioFrame.bassEnergy,
            onSeek = onSeekLive
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("DECK B (CUE)", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = NeoColors.CueAmber)
            Text("CUE: ${formatTimeSec(deckB.cueOffsetSec)}", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.LockGold)
        }
        WaveformStripCanvas(
            peaks = deckB.peaks,
            progress = (deckB.positionSec / deckB.durationSec.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f),
            waveColor = NeoColors.CueAmber,
            playheadColor = NeoColors.LockGold,
            energyBoost = audioFrame.midEnergy * 0.4f,
            onSeek = onScrubCue
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF1A1F2B))
                    .border(1.dp, NeoColors.SteelBorder, RoundedCornerShape(5.dp))
                    .clickable(onClick = onSetCue),
                contentAlignment = Alignment.Center
            ) {
                Text("SET CUE B", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = NeoColors.CueAmber)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF1A1F2B))
                    .border(1.dp, NeoColors.SteelBorder, RoundedCornerShape(5.dp))
                    .clickable(onClick = onJumpCue),
                contentAlignment = Alignment.Center
            ) {
                Text("JUMP CUE B", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = NeoColors.LockGold)
            }
        }
    }
}

@Composable
private fun WaveformStripCanvas(
    peaks: List<Float>,
    progress: Float,
    waveColor: Color,
    playheadColor: Color,
    energyBoost: Float,
    onSeek: (Float) -> Unit
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF070A0F))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(4.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    if (size.width > 0) onSeek((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val midY = size.height * 0.5f
        val count = peaks.size.coerceAtLeast(1)
        val stepX = size.width / count
        val playX = progress * size.width
        for (i in 0 until count) {
            val x = i * stepX + stepX * 0.5f
            val h = peaks[i] * (size.height * 0.44f) * (0.85f + energyBoost * 0.25f)
            drawLine(
                color = if (x <= playX) waveColor else waveColor.copy(alpha = 0.35f),
                start = Offset(x, midY - h),
                end = Offset(x, midY + h),
                strokeWidth = (stepX * 0.65f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
        }
        drawLine(playheadColor, Offset(playX, 0f), Offset(playX, size.height), 2.5f)
    }
}

@Composable
private fun RotaryAndCrossfaderRow(
    volume: Float,
    isMuted: Boolean,
    crossfader: Float,
    onSetVolume: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCrossfaderChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1016), RoundedCornerShape(8.dp))
            .border(1.dp, NeoColors.SteelBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .clickable { onSetVolume(((volume + 0.1f) % 1.05f).coerceIn(0.1f, 1f)) }
                    .testTag("rotary_volume_knob"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(58.dp)) {
                    val r = size.minDimension * 0.46f
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    drawCircle(
                        Brush.sweepGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF64748B), Color(0xFF1E293B))),
                        radius = r,
                        center = center
                    )
                    drawCircle(
                        color = if (isMuted) NeoColors.CrimsonRed else NeoColors.EmeraldPlay,
                        radius = r,
                        center = center,
                        style = Stroke(2.5f)
                    )
                    drawCircle(Color(0xFF11141C), r * 0.72f, center)
                    val deg = -135f + volume * 270f
                    val rad = (deg - 90f) * PI.toFloat() / 180f
                    val p1 = Offset(center.x + cos(rad) * (r * 0.35f), center.y + sin(rad) * (r * 0.35f))
                    val p2 = Offset(center.x + cos(rad) * (r * 0.85f), center.y + sin(rad) * (r * 0.85f))
                    drawLine(if (isMuted) NeoColors.CrimsonRed else NeoColors.VfdBright, p1, p2, 4f, cap = StrokeCap.Round)
                }
            }
            Text(
                text = if (isMuted) "MUTED" else "VOL ${(volume * 100).toInt()}%",
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = if (isMuted) NeoColors.CrimsonRed else NeoColors.VfdPhosphor
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isMuted) NeoColors.CrimsonDark else NeoColors.ButtonTop)
                    .clickable(onClick = onToggleMute)
                    .padding(horizontal = 12.dp)
                    .testTag("mute_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Mute audio",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MASTER GAIN", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.TextMuted)
                Text("${(volume * 100).toInt()}%", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.EmeraldLight)
            }
            Slider(
                value = volume,
                onValueChange = onSetVolume,
                colors = SliderDefaults.colors(
                    thumbColor = NeoColors.EmeraldPlay,
                    activeTrackColor = NeoColors.EmeraldPlay,
                    inactiveTrackColor = Color(0xFF1F2937)
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CH-A", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = NeoColors.LiveCyan)
                Text("CROSSFADER", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.TextMuted)
                Text("CH-B", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = NeoColors.CueAmber)
            }
            Slider(
                value = crossfader,
                valueRange = -1f..1f,
                onValueChange = onCrossfaderChange,
                modifier = Modifier.testTag("crossfader_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = NeoColors.LockGold,
                    activeTrackColor = NeoColors.LiveCyan,
                    inactiveTrackColor = NeoColors.CueAmber
                )
            )
        }
    }
}

@Composable
private fun TransitionHardwareButton(
    title: String,
    accent: Color,
    bgTop: Color,
    bgBottom: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(1.2.dp, accent, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun DualDjDecksSection(
    deckA: DeckState,
    deckB: DeckState,
    onTogglePlayDeck: (Int) -> Unit,
    onSyncDeckB: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DeckCardPanel(
            label = "DECK A",
            deck = deckA,
            accent = NeoColors.LiveCyan,
            modifier = Modifier.weight(1f).testTag("deck_panel_a"),
            onTogglePlay = { onTogglePlayDeck(0) },
            onSyncToDeckA = null
        )
        DeckCardPanel(
            label = "DECK B",
            deck = deckB,
            accent = NeoColors.CueAmber,
            modifier = Modifier.weight(1f).testTag("deck_panel_b"),
            onTogglePlay = { onTogglePlayDeck(1) },
            onSyncToDeckA = onSyncDeckB
        )
    }
}

@Composable
private fun DeckCardPanel(
    label: String,
    deck: DeckState,
    accent: Color,
    modifier: Modifier = Modifier,
    onTogglePlay: () -> Unit,
    onSyncToDeckA: (() -> Unit)?
) {
    val shownBpm = deck.syncedBpm ?: deck.track?.bpm ?: 0
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFF10131A))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = OrbitronFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = accent)
            Text(
                text = when {
                    deck.isPlaying && deck.syncedBpm != null -> "LIVE • SYNC"
                    deck.isPlaying -> "LIVE"
                    deck.syncedBpm != null -> "SYNC ${deck.syncedBpm}"
                    else -> "CUE"
                },
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = if (deck.isPlaying) NeoColors.VfdBright else if (deck.syncedBpm != null) NeoColors.LiveCyan else NeoColors.TextMuted
            )
        }
        Text(
            text = deck.track?.title ?: "No track loaded",
            color = NeoColors.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${formatTimeSec(deck.positionSec)} / ${formatTimeSec(deck.durationSec)} • $shownBpm BPM",
            fontFamily = JetBrainsMonoFont,
            fontSize = 9.sp,
            color = if (deck.syncedBpm != null) NeoColors.LiveCyan else NeoColors.TextSecondary,
            maxLines = 1
        )
        val btnTag = if (deck.deckIndex == 0) "deck_a_play_button" else "deck_b_play_button"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = onTogglePlay,
                shape = RoundedCornerShape(5.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (deck.isPlaying) NeoColors.ButtonTop else NeoColors.VfdBorder,
                    contentColor = if (deck.isPlaying) NeoColors.TextPrimary else NeoColors.VfdBright
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag(btnTag)
            ) {
                Icon(
                    imageVector = if (deck.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (deck.isPlaying) "Pause $label" else "Play $label",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = if (deck.isPlaying) "PAUSE" else "PLAY",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            if (onSyncToDeckA != null) {
                Button(
                    onClick = onSyncToDeckA,
                    shape = RoundedCornerShape(5.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (deck.syncedBpm != null) Color(0xFF0C3B59) else Color(0xFF1E2430),
                        contentColor = if (deck.syncedBpm != null) NeoColors.LiveCyan else NeoColors.LockGold
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("deck_b_sync_button")
                ) {
                    Text(
                        text = if (deck.syncedBpm != null) "SYNCED" else "SYNC",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Real Audible 31-Band Graphic Equalizer Rack with TRUE PRE-EQ Per-Band LED Response Lights.
 * - Background segmented LED meter on each of the 31 bands reflects `preEqLevels31[idx]` (actual
 *   signal energy BEFORE EQ gain), so bass-side lights bump even when bass EQ sliders are pulled down!
 * - Interactive vertical fader sets real 10-section biquad + hardware EQ gain (±12 dB).
 * - Manual touch overrides Auto-Tune cleanly.
 */
@Composable
private fun GraphicEqualizer31Rack(
    activePreset: EqPreset,
    eqEnabled: Boolean,
    autoTuneOn: Boolean,
    responseLightsOn: Boolean,
    bands31: List<Float>,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onPresetSelected: (EqPreset) -> Unit,
    onToggleEq: () -> Unit,
    onToggleAutoTune: () -> Unit,
    onBandChange: (Int, Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0C10), RoundedCornerShape(8.dp))
            .border(1.dp, if (eqEnabled) NeoColors.SteelBorder else NeoColors.CrimsonDark, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "31-BAND REAL EQ + PRE-EQ RESPONSE LIGHTS",
                    fontFamily = OrbitronFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = NeoColors.TextPrimary
                )
                Text(
                    text = "Lights meter raw pre-EQ signal (bass bumps even if sliders are down)",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 8.sp,
                    color = NeoColors.TextMuted
                )
            }
            Box(
                modifier = Modifier
                    .background(
                        if (!eqEnabled) NeoColors.CrimsonDark
                        else if (autoTuneOn) Color(0xFF3B0764)
                        else NeoColors.VfdBorder,
                        RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (!eqEnabled) "BYPASS" else if (autoTuneOn) "AUTO-EQ" else activePreset.label,
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = if (!eqEnabled) Color(0xFFFCA5A5) else NeoColors.VfdBright
                )
            }
        }

        // Preset + EQ ON/OFF + Auto-Tune bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf(
                Triple(if (eqEnabled) "EQ: ON" else "EQ: OFF", eqEnabled, onToggleEq),
                Triple(if (autoTuneOn) "AUTO-TUNE: ON" else "AUTO-TUNE", autoTuneOn, onToggleAutoTune),
                Triple("FLAT", activePreset == EqPreset.FLAT && !autoTuneOn) { onPresetSelected(EqPreset.FLAT) },
                Triple("ROCK", activePreset == EqPreset.ROCK && !autoTuneOn) { onPresetSelected(EqPreset.ROCK) },
                Triple("HIP-HOP", activePreset == EqPreset.HIP_HOP && !autoTuneOn) { onPresetSelected(EqPreset.HIP_HOP) },
                Triple("CLUB", activePreset == EqPreset.CLUB && !autoTuneOn) { onPresetSelected(EqPreset.CLUB) },
                Triple("VOCAL", activePreset == EqPreset.VOCAL && !autoTuneOn) { onPresetSelected(EqPreset.VOCAL) }
            ).forEach { (label, active, action) ->
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (active) NeoColors.VfdBorder else NeoColors.ButtonTop)
                        .border(1.dp, if (active) NeoColors.VfdPhosphor else NeoColors.GunmetalBorder, RoundedCornerShape(5.dp))
                        .clickable(onClick = action)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (active) NeoColors.VfdBright else NeoColors.TextPrimary
                    )
                }
            }
        }

        // Interactive 31-Band Fader + True Pre-EQ Per-Band LED Response Lights Bank
        Eq31BandFadersRow(
            eqEnabled = eqEnabled,
            responseLightsOn = responseLightsOn,
            bands31 = bands31,
            visualFrameFlow = visualFrameFlow,
            onBandChange = onBandChange
        )
    }
}

@Composable
private fun Eq31BandFadersRow(
    eqEnabled: Boolean,
    responseLightsOn: Boolean,
    bands31: List<Float>,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onBandChange: (Int, Float) -> Unit
) {
    val preEqLevels31 = if (responseLightsOn) {
        visualFrameFlow.collectAsStateWithLifecycle().value.preEqBands31
    } else {
        FloatArray(31)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .horizontalScroll(rememberScrollState())
            .background(Color(0xFF040608), RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        EQ_FREQUENCIES_31.forEachIndexed { idx, freqLabel ->
            val db = bands31.getOrElse(idx) { 0f }
            val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
            val preSignal = preEqLevels31.getOrElse(idx) { 0f }.coerceIn(0f, 1f)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(28.dp).fillMaxHeight()
                ) {
                    // Top LED response dot (lights up brightly whenever this frequency band has signal!)
                    Box(
                        modifier = Modifier
                            .size(width = 18.dp, height = 5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (!responseLightsOn) Color(0xFF111827)
                                else {
                                    val ledCol = when {
                                        idx < 10 -> HotMagenta
                                        idx < 21 -> NeoColors.VfdPhosphor
                                        else -> NeoColors.LiveCyan
                                    }
                                    ledCol.copy(alpha = (0.14f + preSignal * 0.86f).coerceIn(0.14f, 1f))
                                }
                            )
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(26.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF0D1119))
                            .pointerInput(idx) {
                                detectTapGestures { tap ->
                                    val newNorm = (1f - (tap.y / size.height)).coerceIn(0f, 1f)
                                    onBandChange(idx, newNorm * 24f - 12f)
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            // 1. Background Pre-EQ LED Meter (independent of EQ slider!)
                            if (responseLightsOn) {
                                val segments = 10
                                val litCount = (preSignal * segments).toInt().coerceIn(0, segments)
                                val segH = (size.height - 6f) / segments
                                val meterCol = when {
                                    idx < 10 -> HotMagenta
                                    idx < 21 -> NeoColors.VfdPhosphor
                                    else -> NeoColors.LiveCyan
                                }
                                for (s in 0 until segments) {
                                    val yTop = size.height - 3f - (s + 1) * segH
                                    val isLit = s < litCount
                                    drawRect(
                                        color = if (isLit) meterCol.copy(alpha = 0.52f) else Color(0xFF151B26),
                                        topLeft = Offset(2f, yTop + 1f),
                                        size = Size(size.width - 4f, (segH - 2f).coerceAtLeast(1.5f))
                                    )
                                }
                            }

                            // 2. Real EQ Fader Track + Gain Bar + Thumb
                            val midY = size.height * 0.5f
                            val thumbY = size.height * (1f - norm)
                            drawLine(Color(0xFF475569), Offset(2f, midY), Offset(size.width - 2f, midY), 1f)
                            val barColor = if (!eqEnabled) Color(0xFF475569) else when {
                                db > 4f -> NeoColors.LockGold
                                db >= 0f -> NeoColors.VfdBright
                                else -> NeoColors.LiveCyan
                            }
                            drawLine(
                                color = barColor,
                                start = Offset(size.width * 0.5f, midY),
                                end = Offset(size.width * 0.5f, thumbY),
                                strokeWidth = 4.5f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = if (eqEnabled) Color.White else Color(0xFF64748B),
                                radius = 4.5f,
                                center = Offset(size.width * 0.5f, thumbY)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = freqLabel,
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 7.sp,
                        color = if (idx < 10) HotMagenta.copy(alpha = 0.85f)
                        else if (idx < 21) NeoColors.TextSecondary
                        else NeoColors.LiveCyan.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }
            }
        }
}
