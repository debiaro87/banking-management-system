package com.bank.controller;

import com.bank.model.Account;
import com.bank.model.AccountType;
import com.bank.model.BankTransaction;
import com.bank.model.Customer;
import com.bank.model.CustomerStatus;
import com.bank.service.AccountService;
import com.bank.service.CustomerService;
import com.bank.service.TransactionService;
import com.bank.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Shared staff dialogs for customer registration/editing, account opening, and transaction reversals.
 */
public final class StaffAccountDialogs {

    private StaffAccountDialogs() {
    }

    public static boolean showCreateCustomerDialog(CustomerService customerService) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Register Customer");
        dialog.setHeaderText("Enter customer details (portal login fields are optional)");

        ButtonType saveBtn = new ButtonType("Save Customer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField nameField = new TextField();
        TextField phoneField = new TextField();
        phoneField.setPromptText("+2519...");
        TextField emailField = new TextField();
        emailField.setPromptText("Optional");
        TextField addressField = new TextField();
        TextField usernameField = new TextField();
        usernameField.setPromptText("Optional portal username");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Optional portal password");

        grid.add(new Label("Full Name*:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Phone*:"), 0, 1);
        grid.add(phoneField, 1, 1);
        grid.add(new Label("Email:"), 0, 2);
        grid.add(emailField, 1, 2);
        grid.add(new Label("Address*:"), 0, 3);
        grid.add(addressField, 1, 3);
        grid.add(new Label("Portal Username:"), 0, 4);
        grid.add(usernameField, 1, 4);
        grid.add(new Label("Portal Password:"), 0, 5);
        grid.add(passwordField, 1, 5);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == saveBtn) {
            try {
                Customer created = customerService.createCustomer(
                        nameField.getText(),
                        phoneField.getText(),
                        emailField.getText(),
                        addressField.getText(),
                        usernameField.getText(),
                        passwordField.getText()
                );
                UiUtil.showInfo("Customer Created",
                        "Registered " + created.getFullName() + " (" + created.getCustomerNumber() + ").");
                return true;
            } catch (Exception ex) {
                UiUtil.showError("Customer Creation Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
        return false;
    }

    public static boolean showEditCustomerDialog(CustomerService customerService, Customer existing, boolean allowStatusEdit) {
        if (existing == null) {
            UiUtil.showError("No Selection", "Please select a customer row first.");
            return false;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Customer");
        dialog.setHeaderText("Updating " + existing.getCustomerNumber());

        ButtonType saveBtn = new ButtonType("Update", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField nameField = new TextField(existing.getFullName());
        TextField phoneField = new TextField(existing.getPhone());
        TextField emailField = new TextField(existing.getEmail() == null ? "" : existing.getEmail());
        TextField addressField = new TextField(existing.getAddress());
        ComboBox<CustomerStatus> statusCombo = new ComboBox<>();
        statusCombo.getItems().addAll(CustomerStatus.values());
        statusCombo.setValue(existing.getStatus());
        statusCombo.setDisable(!allowStatusEdit);

        grid.add(new Label("Full Name*:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Phone*:"), 0, 1);
        grid.add(phoneField, 1, 1);
        grid.add(new Label("Email:"), 0, 2);
        grid.add(emailField, 1, 2);
        grid.add(new Label("Address*:"), 0, 3);
        grid.add(addressField, 1, 3);
        grid.add(new Label("Status:"), 0, 4);
        grid.add(statusCombo, 1, 4);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == saveBtn) {
            try {
                customerService.updateCustomer(
                        existing.getId(),
                        nameField.getText(),
                        phoneField.getText(),
                        emailField.getText(),
                        addressField.getText(),
                        allowStatusEdit ? statusCombo.getValue() : existing.getStatus()
                );
                UiUtil.showInfo("Customer Updated", "Customer profile updated successfully.");
                return true;
            } catch (Exception ex) {
                UiUtil.showError("Update Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
        return false;
    }

    public static boolean showOpenAccountDialog(AccountService accountService, Customer customer) {
        if (customer == null) {
            UiUtil.showError("No Selection", "Select a customer to open an account for.");
            return false;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Open Bank Account");
        dialog.setHeaderText("Open account for " + customer.getFullName() + " (" + customer.getCustomerNumber() + ")");

        ButtonType openBtn = new ButtonType("Open Account", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(openBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<AccountType> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll(AccountType.values());
        typeCombo.setValue(AccountType.SAVINGS);

        TextField initialDepositField = new TextField("0.00");
        initialDepositField.setPromptText("0.00");

        grid.add(new Label("Account Type:"), 0, 0);
        grid.add(typeCombo, 1, 0);
        grid.add(new Label("Opening Deposit (ETB):"), 0, 1);
        grid.add(initialDepositField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == openBtn) {
            try {
                BigDecimal initial = initialDepositField.getText().trim().isEmpty()
                        ? MoneyUtil.ZERO
                        : MoneyUtil.parse(initialDepositField.getText());
                Account created = accountService.openAccount(customer.getId(), typeCombo.getValue(), initial);
                UiUtil.showInfo("Account Opened",
                        "Opened " + created.getAccountType() + " account " + created.getAccountNumber()
                                + "\nInitial Balance: " + MoneyUtil.formatEtb(created.getBalance()));
                return true;
            } catch (Exception ex) {
                UiUtil.showError("Open Account Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
        return false;
    }

    public static boolean showReverseTransactionDialog(TransactionService transactionService, BankTransaction selected) {
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a transaction to reverse.");
            return false;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reverse Transaction");
        dialog.setHeaderText("Reverse " + selected.getReferenceNumber() + " (" + MoneyUtil.formatEtb(selected.getAmount()) + ")");

        ButtonType reverseBtn = new ButtonType("Confirm Reversal", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(reverseBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField reasonField = new TextField();
        reasonField.setPromptText("Reason for reversal");
        grid.add(new Label("Reason:"), 0, 0);
        grid.add(reasonField, 1, 0);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == reverseBtn) {
            try {
                BankTransaction comp = transactionService.reverseTransaction(selected.getId(), reasonField.getText());
                UiUtil.showInfo("Reversal Completed",
                        "Original transaction marked REVERSED.\nCompensating reference: " + comp.getReferenceNumber());
                UiUtil.showTransactionReceipt(comp);
                return true;
            } catch (Exception ex) {
                UiUtil.showError("Reversal Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
        return false;
    }
}
