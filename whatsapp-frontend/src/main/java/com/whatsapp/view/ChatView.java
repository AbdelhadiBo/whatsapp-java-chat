package com.whatsapp.view;

import com.whatsapp.call.CallManager;
import com.whatsapp.service.FrontendService;
import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ChatView extends BorderPane {

    private final FrontendService service = new FrontendService();

    private final VBox conversationListBox = new VBox(6);
    private final TextField searchField = new TextField();
    private final Label emptyConversationLabel = new Label("No conversations yet. Add a contact and start chatting.");

    private final Label chatTitle = new Label("Select a conversation");
    private final Label chatSubtitle = new Label("Your messages will appear here");
    private final VBox messagesBox = new VBox(10);
    private final ScrollPane messagesScroll = new ScrollPane(messagesBox);
    private final TextField messageField = new TextField();
    private final Button sendButton = new Button("Send");
    private final Button callButton = new Button("Audio");
    private final Button videoCallButton = new Button("Video");
    private final VBox chatPane = new VBox();

    private List<Map<String, Object>> allConversations = new ArrayList<>();
    private final Map<Integer, Button> conversationButtons = new ConcurrentHashMap<>();
    private final Set<String> displayedMessageKeys = Collections.synchronizedSet(new HashSet<>());
    private final Set<Integer> unreadConversationIds = ConcurrentHashMap.newKeySet();
    private volatile int activeConversationId = -1;
    private volatile String activeConversationTitle = "";
    private volatile int activePeerId = -1;
    private volatile String activePeerPhone = "";
    private volatile String activePeerName = "";

    public ChatView() {
        setPadding(new Insets(16));
        setStyle("-fx-background-color: " + AppTheme.BG + ";");

        setLeft(buildConversationPane());
        setCenter(buildChatPane());

        wireEvents();
    }

    private VBox buildConversationPane() {
        Label title = new Label("Messages");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setStyle(AppTheme.buttonSecondary());
        refreshBtn.setOnAction(e -> refresh());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, title, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        searchField.setPromptText("Search conversations...");
        searchField.setStyle(AppTheme.textField());
        searchField.textProperty().addListener((obs, o, n) -> renderConversationList());

        conversationListBox.setPadding(new Insets(4));
        ScrollPane listScroll = new ScrollPane(conversationListBox);
        listScroll.setFitToWidth(true);
        listScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(listScroll, Priority.ALWAYS);

        emptyConversationLabel.setWrapText(true);
        emptyConversationLabel.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px; -fx-padding: 10;");

        VBox box = new VBox(12, header, searchField, listScroll);
        box.setPadding(new Insets(14));
        box.setPrefWidth(340);
        box.setMinWidth(300);
        box.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");
        VBox.setVgrow(listScroll, Priority.ALWAYS);

        VBox wrapper = new VBox(box);
        wrapper.setPadding(new Insets(0, 14, 0, 0));
        VBox.setVgrow(box, Priority.ALWAYS);
        return wrapper;
    }

    private VBox buildChatPane() {
        chatTitle.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        chatSubtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: " + AppTheme.MUTED + ";");
        VBox titleBox = new VBox(2, chatTitle, chatSubtitle);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        callButton.setStyle(AppTheme.buttonSecondary());
        callButton.setMinWidth(74);
        callButton.setDisable(true);
        callButton.setOnAction(e -> startAudioCall());

        videoCallButton.setStyle(AppTheme.buttonPrimary());
        videoCallButton.setMinWidth(74);
        videoCallButton.setDisable(true);
        videoCallButton.setOnAction(e -> startVideoCall());

        HBox header = new HBox(10, titleBox, headerSpacer, callButton, videoCallButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(14, 16, 14, 16));
        header.setStyle("-fx-background-color: #F7F8FA; -fx-background-radius: 12 12 0 0; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-width: 0 0 1 0;");

        messagesBox.setPadding(new Insets(16));
        messagesBox.setStyle("-fx-background-color: " + AppTheme.CHAT_BG + ";");
        messagesScroll.setFitToWidth(true);
        messagesScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        messagesScroll.setStyle("-fx-background: " + AppTheme.CHAT_BG + "; -fx-background-color: " + AppTheme.CHAT_BG + "; -fx-border-color: transparent;");
        VBox.setVgrow(messagesScroll, Priority.ALWAYS);

        messageField.setPromptText("Type a message");
        messageField.setStyle(AppTheme.textField());
        HBox.setHgrow(messageField, Priority.ALWAYS);
        messageField.setDisable(true);

        sendButton.setStyle(AppTheme.buttonPrimary());
        sendButton.setPrefHeight(42);
        sendButton.setMinWidth(90);
        sendButton.setDisable(true);

        HBox input = new HBox(10, messageField, sendButton);
        input.setAlignment(Pos.CENTER);
        input.setPadding(new Insets(12, 14, 14, 14));
        input.setStyle("-fx-background-color: #F7F8FA; -fx-background-radius: 0 0 12 12; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-width: 1 0 0 0;");

        chatPane.getChildren().addAll(header, messagesScroll, input);
        chatPane.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");
        VBox.setVgrow(messagesScroll, Priority.ALWAYS);
        return chatPane;
    }

    private void wireEvents() {
        sendButton.setOnAction(e -> sendCurrentMessage());
        messageField.setOnAction(e -> sendCurrentMessage());

        // Listen for real-time incoming messages and presence updates
        Session.get().client().addEventListener(msg -> {
            String type = JsonUtil.getString(msg, "type");
            String event = JsonUtil.getString(msg, "event");
            if (!"event".equalsIgnoreCase(type)) return;

            if ("new_message".equalsIgnoreCase(event)) {
                Object dataObj = msg.get("data");
                if (dataObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) dataObj;
                    int convId = JsonUtil.getInt(data, "idConversation", JsonUtil.getInt(data, "idConv", -1));
                    int senderId = JsonUtil.getInt(data, "idUser", -1);
                    Platform.runLater(() -> {
                        if (convId <= 0) {
                            refreshConversationsOnly();
                            return;
                        }
                        if (convId == activeConversationId) {
                            appendMessageBubble(data, true);
                            unreadConversationIds.remove(convId);
                        } else {
                            // Mark as unread only for messages from other users.
                            if (senderId != Session.get().getUserId()) {
                                unreadConversationIds.add(convId);
                            }
                        }
                        // refresh list preview quietly (and re-render unread indicator)
                        refreshConversationsOnly();
                    });
                }
            } else if ("presence".equalsIgnoreCase(event)) {
                int userId = JsonUtil.getInt(msg, "idUser", -1);
                boolean online = JsonUtil.getBoolean(msg, "estEnLigne", false);
                if (userId <= 0) return;
                Platform.runLater(() -> {
                    boolean changed = applyPresenceToConversations(userId, online);
                    if (changed) renderConversationList();
                });
            }
        });
    }

    public void refresh() {
        refreshConversationsOnly();
    }

    private void refreshConversationsOnly() {
        UiUtil.runAsync(() -> {
            try { return service.listConversations(); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, list -> {
            allConversations = list == null ? new ArrayList<>() : list;
            renderConversationList();
        }, err -> {
            // avoid popping dialogs on background refresh; show inline
            emptyConversationLabel.setText("Could not load conversations: " + LoginControllerFriendly(err));
            renderConversationList();
        });
    }

    private boolean applyPresenceToConversations(int userId, boolean online) {
        boolean changed = false;
        for (Map<String, Object> c : allConversations) {
            Object peerObj = c.get("peer");
            if (!(peerObj instanceof Map)) continue;
            @SuppressWarnings("unchecked")
            Map<String, Object> peer = (Map<String, Object>) peerObj;
            int peerId = JsonUtil.getInt(peer, "idUser", -1);
            if (peerId == userId) {
                Object prev = peer.get("estEnLigne");
                boolean prevOnline = prev instanceof Boolean ? (Boolean) prev : "true".equalsIgnoreCase(String.valueOf(prev));
                if (prevOnline != online || prev == null) {
                    peer.put("estEnLigne", online);
                    changed = true;
                }
                // Update subtitle if this private conversation is currently open.
                if (activeConversationId == JsonUtil.getInt(c, "idConversation", JsonUtil.getInt(c, "idConv", -2))) {
                    String statut = JsonUtil.getString(peer, "statut");
                    String presenceText = online ? "Online" : "Offline";
                    chatSubtitle.setText((statut == null || statut.isBlank()) ? presenceText : (presenceText + " \u2022 " + statut));
                }
            }
        }
        return changed;
    }

    private String LoginControllerFriendly(Throwable err) {
        Throwable t = err;
        while (t.getCause() != null && (t instanceof RuntimeException || t instanceof java.util.concurrent.CompletionException)) t = t.getCause();
        return t.getMessage() == null ? "Error" : t.getMessage();
    }

    private void renderConversationList() {
        conversationListBox.getChildren().clear();
        conversationButtons.clear();
        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> c : allConversations) {
            String title = conversationTitle(c).toLowerCase();
            if (q.isEmpty() || title.contains(q)) filtered.add(c);
        }
        if (filtered.isEmpty()) {
            emptyConversationLabel.setText(q.isEmpty()
                    ? "No conversations yet. Open Contacts and start a chat."
                    : "No conversations match \"" + q + "\".");
            conversationListBox.getChildren().add(emptyConversationLabel);
            return;
        }
        for (Map<String, Object> c : filtered) {
            conversationListBox.getChildren().add(buildConversationItem(c));
        }
    }

    private HBox buildConversationItem(Map<String, Object> c) {
        int idConv = JsonUtil.getInt(c, "idConversation", JsonUtil.getInt(c, "idConv", -1));
        String title = conversationTitle(c);
        String preview = lastMessagePreview(c);
        String type = JsonUtil.getString(c, "type");

        Label avatar = new Label(initials(title));
        avatar.setMinSize(42, 42);
        avatar.setPrefSize(42, 42);
        avatar.setMaxSize(42, 42);
        avatar.setAlignment(Pos.CENTER);
        avatar.setStyle("-fx-background-color: " + ("GROUPE".equalsIgnoreCase(type) ? "#D1F4CC" : "#DDEDEA") + ";"
                + " -fx-background-radius: 21; -fx-text-fill: " + AppTheme.GREEN_DARK + "; -fx-font-weight: bold;");

        Label name = new Label(title);
        name.setStyle("-fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 13px;");
        Label sub = new Label(preview);
        sub.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");
        sub.setMaxWidth(210);
        sub.setMinWidth(100);
        sub.setEllipsisString("...");

        Label typeBadge = new Label("GROUPE".equalsIgnoreCase(type) ? "Group" : "Chat");
        typeBadge.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 10px;");

        boolean online = false;
        if (!"GROUPE".equalsIgnoreCase(type)) {
            Object peerObj = c.get("peer");
            if (peerObj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> peer = (Map<String, Object>) peerObj;
                online = JsonUtil.getBoolean(peer, "estEnLigne", false);
            }
        }
        javafx.scene.shape.Circle onlineDot = new javafx.scene.shape.Circle(4.5, javafx.scene.paint.Color.web(online ? AppTheme.GREEN_LIGHT : "#B0B7BD"));
        onlineDot.setVisible(!"GROUPE".equalsIgnoreCase(type));
        onlineDot.setManaged(onlineDot.isVisible());

        javafx.scene.shape.Circle unreadDot = new javafx.scene.shape.Circle(5, javafx.scene.paint.Color.web(AppTheme.RED));
        boolean unread = unreadConversationIds.contains(idConv) && idConv != activeConversationId;
        unreadDot.setVisible(unread);
        unreadDot.setManaged(unread);
        HBox nameRow = new HBox(6, name);
        if (!"GROUPE".equalsIgnoreCase(type)) nameRow.getChildren().add(onlineDot);
        nameRow.getChildren().add(unreadDot);
        nameRow.setAlignment(Pos.CENTER_LEFT);

        VBox text = new VBox(3, nameRow, sub);
        HBox.setHgrow(text, Priority.ALWAYS);

        VBox right = new VBox(typeBadge);
        right.setAlignment(Pos.TOP_RIGHT);
        right.setMinWidth(34);

        HBox row = new HBox(10, avatar, text, right);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10));
        row.setStyle(conversationRowStyle(idConv == activeConversationId));
        row.setOnMouseClicked(e -> openConversation(c));

        // store for highlight updates
        row.setUserData(idConv);
        return row;
    }

    private String conversationRowStyle(boolean active) {
        return "-fx-background-color: " + (active ? "#EEF7F5" : "white") + "; -fx-background-radius: 10;"
                + " -fx-border-color: " + (active ? "#CFE8E2" : AppTheme.BORDER) + "; -fx-border-radius: 10; -fx-cursor: hand;";
    }

    private void openConversation(Map<String, Object> c) {
        activeConversationId = JsonUtil.getInt(c, "idConversation", JsonUtil.getInt(c, "idConv", -1));
        activeConversationTitle = conversationTitle(c);
        chatTitle.setText(activeConversationTitle);
        String type = JsonUtil.getString(c, "type");
        boolean group = "GROUPE".equalsIgnoreCase(type);
        @SuppressWarnings("unchecked")
        Map<String, Object> peer = (c.get("peer") instanceof Map) ? (Map<String, Object>) c.get("peer") : Collections.emptyMap();

        activePeerId = group ? -1 : JsonUtil.getInt(peer, "idUser", -1);
        activePeerPhone = group ? "" : UiUtil.safe(JsonUtil.getString(peer, "numeroTel"));
        String peerPseudo = JsonUtil.getString(peer, "pseudo");
        activePeerName = (peerPseudo == null || peerPseudo.isBlank()) ? activeConversationTitle : peerPseudo;
        boolean canCall = !group && (activePeerId > 0 || !activePeerPhone.isBlank());
        callButton.setDisable(!canCall);
        videoCallButton.setDisable(!canCall);

        if (group) {
            chatSubtitle.setText("Group conversation");
        } else {
            String statut = JsonUtil.getString(peer, "statut");
            boolean online = JsonUtil.getBoolean(peer, "estEnLigne", false);
            String presenceText = online ? "Online" : "Offline";
            chatSubtitle.setText((statut == null || statut.isBlank()) ? presenceText : (presenceText + " \u2022 " + statut));
        }
        messageField.setDisable(false);
        sendButton.setDisable(false);
        displayedMessageKeys.clear();
        // Opening/reading the conversation clears its unread indicator.
        if (activeConversationId > 0) {
            unreadConversationIds.remove(activeConversationId);
        }
        renderConversationList();
        loadMessages();
    }

    private void loadMessages() {
        final int convId = activeConversationId;
        if (convId <= 0) return;
        UiUtil.runAsync(() -> {
            try { return service.getMessages(convId, 100, 0); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, msgs -> {
            if (activeConversationId != convId) return;
            messagesBox.getChildren().clear();
            displayedMessageKeys.clear();
            if (msgs == null || msgs.isEmpty()) {
                Label empty = new Label("No messages yet. Say hello!");
                empty.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-padding: 20;");
                messagesBox.getChildren().add(empty);
            } else {
                for (Map<String, Object> m : msgs) appendMessageBubble(m, false);
                Platform.runLater(() -> messagesScroll.setVvalue(1.0));
            }
        }, err -> UiUtil.error("Messages", "Could not load messages: " + LoginControllerFriendly(err)));
    }

    private void appendMessageBubble(Map<String, Object> m, boolean scrollToBottom) {
        String key = messageKey(m);
        if (key != null && !displayedMessageKeys.add(key)) {
            return; // already rendered (prevents duplicates from send response + realtime event)
        }

        int senderId = JsonUtil.getInt(m, "idUser", -1);
        boolean mine = senderId == Session.get().getUserId();
        String content = JsonUtil.getString(m, "contenu");
        if (JsonUtil.getBoolean(m, "estSupprime", false)) content = "This message was deleted";
        if (content == null) content = "";

        Label msgLabel = new Label(content);
        msgLabel.setWrapText(true);
        msgLabel.setMaxWidth(420);
        msgLabel.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 13px;");

        String time = formatTime(JsonUtil.getString(m, "dateEnvoi"));
        String sender = mine ? "You" : UiUtil.safe(JsonUtil.getString(m, "senderPseudo"));
        Label meta = new Label((mine ? "" : sender + " \u00B7 ") + time);
        meta.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 10px;");

        VBox bubble = new VBox(4, msgLabel, meta);
        bubble.setPadding(new Insets(8, 12, 8, 12));
        bubble.setMaxWidth(460);
        bubble.setStyle("-fx-background-color: " + (mine ? AppTheme.OUTGOING : AppTheme.INCOMING) + ";"
                + " -fx-background-radius: 12;"
                + " -fx-border-color: " + (mine ? "#CFE9BA" : "#EAEDEF") + "; -fx-border-radius: 12;");

        HBox row = new HBox(bubble);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        messagesBox.getChildren().add(row);

        if (scrollToBottom) {
            Platform.runLater(() -> messagesScroll.setVvalue(1.0));
        }
    }

    private String messageKey(Map<String, Object> m) {
        if (m == null) return null;
        int idMessage = JsonUtil.getInt(m, "idMessage", -1);
        if (idMessage > 0) return "id:" + idMessage;
        // Fallback for payloads without id: stable-enough composite key
        int idUser = JsonUtil.getInt(m, "idUser", -1);
        int idConv = JsonUtil.getInt(m, "idConversation", JsonUtil.getInt(m, "idConv", -1));
        String date = JsonUtil.getString(m, "dateEnvoi");
        String contenu = JsonUtil.getString(m, "contenu");
        if (idUser < 0 && idConv < 0 && date == null && contenu == null) return null;
        return "fallback:" + idConv + "|" + idUser + "|" + (date == null ? "" : date) + "|" + (contenu == null ? "" : contenu);
    }

    private void sendCurrentMessage() {
        String text = messageField.getText() == null ? "" : messageField.getText().trim();
        final int convId = activeConversationId;
        if (text.isEmpty() || convId <= 0) return;

        messageField.clear(); // clear immediately for responsiveness; restored on failure
        sendButton.setDisable(true);
        UiUtil.runAsync(() -> {
            try { return service.sendMessage(convId, text); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, saved -> {
            sendButton.setDisable(false);
            if (activeConversationId == convId) {
                // Append from response as a fallback; realtime event may also arrive.
                // appendMessageBubble() dedupes by message id/key.
                appendMessageBubble(saved, true);
                refreshConversationsOnly();
            }
        }, err -> {
            sendButton.setDisable(false);
            if (activeConversationId == convId && (messageField.getText() == null || messageField.getText().isBlank())) {
                messageField.setText(text); // restore on failure
            }
            UiUtil.error("Send message", "Could not send message: " + LoginControllerFriendly(err));
        });
    }

    private void startAudioCall() {
        if (activeConversationId <= 0) return;
        CallManager.get().startAudioCall(activePeerId, activePeerPhone, activePeerName);
    }

    private void startVideoCall() {
        if (activeConversationId <= 0) return;
        CallManager.get().startVideoCall(activePeerId, activePeerPhone, activePeerName);
    }

    private String conversationTitle(Map<String, Object> c) {
        String titre = JsonUtil.getString(c, "titre");
        if (titre != null && !titre.isBlank()) return titre;
        String nom = JsonUtil.getString(c, "nomGroupe");
        if (nom != null && !nom.isBlank()) return nom;
        return "Conversation";
    }

    private String lastMessagePreview(Map<String, Object> c) {
        Object lm = c.get("lastMessage");
        if (!(lm instanceof Map)) return "No messages yet";
        @SuppressWarnings("unchecked")
        Map<String, Object> last = (Map<String, Object>) lm;
        String contenu = JsonUtil.getString(last, "contenu");
        if (contenu == null || contenu.isBlank()) {
            String type = JsonUtil.getString(last, "typeMessage");
            return type == null ? "No messages yet" : "[" + type + "]";
        }
        return contenu.length() > 40 ? contenu.substring(0, 40) + "..." : contenu;
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
    }

    private String formatTime(String raw) {
        if (raw == null || raw.isBlank()) return "";
        try {
            // backend may return "2026-04-18 10:20:30.0" or ISO
            String s = raw.trim().replace(' ', 'T');
            if (s.length() > 19) s = s.substring(0, 19);
            LocalDateTime dt = LocalDateTime.parse(s);
            return dt.format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception e) {
            return raw.length() > 16 ? raw.substring(11, Math.min(16, raw.length())) : raw;
        }
    }
}