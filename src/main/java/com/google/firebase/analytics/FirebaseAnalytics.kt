/*
 * The entry point of Firebase Analytics, as the Android SDK's com.google.firebase.analytics.FirebaseAnalytics. Google
 * Analytics has no client for the JVM, so this is a no-op: events, user properties and consent are accepted and dropped,
 * and the identifiers are null. It exists so that code written against the Android SDK, such as firebase-kotlin-sdk's
 * common code, compiles and runs on the JVM.
 */
package com.google.firebase.analytics

import android.app.Activity
import android.content.Context
import android.os.Bundle
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks

/**
 * The top level Firebase Analytics singleton, as in the Firebase Android SDK; obtained with [getInstance] or
 * `Firebase.analytics`. Every call is a no-op on the JVM.
 */
class FirebaseAnalytics private constructor() {

    /** Logs an app event; the event is dropped on the JVM. See [Event] and [Param] for the recommended names. */
    fun logEvent(name: String, params: Bundle?) = Unit

    /** Deprecated in the Android SDK: sets the current screen. Log a [Event.SCREEN_VIEW] event instead. */
    @Deprecated("Log a SCREEN_VIEW event with the SCREEN_NAME and SCREEN_CLASS parameters instead")
    fun setCurrentScreen(activity: Activity, screenName: String?, screenClassOverride: String?) = Unit

    /** Sets the parameters added to every event; null clears them. */
    fun setDefaultEventParameters(parameters: Bundle?) = Unit

    /** Sets a user property to the given value; null removes it. */
    fun setUserProperty(name: String, value: String?) = Unit

    /** Sets the applicable end user consent state. */
    fun setConsent(consentSettings: Map<ConsentType, ConsentStatus>) = Unit

    /** Sets whether analytics collection is enabled for this app on this device. */
    fun setAnalyticsCollectionEnabled(enabled: Boolean) = Unit

    /** Sets the user ID property; null removes it. */
    fun setUserId(id: String?) = Unit

    /** Sets the duration of inactivity that terminates the current session, in milliseconds. */
    fun setSessionTimeoutDuration(milliseconds: Long) = Unit

    /** The app instance ID: a task completed with null, as the JVM has no analytics installation. */
    fun getAppInstanceId(): Task<String?> = Tasks.forResult(null)

    /** The Firebase Instance ID: always null on the JVM. */
    @Deprecated("Use getAppInstanceId()", ReplaceWith("getAppInstanceId()"))
    fun getFirebaseInstanceId(): String? = null

    /** The session ID: a task completed with null, as the JVM has no analytics session. */
    fun getSessionId(): Task<Long?> = Tasks.forResult(null)

    /** Clears all analytics data for this app from the device and resets the app instance ID. */
    fun resetAnalyticsData() = Unit

    override fun toString(): String = "FirebaseAnalytics"

    /** The recommended event names, as in the Android SDK. */
    open class Event protected constructor() {
        companion object {
            const val ADD_PAYMENT_INFO = "add_payment_info"
            const val ADD_SHIPPING_INFO = "add_shipping_info"
            const val ADD_TO_CART = "add_to_cart"
            const val ADD_TO_WISHLIST = "add_to_wishlist"
            const val AD_IMPRESSION = "ad_impression"
            const val APP_OPEN = "app_open"
            const val BEGIN_CHECKOUT = "begin_checkout"
            const val CAMPAIGN_DETAILS = "campaign_details"
            const val EARN_VIRTUAL_CURRENCY = "earn_virtual_currency"
            const val GENERATE_LEAD = "generate_lead"
            const val IN_APP_PURCHASE = "in_app_purchase"
            const val JOIN_GROUP = "join_group"
            const val LEVEL_END = "level_end"
            const val LEVEL_START = "level_start"
            const val LEVEL_UP = "level_up"
            const val LOGIN = "login"
            const val POST_SCORE = "post_score"
            const val PURCHASE = "purchase"
            const val REFUND = "refund"
            const val REMOVE_FROM_CART = "remove_from_cart"
            const val SCREEN_VIEW = "screen_view"
            const val SEARCH = "search"
            const val SELECT_CONTENT = "select_content"
            const val SELECT_ITEM = "select_item"
            const val SELECT_PROMOTION = "select_promotion"
            const val SHARE = "share"
            const val SIGN_UP = "sign_up"
            const val SPEND_VIRTUAL_CURRENCY = "spend_virtual_currency"
            const val TUTORIAL_BEGIN = "tutorial_begin"
            const val TUTORIAL_COMPLETE = "tutorial_complete"
            const val UNLOCK_ACHIEVEMENT = "unlock_achievement"
            const val VIEW_CART = "view_cart"
            const val VIEW_ITEM = "view_item"
            const val VIEW_ITEM_LIST = "view_item_list"
            const val VIEW_PROMOTION = "view_promotion"
            const val VIEW_SEARCH_RESULTS = "view_search_results"
        }
    }

    /** The recommended parameter names, as in the Android SDK. */
    open class Param protected constructor() {
        companion object {
            const val ACHIEVEMENT_ID = "achievement_id"
            const val ACLID = "aclid"
            const val AD_FORMAT = "ad_format"
            const val AD_PLATFORM = "ad_platform"
            const val AD_SOURCE = "ad_source"
            const val AD_UNIT_NAME = "ad_unit_name"
            const val AFFILIATION = "affiliation"
            const val CAMPAIGN = "campaign"
            const val CAMPAIGN_ID = "campaign_id"
            const val CHARACTER = "character"
            const val CONTENT = "content"
            const val CONTENT_TYPE = "content_type"
            const val COUPON = "coupon"
            const val CP1 = "cp1"
            const val CREATIVE_FORMAT = "creative_format"
            const val CREATIVE_NAME = "creative_name"
            const val CREATIVE_SLOT = "creative_slot"
            const val CURRENCY = "currency"
            const val DESTINATION = "destination"
            const val DISCOUNT = "discount"
            const val END_DATE = "end_date"
            const val EXTEND_SESSION = "extend_session"
            const val FLIGHT_NUMBER = "flight_number"
            const val FREE_TRIAL = "free_trial"
            const val GROUP_ID = "group_id"
            const val INDEX = "index"
            const val ITEMS = "items"
            const val ITEM_BRAND = "item_brand"
            const val ITEM_CATEGORY = "item_category"
            const val ITEM_CATEGORY2 = "item_category2"
            const val ITEM_CATEGORY3 = "item_category3"
            const val ITEM_CATEGORY4 = "item_category4"
            const val ITEM_CATEGORY5 = "item_category5"
            const val ITEM_ID = "item_id"
            const val ITEM_LIST_ID = "item_list_id"
            const val ITEM_LIST_NAME = "item_list_name"
            const val ITEM_NAME = "item_name"
            const val ITEM_VARIANT = "item_variant"
            const val LEVEL = "level"
            const val LEVEL_NAME = "level_name"
            const val LOCATION = "location"
            const val LOCATION_ID = "location_id"
            const val MARKETING_TACTIC = "marketing_tactic"
            const val MEDIUM = "medium"
            const val METHOD = "method"
            const val NUMBER_OF_NIGHTS = "number_of_nights"
            const val NUMBER_OF_PASSENGERS = "number_of_passengers"
            const val NUMBER_OF_ROOMS = "number_of_rooms"
            const val ORIGIN = "origin"
            const val PAYMENT_TYPE = "payment_type"
            const val PRICE = "price"
            const val PRICE_IS_DISCOUNTED = "price_is_discounted"
            const val PRODUCT_ID = "product_id"
            const val PRODUCT_NAME = "product_name"
            const val PROMOTION_ID = "promotion_id"
            const val PROMOTION_NAME = "promotion_name"
            const val QUANTITY = "quantity"
            const val SCORE = "score"
            const val SCREEN_CLASS = "screen_class"
            const val SCREEN_NAME = "screen_name"
            const val SEARCH_TERM = "search_term"
            const val SHIPPING = "shipping"
            const val SHIPPING_TIER = "shipping_tier"
            const val SOURCE = "source"
            const val SOURCE_PLATFORM = "source_platform"
            const val START_DATE = "start_date"
            const val SUBSCRIPTION = "subscription"
            const val SUCCESS = "success"
            const val TAX = "tax"
            const val TERM = "term"
            const val TRANSACTION_ID = "transaction_id"
            const val TRAVEL_CLASS = "travel_class"
            const val VALUE = "value"
            const val VIRTUAL_CURRENCY_NAME = "virtual_currency_name"
        }
    }

    /** The recommended user property names, as in the Android SDK. */
    open class UserProperty protected constructor() {
        companion object {
            const val ALLOW_AD_PERSONALIZATION_SIGNALS = "allow_personalized_ads"
            const val SIGN_UP_METHOD = "sign_up_method"
        }
    }

    /** The type of consent to set, as in the Android SDK. */
    enum class ConsentType {
        AD_STORAGE,
        ANALYTICS_STORAGE,
        AD_USER_DATA,
        AD_PERSONALIZATION
    }

    /** The status value of a consent type, as in the Android SDK. */
    enum class ConsentStatus {
        GRANTED,
        DENIED
    }

    companion object {
        private val instance = FirebaseAnalytics()

        /** The analytics singleton; the context is ignored on the JVM. */
        @JvmStatic
        fun getInstance(context: Context): FirebaseAnalytics = instance
    }
}
