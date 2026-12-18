package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.exteragram.messenger.preferences.components.CustomPreferenceCell;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;

public class SignatureEditorCell extends LinearLayout implements CustomPreferenceCell, Theme.Colorable {

    private final Theme.ResourcesProvider resourcesProvider;
    private final BaseFragment fragment;
    private final TextView labelView;
    private final EditTextBoldCursor editText;
    private final ImageView emojiButton;
    private boolean updating;
    private Runnable changeListener;

    public SignatureEditorCell(Context context, BaseFragment fragment, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.fragment = fragment;
        this.resourcesProvider = resourcesProvider;

        setOrientation(VERTICAL);
        setPadding(AndroidUtilities.dp(21), AndroidUtilities.dp(10), AndroidUtilities.dp(21), AndroidUtilities.dp(12));
        setWillNotDraw(false);

        labelView = new TextView(context);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        labelView.setTypeface(AndroidUtilities.bold());
        labelView.setText(LocaleController.getString(R.string.SignatureText));
        addView(labelView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.START, 0, 0, 0, 4));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        editText = new EditTextBoldCursor(context);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        editText.setHint(LocaleController.getString(R.string.SignatureTextHint));
        editText.setBackground(null);
        editText.setPadding(0, 0, 0, 0);
        editText.setSingleLine(true);
        editText.setLines(1);
        editText.setMaxLines(1);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        editText.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        editText.setPadding(0, AndroidUtilities.dp(11), 0, AndroidUtilities.dp(11));
        row.addView(editText, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f, Gravity.CENTER_VERTICAL));

        emojiButton = new ImageView(context);
        emojiButton.setScaleType(ImageView.ScaleType.CENTER);
        emojiButton.setImageResource(R.drawable.smiles_tab_smiles);
        emojiButton.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8), AndroidUtilities.dp(8));
        emojiButton.setContentDescription(LocaleController.getString(R.string.SignatureText));
        row.addView(emojiButton, LayoutHelper.createLinear(42, 42, Gravity.CENTER_VERTICAL, 6, 0, 0, 0));

        emojiButton.setOnClickListener(v -> {
            EmojiPickerDialog dialog = new EmojiPickerDialog(getContext(), fragment, resourcesProvider, editText);
            dialog.show();
        });

        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (updating) {
                    return;
                }
                String text = s.toString();
                ArrayList<SignatureConfig.EmojiInfo> emojis = new ArrayList<>();
                AnimatedEmojiSpan[] spans = s.getSpans(0, s.length(), AnimatedEmojiSpan.class);
                if (spans != null) {
                    for (AnimatedEmojiSpan span : spans) {
                        int start = s.getSpanStart(span);
                        int end = s.getSpanEnd(span);
                        if (start >= 0 && end > start && span.getDocumentId() != 0) {
                            emojis.add(new SignatureConfig.EmojiInfo(start, end - start, span.getDocumentId()));
                        }
                    }
                }
                SignatureConfig.setTextAndEmojis(text, emojis);
                if (changeListener != null) {
                    changeListener.run();
                }
            }
        });

        updateColors();
        reload();
    }

    public void setChangeListener(Runnable listener) {
        changeListener = listener;
    }

    public void reload() {
        updating = true;
        try {
            String text = SignatureConfig.getText();
            SpannableStringBuilder builder = new SpannableStringBuilder(text == null ? "" : text);
            ArrayList<SignatureConfig.EmojiInfo> emojis = SignatureConfig.getEmojis();
            for (SignatureConfig.EmojiInfo info : emojis) {
                if (info.documentId == 0 || info.offset < 0 || info.length <= 0 || info.offset + info.length > builder.length()) {
                    continue;
                }
                AnimatedEmojiSpan span = new AnimatedEmojiSpan(info.documentId, editText.getPaint().getFontMetricsInt());
                span.cacheType = AnimatedEmojiDrawable.CACHE_TYPE_KEYBOARD;
                builder.setSpan(span, info.offset, info.offset + info.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            editText.setText(builder);
            editText.setSelection(editText.length());
        } finally {
            updating = false;
        }
    }

    @Override
    public void updateColors() {
        setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider));
        int textColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        labelView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider));
        editText.setTextColor(textColor);
        editText.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText, resourcesProvider));
        editText.setCursorColor(textColor);
        emojiButton.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon, resourcesProvider), PorterDuff.Mode.MULTIPLY));
        emojiButton.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider), Theme.RIPPLE_MASK_CIRCLE_20DP));
        invalidate();
    }

    @Override
    public boolean isSameCell(@Nullable Object object) {
        return this == object;
    }
}
