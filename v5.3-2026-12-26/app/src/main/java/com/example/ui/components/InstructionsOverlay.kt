package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.BackupArchiveRecord
import com.example.data.VERIFIED_AVS_PRESET_COUNT
import com.example.data.VERIFIED_CLASSIC_PRESET_COUNT
import com.example.data.VERIFIED_MILKDROP_PRESET_COUNT
import com.example.data.VERIFIED_TOTAL_PRESET_COUNT
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.MintAccent
import com.example.ui.theme.NeonBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelLight
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.TextDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full In-App Instructions & Documentation screen covering:
 * - Every individual ON/OFF button
 * - Unified 451-preset Visualization Library (MilkDrop + AVS + Classic)
 * - Always-on Lyrics, Live Captioning, Translation & Beat Sync
 * - Real 31-Band EQ, Pre-EQ Response Lights & Auto-Tune EQ
 * - Real Built-In FM Radio, Plain Antenna Facts & 4 Workarounds
 * - Shazam-Style Song ID (method & honest limits)
 * - Backup/Archive-First Sync Rule + Immutable Cloud Archive Log
 */
@Composable
fun InstructionsOverlay(
    archives: List<BackupArchiveRecord>,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDark)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.HelpOutline, null, tint = CyanAccent, modifier = Modifier.size(24.dp))
                Column {
                    Text(
                        text = "NEORADIO v${BuildConfig.VERSION_NAME} MANUAL & SYSTEM DOCS",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Build ${BuildConfig.VERSION_CODE} • 100% Free-Tier • Honest Specs & Plain Hardware Facts",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextDim
                    )
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_instructions_button")
            ) {
                Icon(Icons.Rounded.Close, "Close instructions", tint = TextPrimary)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DocCard(
                title = "1. 12 INDIVIDUAL ON/OFF BUTTONS (NO BUNDLED TOGGLES)",
                accent = CyanAccent,
                body = """
                    Every feature has its own independent ON/OFF switch that persists locally and syncs to Firestore. Turning one button OFF never turns any other button OFF:
                    • VISUALIZER: Turns the visualizer canvas ON or OFF (available in-app and on the Lock Screen).
                    • AUTO RANDOM: Enables automatic hard-jump cycling across all 3 visualization systems and presets every 14 seconds.
                    • RANDOM JUMP (button): Instantly jumps to a random visualization system + random preset + randomized runtime settings (hue, speed, symmetry, zoom, mirror mode, beat kick).
                    • LYRICS: Shows or hides lyrics in-app and on the Lock Screen.
                    • BEAT SYNC: Controls whether visualizers and Lock Screen lyrics pulse/move with the detected beat.
                    • LIGHTS: Controls the 31-band Pre-EQ LED response lights and master Bass/Mid/High response strip.
                    • 31-BAND EQ: Engages or cleanly bypasses the real 10-section cascaded biquad 31-band audio filter bank + hardware MediaPlayer EQ.
                    • AUTO-TUNE: Continuously analyzes the pre-EQ 31-band spectrum and automatically balances the EQ curve. Dragging any manual EQ slider overrides and turns Auto-Tune OFF.
                    • RADIO MODE: Opens and activates the Real Radio & SDR Tuner panel.
                    • SONG ID: Enables or disables Shazam-style Song Identification in Radio Mode.
                    • LOCK SCREEN: Permits or disables entering the full-screen Lock Screen visualizer overlay.
                    • SHUFFLE & REPEAT: Independent playback order controls for the decks.
                """.trimIndent()
            )

            DocCard(
                title = "2. UNIFIED VISUALIZATION LIBRARY ($VERIFIED_TOTAL_PRESET_COUNT VERIFIED PRESETS)",
                accent = HotMagenta,
                body = """
                    All 3 visualization systems live in ONE unified library:
                    • Winamp MilkDrop WebGL2 (Butterchurn): $VERIFIED_MILKDROP_PRESET_COUNT verified unique presets bundled locally from all 6 Butterchurn packs (Base 100, Extra 146, Extra2 122, MD1 87, Minimal 29, NonMinimal 71 — deduplicated to $VERIFIED_MILKDROP_PRESET_COUNT unique presets).
                    • Winamp AVS Modular Engine: $VERIFIED_AVS_PRESET_COUNT native AVS preset engines (SuperScope, RotoBlitter, Dynamic Movement, Dot Fountain/Plane/Grid, Timescope, Starfield, Water, Mirror, Moire Interferences, RGB Channel Shift, Beat Mosaic, Scatter, Colorfade, OscilloStar, Rotating Stars, Ring, Simple, Moving Particle, Plasma, 3D Wireframes). Note: Original Winamp x86 Windows vis_avs.dll binary and external community .avs files cannot execute directly on Android, so these $VERIFIED_AVS_PRESET_COUNT native Compose AVS engines implement the core AVS modules cleanly on Android.
                    • Winamp Classic & Hardware Systems: $VERIFIED_CLASSIC_PRESET_COUNT classic systems (Tornado Vortex 3D, Winamp 2.x Spectrum, CRT Oscilloscope, Geiss Tunnel, Dual Analog VU, LED Peak Matrix, Synthwave Grid, G-Force Starfield, XMB Ribbons, Matrix Rain, Lissajous, Solar Bass Orb, Fire Spectrum, Vinyl Turntable, Laser Rig, Phase Goniometer).
                    Hard jumps (0.0s blend) switch instantly between systems and randomize runtime settings every jump.
                """.trimIndent()
            )

            DocCard(
                title = "3. ALWAYS-ON LYRICS, LIVE AUDIO CAPTIONING & BEAT SYNC",
                accent = MintAccent,
                body = """
                    • Embedded track lyrics scroll automatically in sync with playback.
                    • If a track or radio broadcast has no embedded lyrics, tap LIVE CAPTION (mic listening) so free Gemini listens to 5-second audio windows and captions vocals/lyrics live onto both the main stereo and the Lock Screen.
                    • Live Translation translates both embedded lyrics and live-captioned lines into your chosen language.
                    • When BEAT SYNC is ON, real-time bass-flux onset detection pulses both the background visualizer and the Lock Screen lyric display with the beat.
                """.trimIndent()
            )

            DocCard(
                title = "4. REAL 31-BAND EQ, PRE-EQ RESPONSE LIGHTS & AUTO-TUNE",
                accent = WarningAmber,
                body = """
                    • REAL AUDIBLE EQ: Moving any of the 31 sliders (20 Hz to 20 kHz) updates a 10-section cascaded biquad peaking filter bank in the DSP audio engine (plus Android hardware Equalizer on streamed/imported audio). Turning 31-BAND EQ OFF cleanly bypasses all filtering.
                    • TRUE PRE-EQ RESPONSE LIGHTS: Every one of the 31 bands runs a real Goertzel spectral analyzer BEFORE the EQ filter. That means when the bass side is bumping, the bass-side lights bump accurately whether those EQ sliders are turned UP, flat, or turned ALL THE WAY DOWN!
                    • AUTO-TUNE (AUTO-EQ): Smoothly adapts all 31 bands toward a balanced car-stereo loudness curve while music plays. Touch any slider or preset for instant manual override.
                """.trimIndent()
            )

            DocCard(
                title = "5. REAL RADIO SOURCES & PLAIN ANTENNA FACTS",
                accent = CyanAccent,
                body = """
                    PLAIN HARDWARE FACTS (NO MYTHS, NO FAKE FM):
                    • Bluetooth CANNOT act as an FM radio antenna.
                    • Wi-Fi itself CANNOT act as an FM radio antenna.
                    • A plain USB charging/power cable CANNOT act as an FM antenna (built-in phone FM chips are physically wired to the 3.5mm headset jack ground, not USB power pins).
                    • Most modern phones omit or disable the FM chip; NeoRadio probes your device honestly and NEVER disguises an internet stream as FM.

                    SUPPORTED RADIO SOURCES & WORKAROUNDS:
                    (a) Built-In FM Chip + Wired Antenna Workaround: On devices with an enabled FM chip, plug in a wired cable/headphones strictly as the antenna and use NeoRadio's Loudspeaker or Bluetooth Out route buttons where your phone's audio HAL permits split routing.
                    (b) External FM Receiver / Aux / Bluetooth Input: Feed audio from a pocket FM radio or external receiver into mic/aux/BT input — NeoRadio runs full 31-band EQ, pre-EQ lights, beat sync, visualizers, Song ID, and live lyrics on that live input.
                    (c) rtl_tcp Over Wi-Fi (Real FM): Plug a USB RTL-SDR dongle with its own real antenna into a PC or Raspberry Pi running `rtl_tcp`, enter its IP/port, and NeoRadio's built-in WBFM IQ demodulator receives real live FM over Wi-Fi!
                    (d) USB-OTG RTL-SDR (Real FM): Plug an RTL2832U dongle directly into your phone via USB-OTG (no headset or FM chip required). NeoRadio detects the USB dongle and requests Android USB permission; connect via a local Android RTL-SDR driver bridge (`127.0.0.1:1234`) to stream real live FM IQ into NeoRadio's demodulator.
                    (e) Internet Radio Streams: Explicitly labeled `[Internet Stream]` (IP streams over internet, not FM).
                """.trimIndent()
            )

            DocCard(
                title = "6. SHAZAM-STYLE SONG ID & FREE AI TOOLS",
                accent = HotMagenta,
                body = """
                    • In Radio Mode (or any active deck/external input), tap ID SONG to analyze a live 6-second audio clip via free-tier Firebase AI Logic (Gemini) — zero songs are ever downloaded.
                    • Shows Song Title, Artist, Confidence, puts heard/identified lyrics up on screen and Lock Screen, and saves history to Firestore.
                    • Honest limit: Free Gemini identifies songs by listening to vocals, lyrics, and strong melodic cues rather than a paid commercial acoustic-fingerprint database (like Shazam/ACRCloud), so heavy static or obscure instrumentals will honestly report as unrecognized/instrumental.
                    • Also included 100% free: Google Search music research, AI DJ chat & voice replies, audio file transcription, playable AI Song Lab, mix scorer, and document analyzer. Zero paid models or external API keys are used.
                """.trimIndent()
            )

            DocCard(
                title = "7. BACKUP / ARCHIVE-FIRST CLOUD SYNC RULE",
                accent = MintAccent,
                body = """
                    RULE: Whatever gets synced to Cloud Firestore MUST create an immutable timestamped backup archive first. Nothing is overwritten without an archived copy.
                    • When you tap SYNC, NeoRadio first writes an append-only archive document to `users/{uid}/archives/{archiveId}` (protected by Firestore security rules with `allow update: if false; allow delete: if false;`).
                    • Only AFTER that archive succeeds does NeoRadio update your live settings and playlists referencing that `lastArchiveId`.
                """.trimIndent()
            )

            // Live Immutable Cloud Archive Log
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PanelLight,
                border = BorderStroke(1.dp, MintAccent.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Backup, null, tint = MintAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "IMMUTABLE CLOUD BACKUP ARCHIVES (${archives.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MintAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (archives.isEmpty()) {
                        Text(
                            text = "No cloud archives yet. Tap SYNC on the main deck to create your first immutable backup archive and sync to Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextDim
                        )
                    } else {
                        val fmt = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US)
                        archives.take(10).forEach { arch ->
                            Surface(
                                color = PanelDark,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NeonBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "${fmt.format(Date(arch.createdAtMs))} • ${arch.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = arch.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextDim,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "Archive ID (Immutable): ${arch.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PurpleAccent,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DocCard(
    title: String,
    accent: Color,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PanelLight,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary.copy(alpha = 0.92f),
                lineHeight = 18.sp
            )
        }
    }
}
