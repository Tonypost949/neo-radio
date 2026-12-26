package com.example.ai

import android.util.Log
import com.example.data.ChatMessage
import com.example.data.IdentifiedSongResult
import com.example.data.LyricLine
import com.example.data.NeoTrack
import com.example.data.SynthRecipe
import com.example.data.TrackScoreCard
import com.example.data.TrackSourceType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "NeoRadioAiRepo"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_BYTES = 19 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class LiveTranscriptResult(
    val originalText: String,
    val translatedText: String?
)

/**
 * 100% Free-Tier Firebase AI Logic Repository (zero paid models, zero external API keys).
 * Uses `gemini-4-hydrogen` (primary) and `gemini-3.5-flash-lite` (fallback) for:
 * - Live audio lyric transcription + simultaneous translation
 * - Shazam-style Radio Song Identification (no downloading; live audio clip recognition + lyrics)
 * - Google Search grounded music research & live DJ trivia (`Tool.googleSearch()`)
 * - Streaming AI DJ Chat & Voice Conversations
 * - Audio file transcription, Playable Song Lab, Mix Scorer, and Document Analyzer
 */
class NeoRadioAiRepository {

    private fun createGeneralModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null,
        enableGoogleSearch: Boolean = false
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = if (enableGoogleSearch) listOf(Tool.googleSearch()) else null,
        systemInstruction = systemInstructionText?.let { content { text(it) } }
    )

    private val primaryGeneralModel by lazy {
        createGeneralModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackGeneralModel by lazy {
        createGeneralModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val searchGroundedPrimaryModel by lazy {
        createGeneralModel(
            modelName = PRIMARY_MODEL_NAME,
            level = ThinkingLevel.LOW,
            enableGoogleSearch = true
        )
    }

    private val djSystemInstruction = """
        You are NEO AI, an expert pro DJ, audio mastering engineer, FM/SDR radio specialist, and music historian built into NeoRadio.
        Keep answers punchy, practical, and energetic for a driver or DJ at the decks.
        Give specific BPM, harmonic key, 31-band EQ tips, transition advice (Hard Drop, Vinyl Kickback, Beat Blend), and music facts.
    """.trimIndent()

    private val primaryDjModel by lazy {
        createGeneralModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, djSystemInstruction, enableGoogleSearch = true)
    }

    private val fallbackDjModel by lazy {
        createGeneralModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, djSystemInstruction, enableGoogleSearch = false)
    }

    // Fast structured JSON model for live 5-second audio lyric transcription
    private val liveTranscriptionSchema = Schema.obj(
        properties = mapOf(
            "heardSpeechOrLyrics" to Schema.boolean(description = "True if human vocals, singing, or spoken words were heard"),
            "transcript" to Schema.string(description = "Exact transcribed lyrics or speech heard in the audio clip"),
            "translation" to Schema.string(description = "Translation into target language if requested, else empty string")
        )
    )

    private fun transcriptionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = liveTranscriptionSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val fallbackTranscribeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = transcriptionConfig(ThinkingLevel.MINIMAL)
        )
    }

    // Structured JSON schema for Shazam-style Song Identification from live radio/audio clip
    private val songIdSchema = Schema.obj(
        properties = mapOf(
            "identified" to Schema.boolean(description = "True if song title and artist were recognized with reasonable confidence"),
            "title" to Schema.string(description = "Identified song title, or descriptive label if instrumental/unrecognized"),
            "artist" to Schema.string(description = "Identified artist name, or 'Unknown Artist'"),
            "album" to Schema.string(description = "Album or release name if known, else empty"),
            "confidence" to Schema.enumeration(values = listOf("High", "Medium", "Low")),
            "heardCaption" to Schema.string(description = "Exact vocals/lyrics or radio announcer speech transcribed from the clip"),
            "lyricsLines" to Schema.array(
                items = Schema.string(),
                description = "Up to 8 short caption/lyric lines heard or associated with the current chorus section (do not fabricate if unknown; put heard vocals)"
            )
        )
    )

    private fun songIdConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = songIdSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primarySongIdModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL_NAME, songIdConfig(ThinkingLevel.LOW))
    }

    private val fallbackSongIdModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL_NAME, songIdConfig(ThinkingLevel.MINIMAL))
    }

    // Structured JSON schema for DJ track scoring & transition decisions
    private val scoreSchema = Schema.obj(
        properties = mapOf(
            "scores" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "trackId" to Schema.string(),
                        "trackTitle" to Schema.string(),
                        "energyScore" to Schema.integer(description = "0 to 100 energy rating"),
                        "mixFitScore" to Schema.integer(description = "0 to 100 harmonic & BPM mix compatibility with current deck"),
                        "moodTag" to Schema.string(description = "Short 1-2 word vibe tag"),
                        "recommendedTransition" to Schema.enumeration(
                            values = listOf("HARD DROP", "VINYL KICKBACK", "BEAT BLEND")
                        ),
                        "reason" to Schema.string(description = "Concise one-line DJ mixing note")
                    )
                )
            )
        )
    )

    private fun scoreConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scoreSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryScoreModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL_NAME, scoreConfig(ThinkingLevel.LOW))
    }

    private val fallbackScoreModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL_NAME, scoreConfig(ThinkingLevel.MINIMAL))
    }

    // Structured JSON schema for AI Music / Song + Synth Groove + Timestamped Lyrics generation
    private val songBlueprintSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy track title"),
            "artist" to Schema.string(description = "Artist or producer alias"),
            "genre" to Schema.string(description = "Musical genre"),
            "bpm" to Schema.integer(description = "Tempo between 75 and 175 BPM"),
            "musicalKey" to Schema.string(description = "Musical key like A minor"),
            "rootMidi" to Schema.integer(description = "Root MIDI note between 34 and 52"),
            "waveType" to Schema.integer(description = "0=saw, 1=square, 2=FM bell, 3=acid"),
            "bassPattern" to Schema.array(items = Schema.integer(), description = "8 semitone offsets (-1 for rest, 0..12 for note)"),
            "leadPattern" to Schema.array(items = Schema.integer(), description = "8 semitone offsets (-1 for rest, 0..24 for note)"),
            "lyrics" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timeSec" to Schema.double(description = "Timestamp in seconds"),
                        "text" to Schema.string(description = "Single lyric line")
                    )
                ),
                description = "8 to 14 timestamped lyric lines spaced every 4-6 seconds"
            )
        )
    )

    private fun songConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = songBlueprintSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primarySongModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL_NAME, songConfig(ThinkingLevel.LOW))
    }

    private val fallbackSongModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL_NAME, songConfig(ThinkingLevel.MINIMAL))
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryGeneralModel,
        fallback: GenerativeModel = fallbackGeneralModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) && !e.message.orEmpty().contains("search", ignoreCase = true)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient/tool error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Shazam-style Song Identification from a live audio snippet (FM / SDR / External In / Stream).
     * Never downloads copyrighted audio; identifies via Gemini free multimodal audio listening
     * and returns title, artist, confidence, and heard caption/lyric lines.
     */
    suspend fun identifySongFromAudio(
        wavBytes: ByteArray,
        sourceLabel: String,
        frequencyMhz: Double,
        targetLanguage: String
    ): IdentifiedSongResult {
        require(wavBytes.isNotEmpty() && wavBytes.size <= MAX_INLINE_BYTES) {
            "Audio clip is empty or exceeds size limit."
        }
        val prompt = content {
            inlineData(wavBytes, "audio/wav")
            text(
                "Listen carefully to this live radio/music clip from '$sourceLabel'. " +
                    "1) Transcribe any singing, lyrics, or announcer voice you hear into 'heardCaption'. " +
                    "2) If you recognize the exact song from its vocals/lyrics/melody, set identified=true and fill title, artist, album, and confidence (High/Medium/Low). " +
                    "3) If it is an instrumental beat, synth track, static, or unrecognized, be honest: set identified=false, title='Unrecognized / Instrumental Signal', artist='Live Radio Signal', confidence='Low'. " +
                    "4) In 'lyricsLines', provide the transcribed lyric lines heard in this clip (never invent fake lyrics)."
            )
        }

        val jsonStr = runWithFallback(primarySongIdModel, fallbackSongIdModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        val identified = obj.optBoolean("identified", false)
        val title = obj.optString("title", "Live Radio Audio").trim().ifBlank { "Live Radio Audio" }
        val artist = obj.optString("artist", "Unknown Artist").trim().ifBlank { "Unknown Artist" }
        val album = obj.optString("album", "").trim()
        val confidence = obj.optString("confidence", "Low").trim().ifBlank { "Low" }
        val heardCaption = obj.optString("heardCaption", "").trim()

        val rawLines = mutableListOf<String>()
        val arr = obj.optJSONArray("lyricsLines")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val line = arr.optString(i, "").trim()
                if (line.isNotBlank()) rawLines.add(line)
            }
        }
        if (rawLines.isEmpty() && heardCaption.isNotBlank()) {
            rawLines.add(heardCaption)
        }

        var lyricLines = rawLines.mapIndexed { idx, txt ->
            LyricLine(timeSec = idx * 4.0, text = txt, isLiveTranscribed = true)
        }
        if (targetLanguage != "Off" && lyricLines.isNotEmpty()) {
            lyricLines = runCatching { translateLyrics(lyricLines, targetLanguage) }
                .onFailure { err -> Log.w("NeoRadioAi", "Inline Song ID lyrics translation failed", err) }
                .getOrDefault(lyricLines)
        }

        return IdentifiedSongResult(
            identified = identified,
            title = title,
            artist = artist,
            album = album,
            confidence = confidence,
            methodNote = "Free Gemini Multimodal Audio ID (vocals/melody cue recognition — no paid acoustic fingerprint DB, no audio downloads)",
            sourceLabel = sourceLabel,
            frequencyMhz = frequencyMhz,
            lyrics = lyricLines,
            timestampMs = System.currentTimeMillis()
        )
    }

    /**
     * Transcribes a live 5-second WAV audio chunk into live lyrics + optional translation.
     */
    suspend fun transcribeLiveAudioChunk(
        wavBytes: ByteArray,
        targetLanguage: String
    ): LiveTranscriptResult? {
        if (wavBytes.isEmpty() || wavBytes.size > MAX_INLINE_BYTES) return null
        val translateInstruction = if (targetLanguage != "Off") {
            "Also translate the transcribed line naturally into $targetLanguage in the 'translation' field."
        } else {
            "Leave 'translation' as an empty string."
        }
        val promptContent = content {
            inlineData(wavBytes, "audio/wav")
            text(
                "Listen carefully to this audio clip. If you hear singing, rapping, vocals, or spoken words, " +
                    "transcribe the exact words cleanly as live lyrics. If only instrumental music or silence is heard, " +
                    "set heardSpeechOrLyrics to false and transcript to empty string. $translateInstruction"
            )
        }

        val jsonStr = withTimeout(20_000L) {
            val sb = StringBuilder()
            fallbackTranscribeModel.generateContentStream(promptContent).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (jsonStr.isBlank()) return null

        val obj = JSONObject(jsonStr)
        val heard = obj.optBoolean("heardSpeechOrLyrics", false)
        val transcript = obj.optString("transcript", "").trim()
        val translation = obj.optString("translation", "").trim().ifBlank { null }
        if (!heard || transcript.isBlank()) return null
        return LiveTranscriptResult(transcript, translation)
    }

    /**
     * Transcribes a full uploaded audio file (.mp3/.wav/.m4a) into timestamped lyrics.
     */
    suspend fun transcribeFullAudioFile(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguage: String
    ): List<LyricLine> {
        require(audioBytes.size <= MAX_INLINE_BYTES) { "Audio file exceeds 19MB inline limit." }
        val translateNote = if (targetLanguage != "Off") {
            "For each line also include 'translation' in $targetLanguage."
        } else {
            "Leave 'translation' empty."
        }

        val fileLyricsSchema = Schema.obj(
            properties = mapOf(
                "lines" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "timeSec" to Schema.double(),
                            "text" to Schema.string(),
                            "translation" to Schema.string()
                        )
                    )
                )
            )
        )
        val primaryFileModel = Firebase.ai.generativeModel(
            PRIMARY_MODEL_NAME,
            generationConfig {
                responseMimeType = "application/json"
                responseSchema = fileLyricsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallbackFileModel = Firebase.ai.generativeModel(
            FALLBACK_MODEL_NAME,
            generationConfig {
                responseMimeType = "application/json"
                responseSchema = fileLyricsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )

        val prompt = content {
            inlineData(audioBytes, mimeType)
            text("Transcribe all vocals, singing, and spoken lyrics from this audio with accurate start timestamps in seconds. $translateNote")
        }

        val jsonStr = runWithFallback(primaryFileModel, fallbackFileModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val arr = JSONObject(jsonStr).getJSONArray("lines")
        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.getJSONObject(i)
            val txt = item.optString("text", "").trim()
            if (txt.isBlank()) null else LyricLine(
                timeSec = item.optDouble("timeSec", i * 4.0),
                text = txt,
                translatedText = item.optString("translation", "").trim().ifBlank { null },
                isLiveTranscribed = true
            )
        }
    }

    /**
     * Translates a list of existing lyric lines into the selected target language.
     */
    suspend fun translateLyrics(lines: List<LyricLine>, targetLanguage: String): List<LyricLine> {
        if (lines.isEmpty() || targetLanguage == "Off") {
            return lines.map { it.copy(translatedText = null) }
        }
        val translationSchema = Schema.obj(
            properties = mapOf(
                "translations" to Schema.array(items = Schema.string())
            )
        )
        val pModel = Firebase.ai.generativeModel(
            PRIMARY_MODEL_NAME,
            generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fModel = Firebase.ai.generativeModel(
            FALLBACK_MODEL_NAME,
            generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        val numbered = lines.mapIndexed { idx, l -> "${idx + 1}. ${l.text}" }.joinToString("\n")
        val prompt = "Translate each of these ${lines.size} lyric lines naturally into $targetLanguage. Return exactly ${lines.size} strings in order:\n$numbered"

        val jsonStr = runWithFallback(pModel, fModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val arr = JSONObject(jsonStr).getJSONArray("translations")
        return lines.mapIndexed { idx, line ->
            val tr = if (idx < arr.length()) arr.optString(idx, "").trim().ifBlank { null } else null
            line.copy(translatedText = tr)
        }
    }

    /**
     * Multi-turn streaming AI DJ / Music Expert chatbot (with Google Search grounding).
     */
    suspend fun streamDjChat(
        history: List<ChatMessage>,
        userMessage: String,
        nowPlayingSummary: String,
        onChunk: (String) -> Unit
    ): String {
        val sdkHistory: List<Content> = history.filter { !it.isStreaming && it.text.isNotBlank() }.map { msg ->
            content(if (msg.isUser) "user" else "model") { text(msg.text) }
        }
        val contextualMessage = "[Stereo Context: $nowPlayingSummary]\n$userMessage"
        return runWithFallback(primaryDjModel, fallbackDjModel) { model ->
            val chat = model.startChat(history = sdkHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(contextualMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    /**
     * Google Search Grounded Music Research & Semantic Library Match.
     */
    suspend fun streamMusicResearchAndMatch(
        query: String,
        libraryTracks: List<NeoTrack>,
        onChunk: (String) -> Unit
    ): String {
        val trackSummary = libraryTracks.joinToString("\n") {
            "- ${it.title} by ${it.artist} (${it.genre}, ${it.bpm} BPM, ${it.musicalKey})"
        }
        val prompt = """
            You are NeoRadio's Google Search-grounded Music Research & Semantic Discovery engine.
            User query: "$query"
            
            User's NeoRadio Library:
            $trackSummary
            
            Provide:
            1. Up-to-date Google Search facts about the song, artist, FM station, album, tour, or genre asked about.
            2. Best matching tracks from the user's library above with a brief vibe/BPM match reason.
            3. Suggested 31-band EQ curve tips for this style of music.
            Keep formatting clean and scannable for a stereo screen.
        """.trimIndent()

        return runWithFallback(searchGroundedPrimaryModel, fallbackGeneralModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    /**
     * Structured JSON track scoring, categorization, and DJ mix transition decision engine.
     */
    suspend fun scoreTracksForMix(
        currentTrack: NeoTrack?,
        libraryTracks: List<NeoTrack>
    ): List<TrackScoreCard> {
        val currentDesc = currentTrack?.let {
            "${it.title} by ${it.artist} (${it.genre}, ${it.bpm} BPM, ${it.musicalKey})"
        } ?: "Standby (no track loaded)"

        val listDesc = libraryTracks.take(12).joinToString("\n") {
            "id=${it.id} | title=${it.title} | genre=${it.genre} | bpm=${it.bpm} | key=${it.musicalKey}"
        }
        val prompt = """
            Score each track in this NeoRadio library for energy (0-100) and DJ mix compatibility (0-100)
            following the current Live Deck track: $currentDesc.
            Choose the best NeoRadio transition button for each: HARD DROP, VINYL KICKBACK, or BEAT BLEND.
            Tracks:
            $listDesc
        """.trimIndent()

        val jsonStr = runWithFallback(primaryScoreModel, fallbackScoreModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val arr = JSONObject(jsonStr).getJSONArray("scores")
        return (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            TrackScoreCard(
                trackId = obj.optString("trackId", ""),
                trackTitle = obj.optString("trackTitle", "Track"),
                energyScore = obj.optInt("energyScore", 75).coerceIn(0, 100),
                mixFitScore = obj.optInt("mixFitScore", 75).coerceIn(0, 100),
                moodTag = obj.optString("moodTag", "Club"),
                recommendedTransition = obj.optString("recommendedTransition", "BEAT BLEND"),
                reason = obj.optString("reason", "Smooth harmonic match.")
            )
        }.sortedByDescending { it.mixFitScore }
    }

    /**
     * Generates a complete playable NeoRadio Synth Song + Timestamped Lyrics from a text prompt.
     */
    suspend fun generatePlayableAiSong(prompt: String): NeoTrack {
        val fullPrompt = """
            Compose a playable electronic/synth track blueprint for NeoRadio's dual-deck synth engine based on: "$prompt".
            Provide an original title, artist alias, genre, BPM (75-175), musicalKey, rootMidi (34-52),
            waveType (0=saw, 1=square, 2=FM bell, 3=acid), an 8-element bassPattern (semitone offsets 0..12 or -1 for rest),
            an 8-element leadPattern (semitone offsets 0..24 or -1 for rest),
            and 8 to 12 original timestamped lyric lines spaced every 4-6 seconds starting at 0.0.
        """.trimIndent()

        val jsonStr = runWithFallback(primarySongModel, fallbackSongModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(fullPrompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
        val obj = JSONObject(jsonStr)
        val bassArr = obj.optJSONArray("bassPattern")
        val bass = if (bassArr != null && bassArr.length() > 0) {
            (0 until bassArr.length()).map { bassArr.optInt(it, 0).coerceIn(-1, 12) }
        } else listOf(0, 0, 3, -1, 5, 5, 7, 3)

        val leadArr = obj.optJSONArray("leadPattern")
        val lead = if (leadArr != null && leadArr.length() > 0) {
            (0 until leadArr.length()).map { leadArr.optInt(it, 12).coerceIn(-1, 24) }
        } else listOf(12, 15, 19, 17, 15, 12, 10, 12)

        val lyricsArr = obj.optJSONArray("lyrics")
        val lyrics = if (lyricsArr != null) {
            (0 until lyricsArr.length()).mapNotNull { i ->
                val lObj = lyricsArr.getJSONObject(i)
                val txt = lObj.optString("text", "").trim()
                if (txt.isBlank()) null else LyricLine(
                    timeSec = lObj.optDouble("timeSec", i * 5.0),
                    text = txt
                )
            }
        } else emptyList()

        val bpm = obj.optInt("bpm", 124).coerceIn(75, 175)
        val kickSteps = when {
            bpm >= 155 -> listOf(0, 10)
            bpm >= 135 -> listOf(0, 3, 8, 10, 14)
            else -> listOf(0, 4, 8, 12)
        }

        return NeoTrack(
            id = "ai_${UUID.randomUUID().toString().take(8)}",
            title = obj.optString("title", "AI Neon Pulse"),
            artist = obj.optString("artist", "Neo AI Lab"),
            genre = obj.optString("genre", "AI Synth"),
            bpm = bpm,
            musicalKey = obj.optString("musicalKey", "A minor"),
            durationSec = 180.0,
            sourceType = TrackSourceType.SYNTH_GROOVE,
            isFavorite = true,
            synthRecipe = SynthRecipe(
                rootMidi = obj.optInt("rootMidi", 42).coerceIn(34, 52),
                bassPattern = bass,
                leadPattern = lead,
                kickSteps = kickSteps,
                snareSteps = listOf(4, 12),
                hatSteps = listOf(0, 2, 4, 6, 8, 10, 12, 14),
                waveType = obj.optInt("waveType", 0).coerceIn(0, 3)
            ),
            lyrics = lyrics
        )
    }

    /**
     * Analyzes an uploaded document or media file (PDF, TXT, LRC, DOCX, CSV, image) via inlineData.
     */
    suspend fun streamAnalyzeDocument(
        fileBytes: ByteArray,
        mimeType: String,
        fileName: String,
        question: String,
        onChunk: (String) -> Unit
    ): String {
        require(fileBytes.size <= MAX_INLINE_BYTES) { "File exceeds 19MB inline limit." }
        val prompt = content {
            inlineData(fileBytes, mimeType)
            text(
                "Analyze this file ('$fileName'). User request: ${question.ifBlank { "Summarize key points, extract any lyrics, tracklists, BPM/key metadata, or structured notes." }}"
            )
        }
        return runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }
}
