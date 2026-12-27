package net.kdt.pojavlaunch;

/** Logger referenced by the PojavLauncher native runtime. */
public class Logger {
    public static native void appendToLog(String text);

    public static native void begin(String logFilePath);

    public interface eventLogListener {
        void onEventLogged(String text);
    }

    public static native void setLogListener(eventLogListener logListener);
}
