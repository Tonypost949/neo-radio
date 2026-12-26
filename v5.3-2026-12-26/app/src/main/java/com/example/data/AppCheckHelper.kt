package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val appCheckInstalled = AtomicBoolean(false)

@Volatile
var activeAppCheckProviderName: String = "Uninitialized"
    private set

data class AppCheckProbeResult(
    val provider: String,
    val ok: Boolean,
    val detail: String
)

/**
 * Configures FirebaseApp + Firebase App Check ONCE per process before any Firebase Auth,
 * Firestore, or AI Logic calls.
 *
 * Provider selection:
 * - Debug builds: DebugAppCheckProviderFactory (reads optional FIREBASE_APPCHECK_DEBUG_TOKEN extra via commit()).
 * - Release builds (including sideloaded APKs where Play Integrity fails app recognition):
 *   RecaptchaAppCheckProviderFactory using the bundled `recaptcha_site_key` resource.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(DEBUG_TOKEN_EXTRA) else null
        if (!appCheckInstalled.compareAndSet(false, true) && debugToken.isNullOrEmpty()) {
            Log.d(TAG, "App Check already installed ($activeAppCheckProviderName); skipping duplicate install.")
            return
        }

        if (BuildConfig.DEBUG) {
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            activeAppCheckProviderName = "DebugAppCheckProviderFactory"
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    activeAppCheckProviderName = "RecaptchaAppCheckProviderFactory"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for sideloaded/release build.")
                } else {
                    activeAppCheckProviderName = "None (blank recaptcha_site_key)"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                activeAppCheckProviderName = "None (missing recaptcha_site_key)"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        activeAppCheckProviderName = "InitError (${e::class.java.simpleName})"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Fetches App Check token status before sign-in to surface attestation issues in Logcat/diagnostics.
 * Logs ONLY success/failure metadata — NEVER logs or returns the raw App Check token.
 * Bounded by a short timeout so a failing App Check provider can never block or poison Auth sign-in.
 */
suspend fun probeAppCheckTokenStatus(timeoutMs: Long = 4_000L): AppCheckProbeResult {
    val provider = activeAppCheckProviderName
    return try {
        val result = withTimeout(timeoutMs) {
            FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
        }
        val ttlSec = ((result.expireTimeMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        val hasToken = result.token.isNotBlank()
        val detail = if (hasToken) "token acquired (ttl~${ttlSec}s)" else "empty token"
        Log.i(AUTH_LOG_TAG, "AppCheck probe: ok=$hasToken provider=$provider ($detail)")
        AppCheckProbeResult(provider = provider, ok = hasToken, detail = detail)
    } catch (e: TimeoutCancellationException) {
        val detail = "timed out after ${timeoutMs}ms"
        Log.w(AUTH_LOG_TAG, "AppCheck probe: failed provider=$provider ($detail)")
        AppCheckProbeResult(provider = provider, ok = false, detail = detail)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val detail = "${e::class.java.simpleName}: ${e.message.orEmpty().take(160)}"
        Log.w(AUTH_LOG_TAG, "AppCheck probe: failed provider=$provider ($detail)")
        AppCheckProbeResult(provider = provider, ok = false, detail = detail)
    }
}
