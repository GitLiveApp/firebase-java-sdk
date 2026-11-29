/*
 * The Kotlin extensions the Android SDK's firebase-perf ships as com.google.firebase.perf.PerformanceKt, so that code
 * written against them compiles against this SDK like it does against the other ported libraries' facades.
 */
package com.google.firebase.perf

import com.google.firebase.Firebase
import com.google.firebase.perf.metrics.HttpMetric
import com.google.firebase.perf.metrics.Trace

/** Returns the [FirebasePerformance] singleton. */
val Firebase.performance: FirebasePerformance
    get() = FirebasePerformance.getInstance()

/** Runs [block] between [HttpMetric.start] and [HttpMetric.stop] of this metric. */
inline fun HttpMetric.trace(block: HttpMetric.() -> Unit) {
    start()
    try {
        block()
    } finally {
        stop()
    }
}

/** Runs [block] between [Trace.start] and [Trace.stop] of this trace and returns its result. */
inline fun <T> Trace.trace(block: Trace.() -> T): T {
    start()
    try {
        return block()
    } finally {
        stop()
    }
}

/** Creates a trace named [name], runs [block] between its start and stop and returns the result. */
inline fun <T> trace(name: String, block: Trace.() -> T): T = FirebasePerformance.getInstance().newTrace(name).trace(block)
