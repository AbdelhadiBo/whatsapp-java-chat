package com.whatsapp;

import com.whatsapp.view.LoginView;
import com.whatsapp.view.SceneNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) {
        LoginView loginView = new LoginView();
        SceneNavigator.init(stage, loginView, 1100, 700);
        stage.setTitle("WhatsApp - Login");
        stage.setMinWidth(980);
        stage.setMinHeight(640);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
