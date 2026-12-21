package com.exteragram.messenger.vlalgram;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Папки только для архивных чатов. Хранятся в JSON в prefs, одну папку на чат. */
public final class ArchiveFolderStore {
    private static final String PREFS = "vlalgram_archive";
    private ArchiveFolderStore() {}

    public static final class Folder {
        public String id;
        public String name;
        public String parentId;
        public int color;
        public final ArrayList<Long> chatIds = new ArrayList<>();

        public Folder(String id, String name, String parentId, int color) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.parentId = parentId == null ? "" : parentId;
            this.color = color;
        }
    }

    private static SharedPreferences prefs() {
        return SignatureConfig.prefs();
    }

    public static boolean isEnabled() {
        return prefs().getBoolean("archive_folders_enabled", true);
    }
    public static void setEnabled(boolean value) {
        prefs().edit().putBoolean("archive_folders_enabled", value).apply();
    }

    public static ArrayList<Folder> getFolders(int account) {
        ArrayList<Folder> result = new ArrayList<>();
        String raw = prefs().getString("archive_folders_" + account, null);
        if (raw == null || raw.isEmpty()) return result;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                Folder f = new Folder(o.optString("id"), o.optString("name"), o.optString("parent"), o.optInt("color", 0));
                JSONArray chats = o.optJSONArray("chats");
                if (chats != null) {
                    for (int c = 0; c < chats.length(); c++) f.chatIds.add(chats.optLong(c));
                }
                result.add(f);
            }
        } catch (Exception ignore) {
        }
        return result;
    }

    private static void saveFolders(int account, ArrayList<Folder> folders) {
        JSONArray array = new JSONArray();
        for (Folder f : folders) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", f.id);
                o.put("name", f.name);
                o.put("parent", f.parentId);
                o.put("color", f.color);
                JSONArray chats = new JSONArray();
                for (Long id : f.chatIds) chats.put(id);
                o.put("chats", chats);
                array.put(o);
            } catch (Exception ignore) {
            }
        }
        prefs().edit().putString("archive_folders_" + account, array.toString()).apply();
    }

    public static Folder createFolder(int account, String name, String parentId, int color) {
        ArrayList<Folder> folders = getFolders(account);
        Folder f = new Folder(UUID.randomUUID().toString(), name, parentId, color);
        folders.add(f);
        saveFolders(account, folders);
        return f;
    }

    public static Folder findFolder(int account, String folderId) {
        if (folderId == null) return null;
        for (Folder f : getFolders(account)) if (folderId.equals(f.id)) return f;
        return null;
    }

    public static void renameFolder(int account, String folderId, String newName) {
        ArrayList<Folder> folders = getFolders(account);
        for (Folder f : folders) if (folderId.equals(f.id)) f.name = newName == null ? "" : newName;
        saveFolders(account, folders);
    }

    public static void deleteFolder(int account, String folderId) {
        ArrayList<Folder> folders = getFolders(account);
        ArrayList<Folder> result = new ArrayList<>();
        for (Folder f : folders) {
            if (folderId.equals(f.id)) continue;
            if (folderId.equals(f.parentId)) f.parentId = "";
            result.add(f);
        }
        saveFolders(account, result);
    }

    public static void setParent(int account, String folderId, String parentId) {
        ArrayList<Folder> folders = getFolders(account);
        for (Folder f : folders) if (folderId.equals(f.id)) f.parentId = parentId == null ? "" : parentId;
        saveFolders(account, folders);
    }

    public static void setFolderColor(int account, String folderId, int color) {
        ArrayList<Folder> folders = getFolders(account);
        for (Folder f : folders) if (folderId.equals(f.id)) f.color = color;
        saveFolders(account, folders);
    }

    /** Возвращает папку чата или null. */
    public static String getChatFolder(int account, long dialogId) {
        for (Folder f : getFolders(account)) if (f.chatIds.contains(dialogId)) return f.id;
        return null;
    }

    public static void toggleChat(int account, String folderId, long dialogId) {
        ArrayList<Folder> folders = getFolders(account);
        Folder target = null;
        for (Folder f : folders) {
            if (folderId.equals(f.id)) target = f;
            f.chatIds.remove(Long.valueOf(dialogId));
        }
        if (target != null && !target.chatIds.contains(dialogId)) target.chatIds.add(dialogId);
        saveFolders(account, folders);
    }

    /** Заменяет состав папки: выбранные чаты убираются из остальных папок. */
    public static void setFolderChats(int account, String folderId, Set<Long> chatIds) {
        ArrayList<Folder> folders = getFolders(account);
        Folder target = null;
        for (Folder f : folders) {
            if (folderId.equals(f.id)) target = f;
            f.chatIds.removeAll(chatIds);
        }
        if (target != null) {
            target.chatIds.clear();
            target.chatIds.addAll(chatIds);
        }
        saveFolders(account, folders);
    }

    public static Set<Long> getFolderChats(int account, String folderId) {
        Folder f = findFolder(account, folderId);
        Set<Long> result = new HashSet<>();
        if (f != null) result.addAll(f.chatIds);
        return result;
    }

    public static boolean isDescendant(int account, String candidateId, String ancestorId) {
        if (candidateId == null || ancestorId == null) return false;
        Folder f = findFolder(account, candidateId);
        int guard = 0;
        while (f != null && !f.parentId.isEmpty() && guard++ < 32) {
            if (ancestorId.equals(f.parentId)) return true;
            f = findFolder(account, f.parentId);
        }
        return false;
    }
}
