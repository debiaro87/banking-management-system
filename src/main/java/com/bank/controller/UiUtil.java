package com.bank.controller;

import com.bank.dao.DaoException;
import com.bank.model.BankTransaction;
import com.bank.service.AuthService;
import com.bank.util.AppLogger;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Shared JavaFX dialog helpers for alerts, confirmations, password changes, and receipts.
 */
public final class UiUtil {

    private static final Logger LOG = AppLogger.getLogger(UiUtil.class);
    private static final String STYLESHEET = "/css/styles.css";
    public static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private UiUtil() {
    }

    /**
     * Applies the application stylesheet to any Dialog or Alert so modal windows match the theme.
     */
    public static void applyTheme(Dialog<?> dialog) {
        if (dialog == null || dialog.getDialogPane() == null) {
            return;
        }
        DialogPane pane = dialog.getDialogPane();
        String cssUrl = Objects.requireNonNull(UiUtil.class.getResource(STYLESHEET)).toExternalForm();
        if (!pane.getStylesheets().contains(cssUrl)) {
            pane.getStylesheets().add(cssUrl);
        }
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert);
        alert.showAndWait();
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert);
        alert.showAndWait();
    }

    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    /**
     * Converts domain/DAO exceptions into user-friendly messages without exposing credentials or stack traces.
     */
    public static String friendlyErrorMessage(Throwable ex) {
        if (ex instanceof BusinessException || ex instanceof AuthorizationException) {
            return ex.getMessage();
        }
        if (ex instanceof DaoException) {
            LOG.log(Level.WARNING, "Database error: " + ex.getMessage(), ex);
            return "A database error occurred. Verify MySQL is running and check your configuration.";
        }
        if (ex instanceof IllegalStateException) {
            LOG.log(Level.WARNING, "Configuration/state error: " + ex.getMessage(), ex);
            return ex.getMessage();
        }
        LOG.log(Level.SEVERE, "Unexpected error", ex);
        return "An unexpected error occurred. Please try again.";
    }

    public static void showChangePasswordDialog(AuthService authService) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Change Password");
        dialog.setHeaderText("Update your account password");

        ButtonType saveButton = new ButtonType("Update Password", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        PasswordField currentField = new PasswordField();
        currentField.setPromptText("Current password");
        PasswordField newField = new PasswordField();
        newField.setPromptText("At least 8 chars, letters + digits");
        PasswordField confirmField = new PasswordField();
        confirmField.setPromptText("Confirm new password");

        grid.add(new Label("Current Password:"), 0, 0);
        grid.add(currentField, 1, 0);
        grid.add(new Label("New Password:"), 0, 1);
        grid.add(newField, 1, 1);
        grid.add(new Label("Confirm Password:"), 0, 2);
        grid.add(confirmField, 1, 2);

        dialog.getDialogPane().setContent(grid);
        applyTheme(dialog);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == saveButton) {
            try {
                if (!newField.getText().equals(confirmField.getText())) {
                    showError("Validation Error", "New password and confirmation do not match.");
                    return;
                }
                authService.changePassword(currentField.getText(), newField.getText());
                showInfo("Password Updated", "Your password has been updated securely.");
            } catch (Exception ex) {
                showError("Password Change Failed", friendlyErrorMessage(ex));
            }
        }
    }

    public static void showDepositReceipt(BankTransaction tx) {
        showTransactionReceipt(tx);
    }

    public static void showTransactionReceipt(BankTransaction tx) {
        if (tx == null) {
            return;
        }
        showReceiptDialog(tx, formatTransactionReceipt(tx));
    }

    public static String formatDepositReceipt(BankTransaction tx) {
        return formatTransactionReceipt(tx);
    }

    public static String formatTransactionReceipt(BankTransaction tx) {
        return buildReceiptText(tx);
    }

    private static String buildReceiptText(BankTransaction tx) {
        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("       BANKING MANAGEMENT SYSTEM        \n");
        sb.append("          TRANSACTION RECEIPT           \n");
        sb.append("========================================\n");
        sb.append("Reference : ").append(tx.getReferenceNumber()).append("\n");
        sb.append("Type      : ").append(tx.getTransactionType()).append("\n");
        sb.append("Status    : ").append(tx.getStatus()).append("\n");
        sb.append("Amount    : ").append(MoneyUtil.formatEtb(tx.getAmount())).append("\n");
        if (tx.getSourceAccountNumber() != null) {
            boolean isTransfer = tx.getDestinationAccountNumber() != null;
            if (tx.getSourceAccountOwnerName() != null) {
                sb.append(isTransfer ? "From Owner: " : "Owner     : ")
                  .append(tx.getSourceAccountOwnerName()).append("\n");
            }
            sb.append("From Acct : ").append(MoneyUtil.maskAccountNumber(tx.getSourceAccountNumber()))
              .append(" (").append(tx.getSourceAccountNumber()).append(")\n");
            if (tx.getSourceAccountType() != null) {
                sb.append(isTransfer ? "From Type : " : "Acct Type : ")
                  .append(tx.getSourceAccountType()).append("\n");
            }
        }
        if (tx.getDestinationAccountNumber() != null) {
            boolean isTransfer = tx.getSourceAccountNumber() != null;
            if (tx.getDestinationAccountOwnerName() != null) {
                sb.append(isTransfer ? "To Owner  : " : "Owner     : ")
                  .append(tx.getDestinationAccountOwnerName()).append("\n");
            }
            sb.append("To Acct   : ").append(MoneyUtil.maskAccountNumber(tx.getDestinationAccountNumber()))
              .append(" (").append(tx.getDestinationAccountNumber()).append(")\n");
            if (tx.getDestinationAccountType() != null) {
                sb.append(isTransfer ? "To Type   : " : "Acct Type : ")
                  .append(tx.getDestinationAccountType()).append("\n");
            }
        }
        sb.append("Operator  : ").append(tx.getPerformedByUsername() != null ? tx.getPerformedByUsername() : tx.getPerformedBy()).append("\n");
        sb.append("Date/Time : ").append(tx.getCreatedAt() != null ? tx.getCreatedAt().format(DATE_TIME_FMT) : "-").append("\n");
        if (tx.getDescription() != null) {
            sb.append("Details   : ").append(tx.getDescription()).append("\n");
        }
        if (tx.getReversalOfTransactionId() != null) {
            sb.append("ReversalOf: TX #").append(tx.getReversalOfTransactionId()).append("\n");
        }
        sb.append("========================================");
        return sb.toString();
    }

    private static void showReceiptDialog(BankTransaction tx, String receiptText) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Transaction Receipt");
        alert.setHeaderText("Reference: " + tx.getReferenceNumber());
        TextArea area = new TextArea(receiptText);
        area.setEditable(false);
        area.setWrapText(true);
        area.getStyleClass().add("receipt-area");
        area.setPrefSize(450, 310);
        VBox box = new VBox(area);
        box.setPadding(new Insets(4, 0, 0, 0));
        alert.getDialogPane().setContent(box);
        applyTheme(alert);
        alert.showAndWait();
    }
}
