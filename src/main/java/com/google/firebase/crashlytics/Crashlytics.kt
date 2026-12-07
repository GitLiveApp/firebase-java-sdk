/*
 * The Kotlin extensions the Android SDK's firebase-crashlytics ships as com.google.firebase.crashlytics.FirebaseCrashlyticsKt,
 * with their KeyValueBuilder, so that code written against them compiles against this SDK like it does against the other
 * ported libraries' facades.
 */
@file:JvmName("FirebaseCrashlyticsKt")

package com.google.firebase.crashlytics

import com.google.firebase.Firebase

/** Returns the [FirebaseCrashlytics] instance of the default app. */
val Firebase.crashlytics: FirebaseCrashlytics
    get() = FirebaseCrashlytics.getInstance()

/** Sets the custom keys assigned by [init], e.g. `setCustomKeys { key("screen", "notes") }`. */
fun FirebaseCrashlytics.setCustomKeys(init: KeyValueBuilder.() -> Unit) {
    setCustomKeys(KeyValueBuilder().apply(init).build())
}

/** Records a non-fatal exception with the custom keys assigned by [init]. */
fun FirebaseCrashlytics.recordException(
    throwable: Throwable,
    init: KeyValueBuilder.() -> Unit
) {
    recordException(throwable, KeyValueBuilder().apply(init).build())
}

/** The custom keys of [setCustomKeys] and [recordException]. */
class KeyValueBuilder {
    private val builder = CustomKeysAndValues.Builder()

    internal fun build(): CustomKeysAndValues = builder.build()

    fun key(
        key: String,
        value: Boolean
    ) {
        builder.putBoolean(key, value)
    }

    fun key(
        key: String,
        value: Double
    ) {
        builder.putDouble(key, value)
    }

    fun key(
        key: String,
        value: Float
    ) {
        builder.putFloat(key, value)
    }

    fun key(
        key: String,
        value: Int
    ) {
        builder.putInt(key, value)
    }

    fun key(
        key: String,
        value: Long
    ) {
        builder.putLong(key, value)
    }

    fun key(
        key: String,
        value: String
    ) {
        builder.putString(key, value)
    }
}
