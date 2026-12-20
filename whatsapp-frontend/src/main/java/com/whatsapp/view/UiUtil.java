package com.whatsapp.view;

import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class UiUtil {
    private UiUtil() {}

    public static void info(String title, String message) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        a.setHeaderText(null);
        a.setTitle(title);
        a.showAndWait();
    }

    public static void error(String title, String message) {
        Alert a = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        a.setHeaderText(null);
        a.setTitle(title);
        a.showAndWait();
    }

    public static boolean confirm(String title, String message) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText(null);
        a.setTitle(title);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ButtonType.OK;
    }

    public static <T> void runAsync(Supplier<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override protected T call() { return work.get(); }
        };
        task.setOnSucceeded(e -> { if (onSuccess != null) onSuccess.accept(task.getValue()); });
        task.setOnFailed(e -> { if (onError != null) onError.accept(task.getException()); });
        Thread t = new Thread(task, "ui-bg-task");
        t.setDaemon(true);
        t.start();
    }

    public static HBox statusBadge(boolean online) {
        Circle dot = new Circle(5, online ? Color.web("#25D366") : Color.web("#9AA0A6"));
        Label label = new Label(online ? "Online" : "Offline");
        label.setStyle("-fx-text-fill: " + (online ? "#128C7E" : "#667781") + "; -fx-font-size: 12px;");
        HBox box = new HBox(6, dot, label);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    public static String safe(String s) { return s == null ? "" : s; }
}
