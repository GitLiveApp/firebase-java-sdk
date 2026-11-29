package com.google.firebase.perf.metrics

import android.os.Parcel
import android.os.Parcelable

/**
 * A custom trace, as the Android SDK's com.google.firebase.perf.metrics.Trace: a period of time between [start] and
 * [stop] with metrics and custom attributes; created with [com.google.firebase.perf.FirebasePerformance.newTrace].
 * Kept in memory: the metrics and attributes are recorded, atomically as the Android SDK's, and nothing is reported.
 */
class Trace internal constructor(
    /** The name given to [com.google.firebase.perf.FirebasePerformance.newTrace]. */
    val name: String
) : Parcelable {
    private val metrics = linkedMapOf<String, Long>()
    private val customAttributes = linkedMapOf<String, String>()

    /** Whether [start] has been called. */
    @get:Synchronized
    var isStarted: Boolean = false
        private set

    /** Whether [stop] has been called. */
    @get:Synchronized
    var isStopped: Boolean = false
        private set

    private val isRunning get() = isStarted && !isStopped

    /** Starts this trace. */
    @Synchronized
    fun start() {
        isStarted = true
    }

    /** Stops this trace; on Android this reports it, here it only records that it ended. */
    @Synchronized
    fun stop() {
        if (isStarted) isStopped = true
    }

    /** The value of the custom attribute, or null if it is not set. */
    @Synchronized
    fun getAttribute(attribute: String): String? = customAttributes[attribute]

    /** All custom attributes of this trace. */
    val attributes: Map<String, String>
        @Synchronized get() = customAttributes.toMap()

    /** The value of the metric, or 0 if it has not been set; the metric is not created. */
    @Synchronized
    fun getLongMetric(metricName: String): Long = metrics[metricName] ?: 0L

    /**
     * Atomically increments the metric by [incrementBy], creating it if needed. Does nothing if the trace has not been
     * started or has already been stopped.
     */
    @Synchronized
    fun incrementMetric(metricName: String, incrementBy: Long) {
        if (isRunning) metrics[metricName] = getLongMetric(metricName) + incrementBy
    }

    /** Sets a custom attribute to the given value. */
    @Synchronized
    fun putAttribute(attribute: String, value: String) {
        customAttributes[attribute] = value
    }

    /** Sets the metric to [value], creating it if needed. Does nothing if the trace has not been started or has already been stopped. */
    @Synchronized
    fun putMetric(metricName: String, value: Long) {
        if (isRunning) metrics[metricName] = value
    }

    /** Removes a custom attribute. */
    @Synchronized
    fun removeAttribute(attribute: String) {
        customAttributes.remove(attribute)
    }

    override fun describeContents(): Int = 0

    /** Writes the name, the metrics and the attributes; [CREATOR] reads them back into a trace that is neither started nor stopped. */
    @Synchronized
    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(name)
        dest.writeMap(metrics)
        dest.writeMap(customAttributes)
    }

    override fun toString(): String = "Trace($name)"

    companion object {
        /** Maximum length of a custom attribute key. */
        const val MAX_ATTRIBUTE_KEY_LENGTH = 40

        /** Maximum length of a custom attribute value. */
        const val MAX_ATTRIBUTE_VALUE_LENGTH = 100

        /** Maximum number of custom attributes. */
        const val MAX_TRACE_CUSTOM_ATTRIBUTES = 5

        /** Maximum length of a trace name. */
        const val MAX_TRACE_NAME_LENGTH = 100

        @JvmField
        val CREATOR: Parcelable.Creator<Trace> = object : Parcelable.Creator<Trace> {
            @Suppress("UNCHECKED_CAST")
            override fun createFromParcel(source: Parcel): Trace = Trace(source.readString()!!).apply {
                source.readMap(metrics as MutableMap<Any?, Any?>, null)
                source.readMap(customAttributes as MutableMap<Any?, Any?>, null)
            }

            override fun newArray(size: Int): Array<Trace?> = arrayOfNulls(size)
        }
    }
}
