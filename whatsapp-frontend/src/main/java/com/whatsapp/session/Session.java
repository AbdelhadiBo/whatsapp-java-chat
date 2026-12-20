package com.whatsapp.session;

import com.whatsapp.client.ChatClient;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Simple application session holder (single-user desktop client).
 */
public final class Session {
    private static final Session INSTANCE = new Session();

    private final ChatClient client = new ChatClient();
    private Map<String, Object> currentUser = new LinkedHashMap<>();

    private Session() {}

    public static Session get() { return INSTANCE; }

    public ChatClient client() { return client; }

    public boolean isLoggedIn() {
        return client.isConnected() && currentUser != null && currentUser.get("idUser") != null;
    }

    public Map<String, Object> getCurrentUser() { return currentUser; }

    public void setCurrentUser(Map<String, Object> currentUser) {
        this.currentUser = currentUser == null ? new LinkedHashMap<>() : new LinkedHashMap<>(currentUser);
    }

    public int getUserId() {
        Object v = currentUser == null ? null : currentUser.get("idUser");
        if (v instanceof Number) return ((Number) v).intValue();
        try { return v == null ? -1 : Integer.parseInt(String.valueOf(v)); } catch (Exception e) { return -1; }
    }

    public String getPseudo() {
        Object v = currentUser == null ? null : currentUser.get("pseudo");
        return v == null ? "" : String.valueOf(v);
    }

    public String getNumeroTel() {
        Object v = currentUser == null ? null : currentUser.get("numeroTel");
        return v == null ? "" : String.valueOf(v);
    }

    public void clear() {
        currentUser = new LinkedHashMap<>();
    }
}
