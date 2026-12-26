package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AVS_PRESET_CATALOG
import com.example.data.AudioVisualFrame
import com.example.data.ClassicVisualizerKind
import com.example.data.LibraryTab
import com.example.data.LyricLine
import com.example.data.NeoTrack
import com.example.data.SUPPORTED_TRANSLATION_LANGUAGES
import com.example.data.VERIFIED_AVS_PRESET_COUNT
import com.example.data.VERIFIED_CLASSIC_PRESET_COUNT
import com.example.data.VERIFIED_MILKDROP_PRESET_COUNT
import com.example.data.VERIFIED_TOTAL_PRESET_COUNT
import com.example.data.VisualizerSystem
import com.example.data.translationLanguageCode
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeoColors
import com.example.ui.theme.OrbitronFont
import com.example.ui.visualizer.MegaVisualizerCanvas
import com.example.viewmodel.NeoRadioUiState
import kotlinx.coroutines.flow.StateFlow

@Composable
fun LibrarySectionCard(
    state: NeoRadioUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onLoadTrackToDeck: (Int, NeoTrack) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onImportLocalAudio: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, trackId: String) -> Unit,
    onPlayPlaylist: (playlistId: String) -> Unit
) {
    var newPlaylistName by remember { mutableStateOf("") }
    var armedDeck by remember { mutableIntStateOf(0) }
    var trackForPlaylistPicker by remember { mutableStateOf<NeoTrack?>(null) }

    val filteredTracks = remember(state.tracks, state.activeLibraryTab, state.searchQuery) {
        val base = when (state.activeLibraryTab) {
            LibraryTab.FAVORITES -> state.tracks.filter { it.isFavorite }
            else -> state.tracks
        }
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) base else base.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.genre.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF10131A), RoundedCornerShape(10.dp))
            .border(1.5.dp, NeoColors.SteelBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LIBRARY — TAP TRACK FOR DECK ${if (armedDeck == 0) "A" else "B"}",
                fontFamily = OrbitronFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = NeoColors.TextPrimary
            )
            Button(
                onClick = onImportLocalAudio,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeoColors.VfdBorder, contentColor = NeoColors.VfdBright),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(48.dp).testTag("import_audio_button")
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = "Import audio file", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("IMPORT", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val favCount = state.tracks.count { it.isFavorite }
            LibTabPill("ALL (${state.tracks.size})", state.activeLibraryTab == LibraryTab.ALL, Modifier.weight(1f)) {
                onSelectTab(LibraryTab.ALL)
            }
            LibTabPill("★ FAV ($favCount)", state.activeLibraryTab == LibraryTab.FAVORITES, Modifier.weight(1f)) {
                onSelectTab(LibraryTab.FAVORITES)
            }
            LibTabPill("PLAYLISTS (${state.playlists.size})", state.activeLibraryTab == LibraryTab.PLAYLISTS, Modifier.weight(1f)) {
                onSelectTab(LibraryTab.PLAYLISTS)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LibTabPill(
                label = if (armedDeck == 0) "● LOAD TO DECK A" else "LOAD TO DECK A",
                active = armedDeck == 0,
                activeColor = NeoColors.LiveCyan,
                modifier = Modifier.weight(1f).testTag("arm_load_a_button")
            ) { armedDeck = 0 }
            LibTabPill(
                label = if (armedDeck == 1) "● LOAD TO DECK B" else "LOAD TO DECK B",
                active = armedDeck == 1,
                activeColor = NeoColors.CueAmber,
                modifier = Modifier.weight(1f).testTag("arm_load_b_button")
            ) { armedDeck = 1 }
        }

        if (state.activeLibraryTab != LibraryTab.PLAYLISTS) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search tracks, artists, genres...", fontSize = 12.sp, color = NeoColors.TextMuted) },
                singleLine = true,
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = NeoColors.TextSecondary)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeoColors.EmeraldPlay,
                    unfocusedBorderColor = NeoColors.SteelBorder,
                    focusedTextColor = NeoColors.TextPrimary,
                    unfocusedTextColor = NeoColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("library_search_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                filteredTracks.forEach { track ->
                    val isNowPlaying = state.deckA.track?.id == track.id || state.deckB.track?.id == track.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isNowPlaying) Color(0xFF062C1E) else Color(0xFF151923))
                            .border(
                                1.dp,
                                if (isNowPlaying) NeoColors.EmeraldPlay else Color(0xFF232938),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { onLoadTrackToDeck(armedDeck, track) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (isNowPlaying) NeoColors.VfdBright else NeoColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} • ${track.genre} • ${track.bpm} BPM${if (track.lyrics.isNotEmpty()) " • LYRICS" else ""}",
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 9.sp,
                                color = NeoColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(track.id) }) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (track.isFavorite) NeoColors.LockGold else NeoColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { trackForPlaylistPicker = track }) {
                            Icon(
                                imageVector = Icons.Default.PlaylistAdd,
                                contentDescription = "Add to playlist",
                                tint = NeoColors.LiveCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("New playlist name", fontSize = 12.sp, color = NeoColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeoColors.EmeraldPlay,
                        unfocusedBorderColor = NeoColors.SteelBorder,
                        focusedTextColor = NeoColors.TextPrimary,
                        unfocusedTextColor = NeoColors.TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeoColors.EmeraldPlay, contentColor = Color.Black),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create playlist")
                }
            }

            state.playlists.forEach { pl ->
                val isSelectedPl = state.selectedPlaylistId == pl.id
                val firstTrackTitle = pl.trackIds.firstOrNull()?.let { id ->
                    state.tracks.firstOrNull { it.id == id }?.title
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelectedPl) Color(0xFF062C1E) else Color(0xFF151923))
                        .border(
                            1.dp,
                            if (isSelectedPl) NeoColors.EmeraldPlay else NeoColors.SteelBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onPlayPlaylist(pl.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("playlist_row_${pl.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSelectedPl) "▶ ${pl.name}" else pl.name,
                            color = if (isSelectedPl) NeoColors.VfdBright else NeoColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${pl.trackIds.size} tracks${if (firstTrackTitle != null) " • $firstTrackTitle" else ""}${if (isSelectedPl) " • PLAYING" else ""}",
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 10.sp,
                            color = if (isSelectedPl) NeoColors.EmeraldLight else NeoColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onPlayPlaylist(pl.id) },
                        modifier = Modifier.testTag("playlist_play_${pl.id}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play playlist ${pl.name}", tint = NeoColors.VfdBright)
                    }
                }
            }
        }
    }

    trackForPlaylistPicker?.let { pickedTrack ->
        AlertDialog(
            onDismissRequest = { trackForPlaylistPicker = null },
            containerColor = Color(0xFF121620),
            title = { Text("Add '${pickedTrack.title}' to Playlist", color = NeoColors.TextPrimary, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.playlists.forEach { pl ->
                        Button(
                            onClick = {
                                onAddTrackToPlaylist(pl.id, pickedTrack.id)
                                trackForPlaylistPicker = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeoColors.ButtonTop, contentColor = NeoColors.TextPrimary),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("${pl.name} (${pl.trackIds.size})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { trackForPlaylistPicker = null }) {
                    Text("Close", color = NeoColors.LiveCyan)
                }
            }
        )
    }
}

@Composable
private fun LibTabPill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = NeoColors.EmeraldPlay,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) activeColor.copy(alpha = 0.22f) else Color(0xFF171C26))
            .border(1.dp, if (active) activeColor else NeoColors.SteelBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (active) activeColor else NeoColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Unified 451-Preset Visualization Deck (395 MilkDrop + 40 AVS + 16 Classic) + Always-On Live Lyrics Panel.
 */
@Composable
fun VisualizationAndLyricsSection(
    state: NeoRadioUiState,
    visualFrameFlow: StateFlow<AudioVisualFrame>,
    onToggleVisualizerOn: () -> Unit,
    onJumpRandom: () -> Unit,
    onToggleRandomCycle: () -> Unit,
    onSelectMilkDrop: (Int) -> Unit,
    onSelectAvs: (Int) -> Unit,
    onSelectClassic: (ClassicVisualizerKind) -> Unit,
    onOpenFullLockVisualizer: () -> Unit,
    onToggleLiveAiListen: () -> Unit,
    onPickAudioToTranscribe: () -> Unit,
    onSelectTranslationLanguage: (String) -> Unit,
    onMilkDropStatus: (String, Int) -> Unit,
    onMilkDropFallback: () -> Unit = {},
    onRequestSignIn: () -> Unit = {}
) {
    var showLibraryDialog by remember { mutableStateOf(false) }
    var dialogTab by remember { mutableStateOf(VisualizerSystem.AVS) }
    var showLangDialog by remember { mutableStateOf(false) }

    val activeTrack = if (state.crossfader <= 0f) state.deckA.track else state.deckB.track
    val activePos = if (state.crossfader <= 0f) state.deckA.positionSec else state.deckB.positionSec
    val activeDur = if (state.crossfader <= 0f) state.deckA.durationSec else state.deckB.durationSec

    val activeLyrics: List<LyricLine> = remember(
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1118), RoundedCornerShape(10.dp))
            .border(1.5.dp, NeoColors.SteelBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "UNIFIED VISUALIZER ($VERIFIED_TOTAL_PRESET_COUNT PRESETS • 3 SYSTEMS)",
                    fontFamily = OrbitronFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = NeoColors.LiveCyan
                )
                Text(
                    text = "[${state.visualizer.system.label}] ${state.visualizer.displayName}",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 10.sp,
                    color = NeoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val p = state.visualizer.params
                Text(
                    text = "Params: Hue ${p.hueOffsetDeg.toInt()}° • Sym ${p.symmetryCount} • Spd ${"%.1f".format(p.speedScale)}x • Mirror ${p.mirrorMode}",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 8.sp,
                    color = NeoColors.TextMuted
                )
            }
            Button(
                onClick = onOpenFullLockVisualizer,
                colors = ButtonDefaults.buttonColors(containerColor = NeoColors.LockGold, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 10.dp),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(48.dp).testTag("viz_fullscreen_lock_button")
            ) {
                Icon(Icons.Default.Fullscreen, contentDescription = "Full screen lock visualizer", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("LOCK", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
        }

        // Embedded Visualizer Canvas Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.5.dp, NeoColors.LiveCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
        ) {
            if (!state.isPocketLockOpen) {
                MegaVisualizerCanvas(
                    selection = state.visualizer,
                    visualizerOn = state.toggles.visualizerOn,
                    beatResponseOn = state.toggles.beatResponseOn,
                    visualFrameFlow = visualFrameFlow,
                    onMilkDropStatus = onMilkDropStatus,
                    onMilkDropFallback = onMilkDropFallback,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Box(
                    modifier = Modifier.matchParentSize().background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Text("RUNNING FULL-SCREEN ON LOCK OVERLAY", fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = NeoColors.LockGold)
                }
            }
        }

        // Visualizer Control Strip (Clear ON/OFF, RANDOM hard-jump, 451-Library Picker, Auto-Cycle)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VizActionChip(
                label = if (state.toggles.visualizerOn) "VIZ: ON" else "VIZ: OFF",
                icon = if (state.toggles.visualizerOn) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                accent = if (state.toggles.visualizerOn) NeoColors.VfdBright else NeoColors.CrimsonRed,
                modifier = Modifier.testTag("inapp_viz_on_off_button"),
                onClick = onToggleVisualizerOn
            )
            VizActionChip(
                label = "RANDOM JUMP",
                icon = Icons.Default.Casino,
                accent = HotMagenta,
                modifier = Modifier.testTag("viz_random_button"),
                onClick = onJumpRandom
            )
            VizActionChip(
                label = "BROWSE ALL $VERIFIED_TOTAL_PRESET_COUNT",
                icon = Icons.Default.GraphicEq,
                accent = NeoColors.LiveCyan,
                modifier = Modifier.testTag("viz_picker_button")
            ) { showLibraryDialog = true }
            VizActionChip(
                label = if (state.toggles.randomCycleOn) "AUTO-CYCLE: ON" else "AUTO-CYCLE: OFF",
                icon = Icons.Default.AutoAwesome,
                accent = if (state.toggles.randomCycleOn) NeoColors.LockGold else NeoColors.TextSecondary,
                onClick = onToggleRandomCycle
            )
        }

        // ALWAYS-ON LIVE AI LYRICS & TRANSLATION DECK (respects independent lyricsOn button)
        if (state.toggles.lyricsOn) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF060B10), RoundedCornerShape(8.dp))
                    .border(1.dp, if (state.isLiveTranscribing) NeoColors.VfdPhosphor else NeoColors.VfdBorder, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ALWAYS-ON LIVE LYRICS & CAPTIONING",
                        fontFamily = OrbitronFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = NeoColors.VfdBright
                    )
                    Text(
                        text = if (state.isLiveTranscribing) "● CAPTIONING" else "READY",
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (state.isLiveTranscribing) NeoColors.LiveCyan else NeoColors.EmeraldPlay
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VizActionChip(
                        label = if (state.isLiveTranscribing) "STOP LIVE CAPTION" else "LIVE LISTEN & CAPTION",
                        icon = if (state.isLiveTranscribing) Icons.Default.Mic else Icons.Default.MicOff,
                        accent = if (state.isLiveTranscribing) NeoColors.VfdBright else NeoColors.LiveCyan,
                        modifier = Modifier.testTag("toggle_live_transcribe_button"),
                        onClick = onToggleLiveAiListen
                    )
                    val langCode = translationLanguageCode(state.targetTranslationLanguage)
                    VizActionChip(
                        label = "TRANSLATE: $langCode",
                        icon = Icons.Default.Translate,
                        accent = if (state.targetTranslationLanguage != "Off") NeoColors.LockGold else NeoColors.TextSecondary,
                        modifier = Modifier.testTag("lyrics_translate_button"),
                        onClick = { showLangDialog = true }
                    )
                    VizActionChip(
                        label = "TRANSCRIBE FILE",
                        icon = Icons.Default.AudioFile,
                        accent = NeoColors.ElectricViolet,
                        modifier = Modifier.testTag("transcribe_file_button"),
                        onClick = onPickAudioToTranscribe
                    )
                }

                state.lyricsStatusBanner?.let { notice ->
                    val isErr = notice.contains("denied", ignoreCase = true) ||
                        notice.contains("failed", ignoreCase = true) ||
                        notice.contains("error", ignoreCase = true) ||
                        notice.contains("unavailable", ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isErr) Color(0xFF261212) else Color(0xFF0A1D19))
                            .border(1.dp, if (isErr) NeoColors.LockGold else NeoColors.LiveCyan, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("lyrics_status_banner"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notice,
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isErr) NeoColors.LockGold else NeoColors.VfdBright,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF020705), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF064E3B), RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (activeLyrics.isEmpty()) {
                        Text(
                            text = "No embedded lyrics on this source — tap LIVE LISTEN & CAPTION above to listen to playing audio/radio and drop live lyrics onto the player & Lock Screen.",
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 11.sp,
                            color = NeoColors.TextSecondary
                        )
                    } else {
                        val activeIdx = computeCurrentLyricIndex(activeLyrics, activePos, activeDur)
                        val start = (activeIdx - 2).coerceAtLeast(0)
                        val end = (activeIdx + 3).coerceAtMost(activeLyrics.size)
                        activeLyrics.subList(start, end).forEachIndexed { offset, line ->
                            val isCur = (start + offset) == activeIdx
                            Text(
                                text = line.text,
                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                fontSize = if (isCur) 14.sp else 12.sp,
                                color = if (isCur) NeoColors.VfdBright else NeoColors.TextSecondary
                            )
                            if (!line.translatedText.isNullOrBlank()) {
                                Text(
                                    text = "↳ ${line.translatedText}",
                                    fontSize = if (isCur) 12.sp else 10.sp,
                                    color = if (isCur) NeoColors.LockGold else NeoColors.LiveCyan.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Unified 3-System / 451-Preset Library Browser Dialog
    if (showLibraryDialog) {
        AlertDialog(
            onDismissRequest = { showLibraryDialog = false },
            containerColor = Color(0xFF0E121B),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Unified Visualizer Library ($VERIFIED_TOTAL_PRESET_COUNT Presets)", fontFamily = OrbitronFont, fontSize = 13.sp, color = NeoColors.LiveCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LibTabPill("AVS ($VERIFIED_AVS_PRESET_COUNT)", dialogTab == VisualizerSystem.AVS, Modifier.weight(1f), HotMagenta) { dialogTab = VisualizerSystem.AVS }
                        LibTabPill("MILK ($VERIFIED_MILKDROP_PRESET_COUNT)", dialogTab == VisualizerSystem.MILKDROP, Modifier.weight(1f), NeoColors.LiveCyan) { dialogTab = VisualizerSystem.MILKDROP }
                        LibTabPill("CLASSIC ($VERIFIED_CLASSIC_PRESET_COUNT)", dialogTab == VisualizerSystem.CLASSIC, Modifier.weight(1f), NeoColors.LockGold) { dialogTab = VisualizerSystem.CLASSIC }
                    }
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when (dialogTab) {
                        VisualizerSystem.AVS -> {
                            items(AVS_PRESET_CATALOG.size) { idx ->
                                val avs = AVS_PRESET_CATALOG[idx]
                                val sel = state.visualizer.id == avs.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) NeoColors.VfdBorder else Color(0xFF171D29))
                                        .clickable {
                                            onSelectAvs(avs.index)
                                            showLibraryDialog = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${idx + 1}. ${avs.name}", color = if (sel) NeoColors.VfdBright else Color.White, fontSize = 12.sp)
                                    Text(avs.moduleType, fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = HotMagenta)
                                }
                            }
                        }
                        VisualizerSystem.MILKDROP -> {
                            items(VERIFIED_MILKDROP_PRESET_COUNT) { idx ->
                                val sel = state.visualizer.system == VisualizerSystem.MILKDROP && state.visualizer.milkDropIndex == idx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) NeoColors.VfdBorder else Color(0xFF171D29))
                                        .clickable {
                                            onSelectMilkDrop(idx)
                                            showLibraryDialog = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("MilkDrop Butterchurn Preset #${idx + 1}", color = if (sel) NeoColors.VfdBright else Color.White, fontSize = 12.sp)
                                    Text("WebGL2", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.LiveCyan)
                                }
                            }
                        }
                        VisualizerSystem.CLASSIC -> {
                            items(ClassicVisualizerKind.entries.size) { idx ->
                                val k = ClassicVisualizerKind.entries[idx]
                                val sel = state.visualizer.system == VisualizerSystem.CLASSIC && state.visualizer.classicKind == k
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) NeoColors.VfdBorder else Color(0xFF171D29))
                                        .clickable {
                                            onSelectClassic(k)
                                            showLibraryDialog = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${idx + 1}. ${k.displayName}", color = if (sel) NeoColors.VfdBright else Color.White, fontSize = 12.sp)
                                    Text(k.category, fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = NeoColors.LockGold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLibraryDialog = false }) { Text("Close", color = NeoColors.LiveCyan) }
            }
        )
    }

    if (showLangDialog) {
        AlertDialog(
            onDismissRequest = { showLangDialog = false },
            containerColor = Color(0xFF0E121B),
            title = { Text("Live Lyrics Translation Language", fontFamily = OrbitronFont, fontSize = 14.sp, color = NeoColors.LockGold) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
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
                                    showLangDialog = false
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(lang, color = if (sel) NeoColors.VfdBright else NeoColors.TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLangDialog = false }) { Text("Close", color = NeoColors.LiveCyan) }
            }
        )
    }
}

@Composable
private fun VizActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF171D29))
            .border(1.dp, accent, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
        Text(label, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
    }
}

fun computeCurrentLyricIndex(lines: List<LyricLine>, posSec: Double, durationSec: Double): Int {
    if (lines.isEmpty()) return 0
    if (lines.all { it.isLiveTranscribed }) return lines.lastIndex
    if (lines.any { it.timeSec != null }) {
        var idx = 0
        for (i in lines.indices) {
            val t = lines[i].timeSec
            if (t != null && t <= posSec) idx = i
        }
        return idx
    }
    if (durationSec > 0) return ((posSec / durationSec) * lines.size).toInt().coerceIn(0, lines.lastIndex)
    return 0
}
