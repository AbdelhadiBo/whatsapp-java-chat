package com.whatsapp.view;

import com.whatsapp.service.FrontendService;
import com.whatsapp.util.JsonUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.*;

public class GroupsView extends BorderPane {

    private final FrontendService service = new FrontendService();
    private final Runnable onOpenChat;

    private final VBox groupsList = new VBox(8);
    private final VBox membersBox = new VBox(6);
    private final VBox createMembersBox = new VBox(6);
    private final Label statusLabel = new Label();
    private final Label membersTitle = new Label("Select a group");
    private final Label addMemberStatus = new Label();

    private Map<String, Object> selectedGroup;
    private List<Map<String, Object>> contacts = new ArrayList<>();
    private final ComboBox<Map<String, Object>> memberContactCombo = new ComboBox<>();
    private final Set<Integer> selectedCreateMemberIds = new LinkedHashSet<>();

    public GroupsView(Runnable onOpenChat) {
        this.onOpenChat = onOpenChat;
        setPadding(new Insets(16));
        setStyle("-fx-background-color: " + AppTheme.BG + ";");

        HBox content = new HBox(14, buildGroupsCard(), buildMembersCard(), buildCreateCard());
        HBox.setHgrow(content.getChildren().get(0), Priority.ALWAYS);
        setCenter(content);

        configureContactCombo();
    }

    private VBox buildGroupsCard() {
        Label title = new Label("Your groups");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Button refresh = new Button("Refresh");
        refresh.setStyle(AppTheme.buttonSecondary());
        refresh.setOnAction(e -> refresh());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, title, spacer, refresh);
        header.setAlignment(Pos.CENTER_LEFT);

        statusLabel.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
        statusLabel.setWrapText(true);

        groupsList.setPadding(new Insets(6));
        ScrollPane scroll = new ScrollPane(groupsList);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox card = new VBox(12, header, statusLabel, scroll);
        card.setPadding(new Insets(16));
        card.setPrefWidth(360);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return card;
    }

    private VBox buildMembersCard() {
        membersTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Label hint = new Label("Members of the selected group. Add a member by selecting a contact or entering a phone number.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");

        membersBox.setPadding(new Insets(6));
        ScrollPane scroll = new ScrollPane(membersBox);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        memberContactCombo.setPromptText("Select a contact");
        memberContactCombo.setMaxWidth(Double.MAX_VALUE);
        memberContactCombo.setStyle(AppTheme.textField());

        TextField phoneField = new TextField();
        phoneField.setPromptText("Or phone number (e.g. +212...)");
        phoneField.setStyle(AppTheme.textField());

        addMemberStatus.setWrapText(true);
        addMemberStatus.setStyle("-fx-font-size: 12px;");

        Button addBtn = new Button("Add member");
        addBtn.setStyle(AppTheme.buttonPrimary());
        addBtn.setMaxWidth(Double.MAX_VALUE);
        addBtn.setOnAction(e -> {
            if (selectedGroup == null) {
                showAddMemberStatus("Select a group first.", true);
                return;
            }
            int convId = JsonUtil.getInt(selectedGroup, "idConversation", JsonUtil.getInt(selectedGroup, "idConv", -1));
            Map<String, Object> selectedContact = memberContactCombo.getValue();
            String phone = phoneField.getText() == null ? "" : phoneField.getText().trim();

            // Prefer selected contact (has real id_user from DB via contacts list). Phone is fallback.
            int contactUserId = selectedContact == null ? -1 : JsonUtil.getInt(selectedContact, "idUserContact", -1);
            String contactPhone = selectedContact == null ? "" : UiUtil.safe(JsonUtil.getString(selectedContact, "numeroTel")).trim();

            if (contactUserId <= 0 && phone.isEmpty() && contactPhone.isEmpty()) {
                showAddMemberStatus("Select a contact or enter a phone number.", true);
                return;
            }

            addBtn.setDisable(true);
            showAddMemberStatus("Adding member...", false);
            UiUtil.runAsync(() -> {
                try {
                    if (!phone.isEmpty()) {
                        // Resolve by phone number on server (DB lookup) to get the real id_user.
                        service.addGroupMemberByPhone(convId, phone);
                    } else if (contactUserId > 0) {
                        // ID comes from the contact record (CONTACT.id_user_contact -> UTILISATEUR.id_user).
                        service.addGroupMember(convId, contactUserId);
                    } else {
                        service.addGroupMemberByPhone(convId, contactPhone);
                    }
                    return true;
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }, ok -> {
                addBtn.setDisable(false);
                showAddMemberStatus("Member added.", false);
                phoneField.clear();
                memberContactCombo.getSelectionModel().clearSelection();
                loadMembers(convId);
            }, err -> {
                addBtn.setDisable(false);
                showAddMemberStatus(rootMessage(err), true);
            });
        });

        VBox addBox = new VBox(8,
                labeled("Contact", memberContactCombo),
                labeled("Phone number (optional fallback)", phoneField),
                addBtn,
                addMemberStatus);
        addBox.setPadding(new Insets(10));
        addBox.setStyle("-fx-background-color: #FAFAFA; -fx-background-radius: 10; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 10;");

        VBox card = new VBox(12, membersTitle, hint, scroll, new Separator(), addBox);
        card.setPadding(new Insets(16));
        card.setPrefWidth(360);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return card;
    }

    private VBox buildCreateCard() {
        Label title = new Label("Create group");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");

        TextField nameField = new TextField();
        nameField.setPromptText("Group name");
        nameField.setStyle(AppTheme.textField());
        TextField descField = new TextField();
        descField.setPromptText("Description (optional)");
        descField.setStyle(AppTheme.textField());

        Label membersLabel = new Label("Select members from contacts (optional)");
        membersLabel.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");

        createMembersBox.setPadding(new Insets(6));
        ScrollPane membersScroll = new ScrollPane(createMembersBox);
        membersScroll.setFitToWidth(true);
        membersScroll.setPrefHeight(180);
        membersScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 8; -fx-background-radius: 8;");

        Label hint = new Label("Contacts are loaded from your account. The real user ID is resolved automatically when creating the group.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");

        Label actionStatus = new Label();
        actionStatus.setWrapText(true);

        Button createBtn = new Button("Create group");
        createBtn.setMaxWidth(Double.MAX_VALUE);
        createBtn.setStyle(AppTheme.buttonPrimary());
        createBtn.setOnAction(e -> {
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            String desc = descField.getText() == null ? "" : descField.getText().trim();
            if (name.isEmpty()) { actionStatus.setStyle("-fx-text-fill:#D32F2F;"); actionStatus.setText("Group name is required."); return; }
            List<Integer> memberIds = new ArrayList<>(selectedCreateMemberIds);
            createBtn.setDisable(true);
            actionStatus.setStyle("-fx-text-fill:" + AppTheme.MUTED + ";");
            actionStatus.setText("Creating group...");
            UiUtil.runAsync(() -> {
                try { return service.createGroup(name, desc, memberIds); }
                catch (Exception ex) { throw new RuntimeException(ex); }
            }, g -> {
                createBtn.setDisable(false);
                actionStatus.setStyle("-fx-text-fill:#2E7D32;");
                actionStatus.setText("Group created.");
                nameField.clear(); descField.clear();
                selectedCreateMemberIds.clear();
                renderCreateMembers();
                refresh();
            }, err -> {
                createBtn.setDisable(false);
                actionStatus.setStyle("-fx-text-fill:#D32F2F;");
                actionStatus.setText(rootMessage(err));
            });
        });

        VBox card = new VBox(12, title, labeled("Name", nameField), labeled("Description", descField),
                membersLabel, membersScroll, hint, createBtn, actionStatus);
        card.setPadding(new Insets(16));
        card.setPrefWidth(340);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");
        return card;
    }

    public void refresh() {
        statusLabel.setText("Loading groups...");
        loadContacts();
        UiUtil.runAsync(() -> {
            try { return service.listConversations(); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, convs -> {
            groupsList.getChildren().clear();
            List<Map<String, Object>> groups = new ArrayList<>();
            for (Map<String, Object> c : convs) {
                if ("GROUPE".equalsIgnoreCase(JsonUtil.getString(c, "type"))) groups.add(c);
            }
            if (groups.isEmpty()) {
                statusLabel.setText("No groups yet. Create one on the right.");
                return;
            }
            statusLabel.setText(groups.size() + " group(s)");
            for (Map<String, Object> g : groups) groupsList.getChildren().add(buildGroupRow(g));
        }, err -> statusLabel.setText("Could not load groups: " + rootMessage(err)));
    }

    private void loadContacts() {
        UiUtil.runAsync(() -> {
            try { return service.listContacts(); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, list -> {
            contacts = list == null ? new ArrayList<>() : list;
            memberContactCombo.getItems().setAll(contacts);
            renderCreateMembers();
        }, err -> {
            contacts = new ArrayList<>();
            memberContactCombo.getItems().clear();
            renderCreateMembers();
            // keep groups status separate; show in add-member area
            showAddMemberStatus("Could not load contacts: " + rootMessage(err), true);
        });
    }

    private void renderCreateMembers() {
        createMembersBox.getChildren().clear();
        if (contacts == null || contacts.isEmpty()) {
            Label empty = new Label("No contacts available. Add contacts first, or create the group and add members later.");
            empty.setWrapText(true);
            empty.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");
            createMembersBox.getChildren().add(empty);
            return;
        }
        for (Map<String, Object> c : contacts) {
            int idUser = JsonUtil.getInt(c, "idUserContact", -1);
            String name = contactDisplayName(c);
            String phone = UiUtil.safe(JsonUtil.getString(c, "numeroTel"));
            CheckBox cb = new CheckBox(name + (phone.isBlank() ? "" : " (" + phone + ")"));
            cb.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px;");
            cb.setSelected(idUser > 0 && selectedCreateMemberIds.contains(idUser));
            cb.selectedProperty().addListener((obs, was, is) -> {
                if (idUser <= 0) return;
                if (is) selectedCreateMemberIds.add(idUser);
                else selectedCreateMemberIds.remove(idUser);
            });
            createMembersBox.getChildren().add(cb);
        }
    }

    private void configureContactCombo() {
        memberContactCombo.setCellFactory(list -> new ListCell<>() {
            @Override protected void updateItem(Map<String, Object> item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : contactLabel(item));
            }
        });
        memberContactCombo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Map<String, Object> item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : contactLabel(item));
            }
        });
    }

    private String contactLabel(Map<String, Object> c) {
        String name = contactDisplayName(c);
        String phone = UiUtil.safe(JsonUtil.getString(c, "numeroTel"));
        return phone.isBlank() ? name : name + " (" + phone + ")";
    }

    private String contactDisplayName(Map<String, Object> c) {
        String n = JsonUtil.getString(c, "nomAffiche");
        if (n == null || n.isBlank()) n = JsonUtil.getString(c, "nomContact");
        if (n == null || n.isBlank()) n = JsonUtil.getString(c, "pseudo");
        if (n == null || n.isBlank()) n = JsonUtil.getString(c, "numeroTel");
        return n == null || n.isBlank() ? "Contact" : n;
    }

    private HBox buildGroupRow(Map<String, Object> g) {
        String rawName = JsonUtil.getString(g, "titre");
        if (rawName == null || rawName.isBlank()) rawName = JsonUtil.getString(g, "nomGroupe");
        final String name = (rawName == null || rawName.isBlank()) ? "Group" : rawName;

        Label avatar = new Label(initials(name));
        avatar.setMinSize(42, 42);
        avatar.setPrefSize(42, 42);
        avatar.setAlignment(Pos.CENTER);
        avatar.setStyle("-fx-background-color: #D1F4CC; -fx-background-radius: 21; -fx-text-fill: " + AppTheme.GREEN_DARK + "; -fx-font-weight: bold;");

        Label nameLbl = new Label(name);
        nameLbl.setStyle("-fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Label sub = new Label("Group conversation");
        sub.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");
        VBox text = new VBox(2, nameLbl, sub);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button openBtn = new Button("Open");
        openBtn.setStyle(AppTheme.buttonSecondary());
        openBtn.setOnAction(e -> {
            // open by selecting in chat: simplest is to open chat screen and let it refresh
            selectedGroup = g;
            membersTitle.setText(name);
            loadMembers(JsonUtil.getInt(g, "idConversation", JsonUtil.getInt(g, "idConv", -1)));
        });

        Button chatBtn = new Button("Chat");
        chatBtn.setStyle(AppTheme.buttonPrimary());
        chatBtn.setOnAction(e -> { if (onOpenChat != null) onOpenChat.run(); });

        HBox actions = new HBox(8, openBtn, chatBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(12, avatar, text, actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10));
        row.setStyle("-fx-background-color: #FAFAFA; -fx-background-radius: 10; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 10;");
        row.setOnMouseClicked(e -> { selectedGroup = g; membersTitle.setText(name); loadMembers(JsonUtil.getInt(g, "idConversation", JsonUtil.getInt(g, "idConv", -1))); });
        return row;
    }

    private void loadMembers(int convId) {
        if (convId <= 0) return;
        membersBox.getChildren().clear();
        Label loading = new Label("Loading members...");
        loading.setStyle("-fx-text-fill: " + AppTheme.MUTED + ";");
        membersBox.getChildren().add(loading);
        UiUtil.runAsync(() -> {
            try { return service.listGroupMembers(convId); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, members -> {
            membersBox.getChildren().clear();
            if (members == null || members.isEmpty()) {
                Label empty = new Label("No members found.");
                empty.setStyle("-fx-text-fill: " + AppTheme.MUTED + ";");
                membersBox.getChildren().add(empty);
                return;
            }
            for (Map<String, Object> m : members) {
                String name = UiUtil.safe(JsonUtil.getString(m, "pseudo"));
                String role = UiUtil.safe(JsonUtil.getString(m, "role"));
                int idUser = JsonUtil.getInt(m, "idUser", -1);
                Label l = new Label(name + "  (#" + idUser + ")" + (role.isBlank() ? "" : " - " + role));
                l.setStyle("-fx-text-fill: " + AppTheme.TEXT + ";");

                Button remove = new Button("Remove");
                remove.setStyle(AppTheme.buttonSecondary());
                remove.setOnAction(e -> {
                    if (selectedGroup == null) return;
                    if (!UiUtil.confirm("Remove member", "Remove " + name + " from this group?")) return;
                    UiUtil.runAsync(() -> {
                        try { service.removeGroupMember(convId, idUser); return true; }
                        catch (Exception ex) { throw new RuntimeException(ex); }
                    }, ok -> loadMembers(convId), err -> UiUtil.error("Remove member", rootMessage(err)));
                });

                Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
                HBox row = new HBox(8, l, spacer, remove);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(6, 0, 6, 0));
                membersBox.getChildren().add(row);
            }
        }, err -> {
            membersBox.getChildren().clear();
            Label e = new Label("Could not load members: " + rootMessage(err));
            e.setStyle("-fx-text-fill: #D32F2F;");
            e.setWrapText(true);
            membersBox.getChildren().add(e);
        });
    }

    private void showAddMemberStatus(String message, boolean error) {
        addMemberStatus.setStyle("-fx-text-fill:" + (error ? "#D32F2F" : "#2E7D32") + "; -fx-font-size: 12px;");
        addMemberStatus.setText(message == null ? "" : message);
    }

    private VBox labeled(String label, Control field) {
        Label l = new Label(label);
        l.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        return new VBox(6, l, field);
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "G";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
    }

    private String rootMessage(Throwable err) {
        Throwable t = err;
        while (t.getCause() != null && (t instanceof RuntimeException || t instanceof java.util.concurrent.CompletionException)) t = t.getCause();
        return t.getMessage() == null ? "Unexpected error" : t.getMessage();
    }
}