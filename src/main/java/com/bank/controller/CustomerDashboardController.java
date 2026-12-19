package com.bank.controller;

import com.bank.model.Account;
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
import com.bank.util.MoneyUtil;
import com.bank.util.SessionManager;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Controller for the Customer Self-Service Dashboard.
 * Customers can access only their own profile, accounts, and transaction statements.
 */
public class CustomerDashboardController {

    @FXML private Label sidebarUserLabel;
    @FXML private Label headerTitleLabel;
    @FXML private Label headerInfoLabel;

    @FXML private Button navAccounts;
    @FXML private Button navStatements;
    @FXML private Button navProfile;
    @FXML private Button navNotifications;

    @FXML private VBox accountsPane;
    @FXML private VBox statementsPane;
    @FXML private VBox profilePane;

    // Accounts
    @FXML private Label customerNumberLabel;
    @FXML private Label accountCountLabel;
    @FXML private Label totalBalanceLabel;
    @FXML private TableView<Account> accountsTable;
    @FXML private TableColumn<Account, String> acctNumCol;
    @FXML private TableColumn<Account, String> acctTypeCol;
    @FXML private TableColumn<Account, BigDecimal> acctBalanceCol;
    @FXML private TableColumn<Account, String> acctStatusCol;
    @FXML private TableColumn<Account, LocalDateTime> acctCreatedCol;

    // Statements
    @FXML private TextField txSearchField;
    @FXML private ComboBox<String> txTypeFilter;
    @FXML private ComboBox<String> txStatusFilter;
    @FXML private DatePicker txStartDate;
    @FXML private DatePicker txEndDate;
    @FXML private Label statementSummaryLabel;
    @FXML private TableView<BankTransaction> transactionsTable;
    @FXML private TableColumn<BankTransaction, String> txRefCol;
    @FXML private TableColumn<BankTransaction, String> txTypeCol;
    @FXML private TableColumn<BankTransaction, String> txSourceCol;
    @FXML private TableColumn<BankTransaction, String> txDestCol;
    @FXML private TableColumn<BankTransaction, BigDecimal> txAmountCol;
    @FXML private TableColumn<BankTransaction, String> txStatusCol;
    @FXML private TableColumn<BankTransaction, String> txActorCol;
    @FXML private TableColumn<BankTransaction, LocalDateTime> txTimeCol;

    // Profile
    @FXML private Label profNumberLabel;
    @FXML private Label profNameLabel;
    @FXML private TextField profPhoneField;
    @FXML private TextField profEmailField;
    @FXML private TextField profAddressField;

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
            headerInfoLabel.setText("Customer Portal  |  Currency: " + currency);
        }
        FeatureDialogs.updateNotificationBadge(navNotifications, notificationService);
        txTypeFilter.setItems(FXCollections.observableArrayList("ALL", "DEPOSIT", "WITHDRAWAL", "TRANSFER"));
        txTypeFilter.setValue("ALL");
        txStatusFilter.setItems(FXCollections.observableArrayList("ALL", "SUCCESSFUL", "REVERSED", "FAILED"));
        txStatusFilter.setValue("ALL");

        acctNumCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountNumber()));
        acctTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountType().name()));
        acctBalanceCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getBalance()));
        TableFormatUtil.formatMoneyColumn(acctBalanceCol);
        acctStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(acctStatusCol);
        acctCreatedCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(acctCreatedCol);

        TableFormatUtil.configureTransactionColumns(
                txRefCol, txTypeCol, txSourceCol, txDestCol, txAmountCol, txStatusCol, txActorCol, txTimeCol);

        TableFormatUtil.polishTable(accountsTable, "You do not have any bank accounts yet.");
        TableFormatUtil.polishTable(transactionsTable, "No transactions match the current filter.");

        showAccounts();
    }

    private void switchPane(Node target, Button activeButton, String title) {
        for (Node pane : List.of(accountsPane, statementsPane, profilePane)) {
            boolean show = pane == target;
            pane.setVisible(show);
            pane.setManaged(show);
        }
        for (Button btn : List.of(navAccounts, navStatements, navProfile)) {
            btn.getStyleClass().remove("nav-button-active");
        }
        activeButton.getStyleClass().add("nav-button-active");
        headerTitleLabel.setText(title);
    }

    @FXML
    private void showAccounts() {
        switchPane(accountsPane, navAccounts, "My Bank Accounts");
        loadAccounts();
    }

    @FXML
    private void loadAccounts() {
        try {
            Customer own = customerService.getOwnProfile();
            List<Account> ownAccounts = accountService.getOwnAccounts();
            customerNumberLabel.setText(own.getCustomerNumber());
            accountCountLabel.setText(String.valueOf(ownAccounts.size()));

            BigDecimal total = ownAccounts.stream()
                    .map(Account::getBalance)
                    .reduce(MoneyUtil.ZERO, BigDecimal::add);
            totalBalanceLabel.setText(MoneyUtil.formatEtb(total));
            accountsTable.setItems(FXCollections.observableArrayList(ownAccounts));
        } catch (Exception ex) {
            UiUtil.showError("Load Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleViewSelectedAccountStatement() {
        Account selected = accountsTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            txSearchField.setText(selected.getAccountNumber());
        } else {
            txSearchField.clear();
        }
        showStatements();
    }

    @FXML
    private void showStatements() {
        switchPane(statementsPane, navStatements, "My Transaction History & Statements");
        searchTransactions();
    }

    @FXML
    private void searchTransactions() {
        try {
            TransactionType type = "ALL".equals(txTypeFilter.getValue())
                    ? null : TransactionType.valueOf(txTypeFilter.getValue());
            TransactionStatus status = "ALL".equals(txStatusFilter.getValue())
                    ? null : TransactionStatus.valueOf(txStatusFilter.getValue());
            List<BankTransaction> list = transactionService.searchTransactions(
                    txSearchField.getText(), type, status, txStartDate.getValue(), txEndDate.getValue());
            transactionsTable.setItems(FXCollections.observableArrayList(list));
            statementSummaryLabel.setText("Statement records matching filter: " + list.size() + " transaction(s)");
        } catch (Exception ex) {
            UiUtil.showError("Statement Load Failed", UiUtil.friendlyErrorMessage(ex));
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
    private void showProfile() {
        switchPane(profilePane, navProfile, "My Profile");
        try {
            Customer own = customerService.getOwnProfile();
            profNumberLabel.setText(own.getCustomerNumber());
            profNameLabel.setText(own.getFullName());
            profPhoneField.setText(own.getPhone());
            profEmailField.setText(own.getEmail() == null ? "" : own.getEmail());
            profAddressField.setText(own.getAddress());
        } catch (Exception ex) {
            UiUtil.showError("Profile Load Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleSaveProfile() {
        try {
            customerService.updateOwnProfile(
                    profPhoneField.getText(),
                    profEmailField.getText(),
                    profAddressField.getText()
            );
            UiUtil.showInfo("Profile Updated", "Your contact information has been saved.");
        } catch (Exception ex) {
            UiUtil.showError("Profile Update Failed", UiUtil.friendlyErrorMessage(ex));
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
