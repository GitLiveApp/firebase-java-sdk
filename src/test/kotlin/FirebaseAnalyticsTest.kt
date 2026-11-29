/*
 * Tests the no-op com.google.firebase.analytics package: the singleton, its AnalyticsKt facade and that every call is
 * accepted without effect, as Google Analytics has no client for the JVM.
 */
import android.app.Application
import android.os.Bundle
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.ConsentBuilder
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.ParametersBuilder
import com.google.firebase.analytics.analytics
import com.google.firebase.analytics.logEvent
import com.google.firebase.analytics.setConsent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseAnalyticsTest : FirebaseTest() {

    @Test
    fun `getInstance and the facade return the single instance`() {
        val analytics = FirebaseAnalytics.getInstance(Application())
        assertSame(analytics, FirebaseAnalytics.getInstance(app.applicationContext))
        assertSame(analytics, Firebase.analytics)
    }

    @Test
    fun `the facade needs the default app, like the Android SDK`() {
        FirebaseApp.clearInstancesForTest()
        val exception = assertThrows(IllegalStateException::class.java) { Firebase.analytics }
        assertTrue(exception.message!!.startsWith("Default FirebaseApp is not initialized"))
    }

    @Test
    fun `every operation is a no-op that does not throw`() {
        val analytics = FirebaseAnalytics.getInstance(Application())
        analytics.logEvent(FirebaseAnalytics.Event.LOGIN, Bundle().apply { putString(FirebaseAnalytics.Param.METHOD, "email") })
        analytics.logEvent(FirebaseAnalytics.Event.APP_OPEN, null)
        analytics.setDefaultEventParameters(Bundle().apply { putString("default_key", "default_value") })
        analytics.setDefaultEventParameters(null)
        analytics.setUserProperty(FirebaseAnalytics.UserProperty.SIGN_UP_METHOD, "email")
        analytics.setUserProperty("gone", null)
        analytics.setUserId("user")
        analytics.setUserId(null)
        analytics.setAnalyticsCollectionEnabled(false)
        analytics.setAnalyticsCollectionEnabled(true)
        analytics.setSessionTimeoutDuration(1_800_000L)
        analytics.setConsent(mapOf(FirebaseAnalytics.ConsentType.AD_STORAGE to FirebaseAnalytics.ConsentStatus.DENIED))
        @Suppress("DEPRECATION")
        analytics.setCurrentScreen(android.app.Activity(), "screen", null)
        analytics.resetAnalyticsData()

        assertNull(Tasks.await(analytics.getAppInstanceId()))
        assertNull(Tasks.await(analytics.getSessionId()))
        @Suppress("DEPRECATION")
        assertNull(analytics.getFirebaseInstanceId())
    }

    @Test
    fun `the facade builders collect parameters and consent`() {
        val analytics = FirebaseAnalytics.getInstance(app.applicationContext)
        analytics.logEvent(FirebaseAnalytics.Event.PURCHASE) {
            param(FirebaseAnalytics.Param.CURRENCY, "USD")
            param(FirebaseAnalytics.Param.VALUE, 12.5)
            param(FirebaseAnalytics.Param.QUANTITY, 2L)
            param(FirebaseAnalytics.Param.ITEMS, arrayOf(Bundle().apply { putString(FirebaseAnalytics.Param.ITEM_ID, "SKU_1") }))
        }
        analytics.setConsent {
            adStorage = FirebaseAnalytics.ConsentStatus.GRANTED
            analyticsStorage = FirebaseAnalytics.ConsentStatus.DENIED
        }

        val parameters = ParametersBuilder().apply {
            param("string", "value")
            param("double", 1.5)
            param("long", 2L)
            param("bundle", Bundle().apply { putInt("nested", 3) })
            param("items", arrayOf(Bundle().apply { putString("item_id", "SKU_1") }, Bundle().apply { putString("item_id", "SKU_2") }))
        }.bundle
        assertEquals("value", parameters.getString("string"))
        assertEquals(1.5, parameters.getDouble("double"), 0.0)
        assertEquals(2L, parameters.getLong("long"))
        assertEquals(3, parameters.getBundle("bundle")?.getInt("nested"))
        assertArrayEquals(arrayOf("SKU_1", "SKU_2"), parameters.getParcelableArray("items")!!.map { (it as Bundle).getString("item_id") }.toTypedArray())

        val consent = ConsentBuilder().apply {
            adUserData = FirebaseAnalytics.ConsentStatus.GRANTED
            adPersonalization = FirebaseAnalytics.ConsentStatus.DENIED
        }.asMap()
        assertEquals(
            mapOf(
                FirebaseAnalytics.ConsentType.AD_USER_DATA to FirebaseAnalytics.ConsentStatus.GRANTED,
                FirebaseAnalytics.ConsentType.AD_PERSONALIZATION to FirebaseAnalytics.ConsentStatus.DENIED
            ),
            consent
        )
        assertEquals(emptyMap<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus>(), ConsentBuilder().asMap())
    }

    @Test
    fun `constants have the Android SDK values`() {
        assertEquals("purchase", FirebaseAnalytics.Event.PURCHASE)
        assertEquals("screen_view", FirebaseAnalytics.Event.SCREEN_VIEW)
        assertEquals("view_search_results", FirebaseAnalytics.Event.VIEW_SEARCH_RESULTS)
        assertEquals("currency", FirebaseAnalytics.Param.CURRENCY)
        assertEquals("item_category5", FirebaseAnalytics.Param.ITEM_CATEGORY5)
        assertEquals("virtual_currency_name", FirebaseAnalytics.Param.VIRTUAL_CURRENCY_NAME)
        assertEquals("allow_personalized_ads", FirebaseAnalytics.UserProperty.ALLOW_AD_PERSONALIZATION_SIGNALS)
        assertEquals("sign_up_method", FirebaseAnalytics.UserProperty.SIGN_UP_METHOD)
        assertEquals(
            listOf("AD_STORAGE", "ANALYTICS_STORAGE", "AD_USER_DATA", "AD_PERSONALIZATION"),
            FirebaseAnalytics.ConsentType.values().map { it.name }
        )
        assertEquals(listOf("GRANTED", "DENIED"), FirebaseAnalytics.ConsentStatus.values().map { it.name })
    }
}
