package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FeatureToggles
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.MintAccent
import com.example.ui.theme.NeonBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelLight
import com.example.ui.theme.PanelMid
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.TextDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarningAmber

/**
 * 12 Individual Independent ON/OFF Buttons + Instant RANDOM Jump + Archive-First Cloud Sync + Help.
 * Every button persists independently; turning one OFF never turns another OFF.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IndividualTogglesBar(
    toggles: FeatureToggles,
    isCloudSyncing: Boolean,
    cloudSyncBanner: String?,
    activeVisualizerLabel: String,
    onToggleVisualizer: () -> Unit,
    onJumpRandomNow: () -> Unit,
    onToggleRandomCycle: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleBeatResponse: () -> Unit,
    onToggleResponseLights: () -> Unit,
    onToggleEq: () -> Unit,
    onToggleAutoTuneEq: () -> Unit,
    onToggleRadioMode: () -> Unit,
    onToggleSongId: () -> Unit,
    onToggleLockScreenDisplay: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSyncArchiveFirst: () -> Unit,
    onOpenInstructions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PanelLight,
        border = BorderStroke(1.dp, NeonBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INDIVIDUAL MASTER SWITCHES (12 INDEPENDENT)",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = cloudSyncBanner ?: "Every button persists separately — turning one off never turns another off.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cloudSyncBanner != null) MintAccent else TextDim,
                        fontWeight = if (cloudSyncBanner != null) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.testTag("sync_status_text")
                    )
                    Text(
                        text = "VIZ: $activeVisualizerLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = HotMagenta,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.testTag("active_viz_status_text")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onSyncArchiveFirst,
                        shape = RoundedCornerShape(8.dp),
                        color = MintAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MintAccent),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cloud_archive_sync_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isCloudSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MintAccent
                                )
                            } else {
                                Icon(Icons.Rounded.Backup, "Archive and backup settings", tint = MintAccent, modifier = Modifier.size(16.dp))
                            }
                            Text("BACKUP", style = MaterialTheme.typography.labelSmall, color = MintAccent, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        onClick = onOpenInstructions,
                        shape = RoundedCornerShape(8.dp),
                        color = PurpleAccent.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, PurpleAccent),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_instructions_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.HelpOutline, "Open Instructions and Help", tint = TextPrimary, modifier = Modifier.size(16.dp))
                            Text("DOCS", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Instant RANDOM hard-jump action bar + all 12 independent ON/OFF switches
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Instant RANDOM hard-jump trigger (jumps system + preset + randomizes parameters)
                Surface(
                    onClick = onJumpRandomNow,
                    shape = RoundedCornerShape(10.dp),
                    color = HotMagenta.copy(alpha = 0.24f),
                    border = BorderStroke(1.5.dp, HotMagenta),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("random_jump_visualizer_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Casino, "Random Jump Visualizer", tint = HotMagenta, modifier = Modifier.size(18.dp))
                        Text(
                            text = "RANDOM JUMP",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                IndependentSwitchChip("VISUALIZER", toggles.visualizerOn, Icons.Rounded.Visibility, CyanAccent, "toggle_visualizer", onToggleVisualizer)
                IndependentSwitchChip("AUTO RANDOM", toggles.randomCycleOn, Icons.Rounded.AutoAwesome, HotMagenta, "toggle_random_cycle", onToggleRandomCycle)
                IndependentSwitchChip("LYRICS", toggles.lyricsOn, Icons.Rounded.Subtitles, MintAccent, "toggle_lyrics", onToggleLyrics)
                IndependentSwitchChip("BEAT SYNC", toggles.beatResponseOn, Icons.Rounded.GraphicEq, WarningAmber, "toggle_beat_response", onToggleBeatResponse)
                IndependentSwitchChip("LIGHTS", toggles.responseLightsOn, Icons.Rounded.LightMode, CyanAccent, "toggle_response_lights", onToggleResponseLights)
                IndependentSwitchChip("31-BAND EQ", toggles.eqEnabled, Icons.Rounded.Equalizer, MintAccent, "toggle_eq_enabled", onToggleEq)
                IndependentSwitchChip("AUTO-TUNE", toggles.autoTuneEqOn, Icons.Rounded.AutoFixHigh, PurpleAccent, "toggle_auto_tune_eq", onToggleAutoTuneEq)
                IndependentSwitchChip("RADIO MODE", toggles.radioModeOn, Icons.Rounded.Radio, WarningAmber, "toggle_radio_mode", onToggleRadioMode)
                IndependentSwitchChip("SONG ID", toggles.songIdOn, Icons.Rounded.MusicNote, HotMagenta, "toggle_song_id", onToggleSongId)
                IndependentSwitchChip("LOCK SCREEN", toggles.lockScreenDisplayOn, Icons.Rounded.Lock, CyanAccent, "toggle_lock_screen_display", onToggleLockScreenDisplay)
                IndependentSwitchChip("SHUFFLE", toggles.shuffleOn, Icons.Rounded.Shuffle, PurpleAccent, "toggle_shuffle", onToggleShuffle)
                IndependentSwitchChip("REPEAT", toggles.repeatOn, Icons.Rounded.Repeat, MintAccent, "toggle_repeat", onToggleRepeat)
            }
        }
    }
}

@Composable
private fun IndependentSwitchChip(
    label: String,
    isOn: Boolean,
    icon: ImageVector,
    activeColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isOn) activeColor.copy(alpha = 0.18f) else PanelDark,
        border = BorderStroke(1.dp, if (isOn) activeColor else PanelMid),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isOn) activeColor else TextDim.copy(alpha = 0.35f))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = icon,
                contentDescription = "$label ${if (isOn) "On" else "Off"}",
                tint = if (isOn) activeColor else TextDim,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$label: ${if (isOn) "ON" else "OFF"}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = if (isOn) TextPrimary else TextDim,
                fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
