package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public final class SignatureConfig {

    public static final String PREFS_NAME = "vlalgram_settings";
    private static final String KEY_ENABLED = "signature_enabled";
    private static final String KEY_TEXT = "signature_text";
    private static final String KEY_POSITION = "signature_position";
    private static final String KEY_QUOTE = "signature_quote";
    private static final String KEY_EMOJIS = "signature_emojis";
    private static final String KEY_MIGRATION = "migration_version";
    private static final int MIGRATION_VERSION = 1;
    private static final String BROKEN_PREFIX = "LOC_ERR:null";

    public static final int POSITION_TOP = 0;
    public static final int POSITION_BOTTOM = 1;

    private SignatureConfig() {}

    public static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled() {
        return prefs().getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(boolean enabled) {
        prefs().edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    private static synchronized void ensureMigrated() {
        SharedPreferences p = prefs();
        if (p.getInt(KEY_MIGRATION, 0) >= MIGRATION_VERSION) {
            return;
        }
        SharedPreferences.Editor editor = p.edit();
        String text = p.getString(KEY_TEXT, null);
        String emojisRaw = p.getString(KEY_EMOJIS, null);
        if (text != null && text.startsWith(BROKEN_PREFIX)) {
            int removed = 0;
            String cleaned = text;
            while (cleaned.startsWith(BROKEN_PREFIX)) {
                cleaned = cleaned.substring(BROKEN_PREFIX.length());
                removed += BROKEN_PREFIX.length();
            }
            if (cleaned.isEmpty()) {
                editor.remove(KEY_TEXT).remove(KEY_EMOJIS);
            } else {
                editor.putString(KEY_TEXT, cleaned);
                if (emojisRaw != null) {
                    try {
                        JSONArray oldArray = new JSONArray(emojisRaw);
                        JSONArray newArray = new JSONArray();
                        for (int i = 0; i < oldArray.length(); i++) {
                            JSONObject obj = oldArray.optJSONObject(i);
                            if (obj == null) {
                                continue;
                            }
                            long doc = obj.optLong("document_id", 0);
                            int offset = obj.optInt("offset", -1) - removed;
                            int length = obj.optInt("length", 0);
                            if (doc != 0 && offset >= 0 && length > 0 && offset + length <= cleaned.length()) {
                                JSONObject o = new JSONObject();
                                o.put("offset", offset);
                                o.put("length", length);
                                o.put("document_id", doc);
                                newArray.put(o);
                            }
                        }
                        if (newArray.length() == 0) {
                            editor.remove(KEY_EMOJIS);
                        } else {
                            editor.putString(KEY_EMOJIS, newArray.toString());
                        }
                    } catch (Exception e) {
                        editor.remove(KEY_EMOJIS);
                    }
                }
            }
        }
        editor.putInt(KEY_MIGRATION, MIGRATION_VERSION);
        editor.apply();
    }

    public static String getDefaultText() {
        return LocaleController.getString(R.string.SignatureDefaultText);
    }

    public static String getText() {
        ensureMigrated();
        String text = prefs().getString(KEY_TEXT, null);
        if (text == null) {
            return getDefaultText();
        }
        return text;
    }

    public static int getPosition() {
        return prefs().getInt(KEY_POSITION, POSITION_TOP);
    }

    public static void setPosition(int position) {
        prefs().edit().putInt(KEY_POSITION, position == POSITION_BOTTOM ? POSITION_BOTTOM : POSITION_TOP).apply();
    }

    public static boolean isQuote() {
        return prefs().getBoolean(KEY_QUOTE, true);
    }

    public static void setQuote(boolean quote) {
        prefs().edit().putBoolean(KEY_QUOTE, quote).apply();
    }

    public static final class EmojiInfo {
        public int offset;
        public int length;
        public long documentId;

        public EmojiInfo(int offset, int length, long documentId) {
            this.offset = offset;
            this.length = length;
            this.documentId = documentId;
        }
    }

    public static ArrayList<EmojiInfo> getEmojis() {
        ensureMigrated();
        ArrayList<EmojiInfo> result = new ArrayList<>();
        String raw = prefs().getString(KEY_EMOJIS, null);
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) {
                    continue;
                }
                long documentId = obj.optLong("document_id", 0);
                int offset = obj.optInt("offset", -1);
                int length = obj.optInt("length", 0);
                if (documentId != 0 && offset >= 0 && length > 0) {
                    result.add(new EmojiInfo(offset, length, documentId));
                }
            }
        } catch (Exception ignore) {
        }
        return result;
    }

    private static String emojisToJson(List<EmojiInfo> emojis) {
        if (emojis == null || emojis.isEmpty()) {
            return null;
        }
        try {
            JSONArray array = new JSONArray();
            for (EmojiInfo info : emojis) {
                if (info == null || info.documentId == 0 || info.offset < 0 || info.length <= 0) {
                    continue;
                }
                JSONObject obj = new JSONObject();
                obj.put("offset", info.offset);
                obj.put("length", info.length);
                obj.put("document_id", info.documentId);
                array.put(obj);
            }
            return array.length() == 0 ? null : array.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static void setTextAndEmojis(String text, List<EmojiInfo> emojis) {
        ensureMigrated();
        SharedPreferences.Editor editor = prefs().edit();
        if (text == null) {
            editor.remove(KEY_TEXT);
        } else {
            editor.putString(KEY_TEXT, text);
        }
        String json = emojisToJson(emojis);
        if (json == null) {
            editor.remove(KEY_EMOJIS);
        } else {
            editor.putString(KEY_EMOJIS, json);
        }
        editor.apply();
    }

    public static void reset() {
        prefs().edit()
                .remove(KEY_TEXT)
                .remove(KEY_POSITION)
                .remove(KEY_QUOTE)
                .remove(KEY_EMOJIS)
                .apply();
    }

    public static final class Composed {
        public final String text;
        public final ArrayList<TLRPC.MessageEntity> entities;
        public final int signatureStart;
        public final int signatureLength;

        Composed(String text, ArrayList<TLRPC.MessageEntity> entities, int signatureStart, int signatureLength) {
            this.text = text;
            this.entities = entities;
            this.signatureStart = signatureStart;
            this.signatureLength = signatureLength;
        }
    }

    public static Composed compose(String original, ArrayList<TLRPC.MessageEntity> origEntities, boolean ignoreEnabled) {
        if (!ignoreEnabled && !isEnabled()) {
            return null;
        }
        String signature = getText();
        if (signature == null || signature.trim().isEmpty()) {
            return null;
        }
        String orig = original == null ? "" : original;
        int position = getPosition();
        String text;
        int sigStart;
        int shift;
        if (orig.isEmpty()) {
            text = signature;
            sigStart = 0;
            shift = 0;
        } else if (position == POSITION_TOP) {
            text = signature + "\n\n" + orig;
            sigStart = 0;
            shift = signature.length() + 2;
        } else {
            text = orig + "\n\n" + signature;
            sigStart = orig.length() + 2;
            shift = 0;
        }

        ArrayList<TLRPC.MessageEntity> result = new ArrayList<>();
        if (origEntities != null) {
            for (TLRPC.MessageEntity entity : origEntities) {
                if (entity == null) {
                    continue;
                }
                TLRPC.MessageEntity copy = TLObject.deepCopy(entity, TLRPC.MessageEntity::TLdeserialize);
                if (copy == null) {
                    continue;
                }
                copy.offset += shift;
                result.add(copy);
            }
        }

        int sigEnd = sigStart + signature.length();
        ArrayList<EmojiInfo> emojis = getEmojis();
        for (EmojiInfo info : emojis) {
            if (info.documentId == 0 || info.offset < 0 || info.length <= 0 || info.offset >= signature.length()) {
                continue;
            }
            int length = Math.min(info.length, signature.length() - info.offset);
            if (length <= 0) {
                continue;
            }
            TLRPC.TL_messageEntityCustomEmoji entity = new TLRPC.TL_messageEntityCustomEmoji();
            entity.offset = sigStart + info.offset;
            entity.length = length;
            entity.document_id = info.documentId;
            result.add(entity);
        }

        if (isQuote()) {
            TLRPC.TL_messageEntityBlockquote quote = new TLRPC.TL_messageEntityBlockquote();
            quote.offset = sigStart;
            quote.length = sigEnd - sigStart;
            result.add(quote);
        }

        Collections.sort(result, (a, b) -> {
            int cmp = Integer.compare(a.offset, b.offset);
            return cmp != 0 ? cmp : Integer.compare(b.length, a.length);
        });
        return new Composed(text, result, sigStart, sigEnd - sigStart);
    }

    private static boolean isNonTextDocument(TLRPC.Document document) {
        if (document == null) {
            return false;
        }
        return MessageObject.isStickerDocument(document)
                || MessageObject.isAnimatedStickerDocument(document, true)
                || MessageObject.isVideoStickerDocument(document)
                || MessageObject.isVoiceDocument(document)
                || MessageObject.isRoundVideoDocument(document);
    }

    private static boolean isOtherSendType(SendMessagesHelper.SendMessageParams params) {
        return params.location != null
                || params.user != null
                || params.poll != null
                || params.game != null
                || params.invoice != null
                || params.todo != null
                || params.mediaWebPage != null
                || params.sendingStory != null
                || params.richMessage != null;
    }

    private static boolean isDiceMessage(int currentAccount, SendMessagesHelper.SendMessageParams params, String message) {
        if (params.webPage != null || (params.entities != null && !params.entities.isEmpty())) {
            return false;
        }
        HashSet<String> dice = MessagesController.getInstance(currentAccount).diceEmojies;
        return dice != null && dice.contains(message.replace("\ufe0f", ""));
    }

    public static void applyToSendMessage(int currentAccount, SendMessagesHelper.SendMessageParams params) {
        if (params == null || params.retryMessageObject != null || params.fromForward || params.richMessage != null) {
            return;
        }
        if (params.params != null && (params.params.containsKey("fwd_id") || params.params.containsKey("fwd_peer"))) {
            return;
        }
        if (!isEnabled()) {
            return;
        }
        if (isOtherSendType(params)) {
            return;
        }

        if (params.photo != null || params.document != null) {
            String caption = params.caption == null ? "" : params.caption;
            if (params.document != null && caption.isEmpty() && isNonTextDocument(params.document)) {
                return;
            }
            Composed composed = compose(caption, params.entities, false);
            if (composed == null) {
                return;
            }
            params.caption = composed.text;
            params.entities = composed.entities;
            return;
        }

        String message = params.message;
        if (message == null || message.isEmpty() || message.startsWith("/")) {
            return;
        }
        if (isDiceMessage(currentAccount, params, message)) {
            return;
        }
        Composed composed = compose(message, params.entities, false);
        if (composed == null) {
            return;
        }
        params.message = composed.text;
        params.entities = composed.entities;
    }
}
