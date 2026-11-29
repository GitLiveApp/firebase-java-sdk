package com.google.firebase.perf.metrics

/**
 * Marks a method to be traced by the Firebase Performance Gradle plugin on Android, as the Android SDK's
 * com.google.firebase.perf.metrics.AddTrace. Nothing reads it on the JVM.
 */
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CONSTRUCTOR)
annotation class AddTrace(val name: String, val enabled: Boolean = true)
