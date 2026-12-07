<h1 align="left">Firebase Java SDK <img alt="GitHub last commit" src="https://img.shields.io/github/last-commit/gitliveapp/firebase-java-sdk?style=flat-square"> <a href="https://git.live"><img src="https://img.shields.io/endpoint?style=flat-square&url=https%3A%2F%2Fapp.git.live%2Fbadge%3Forg%3DGitLiveApp%26repo%3Dfirebase-java-sdk"></a></h1>
<img align="left" width="75px" src="https://avatars2.githubusercontent.com/u/42865805?s=200&v=4"> 
  <b>Built and maintained with 🧡 by <a href="https://git.live">GitLive</a></b><br/>
  <i>Development teams merge faster with GitLive</i><br/>
<br/>
<br/>
The Firebase Java SDK is a pure java port of the <a href="https://github.com/firebase/firebase-android-sdk">Firebase Android SDK</a> 
to run in clientside java environments such as the desktop.
<br/>
<br/>

Note this is different to the official [Firebase Admin Java SDK](https://github.com/firebase/firebase-admin-java) which enables access 
to Firebase services from privileged environments (such as servers or cloud).

It is used by the <a href="https://github.com/GitLiveApp/firebase-kotlin-sdk">Firebase Kotlin SDK</a> to support the JVM target for 
multiplatform projects, enabling you to use Firebase directly from your common source targeting <strong>Desktop</strong>, 
<strong>iOS</strong>, <strong>Android</strong> and <strong>Web</strong>, enabling the use of Firebase as a backend for 
<a href="https://www.jetbrains.com/lp/compose-multiplatform/">Compose Multiplatform</a>, for example.

It's currently in an alpha state, to be used at your own discretion, and contributions are very welcome! 

## Using in your projects

You can add the library via Gradle:

```kotlin
dependencies {
    implementation("dev.gitlive:firebase-java-sdk:0.8.5")
}
```

Or Maven:

```xml
<dependency>
    <groupId>dev.gitlive</groupId>
    <artifactId>firebase-java-sdk</artifactId>
    <version>0.8.5</version>
</dependency>
```

You can skip the above if you are using the SDK via the <a href="https://github.com/GitLiveApp/firebase-kotlin-sdk">Firebase Kotlin SDK</a> 

### Initializing the SDK

Before you can use the SDK you need to call the `FirebasePlatform.initializeFirebasePlatform` function to provide an implementation for 
logging, and persistent storage for simple key value pairs. This is used by Firebase Auth to persist the signed-in user.

Firebase Auth calls these methods from background threads, so your implementation must be thread-safe. The other Firebase
products store their data in files under `getDatabasePath()` and `getFilesDir()`, described below.

Here's a simple example implementation in Kotlin that only persists in-memory:

```kotlin
FirebasePlatform.initializeFirebasePlatform(object : FirebasePlatform() {
    val storage = ConcurrentHashMap<String, String>()
    override fun store(key: String, value: String) = storage.set(key, value)
    override fun retrieve(key: String) = storage[key]
    override fun clear(key: String) { storage.remove(key) }
    override fun log(msg: String) = println(msg)
})
```

#### Customizing Firestore offline data persistence database location

The `FirebasePlatform` interface also includes a `getDatabasePath` method for you to override if the following default implementation is not suitable:

```kotlin
    open fun getDatabasePath(name: String): File = File("${System.getProperty("java.io.tmpdir")}${File.separatorChar}$name")
```

This is used by Firestore to support [offline data persistence](https://firebase.google.com/docs/firestore/manage-data/enable-offline).

#### Customizing file storage location

The `FirebasePlatform` interface also includes a `getFilesDir` method for you to override if the following default implementation is not suitable:

```kotlin
    open fun getFilesDir(): File = File("${System.getProperty("java.io.tmpdir")}${File.separatorChar}firebase-files")
```

This is used by Remote Config and Installations to persist fetched configs and the installation ID, and by all Firebase
products to store their preferences, as JSON files in a `shared_prefs` subfolder.

The default is in the OS temp folder, which the OS may clean up one file at a time. These files only make sense together: if
Remote Config's fetched configs are removed while its preferences remain, it can serve default values until the template next
changes. Production apps should override `getFilesDir()` with a persistent folder of their own.

#### Initialize the Firebase application

It is also up to you to initialize the Firebase application object manually (unlike the Android SDK which is normally initialized via 
the configuration file). 

You first need to create a Firebase options object to hold the configuration data for the Firebase application. Full documentation for 
the options can be found in the [Android API reference documentation](https://firebase.google.com/docs/reference/android/com/google/firebase/FirebaseOptions.Builder).

The use of `FirebaseOptions.Builder` is shown in the following example:

```java
// Manually configure Firebase Options. The following fields are REQUIRED:
//   - Project ID
//   - App ID
//   - API Key
FirebaseOptions options = new FirebaseOptions.Builder()
        .setProjectId("my-firebase-project")
        .setApplicationId("1:27992087142:android:ce3b6448250083d1")
        .setApiKey("AIzaSyADUe90ULnQDuGShD9W23RDP0xmeDc6Mvw")
        // setDatabaseURL(...)
        // setStorageBucket(...)
        .build();
```

You can then pass this to the `initialize` function, along with a mock Android `context` supplied by the `firebase-java-sdk`, like so:
```kotlin
import android.app.Application

val app = Firebase.initialize(Application(), options)
```

## Project status

The following libraries are available for the various Firebase products.

| Service or Product	                                                                               | Port of Android version |
|---------------------------------------------------------------------------------------------------|:------------------------|
| [Firebase Android BoM](https://maven.google.com/web/index.html?#com.google.firebase:firebase-bom) | `34.18.0`               |
| [Authentication](https://firebase.google.com/docs/auth)                                           | N/A[^1]                 |
| [Cloud Firestore](https://firebase.google.com/docs/firestore)                                     | `26.6.0`                |
| [Realtime Database](https://firebase.google.com/docs/database)                                    | `22.0.1`                |
| [Cloud Functions](https://firebase.google.com/docs/functions)                                     | `22.1.1`                |
| [Remote Config](https://firebase.google.com/docs/remote-config)                                   | `23.1.0`[^2]            |
| [Installations](https://firebase.google.com/docs/projects/manage-installations)                   | `19.1.2`                |
| [Google Analytics](https://firebase.google.com/docs/analytics)                                    | N/A[^3]                 |
| [Cloud Messaging](https://firebase.google.com/docs/cloud-messaging)                               | N/A[^4]                 |
| [Performance Monitoring](https://firebase.google.com/docs/perf-mon)                               | N/A[^5]                 |
| [Crashlytics](https://firebase.google.com/docs/crashlytics)                                       | N/A[^6]                 |

[^1]: Google has not open-sourced the Firebase Auth implementation for Android so a basic implementation using the Rest API is provided.
[^2]: Realtime updates (`addOnConfigUpdateListener`) and defaults from XML resources are not supported.
[^3]: Google Analytics has no client for the JVM, so the `com.google.firebase.analytics` API is a no-op: events, user
properties and consent are accepted and dropped, the instance and session IDs are null.
[^4]: Messages are received through a device registration the JVM does not have, so `FirebaseMessaging.getInstance()`
exists but its operations throw `UnsupportedOperationException`; `RemoteMessage` and its `Builder` are an in-memory
data holder.
[^5]: There is no Performance Monitoring client for the JVM, so traces and HTTP metrics are kept in memory: they record
their metrics and attributes, which can be read back, and report nothing.
[^6]: Crashlytics has no client for the JVM, so the `com.google.firebase.crashlytics` API is a no-op: recorded exceptions
and log messages are written to the `FirebasePlatform` log and dropped, custom keys and the user ID are dropped, and there
are never unsent reports or a previous crash.

Google Analytics, Cloud Messaging, Performance Monitoring and Crashlytics have no client for the JVM, so their Android
API is provided as a stand-in that follows one rule.
A call whose effect nothing in the app can observe is a no-op (Google Analytics, Crashlytics). State the app writes and
reads back is kept in memory (Performance Monitoring's traces and metrics). A call whose only possible return value would
have to be made up throws `UnsupportedOperationException` instead of handing the app a value it would act on (Cloud
Messaging's registration token).

Is the Firebase library or API you need missing? [Create an issue](https://github.com/GitLiveApp/firebase-java-sdk/issues/new?labels=API+coverage&template=increase-api-coverage.md&title=Add+%5Bclass+name%5D.%5Bfunction+name%5D+to+%5Blibrary+name) to request additional API coverage or be awesome and [submit a PR](https://github.com/GitLiveApp/firebase-java-sdk/fork).

### Limitations

Currently, the following limitations are observed:

#### Firebase Auth is a REST implementation and does not cover the whole Android API:
Supported: anonymous, email and password, custom token, email link and credential sign-in (Google, Facebook, GitHub,
Twitter, a generic OAuth provider, a phone verification code), linking a credential, profile, email and phone number
updates, password reset, email verification and the other action-code flows, sign-in method lookup, token refresh and
the auth state and ID token listeners.

Not supported, as they need a device or a browser: phone number verification (`PhoneAuthProvider.verifyPhoneNumber`
reports a failure to its callbacks), multi-factor enrolment and sign-in, provider sign-in through an Activity
(`startActivityForSignInWithProvider` and the `FirebaseUser` counterparts fail), reCAPTCHA and multi-tenancy (`setTenantId` throws). Not yet implemented:
`reauthenticate`, `reauthenticateAndRetrieveData`, `unlink` and `updatePassword`.
#### Realtime Database does not support [Disk Persistence](https://firebase.google.com/docs/database/android/offline-capabilities), and should be setup as follows:
```java
FirebaseDatabase.getInstance().setPersistenceEnabled(false)
```

## Building and contributing

This library is built with Gradle. 

Run `./gradlew build` to build the library locally. 

### Implementation details

Apart from Firebase Auth, the Firebase Android libraries and their dependencies are used as-is from the published maven artifacts available
at [Google's Maven Repository](https://maven.google.com). These are obviously designed to run on Android so to use them without modification we 
include a minimal Android emulation layer in the SDK only implementing the functionality used by the Firebase libraries at runtime.

Robolectric is included as a compile-only dependency to overcome compilation errors due to missing Android APIs as they are many more 
compile-time dependencies on the Android SDK than what is required for proper functioning at run-time. This makes development of the SDK 
somewhat challenging as the compiler is unable to assist you on what Android functionality needs to be emulated before the library will 
function correctly (instead the library will error at runtime usually with one of the [ReflectiveOperationException](https://docs.oracle.com/javase%2F7%2Fdocs%2Fapi%2F%2F/java/lang/ReflectiveOperationException.html) subclasses.)

The best way to support more of the Firebase SDKs is via writing unit tests to test the required functionality at 
runtime and assert the correct behavior.

