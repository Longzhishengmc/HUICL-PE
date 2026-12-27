package com.huicl.pe;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Downloads and starts a Minecraft: Java Edition version with the
 * PojavLauncher runtime (GPL-3.0).
 */
public final class Mc {
    private Mc() {}

    public static final String TAG = "HUICL-MC";
    public static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String UA = "HUICL-PE/" + MainActivity.VERSION;

    public interface Progress { void onProgress(String msg, int percent); }

    public static File gameDir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "game");
        d.mkdirs();
        return d;
    }

    // ---------------------------------------------------------------- HTTP

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", UA);
        c.setInstanceFollowRedirects(true);
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    static String httpGetString(String url) throws Exception {
        HttpURLConnection c = open(url);
        try {
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("HTTP " + code + " " + url);
            return readAll(c.getInputStream());
        } finally { c.disconnect(); }
    }

    private static String sha1(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        InputStream in = new FileInputStream(f);
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        } finally { in.close(); }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    static boolean fileOk(File f, String sha1, long size) {
        if (!f.isFile() || f.length() == 0) return false;
        if (size > 0 && f.length() != size) return false;
        if (sha1 != null && sha1.length() == 40) {
            try { return sha1.equalsIgnoreCase(sha1(f)); } catch (Exception e) { return false; }
        }
        return true;
    }

    static void downloadTo(String url, File dest, String sha1, long size) throws Exception {
        if (fileOk(dest, sha1, size)) return;
        File parent = dest.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(dest.getAbsolutePath() + ".part");
        HttpURLConnection c = open(url);
        try {
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("HTTP " + code + " " + url);
            InputStream in = c.getInputStream();
            OutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
        } finally { c.disconnect(); }
        if (sha1 != null && sha1.length() == 40 && !sha1.equalsIgnoreCase(sha1(tmp))) {
            tmp.delete();
            throw new IOException("sha1 mismatch " + url);
        }
        if (dest.exists()) dest.delete();
        if (!tmp.renameTo(dest)) throw new IOException("rename failed " + dest);
    }

    private static String readText(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try { return readAll(in); } finally { in.close(); }
    }

    private static void writeText(File f, String s) throws IOException {
        File p = f.getParentFile();
        if (p != null) p.mkdirs();
        OutputStream o = new FileOutputStream(f);
        try { o.write(s.getBytes("UTF-8")); } finally { o.close(); }
    }

    // ------------------------------------------------------------ versions

    public static JSONObject manifest(Context ctx) throws Exception {
        File cache = new File(gameDir(ctx), "version_manifest_v2.json");
        try {
            JSONObject m = new JSONObject(httpGetString(MANIFEST_URL));
            writeText(cache, m.toString());
            return m;
        } catch (Exception e) {
            if (cache.isFile()) return new JSONObject(readText(cache));
            throw e;
        }
    }

    private static String versionUrl(Context ctx, String id) throws Exception {
        if (id == null) return null;
        JSONArray vs = manifest(ctx).getJSONArray("versions");
        for (int i = 0; i < vs.length(); i++) {
            JSONObject v = vs.getJSONObject(i);
            if (id.equals(v.optString("id"))) return v.getString("url");
        }
        return null;
    }

    public static JSONObject versionJson(Context ctx, String id) throws Exception {
        File f = new File(gameDir(ctx), "versions/" + id + "/" + id + ".json");
        if (f.isFile()) {
            try { return new JSONObject(readText(f)); } catch (Exception ignored) {}
        }
        String url = versionUrl(ctx, id);
        if (url == null) throw new IOException("没有这个版本: " + id);
        String s = httpGetString(url);
        writeText(f, s);
        return new JSONObject(s);
    }

    /** Returns [{"id":"1.21.11","type":"release"}, ...] for the versions list. */
    public static String versionsJson(Context ctx) throws Exception {
        JSONObject m = manifest(ctx);
        JSONArray vs = m.getJSONArray("versions");
        JSONArray out = new JSONArray();
        for (int i = 0; i < vs.length(); i++) {
            JSONObject v = vs.getJSONObject(i);
            String t = v.optString("type", "");
            if (!t.equals("release")) continue;
            JSONObject o = new JSONObject();
            o.put("id", v.optString("id"));
            o.put("type", t);
            out.put(o);
        }
        return out.toString();
    }

    // --------------------------------------------------------------- rules

    private static boolean archMatches(String want) {
        String abi = android.os.Build.SUPPORTED_ABIS[0];
        boolean x86 = abi.startsWith("x86");
        boolean arm = abi.startsWith("arm");
        boolean b64 = abi.contains("64");
        if ("x86".equals(want)) return x86 && !b64;
        if ("x86_64".equals(want)) return x86 && b64;
        if ("arm64".equals(want)) return arm && b64;
        if ("arm".equals(want)) return arm && !b64;
        return false;
    }

    static boolean rulesOk(JSONArray rules) {
        if (rules == null) return true;
        boolean allow = false;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject r = rules.optJSONObject(i);
            if (r == null) continue;
            boolean match = true;
            JSONObject os = r.optJSONObject("os");
            if (os != null) {
                String nm = os.optString("name", "");
                if (nm.length() > 0 && !"linux".equals(nm)) match = false;
                String arch = os.optString("arch", "");
                if (arch.length() > 0 && !archMatches(arch)) match = false;
            }
            if (r.optJSONObject("features") != null) match = false;
            if (match) allow = "allow".equals(r.optString("action", "allow"));
        }
        return allow;
    }

    // ----------------------------------------------------------- libraries

    public static class Lib {
        public String name, path, url, sha1;
        public long size;
        public JSONObject artifact;
    }

    public static List<Lib> libraries(JSONObject ver) throws Exception {
        List<Lib> out = new ArrayList<>();
        JSONArray arr = ver.optJSONArray("libraries");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject l = arr.getJSONObject(i);
            if (!rulesOk(l.optJSONArray("rules"))) continue;
            String name = l.optString("name", "");
            if (name.contains(":natives-")) continue;     // Android uses Pojav's own .so
            JSONObject dl = l.optJSONObject("downloads");
            JSONObject art = dl == null ? null : dl.optJSONObject("artifact");
            if (art == null) continue;
            Lib lib = new Lib();
            lib.name = name;
            lib.artifact = art;
            lib.path = art.optString("path", "");
            lib.url = art.optString("url", "");
            lib.sha1 = art.optString("sha1", "");
            lib.size = art.optLong("size", 0);
            // Android 自带的 libjnidispatch.so 是 6.1.6（对应 JNA 5.13）；
            // 1.21.11 带的是 JNA 5.17（要 7.0.4）→ 换成 5.13.0，和自带的 so 对上
            if (name.startsWith("net.java.dev.jna:jna:")) {
                lib.path = "net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar";
                lib.url = "https://repo1.maven.org/maven2/net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar";
                lib.sha1 = "1200e7ebeedbe0d10062093f32925a912020e747";
                lib.size = 0;
            } else if (name.startsWith("net.java.dev.jna:jna-platform:")) {
                lib.path = "net/java/dev/jna/jna-platform/5.13.0/jna-platform-5.13.0.jar";
                lib.url = "https://repo1.maven.org/maven2/net/java/dev/jna/jna-platform/5.13.0/jna-platform-5.13.0.jar";
                lib.sha1 = "88e9a306715e9379f3122415ef4ae759a352640d";
                lib.size = 0;
            }
            if (lib.path.length() > 0 && lib.url.length() > 0) out.add(lib);
        }
        return out;
    }

    static String pathOf(JSONObject lib) {
        JSONObject dl = lib.optJSONObject("downloads");
        JSONObject art = dl == null ? null : dl.optJSONObject("artifact");
        if (art != null && art.optString("path", "").length() > 0) return art.optString("path");
        String[] p = lib.optString("name", "").split(":");
        if (p.length < 3) return "";
        return p[0].replace('.', '/') + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2] + ".jar";
    }

    // ------------------------------------------------------------ download

    private static void downloadAll(List<String[]> tasks, final Progress p,
                                    final String label, final int p0, final int p1) throws Exception {
        final int n = tasks.size();
        if (n == 0) return;
        final int[] done = {0};
        final Throwable[] err = {null};
        final Object lock = new Object();
        ExecutorService ex = Executors.newFixedThreadPool(Math.min(8, n));
        List<Future<?>> fs = new ArrayList<>();
        for (final String[] t : tasks) {
            fs.add(ex.submit(new Runnable() {
                public void run() {
                    try {
                        downloadTo(t[0], new File(t[1]), t[2], t.length > 3 ? Long.parseLong(t[3]) : 0);
                    } catch (Throwable e) {
                        synchronized (lock) { if (err[0] == null) err[0] = e; }
                    }
                    int d;
                    synchronized (lock) { d = ++done[0]; }
                    if (d % 40 == 0 || d == n) {
                        p.onProgress(label, p0 + (p1 - p0) * d / n);
                    }
                }
            }));
        }
        for (Future<?> f : fs) {
            try { f.get(); } catch (Exception ignored) {}
        }
        ex.shutdown();
        if (err[0] != null) throw new Exception(label + "失败: " + err[0].getMessage());
    }

    // ------------------------------------------------------------- install

    /** Downloads everything needed to start the version. */
    public static void install(Context ctx, String id, Progress p) throws Exception {
        JSONObject ver = versionJson(ctx, id);
        File gd = gameDir(ctx);
        File verDir = new File(gd, "versions/" + id);
        verDir.mkdirs();

        // client jar
        JSONObject client = ver.getJSONObject("downloads").getJSONObject("client");
        p.onProgress("下载客户端", 1);
        downloadTo(client.getString("url"), new File(verDir, id + ".jar"),
                client.optString("sha1"), client.optLong("size"));

        // libraries
        List<Lib> libs = libraries(ver);
        List<String[]> tasks = new ArrayList<>();
        for (Lib l : libs) {
            File dest = new File(new File(gd, "libraries"), l.path);
            if (!fileOk(dest, l.sha1, l.size)) {
                tasks.add(new String[]{l.url, dest.getAbsolutePath(), l.sha1, String.valueOf(l.size)});
            }
        }
        p.onProgress("检查依赖（" + libs.size() + " 个）", 2);
        downloadAll(tasks, p, "下载依赖", 2, 25);

        // logging config
        JSONObject logging = ver.optJSONObject("logging");
        if (logging != null) {
            JSONObject cl = logging.optJSONObject("client");
            if (cl != null) {
                JSONObject f = cl.optJSONObject("file");
                if (f != null) {
                    File dest = new File(gd, "logging/" + f.optString("id"));
                    downloadTo(f.optString("url"), dest, f.optString("sha1"), f.optLong("size"));
                }
            }
        }

        // asset index + objects
        JSONObject ai = ver.optJSONObject("assetIndex");
        String aid = ai.optString("id", ver.optString("assets"));
        File indexFile = new File(gd, "assets/indexes/" + aid + ".json");
        downloadTo(ai.optString("url"), indexFile, ai.optString("sha1"), ai.optLong("size"));
        JSONObject idx = new JSONObject(readText(indexFile));
        JSONObject objs = idx.optJSONObject("objects");
        if (objs != null) {
            List<String[]> atasks = new ArrayList<>();
            for (java.util.Iterator<String> it = objs.keys(); it.hasNext(); ) {
                String k = it.next();
                JSONObject o = objs.optJSONObject(k);
                if (o == null) continue;
                String hash = o.optString("hash", "");
                if (hash.length() < 3) continue;
                File dest = new File(gd, "assets/objects/" + hash.substring(0, 2) + "/" + hash);
                if (!fileOk(dest, hash, o.optLong("size", 0))) {
                    atasks.add(new String[]{
                            "https://resources.download.minecraft.net/" + hash.substring(0, 2) + "/" + hash,
                            dest.getAbsolutePath(), hash, String.valueOf(o.optLong("size", 0))});
                }
            }
            p.onProgress("检查资源文件（" + atasks.size() + " 个缺失）", 26);
            downloadAll(atasks, p, "下载资源文件", 26, 96);
        }

        // bundled Pojav components
        JavaBoot.copyAssetTree(ctx.getAssets(), "components/lwjgl3", new File(gd, "lwjgl3"));
        JavaBoot.copyAssetTree(ctx.getAssets(), "components/caciocavallo17", new File(gd, "caciocavallo17"));

        writeText(new File(gd, "versions/" + id + "/installed.txt"), "ok");
        p.onProgress("安装完成", 100);
    }

    // --------------------------------------------------------------- start

    private static String listJars(File dir) {
        StringBuilder sb = new StringBuilder();
        File[] fs = dir.listFiles();
        if (fs != null) {
            for (File f : fs) {
                if (f.getName().endsWith(".jar")) {
                    if (sb.length() > 0) sb.append(':');
                    sb.append(f.getAbsolutePath());
                }
            }
        }
        return sb.toString();
    }

    public static String classpath(Context ctx, JSONObject ver, String id) throws Exception {
        File gd = gameDir(ctx);
        StringBuilder sb = new StringBuilder();
        String lw = listJars(new File(gd, "lwjgl3"));
        if (lw.length() > 0) sb.append(lw).append(':');
        for (Lib l : libraries(ver)) {
            File f = new File(new File(gd, "libraries"), l.path);
            if (f.isFile()) sb.append(f.getAbsolutePath()).append(':');
        }
        sb.append(new File(gd, "versions/" + id + "/" + id + ".jar").getAbsolutePath());
        return sb.toString();
    }

    private static String subst(String s, java.util.Map<String, String> vars) {
        for (java.util.Map.Entry<String, String> e : vars.entrySet()) {
            s = s.replace("${" + e.getKey() + "}", e.getValue());
        }
        return s;
    }

    private static void addArgs(JSONArray arr, java.util.Map<String, String> vars, List<String> out) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            Object o = arr.opt(i);
            if (o instanceof String) {
                out.add(subst((String) o, vars));
            } else if (o instanceof JSONObject) {
                JSONObject ob = (JSONObject) o;
                if (!rulesOk(ob.optJSONArray("rules"))) continue;
                JSONArray val = ob.optJSONArray("value");
                if (val != null) {
                    for (int j = 0; j < val.length(); j++) out.add(subst(val.optString(j), vars));
                } else {
                    out.add(subst(ob.optString("value"), vars));
                }
            }
        }
    }

    /** Builds the full JVM command line and runs it. Blocks until the JVM exits. */
    public static int launch(Context ctx, String id, String playerName, Progress p) throws Exception {
        JSONObject ver = versionJson(ctx, id);
        File gd = gameDir(ctx);
        File jre = JavaBoot.prepareRuntime(ctx);
        String jreHome = jre.getAbsolutePath();
        String nativeDir = ctx.getApplicationInfo().nativeLibraryDir;
        File cache = ctx.getCacheDir();
        String cachePath = cache.getAbsolutePath();

        String cp = classpath(ctx, ver, id);

        java.util.Map<String, String> vars = new java.util.HashMap<>();
        vars.put("natives_directory", nativeDir);
        vars.put("launcher_name", "huicl-pe");
        vars.put("launcher_version", MainActivity.VERSION);
        vars.put("classpath", cp);
        vars.put("classpath_separator", ":");
        vars.put("library_directory", new File(gd, "libraries").getAbsolutePath());
        vars.put("version_name", id);

        JSONObject args = ver.optJSONObject("arguments");
        List<String> jvm = new ArrayList<>();
        if (args != null) addArgs(args.optJSONArray("jvm"), vars, jvm);

        // Make the "-cp <classpath>" in the version json redundant-but-harmless; we
        // also append our own in case the json does not carry it.
        if (!jvm.contains("-cp")) {
            jvm.add("-cp");
            jvm.add(cp);
        }

        List<String> a = new ArrayList<>();
        a.add("java");
        a.add("-Xms512M");
        a.add("-Xmx1536M");
        a.add("-Djava.home=" + jreHome);
        a.add("-Djava.io.tmpdir=" + cachePath);
        a.add("-Djna.boot.library.path=" + nativeDir);
        a.add("-Duser.home=" + gd.getAbsolutePath());
        a.add("-Dos.name=Linux");
        a.add("-Dos.version=Android-" + android.os.Build.VERSION.RELEASE);
        a.add("-Dorg.lwjgl.opengl.libname=libgl4es_114.so");
        a.add("-Dorg.lwjgl.freetype.libname=" + nativeDir + "/libfreetype.so");
        a.add("-Dorg.lwjgl.vulkan.libname=libvulkan.so");
        a.add("-Dglfwstub.windowWidth=" + org.lwjgl.glfw.CallbackBridge.windowWidth);
        a.add("-Dglfwstub.windowHeight=" + org.lwjgl.glfw.CallbackBridge.windowHeight);
        a.add("-Dglfwstub.initEgl=false");
        a.add("-Dorg.lwjgl.util.Debug=true");
        a.add("-Dorg.lwjgl.util.DebugLoader=true");
        a.add("-Dlog4j2.formatMsgNoLookups=true");
        a.add("-XX:ActiveProcessorCount=" + java.lang.Runtime.getRuntime().availableProcessors());
        // caciocavallo (AWT for Android)
        a.add("-Djava.awt.headless=false");
        a.add("-Dcacio.managed.screensize=" + org.lwjgl.glfw.CallbackBridge.windowWidth
                + "x" + org.lwjgl.glfw.CallbackBridge.windowHeight);
        a.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager");
        a.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler");
        a.add("-Dswing.defaultlaf=javax.swing.plaf.metal.MetalLookAndFeel");
        a.add("-Dawt.toolkit=com.github.caciocavallosilano.cacio.ctc.CTCToolkit");
        a.add("-Djava.awt.graphicsenv=com.github.caciocavallosilano.cacio.ctc.CTCGraphicsEnvironment");
        a.add("-Djava.system.class.loader=com.github.caciocavallosilano.cacio.ctc.CTCPreloadClassLoader");
        String[] exports = {
                "--add-exports=java.desktop/java.awt=ALL-UNNAMED",
                "--add-exports=java.desktop/java.awt.peer=ALL-UNNAMED",
                "--add-exports=java.desktop/sun.awt.image=ALL-UNNAMED",
                "--add-exports=java.desktop/sun.java2d=ALL-UNNAMED",
                "--add-exports=java.desktop/java.awt.dnd.peer=ALL-UNNAMED",
                "--add-exports=java.desktop/sun.awt=ALL-UNNAMED",
                "--add-exports=java.desktop/sun.awt.event=ALL-UNNAMED",
                "--add-exports=java.desktop/sun.awt.datatransfer=ALL-UNNAMED",
                "--add-exports=java.desktop/sun.font=ALL-UNNAMED",
                "--add-exports=java.base/sun.security.action=ALL-UNNAMED",
                "--add-opens=java.base/java.util=ALL-UNNAMED",
                "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
                "--add-opens=java.desktop/sun.font=ALL-UNNAMED",
                "--add-opens=java.desktop/sun.java2d=ALL-UNNAMED",
                "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
                "--add-opens=java.base/java.net=ALL-UNNAMED"
        };
        for (String e : exports) a.add(e);
        String cacio = listJars(new File(gd, "caciocavallo17"));
        if (cacio.length() > 0) a.add("-Xbootclasspath/a:" + cacio);
        // logging config
        JSONObject logging = ver.optJSONObject("logging");
        if (logging != null && logging.optJSONObject("client") != null
                && logging.optJSONObject("client").optJSONObject("file") != null) {
            a.add("-Dlog4j.configurationFile=" + new File(gd, "logging/"
                    + logging.optJSONObject("client").optJSONObject("file").optString("id")).getAbsolutePath());
        }
        a.addAll(jvm);
        // version json 把 jna.tmpdir 指到 nativeLibraryDir（不可写）→ 改回缓存目录
        a.add("-Djna.tmpdir=" + cachePath);

        a.add(ver.optString("mainClass", "net.minecraft.client.main.Main"));

        // game args
        java.util.Map<String, String> gvars = new java.util.HashMap<>(vars);
        gvars.put("auth_player_name", playerName);
        gvars.put("auth_uuid", "00000000-0000-0000-0000-000000000000".replace("-", ""));
        gvars.put("auth_access_token", "0");
        gvars.put("auth_session", "0");
        gvars.put("auth_xuid", "0");
        gvars.put("user_type", "msa");
        gvars.put("user_properties", "{}");
        gvars.put("clientid", "0");
        gvars.put("assets_root", new File(gd, "assets").getAbsolutePath());
        gvars.put("game_assets", new File(gd, "assets").getAbsolutePath());
        gvars.put("assets_index_name", ver.optString("assets"));
        gvars.put("game_directory", gd.getAbsolutePath());
        gvars.put("version_type", ver.optString("type", "release"));
        if (args != null) addArgs(args.optJSONArray("game"), gvars, a);

        Log.i(TAG, "args: " + a.toString());
        p.onProgress("启动 JVM", 99);

        int code = JavaBoot.launch(ctx, a);
        Log.i(TAG, "JVM exit " + code);
        return code;
    }
}
