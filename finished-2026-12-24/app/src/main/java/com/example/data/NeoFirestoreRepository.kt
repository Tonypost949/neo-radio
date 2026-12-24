package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

enum class FirestoreOperation {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET
}

@Keep
@IgnoreExtraProperties
data class UserSettingsDto(
    val userId: String = "",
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
    val repeatOn: Boolean = true,
    val eqPreset: String = EqPreset.CLUB.name,
    val eqBands31: List<Double> = List(31) { 0.0 },
    val visualizerPresetId: String = "classic:TORNADO_VORTEX",
    val radioSource: String = RadioSource.INTERNET_STREAM.name,
    val radioFreqMhz: Double = 101.1,
    val rtlTcpHost: String = "192.168.1.100",
    val rtlTcpPort: Int = 1234,
    val translationLanguage: String = "Off",
    val lastArchiveId: String = "init",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BackupArchiveDto(
    val userId: String = "",
    val reason: String = "",
    val summary: String = "",
    val eqPreset: String = EqPreset.FLAT.name,
    val eqBands31: List<Double> = List(31) { 0.0 },
    val toggleSnapshot: Map<String, Boolean> = emptyMap(),
    val playlistCount: Int = 0,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlaylistDto(
    val userId: String = "",
    val name: String = "",
    val trackIds: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SongHistoryDto(
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val sourceLabel: String = "",
    val frequencyMhz: Double = 0.0,
    val confidence: String = "Medium",
    val createdAt: Timestamp? = null
)

/**
 * Cloud Firestore repository bound to the provisioned named database
 * (`R.string.firestore_database_id`). Enforces the Backup/Archive-First Rule:
 * every settings/playlist sync creates an immutable timestamped archive in
 * `users/{uid}/archives/{archiveId}` BEFORE updating live documents.
 */
class NeoFirestoreRepository(
    context: Context,
    private val uid: String
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    private fun settingsDoc() = db.collection("users").document(uid)
        .collection("settings").document(SETTINGS_DOC_ID)

    private fun archivesCol() = db.collection("users").document(uid)
        .collection("archives")

    private fun playlistsCol() = db.collection("users").document(uid)
        .collection("playlists")

    private fun songHistoryCol() = db.collection("users").document(uid)
        .collection("songHistory")

    fun handleFirestoreError(
        error: Throwable,
        operation: FirestoreOperation,
        path: String
    ): IllegalStateException {
        val code = (error as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"
        val currentUid = Firebase.auth.currentUser?.uid ?: "signed-out"
        val structured = "FirestoreError(op=${operation.name}, path=$path, code=$code, uid=$currentUid, msg=${error.message})"
        Log.e(TAG, structured, error)
        return IllegalStateException("Cloud sync failed ($code): ${error.message ?: "Check network & sign-in"}")
    }

    fun observeSettings(): Flow<Result<UserSettingsDto?>> = callbackFlow {
        val path = "users/$uid/settings/$SETTINGS_DOC_ID"
        val reg = settingsDoc().addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(Result.failure(handleFirestoreError(error, FirestoreOperation.GET, path)))
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(Result.success(null))
                return@addSnapshotListener
            }
            val dto = snapshot.toObject(UserSettingsDto::class.java)
            trySend(Result.success(dto))
        }
        awaitClose { reg.remove() }
    }

    fun observeArchives(): Flow<Result<List<BackupArchiveRecord>>> = callbackFlow {
        val path = "users/$uid/archives"
        val reg = archivesCol()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(25)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(handleFirestoreError(error, FirestoreOperation.LIST, path)))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    val dto = doc.toObject(BackupArchiveDto::class.java) ?: return@mapNotNull null
                    val ts = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    BackupArchiveRecord(
                        id = doc.id,
                        reason = dto.reason,
                        summary = dto.summary,
                        eqPreset = dto.eqPreset,
                        playlistCount = dto.playlistCount,
                        createdAtMs = ts?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }.orEmpty()
                trySend(Result.success(items))
            }
        awaitClose { reg.remove() }
    }

    fun observePlaylists(): Flow<Result<List<NeoPlaylist>>> = callbackFlow {
        val path = "users/$uid/playlists"
        val reg = playlistsCol()
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(handleFirestoreError(error, FirestoreOperation.LIST, path)))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val dto = doc.toObject(PlaylistDto::class.java) ?: return@mapNotNull null
                    NeoPlaylist(
                        id = doc.id,
                        name = dto.name,
                        trackIds = dto.trackIds
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { reg.remove() }
    }

    fun observeSongHistory(): Flow<Result<List<SongHistoryRecord>>> = callbackFlow {
        val path = "users/$uid/songHistory"
        val reg = songHistoryCol()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(Result.failure(handleFirestoreError(error, FirestoreOperation.LIST, path)))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val dto = doc.toObject(SongHistoryDto::class.java) ?: return@mapNotNull null
                    val ts = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    SongHistoryRecord(
                        id = doc.id,
                        title = dto.title,
                        artist = dto.artist,
                        sourceLabel = dto.sourceLabel,
                        frequencyMhz = dto.frequencyMhz,
                        confidence = dto.confidence,
                        createdAtMs = ts?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }.orEmpty()
                trySend(Result.success(list))
            }
        awaitClose { reg.remove() }
    }

    /**
     * Mandatory Backup/Archive-First Sync:
     * 1) Writes an immutable archive document in `users/{uid}/archives/{archiveId}`.
     * 2) Only AFTER the archive succeeds does it create or update `users/{uid}/settings/current`
     *    (referencing `lastArchiveId`) and sync user playlists.
     */
    suspend fun syncWithBackupArchive(
        reason: String,
        toggles: FeatureToggles,
        eqPreset: EqPreset,
        eqBands31: List<Float>,
        visualizerPresetId: String,
        radioSource: RadioSource,
        radioFreqMhz: Double,
        rtlTcpHost: String,
        rtlTcpPort: Int,
        translationLanguage: String,
        playlists: List<NeoPlaylist>
    ): Result<String> {
        val archiveId = "arch_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val safeBands = if (eqBands31.size == 31) eqBands31.map { it.toDouble() } else List(31) { 0.0 }
        val safeFreq = radioFreqMhz.coerceIn(50.0, 200.0)
        val safePort = rtlTcpPort.coerceIn(1, 65535)
        val safePresetId = visualizerPresetId.ifBlank { "classic:TORNADO_VORTEX" }.take(200)
        val safeLang = translationLanguage.ifBlank { "Off" }.take(40)
        val safeHost = rtlTcpHost.trim().take(128)

        val toggleMap = mapOf(
            "visualizerOn" to toggles.visualizerOn,
            "randomCycleOn" to toggles.randomCycleOn,
            "lyricsOn" to toggles.lyricsOn,
            "beatResponseOn" to toggles.beatResponseOn,
            "responseLightsOn" to toggles.responseLightsOn,
            "eqEnabled" to toggles.eqEnabled,
            "autoTuneEqOn" to toggles.autoTuneEqOn,
            "radioModeOn" to toggles.radioModeOn,
            "songIdOn" to toggles.songIdOn,
            "lockScreenDisplayOn" to toggles.lockScreenDisplayOn,
            "shuffleOn" to toggles.shuffleOn,
            "repeatOn" to toggles.repeatOn
        )

        val archivePayload = mapOf(
            "userId" to uid,
            "reason" to reason.ifBlank { "Manual backup sync" }.take(120),
            "summary" to "EQ=${eqPreset.label}, Viz=$safePresetId, Radio=${radioSource.shortLabel} ${"%.1f".format(safeFreq)}MHz, Playlists=${playlists.size}".take(500),
            "eqPreset" to eqPreset.name.take(32),
            "eqBands31" to safeBands,
            "toggleSnapshot" to toggleMap,
            "playlistCount" to playlists.size.coerceIn(0, 500),
            "createdAt" to FieldValue.serverTimestamp()
        )

        val archivePath = "users/$uid/archives/$archiveId"
        return try {
            // STEP 1: Immutable backup archive MUST succeed first
            archivesCol().document(archiveId).set(archivePayload).await()

            // STEP 2: Create or update settings referencing this archiveId
            val settingsPath = "users/$uid/settings/$SETTINGS_DOC_ID"
            val existing = settingsDoc().get().await()
            if (!existing.exists()) {
                val createSettings = mapOf(
                    "userId" to uid,
                    "visualizerOn" to toggles.visualizerOn,
                    "randomCycleOn" to toggles.randomCycleOn,
                    "lyricsOn" to toggles.lyricsOn,
                    "beatResponseOn" to toggles.beatResponseOn,
                    "responseLightsOn" to toggles.responseLightsOn,
                    "eqEnabled" to toggles.eqEnabled,
                    "autoTuneEqOn" to toggles.autoTuneEqOn,
                    "radioModeOn" to toggles.radioModeOn,
                    "songIdOn" to toggles.songIdOn,
                    "lockScreenDisplayOn" to toggles.lockScreenDisplayOn,
                    "shuffleOn" to toggles.shuffleOn,
                    "repeatOn" to toggles.repeatOn,
                    "eqPreset" to eqPreset.name.take(32),
                    "eqBands31" to safeBands,
                    "visualizerPresetId" to safePresetId,
                    "radioSource" to radioSource.name.take(40),
                    "radioFreqMhz" to safeFreq,
                    "rtlTcpHost" to safeHost,
                    "rtlTcpPort" to safePort,
                    "translationLanguage" to safeLang,
                    "lastArchiveId" to archiveId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                settingsDoc().set(createSettings).await()
            } else {
                val updateSettings = mapOf(
                    "visualizerOn" to toggles.visualizerOn,
                    "randomCycleOn" to toggles.randomCycleOn,
                    "lyricsOn" to toggles.lyricsOn,
                    "beatResponseOn" to toggles.beatResponseOn,
                    "responseLightsOn" to toggles.responseLightsOn,
                    "eqEnabled" to toggles.eqEnabled,
                    "autoTuneEqOn" to toggles.autoTuneEqOn,
                    "radioModeOn" to toggles.radioModeOn,
                    "songIdOn" to toggles.songIdOn,
                    "lockScreenDisplayOn" to toggles.lockScreenDisplayOn,
                    "shuffleOn" to toggles.shuffleOn,
                    "repeatOn" to toggles.repeatOn,
                    "eqPreset" to eqPreset.name.take(32),
                    "eqBands31" to safeBands,
                    "visualizerPresetId" to safePresetId,
                    "radioSource" to radioSource.name.take(40),
                    "radioFreqMhz" to safeFreq,
                    "rtlTcpHost" to safeHost,
                    "rtlTcpPort" to safePort,
                    "translationLanguage" to safeLang,
                    "lastArchiveId" to archiveId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                settingsDoc().update(updateSettings).await()
            }

            // STEP 3: Sync playlists cleanly without deleting unarchived copies
            for (playlist in playlists.take(50)) {
                val safeId = sanitizeDocId(playlist.id)
                val pDoc = playlistsCol().document(safeId)
                val pSnap = pDoc.get().await()
                val safeName = playlist.name.ifBlank { "Untitled Playlist" }.take(80)
                val safeTrackIds = playlist.trackIds.take(200)
                if (!pSnap.exists()) {
                    pDoc.set(
                        mapOf(
                            "userId" to uid,
                            "name" to safeName,
                            "trackIds" to safeTrackIds,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    pDoc.update(
                        mapOf(
                            "name" to safeName,
                            "trackIds" to safeTrackIds,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(archiveId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, FirestoreOperation.CREATE, archivePath))
        }
    }

    suspend fun recordIdentifiedSong(result: IdentifiedSongResult): Result<String> {
        val historyId = "song_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val path = "users/$uid/songHistory/$historyId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "title" to result.title.ifBlank { "Unknown Track" }.take(160),
                "artist" to result.artist.ifBlank { "Unknown Artist" }.take(160),
                "sourceLabel" to result.sourceLabel.ifBlank { "Radio" }.take(80),
                "frequencyMhz" to result.frequencyMhz.coerceIn(0.0, 200.0),
                "confidence" to result.confidence.ifBlank { "Medium" }.take(40),
                "createdAt" to FieldValue.serverTimestamp()
            )
            songHistoryCol().document(historyId).set(payload).await()
            Result.success(historyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, FirestoreOperation.CREATE, path))
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "pl_${UUID.randomUUID().toString().take(8)}" }.take(128)
    }

    companion object {
        private const val TAG = "NeoFirestoreRepo"
        private const val SETTINGS_DOC_ID = "current"
    }
}
