package com.example

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LocalToggleStore
import com.example.data.NeoAuthScreen
import com.example.data.attachPendingBrowserOAuthListener
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.components.AiStudioOverlay
import com.example.ui.components.IndividualTogglesBar
import com.example.ui.components.InstructionsOverlay
import com.example.ui.components.LibrarySectionCard
import com.example.ui.components.PocketLockOverlay
import com.example.ui.components.RadioControlPanel
import com.example.ui.components.StereoHeadUnitChassis
import com.example.ui.components.TopPocketHudBar
import com.example.ui.components.VisualizationAndLyricsSection
import com.example.ui.theme.NeoColors
import com.example.ui.theme.NeoRadioTheme
import com.example.viewmodel.NeoRadioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingOAuthSummaryState = mutableStateOf<String?>(null)
    private val pendingOAuthDiagnosticsState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory: Firebase + App Check MUST be configured FIRST before any Firebase Auth/Firestore/AI use
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            NeoRadioTheme {
                NeoRadioAuthGateRoot(
                    pendingOAuthSummary = pendingOAuthSummaryState.value,
                    pendingOAuthDiagnostics = pendingOAuthDiagnosticsState.value,
                    onClearPendingOAuthDiagnostics = {
                        pendingOAuthSummaryState.value = null
                        pendingOAuthDiagnosticsState.value = null
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        checkPendingBrowserOAuth()
    }

    override fun onResume() {
        super.onResume()
        checkPendingBrowserOAuth()
    }

    private fun checkPendingBrowserOAuth() {
        attachPendingBrowserOAuthListener(
            context = this,
            onPendingSuccess = {
                pendingOAuthSummaryState.value = null
                pendingOAuthDiagnosticsState.value = null
            },
            onPendingFailure = { summary, diagnostics ->
                pendingOAuthSummaryState.value = summary
                pendingOAuthDiagnosticsState.value = diagnostics
            }
        )
    }
}

/**
 * Auth-gated root with optional guest/offline bypass:
 * - Observes FirebaseAuth.AuthStateListener cleanly.
 * - Shows NEORADIO sign-in screen when signed out and guest mode is not enabled.
 * - Persists guest/offline mode locally so reopening enters the full app immediately.
 * - Scopes NeoRadioViewModel cleanly inside `key(sessionKey)` so switching between guest
 *   and Google accounts immediately starts/stops Firestore listeners cleanly.
 */
@Composable
private fun NeoRadioAuthGateRoot(
    pendingOAuthSummary: String?,
    pendingOAuthDiagnostics: String?,
    onClearPendingOAuthDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val localStore = remember(context) { LocalToggleStore(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestMode by remember { mutableStateOf(localStore.loadGuestModeEnabled()) }
    var pendingGuestBanner by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val updated = auth.currentUser
            currentUser = updated
            if (updated != null && guestMode) {
                localStore.saveGuestModeEnabled(false)
                guestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !guestMode) {
        NeoAuthScreen(
            externalErrorSummary = pendingOAuthSummary,
            externalDiagnostics = pendingOAuthDiagnostics,
            onClearExternalDiagnostics = onClearPendingOAuthDiagnostics,
            onContinueWithoutSignIn = {
                onClearPendingOAuthDiagnostics()
                localStore.saveGuestModeEnabled(true)
                guestMode = true
            }
        )
    } else {
        val sessionKey = user?.uid ?: NeoRadioViewModel.GUEST_SESSION_KEY
        key(sessionKey) {
            val app = context.applicationContext as Application
            val vm: NeoRadioViewModel = viewModel(
                key = sessionKey,
                factory = NeoRadioViewModel.factory(
                    application = app,
                    uid = user?.uid,
                    userName = user?.displayName ?: if (user == null) "Guest (Offline)" else "NeoRadio DJ",
                    userEmail = user?.email.orEmpty()
                )
            )
            androidx.compose.runtime.LaunchedEffect(pendingGuestBanner) {
                val msg = pendingGuestBanner
                if (!msg.isNullOrBlank()) {
                    vm.showNoticeBanner(msg)
                    pendingGuestBanner = null
                }
            }
            NeoRadioRootScreen(
                viewModel = vm,
                onRequestSignIn = {
                    onClearPendingOAuthDiagnostics()
                    localStore.saveGuestModeEnabled(false)
                    guestMode = false
                },
                onSignedOutToGuest = {
                    localStore.saveGuestModeEnabled(true)
                    pendingGuestBanner = "Signed out — continuing in guest mode with all features"
                    guestMode = true
                }
            )
        }
    }
}

@Composable
private fun NeoRadioRootScreen(
    viewModel: NeoRadioViewModel,
    onRequestSignIn: () -> Unit,
    onSignedOutToGuest: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingDocQuestion by remember { mutableStateOf("Summarize key highlights and extract lyrics/tracklists.") }
    var pendingMicPurpose by remember { mutableStateOf("caption") } // "caption" or "external_radio"

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingMicPurpose == "external_radio") {
                viewModel.toggleExternalRadioInput()
            } else {
                viewModel.startMicAndLiveTranscription(enableTranscription = true)
            }
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    val importLocalAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.importLocalAudioUri(uri)
        }
    }

    val transcribeAudioFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.transcribeAudioFileFromUri(uri)
    }

    val analyzeDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.analyzeDocumentFromUri(uri, pendingDocQuestion)
    }

    val voiceRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.sendDjChatMessage(spoken, speakReply = true)
            }
        }
    }

    fun requestLiveAudioCaptionToggle() {
        if (state.isLiveTranscribing) {
            viewModel.stopMicAndLiveTranscription()
        } else {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startMicAndLiveTranscription(enableTranscription = true)
            } else {
                pendingMicPurpose = "caption"
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun requestExternalRadioMonitorToggle() {
        if (state.radioState.externalInputActive) {
            viewModel.toggleExternalRadioInput()
        } else {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.toggleExternalRadioInput()
            } else {
                pendingMicPurpose = "external_radio"
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NeoColors.ObsidianBg)
    ) {
        Scaffold(
            containerColor = NeoColors.ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Top Quick-Action Pocket HUD Bar
                    val anyPlaying = state.deckA.isPlaying || state.deckB.isPlaying
                    TopPocketHudBar(
                        isPlaying = anyPlaying,
                        shuffleOn = state.toggles.shuffleOn,
                        radioModeOn = state.toggles.radioModeOn,
                        lockEnabled = state.toggles.lockScreenDisplayOn,
                        onPrev = viewModel::playPreviousOnActiveDeck,
                        onPlayPause = { viewModel.togglePlayDeck(if (state.crossfader <= 0f) 0 else 1) },
                        onNext = viewModel::playNextOnActiveDeck,
                        onShuffle = viewModel::toggleShuffle,
                        onRadioToggle = viewModel::toggleRadioMode,
                        onLock = { viewModel.setPocketLockOpen(true) }
                    )

                    // 2. 12 Individual Independent ON/OFF Switches + Instant RANDOM + Sync + Docs
                    IndividualTogglesBar(
                        toggles = state.toggles,
                        isCloudSyncing = state.isCloudSyncing,
                        cloudSyncBanner = state.cloudSyncBanner,
                        activeVisualizerLabel = "[${state.visualizer.system.label}] ${state.visualizer.displayName}",
                        onToggleVisualizer = viewModel::toggleVisualizer,
                        onJumpRandomNow = { viewModel.jumpToRandomVisualizer(showToast = true) },
                        onToggleRandomCycle = viewModel::toggleRandomCycle,
                        onToggleLyrics = viewModel::toggleLyrics,
                        onToggleBeatResponse = viewModel::toggleBeatResponse,
                        onToggleResponseLights = viewModel::toggleResponseLights,
                        onToggleEq = viewModel::toggleEqEnabled,
                        onToggleAutoTuneEq = viewModel::toggleAutoTuneEq,
                        onToggleRadioMode = viewModel::toggleRadioMode,
                        onToggleSongId = viewModel::toggleSongId,
                        onToggleLockScreenDisplay = viewModel::toggleLockScreenDisplay,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onToggleRepeat = viewModel::toggleRepeat,
                        onSyncArchiveFirst = { viewModel.syncToCloudWithArchiveFirst() },
                        onOpenInstructions = { viewModel.setInstructionsOpen(true) }
                    )

                    // 3. Real Built-In Radio & Antenna Workarounds Panel (when Radio Mode ON)
                    if (state.toggles.radioModeOn) {
                        RadioControlPanel(
                            radioState = state.radioState,
                            songIdOn = state.toggles.songIdOn,
                            songHistory = state.songHistory,
                            isGuestMode = state.isGuestMode,
                            onSelectSource = viewModel::selectRadioSource,
                            onSetFrequency = viewModel::setRadioFrequency,
                            onStepFrequency = viewModel::stepRadioFrequency,
                            onUpdateRtlTcp = viewModel::updateRtlTcpConfig,
                            onConnectRtlTcp = viewModel::connectRtlTcp,
                            onDisconnectRtlTcp = viewModel::disconnectRtlTcp,
                            onScanUsbSdr = viewModel::scanAndRequestUsbRtlSdr,
                            onSetAudioRoute = viewModel::setAudioRouteMode,
                            onToggleExternalInput = { requestExternalRadioMonitorToggle() },
                            onPlayStream = viewModel::playLabeledInternetStream,
                            onIdentifySong = viewModel::identifyCurrentSong,
                            onRefreshHardware = viewModel::refreshRadioHardware,
                            onRequestSignIn = onRequestSignIn
                        )
                    }

                    // 4. Car Stereo DIN Head Unit + Pre-EQ Response Lights + Real 31-Band EQ
                    StereoHeadUnitChassis(
                        state = state,
                        visualFrameFlow = viewModel.visualFrame,
                        onStopAll = {
                            if (state.deckA.isPlaying) viewModel.togglePlayDeck(0)
                            if (state.deckB.isPlaying) viewModel.togglePlayDeck(1)
                            viewModel.disconnectRtlTcp()
                        },
                        onOpenAiStudio = { viewModel.setAiStudioOpen(true) },
                        onSignOut = {
                            if (state.isGuestMode) {
                                onRequestSignIn()
                            } else {
                                scope.launch {
                                    signOutUser(context)
                                    onSignedOutToGuest()
                                }
                            }
                        },
                        onSeekDeckA = { viewModel.seekDeck(0, it) },
                        onSeekDeckB = { viewModel.seekDeck(1, it) },
                        onSetCueDeckB = { viewModel.setCuePoint(1) },
                        onJumpCueDeckB = { viewModel.jumpToCue(1) },
                        onSyncDeckB = viewModel::syncDeckBToDeckA,
                        onSetVolume = viewModel::setMasterVolume,
                        onToggleMute = viewModel::toggleMute,
                        onCrossfaderChange = viewModel::setCrossfader,
                        onHardDrop = viewModel::triggerHardDrop,
                        onVinylKickback = viewModel::triggerVinylKickback,
                        onBeatBlend = viewModel::triggerBeatBlend,
                        onTogglePlayDeck = viewModel::togglePlayDeck,
                        onEqPreset = viewModel::selectEqPreset,
                        onToggleEqEnabled = viewModel::toggleEqEnabled,
                        onToggleAutoTuneEq = viewModel::toggleAutoTuneEq,
                        onEqBandChange = viewModel::setEqBand
                    )

                    // 5. Unified 451-Preset Visualizer Deck + Always-On Live AI Lyrics
                    VisualizationAndLyricsSection(
                        state = state,
                        visualFrameFlow = viewModel.visualFrame,
                        onToggleVisualizerOn = viewModel::toggleVisualizer,
                        onJumpRandom = { viewModel.jumpToRandomVisualizer(showToast = true) },
                        onToggleRandomCycle = viewModel::toggleRandomCycle,
                        onSelectMilkDrop = viewModel::selectMilkDropPreset,
                        onSelectAvs = viewModel::selectAvsPreset,
                        onSelectClassic = viewModel::selectClassicVisualizer,
                        onOpenFullLockVisualizer = { viewModel.setPocketLockOpen(true) },
                        onToggleLiveAiListen = { requestLiveAudioCaptionToggle() },
                        onPickAudioToTranscribe = { transcribeAudioFileLauncher.launch(arrayOf("audio/*")) },
                        onSelectTranslationLanguage = viewModel::setTranslationLanguage,
                        onMilkDropStatus = viewModel::onMilkDropStatusUpdate,
                        onMilkDropFallback = viewModel::fallbackFromMilkDropToNativePreset,
                        onRequestSignIn = onRequestSignIn
                    )

                    // 6. Track Library, Favorites & Playlists
                    LibrarySectionCard(
                        state = state,
                        onSelectTab = viewModel::setLibraryTab,
                        onSearchChange = viewModel::setSearchQuery,
                        onLoadTrackToDeck = { deckIdx, trk ->
                            viewModel.loadTrackToDeck(deckIdx, trk, autoPlay = true, clearPlaylistSelection = true)
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onImportLocalAudio = { importLocalAudioLauncher.launch(arrayOf("audio/*")) },
                        onCreatePlaylist = viewModel::createPlaylist,
                        onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                        onPlayPlaylist = viewModel::playPlaylist
                    )

                    Spacer(Modifier.height(24.dp))
                }
            }
        }

        // 7. Full-Screen Pocket Lock Overlay (Unified 451-Preset Background + Beat-Synced Lyrics + Song ID)
        if (state.isPocketLockOpen && state.toggles.lockScreenDisplayOn) {
            PocketLockOverlay(
                state = state,
                visualFrameFlow = viewModel.visualFrame,
                onNextTrack = viewModel::playNextOnActiveDeck,
                onUnlock = { viewModel.setPocketLockOpen(false) },
                onToggleVisualizerOn = viewModel::toggleVisualizer,
                onRandomVisualizer = { viewModel.jumpToRandomVisualizer(showToast = false) },
                onToggleRandomCycle = viewModel::toggleRandomCycle,
                onToggleLiveAiListen = { requestLiveAudioCaptionToggle() },
                onIdentifySong = viewModel::identifyCurrentSong,
                onSelectTranslationLanguage = viewModel::setTranslationLanguage,
                onMilkDropStatus = viewModel::onMilkDropStatusUpdate,
                onMilkDropFallback = viewModel::fallbackFromMilkDropToNativePreset
            )
        }

        // 8. 100% Free-Tier NEO AI Studio Overlay
        if (state.isAiStudioOpen) {
            AiStudioOverlay(
                state = state,
                onClose = { viewModel.setAiStudioOpen(false) },
                onSelectTab = viewModel::setActiveAiTab,
                onToggleLiveListen = { requestLiveAudioCaptionToggle() },
                onSelectLanguage = viewModel::setTranslationLanguage,
                onPickAudioToTranscribe = { transcribeAudioFileLauncher.launch(arrayOf("audio/*")) },
                onIdentifySong = viewModel::identifyCurrentSong,
                onRunGoogleSearch = viewModel::runMusicResearchAndMatch,
                onSendDjChat = viewModel::sendDjChatMessage,
                onStartVoiceDjInput = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to NEO AI DJ...")
                    }
                    runCatching { voiceRecognizerLauncher.launch(intent) }
                },
                onToggleVoiceReplies = viewModel::toggleVoiceReplies,
                onGenerateSong = viewModel::generateAiSongAndLoad,
                onScoreLibrary = viewModel::runAiTrackScoring,
                onLoadScoredTrackToDeckB = { id ->
                    state.tracks.firstOrNull { it.id == id }?.let { viewModel.loadTrackToDeck(1, it, autoPlay = false) }
                },
                onPickDocumentToAnalyze = { question ->
                    pendingDocQuestion = question
                    analyzeDocumentLauncher.launch(arrayOf("application/pdf", "text/*", "*/*"))
                },
                onRequestSignIn = onRequestSignIn
            )
        }

        // 9. In-App Instructions, Antenna Facts & Immutable Archive Log Overlay
        if (state.isInstructionsOpen) {
            InstructionsOverlay(
                archives = state.archives,
                onClose = { viewModel.setInstructionsOpen(false) }
            )
        }

        // 10. Always-Visible Floating Action Confirmation / Status Toast Overlay
        state.toastBanner?.let { banner ->
            Surface(
                color = Color(0xF00B111E),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, NeoColors.LockGold),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .clickable { viewModel.dismissToast() }
                    .testTag("global_toast_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = banner,
                        color = NeoColors.LockGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.isGuestMode && banner.contains("Sign in with Google", ignoreCase = true)) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = {
                            viewModel.dismissToast()
                            onRequestSignIn()
                        }) {
                            Text(
                                text = "SIGN IN",
                                color = NeoColors.LiveCyan,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
