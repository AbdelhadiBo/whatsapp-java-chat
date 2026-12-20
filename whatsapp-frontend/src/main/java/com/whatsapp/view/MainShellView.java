package com.whatsapp.view;

import com.whatsapp.call.CallManager;
import com.whatsapp.session.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;

public class MainShellView extends BorderPane {

    private final StackPane contentArea = new StackPane();
    private final CallView callView = new CallView();
    private final Label headerTitle = new Label("Chats");

    private final Button chatsBtn = navButton("Chats");
    private final Button contactsBtn = navButton("Contacts");
    private final Button groupsBtn = navButton("Groups");
    private final Button profileBtn = navButton("Profile");
    private final Button settingsBtn = navButton("Settings");

    private final ChatView chatView = new ChatView();
    private final ContactsView contactsView = new ContactsView(this::openChatAndRefresh);
    private final GroupsView groupsView = new GroupsView(this::openChatAndRefresh);
    private final ProfileView profileView = new ProfileView();
    private final SettingsView settingsView = new SettingsView();

    public MainShellView() {
        setPrefSize(1200, 760);
        setStyle(AppTheme.APP_BG);

        setLeft(buildSidebar());
        setTop(buildTopBar());
        setCenter(buildContent());
        CallManager.get().bind(callView);

        showChats();
    }

    private VBox buildSidebar() {
        Label brand = new Label("WhatsApp");
        brand.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: white;");
        Label brandSub = new Label("Desktop");
        brandSub.setStyle("-fx-font-size: 12px; -fx-text-fill: rgba(255,255,255,0.8);");
        VBox brandBox = new VBox(2, brand, brandSub);
        brandBox.setPadding(new Insets(8, 8, 18, 8));

        chatsBtn.setOnAction(e -> showChats());
        contactsBtn.setOnAction(e -> showContacts());
        groupsBtn.setOnAction(e -> showGroups());
        profileBtn.setOnAction(e -> showProfile());
        settingsBtn.setOnAction(e -> showSettings());

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Label userName = new Label(Session.get().getPseudo().isBlank() ? "User" : Session.get().getPseudo());
        userName.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 13px;");
        Label userPhone = new Label(Session.get().getNumeroTel());
        userPhone.setStyle("-fx-text-fill: rgba(255,255,255,0.75); -fx-font-size: 11px;");
        VBox userBox = new VBox(2, userName, userPhone);
        userBox.setPadding(new Insets(10));
        userBox.setStyle("-fx-background-color: rgba(255,255,255,0.08); -fx-background-radius: 10;");

        VBox sidebar = new VBox(8,
                brandBox,
                chatsBtn,
                contactsBtn,
                groupsBtn,
                profileBtn,
                settingsBtn,
                spacer,
                new Separator(),
                userBox
        );
        sidebar.setPadding(new Insets(18));
        sidebar.setPrefWidth(230);
        sidebar.setMinWidth(230);
        sidebar.setStyle("-fx-background-color: " + AppTheme.GREEN_DARK + ";");
        return sidebar;
    }

    private HBox buildTopBar() {
        headerTitle.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");

        Label sessionInfo = new Label("Signed in as " + UiUtil.safe(Session.get().getPseudo()));
        sessionInfo.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox top = new HBox(12, headerTitle, spacer, sessionInfo);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(16, 22, 16, 22));
        top.setStyle("-fx-background-color: white; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-width: 0 0 1 0;");
        return top;
    }

    private StackPane buildContent() {
        contentArea.setPadding(new Insets(0));
        contentArea.setStyle("-fx-background-color: " + AppTheme.BG + ";");
        StackPane root = new StackPane(contentArea, callView);
        root.setAlignment(Pos.CENTER);
        return root;
    }

    private Button navButton(String text) {
        Button b = new Button(text);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setAlignment(Pos.CENTER_LEFT);
        b.setPrefHeight(40);
        b.setStyle(navStyle(false));
        return b;
    }

    private String navStyle(boolean active) {
        if (active) {
            return "-fx-background-color: rgba(255,255,255,0.18); -fx-text-fill: white; -fx-font-size: 13px;"
                    + " -fx-font-weight: bold; -fx-background-radius: 10; -fx-padding: 0 14 0 14; -fx-cursor: hand;";
        }
        return "-fx-background-color: transparent; -fx-text-fill: rgba(255,255,255,0.92); -fx-font-size: 13px;"
                + " -fx-background-radius: 10; -fx-padding: 0 14 0 14; -fx-cursor: hand;";
    }

    private void setActive(Button active) {
        Button[] all = {chatsBtn, contactsBtn, groupsBtn, profileBtn, settingsBtn};
        for (Button b : all) b.setStyle(navStyle(b == active));
    }

    public void showChats() {
        headerTitle.setText("Chats");
        setActive(chatsBtn);
        contentArea.getChildren().setAll(chatView);
        chatView.refresh();
    }

    public void showContacts() {
        headerTitle.setText("Contacts");
        setActive(contactsBtn);
        contentArea.getChildren().setAll(contactsView);
        contactsView.refresh();
    }

    public void showGroups() {
        headerTitle.setText("Groups");
        setActive(groupsBtn);
        contentArea.getChildren().setAll(groupsView);
        groupsView.refresh();
    }

    public void showProfile() {
        headerTitle.setText("Profile");
        setActive(profileBtn);
        contentArea.getChildren().setAll(profileView);
        profileView.refresh();
    }

    public void showSettings() {
        headerTitle.setText("Settings");
        setActive(settingsBtn);
        contentArea.getChildren().setAll(settingsView);
    }

    private void openChatAndRefresh() {
        showChats();
    }
}
