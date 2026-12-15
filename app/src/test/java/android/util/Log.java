package android.util;

import java.io.PrintWriter;

/** Shadows layoutlib's {@code Log}, whose natives are bound only once Paparazzi starts; keep them declared, layoutlib registers them. */
public final class Log {
    public static final int VERBOSE = 2;
    public static final int DEBUG = 3;
    public static final int INFO = 4;
    public static final int WARN = 5;
    public static final int ERROR = 6;
    public static final int ASSERT = 7;
    public static final int LOG_ID_MAIN = 0;
    public static final int LOG_ID_RADIO = 1;
    public static final int LOG_ID_EVENTS = 2;
    public static final int LOG_ID_SYSTEM = 3;
    public static final int LOG_ID_CRASH = 4;

    public interface TerribleFailureHandler {
        void onTerribleFailure(String tag, TerribleFailure what, boolean system);
    }

    public static class TerribleFailure extends Exception {
        TerribleFailure(String msg, Throwable cause) {
            super(msg, cause);
        }
    }

    private Log() {
    }

    public static int v(String tag, String msg) { return 0; }
    public static int v(String tag, String msg, Throwable tr) { return 0; }
    public static int d(String tag, String msg) { return 0; }
    public static int d(String tag, String msg, Throwable tr) { return 0; }
    public static int i(String tag, String msg) { return 0; }
    public static int i(String tag, String msg, Throwable tr) { return 0; }
    public static int w(String tag, String msg) { return 0; }
    public static int w(String tag, String msg, Throwable tr) { return 0; }
    public static int w(String tag, Throwable tr) { return 0; }
    public static int e(String tag, String msg) { return 0; }
    public static int e(String tag, String msg, Throwable tr) { return 0; }
    public static int wtf(String tag, String msg) { return 0; }
    public static int wtfStack(String tag, String msg) { return 0; }
    public static int wtf(String tag, Throwable tr) { return 0; }
    public static int wtf(String tag, String msg, Throwable tr) { return 0; }
    static int wtf(int logId, String tag, String msg, Throwable tr, boolean localStack, boolean system) { return 0; }
    static void wtfQuiet(int logId, String tag, String msg, boolean system) { }
    public static TerribleFailureHandler setWtfHandler(TerribleFailureHandler handler) { return null; }
    public static String getStackTraceString(Throwable tr) { return ""; }
    public static int println(int priority, String tag, String msg) { return 0; }
    public static int logToRadioBuffer(int priority, String tag, String message) { return 0; }
    public static int printlns(int bufID, int priority, String tag, String msg, Throwable tr) { return 0; }
    public static int logStackTrace(int bufID, int priority, String tag, String msg, int depth) { return 0; }
    public static void logStackTrace(PrintWriter pw, int bufID, int priority, String tag, int depth) { }

    public static native boolean isLoggable(String tag, int level);
    public static native int println_native(int bufID, int priority, String tag, String msg);
    private static native int logger_entry_max_payload_native();
}
