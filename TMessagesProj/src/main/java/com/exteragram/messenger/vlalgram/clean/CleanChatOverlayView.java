package com.exteragram.messenger.vlalgram.clean;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.exteragram.messenger.vlalgram.CleanShotConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Рисует маски шапки/ввода поверх чата в режиме презентации; касания не перехватывает. */
public class CleanChatOverlayView extends View {

    private final CleanChatController controller;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public CleanChatOverlayView(android.content.Context context, CleanChatController controller) {
        super(context);
        this.controller = controller;
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        controller.drawMasks(canvas, paint, rect);
    }
}
