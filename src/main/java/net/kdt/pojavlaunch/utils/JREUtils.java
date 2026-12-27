package net.kdt.pojavlaunch.utils;

import android.content.Context;

/**
 * Minimal bridge to PojavLauncher's native runtime (libpojavexec.so).
 * Only the native declarations are needed here; the implementation lives in C.
 */
public final class JREUtils {
    private JREUtils() {
    }

    public static native int chdir(String path);

    public static native boolean dlopen(String libPath);

    public static native void setLdLibraryPath(String ldLibraryPath);

    public static native void setupBridgeWindow(Object surface);

    public static native void releaseBridgeWindow();

    public static native void initializeGameExitHook();

    public static native void setupExitMethod(Context context);

    // Obtain AWT screen pixels to render on the Android surface
    public static native int[] renderAWTScreenFrame();

    static {
        // 先加载 pojavexec，让它自己的 JNI_OnLoad 先跑（exithook 的依赖里 bytehook 也有 JNI_OnLoad，
        // 我们的 app 里没有 ByteHook 的 Java 类，先加载 exithook 会让它失败）
        System.loadLibrary("pojavexec");
        System.loadLibrary("pojavexec_awt");
    }
}
