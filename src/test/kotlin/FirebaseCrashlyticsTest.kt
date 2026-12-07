/*
 * Tests the no-op com.google.firebase.crashlytics package: the singleton, its FirebaseCrashlyticsKt facade, that every
 * call is accepted without effect beyond the platform log, and the CustomKeysAndValues builders.
 */
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.CustomKeysAndValues
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.crashlytics.KeyValueBuilder
import com.google.firebase.crashlytics.crashlytics
import com.google.firebase.crashlytics.recordException
import com.google.firebase.crashlytics.setCustomKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseCrashlyticsTest : FirebaseTest() {

    private val logged = mutableListOf<String>()

    override fun log(message: String) {
        logged += message
    }

    @Test
    fun `getInstance and the facade return the single instance`() {
        app
        val crashlytics = FirebaseCrashlytics.getInstance()
        assertSame(crashlytics, FirebaseCrashlytics.getInstance())
        assertSame(crashlytics, Firebase.crashlytics)
        assertSame(crashlytics, app.get(FirebaseCrashlytics::class.java))
    }

    @Test
    fun `getInstance needs the default app, like the Android SDK`() {
        FirebaseApp.clearInstancesForTest()
        val exception = assertThrows(IllegalStateException::class.java) { FirebaseCrashlytics.getInstance() }
        assertTrue(exception.message!!.startsWith("Default FirebaseApp is not initialized"))
        assertThrows(IllegalStateException::class.java) { Firebase.crashlytics }
    }

    @Test
    fun `every operation is a no-op that does not throw`() {
        app
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.setUserId("user")
        crashlytics.setCustomKey("boolean", true)
        crashlytics.setCustomKey("double", 1.5)
        crashlytics.setCustomKey("float", 2.5f)
        crashlytics.setCustomKey("int", 3)
        crashlytics.setCustomKey("long", 4L)
        crashlytics.setCustomKey("string", "value")
        crashlytics.setCustomKeys(CustomKeysAndValues.Builder().putString("screen", "notes").build())
        crashlytics.setCustomKeys { key("screen", "notes") }
        crashlytics.recordException(IllegalStateException("ignored"), CustomKeysAndValues.Builder().putInt("attempt", 2).build())
        crashlytics.recordException(IllegalStateException("ignored")) { key("attempt", 3) }
        crashlytics.sendUnsentReports()
        crashlytics.deleteUnsentReports()

        assertFalse(Tasks.await(crashlytics.checkForUnsentReports()))
        assertFalse(crashlytics.didCrashOnPreviousExecution())
    }

    @Test
    fun `recorded exceptions and log messages reach the platform log`() {
        app
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.log("opening the notes screen")
        crashlytics.recordException(IllegalArgumentException("bad note"))

        assertTrue(logged.any { it == "Crashlytics log: opening the notes screen" })
        val recorded = logged.single { it.startsWith("Crashlytics recorded exception: ") }
        assertTrue(recorded.contains("java.lang.IllegalArgumentException: bad note"))
        assertTrue(recorded.contains("FirebaseCrashlyticsTest"))
    }

    @Test
    fun `collection is enabled by default and the flag is kept`() {
        app
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.setCrashlyticsCollectionEnabled(null)
        assertTrue(crashlytics.isCrashlyticsCollectionEnabled)
        crashlytics.isCrashlyticsCollectionEnabled = false
        assertFalse(crashlytics.isCrashlyticsCollectionEnabled)
        crashlytics.setCrashlyticsCollectionEnabled(null as Boolean?)
        assertTrue(crashlytics.isCrashlyticsCollectionEnabled)
        crashlytics.setCrashlyticsCollectionEnabled(false)
        assertFalse(crashlytics.isCrashlyticsCollectionEnabled)
        crashlytics.setCrashlyticsCollectionEnabled(true)
        assertTrue(crashlytics.isCrashlyticsCollectionEnabled)
    }

    @Test
    fun `the builders hold every value as a string, like the Android SDK`() {
        val expected = mapOf("boolean" to "true", "double" to "1.5", "float" to "2.5", "int" to "3", "long" to "4", "string" to "value")

        val built = CustomKeysAndValues.Builder()
            .putBoolean("boolean", true)
            .putDouble("double", 1.5)
            .putFloat("float", 2.5f)
            .putInt("int", 3)
            .putLong("long", 4L)
            .putString("string", "old")
            .putString("string", "value")
            .build()
        assertEquals(expected, built.keysAndValues)

        val facade = KeyValueBuilder().apply {
            key("boolean", true)
            key("double", 1.5)
            key("float", 2.5f)
            key("int", 3)
            key("long", 4L)
            key("string", "value")
        }.build()
        assertEquals(expected, facade.keysAndValues)
    }
}
