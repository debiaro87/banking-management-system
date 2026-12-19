package com.bank.controller;

import com.bank.model.BiometricEnrollment;
import com.bank.model.BiometricStatus;
import com.bank.model.Notification;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.service.NotificationService;
import com.bank.service.SecureIdService;
import com.bank.util.SessionManager;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Separator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Shared interactive dialogs for the Notification Center and BMS SecureID (Simulated Biometric Auth).
 */
public final class FeatureDialogs {

    private FeatureDialogs() {
    }

    public static void updateNotificationBadge(Button navButton, NotificationService notificationService) {
        if (navButton == null) {
            return;
        }
        try {
            long unread = notificationService.getOwnUnreadCount();
            navButton.setText(unread > 0 ? "Notifications (" + unread + ")" : "Notifications");
        } catch (Exception ignored) {
            navButton.setText("Notifications");
        }
    }

    public static void showNotificationCenter(NotificationService notificationService,
                                              boolean allowAdminAnnouncement,
                                              Button badgeButton) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Notification Center");
        dialog.setHeaderText("Your Account & Security Notifications");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox root = new VBox(12);
        root.setPadding(new Insets(12));
        root.setPrefSize(780, allowAdminAnnouncement ? 560 : 440);

        CheckBox unreadOnlyCheck = new CheckBox("Show Unread Only");
        Button markReadBtn = new Button("Mark Selected Read");
        markReadBtn.getStyleClass().add("btn-secondary");
        Button markAllBtn = new Button("Mark All Read");
        markAllBtn.getStyleClass().add("btn-primary");
        Button refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("btn-secondary");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(8, unreadOnlyCheck, refreshBtn, spacer, markReadBtn, markAllBtn);

        TableView<Notification> table = new TableView<>();
        VBox.setVgrow(table, Priority.ALWAYS);

        TableColumn<Notification, LocalDateTime> timeCol = new TableColumn<>("Time");
        timeCol.setPrefWidth(145);
        timeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(timeCol);

        TableColumn<Notification, String> catCol = new TableColumn<>("Category");
        catCol.setPrefWidth(125);
        catCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCategory()));

        TableColumn<Notification, String> titleCol = new TableColumn<>("Title");
        titleCol.setPrefWidth(155);
        titleCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTitle()));

        TableColumn<Notification, String> msgCol = new TableColumn<>("Message");
        msgCol.setPrefWidth(250);
        msgCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getMessage()));

        TableColumn<Notification, String> statusCol = new TableColumn<>("Status");
        statusCol.setPrefWidth(88);
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().isRead() ? "Read" : "UNREAD"));
        TableFormatUtil.formatStatusBadgeColumn(statusCol);

        table.getColumns().addAll(List.of(timeCol, catCol, titleCol, msgCol, statusCol));
        TableFormatUtil.polishTable(table, "No notifications to display.");

        Runnable reload = () -> {
            try {
                table.setItems(FXCollections.observableArrayList(
                        notificationService.getOwnNotifications(unreadOnlyCheck.isSelected())));
                updateNotificationBadge(badgeButton, notificationService);
            } catch (Exception ex) {
                UiUtil.showError("Load Notifications Failed", UiUtil.friendlyErrorMessage(ex));
            }
        };

        unreadOnlyCheck.setOnAction(e -> reload.run());
        refreshBtn.setOnAction(e -> reload.run());
        markReadBtn.setOnAction(e -> {
            Notification sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                UiUtil.showError("No Selection", "Select a notification first.");
                return;
            }
            try {
                notificationService.markAsRead(sel.getId());
                reload.run();
            } catch (Exception ex) {
                UiUtil.showError("Action Failed", UiUtil.friendlyErrorMessage(ex));
            }
        });
        markAllBtn.setOnAction(e -> {
            try {
                notificationService.markAllAsRead();
                reload.run();
            } catch (Exception ex) {
                UiUtil.showError("Action Failed", UiUtil.friendlyErrorMessage(ex));
            }
        });

        root.getChildren().addAll(toolbar, table);

        if (allowAdminAnnouncement) {
            Separator sep = new Separator();
            Label annLabel = new Label("Broadcast Administrative Announcement");
            annLabel.getStyleClass().add("card-title");

            ComboBox<String> roleTarget = new ComboBox<>(
                    FXCollections.observableArrayList("ALL_ACTIVE_USERS", "CUSTOMER", "TELLER", "MANAGER", "ADMIN"));
            roleTarget.setValue("ALL_ACTIVE_USERS");
            TextField titleField = new TextField();
            titleField.setPromptText("Announcement title");
            HBox.setHgrow(titleField, Priority.ALWAYS);

            TextArea msgArea = new TextArea();
            msgArea.setPromptText("Announcement message...");
            msgArea.setPrefRowCount(2);

            Button sendBtn = new Button("Send Announcement");
            sendBtn.getStyleClass().add("btn-primary");
            sendBtn.setOnAction(e -> {
                try {
                    Role role = "ALL_ACTIVE_USERS".equals(roleTarget.getValue())
                            ? null : Role.valueOf(roleTarget.getValue());
                    int sent = notificationService.sendAnnouncement(role, titleField.getText(), msgArea.getText());
                    UiUtil.showInfo("Announcement Sent", "Delivered notification to " + sent + " active user(s).");
                    titleField.clear();
                    msgArea.clear();
                    reload.run();
                } catch (Exception ex) {
                    UiUtil.showError("Announcement Failed", UiUtil.friendlyErrorMessage(ex));
                }
            });

            HBox annTop = new HBox(8, roleTarget, titleField, sendBtn);
            root.getChildren().addAll(sep, annLabel, annTop, msgArea);
        }

        reload.run();
        dialog.getDialogPane().setContent(root);
        UiUtil.applyTheme(dialog);
        dialog.showAndWait();
        updateNotificationBadge(badgeButton, notificationService);
    }

    public static void showSecureIdManagementDialog(SecureIdService secureIdService) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("BMS SecureID (Simulated Biometric Demo)");
        dialog.setHeaderText("Manage Simulated Fingerprint Enrollment");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox root = new VBox(12);
        root.setPadding(new Insets(14));
        root.setPrefWidth(480);

        Label disclaimer = new Label(
                "Note: BMS SecureID is a software simulation for academic demonstration. "
                        + "It does not capture real fingerprint images or replace your password.");
        disclaimer.setWrapText(true);
        disclaimer.getStyleClass().add("muted-text");

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("card-title");

        TextField labelField = new TextField("Primary Demo Finger");
        labelField.setPromptText("Enrollment label");

        Button enrollBtn = new Button("Enroll Simulated Fingerprint");
        enrollBtn.getStyleClass().add("btn-primary");
        Button disableBtn = new Button("Disable Enrollment");
        disableBtn.getStyleClass().add("btn-danger");

        Runnable refreshStatus = () -> {
            try {
                Optional<BiometricEnrollment> opt = secureIdService.getCurrentUserEnrollment();
                if (opt.isEmpty()) {
                    statusLabel.setText("Status: Not Enrolled");
                    enrollBtn.setDisable(false);
                    disableBtn.setDisable(true);
                } else {
                    BiometricEnrollment b = opt.get();
                    statusLabel.setText("Status: " + b.getStatus() + " | Label: " + b.getEnrolledLabel());
                    enrollBtn.setDisable(b.getStatus() == BiometricStatus.ACTIVE);
                    disableBtn.setDisable(b.getStatus() != BiometricStatus.ACTIVE);
                }
            } catch (Exception ex) {
                statusLabel.setText("Could not load status: " + UiUtil.friendlyErrorMessage(ex));
            }
        };

        enrollBtn.setOnAction(e -> {
            try {
                String token = secureIdService.enrollCurrentUser(labelField.getText());
                refreshStatus.run();
                UiUtil.showInfo("BMS SecureID Enrolled",
                        "Simulated fingerprint enrolled successfully for '"
                                + SessionManager.getCurrentUser().getUsername() + "'.\n"
                                + "Simulated Token Reference: " + token.substring(0, Math.min(18, token.length())) + "...");
            } catch (Exception ex) {
                UiUtil.showError("Enrollment Failed", UiUtil.friendlyErrorMessage(ex));
            }
        });

        disableBtn.setOnAction(e -> {
            if (!UiUtil.confirm("Disable BMS SecureID", "Disable simulated fingerprint login for your account?")) {
                return;
            }
            try {
                secureIdService.disableCurrentUserEnrollment();
                refreshStatus.run();
                UiUtil.showInfo("BMS SecureID Disabled", "Simulated fingerprint login has been disabled.");
            } catch (Exception ex) {
                UiUtil.showError("Disable Failed", UiUtil.friendlyErrorMessage(ex));
            }
        });

        HBox actions = new HBox(10, enrollBtn, disableBtn);
        root.getChildren().addAll(disclaimer, statusLabel, new Label("Enrollment Label:"), labelField, actions);
        refreshStatus.run();

        dialog.getDialogPane().setContent(root);
        UiUtil.applyTheme(dialog);
        dialog.showAndWait();
    }

    public static void showSecureIdLoginDialog(String initialUsername,
                                               SecureIdService secureIdService,
                                               Consumer<User> onSuccess,
                                               Consumer<String> onError) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("BMS SecureID — Fingerprint Login (Demo)");
        dialog.setHeaderText("Simulated Biometric Authentication (Software Demo)");

        ButtonType closeType = ButtonType.CANCEL;
        dialog.getDialogPane().getButtonTypes().add(closeType);

        VBox root = new VBox(12);
        root.setPadding(new Insets(14));
        root.setPrefWidth(430);

        Label info = new Label(
                "Software simulation only (not real fingerprint hardware). "
                        + "Enter your username, select the simulated scan outcome, and start scan.");
        info.setWrapText(true);
        info.getStyleClass().add("muted-text");

        TextField userField = new TextField(initialUsername == null ? "" : initialUsername.trim());
        userField.setPromptText("Username to authenticate");

        ToggleGroup outcomeGroup = new ToggleGroup();
        RadioButton matchRadio = new RadioButton("Simulate Matching Fingerprint Scan");
        matchRadio.setToggleGroup(outcomeGroup);
        matchRadio.setSelected(true);
        RadioButton mismatchRadio = new RadioButton("Simulate Mismatched / Failed Scan");
        mismatchRadio.setToggleGroup(outcomeGroup);

        ProgressBar progressBar = new ProgressBar(0.0);
        progressBar.setMaxWidth(Double.MAX_VALUE);
        Label scanStatus = new Label("Ready to scan.");

        Button scanBtn = new Button("Start Simulated Scan");
        scanBtn.getStyleClass().add("btn-primary");

        scanBtn.setOnAction(e -> {
            String targetUsername = userField.getText();
            if (targetUsername == null || targetUsername.trim().isEmpty()) {
                scanStatus.setText("Enter your username before scanning.");
                return;
            }
            scanBtn.setDisable(true);
            scanStatus.setText("Scanning simulated fingerprint sensor...");
            progressBar.setProgress(0.0);

            Timeline scanTimeline = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(progressBar.progressProperty(), 0.0)),
                    new KeyFrame(Duration.millis(950), new KeyValue(progressBar.progressProperty(), 1.0))
            );
            scanTimeline.setOnFinished(ev -> {
                try {
                    User authenticated = secureIdService.authenticateWithSimulatedScan(
                            targetUsername, matchRadio.isSelected());
                    dialog.setResult(ButtonType.OK);
                    dialog.close();
                    onSuccess.accept(authenticated);
                } catch (Exception ex) {
                    String msg = UiUtil.friendlyErrorMessage(ex);
                    scanStatus.setText(msg);
                    progressBar.setProgress(0.0);
                    scanBtn.setDisable(false);
                    onError.accept(msg);
                }
            });
            scanTimeline.play();
        });

        root.getChildren().addAll(
                info,
                new Label("Username*:"), userField,
                matchRadio, mismatchRadio,
                progressBar, scanStatus,
                new HBox(10, scanBtn)
        );
        dialog.getDialogPane().setContent(root);
        UiUtil.applyTheme(dialog);
        dialog.showAndWait();
    }
}
