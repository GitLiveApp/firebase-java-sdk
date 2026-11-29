package com.google.firebase.messaging

import android.net.Uri
import android.os.Bundle
import android.os.Parcel
import android.os.Parcelable

/**
 * A message received from, or (with [Builder]) sent to, Firebase Cloud Messaging, as the Android SDK's RemoteMessage:
 * a [Bundle] of the message's fields, read through the keys the Android SDK uses. The JVM receives no messages, so an
 * instance only comes from a [Builder].
 */
class RemoteMessage internal constructor(private val bundle: Bundle) : Parcelable {

    private val applicationData: Map<String, String> by lazy {
        bundle.keySet().filter { it.isApplicationDataKey() }.associateWith { bundle.getString(it) ?: "" }
    }

    private val notificationPayload: Notification? by lazy {
        if (bundle.getString(KEY_NOTIFICATION_ENABLE) == "1" || bundle.keySet().any { it.startsWith(NOTIFICATION_PREFIX) }) Notification(bundle) else null
    }

    /** The collapse key, if any. */
    val collapseKey: String? get() = bundle.getString(KEY_COLLAPSE_KEY)

    /** The application's data: every entry but the ones the SDK reserves (`google.*`, `gcm.*`, `from`, `message_type` and `collapse_key`). */
    val data: Map<String, String> get() = applicationData

    /** The sender, if any. */
    val from: String? get() = bundle.getString(KEY_FROM)

    /** The message id, if any. */
    val messageId: String? get() = bundle.getString(KEY_MESSAGE_ID) ?: bundle.getString(KEY_MESSAGE_ID_LEGACY)

    /** The message type, if any. */
    val messageType: String? get() = bundle.getString(KEY_MESSAGE_TYPE)

    /** The notification payload, if the message carries one. */
    val notification: Notification? get() = notificationPayload

    /** The priority the message was sent with; one of the `PRIORITY_*` constants. */
    @get:MessagePriority
    val originalPriority: Int get() = (bundle.getString(KEY_ORIGINAL_PRIORITY) ?: bundle.getString(KEY_PRIORITY)).toPriority()

    /** The priority the message was delivered with; one of the `PRIORITY_*` constants. */
    @get:MessagePriority
    val priority: Int get() {
        val delivered = bundle.getString(KEY_DELIVERED_PRIORITY)
        return when {
            delivered != null -> delivered.toPriority()
            bundle.getString(KEY_PRIORITY_REDUCED) == "1" -> PRIORITY_NORMAL
            else -> bundle.getString(KEY_PRIORITY).toPriority()
        }
    }

    /** The sender id. */
    @Deprecated("Use from instead", ReplaceWith("from"))
    val senderId: String? get() = bundle.getString(KEY_SENDER_ID)

    /** When the message was sent, in milliseconds since the epoch; 0 when unknown. */
    val sentTime: Long get() = bundle.getString(KEY_SENT_TIME)?.toLongOrNull() ?: 0L

    /** The recipient. */
    @Deprecated("Upstream messaging through Firebase Cloud Messaging was decommissioned in June 2024")
    val to: String? get() = bundle.getString(KEY_TO)

    /** The time to live in seconds; 0 when not set. */
    val ttl: Int get() = bundle.getString(KEY_TTL)?.toIntOrNull() ?: 0

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeBundle(bundle)
    }

    private val entries: Map<String, Any?> get() = bundle.keySet().associateWith { bundle.get(it) }

    override fun equals(other: Any?): Boolean = other is RemoteMessage && other.entries == entries

    override fun hashCode(): Int = entries.hashCode()

    @Suppress("DEPRECATION")
    override fun toString(): String = "RemoteMessage(to=$to, messageId=$messageId, data=$applicationData)"

    /** Builds a [RemoteMessage] addressed to [to]. */
    class Builder(to: String) {
        private val bundle = Bundle().apply { putString(KEY_TO, to) }
        private val data = linkedMapOf<String, String>()

        /** Adds a data entry; a null [value] removes the key. */
        fun addData(key: String, value: String?): Builder = apply { if (value == null) data.remove(key) else data[key] = value }

        fun build(): RemoteMessage = RemoteMessage(Bundle(bundle).apply { data.forEach { (key, value) -> putString(key, value) } })

        /** Removes all data entries. */
        fun clearData(): Builder = apply { data.clear() }

        fun setCollapseKey(collapseKey: String?): Builder = apply { bundle.putString(KEY_COLLAPSE_KEY, collapseKey) }

        /** Replaces the data payload. */
        fun setData(data: Map<String, String>): Builder = apply {
            this.data.clear()
            this.data.putAll(data)
        }

        fun setMessageId(messageId: String): Builder = apply { bundle.putString(KEY_MESSAGE_ID, messageId) }

        fun setMessageType(messageType: String?): Builder = apply { bundle.putString(KEY_MESSAGE_TYPE, messageType) }

        /** The time to live in seconds, from 0 to 86400 (a day). */
        fun setTtl(ttl: Int): Builder = apply { bundle.putString(KEY_TTL, ttl.toString()) }
    }

    /** The priorities of a message; the Android SDK's `@IntDef`. */
    @Retention(AnnotationRetention.SOURCE)
    annotation class MessagePriority

    /** The notification payload of a message, read from the `gcm.n.*` entries like the Android SDK's RemoteMessage.Notification. */
    class Notification internal constructor(private val bundle: Bundle) {
        private fun string(key: String): String? = bundle.getString(NOTIFICATION_PREFIX + key) ?: bundle.getString(NOTIFICATION_PREFIX_LEGACY + key)
        private fun boolean(key: String): Boolean = string(key).let { it == "1" || it == "true" }
        private fun int(key: String): Int? = string(key)?.toIntOrNull()
        private fun strings(key: String): Array<String>? = string(key)?.let { JsonArrays.strings(it) }

        val body: String? get() = string("body")
        val bodyLocalizationArgs: Array<String>? get() = strings("body_loc_args")
        val bodyLocalizationKey: String? get() = string("body_loc_key")
        val channelId: String? get() = string("android_channel_id")
        val clickAction: String? get() = string("click_action")
        val color: String? get() = string("color")
        val defaultLightSettings: Boolean get() = boolean("default_light_settings")
        val defaultSound: Boolean get() = boolean("default_sound")
        val defaultVibrateSettings: Boolean get() = boolean("default_vibrate_timings")
        val eventTime: Long? get() = string("event_time")?.let { JsonArrays.epochMillis(it) }
        val icon: String? get() = string("icon")
        val imageUrl: Uri? get() = string("image")?.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }
        val lightSettings: IntArray? get() = strings("light_settings")?.takeIf { it.size == 3 }?.let { settings -> JsonArrays.lightSettings(settings) }
        val link: Uri? get() = (string("link_android")?.takeIf { it.isNotEmpty() } ?: string("link"))?.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }
        val localOnly: Boolean get() = boolean("local_only")
        val notificationCount: Int? get() = int("notification_count")
        val notificationPriority: Int? get() = int("notification_priority")
        val sound: String? get() = string("sound2") ?: string("sound")
        val sticky: Boolean get() = boolean("sticky")
        val tag: String? get() = string("tag")
        val ticker: String? get() = string("ticker")
        val title: String? get() = string("title")
        val titleLocalizationArgs: Array<String>? get() = strings("title_loc_args")
        val titleLocalizationKey: String? get() = string("title_loc_key")
        val vibrateTimings: LongArray? get() = strings("vibrate_timings")?.mapNotNull { it.toLongOrNull() }?.toLongArray()
        val visibility: Int? get() = int("visibility")
    }

    companion object {
        /** [getPriority]: not set. */
        const val PRIORITY_UNKNOWN = 0

        /** [getPriority]: high. */
        const val PRIORITY_HIGH = 1

        /** [getPriority]: normal. */
        const val PRIORITY_NORMAL = 2

        @JvmField
        val CREATOR: Parcelable.Creator<RemoteMessage> = object : Parcelable.Creator<RemoteMessage> {
            override fun createFromParcel(source: Parcel): RemoteMessage = RemoteMessage(source.readBundle() ?: Bundle())
            override fun newArray(size: Int): Array<RemoteMessage?> = arrayOfNulls(size)
        }

        // The keys the Android SDK stores the message's fields under.
        private const val KEY_TO = "google.to"
        private const val KEY_FROM = "from"
        private const val KEY_MESSAGE_ID = "google.message_id"
        private const val KEY_MESSAGE_ID_LEGACY = "message_id"
        private const val KEY_MESSAGE_TYPE = "message_type"
        private const val KEY_COLLAPSE_KEY = "collapse_key"
        private const val KEY_TTL = "google.ttl"
        private const val KEY_SENT_TIME = "google.sent_time"
        private const val KEY_SENDER_ID = "google.c.sender.id"
        private const val KEY_PRIORITY = "google.priority"
        private const val KEY_ORIGINAL_PRIORITY = "google.original_priority"
        private const val KEY_DELIVERED_PRIORITY = "google.delivered_priority"
        private const val KEY_PRIORITY_REDUCED = "google.priority_reduced"
        private const val KEY_NOTIFICATION_ENABLE = "gcm.n.e"
        private const val NOTIFICATION_PREFIX = "gcm.n."
        private const val NOTIFICATION_PREFIX_LEGACY = "gcm.notification."

        private fun String?.toPriority(): Int = when (this) {
            "high" -> PRIORITY_HIGH
            "normal" -> PRIORITY_NORMAL
            else -> PRIORITY_UNKNOWN
        }

        /** Whether a key is the application's, not one the SDK reserves (`google.*`, `gcm.*`, `from`, `message_type`, `collapse_key`). */
        private fun String.isApplicationDataKey(): Boolean =
            !startsWith("google.") && !startsWith("gcm.") && this != KEY_FROM && this != KEY_MESSAGE_TYPE && this != KEY_COLLAPSE_KEY
    }
}

/** The JSON-array and timestamp encodings the notification payload uses, read with org.json like the Android SDK does. */
private object JsonArrays {
    fun strings(json: String): Array<String>? = try {
        val array = org.json.JSONArray(json)
        Array(array.length()) { array.optString(it) }
    } catch (e: org.json.JSONException) {
        null
    }

    /** The `light_settings`: an `#rrggbb` colour (as Android's opaque ARGB int) and the on and off durations in milliseconds. */
    fun lightSettings(settings: Array<String>): IntArray? = try {
        val hex = settings[0].removePrefix("#")
        val color = hex.toLong(16).let { if (hex.length <= 6) it or 0xFF000000L else it }.toInt()
        intArrayOf(color, settings[1].toInt(), settings[2].toInt())
    } catch (e: NumberFormatException) {
        null
    }

    /** An ISO-8601 `event_time`, as milliseconds since the epoch. */
    fun epochMillis(iso8601: String): Long? = try {
        java.time.OffsetDateTime.parse(iso8601).toInstant().toEpochMilli()
    } catch (e: java.time.format.DateTimeParseException) {
        null
    }
}
