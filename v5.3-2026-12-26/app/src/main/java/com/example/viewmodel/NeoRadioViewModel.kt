package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.NeoRadioAiRepository
import com.example.audio.DualDeckAudioEngine
import com.example.data.AVS_PRESET_CATALOG
import com.example.data.AiStudioTab
import com.example.data.AudioRouteMode
import com.example.data.AudioVisualFrame
import com.example.data.BackupArchiveRecord
import com.example.data.ChatMessage
import com.example.data.ClassicVisualizerKind
import com.example.data.DeckState
import com.example.data.DefaultTrackCatalog
import com.example.data.EqPreset
import com.example.data.FeatureToggles
import com.example.data.IdentifiedSongResult
import com.example.data.LABELED_INTERNET_STREAMS
import com.example.data.LibraryTab
import com.example.data.LocalToggleStore
import com.example.data.LyricLine
import com.example.data.NeoFirestoreRepository
import com.example.data.NeoPlaylist
import com.example.data.NeoTrack
import com.example.data.RadioSource
import com.example.data.RadioState
import com.example.data.SongHistoryRecord
import com.example.data.TextAiState
import com.example.data.TrackScoreCard
import com.example.data.TrackSourceType
import com.example.data.UnifiedVisualizerSelection
import com.example.data.VERIFIED_MILKDROP_PRESET_COUNT
import com.example.data.VisualizerParams
import com.example.data.VisualizerSystem
import com.example.data.presetBands31
import com.example.data.translationLanguageCode
import com.example.radio.RadioHardwareInspector
import com.example.radio.RtlTcpFmClient
import com.example.ui.visualizer.isSoftwareWebGlEmulator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

data class NeoRadioUiState(
    val isGuestMode: Boolean = false,
    val userDisplayName: String = "NeoRadio User",
    val userEmail: String = "",
    val tracks: List<NeoTrack> = DefaultTrackCatalog.initialTracks(),
    val playlists: List<NeoPlaylist> = DefaultTrackCatalog.initialPlaylists(),
    val activeLibraryTab: LibraryTab = LibraryTab.ALL,
    val selectedPlaylistId: String? = null,
    val searchQuery: String = "",
    val deckA: DeckState = DeckState(deckIndex = 0),
    val deckB: DeckState = DeckState(deckIndex = 1),
    val masterVolume: Float = 0.85f,
    val isMuted: Boolean = false,
    val crossfader: Float = -1.0f,
    val toggles: FeatureToggles = FeatureToggles(),
    val eqPreset: EqPreset = EqPreset.CLUB,
    val eqBands31: List<Float> = presetBands31(EqPreset.CLUB),
    val visualizer: UnifiedVisualizerSelection = UnifiedVisualizerSelection(),
    val milkDropCurrentName: String = "Butterchurn MilkDrop (395 presets)",
    val milkDropTotalPresets: Int = VERIFIED_MILKDROP_PRESET_COUNT,
    val isPocketLockOpen: Boolean = false,
    val isAiStudioOpen: Boolean = false,
    val isInstructionsOpen: Boolean = false,
    val isRadioPanelOpen: Boolean = false,
    val activeAiTab: AiStudioTab = AiStudioTab.LIVE_LYRICS,
    val radioState: RadioState = RadioState(),
    val isMicListening: Boolean = false,
    val isLiveTranscribing: Boolean = false,
    val isTranscribingChunk: Boolean = false,
    val liveTranscribedLyrics: List<LyricLine> = emptyList(),
    val targetTranslationLanguage: String = "Off",
    val isTranslatingLyrics: Boolean = false,
    val lyricsStatusBanner: String? = null,
    val chatMessages: List<ChatMessage> = listOf(
        ChatMessage(
            id = "welcome_dj",
            isUser = false,
            text = "NEO AI DJ online (100% Free Gemini + Google Search). Ask me about songs, FM/SDR radio, 31-band EQ, harmonic mixing, or tap the mic for voice chat!"
        )
    ),
    val isChatBusy: Boolean = false,
    val isVoiceRepliesEnabled: Boolean = true,
    val musicSearchState: TextAiState = TextAiState.Idle,
    val scoreCards: List<TrackScoreCard> = emptyList(),
    val isScoringTracks: Boolean = false,
    val isGeneratingSong: Boolean = false,
    val songGenStatus: String? = null,
    val documentAnalysisState: TextAiState = TextAiState.Idle,
    val isCloudSyncing: Boolean = false,
    val cloudSyncBanner: String? = null,
    val archives: List<BackupArchiveRecord> = emptyList(),
    val songHistory: List<SongHistoryRecord> = emptyList(),
    val toastBanner: String? = null
)

class NeoRadioViewModel(
    private val app: Application,
    private val uid: String?,
    userName: String,
    userEmail: String
) : ViewModel() {

    private val localStore = LocalToggleStore(app)
    private val firestoreRepo: NeoFirestoreRepository? =
        uid?.takeIf { it.isNotBlank() }?.let { NeoFirestoreRepository(app, it) }
    private val audioEngine = DualDeckAudioEngine(app, viewModelScope)
    private val aiRepo = NeoRadioAiRepository()
    private val hardwareInspector = RadioHardwareInspector(app)
    private val rtlTcpClient = RtlTcpFmClient(
        scope = viewModelScope,
        onPcmFrame = { pcm -> audioEngine.pushRadioPcm(pcm) },
        onStatusChange = { connected, msg ->
            _uiState.update { st ->
                st.copy(
                    radioState = st.radioState.copy(
                        rtlTcpConnected = connected,
                        rtlTcpStatus = msg,
                        statusBanner = msg
                    )
                )
            }
            if (!connected) audioEngine.clearRadioPcm()
        }
    )

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var crossfadeJob: Job? = null
    private var lastAutoEqUpdateMs = 0L
    private var milkDropWebGlUnavailable = isSoftwareWebGlEmulator()

    private val _uiState = MutableStateFlow(loadInitialUiState(userName, userEmail))
    val uiState: StateFlow<NeoRadioUiState> = _uiState.asStateFlow()

    val visualFrame: StateFlow<AudioVisualFrame> = audioEngine.visualFrame

    init {
        val initialState = _uiState.value
        audioEngine.eqEnabled = initialState.toggles.eqEnabled
        audioEngine.updateEqBands(initialState.eqBands31)
        audioEngine.setOnTrackEnded { deckIdx -> handleTrackEnded(deckIdx) }

        // Pre-load Deck A and Deck B from persisted tracks (preserving guest favorites)
        val tracks = initialState.tracks
        if (tracks.size >= 2) {
            loadTrackToDeck(0, tracks[0], autoPlay = false)
            loadTrackToDeck(1, tracks[1], autoPlay = false)
        }

        // Defer audio engine, TTS Binder IPC, and hardware probing until after first interactive frame
        viewModelScope.launch {
            delay(350L)
            audioEngine.startEngine()
            refreshRadioHardware()
            runCatching {
                tts = TextToSpeech(app) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        tts?.language = Locale.US
                        ttsReady = true
                    }
                }
            }.onFailure { err ->
                Log.w(AI_LOG_TAG, "TTS initialization skipped", err)
            }
        }

        startCloudObservers()
        startDeckPositionPoller()
        startRandomVisualizerCycleLoop()
        startAutoTuneEqLoop()
    }

    private fun loadInitialUiState(userName: String, userEmail: String): NeoRadioUiState {
        val toggles = localStore.loadToggles()
        val eqPreset = localStore.loadEqPreset()
        val eqBands = localStore.loadEqBands31(eqPreset)
        val rawVizId = localStore.loadVisualizerPresetId()
        // Never cold-boot Chromium WebGL2 before the user interacts; start on fast native preset if MilkDrop was last active
        val safeColdStartVizId = if (rawVizId.startsWith("milkdrop:")) "classic:TORNADO_VORTEX" else rawVizId
        val radioSrc = localStore.loadRadioSource()
        val radioFreq = localStore.loadRadioFreqMhz()
        val rtlHost = localStore.loadRtlTcpHost()
        val rtlPort = localStore.loadRtlTcpPort()
        val route = localStore.loadAudioRoute()
        val lang = localStore.loadTranslationLanguage()

        val savedFavorites = localStore.loadFavoriteTrackIds()
        val initialTracks = DefaultTrackCatalog.initialTracks().map { tr ->
            if (savedFavorites != null) tr.copy(isFavorite = tr.id in savedFavorites) else tr
        }
        val initialPlaylists = localStore.loadPlaylists()?.takeIf { it.isNotEmpty() }
            ?: DefaultTrackCatalog.initialPlaylists()

        val isGuest = uid.isNullOrBlank()
        val guestBanner = if (isGuest && localStore.loadPendingCloudSync()) {
            "Saved locally (guest mode) — optional Google Sign-In for cloud sync"
        } else {
            null
        }

        return NeoRadioUiState(
            isGuestMode = isGuest,
            userDisplayName = if (isGuest) "Guest (Offline)" else userName.ifBlank { "NeoRadio DJ" },
            userEmail = userEmail,
            tracks = initialTracks,
            playlists = initialPlaylists,
            toggles = toggles,
            eqPreset = eqPreset,
            eqBands31 = eqBands,
            visualizer = resolveVisualizerById(safeColdStartVizId),
            targetTranslationLanguage = lang,
            radioState = RadioState(
                source = radioSrc,
                frequencyMhz = radioFreq,
                rtlTcpHost = rtlHost,
                rtlTcpPort = rtlPort,
                audioRoute = route
            ),
            isRadioPanelOpen = toggles.radioModeOn,
            cloudSyncBanner = guestBanner
        )
    }

    fun showNoticeBanner(message: String) {
        if (message.isNotBlank()) showToast(message)
    }

    private fun startCloudObservers() {
        val repo = firestoreRepo ?: return
        viewModelScope.launch {
            repo.observeArchives().collect { res ->
                res.onSuccess { list ->
                    _uiState.update { it.copy(archives = list) }
                }.onFailure { err ->
                    Log.w(AI_LOG_TAG, "Archive observer error", err)
                }
            }
        }
        viewModelScope.launch {
            repo.observeSongHistory().collect { res ->
                res.onSuccess { list ->
                    _uiState.update { it.copy(songHistory = list) }
                }.onFailure { err ->
                    Log.w(AI_LOG_TAG, "Song history observer error", err)
                }
            }
        }
        viewModelScope.launch {
            repo.observePlaylists().collect { res ->
                res.onSuccess { cloudPlaylists ->
                    if (cloudPlaylists.isNotEmpty()) {
                        // Preserve local guest playlists by merging instead of overwriting
                        _uiState.update { st ->
                            val merged = LinkedHashMap<String, NeoPlaylist>()
                            st.playlists.forEach { merged[it.id] = it }
                            cloudPlaylists.forEach { cloudPl ->
                                val localPl = merged[cloudPl.id]
                                merged[cloudPl.id] = if (localPl != null) {
                                    cloudPl.copy(trackIds = (localPl.trackIds + cloudPl.trackIds).distinct())
                                } else {
                                    cloudPl
                                }
                            }
                            val result = merged.values.toList()
                            localStore.savePlaylists(result)
                            st.copy(playlists = result)
                        }
                    }
                }.onFailure { err ->
                    Log.w(AI_LOG_TAG, "Playlist observer error", err)
                }
            }
        }
        viewModelScope.launch {
            var appliedRemoteOnce = false
            repo.observeSettings().collect { res ->
                res.onSuccess { dto ->
                    if (dto != null && !appliedRemoteOnce) {
                        appliedRemoteOnce = true
                        val remoteToggles = FeatureToggles(
                            visualizerOn = dto.visualizerOn,
                            randomCycleOn = dto.randomCycleOn,
                            lyricsOn = dto.lyricsOn,
                            beatResponseOn = dto.beatResponseOn,
                            responseLightsOn = dto.responseLightsOn,
                            eqEnabled = dto.eqEnabled,
                            autoTuneEqOn = dto.autoTuneEqOn,
                            radioModeOn = dto.radioModeOn,
                            songIdOn = dto.songIdOn,
                            lockScreenDisplayOn = dto.lockScreenDisplayOn,
                            shuffleOn = dto.shuffleOn,
                            repeatOn = dto.repeatOn
                        )
                        val remoteBands = if (dto.eqBands31.size == 31) dto.eqBands31.map { it.toFloat() } else _uiState.value.eqBands31
                        val remotePreset = runCatching { EqPreset.valueOf(dto.eqPreset) }.getOrDefault(EqPreset.CUSTOM)
                        val remoteRadioSource = runCatching { RadioSource.valueOf(dto.radioSource) }.getOrDefault(RadioSource.INTERNET_STREAM)
                        localStore.saveToggles(remoteToggles)
                        localStore.saveEqPreset(remotePreset)
                        localStore.saveEqBands31(remoteBands)
                        audioEngine.eqEnabled = remoteToggles.eqEnabled
                        audioEngine.updateEqBands(remoteBands)
                        _uiState.update { st ->
                            st.copy(
                                toggles = remoteToggles,
                                eqPreset = remotePreset,
                                eqBands31 = remoteBands,
                                visualizer = resolveVisualizerById(dto.visualizerPresetId),
                                targetTranslationLanguage = dto.translationLanguage,
                                radioState = st.radioState.copy(
                                    source = remoteRadioSource,
                                    frequencyMhz = dto.radioFreqMhz.coerceIn(87.5, 108.0),
                                    rtlTcpHost = dto.rtlTcpHost,
                                    rtlTcpPort = dto.rtlTcpPort.coerceIn(1, 65535)
                                ),
                                cloudSyncBanner = "Loaded cloud profile (archive ${dto.lastArchiveId.take(16)})"
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startDeckPositionPoller() {
        viewModelScope.launch {
            while (isActive) {
                delay(200)
                val aPlaying = audioEngine.deckAPlaying
                val bPlaying = audioEngine.deckBPlaying
                val aPos = audioEngine.deckAPositionSec
                val bPos = audioEngine.deckBPositionSec
                val cur = _uiState.value
                val changed = cur.deckA.isPlaying != aPlaying ||
                    cur.deckB.isPlaying != bPlaying ||
                    (aPlaying && kotlin.math.abs(cur.deckA.positionSec - aPos) >= 0.2) ||
                    (bPlaying && kotlin.math.abs(cur.deckB.positionSec - bPos) >= 0.2)
                if (changed) {
                    _uiState.update { st ->
                        st.copy(
                            deckA = st.deckA.copy(isPlaying = aPlaying, positionSec = aPos),
                            deckB = st.deckB.copy(isPlaying = bPlaying, positionSec = bPos)
                        )
                    }
                }
            }
        }
    }

    /**
     * Random Cycling Mode: automatically hard-jumps across ALL 3 systems (MilkDrop 395 / AVS 40 / Classic 16)
     * AND randomizes VisualizerParams every 14 seconds while `randomCycleOn && visualizerOn`.
     */
    private fun startRandomVisualizerCycleLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(14_000L)
                val st = _uiState.value
                if (st.toggles.visualizerOn && st.toggles.randomCycleOn) {
                    jumpToRandomVisualizer(showToast = false)
                }
            }
        }
    }

    /**
     * Auto-Tune / Auto-EQ Mode: continuously monitors pre-EQ 31-band spectral balance and
     * adjusts the 31-band EQ curve toward a punchy, balanced loudness contour. Manual slider
     * drags cleanly override and turn Auto-Tune OFF.
     */
    private fun startAutoTuneEqLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(900L)
                val st = _uiState.value
                if (!st.toggles.autoTuneEqOn || !st.toggles.eqEnabled) continue
                val frame = audioEngine.visualFrame.value
                val pre = frame.preEqBands31
                val avgEnergy = pre.average().toFloat()
                if (avgEnergy < 0.045f) continue // Only adapt when real audio signal is present

                val now = System.currentTimeMillis()
                if (now - lastAutoEqUpdateMs < 850L) continue
                lastAutoEqUpdateMs = now

                val current = st.eqBands31
                val updated = List(31) { idx ->
                    // Warm car-stereo target contour: gentle sub-bass lift, crisp presence, tamed harshness
                    val targetLevel = when {
                        idx <= 6 -> avgEnergy * 1.18f
                        idx in 7..18 -> avgEnergy * 1.0f
                        else -> avgEnergy * 1.08f
                    }
                    val error = (targetLevel - pre[idx]).coerceIn(-0.4f, 0.4f)
                    val desiredDb = (error * 16f).coerceIn(-8f, 9f)
                    // Smoothly glide toward desired curve
                    (current[idx] * 0.72f + desiredDb * 0.28f).coerceIn(-12f, 12f)
                }
                audioEngine.updateEqBands(updated)
                _uiState.update { it.copy(eqBands31 = updated, eqPreset = EqPreset.AUTO_TUNE) }
            }
        }
    }

    // ==================== 12 STRICTLY INDEPENDENT ON/OFF TOGGLES ====================

    private fun updateToggles(transform: (FeatureToggles) -> FeatureToggles) {
        _uiState.update { st ->
            val next = transform(st.toggles)
            localStore.saveToggles(next)
            st.copy(toggles = next)
        }
    }

    fun toggleVisualizer() {
        updateToggles { it.copy(visualizerOn = !it.visualizerOn) }
    }

    fun toggleRandomCycle() {
        updateToggles { it.copy(randomCycleOn = !it.randomCycleOn) }
    }

    fun toggleLyrics() {
        updateToggles { it.copy(lyricsOn = !it.lyricsOn) }
    }

    fun toggleBeatResponse() {
        updateToggles { it.copy(beatResponseOn = !it.beatResponseOn) }
    }

    fun toggleResponseLights() {
        updateToggles { it.copy(responseLightsOn = !it.responseLightsOn) }
    }

    fun toggleEqEnabled() {
        updateToggles { cur ->
            val next = !cur.eqEnabled
            audioEngine.eqEnabled = next
            cur.copy(eqEnabled = next)
        }
    }

    fun toggleAutoTuneEq() {
        updateToggles { cur ->
            val next = !cur.autoTuneEqOn
            cur.copy(autoTuneEqOn = next)
        }
        val isNowOn = _uiState.value.toggles.autoTuneEqOn
        if (isNowOn) {
            _uiState.update { it.copy(eqPreset = EqPreset.AUTO_TUNE) }
            showToast("Auto-Tune EQ active — balancing 31 bands live (drag any slider for manual override)")
        } else {
            showToast("Auto-Tune EQ paused — manual EQ curve active")
        }
    }

    fun toggleRadioMode() {
        val nextOn = !_uiState.value.toggles.radioModeOn
        updateToggles { it.copy(radioModeOn = nextOn) }
        _uiState.update { it.copy(isRadioPanelOpen = nextOn) }
        if (nextOn) {
            refreshRadioHardware()
            showToast("Radio Mode ON — choose FM Chip, rtl_tcp SDR, USB SDR, External In, or Streams")
        } else {
            rtlTcpClient.disconnect()
            audioEngine.clearRadioPcm()
            showToast("Radio Mode OFF")
        }
    }

    fun toggleSongId() {
        updateToggles { it.copy(songIdOn = !it.songIdOn) }
    }

    fun toggleLockScreenDisplay() {
        val nextOn = !_uiState.value.toggles.lockScreenDisplayOn
        updateToggles { it.copy(lockScreenDisplayOn = nextOn) }
        if (!nextOn) {
            _uiState.update { it.copy(isPocketLockOpen = false) }
        }
    }

    fun toggleShuffle() {
        updateToggles { it.copy(shuffleOn = !it.shuffleOn) }
    }

    fun toggleRepeat() {
        updateToggles { it.copy(repeatOn = !it.repeatOn) }
    }

    // ==================== UNIFIED 451-PRESET VISUALIZER ENGINE ====================

    /**
     * Hard-jumps randomly across ALL 3 visualization systems (MilkDrop 395, AVS 40, Classic 16),
     * picks a random preset inside that system, AND randomizes VisualizerParams every time.
     */
    fun jumpToRandomVisualizer(showToast: Boolean = true) {
        val rng = Random.Default
        // Balanced system jump across MilkDrop, AVS, AND Classic (skips MilkDrop if WebGL failed on this device)
        val systemRoll = rng.nextInt(100)
        val newParams = VisualizerParams.randomized(rng)
        val selection = when {
            !milkDropWebGlUnavailable && systemRoll < 44 -> {
                val milkIdx = rng.nextInt(VERIFIED_MILKDROP_PRESET_COUNT)
                UnifiedVisualizerSelection(
                    id = "milkdrop:$milkIdx",
                    system = VisualizerSystem.MILKDROP,
                    displayName = "MilkDrop #${milkIdx + 1}/$VERIFIED_MILKDROP_PRESET_COUNT",
                    milkDropIndex = milkIdx,
                    params = newParams
                )
            }
            systemRoll < 78 -> {
                val avs = AVS_PRESET_CATALOG[rng.nextInt(AVS_PRESET_CATALOG.size)]
                UnifiedVisualizerSelection(
                    id = avs.id,
                    system = VisualizerSystem.AVS,
                    displayName = avs.name,
                    avsIndex = avs.index,
                    params = newParams
                )
            }
            else -> {
                val classic = ClassicVisualizerKind.entries[rng.nextInt(ClassicVisualizerKind.entries.size)]
                UnifiedVisualizerSelection(
                    id = "classic:${classic.name}",
                    system = VisualizerSystem.CLASSIC,
                    displayName = classic.displayName,
                    classicKind = classic,
                    params = newParams
                )
            }
        }
        localStore.saveVisualizerPresetId(selection.id)
        _uiState.update { it.copy(visualizer = selection) }
        if (showToast) {
            showToast("RANDOM JUMP -> [${selection.system.label}] ${selection.displayName} (Hue ${newParams.hueOffsetDeg.toInt()}°, Sym ${newParams.symmetryCount})")
        }
    }

    /**
     * Called automatically if WebView/WebGL2 MilkDrop crashes or fails on this device/emulator.
     * Switches immediately to a native AVS or Classic preset so the visualizer is never stuck black.
     */
    fun fallbackFromMilkDropToNativePreset(forceSwitch: Boolean = false) {
        milkDropWebGlUnavailable = true
        if (!forceSwitch && _uiState.value.visualizer.system != VisualizerSystem.MILKDROP) return
        val rng = Random.Default
        val newParams = VisualizerParams.randomized(rng)
        val fallbackSelection = if (rng.nextBoolean()) {
            val avs = AVS_PRESET_CATALOG[rng.nextInt(AVS_PRESET_CATALOG.size)]
            UnifiedVisualizerSelection(
                id = avs.id,
                system = VisualizerSystem.AVS,
                displayName = avs.name,
                avsIndex = avs.index,
                params = newParams
            )
        } else {
            val classic = ClassicVisualizerKind.entries[rng.nextInt(ClassicVisualizerKind.entries.size)]
            UnifiedVisualizerSelection(
                id = "classic:${classic.name}",
                system = VisualizerSystem.CLASSIC,
                displayName = classic.displayName,
                classicKind = classic,
                params = newParams
            )
        }
        localStore.saveVisualizerPresetId(fallbackSelection.id)
        _uiState.update { it.copy(visualizer = fallbackSelection) }
        showToast("MilkDrop WebGL unavailable — switched to native [${fallbackSelection.system.label}] ${fallbackSelection.displayName}")
    }

    fun selectMilkDropPreset(index: Int) {
        val safeIdx = ((index % VERIFIED_MILKDROP_PRESET_COUNT) + VERIFIED_MILKDROP_PRESET_COUNT) % VERIFIED_MILKDROP_PRESET_COUNT
        val suffix = if (milkDropWebGlUnavailable) " (Native Fallback)" else ""
        val sel = UnifiedVisualizerSelection(
            id = "milkdrop:$safeIdx",
            system = VisualizerSystem.MILKDROP,
            displayName = "MilkDrop #${safeIdx + 1}/$VERIFIED_MILKDROP_PRESET_COUNT$suffix",
            milkDropIndex = safeIdx,
            params = VisualizerParams.randomized()
        )
        localStore.saveVisualizerPresetId(sel.id)
        _uiState.update { it.copy(visualizer = sel) }
        if (milkDropWebGlUnavailable) {
            showToast("MilkDrop #${safeIdx + 1} active (native fallback visualizer)")
        } else {
            showToast("Visualizer -> MilkDrop #${safeIdx + 1}")
        }
    }

    fun selectAvsPreset(index: Int) {
        val avs = AVS_PRESET_CATALOG[((index % AVS_PRESET_CATALOG.size) + AVS_PRESET_CATALOG.size) % AVS_PRESET_CATALOG.size]
        val sel = UnifiedVisualizerSelection(
            id = avs.id,
            system = VisualizerSystem.AVS,
            displayName = avs.name,
            avsIndex = avs.index,
            params = VisualizerParams.randomized()
        )
        localStore.saveVisualizerPresetId(sel.id)
        _uiState.update { it.copy(visualizer = sel) }
    }

    fun selectClassicVisualizer(kind: ClassicVisualizerKind) {
        val sel = UnifiedVisualizerSelection(
            id = "classic:${kind.name}",
            system = VisualizerSystem.CLASSIC,
            displayName = kind.displayName,
            classicKind = kind,
            params = VisualizerParams.randomized()
        )
        localStore.saveVisualizerPresetId(sel.id)
        _uiState.update { it.copy(visualizer = sel) }
    }

    fun onMilkDropStatusUpdate(presetName: String, totalPresets: Int) {
        _uiState.update { st ->
            val updatedViz = if (st.visualizer.system == VisualizerSystem.MILKDROP && presetName.isNotBlank()) {
                st.visualizer.copy(displayName = presetName)
            } else st.visualizer
            st.copy(
                visualizer = updatedViz,
                milkDropCurrentName = presetName.ifBlank { st.milkDropCurrentName },
                milkDropTotalPresets = if (totalPresets > 0) totalPresets else st.milkDropTotalPresets
            )
        }
    }

    private fun resolveVisualizerById(id: String): UnifiedVisualizerSelection {
        return when {
            id.startsWith("milkdrop:") -> {
                val idx = id.removePrefix("milkdrop:").toIntOrNull()?.coerceIn(0, VERIFIED_MILKDROP_PRESET_COUNT - 1) ?: 0
                UnifiedVisualizerSelection(
                    id = "milkdrop:$idx",
                    system = VisualizerSystem.MILKDROP,
                    displayName = "MilkDrop #${idx + 1}/$VERIFIED_MILKDROP_PRESET_COUNT",
                    milkDropIndex = idx
                )
            }
            id.startsWith("avs:") -> {
                val avs = AVS_PRESET_CATALOG.firstOrNull { it.id == id } ?: AVS_PRESET_CATALOG.first()
                UnifiedVisualizerSelection(
                    id = avs.id,
                    system = VisualizerSystem.AVS,
                    displayName = avs.name,
                    avsIndex = avs.index
                )
            }
            else -> {
                val name = id.removePrefix("classic:")
                val classic = runCatching { ClassicVisualizerKind.valueOf(name) }.getOrDefault(ClassicVisualizerKind.TORNADO_VORTEX)
                UnifiedVisualizerSelection(
                    id = "classic:${classic.name}",
                    system = VisualizerSystem.CLASSIC,
                    displayName = classic.displayName,
                    classicKind = classic
                )
            }
        }
    }

    // ==================== REAL RADIO RECEIVER + ANTENNA WORKAROUNDS + SONG ID ====================

    fun setRadioPanelOpen(open: Boolean) {
        _uiState.update { it.copy(isRadioPanelOpen = open) }
        if (open) refreshRadioHardware()
    }

    fun refreshRadioHardware() {
        viewModelScope.launch(Dispatchers.IO) {
            val hw = runCatching { hardwareInspector.inspectHardware() }.getOrNull() ?: return@launch
            _uiState.update { st ->
                st.copy(radioState = st.radioState.copy(hardware = hw))
            }
        }
    }

    fun selectRadioSource(source: RadioSource) {
        localStore.saveRadioSource(source)
        if (source != RadioSource.RTL_TCP && source != RadioSource.USB_RTL_SDR) {
            rtlTcpClient.disconnect()
        }
        if (source != RadioSource.EXTERNAL_INPUT && audioEngine.externalAudioMonitorActive) {
            audioEngine.stopMicCapture()
        }
        val statusMsg = when (source) {
            RadioSource.BUILTIN_FM -> _uiState.value.radioState.hardware.fmChipDetails
            RadioSource.EXTERNAL_INPUT -> "Tap 'Start External FM/Aux DSP Monitor' to feed external radio audio into EQ, Lights, Visuals, Song ID & Live Lyrics."
            RadioSource.RTL_TCP -> "Enter your PC/Raspberry Pi rtl_tcp IP & port, then tap Connect for real live FM IQ demodulation over Wi-Fi."
            RadioSource.USB_RTL_SDR -> "Plug in an RTL2832U USB-OTG SDR dongle, tap Scan USB, and connect via local Android RTL-SDR bridge on 127.0.0.1:1234."
            RadioSource.INTERNET_STREAM -> "Select a labeled Internet Radio Stream below (IP stream — not over-the-air FM)."
        }
        _uiState.update { st ->
            st.copy(
                radioState = st.radioState.copy(
                    source = source,
                    statusBanner = statusMsg,
                    externalInputActive = false
                )
            )
        }
        refreshRadioHardware()
    }

    fun setRadioFrequency(freqMhz: Double) {
        val clamped = (Math.round(freqMhz.coerceIn(87.5, 108.0) * 10.0) / 10.0)
        localStore.saveRadioFreqMhz(clamped)
        _uiState.update { st ->
            st.copy(radioState = st.radioState.copy(frequencyMhz = clamped))
        }
        if (_uiState.value.radioState.rtlTcpConnected) {
            rtlTcpClient.tuneFrequency(clamped)
        }
    }

    fun stepRadioFrequency(deltaMhz: Double) {
        setRadioFrequency(_uiState.value.radioState.frequencyMhz + deltaMhz)
    }

    fun updateRtlTcpConfig(host: String, portStr: String) {
        val port = portStr.toIntOrNull()?.coerceIn(1, 65535) ?: _uiState.value.radioState.rtlTcpPort
        localStore.saveRtlTcpHost(host)
        localStore.saveRtlTcpPort(port)
        _uiState.update { st ->
            st.copy(
                radioState = st.radioState.copy(
                    rtlTcpHost = host,
                    rtlTcpPort = port
                )
            )
        }
    }

    fun connectRtlTcp(overrideHost: String? = null, overridePort: Int? = null) {
        val rs = _uiState.value.radioState
        val host = overrideHost ?: rs.rtlTcpHost
        val port = overridePort ?: rs.rtlTcpPort
        // Pause synth decks so real live FM demodulated audio comes through cleanly
        audioEngine.setDeckPlaying(0, false)
        audioEngine.setDeckPlaying(1, false)
        rtlTcpClient.connect(host, port, rs.frequencyMhz)
    }

    fun disconnectRtlTcp() {
        rtlTcpClient.disconnect()
        audioEngine.clearRadioPcm()
    }

    fun scanAndRequestUsbRtlSdr() {
        refreshRadioHardware()
        val msg = hardwareInspector.requestUsbPermissionForRtlSdr()
        _uiState.update { st ->
            st.copy(radioState = st.radioState.copy(statusBanner = msg))
        }
        showToast(msg)
    }

    fun setAudioRouteMode(mode: AudioRouteMode) {
        localStore.saveAudioRoute(mode)
        val msg = hardwareInspector.applyAudioRoute(mode)
        _uiState.update { st ->
            st.copy(radioState = st.radioState.copy(audioRoute = mode, statusBanner = msg))
        }
        showToast(msg)
    }

    fun toggleExternalRadioInput(): Boolean {
        val currentlyActive = _uiState.value.radioState.externalInputActive
        if (currentlyActive) {
            audioEngine.stopMicCapture()
            audioEngine.clearRadioPcm()
            _uiState.update { st ->
                st.copy(
                    isMicListening = false,
                    radioState = st.radioState.copy(
                        externalInputActive = false,
                        statusBanner = "External FM/Aux monitor stopped."
                    )
                )
            }
            return true
        }
        audioEngine.setDeckPlaying(0, false)
        audioEngine.setDeckPlaying(1, false)
        val started = audioEngine.startMicCapture(
            enableTranscriptionWindows = _uiState.value.toggles.lyricsOn,
            routeToAudioEngine = true
        ) { wavBytes -> handleLiveAudioChunk(wavBytes) }

        if (started) {
            _uiState.update { st ->
                st.copy(
                    isMicListening = true,
                    isLiveTranscribing = st.toggles.lyricsOn,
                    radioState = st.radioState.copy(
                        externalInputActive = true,
                        statusBanner = "LIVE External FM/Aux/BT input feeding 31-band EQ, Lights, Visuals, Song ID & Lyrics!"
                    )
                )
            }
        }
        return started
    }

    fun playLabeledInternetStream(streamId: String) {
        val stream = LABELED_INTERNET_STREAMS.firstOrNull { it.id == streamId } ?: return
        rtlTcpClient.disconnect()
        val radioTrack = NeoTrack(
            id = stream.id,
            title = stream.name,
            artist = "${stream.genre} • ${stream.bitrateLabel}",
            genre = "Internet Stream",
            bpm = 120,
            musicalKey = "LIVE",
            durationSec = 3600.0,
            sourceType = TrackSourceType.RADIO_STREAM,
            uriString = stream.streamUrl
        )
        loadTrackToDeck(0, radioTrack, autoPlay = true)
        setCrossfader(-1.0f)
        _uiState.update { st ->
            st.copy(
                radioState = st.radioState.copy(
                    source = RadioSource.INTERNET_STREAM,
                    activeStreamId = stream.id,
                    statusBanner = "Streaming: ${stream.name}"
                )
            )
        }
        showToast("Tuned IP Stream: ${stream.name}")
    }

    /**
     * Shazam-style Song Identification on active Radio/Audio source (no downloading).
     * Captures a live 6-second WAV clip from the audio ring buffer, identifies via free Gemini,
     * puts Song/Artist & live lyrics up on main screen + Lock Screen, and saves to Firestore history.
     */
    fun identifyCurrentSong() {
        val st = _uiState.value
        if (!st.toggles.songIdOn) {
            val offMsg = "Song ID switch is OFF — turn SONG ID ON above to enable."
            _uiState.update { it.copy(radioState = it.radioState.copy(songIdMessage = offMsg)) }
            showToast(offMsg)
            return
        }
        if (st.radioState.isIdentifyingSong) return

        val wav = audioEngine.captureLatestWavClip(seconds = 6)
        if (wav == null) {
            val activeStreamOrLocal = (st.deckA.isPlaying && st.deckA.track?.sourceType != TrackSourceType.SYNTH_GROOVE) ||
                (st.deckB.isPlaying && st.deckB.track?.sourceType != TrackSourceType.SYNTH_GROOVE)
            val waitMsg = if (activeStreamOrLocal) {
                "External/IP stream audio plays via MediaPlayer — tap LIVE LISTEN & CAPTION (Mic) for 2s so Song ID can listen, then tap ID SONG."
            } else {
                "Need ~2s of live audio first — press PLAY on a deck or tap LIVE LISTEN & CAPTION, then tap ID SONG."
            }
            _uiState.update { it.copy(radioState = it.radioState.copy(songIdMessage = waitMsg)) }
            showToast(waitMsg)
            return
        }

        val sourceLabel = when (st.radioState.source) {
            RadioSource.BUILTIN_FM -> "Built-In FM ${"%.1f".format(st.radioState.frequencyMhz)} MHz"
            RadioSource.RTL_TCP -> "rtl_tcp FM ${"%.1f".format(st.radioState.frequencyMhz)} MHz"
            RadioSource.USB_RTL_SDR -> "USB RTL-SDR ${"%.1f".format(st.radioState.frequencyMhz)} MHz"
            RadioSource.EXTERNAL_INPUT -> "External FM/Aux Input"
            RadioSource.INTERNET_STREAM -> LABELED_INTERNET_STREAMS
                .firstOrNull { it.id == st.radioState.activeStreamId }?.name ?: "Internet Stream"
        }

        val listenMsg = "Listening to live 6s audio clip to identify song (no download)..."
        _uiState.update {
            it.copy(
                radioState = it.radioState.copy(
                    isIdentifyingSong = true,
                    songIdMessage = listenMsg,
                    statusBanner = listenMsg
                )
            )
        }

        viewModelScope.launch {
            try {
                val result: IdentifiedSongResult = aiRepo.identifySongFromAudio(
                    wavBytes = wav,
                    sourceLabel = sourceLabel,
                    frequencyMhz = st.radioState.frequencyMhz,
                    targetLanguage = st.targetTranslationLanguage
                )
                val doneMsg = if (result.identified) {
                    "ID: ${result.title} — ${result.artist} (${result.confidence})"
                } else {
                    "Captioning live audio (${result.title})"
                }
                _uiState.update { cur ->
                    val mergedLyrics = if (result.lyrics.isNotEmpty()) {
                        (cur.liveTranscribedLyrics + result.lyrics).takeLast(24)
                    } else cur.liveTranscribedLyrics
                    cur.copy(
                        liveTranscribedLyrics = mergedLyrics,
                        radioState = cur.radioState.copy(
                            isIdentifyingSong = false,
                            identifiedSong = result,
                            songIdMessage = doneMsg,
                            statusBanner = doneMsg
                        )
                    )
                }
                showToast(doneMsg)
                // Log identification to Firestore Song History when signed in, or keep locally in guest mode
                val repo = firestoreRepo
                if (repo != null) {
                    repo.recordIdentifiedSong(result)
                } else {
                    val localRecord = SongHistoryRecord(
                        id = "local_${System.currentTimeMillis()}",
                        title = result.title.ifBlank { "Unknown Track" },
                        artist = result.artist.ifBlank { "Unknown Artist" },
                        sourceLabel = result.sourceLabel.ifBlank { "Radio" },
                        frequencyMhz = result.frequencyMhz,
                        confidence = result.confidence.ifBlank { "Medium" },
                        createdAtMs = System.currentTimeMillis()
                    )
                    _uiState.update { cur ->
                        cur.copy(songHistory = (listOf(localRecord) + cur.songHistory).take(40))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Song ID failed", e)
                val errMsg = "Song ID failed: ${e.message ?: "Check network & try again"}"
                _uiState.update { cur ->
                    cur.copy(
                        radioState = cur.radioState.copy(
                            isIdentifyingSong = false,
                            songIdMessage = errMsg,
                            statusBanner = errMsg
                        )
                    )
                }
                showToast(errMsg)
            }
        }
    }

    // ==================== BACKUP / ARCHIVE-FIRST CLOUD SYNC ====================

    fun syncToCloudWithArchiveFirst(reason: String = "Manual NeoRadio backup & sync") {
        val st = _uiState.value
        val repo = firestoreRepo
        if (repo == null) {
            localStore.saveToggles(st.toggles)
            localStore.saveEqPreset(st.eqPreset)
            localStore.saveEqBands31(st.eqBands31)
            localStore.saveVisualizerPresetId(st.visualizer.id)
            localStore.saveRadioSource(st.radioState.source)
            localStore.saveRadioFreqMhz(st.radioState.frequencyMhz)
            localStore.saveRtlTcpHost(st.radioState.rtlTcpHost)
            localStore.saveRtlTcpPort(st.radioState.rtlTcpPort)
            localStore.saveAudioRoute(st.radioState.audioRoute)
            localStore.saveTranslationLanguage(st.targetTranslationLanguage)
            localStore.savePendingCloudSync(true)
            val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            _uiState.update {
                it.copy(
                    isCloudSyncing = false,
                    cloudSyncBanner = "Saved locally at $stamp (guest mode) — optional Google Sign-In for cloud sync"
                )
            }
            showToast("SYNC: Saved locally at $stamp (guest mode)")
            return
        }
        if (st.isCloudSyncing) return
        _uiState.update { it.copy(isCloudSyncing = true, cloudSyncBanner = "Creating immutable backup archive first...") }
        viewModelScope.launch {
            val res = repo.syncWithBackupArchive(
                reason = reason,
                toggles = st.toggles,
                eqPreset = st.eqPreset,
                eqBands31 = st.eqBands31,
                visualizerPresetId = st.visualizer.id,
                radioSource = st.radioState.source,
                radioFreqMhz = st.radioState.frequencyMhz,
                rtlTcpHost = st.radioState.rtlTcpHost,
                rtlTcpPort = st.radioState.rtlTcpPort,
                translationLanguage = st.targetTranslationLanguage,
                playlists = st.playlists
            )
            res.onSuccess { archiveId ->
                localStore.savePendingCloudSync(false)
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncBanner = "Archived ($archiveId) & synced to Firestore!"
                    )
                }
                showToast("Backup Archive created first, then synced to Cloud!")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCloudSyncing = false,
                        cloudSyncBanner = err.message ?: "Cloud sync failed"
                    )
                }
                showToast(err.message ?: "Cloud sync failed")
            }
        }
    }

    // ==================== DECK & MIXER CONTROLS ====================

    fun loadTrackToDeck(deckIndex: Int, track: NeoTrack, autoPlay: Boolean = true, clearPlaylistSelection: Boolean = false) {
        val peaks = DefaultTrackCatalog.generateWaveformPeaks(track.waveformSeed)
        audioEngine.loadTrackToDeck(deckIndex, track, autoPlay)
        _uiState.update { st ->
            val newDeck = DeckState(
                deckIndex = deckIndex,
                track = track,
                isPlaying = autoPlay,
                positionSec = 0.0,
                durationSec = track.durationSec,
                cueOffsetSec = 0.0,
                syncedBpm = null,
                peaks = peaks
            )
            val updatedPlaylistId = if (clearPlaylistSelection) null else st.selectedPlaylistId
            if (deckIndex == 0) st.copy(deckA = newDeck, selectedPlaylistId = updatedPlaylistId)
            else st.copy(deckB = newDeck, selectedPlaylistId = updatedPlaylistId)
        }
        val lang = _uiState.value.targetTranslationLanguage
        if (lang != "Off" && track.lyrics.isNotEmpty() && track.lyrics.none { it.translatedText != null }) {
            translateTrackLyrics(track.id, lang)
        }
    }

    /**
     * Real DJ BPM/Phase SYNC: matches Deck B's playback tempo and beat phase to Deck A.
     */
    fun syncDeckBToDeckA() {
        val st = _uiState.value
        val trackA = st.deckA.track
        val trackB = st.deckB.track
        if (trackB == null) {
            showToast("SYNC unavailable: load a track onto Deck B first.")
            return
        }
        if (trackA == null) {
            showToast("SYNC unavailable: load a track onto Deck A first.")
            return
        }
        if (trackB.sourceType != TrackSourceType.SYNTH_GROOVE) {
            showToast("SYNC unavailable for external stream/file on Deck B (${trackB.title}) — synth tracks support live BPM lock.")
            return
        }
        val targetBpm = trackA.bpm.coerceIn(60, 200)
        val alignedPos = audioEngine.syncDeckBTempoAndPhase(targetBpm)
        _uiState.update { cur ->
            cur.copy(
                deckB = cur.deckB.copy(
                    syncedBpm = targetBpm,
                    positionSec = alignedPos
                )
            )
        }
        showToast("DECK B SYNCED -> $targetBpm BPM (tempo & beat phase locked to Deck A)")
    }

    fun togglePlayDeck(deckIndex: Int) {
        val stNow = _uiState.value
        val deck = if (deckIndex == 0) stNow.deckA else stNow.deckB
        if (deck.track == null) {
            val first = stNow.tracks.firstOrNull() ?: return
            loadTrackToDeck(deckIndex, first, autoPlay = true)
            return
        }
        val next = !deck.isPlaying
        audioEngine.startEngine()
        audioEngine.ensureDeckTrackLoaded(deckIndex, deck.track)
        audioEngine.setDeckPlaying(deckIndex, next)

        // Ensure the newly started deck is audible through the crossfader
        var updatedCrossfader = stNow.crossfader
        if (next) {
            if (deckIndex == 1 && stNow.crossfader <= -0.8f) {
                updatedCrossfader = if (stNow.deckA.isPlaying) 0f else 1f
                audioEngine.crossfader = updatedCrossfader
            } else if (deckIndex == 0 && stNow.crossfader >= 0.8f && !stNow.deckB.isPlaying) {
                updatedCrossfader = -1f
                audioEngine.crossfader = updatedCrossfader
            }
        }

        _uiState.update { st ->
            if (deckIndex == 0) {
                st.copy(deckA = st.deckA.copy(isPlaying = next), crossfader = updatedCrossfader)
            } else {
                st.copy(deckB = st.deckB.copy(isPlaying = next), crossfader = updatedCrossfader)
            }
        }
        val deckLabel = if (deckIndex == 0) "DECK A" else "DECK B"
        showToast("$deckLabel ${if (next) "PLAYING" else "PAUSED"}: ${deck.track.title}")
    }

    fun seekDeck(deckIndex: Int, fraction: Float) {
        val deck = if (deckIndex == 0) _uiState.value.deckA else _uiState.value.deckB
        val target = (fraction.coerceIn(0f, 1f) * deck.durationSec)
        audioEngine.seekDeck(deckIndex, target)
        _uiState.update { st ->
            if (deckIndex == 0) st.copy(deckA = st.deckA.copy(positionSec = target))
            else st.copy(deckB = st.deckB.copy(positionSec = target))
        }
    }

    fun setCuePoint(deckIndex: Int) {
        val deck = if (deckIndex == 0) _uiState.value.deckA else _uiState.value.deckB
        _uiState.update { st ->
            if (deckIndex == 0) st.copy(deckA = st.deckA.copy(cueOffsetSec = deck.positionSec))
            else st.copy(deckB = st.deckB.copy(cueOffsetSec = deck.positionSec))
        }
        showToast("Deck ${if (deckIndex == 0) "A" else "B"} CUE set at ${formatTime(deck.positionSec)}")
    }

    fun jumpToCue(deckIndex: Int) {
        val deck = if (deckIndex == 0) _uiState.value.deckA else _uiState.value.deckB
        audioEngine.seekDeck(deckIndex, deck.cueOffsetSec)
    }

    private fun activePlaybackQueue(st: NeoRadioUiState): List<NeoTrack> {
        val plId = st.selectedPlaylistId
        if (plId != null) {
            val pl = st.playlists.firstOrNull { it.id == plId }
            if (pl != null) {
                val resolved = pl.trackIds.mapNotNull { id -> st.tracks.firstOrNull { it.id == id } }
                if (resolved.isNotEmpty()) return resolved
            }
        }
        return st.tracks
    }

    fun playNextOnActiveDeck() {
        val st = _uiState.value
        val activeDeckIdx = if (st.crossfader <= 0f) 0 else 1
        val currentTrack = if (activeDeckIdx == 0) st.deckA.track else st.deckB.track
        val list = activePlaybackQueue(st)
        if (list.isEmpty()) return
        val nextTrack = if (st.toggles.shuffleOn && list.size > 1) {
            list.filter { it.id != currentTrack?.id }.random()
        } else {
            val curIdx = list.indexOfFirst { it.id == currentTrack?.id }
            list[(curIdx + 1) % list.size]
        }
        audioEngine.startEngine()
        loadTrackToDeck(activeDeckIdx, nextTrack, autoPlay = true)
        val plName = st.selectedPlaylistId?.let { id -> st.playlists.firstOrNull { it.id == id }?.name }
        showToast(if (plName != null) "NEXT [$plName]: ${nextTrack.title}" else "NEXT: ${nextTrack.title}")
    }

    fun playPreviousOnActiveDeck() {
        val st = _uiState.value
        val activeDeckIdx = if (st.crossfader <= 0f) 0 else 1
        val currentTrack = if (activeDeckIdx == 0) st.deckA.track else st.deckB.track
        val list = activePlaybackQueue(st)
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == currentTrack?.id }.coerceAtLeast(0)
        val prevTrack = list[(curIdx - 1 + list.size) % list.size]
        audioEngine.startEngine()
        loadTrackToDeck(activeDeckIdx, prevTrack, autoPlay = true)
        val plName = st.selectedPlaylistId?.let { id -> st.playlists.firstOrNull { it.id == id }?.name }
        showToast(if (plName != null) "PREV [$plName]: ${prevTrack.title}" else "PREV: ${prevTrack.title}")
    }

    private fun handleTrackEnded(deckIndex: Int) {
        val st = _uiState.value
        if (st.toggles.repeatOn) {
            audioEngine.seekDeck(deckIndex, 0.0)
            audioEngine.setDeckPlaying(deckIndex, true)
        } else {
            val list = activePlaybackQueue(st)
            if (list.isNotEmpty()) {
                val cur = if (deckIndex == 0) st.deckA.track else st.deckB.track
                val next = if (st.toggles.shuffleOn && list.size > 1) {
                    list.filter { it.id != cur?.id }.random()
                } else {
                    val idx = list.indexOfFirst { it.id == cur?.id }
                    list[(idx + 1) % list.size]
                }
                loadTrackToDeck(deckIndex, next, autoPlay = true)
            }
        }
    }

    fun setMasterVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        audioEngine.masterVolume = clamped
        _uiState.update { it.copy(masterVolume = clamped, isMuted = if (clamped > 0f) false else it.isMuted) }
        if (clamped > 0f) audioEngine.isMuted = false
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audioEngine.isMuted = next
        _uiState.update { it.copy(isMuted = next) }
    }

    fun setCrossfader(value: Float) {
        val clamped = value.coerceIn(-1f, 1f)
        audioEngine.crossfader = clamped
        _uiState.update { it.copy(crossfader = clamped) }
    }

    fun triggerHardDrop() {
        val toB = _uiState.value.crossfader <= 0f
        val targetDeck = if (toB) 1 else 0
        audioEngine.setDeckPlaying(targetDeck, true)
        audioEngine.triggerHardDrop()
        setCrossfader(if (toB) 1f else -1f)
        showToast("HARD DROP -> DECK ${if (toB) "B" else "A"}")
    }

    fun triggerVinylKickback() {
        val toB = _uiState.value.crossfader <= 0f
        audioEngine.triggerVinylKickback()
        crossfadeJob?.cancel()
        crossfadeJob = viewModelScope.launch {
            delay(420)
            audioEngine.setDeckPlaying(if (toB) 1 else 0, true)
            setCrossfader(if (toB) 1f else -1f)
            showToast("VINYL KICKBACK -> DECK ${if (toB) "B" else "A"}")
        }
    }

    fun triggerBeatBlend() {
        val start = _uiState.value.crossfader
        val end = if (start <= 0f) 1f else -1f
        val targetDeck = if (end > 0f) 1 else 0
        audioEngine.setDeckPlaying(targetDeck, true)
        crossfadeJob?.cancel()
        crossfadeJob = viewModelScope.launch {
            val steps = 32
            for (i in 1..steps) {
                val frac = i / steps.toFloat()
                setCrossfader(start + (end - start) * frac)
                delay(75)
            }
            showToast("BEAT BLEND COMPLETE -> DECK ${if (end > 0f) "B" else "A"}")
        }
    }

    // ==================== 31-BAND GRAPHIC EQ ====================

    fun selectEqPreset(preset: EqPreset) {
        if (preset == EqPreset.AUTO_TUNE) {
            if (!_uiState.value.toggles.autoTuneEqOn) toggleAutoTuneEq()
            return
        }
        // Selecting a manual preset turns off Auto-Tune so user has full manual control
        if (_uiState.value.toggles.autoTuneEqOn) {
            updateToggles { it.copy(autoTuneEqOn = false) }
        }
        val bands = presetBands31(preset)
        localStore.saveEqPreset(preset)
        localStore.saveEqBands31(bands)
        audioEngine.updateEqBands(bands)
        _uiState.update { it.copy(eqPreset = preset, eqBands31 = bands) }
    }

    fun setEqBand(index: Int, dbValue: Float) {
        if (index !in 0..30) return
        // Manual override disables Auto-Tune automatically
        if (_uiState.value.toggles.autoTuneEqOn) {
            updateToggles { it.copy(autoTuneEqOn = false) }
        }
        val updated = _uiState.value.eqBands31.toMutableList()
        updated[index] = dbValue.coerceIn(-12f, 12f)
        localStore.saveEqPreset(EqPreset.CUSTOM)
        localStore.saveEqBands31(updated)
        audioEngine.updateEqBands(updated)
        _uiState.update { it.copy(eqPreset = EqPreset.CUSTOM, eqBands31 = updated) }
    }

    // ==================== LIBRARY & OVERLAYS ====================

    fun setLibraryTab(tab: LibraryTab) { _uiState.update { it.copy(activeLibraryTab = tab) } }
    fun setSearchQuery(q: String) { _uiState.update { it.copy(searchQuery = q) } }
    fun selectPlaylist(playlistId: String?) { _uiState.update { it.copy(selectedPlaylistId = playlistId) } }

    fun playPlaylist(playlistId: String) {
        val st = _uiState.value
        val pl = st.playlists.firstOrNull { it.id == playlistId } ?: return
        val playlistTracks = pl.trackIds.mapNotNull { id -> st.tracks.firstOrNull { it.id == id } }
        if (playlistTracks.isEmpty()) {
            showToast("Playlist \"${pl.name}\" has no tracks yet — add a track first.")
            return
        }
        val curAId = st.deckA.track?.id
        val curIdx = playlistTracks.indexOfFirst { it.id == curAId }
        val chosen = if (st.selectedPlaylistId == pl.id && curIdx >= 0 && st.deckA.isPlaying) {
            playlistTracks[(curIdx + 1) % playlistTracks.size]
        } else {
            playlistTracks.first()
        }
        audioEngine.startEngine()
        loadTrackToDeck(0, chosen, autoPlay = true)
        setCrossfader(-1.0f)
        _uiState.update { it.copy(selectedPlaylistId = pl.id) }
        showToast("PLAYLIST \"${pl.name}\" -> Deck A: ${chosen.title}")
    }

    fun toggleFavorite(trackId: String) {
        _uiState.update { st ->
            val updatedTracks = st.tracks.map { if (it.id == trackId) it.copy(isFavorite = !it.isFavorite) else it }
            localStore.saveFavoriteTrackIds(updatedTracks.filter { it.isFavorite }.map { it.id }.toSet())
            st.copy(tracks = updatedTracks)
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val newPl = NeoPlaylist(id = "pl_${UUID.randomUUID().toString().take(8)}", name = clean)
        _uiState.update { st ->
            val updated = st.playlists + newPl
            localStore.savePlaylists(updated)
            st.copy(playlists = updated, selectedPlaylistId = newPl.id)
        }
        showToast("Created playlist \"$clean\" (saved locally)")
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        _uiState.update { st ->
            val updated = st.playlists.map { pl ->
                if (pl.id == playlistId && trackId !in pl.trackIds) pl.copy(trackIds = pl.trackIds + trackId) else pl
            }
            localStore.savePlaylists(updated)
            st.copy(playlists = updated)
        }
        val plName = _uiState.value.playlists.firstOrNull { it.id == playlistId }?.name
        val trTitle = _uiState.value.tracks.firstOrNull { it.id == trackId }?.title
        if (plName != null && trTitle != null) {
            showToast("Added \"$trTitle\" to \"$plName\"")
        }
    }

    fun importLocalAudioUri(uri: Uri) {
        val name = queryDisplayName(uri) ?: "Imported Audio Track"
        val cleanTitle = name.substringBeforeLast(".")
        val newTrack = NeoTrack(
            id = "loc_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            artist = "Local Device Library",
            genre = "Imported Audio",
            bpm = 120,
            musicalKey = "Auto",
            durationSec = 240.0,
            sourceType = TrackSourceType.LOCAL_URI,
            uriString = uri.toString(),
            isFavorite = true
        )
        _uiState.update { it.copy(tracks = listOf(newTrack) + it.tracks) }
        loadTrackToDeck(0, newTrack, autoPlay = true)
        showToast("Imported \"$cleanTitle\" to Deck A")
    }

    fun setPocketLockOpen(open: Boolean) {
        if (open && !_uiState.value.toggles.lockScreenDisplayOn) {
            updateToggles { it.copy(lockScreenDisplayOn = true) }
        }
        _uiState.update { it.copy(isPocketLockOpen = open) }
    }

    fun setAiStudioOpen(open: Boolean, initialTab: AiStudioTab? = null) {
        _uiState.update { st ->
            st.copy(isAiStudioOpen = open, activeAiTab = initialTab ?: st.activeAiTab)
        }
    }

    fun setInstructionsOpen(open: Boolean) {
        _uiState.update { it.copy(isInstructionsOpen = open) }
    }

    fun setActiveAiTab(tab: AiStudioTab) {
        _uiState.update { it.copy(activeAiTab = tab) }
    }

    // ==================== LIVE AUDIO LYRIC TRANSCRIPTION + TRANSLATION ====================

    fun startMicAndLiveTranscription(enableTranscription: Boolean): Boolean {
        val started = audioEngine.startMicCapture(
            enableTranscriptionWindows = enableTranscription,
            routeToAudioEngine = false
        ) { wavBytes -> handleLiveAudioChunk(wavBytes) }
        if (started) {
            val activeMsg = if (enableTranscription) {
                "Live Audio Captioning ACTIVE — listening to audio (5s Gemini windows)..."
            } else {
                "Mic Visualizer ACTIVE"
            }
            _uiState.update {
                it.copy(
                    isMicListening = true,
                    isLiveTranscribing = enableTranscription,
                    lyricsStatusBanner = activeMsg
                )
            }
            showToast(activeMsg)
        } else {
            val errMsg = "Microphone unavailable — grant Mic permission and retry."
            _uiState.update { it.copy(lyricsStatusBanner = errMsg) }
            showToast(errMsg)
        }
        return started
    }

    fun onMicPermissionDenied() {
        val msg = "Microphone permission denied — grant Mic access in Android settings or tap LIVE LISTEN again to retry."
        _uiState.update { it.copy(lyricsStatusBanner = msg) }
        showToast(msg)
    }

    fun stopMicAndLiveTranscription() {
        audioEngine.stopMicCapture()
        _uiState.update {
            it.copy(
                isMicListening = false,
                isLiveTranscribing = false,
                isTranscribingChunk = false,
                lyricsStatusBanner = "Live captioning stopped.",
                radioState = it.radioState.copy(externalInputActive = false)
            )
        }
        showToast("Live captioning stopped")
    }

    private fun handleLiveAudioChunk(wavBytes: ByteArray) {
        if (!_uiState.value.isLiveTranscribing || !_uiState.value.toggles.lyricsOn) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTranscribingChunk = true) }
            try {
                val lang = _uiState.value.targetTranslationLanguage
                val result = aiRepo.transcribeLiveAudioChunk(wavBytes, lang)
                if (result != null) {
                    val newLine = LyricLine(
                        timeSec = null,
                        text = result.originalText,
                        translatedText = result.translatedText,
                        isLiveTranscribed = true
                    )
                    _uiState.update { st ->
                        st.copy(
                            liveTranscribedLyrics = (st.liveTranscribedLyrics + newLine).takeLast(24),
                            isTranscribingChunk = false,
                            lyricsStatusBanner = "Live caption updated (${st.liveTranscribedLyrics.size + 1} lines)"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isTranscribingChunk = false,
                            lyricsStatusBanner = "Listening... waiting for audible vocals/speech"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Live audio chunk transcription error", e)
                val errMsg = "Live caption error: ${e.message ?: "Check network & retry"}"
                _uiState.update { it.copy(isTranscribingChunk = false, lyricsStatusBanner = errMsg) }
            }
        }
    }

    fun clearLiveTranscripts() { _uiState.update { it.copy(liveTranscribedLyrics = emptyList()) } }

    fun transcribeAudioFileFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTranscribingChunk = true,
                    lyricsStatusBanner = "Transcribing selected audio file via Gemini..."
                )
            }
            try {
                val (bytes, mime) = withContext(Dispatchers.IO) { readUriBytesAndMime(uri, "audio/mpeg") }
                val lang = _uiState.value.targetTranslationLanguage
                val lines = aiRepo.transcribeFullAudioFile(bytes, mime, lang)
                _uiState.update { st ->
                    st.copy(
                        liveTranscribedLyrics = lines,
                        isTranscribingChunk = false,
                        lyricsStatusBanner = "Transcribed ${lines.size} lyric lines from file"
                    )
                }
                showToast("Transcribed ${lines.size} lyric lines from audio file!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Audio file transcription error", e)
                val errMsg = "Audio transcription failed: ${e.message ?: "Check file size (<19MB) & network"}"
                _uiState.update { it.copy(isTranscribingChunk = false, lyricsStatusBanner = errMsg) }
                showToast(errMsg)
            }
        }
    }

    fun setTranslationLanguage(language: String) {
        localStore.saveTranslationLanguage(language)
        val code = translationLanguageCode(language)
        if (language == "Off") {
            _uiState.update { st ->
                val clearedTracks = st.tracks.map { tr ->
                    tr.copy(lyrics = tr.lyrics.map { it.copy(translatedText = null) })
                }
                val clearedA = st.deckA.track?.let { tr ->
                    st.deckA.copy(track = tr.copy(lyrics = tr.lyrics.map { it.copy(translatedText = null) }))
                } ?: st.deckA
                val clearedB = st.deckB.track?.let { tr ->
                    st.deckB.copy(track = tr.copy(lyrics = tr.lyrics.map { it.copy(translatedText = null) }))
                } ?: st.deckB
                st.copy(
                    targetTranslationLanguage = "Off",
                    lyricsStatusBanner = null,
                    tracks = clearedTracks,
                    deckA = clearedA,
                    deckB = clearedB,
                    liveTranscribedLyrics = st.liveTranscribedLyrics.map { it.copy(translatedText = null) }
                )
            }
            showToast("Lyrics translation turned OFF")
            return
        }

        _uiState.update {
            it.copy(
                targetTranslationLanguage = language,
                lyricsStatusBanner = "Translating lyrics to $language ($code)..."
            )
        }
        showToast("Translating to $language ($code)...")
        val activeTrack = getActiveLiveTrack()
        var startedAny = false
        if (activeTrack != null && activeTrack.lyrics.isNotEmpty()) {
            startedAny = true
            translateTrackLyrics(activeTrack.id, language)
        }
        if (_uiState.value.liveTranscribedLyrics.isNotEmpty()) {
            startedAny = true
            viewModelScope.launch {
                _uiState.update { it.copy(isTranslatingLyrics = true) }
                try {
                    val translated = aiRepo.translateLyrics(_uiState.value.liveTranscribedLyrics, language)
                    _uiState.update {
                        it.copy(
                            liveTranscribedLyrics = translated,
                            isTranslatingLyrics = false,
                            lyricsStatusBanner = "Live lyrics translated to $language ($code)"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(AI_LOG_TAG, "Live lyrics translation failed", e)
                    val errMsg = "Translation to $language failed: ${e.message ?: "Check network & retry"}"
                    _uiState.update { it.copy(isTranslatingLyrics = false, lyricsStatusBanner = errMsg) }
                    showToast(errMsg)
                }
            }
        }
        if (!startedAny) {
            _uiState.update {
                it.copy(
                    lyricsStatusBanner = "Translation ON ($language / $code) — play a track with lyrics or tap LIVE LISTEN & CAPTION."
                )
            }
        }
    }

    private fun translateTrackLyrics(trackId: String, targetLanguage: String) {
        val track = _uiState.value.tracks.firstOrNull { it.id == trackId } ?: return
        if (track.lyrics.isEmpty()) return
        val code = translationLanguageCode(targetLanguage)
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslatingLyrics = true) }
            try {
                val translated = aiRepo.translateLyrics(track.lyrics, targetLanguage)
                _uiState.update { st ->
                    val updatedTracks = st.tracks.map { if (it.id == trackId) it.copy(lyrics = translated) else it }
                    val updatedA = if (st.deckA.track?.id == trackId) st.deckA.copy(track = st.deckA.track.copy(lyrics = translated)) else st.deckA
                    val updatedB = if (st.deckB.track?.id == trackId) st.deckB.copy(track = st.deckB.track.copy(lyrics = translated)) else st.deckB
                    st.copy(
                        tracks = updatedTracks,
                        deckA = updatedA,
                        deckB = updatedB,
                        isTranslatingLyrics = false,
                        lyricsStatusBanner = "Translated \"${track.title}\" to $targetLanguage ($code)"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Track lyrics translation failed", e)
                val errMsg = "Translation failed: ${e.message ?: "Check network & retry"}"
                _uiState.update { it.copy(isTranslatingLyrics = false, lyricsStatusBanner = errMsg) }
                showToast(errMsg)
            }
        }
    }

    // ==================== AI DJ CHAT + VOICE + GOOGLE SEARCH + MUSIC LAB ====================

    fun toggleVoiceReplies() { _uiState.update { it.copy(isVoiceRepliesEnabled = !it.isVoiceRepliesEnabled) } }

    fun sendDjChatMessage(userText: String, speakReply: Boolean = _uiState.value.isVoiceRepliesEnabled) {
        val clean = userText.trim()
        if (clean.isEmpty() || _uiState.value.isChatBusy) return
        val userMsg = ChatMessage(UUID.randomUUID().toString(), isUser = true, text = clean)
        val aiId = UUID.randomUUID().toString()
        val historyBefore = _uiState.value.chatMessages

        _uiState.update { st ->
            st.copy(
                chatMessages = st.chatMessages + userMsg + ChatMessage(aiId, isUser = false, text = "", isStreaming = true),
                isChatBusy = true
            )
        }

        val liveTrack = getActiveLiveTrack()
        val contextSummary = buildString {
            append(liveTrack?.let { "Deck: ${it.title} by ${it.artist} (${it.bpm} BPM)" } ?: "Decks Standby")
            append(" | EQ: ${_uiState.value.eqPreset.label} (${if (_uiState.value.toggles.eqEnabled) "ON" else "BYPASS"})")
            append(" | Viz: [${_uiState.value.visualizer.system.label}] ${_uiState.value.visualizer.displayName}")
            if (_uiState.value.toggles.radioModeOn) {
                append(" | Radio: ${_uiState.value.radioState.source.label} ${"%.1f".format(_uiState.value.radioState.frequencyMhz)} MHz")
            }
        }

        viewModelScope.launch {
            try {
                val finalReply = aiRepo.streamDjChat(
                    history = historyBefore,
                    userMessage = clean,
                    nowPlayingSummary = contextSummary
                ) { partial ->
                    _uiState.update { st ->
                        st.copy(chatMessages = st.chatMessages.map { if (it.id == aiId) it.copy(text = partial, isStreaming = true) else it })
                    }
                }
                _uiState.update { st ->
                    st.copy(
                        chatMessages = st.chatMessages.map { if (it.id == aiId) it.copy(text = finalReply, isStreaming = false) else it },
                        isChatBusy = false
                    )
                }
                if (speakReply && ttsReady && finalReply.isNotBlank()) {
                    tts?.speak(finalReply.take(450), TextToSpeech.QUEUE_FLUSH, null, "neo_dj_tts")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "AI DJ chat error", e)
                _uiState.update { st ->
                    st.copy(
                        chatMessages = st.chatMessages.map {
                            if (it.id == aiId) it.copy(text = "NEO AI error: ${e.message ?: "Retry"}", isStreaming = false) else it
                        },
                        isChatBusy = false
                    )
                }
            }
        }
    }

    fun runMusicResearchAndMatch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(musicSearchState = TextAiState.Loading) }
        viewModelScope.launch {
            try {
                val full = aiRepo.streamMusicResearchAndMatch(clean, _uiState.value.tracks) { partial ->
                    _uiState.update { it.copy(musicSearchState = TextAiState.Streaming(partial)) }
                }
                _uiState.update { it.copy(musicSearchState = TextAiState.Success(full)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Music search error", e)
                _uiState.update { it.copy(musicSearchState = TextAiState.Error(e.message ?: "Search failed")) }
            }
        }
    }

    fun runAiTrackScoring() {
        if (_uiState.value.isScoringTracks) return
        _uiState.update { it.copy(isScoringTracks = true) }
        viewModelScope.launch {
            try {
                val cards = aiRepo.scoreTracksForMix(getActiveLiveTrack(), _uiState.value.tracks)
                _uiState.update { it.copy(scoreCards = cards, isScoringTracks = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Track scoring error", e)
                _uiState.update { it.copy(isScoringTracks = false) }
                showToast("Mix scoring error: ${e.message ?: "Check network"}")
            }
        }
    }

    fun generateAiSongAndLoad(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _uiState.value.isGeneratingSong) return
        _uiState.update { it.copy(isGeneratingSong = true, songGenStatus = "Composing playable track + lyrics...") }
        viewModelScope.launch {
            try {
                val newTrack = aiRepo.generatePlayableAiSong(clean)
                _uiState.update { st ->
                    st.copy(
                        tracks = listOf(newTrack) + st.tracks,
                        isGeneratingSong = false,
                        songGenStatus = "Created \"${newTrack.title}\" (${newTrack.bpm} BPM) — loaded onto Deck A!"
                    )
                }
                loadTrackToDeck(0, newTrack, autoPlay = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "AI song generation error", e)
                _uiState.update {
                    it.copy(isGeneratingSong = false, songGenStatus = "Error: ${e.message ?: "Try again"}")
                }
            }
        }
    }

    fun analyzeDocumentFromUri(uri: Uri, question: String) {
        _uiState.update { it.copy(documentAnalysisState = TextAiState.Loading) }
        viewModelScope.launch {
            try {
                val fileName = queryDisplayName(uri) ?: "Document"
                val (bytes, mime) = withContext(Dispatchers.IO) { readUriBytesAndMime(uri, "application/pdf") }
                val full = aiRepo.streamAnalyzeDocument(bytes, mime, fileName, question) { partial ->
                    _uiState.update { it.copy(documentAnalysisState = TextAiState.Streaming(partial)) }
                }
                _uiState.update { it.copy(documentAnalysisState = TextAiState.Success(full)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_LOG_TAG, "Document analysis error", e)
                _uiState.update { it.copy(documentAnalysisState = TextAiState.Error(e.message ?: "Document analysis failed")) }
            }
        }
    }

    // ==================== HELPERS ====================

    fun getActiveLiveTrack(): NeoTrack? {
        val st = _uiState.value
        return if (st.crossfader <= 0f) st.deckA.track ?: st.deckB.track else st.deckB.track ?: st.deckA.track
    }

    fun getActiveLivePositionSec(): Double {
        val st = _uiState.value
        return if (st.crossfader <= 0f) st.deckA.positionSec else st.deckB.positionSec
    }

    fun dismissToast() { _uiState.update { it.copy(toastBanner = null) } }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastBanner = msg) }
        viewModelScope.launch {
            delay(3600)
            _uiState.update { if (it.toastBanner == msg) it.copy(toastBanner = null) else it }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            Log.w(AI_LOG_TAG, "Unable to query display name for URI", e)
            null
        }
    }

    private fun readUriBytesAndMime(uri: Uri, defaultMime: String): Pair<ByteArray, String> {
        val cr = app.contentResolver
        val mime = cr.getType(uri) ?: defaultMime
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read selected file.")
        return bytes to mime
    }

    private fun formatTime(sec: Double): String {
        val total = sec.toInt().coerceAtLeast(0)
        return "%02d:%02d".format(total / 60, total % 60)
    }

    override fun onCleared() {
        super.onCleared()
        rtlTcpClient.disconnect()
        audioEngine.release()
        tts?.stop()
        tts?.shutdown()
    }

    companion object {
        const val GUEST_SESSION_KEY = "guest_offline_session"
        private const val AI_LOG_TAG = "NeoRadioAi"

        fun factory(
            application: Application,
            uid: String?,
            userName: String,
            userEmail: String
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NeoRadioViewModel(application, uid, userName, userEmail) as T
            }
        }
    }
}
