package com.bank.controller;

import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.BankTransaction;
import com.bank.model.Customer;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.service.AccountService;
import com.bank.service.AuthService;
import com.bank.service.CustomerService;
import com.bank.service.NotificationService;
import com.bank.service.SecureIdService;
import com.bank.service.SystemSettingsService;
import com.bank.service.TransactionService;
import com.bank.util.BusinessException;
import com.bank.util.MoneyUtil;
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Controller for the Bank Teller Dashboard.
 */
public class TellerDashboardController {

    @FXML private Label sidebarUserLabel;
    @FXML private Label headerTitleLabel;
    @FXML private Label headerInfoLabel;

    @FXML private Button navOverview;
    @FXML private Button navOperations;
    @FXML private Button navCustomersAccounts;
    @FXML private Button navHistory;
    @FXML private Button navNotifications;

    @FXML private VBox overviewPane;
    @FXML private VBox operationsPane;
    @FXML private SplitPane customersAccountsPane;
    @FXML private VBox historyPane;

    // Overview
    @FXML private Label statCustomersLabel;
    @FXML private Label statAccountsLabel;
    @FXML private Label statRecentTxLabel;
    @FXML private TableView<BankTransaction> overviewTxTable;
    @FXML private TableColumn<BankTransaction, String> ovTxRefCol;
    @FXML private TableColumn<BankTransaction, String> ovTxTypeCol;
    @FXML private TableColumn<BankTransaction, String> ovTxSourceCol;
    @FXML private TableColumn<BankTransaction, String> ovTxDestCol;
    @FXML private TableColumn<BankTransaction, BigDecimal> ovTxAmountCol;
    @FXML private TableColumn<BankTransaction, String> ovTxStatusCol;
    @FXML private TableColumn<BankTransaction, String> ovTxActorCol;
    @FXML private TableColumn<BankTransaction, LocalDateTime> ovTxTimeCol;

    // Counter Operations
    @FXML private TextField lookupAccountField;
    @FXML private Label lookupResultLabel;
    @FXML private TextField depositAccountField;
    @FXML private TextField depositAmountField;
    @FXML private TextField depositDescField;
    @FXML private TextField withdrawAccountField;
    @FXML private TextField withdrawAmountField;
    @FXML private TextField withdrawDescField;
    @FXML private TextField transferSourceField;
    @FXML private TextField transferDestField;
    @FXML private TextField transferAmountField;
    @FXML private TextField transferDescField;

    // Customers & Accounts
    @FXML private TextField customerSearchField;
    @FXML private TableView<Customer> customersTable;
    @FXML private TableColumn<Customer, String> custNumCol;
    @FXML private TableColumn<Customer, String> custNameCol;
    @FXML private TableColumn<Customer, String> custPhoneCol;
    @FXML private TableColumn<Customer, String> custEmailCol;
    @FXML private TableColumn<Customer, String> custStatusCol;

    @FXML private TextField accountSearchField;
    @FXML private ComboBox<String> accountStatusFilter;
    @FXML private TableView<Account> accountsTable;
    @FXML private TableColumn<Account, String> acctNumCol;
    @FXML private TableColumn<Account, String> acctCustCol;
    @FXML private TableColumn<Account, String> acctTypeCol;
    @FXML private TableColumn<Account, BigDecimal> acctBalanceCol;
    @FXML private TableColumn<Account, String> acctStatusCol;

    // History
    @FXML private TextField txSearchField;
    @FXML private ComboBox<String> txTypeFilter;
    @FXML private ComboBox<String> txStatusFilter;
    @FXML private DatePicker txStartDate;
    @FXML private DatePicker txEndDate;
    @FXML private TableView<BankTransaction> transactionsTable;
    @FXML private TableColumn<BankTransaction, String> txRefCol;
    @FXML private TableColumn<BankTransaction, String> txTypeCol;
    @FXML private TableColumn<BankTransaction, String> txSourceCol;
    @FXML private TableColumn<BankTransaction, String> txDestCol;
    @FXML private TableColumn<BankTransaction, BigDecimal> txAmountCol;
    @FXML private TableColumn<BankTransaction, String> txStatusCol;
    @FXML private TableColumn<BankTransaction, String> txActorCol;
    @FXML private TableColumn<BankTransaction, LocalDateTime> txTimeCol;

    private final AuthService authService = new AuthService();
    private final CustomerService customerService = new CustomerService();
    private final AccountService accountService = new AccountService();
    private final TransactionService transactionService = new TransactionService();
    private final NotificationService notificationService = new NotificationService();
    private final SecureIdService secureIdService = new SecureIdService();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    @FXML
    public void initialize() {
        User current = SessionManager.getCurrentUser();
        String currency = settingsService.getSettings().getCurrencyDisplay();
        if (current != null) {
            sidebarUserLabel.setText("Signed in: " + current.getUsername());
            headerInfoLabel.setText("Role: " + current.getRole().getDisplayName() + "  |  Currency: " + currency);
        }
        setupFilters();
        setupTables();
        FeatureDialogs.updateNotificationBadge(navNotifications, notificationService);
        showOverview();
    }

    private void setupFilters() {
        accountStatusFilter.setItems(FXCollections.observableArrayList("ALL", "ACTIVE", "INACTIVE", "SUSPENDED", "CLOSED"));
        accountStatusFilter.setValue("ALL");
        txTypeFilter.setItems(FXCollections.observableArrayList("ALL", "DEPOSIT", "WITHDRAWAL", "TRANSFER"));
        txTypeFilter.setValue("ALL");
        txStatusFilter.setItems(FXCollections.observableArrayList("ALL", "SUCCESSFUL", "REVERSED", "FAILED"));
        txStatusFilter.setValue("ALL");
    }

    private void setupTables() {
        TableFormatUtil.configureTransactionColumns(
                ovTxRefCol, ovTxTypeCol, ovTxSourceCol, ovTxDestCol, ovTxAmountCol, ovTxStatusCol, ovTxActorCol, ovTxTimeCol);
        TableFormatUtil.configureTransactionColumns(
                txRefCol, txTypeCol, txSourceCol, txDestCol, txAmountCol, txStatusCol, txActorCol, txTimeCol);

        custNumCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getCustomerNumber()));
        custNameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFullName()));
        custPhoneCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPhone()));
        custEmailCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEmail() == null ? "-" : d.getValue().getEmail()));
        custStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(custStatusCol);

        acctNumCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountNumber()));
        acctCustCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCustomerNumber() + " - " + d.getValue().getCustomerName()));
        acctTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountType().name()));
        acctBalanceCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getBalance()));
        TableFormatUtil.formatMoneyColumn(acctBalanceCol);
        acctStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(acctStatusCol);

        TableFormatUtil.polishTable(overviewTxTable, "No recent branch transactions.");
        TableFormatUtil.polishTable(customersTable, "No customers match the search criteria.");
        TableFormatUtil.polishTable(accountsTable, "No accounts match the current filter.");
        TableFormatUtil.polishTable(transactionsTable, "No transactions match the current filter.");
    }

    private void switchPane(Node target, Button activeButton, String title) {
        for (Node pane : List.of(overviewPane, operationsPane, customersAccountsPane, historyPane)) {
            boolean show = pane == target;
            pane.setVisible(show);
            pane.setManaged(show);
        }
        for (Button btn : List.of(navOverview, navOperations, navCustomersAccounts, navHistory)) {
            btn.getStyleClass().remove("nav-button-active");
        }
        activeButton.getStyleClass().add("nav-button-active");
        headerTitleLabel.setText(title);
    }

    @FXML
    private void showOverview() {
        switchPane(overviewPane, navOverview, "Teller Overview");
        refreshOverview();
    }

    @FXML
    private void refreshOverview() {
        try {
            statCustomersLabel.setText(String.valueOf(customerService.countActiveCustomers()));
            statAccountsLabel.setText(String.valueOf(accountService.countAccountsByStatus(AccountStatus.ACTIVE)));
            List<BankTransaction> recent = transactionService.searchTransactions(null, null, null, null, null);
            List<BankTransaction> top = recent.subList(0, Math.min(20, recent.size()));
            statRecentTxLabel.setText(String.valueOf(top.size()));
            overviewTxTable.setItems(FXCollections.observableArrayList(top));
        } catch (Exception ex) {
            UiUtil.showError("Refresh Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void showOperations() {
        switchPane(operationsPane, navOperations, "Counter Operations (Deposit / Withdrawal / Transfer)");
    }

    @FXML
    private void handleLookupAccount() {
        try {
            Account acct = accountService.findByAccountNumber(lookupAccountField.getText());
            lookupResultLabel.getStyleClass().removeAll("status-error", "status-success");
            lookupResultLabel.getStyleClass().add("status-success");
            lookupResultLabel.setText(acct.getCustomerName() + " | " + acct.getAccountType()
                    + " | Status: " + acct.getStatus() + " | Balance: " + MoneyUtil.formatEtb(acct.getBalance()));
        } catch (Exception ex) {
            lookupResultLabel.getStyleClass().removeAll("status-error", "status-success");
            lookupResultLabel.getStyleClass().add("status-error");
            lookupResultLabel.setText(UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleDeposit() {
        try {
            String acctNum = ValidationUtil.requireNonBlank(depositAccountField.getText(), "Destination account number");
            BigDecimal amount = MoneyUtil.parsePositive(depositAmountField.getText());
            if (!UiUtil.confirm("Confirm Deposit",
                    "Deposit " + MoneyUtil.formatEtb(amount) + " into account " + acctNum + "?")) {
                return;
            }
            BankTransaction tx = transactionService.deposit(acctNum, amount, depositDescField.getText());
            clearDepositForm();
            UiUtil.showDepositReceipt(tx);
        } catch (Exception ex) {
            UiUtil.showError("Deposit Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void clearDepositForm() {
        depositAccountField.clear();
        depositAmountField.clear();
        depositDescField.clear();
    }

    @FXML
    private void handleWithdraw() {
        try {
            String acctNum = ValidationUtil.requireNonBlank(withdrawAccountField.getText(), "Source account number");
            BigDecimal amount = MoneyUtil.parsePositive(withdrawAmountField.getText());
            if (!UiUtil.confirm("Confirm Withdrawal",
                    "Withdraw " + MoneyUtil.formatEtb(amount) + " from account " + acctNum + "?")) {
                return;
            }
            BankTransaction tx = transactionService.withdraw(acctNum, amount, withdrawDescField.getText());
            clearWithdrawForm();
            UiUtil.showTransactionReceipt(tx);
        } catch (Exception ex) {
            UiUtil.showError("Withdrawal Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void clearWithdrawForm() {
        withdrawAccountField.clear();
        withdrawAmountField.clear();
        withdrawDescField.clear();
    }

    @FXML
    private void handleTransfer() {
        try {
            String src = ValidationUtil.requireNonBlank(transferSourceField.getText(), "Source account number");
            String dest = ValidationUtil.requireNonBlank(transferDestField.getText(), "Destination account number");
            if (src.equals(dest)) {
                throw new BusinessException("Source and destination accounts must be different.");
            }
            BigDecimal amount = MoneyUtil.parsePositive(transferAmountField.getText());
            if (!UiUtil.confirm("Confirm Atomic Transfer",
                    "Transfer " + MoneyUtil.formatEtb(amount) + "\nFrom: " + src + "\nTo: " + dest + "?")) {
                return;
            }
            BankTransaction tx = transactionService.transfer(src, dest, amount, transferDescField.getText());
            clearTransferForm();
            UiUtil.showTransactionReceipt(tx);
        } catch (Exception ex) {
            UiUtil.showError("Transfer Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void clearTransferForm() {
        transferSourceField.clear();
        transferDestField.clear();
        transferAmountField.clear();
        transferDescField.clear();
    }

    @FXML
    private void showCustomersAccounts() {
        switchPane(customersAccountsPane, navCustomersAccounts, "Customer & Account Directory");
        searchCustomers();
        searchAccounts();
    }

    @FXML
    private void searchCustomers() {
        try {
            customersTable.setItems(FXCollections.observableArrayList(
                    customerService.searchCustomers(customerSearchField.getText())));
        } catch (Exception ex) {
            UiUtil.showError("Customer Search Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleRegisterCustomer() {
        if (StaffAccountDialogs.showCreateCustomerDialog(customerService)) {
            searchCustomers();
        }
    }

    @FXML
    private void handleEditCustomer() {
        Customer selected = customersTable.getSelectionModel().getSelectedItem();
        if (StaffAccountDialogs.showEditCustomerDialog(customerService, selected, false)) {
            searchCustomers();
        }
    }

    @FXML
    private void handleOpenAccount() {
        Customer selected = customersTable.getSelectionModel().getSelectedItem();
        if (StaffAccountDialogs.showOpenAccountDialog(accountService, selected)) {
            searchAccounts();
        }
    }

    @FXML
    private void searchAccounts() {
        try {
            AccountStatus status = "ALL".equals(accountStatusFilter.getValue())
                    ? null : AccountStatus.valueOf(accountStatusFilter.getValue());
            accountsTable.setItems(FXCollections.observableArrayList(
                    accountService.searchAccounts(accountSearchField.getText(), status)));
        } catch (Exception ex) {
            UiUtil.showError("Account Search Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleUseSelectedAccount() {
        Account selected = accountsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select an account row first.");
            return;
        }
        lookupAccountField.setText(selected.getAccountNumber());
        depositAccountField.setText(selected.getAccountNumber());
        withdrawAccountField.setText(selected.getAccountNumber());
        transferSourceField.setText(selected.getAccountNumber());
        showOperations();
        handleLookupAccount();
    }

    @FXML
    private void showHistory() {
        switchPane(historyPane, navHistory, "Transaction History & Receipts");
        searchTransactions();
    }

    @FXML
    private void searchTransactions() {
        try {
            TransactionType type = "ALL".equals(txTypeFilter.getValue())
                    ? null : TransactionType.valueOf(txTypeFilter.getValue());
            TransactionStatus status = "ALL".equals(txStatusFilter.getValue())
                    ? null : TransactionStatus.valueOf(txStatusFilter.getValue());
            transactionsTable.setItems(FXCollections.observableArrayList(
                    transactionService.searchTransactions(
                            txSearchField.getText(), type, status, txStartDate.getValue(), txEndDate.getValue())));
        } catch (Exception ex) {
            UiUtil.showError("Search Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleClearTransactionFilters() {
        TableFormatUtil.resetTransactionFilterControls(
                txSearchField, txTypeFilter, txStatusFilter, txStartDate, txEndDate);
        searchTransactions();
    }

    @FXML
    private void handleViewReceipt() {
        BankTransaction selected = transactionsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a transaction row to view its receipt.");
            return;
        }
        UiUtil.showTransactionReceipt(selected);
    }

    @FXML
    private void handleReverseTransaction() {
        BankTransaction selected = transactionsTable.getSelectionModel().getSelectedItem();
        if (StaffAccountDialogs.showReverseTransactionDialog(transactionService, selected)) {
            searchTransactions();
        }
    }

    @FXML
    private void handleOpenNotifications() {
        FeatureDialogs.showNotificationCenter(notificationService, false, navNotifications);
    }

    @FXML
    private void handleManageSecureId() {
        FeatureDialogs.showSecureIdManagementDialog(secureIdService);
    }

    @FXML
    private void handleChangePassword() {
        UiUtil.showChangePasswordDialog(authService);
    }

    @FXML
    private void handleLogout() {
        authService.logout();
        SceneNavigator.showLogin();
    }
}
