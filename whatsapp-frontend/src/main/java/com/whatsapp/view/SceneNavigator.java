package com.whatsapp.view;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Centralized scene navigation. Keeps a single Scene and swaps roots.
 */
public final class SceneNavigator {
    private static Stage stage;
    private static Scene scene;

    private SceneNavigator() {}

    public static void init(Stage primaryStage, Parent initialRoot, double width, double height) {
        stage = primaryStage;
        scene = new Scene(initialRoot, width, height);
        stage.setScene(scene);
    }

    public static void setRoot(Parent root, String title) {
        if (scene == null || stage == null) {
            throw new IllegalStateException("SceneNavigator not initialized");
        }
        scene.setRoot(root);
        if (title != null) stage.setTitle(title);
        stage.sizeToScene(); // harmless; min sizes keep it usable
        // restore to a reasonable size if sizeToScene shrinks too much
        if (stage.getWidth() < 900) stage.setWidth(1100);
        if (stage.getHeight() < 600) stage.setHeight(700);
        stage.centerOnScreen();
    }

    public static Stage getStage() { return stage; }
    public static Scene getScene() { return scene; }
}
