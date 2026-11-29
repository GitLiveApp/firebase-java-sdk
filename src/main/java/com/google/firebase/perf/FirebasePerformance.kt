/*
 * Firebase Performance Monitoring, as the Android SDK's com.google.firebase.perf.FirebasePerformance. There is no
 * Performance Monitoring backend client for the JVM, so traces and HTTP metrics are kept in memory: they record their
 * metrics and attributes, which code written against the Android SDK can read back, and report nothing.
 */
package com.google.firebase.perf

import com.google.firebase.perf.metrics.HttpMetric
import com.google.firebase.perf.metrics.Trace
import java.net.URL

/** The Firebase Performance Monitoring singleton, as in the Firebase Android SDK; obtained with [getInstance] or `Firebase.performance`. */
class FirebasePerformance private constructor() {

    /**
     * Whether performance monitoring is enabled. The Android SDK persists the setting; here it is kept in memory and
     * does not affect the in-memory traces, which record their values either way.
     */
    @Volatile
    var isPerformanceCollectionEnabled: Boolean = true

    /** Creates a [Trace] with the given name. */
    fun newTrace(traceName: String): Trace = Trace(traceName)

    /** Creates an [HttpMetric] for a request of [httpMethod] (one of [HttpMethod]) to [url]. */
    fun newHttpMetric(url: String, @HttpMethod httpMethod: String): HttpMetric = HttpMetric(url, httpMethod)

    /** Creates an [HttpMetric] for a request of [httpMethod] (one of [HttpMethod]) to [url]. */
    fun newHttpMetric(url: URL, @HttpMethod httpMethod: String): HttpMetric = HttpMetric(url.toExternalForm(), httpMethod)

    override fun toString(): String = "FirebasePerformance"

    /** The HTTP method names accepted by [newHttpMetric]; the Android SDK's `@StringDef`. */
    @Retention(AnnotationRetention.SOURCE)
    annotation class HttpMethod {
        companion object {
            const val GET = "GET"
            const val PUT = "PUT"
            const val POST = "POST"
            const val DELETE = "DELETE"
            const val HEAD = "HEAD"
            const val PATCH = "PATCH"
            const val OPTIONS = "OPTIONS"
            const val TRACE = "TRACE"
            const val CONNECT = "CONNECT"
        }
    }

    companion object {
        /** Maximum length of a trace name. */
        const val MAX_TRACE_NAME_LENGTH = 100

        private val instance = FirebasePerformance()

        /** The performance monitoring singleton, which [com.google.firebase.FirebaseApp.get] also returns for every app. */
        @JvmStatic
        fun getInstance(): FirebasePerformance = instance

        /** Creates a [Trace] with the given name and starts it. */
        @JvmStatic
        fun startTrace(traceName: String): Trace = Trace(traceName).apply { start() }
    }
}
