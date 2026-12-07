/*
 * The entry point of Firebase Crashlytics, as the Android SDK's com.google.firebase.crashlytics.FirebaseCrashlytics.
 * Crashlytics has no client for the JVM, so this is a no-op: recorded exceptions and log messages are written to the
 * FirebasePlatform log and dropped, custom keys and the user ID are accepted and dropped, and there are never unsent
 * reports or a previous crash. It exists so that code written against the Android SDK, such as firebase-kotlin-sdk's
 * common code, compiles and runs on the JVM.
 */
package com.google.firebase.crashlytics

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebasePlatform

/**
 * The top level Firebase Crashlytics singleton, as in the Firebase Android SDK; obtained with [getInstance] or
 * `Firebase.crashlytics`. Nothing is reported from the JVM.
 */
class FirebaseCrashlytics private constructor() {

    @Volatile
    private var collectionEnabled = true

    /** Records a non-fatal exception: written to the platform log on the JVM, as there is no report to attach it to. */
    fun recordException(throwable: Throwable) {
        FirebasePlatform.firebasePlatform.log("Crashlytics recorded exception: ${throwable.stackTraceToString()}")
    }

    /** Records a non-fatal exception with the custom keys of that report; the keys are dropped on the JVM. */
    fun recordException(
        throwable: Throwable,
        keysAndValues: CustomKeysAndValues
    ) = recordException(throwable)

    /** Logs a message to be included in the next crash report: written to the platform log on the JVM. */
    fun log(message: String) {
        FirebasePlatform.firebasePlatform.log("Crashlytics log: $message")
    }

    /** Sets the user ID of the crash reports; dropped on the JVM. */
    fun setUserId(identifier: String) = Unit

    /** Sets a custom key of the crash reports; dropped on the JVM. */
    fun setCustomKey(
        key: String,
        value: Boolean
    ) = Unit

    fun setCustomKey(
        key: String,
        value: Double
    ) = Unit

    fun setCustomKey(
        key: String,
        value: Float
    ) = Unit

    fun setCustomKey(
        key: String,
        value: Int
    ) = Unit

    fun setCustomKey(
        key: String,
        value: Long
    ) = Unit

    fun setCustomKey(
        key: String,
        value: String
    ) = Unit

    /** Sets several custom keys of the crash reports at once; dropped on the JVM. */
    fun setCustomKeys(keysAndValues: CustomKeysAndValues) = Unit

    /** Whether there are reports waiting to be sent: a task completed with false, as nothing is reported from the JVM. */
    fun checkForUnsentReports(): Task<Boolean> = Tasks.forResult(false)

    /** Sends the unsent reports; there are none on the JVM. */
    fun sendUnsentReports() = Unit

    /** Deletes the unsent reports; there are none on the JVM. */
    fun deleteUnsentReports() = Unit

    /** Whether the app crashed on its previous run: always false, as no crash is recorded on the JVM. */
    fun didCrashOnPreviousExecution(): Boolean = false

    /** Whether collection is enabled: the value set with [setCrashlyticsCollectionEnabled], true by default. */
    fun isCrashlyticsCollectionEnabled(): Boolean = collectionEnabled

    /** Enables or disables collection; kept in memory, as nothing is collected on the JVM either way. */
    fun setCrashlyticsCollectionEnabled(enabled: Boolean) {
        collectionEnabled = enabled
    }

    /** Enables or disables collection; null restores the default, which is enabled. */
    fun setCrashlyticsCollectionEnabled(enabled: Boolean?) {
        collectionEnabled = enabled ?: true
    }

    override fun toString(): String = "FirebaseCrashlytics"

    companion object {
        private val instance = FirebaseCrashlytics()

        /** The Crashlytics singleton; like the Android SDK, it needs the default [FirebaseApp] to be initialized. */
        @JvmStatic
        fun getInstance(): FirebaseCrashlytics {
            FirebaseApp.getInstance()
            return instance
        }
    }
}
