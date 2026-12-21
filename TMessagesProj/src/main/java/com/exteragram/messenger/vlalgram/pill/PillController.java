package com.exteragram.messenger.vlalgram.pill;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;

import com.exteragram.messenger.vlalgram.PillConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.LaunchActivity;

/** Живёт в главном потоке: показывает, обновляет и убирает оверлей-пилюлю. */
public final class PillController {

    private static final PillController INSTANCE = new PillController();

    public static PillController getInstance() {
        return INSTANCE;
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideRunnable = new Runnable() {
        @Override
        public void run() {
            hideNow();
        }
    };

    private Context appContext;
    private WindowManager windowManager;
    private PillOverlayView pillView;
    private WindowManager.LayoutParams layoutParams;
    private int account;
    private long dialogId;
    private boolean replyExpanded;

    private PillController() {}

    public void show(final Context context, final int account, final long dialogId, final String title, final String text) {
        final Context app = context.getApplicationContext();
        mainHandler.post(() -> doShow(app, account, dialogId, title, text));
    }

    public void hide() {
        mainHandler.post(this::hideNow);
    }

    private void doShow(Context context, int account, long dialogId, String title, String text) {
        appContext = context;
        this.account = account;
        this.dialogId = dialogId;
        replyExpanded = false;
        if (windowManager == null) {
            windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        }
        if (pillView == null) {
            pillView = new PillOverlayView(context, createListener());
            layoutParams = createLayoutParams(context);
            try {
                windowManager.addView(pillView, layoutParams);
            } catch (Throwable e) {
                FileLog.e(e);
                pillView = null;
                layoutParams = null;
                return;
            }
            pillView.setScaleX(0.72f);
            pillView.setScaleY(0.72f);
            pillView.setAlpha(0f);
            pillView.setTranslationY(-AndroidUtilities.dp(30f));
            pillView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(280)
                    .setInterpolator(new OvershootInterpolator(1.1f))
                    .start();
        }
        restyleWindow(false);
        pillView.bind(dialogId, title, text, PillConfig.isShowText(), PillConfig.isQuickReply());
        scheduleHide();
    }

    private PillOverlayView.Listener createListener() {
        return new PillOverlayView.Listener() {
            @Override
            public void onOpenChat() {
                long targetDialogId = dialogId;
                int targetAccount = account;
                hideNow();
                openChat(targetDialogId, targetAccount);
            }

            @Override
            public void onReplyRequested() {
                if (pillView == null) {
                    return;
                }
                replyExpanded = true;
                mainHandler.removeCallbacks(hideRunnable);
                restyleWindow(true);
                pillView.expandReply();
                pillView.post(() -> {
                    if (pillView == null) {
                        return;
                    }
                    pillView.focusInput();
                    InputMethodManager imm = (InputMethodManager) appContext.getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(pillView.getInputView(), InputMethodManager.SHOW_IMPLICIT);
                    }
                });
            }

            @Override
            public void onSendReply(String text) {
                long targetDialogId = dialogId;
                int targetAccount = account;
                hideNow();
                if (targetDialogId == 0L) {
                    return;
                }
                SendMessagesHelper.getInstance(targetAccount)
                        .sendMessage(SendMessagesHelper.SendMessageParams.of(text, targetDialogId));
            }

            @Override
            public void onDismiss() {
                hideNow();
            }
        };
    }

    private void restyleWindow(boolean focusable) {
        if (windowManager == null || pillView == null || layoutParams == null) {
            return;
        }
        if (focusable) {
            layoutParams.flags = WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
            layoutParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        } else {
            layoutParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            layoutParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        }
        try {
            windowManager.updateViewLayout(pillView, layoutParams);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private WindowManager.LayoutParams createLayoutParams(Context context) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams();
        params.type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        params.format = PixelFormat.TRANSLUCENT;
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
        params.width = Math.min(AndroidUtilities.dp(440f), screenWidth - AndroidUtilities.dp(24f));
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;
        params.x = 0;
        params.y = topOffset(context);
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        return params;
    }

    private int topOffset(Context context) {
        int resourceId = context.getResources().getIdentifier("status_bar_height", "dimen", "android");
        int statusBar = resourceId > 0 ? context.getResources().getDimensionPixelSize(resourceId) : 0;
        return statusBar + AndroidUtilities.dp(8f);
    }

    private void scheduleHide() {
        mainHandler.removeCallbacks(hideRunnable);
        if (pillView != null && !replyExpanded) {
            mainHandler.postDelayed(hideRunnable, PillConfig.getDuration() * 1000L);
        }
    }

    private void hideNow() {
        mainHandler.removeCallbacks(hideRunnable);
        replyExpanded = false;
        if (pillView == null) {
            return;
        }
        try {
            InputMethodManager imm = (InputMethodManager) appContext.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(pillView.getWindowToken(), 0);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        if (windowManager != null) {
            try {
                windowManager.removeView(pillView);
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        pillView = null;
        layoutParams = null;
    }

    private void openChat(long dialogId, int account) {
        if (appContext == null || dialogId == 0L) {
            return;
        }
        try {
            long userId = UserConfig.getInstance(account).getClientUserId();
            String url = dialogId > 0
                    ? "tg://openmessage?user_id=" + dialogId + "&account_user_id=" + userId
                    : "tg://openmessage?chat_id=" + (-dialogId) + "&account_user_id=" + userId;
            Intent intent = new Intent(appContext, LaunchActivity.class);
            intent.setAction(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            appContext.startActivity(intent);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }
}
