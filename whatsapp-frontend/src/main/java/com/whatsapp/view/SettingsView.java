package com.whatsapp.view;

import com.whatsapp.service.FrontendService;
import com.whatsapp.session.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public class SettingsView extends BorderPane {

    private final FrontendService service = new FrontendService();

    public SettingsView() {
        setPadding(new Insets(24));
        setStyle("-fx-background-color: " + AppTheme.BG + ";");
        setCenter(buildCard());
    }

    private VBox buildCard() {
        Label title = new Label("Settings");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Label subtitle = new Label("Application and session settings.");
        subtitle.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");

        // Connection info
        VBox connectionCard = section("Connection");
        Label host = infoRow("Server host", "localhost");
        Label port = infoRow("Server port", "5000");
        Label proto = infoRow("Protocol", "TCP / JSON line");
        connectionCard.getChildren().addAll(host, port, proto);

        // Session info
        VBox sessionCard = section("Session");
        Label user = infoRow("Signed in as", UiUtil.safe(Session.get().getPseudo()) + " (" + UiUtil.safe(Session.get().getNumeroTel()) + ")");
        Label userId = infoRow("User ID", String.valueOf(Session.get().getUserId()));
        sessionCard.getChildren().addAll(user, userId);

        // Appearance note
        VBox appearanceCard = section("Appearance");
        Label theme = infoRow("Theme", "WhatsApp-inspired light (JavaFX)");
        Label note = new Label("This frontend uses JavaFX controls only. CRUD/business logic stays in the backend (Services + DAO + MySQL).");
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
        appearanceCard.getChildren().addAll(theme, note);

        // Actions
        VBox actionsCard = section("Account");
        Label actionHint = new Label("Log out will close the current TCP session.");
        actionHint.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");

        Label feedback = new Label();
        feedback.setWrapText(true);

        Button logoutBtn = new Button("Log out");
        logoutBtn.setStyle("-fx-background-color: #D32F2F; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 10; -fx-padding: 10 16 10 16; -fx-cursor: hand;");
        logoutBtn.setOnAction(e -> {
            if (!UiUtil.confirm("Log out", "Do you want to log out?")) return;
            logoutBtn.setDisable(true);
            feedback.setStyle("-fx-text-fill: " + AppTheme.MUTED + ";");
            feedback.setText("Logging out...");
            UiUtil.runAsync(() -> {
                try { service.logout(); } catch (Exception ignored) {
                    // even if server call fails, clear local session
                    Session.get().clear();
                    Session.get().client().disconnect();
                }
                return true;
            }, ok -> {
                SceneNavigator.setRoot(new LoginView(), "WhatsApp - Login");
            }, err -> {
                Session.get().clear();
                Session.get().client().disconnect();
                SceneNavigator.setRoot(new LoginView(), "WhatsApp - Login");
            });
        });

        actionsCard.getChildren().addAll(actionHint, logoutBtn, feedback);

        VBox card = new VBox(16, title, subtitle, connectionCard, sessionCard, appearanceCard, actionsCard);
        card.setPadding(new Insets(24));
        card.setMaxWidth(900);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");

        ScrollPane scroll = new ScrollPane(card);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        setCenter(scroll);
        return card;
    }

    private VBox section(String name) {
        Label l = new Label(name);
        l.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        VBox box = new VBox(8, l);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: #FAFAFA; -fx-background-radius: 10; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 10;");
        return box;
    }

    private Label infoRow(String key, String value) {
        Label l = new Label(key + ": " + value);
        l.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
        l.setWrapText(true);
        return l;
    }
}
