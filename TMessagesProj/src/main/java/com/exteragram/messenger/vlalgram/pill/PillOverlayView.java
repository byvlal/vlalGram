package com.exteragram.messenger.vlalgram.pill;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.Components.LayoutHelper;

/** Сама пилюля: свёрнутый вид, свайп вверх для скрытия и раскрывающееся поле быстрого ответа. */
public class PillOverlayView extends LinearLayout {

    public interface Listener {
        void onOpenChat();
        void onReplyRequested();
        void onSendReply(String text);
        void onDismiss();
    }

    private final Listener listener;
    private final TextView titleView;
    private final TextView textView;
    private final TextView replyButton;
    private final TextView closeButton;
    private final TextView sendButton;
    private final EditText input;
    private final LinearLayout replyRow;

    private final int touchSlop;
    private float downX;
    private float downY;

    public PillOverlayView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setOrientation(VERTICAL);
        setPadding(AndroidUtilities.dp(14f), AndroidUtilities.dp(10f), AndroidUtilities.dp(10f), AndroidUtilities.dp(10f));
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(AndroidUtilities.dp(26f));
        background.setColor(0xF2181A1F);
        background.setStroke(AndroidUtilities.dp(1f), 0x33FFFFFF);
        setBackground(background);
        setElevation(AndroidUtilities.dp(10f));

        LinearLayout contentRow = new LinearLayout(context);
        contentRow.setOrientation(HORIZONTAL);
        contentRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_vlal_foreground);
        contentRow.addView(icon, LayoutHelper.createLinear(26, 26, Gravity.CENTER_VERTICAL, 0f, 0f, 10f, 0f));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(VERTICAL);
        titleView = new TextView(context);
        titleView.setTextColor(0xFFFFFFFF);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        textView = new TextView(context);
        textView.setTextColor(0xCCFFFFFF);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        contentRow.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL));

        replyButton = createAction(context, "↩", AndroidUtilities.dp(20f));
        replyButton.setContentDescription(context.getString(R.string.VlalPillQuickReply));
        replyButton.setOnClickListener(v -> listener.onReplyRequested());
        contentRow.addView(replyButton, LayoutHelper.createLinear(34, 34, Gravity.CENTER_VERTICAL));

        closeButton = createAction(context, "×", AndroidUtilities.dp(22f));
        closeButton.setOnClickListener(v -> listener.onDismiss());
        contentRow.addView(closeButton, LayoutHelper.createLinear(34, 34, Gravity.CENTER_VERTICAL));

        contentRow.setOnClickListener(v -> listener.onOpenChat());
        addView(contentRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        replyRow = new LinearLayout(context);
        replyRow.setOrientation(HORIZONTAL);
        replyRow.setGravity(Gravity.CENTER_VERTICAL);
        replyRow.setVisibility(GONE);
        input = new EditText(context);
        input.setBackground(null);
        input.setHintTextColor(0x88FFFFFF);
        input.setTextColor(0xFFFFFFFF);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        input.setHint(R.string.VlalPillReplyHint);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setPadding(0, AndroidUtilities.dp(8f), 0, AndroidUtilities.dp(8f));
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendReply();
                return true;
            }
            return false;
        });
        replyRow.addView(input, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL));

        sendButton = new TextView(context);
        sendButton.setTextColor(0xFFFFFFFF);
        sendButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        sendButton.setTypeface(AndroidUtilities.bold());
        sendButton.setText(R.string.VlalPillSend);
        sendButton.setPadding(AndroidUtilities.dp(12f), AndroidUtilities.dp(6f), AndroidUtilities.dp(8f), AndroidUtilities.dp(6f));
        GradientDrawable sendBackground = new GradientDrawable();
        sendBackground.setCornerRadius(AndroidUtilities.dp(16f));
        sendBackground.setColor(0xFF2AABEE);
        sendButton.setBackground(sendBackground);
        sendButton.setOnClickListener(v -> sendReply());
        replyRow.addView(sendButton, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
        addView(replyRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 6f, 0f, 0f));
    }

    private TextView createAction(Context context, String symbol, float size) {
        TextView view = new TextView(context);
        view.setTextColor(0xFFFFFFFF);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    public void bind(long dialogId, String title, String text, boolean showText, boolean quickReply) {
        titleView.setText(title == null ? "" : title);
        boolean hasText = showText && text != null && !text.isEmpty();
        textView.setText(hasText ? text : "");
        textView.setVisibility(hasText ? VISIBLE : GONE);
        replyButton.setVisibility(quickReply && dialogId != 0L ? VISIBLE : GONE);
        replyRow.setVisibility(GONE);
        input.setText("");
        setTranslationY(0f);
        setAlpha(1f);
    }

    public void expandReply() {
        replyRow.setVisibility(VISIBLE);
        input.requestFocus();
    }

    public void focusInput() {
        input.requestFocus();
    }

    public View getInputView() {
        return input;
    }

    public boolean isReplyExpanded() {
        return replyRow.getVisibility() == VISIBLE;
    }

    private void sendReply() {
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        input.setText("");
        listener.onSendReply(text);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getRawX();
                downY = ev.getRawY();
                break;
            case MotionEvent.ACTION_MOVE: {
                float dy = ev.getRawY() - downY;
                float dx = ev.getRawX() - downX;
                if (dy < -touchSlop && Math.abs(dy) > Math.abs(dx)) {
                    return true;
                }
                break;
            }
            default:
                break;
        }
        return false;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                float dy = Math.min(0f, ev.getRawY() - downY);
                setTranslationY(dy);
                setAlpha(Math.max(0.35f, 1f + dy / AndroidUtilities.dp(120f)));
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (getTranslationY() < -AndroidUtilities.dp(28f)) {
                    listener.onDismiss();
                } else {
                    animate().translationY(0f).alpha(1f).setDuration(150).start();
                }
                return true;
            }
            default:
                return true;
        }
    }
}
