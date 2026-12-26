package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.MintAccent
import com.example.ui.theme.NeonBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelLight
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.TextDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarningAmber
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

const val AUTH_LOG_TAG = "NeoRadioAuth"

private val RAW_JWT_PATTERN =
    Regex("eyJ[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}")
private val RAW_TOKEN_KV_PATTERN =
    Regex("(?i)(id_?token|access_?token|refresh_?token|app_?check_?token)\\s*[:=]\\s*[^\\s,;&\"']+")

sealed interface GoogleSignInOutcome {
    data object Success : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Failed(
        val summary: String,
        val diagnostics: String
    ) : GoogleSignInOutcome
}

data class DecodedJwtClaims(
    val aud: String,
    val azp: String,
    val iss: String,
    val expMinusIatSec: Long?,
    val nonceClaimPresent: Boolean
)

data class SigningDigests(
    val sha1: String,
    val sha256: String
)

data class AuthErrorSnapshot(
    val stage: String,
    val exceptionClass: String,
    val errorCode: String,
    val message: String
)

data class CredentialStageResult(
    val claims: DecodedJwtClaims?,
    val error: Throwable?
)

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun isValidWebOAuthClientId(clientId: String): Boolean {
    val trimmed = clientId.trim()
    return trimmed.isNotEmpty() && trimmed.endsWith(".apps.googleusercontent.com")
}

/**
 * Explicit Sign-In button option: uses GetSignInWithGoogleOption with serverClientId and NO nonce.
 * Firebase GoogleAuthProvider.getCredential(idToken, null) cannot validate a nonce-bound ID token.
 */
internal fun buildExplicitSignInWithGoogleOption(webClientId: String): GetSignInWithGoogleOption {
    return GetSignInWithGoogleOption.Builder(webClientId.trim())
        .build()
}

/**
 * Secondary explicit Credential Manager option if GetSignInWithGoogleOption throws NoCredentialException.
 * Explicitly sets filterByAuthorizedAccounts=false, autoSelectEnabled=false, and NO nonce.
 */
internal fun buildExplicitGoogleIdOption(webClientId: String): GetGoogleIdOption {
    return GetGoogleIdOption.Builder()
        .setServerClientId(webClientId.trim())
        .setFilterByAuthorizedAccounts(false)
        .setAutoSelectEnabled(false)
        .build()
}

/**
 * Firebase Auth browser OAuth provider for Google ("google.com").
 * Runs full browser/Custom Tabs OAuth2 through Firebase Auth's redirect handler as a real fallback
 * when Credential Manager returns an invalid credential/token.
 */
internal fun buildGoogleBrowserOAuthProvider(): OAuthProvider {
    return OAuthProvider.newBuilder("google.com")
        .setScopes(listOf("email", "profile"))
        .addCustomParameter("prompt", "select_account")
        .build()
}

internal fun isInvalidTokenOrCredentialError(error: Throwable): Boolean {
    if (error is FirebaseAuthInvalidCredentialsException) return true
    if (error is FirebaseAuthException) {
        val code = error.errorCode.uppercase()
        if (code.contains("INVALID_CREDENTIAL") ||
            code.contains("INVALID_IDP") ||
            code.contains("INVALID_USER_TOKEN") ||
            code.contains("USER_TOKEN_EXPIRED") ||
            code.contains("TOKEN")
        ) {
            return true
        }
    }
    val msg = error.message.orEmpty().lowercase()
    return msg.contains("invalid_idp_response") ||
        msg.contains("invalid credential") ||
        msg.contains("invalid token") ||
        msg.contains("token invalid") ||
        msg.contains("nonce") ||
        msg.contains("audience") ||
        msg.contains("malformed")
}

internal fun isUserCancellationError(error: Throwable): Boolean {
    if (error is GetCredentialCancellationException) return true
    if (error is FirebaseAuthException) {
        val code = error.errorCode.uppercase()
        if (code == "ERROR_WEB_CONTEXT_CANCELED" || code == "ERROR_CANCELED") return true
    }
    val msg = error.message.orEmpty().lowercase()
    return msg.contains("web operation was canceled by the user") ||
        msg.contains("canceled by the user") ||
        msg.contains("cancelled by the user")
}

internal fun shouldFallbackToBrowserOAuth(error: Throwable): Boolean {
    if (isUserCancellationError(error)) return false
    if (error is FirebaseNetworkException) return false
    // Trigger browser OAuth fallback for invalid-credential/token errors as well as
    // Credential Manager / Play Services failures that can be bypassed by web OAuth.
    return isInvalidTokenOrCredentialError(error) ||
        error is GetCredentialException ||
        error is FirebaseAuthException
}

internal fun redactRawTokens(input: String): String {
    var out = RAW_JWT_PATTERN.replace(input, "<REDACTED_JWT>")
    out = RAW_TOKEN_KV_PATTERN.replace(out) { match ->
        "${match.groupValues[1]}=<REDACTED>"
    }
    return out
}

/**
 * Decodes ONLY non-sensitive metadata claims (`aud`, `azp`, `iss`, `exp - iat`, `nonceClaimPresent`)
 * from a Google ID token JWT payload. Never retains, logs, or returns the raw JWT string.
 */
internal fun decodeSafeJwtClaims(idToken: String): DecodedJwtClaims? {
    return try {
        val parts = idToken.split('.')
        if (parts.size < 2) return null
        val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
        val json = JSONObject(String(payloadBytes, StandardCharsets.UTF_8))
        val aud = json.optString("aud", "<missing>").ifBlank { "<missing>" }
        val azp = json.optString("azp", "<missing>").ifBlank { "<missing>" }
        val iss = json.optString("iss", "<missing>").ifBlank { "<missing>" }
        val iat = json.optLong("iat", -1L)
        val exp = json.optLong("exp", -1L)
        val lifetimeSec = if (iat > 0L && exp > 0L) exp - iat else null
        val hasNonce = json.has("nonce") && !json.isNull("nonce") && json.optString("nonce").isNotBlank()
        DecodedJwtClaims(
            aud = aud,
            azp = azp,
            iss = iss,
            expMinusIatSec = lifetimeSec,
            nonceClaimPresent = hasNonce
        )
    } catch (e: Exception) {
        Log.w(AUTH_LOG_TAG, "Failed to decode JWT payload claims: ${e::class.java.simpleName}")
        null
    }
}

private fun digestHex(bytes: ByteArray, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm).digest(bytes)
    return digest.joinToString(":") { b -> "%02X".format(b.toInt() and 0xFF) }
}

@Suppress("DEPRECATION")
fun computeInstalledSigningDigests(context: Context): SigningDigests {
    return try {
        val pm = context.packageManager
        val pkgName = context.packageName
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = pkgInfo.signingInfo
            val sig = if (signingInfo == null) {
                null
            } else if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo.signingCertificateHistory.firstOrNull()
                    ?: signingInfo.apkContentsSigners.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null || certBytes.isEmpty()) {
            SigningDigests(sha1 = "<unavailable>", sha256 = "<unavailable>")
        } else {
            SigningDigests(
                sha1 = digestHex(certBytes, "SHA-1"),
                sha256 = digestHex(certBytes, "SHA-256")
            )
        }
    } catch (e: Exception) {
        SigningDigests(
            sha1 = "<error: ${e::class.java.simpleName}>",
            sha256 = "<error: ${e::class.java.simpleName}>"
        )
    }
}

internal fun snapshotAuthError(stage: String, error: Throwable): AuthErrorSnapshot {
    val code = when (error) {
        is FirebaseAuthException -> error.errorCode.ifBlank { error::class.java.simpleName }
        is FirebaseNetworkException -> "NETWORK_ERROR"
        is GetCredentialException -> error.type.ifBlank { error::class.java.simpleName }
        else -> error::class.java.simpleName
    }
    return AuthErrorSnapshot(
        stage = stage,
        exceptionClass = error::class.java.simpleName,
        errorCode = code,
        message = redactRawTokens(error.message.orEmpty().ifBlank { "<no message>" })
    )
}

internal fun formatAuthDiagnosticsReport(
    appVersion: String,
    packageName: String,
    signingDigests: SigningDigests,
    firebaseProjectId: String,
    firebaseAppId: String,
    webClientIdUsed: String,
    appCheckProbe: AppCheckProbeResult?,
    jwtClaims: DecodedJwtClaims?,
    errors: List<AuthErrorSnapshot>
): String {
    val sb = StringBuilder()
    sb.appendLine("=== NEORADIO AUTH DIAGNOSTICS ===")
    sb.appendLine("appVersion: $appVersion")
    sb.appendLine("packageName: $packageName")
    sb.appendLine("signingSha1: ${signingDigests.sha1}")
    sb.appendLine("signingSha256: ${signingDigests.sha256}")
    sb.appendLine("firebaseProjectId: $firebaseProjectId")
    sb.appendLine("firebaseAppId: $firebaseAppId")
    sb.appendLine("webClientIdUsed: $webClientIdUsed")
    if (appCheckProbe != null) {
        sb.appendLine("appCheck: ${appCheckProbe.provider} | ok=${appCheckProbe.ok} | ${appCheckProbe.detail}")
    } else {
        sb.appendLine("appCheck: $activeAppCheckProviderName | not probed")
    }
    if (jwtClaims != null) {
        sb.appendLine("jwt.aud: ${jwtClaims.aud}")
        sb.appendLine("jwt.azp: ${jwtClaims.azp}")
        sb.appendLine("jwt.iss: ${jwtClaims.iss}")
        sb.appendLine("jwt.expMinusIatSec: ${jwtClaims.expMinusIatSec?.toString() ?: "<missing>"}")
        sb.appendLine("jwt.nonceClaimPresent: ${jwtClaims.nonceClaimPresent}")
    } else {
        sb.appendLine("jwtClaims: <no Google ID token decoded>")
    }
    errors.forEach { err ->
        sb.appendLine("error[${err.stage}]: ${err.exceptionClass} (code=${err.errorCode}) — ${err.message}")
    }
    return redactRawTokens(sb.toString().trim())
}

fun buildDiagnosticsForContext(
    context: Context,
    webClientIdUsed: String,
    appCheckProbe: AppCheckProbeResult?,
    jwtClaims: DecodedJwtClaims?,
    errors: List<AuthErrorSnapshot>
): String {
    val options = runCatching { FirebaseApp.getInstance().options }.getOrNull()
    val projectId = options?.projectId.orEmpty().ifBlank { "<uninitialized>" }
    val appId = options?.applicationId.orEmpty().ifBlank { "<uninitialized>" }
    val digests = computeInstalledSigningDigests(context)
    val report = formatAuthDiagnosticsReport(
        appVersion = "${BuildConfig.VERSION_NAME} (code=${BuildConfig.VERSION_CODE}, debug=${BuildConfig.DEBUG})",
        packageName = context.packageName,
        signingDigests = digests,
        firebaseProjectId = projectId,
        firebaseAppId = appId,
        webClientIdUsed = webClientIdUsed,
        appCheckProbe = appCheckProbe,
        jwtClaims = jwtClaims,
        errors = errors
    )
    Log.e(AUTH_LOG_TAG, report)
    return report
}

/**
 * Core sign-in coordinator with real Firebase Auth browser OAuth fallback (tested directly in unit tests).
 * - Runs Stage 1 (Credential Manager explicit flow).
 * - If Stage 1 fails with an invalid-credential/token error (or non-cancel Credential Manager error),
 *   automatically runs Stage 2 (Firebase Auth browser OAuth).
 * - Never silently falls back to guest mode; on failure returns copyable diagnostics.
 */
internal suspend fun executeGoogleSignInWithFallback(
    runCredentialManagerStage: suspend () -> CredentialStageResult,
    runBrowserOAuthStage: suspend () -> Throwable?,
    buildDiagnostics: (claims: DecodedJwtClaims?, errors: List<AuthErrorSnapshot>) -> String
): GoogleSignInOutcome {
    val stage1 = runCredentialManagerStage()
    val err1 = stage1.error
    if (err1 == null) {
        return GoogleSignInOutcome.Success
    }
    if (isUserCancellationError(err1)) {
        return GoogleSignInOutcome.Cancelled
    }

    val errors = mutableListOf(snapshotAuthError("CredentialManager", err1))

    if (shouldFallbackToBrowserOAuth(err1)) {
        Log.w(
            AUTH_LOG_TAG,
            "Credential Manager failed (${err1::class.java.simpleName}, code=${(err1 as? FirebaseAuthException)?.errorCode}); launching Firebase Auth browser OAuth fallback"
        )
        val err2 = runBrowserOAuthStage()
        if (err2 == null) {
            Log.i(AUTH_LOG_TAG, "Firebase Auth browser OAuth fallback succeeded")
            return GoogleSignInOutcome.Success
        }
        if (isUserCancellationError(err2)) {
            Log.i(AUTH_LOG_TAG, "User canceled Firebase Auth browser OAuth fallback")
            return GoogleSignInOutcome.Cancelled
        }
        errors += snapshotAuthError("BrowserOAuth", err2)
        val diag = buildDiagnostics(stage1.claims, errors)
        return GoogleSignInOutcome.Failed(
            summary = "Google sign-in failed after browser OAuth fallback (${errors.last().errorCode}). Copy diagnostics below or continue as guest.",
            diagnostics = diag
        )
    }

    val diag = buildDiagnostics(stage1.claims, errors)
    return GoogleSignInOutcome.Failed(
        summary = "Google sign-in failed (${errors.first().errorCode}). Copy diagnostics below or continue as guest.",
        diagnostics = diag
    )
}

/**
 * Explicit interactive Google Sign-In flow:
 * 1) Probes & logs App Check status (never the token).
 * 2) Clears FirebaseAuth session & CredentialManager state so no stale credential is reused.
 * 3) Runs explicit GetSignInWithGoogleOption (NO nonce, serverClientId = R.string.default_web_client_id, Activity context).
 * 4) Decodes safe JWT claims (aud/azp/iss/exp-iat) and calls Firebase.auth.signInWithCredential(idToken, null).
 * 5) On invalid-credential/token error, automatically launches Firebase Auth browser OAuth
 *    (`OAuthProvider.newBuilder("google.com")` + `startActivityForSignInWithProvider`).
 * 6) On failure, returns full copyable diagnostics (no silent guest fallback hiding the error).
 */
suspend fun performGoogleSignIn(context: Context): GoogleSignInOutcome {
    val activity = context.findActivity()
    val webClientId = runCatching { context.getString(R.string.default_web_client_id).trim() }.getOrDefault("")
    val appCheckProbe = probeAppCheckTokenStatus()

    if (activity == null) {
        val err = IllegalStateException("Activity context unavailable for Google Sign-In")
        val diag = buildDiagnosticsForContext(
            context = context,
            webClientIdUsed = webClientId,
            appCheckProbe = appCheckProbe,
            jwtClaims = null,
            errors = listOf(snapshotAuthError("PreCheck", err))
        )
        return GoogleSignInOutcome.Failed("Unable to launch sign-in (no Activity context).", diag)
    }
    if (!isValidWebOAuthClientId(webClientId)) {
        val err = IllegalStateException("Invalid default_web_client_id resource: '$webClientId'")
        val diag = buildDiagnosticsForContext(
            context = context,
            webClientIdUsed = webClientId,
            appCheckProbe = appCheckProbe,
            jwtClaims = null,
            errors = listOf(snapshotAuthError("PreCheck", err))
        )
        return GoogleSignInOutcome.Failed("Missing or invalid Web OAuth client ID.", diag)
    }

    val credentialManager = CredentialManager.create(activity)

    // Clear stale Firebase session & cached Credential Manager state before fresh explicit attempt
    runCatching { Firebase.auth.signOut() }.onFailure {
        Log.w(AUTH_LOG_TAG, "Pre-sign-in Firebase.auth.signOut warning: ${it.message}")
    }
    runCatching {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
    }.onFailure {
        Log.w(AUTH_LOG_TAG, "Pre-sign-in clearCredentialState warning: ${it.message}")
    }

    return executeGoogleSignInWithFallback(
        runCredentialManagerStage = {
            var decodedClaims: DecodedJwtClaims? = null
            try {
                val credential: Credential = try {
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(buildExplicitSignInWithGoogleOption(webClientId))
                        .build()
                    credentialManager.getCredential(activity, request).credential
                } catch (noCred: NoCredentialException) {
                    Log.i(AUTH_LOG_TAG, "GetSignInWithGoogleOption returned NoCredentialException; trying explicit GetGoogleIdOption")
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(buildExplicitGoogleIdOption(webClientId))
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                }

                if (credential !is CustomCredential ||
                    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    throw IllegalStateException("Unexpected credential type: ${credential.type}")
                }
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleCred.idToken
                if (idToken.isBlank()) {
                    throw IllegalStateException("Received empty Google ID token")
                }

                decodedClaims = decodeSafeJwtClaims(idToken)
                Log.i(
                    AUTH_LOG_TAG,
                    "Google ID token received: aud=${decodedClaims?.aud}, azp=${decodedClaims?.azp}, iss=${decodedClaims?.iss}, exp-iat=${decodedClaims?.expMinusIatSec}s, noncePresent=${decodedClaims?.nonceClaimPresent}"
                )

                val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
                Firebase.auth.signInWithCredential(firebaseCred).await()
                Log.i(AUTH_LOG_TAG, "Firebase signInWithCredential succeeded")
                CredentialStageResult(claims = decodedClaims, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(
                    AUTH_LOG_TAG,
                    "Stage 1 (Credential Manager) failed: ${e::class.java.simpleName}, code=${(e as? FirebaseAuthException)?.errorCode}, msg=${redactRawTokens(e.message.orEmpty())}"
                )
                CredentialStageResult(claims = decodedClaims, error = e)
            }
        },
        runBrowserOAuthStage = {
            try {
                val auth = Firebase.auth
                val pending = auth.pendingAuthResult
                if (pending != null) {
                    Log.i(AUTH_LOG_TAG, "Resuming existing Firebase pendingAuthResult")
                    pending.await()
                } else {
                    val provider = buildGoogleBrowserOAuthProvider()
                    auth.startActivityForSignInWithProvider(activity, provider).await()
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(
                    AUTH_LOG_TAG,
                    "Stage 2 (Browser OAuth google.com) failed: ${e::class.java.simpleName}, code=${(e as? FirebaseAuthException)?.errorCode}, msg=${redactRawTokens(e.message.orEmpty())}"
                )
                e
            }
        },
        buildDiagnostics = { claims, errors ->
            buildDiagnosticsForContext(
                context = context,
                webClientIdUsed = webClientId,
                appCheckProbe = appCheckProbe,
                jwtClaims = claims,
                errors = errors
            )
        }
    )
}

/**
 * Checks FirebaseAuth.pendingAuthResult on Activity start/resume so a browser OAuth redirect
 * result is never lost if Android recreates MainActivity while the browser tab is open.
 */
fun attachPendingBrowserOAuthListener(
    context: Context,
    onPendingSuccess: () -> Unit,
    onPendingFailure: (summary: String, diagnostics: String) -> Unit
) {
    val pending = runCatching { Firebase.auth.pendingAuthResult }.getOrNull() ?: return
    Log.i(AUTH_LOG_TAG, "Found FirebaseAuth.pendingAuthResult on resume — attaching listener")
    pending
        .addOnSuccessListener {
            Log.i(AUTH_LOG_TAG, "Recovered pending browser OAuth sign-in successfully")
            onPendingSuccess()
        }
        .addOnFailureListener { err ->
            if (isUserCancellationError(err)) {
                Log.i(AUTH_LOG_TAG, "Pending browser OAuth was canceled by user")
                return@addOnFailureListener
            }
            val webClientId = runCatching { context.getString(R.string.default_web_client_id).trim() }.getOrDefault("")
            val snapshot = snapshotAuthError("PendingBrowserOAuth", err)
            val diag = buildDiagnosticsForContext(
                context = context,
                webClientIdUsed = webClientId,
                appCheckProbe = null,
                jwtClaims = null,
                errors = listOf(snapshot)
            )
            onPendingFailure(
                "Pending browser OAuth failed (${snapshot.errorCode}). Copy diagnostics below or continue as guest.",
                diag
            )
        }
}

suspend fun signOutUser(context: Context) {
    withContext(NonCancellable) {
        Firebase.auth.signOut()
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { err ->
            Log.w(AUTH_LOG_TAG, "clearCredentialState warning during signOut", err)
        }
    }
}

@Composable
fun NeoAuthScreen(
    externalErrorSummary: String? = null,
    externalDiagnostics: String? = null,
    onClearExternalDiagnostics: () -> Unit = {},
    onContinueWithoutSignIn: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var diagnosticsReport by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val activeStatus = statusMessage ?: externalErrorSummary
    val activeDiagnostics = diagnosticsReport ?: externalDiagnostics

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianBg, PanelDark, ObsidianBg))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .border(1.dp, NeonBorder, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = PanelLight
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(CyanAccent.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .border(1.dp, CyanAccent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radio,
                        contentDescription = "NeoRadio Logo",
                        tint = CyanAccent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NEORADIO",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("auth_version_label")
                    )
                }

                Text(
                    text = "451-Preset Winamp MilkDrop + AVS + Classic Deck • Real 31-Band EQ & Response Lights • FM/SDR Radio & Free Gemini AI",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = PanelDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "OPTIONAL CLOUD SYNC — ALL FEATURES WORK IN GUEST MODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sign in with Google for optional Firestore backup/sync of your toggles, 31-band EQ, playlists, and Song ID history. Or continue without signing in to use every playback, EQ, visualizer, radio, and AI feature right away.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextDim
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = {
                        if (!isBusy) {
                            scope.launch {
                                isBusy = true
                                statusMessage = null
                                diagnosticsReport = null
                                copiedNotice = null
                                onClearExternalDiagnostics()
                                when (val outcome = performGoogleSignIn(context)) {
                                    GoogleSignInOutcome.Success -> {
                                        isBusy = false
                                    }
                                    GoogleSignInOutcome.Cancelled -> {
                                        isBusy = false
                                        statusMessage = "Sign-in canceled. Tap SIGN IN WITH GOOGLE to try again or continue as guest."
                                    }
                                    is GoogleSignInOutcome.Failed -> {
                                        isBusy = false
                                        statusMessage = outcome.summary
                                        diagnosticsReport = outcome.diagnostics
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianBg
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "SIGN IN WITH GOOGLE",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onContinueWithoutSignIn,
                    border = BorderStroke(1.5.dp, CyanAccent.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("continue_without_sign_in_button")
                ) {
                    Text(
                        text = "CONTINUE WITHOUT SIGNING IN",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                if (activeStatus != null) {
                    Text(
                        text = activeStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningAmber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("auth_status_message")
                    )
                }

                if (!activeDiagnostics.isNullOrBlank()) {
                    Surface(
                        color = ObsidianBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_diagnostics_card")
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
                                    text = "SIGN-IN DIAGNOSTICS (NO RAW TOKENS)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            SelectionContainer {
                                Text(
                                    text = activeDiagnostics,
                                    color = TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.testTag("auth_diagnostics_text")
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("NeoRadio Auth Diagnostics", activeDiagnostics))
                                    copiedNotice = "Diagnostics copied to clipboard."
                                },
                                border = BorderStroke(1.dp, CyanAccent),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanAccent),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("copy_auth_diagnostics_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy diagnostics",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "COPY DIAGNOSTICS",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (copiedNotice != null) {
                                Text(
                                    text = copiedNotice!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintAccent
                                )
                            }
                        }
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = TextDim.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
