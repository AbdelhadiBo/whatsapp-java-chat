package com.whatsapp.view;

import com.whatsapp.service.FrontendService;
import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ContactsView extends BorderPane {

    private final FrontendService service = new FrontendService();
    private final Runnable onOpenChat;

    private final VBox contactsList = new VBox(8);
    private final TextField searchField = new TextField();
    private final Label statusLabel = new Label();

    // Cached data so presence events can update the UI without a full reload.
    private List<Map<String, Object>> lastContacts = new ArrayList<>();
    private List<Map<String, Object>> lastUsers = new ArrayList<>();
    private boolean showingUsers = false;

    public ContactsView(Runnable onOpenChat) {
        this.onOpenChat = onOpenChat;
        setPadding(new Insets(16));
        setStyle("-fx-background-color: " + AppTheme.BG + ";");

        setCenter(buildListCard());
        setRight(buildActionsCard());
        wirePresenceEvents();
    }

    private VBox buildListCard() {
        Label title = new Label("Your contacts");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");

        Button refresh = new Button("Refresh");
        refresh.setStyle(AppTheme.buttonSecondary());
        refresh.setOnAction(e -> refresh());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, title, spacer, refresh);
        header.setAlignment(Pos.CENTER_LEFT);

        searchField.setPromptText("Search by name or phone...");
        searchField.setStyle(AppTheme.textField());

        Button searchBtn = new Button("Search");
        searchBtn.setStyle(AppTheme.buttonPrimary());
        searchBtn.setOnAction(e -> searchUsers());

        HBox searchRow = new HBox(10, searchField, searchBtn);
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchRow.setAlignment(Pos.CENTER_LEFT);

        contactsList.setPadding(new Insets(6));
        ScrollPane scroll = new ScrollPane(contactsList);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        statusLabel.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
        statusLabel.setWrapText(true);

        VBox card = new VBox(12, header, searchRow, statusLabel, scroll);
        card.setPadding(new Insets(16));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return card;
    }

    private VBox buildActionsCard() {
        Label title = new Label("Add contact");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");

        Label hint = new Label("Add an existing user by phone number. This uses the backend contact service.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");

        TextField phoneField = new TextField();
        phoneField.setPromptText("Phone number");
        phoneField.setStyle(AppTheme.textField());

        TextField nameField = new TextField();
        nameField.setPromptText("Display name (optional)");
        nameField.setStyle(AppTheme.textField());

        Label actionStatus = new Label();
        actionStatus.setWrapText(true);
        actionStatus.setStyle("-fx-font-size: 12px;");

        Button addBtn = new Button("Add contact");
        addBtn.setMaxWidth(Double.MAX_VALUE);
        addBtn.setStyle(AppTheme.buttonPrimary());
        addBtn.setOnAction(e -> {
            String phone = phoneField.getText() == null ? "" : phoneField.getText().trim();
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            if (phone.isEmpty()) {
                actionStatus.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");
                actionStatus.setText("Phone number is required.");
                return;
            }
            addBtn.setDisable(true);
            actionStatus.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
            actionStatus.setText("Adding contact...");
            UiUtil.runAsync(() -> {
                try { return service.addContact(phone, name); }
                catch (Exception ex) { throw new RuntimeException(ex); }
            }, res -> {
                addBtn.setDisable(false);
                actionStatus.setStyle("-fx-text-fill: #2E7D32; -fx-font-size: 12px;");
                actionStatus.setText("Contact added.");
                phoneField.clear();
                nameField.clear();
                refresh();
            }, err -> {
                addBtn.setDisable(false);
                actionStatus.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");
                actionStatus.setText(rootMessage(err));
            });
        });

        VBox card = new VBox(12, title, hint,
                labeled("Phone number", phoneField),
                labeled("Display name", nameField),
                addBtn,
                actionStatus);
        card.setPadding(new Insets(16));
        card.setPrefWidth(340);
        card.setMinWidth(300);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");

        VBox wrapper = new VBox(card);
        wrapper.setPadding(new Insets(0, 0, 0, 14));
        return wrapper;
    }

    public void refresh() {
        showingUsers = false;
        statusLabel.setText("Loading contacts...");
        UiUtil.runAsync(() -> {
            try { return service.listContacts(); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, contacts -> {
            lastContacts = contacts == null ? new ArrayList<>() : new ArrayList<>(contacts);
            renderContacts(lastContacts);
        }, err -> {
            statusLabel.setText("Could not load contacts: " + rootMessage(err));
            contactsList.getChildren().clear();
        });
    }

    private void searchUsers() {
        String q = searchField.getText() == null ? "" : searchField.getText().trim();
        showingUsers = true;
        statusLabel.setText(q.isEmpty() ? "Loading users..." : "Searching users...");
        UiUtil.runAsync(() -> {
            try { return service.listUsers(q); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, users -> {
            lastUsers = users == null ? new ArrayList<>() : new ArrayList<>(users);
            renderUsers(lastUsers, q);
        }, err -> statusLabel.setText("Search failed: " + rootMessage(err)));
    }

    private void renderUsers(List<Map<String, Object>> users, String query) {
        contactsList.getChildren().clear();
        if (users == null || users.isEmpty()) {
            statusLabel.setText("No users found.");
            return;
        }
        statusLabel.setText("Found " + users.size() + " user(s). You can add one as a contact or open a chat.");
        for (Map<String, Object> u : users) {
            contactsList.getChildren().add(buildUserRow(u));
        }
    }

    private void renderContacts(List<Map<String, Object>> contacts) {
        contactsList.getChildren().clear();
        if (contacts == null || contacts.isEmpty()) {
            statusLabel.setText("No contacts yet. Search for a user and add them.");
            return;
        }
        statusLabel.setText(contacts.size() + " contact(s)");
        for (Map<String, Object> c : contacts) {
            contactsList.getChildren().add(buildContactRow(c));
        }
    }

    private HBox buildContactRow(Map<String, Object> c) {
        String name = displayName(c);
        String phone = UiUtil.safe(JsonUtil.getString(c, "numeroTel"));
        boolean blocked = JsonUtil.getBoolean(c, "estBloque", false);
        boolean online = JsonUtil.getBoolean(c, "estEnLigne", false);

        Label avatar = avatar(name, online);
        Label nameLbl = new Label(name + (blocked ? " (blocked)" : ""));
        nameLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Circle onlineDot = new Circle(4.5, Color.web(online ? AppTheme.GREEN_LIGHT : "#B0B7BD"));
        onlineDot.setVisible(true);
        HBox nameRow = new HBox(6, nameLbl, onlineDot);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label phoneLbl = new Label(phone);
        phoneLbl.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");
        Label statusLbl = new Label(online ? "Online" : "Offline");
        statusLbl.setStyle("-fx-text-fill: " + (online ? "#128C7E" : AppTheme.MUTED) + "; -fx-font-size: 11px;");
        VBox text = new VBox(2, nameRow, phoneLbl, statusLbl);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button openChat = new Button("Open chat");
        openChat.setStyle(AppTheme.buttonPrimary());
        openChat.setOnAction(e -> openPrivateChat(phone));

        Button blockBtn = new Button(blocked ? "Unblock" : "Block");
        blockBtn.setStyle(AppTheme.buttonSecondary());
        blockBtn.setOnAction(e -> toggleBlock(phone, !blocked));

        VBox actions = new VBox(6, openChat, blockBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(12, avatar, text, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10));
        row.setStyle("-fx-background-color: #FAFAFA; -fx-background-radius: 10; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 10;");
        return row;
    }

    private HBox buildUserRow(Map<String, Object> u) {
        String rawName = UiUtil.safe(JsonUtil.getString(u, "pseudo"));
        String phone = UiUtil.safe(JsonUtil.getString(u, "numeroTel"));
        int idUser = JsonUtil.getInt(u, "idUser", -1);
        boolean online = JsonUtil.getBoolean(u, "estEnLigne", false);
        final String name = rawName.isBlank() ? phone : rawName;

        Label avatar = avatar(name, online);
        Label nameLbl = new Label(name);
        nameLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Circle onlineDot = new Circle(4.5, Color.web(online ? AppTheme.GREEN_LIGHT : "#B0B7BD"));
        HBox nameRow = new HBox(6, nameLbl, onlineDot);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label phoneLbl = new Label(phone + (idUser > 0 ? "  (ID: " + idUser + ")" : ""));
        phoneLbl.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");
        Label statusLbl = new Label(online ? "Online" : "Offline");
        statusLbl.setStyle("-fx-text-fill: " + (online ? "#128C7E" : AppTheme.MUTED) + "; -fx-font-size: 11px;");
        VBox text = new VBox(2, nameRow, phoneLbl, statusLbl);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button addBtn = new Button("Add");
        addBtn.setStyle(AppTheme.buttonSecondary());
        addBtn.setOnAction(e -> {
            addBtn.setDisable(true);
            final String nameFinal = name;
            UiUtil.runAsync(() -> {
                try { return service.addContact(phone, name); }
                catch (Exception ex) { throw new RuntimeException(ex); }
            }, r -> { addBtn.setDisable(false); refresh(); }, err -> {
                addBtn.setDisable(false);
                UiUtil.error("Add contact", rootMessage(err));
            });
        });

        Button chatBtn = new Button("Chat");
        chatBtn.setStyle(AppTheme.buttonPrimary());
        chatBtn.setOnAction(e -> openPrivateChat(phone));

        HBox actions = new HBox(8, addBtn, chatBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(12, avatar, text, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10));
        row.setStyle("-fx-background-color: #FAFAFA; -fx-background-radius: 10; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 10;");
        return row;
    }

    private void openPrivateChat(String phone) {
        if (phone == null || phone.isBlank()) return;
        UiUtil.runAsync(() -> {
            try { return service.openPrivate(phone); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, conv -> {
            if (onOpenChat != null) onOpenChat.run();
        }, err -> UiUtil.error("Open chat", rootMessage(err)));
    }

    private void toggleBlock(String phone, boolean block) {
        UiUtil.runAsync(() -> {
            try { service.blockContact(phone, block); return true; }
            catch (Exception e) { throw new RuntimeException(e); }
        }, ok -> refresh(), err -> UiUtil.error("Contact", rootMessage(err)));
    }

    private String displayName(Map<String, Object> c) {
        String n = JsonUtil.getString(c, "nomAffiche");
        if (n == null || n.isBlank()) n = JsonUtil.getString(c, "nomContact");
        if (n == null || n.isBlank()) n = JsonUtil.getString(c, "pseudo");
        if (n == null || n.isBlank()) n = JsonUtil.getString(c, "numeroTel");
        return n == null ? "Contact" : n;
    }

    private Label avatar(String name, boolean online) {
        String initials = "?";
        if (name != null && !name.isBlank()) {
            String[] parts = name.trim().split("\\s+");
            initials = parts.length == 1
                    ? parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase()
                    : (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
        }
        Label a = new Label(initials);
        a.setMinSize(42, 42);
        a.setPrefSize(42, 42);
        a.setAlignment(Pos.CENTER);
        a.setStyle("-fx-background-color: " + (online ? "#D1F4CC" : "#DDEDEA") + "; -fx-background-radius: 21;"
                + " -fx-text-fill: " + AppTheme.GREEN_DARK + "; -fx-font-weight: bold;");
        return a;
    }


    private void wirePresenceEvents() {
        // Real-time presence updates from backend (ChatServer.broadcastPresence -> "presence" event).
        Session.get().client().addEventListener(msg -> {
            String type = JsonUtil.getString(msg, "type");
            String event = JsonUtil.getString(msg, "event");
            if (!"event".equalsIgnoreCase(type) || !"presence".equalsIgnoreCase(event)) return;

            int userId = JsonUtil.getInt(msg, "idUser", -1);
            boolean online = JsonUtil.getBoolean(msg, "estEnLigne", false);
            if (userId <= 0) return;

            Platform.runLater(() -> {
                boolean changed = applyPresence(lastContacts, userId, online);
                changed = applyPresence(lastUsers, userId, online) || changed;
                if (changed) {
                    if (showingUsers) {
                        String q = searchField.getText() == null ? "" : searchField.getText().trim();
                        renderUsers(lastUsers, q);
                    } else {
                        renderContacts(lastContacts);
                    }
                }
            });
        });
    }

    private boolean applyPresence(List<Map<String, Object>> items, int userId, boolean online) {
        boolean changed = false;
        if (items == null) return false;
        for (Map<String, Object> item : items) {
            int id = JsonUtil.getInt(item, "idUserContact", JsonUtil.getInt(item, "idUser", -1));
            if (id == userId) {
                Object prev = item.get("estEnLigne");
                boolean prevOnline = prev instanceof Boolean ? (Boolean) prev : "true".equalsIgnoreCase(String.valueOf(prev));
                if (prevOnline != online || prev == null) {
                    item.put("estEnLigne", online);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private VBox labeled(String label, Control field) {
        Label l = new Label(label);
        l.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        return new VBox(6, l, field);
    }

    private String rootMessage(Throwable err) {
        Throwable t = err;
        while (t.getCause() != null && (t instanceof RuntimeException || t instanceof java.util.concurrent.CompletionException)) t = t.getCause();
        return t.getMessage() == null ? "Unexpected error" : t.getMessage();
    }
}


