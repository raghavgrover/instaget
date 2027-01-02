package com.instaget.downloader.analytics

import android.app.Application
import android.content.Context
import android.preference.PreferenceManager
import android.telephony.TelephonyManager
import android.util.Log
import com.facebook.FacebookSdk
import com.facebook.LoggingBehavior
import com.facebook.appevents.AppEventsConstants
import com.facebook.appevents.AppEventsLogger
import com.google.android.ump.ConsentInformation.ConsentStatus
import com.google.android.ump.UserMessagingPlatform
import com.instaget.downloader.BuildConfig
import com.instaget.downloader.WelcomeActivity
import java.util.TimeZone

/**
 * Tells Meta that InstGet was installed or opened, so our own ads on Meta can be measured and
 * optimised for installs. Nothing else is ever sent.
 *
 * Privacy rules, which the privacy policy and the Play Data safety form are written against:
 *  - The SDK starts only after the user accepted the current terms and passed the consent step.
 *  - Its automatic collection is switched off in the manifest.
 *  - [AppEventsLogger.activateApp] is deliberately not used: it also attaches the SDK's screen
 *    tracker, whose features Meta can enable remotely and which read on-screen text.
 */
object MetaInstalls {

    /** Meta's ID in Google's additional-consent list (it isn't an IAB TCF vendor). */
    private const val META_PROVIDER_ID = "89"

    /** TCF purposes needed: 1 store/access, 3 ad profile, 4 personalised ads, 7 measure ads. */
    private val REQUIRED_PURPOSES = listOf(1, 3, 4, 7)

    /** EEA, UK and Switzerland: ad measurement needs the user's consent. */
    private val CONSENT_COUNTRIES = setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE",
        "GR", "HU", "IE", "IT", "LV", "LT", "LU", "MT", "NL", "PL", "PT",
        "RO", "SK", "SI", "ES", "SE", "IS", "LI", "NO", "GB", "CH",
    )
    private val CONSENT_TIME_ZONES = setOf(
        "Atlantic/Azores", "Atlantic/Canary", "Atlantic/Faroe", "Atlantic/Madeira",
        "Atlantic/Reykjavik", "Arctic/Longyearbyen", "Asia/Famagusta", "Asia/Nicosia",
    )

    private var started = false

    /** Main thread. Safe to call repeatedly: only the first allowed call in a process counts. */
    fun startIfAllowed(application: Application) {
        if (started) return
        if (BuildConfig.DEBUG && !BuildConfig.META_EVENTS_IN_DEBUG) return
        if (!WelcomeActivity.isTermsAccepted(application) || !hasConsent(application)) return
        started = true
        try {
            FacebookSdk.setApplicationId(BuildConfig.META_APP_ID)
            FacebookSdk.setClientToken(BuildConfig.META_CLIENT_TOKEN)
            if (BuildConfig.DEBUG) {
                FacebookSdk.setIsDebugEnabled(true)
                FacebookSdk.addLoggingBehavior(LoggingBehavior.APP_EVENTS)
                FacebookSdk.addLoggingBehavior(LoggingBehavior.REQUESTS)
            }
            @Suppress("DEPRECATION") // Manual start is the point: see the consent rule above.
            FacebookSdk.sdkInitialize(application)
            FacebookSdk.fullyInitialize()
            // Sent once per install; the SDK remembers, and retries next launch if it failed.
            FacebookSdk.publishInstallAsync(application, BuildConfig.META_APP_ID)
            AppEventsLogger.newLogger(application)
                .logEvent(AppEventsConstants.EVENT_NAME_ACTIVATED_APP)
        } catch (e: Exception) {
            // Measurement must never take the app down.
            Log.w("MetaInstalls", "Meta SDK start failed: ${e.message}")
        }
    }

    private fun hasConsent(context: Context): Boolean {
        @Suppress("DEPRECATION") // The consent SDK writes the IAB keys to these preferences.
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val status = UserMessagingPlatform.getConsentInformation(context).consentStatus
        if (status == ConsentStatus.UNKNOWN) {
            // Google couldn't say whether consent is needed (offline, or no consent message is
            // published in AdMob), so go only by where the device is.
            val phone = context.getSystemService(TelephonyManager::class.java)
            return isOutsideConsentRegion(
                TimeZone.getDefault().id, phone?.networkCountryIso, phone?.simCountryIso)
        }
        return isAllowed(
            status,
            prefs.getString("IABTCF_AddtlConsent", null),
            prefs.getString("IABTCF_PurposeConsents", null),
        )
    }

    /** True only if nothing points to the EEA, UK or Switzerland; any doubt counts as inside. */
    internal fun isOutsideConsentRegion(timeZone: String, vararg countries: String?): Boolean =
        "/" in timeZone && !timeZone.startsWith("Europe/") && timeZone !in CONSENT_TIME_ZONES &&
            countries.none { it?.uppercase() in CONSENT_COUNTRIES }

    /**
     * Where no consent is required, yes. Where it is (EEA, UK, Switzerland), only if the user
     * agreed to Meta and to each purpose. Unknown counts as no.
     *
     * [additionalConsent] looks like `2~89.101~dv.300`: a version, the agreed provider IDs, then
     * providers that were only disclosed. [purposes] has one 0/1 digit per purpose, from purpose 1.
     */
    internal fun isAllowed(status: Int, additionalConsent: String?, purposes: String?): Boolean =
        when (status) {
            ConsentStatus.NOT_REQUIRED -> true
            ConsentStatus.OBTAINED -> {
                val agreed = additionalConsent?.split("~")?.getOrNull(1)?.split(".").orEmpty()
                META_PROVIDER_ID in agreed && REQUIRED_PURPOSES.all { purposes?.getOrNull(it - 1) == '1' }
            }
            else -> false
        }
}
