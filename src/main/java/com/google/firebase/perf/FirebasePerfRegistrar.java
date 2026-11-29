package com.google.firebase.perf;

import androidx.annotation.Keep;
import com.google.firebase.FirebaseApp;
import com.google.firebase.components.Component;
import com.google.firebase.components.ComponentRegistrar;
import com.google.firebase.components.Dependency;

import java.util.Collections;
import java.util.List;

/**
 * Registers {@link FirebasePerformance} as a Firebase component, so that {@code app.get(FirebasePerformance.class)}
 * works as with the Android SDK; the singleton is returned for every app.
 */
@Keep
public class FirebasePerfRegistrar implements ComponentRegistrar {
    @Keep
    public List<Component<?>> getComponents() {
        return Collections.singletonList(
                Component.builder(FirebasePerformance.class)
                        .add(Dependency.required(FirebaseApp.class))
                        .factory(container -> FirebasePerformance.getInstance())
                        .build()
        );
    }
}
