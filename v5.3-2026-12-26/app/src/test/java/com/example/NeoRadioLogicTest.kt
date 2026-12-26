package com.example

import android.app.Application
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppCheckProbeResult
import com.example.data.AuthErrorSnapshot
import com.example.data.CredentialStageResult
import com.example.data.GoogleSignInOutcome
import com.example.data.LocalToggleStore
import com.example.data.NeoPlaylist
import com.example.data.SigningDigests
import com.example.data.buildExplicitGoogleIdOption
import com.example.data.buildExplicitSignInWithGoogleOption
import com.example.data.buildGoogleBrowserOAuthProvider
import com.example.data.decodeSafeJwtClaims
import com.example.data.executeGoogleSignInWithFallback
import com.example.data.formatAuthDiagnosticsReport
import com.example.data.isInvalidTokenOrCredentialError
import com.example.data.isValidWebOAuthClientId
import com.example.data.shouldFallbackToBrowserOAuth
import com.example.data.snapshotAuthError
import com.example.data.translationLanguageCode
import com.example.viewmodel.NeoRadioViewModel
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import java.nio.charset.StandardCharsets
import java.util.Base64
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NeoRadioLogicTest {

    @Test
    fun buildConfig_versionIs53AndHigherCode() {
        assertEquals("5.3", BuildConfig.VERSION_NAME)
        assertEquals(53, BuildConfig.VERSION_CODE)
    }

    @Test
    fun webOAuthClientId_matchesGoogleServicesWebClient() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val clientId = app.getString(R.string.default_web_client_id)
        assertTrue("Expected valid Google Web OAuth client ID", isValidWebOAuthClientId(clientId))
        assertEquals(
            "119890365357-jjs6fa669481b4r6gig9oofma2l4n68m.apps.googleusercontent.com",
            clientId
        )
    }

    @Test
    fun googleSignInRequestBuilders_haveNoNonceAndExplicitSettings() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(app)
        }
        val webClientId = "119890365357-jjs6fa669481b4r6gig9oofma2l4n68m.apps.googleusercontent.com"

        val explicitButtonOpt = buildExplicitSignInWithGoogleOption(webClientId)
        assertEquals(webClientId, explicitButtonOpt.serverClientId)
        assertNull("GetSignInWithGoogleOption MUST NOT set a nonce", explicitButtonOpt.nonce)

        val fallbackGoogleIdOpt = buildExplicitGoogleIdOption(webClientId)
        assertEquals(webClientId, fallbackGoogleIdOpt.serverClientId)
        assertNull("GetGoogleIdOption MUST NOT set a nonce", fallbackGoogleIdOpt.nonce)
        assertFalse("filterByAuthorizedAccounts must be false", fallbackGoogleIdOpt.filterByAuthorizedAccounts)
        assertFalse("autoSelectEnabled must be false", fallbackGoogleIdOpt.autoSelectEnabled)

        val browserProvider = buildGoogleBrowserOAuthProvider()
        assertEquals("google.com", browserProvider.providerId)
    }

    @Test
    fun invalidCredentialError_triggersBrowserOAuthFallbackNotGuest() = runTest {
        val invalidCredErr = FirebaseAuthInvalidCredentialsException(
            "ERROR_INVALID_CREDENTIAL",
            "The supplied auth credential is incorrect, malformed or has expired (accept token invalid)"
        )
        assertTrue(isInvalidTokenOrCredentialError(invalidCredErr))
        assertTrue(shouldFallbackToBrowserOAuth(invalidCredErr))

        // Case 1: Invalid credential triggers Browser OAuth fallback and succeeds
        var browserFallbackInvoked = false
        val successOutcome = executeGoogleSignInWithFallback(
            runCredentialManagerStage = { CredentialStageResult(claims = null, error = invalidCredErr) },
            runBrowserOAuthStage = {
                browserFallbackInvoked = true
                null
            },
            buildDiagnostics = { _, _ -> "unused" }
        )
        assertTrue("Browser OAuth fallback MUST be triggered on invalid credential", browserFallbackInvoked)
        assertEquals(GoogleSignInOutcome.Success, successOutcome)

        // Case 2: Both Credential Manager and Browser OAuth fail -> returns Failed with diagnostics (NOT silent guest)
        var browserFallbackInvokedAgain = false
        val failedOutcome = executeGoogleSignInWithFallback(
            runCredentialManagerStage = { CredentialStageResult(claims = null, error = invalidCredErr) },
            runBrowserOAuthStage = {
                browserFallbackInvokedAgain = true
                IllegalStateException("Browser OAuth redirect failed")
            },
            buildDiagnostics = { _, errors ->
                errors.joinToString("|") { "${it.stage}:${it.errorCode}" }
            }
        )
        assertTrue(browserFallbackInvokedAgain)
        assertTrue(failedOutcome is GoogleSignInOutcome.Failed)
        val failed = failedOutcome as GoogleSignInOutcome.Failed
        assertTrue(failed.diagnostics.contains("CredentialManager:ERROR_INVALID_CREDENTIAL"))
        assertTrue(failed.diagnostics.contains("BrowserOAuth:IllegalStateException"))

        // Case 3: User cancellation does NOT launch Browser OAuth
        var browserCalledOnCancel = false
        val cancelOutcome = executeGoogleSignInWithFallback(
            runCredentialManagerStage = {
                CredentialStageResult(claims = null, error = GetCredentialCancellationException("Canceled"))
            },
            runBrowserOAuthStage = {
                browserCalledOnCancel = true
                null
            },
            buildDiagnostics = { _, _ -> "unused" }
        )
        assertFalse(browserCalledOnCancel)
        assertEquals(GoogleSignInOutcome.Cancelled, cancelOutcome)
    }

    @Test
    fun diagnosticsRedaction_decodesJwtClaimsWithoutLeakingRawToken() {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray(StandardCharsets.UTF_8))
        val payloadJson = """{
            "aud":"119890365357-jjs6fa669481b4r6gig9oofma2l4n68m.apps.googleusercontent.com",
            "azp":"119890365357-igg4ssf268eonv0m163n9sptsnknbg07.apps.googleusercontent.com",
            "iss":"https://accounts.google.com",
            "iat":1700000000,
            "exp":1700003600
        }"""
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payloadJson.toByteArray(StandardCharsets.UTF_8))
        val fakeSignature = "SENSITIVE_RAW_SIGNATURE_SHOULD_NEVER_APPEAR_987654321"
        val rawJwt = "$header.$payload.$fakeSignature"

        val claims = decodeSafeJwtClaims(rawJwt)
        assertNotNull(claims)
        assertEquals("119890365357-jjs6fa669481b4r6gig9oofma2l4n68m.apps.googleusercontent.com", claims!!.aud)
        assertEquals("119890365357-igg4ssf268eonv0m163n9sptsnknbg07.apps.googleusercontent.com", claims.azp)
        assertEquals("https://accounts.google.com", claims.iss)
        assertEquals(3600L, claims.expMinusIatSec)
        assertFalse(claims.nonceClaimPresent)

        val leakyError = FirebaseAuthInvalidCredentialsException(
            "ERROR_INVALID_CREDENTIAL",
            "Rejected token $rawJwt with id_token=SUPER_SECRET_INLINE_TOKEN"
        )
        val snapshot: AuthErrorSnapshot = snapshotAuthError("CredentialManager", leakyError)

        val report = formatAuthDiagnosticsReport(
            appVersion = "5.3 (code=53, debug=false)",
            packageName = "com.aistudio.neoradio.vxkmpq",
            signingDigests = SigningDigests(
                sha1 = "1C:42:B0:89:BB:E4:C6:F1:B2:47:FD:0E:D5:06:88:BE:E5:26:F6:86",
                sha256 = "C4:82:E7:AB:6C:63:2D:A4:13:2B:44:F5:C1:46:74:B2:3E:04:E8:B4:FF:50:F5:02:F1:04:AD:DE:97:BB:5D:51"
            ),
            firebaseProjectId = "gen-lang-client-0306650708",
            firebaseAppId = "1:119890365357:android:bb706ddba1f0e05349af24",
            webClientIdUsed = "119890365357-jjs6fa669481b4r6gig9oofma2l4n68m.apps.googleusercontent.com",
            appCheckProbe = AppCheckProbeResult("RecaptchaAppCheckProviderFactory", true, "token acquired"),
            jwtClaims = claims,
            errors = listOf(snapshot)
        )

        // Required diagnostic fields present
        assertTrue(report.contains("5.3"))
        assertTrue(report.contains("com.aistudio.neoradio.vxkmpq"))
        assertTrue(report.contains("1C:42:B0:89:BB:E4:C6:F1:B2:47:FD:0E:D5:06:88:BE:E5:26:F6:86"))
        assertTrue(report.contains("gen-lang-client-0306650708"))
        assertTrue(report.contains("jwt.aud: 119890365357-jjs6fa669481b4r6gig9oofma2l4n68m.apps.googleusercontent.com"))
        assertTrue(report.contains("jwt.azp: 119890365357-igg4ssf268eonv0m163n9sptsnknbg07.apps.googleusercontent.com"))
        assertTrue(report.contains("jwt.iss: https://accounts.google.com"))
        assertTrue(report.contains("jwt.expMinusIatSec: 3600"))
        assertTrue(report.contains("ERROR_INVALID_CREDENTIAL"))

        // Strict redaction: NO raw JWT or inline secret token may appear
        assertFalse("Raw JWT must NEVER appear in diagnostics", report.contains(rawJwt))
        assertFalse("Raw JWT signature must NEVER appear in diagnostics", report.contains(fakeSignature))
        assertFalse("Inline id_token secret must NEVER appear in diagnostics", report.contains("SUPER_SECRET_INLINE_TOKEN"))
        assertTrue(report.contains("<REDACTED_JWT>"))
        assertTrue(report.contains("id_token=<REDACTED>"))
    }

    @Test
    fun localToggleStore_persistsGuestChoiceFavoritesAndPlaylists() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store1 = LocalToggleStore(app)
        store1.saveGuestModeEnabled(true)
        store1.saveFavoriteTrackIds(setOf("trk_tornado", "trk_sunset"))
        val customPlaylists = listOf(
            NeoPlaylist("pl_test", "Road Trip Mix", listOf("trk_tornado", "trk_sunset"))
        )
        store1.savePlaylists(customPlaylists)

        val store2 = LocalToggleStore(app)
        assertTrue(store2.loadGuestModeEnabled())
        assertEquals(setOf("trk_tornado", "trk_sunset"), store2.loadFavoriteTrackIds())
        val loadedPlaylists = store2.loadPlaylists()
        assertNotNull(loadedPlaylists)
        assertEquals(1, loadedPlaylists!!.size)
        assertEquals("Road Trip Mix", loadedPlaylists[0].name)
        assertEquals(listOf("trk_tornado", "trk_sunset"), loadedPlaylists[0].trackIds)
    }

    @Test
    fun guestModeViewModel_deckBPlayAndSyncAndPlaylistNavigationWork() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = NeoRadioViewModel(
            app = app,
            uid = null,
            userName = "Guest (Offline)",
            userEmail = ""
        )

        val initial = vm.uiState.value
        assertTrue(initial.isGuestMode)
        assertNotNull(initial.deckA.track)
        assertNotNull(initial.deckB.track)

        // Deck B PLAY directly starts Deck B and makes it audible via crossfader
        vm.togglePlayDeck(1)
        val afterDeckBPlay = vm.uiState.value
        assertTrue("Deck B must start playing when PLAY tapped", afterDeckBPlay.deckB.isPlaying)
        assertTrue("Crossfader must make Deck B audible", afterDeckBPlay.crossfader >= 0f)

        // Deck B BPM/Phase SYNC matches Deck A BPM
        val expectedBpm = afterDeckBPlay.deckA.track!!.bpm
        vm.syncDeckBToDeckA()
        val afterSync = vm.uiState.value
        assertEquals(expectedBpm, afterSync.deckB.syncedBpm)
        assertTrue(afterSync.toastBanner.orEmpty().contains("$expectedBpm BPM"))

        // Playlist playback + Next/Previous stay inside the active playlist
        val playlist = afterSync.playlists.first { it.trackIds.size >= 2 }
        vm.playPlaylist(playlist.id)
        val afterPlPlay = vm.uiState.value
        assertEquals(playlist.id, afterPlPlay.selectedPlaylistId)
        assertEquals(playlist.trackIds[0], afterPlPlay.deckA.track?.id)
        assertTrue(afterPlPlay.deckA.isPlaying)

        vm.playNextOnActiveDeck()
        assertEquals(playlist.trackIds[1], vm.uiState.value.deckA.track?.id)

        vm.playPreviousOnActiveDeck()
        assertEquals(playlist.trackIds[0], vm.uiState.value.deckA.track?.id)

        // Pocket Lock button always opens lock screen even if lockScreenDisplayOn was OFF
        vm.toggleLockScreenDisplay() // turn OFF
        assertFalse(vm.uiState.value.toggles.lockScreenDisplayOn)
        vm.setPocketLockOpen(true)
        assertTrue(vm.uiState.value.toggles.lockScreenDisplayOn)
        assertTrue(vm.uiState.value.isPocketLockOpen)

        // Random Jump visibly changes visualizer state and sets toast feedback
        vm.jumpToRandomVisualizer(showToast = true)
        assertTrue(vm.uiState.value.toastBanner.orEmpty().contains("RANDOM JUMP"))

        // Guest mode is NOT blocked from Translate or Song ID by a sign-in gate
        assertEquals("ES", translationLanguageCode("Spanish"))
        vm.identifyCurrentSong()
        val songIdMsg = vm.uiState.value.radioState.songIdMessage.orEmpty()
        assertFalse(
            "Guest Song ID must not show sign-in-required gate: $songIdMsg",
            songIdMsg.contains("Sign in with Google", ignoreCase = true)
        )
    }
}
