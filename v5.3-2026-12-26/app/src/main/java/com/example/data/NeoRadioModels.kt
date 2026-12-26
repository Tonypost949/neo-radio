package com.example.data

import kotlin.random.Random

enum class TrackSourceType {
    SYNTH_GROOVE,
    RADIO_STREAM,
    LOCAL_URI
}

data class SynthRecipe(
    val rootMidi: Int = 45,
    val scaleIntervals: List<Int> = listOf(0, 3, 5, 7, 10, 12),
    val bassPattern: List<Int> = listOf(0, -1, 0, 3, 5, -1, 3, 2),
    val leadPattern: List<Int> = listOf(12, 15, 17, 15, 19, 17, 15, 12),
    val kickSteps: List<Int> = listOf(0, 4, 8, 12),
    val snareSteps: List<Int> = listOf(4, 12),
    val hatSteps: List<Int> = listOf(0, 2, 4, 6, 8, 10, 12, 14),
    val waveType: Int = 0
)

data class LyricLine(
    val timeSec: Double?,
    val text: String,
    val translatedText: String? = null,
    val isLiveTranscribed: Boolean = false
)

data class NeoTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val bpm: Int,
    val musicalKey: String,
    val durationSec: Double,
    val sourceType: TrackSourceType,
    val uriString: String? = null,
    val isFavorite: Boolean = false,
    val synthRecipe: SynthRecipe = SynthRecipe(),
    val lyrics: List<LyricLine> = emptyList(),
    val waveformSeed: Int = id.hashCode()
)

data class DeckState(
    val deckIndex: Int,
    val track: NeoTrack? = null,
    val isPlaying: Boolean = false,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val cueOffsetSec: Double = 0.0,
    val syncedBpm: Int? = null,
    val peaks: List<Float> = List(96) { 0.25f }
)

data class NeoPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList()
)

enum class EqPreset(val label: String) {
    FLAT("FLAT"),
    ROCK("ROCK"),
    HIP_HOP("HIP-HOP"),
    CLUB("CLUB"),
    VOCAL("VOCAL"),
    AUTO_TUNE("AUTO-EQ"),
    CUSTOM("CUSTOM")
}

val EQ_FREQUENCIES_31 = listOf(
    "20", "25", "31", "40", "50", "63", "80", "100", "125", "160",
    "200", "250", "315", "400", "500", "630", "800", "1k", "1.2k", "1.6k",
    "2k", "2.5k", "3.1k", "4k", "5k", "6.3k", "8k", "10k", "12k", "16k", "20k"
)

val EQ_FREQ_HZ_31 = floatArrayOf(
    20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
    200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
    2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f
)

fun presetBands31(preset: EqPreset): List<Float> = when (preset) {
    EqPreset.FLAT -> List(31) { 0f }
    EqPreset.ROCK -> listOf(
        5f, 4.5f, 4f, 3.5f, 3f, 2.5f, 2f, 1f, 0f, -1f,
        -1.5f, -2f, -2f, -1.5f, -1f, 0f, 1f, 2f, 2.5f, 3f,
        3.5f, 4f, 4.5f, 5f, 5f, 4.5f, 4f, 3.5f, 3f, 2.5f, 2f
    )
    EqPreset.HIP_HOP -> listOf(
        8f, 8f, 7.5f, 7f, 6.5f, 5.5f, 4.5f, 3.5f, 2f, 1f,
        0f, -1f, -1.5f, -1.5f, -1f, -0.5f, 0f, 0.5f, 1f, 1.5f,
        2f, 2.5f, 3f, 3.5f, 4f, 4f, 3.5f, 3f, 2.5f, 2f, 1.5f
    )
    EqPreset.CLUB -> listOf(
        6f, 6f, 5.5f, 5f, 4.5f, 4f, 3f, 2f, 1f, 0.5f,
        0f, 0.5f, 1f, 1.5f, 2f, 2.5f, 3f, 3.5f, 3.5f, 3f,
        2.5f, 2f, 2.5f, 3f, 3.5f, 4f, 4.5f, 4f, 3.5f, 3f, 2f
    )
    EqPreset.VOCAL -> listOf(
        -3f, -3f, -2.5f, -2f, -1.5f, -1f, 0f, 0.5f, 1f, 2f,
        3f, 3.5f, 4f, 4.5f, 5f, 5.5f, 5.5f, 5f, 4.5f, 4f,
        3.5f, 3f, 2f, 1f, 0.5f, 0f, -0.5f, -1f, -1.5f, -2f, -2f
    )
    EqPreset.AUTO_TUNE -> List(31) { 0f }
    EqPreset.CUSTOM -> List(31) { 0f }
}

/**
 * 12 strictly independent ON/OFF buttons. Turning any button off NEVER alters any other button.
 */
data class FeatureToggles(
    val visualizerOn: Boolean = true,
    val randomCycleOn: Boolean = true,
    val lyricsOn: Boolean = true,
    val beatResponseOn: Boolean = true,
    val responseLightsOn: Boolean = true,
    val eqEnabled: Boolean = true,
    val autoTuneEqOn: Boolean = false,
    val radioModeOn: Boolean = false,
    val songIdOn: Boolean = true,
    val lockScreenDisplayOn: Boolean = true,
    val shuffleOn: Boolean = false,
    val repeatOn: Boolean = true
)

/**
 * Unified 3-system visualization architecture:
 * - MILKDROP: 395 verified Butterchurn WebGL2 presets bundled in assets/viz/
 * - AVS: 40 distinct native Winamp AVS modular preset engines
 * - CLASSIC: 16 Winamp Classic & hardware audio visualizer systems
 * Total verified library = 451 presets in one unified library.
 */
enum class VisualizerSystem(val label: String) {
    MILKDROP("MilkDrop WebGL2"),
    AVS("Winamp AVS"),
    CLASSIC("Winamp Classic")
}

/**
 * Runtime parameters randomized every time RANDOM is pressed or random cycling jumps.
 */
data class VisualizerParams(
    val hueOffsetDeg: Float = 0f,
    val speedScale: Float = 1.0f,
    val symmetryCount: Int = 6,
    val zoomRate: Float = 1.0f,
    val mirrorMode: Int = 0, // 0=none, 1=horizontal, 2=vertical, 3=quad
    val colorMapIndex: Int = 0, // 0..5 distinct color palettes
    val beatKickStrength: Float = 1.0f,
    val densityScale: Float = 1.0f,
    val seed: Int = 1
) {
    companion object {
        fun randomized(rng: Random = Random.Default): VisualizerParams {
            return VisualizerParams(
                hueOffsetDeg = rng.nextInt(0, 360).toFloat(),
                speedScale = 0.65f + rng.nextFloat() * 1.45f,
                symmetryCount = listOf(3, 4, 5, 6, 8, 10, 12)[rng.nextInt(7)],
                zoomRate = 0.7f + rng.nextFloat() * 0.9f,
                mirrorMode = rng.nextInt(0, 4),
                colorMapIndex = rng.nextInt(0, 6),
                beatKickStrength = 0.65f + rng.nextFloat() * 1.25f,
                densityScale = 0.7f + rng.nextFloat() * 0.8f,
                seed = rng.nextInt(1, 999999)
            )
        }
    }
}

enum class ClassicVisualizerKind(val displayName: String, val category: String) {
    TORNADO_VORTEX("Tornado Vortex 3D", "Signature"),
    WINAMP_SPECTRUM("Winamp 2.x Classic Spectrum", "Classic"),
    CRT_OSCILLOSCOPE("Winamp Oscilloscope CRT", "Classic"),
    GEISS_TUNNEL("Geiss Hyperspace Tunnel", "Classic"),
    ANALOG_VU_METERS("Dual Analog VU Meters", "Hardware"),
    LED_MATRIX_GRID("LED Peak Matrix Wall", "Hardware"),
    SYNTHWAVE_GRID("Synthwave 3D Horizon Grid", "Retro"),
    WARP_STARFIELD("G-Force Warp Starfield", "Classic"),
    XMB_RIBBON_WAVES("XMB Silk Ribbon Waves", "Modern"),
    MATRIX_RAIN("Matrix Digital Rain", "Cyber"),
    LISSAJOUS_HARMONICS("Acid Lissajous Harmonics", "Classic"),
    SOLAR_BASS_ORB("Solar Bass Orb & Shockwaves", "Modern"),
    FIRE_SPECTRUM("Inferno Fire Spectrum", "Elemental"),
    VINYL_TURNTABLE("Direct-Drive Vinyl Turntable", "Hardware"),
    CLUB_LASER_RIG("Club Rave Laser Rig", "Club"),
    PHASE_GONIOMETER("Stereo Phase Goniometer", "Hardware")
}

data class AvsPresetSpec(
    val index: Int,
    val id: String,
    val name: String,
    val moduleType: String
)

val AVS_PRESET_CATALOG: List<AvsPresetSpec> = listOf(
    AvsPresetSpec(0, "avs:00_superscope_spiral", "AVS: SuperScope Spiral", "SuperScope"),
    AvsPresetSpec(1, "avs:01_superscope_flower", "AVS: SuperScope Harmonic Rose", "SuperScope"),
    AvsPresetSpec(2, "avs:02_superscope_dna", "AVS: SuperScope Double Helix", "SuperScope"),
    AvsPresetSpec(3, "avs:03_superscope_orbitals", "AVS: SuperScope Atomic Orbitals", "SuperScope"),
    AvsPresetSpec(4, "avs:04_superscope_knot", "AVS: SuperScope Torus Knot", "SuperScope"),
    AvsPresetSpec(5, "avs:05_rotoblitter_vortex", "AVS: RotoBlitter Vortex", "RotoBlitter"),
    AvsPresetSpec(6, "avs:06_rotoblitter_zoom", "AVS: RotoBlitter HyperZoom", "RotoBlitter"),
    AvsPresetSpec(7, "avs:07_rotoblitter_kaleido", "AVS: RotoBlitter KaleidoSpin", "RotoBlitter"),
    AvsPresetSpec(8, "avs:08_dynmove_tunnel", "AVS: Dynamic Movement Tunnel", "Dynamic Movement"),
    AvsPresetSpec(9, "avs:09_dynmove_blackhole", "AVS: Dynamic Movement Gravity Well", "Dynamic Movement"),
    AvsPresetSpec(10, "avs:10_dynmove_ripple", "AVS: Dynamic Movement Sonar Ripple", "Dynamic Movement"),
    AvsPresetSpec(11, "avs:11_dynmove_swirl", "AVS: Dynamic Movement Liquid Swirl", "Dynamic Movement"),
    AvsPresetSpec(12, "avs:12_dot_fountain", "AVS: 3D Dot Fountain", "Dot Fountain"),
    AvsPresetSpec(13, "avs:13_dot_plane", "AVS: 3D Dot Plane Terrain", "Dot Plane"),
    AvsPresetSpec(14, "avs:14_dot_grid", "AVS: Pulsing Dot Grid Matrix", "Dot Grid"),
    AvsPresetSpec(15, "avs:15_timescope_waterfall", "AVS: Timescope Waterfall", "Timescope"),
    AvsPresetSpec(16, "avs:16_timescope_radial", "AVS: Radial Timescope Dial", "Timescope"),
    AvsPresetSpec(17, "avs:17_starfield_warp", "AVS: Starfield 3D Warp", "Starfield"),
    AvsPresetSpec(18, "avs:18_starfield_nebula", "AVS: Starfield Beat Nebula", "Starfield"),
    AvsPresetSpec(19, "avs:19_water_caustics", "AVS: Water Caustic Surface", "Water"),
    AvsPresetSpec(20, "avs:20_water_rain", "AVS: Water Beat Raindrops", "Water"),
    AvsPresetSpec(21, "avs:21_mirror_mandala", "AVS: Quad-Mirror Mandala", "Mirror"),
    AvsPresetSpec(22, "avs:22_mirror_prism", "AVS: Prism Mirror Split", "Mirror"),
    AvsPresetSpec(23, "avs:23_interferences", "AVS: Moire Interferences", "Interferences"),
    AvsPresetSpec(24, "avs:24_channel_shift", "AVS: RGB Channel Shift Glitch", "Channel Shift"),
    AvsPresetSpec(25, "avs:25_mosaic_blocks", "AVS: Beat Mosaic Tile Matrix", "Mosaic"),
    AvsPresetSpec(26, "avs:26_scatter_sparks", "AVS: Scatter Plasma Sparks", "Scatter"),
    AvsPresetSpec(27, "avs:27_colorfade_aurora", "AVS: Colorfade Aurora Ribbon", "Colorfade"),
    AvsPresetSpec(28, "avs:28_oscillostar", "AVS: OscilloStar Poly-Scope", "OscilloStar"),
    AvsPresetSpec(29, "avs:29_rotating_stars", "AVS: Rotating Stars Constellation", "Rotating Stars"),
    AvsPresetSpec(30, "avs:30_ring_spectrum", "AVS: Concentric Ring Spectrum", "Ring"),
    AvsPresetSpec(31, "avs:31_simple_scope_bars", "AVS: Simple Dual Scope + Bars", "Simple"),
    AvsPresetSpec(32, "avs:32_moving_particle", "AVS: Beat-Seeking Particle Swarms", "Moving Particle"),
    AvsPresetSpec(33, "avs:33_picture_plasma", "AVS: Procedural Plasma Lattice", "Plasma"),
    AvsPresetSpec(34, "avs:34_bumper_tesseract", "AVS: 3D Wireframe Tesseract", "SuperScope 3D"),
    AvsPresetSpec(35, "avs:35_tesla_lightning", "AVS: High-Voltage Tesla Arcs", "SuperScope"),
    AvsPresetSpec(36, "avs:36_fireworks_shell", "AVS: Beat Fireworks Shell", "Moving Particle"),
    AvsPresetSpec(37, "avs:37_cyber_radar", "AVS: Tactical Audio Radar", "Timescope"),
    AvsPresetSpec(38, "avs:38_fractal_fern", "AVS: Fractal Branching Tree", "SuperScope"),
    AvsPresetSpec(39, "avs:39_warp_hyperdrive", "AVS: Multi-Layer Hyperdrive", "RotoBlitter")
)

data class UnifiedVisualizerSelection(
    val id: String = "classic:TORNADO_VORTEX",
    val system: VisualizerSystem = VisualizerSystem.CLASSIC,
    val displayName: String = "Tornado Vortex 3D",
    val classicKind: ClassicVisualizerKind = ClassicVisualizerKind.TORNADO_VORTEX,
    val avsIndex: Int = 0,
    val milkDropIndex: Int = 0,
    val params: VisualizerParams = VisualizerParams()
)

const val VERIFIED_MILKDROP_PRESET_COUNT = 395
val VERIFIED_AVS_PRESET_COUNT = AVS_PRESET_CATALOG.size // 40
val VERIFIED_CLASSIC_PRESET_COUNT = ClassicVisualizerKind.entries.size // 16
val VERIFIED_TOTAL_PRESET_COUNT =
    VERIFIED_MILKDROP_PRESET_COUNT + VERIFIED_AVS_PRESET_COUNT + VERIFIED_CLASSIC_PRESET_COUNT // 451

data class AudioVisualFrame(
    val spectrum: FloatArray = FloatArray(48) { 0.05f },
    val preEqBands31: FloatArray = FloatArray(31) { 0.04f },
    val waveform: FloatArray = FloatArray(64) { 0f },
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val leftVu: Float = 0f,
    val rightVu: Float = 0f,
    val beatPulse: Float = 0f,
    val isBeat: Boolean = false,
    val estimatedBpm: Int = 124,
    val micLevel: Float = 0f
)

enum class RadioSource(
    val label: String,
    val shortLabel: String,
    val antennaRequirement: String
) {
    BUILTIN_FM(
        label = "Built-In FM Chip",
        shortLabel = "FM CHIP",
        antennaRequirement = "Requires device with enabled FM hardware chip + wired 3.5mm cable/headphones as antenna. Audio can be routed to Bluetooth or loudspeaker if supported."
    ),
    EXTERNAL_INPUT(
        label = "External FM / Aux / BT In",
        shortLabel = "EXT IN",
        antennaRequirement = "Uses another FM receiver or external radio feeding audio via mic/aux/Bluetooth input. Zero built-in FM chip required."
    ),
    RTL_TCP(
        label = "rtl_tcp Wi-Fi SDR (Real FM)",
        shortLabel = "RTL_TCP",
        antennaRequirement = "RTL-SDR USB dongle plugged into a PC/Raspberry Pi running rtl_tcp with its own real FM antenna. Phone receives real live FM IQ over Wi-Fi."
    ),
    USB_RTL_SDR(
        label = "USB-OTG RTL-SDR (Real FM)",
        shortLabel = "USB SDR",
        antennaRequirement = "USB RTL2832U SDR dongle connected via USB-OTG with its own antenna. No headset jack or built-in FM chip needed (connects via local rtl_tcp USB driver bridge on 127.0.0.1:1234)."
    ),
    INTERNET_STREAM(
        label = "Internet Radio Streams (IP)",
        shortLabel = "STREAMS",
        antennaRequirement = "Internet audio streams over Wi-Fi/mobile data (explicitly labeled as IP streams, NOT over-the-air FM)."
    )
}

enum class AudioRouteMode(val label: String) {
    DEFAULT("Auto / Wired"),
    SPEAKER("Loudspeaker"),
    BLUETOOTH("Bluetooth Out")
}

data class LabeledRadioStream(
    val id: String,
    val name: String,
    val genre: String,
    val streamUrl: String,
    val bitrateLabel: String
)

val LABELED_INTERNET_STREAMS = listOf(
    LabeledRadioStream(
        id = "stream_somafm_groovesalad",
        name = "SomaFM Groove Salad [Internet Stream]",
        genre = "Ambient / Chillout",
        streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
        bitrateLabel = "128k MP3"
    ),
    LabeledRadioStream(
        id = "stream_somafm_defcon",
        name = "SomaFM DEF CON Radio [Internet Stream]",
        genre = "Electronic / Breaks",
        streamUrl = "https://ice1.somafm.com/defcon-128-mp3",
        bitrateLabel = "128k MP3"
    ),
    LabeledRadioStream(
        id = "stream_somafm_vaporwaves",
        name = "SomaFM Vaporwaves [Internet Stream]",
        genre = "Synthwave / Retro",
        streamUrl = "https://ice1.somafm.com/vaporwaves-128-mp3",
        bitrateLabel = "128k MP3"
    ),
    LabeledRadioStream(
        id = "stream_somafm_lush",
        name = "SomaFM Lush [Internet Stream]",
        genre = "Sensuous Vocals / Electronic",
        streamUrl = "https://ice1.somafm.com/lush-128-mp3",
        bitrateLabel = "128k MP3"
    ),
    LabeledRadioStream(
        id = "stream_somafm_beatblender",
        name = "SomaFM Beat Blender [Internet Stream]",
        genre = "Deep House / Downtempo",
        streamUrl = "https://ice1.somafm.com/beatblender-128-mp3",
        bitrateLabel = "128k MP3"
    )
)

data class RadioHardwareStatus(
    val fmChipDetected: Boolean = false,
    val fmChipDetails: String = "Probing device FM hardware...",
    val wiredHeadsetConnected: Boolean = false,
    val bluetoothOutConnected: Boolean = false,
    val usbRtlSdrDetected: Boolean = false,
    val usbRtlSdrDeviceName: String? = null
)

data class IdentifiedSongResult(
    val identified: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val confidence: String = "Low",
    val methodNote: String = "Gemini Free Audio Recognition + Search",
    val sourceLabel: String = "",
    val frequencyMhz: Double = 0.0,
    val lyrics: List<LyricLine> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

data class RadioState(
    val source: RadioSource = RadioSource.INTERNET_STREAM,
    val frequencyMhz: Double = 101.1,
    val rtlTcpHost: String = "192.168.1.100",
    val rtlTcpPort: Int = 1234,
    val rtlTcpConnected: Boolean = false,
    val rtlTcpStatus: String = "Disconnected",
    val externalInputActive: Boolean = false,
    val activeStreamId: String = LABELED_INTERNET_STREAMS.first().id,
    val audioRoute: AudioRouteMode = AudioRouteMode.DEFAULT,
    val hardware: RadioHardwareStatus = RadioHardwareStatus(),
    val isIdentifyingSong: Boolean = false,
    val identifiedSong: IdentifiedSongResult? = null,
    val songIdMessage: String? = null,
    val statusBanner: String = "Ready — select a real FM hardware/SDR source or labeled Internet Stream."
)

data class BackupArchiveRecord(
    val id: String,
    val reason: String,
    val summary: String,
    val eqPreset: String,
    val playlistCount: Int,
    val createdAtMs: Long
)

data class SongHistoryRecord(
    val id: String,
    val title: String,
    val artist: String,
    val sourceLabel: String,
    val frequencyMhz: Double,
    val confidence: String,
    val createdAtMs: Long
)

enum class LibraryTab {
    ALL,
    FAVORITES,
    PLAYLISTS
}

enum class AiStudioTab(val label: String) {
    LIVE_LYRICS("Live Lyrics"),
    SONG_ID("Song ID & Search"),
    DJ_CHAT("AI DJ & Voice"),
    SONG_LAB("Music Lab"),
    SMART_MIX("Score & Docs")
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

data class TrackScoreCard(
    val trackId: String,
    val trackTitle: String,
    val energyScore: Int,
    val mixFitScore: Int,
    val moodTag: String,
    val recommendedTransition: String,
    val reason: String
)

sealed interface TextAiState {
    data object Idle : TextAiState
    data object Loading : TextAiState
    data class Streaming(val text: String) : TextAiState
    data class Success(val text: String) : TextAiState
    data class Error(val message: String) : TextAiState
}

val SUPPORTED_TRANSLATION_LANGUAGES = listOf(
    "Off",
    "Spanish",
    "French",
    "Japanese",
    "Korean",
    "German",
    "Portuguese",
    "Italian",
    "Arabic",
    "Hindi",
    "Mandarin Chinese"
)

fun translationLanguageCode(language: String): String = when (language.trim().lowercase()) {
    "off", "" -> "OFF"
    "spanish" -> "ES"
    "french" -> "FR"
    "japanese" -> "JA"
    "korean" -> "KO"
    "german" -> "DE"
    "portuguese" -> "PT"
    "italian" -> "IT"
    "arabic" -> "AR"
    "hindi" -> "HI"
    "mandarin chinese" -> "ZH"
    else -> language.take(2).uppercase()
}
