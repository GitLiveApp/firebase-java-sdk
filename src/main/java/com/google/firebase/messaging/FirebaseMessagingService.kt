package com.google.firebase.messaging

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * The service that receives messages and token refreshes on Android, as the Android SDK's FirebaseMessagingService.
 * Nothing starts a service on the JVM, so a subclass compiles but its callbacks are never invoked.
 */
open class FirebaseMessagingService : Service() {

    /** Called with each message received while the app is in the foreground, or carrying data. */
    open fun onMessageReceived(message: RemoteMessage) = Unit

    /** Called when pending messages were deleted on the server before they could be delivered. */
    open fun onDeletedMessages() = Unit

    /** Called when an upstream message was sent. */
    @Deprecated("Upstream messaging through Firebase Cloud Messaging was decommissioned in June 2024")
    open fun onMessageSent(msgId: String) = Unit

    /** Called when the registration token is created or refreshed. */
    @Deprecated("Use onRegistered")
    open fun onNewToken(token: String) = Unit

    /** Called when this app instance is registered for messaging. */
    open fun onRegistered(token: String) = Unit

    /** Called when an upstream message could not be sent. */
    @Deprecated("Upstream messaging through Firebase Cloud Messaging was decommissioned in June 2024")
    open fun onSendError(msgId: String, exception: Exception) = Unit

    /** Called when this app instance is unregistered from messaging. */
    open fun onUnregistered(token: String) = Unit

    fun onBind(intent: Intent?): IBinder? = null

    fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    private companion object {
        /** `android.app.Service.START_NOT_STICKY`. */
        const val START_NOT_STICKY = 2
    }
}
