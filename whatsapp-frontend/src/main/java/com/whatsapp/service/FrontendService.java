package com.whatsapp.service;

import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Frontend-side API wrapper around the TCP JSON protocol. */
public class FrontendService {

    private void ensureConnected() throws IOException {
        if (!Session.get().client().isConnected()) {
            throw new IOException("Not connected to server");
        }
    }

    private synchronized Map<String, Object> request(Map<String, Object> payload) throws Exception {
        ensureConnected();
        CompletableFuture<Map<String, Object>> f = Session.get().client().sendRequest(payload);
        Map<String, Object> resp = f.get(15, TimeUnit.SECONDS);
        String status = JsonUtil.getString(resp, "status");
        if ("ok".equalsIgnoreCase(status)) return resp;
        String msg = JsonUtil.getString(resp, "message");
        throw new IllegalStateException(msg == null || msg.isBlank() ? "Request failed: " + payload.get("action") : msg);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> dataMap(Map<String, Object> resp) {
        Object d = resp.get("data");
        if (d instanceof Map) return (Map<String, Object>) d;
        return new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> dataList(Map<String, Object> resp) {
        Object d = resp.get("data");
        if (d instanceof List) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object item : (List<?>) d) {
                if (item instanceof Map) out.add((Map<String, Object>) item);
            }
            return out;
        }
        return new ArrayList<>();
    }

    public Map<String, Object> login(String phone, String password) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "login");
        req.put("numeroTel", phone);
        req.put("password", password);
        return dataMap(request(req));
    }

    public void register(String phone, String pseudo, String password) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "register");
        req.put("numeroTel", phone);
        req.put("pseudo", pseudo);
        req.put("password", password);
        request(req);
    }

    public void logout() throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "logout");
        try { request(req); } finally { Session.get().clear(); Session.get().client().disconnect(); }
    }

    public Map<String, Object> getProfile() throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "get_profile");
        return dataMap(request(req));
    }

    public Map<String, Object> updateProfile(String pseudo, String statut, String photoProfil) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "update_profile");
        req.put("pseudo", pseudo);
        req.put("statut", statut);
        req.put("photoProfil", photoProfil);
        return dataMap(request(req));
    }

    public List<Map<String, Object>> listUsers(String query) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", (query == null || query.isBlank()) ? "list_users" : "search_users");
        if (query != null && !query.isBlank()) req.put("query", query);
        return dataList(request(req));
    }

    public List<Map<String, Object>> listContacts() throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "list_contacts");
        return dataList(request(req));
    }

    public Map<String, Object> addContact(String numeroTel, String nomAffiche) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "add_contact");
        req.put("numeroTel", numeroTel);
        req.put("nomAffiche", nomAffiche);
        return dataMap(request(req));
    }

    public void blockContact(String numeroTel, boolean blocked) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", blocked ? "block_contact" : "unblock_contact");
        req.put("numeroTel", numeroTel);
        request(req);
    }

    public List<Map<String, Object>> listConversations() throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "list_conversations");
        return dataList(request(req));
    }

    public Map<String, Object> openPrivate(String numeroTel) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "open_private");
        req.put("numeroTel", numeroTel);
        return dataMap(request(req));
    }

    public Map<String, Object> getConversation(int idConversation) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "get_conversation");
        req.put("idConversation", idConversation);
        return dataMap(request(req));
    }

    public Map<String, Object> createGroup(String nom, String description, List<Integer> members) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "create_group");
        req.put("nom", nom);
        req.put("description", description);
        req.put("members", members);
        return dataMap(request(req));
    }

    public void addGroupMember(int idConversation, int idUser) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "add_group_member");
        req.put("idConversation", idConversation);
        req.put("idUser", idUser);
        request(req);
    }

    public void addGroupMemberByPhone(int idConversation, String numeroTel) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "add_group_member");
        req.put("idConversation", idConversation);
        req.put("numeroTel", numeroTel);
        request(req);
    }

    public void removeGroupMember(int idConversation, int idUser) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "remove_group_member");
        req.put("idConversation", idConversation);
        req.put("idUser", idUser);
        request(req);
    }

    public List<Map<String, Object>> listGroupMembers(int idConversation) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "list_group_members");
        req.put("idConversation", idConversation);
        return dataList(request(req));
    }

    public List<Map<String, Object>> getMessages(int idConversation, int limit, int offset) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "get_messages");
        req.put("idConversation", idConversation);
        req.put("limit", limit);
        req.put("offset", offset);
        return dataList(request(req));
    }

    public Map<String, Object> sendMessage(int idConversation, String contenu) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "send_message");
        req.put("idConversation", idConversation);
        req.put("contenu", contenu);
        return dataMap(request(req));
    }

    // ---------------------------- Audio/video calls ----------------------------

    public Map<String, Object> startCall(int targetUserId, String numeroTel, String udpHost, int udpPort) throws Exception {
        return startCall(targetUserId, numeroTel, udpHost, udpPort, -1, false);
    }

    public Map<String, Object> startCall(int targetUserId, String numeroTel,
                                         String udpHost, int audioUdpPort, int videoUdpPort,
                                         boolean video) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "call_start");
        if (targetUserId > 0) req.put("idUser", targetUserId);
        if (numeroTel != null && !numeroTel.isBlank()) req.put("numeroTel", numeroTel.trim());
        req.put("udpHost", udpHost);
        req.put("udpPort", audioUdpPort);      // audio port (backward compat name)
        req.put("audioUdpPort", audioUdpPort);
        req.put("video", video);
        if (video) req.put("videoUdpPort", videoUdpPort);
        return dataMap(request(req));
    }

    public Map<String, Object> acceptCall(String callId, String udpHost, int udpPort) throws Exception {
        return acceptCall(callId, udpHost, udpPort, -1, false);
    }

    public Map<String, Object> acceptCall(String callId, String udpHost, int audioUdpPort,
                                          int videoUdpPort, boolean video) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "call_accept");
        req.put("callId", callId);
        req.put("udpHost", udpHost);
        req.put("udpPort", audioUdpPort);
        req.put("audioUdpPort", audioUdpPort);
        if (video) req.put("videoUdpPort", videoUdpPort);
        return dataMap(request(req));
    }

    public Map<String, Object> rejectCall(String callId) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "call_reject");
        req.put("callId", callId);
        return dataMap(request(req));
    }

    public Map<String, Object> endCall(String callId) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("action", "call_end");
        req.put("callId", callId);
        return dataMap(request(req));
    }
}