package com.bank.controller;

import com.bank.launcher.MainApp;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.service.AuthService;
import com.bank.service.SystemSettingsService;
import com.bank.util.AppLogger;
import com.bank.util.SessionManager;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.EventHandler;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Central FXML screen navigator with inactivity session monitoring.
 */
public final class SceneNavigator {

    private static final Logger LOG = AppLogger.getLogger(SceneNavigator.class);
    private static final String STYLESHEET = "/css/styles.css";

    private static Timeline inactivityMonitor;
    private static EventHandler<InputEvent> activityFilter;

    private SceneNavigator() {
    }

    public static void showLogin() {
        stopInactivityMonitor();
        String appName = loadAppNameSafely();
        loadScene("/fxml/login.fxml", appName + " - Sign In", false);
    }

    public static void showDashboardForRole(Role role) {
        String appName = loadAppNameSafely();
        switch (role) {
            case ADMIN -> loadScene("/fxml/admin_dashboard.fxml", appName + " - Administrator", true);
            case TELLER -> loadScene("/fxml/teller_dashboard.fxml", appName + " - Bank Teller", true);
            case CUSTOMER -> loadScene("/fxml/customer_dashboard.fxml", appName + " - Customer Portal", true);
            case MANAGER -> loadScene("/fxml/manager_dashboard.fxml", appName + " - Bank Manager", true);
        }
    }

    private static String loadAppNameSafely() {
        try {
            SystemSettings s = new SystemSettingsService().getSettings();
            return s.getAppName();
        } catch (Exception ex) {
            LOG.log(Level.WARNING, "Could not load system settings for title; using default.", ex);
            return "Banking Management System";
        }
    }

    private static void loadScene(String fxmlPath, String title, boolean monitorSession) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(SceneNavigator.class.getResource(fxmlPath)));
            Parent root = loader.load();
            Stage stage = MainApp.getPrimaryStage();

            Scene currentScene = stage.getScene();
            if (currentScene == null) {
                Scene scene = new Scene(root, 1240, 780);
                scene.getStylesheets().add(Objects.requireNonNull(SceneNavigator.class.getResource(STYLESHEET)).toExternalForm());
                stage.setScene(scene);
                currentScene = scene;
            } else {
                currentScene.setRoot(root);
                if (currentScene.getStylesheets().isEmpty()) {
                    currentScene.getStylesheets().add(
                            Objects.requireNonNull(SceneNavigator.class.getResource(STYLESHEET)).toExternalForm());
                }
            }
            stage.setTitle(title);
            stage.show();

            if (monitorSession) {
                startInactivityMonitor(currentScene);
            } else {
                stopInactivityMonitor();
            }
        } catch (IOException ex) {
            LOG.log(Level.SEVERE, "Failed to load FXML view: " + fxmlPath, ex);
            UiUtil.showError("Navigation Error", "Could not load screen: " + fxmlPath);
        }
    }

    private static void startInactivityMonitor(Scene scene) {
        stopInactivityMonitor();
        activityFilter = event -> SessionManager.touch();
        scene.addEventFilter(InputEvent.ANY, activityFilter);

        inactivityMonitor = new Timeline(new KeyFrame(Duration.seconds(10), e -> {
            if (SessionManager.getCurrentUser() != null && SessionManager.isSessionExpired()) {
                stopInactivityMonitor();
                try {
                    new AuthService().logout(true);
                } catch (Exception ex) {
                    LOG.log(Level.WARNING, "Error recording timeout logout", ex);
                    SessionManager.logout();
                }
                showLogin();
                UiUtil.showInfo("Session Expired",
                        "Your session timed out due to inactivity. Please sign in again.");
            }
        }));
        inactivityMonitor.setCycleCount(Timeline.INDEFINITE);
        inactivityMonitor.play();
    }

    private static void stopInactivityMonitor() {
        if (inactivityMonitor != null) {
            inactivityMonitor.stop();
            inactivityMonitor = null;
        }
        Stage stage = MainApp.getPrimaryStage();
        if (stage != null && stage.getScene() != null && activityFilter != null) {
            stage.getScene().removeEventFilter(InputEvent.ANY, activityFilter);
        }
        activityFilter = null;
    }
}
