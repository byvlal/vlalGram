package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * «Держаться в памяти» (рут).
 *  - пока рут не выдан: проверка su каждые 15 с (пока фича включена);
 *  - ручная кнопка «Проверить» — кд 5 с;
 *  - как только рут выдан: периодический опрос прекращается, фича активна
 *    (oom_score_adj=-1000 + deviceidle whitelist + active standby bucket);
 *  - если рут сняли: провал keep-alive команды -> снова ждём/опрашиваем;
 *    детект также при старте приложения и вручную кнопкой.
 */
public final class VlalRootKeepAlive {

    private static final String KEY_ENABLED = "root_keepalive_enabled";
    private static final String KEY_GRANTED = "root_keepalive_granted";
    private static final long PROBE_INTERVAL_MS = 15000L;
    private static final long KEEP_ALIVE_MS = 60000L;
    private static final long MANUAL_COOLDOWN_MS = 5000L;

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static volatile boolean probing;
    private static long lastManualCheck;
    private static boolean probeScheduled;

    private VlalRootKeepAlive() { }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(VlalBotConfig.PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled() { return prefs().getBoolean(KEY_ENABLED, false); }
    public static boolean isRootGranted() { return prefs().getBoolean(KEY_GRANTED, false); }

    public static void setEnabled(boolean enabled) {
        prefs().edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (enabled) {
            if (isRootGranted()) {
                runKeepAlive();
            } else {
                startProbeLoop();
            }
        } else {
            handler.removeCallbacks(probeRunnable);
            probeScheduled = false;
            handler.removeCallbacks(keepAliveRunnable);
            try {
                execRoot("echo 0 > /proc/" + android.os.Process.myPid() + "/oom_score_adj");
            } catch (Throwable ignore) { }
        }
    }

    /** Вызывать при старте приложения. */
    public static void start() {
        if (!isEnabled()) return;
        lastManualCheck = 0;
        if (isRootGranted()) {
            // Проверка при старте: рут мог быть снят, пока приложение не работало.
            handler.postDelayed(() -> {
                if (!runKeepAlive()) {
                    prefs().edit().putBoolean(KEY_GRANTED, false).apply();
                    startProbeLoop();
                }
            }, 500);
        } else {
            startProbeLoop();
        }
    }

    private static final Runnable probeRunnable = new Runnable() {
        @Override public void run() {
            probeScheduled = false;
            if (!isEnabled() || isRootGranted() || probing) return;
            probeAsync(false, null);
            scheduleProbe();
        }
    };

    private static final Runnable keepAliveRunnable = new Runnable() {
        @Override public void run() {
            if (!isEnabled()) return;
            boolean ok = runKeepAlive();
            if (!ok) {
                prefs().edit().putBoolean(KEY_GRANTED, false).apply();
                startProbeLoop();
            } else {
                handler.postDelayed(this, KEEP_ALIVE_MS);
            }
        }
    };

    private static void startProbeLoop() {
        if (!isEnabled() || probing) return;
        if (!probeScheduled) {
            scheduleProbe();
        }
    }

    private static void scheduleProbe() {
        if (!isEnabled() || isRootGranted()) return;
        probeScheduled = true;
        handler.removeCallbacks(probeRunnable);
        handler.postDelayed(probeRunnable, PROBE_INTERVAL_MS);
    }

    /** Ручная проверка с кд 5 с. */
    public static void manualCheck(final Callback callback) {
        long now = System.currentTimeMillis();
        if (now - lastManualCheck < MANUAL_COOLDOWN_MS) {
            if (callback != null) callback.onResult(isRootGranted(), "cooldown", MANUAL_COOLDOWN_MS - (now - lastManualCheck));
            return;
        }
        lastManualCheck = now;
        if (!isEnabled()) {
            if (callback != null) callback.onResult(false, "disabled", 0);
            return;
        }
        probeAsync(true, callback);
    }

    public static long manualCooldownLeft() {
        long left = MANUAL_COOLDOWN_MS - (System.currentTimeMillis() - lastManualCheck);
        return Math.max(0, left);
    }

    public interface Callback {
        void onResult(boolean granted, String detail, long cooldownLeft);
    }

    private static void probeAsync(final boolean manual, final Callback callback) {
        if (probing) return;
        probing = true;
        new Thread(() -> {
            boolean ok = checkRoot();
            if (ok) {
                prefs().edit().putBoolean(KEY_GRANTED, true).apply();
                handler.removeCallbacks(probeRunnable);
                probeScheduled = false;
                runKeepAlive();
                handler.removeCallbacks(keepAliveRunnable);
                handler.postDelayed(keepAliveRunnable, KEEP_ALIVE_MS);
            }
            final boolean granted = ok;
            probing = false;
            handler.post(() -> {
                if (callback != null) callback.onResult(granted, granted ? "granted" : "no_root", manualCooldownLeft());
            });
        }, "vlal-root-probe").start();
    }

    private static boolean checkRoot() {
        try {
            String out = execRoot("id");
            return out != null && out.contains("uid=0");
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean runKeepAlive() {
        try {
            String pkg = ApplicationLoader.applicationContext.getPackageName();
            int pid = android.os.Process.myPid();
            String cmd = "echo -1000 > /proc/" + pid + "/oom_score_adj; "
                    + "cmd deviceidle whitelist +" + pkg + " >/dev/null 2>&1; "
                    + "am set-standby-bucket " + pkg + " active >/dev/null 2>&1; "
                    + "echo ok";
            String out = execRoot(cmd);
            return out != null && out.contains("ok");
        } catch (Throwable t) {
            FileLog.e(t);
            return false;
        }
    }

    private static String execRoot(String cmd) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            }
            p.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignore) { }
        }
    }
}
