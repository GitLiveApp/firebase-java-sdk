/*
 * The Kotlin extensions the Android SDK's firebase-analytics ships as com.google.firebase.analytics.AnalyticsKt, with
 * their ParametersBuilder and ConsentBuilder, so that code written against them compiles against this SDK like it does
 * against the other ported libraries' facades.
 */
package com.google.firebase.analytics

import android.os.Bundle
import com.google.firebase.Firebase

/** Returns the [FirebaseAnalytics] instance of the default app. */
val Firebase.analytics: FirebaseAnalytics
    get() = FirebaseAnalytics.getInstance(com.google.firebase.FirebaseApp.getInstance().applicationContext)

/** Logs an event with the parameters set by [block], e.g. `logEvent(FirebaseAnalytics.Event.LOGIN) { param(FirebaseAnalytics.Param.METHOD, "email") }`. */
inline fun FirebaseAnalytics.logEvent(name: String, block: ParametersBuilder.() -> Unit) {
    logEvent(name, ParametersBuilder().apply(block).bundle)
}

/** Sets the consent settings assigned by [block], e.g. `setConsent { adStorage = FirebaseAnalytics.ConsentStatus.GRANTED }`. */
inline fun FirebaseAnalytics.setConsent(block: ConsentBuilder.() -> Unit) {
    setConsent(ConsentBuilder().apply(block).asMap())
}

/** The parameters of an event logged with [logEvent]. */
class ParametersBuilder {
    /** The parameters set so far, as a [Bundle] the block may also edit directly. */
    val bundle: Bundle = Bundle()

    fun param(key: String, value: Double) {
        bundle.putDouble(key, value)
    }

    fun param(key: String, value: Long) {
        bundle.putLong(key, value)
    }

    fun param(key: String, value: String) {
        bundle.putString(key, value)
    }

    fun param(key: String, value: Bundle) {
        bundle.putBundle(key, value)
    }

    /** An array of bundles, such as the [FirebaseAnalytics.Param.ITEMS] of an e-commerce event. */
    fun param(key: String, value: Array<Bundle>) {
        bundle.putParcelableArray(key, value)
    }
}

/** The consent settings set with [setConsent]; a setting left null is not changed. */
class ConsentBuilder {
    var adStorage: FirebaseAnalytics.ConsentStatus? = null
    var analyticsStorage: FirebaseAnalytics.ConsentStatus? = null
    var adUserData: FirebaseAnalytics.ConsentStatus? = null
    var adPersonalization: FirebaseAnalytics.ConsentStatus? = null

    /** The settings that were assigned. */
    fun asMap(): Map<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> = buildMap {
        adStorage?.let { put(FirebaseAnalytics.ConsentType.AD_STORAGE, it) }
        analyticsStorage?.let { put(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, it) }
        adUserData?.let { put(FirebaseAnalytics.ConsentType.AD_USER_DATA, it) }
        adPersonalization?.let { put(FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, it) }
    }
}
