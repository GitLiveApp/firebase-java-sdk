package com.google.firebase.perf.metrics

/**
 * A metric of one HTTP request, as the Android SDK's com.google.firebase.perf.metrics.HttpMetric; created with
 * [com.google.firebase.perf.FirebasePerformance.newHttpMetric]. Kept in memory: the values and attributes are
 * recorded and nothing is reported.
 */
class HttpMetric internal constructor(
    /** The request URL. */
    val url: String,
    /** The HTTP method, one of [com.google.firebase.perf.FirebasePerformance.HttpMethod]. */
    val httpMethod: String
) {
    private val customAttributes = linkedMapOf<String, String>()

    /** The value last given to [setHttpResponseCode], or null. */
    @get:Synchronized
    var httpResponseCode: Int? = null
        private set

    /** The value last given to [setRequestPayloadSize], or null. */
    @get:Synchronized
    var requestPayloadSize: Long? = null
        private set

    /** The value last given to [setResponseContentType], or null. */
    @get:Synchronized
    var responseContentType: String? = null
        private set

    /** The value last given to [setResponsePayloadSize], or null. */
    @get:Synchronized
    var responsePayloadSize: Long? = null
        private set

    /** Whether [start] has been called. */
    @get:Synchronized
    var isStarted: Boolean = false
        private set

    /** Whether [stop] has been called. */
    @get:Synchronized
    var isStopped: Boolean = false
        private set

    /** The value of the custom attribute, or null if it is not set. */
    @Synchronized
    fun getAttribute(attribute: String): String? = customAttributes[attribute]

    /** All custom attributes of this metric. */
    val attributes: Map<String, String>
        @Synchronized get() = customAttributes.toMap()

    /** Sets a custom attribute to the given value. */
    @Synchronized
    fun putAttribute(attribute: String, value: String) {
        customAttributes[attribute] = value
    }

    /** Removes a custom attribute. */
    @Synchronized
    fun removeAttribute(attribute: String) {
        customAttributes.remove(attribute)
    }

    /** Sets the HTTP response status code. */
    @Synchronized
    fun setHttpResponseCode(responseCode: Int) {
        httpResponseCode = responseCode
    }

    /** Sets the size of the request payload in bytes. */
    @Synchronized
    fun setRequestPayloadSize(bytes: Long) {
        requestPayloadSize = bytes
    }

    /** Sets the content type of the response. */
    @Synchronized
    fun setResponseContentType(contentType: String?) {
        responseContentType = contentType
    }

    /** Sets the size of the response payload in bytes. */
    @Synchronized
    fun setResponsePayloadSize(bytes: Long) {
        responsePayloadSize = bytes
    }

    /** Marks the start of the request. */
    @Synchronized
    fun start() {
        isStarted = true
    }

    /** Marks the end of the response; on Android this reports the metric, here it only records that it ended. */
    @Synchronized
    fun stop() {
        if (isStarted) isStopped = true
    }

    override fun toString(): String = "HttpMetric($httpMethod $url)"

    companion object {
        /** Maximum length of a custom attribute key. */
        const val MAX_ATTRIBUTE_KEY_LENGTH = 40

        /** Maximum length of a custom attribute value. */
        const val MAX_ATTRIBUTE_VALUE_LENGTH = 100

        /** Maximum number of custom attributes. */
        const val MAX_TRACE_CUSTOM_ATTRIBUTES = 5

        /** Maximum length of a trace name. */
        const val MAX_TRACE_NAME_LENGTH = 100
    }
}
