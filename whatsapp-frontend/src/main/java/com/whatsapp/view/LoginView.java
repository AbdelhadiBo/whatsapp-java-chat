package com.whatsapp.view;

import com.whatsapp.controller.LoginController;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

public class LoginView extends StackPane {

    private final LoginController controller = new LoginController();

    public LoginView() {
        Label brand = new Label("WhatsApp");
        brand.setStyle("-fx-font-size: 34px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.GREEN_DARK + ";");

        Label subtitle = new Label("Sign in to continue");
        subtitle.setStyle("-fx-font-size: 14px; -fx-text-fill: " + AppTheme.MUTED + ";");

        TextField phoneField = new TextField();
        phoneField.setPromptText("Phone number");
        phoneField.setMaxWidth(320);
        phoneField.setPrefHeight(42);
        phoneField.setStyle(AppTheme.textField());

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        passwordField.setMaxWidth(320);
        passwordField.setPrefHeight(42);
        passwordField.setStyle(AppTheme.textField());

        Label statusLabel = new Label();
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(320);
        statusLabel.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");

        Button loginButton = new Button("Log in");
        loginButton.setMaxWidth(320);
        loginButton.setPrefHeight(42);
        loginButton.setDefaultButton(true);
        loginButton.setStyle(AppTheme.buttonPrimary());

        Hyperlink registerLink = new Hyperlink("Create account");
        registerLink.setStyle("-fx-text-fill: " + AppTheme.GREEN_DARK + "; -fx-font-weight: bold;");
        Label prompt = new Label("Don't have an account? ");
        prompt.setStyle("-fx-text-fill: " + AppTheme.MUTED + ";");
        TextFlow registerFlow = new TextFlow(prompt, registerLink);
        registerFlow.setMaxWidth(320);
        registerFlow.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);

        Label serverHint = new Label("Server: localhost:5000 (TCP)");
        serverHint.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 11px;");

        VBox form = new VBox(14,
                brand,
                subtitle,
                spacer(8),
                labeled("Phone number", phoneField),
                labeled("Password", passwordField),
                statusLabel,
                loginButton,
                registerFlow,
                serverHint
        );
        form.setAlignment(Pos.CENTER_LEFT);
        form.setPadding(new Insets(36));
        form.setMaxWidth(420);
        form.setStyle(AppTheme.CARD);

        // center wrapper
        VBox center = new VBox(form);
        center.setAlignment(Pos.CENTER);

        setPadding(new Insets(24));
        setStyle(AppTheme.APP_BG);
        getChildren().add(center);

        registerLink.setOnAction(e -> SceneNavigator.setRoot(new RegisterView(), "WhatsApp - Create account"));

        Runnable onStart = () -> {
            loginButton.setDisable(true);
            statusLabel.setStyle("-fx-text-fill: " + AppTheme.MUTED + "; -fx-font-size: 12px;");
            statusLabel.setText("Connecting...");
        };
        Runnable onFinally = () -> loginButton.setDisable(false);

        loginButton.setOnAction(e -> controller.login(
                phoneField.getText(),
                passwordField.getText(),
                onStart,
                onFinally,
                msg -> {
                    statusLabel.setStyle("-fx-text-fill: #D32F2F; -fx-font-size: 12px;");
                    statusLabel.setText(msg);
                }
        ));

        passwordField.setOnAction(e -> loginButton.fire());
    }

    private VBox labeled(String labelText, Control field) {
        Label label = new Label(labelText);
        label.setStyle("-fx-text-fill: " + AppTheme.TEXT + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        VBox box = new VBox(6, label, field);
        box.setMaxWidth(320);
        return box;
    }

    private Region spacer(double h) {
        Region r = new Region();
        r.setPrefHeight(h);
        return r;
    }
}
