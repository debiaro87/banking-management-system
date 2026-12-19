package com.bank.controller;

import com.bank.launcher.MainApp;
import com.bank.model.Account;
import com.bank.model.AccountStatus;
import com.bank.model.AuditLog;
import com.bank.model.BackupRecord;
import com.bank.model.BackupType;
import com.bank.model.BackupValidationResult;
import com.bank.model.BankTransaction;
import com.bank.model.Customer;
import com.bank.model.LoginHistoryEntry;
import com.bank.model.LoginResult;
import com.bank.model.Role;
import com.bank.model.SystemSettings;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.service.AccountService;
import com.bank.service.AuditLogService;
import com.bank.service.AuthService;
import com.bank.service.BackupService;
import com.bank.service.CustomerService;
import com.bank.service.LoginHistoryService;
import com.bank.service.NotificationService;
import com.bank.service.ReportService;
import com.bank.service.SecureIdService;
import com.bank.service.SystemSettingsService;
import com.bank.service.TransactionService;
import com.bank.service.UserService;
import com.bank.util.BusinessException;
import com.bank.util.MoneyUtil;
import com.bank.util.SessionManager;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Controller for the Administrator Dashboard.
 */
public class AdminDashboardController {

    @FXML private Label sidebarUserLabel;
    @FXML private Label headerTitleLabel;
    @FXML private Label headerInfoLabel;

    @FXML private Button navOverview;
    @FXML private Button navUsers;
    @FXML private Button navCustomersAccounts;
    @FXML private Button navTransactions;
    @FXML private Button navAudit;
    @FXML private Button navLoginHistory;
    @FXML private Button navSettings;
    @FXML private Button navBackup;
    @FXML private Button navNotifications;

    @FXML private VBox overviewPane;
    @FXML private VBox usersPane;
    @FXML private SplitPane customersAccountsPane;
    @FXML private VBox transactionsPane;
    @FXML private VBox auditPane;
    @FXML private VBox loginHistoryPane;
    @FXML private ScrollPane settingsPane;
    @FXML private SplitPane backupPane;

    // Overview
    @FXML private Label statUsersLabel;
    @FXML private Label statCustomersLabel;
    @FXML private Label statAccountsLabel;
    @FXML private Label statBalanceLabel;
    @FXML private TableView<AuditLog> overviewAuditTable;
    @FXML private TableColumn<AuditLog, LocalDateTime> ovAuditTimeCol;
    @FXML private TableColumn<AuditLog, String> ovAuditUserCol;
    @FXML private TableColumn<AuditLog, String> ovAuditActionCol;
    @FXML private TableColumn<AuditLog, String> ovAuditEntityCol;
    @FXML private TableColumn<AuditLog, String> ovAuditDetailsCol;

    // Users
    @FXML private TextField userSearchField;
    @FXML private ComboBox<String> userRoleFilter;
    @FXML private ComboBox<String> userStatusFilter;
    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, Long> userIdCol;
    @FXML private TableColumn<User, String> userUsernameCol;
    @FXML private TableColumn<User, String> userRoleCol;
    @FXML private TableColumn<User, String> userStatusCol;
    @FXML private TableColumn<User, LocalDateTime> userCreatedCol;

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
    @FXML private ComboBox<AccountStatus> targetAccountStatusCombo;
    @FXML private TableView<Account> accountsTable;
    @FXML private TableColumn<Account, String> acctNumCol;
    @FXML private TableColumn<Account, String> acctCustCol;
    @FXML private TableColumn<Account, String> acctTypeCol;
    @FXML private TableColumn<Account, BigDecimal> acctBalanceCol;
    @FXML private TableColumn<Account, String> acctStatusCol;

    // Transactions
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

    // Audit Logs
    @FXML private TextField auditSearchField;
    @FXML private ComboBox<String> auditEntityFilter;
    @FXML private DatePicker auditStartDate;
    @FXML private DatePicker auditEndDate;
    @FXML private TableView<AuditLog> auditTable;
    @FXML private TableColumn<AuditLog, LocalDateTime> auditTimeCol;
    @FXML private TableColumn<AuditLog, String> auditUserCol;
    @FXML private TableColumn<AuditLog, String> auditActionCol;
    @FXML private TableColumn<AuditLog, String> auditEntityCol;
    @FXML private TableColumn<AuditLog, String> auditEntityIdCol;
    @FXML private TableColumn<AuditLog, String> auditDetailsCol;

    // Login History
    @FXML private TextField loginSearchField;
    @FXML private ComboBox<String> loginResultFilter;
    @FXML private DatePicker loginStartDate;
    @FXML private DatePicker loginEndDate;
    @FXML private TableView<LoginHistoryEntry> loginHistoryTable;
    @FXML private TableColumn<LoginHistoryEntry, LocalDateTime> lhLoginTimeCol;
    @FXML private TableColumn<LoginHistoryEntry, String> lhUsernameCol;
    @FXML private TableColumn<LoginHistoryEntry, String> lhMethodCol;
    @FXML private TableColumn<LoginHistoryEntry, String> lhResultCol;
    @FXML private TableColumn<LoginHistoryEntry, String> lhReasonCol;
    @FXML private TableColumn<LoginHistoryEntry, LocalDateTime> lhLogoutTimeCol;
    @FXML private TableColumn<LoginHistoryEntry, String> lhLogoutReasonCol;

    // System Settings
    @FXML private TextField setBankNameField;
    @FXML private TextField setBankContactField;
    @FXML private TextField setBankAddressField;
    @FXML private TextField setAppNameField;
    @FXML private TextField setAppVersionField;
    @FXML private TextField setCurrencyField;
    @FXML private TextField setMinDepositField;
    @FXML private TextField setMaxDepositField;
    @FXML private TextField setMinWithdrawalField;
    @FXML private TextField setMaxWithdrawalField;
    @FXML private TextField setMinTransferField;
    @FXML private TextField setMaxTransferField;
    @FXML private TextField setSessionTimeoutField;
    @FXML private TextField setMinPasswordLenField;
    @FXML private TextField setMaxLoginAttemptsField;
    @FXML private CheckBox setRequireSpecialCheck;

    // Backup & Recovery
    @FXML private Label backupDirLabel;
    @FXML private TableView<Path> backupFilesTable;
    @FXML private TableColumn<Path, String> bfNameCol;
    @FXML private TableColumn<Path, String> bfPathCol;
    @FXML private TableView<BackupRecord> backupHistoryTable;
    @FXML private TableColumn<BackupRecord, LocalDateTime> bhTimeCol;
    @FXML private TableColumn<BackupRecord, String> bhTypeCol;
    @FXML private TableColumn<BackupRecord, String> bhStatusCol;
    @FXML private TableColumn<BackupRecord, String> bhFileCol;
    @FXML private TableColumn<BackupRecord, String> bhUserCol;
    @FXML private TableColumn<BackupRecord, String> bhDetailsCol;

    private final AuthService authService = new AuthService();
    private final UserService userService = new UserService();
    private final CustomerService customerService = new CustomerService();
    private final AccountService accountService = new AccountService();
    private final TransactionService transactionService = new TransactionService();
    private final ReportService reportService = new ReportService();
    private final AuditLogService auditLogService = new AuditLogService();
    private final SystemSettingsService settingsService = new SystemSettingsService();
    private final LoginHistoryService loginHistoryService = new LoginHistoryService();
    private final NotificationService notificationService = new NotificationService();
    private final BackupService backupService = new BackupService();
    private final SecureIdService secureIdService = new SecureIdService();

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
        userRoleFilter.setItems(FXCollections.observableArrayList("ALL", "ADMIN", "TELLER", "MANAGER", "CUSTOMER"));
        userRoleFilter.setValue("ALL");
        userStatusFilter.setItems(FXCollections.observableArrayList("ALL", "ACTIVE", "INACTIVE"));
        userStatusFilter.setValue("ALL");

        accountStatusFilter.setItems(FXCollections.observableArrayList("ALL", "ACTIVE", "INACTIVE", "SUSPENDED", "CLOSED"));
        accountStatusFilter.setValue("ALL");
        targetAccountStatusCombo.setItems(FXCollections.observableArrayList(AccountStatus.values()));
        targetAccountStatusCombo.setValue(AccountStatus.ACTIVE);

        txTypeFilter.setItems(FXCollections.observableArrayList("ALL", "DEPOSIT", "WITHDRAWAL", "TRANSFER"));
        txTypeFilter.setValue("ALL");
        txStatusFilter.setItems(FXCollections.observableArrayList("ALL", "SUCCESSFUL", "REVERSED", "FAILED"));
        txStatusFilter.setValue("ALL");

        auditEntityFilter.setItems(FXCollections.observableArrayList(
                "ALL", "USER", "CUSTOMER", "ACCOUNT", "TRANSACTION", "SYSTEM_SETTINGS", "BACKUP", "BIOMETRIC", "NOTIFICATION"));
        auditEntityFilter.setValue("ALL");

        loginResultFilter.setItems(FXCollections.observableArrayList("ALL", "SUCCESS", "FAILED", "BLOCKED"));
        loginResultFilter.setValue("ALL");
    }

    private void setupTables() {
        ovAuditTimeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(ovAuditTimeCol);
        ovAuditUserCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getUsername() == null ? "SYSTEM" : d.getValue().getUsername()));
        ovAuditActionCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAction()));
        ovAuditEntityCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getEntityType()));
        ovAuditDetailsCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDetails()));

        userIdCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getId()));
        userUsernameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUsername()));
        userRoleCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getRole().name()));
        userStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(userStatusCol);
        userCreatedCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(userCreatedCol);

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

        TableFormatUtil.configureTransactionColumns(
                txRefCol, txTypeCol, txSourceCol, txDestCol, txAmountCol, txStatusCol, txActorCol, txTimeCol);

        auditTimeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(auditTimeCol);
        auditUserCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getUsername() == null ? "SYSTEM" : d.getValue().getUsername()));
        auditActionCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAction()));
        auditEntityCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getEntityType()));
        auditEntityIdCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEntityId() == null ? "-" : String.valueOf(d.getValue().getEntityId())));
        auditDetailsCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDetails()));

        lhLoginTimeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getLoginAt()));
        TableFormatUtil.formatDateTimeColumn(lhLoginTimeCol);
        lhUsernameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUsername()));
        lhMethodCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAuthMethod() == null ? "PASSWORD" : d.getValue().getAuthMethod().name()));
        lhResultCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getLoginResult().name()));
        TableFormatUtil.formatStatusBadgeColumn(lhResultCol);
        lhReasonCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFailureReason() == null ? "-" : d.getValue().getFailureReason()));
        lhLogoutTimeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getLogoutAt()));
        TableFormatUtil.formatDateTimeColumn(lhLogoutTimeCol);
        lhLogoutReasonCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getLogoutReason() == null ? "-" : d.getValue().getLogoutReason()));

        bfNameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFileName().toString()));
        bfPathCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().toAbsolutePath().toString()));

        bhTimeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(bhTimeCol);
        bhTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getBackupType().name()));
        bhStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(bhStatusCol);
        bhFileCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFileName()));
        bhUserCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getPerformedByUsername() == null ? "-" : d.getValue().getPerformedByUsername()));
        bhDetailsCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDetails()));

        TableFormatUtil.polishTable(overviewAuditTable, "No recent audit activity found.");
        TableFormatUtil.polishTable(usersTable, "No users match the current filter.");
        TableFormatUtil.polishTable(customersTable, "No customers match the search criteria.");
        TableFormatUtil.polishTable(accountsTable, "No bank accounts match the current filter.");
        TableFormatUtil.polishTable(transactionsTable, "No transactions match the current filter.");
        TableFormatUtil.polishTable(auditTable, "No audit logs match the current filter.");
        TableFormatUtil.polishTable(loginHistoryTable, "No login history records match the filter.");
        TableFormatUtil.polishTable(backupFilesTable, "No backup files found in the backup folder.");
        TableFormatUtil.polishTable(backupHistoryTable, "No backup or recovery operations recorded yet.");
    }

    private void switchPane(Node target, Button activeButton, String title) {
        for (Node pane : List.of(overviewPane, usersPane, customersAccountsPane, transactionsPane,
                auditPane, loginHistoryPane, settingsPane, backupPane)) {
            boolean show = pane == target;
            pane.setVisible(show);
            pane.setManaged(show);
        }
        for (Button btn : List.of(navOverview, navUsers, navCustomersAccounts, navTransactions,
                navAudit, navLoginHistory, navSettings, navBackup)) {
            btn.getStyleClass().remove("nav-button-active");
        }
        activeButton.getStyleClass().add("nav-button-active");
        headerTitleLabel.setText(title);
    }

    @FXML
    private void showOverview() {
        switchPane(overviewPane, navOverview, "Administrator Overview");
        refreshOverview();
    }

    @FXML
    private void refreshOverview() {
        try {
            statUsersLabel.setText(String.valueOf(userService.countAllUsers()));
            statCustomersLabel.setText(String.valueOf(reportService.getTotalCustomers()));
            statAccountsLabel.setText(String.valueOf(reportService.getTotalAccounts()));
            statBalanceLabel.setText(MoneyUtil.formatEtb(reportService.getTotalSystemBalance()));
            List<AuditLog> logs = auditLogService.searchAuditLogs(null, null, null, null);
            overviewAuditTable.setItems(FXCollections.observableArrayList(logs.subList(0, Math.min(20, logs.size()))));
        } catch (Exception ex) {
            UiUtil.showError("Refresh Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void showUsers() {
        switchPane(usersPane, navUsers, "User & Staff Management");
        searchUsers();
    }

    @FXML
    private void searchUsers() {
        try {
            Role role = "ALL".equals(userRoleFilter.getValue()) ? null : Role.valueOf(userRoleFilter.getValue());
            UserStatus status = "ALL".equals(userStatusFilter.getValue()) ? null : UserStatus.valueOf(userStatusFilter.getValue());
            usersTable.setItems(FXCollections.observableArrayList(
                    userService.searchUsers(userSearchField.getText(), role, status)));
        } catch (Exception ex) {
            UiUtil.showError("User Search Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleCreateUser() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create Staff / System User");
        dialog.setHeaderText("Enter new user credentials");

        ButtonType createBtn = new ButtonType("Create User", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(createBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField usernameField = new TextField();
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Min 8 chars, letter + digit");
        ComboBox<Role> roleBox = new ComboBox<>(FXCollections.observableArrayList(Role.ADMIN, Role.TELLER, Role.MANAGER));
        roleBox.setValue(Role.TELLER);
        ComboBox<UserStatus> statusBox = new ComboBox<>(FXCollections.observableArrayList(UserStatus.values()));
        statusBox.setValue(UserStatus.ACTIVE);

        grid.add(new Label("Username*:"), 0, 0);
        grid.add(usernameField, 1, 0);
        grid.add(new Label("Password*:"), 0, 1);
        grid.add(passwordField, 1, 1);
        grid.add(new Label("Role*:"), 0, 2);
        grid.add(roleBox, 1, 2);
        grid.add(new Label("Status*:"), 0, 3);
        grid.add(statusBox, 1, 3);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == createBtn) {
            try {
                User created = userService.createUser(
                        usernameField.getText(), passwordField.getText(), roleBox.getValue(), statusBox.getValue());
                UiUtil.showInfo("User Created", "Created user '" + created.getUsername() + "' (" + created.getRole() + ").");
                searchUsers();
            } catch (Exception ex) {
                UiUtil.showError("Create User Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
    }

    @FXML
    private void handleUpdateUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a user row to update.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Update User");
        dialog.setHeaderText("Updating user: " + selected.getUsername());

        ButtonType saveBtn = new ButtonType("Save Changes", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<Role> roleBox = new ComboBox<>(FXCollections.observableArrayList(Role.values()));
        roleBox.setValue(selected.getRole());
        ComboBox<UserStatus> statusBox = new ComboBox<>(FXCollections.observableArrayList(UserStatus.values()));
        statusBox.setValue(selected.getStatus());

        grid.add(new Label("Role:"), 0, 0);
        grid.add(roleBox, 1, 0);
        grid.add(new Label("Status:"), 0, 1);
        grid.add(statusBox, 1, 1);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == saveBtn) {
            try {
                userService.updateUserRoleAndStatus(selected.getId(), roleBox.getValue(), statusBox.getValue());
                UiUtil.showInfo("User Updated", "Updated '" + selected.getUsername() + "'.");
                searchUsers();
            } catch (Exception ex) {
                UiUtil.showError("Update User Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
    }

    @FXML
    private void handleResetUserPassword() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a user row to reset their password.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reset User Password");
        dialog.setHeaderText("Set new password for: " + selected.getUsername());

        ButtonType resetBtn = new ButtonType("Reset Password", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(resetBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        PasswordField newPassField = new PasswordField();
        newPassField.setPromptText("Min 8 chars, letter + digit");
        grid.add(new Label("New Password:"), 0, 0);
        grid.add(newPassField, 1, 0);

        dialog.getDialogPane().setContent(grid);
        UiUtil.applyTheme(dialog);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == resetBtn) {
            try {
                userService.resetUserPassword(selected.getId(), newPassField.getText());
                UiUtil.showInfo("Password Reset", "Password reset successfully for '" + selected.getUsername() + "'.");
            } catch (Exception ex) {
                UiUtil.showError("Password Reset Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
    }

    @FXML
    private void showCustomersAccounts() {
        switchPane(customersAccountsPane, navCustomersAccounts, "Customers & Bank Accounts");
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
        if (StaffAccountDialogs.showEditCustomerDialog(customerService, selected, true)) {
            searchCustomers();
        }
    }

    @FXML
    private void handleOpenAccountForSelected() {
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
    private void handleChangeAccountStatus() {
        Account selected = accountsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a bank account row first.");
            return;
        }
        AccountStatus targetStatus = targetAccountStatusCombo.getValue();
        if (UiUtil.confirm("Confirm Status Change",
                "Change account " + selected.getAccountNumber() + " status from "
                        + selected.getStatus() + " to " + targetStatus + "?")) {
            try {
                accountService.updateAccountStatus(selected.getId(), targetStatus);
                UiUtil.showInfo("Status Updated", "Account status updated to " + targetStatus + ".");
                searchAccounts();
            } catch (Exception ex) {
                UiUtil.showError("Status Update Failed", UiUtil.friendlyErrorMessage(ex));
            }
        }
    }

    @FXML
    private void showTransactions() {
        switchPane(transactionsPane, navTransactions, "Transaction Records");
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
            UiUtil.showError("Transaction Search Failed", UiUtil.friendlyErrorMessage(ex));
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
    private void showAuditLogs() {
        switchPane(auditPane, navAudit, "System Audit Logs");
        searchAuditLogs();
    }

    @FXML
    private void searchAuditLogs() {
        try {
            auditTable.setItems(FXCollections.observableArrayList(
                    auditLogService.searchAuditLogs(
                            auditSearchField.getText(),
                            auditEntityFilter.getValue(),
                            auditStartDate.getValue(),
                            auditEndDate.getValue())));
        } catch (Exception ex) {
            UiUtil.showError("Audit Log Search Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void showLoginHistory() {
        switchPane(loginHistoryPane, navLoginHistory, "Login & Session History");
        searchLoginHistory();
    }

    @FXML
    private void searchLoginHistory() {
        try {
            LoginResult res = "ALL".equals(loginResultFilter.getValue())
                    ? null : LoginResult.valueOf(loginResultFilter.getValue());
            loginHistoryTable.setItems(FXCollections.observableArrayList(
                    loginHistoryService.searchLoginHistory(
                            loginSearchField.getText(), res, loginStartDate.getValue(), loginEndDate.getValue())));
        } catch (Exception ex) {
            UiUtil.showError("Login History Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleClearLoginHistoryFilters() {
        loginSearchField.clear();
        loginResultFilter.setValue("ALL");
        loginStartDate.setValue(null);
        loginEndDate.setValue(null);
        searchLoginHistory();
    }

    @FXML
    private void showSettings() {
        switchPane(settingsPane, navSettings, "System Settings & Policies");
        loadSettingsForm();
    }

    @FXML
    private void loadSettingsForm() {
        try {
            SystemSettings s = settingsService.reload();
            setBankNameField.setText(s.getBankName());
            setBankContactField.setText(s.getBankContact());
            setBankAddressField.setText(s.getBankAddress());
            setAppNameField.setText(s.getAppName());
            setAppVersionField.setText(s.getAppVersion());
            setCurrencyField.setText(s.getCurrencyDisplay());
            setMinDepositField.setText(s.getMinDeposit().toPlainString());
            setMaxDepositField.setText(s.getMaxDeposit().toPlainString());
            setMinWithdrawalField.setText(s.getMinWithdrawal().toPlainString());
            setMaxWithdrawalField.setText(s.getMaxWithdrawal().toPlainString());
            setMinTransferField.setText(s.getMinTransfer().toPlainString());
            setMaxTransferField.setText(s.getMaxTransfer().toPlainString());
            setSessionTimeoutField.setText(String.valueOf(s.getSessionTimeoutMinutes()));
            setMinPasswordLenField.setText(String.valueOf(s.getPasswordMinLength()));
            setMaxLoginAttemptsField.setText(String.valueOf(s.getMaxLoginAttempts()));
            setRequireSpecialCheck.setSelected(s.isPasswordRequireSpecial());
        } catch (Exception ex) {
            UiUtil.showError("Load Settings Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleSaveSettings() {
        try {
            SystemSettings candidate = new SystemSettings();
            candidate.setBankName(setBankNameField.getText());
            candidate.setBankContact(setBankContactField.getText());
            candidate.setBankAddress(setBankAddressField.getText());
            candidate.setAppName(setAppNameField.getText());
            candidate.setAppVersion(setAppVersionField.getText());
            candidate.setCurrencyDisplay(setCurrencyField.getText());
            candidate.setMinDeposit(MoneyUtil.parse(setMinDepositField.getText()));
            candidate.setMaxDeposit(MoneyUtil.parse(setMaxDepositField.getText()));
            candidate.setMinWithdrawal(MoneyUtil.parse(setMinWithdrawalField.getText()));
            candidate.setMaxWithdrawal(MoneyUtil.parse(setMaxWithdrawalField.getText()));
            candidate.setMinTransfer(MoneyUtil.parse(setMinTransferField.getText()));
            candidate.setMaxTransfer(MoneyUtil.parse(setMaxTransferField.getText()));
            candidate.setSessionTimeoutMinutes(parsePositiveInt(setSessionTimeoutField.getText(), "Session timeout"));
            candidate.setPasswordMinLength(parsePositiveInt(setMinPasswordLenField.getText(), "Minimum password length"));
            candidate.setMaxLoginAttempts(parsePositiveInt(setMaxLoginAttemptsField.getText(), "Max login attempts"));
            candidate.setPasswordRequireSpecial(setRequireSpecialCheck.isSelected());

            settingsService.updateSettings(candidate);
            UiUtil.showInfo("Settings Saved", "System settings updated and applied.");
        } catch (Exception ex) {
            UiUtil.showError("Save Settings Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    private int parsePositiveInt(String raw, String label) {
        try {
            return Integer.parseInt(raw == null ? "" : raw.trim());
        } catch (NumberFormatException ex) {
            throw new BusinessException(label + " must be a whole number.");
        }
    }

    @FXML
    private void showBackupRecovery() {
        switchPane(backupPane, navBackup, "Database Backup & Recovery");
        refreshBackupView();
    }

    @FXML
    private void refreshBackupView() {
        try {
            backupDirLabel.setText("Folder: " + backupService.getBackupDirectory().toAbsolutePath());
            backupFilesTable.setItems(FXCollections.observableArrayList(backupService.listBackupFiles()));
            backupHistoryTable.setItems(FXCollections.observableArrayList(backupService.listBackupHistory()));
        } catch (Exception ex) {
            UiUtil.showError("Backup View Error", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleCreateBackup() {
        try {
            BackupRecord rec = backupService.createBackup(BackupType.MANUAL);
            refreshBackupView();
            UiUtil.showInfo("Backup Created", "Saved backup file:\n" + rec.getFileName() + "\n" + rec.getDetails());
        } catch (Exception ex) {
            UiUtil.showError("Backup Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleValidateSelectedBackup() {
        Path selected = backupFilesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a backup file row to validate.");
            return;
        }
        try {
            BackupValidationResult res = backupService.validateBackup(selected);
            if (res.isValid()) {
                UiUtil.showInfo("Backup Valid",
                        "File: " + res.getFileName() + "\nCreated: " + res.getCreatedAtText() + "\n" + res.getSummaryMessage());
            } else {
                UiUtil.showError("Backup Invalid", res.getSummaryMessage());
            }
        } catch (Exception ex) {
            UiUtil.showError("Validation Error", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleRestoreSelectedBackup() {
        Path selected = backupFilesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiUtil.showError("No Selection", "Select a backup file row to restore.");
            return;
        }
        confirmAndRestore(selected);
    }

    @FXML
    private void handleRestoreExternalBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select BMS Backup File (.sql)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SQL Backup Files (*.sql)", "*.sql"));
        File file = chooser.showOpenDialog(MainApp.getPrimaryStage());
        if (file != null) {
            confirmAndRestore(file.toPath());
        }
    }

    private void confirmAndRestore(Path backupFile) {
        try {
            BackupValidationResult res = backupService.validateBackup(backupFile);
            if (!res.isValid()) {
                UiUtil.showError("Restore Blocked — Invalid Backup", res.getSummaryMessage());
                return;
            }
            if (!UiUtil.confirm("Confirm Database Recovery",
                    "Restore database from: " + res.getFileName()
                            + "\nCreated: " + res.getCreatedAtText()
                            + "\n" + res.getSummaryMessage()
                            + "\n\nAn automatic pre-restore safety backup will be created first. Proceed?")) {
                return;
            }
            BackupRecord restored = backupService.restoreBackup(backupFile);
            refreshBackupView();
            UiUtil.showInfo("Recovery Completed",
                    "Database restored cleanly from " + restored.getFileName() + ".\n" + restored.getDetails());
        } catch (Exception ex) {
            UiUtil.showError("Restore Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void handleOpenNotifications() {
        FeatureDialogs.showNotificationCenter(notificationService, true, navNotifications);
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
