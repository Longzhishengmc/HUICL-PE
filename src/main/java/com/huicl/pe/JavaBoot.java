package com.huicl.pe;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Build;
import android.system.Os;
import android.util.Log;

import com.oracle.dalvik.VMLauncher;
import net.kdt.pojavlaunch.Logger;
import net.kdt.pojavlaunch.utils.JREUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Boots the embedded Java runtime (PojavLauncher components) inside the app.
 * Step 1: prove the JVM itself starts with a tiny test class.
 */
public final class JavaBoot {
    private static final String TAG = "HUICL-JVM";

    private JavaBoot() {
    }

    public static File prepareRuntime(Context ctx) throws Exception {
        String abi = Build.SUPPORTED_ABIS[0];
        boolean arm64 = abi.startsWith("arm64");
        String assetPath = arm64 ? "runtime/jre21_arm64" : "runtime/jre21";
        File jre = new File(ctx.getFilesDir(), arm64 ? "jre21_arm64" : "jre21");
        if (!new File(jre, ".ready").exists()) {
            copyAssetTree(ctx.getAssets(), assetPath, jre);
            new File(jre, ".ready").createNewFile();
        }
        File awtXawt = new File(jre, "lib/libawt_xawt.so");
        if (!awtXawt.exists()) {
            File src = new File(ctx.getApplicationInfo().nativeLibraryDir, "libawt_xawt.so");
            if (src.exists()) {
                InputStream in = new java.io.FileInputStream(src);
                OutputStream out = new FileOutputStream(awtXawt);
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                out.close();
            }
        }
        return jre;
    }

    public static void copyAssetTree(AssetManager am, String path, File dest) throws IOException {
        String[] children = am.list(path);
        if (children != null && children.length > 0) {
            dest.mkdirs();
            for (String c : children) {
                copyAssetTree(am, path + "/" + c, new File(dest, c));
            }
        } else {
            File parent = dest.getParentFile();
            if (parent != null) parent.mkdirs();
            InputStream in = am.open(path);
            OutputStream out = new FileOutputStream(dest);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
            dest.setReadable(true, false);
            if (path.endsWith(".so") || path.contains("/bin/")) dest.setExecutable(true, false);
        }
    }

    private static void deleteTree(File f) {
        if (f.isDirectory()) {
            File[] cs = f.listFiles();
            if (cs != null) for (File c : cs) deleteTree(c);
        }
        f.delete();
    }

    private static void listSo(File dir, List<File> out) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) listSo(f, out);
            else if (f.getName().endsWith(".so")) out.add(f);
        }
    }

    /** Launches an arbitrary JVM command line with the embedded runtime loaded. */
    public static int launch(Context ctx, List<String> a) {
        try {
            Log.i(TAG, "mc boot start, abi=" + Build.SUPPORTED_ABIS[0]);
            File jre = prepareRuntime(ctx);
            String jreHome = jre.getAbsolutePath();
            String nativeDir = ctx.getApplicationInfo().nativeLibraryDir;
            File gameDir = new File(ctx.getFilesDir(), "game");
            gameDir.mkdirs();
            String cache = ctx.getCacheDir().getAbsolutePath();

            String ld = jreHome + "/lib:" + nativeDir + ":/system/lib64:/vendor/lib64:/vendor/lib64/hw";
            Os.setenv("JAVA_HOME", jreHome, true);
            Os.setenv("HOME", gameDir.getAbsolutePath(), true);
            Os.setenv("TMPDIR", cache, true);
            Os.setenv("POJAV_NATIVEDIR", nativeDir, true);
            Os.setenv("LIBGL_ES", "2", true);
            Os.setenv("LIBGL_MIPMAP", "3", true);
            Os.setenv("LIBGL_NOERROR", "1", true);
            Os.setenv("LIBGL_NOINTOVLHACK", "1", true);
            Os.setenv("LIBGL_NORMALIZE", "1", true);
            Os.setenv("LD_LIBRARY_PATH", ld, true);
            Os.setenv("PATH", jreHome + "/bin:" + Os.getenv("PATH"), true);
            // Renderer / GL bridge environment (Pojav's egl_bridge expects these to exist)
            Os.setenv("FORCE_VSYNC", "false", true);
            Os.setenv("POJAV_RENDERER", "opengles3", true);
            Os.setenv("POJAVEXEC_EGL", "libEGL.so", true);
            Os.setenv("LIBGL_ES", "3", true);
            Os.setenv("MESA_GLSL_CACHE_DIR", cache, true);
            Os.setenv("force_glsl_extensions_warn", "true", true);
            Os.setenv("allow_higher_compat_version", "true", true);
            Os.setenv("allow_glsl_extension_directive_midshader", "true", true);
            Os.setenv("AWTSTUB_WIDTH", String.valueOf(org.lwjgl.glfw.CallbackBridge.windowWidth), true);
            Os.setenv("AWTSTUB_HEIGHT", String.valueOf(org.lwjgl.glfw.CallbackBridge.windowHeight), true);
            JREUtils.setLdLibraryPath(jreHome + "/lib/server:" + ld);

            Log.i(TAG, "dlopen jli " + JREUtils.dlopen(jreHome + "/lib/libjli.so"));
            Log.i(TAG, "dlopen jvm " + JREUtils.dlopen(jreHome + "/lib/server/libjvm.so"));
            String[] libs = {"libverify.so", "libjava.so", "libnet.so", "libnio.so", "libawt.so",
                    "libawt_headless.so", "libfreetype.so", "libfontmanager.so"};
            for (String l : libs) {
                JREUtils.dlopen(jreHome + "/lib/" + l);
            }
            List<File> so = new ArrayList<>();
            listSo(new File(jreHome, "lib"), so);
            int ok = 0;
            for (File f : so) {
                if (JREUtils.dlopen(f.getAbsolutePath())) ok++;
            }
            Log.i(TAG, "dlopen extras " + ok + "/" + so.size());
            JREUtils.dlopen(nativeDir + "/libopenal.so");
            Log.i(TAG, "dlopen gl4es " + JREUtils.dlopen(nativeDir + "/libgl4es_114.so"));

            try { JREUtils.setupExitMethod(ctx.getApplicationContext()); } catch (Throwable t) { Log.w(TAG, "setupExitMethod skipped: " + t); }
            try { JREUtils.initializeGameExitHook(); } catch (Throwable t) { Log.w(TAG, "exit hook unavailable: " + t); }
            JREUtils.chdir(gameDir.getAbsolutePath());

            File logFile = new File(gameDir, "latestlog.txt");
            try { if (logFile.exists()) dumpTail(logFile, 400); } catch (Throwable ignored) { }
            try {
                File[] lf = gameDir.listFiles();
                File hs = null;
                if (lf != null) for (File f : lf) {
                    if (f.getName().startsWith("hs_err_pid") && (hs == null || f.lastModified() > hs.lastModified())) hs = f;
                }
                if (hs != null) { Log.i(TAG, "hs_err " + hs.getName()); dumpHead(hs, 220); }
            } catch (Throwable ignored) { }
            try {
                File crDir = new File(gameDir, "crash-reports");
                File[] cf = crDir.listFiles();
                File newest = null;
                if (cf != null) for (File f : cf) {
                    if (f.getName().startsWith("crash-") && (newest == null || f.lastModified() > newest.lastModified())) newest = f;
                }
                if (newest != null) { Log.i(TAG, "crash report " + newest.getName()); dumpHead(newest, 400); }
            } catch (Throwable ignored) { }
            try {
                if (!logFile.exists()) logFile.createNewFile();
                Logger.begin(logFile.getAbsolutePath());
            } catch (Throwable t) { Log.w(TAG, "logger begin failed: " + t); }

            Log.i(TAG, "launchJVM mc ...");
            int code = VMLauncher.launchJVM(a.toArray(new String[a.size()]));
            Log.i(TAG, "JVM exit " + code);
            try { dumpTail(logFile, 60); } catch (Throwable ignored) { }
            return code;
        } catch (Throwable t) {
            Log.e(TAG, "mc boot failed", t);
            return -1;
        }
    }

    public static void bootForTest(Context ctx) {
        try {
            Log.i(TAG, "boot start, abi=" + Build.SUPPORTED_ABIS[0]);
            File jre = prepareRuntime(ctx);
            String jreHome = jre.getAbsolutePath();
            String nativeDir = ctx.getApplicationInfo().nativeLibraryDir;
            File gameDir = new File(ctx.getFilesDir(), "game");
            gameDir.mkdirs();
            String cache = ctx.getCacheDir().getAbsolutePath();

            String ld = jreHome + "/lib:" + nativeDir + ":/system/lib64:/vendor/lib64:/vendor/lib64/hw";
            try {
                Os.setenv("JAVA_HOME", jreHome, false);
                Os.setenv("HOME", gameDir.getAbsolutePath(), false);
                Os.setenv("TMPDIR", cache, false);
                Os.setenv("POJAV_NATIVEDIR", nativeDir, false);
                Os.setenv("LIBGL_ES", "2", false);
                Os.setenv("LIBGL_MIPMAP", "3", false);
                Os.setenv("LIBGL_NOERROR", "1", false);
                Os.setenv("LIBGL_NOINTOVLHACK", "1", false);
                Os.setenv("LIBGL_NORMALIZE", "1", false);
                Os.setenv("LD_LIBRARY_PATH", ld, false);
                Os.setenv("PATH", jreHome + "/bin:" + Os.getenv("PATH"), false);
                JREUtils.setLdLibraryPath(jreHome + "/lib/server:" + ld);
            } catch (Throwable t) {
                Log.e(TAG, "env setup", t);
            }

            Log.i(TAG, "dlopen jli " + JREUtils.dlopen(jreHome + "/lib/libjli.so"));
            Log.i(TAG, "dlopen jvm " + JREUtils.dlopen(jreHome + "/lib/server/libjvm.so"));
            String[] libs = {"libverify.so", "libjava.so", "libnet.so", "libnio.so", "libawt.so",
                    "libawt_headless.so", "libfreetype.so", "libfontmanager.so"};
            for (String l : libs) {
                Log.i(TAG, "dlopen " + l + " " + JREUtils.dlopen(jreHome + "/lib/" + l));
            }
            List<File> so = new ArrayList<>();
            listSo(new File(jreHome, "lib"), so);
            int ok = 0;
            for (File f : so) {
                if (JREUtils.dlopen(f.getAbsolutePath())) ok++;
            }
            Log.i(TAG, "dlopen extras " + ok + "/" + so.size());
            Log.i(TAG, "dlopen openal " + JREUtils.dlopen(nativeDir + "/libopenal.so"));

            File cls = new File(ctx.getFilesDir(), "testclasses");
            if (cls.exists()) deleteTree(cls);
            copyAssetTree(ctx.getAssets(), "testclasses", cls);

            ArrayList<String> a = new ArrayList<>();
            a.add("java");
            a.add("-Djava.home=" + jreHome);
            a.add("-Djava.io.tmpdir=" + cache);
            a.add("-Duser.home=" + gameDir.getAbsolutePath());
            a.add("-Dos.name=Linux");
            a.add("-Dos.version=Android-" + Build.VERSION.RELEASE);
            a.add("-cp");
            a.add(cls.getAbsolutePath());
            a.add("TestMain");
            Log.i(TAG, "launchJVM ...");
            int code = VMLauncher.launchJVM(a.toArray(new String[0]));
            Log.i(TAG, "JVM exit " + code);
            try {
                File outf = new File(gameDir, "test-out.txt");
                if (outf.exists()) {
                    byte[] b = java.nio.file.Files.readAllBytes(outf.toPath());
                    for (String line : new String(b, "UTF-8").split("\n")) Log.i(TAG, "TEST> " + line);
                } else {
                    Log.i(TAG, "TEST> (no test-out.txt)");
                }
            } catch (Throwable t) {
                Log.i(TAG, "TEST> read failed " + t);
            }
        } catch (Throwable t) {
            Log.e(TAG, "boot failed", t);
        }
    }

    private static void dumpTail(File f, int maxLines) throws IOException {
        if (!f.exists()) {
            Log.i(TAG, "log file missing: " + f.getAbsolutePath());
            return;
        }
        byte[] b = java.nio.file.Files.readAllBytes(f.toPath());
        String[] lines = new String(b, "UTF-8").split("\n");
        int start = Math.max(0, lines.length - maxLines);
        for (int i = start; i < lines.length; i++) {
            Log.i(TAG, "JL> " + lines[i]);
        }
    }

    private static void dumpHead(File f, int maxLines) throws IOException {
        byte[] b = java.nio.file.Files.readAllBytes(f.toPath());
        String[] lines = new String(b, "UTF-8").split("\n");
        int end = Math.min(lines.length, maxLines);
        for (int i = 0; i < end; i++) Log.i(TAG, "HS> " + lines[i]);
    }
}
