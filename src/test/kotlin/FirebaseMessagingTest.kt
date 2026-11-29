/*
 * Tests the com.google.firebase.messaging package: the singleton whose operations are unsupported on the JVM, the
 * in-memory RemoteMessage with its Builder and Notification, and the MessagingKt facade.
 */
import android.os.Bundle
import android.os.Parcel
import com.google.firebase.Firebase
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.messaging.SendException
import com.google.firebase.messaging.messaging
import com.google.firebase.messaging.remoteMessage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseMessagingTest {

    @Test
    fun `getInstance and the facade return the single instance`() {
        assertSame(FirebaseMessaging.getInstance(), FirebaseMessaging.getInstance())
        assertSame(FirebaseMessaging.getInstance(), Firebase.messaging)
    }

    @Test
    fun `auto init is kept in memory`() {
        val messaging = Firebase.messaging
        messaging.isAutoInitEnabled = false
        assertFalse(messaging.isAutoInitEnabled)
        messaging.isAutoInitEnabled = true
        assertTrue(messaging.isAutoInitEnabled)
    }

    @Test
    fun `operations needing a registration are unsupported`() {
        val messaging = Firebase.messaging
        val message = remoteMessage("846484016111@fcm.googleapis.com") { setMessageId("id") }

        @Suppress("DEPRECATION")
        val operations = listOf<() -> Any?>(
            { messaging.getToken() },
            { messaging.deleteToken() },
            { messaging.subscribeToTopic("news") },
            { messaging.unsubscribeFromTopic("news") },
            { messaging.send(message) },
            { messaging.deliveryMetricsExportToBigQueryEnabled() },
            { messaging.setDeliveryMetricsExportToBigQuery(true) },
            { messaging.isNotificationDelegationEnabled() },
            { messaging.setNotificationDelegationEnabled(true) },
            { messaging.register() },
            { messaging.unregister() }
        )
        operations.forEach { operation ->
            val exception = assertThrows(UnsupportedOperationException::class.java) { operation() }
            assertTrue(exception.message!!.startsWith("Firebase Cloud Messaging is not available on the JVM"))
        }
    }

    @Test
    fun `the builder round trips a message`() {
        val message: RemoteMessage = remoteMessage("846484016111@fcm.googleapis.com") {
            addData("first", "one")
            addData("second", "two")
            addData("first", null)
            setMessageId("compat-id")
            setMessageType("compat-type")
            setCollapseKey("compat-key")
            setTtl(60)
        }
        assertEquals(mapOf("second" to "two"), message.data)
        assertEquals("compat-id", message.messageId)
        assertEquals("compat-type", message.messageType)
        assertEquals("compat-key", message.collapseKey)
        assertEquals(60, message.ttl)
        @Suppress("DEPRECATION")
        assertEquals("846484016111@fcm.googleapis.com", message.to)
        assertEquals(RemoteMessage.PRIORITY_UNKNOWN, message.priority)
        assertEquals(RemoteMessage.PRIORITY_UNKNOWN, message.originalPriority)
        assertNull(message.notification)
        assertNull(message.from)
        @Suppress("DEPRECATION")
        assertNull(message.senderId)
        assertEquals(0L, message.sentTime)

        val replaced = RemoteMessage.Builder("846484016111@fcm.googleapis.com").setData(mapOf("a" to "b")).clearData().addData("c", "d").build()
        assertEquals(mapOf("c" to "d"), replaced.data)
        assertEquals(0, replaced.ttl)
        assertNull(replaced.messageId)

        // getData() leaves out the keys the SDK reserves.
        val reserved = RemoteMessage.Builder("846484016111@fcm.googleapis.com")
            .addData("google.c.a.e", "1")
            .addData("gcm.n.e", "1")
            .addData("from", "sender")
            .addData("message_type", "gcm")
            .addData("collapse_key", "key")
            .addData("application", "value")
            .build()
        assertEquals(mapOf("application" to "value"), reserved.data)

        val same = remoteMessage("846484016111@fcm.googleapis.com") {
            addData("second", "two")
            setMessageId("compat-id")
            setMessageType("compat-type")
            setCollapseKey("compat-key")
            setTtl(60)
        }
        assertEquals(message, same)
        assertEquals(message.hashCode(), same.hashCode())
        assertNotEquals(message, replaced)
    }

    @Test
    fun `a received message reads its fields and notification from the bundle like the Android SDK`() {
        val message = RemoteMessage(
            Bundle().apply {
                putString("from", "846484016111")
                putString("google.message_id", "0:123")
                putString("google.c.sender.id", "846484016111")
                putString("google.sent_time", "1700000000000")
                putString("google.ttl", "2419200")
                putString("google.original_priority", "high")
                putString("google.delivered_priority", "normal")
                putString("gcm.n.e", "1")
                putString("gcm.n.title", "Title")
                putString("gcm.n.body", "Body")
                putString("gcm.n.icon", "ic_notification")
                putString("gcm.n.sound2", "chime")
                putString("gcm.n.tag", "tag")
                putString("gcm.n.color", "#ff0000")
                putString("gcm.n.click_action", "OPEN")
                putString("gcm.n.android_channel_id", "channel")
                putString("gcm.n.link", "https://example.com/page")
                putString("gcm.n.image", "https://example.com/image.png")
                putString("gcm.n.ticker", "ticker")
                putString("gcm.n.sticky", "1")
                putString("gcm.n.local_only", "true")
                putString("gcm.n.default_sound", "1")
                putString("gcm.n.default_vibrate_timings", "0")
                putString("gcm.n.default_light_settings", "1")
                putString("gcm.n.notification_priority", "2")
                putString("gcm.n.visibility", "1")
                putString("gcm.n.notification_count", "3")
                putString("gcm.n.event_time", "2023-11-14T22:13:20Z")
                putString("gcm.n.vibrate_timings", "[100, 200]")
                putString("gcm.n.light_settings", "[\"#00ff00\", \"300\", \"400\"]")
                putString("gcm.n.title_loc_key", "title_key")
                putString("gcm.n.title_loc_args", "[\"a\", \"b\"]")
                putString("gcm.n.body_loc_key", "body_key")
                putString("gcm.n.body_loc_args", "[\"c\"]")
                putString("key", "value")
            }
        )
        assertEquals("846484016111", message.from)
        assertEquals("0:123", message.messageId)
        @Suppress("DEPRECATION")
        assertEquals("846484016111", message.senderId)
        assertEquals(1700000000000L, message.sentTime)
        assertEquals(2419200, message.ttl)
        assertEquals(RemoteMessage.PRIORITY_HIGH, message.originalPriority)
        assertEquals(RemoteMessage.PRIORITY_NORMAL, message.priority)
        assertEquals(mapOf("key" to "value"), message.data)

        val notification = message.notification!!
        assertEquals("Title", notification.title)
        assertEquals("Body", notification.body)
        assertEquals("ic_notification", notification.icon)
        assertEquals("chime", notification.sound)
        assertEquals("tag", notification.tag)
        assertEquals("#ff0000", notification.color)
        assertEquals("OPEN", notification.clickAction)
        assertEquals("channel", notification.channelId)
        assertEquals("https://example.com/page", notification.link.toString())
        assertEquals("https://example.com/image.png", notification.imageUrl.toString())
        assertEquals("ticker", notification.ticker)
        assertTrue(notification.sticky)
        assertTrue(notification.localOnly)
        assertTrue(notification.defaultSound)
        assertFalse(notification.defaultVibrateSettings)
        assertTrue(notification.defaultLightSettings)
        assertEquals(2, notification.notificationPriority)
        assertEquals(1, notification.visibility)
        assertEquals(3, notification.notificationCount)
        assertEquals(1700000000000L, notification.eventTime)
        assertArrayEquals(longArrayOf(100, 200), notification.vibrateTimings)
        assertArrayEquals(intArrayOf(0xFF00FF00.toInt(), 300, 400), notification.lightSettings)
        assertEquals("title_key", notification.titleLocalizationKey)
        assertArrayEquals(arrayOf("a", "b"), notification.titleLocalizationArgs)
        assertEquals("body_key", notification.bodyLocalizationKey)
        assertArrayEquals(arrayOf("c"), notification.bodyLocalizationArgs)

        val plain = RemoteMessage(Bundle().apply { putString("google.priority", "high") })
        assertEquals(RemoteMessage.PRIORITY_HIGH, plain.priority)
        assertEquals(RemoteMessage.PRIORITY_HIGH, plain.originalPriority)
        assertNull(plain.notification)
        assertEquals(RemoteMessage.PRIORITY_NORMAL, RemoteMessage(Bundle().apply { putString("google.priority", "high"); putString("google.priority_reduced", "1") }).priority)
    }

    @Test
    fun `a message round trips through a parcel`() {
        val message = remoteMessage("846484016111@fcm.googleapis.com") {
            addData("key", "value")
            setMessageId("id")
            setTtl(10)
        }
        val parcel = Parcel.obtain()
        parcel.writeParcelable(message, 0)
        parcel.setDataPosition(0)
        assertEquals(message, parcel.readParcelable<RemoteMessage>(null))
    }

    @Test
    fun `constants have the Android SDK values and a service subclass compiles`() {
        assertEquals(1, RemoteMessage.PRIORITY_HIGH)
        assertEquals(2, RemoteMessage.PRIORITY_NORMAL)
        assertEquals(0, RemoteMessage.PRIORITY_UNKNOWN)
        assertEquals(0, SendException.ERROR_UNKNOWN)
        assertEquals(1, SendException.ERROR_INVALID_PARAMETERS)
        assertEquals(2, SendException.ERROR_SIZE)
        assertEquals(3, SendException.ERROR_TTL_EXCEEDED)
        assertEquals(4, SendException.ERROR_TOO_MANY_MESSAGES)
        @Suppress("DEPRECATION")
        assertEquals("FCM", FirebaseMessaging.INSTANCE_ID_SCOPE)

        val received = mutableListOf<String>()
        val service = object : FirebaseMessagingService() {
            override fun onMessageReceived(message: RemoteMessage) {
                received += message.messageId!!
            }
        }
        service.onMessageReceived(remoteMessage("to") { setMessageId("id") })
        service.onDeletedMessages()
        assertEquals(listOf("id"), received)
    }
}
