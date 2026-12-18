package org.telegram.messenger;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * vlalGram crash & log writer.
 * Writes crashes and logs to /storage/emulated/0/влалGram/ when "All files access"
 * is granted, otherwise falls back to the app-specific external files directory.
 */
public final class VlalLogger {
    private static final String TAG = "VlalLogger";
    // "влалGram" in unicode escapes to avoid encoding issues
    private static final String APP_LOG_FOLDER = "\u0432\u043b\u0430\u043bGram";
    private static final Object LOCK = new Object();
    private static volatile File cachedLogsDir;
    private static volatile boolean installed;

    private VlalLogger() {
    }

    public static void init(Application app) {
        if (installed) {
            return;
        }
        installed = true;
        try {
            File base = getTargetBaseDir();
            if (base != null) {
                File logs = new File(base, "logs");
                if (!logs.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    logs.mkdirs();
                }
                cachedLogsDir = logs;
                copyLegacyLogs(app, base);
            }
            checkNativeCrashFlag(base);
        } catch (Throwable t) {
            Log.e(TAG, "VlalLogger init failed", t);
        }
        try {
            Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new VlalUncaughtHandler(previous));
        } catch (Throwable t) {
            Log.e(TAG, "Failed to install uncaught exception handler", t);
        }
    }

    /**
     * Public shared folder /storage/emulated/0/влалGram if usable, else app-specific fallback.
     */
    public static File getTargetBaseDir() {
        Context ctx = ApplicationLoader.applicationContext;
        if (ctx == null) {
            return null;
        }
        try {
            File publicBase = new File(Environment.getExternalStorageDirectory(), APP_LOG_FOLDER);
            if (isPublicStorageWritable(publicBase)) {
                if (!publicBase.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    publicBase.mkdirs();
                }
                File probe = new File(publicBase, ".write_probe");
                if (probe.exists() || probe.createNewFile()) {
                    boolean ok = probe.canWrite();
                    //noinspection ResultOfMethodCallIgnored
                    probe.delete();
                    if (ok) {
                        return publicBase;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            File ext = ctx.getExternalFilesDir(null);
            if (ext != null) {
                File base = new File(ext, APP_LOG_FOLDER);
                if (!base.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    base.mkdirs();
                }
                if (base.isDirectory()) {
                    return base;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            File base = new File(ctx.getFilesDir(), APP_LOG_FOLDER);
            if (!base.exists()) {
                //noinspection ResultOfMethodCallIgnored
                base.mkdirs();
            }
            return base;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isPublicStorageWritable(File base) {
        if (Build.VERSION.SDK_INT >= 30) {
            if (!Environment.isExternalStorageManager()) {
                return false;
            }
        }
        return base.isDirectory() || base.mkdirs() || base.isDirectory();
    }

    public static File getLogsDir() {
        File dir = cachedLogsDir;
        if (dir != null) {
            return dir;
        }
        synchronized (LOCK) {
            dir = cachedLogsDir;
            if (dir == null) {
                File base = getTargetBaseDir();
                if (base == null) {
                    return null;
                }
                dir = new File(base, "logs");
                if (!dir.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    dir.mkdirs();
                }
                cachedLogsDir = dir;
            }
            return dir;
        }
    }

    /**
     * Asks for "All files access" once (Android 11+) so logs can be written to /storage/emulated/0/влалGram.
     */
    public static void ensureStoragePermission(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 30) {
            return;
        }
        try {
            if (Environment.isExternalStorageManager()) {
                return;
            }
            SharedPreferences prefs = activity.getSharedPreferences("vlalgram", Context.MODE_PRIVATE);
            if (prefs.getBoolean("storage_prompted", false)) {
                return;
            }
            boolean launched = false;
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(intent);
                launched = true;
            } catch (Throwable t) {
                try {
                    activity.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    launched = true;
                } catch (Throwable ignored) {
                }
            }
            if (launched) {
                prefs.edit().putBoolean("storage_prompted", true).apply();
            }
        } catch (Throwable t) {
            Log.e(TAG, "ensureStoragePermission failed", t);
        }
    }

    private static void copyLegacyLogs(Context ctx, File base) {
        try {
            if (!isInPublicStorage(base)) {
                return;
            }
            File target = new File(base, "logs");
            if (!target.exists()) {
                //noinspection ResultOfMethodCallIgnored
                target.mkdirs();
            }
            File ext = ctx.getExternalFilesDir(null);
            if (ext == null) {
                return;
            }
            File[] sources = new File[]{
                    new File(ext, "logs"),
                    new File(new File(ext, APP_LOG_FOLDER), "logs")
            };
            for (File src : sources) {
                copyLogsFrom(src, target);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isInPublicStorage(File base) {
        try {
            String root = Environment.getExternalStorageDirectory().getCanonicalPath();
            String path = base.getCanonicalPath();
            return path.equals(root + File.separator + APP_LOG_FOLDER);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void copyLogsFrom(File srcDir, File dstDir) {
        try {
            if (srcDir == null || !srcDir.isDirectory() || srcDir.getCanonicalPath().equals(dstDir.getCanonicalPath())) {
                return;
            }
            File[] files = srcDir.listFiles();
            if (files == null) {
                return;
            }
            int copied = 0;
            for (File src : files) {
                if (src == null || !src.isFile() || copied >= 200) {
                    continue;
                }
                File dst = new File(dstDir, src.getName());
                if (dst.exists()) {
                    continue;
                }
                FileInputStream in = null;
                FileOutputStream out = null;
                try {
                    in = new FileInputStream(src);
                    out = new FileOutputStream(dst);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                    out.flush();
                    copied++;
                } catch (Throwable ignored) {
                } finally {
                    try { if (in != null) in.close(); } catch (Throwable ignored) {}
                    try { if (out != null) out.close(); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void checkNativeCrashFlag(File base) {
        try {
            File flag = new File(ApplicationLoader.getFilesDirFixed(), "native_crash.flag");
            if (!flag.exists()) {
                return;
            }
            File dir = base != null ? base : getTargetBaseDir();
            if (dir == null) {
                return;
            }
            String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
            File out = new File(dir, "native-crash-" + stamp + ".log");
            writeText(out, buildHeader("native crash flag detected from previous run") + "\n" + readLogcat());
        } catch (Throwable t) {
            Log.e(TAG, "checkNativeCrashFlag failed", t);
        }
    }

    private static String buildHeader(String reason) {
        StringBuilder sb = new StringBuilder();
        sb.append("vlalGram crash/error log\n");
        sb.append("reason: ").append(reason).append('\n');
        sb.append("time: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(new Date())).append('\n');
        try {
            Context ctx = ApplicationLoader.applicationContext;
            if (ctx != null) {
                android.content.pm.PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                sb.append("package: ").append(ctx.getPackageName()).append('\n');
                sb.append("version: ").append(info.versionName).append(" (").append(info.versionCode).append(")\n");
            }
        } catch (Throwable ignored) {
        }
        sb.append("device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" (").append(Build.DEVICE).append(")\n");
        sb.append("android: ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("locale: ").append(Locale.getDefault()).append('\n');
        return sb.toString();
    }

    private static void writeCrash(Thread thread, Throwable throwable) {
        try {
            File dir = getTargetBaseDir();
            if (dir == null) {
                return;
            }
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
            File out = new File(dir, "crash-" + stamp + ".log");
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println(buildHeader("uncaught exception in thread " + (thread != null ? thread.getName() : "unknown")));
            if (throwable != null) {
                throwable.printStackTrace(pw);
            }
            pw.println();
            pw.println("----- logcat (process buffer) -----");
            pw.println(readLogcat());
            pw.flush();
            writeText(out, sw.toString());
        } catch (Throwable t) {
            Log.e(TAG, "writeCrash failed", t);
        }
    }

    private static void writeText(File file, String text) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(file);
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
            try {
                out.getFD().sync();
            } catch (Throwable ignored) {
            }
        } catch (Throwable t) {
            Log.e(TAG, "writeText failed: " + file, t);
        } finally {
            try { if (out != null) out.close(); } catch (Throwable ignored) {}
        }
    }

    private static String readLogcat() {
        final StringBuilder sb = new StringBuilder();
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "-t", "400"});
            final Process p = process;
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    int limit = 64000;
                    while ((line = br.readLine()) != null && sb.length() < limit) {
                        sb.append(line).append('\n');
                    }
                } catch (Throwable ignored) {
                }
            });
            reader.start();
            reader.join(1200);
        } catch (Throwable ignored) {
        } finally {
            try { if (process != null) process.destroy(); } catch (Throwable ignored) {}
        }
        return sb.toString();
    }

    private static final class VlalUncaughtHandler implements Thread.UncaughtExceptionHandler {
        private final Thread.UncaughtExceptionHandler previous;

        VlalUncaughtHandler(Thread.UncaughtExceptionHandler previous) {
            this.previous = previous;
        }

        @Override
        public void uncaughtException(Thread thread, Throwable throwable) {
            try {
                writeCrash(thread, throwable);
            } catch (Throwable ignored) {
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            } else {
                try {
                    android.os.Process.killProcess(android.os.Process.myPid());
                } catch (Throwable ignored) {
                }
                System.exit(10);
            }
        }
    }
}
