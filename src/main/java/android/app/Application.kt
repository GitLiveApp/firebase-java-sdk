package android.app

import android.content.ComponentCallbacks
import android.content.Context
import java.io.File

class Application : Context() {
    var minSdkVersion: Int = 0
    var targetSdkVersion: Int = 0

    fun registerActivityLifecycleCallbacks(callbacks: ActivityLifecycleCallbacks) {
    }

    fun registerComponentCallbacks(callbacks: ComponentCallbacks) {
    }

    interface ActivityLifecycleCallbacks

    companion object {
        /** The name of this process, which Firebase puts in the message of the error for a missing default app: the JVM's executable. */
        @JvmStatic
        fun getProcessName(): String = ProcessHandle.current().info().command().map { File(it).name }.orElse("java")
    }
}
