package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AiStudioTab
import com.example.data.SUPPORTED_TRANSLATION_LANGUAGES
import com.example.data.TextAiState
import com.example.ui.theme.HotMagenta
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeoColors
import com.example.ui.theme.OrbitronFont
import com.example.viewmodel.NeoRadioUiState

/**
 * 100% Free-Tier NEO AI STUDIO (Firebase AI Logic — zero paid models, zero external API keys):
 * 1. Live Lyrics & Translation (real-time audio captioning + translation + audio file transcription)
 * 2. Song ID & Google Search (Shazam-style live audio ID + Google Search grounded music research)
 * 3. AI DJ & Voice Conversations (multi-turn Gemini DJ chat + voice mic input + TTS spoken replies)
 * 4. Music Lab (AI playable synth song + timestamped lyrics loaded onto Deck A)
 * 5. Score & Docs (structured JSON DJ mix scorer + PDF/TXT/LRC document analyzer)
 */
@Composable
fun AiStudioOverlay(
    state: NeoRadioUiState,
    onClose: () -> Unit,
    onSelectTab: (AiStudioTab) -> Unit,
    onToggleLiveListen: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onPickAudioToTranscribe: () -> Unit,
    onIdentifySong: () -> Unit,
    onRunGoogleSearch: (String) -> Unit,
    onSendDjChat: (String, Boolean) -> Unit,
    onStartVoiceDjInput: () -> Unit,
    onToggleVoiceReplies: () -> Unit,
    onGenerateSong: (String) -> Unit,
    onScoreLibrary: () -> Unit,
    onLoadScoredTrackToDeckB: (String) -> Unit,
    onPickDocumentToAnalyze: (String) -> Unit,
    onRequestSignIn: () -> Unit = {}
) {
    BackHandler(onBack = onClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeoColors.ObsidianBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(12.dp)
            .testTag("ai_studio_overlay"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeoColors.ElectricViolet)
                Column {
                    Text("NEO AI STUDIO (100% FREE TIER)", fontFamily = OrbitronFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                    Text("LIVE LYRICS • SONG ID • GOOGLE SEARCH • VOICE DJ • MUSIC LAB", fontFamily = JetBrainsMonoFont, fontSize = 8.sp, color = NeoColors.TextMuted)
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("close_ai_studio_button")) {
                Icon(Icons.Default.Close, contentDescription = "Close AI Studio", tint = NeoColors.TextPrimary)
            }
        }

        if (state.isGuestMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1F2A), RoundedCornerShape(8.dp))
                    .border(1.dp, NeoColors.LiveCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Guest Mode: All Gemini AI & local tools active • Optional Google Sign-In for cloud sync",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeoColors.LiveCyan,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onClose()
                        onRequestSignIn()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeoColors.LiveCyan,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ai_studio_sign_in_button")
                ) {
                    Text("SIGN IN", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                }
            }
        }

        // Studio Tab Row
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AiStudioTab.entries.forEach { tab ->
                val active = state.activeAiTab == tab
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) Color(0xFF3B0764) else Color(0xFF141822))
                        .border(1.dp, if (active) NeoColors.ElectricViolet else NeoColors.SteelBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label.uppercase(),
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (active) Color(0xFFE9D5FF) else NeoColors.TextSecondary
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state.activeAiTab) {
                AiStudioTab.LIVE_LYRICS -> LiveLyricsAndTranslateTab(
                    state = state,
                    onToggleLiveListen = onToggleLiveListen,
                    onSelectLanguage = onSelectLanguage,
                    onPickAudioToTranscribe = onPickAudioToTranscribe
                )
                AiStudioTab.SONG_ID -> SongIdAndGoogleSearchTab(
                    state = state,
                    onIdentifySong = onIdentifySong,
                    onRunGoogleSearch = onRunGoogleSearch
                )
                AiStudioTab.DJ_CHAT -> DjChatAndVoiceTab(
                    state = state,
                    onSend = onSendDjChat,
                    onStartVoiceInput = onStartVoiceDjInput,
                    onToggleVoiceReplies = onToggleVoiceReplies
                )
                AiStudioTab.SONG_LAB -> SongAndBeatLabTab(
                    state = state,
                    onGenerateSong = onGenerateSong
                )
                AiStudioTab.SMART_MIX -> SmartScoreAndDocsTab(
                    state = state,
                    onScoreLibrary = onScoreLibrary,
                    onLoadTrackToDeckB = onLoadScoredTrackToDeckB,
                    onPickDoc = onPickDocumentToAnalyze
                )
            }
        }
    }
}

@Composable
private fun LiveLyricsAndTranslateTab(
    state: NeoRadioUiState,
    onToggleLiveListen: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onPickAudioToTranscribe: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Free Gemini listens to 5-second audio windows and captions vocals/lyrics live onto both the main player and the Lock Screen — with simultaneous live translation.",
            fontSize = 12.sp,
            color = NeoColors.TextSecondary
        )

        Button(
            onClick = onToggleLiveListen,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isLiveTranscribing) NeoColors.CrimsonRed else NeoColors.EmeraldPlay,
                contentColor = if (state.isLiveTranscribing) Color.White else Color.Black
            ),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_live_listen_button")
        ) {
            Icon(if (state.isLiveTranscribing) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (state.isLiveTranscribing) "STOP LIVE AUDIO CAPTIONING" else "START LIVE AUDIO CAPTIONING",
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold
            )
        }

        Text("LIVE TRANSLATION TARGET LANGUAGE", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = NeoColors.LockGold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SUPPORTED_TRANSLATION_LANGUAGES.forEach { lang ->
                val sel = lang == state.targetTranslationLanguage
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) NeoColors.VfdBorder else Color(0xFF151923))
                        .border(1.dp, if (sel) NeoColors.LockGold else NeoColors.SteelBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectLanguage(lang) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lang, fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = if (sel) NeoColors.LockGold else Color.White)
                }
            }
        }

        Button(
            onClick = onPickAudioToTranscribe,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = NeoColors.LiveCyan),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Default.AudioFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("TRANSCRIBE AN AUDIO FILE (.MP3 / .WAV / .M4A)", fontFamily = JetBrainsMonoFont, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF040906), RoundedCornerShape(8.dp))
                .border(1.dp, NeoColors.VfdBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("LIVE TRANSCRIBED LYRICS LOG", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = NeoColors.VfdDim)
            if (state.liveTranscribedLyrics.isEmpty()) {
                Text("Start live captioning or transcribe an audio file to see lines appear here and on your Lock Screen.", fontSize = 12.sp, color = NeoColors.TextMuted)
            } else {
                state.liveTranscribedLyrics.takeLast(14).forEach { line ->
                    Text(line.text, color = NeoColors.VfdBright, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (!line.translatedText.isNullOrBlank()) {
                        Text("↳ ${line.translatedText}", color = NeoColors.LockGold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SongIdAndGoogleSearchTab(
    state: NeoRadioUiState,
    onIdentifySong: () -> Unit,
    onRunGoogleSearch: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SHAZAM-STYLE LIVE SONG ID (NO DOWNLOADS)", fontFamily = OrbitronFont, fontSize = 11.sp, color = HotMagenta)
        Button(
            onClick = onIdentifySong,
            enabled = state.toggles.songIdOn && !state.radioState.isIdentifyingSong,
            colors = ButtonDefaults.buttonColors(containerColor = HotMagenta, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_identify_song_button")
        ) {
            if (state.radioState.isIdentifyingSong) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("LISTENING & IDENTIFYING...", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Default.MusicNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("IDENTIFY CURRENT RADIO / AUDIO SONG", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold)
            }
        }

        state.radioState.identifiedSong?.let { song ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141822), RoundedCornerShape(8.dp))
                    .border(1.dp, NeoColors.VfdPhosphor, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${song.title} — ${song.artist}", color = NeoColors.VfdBright, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Confidence: ${song.confidence} • ${song.sourceLabel}", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = NeoColors.LiveCyan)
                Text(song.methodNote, fontSize = 11.sp, color = NeoColors.TextSecondary)
            }
        }

        Spacer(Modifier.height(6.dp))
        Text("GOOGLE SEARCH MUSIC & RADIO DATA", fontFamily = OrbitronFont, fontSize = 11.sp, color = NeoColors.LiveCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search artists, FM stations, BPM, album info...", fontSize = 12.sp, color = NeoColors.TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeoColors.LiveCyan,
                    unfocusedBorderColor = NeoColors.SteelBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.weight(1f).testTag("google_search_input")
            )
            Button(
                onClick = { onRunGoogleSearch(query) },
                colors = ButtonDefaults.buttonColors(containerColor = NeoColors.LiveCyan, contentColor = Color.Black),
                modifier = Modifier.height(52.dp).testTag("google_search_button")
            ) {
                Icon(Icons.Default.Search, contentDescription = "Google Search music data")
            }
        }

        when (val rs = state.musicSearchState) {
            is TextAiState.Idle -> {}
            is TextAiState.Loading -> CircularProgressIndicator(color = NeoColors.LiveCyan)
            is TextAiState.Streaming -> Text(rs.text, color = Color.White, fontSize = 12.sp)
            is TextAiState.Success -> Text(rs.text, color = Color.White, fontSize = 12.sp)
            is TextAiState.Error -> Text("Error: ${rs.message}", color = NeoColors.CrimsonRed, fontSize = 12.sp)
        }
    }
}

@Composable
private fun DjChatAndVoiceTab(
    state: NeoRadioUiState,
    onSend: (String, Boolean) -> Unit,
    onStartVoiceInput: () -> Unit,
    onToggleVoiceReplies: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Gemini AI DJ + Google Search + Voice Chat", fontSize = 12.sp, color = NeoColors.TextSecondary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Voice Reply", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = NeoColors.LiveCyan)
                Spacer(Modifier.width(6.dp))
                Switch(checked = state.isVoiceRepliesEnabled, onCheckedChange = { onToggleVoiceReplies() })
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.chatMessages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (msg.isUser) Color(0xFF0C2D48) else Color(0xFF141822))
                            .border(
                                1.dp,
                                if (msg.isUser) NeoColors.LiveCyan else NeoColors.SteelBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            text = if (msg.isUser) "YOU" else "NEO AI DJ",
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 9.sp,
                            color = if (msg.isUser) NeoColors.LiveCyan else NeoColors.VfdBright
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = msg.text.ifBlank { if (msg.isStreaming) "Thinking..." else "" },
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onStartVoiceInput,
                modifier = Modifier
                    .background(Color(0xFF3B0764), RoundedCornerShape(8.dp))
                    .border(1.dp, NeoColors.ElectricViolet, RoundedCornerShape(8.dp))
                    .testTag("voice_dj_mic_button")
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Voice DJ input", tint = Color.White)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask NEO AI about mixing, EQ, radio, lyrics...", fontSize = 12.sp, color = NeoColors.TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeoColors.LiveCyan,
                    unfocusedBorderColor = NeoColors.SteelBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.weight(1f).testTag("dj_chat_input")
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSend(inputText, state.isVoiceRepliesEnabled)
                        inputText = ""
                    }
                },
                enabled = !state.isChatBusy,
                modifier = Modifier
                    .background(NeoColors.EmeraldPlay, RoundedCornerShape(8.dp))
                    .testTag("dj_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send chat", tint = Color.Black)
            }
        }
    }
}

@Composable
private fun SongAndBeatLabTab(
    state: NeoRadioUiState,
    onGenerateSong: (String) -> Unit
) {
    var prompt by remember { mutableStateOf("Dark 130 BPM cyberpunk tornado rave track with heavy bass and glowing neon lyrics") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Describe any vibe, tempo, or genre. Free Gemini composes an original synth groove (bass, lead, drum pattern, BPM) + full timestamped lyrics and loads it LIVE onto Deck A!",
            fontSize = 12.sp,
            color = NeoColors.TextSecondary
        )
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Track Prompt", color = NeoColors.LiveCyan) },
            minLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeoColors.EmeraldPlay,
                unfocusedBorderColor = NeoColors.SteelBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().testTag("song_lab_prompt")
        )
        Button(
            onClick = { onGenerateSong(prompt) },
            enabled = !state.isGeneratingSong,
            colors = ButtonDefaults.buttonColors(containerColor = NeoColors.EmeraldPlay, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_song_button")
        ) {
            if (state.isGeneratingSong) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.Black, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("COMPOSING TRACK...", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Default.MusicNote, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("GENERATE & PLAY ON DECK A", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold)
            }
        }
        state.songGenStatus?.let {
            Text(it, fontFamily = JetBrainsMonoFont, fontSize = 12.sp, color = NeoColors.VfdBright)
        }
    }
}

@Composable
private fun SmartScoreAndDocsTab(
    state: NeoRadioUiState,
    onScoreLibrary: () -> Unit,
    onLoadTrackToDeckB: (String) -> Unit,
    onPickDoc: (String) -> Unit
) {
    var docQuestion by remember { mutableStateOf("Extract any tracklist, lyrics, BPM notes, and summarize key highlights.") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onScoreLibrary,
            enabled = !state.isScoringTracks,
            colors = ButtonDefaults.buttonColors(containerColor = NeoColors.LockGold, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("score_mix_button")
        ) {
            if (state.isScoringTracks) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("SCORING LIBRARY...", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold)
            } else {
                Text("SCORE & RANK NEXT MIX FOR DECK B", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold)
            }
        }

        state.scoreCards.forEach { card ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141822), RoundedCornerShape(8.dp))
                    .border(1.dp, NeoColors.SteelBorder, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(card.trackTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        "FIT ${card.mixFitScore}% • ENERGY ${card.energyScore}% • ${card.moodTag} • ${card.recommendedTransition}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 9.sp,
                        color = NeoColors.VfdBright
                    )
                    Text(card.reason, fontSize = 11.sp, color = NeoColors.TextSecondary)
                }
                Button(
                    onClick = { onLoadTrackToDeckB(card.trackId) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeoColors.CueAmber, contentColor = Color.Black),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("DECK B", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text("ANALYZE DOCS, SETLISTS & LYRIC FILES (PDF / TXT / LRC)", fontFamily = OrbitronFont, fontSize = 11.sp, color = NeoColors.LiveCyan)
        OutlinedTextField(
            value = docQuestion,
            onValueChange = { docQuestion = it },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeoColors.LiveCyan,
                unfocusedBorderColor = NeoColors.SteelBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onPickDoc(docQuestion) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = NeoColors.LiveCyan),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Default.Description, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("PICK FILE TO ANALYZE WITH GEMINI", fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }

        when (val ds = state.documentAnalysisState) {
            is TextAiState.Idle -> {}
            is TextAiState.Loading -> CircularProgressIndicator(color = NeoColors.LiveCyan)
            is TextAiState.Streaming -> Text(ds.text, color = Color.White, fontSize = 12.sp)
            is TextAiState.Success -> Text(ds.text, color = Color.White, fontSize = 12.sp)
            is TextAiState.Error -> Text("Error: ${ds.message}", color = NeoColors.CrimsonRed, fontSize = 12.sp)
        }
    }
}
