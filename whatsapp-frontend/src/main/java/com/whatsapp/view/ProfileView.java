package com.whatsapp.view;

import com.whatsapp.service.FrontendService;
import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.Map;

public class ProfileView extends BorderPane {

    private final FrontendService service = new FrontendService();

    private final TextField phoneField = new TextField();
    private final TextField pseudoField = new TextField();
    private final TextField statusField = new TextField();
    private final TextField photoField = new TextField();
    private final Label feedback = new Label();
    private final Label avatarLabel = new Label("U");

    public ProfileView() {
        setPadding(new Insets(24));
        setStyle("-fx-background-color: " + AppTheme.BG + ";");
        setCenter(buildCard());
    }

    private VBox buildCard() {
        Label title = new Label("My profile");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        Label subtitle = new Label("Manage your account information.");
        subtitle.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");

        avatarLabel.setMinSize(72, 72);
        avatarLabel.setPrefSize(72, 72);
        avatarLabel.setAlignment(Pos.CENTER);
        avatarLabel.setStyle("-fx-background-color: #DDEDEA; -fx-background-radius: 36; -fx-text-fill: " + AppTheme.GREEN_DARK + ";"
                + " -fx-font-size: 24px; -fx-font-weight: bold;");

        VBox avatarBox = new VBox(8, avatarLabel, new Label("Profile picture URL is optional"));
        avatarBox.setAlignment(Pos.CENTER_LEFT);
        ((Label) avatarBox.getChildren().get(1)).setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");

        styleField(phoneField);
        phoneField.setEditable(false);
        phoneField.setStyle(AppTheme.textField() + " -fx-opacity: 0.85;");
        styleField(pseudoField);
        styleField(statusField);
        styleField(photoField);

        pseudoField.textProperty().addListener((obs, o, n) -> avatarLabel.setText(initials(n)));

        feedback.setWrapText(true);
        feedback.setStyle("-fx-font-size: 12px;");

        Button saveBtn = new Button("Save changes");
        saveBtn.setStyle(AppTheme.buttonPrimary());
        saveBtn.setPrefHeight(40);

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setStyle(AppTheme.buttonSecondary());
        refreshBtn.setPrefHeight(40);

        saveBtn.setOnAction(e -> {
            saveBtn.setDisable(true);
            feedback.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
            feedback.setText("Saving...");
            UiUtil.runAsync(() -> {
                try {
                    return service.updateProfile(
                            pseudoField.getText(),
                            statusField.getText(),
                            photoField.getText()
                    );
                } catch (Exception ex) { throw new RuntimeException(ex); }
            }, user -> {
                saveBtn.setDisable(false);
                Session.get().setCurrentUser(user);
                applyUser(user);
                feedback.setStyle("-fx-text-fill: #2E7D32; -fx-font-size: 12px;");
                feedback.setText("Profile updated.");
            }, err -> {
                saveBtn.setDisable(false);
                feedback.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");
                feedback.setText(rootMessage(err));
            });
        });

        refreshBtn.setOnAction(e -> refresh());

        HBox actions = new HBox(10, saveBtn, refreshBtn);
        actions.setAlignment(Pos.CENTER_LEFT);

        GridPane form = new GridPane();
        form.setHgap(16);
        form.setVgap(14);
        form.add(labeled("Phone number", phoneField), 0, 0);
        form.add(labeled("Username", pseudoField), 1, 0);
        form.add(labeled("Status", statusField), 0, 1);
        form.add(labeled("Photo profile (path/URL)", photoField), 1, 1);
        ColumnConstraints c1 = new ColumnConstraints(); c1.setPercentWidth(50);
        ColumnConstraints c2 = new ColumnConstraints(); c2.setPercentWidth(50);
        form.getColumnConstraints().addAll(c1, c2);

        VBox card = new VBox(18, title, subtitle, avatarBox, form, actions, feedback);
        card.setPadding(new Insets(24));
        card.setMaxWidth(900);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;");

        // preload from session
        applyUser(Session.get().getCurrentUser());
        return card;
    }

    public void refresh() {
        UiUtil.runAsync(() -> {
            try { return service.getProfile(); }
            catch (Exception e) { throw new RuntimeException(e); }
        }, user -> {
            Session.get().setCurrentUser(user);
            applyUser(user);
            feedback.setStyle("-fx-text-fill: #2E7D32; -fx-font-size: 12px;");
            feedback.setText("Profile refreshed.");
        }, err -> {
            // fallback to session
            applyUser(Session.get().getCurrentUser());
            feedback.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");
            feedback.setText("Could not refresh from server: " + rootMessage(err));
        });
    }

    private void applyUser(Map<String, Object> user) {
        if (user == null) return;
        phoneField.setText(UiUtil.safe(JsonUtil.getString(user, "numeroTel")));
        pseudoField.setText(UiUtil.safe(JsonUtil.getString(user, "pseudo")));
        statusField.setText(UiUtil.safe(JsonUtil.getString(user, "statut")));
        photoField.setText(UiUtil.safe(JsonUtil.getString(user, "photoProfil")));
        avatarLabel.setText(initials(pseudoField.getText()));
    }

    private void styleField(TextField f) {
        f.setStyle(AppTheme.textField());
        f.setMaxWidth(Double.MAX_VALUE);
    }

    private VBox labeled(String label, Control field) {
        Label l = new Label(label);
        l.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        VBox box = new VBox(6, l, field);
        VBox.setVgrow(field, Priority.NEVER);
        return box;
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "U";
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
