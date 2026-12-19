package com.exteragram.messenger.vlalgram;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;

import java.util.ArrayList;

/**
 * Режим призрака:
 *  - не слать online + авто-оффлайн (<1 c) + privacy «был в сети: никто»
 *    (прежние правила сохраняются и возвращаются при выключении);
 *  - не слать typing/upload;
 *  - не слать просмотр историй;
 *  - не слать прочитано (локально прочитано);
 *  - «читать при взаимодействии» — только при включённом «не слать прочитано».
 */
public final class GhostController {

    private static volatile long forceReadDialog;

    private GhostController() { }

    public static void applyOnStart() {
        int account = UserConfig.selectedAccount;
        if (!UserConfig.getInstance(account).isClientActivated()) return;
        if (GhostConfig.isHideOnline()) {
            if (!GhostConfig.isPrivacyApplied()) applyPrivacyNobody(account);
            sendOffline(account);
        }
    }

    public static void onHideOnlineChanged(boolean enabled) {
        int account = UserConfig.selectedAccount;
        if (!UserConfig.getInstance(account).isClientActivated()) return;
        if (enabled) {
            applyPrivacyNobody(account);
            sendOffline(account);
        } else {
            restorePrivacy(account);
        }
    }

    private static void applyPrivacyNobody(int account) {
        if (GhostConfig.isPrivacyApplied()) return;
        try {
            ArrayList<TLRPC.PrivacyRule> old = ContactsController.getInstance(account).getPrivacyRules(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN);
            GhostConfig.setPrivacySnapshot(serializeRules(old));
            TL_account.setPrivacy req = new TL_account.setPrivacy();
            req.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
            req.rules.add(new TLRPC.TL_inputPrivacyValueDisallowAll());
            ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                if (error == null) {
                    GhostConfig.setPrivacyApplied(true);
                } else {
                    FileLog.e("vlalGram ghost: setPrivacy failed: " + error.text);
                }
            });
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private static void restorePrivacy(int account) {
        if (!GhostConfig.isPrivacyApplied()) return;
        try {
            ArrayList<TLRPC.InputPrivacyRule> rules = deserializeRules(account, GhostConfig.getPrivacySnapshot());
            TL_account.setPrivacy req = new TL_account.setPrivacy();
            req.key = new TLRPC.TL_inputPrivacyKeyStatusTimestamp();
            req.rules.addAll(rules);
            ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                if (error == null) {
                    GhostConfig.setPrivacyApplied(false);
                    GhostConfig.setPrivacySnapshot("");
                } else {
                    FileLog.e("vlalGram ghost: restore privacy failed: " + error.text);
                }
            });
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private static String serializeRules(ArrayList<TLRPC.PrivacyRule> rules) {
        try {
            JSONArray arr = new JSONArray();
            if (rules != null) {
                for (TLRPC.PrivacyRule r : rules) {
                    JSONObject o = new JSONObject();
                    if (r instanceof TLRPC.TL_privacyValueAllowAll) o.put("t", "allow_all");
                    else if (r instanceof TLRPC.TL_privacyValueDisallowAll) o.put("t", "disallow_all");
                    else if (r instanceof TLRPC.TL_privacyValueAllowContacts) o.put("t", "allow_contacts");
                    else if (r instanceof TLRPC.TL_privacyValueDisallowContacts) o.put("t", "disallow_contacts");
                    else if (r instanceof TLRPC.TL_privacyValueAllowUsers) o.put("t", "allow_users").put("ids", new JSONArray(((TLRPC.TL_privacyValueAllowUsers) r).users));
                    else if (r instanceof TLRPC.TL_privacyValueDisallowUsers) o.put("t", "disallow_users").put("ids", new JSONArray(((TLRPC.TL_privacyValueDisallowUsers) r).users));
                    else if (r instanceof TLRPC.TL_privacyValueAllowChatParticipants) o.put("t", "allow_chats").put("ids", new JSONArray(((TLRPC.TL_privacyValueAllowChatParticipants) r).chats));
                    else if (r instanceof TLRPC.TL_privacyValueDisallowChatParticipants) o.put("t", "disallow_chats").put("ids", new JSONArray(((TLRPC.TL_privacyValueDisallowChatParticipants) r).chats));
                    if (o.has("t")) arr.put(o);
                }
            }
            return arr.toString();
        } catch (Throwable t) {
            FileLog.e(t);
            return "";
        }
    }

    private static ArrayList<TLRPC.InputPrivacyRule> deserializeRules(int account, String json) {
        ArrayList<TLRPC.InputPrivacyRule> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json == null ? "" : json);
            MessagesController mc = MessagesController.getInstance(account);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String t = o.optString("t");
                if ("allow_all".equals(t)) out.add(new TLRPC.TL_inputPrivacyValueAllowAll());
                else if ("disallow_all".equals(t)) out.add(new TLRPC.TL_inputPrivacyValueDisallowAll());
                else if ("allow_contacts".equals(t)) out.add(new TLRPC.TL_inputPrivacyValueAllowContacts());
                else if ("disallow_contacts".equals(t)) out.add(new TLRPC.TL_inputPrivacyValueDisallowContacts());
                else if ("allow_users".equals(t) || "disallow_users".equals(t)) {
                    JSONArray ids = o.optJSONArray("ids");
                    ArrayList<TLRPC.InputUser> users = new ArrayList<>();
                    if (ids != null) {
                        for (int j = 0; j < ids.length(); j++) {
                            TLRPC.User u = mc.getUser(ids.optLong(j));
                            if (u != null) {
                                TLRPC.InputUser iu = mc.getInputUser(u);
                                if (iu != null) users.add(iu);
                            }
                        }
                    }
                    if ("allow_users".equals(t)) {
                        TLRPC.TL_inputPrivacyValueAllowUsers r = new TLRPC.TL_inputPrivacyValueAllowUsers();
                        r.users = users;
                        out.add(r);
                    } else {
                        TLRPC.TL_inputPrivacyValueDisallowUsers r = new TLRPC.TL_inputPrivacyValueDisallowUsers();
                        r.users = users;
                        out.add(r);
                    }
                } else if ("allow_chats".equals(t) || "disallow_chats".equals(t)) {
                    JSONArray ids = o.optJSONArray("ids");
                    ArrayList<Long> chats = new ArrayList<>();
                    if (ids != null) {
                        for (int j = 0; j < ids.length(); j++) chats.add(ids.optLong(j));
                    }
                    if ("allow_chats".equals(t)) {
                        TLRPC.TL_inputPrivacyValueAllowChatParticipants r = new TLRPC.TL_inputPrivacyValueAllowChatParticipants();
                        r.chats = chats;
                        out.add(r);
                    } else {
                        TLRPC.TL_inputPrivacyValueDisallowChatParticipants r = new TLRPC.TL_inputPrivacyValueDisallowChatParticipants();
                        r.chats = chats;
                        out.add(r);
                    }
                }
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
        if (out.isEmpty()) out.add(new TLRPC.TL_inputPrivacyValueAllowContacts());
        return out;
    }

    /** Принудительно отправляет offline прямо сейчас (авто-оффлайн <1 с). */
    public static void sendOffline(int account) {
        try {
            TL_account.updateStatus req = new TL_account.updateStatus();
            req.offline = true;
            ConnectionsManager.getInstance(account).sendRequest(req, null);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    /** Вызывать при действии пользователя в чате: реакция/отправка/ответ/пересылка/голос. */
    public static void onInteraction(int account, long dialogId) {
        if (!GhostConfig.isHideRead() || !GhostConfig.isReadOnInteraction() || dialogId == 0) return;
        try {
            MessagesController mc = MessagesController.getInstance(account);
            TLRPC.Dialog dialog = mc.dialogs_dict.get(dialogId);
            if (dialog == null || dialog.top_message == 0) return;
            int top = dialog.top_message;
            forceReadDialog = dialogId;
            mc.markDialogAsRead(dialogId, top, top, dialog.last_message_date, false, 0, 0, true, 0);
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    /** Разрешён ли сетевой read-запрос для этого чата (interaction flush). */
    public static synchronized boolean consumeForceRead(long dialogId) {
        if (forceReadDialog != 0 && forceReadDialog == dialogId) {
            forceReadDialog = 0;
            return true;
        }
        return false;
    }
}
