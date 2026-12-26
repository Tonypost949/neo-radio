package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioRouteMode
import com.example.data.LABELED_INTERNET_STREAMS
import com.example.data.RadioSource
import com.example.data.RadioState
import com.example.data.SongHistoryRecord
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.MintAccent
import com.example.ui.theme.NeonBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelLight
import com.example.ui.theme.PanelMid
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.TextDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarningAmber

/**
 * Real Built-In Radio Receiver + 4 Antenna Workarounds + Labeled Internet Streams + Shazam-Style Song ID.
 * Plainly states hardware & antenna facts and never fakes an internet stream as FM.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioControlPanel(
    radioState: RadioState,
    songIdOn: Boolean,
    songHistory: List<SongHistoryRecord>,
    isGuestMode: Boolean,
    onSelectSource: (RadioSource) -> Unit,
    onSetFrequency: (Double) -> Unit,
    onStepFrequency: (Double) -> Unit,
    onUpdateRtlTcp: (String, String) -> Unit,
    onConnectRtlTcp: (String?, Int?) -> Unit,
    onDisconnectRtlTcp: () -> Unit,
    onScanUsbSdr: () -> Unit,
    onSetAudioRoute: (AudioRouteMode) -> Unit,
    onToggleExternalInput: () -> Unit,
    onPlayStream: (String) -> Unit,
    onIdentifySong: () -> Unit,
    onRefreshHardware: () -> Unit,
    onRequestSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hostInput by remember(radioState.rtlTcpHost) { mutableStateOf(radioState.rtlTcpHost) }
    var portInput by remember(radioState.rtlTcpPort) { mutableStateOf(radioState.rtlTcpPort.toString()) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PanelLight,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Radio, "Radio Receiver", tint = WarningAmber, modifier = Modifier.size(22.dp))
                    Column {
                        Text(
                            text = "REAL RADIO & SDR TUNER + SONG ID",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "All sources feed NeoRadio's 31-Band EQ, Lights, Beat, Visuals & Live Lyrics",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextDim
                        )
                    }
                }
                Surface(
                    onClick = onRefreshHardware,
                    shape = RoundedCornerShape(8.dp),
                    color = PanelDark,
                    border = BorderStroke(1.dp, NeonBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Refresh, "Refresh radio hardware", tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PROBE", style = MaterialTheme.typography.labelSmall, color = CyanAccent)
                    }
                }
            }

            // Plain Antenna Facts Banner (always visible & honest)
            Surface(
                color = PanelDark,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Info, null, tint = CyanAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "PLAIN ANTENNA & FM HARDWARE FACTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "• Bluetooth CANNOT be the FM antenna. Wi-Fi itself CANNOT be the FM antenna. A plain USB charging/power cable CANNOT be the FM antenna (built-in FM chips are wired to the 3.5mm headset jack ground, not USB power lines).\n" +
                            "• Working options below: (a) Wired cable/headphones strictly as antenna while routing audio to Bluetooth or loudspeaker; (b) External FM receiver audio in; (c) rtl_tcp Wi-Fi SDR dongle on a PC/Pi; (d) USB-OTG RTL-SDR dongle with its own antenna; or (e) explicitly labeled Internet Streams.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim,
                        lineHeight = 16.sp
                    )
                }
            }

            // 5 Radio Source Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RadioSource.entries.forEach { src ->
                    val selected = radioState.source == src
                    Surface(
                        onClick = { onSelectSource(src) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) WarningAmber.copy(alpha = 0.22f) else PanelDark,
                        border = BorderStroke(1.dp, if (selected) WarningAmber else PanelMid),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("radio_source_${src.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val icon = when (src) {
                                RadioSource.BUILTIN_FM -> Icons.Rounded.Headphones
                                RadioSource.EXTERNAL_INPUT -> Icons.Rounded.Mic
                                RadioSource.RTL_TCP -> Icons.Rounded.Router
                                RadioSource.USB_RTL_SDR -> Icons.Rounded.Usb
                                RadioSource.INTERNET_STREAM -> Icons.Rounded.Wifi
                            }
                            Icon(icon, src.label, tint = if (selected) WarningAmber else TextDim, modifier = Modifier.size(16.dp))
                            Text(
                                text = src.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextDim,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Active Source Requirement & Status
            Surface(
                color = PanelDark,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = radioState.source.label.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = WarningAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = radioState.source.antennaRequirement,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextDim
                    )
                    Text(
                        text = "Status: ${radioState.statusBanner}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MintAccent
                    )
                }
            }

            // FM Frequency Dial (for Built-In FM, rtl_tcp, USB RTL-SDR)
            if (radioState.source == RadioSource.BUILTIN_FM ||
                radioState.source == RadioSource.RTL_TCP ||
                radioState.source == RadioSource.USB_RTL_SDR
            ) {
                Surface(
                    color = ObsidianBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NeonBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${"%.1f".format(radioState.frequencyMhz)} MHz",
                                style = MaterialTheme.typography.headlineSmall,
                                color = CyanAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { onStepFrequency(-0.2) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("-0.2") }
                                OutlinedButton(
                                    onClick = { onStepFrequency(+0.2) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("+0.2") }
                            }
                        }
                        Slider(
                            value = radioState.frequencyMhz.toFloat(),
                            onValueChange = { onSetFrequency(it.toDouble()) },
                            valueRange = 87.5f..108.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = WarningAmber,
                                activeTrackColor = CyanAccent
                            )
                        )
                    }
                }
            }

            // Source-specific controls
            when (radioState.source) {
                RadioSource.BUILTIN_FM -> {
                    val hw = radioState.hardware
                    Text(
                        text = "Device Probe: FM Chip=${if (hw.fmChipDetected) "DETECTED" else "NOT FOUND"} • Wired Antenna=${if (hw.wiredHeadsetConnected) "PLUGGED IN" else "UNPLUGGED"} • Bluetooth Out=${if (hw.bluetoothOutConnected) "CONNECTED" else "NONE"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hw.fmChipDetected) MintAccent else WarningAmber
                    )
                    Text(
                        text = "Workaround (a) — Keep wired headphones/cable plugged in ONLY as antenna and route audio out:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AudioRouteMode.entries.forEach { mode ->
                            val active = radioState.audioRoute == mode
                            Surface(
                                onClick = { onSetAudioRoute(mode) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) CyanAccent.copy(alpha = 0.2f) else PanelDark,
                                border = BorderStroke(1.dp, if (active) CyanAccent else PanelMid),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    val ic = when (mode) {
                                        AudioRouteMode.DEFAULT -> Icons.Rounded.Headphones
                                        AudioRouteMode.SPEAKER -> Icons.Rounded.Speaker
                                        AudioRouteMode.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    }
                                    Icon(ic, mode.label, tint = if (active) CyanAccent else TextDim, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(mode.label, style = MaterialTheme.typography.labelSmall, color = if (active) TextPrimary else TextDim, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                RadioSource.EXTERNAL_INPUT -> {
                    Button(
                        onClick = onToggleExternalInput,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (radioState.externalInputActive) HotMagenta else MintAccent,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("toggle_external_radio_input_button")
                    ) {
                        Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (radioState.externalInputActive) {
                                "STOP EXTERNAL FM / AUX / BT MONITOR"
                            } else {
                                "START EXTERNAL FM / AUX / BT DSP MONITOR"
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                RadioSource.RTL_TCP -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = {
                                hostInput = it
                                onUpdateRtlTcp(it, portInput)
                            },
                            label = { Text("rtl_tcp Host IP") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = {
                                portInput = it
                                onUpdateRtlTcp(hostInput, it)
                            },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (radioState.rtlTcpConnected) onDisconnectRtlTcp()
                                else onConnectRtlTcp(hostInput, portInput.toIntOrNull())
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (radioState.rtlTcpConnected) HotMagenta else CyanAccent,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("connect_rtltcp_button")
                        ) {
                            Text(
                                if (radioState.rtlTcpConnected) "DISCONNECT RTL_TCP" else "CONNECT LIVE FM IQ",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                RadioSource.USB_RTL_SDR -> {
                    Text(
                        text = "USB-OTG Probe: ${radioState.hardware.usbRtlSdrDeviceName ?: "No RTL2832U dongle plugged in yet."}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (radioState.hardware.usbRtlSdrDetected) MintAccent else WarningAmber
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onScanUsbSdr,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("scan_usb_sdr_button")
                        ) {
                            Icon(Icons.Rounded.Usb, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SCAN USB-OTG")
                        }
                        Button(
                            onClick = {
                                if (radioState.rtlTcpConnected) onDisconnectRtlTcp()
                                else onConnectRtlTcp("127.0.0.1", 1234)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (radioState.rtlTcpConnected) HotMagenta else CyanAccent,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("connect_usb_sdr_bridge_button")
                        ) {
                            Text(
                                if (radioState.rtlTcpConnected) "STOP USB SDR" else "CONNECT USB BRIDGE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                RadioSource.INTERNET_STREAM -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LABELED_INTERNET_STREAMS.forEach { st ->
                            val isActive = radioState.activeStreamId == st.id
                            Surface(
                                onClick = { onPlayStream(st.id) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isActive) CyanAccent.copy(alpha = 0.18f) else PanelDark,
                                border = BorderStroke(1.dp, if (isActive) CyanAccent else PanelMid),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(st.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                                        Text("${st.genre} • ${st.bitrateLabel} • IP Stream (Not FM)", style = MaterialTheme.typography.labelSmall, color = TextDim)
                                    }
                                    Text(
                                        if (isActive) "TUNED" else "PLAY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActive) MintAccent else CyanAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shazam-Style Song ID Box (works across ALL radio sources!)
            Surface(
                color = PanelDark,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HotMagenta.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SHAZAM-STYLE SONG ID (NO DOWNLOADS)",
                                style = MaterialTheme.typography.labelMedium,
                                color = HotMagenta,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (songIdOn) "Free Gemini audio listening -> Song/Artist + live lyrics on screen & Lock Screen"
                                else "Song ID switch is OFF — turn SONG ID ON above to enable",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextDim
                            )
                        }
                        Button(
                            onClick = onIdentifySong,
                            enabled = songIdOn && !radioState.isIdentifyingSong,
                            colors = ButtonDefaults.buttonColors(containerColor = HotMagenta, contentColor = TextPrimary),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("identify_song_button")
                        ) {
                            if (radioState.isIdentifyingSong) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TextPrimary)
                            } else {
                                Icon(Icons.Rounded.MusicNote, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("ID SONG", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    radioState.songIdMessage?.let { msg ->
                        val isError = msg.contains("failed", ignoreCase = true) || msg.contains("error", ignoreCase = true)
                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isError) WarningAmber else CyanAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("song_id_status_banner")
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isError) WarningAmber else MintAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    radioState.identifiedSong?.let { song ->
                        Surface(
                            color = ObsidianBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MintAccent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${song.title} — ${song.artist}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MintAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Confidence: ${song.confidence} • Source: ${song.sourceLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanAccent
                                )
                                Text(
                                    text = song.methodNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    if (songHistory.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "RECENT CLOUD SONG ID HISTORY (${songHistory.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = PurpleAccent,
                            fontWeight = FontWeight.Bold
                        )
                        songHistory.take(4).forEach { rec ->
                            Text(
                                text = "• ${rec.title} — ${rec.artist} [${rec.sourceLabel} • ${rec.confidence}]",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextDim
                            )
                        }
                    }
                }
            }
        }
    }
}
