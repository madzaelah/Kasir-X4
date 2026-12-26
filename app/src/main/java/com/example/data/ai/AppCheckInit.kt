package com.example.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * App Check selalu memakai reCAPTCHA Enterprise, termasuk build dari repo.
 * APK build repo ditandatangani debug.keystore yang SHA-1-nya sudah terdaftar
 * di Firebase, jadi tokennya dikenali seperti APK asli. Token debug tidak
 * ditanam di source karena repo ini publik dan token seperti itu bisa disalahgunakan.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
        if (resId != 0) {
            val siteKey = context.getString(resId)
            if (siteKey.isNotBlank()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.e(TAG, "recaptcha_site_key resource string is blank.")
            }
        } else {
            Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/** Ambil token App Check sebelum memanggil AI; ulangi sekali dengan token baru bila gagal. */
suspend fun ensureAppCheckToken(): Boolean {
    repeat(2) { attempt ->
        val ok = suspendCancellableCoroutine { cont ->
            FirebaseAppCheck.getInstance().getAppCheckToken(attempt > 0)
                .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                .addOnFailureListener { e ->
                    Log.e(TAG, "App Check token gagal (percobaan ${attempt + 1})", e)
                    if (cont.isActive) cont.resume(false)
                }
        }
        if (ok) return true
    }
    return false
}
