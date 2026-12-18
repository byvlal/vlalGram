package com.exteragram.messenger.vlalgram;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.exteragram.messenger.preferences.components.CustomPreferenceCell;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.MotionBackgroundDrawable;

@SuppressLint("ViewConstructor")
public class SignaturePreviewCell extends LinearLayout implements CustomPreferenceCell {

    private final ChatMessageCell messageCell;
    private final Drawable shadowDrawable;
    private final ColorDrawable monetBackgroundDrawable;

    public SignaturePreviewCell(Context context) {
        super(context);
        setWillNotDraw(false);
        setOrientation(VERTICAL);
        setPadding(0, AndroidUtilities.dp(11), 0, AndroidUtilities.dp(11));

        monetBackgroundDrawable = new ColorDrawable(Theme.getColor(Theme.key_windowBackgroundGray));
        shadowDrawable = Theme.getThemedDrawable(context, R.drawable.greydivider_bottom, Theme.key_windowBackgroundGrayShadow);

        messageCell = new ChatMessageCell(context, UserConfig.selectedAccount);
        messageCell.setDelegate(new ChatMessageCell.ChatMessageCellDelegate() {
            @Override
            public boolean canPerformActions() {
                return true;
            }
        });
        messageCell.isChat = false;
        messageCell.setFullyDraw(true);
        addView(messageCell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        refreshPreview();
    }

    public void refreshPreview() {
        String sample = LocaleController.getString(R.string.SignaturePreviewMessage);
        SignatureConfig.Composed composed = SignatureConfig.compose(sample, null, false);
        String text = composed != null ? composed.text : sample;

        TLRPC.TL_message message = new TLRPC.TL_message();
        message.message = text;
        message.date = (int) (System.currentTimeMillis() / 1000);
        message.dialog_id = 1;
        message.flags = 259;
        message.out = true;
        message.id = 1;
        long myId = UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId();
        message.from_id = new TLRPC.TL_peerUser();
        message.from_id.user_id = myId != 0 ? myId : 1;
        message.peer_id = new TLRPC.TL_peerUser();
        message.peer_id.user_id = 1;
        message.media = new TLRPC.TL_messageMediaEmpty();
        if (composed != null && composed.entities != null) {
            message.entities.addAll(composed.entities);
        }

        MessageObject messageObject = new MessageObject(UserConfig.selectedAccount, message, true, false);
        messageCell.setMessageObject(messageObject, null, false, false, false);
        messageCell.requestLayout();
        messageCell.invalidate();
        requestLayout();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Drawable drawable = Theme.isCurrentThemeMonet() ? monetBackgroundDrawable : Theme.getCachedWallpaperNonBlocking();
        if (drawable != null) {
            int viewWidth = getMeasuredWidth();
            int viewHeight = getMeasuredHeight();
            drawable.setAlpha(Theme.isCurrentThemeMonet() ? 150 : 255);
            if (drawable instanceof ColorDrawable || drawable instanceof GradientDrawable || drawable instanceof MotionBackgroundDrawable) {
                drawable.setBounds(0, 0, viewWidth, viewHeight);
                drawable.draw(canvas);
            } else {
                int intrinsicWidth = drawable.getIntrinsicWidth();
                int intrinsicHeight = drawable.getIntrinsicHeight();
                if (intrinsicWidth > 0 && intrinsicHeight > 0) {
                    boolean tile = drawable instanceof BitmapDrawable bitmapDrawable && bitmapDrawable.getTileModeX() == Shader.TileMode.REPEAT;
                    if (tile) {
                        canvas.save();
                        float scale = 2.0f / AndroidUtilities.density;
                        canvas.scale(scale, scale);
                        drawable.setBounds(0, 0, (int) Math.ceil(viewWidth / scale), (int) Math.ceil(viewHeight / scale));
                        drawable.draw(canvas);
                        canvas.restore();
                    } else {
                        float scale = Math.max((float) viewWidth / intrinsicWidth, (float) viewHeight / intrinsicHeight);
                        int width = (int) Math.ceil(intrinsicWidth * scale);
                        int height = (int) Math.ceil(intrinsicHeight * scale);
                        int x = (viewWidth - width) / 2;
                        int y = (viewHeight - height) / 2;
                        canvas.save();
                        canvas.clipRect(0, 0, viewWidth, viewHeight);
                        drawable.setBounds(x, y, x + width, y + height);
                        drawable.draw(canvas);
                        canvas.restore();
                    }
                }
            }
        }
        shadowDrawable.setBounds(0, 0, getMeasuredWidth(), getMeasuredHeight());
        shadowDrawable.draw(canvas);
    }

    @Override
    public boolean isSameCell(@Nullable Object object) {
        return this == object;
    }
}
