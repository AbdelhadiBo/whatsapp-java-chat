package com.whatsapp.server;

import com.whatsapp.dao.*;
import com.whatsapp.service.*;
import com.whatsapp.util.JsonUtil;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ChatServer {
    private final int port;
    private final ConcurrentHashMap<Integer, ClientHandler> onlineClients = new ConcurrentHashMap<>();
    private final CallRegistry callRegistry = new CallRegistry();
    private volatile boolean running = false;
    private ServerSocket serverSocket;

    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();
    private final ContactDAO contactDAO = new ContactDAO();
    private final ConversationDAO conversationDAO = new ConversationDAO();
    private final GroupeDAO groupeDAO = new GroupeDAO();
    private final MessageDAO messageDAO = new MessageDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    private final AuthService authService = new AuthService(utilisateurDAO);
    private final ConversationService conversationService = new ConversationService(conversationDAO, groupeDAO, utilisateurDAO, contactDAO);
    private final MessageService messageService = new MessageService(messageDAO, conversationDAO, notificationDAO, utilisateurDAO);

    public ChatServer(int port) { this.port = port; }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        System.out.println("[SERVER] WhatsApp backend started on port " + port);
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);
                ClientHandler handler = new ClientHandler(socket, this);
                Thread t = new Thread(handler, "client-handler-" + socket.getPort());
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                if (running) {
                    System.err.println("[SERVER] Accept error: " + e.getMessage());
                }
            }
        }
    }

    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) {}
        for (ClientHandler h : onlineClients.values()) h.close();
        onlineClients.clear();
    }

    public void registerClient(int userId, ClientHandler handler) {
        onlineClients.put(userId, handler);
        broadcastPresence(userId, true);
    }

    public void unregisterClient(int userId, ClientHandler handler) {
        ClientHandler current = onlineClients.get(userId);
        if (current == handler) {
            // Tell the other side about any call that cannot survive this disconnect.
            for (CallRegistry.EndedCall ended : callRegistry.endAllForUser(userId)) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("callId", ended.getCall().getCallId());
                data.put("byUserId", userId);
                data.put("reason", ended.getReason());
                sendToUser(ended.getOtherUserId(), eventPayload("call_ended", data));
            }
            onlineClients.remove(userId);
            try { authService.logout(userId); } catch (Exception ignored) {}
            broadcastPresence(userId, false);
        }
    }

    public boolean isOnline(int userId) { return onlineClients.containsKey(userId); }

    public void sendToUser(int userId, Map<String, Object> payload) {
        ClientHandler h = onlineClients.get(userId);
        if (h != null) h.send(payload);
    }

    public void broadcastToUsers(Iterable<Integer> userIds, Map<String, Object> payload) {
        for (Integer uid : userIds) {
            if (uid != null) sendToUser(uid, payload);
        }
    }

    public void broadcastPresence(int userId, boolean online) {
        Map<String, Object> event = new java.util.LinkedHashMap<>();
        event.put("type", "event");
        event.put("event", "presence");
        event.put("idUser", userId);
        event.put("estEnLigne", online);
        // broadcast to all online users (simple and sufficient; frontend can filter)
        for (ClientHandler h : onlineClients.values()) {
            h.send(event);
        }
    }

    public AuthService auth() { return authService; }
    public ConversationService conversations() { return conversationService; }
    public MessageService messages() { return messageService; }
    public NotificationDAO notifications() { return notificationDAO; }
    public UtilisateurDAO users() { return utilisateurDAO; }

    public static String ok(String action, Object data) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("type", "response");
        m.put("status", "ok");
        m.put("action", action);
        m.put("data", data);
        return JsonUtil.toJson(m);
    }

    public static String error(String action, String message) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("type", "response");
        m.put("status", "error");
        m.put("action", action);
        m.put("message", message);
        return JsonUtil.toJson(m);
    }

    public static String event(String name, Object data) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("type", "event");
        m.put("event", name);
        m.put("data", data);
        return JsonUtil.toJson(m);
    }

    /** Map form of {@link #event(String, Object)} for routed socket sends. */
    public static Map<String, Object> eventPayload(String name, Object data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "event");
        m.put("event", name);
        m.put("data", data);
        return m;
    }

    public CallRegistry calls() { return callRegistry; }
}
