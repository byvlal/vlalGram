package com.exteragram.messenger.vlalgram.pill;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.exteragram.messenger.vlalgram.PillConfig;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.utils.pip.PipEnvironment;

/** Держит процесс в foreground, пока пилюля видна, и передаёт показ в PillController. */
public class PillOverlayService extends Service {

    private static final String ACTION_SHOW = "com.exteragram.messenger.vlalgram.pill.SHOW";
    private static final String EXTRA_ACCOUNT = "account";
    private static final String EXTRA_DIALOG_ID = "dialog_id";
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_TEXT = "text";
    private static final int NOTIFICATION_ID = 43;
    private static final long STOP_DELAY_MS = 1000L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable stopRunnable = new Runnable() {
        @Override
        public void run() {
            stopSelf();
        }
    };

    public static void showMessage(Context context, int account, long dialogId, String title, String text) {
        if (!PillConfig.isEnabled() || !PipEnvironment.canDrawOverlays(context)) {
            return;
        }
        start(context, account, dialogId, title, text);
    }

    public static void showPreview(Context context) {
        if (!PipEnvironment.canDrawOverlays(context)) {
            return;
        }
        start(context, UserConfig.selectedAccount, 0L,
                LocaleController.getString(R.string.VlalPillTitle),
                LocaleController.getString(R.string.VlalPillInfo));
    }

    private static void start(Context context, int account, long dialogId, String title, String text) {
        Intent intent = new Intent(context, PillOverlayService.class)
                .setAction(ACTION_SHOW)
                .putExtra(EXTRA_ACCOUNT, account)
                .putExtra(EXTRA_DIALOG_ID, dialogId)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_TEXT, text);
        try {
            ContextCompat.startForegroundService(context, intent);
        } catch (Throwable e) {
            FileLog.e(e);
            PillController.getInstance().show(context, account, dialogId, title, text);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !ACTION_SHOW.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForegroundCompat();
        int account = intent.getIntExtra(EXTRA_ACCOUNT, UserConfig.selectedAccount);
        long dialogId = intent.getLongExtra(EXTRA_DIALOG_ID, 0L);
        String title = intent.getStringExtra(EXTRA_TITLE);
        String text = intent.getStringExtra(EXTRA_TEXT);
        PillController.getInstance().show(ApplicationLoader.applicationContext, account, dialogId, title, text);
        mainHandler.removeCallbacks(stopRunnable);
        mainHandler.postDelayed(stopRunnable, PillConfig.getDuration() * 1000L + STOP_DELAY_MS);
        return START_NOT_STICKY;
    }

    private void startForegroundCompat() {
        try {
            NotificationsController.checkOtherNotificationsChannel();
            NotificationCompat.Builder builder = new NotificationCompat.Builder(
                    ApplicationLoader.applicationContext, NotificationsController.OTHER_NOTIFICATIONS_CHANNEL);
            builder.setSmallIcon(android.R.drawable.stat_notify_chat);
            builder.setContentTitle(LocaleController.getString(R.string.VlalPillTitle));
            builder.setOnlyAlertOnce(true);
            builder.setOngoing(true);
            startForeground(NOTIFICATION_ID, builder.build());
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onDestroy() {
        mainHandler.removeCallbacks(stopRunnable);
        PillController.getInstance().hide();
        super.onDestroy();
    }
}
