/*
 * A set of custom keys and values, as the Android SDK's com.google.firebase.crashlytics.CustomKeysAndValues: built with
 * its Builder and handed to FirebaseCrashlytics.setCustomKeys or recordException.
 */
package com.google.firebase.crashlytics

/** Custom keys and their values, every value held as a string like the Android SDK does; built with [Builder]. */
class CustomKeysAndValues private constructor(
    internal val keysAndValues: Map<String, String>
) {
    /** Collects the keys and values; a key put twice keeps its last value. */
    class Builder {
        private val keysAndValues = LinkedHashMap<String, String>()

        fun putString(
            key: String,
            value: String
        ): Builder = apply { keysAndValues[key] = value }

        fun putBoolean(
            key: String,
            value: Boolean
        ): Builder = apply { keysAndValues[key] = value.toString() }

        fun putDouble(
            key: String,
            value: Double
        ): Builder = apply { keysAndValues[key] = value.toString() }

        fun putFloat(
            key: String,
            value: Float
        ): Builder = apply { keysAndValues[key] = value.toString() }

        fun putLong(
            key: String,
            value: Long
        ): Builder = apply { keysAndValues[key] = value.toString() }

        fun putInt(
            key: String,
            value: Int
        ): Builder = apply { keysAndValues[key] = value.toString() }

        fun build(): CustomKeysAndValues = CustomKeysAndValues(keysAndValues.toMap())
    }
}
