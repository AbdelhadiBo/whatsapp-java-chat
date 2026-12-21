package com.whatsapp.server;

import com.whatsapp.model.Notification;
import com.whatsapp.model.Utilisateur;
import com.whatsapp.util.JsonUtil;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final ChatServer server;
    private volatile boolean running = true;
    private BufferedReader in;
    private BufferedWriter out;
    private Integer userId;
    private String pseudo;

    public ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        String remote = String.valueOf(socket.getRemoteSocketAddress());
        System.out.println("[SERVER] Client connected: " + remote);
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            sendRaw(ChatServer.event("hello", mapOf("message", "Connected to WhatsApp backend", "protocol", "json-line")));
            String line;
            while (running && (line = in.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                handleLine(line);
            }
        } catch (IOException e) {
            if (running) System.out.println("[SERVER] Client disconnected: " + remote + " (" + e.getMessage() + ")");
        } finally {
            cleanup();
        }
    }

    private void handleLine(String line) {
        String action = "unknown";
        try {
            Map<String, Object> req = JsonUtil.parseObject(line);
            action = str(req.get("action"));
            if (action == null) { sendRaw(ChatServer.error("unknown", "Missing 'action'")); return; }
            switch (action) {
                case "ping": sendRaw(ChatServer.ok("ping", mapOf("pong", true))); break;
                case "register": handleRegister(req); break;
                case "login": handleLogin(req); break;
                case "logout": handleLogout(); break;
                case "get_profile": requireAuth(action); sendRaw(ChatServer.ok(action, sanitizeUser(server.auth().getById(userId)))); break;
                case "update_profile": handleUpdateProfile(req); break;
                case "list_users": handleListUsers(); break;
                case "search_users": handleSearchUsers(req); break;
                case "add_contact": handleAddContact(req); break;
                case "list_contacts": requireAuth(action); sendRaw(ChatServer.ok(action, server.conversations().listContacts(userId))); break;
                case "block_contact": handleBlockContact(req, true); break;
                case "unblock_contact": handleBlockContact(req, false); break;
                case "list_conversations": requireAuth(action); sendRaw(ChatServer.ok(action, server.conversations().listConversations(userId))); break;
                case "get_conversation": handleGetConversation(req); break;
                case "open_private": handleOpenPrivate(req); break;
                case "create_group": handleCreateGroup(req); break;
                case "add_group_member": handleAddGroupMember(req); break;
                case "remove_group_member": handleRemoveGroupMember(req); break;
                case "list_group_members": handleListGroupMembers(req); break;
                case "send_message": handleSendMessage(req); break;
                case "send_attachment": handleSendAttachment(req); break;
                case "get_messages": handleGetMessages(req); break;
                case "edit_message": handleEditMessage(req); break;
                case "delete_message": handleDeleteMessage(req); break;
                case "react_message": handleReact(req); break;
                case "unreact_message": handleUnreact(req); break;
                case "list_notifications": handleListNotifications(req); break;
                case "mark_notification_read": handleMarkNotificationRead(req); break;
                case "mark_all_notifications_read": handleMarkAllNotificationsRead(); break;
                case "call_start": handleCallStart(req); break;
                case "call_accept": handleCallAccept(req); break;
                case "call_reject": handleCallReject(req); break;
                case "call_end": handleCallEnd(req); break;
                default: sendRaw(ChatServer.error(action, "Action inconnue: " + action));
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            sendRaw(ChatServer.error(action, e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            sendRaw(ChatServer.error(action, "Erreur serveur: " + e.getMessage()));
        }
    }

    private void handleRegister(Map<String, Object> req) throws Exception {
        Utilisateur u = server.auth().register(str(req.get("numeroTel")), str(req.get("pseudo")), str(req.get("password")));
        sendRaw(ChatServer.ok("register", sanitizeUser(u)));
    }

    private void handleLogin(Map<String, Object> req) throws Exception {
        Utilisateur u = server.auth().login(str(req.get("numeroTel")), str(req.get("password")));
        this.userId = u.getIdUser();
        this.pseudo = u.getPseudo();
        server.registerClient(u.getIdUser(), this);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", sanitizeUser(u));
        data.put("session", mapOf("userId", u.getIdUser()));
        sendRaw(ChatServer.ok("login", data));
    }

    private void handleLogout() throws Exception {
        requireAuth("logout");
        int uid = userId;
        cleanupSession();
        sendRaw(ChatServer.ok("logout", mapOf("userId", uid)));
    }

    private void handleUpdateProfile(Map<String, Object> req) throws Exception {
        requireAuth("update_profile");
        Utilisateur u = server.auth().updateProfile(userId, str(req.get("pseudo")), str(req.get("statut")), str(req.get("photoProfil")));
        sendRaw(ChatServer.ok("update_profile", sanitizeUser(u)));
        server.broadcastPresence(userId, true);
    }

    private void handleListUsers() throws Exception {
        requireAuth("list_users");
        List<Utilisateur> users = server.users().listAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Utilisateur u : users) out.add(sanitizeUser(u));
        sendRaw(ChatServer.ok("list_users", out));
    }

    private void handleSearchUsers(Map<String, Object> req) throws Exception {
        requireAuth("search_users");
        String q = str(req.get("query"));
        if (q == null) q = "";
        List<Utilisateur> users = server.users().searchByPseudoOrPhone(q, 50);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Utilisateur u : users) out.add(sanitizeUser(u));
        sendRaw(ChatServer.ok("search_users", out));
    }

    private void handleAddContact(Map<String, Object> req) throws Exception {
        requireAuth("add_contact");
        Map<String, Object> c = server.conversations().addContact(userId, str(req.get("numeroTel")), str(req.get("nomAffiche")));
        sendRaw(ChatServer.ok("add_contact", c));
    }

    private void handleBlockContact(Map<String, Object> req, boolean blocked) throws Exception {
        String action = blocked ? "block_contact" : "unblock_contact";
        requireAuth(action);
        server.conversations().blockContact(userId, str(req.get("numeroTel")), blocked);
        sendRaw(ChatServer.ok(action, mapOf("numeroTel", str(req.get("numeroTel")), "blocked", blocked)));
    }

    private void handleGetConversation(Map<String, Object> req) throws Exception {
        requireAuth("get_conversation");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        sendRaw(ChatServer.ok("get_conversation", server.conversations().getConversation(idConv, userId)));
    }

    private void handleOpenPrivate(Map<String, Object> req) throws Exception {
        requireAuth("open_private");
        int idConv = server.conversations().openPrivateConversation(userId, str(req.get("numeroTel")));
        Map<String, Object> info = server.conversations().getConversation(idConv, userId);
        sendRaw(ChatServer.ok("open_private", info));
    }

    private void handleCreateGroup(Map<String, Object> req) throws Exception {
        requireAuth("create_group");
        List<Integer> members = toIntList(req.get("members"));
        List<Integer> memberPhonesResolved = resolveUserIdsFromPhones(req.get("memberPhones"));
        for (Integer id : memberPhonesResolved) {
            if (id != null && !members.contains(id)) members.add(id);
        }
        int singleId = intFrom(req, -1, "idUser", "memberId", "idUserContact");
        if (singleId > 0 && !members.contains(singleId)) members.add(singleId);
        String singlePhone = str(req.get("numeroTel"));
        if (singlePhone == null) singlePhone = str(req.get("phone"));
        if (singlePhone != null && !singlePhone.isBlank()) {
            Utilisateur target = server.users().findByPhone(singlePhone.trim());
            if (target == null) throw new IllegalArgumentException("Utilisateur introuvable pour le numero: " + singlePhone.trim());
            if (!members.contains(target.getIdUser())) members.add(target.getIdUser());
        }

        Map<String, Object> g = server.conversations().createGroup(userId, str(req.get("nom")), str(req.get("description")), members);
        sendRaw(ChatServer.ok("create_group", g));
        int idConv = toInt(g.get("idConversation"), toInt(g.get("idConv"), -1));
        Map<String, Object> eventData = new LinkedHashMap<>(g);
        eventData.put("eventBy", userId);
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("group_created", eventData));
    }

    private List<Integer> resolveUserIdsFromPhones(Object o) throws Exception {
        List<Integer> ids = new ArrayList<>();
        if (!(o instanceof List)) return ids;
        for (Object item : (List<?>) o) {
            String phone = str(item);
            if (phone == null || phone.isBlank()) continue;
            Utilisateur target = server.users().findByPhone(phone.trim());
            if (target == null) throw new IllegalArgumentException("Utilisateur introuvable pour le numero: " + phone.trim());
            if (!ids.contains(target.getIdUser())) ids.add(target.getIdUser());
        }
        return ids;
    }

    private void handleAddGroupMember(Map<String, Object> req) throws Exception {
        requireAuth("add_group_member");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        int memberId = intFrom(req, -1, "idUser", "memberId", "idUserContact");
        if (memberId <= 0) {
            String phone = str(req.get("numeroTel"));
            if (phone == null) phone = str(req.get("phone"));
            if (phone != null && !phone.isBlank()) {
                Utilisateur target = server.users().findByPhone(phone.trim());
                if (target == null) throw new IllegalArgumentException("Utilisateur introuvable pour le numero: " + phone.trim());
                memberId = target.getIdUser();
            }
        }
        if (memberId <= 0) throw new IllegalArgumentException("Selectionnez un contact ou fournissez un numero/id utilisateur valide");
        server.conversations().addGroupMember(userId, idConv, memberId);
        sendRaw(ChatServer.ok("add_group_member", mapOf("idConversation", idConv, "idConv", idConv, "idUser", memberId)));
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("group_member_added", mapOf("idConversation", idConv, "idConv", idConv, "idUser", memberId, "by", userId)));
    }

    private void handleRemoveGroupMember(Map<String, Object> req) throws Exception {
        requireAuth("remove_group_member");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        int memberId = intFrom(req, -1, "idUser", "memberId");
        server.conversations().removeGroupMember(userId, idConv, memberId);
        sendRaw(ChatServer.ok("remove_group_member", mapOf("idConversation", idConv, "idConv", idConv, "idUser", memberId)));
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("group_member_removed", mapOf("idConversation", idConv, "idConv", idConv, "idUser", memberId, "by", userId)));
    }

    private void handleListGroupMembers(Map<String, Object> req) throws Exception {
        requireAuth("list_group_members");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        sendRaw(ChatServer.ok("list_group_members", server.conversations().listGroupMembers(userId, idConv)));
    }

    private void handleSendMessage(Map<String, Object> req) throws Exception {
        requireAuth("send_message");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        Integer replyTo = nullableInt(req, "idMsgReponse", "messageParentIdMessage");
        Map<String, Object> msg = server.messages().sendText(userId, idConv, str(req.get("contenu")), replyTo);
        sendRaw(ChatServer.ok("send_message", msg));
        int conv = toInt(msg.get("idConversation"), toInt(msg.get("idConv"), idConv));
        server.broadcastToUsers(server.messages().participantsForConversation(conv), eventPayload("new_message", msg));
    }

    private void handleSendAttachment(Map<String, Object> req) throws Exception {
        requireAuth("send_attachment");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        Integer replyTo = nullableInt(req, "idMsgReponse", "messageParentIdMessage");
        Map<String, Object> msg = server.messages().sendAttachment(userId, idConv, str(req.get("typeMsg")), str(req.get("nomFichier")), str(req.get("dataBase64")), str(req.get("contenu")), replyTo);
        sendRaw(ChatServer.ok("send_attachment", msg));
        int conv = toInt(msg.get("idConversation"), toInt(msg.get("idConv"), idConv));
        server.broadcastToUsers(server.messages().participantsForConversation(conv), eventPayload("new_message", msg));
    }

    private void handleGetMessages(Map<String, Object> req) throws Exception {
        requireAuth("get_messages");
        int idConv = intFrom(req, -1, "idConversation", "idConv");
        int limit = toInt(req.get("limit"), 50);
        int offset = toInt(req.get("offset"), 0);
        sendRaw(ChatServer.ok("get_messages", server.messages().history(userId, idConv, limit, offset)));
    }

    private void handleEditMessage(Map<String, Object> req) throws Exception {
        requireAuth("edit_message");
        int idMsg = intFrom(req, -1, "idMessage", "idMsg");
        Map<String, Object> msg = server.messages().editMessage(userId, idMsg, str(req.get("contenu")));
        sendRaw(ChatServer.ok("edit_message", msg));
        int idConv = toInt(msg.get("idConversation"), toInt(msg.get("idConv"), -1));
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("message_edited", msg));
    }

    private void handleDeleteMessage(Map<String, Object> req) throws Exception {
        requireAuth("delete_message");
        int idMsg = intFrom(req, -1, "idMessage", "idMsg");
        Map<String, Object> msg = server.messages().deleteMessage(userId, idMsg);
        sendRaw(ChatServer.ok("delete_message", msg));
        int idConv = toInt(msg.get("idConversation"), toInt(msg.get("idConv"), -1));
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("message_deleted", msg));
    }

    private void handleReact(Map<String, Object> req) throws Exception {
        requireAuth("react_message");
        int idMsg = intFrom(req, -1, "idMessage", "idMsg");
        String emoji = str(req.get("emoji"));
        Map<String, Object> payload = server.messages().react(userId, idMsg, emoji);
        sendRaw(ChatServer.ok("react_message", payload));
        int idConv = toInt(payload.get("idConversation"), toInt(payload.get("idConv"), -1));
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("message_reaction", payload));
    }

    private void handleUnreact(Map<String, Object> req) throws Exception {
        requireAuth("unreact_message");
        int idMsg = intFrom(req, -1, "idMessage", "idMsg");
        Map<String, Object> payload = server.messages().unreact(userId, idMsg);
        sendRaw(ChatServer.ok("unreact_message", payload));
        int idConv = toInt(payload.get("idConversation"), toInt(payload.get("idConv"), -1));
        server.broadcastToUsers(server.messages().participantsForConversation(idConv), eventPayload("message_reaction", payload));
    }

    private void handleListNotifications(Map<String, Object> req) throws Exception {
        requireAuth("list_notifications");
        boolean unreadOnly = Boolean.parseBoolean(String.valueOf(req.getOrDefault("unreadOnly", "false")));
        int limit = toInt(req.get("limit"), 50);
        List<Notification> list = server.notifications().listForUser(userId, unreadOnly, limit);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Notification n : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("idNotification", n.getIdNotification());
            m.put("idNotif", n.getIdNotification());
            m.put("idUser", n.getIdUser());
            m.put("typeNotif", n.getTitre());
            m.put("titre", n.getTitre());
            m.put("contenu", n.getCorps());
            m.put("corps", n.getCorps());
            m.put("idReference", n.getIdMessage());
            m.put("idMessage", n.getIdMessage());
            m.put("lu", n.isEstLue());
            m.put("estLue", n.isEstLue());
            m.put("dateNotif", n.getDateCreation() == null ? null : n.getDateCreation().toString());
            out.add(m);
        }
        sendRaw(ChatServer.ok("list_notifications", out));
    }

    private void handleMarkNotificationRead(Map<String, Object> req) throws Exception {
        requireAuth("mark_notification_read");
        int idNotif = intFrom(req, -1, "idNotification", "idNotif");
        server.notifications().markRead(idNotif, userId);
        sendRaw(ChatServer.ok("mark_notification_read", mapOf("idNotification", idNotif, "idNotif", idNotif, "lu", true)));
    }

    private void handleMarkAllNotificationsRead() throws Exception {
        requireAuth("mark_all_notifications_read");
        int count = server.notifications().markAllRead(userId);
        sendRaw(ChatServer.ok("mark_all_notifications_read", mapOf("updated", count)));
    }

    // ------------------------------------------------------------------
    // Audio/video calls. Signaling stays on TCP; media goes over UDP.
    // ------------------------------------------------------------------

    private void handleCallStart(Map<String, Object> req) throws Exception {
        requireAuth("call_start");
        int calleeId = resolveCallTarget(req);
        if (calleeId == userId) {
            throw new IllegalArgumentException("Vous ne pouvez pas vous appeler vous-meme");
        }
        if (!server.isOnline(calleeId)) {
            throw new IllegalArgumentException("L'utilisateur appele est hors ligne");
        }
        boolean video = bool(req, "video", "withVideo");
        String host = udpHost(req);
        int audioPort = udpPort(req, "udpPort", "audioUdpPort", "port");
        int videoPort = video ? udpPort(req, "videoUdpPort", "udpVideoPort") : -1;

        CallRegistry.CallInfo call = server.calls().start(userId, calleeId, video, host, audioPort, videoPort);

        Utilisateur caller = server.auth().getById(userId);
        Utilisateur callee = server.auth().getById(calleeId);

        Map<String, Object> ack = new LinkedHashMap<>();
        ack.put("callId", call.getCallId());
        ack.put("callerId", userId);
        ack.put("calleeId", calleeId);
        ack.put("callerPseudo", caller == null ? pseudo : caller.getPseudo());
        ack.put("calleePseudo", callee == null ? null : callee.getPseudo());
        ack.put("state", "ringing");
        ack.put("video", video);
        sendRaw(ChatServer.ok("call_start", ack));

        Map<String, Object> incoming = new LinkedHashMap<>();
        incoming.put("callId", call.getCallId());
        incoming.put("callerId", userId);
        incoming.put("callerPseudo", caller == null ? pseudo : caller.getPseudo());
        incoming.put("video", video);
        incoming.put("udpHost", host);
        incoming.put("udpPort", audioPort);       // audio (backward compat)
        incoming.put("audioUdpPort", audioPort);
        if (video) incoming.put("videoUdpPort", videoPort);
        server.sendToUser(calleeId, eventPayload("call_incoming", incoming));
    }

    private void handleCallAccept(Map<String, Object> req) throws Exception {
        requireAuth("call_accept");
        String callId = requiredCallId(req);
        CallRegistry.CallInfo existing = server.calls().get(callId);
        if (existing == null) throw new IllegalArgumentException("Appel introuvable: " + callId);
        String host = udpHost(req);
        int audioPort = udpPort(req, "udpPort", "audioUdpPort", "port");
        int videoPort = existing.isVideo() ? udpPort(req, "videoUdpPort", "udpVideoPort") : -1;
        CallRegistry.CallInfo call = server.calls().accept(callId, userId, host, audioPort, videoPort);

        Map<String, Object> ack = new LinkedHashMap<>();
        ack.put("callId", callId);
        ack.put("callerId", call.getCallerId());
        ack.put("calleeId", call.getCalleeId());
        ack.put("state", "active");
        ack.put("video", call.isVideo());
        sendRaw(ChatServer.ok("call_accept", ack));

        Map<String, Object> accepted = new LinkedHashMap<>();
        accepted.put("callId", callId);
        accepted.put("calleeId", userId);
        accepted.put("video", call.isVideo());
        accepted.put("udpHost", call.getCalleeHost());
        accepted.put("udpPort", call.getCalleeAudioPort());
        accepted.put("audioUdpPort", call.getCalleeAudioPort());
        if (call.isVideo()) accepted.put("videoUdpPort", call.getCalleeVideoPort());
        server.sendToUser(call.getCallerId(), eventPayload("call_accepted", accepted));
    }

    private void handleCallReject(Map<String, Object> req) throws Exception {
        requireAuth("call_reject");
        String callId = requiredCallId(req);
        CallRegistry.CallInfo call = server.calls().reject(callId, userId);

        sendRaw(ChatServer.ok("call_reject", mapOf("callId", callId, "state", "rejected", "video", call.isVideo())));

        Map<String, Object> rejected = new LinkedHashMap<>();
        rejected.put("callId", callId);
        rejected.put("calleeId", userId);
        rejected.put("video", call.isVideo());
        server.sendToUser(call.getCallerId(), eventPayload("call_rejected", rejected));
    }

    private void handleCallEnd(Map<String, Object> req) throws Exception {
        requireAuth("call_end");
        String callId = requiredCallId(req);
        CallRegistry.CallInfo call = server.calls().end(callId, userId);

        sendRaw(ChatServer.ok("call_end", mapOf("callId", callId, "state", "ended", "video", call.isVideo())));

        Map<String, Object> ended = new LinkedHashMap<>();
        ended.put("callId", callId);
        ended.put("byUserId", userId);
        ended.put("reason", "ended");
        ended.put("video", call.isVideo());
        server.sendToUser(call.otherParty(userId), eventPayload("call_ended", ended));
    }

    private int resolveCallTarget(Map<String, Object> req) throws Exception {
        int id = intFrom(req, -1, "idUser", "calleeId", "targetUserId", "idUserContact");
        if (id > 0) return id;
        String phone = str(req.get("numeroTel"));
        if (phone == null) phone = str(req.get("phone"));
        if (phone != null && !phone.isBlank()) {
            Utilisateur target = server.users().findByPhone(phone.trim());
            if (target == null) {
                throw new IllegalArgumentException("Utilisateur introuvable pour le numero: " + phone.trim());
            }
            return target.getIdUser();
        }
        throw new IllegalArgumentException("Destinataire de l'appel manquant");
    }

    private String requiredCallId(Map<String, Object> req) {
        String callId = str(req.get("callId"));
        if (callId == null || callId.isBlank()) {
            throw new IllegalArgumentException("callId requis");
        }
        return callId;
    }

    /** Prefer the UDP host advertised by the client, fall back to the TCP peer address. */
    private String udpHost(Map<String, Object> req) {
        String host = str(req.get("udpHost"));
        if (host == null || host.isBlank() || "0.0.0.0".equals(host) || "::".equals(host)) {
            host = socket.getInetAddress().getHostAddress();
        }
        return host;
    }

    private int udpPort(Map<String, Object> req, String... keys) {
        int port = intFrom(req, -1, keys);
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port UDP invalide");
        }
        return port;
    }

    private void requireAuth(String action) {
        if (userId == null) throw new IllegalArgumentException("Non authentifie. Faites login d'abord. (" + action + ")");
    }

    public void send(Map<String, Object> payload) { sendRaw(JsonUtil.toJson(payload)); }

    public synchronized void sendRaw(String jsonLine) {
        try {
            if (out == null) return;
            out.write(jsonLine);
            out.write("\n");
            out.flush();
        } catch (IOException e) {
            close();
        }
    }

    private void cleanup() {
        cleanupSession();
        try { socket.close(); } catch (IOException ignored) {}
    }

    private void cleanupSession() {
        if (userId != null) {
            server.unregisterClient(userId, this);
            System.out.println("[SERVER] User offline: " + pseudo + " (" + userId + ")");
            userId = null;
        }
    }

    public void close() {
        running = false;
        try { socket.close(); } catch (IOException ignored) {}
    }

    private static Map<String, Object> eventPayload(String event, Object data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "event");
        m.put("event", event);
        m.put("data", data);
        return m;
    }

    private static Map<String, Object> sanitizeUser(Utilisateur u) {
        if (u == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idUser", u.getIdUser());
        m.put("numeroTel", u.getNumeroTel());
        m.put("pseudo", u.getPseudo());
        m.put("photoProfil", u.getPhotoProfil());
        m.put("statut", u.getStatut());
        m.put("estEnLigne", u.isEstEnLigne());
        m.put("dateCreation", u.getDateCreationUtilisateur() == null ? null : u.getDateCreationUtilisateur().toString());
        m.put("derniereConnexion", u.getDerniereConnexion() == null ? null : u.getDerniereConnexion().toString());
        return m;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static boolean bool(Map<String, Object> req, String... keys) {
        for (String k : keys) {
            if (!req.containsKey(k) || req.get(k) == null) continue;
            Object v = req.get(k);
            if (v instanceof Boolean) return (Boolean) v;
            return Boolean.parseBoolean(String.valueOf(v));
        }
        return false;
    }
    private static int toInt(Object o, int def) {
        if (o instanceof Number) return ((Number) o).intValue();
        try { return o == null ? def : Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    private static int intFrom(Map<String, Object> req, int def, String... keys) {
        for (String k : keys) {
            if (req.containsKey(k) && req.get(k) != null) return toInt(req.get(k), def);
        }
        return def;
    }
    private static Integer nullableInt(Map<String, Object> req, String... keys) {
        for (String k : keys) {
            if (req.containsKey(k) && req.get(k) != null) {
                int v = toInt(req.get(k), -1);
                if (v >= 0) return v;
            }
        }
        return null;
    }
    @SuppressWarnings("unchecked")
    private static List<Integer> toIntList(Object o) {
        List<Integer> out = new ArrayList<>();
        if (o instanceof List) {
            for (Object item : (List<?>) o) {
                if (item instanceof Number) out.add(((Number) item).intValue());
                else try { out.add(Integer.parseInt(String.valueOf(item))); } catch (Exception ignored) {}
            }
        }
        return out;
    }
    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}