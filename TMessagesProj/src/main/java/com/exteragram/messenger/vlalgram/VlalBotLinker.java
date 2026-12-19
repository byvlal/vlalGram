package com.exteragram.messenger.vlalgram;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Автопривязка: находит бота по username, открывает чат, шлёт /start
 * и через небольшую паузу /link <ключ>.
 */
public final class VlalBotLinker {

    public interface Callback {
        void onResult(boolean ok, String detail);
    }

    private VlalBotLinker() { }

    public static void link(BaseFragment fragment, String botUsername, String key, Callback callback) {
        final int account = UserConfig.selectedAccount;
        final MessagesController mc = MessagesController.getInstance(account);
        final String bot = (botUsername == null || botUsername.isEmpty()) ? "vlalikoffcbot" : botUsername;
        mc.getUserNameResolver().resolve(bot, peerId -> AndroidUtilities.runOnUIThread(() -> {
            if (peerId == null || peerId == 0L) {
                if (callback != null) callback.onResult(false, "username_not_found");
                return;
            }
            try {
                if (fragment != null) {
                    mc.openByUserName(bot, fragment, 1);
                }
                SendMessagesHelper helper = SendMessagesHelper.getInstance(account);
                helper.sendMessage(sendParams("/start", peerId));
                AndroidUtilities.runOnUIThread(() -> helper.sendMessage(sendParams("/link " + key, peerId)), 1200);
                if (callback != null) callback.onResult(true, "sent");
            } catch (Throwable t) {
                if (callback != null) callback.onResult(false, t.getMessage() == null ? "send_failed" : t.getMessage());
            }
        }));
    }

    private static SendMessagesHelper.SendMessageParams sendParams(String text, long peerId) {
        SendMessagesHelper.SendMessageParams p = SendMessagesHelper.SendMessageParams.of(text, peerId);
        p.notify = false;
        return p;
    }
}
