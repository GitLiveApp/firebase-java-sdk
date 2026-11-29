/*
 * The Kotlin extensions the Android SDK's firebase-messaging ships as com.google.firebase.messaging.MessagingKt, so that
 * code written against them compiles against this SDK like it does against the other ported libraries' facades.
 */
package com.google.firebase.messaging

import com.google.firebase.Firebase

/** Returns the [FirebaseMessaging] singleton. */
val Firebase.messaging: FirebaseMessaging
    get() = FirebaseMessaging.getInstance()

/** Returns a [RemoteMessage] addressed to [to], initialized using the [init] function. */
inline fun remoteMessage(to: String, init: RemoteMessage.Builder.() -> Unit): RemoteMessage = RemoteMessage.Builder(to).apply(init).build()
