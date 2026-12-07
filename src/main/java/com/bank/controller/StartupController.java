package com.bank.controller;

import com.bank.util.DatabaseConnection;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Controls startup.fxml: runs the database connection test and shows the result. */
public class StartupController {

    @FXML
    private Label statusLabel;
    @FXML
    private Button testButton;

    /** Called automatically by JavaFX after the FXML fields have been filled in. */
    @FXML
    private void initialize() {
        testConnection();
    }

    @FXML
    private void testConnection() {
        testButton.setDisable(true);
        showStatus("Testing database connection...", "status-pending");

        // Connecting can take several seconds, so it runs on a background thread
        // to keep the window responsive.
        Task<DatabaseConnection.Status> task = new Task<>() {
            @Override
            protected DatabaseConnection.Status call() {
                return DatabaseConnection.test();
            }
        };
        task.setOnSucceeded(event -> {
            DatabaseConnection.Status status = task.getValue();
            showStatus(status.message(), status.connected() ? "status-success" : "status-error");
            testButton.setDisable(false);
        });
        task.setOnFailed(event -> {
            showStatus("The connection test failed unexpectedly.", "status-error");
            testButton.setDisable(false);
        });

        Thread thread = new Thread(task, "db-connection-test");
        thread.setDaemon(true);
        thread.start();
    }

    private void showStatus(String message, String styleClass) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().removeAll("status-pending", "status-success", "status-error");
        statusLabel.getStyleClass().add(styleClass);
    }
}
