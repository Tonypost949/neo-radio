package com.example.data

import kotlin.math.abs
import kotlin.math.sin

object DefaultTrackCatalog {

    fun generateWaveformPeaks(seed: Int, count: Int = 96): List<Float> {
        return List(count) { i ->
            val a = abs(sin((i * 0.27 + (seed % 17)) * 1.1))
            val b = abs(sin((i * 0.63 - (seed % 11)) * 0.8))
            (0.15 + (a * 0.55 + b * 0.30)).toFloat().coerceIn(0.12f, 0.98f)
        }
    }

    fun initialTracks(): List<NeoTrack> = listOf(
        NeoTrack(
            id = "neo_tornado_pulse",
            title = "Tornado Vortex (Club Mix)",
            artist = "NeoRadio DSP",
            genre = "Electro House",
            bpm = 128,
            musicalKey = "A minor",
            durationSec = 214.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = true,
            synthRecipe = SynthRecipe(
                rootMidi = 45,
                bassPattern = listOf(0, 0, 3, -1, 5, 5, 7, 3),
                leadPattern = listOf(12, 15, 19, 17, 15, 12, 10, 12),
                kickSteps = listOf(0, 4, 8, 12),
                snareSteps = listOf(4, 12),
                hatSteps = listOf(0, 2, 4, 6, 8, 10, 12, 14),
                waveType = 0
            ),
            lyrics = listOf(
                LyricLine(0.0, "Turn the dial past the redline glow"),
                LyricLine(6.0, "Caught inside the neon tornado flow"),
                LyricLine(12.0, "Sub-bass rattling the dashboard chrome"),
                LyricLine(18.0, "Thirty-one bands shaking every zone"),
                LyricLine(24.0, "Spin the deck back — feel the drop collide"),
                LyricLine(30.0, "Lights warp wide on the midnight ride"),
                LyricLine(36.0, "MilkDrop skies in a phosphor green haze"),
                LyricLine(42.0, "NeoRadio burning through the midnight wave")
            )
        ),
        NeoTrack(
            id = "neo_midnight_vfd",
            title = "Midnight VFD Highway",
            artist = "Phosphor Syndicate",
            genre = "Synthwave",
            bpm = 116,
            musicalKey = "F# minor",
            durationSec = 238.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = true,
            synthRecipe = SynthRecipe(
                rootMidi = 42,
                bassPattern = listOf(0, 0, 0, 0, 5, 5, 7, 3),
                leadPattern = listOf(12, -1, 15, 17, 19, 17, 15, 10),
                kickSteps = listOf(0, 4, 8, 12),
                snareSteps = listOf(4, 12),
                hatSteps = listOf(2, 6, 10, 14),
                waveType = 2
            ),
            lyrics = listOf(
                LyricLine(0.0, "Green vacuum glass on the boulevard"),
                LyricLine(7.0, "Chasing tail lights through the rain-slick dark"),
                LyricLine(14.0, "Analog needles dancing in the red"),
                LyricLine(21.0, "Every bassline echoes what you said"),
                LyricLine(28.0, "Crossfade slow into another night"),
                LyricLine(35.0, "Horizon glowing in electric light")
            )
        ),
        NeoTrack(
            id = "neo_808_subquake",
            title = "808 Subquake Trunk Rattler",
            artist = "Bassline Cartel",
            genre = "Hip-Hop / Trap",
            bpm = 140,
            musicalKey = "C minor",
            durationSec = 196.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = false,
            synthRecipe = SynthRecipe(
                rootMidi = 36,
                bassPattern = listOf(0, -1, -1, 0, 3, -1, 7, -1),
                leadPattern = listOf(12, 15, 12, -1, 17, 15, 12, 10),
                kickSteps = listOf(0, 3, 8, 10, 14),
                snareSteps = listOf(4, 12),
                hatSteps = listOf(0, 1, 2, 4, 6, 7, 8, 10, 12, 13, 14, 15),
                waveType = 1
            ),
            lyrics = emptyList() // Intentionally no embedded lyrics so Live AI Audio Transcription shines!
        ),
        NeoTrack(
            id = "neo_acid_laser",
            title = "Acid 303 Laser Tunnel",
            artist = "Winamp Ghosts",
            genre = "Acid Techno",
            bpm = 136,
            musicalKey = "D minor",
            durationSec = 248.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = false,
            synthRecipe = SynthRecipe(
                rootMidi = 38,
                bassPattern = listOf(0, 12, 0, 3, 0, 7, 5, 10),
                leadPattern = listOf(12, 14, 17, 22, 17, 14, 15, 12),
                kickSteps = listOf(0, 4, 8, 12),
                snareSteps = listOf(4, 12),
                hatSteps = listOf(2, 6, 10, 14),
                waveType = 3
            ),
            lyrics = listOf(
                LyricLine(0.0, "Resonance rising through the warehouse floor"),
                LyricLine(8.0, "Three-oh-three screaming at the speaker core"),
                LyricLine(16.0, "Laser beams cutting through the velvet smoke"),
                LyricLine(24.0, "Drop the fader — let the rhythm explode")
            )
        ),
        NeoTrack(
            id = "neo_cyber_chill",
            title = "Neon Rain FM (Lo-Fi Drift)",
            artist = "Tokyo Nightwave",
            genre = "Lo-Fi Chillhop",
            bpm = 92,
            musicalKey = "E minor",
            durationSec = 185.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = true,
            synthRecipe = SynthRecipe(
                rootMidi = 40,
                bassPattern = listOf(0, -1, 3, -1, 5, -1, 7, -1),
                leadPattern = listOf(15, 14, 12, -1, 17, 15, 14, 12),
                kickSteps = listOf(0, 6, 10),
                snareSteps = listOf(4, 12),
                hatSteps = listOf(0, 2, 4, 6, 8, 10, 12, 14),
                waveType = 2
            ),
            lyrics = listOf(
                LyricLine(0.0, "Static hums softly on the late night band"),
                LyricLine(9.0, "Coffee steam rising as the vinyl lands"),
                LyricLine(18.0, "City reflections on the windshield glass"),
                LyricLine(27.0, "Let the midnight frequencies slowly pass")
            )
        ),
        NeoTrack(
            id = "neo_club_overload",
            title = "Hyperdrive Crossfader",
            artist = "Deck A/B Collective",
            genre = "Drum & Bass",
            bpm = 168,
            musicalKey = "G minor",
            durationSec = 205.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = false,
            synthRecipe = SynthRecipe(
                rootMidi = 43,
                bassPattern = listOf(0, 0, -1, 7, 5, -1, 3, 2),
                leadPattern = listOf(19, 17, 15, 12, 15, 17, 19, 22),
                kickSteps = listOf(0, 10),
                snareSteps = listOf(4, 12),
                hatSteps = listOf(0, 2, 4, 6, 8, 10, 12, 14),
                waveType = 0
            ),
            lyrics = emptyList()
        ),
        NeoTrack(
            id = "radio_somafm_groovesalad",
            title = "INTERNET STREAM: Groove Salad",
            artist = "SomaFM Online Stream",
            genre = "Ambient / Chill Stream",
            bpm = 104,
            musicalKey = "IP Stream",
            durationSec = 3600.0,
            sourceType = TrackSourceType.RADIO_STREAM,
            uriString = "https://ice2.somafm.com/groovesalad-128-mp3",
            isFavorite = false,
            lyrics = emptyList()
        ),
        NeoTrack(
            id = "radio_somafm_defcon",
            title = "INTERNET STREAM: DEF CON Electro",
            artist = "SomaFM Online Stream",
            genre = "Cyber / Industrial Stream",
            bpm = 128,
            musicalKey = "IP Stream",
            durationSec = 3600.0,
            sourceType = TrackSourceType.RADIO_STREAM,
            uriString = "https://ice2.somafm.com/defcon-128-mp3",
            isFavorite = false,
            lyrics = emptyList()
        )
    )

    fun initialPlaylists(): List<NeoPlaylist> = listOf(
        NeoPlaylist(
            id = "pl_night_drive",
            name = "Midnight Highway Drive",
            trackIds = listOf("neo_midnight_vfd", "neo_cyber_chill", "neo_tornado_pulse")
        ),
        NeoPlaylist(
            id = "pl_club_rave",
            name = "Club Bass & Acid Set",
            trackIds = listOf("neo_808_subquake", "neo_acid_laser", "neo_club_overload", "neo_tornado_pulse")
        )
    )
}
