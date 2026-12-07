package com.google.firebase.auth

import android.app.Activity
import android.net.Uri
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebasePlatform
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.internal.InternalAuthProvider
import com.google.firebase.internal.InternalTokenResult
import com.google.firebase.internal.api.FirebaseNoSignedInUserException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.Base64
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

internal val jsonParser = Json { ignoreUnknownKeys = true }

class UrlFactory(
    private val app: FirebaseApp,
    private val emulatorUrl: String? = null
) {
    fun buildUrl(uri: String): String = "${emulatorUrl ?: "https://"}$uri?key=${app.options.apiKey}"
}

@Serializable
data class FirebaseUserImpl internal constructor(
    @Transient
    private val app: FirebaseApp = FirebaseApp.getInstance(),
    override val isAnonymous: Boolean,
    override val uid: String,
    val idToken: String,
    val refreshToken: String,
    val expiresIn: Int,
    val createdAt: Long,
    @SerialName("email")
    private val storedEmail: String?,
    @SerialName("photoUrl")
    private val storedPhotoUrl: String?,
    @SerialName("displayName")
    private val storedDisplayName: String?,
    @SerialName("phoneNumber")
    private val storedPhoneNumber: String? = null,
    @SerialName("isEmailVerified")
    private val storedEmailVerified: Boolean = false,
    val lastSignInAt: Long,
    val providerIds: List<String> = emptyList(),
    val tokenIssuedAt: Long,
    @Transient
    private val urlFactory: UrlFactory = UrlFactory(app)
) : FirebaseUser() {
    constructor(
        app: FirebaseApp,
        data: JsonObject,
        isAnonymous: Boolean = data["isAnonymous"]?.jsonPrimitive?.booleanOrNull ?: false,
        email: String? = data.getOrElse("email") { null }?.jsonPrimitive?.contentOrNull,
        photoUrl: String? = data.getOrElse("photoUrl") { null }?.jsonPrimitive?.contentOrNull,
        displayName: String? = data.getOrElse("displayName") { null }?.jsonPrimitive?.contentOrNull,
        phoneNumber: String? = data["phoneNumber"]?.jsonPrimitive?.contentOrNull,
        isEmailVerified: Boolean = (data["isEmailVerified"] ?: data["emailVerified"])?.jsonPrimitive?.booleanOrNull ?: false,
        createdAt: Long = if ("uid" in data && "tokenIssuedAt" !in data) 0 else data["createdAt"]?.jsonPrimitive?.longOrNull ?: 0,
        lastSignInAt: Long = (data["lastSignInAt"] ?: data["lastLoginAt"])?.jsonPrimitive?.longOrNull ?: if ("uid" in data) 0 else System.currentTimeMillis(),
        existingProviderData: List<UserInfo> = emptyList(),
        urlFactory: UrlFactory = UrlFactory(app)
    ) : this(
        app = app,
        isAnonymous = isAnonymous,
        uid =
        responseUid(data, data["idToken"]?.jsonPrimitive?.contentOrNull ?: data.getValue("id_token").jsonPrimitive.content),
        idToken = data["idToken"]?.jsonPrimitive?.contentOrNull ?: data.getValue("id_token").jsonPrimitive.content,
        refreshToken = data["refreshToken"]?.jsonPrimitive?.contentOrNull ?: data.getValue("refresh_token").jsonPrimitive.content,
        expiresIn = data["expiresIn"]?.jsonPrimitive?.intOrNull ?: data.getValue("expires_in").jsonPrimitive.int,
        createdAt = createdAt,
        storedEmail = email,
        storedPhotoUrl = photoUrl ?: data["photo_url"]?.jsonPrimitive?.contentOrNull,
        storedDisplayName = displayName ?: data["display_name"]?.jsonPrimitive?.contentOrNull,
        storedPhoneNumber = phoneNumber,
        storedEmailVerified = isEmailVerified,
        lastSignInAt = lastSignInAt,
        providerIds = resolveProviderIds(data, existingProviderData, email, phoneNumber, isAnonymous),
        // Old persisted users mixed account creation and token time; refresh rather than extend their token lifetime.
        tokenIssuedAt = data["tokenIssuedAt"]?.jsonPrimitive?.longOrNull ?: if ("uid" in data) 0 else System.currentTimeMillis(),
        urlFactory = urlFactory
    )

    override val metadata: FirebaseUserMetadata
        get() = FirebaseUserMetadata(createdAt, lastSignInAt)

    /**
     * The Android SDK's FirebaseUser is one mutable object that reload and the profile updates change in place. Here each
     * change replaces the current user with a new instance, so an instance an app kept reads its profile from the current
     * user when that is the same account, and an app's reference sees what the Android SDK's would.
     */
    private val live: FirebaseUserImpl
        get() = FirebaseAuth.getInstance(app).user?.takeIf { it.uid == uid } ?: this

    override val email: String? get() = live.storedEmail

    val photoUrlString: String? get() = live.storedPhotoUrl

    override val displayName: String? get() = live.storedDisplayName

    override val phoneNumber: String? get() = live.storedPhoneNumber

    override val isEmailVerified: Boolean get() = live.storedEmailVerified

    override val photoUrl: Uri?
        get() = photoUrlString?.let(Uri::parse)

    override val providerData: List<UserInfo>
        get() = providerIds.map { provider -> ProviderUserInfo(displayName, email, phoneNumber, photoUrlString, provider, uid, isEmailVerified) }

    override val providerId: String
        get() = FirebaseAuthProvider.PROVIDER_ID

    /** The ID token's claims; empty when the token is not a JWT, as a test double's may not be. */
    val claims: Map<String, Any?> by lazy {
        runCatching {
            jsonParser
                .parseToJsonElement(String(Base64.getUrlDecoder().decode(idToken.split(".")[1])))
                .jsonObject
                .run { value as? Map<String, Any?>? }
                .orEmpty()
        }.getOrDefault(emptyMap())
    }

    internal val JsonElement.value get(): Any? =
        when (this) {
            is JsonNull -> null
            is JsonArray -> map { it.value }
            is JsonObject -> jsonObject.mapValues { (_, it) -> it.value }
            // Numbers keep the types the Android SDK's JSON parsing gives them: whole numbers are Int (the interop
            // GetTokenResult casts the exp, iat and auth_time claims to Integer), larger ones Long, the rest Double.
            is JsonPrimitive -> if (isString) content else booleanOrNull ?: intOrNull ?: longOrNull ?: doubleOrNull ?: content
            else -> TODO()
        }

    override fun delete(): Task<Void> {
        val source = TaskCompletionSource<Void>()
        val body = JsonObject(mapOf("idToken" to JsonPrimitive(idToken))).toString().toRequestBody(FirebaseAuth.getInstance(app).json)
        val request =
            Request
                .Builder()
                .url(urlFactory.buildUrl("www.googleapis.com/identitytoolkit/v3/relyingparty/deleteAccount"))
                .post(body)
                .build()
        FirebaseAuth.getInstance(app).client.newCall(request).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(FirebaseException(e.toString(), e))
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    if (!response.isSuccessful) {
                        FirebaseAuth.getInstance(app).signOut()
                        source.setException(
                            FirebaseAuth.getInstance(app).createAuthInvalidUserException(
                                "deleteAccount",
                                request,
                                response
                            )
                        )
                    } else {
                        // Deleting the signed-in user signs out, as in the Android SDK.
                        FirebaseAuth.getInstance(app).let { auth -> if (auth.user?.uid == uid) auth.signOut() }
                        source.setResult(null)
                    }
                }
            }
        )
        return source.task
    }

    override fun updateEmail(email: String): Task<Unit> = FirebaseAuth.getInstance(app).updateEmail(email)

    /** Refreshes the token, then the profile, so a verified or changed email is visible on the current user. */
    override fun reload(): Task<Void> {
        val source = TaskCompletionSource<FirebaseUserImpl>()
        val auth = FirebaseAuth.getInstance(app)
        auth.refreshToken(this, source) { it }
        return source.task.onSuccessTask { auth.updateByGetAccountInfo().onSuccessTask { Tasks.forResult<Void>(null) } }
    }

    override fun verifyBeforeUpdateEmail(
        newEmail: String,
        actionCodeSettings: ActionCodeSettings?
    ): Task<Void> =
        FirebaseAuth.getInstance(app).sendOobCode(
            "verifyEmail",
            this,
            OobRequestType.VERIFY_AND_CHANGE_EMAIL,
            mapOf("email" to JsonPrimitive(email), "newEmail" to JsonPrimitive(newEmail)),
            actionCodeSettings
        )

    override fun getIdToken(forceRefresh: Boolean) = FirebaseAuth.getInstance(app).getAccessToken(forceRefresh)

    override fun updateProfile(request: UserProfileChangeRequest): Task<Unit> = FirebaseAuth.getInstance(app).updateProfile(request)

    override fun linkWithCredential(credential: AuthCredential): Task<AuthResult> =
        FirebaseAuth.getInstance(app).linkWithCredential(this, credential)

    override fun sendEmailVerification(actionCodeSettings: ActionCodeSettings?): Task<Void> =
        FirebaseAuth.getInstance(app).sendOobCode("sendEmailVerification", this, OobRequestType.VERIFY_EMAIL, emptyMap(), actionCodeSettings)

    override fun updatePhoneNumber(credential: PhoneAuthCredential): Task<Void> =
        FirebaseAuth.getInstance(app).updatePhoneNumber(this, credential)

    fun updateProfile(
        displayName: String?,
        photoUrl: String?
    ): Task<Unit> {
        val request =
            UserProfileChangeRequest
                .Builder()
                .apply { setDisplayName(displayName) }
                .apply { setPhotoUri(photoUrl?.let { Uri.parse(it) }) }
                .build()
        return FirebaseAuth.getInstance(app).updateProfile(request)
    }
}

private fun resolveProviderIds(
    data: JsonObject,
    existingProviderData: List<UserInfo>,
    email: String?,
    phoneNumber: String?,
    isAnonymous: Boolean
): List<String> {
    val stored =
        data["providerIds"]
            ?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            .orEmpty()
    val nested =
        data["providerUserInfo"]
            ?.jsonArray
            ?.mapNotNull { it.jsonObject["providerId"]?.jsonPrimitive?.contentOrNull }
            .orEmpty()
    val direct = listOfNotNull(data["providerId"]?.jsonPrimitive?.contentOrNull)
    val explicit = existingProviderData.map { it.providerId } + stored + nested + direct
    val inferred =
        if (explicit.isEmpty()) {
            when {
                isAnonymous -> emptyList()
                phoneNumber != null -> listOf("phone")
                email != null -> listOf("password")
                else -> emptyList()
            }
        } else {
            emptyList()
        }
    val phoneProvider = if (!isAnonymous && phoneNumber != null) listOf("phone") else emptyList()
    return (explicit + inferred + phoneProvider).distinct()
}

class FirebaseAuth constructor(
    val app: FirebaseApp
) : InternalAuthProvider {
    internal val json = "application/json; charset=utf-8".toMediaType()
    internal val client: OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

    private fun enqueueAuthPost(
        url: String,
        body: RequestBody,
        setResult: (responseBody: String) -> FirebaseUserImpl?
    ): TaskCompletionSource<AuthResult> {
        val source = TaskCompletionSource<AuthResult>()
        val request = Request.Builder()
            .url(urlFactory.buildUrl(url))
            .post(body)
            .build()

        client.newCall(request).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(FirebaseException(e.toString(), e))
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    try {
                        if (!response.isSuccessful) {
                            source.setException(
                                createAuthInvalidUserException("accounts", request, response)
                            )
                        } else {
                            val responseBody = response.body?.use { it.string() }
                            if (responseBody == null) {
                                source.setException(
                                    FirebaseAuthInvalidUserException("UNKNOWN_ERROR", "accounts API returned an empty response.")
                                )
                            } else {
                                val data = jsonParser.parseToJsonElement(responseBody).jsonObject
                                user = setResult(responseBody)
                                source.setResult(
                                    AuthResultImpl(
                                        user,
                                        AdditionalUserInfoImpl.from(data, newUserByDefault = url.endsWith("signUp") || url.endsWith("signupNewUser")),
                                        AdditionalUserInfoImpl.credentialOf(data)
                                    )
                                )
                            }
                        }
                    } catch (exception: Exception) {
                        source.setException(exception)
                    }
                }
            }
        )
        return source
    }

    companion object {
        @JvmStatic
        fun getInstance(): FirebaseAuth = getInstance(FirebaseApp.getInstance())

        @JvmStatic
        fun getInstance(app: FirebaseApp): FirebaseAuth = app.get(FirebaseAuth::class.java)

        private const val REFRESH_TOKEN_TAG = "refresh_token_tag"
    }

    private val internalIdTokenListeners = CopyOnWriteArrayList<com.google.firebase.auth.internal.IdTokenListener>()
    private val idTokenListeners = CopyOnWriteArrayList<IdTokenListener>()
    private val authStateListeners = CopyOnWriteArrayList<AuthStateListener>()

    val currentUser: FirebaseUser?
        get() = user

    val FirebaseApp.key get() = "com.google.firebase.auth.FIREBASE_USER${"[$name]".takeUnless { isDefaultApp }.orEmpty()}"

    internal var user: FirebaseUserImpl? =
        FirebasePlatform.firebasePlatform
            .runCatching { retrieve(app.key)?.let { FirebaseUserImpl(app, data = jsonParser.parseToJsonElement(it).jsonObject) } }
            .onFailure { it.printStackTrace() }
            .getOrNull()

        private set(value) {
            if (field != value) {
                val prev = field
                field = value

                if (value == null) {
                    FirebasePlatform.firebasePlatform.clear(app.key)
                } else {
                    FirebasePlatform.firebasePlatform.store(app.key, jsonParser.encodeToString(FirebaseUserImpl.serializer(), value))
                }

                FirebasePlatform.firebasePlatform.mainScope.launch {
                    if (prev?.uid != value?.uid) {
                        authStateListeners.forEach { l -> l.onAuthStateChanged(this@FirebaseAuth) }
                    }

                    if (prev?.idToken != value?.idToken) {
                        val result = InternalTokenResult(value?.idToken)
                        for (listener in internalIdTokenListeners) {
                            Log.i("FirebaseAuth", "Calling onIdTokenChanged for ${value?.uid} on listener $listener")
                            listener.onIdTokenChanged(result)
                        }
                        for (listener in idTokenListeners) {
                            listener.onIdTokenChanged(this@FirebaseAuth)
                        }
                    }
                }
            }
        }

    private var urlFactory = UrlFactory(app)

    fun signInAnonymously(): Task<AuthResult> {
        val source = enqueueAuthPost(
            url = "identitytoolkit.googleapis.com/v1/accounts:signUp",
            body = JsonObject(mapOf("returnSecureToken" to JsonPrimitive(true))).toString().toRequestBody(json),
            setResult = { responseBody ->
                FirebaseUserImpl(app, jsonParser.parseToJsonElement(responseBody).jsonObject, isAnonymous = true, urlFactory = urlFactory)
            }
        )
        return source.task
    }

    fun signInWithCustomToken(customToken: String): Task<AuthResult> {
        val source = enqueueAuthPost(
            url = "www.googleapis.com/identitytoolkit/v3/relyingparty/verifyCustomToken",
            body = JsonObject(mapOf("token" to JsonPrimitive(customToken), "returnSecureToken" to JsonPrimitive(true))).toString().toRequestBody(json),
            setResult = { responseBody ->
                FirebaseUserImpl(app, jsonParser.parseToJsonElement(responseBody).jsonObject, urlFactory = urlFactory)
            }
        )
        return source.task.onSuccessTask { signIn ->
            updateByGetAccountInfo().onSuccessTask { Tasks.forResult<AuthResult>(AuthResultImpl(user, signIn?.additionalUserInfo, signIn?.credential)) }
        }
    }

    internal fun updateByGetAccountInfo(): Task<AuthResult> {
        val source = TaskCompletionSource<AuthResult>()

        val body =
            JsonObject(mapOf("idToken" to JsonPrimitive(user?.idToken))).toString().toRequestBody(json)
        val request =
            Request
                .Builder()
                .url(urlFactory.buildUrl("www.googleapis.com/identitytoolkit/v3/relyingparty/getAccountInfo"))
                .post(body)
                .build()

        client.newCall(request).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(FirebaseException(e.toString(), e))
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    if (!response.isSuccessful) {
                        source.setException(
                            createAuthInvalidUserException("updateWithAccountInfo", request, response)
                        )
                    } else {
                        try {
                            val data = jsonParser.parseToJsonElement(response.body?.use { it.string() } ?: "").jsonObject
                            val profile = accountProfile(data)
                            val previous = requireNotNull(user) { "No user for account lookup" }
                            val providerIds =
                                profile["providerUserInfo"]?.jsonArray?.mapNotNull { it.jsonObject["providerId"]?.jsonPrimitive?.contentOrNull }?.distinct().orEmpty()
                            user = previous.copy(
                                uid = responseUid(data, previous.idToken),
                                createdAt = profile["createdAt"]?.jsonPrimitive?.longOrNull ?: previous.createdAt,
                                storedEmail = profile["email"]?.jsonPrimitive?.contentOrNull ?: previous.email,
                                storedPhotoUrl = profile["photoUrl"]?.jsonPrimitive?.contentOrNull ?: previous.photoUrlString,
                                storedDisplayName = profile["displayName"]?.jsonPrimitive?.contentOrNull ?: previous.displayName,
                                storedPhoneNumber = profile["phoneNumber"]?.jsonPrimitive?.contentOrNull ?: previous.phoneNumber,
                                storedEmailVerified = profile["emailVerified"]?.jsonPrimitive?.booleanOrNull ?: previous.isEmailVerified,
                                providerIds = providerIds.ifEmpty { previous.providerIds }
                            )
                            source.setResult(AuthResultImpl(user, null, null))
                        } catch (exception: Exception) {
                            source.setException(exception)
                        }
                    }
                }
            }
        )
        return source.task
    }

    fun createUserWithEmailAndPassword(
        email: String,
        password: String
    ): Task<AuthResult> {
        val source =
            enqueueAuthPost(
                url = "www.googleapis.com/identitytoolkit/v3/relyingparty/signupNewUser",
                body =
                JsonObject(
                    mapOf(
                        "email" to JsonPrimitive(email),
                        "password" to JsonPrimitive(password),
                        "returnSecureToken" to JsonPrimitive(true)
                    )
                ).toString().toRequestBody(json),
                setResult = { responseBody ->
                    FirebaseUserImpl(
                        app = app,
                        data = jsonParser.parseToJsonElement(responseBody).jsonObject,
                        urlFactory = urlFactory
                    )
                }
            )
        return source.task
    }

    fun signInWithEmailAndPassword(
        email: String,
        password: String
    ): Task<AuthResult> {
        val source =
            enqueueAuthPost(
                url = "www.googleapis.com/identitytoolkit/v3/relyingparty/verifyPassword",
                body =
                JsonObject(
                    mapOf(
                        "email" to JsonPrimitive(email),
                        "password" to JsonPrimitive(password),
                        "returnSecureToken" to JsonPrimitive(true)
                    )
                ).toString().toRequestBody(json),
                setResult = { responseBody ->
                    FirebaseUserImpl(app, jsonParser.parseToJsonElement(responseBody).jsonObject, urlFactory = urlFactory)
                }
            )
        return source.task
    }

    internal fun createAuthInvalidUserException(
        action: String,
        request: Request,
        response: Response
    ): FirebaseException =
        authExceptionFor(
            serverMessageOf(response.body?.use { it.string() }.orEmpty()),
            "$action API returned an error, with endpoint [${request.method}] ${request.url.encodedPath} -- response [${response.code}] ${response.message}"
        )

    /** The `error.message` of an Identity Toolkit error body, e.g. `EMAIL_EXISTS` or `WEAK_PASSWORD : Password should be at least 6 characters`. */
    internal fun serverMessageOf(body: String): String =
        runCatching {
            jsonParser
                .parseToJsonElement(body)
                .jsonObject["error"]
                ?.jsonObject
                ?.get("message")
                ?.jsonPrimitive
                ?.contentOrNull
        }.getOrNull() ?: "UNKNOWN_ERROR"

    /**
     * The exception the Android SDK throws for an Identity Toolkit error. Its error codes are the server's behind an
     * `ERROR_` prefix, renamed where the Android SDK renames them, and sorted into the Android SDK's exception classes;
     * a code the Android SDK does not name keeps the server's name behind the prefix, so nothing is lost.
     */
    internal fun authExceptionFor(
        serverMessage: String,
        detail: String
    ): FirebaseException {
        // The server appends a reason to some codes: "WEAK_PASSWORD : Password should be at least 6 characters".
        val serverCode = serverMessage.substringBefore(" :").substringBefore(":").trim()
        val reason = serverMessage.substringAfter(':', "").trim().ifEmpty { null }
        val message = "$serverMessage: $detail"
        return when (serverCode) {
            "EMAIL_EXISTS" -> FirebaseAuthUserCollisionException("ERROR_EMAIL_ALREADY_IN_USE", message)
            "FEDERATED_USER_ID_ALREADY_LINKED" -> FirebaseAuthUserCollisionException("ERROR_CREDENTIAL_ALREADY_IN_USE", message)
            "ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> FirebaseAuthUserCollisionException("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", message)
            "PROVIDER_ALREADY_LINKED" -> FirebaseAuthUserCollisionException("ERROR_PROVIDER_ALREADY_LINKED", message)
            "INVALID_PASSWORD" -> FirebaseAuthInvalidCredentialsException("ERROR_WRONG_PASSWORD", message)
            "INVALID_LOGIN_CREDENTIALS", "INVALID_IDP_RESPONSE" -> FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", message)
            "INVALID_EMAIL" -> FirebaseAuthInvalidCredentialsException("ERROR_INVALID_EMAIL", message)
            "MISSING_EMAIL" -> FirebaseAuthInvalidCredentialsException("ERROR_MISSING_EMAIL", message)
            "MISSING_PASSWORD" -> FirebaseAuthInvalidCredentialsException("ERROR_MISSING_PASSWORD", message)
            "INVALID_CUSTOM_TOKEN" -> FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CUSTOM_TOKEN", message)
            "CUSTOM_TOKEN_MISMATCH" -> FirebaseAuthInvalidCredentialsException("ERROR_CUSTOM_TOKEN_MISMATCH", message)
            "INVALID_CODE" -> FirebaseAuthInvalidCredentialsException("ERROR_INVALID_VERIFICATION_CODE", message)
            "SESSION_EXPIRED" -> FirebaseAuthInvalidCredentialsException("ERROR_SESSION_EXPIRED", message)
            "WEAK_PASSWORD" -> FirebaseAuthWeakPasswordException("ERROR_WEAK_PASSWORD", message, reason)
            "EMAIL_NOT_FOUND", "USER_NOT_FOUND" -> FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", message)
            "USER_DISABLED" -> FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", message)
            "TOKEN_EXPIRED" -> FirebaseAuthInvalidUserException("ERROR_USER_TOKEN_EXPIRED", message)
            "INVALID_ID_TOKEN", "INVALID_REFRESH_TOKEN" -> FirebaseAuthInvalidUserException("ERROR_INVALID_USER_TOKEN", message)
            "INVALID_OOB_CODE" -> FirebaseAuthActionCodeException("ERROR_INVALID_ACTION_CODE", message)
            "EXPIRED_OOB_CODE" -> FirebaseAuthActionCodeException("ERROR_EXPIRED_ACTION_CODE", message)
            "CREDENTIAL_TOO_OLD_LOGIN_AGAIN" -> FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", message)
            "TOO_MANY_ATTEMPTS_TRY_LATER" -> FirebaseTooManyRequestsException(message)
            "OPERATION_NOT_ALLOWED" -> FirebaseAuthException("ERROR_OPERATION_NOT_ALLOWED", message)
            "NO_SUCH_PROVIDER" -> FirebaseAuthException("ERROR_NO_SUCH_PROVIDER", message)
            "UNKNOWN_ERROR" -> FirebaseAuthException("ERROR_INTERNAL_ERROR", message)
            else -> FirebaseAuthException("ERROR_$serverCode", message)
        }
    }

    fun signOut() {
        // cancel token refresher
        client
            .dispatcher
            .queuedCalls()
            .find { it.request().tag() == REFRESH_TOKEN_TAG }
            ?.cancel() ?: {
            client
                .dispatcher
                .runningCalls()
                .find { it.request().tag() == REFRESH_TOKEN_TAG }
                ?.cancel()
        }
        user = null
    }

    override fun getAccessToken(forceRefresh: Boolean): Task<GetTokenResult> {
        val user = user ?: return Tasks.forException(FirebaseNoSignedInUserException("Please sign in before trying to get a token."))

        if (!forceRefresh && user.tokenIssuedAt + user.expiresIn * 1000L - 5 * 60 * 1000 > System.currentTimeMillis()) {
//            Log.i("FirebaseAuth", "returning existing token for user ${user.uid} from getAccessToken")
            return Tasks.forResult(GetTokenResult(user.idToken, user.claims))
        }
//        Log.i("FirebaseAuth", "Refreshing access token forceRefresh=$forceRefresh tokenIssuedAt=${user.tokenIssuedAt} expiresIn=${user.expiresIn}")
        val source = TaskCompletionSource<GetTokenResult>()
        refreshToken(user, source) { GetTokenResult(it.idToken, it.claims) }
        return source.task
    }

    private var refreshSource = TaskCompletionSource<FirebaseUserImpl>().apply { setException(Exception()) }

    internal fun <T> refreshToken(
        user: FirebaseUserImpl,
        source: TaskCompletionSource<T>,
        map: (user: FirebaseUserImpl) -> T?
    ) {
        refreshSource = refreshSource
            .takeUnless { it.task.isComplete }
            ?: enqueueRefreshTokenCall(user)
        refreshSource.task.addOnSuccessListener { source.setResult(map(it)) }
        refreshSource.task.addOnFailureListener { source.setException(FirebaseNetworkException(it.toString())) }
    }

    private fun enqueueRefreshTokenCall(user: FirebaseUserImpl): TaskCompletionSource<FirebaseUserImpl> {
        val source = TaskCompletionSource<FirebaseUserImpl>()
        val body =
            JsonObject(
                mapOf(
                    "refresh_token" to JsonPrimitive(user.refreshToken),
                    "grant_type" to JsonPrimitive("refresh_token")
                )
            ).toString().toRequestBody(json)
        val request =
            Request
                .Builder()
                .url(urlFactory.buildUrl("securetoken.googleapis.com/v1/token"))
                .post(body)
                .tag(REFRESH_TOKEN_TAG)
                .build()

        client.newCall(request).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(e)
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    val responseBody = response.body?.use { it.string() }

                    if (!response.isSuccessful || responseBody == null) {
                        signOutAndFail(authExceptionFor(serverMessageOf(responseBody.orEmpty()), "token API returned an error"))
                    } else {
                        jsonParser.parseToJsonElement(responseBody).jsonObject.apply {
                            val newUser =
                                FirebaseUserImpl(
                                    app = app,
                                    data = this,
                                    isAnonymous = user.isAnonymous,
                                    email = user.email,
                                    photoUrl = user.photoUrlString,
                                    displayName = user.displayName,
                                    phoneNumber = user.phoneNumber,
                                    isEmailVerified = user.isEmailVerified,
                                    createdAt = user.createdAt,
                                    lastSignInAt = user.lastSignInAt,
                                    existingProviderData = user.providerData,
                                    urlFactory = urlFactory
                                )
                            if (newUser.claims["aud"] != app.options.projectId) {
                                signOutAndFail(
                                    FirebaseAuthInvalidUserException(
                                        "ERROR_INVALID_USER_TOKEN",
                                        "Project ID's do not match ${newUser.claims["aud"]} != ${app.options.projectId}: ${newUser.claims}"
                                    )
                                )
                            } else {
                                this@FirebaseAuth.user = newUser
                                source.setResult(newUser)
                            }
                        }
                    }
                }

                private fun signOutAndFail(exception: FirebaseException) {
                    signOut()
                    source.setException(exception)
                }
            }
        )
        return source
    }

    internal fun updateEmail(email: String): Task<Unit> {
        val source = TaskCompletionSource<Unit>()

        val body =
            JsonObject(
                mapOf(
                    "idToken" to JsonPrimitive(user?.idToken),
                    "email" to JsonPrimitive(email),
                    "returnSecureToken" to JsonPrimitive(true)
                )
            ).toString().toRequestBody(json)
        val request =
            Request
                .Builder()
                .url(urlFactory.buildUrl("identitytoolkit.googleapis.com/v1/accounts:update"))
                .post(body)
                .build()

        client.newCall(request).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(FirebaseException(e.toString(), e))
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    if (!response.isSuccessful) {
                        signOut()
                        source.setException(
                            createAuthInvalidUserException(
                                "updateEmail",
                                request,
                                response
                            )
                        )
                    } else {
                        val newBody =
                            jsonParser
                                .parseToJsonElement(
                                    response.body?.use { it.string() } ?: ""
                                ).jsonObject

                        user?.let { prev ->
                            user =
                                FirebaseUserImpl(
                                    app = app,
                                    isAnonymous = prev.isAnonymous,
                                    uid = prev.uid,
                                    idToken = newBody["idToken"]?.jsonPrimitive?.contentOrNull ?: prev.idToken,
                                    refreshToken = newBody["refreshToken"]?.jsonPrimitive?.contentOrNull ?: prev.refreshToken,
                                    expiresIn = newBody["expiresIn"]?.jsonPrimitive?.intOrNull ?: prev.expiresIn,
                                    createdAt = prev.createdAt,
                                    storedEmail = newBody["newEmail"]?.jsonPrimitive?.contentOrNull ?: prev.email,
                                    storedPhotoUrl = newBody["photoUrl"]?.jsonPrimitive?.contentOrNull ?: prev.photoUrlString,
                                    storedDisplayName = newBody["displayName"]?.jsonPrimitive?.contentOrNull ?: prev.displayName,
                                    storedPhoneNumber = prev.phoneNumber,
                                    storedEmailVerified = prev.isEmailVerified,
                                    lastSignInAt = prev.lastSignInAt,
                                    providerIds = prev.providerIds,
                                    tokenIssuedAt = if (newBody["idToken"]?.jsonPrimitive?.contentOrNull != null) System.currentTimeMillis() else prev.tokenIssuedAt,
                                    urlFactory = urlFactory
                                )
                        }
                        source.setResult(null)
                    }
                }
            }
        )
        return source.task
    }

    internal fun updateProfile(request: UserProfileChangeRequest): Task<Unit> {
        val source = TaskCompletionSource<Unit>()

        // As the Android SDK: a field that was not set is left out (the server rejects a JSON null), one set to null is deleted.
        val deleted = listOfNotNull("DISPLAY_NAME".takeIf { request.removeDisplayName }, "PHOTO_URL".takeIf { request.removePhotoUrl })
        val body =
            JsonObject(
                buildMap {
                    put("idToken", JsonPrimitive(user?.idToken))
                    request.displayName?.let { put("displayName", JsonPrimitive(it)) }
                    request.photoUrl?.let { put("photoUrl", JsonPrimitive(it)) }
                    if (deleted.isNotEmpty()) put("deleteAttribute", JsonArray(deleted.map(::JsonPrimitive)))
                    put("returnSecureToken", JsonPrimitive(true))
                }
            ).toString().toRequestBody(json)
        val req =
            Request
                .Builder()
                .url(urlFactory.buildUrl("identitytoolkit.googleapis.com/v1/accounts:update"))
                .post(body)
                .build()

        client.newCall(req).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(FirebaseException(e.toString(), e))
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    if (!response.isSuccessful) {
                        signOut()
                        source.setException(
                            createAuthInvalidUserException(
                                "updateProfile",
                                req,
                                response
                            )
                        )
                    } else {
                        val newBody =
                            jsonParser
                                .parseToJsonElement(
                                    response.body?.use { it.string() } ?: ""
                                ).jsonObject

                        user?.let { prev ->
                            user =
                                FirebaseUserImpl(
                                    app = app,
                                    isAnonymous = prev.isAnonymous,
                                    uid = prev.uid,
                                    idToken = newBody["idToken"]?.jsonPrimitive?.contentOrNull ?: prev.idToken,
                                    refreshToken = newBody["refreshToken"]?.jsonPrimitive?.contentOrNull ?: prev.refreshToken,
                                    expiresIn = newBody["expiresIn"]?.jsonPrimitive?.intOrNull ?: prev.expiresIn,
                                    createdAt = prev.createdAt,
                                    storedEmail = newBody["newEmail"]?.jsonPrimitive?.contentOrNull ?: prev.email,
                                    // A deleted field is absent from the response, so the previous value must not be kept.
                                    storedPhotoUrl = if (request.removePhotoUrl) null else newBody["photoUrl"]?.jsonPrimitive?.contentOrNull ?: prev.photoUrlString,
                                    storedDisplayName = if (request.removeDisplayName) null else newBody["displayName"]?.jsonPrimitive?.contentOrNull ?: prev.displayName,
                                    storedPhoneNumber = prev.phoneNumber,
                                    storedEmailVerified = prev.isEmailVerified,
                                    lastSignInAt = prev.lastSignInAt,
                                    providerIds = prev.providerIds,
                                    tokenIssuedAt = if (newBody["idToken"]?.jsonPrimitive?.contentOrNull != null) System.currentTimeMillis() else prev.tokenIssuedAt,
                                    urlFactory = urlFactory
                                )
                        }
                        source.setResult(null)
                    }
                }
            }
        )
        return source.task
    }

    override fun getUid(): String? = user?.uid

    override fun addIdTokenListener(listener: com.google.firebase.auth.internal.IdTokenListener) {
        internalIdTokenListeners.addIfAbsent(listener)
        FirebasePlatform.firebasePlatform.mainScope.launch {
            listener.onIdTokenChanged(InternalTokenResult(user?.idToken))
        }
    }

    override fun removeIdTokenListener(listener: com.google.firebase.auth.internal.IdTokenListener) {
        internalIdTokenListeners.remove(listener)
    }

    @Synchronized
    fun addAuthStateListener(listener: AuthStateListener) {
        authStateListeners.addIfAbsent(listener)
        FirebasePlatform.firebasePlatform.mainScope.launch {
            listener.onAuthStateChanged(this@FirebaseAuth)
        }
    }

    @Synchronized
    fun removeAuthStateListener(listener: AuthStateListener) {
        authStateListeners.remove(listener)
    }

    // Both are Java interfaces in the Android SDK, so Kotlin lets a lambda stand in for them (`AuthStateListener { }`);
    // declared as fun interfaces here to keep that SAM conversion available on the JVM.
    @FunctionalInterface
    fun interface AuthStateListener {
        fun onAuthStateChanged(auth: FirebaseAuth)
    }

    @FunctionalInterface
    fun interface IdTokenListener {
        fun onIdTokenChanged(auth: FirebaseAuth)
    }

    fun addIdTokenListener(listener: IdTokenListener) {
        idTokenListeners.addIfAbsent(listener)
        FirebasePlatform.firebasePlatform.mainScope.launch {
            listener.onIdTokenChanged(this@FirebaseAuth)
        }
    }

    fun removeIdTokenListener(listener: IdTokenListener) {
        idTokenListeners.remove(listener)
    }

    fun useEmulator(host: String, port: Int) {
        urlFactory = UrlFactory(app, "http://$host:$port/")
        user = user?.copy(urlFactory = urlFactory)
    }

    fun sendPasswordResetEmail(email: String): Task<Void> = sendPasswordResetEmail(email, null)

    fun sendPasswordResetEmail(email: String, settings: ActionCodeSettings?): Task<Void> =
        sendOobCode("sendPasswordResetEmail", null, OobRequestType.PASSWORD_RESET, mapOf("email" to JsonPrimitive(email)), settings)

    /**
     * Posts [fields] with [type] to `accounts:sendOobCode`, the request behind every action email, with [user]'s ID
     * token (refreshed if it has expired) when the action concerns a signed-in account.
     */
    internal fun sendOobCode(
        action: String,
        user: FirebaseUserImpl?,
        type: OobRequestType,
        fields: Map<String, JsonElement>,
        settings: ActionCodeSettings?
    ): Task<Void> {
        val body = mapOf("requestType" to JsonPrimitive(type.name)) + fields + settings?.toRequestFields().orEmpty()
        val url = "identitytoolkit.googleapis.com/v1/accounts:sendOobCode"
        val sent =
            if (user == null) {
                postJson(action, url, JsonObject(body))
            } else {
                freshIdToken(user).onSuccessTask { idToken -> postJson(action, url, JsonObject(body + ("idToken" to JsonPrimitive(idToken)))) }
            }
        return sent.onSuccessTask { Tasks.forResult<Void>(null) }
    }

    /** [user]'s ID token, refreshed through [getAccessToken] when it is the current user's and has expired. */
    internal fun freshIdToken(user: FirebaseUserImpl): Task<String> =
        if (this.user?.uid == user.uid) {
            getAccessToken(false).onSuccessTask { result -> Tasks.forResult(requireNotNull(result?.token) { "No ID token for the current user" }) }
        } else {
            Tasks.forResult(user.idToken)
        }

    /**
     * Posts [body] to [url] and completes with the parsed response, or with the error [createAuthInvalidUserException]
     * reads from an unsuccessful one; the language code, when set, travels as the `X-Firebase-Locale` header.
     */
    private fun postJson(
        action: String,
        url: String,
        body: JsonObject
    ): Task<JsonObject> {
        val source = TaskCompletionSource<JsonObject>()
        val request =
            Request
                .Builder()
                .url(urlFactory.buildUrl(url))
                .post(body.toString().toRequestBody(json))
                .apply { languageCode?.let { header("X-Firebase-Locale", it) } }
                .build()
        client.newCall(request).enqueue(
            object : Callback {
                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    source.setException(FirebaseException(e.toString(), e))
                }

                @Throws(IOException::class)
                override fun onResponse(
                    call: Call,
                    response: Response
                ) {
                    if (!response.isSuccessful) {
                        source.setException(createAuthInvalidUserException(action, request, response))
                    } else {
                        try {
                            val responseBody = response.body?.use { it.string() }.orEmpty().ifBlank { "{}" }
                            source.setResult(jsonParser.parseToJsonElement(responseBody).jsonObject)
                        } catch (exception: Exception) {
                            source.setException(exception)
                        }
                    }
                }
            }
        )
        return source.task
    }

    private fun enqueueEmailAuthPost(
        credential: EmailAuthCredential,
        currentIdToken: String?,
        setResult: (responseBody: String) -> FirebaseUserImpl
    ): Task<AuthResult> {
        val link = credential.emailLink
        val values = linkedMapOf<String, JsonElement>("email" to JsonPrimitive(credential.email))
        val url =
            if (link != null) {
                val code = ActionCodeUrl.parseLink(link)?.code
                    ?: return Tasks.forException(IllegalArgumentException("The email link carries no action code"))
                values["oobCode"] = JsonPrimitive(code)
                "identitytoolkit.googleapis.com/v1/accounts:signInWithEmailLink"
            } else {
                values["password"] = JsonPrimitive(credential.password)
                values["returnSecureToken"] = JsonPrimitive(true)
                // Linking a password sets it on the signed-in account; signing in verifies it.
                if (currentIdToken != null) "identitytoolkit.googleapis.com/v1/accounts:update" else "www.googleapis.com/identitytoolkit/v3/relyingparty/verifyPassword"
            }
        if (currentIdToken != null) {
            values["idToken"] = JsonPrimitive(currentIdToken)
        }
        return enqueueAuthPost(url, JsonObject(values).toString().toRequestBody(json), setResult).task
    }

    /** Links the phone number [credential] verifies to [currentUser], as the Android `updatePhoneNumber` does. */
    internal fun updatePhoneNumber(
        currentUser: FirebaseUserImpl,
        credential: PhoneAuthCredential
    ): Task<Void> = linkWithCredential(currentUser, credential).onSuccessTask { Tasks.forResult<Void>(null) }

    fun signInWithCredential(authCredential: AuthCredential): Task<AuthResult> =
        enqueueCredentialAuthPost(authCredential, currentIdToken = null) { responseBody ->
            FirebaseUserImpl(
                app = app,
                data = jsonParser.parseToJsonElement(responseBody).jsonObject,
                urlFactory = urlFactory
            )
        }

    internal fun linkWithCredential(
        currentUser: FirebaseUserImpl,
        authCredential: AuthCredential
    ): Task<AuthResult> {
        val signedInUser = user
        if (signedInUser == null || signedInUser.uid != currentUser.uid) {
            return Tasks.forException(
                FirebaseAuthInvalidUserException(
                    "ERROR_USER_MISMATCH",
                    "The supplied user is not the currently signed-in user."
                )
            )
        }
        // Linking a password to an account that has one would replace it through accounts:update.
        if (authCredential is EmailAuthCredential && authCredential.password != null && EmailAuthProvider.PROVIDER_ID in signedInUser.providerIds) {
            return Tasks.forException(
                FirebaseAuthUserCollisionException("ERROR_PROVIDER_ALREADY_LINKED", "User has already been linked to the given provider.")
                    .withDetails(signedInUser.email, null)
            )
        }

        return freshIdToken(signedInUser).onSuccessTask { idToken ->
            enqueueCredentialAuthPost(authCredential, currentIdToken = idToken, setResult = { responseBody ->
                val data = jsonParser.parseToJsonElement(responseBody).jsonObject
                val linkedUser =
                    FirebaseUserImpl(
                        app = app,
                        data = data,
                        isAnonymous = false,
                        email = data["email"]?.jsonPrimitive?.contentOrNull ?: signedInUser.email,
                        photoUrl = data["photoUrl"]?.jsonPrimitive?.contentOrNull ?: signedInUser.photoUrlString,
                        displayName = data["displayName"]?.jsonPrimitive?.contentOrNull ?: signedInUser.displayName,
                        phoneNumber = data["phoneNumber"]?.jsonPrimitive?.contentOrNull ?: signedInUser.phoneNumber,
                        isEmailVerified = data["emailVerified"]?.jsonPrimitive?.booleanOrNull ?: signedInUser.isEmailVerified,
                        createdAt = signedInUser.createdAt,
                        lastSignInAt = signedInUser.lastSignInAt,
                        existingProviderData = signedInUser.providerData,
                        urlFactory = urlFactory
                    )
                if (linkedUser.uid != signedInUser.uid) {
                    throw FirebaseAuthInvalidUserException(
                        "ERROR_USER_MISMATCH",
                        "The linked credential returned a different Firebase user."
                    )
                }
                linkedUser
            })
        }
    }

    private fun enqueueCredentialAuthPost(
        authCredential: AuthCredential,
        currentIdToken: String?,
        setResult: (responseBody: String) -> FirebaseUserImpl
    ): Task<AuthResult> =
        when (authCredential) {
            is PhoneAuthCredential -> enqueuePhoneAuthPost(authCredential, currentIdToken, setResult)
            is EmailAuthCredential -> enqueueEmailAuthPost(authCredential, currentIdToken, setResult)
            else -> enqueueIdpAuthPost(authCredential, currentIdToken, setResult)
        }

    private fun enqueueIdpAuthPost(
        authCredential: AuthCredential,
        currentIdToken: String?,
        setResult: (responseBody: String) -> FirebaseUserImpl
    ): Task<AuthResult> {
        val values =
            linkedMapOf<String, JsonElement>(
                "postBody" to JsonPrimitive(authCredential.toIdpPostBody()),
                "requestUri" to JsonPrimitive("http://localhost"),
                "returnIdpCredential" to JsonPrimitive(true),
                "returnSecureToken" to JsonPrimitive(true)
            )
        if (currentIdToken != null) {
            values["idToken"] = JsonPrimitive(currentIdToken)
        }
        return enqueueAuthPost(
            url = "identitytoolkit.googleapis.com/v1/accounts:signInWithIdp",
            body = JsonObject(values).toString().toRequestBody(json),
            setResult = setResult
        ).task
    }

    private fun enqueuePhoneAuthPost(
        credential: PhoneAuthCredential,
        currentIdToken: String?,
        setResult: (responseBody: String) -> FirebaseUserImpl
    ): Task<AuthResult> {
        val values =
            linkedMapOf<String, JsonElement>(
                "sessionInfo" to JsonPrimitive(credential.verificationId),
                "code" to JsonPrimitive(credential.smsCode)
            )
        if (currentIdToken != null) {
            values["idToken"] = JsonPrimitive(currentIdToken)
        }
        return enqueueAuthPost(
            url = "identitytoolkit.googleapis.com/v1/accounts:signInWithPhoneNumber",
            body = JsonObject(values).toString().toRequestBody(json),
            setResult = setResult
        ).task
    }

    /** What an action code is for and which account it concerns, from `accounts:resetPassword` called with the code alone. */
    fun checkActionCode(code: String): Task<ActionCodeResult> =
        postJson("checkActionCode", "identitytoolkit.googleapis.com/v1/accounts:resetPassword", JsonObject(mapOf("oobCode" to JsonPrimitive(code))))
            .onSuccessTask { data -> Tasks.forResult<ActionCodeResult>(ActionCodeResultImpl(requireNotNull(data))) }

    fun confirmPasswordReset(
        code: String,
        newPassword: String
    ): Task<Void> =
        postJson(
            "confirmPasswordReset",
            "identitytoolkit.googleapis.com/v1/accounts:resetPassword",
            JsonObject(mapOf("oobCode" to JsonPrimitive(code), "newPassword" to JsonPrimitive(newPassword)))
        ).onSuccessTask { Tasks.forResult<Void>(null) }

    /** The email a password reset code was issued for, which also checks that the code is valid. */
    fun verifyPasswordResetCode(code: String): Task<String> =
        postJson("verifyPasswordResetCode", "identitytoolkit.googleapis.com/v1/accounts:resetPassword", JsonObject(mapOf("oobCode" to JsonPrimitive(code))))
            .onSuccessTask { data ->
                val response = requireNotNull(data)
                if (response["requestType"]?.jsonPrimitive?.contentOrNull != OobRequestType.PASSWORD_RESET.name) {
                    throw FirebaseAuthActionCodeException("ERROR_INVALID_ACTION_CODE", "The action code is not a password reset code")
                }
                Tasks.forResult(response["email"]?.jsonPrimitive?.contentOrNull ?: throw FirebaseAuthActionCodeException("ERROR_INVALID_ACTION_CODE", "The action code has no email"))
            }

    /** Applies a verification, email recovery or second-factor reversal code. */
    fun applyActionCode(code: String): Task<Void> =
        postJson("applyActionCode", "identitytoolkit.googleapis.com/v1/accounts:update", JsonObject(mapOf("oobCode" to JsonPrimitive(code))))
            .onSuccessTask { Tasks.forResult<Void>(null) }

    @Deprecated("Email enumeration protection hides the sign-in methods of other accounts; Firebase recommends against this call")
    fun fetchSignInMethodsForEmail(email: String): Task<SignInMethodQueryResult> =
        postJson(
            "fetchSignInMethodsForEmail",
            "identitytoolkit.googleapis.com/v1/accounts:createAuthUri",
            JsonObject(mapOf("identifier" to JsonPrimitive(email), "continueUri" to JsonPrimitive("http://localhost")))
        ).onSuccessTask { data ->
            val methods = requireNotNull(data)["signinMethods"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            Tasks.forResult<SignInMethodQueryResult>(SignInMethodQueryResultImpl(methods))
        }

    /** Emails [email] a sign-in link leading to [actionCodeSettings]' URL, which must be handled in the app. */
    fun sendSignInLinkToEmail(
        email: String,
        actionCodeSettings: ActionCodeSettings
    ): Task<Void> {
        if (!actionCodeSettings.canHandleCodeInApp()) {
            return Tasks.forException(IllegalArgumentException("You must set canHandleCodeInApp in your ActionCodeSettings to true for Email-Link Sign-in."))
        }
        return sendOobCode("sendSignInLinkToEmail", null, OobRequestType.EMAIL_SIGNIN, mapOf("email" to JsonPrimitive(email)), actionCodeSettings)
    }

    fun isSignInWithEmailLink(link: String): Boolean = ActionCodeUrl.parseLink(link)?.operation == ActionCodeResult.SIGN_IN_WITH_EMAIL_LINK

    fun signInWithEmailLink(
        email: String,
        link: String
    ): Task<AuthResult> =
        signInWithCredential(EmailAuthProvider.getCredentialWithLink(email, link))

    /** Makes [user], obtained from this port's own sign-in, the current user. */
    fun updateCurrentUser(user: FirebaseUser): Task<Void> {
        val restored = user as? FirebaseUserImpl
            ?: return Tasks.forException(IllegalArgumentException("The user must come from a firebase-java-sdk sign-in"))
        if (restored.claims["aud"] != app.options.projectId) {
            return Tasks.forException(
                FirebaseAuthInvalidUserException("ERROR_INVALID_USER_TOKEN", "The user belongs to a different Firebase project than this app.")
            )
        }
        this.user = restored.copy(app = app, urlFactory = urlFactory)
        return Tasks.forResult<Void>(null)
    }

    // The Android SDK exposes these settings as Java getters and setters, so Kotlin code written against it uses either
    // the property (`auth.languageCode = "fr"`) or the setter (`auth.setLanguageCode("fr")`). A Kotlin property offers only
    // the former, so each has an explicit setter function as well; the property's own setter is renamed and hidden from
    // Java so that the two do not clash on the JVM, where Java callers see exactly the Android SDK's getter and setter.

    /** The language of the emails this instance sends, as the `X-Firebase-Locale` header; null for the project default. */
    @set:JvmSynthetic
    @set:JvmName("setLanguageCodeProperty")
    var languageCode: String? = null

    /** Sets [languageCode], as the Android SDK's Java setter. */
    fun setLanguageCode(languageCode: String?) {
        this.languageCode = languageCode
    }

    /** Sets [languageCode] to the JVM's default locale. */
    fun useAppLanguage() {
        languageCode = Locale.getDefault().toLanguageTag()
    }

    /** The tenant to sign in to. The JVM port signs in to the project's default tenant only, so a tenant cannot be set. */
    @set:JvmSynthetic
    @set:JvmName("setTenantIdProperty")
    var tenantId: String? = null
        set(value) {
            if (value != null) throw UnsupportedOperationException("Multi-tenancy is not supported by firebase-java-sdk")
            field = null
        }

    /** Sets [tenantId], as the Android SDK's Java setter. */
    fun setTenantId(tenantId: String?) {
        this.tenantId = tenantId
    }

    /** The domain hosting the project's sign-in helpers; the JVM port runs no browser flows, so it is only kept. */
    @set:JvmSynthetic
    @set:JvmName("setCustomAuthDomainProperty")
    var customAuthDomain: String? = null

    /** Sets [customAuthDomain], as the Android SDK's Java setter. */
    fun setCustomAuthDomain(customAuthDomain: String?) {
        this.customAuthDomain = customAuthDomain
    }

    val firebaseAuthSettings: FirebaseAuthSettings = FirebaseAuthSettingsImpl()

    /** The result of a provider sign-in started through an Activity; there is never one on the JVM. */
    val pendingAuthResult: Task<AuthResult>? get() = null

    /** reCAPTCHA Enterprise protects phone and email flows on Android; the JVM port has nothing to initialise. */
    fun initializeRecaptchaConfig(): Task<Void> = Tasks.forResult(null)

    /** Revokes an Apple sign-in [token] for the current user, as the Android SDK does before an account deletion. */
    fun revokeAccessToken(token: String): Task<Void> {
        val current = user
            ?: return Tasks.forException(FirebaseNoSignedInUserException("Please sign in before trying to revoke an access token."))
        return freshIdToken(current).onSuccessTask { idToken ->
            postJson(
                "revokeAccessToken",
                "identitytoolkit.googleapis.com/v2/accounts:revokeToken",
                JsonObject(
                    mapOf(
                        "providerId" to JsonPrimitive("apple.com"),
                        "tokenType" to JsonPrimitive("ACCESS_TOKEN"),
                        "token" to JsonPrimitive(token),
                        "idToken" to JsonPrimitive(idToken)
                    )
                )
            )
        }.onSuccessTask { Tasks.forResult<Void>(null) }
    }

    fun startActivityForSignInWithProvider(
        activity: Activity,
        federatedAuthProvider: FederatedAuthProvider
    ): Task<AuthResult> = unsupportedTask(ACTIVITY_FLOWS_UNSUPPORTED)
}
