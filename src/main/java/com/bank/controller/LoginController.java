package com.bank.controller;

import com.bank.model.Customer;
import com.bank.model.SystemSettings;
import com.bank.model.User;
import com.bank.service.AuthService;
import com.bank.service.SecureIdService;
import com.bank.service.SystemSettingsService;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.shape.SVGPath;

import java.util.Optional;

/**
 * Controller for the login screen, customer self-registration, and BMS SecureID demo login.
 */
public class LoginController {

    private static final String ICON_EYE_OPEN =
            "M12 5C7 5 2.73 8.11 1 12c1.73 3.89 6 7 11 7s9.27-3.11 11-7c-1.73-3.89-6-7-11-7z"
                    + "m0 11.5a4.5 4.5 0 1 1 0-9 4.5 4.5 0 0 1 0 9z"
                    + "m0-7a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z";
    private static final String ICON_EYE_CLOSED =
            "M12 7a5 5 0 0 1 5 5c0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75"
                    + "-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7z"
                    + "M2 4.27l2.28 2.28.46.46A11.8 11.8 0 0 0 1 12c1.73 4.39 6 7.5 11 7.5"
                    + " 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27z"
                    + "M7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3"
                    + " .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53"
                    + "-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2z"
                    + "m4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z";

    @FXML private Label bankTitleLabel;
    @FXML private Label bankSubtitleLabel;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordVisibleField;
    @FXML private ToggleButton togglePasswordButton;
    @FXML private SVGPath togglePasswordIcon;
    @FXML private Label messageLabel;

    private final AuthService authService = new AuthService();
    private final SecureIdService secureIdService = new SecureIdService();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    @FXML
    public void initialize() {
        messageLabel.setText("");
        passwordField.setOnAction(e -> handleLogin());
        if (passwordVisibleField != null) {
            passwordVisibleField.textProperty().bindBidirectional(passwordField.textProperty());
            passwordVisibleField.setOnAction(e -> handleLogin());
        }
        if (togglePasswordButton != null) {
            togglePasswordButton.setTooltip(new Tooltip("Show password"));
        }
        try {
            SystemSettings settings = settingsService.getSettings();
            bankTitleLabel.setText(settings.getBankName());
            bankSubtitleLabel.setText(settings.getAppName() + " v" + settings.getAppVersion()
                    + " (" + settings.getCurrencyDisplay() + ")");
        } catch (Exception ignored) {
        }
    }

    @FXML
    private void handleTogglePasswordVisibility() {
        boolean show = togglePasswordButton.isSelected();
        int caret = show ? passwordField.getCaretPosition() : passwordVisibleField.getCaretPosition();

        passwordVisibleField.setVisible(show);
        passwordVisibleField.setManaged(show);
        passwordField.setVisible(!show);
        passwordField.setManaged(!show);

        togglePasswordIcon.setContent(show ? ICON_EYE_CLOSED : ICON_EYE_OPEN);
        togglePasswordButton.setTooltip(new Tooltip(show ? "Hide password" : "Show password"));

        if (show) {
            passwordVisibleField.requestFocus();
            passwordVisibleField.positionCaret(caret);
        } else {
            passwordField.requestFocus();
            passwordField.positionCaret(caret);
        }
    }

    @FXML
    private void handleLogin() {
        messageLabel.getStyleClass().removeAll("status-error", "status-success");
        try {
            User user = authService.login(usernameField.getText(), passwordField.getText());
            passwordField.clear();
            SceneNavigator.showDashboardForRole(user.getRole());
        } catch (Exception ex) {
            messageLabel.getStyleClass().add("status-error");
            messageLabel.setText(UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleFingerprintDemoLogin() {
        messageLabel.getStyleClass().removeAll("status-error", "status-success");
        FeatureDialogs.showSecureIdLoginDialog(
                usernameField.getText(),
                secureIdService,
                user -> {
                    passwordField.clear();
                    SceneNavigator.showDashboardForRole(user.getRole());
                },
                err -> {
                    messageLabel.getStyleClass().add("status-error");
                    messageLabel.setText(err);
                }
        );
    }

    @FXML
    private void handleRegisterCustomer() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Customer Self-Registration");
        dialog.setHeaderText("Create a new customer portal profile");

        ButtonType registerBtn = new ButtonType("Register", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(registerBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField fullNameField = new TextField();
        fullNameField.setPromptText("Full name");
        TextField phoneField = new TextField();
        phoneField.setPromptText("+251911223344");
        TextField emailField = new TextField();
        emailField.setPromptText("Optional email");
        TextField addressField = new TextField();
        addressField.setPromptText("City / Sub-city");
        TextField regUserField = new TextField();
        regUserField.setPromptText("4-50 characters");
        PasswordField regPassField = new PasswordField();
        regPassField.setPromptText("Meets password policy");

        grid.add(new Label("Full Name*:"), 0, 0);
        grid.add(fullNameField, 1, 0);
        grid.add(new Label("Phone*:"), 0, 1);
        grid.add(phoneField, 1, 1);
        grid.add(new Label("Email:"), 0, 2);
        grid.add(emailField, 1, 2);
        grid.add(new Label("Address*:"), 0, 3);
        grid.add(addressField, 1, 3);
        grid.add(new Label("Username*:"), 0, 4);
        grid.add(regUserField, 1, 4);
        grid.add(new Label("Password*:"), 0, 5);
        grid.add(regPassField, 1, 5);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == registerBtn) {
            try {
                Customer customer = authService.registerCustomer(
                        regUserField.getText(),
                        regPassField.getText(),
                        fullNameField.getText(),
                        phoneField.getText(),
                        emailField.getText(),
                        addressField.getText()
                );
                messageLabel.getStyleClass().removeAll("status-error", "status-success");
                messageLabel.getStyleClass().add("status-success");
                messageLabel.setText("Registered successfully (" + customer.getCustomerNumber()
                        + "). You may now sign in.");
                usernameField.setText(regUserField.getText().trim());
                passwordField.clear();
            } catch (Exception ex) {
                UiUtil.showError("Registration Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
    }
}
