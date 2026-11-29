/*
 * Firebase Cloud Messaging, as the Android SDK's com.google.firebase.messaging.FirebaseMessaging. Messages are
 * delivered to a device registration that the JVM does not have, so the singleton exists for code written against the
 * Android SDK to compile and run, and every operation that needs a registration fails with an
 * UnsupportedOperationException saying so.
 */
package com.google.firebase.messaging

import com.google.android.gms.tasks.Task

/** The top level Firebase Cloud Messaging singleton, as in the Firebase Android SDK; obtained with [getInstance] or `Firebase.messaging`. */
class FirebaseMessaging private constructor() {

    /**
     * Whether the registration token is generated automatically at startup; kept in memory, as there is no
     * registration to initialise on the JVM.
     */
    var isAutoInitEnabled: Boolean = true

    /** Deletes the registration token: unsupported on the JVM. */
    @Deprecated("Messages are received through a device registration, which the JVM does not have")
    fun deleteToken(): Task<Void> = unsupported()

    /** The registration token: unsupported on the JVM. */
    @Deprecated("Messages are received through a device registration, which the JVM does not have")
    fun getToken(): Task<String> = unsupported()

    /** Sends an upstream message: decommissioned by Firebase Cloud Messaging, and unsupported on the JVM. */
    @Deprecated("Upstream messaging through Firebase Cloud Messaging was decommissioned in June 2024")
    fun send(message: RemoteMessage): Unit = unsupported()

    /** Subscribes to a topic: unsupported on the JVM. */
    fun subscribeToTopic(topic: String): Task<Void> = unsupported()

    /** Unsubscribes from a topic: unsupported on the JVM. */
    fun unsubscribeFromTopic(topic: String): Task<Void> = unsupported()

    /** Whether message delivery metrics are exported to BigQuery: unsupported on the JVM. */
    fun deliveryMetricsExportToBigQueryEnabled(): Boolean = unsupported()

    /** Exports message delivery metrics to BigQuery: unsupported on the JVM. */
    fun setDeliveryMetricsExportToBigQuery(enable: Boolean): Unit = unsupported()

    /** Whether notifications are delegated to the device's proxy: unsupported on the JVM. */
    fun isNotificationDelegationEnabled(): Boolean = unsupported()

    /** Delegates notifications to the device's proxy: unsupported on the JVM. */
    fun setNotificationDelegationEnabled(enable: Boolean): Task<Void> = unsupported()

    /** Registers this app instance for messaging: unsupported on the JVM. */
    fun register(): Task<Void> = unsupported()

    /** Unregisters this app instance from messaging: unsupported on the JVM. */
    fun unregister(): Task<Void> = unsupported()

    override fun toString(): String = "FirebaseMessaging"

    companion object {
        /** The scope of the registration token; a remnant of the Instance ID API. */
        @Deprecated("The registration token has no scope any more")
        const val INSTANCE_ID_SCOPE = "FCM"

        private val instance = FirebaseMessaging()

        /** The messaging singleton. */
        @JvmStatic
        fun getInstance(): FirebaseMessaging = instance

        internal const val UNSUPPORTED =
            "Firebase Cloud Messaging is not available on the JVM: messages are received through a device registration " +
                "with Google Play services or Apple Push Notification service, which a desktop or server JVM does not have"

        private fun unsupported(): Nothing = throw UnsupportedOperationException(UNSUPPORTED)
    }
}
