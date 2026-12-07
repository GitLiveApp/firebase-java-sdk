package com.google.firebase.crashlytics;

import androidx.annotation.Keep;
import com.google.firebase.FirebaseApp;
import com.google.firebase.components.Component;
import com.google.firebase.components.ComponentRegistrar;
import com.google.firebase.components.Dependency;

import java.util.Collections;
import java.util.List;

/**
 * Registers {@link FirebaseCrashlytics} as a Firebase component, so that {@code app.get(FirebaseCrashlytics.class)}
 * works as with the Android SDK; the singleton is returned for every app.
 */
@Keep
public class CrashlyticsRegistrar implements ComponentRegistrar {
    @Keep
    public List<Component<?>> getComponents() {
        return Collections.singletonList(
                Component.builder(FirebaseCrashlytics.class)
                        .add(Dependency.required(FirebaseApp.class))
                        .factory(container -> FirebaseCrashlytics.getInstance())
                        .build()
        );
    }
}
