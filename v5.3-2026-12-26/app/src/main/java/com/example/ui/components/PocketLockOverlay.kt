package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AudioVisualFrame
import com.example.data.LyricLine
import com.example.data.SUPPORTED_TRANSLATION_LANGUAGES
import com.example.data.VERIFIED_TOTAL_PRESET_COUNT
import com.example.data.translationLanguageCode
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeoColors
import com.example.ui.theme.OrbitronFont
import com.example.ui.visualizer.MegaVisualizerCanvas
import com.example.viewmodel.NeoRadioUiState
import kotlinx.coroutines.flow.StateFlow

/**
 * Full-Screen Pocket Lock Overlay:
 * - 100% Edge-to-Edge Background = Unified 451-Preset Library (395 MilkDrop + 40 AVS + 16 Classic)
 *   randomly cycling across systems & presets with randomized parameters!
 * - Clear VISUALIZER ON/OFF button & RANDOM hard-jump button directly on the Lock Screen
 * - Always-On Lyrics (synced track lyrics OR live Gemini audio captioning + translation)
 * - Beat Response: both visualizers AND lyrics move/pulse with the detected beat when Beat Sync is ON
 * - Radio Mode Song ID badge & one-tap ID SONG right on Lock Screen!
 */
@Composable
fun PocketLockOverlay(
    state: NeoRadioUiState,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onNextTrack: () -> Unit,
    onUnlock: () -> Unit,
    onToggleVisualizerOn: () -> Unit,
    onRandomVisualizer: () -> Unit,
    onToggleRandomCycle: () -> Unit,
    onToggleLiveAiListen: () -> Unit,
    onIdentifySong: () -> Unit,
    onSelectTranslationLanguage: (String) -> Unit,
    onMilkDropStatus: (String, Int) -> Unit,
    onMilkDropFallback: () -> Unit = {}
) {
    BackHandler(onBack = onUnlock)
    val audioFrame by visualFrameFlow.collectAsStateWithLifecycle()
    var showLangPicker by remember { mutableStateOf(false) }

    val activeTrack = if (state.crossfader <= 0f) state.deckA.track else state.deckB.track
    val activePos = if (state.crossfader <= 0f) state.deckA.positionSec else state.deckB.positionSec
    val activeDur = if (state.crossfader <= 0f) state.deckA.durationSec else state.deckB.durationSec

    val displayLyrics: List<LyricLine> = remember(
        activeTrack?.lyrics,
        state.liveTranscribedLyrics,
        state.isLiveTranscribing,
        state.toggles.radioModeOn
    ) {
        val trackLyrics = activeTrack?.lyrics.orEmpty()
        if ((state.isLiveTranscribing || state.toggles.radioModeOn) && state.liveTranscribedLyrics.isNotEmpty()) {
            state.liveTranscribedLyrics
        } else if (trackLyrics.isNotEmpty()) {
            trackLyrics
        } else {
            state.liveTranscribedLyrics
        }
    }

    // Beat-driven scale & bounce for lyrics box when Beat Response is ON
    val lyricBeatScale by animateFloatAsState(
        targetValue = if (state.toggles.beatResponseOn) {
            1f + (audioFrame.beatPulse * 0.065f).coerceIn(0f, 0.09f)
        } else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "lyricBeatScale"
    )
    val lyricBeatLift by animateFloatAsState(
        targetValue = if (state.toggles.beatResponseOn) {
            -(audioFrame.beatPulse * 8f).coerceIn(0f, 10f)
        } else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "lyricBeatLift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("pocket_lock_overlay")
    ) {
        // 1. FULL-BACKGROUND UNIFIED 451-PRESET VISUALIZER (or clean OFF standby)
        MegaVisualizerCanvas(
            selection = state.visualizer,
            visualizerOn = state.toggles.visualizerOn,
            beatResponseOn = state.toggles.beatResponseOn,
            visualFrameFlow = visualFrameFlow,
            onMilkDropStatus = onMilkDropStatus,
            onMilkDropFallback = onMilkDropFallback,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle scrims for readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
        )

        // 2. TOP POCKET LOCK INFO HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .border(1.dp, NeoColors.LockGold, RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LOCK SCREEN • ${audioFrame.estimatedBpm} BPM",
                        fontFamily = OrbitronFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = NeoColors.LockGold
                    )
                }
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .border(1.dp, NeoColors.LiveCyan, RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "[${state.visualizer.system.label}] ${state.visualizer.displayName.take(22)}",
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = NeoColors.LiveCyan,
                        maxLines = 1
                    )
                }
            }

            // Title / Radio Song ID Display
            val headerTitle = when {
                state.toggles.radioModeOn && state.radioState.identifiedSong != null ->
                    "${state.radioState.identifiedSong.title} — ${state.radioState.identifiedSong.artist}"
                state.toggles.radioModeOn ->
                    "RADIO: ${state.radioState.source.label} (${"%.1f".format(state.radioState.frequencyMhz)} MHz)"
                else -> activeTrack?.title ?: "STANDBY"
            }
            Text(
                text = headerTitle,
                fontFamily = OrbitronFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Quick Top Action Pills: AI LISTEN + TRANSLATE + AUTO-CYCLE + ID SONG (when Radio/Song ID on)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LockPillButton(
                    label = if (state.isLiveTranscribing) "● CAPTIONING" else "LIVE CAPTION",
                    icon = if (state.isLiveTranscribing) Icons.Default.Mic else Icons.Default.MicOff,
                    accent = if (state.isLiveTranscribing) NeoColors.VfdBright else NeoColors.LiveCyan,
                    modifier = Modifier.testTag("lock_ai_listen_button"),
                    onClick = onToggleLiveAiListen
                )
                val lockLangCode = translationLanguageCode(state.targetTranslationLanguage)
                LockPillButton(
                    label = if (state.targetTranslationLanguage == "Off") "TRANSLATE" else "TRANSLATE: $lockLangCode",
                    icon = Icons.Default.Translate,
                    accent = if (state.targetTranslationLanguage != "Off") NeoColors.LockGold else NeoColors.TextSecondary,
                    modifier = Modifier.testTag("lock_translate_button"),
                    onClick = { showLangPicker = true }
                )
                if (state.toggles.songIdOn) {
                    LockPillButton(
                        label = if (state.radioState.isIdentifyingSong) "ID..." else "ID SONG",
                        icon = Icons.Default.MusicNote,
                        accent = HotMagenta,
                        modifier = Modifier.testTag("lock_song_id_button"),
                        onClick = onIdentifySong
                    )
                }
            }
        }

        // 3. ALWAYS-ON LYRICS OVERLAY (Beat-Synced & Live-Captioned!)
        if (state.toggles.lyricsOn) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp)
                    .graphicsLayer {
                        scaleX = lyricBeatScale
                        scaleY = lyricBeatScale
                        translationY = lyricBeatLift
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(
                        width = if (state.toggles.beatResponseOn && audioFrame.isBeat) 2.dp else 1.dp,
                        color = when {
                            state.toggles.beatResponseOn && audioFrame.isBeat -> HotMagenta
                            state.isLiveTranscribing -> NeoColors.VfdPhosphor.copy(alpha = 0.78f)
                            else -> Color.White.copy(alpha = 0.24f)
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("lock_always_on_lyrics_box"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = when {
                            state.isTranscribingChunk -> "● GEMINI LIVE AUDIO CAPTIONING..."
                            state.isLiveTranscribing -> "● LIVE CAPTIONS + BEAT SYNC ACTIVE"
                            displayLyrics.isNotEmpty() -> "● LIVE LYRICS${if (state.toggles.beatResponseOn) " • BEAT SYNC" else ""}"
                            else -> "● LYRICS READY — TAP 'LIVE CAPTION' TO LISTEN & TRANSCRIBE"
                        },
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (state.isLiveTranscribing) NeoColors.VfdBright else NeoColors.LiveCyan
                    )

                    state.lyricsStatusBanner?.let { banner ->
                        Text(
                            text = banner,
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = NeoColors.LockGold,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (displayLyrics.isEmpty()) {
                        Text(
                            text = "No embedded lyrics for this audio — tap LIVE CAPTION above to listen to playing audio/radio and drop live lyrics here automatically.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        val idx = computeCurrentLyricIndex(displayLyrics, activePos, activeDur)
                        val from = (idx - 1).coerceAtLeast(0)
                        val to = (idx + 3).coerceAtMost(displayLyrics.size)
                        displayLyrics.subList(from, to).forEachIndexed { offset, line ->
                            val isCur = (from + offset) == idx
                            Text(
                                text = line.text,
                                color = if (isCur) Color.White else Color.White.copy(alpha = 0.56f),
                                fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.Normal,
                                fontSize = if (isCur) 20.sp else 14.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = if (isCur) 26.sp else 19.sp
                            )
                            if (!line.translatedText.isNullOrBlank()) {
                                Text(
                                    text = line.translatedText,
                                    color = if (isCur) NeoColors.LockGold else NeoColors.LiveCyan.copy(alpha = 0.7f),
                                    fontWeight = if (isCur) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = if (isCur) 15.sp else 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. BOTTOM POCKET LOCK CONTROLS: NEXT / VIZ ON-OFF / RANDOM 451 / CYCLE / UNLOCK
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LockCornerButton(
                label = "NEXT",
                icon = Icons.Default.SkipNext,
                accent = NeoColors.EmeraldLight,
                modifier = Modifier.testTag("lock_next_button"),
                onClick = onNextTrack
            )
            LockCornerButton(
                label = if (state.toggles.visualizerOn) "VIZ ON" else "VIZ OFF",
                icon = if (state.toggles.visualizerOn) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                accent = if (state.toggles.visualizerOn) NeoColors.LiveCyan else NeoColors.TextMuted,
                modifier = Modifier.testTag("lock_viz_on_off_button"),
                onClick = onToggleVisualizerOn
            )
            LockCornerButton(
                label = "RANDOM",
                icon = Icons.Default.Casino,
                accent = HotMagenta,
                modifier = Modifier.testTag("lock_viz_random_button"),
                onClick = onRandomVisualizer
            )
            LockCornerButton(
                label = if (state.toggles.randomCycleOn) "CYCLE" else "HOLD",
                icon = Icons.Default.AutoAwesome,
                accent = if (state.toggles.randomCycleOn) NeoColors.ElectricViolet else NeoColors.TextMuted,
                modifier = Modifier.testTag("lock_cycle_button"),
                onClick = onToggleRandomCycle
            )
            LockCornerButton(
                label = "UNLOCK",
                icon = Icons.Default.LockOpen,
                accent = NeoColors.LockGold,
                modifier = Modifier.testTag("lock_unlock_button"),
                onClick = onUnlock
            )
        }
    }

    if (showLangPicker) {
        AlertDialog(
            onDismissRequest = { showLangPicker = false },
            containerColor = Color(0xFF0E121B),
            title = { Text("Live Translation ($VERIFIED_TOTAL_PRESET_COUNT-Viz Lock Screen)", fontFamily = OrbitronFont, fontSize = 12.sp, color = NeoColors.LockGold) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(SUPPORTED_TRANSLATION_LANGUAGES.size) { idx ->
                        val lang = SUPPORTED_TRANSLATION_LANGUAGES[idx]
                        val sel = lang == state.targetTranslationLanguage
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) NeoColors.VfdBorder else Color(0xFF171D29))
                                .clickable {
                                    onSelectTranslationLanguage(lang)
                                    showLangPicker = false
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(lang, color = if (sel) NeoColors.VfdBright else Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLangPicker = false }) { Text("Close", color = NeoColors.LiveCyan) }
            }
        )
    }
}

@Composable
private fun LockPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(1.dp, accent, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
        Text(label, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.White)
    }
}

@Composable
private fun LockCornerButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .size(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.76f))
            .border(1.5.dp, accent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = Color.White)
    }
}
