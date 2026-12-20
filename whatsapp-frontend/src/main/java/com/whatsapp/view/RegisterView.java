package com.whatsapp.view;

import com.whatsapp.controller.RegisterController;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.TextFlow;

public class RegisterView extends StackPane {

    private final RegisterController controller = new RegisterController();

    public RegisterView() {
        Label brand = new Label("Create account");
        brand.setStyle("-fx-font-size: 30px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.GREEN_DARK + ";");

        Label subtitle = new Label("Join WhatsApp Desktop");
        subtitle.setStyle("-fx-font-size: 14px; -fx-text-fill: " + AppTheme.MUTED + ";");

        TextField phoneField = new TextField();
        phoneField.setPromptText("Phone number");
        styleField(phoneField);

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");
        styleField(usernameField);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        styleField(passwordField);

        PasswordField confirmPasswordField = new PasswordField();
        confirmPasswordField.setPromptText("Confirm password");
        styleField(confirmPasswordField);

        Label statusLabel = new Label();
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(320);
        statusLabel.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");

        Button registerButton = new Button("Create account");
        registerButton.setMaxWidth(320);
        registerButton.setPrefHeight(42);
        registerButton.setDefaultButton(true);
        registerButton.setStyle(AppTheme.buttonPrimary());

        Hyperlink loginLink = new Hyperlink("Log in");
        loginLink.setStyle("-fx-text-fill: " + AppTheme.GREEN_DARK + "; -fx-font-weight: bold;");
        Label prompt = new Label("Already have an account? ");
        prompt.setStyle("-fx-text-fill: " + AppTheme.MUTED + ";");
        TextFlow loginFlow = new TextFlow(prompt, loginLink);

        VBox form = new VBox(12,
                brand,
                subtitle,
                spacer(6),
                labeled("Phone number", phoneField),
                labeled("Username", usernameField),
                labeled("Password", passwordField),
                labeled("Confirm password", confirmPasswordField),
                statusLabel,
                registerButton,
                loginFlow
        );
        form.setAlignment(Pos.CENTER_LEFT);
        form.setPadding(new Insets(34));
        form.setMaxWidth(430);
        form.setStyle(AppTheme.CARD);

        VBox center = new VBox(form);
        center.setAlignment(Pos.CENTER);

        setPadding(new Insets(24));
        setStyle(AppTheme.APP_BG);
        getChildren().add(center);

        loginLink.setOnAction(e -> SceneNavigator.setRoot(new LoginView(), "WhatsApp - Login"));

        Runnable onStart = () -> {
            registerButton.setDisable(true);
            statusLabel.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
            statusLabel.setText("Creating account...");
        };
        Runnable onFinally = () -> registerButton.setDisable(false);

        registerButton.setOnAction(e -> controller.register(
                phoneField.getText(),
                usernameField.getText(),
                passwordField.getText(),
                confirmPasswordField.getText(),
                onStart,
                onFinally,
                msg -> {
                    statusLabel.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");
                    statusLabel.setText(msg);
                },
                () -> {
                    UiUtil.info("Account created", "Your account was created. You can now log in.");
                    SceneNavigator.setRoot(new LoginView(), "WhatsApp - Login");
                }
        ));
    }

    private void styleField(TextField f) {
        f.setMaxWidth(320);
        f.setPrefHeight(42);
        f.setStyle(AppTheme.textField());
    }

    private VBox labeled(String labelText, Control field) {
        Label label = new Label(labelText);
        label.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        VBox box = new VBox(6, label, field);
        box.setMaxWidth(320);
        return box;
    }

    private Region spacer(double h) { Region r = new Region(); r.setPrefHeight(h); return r; }
}
