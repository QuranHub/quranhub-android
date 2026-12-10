package android.app;

import android.content.Context;

/** Shadows layoutlib's {@code Instrumentation}, whose {@code <clinit>} needs natives bound only once Paparazzi starts; room-testing only reads these two. */
public class Instrumentation {
    public Context getContext() {
        return null;
    }

    public Context getTargetContext() {
        return null;
    }
}
