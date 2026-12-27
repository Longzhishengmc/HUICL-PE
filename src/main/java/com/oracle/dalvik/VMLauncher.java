package com.oracle.dalvik;

/** Native JVM launcher from the PojavLauncher runtime (libpojavexec.so). */
public final class VMLauncher {
    private VMLauncher() {
    }

    public static native int launchJVM(String[] args);
}
