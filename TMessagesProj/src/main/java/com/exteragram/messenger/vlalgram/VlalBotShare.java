package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.text.TextUtils;
import android.widget.Toast;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;

/**
 * «Отправить в @vlalikoffcbot» из долгого тапа по сообщению.
 * Текст/подпись уходят на сервер по WebSocket-команде share.
 */
public final class VlalBotShare {

    private VlalBotShare() { }

    public static boolean hasShareableContent(MessageObject m) {
        if (m == null || m.messageOwner == null) return false;
        if (m.isEphemeral() || m.isExpiredStory()) return false;
        return !TextUtils.isEmpty(describe(m));
    }

    public static String describe(MessageObject m) {
        if (m == null || m.messageOwner == null) return "";
        StringBuilder sb = new StringBuilder();
        if (!TextUtils.isEmpty(m.messageOwner.message)) sb.append(m.messageOwner.message);
        if (!TextUtils.isEmpty(m.caption)) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(m.caption);
        }
        if (sb.length() == 0) {
            if (m.messageOwner.media != null) {
                sb.append("[").append(m.messageOwner.media.getClass().getSimpleName().replace("TL_messageMedia", "")).append("]");
            } else {
                return "";
            }
        }
        String text = sb.toString().trim();
        if (text.length() > 4000) text = text.substring(0, 4000);
        return text;
    }

    private static String senderName(MessageObject m) {
        try {
            long from = m.getFromChatId();
            if (from == 0) return "";
            MessagesController mc = MessagesController.getInstance(UserConfig.selectedAccount);
            if (from > 0) {
                TLRPC.User u = mc.getUser(from);
                return u == null ? "" : UserObject.getUserName(u);
            }
            TLRPC.Chat c = mc.getChat(-from);
            return c == null || c.title == null ? "" : c.title;
        } catch (Throwable ignore) {
            return "";
        }
    }

    public static void share(ChatActivity activity, MessageObject message) {
        if (activity == null || message == null) return;
        final Context ctx = ApplicationLoader.applicationContext;
        final String text = describe(message);
        if (TextUtils.isEmpty(text)) {
            Toast.makeText(ctx, R.string.VlalBotShareEmpty, Toast.LENGTH_SHORT).show();
            return;
        }
        final VlalBotClient client = VlalBotClient.getInstance();
        if (!VlalBotConfig.isConfigured() || !client.isConnected() || !client.isLinked()) {
            Toast.makeText(ctx, R.string.VlalBotShareOffline, Toast.LENGTH_SHORT).show();
            return;
        }
        final String req = client.nextReqId();
        VlalBotClient.Listener listener = new VlalBotClient.Listener() {
            @Override public void onShareResult(String r, boolean ok, String detail) {
                if (!req.equals(r)) return;
                client.removeListener(this);
                Toast.makeText(ctx, ok ? R.string.VlalBotShareSent : R.string.VlalBotShareFailed, Toast.LENGTH_SHORT).show();
            }
        };
        client.addListener(listener);
        boolean sent = client.share(req, activity.getDialogId(), senderName(message), "text", text);
        if (!sent) {
            client.removeListener(listener);
            Toast.makeText(ctx, R.string.VlalBotShareOffline, Toast.LENGTH_SHORT).show();
        }
    }
}
