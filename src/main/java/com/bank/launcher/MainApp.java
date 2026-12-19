package com.bank.launcher;

import com.bank.controller.SceneNavigator;
import com.bank.util.AppLogger;
import javafx.application.Application;
import javafx.stage.Stage;

import java.util.logging.Logger;

/**
 * Main JavaFX Application class. Initializes logging, primary stage, and displays the login view.
 */
public class MainApp extends Application {

    private static final Logger LOG = AppLogger.getLogger(MainApp.class);
    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        primaryStage.setTitle("Banking Management System (ETB)");
        primaryStage.setMinWidth(1080);
        primaryStage.setMinHeight(700);
        SceneNavigator.showLogin();
        LOG.info("JavaFX application started on login screen.");
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    public static void main(String[] args) {
        AppLogger.init();
        launch(args);
    }
}
