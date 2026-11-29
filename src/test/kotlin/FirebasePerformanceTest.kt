/*
 * Tests the in-memory com.google.firebase.perf package: the singleton (also a Firebase component), traces that record
 * metrics and attributes, HTTP metrics that record their values, and the PerformanceKt facade.
 */
import android.os.Parcel
import com.google.firebase.Firebase
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.AddTrace
import com.google.firebase.perf.metrics.HttpMetric
import com.google.firebase.perf.metrics.Trace
import com.google.firebase.perf.performance
import com.google.firebase.perf.trace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URL
import kotlin.concurrent.thread

class FirebasePerformanceTest : FirebaseTest() {

    @Test
    fun `getInstance, the facade and the Firebase component return the single instance`() {
        val performance = FirebasePerformance.getInstance()
        assertSame(performance, FirebasePerformance.getInstance())
        assertSame(performance, Firebase.performance)
        assertSame(performance, app.get(FirebasePerformance::class.java))
    }

    @Test
    fun `collection enabled is kept in memory`() {
        val performance = Firebase.performance
        performance.isPerformanceCollectionEnabled = false
        assertFalse(performance.isPerformanceCollectionEnabled)
        performance.isPerformanceCollectionEnabled = true
        assertTrue(performance.isPerformanceCollectionEnabled)
    }

    @Test
    fun `a trace records metrics while running and attributes at any time`() {
        val trace: Trace = Firebase.performance.newTrace("compat_trace")
        assertEquals("compat_trace", trace.name)
        trace.putMetric("early", 1)
        trace.incrementMetric("early", 1)
        assertEquals(0L, trace.getLongMetric("early")) // not started yet
        trace.putAttribute("before", "start")

        trace.start()
        assertTrue(trace.isStarted)
        trace.putMetric("requests", 2)
        trace.incrementMetric("requests", 3)
        trace.incrementMetric("created", 4)
        assertEquals(5L, trace.getLongMetric("requests"))
        assertEquals(4L, trace.getLongMetric("created"))
        assertEquals(0L, trace.getLongMetric("missing"))
        trace.putAttribute("first", "one")
        trace.putAttribute("second", "two")
        assertEquals("one", trace.getAttribute("first"))
        assertEquals(mapOf("before" to "start", "first" to "one", "second" to "two"), trace.attributes)
        trace.removeAttribute("first")
        assertNull(trace.getAttribute("first"))
        trace.stop()
        assertTrue(trace.isStopped)

        trace.putMetric("requests", 100)
        trace.incrementMetric("requests", 100)
        assertEquals(5L, trace.getLongMetric("requests")) // stopped
        trace.putAttribute("after", "stop")
        assertEquals(mapOf("before" to "start", "second" to "two", "after" to "stop"), trace.attributes)
    }

    @Test
    fun `startTrace and the trace blocks start and stop the trace`() {
        val started = FirebasePerformance.startTrace("compat_started")
        assertTrue(started.isStarted)
        started.putMetric("count", 1)
        assertEquals(1L, started.getLongMetric("count"))
        started.stop()

        var inBlock: Trace? = null
        val fromBlock = trace("compat_block") {
            inBlock = this
            putMetric("count", 7)
            getLongMetric("count")
        }
        assertEquals(7L, fromBlock)
        assertTrue(inBlock!!.isStopped)

        val fromTraceBlock = Firebase.performance.newTrace("compat_trace_block").trace {
            putAttribute("key", "value")
            getAttribute("key")
        }
        assertEquals("value", fromTraceBlock)

        var inMetricBlock: HttpMetric? = null
        Firebase.performance.newHttpMetric("https://example.com/", FirebasePerformance.HttpMethod.POST).trace {
            inMetricBlock = this
            setHttpResponseCode(201)
        }
        assertEquals(201, inMetricBlock!!.httpResponseCode)
        assertTrue(inMetricBlock!!.isStopped)
    }

    @Test
    fun `an http metric records its values`() {
        val metric: HttpMetric = Firebase.performance.newHttpMetric("https://example.com/data.json", FirebasePerformance.HttpMethod.GET)
        assertEquals("https://example.com/data.json", metric.url)
        assertEquals("GET", metric.httpMethod)
        metric.start()
        metric.putAttribute("first", "one")
        metric.putAttribute("second", "two")
        assertEquals("one", metric.getAttribute("first"))
        assertEquals(mapOf("first" to "one", "second" to "two"), metric.attributes)
        metric.removeAttribute("first")
        assertNull(metric.getAttribute("first"))
        metric.setHttpResponseCode(200)
        metric.setRequestPayloadSize(0)
        metric.setResponsePayloadSize(1024)
        metric.setResponseContentType("application/json")
        metric.stop()
        assertEquals(200, metric.httpResponseCode)
        assertEquals(0L, metric.requestPayloadSize)
        assertEquals(1024L, metric.responsePayloadSize)
        assertEquals("application/json", metric.responseContentType)
        assertTrue(metric.isStarted)
        assertTrue(metric.isStopped)

        val fromUrl = Firebase.performance.newHttpMetric(URL("https://example.com/data.json"), FirebasePerformance.HttpMethod.PUT)
        assertEquals("https://example.com/data.json", fromUrl.url)
        assertEquals("PUT", fromUrl.httpMethod)
        assertNull(fromUrl.httpResponseCode)
    }

    @Test
    fun `a trace increments atomically from several threads`() {
        val trace = FirebasePerformance.getInstance().newTrace("concurrent").apply { start() }
        val threads = List(8) { thread { repeat(1_000) { trace.incrementMetric("hits", 1) } } }
        threads.forEach { it.join() }
        trace.stop()
        assertEquals(8_000L, trace.getLongMetric("hits"))
    }

    @Test
    fun `a trace round trips its name, metrics and attributes through a parcel`() {
        val trace = FirebasePerformance.startTrace("parcelled").apply {
            putMetric("count", 3)
            putAttribute("key", "value")
            stop()
        }
        val parcel = Parcel.obtain()
        parcel.writeParcelable(trace, 0)
        parcel.setDataPosition(0)
        val copy = parcel.readParcelable<Trace>(null)!!
        assertEquals("parcelled", copy.name)
        assertEquals(3L, copy.getLongMetric("count"))
        assertEquals(mapOf("key" to "value"), copy.attributes)
        assertFalse(copy.isStarted)
    }

    @Test
    fun `constants have the Android SDK values`() {
        assertEquals(100, FirebasePerformance.MAX_TRACE_NAME_LENGTH)
        assertEquals(40, Trace.MAX_ATTRIBUTE_KEY_LENGTH)
        assertEquals(100, Trace.MAX_ATTRIBUTE_VALUE_LENGTH)
        assertEquals(5, Trace.MAX_TRACE_CUSTOM_ATTRIBUTES)
        assertEquals(100, Trace.MAX_TRACE_NAME_LENGTH)
        assertEquals(40, HttpMetric.MAX_ATTRIBUTE_KEY_LENGTH)
        assertEquals(100, HttpMetric.MAX_ATTRIBUTE_VALUE_LENGTH)
        assertEquals(5, HttpMetric.MAX_TRACE_CUSTOM_ATTRIBUTES)
        assertEquals(100, HttpMetric.MAX_TRACE_NAME_LENGTH)
        assertEquals(
            listOf("GET", "PUT", "POST", "DELETE", "HEAD", "PATCH", "OPTIONS", "TRACE", "CONNECT"),
            listOf(
                FirebasePerformance.HttpMethod.GET, FirebasePerformance.HttpMethod.PUT, FirebasePerformance.HttpMethod.POST,
                FirebasePerformance.HttpMethod.DELETE, FirebasePerformance.HttpMethod.HEAD, FirebasePerformance.HttpMethod.PATCH,
                FirebasePerformance.HttpMethod.OPTIONS, FirebasePerformance.HttpMethod.TRACE, FirebasePerformance.HttpMethod.CONNECT
            )
        )
        assertEquals("compat_annotated", annotated())
    }

    @AddTrace(name = "compat_annotated")
    private fun annotated(): String = "compat_annotated"
}
