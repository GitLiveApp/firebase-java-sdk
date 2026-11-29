package com.google.firebase.messaging

/** The failure of sending an upstream message, as the Android SDK's SendException; [errorCode] is one of the `ERROR_*` constants. */
class SendException internal constructor(message: String?, val errorCode: Int) : Exception(message) {
    companion object {
        /** Unknown error. */
        const val ERROR_UNKNOWN = 0

        /** The message parameters were invalid. */
        const val ERROR_INVALID_PARAMETERS = 1

        /** The message was too large. */
        const val ERROR_SIZE = 2

        /** The message's time to live was exceeded. */
        const val ERROR_TTL_EXCEEDED = 3

        /** Too many messages were sent. */
        const val ERROR_TOO_MANY_MESSAGES = 4
    }
}
