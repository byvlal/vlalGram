package com.exteragram.messenger.vlalgram.clean;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import com.exteragram.messenger.vlalgram.CleanShotConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;

/** Режим презентации в чате: маскирует шапку и панель ввода на время показа/скриншота. */
public class CleanChatController {

    private final ChatActivity chat;
    private final ViewGroup container;
    private final CleanChatOverlayView overlay;
    private final ViewTreeObserver.OnGlobalLayoutListener layoutListener;
    private boolean active;

    public CleanChatController(ChatActivity chat, ViewGroup container) {
        this.chat = chat;
        this.container = container;
        this.overlay = new CleanChatOverlayView(chat.getContext(), this);
        this.overlay.setVisibility(View.GONE);
        this.layoutListener = () -> {
            if (active) {
                overlay.invalidate();
            }
        };
        container.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
    }

    public View getOverlayView() {
        return overlay;
    }

    public boolean isActive() {
        return active;
    }

    public void toggle() {
        setActive(!active);
    }

    public void setActive(boolean value) {
        active = value;
        overlay.setVisibility(active ? View.VISIBLE : View.GONE);
        if (active) {
            overlay.invalidate();
        }
    }

    public void onDestroy() {
        container.getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
        active = false;
    }

    public void drawMasks(Canvas canvas, Paint paint, RectF rect) {
        if (!active) {
            return;
        }
        int width = container.getWidth();
        int height = container.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        int solid = Theme.getColor(Theme.key_actionBarDefault, chat.getResourceProvider());
        boolean solidStyle = CleanShotConfig.getMaskStyle() == CleanShotConfig.STYLE_SOLID;
        paint.setColor(solidStyle ? solid : withAlpha(solid, 0xE6));
        int radius = AndroidUtilities.dp(18f);

        if (CleanShotConfig.isMaskHeader()) {
            float bottom = headerBottom();
            if (bottom > 0) {
                canvas.drawRect(0, 0, width, Math.max(0, bottom - radius), paint);
                rect.set(0, bottom - radius * 2f, width, bottom);
                canvas.drawRoundRect(rect, radius, radius, paint);
            }
        }
        if (CleanShotConfig.isMaskInput() || CleanShotConfig.isMaskKeyboard()) {
            float top = inputTop(height);
            if (top < height) {
                canvas.drawRect(0, top + radius, width, height, paint);
                rect.set(0, top, width, top + radius * 2f);
                canvas.drawRoundRect(rect, radius, radius, paint);
            }
        }
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private float headerBottom() {
        ActionBar actionBar = chat.getActionBar();
        if (actionBar == null) {
            return 0;
        }
        int[] barLocation = new int[2];
        int[] containerLocation = new int[2];
        actionBar.getLocationInWindow(barLocation);
        container.getLocationInWindow(containerLocation);
        int bottom = barLocation[1] - containerLocation[1] + actionBar.getHeight();
        if (bottom <= AndroidUtilities.dp(8f)) {
            bottom = AndroidUtilities.statusBarHeight + ActionBar.getCurrentActionBarHeight();
        }
        return bottom + AndroidUtilities.dp(4f);
    }

    private float inputTop(int containerHeight) {
        ChatActivityEnterView input = chat.getChatActivityEnterView();
        if (input == null || input.getVisibility() != View.VISIBLE) {
            return containerHeight - AndroidUtilities.dp(64f);
        }
        int[] inputLocation = new int[2];
        int[] containerLocation = new int[2];
        input.getLocationInWindow(inputLocation);
        container.getLocationInWindow(containerLocation);
        int top = inputLocation[1] - containerLocation[1] - AndroidUtilities.dp(4f);
        return Math.max(0, top);
    }
}
