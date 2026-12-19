package com.bank.controller;

import com.bank.launcher.MainApp;
import com.bank.model.Account;
import com.bank.model.AccountActivityReportRow;
import com.bank.model.AuditLog;
import com.bank.model.BankTransaction;
import com.bank.model.TransactionReportSummary;
import com.bank.model.TransactionStatus;
import com.bank.model.TransactionType;
import com.bank.model.User;
import com.bank.service.AccountService;
import com.bank.service.AuditLogService;
import com.bank.service.AuthService;
import com.bank.service.NotificationService;
import com.bank.service.ReportService;
import com.bank.service.SecureIdService;
import com.bank.service.SystemSettingsService;
import com.bank.service.TransactionService;
import com.bank.util.MoneyUtil;
import com.bank.util.ReportExporter;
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
import javafx.stage.FileChooser;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Controller for the Bank Manager Dashboard (read-only oversight and reporting).
 */
public class ManagerDashboardController {

    @FXML private Label sidebarUserLabel;
    @FXML private Label headerTitleLabel;
    @FXML private Label headerInfoLabel;

    @FXML private Button navOverview;
    @FXML private Button navReports;
    @FXML private Button navTransactions;
    @FXML private Button navAudit;
    @FXML private Button navNotifications;

    @FXML private VBox overviewPane;
    @FXML private VBox reportsPane;
    @FXML private VBox transactionsPane;
    @FXML private VBox auditPane;

    // Overview
    @FXML private Label statCustomersLabel;
    @FXML private Label statAccountsLabel;
    @FXML private Label statTotalBalanceLabel;
    @FXML private TableView<Account> overviewAccountsTable;
    @FXML private TableColumn<Account, String> ovAcctNumCol;
    @FXML private TableColumn<Account, String> ovAcctCustCol;
    @FXML private TableColumn<Account, String> ovAcctTypeCol;
    @FXML private TableColumn<Account, BigDecimal> ovAcctBalanceCol;
    @FXML private TableColumn<Account, String> ovAcctStatusCol;

    // Reports
    @FXML private DatePicker repStartDate;
    @FXML private DatePicker repEndDate;
    @FXML private Label repDepositTotalLabel;
    @FXML private Label repWithdrawalTotalLabel;
    @FXML private Label repTransferTotalLabel;
    @FXML private Label repReversedTotalLabel;
    @FXML private Label repNetFlowLabel;
    @FXML private Label repCountsLabel;
    @FXML private Label repStatusTotalsLabel;
    @FXML private TableView<BankTransaction> reportTxTable;
    @FXML private TableColumn<BankTransaction, String> repTxRefCol;
    @FXML private TableColumn<BankTransaction, String> repTxTypeCol;
    @FXML private TableColumn<BankTransaction, String> repTxSourceCol;
    @FXML private TableColumn<BankTransaction, String> repTxDestCol;
    @FXML private TableColumn<BankTransaction, BigDecimal> repTxAmountCol;
    @FXML private TableColumn<BankTransaction, String> repTxStatusCol;
    @FXML private TableColumn<BankTransaction, String> repTxActorCol;
    @FXML private TableColumn<BankTransaction, LocalDateTime> repTxTimeCol;
    @FXML private TableView<AccountActivityReportRow> reportAccountActivityTable;
    @FXML private TableColumn<AccountActivityReportRow, String> repAcctNumCol;
    @FXML private TableColumn<AccountActivityReportRow, String> repAcctCustCol;
    @FXML private TableColumn<AccountActivityReportRow, String> repAcctTypeCol;
    @FXML private TableColumn<AccountActivityReportRow, String> repAcctStatusCol;
    @FXML private TableColumn<AccountActivityReportRow, BigDecimal> repAcctBalanceCol;
    @FXML private TableColumn<AccountActivityReportRow, Long> repAcctTxCountCol;
    @FXML private TableColumn<AccountActivityReportRow, BigDecimal> repAcctVolumeCol;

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

    private final AuthService authService = new AuthService();
    private final AccountService accountService = new AccountService();
    private final TransactionService transactionService = new TransactionService();
    private final ReportService reportService = new ReportService();
    private final AuditLogService auditLogService = new AuditLogService();
    private final NotificationService notificationService = new NotificationService();
    private final SecureIdService secureIdService = new SecureIdService();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    private TransactionReportSummary lastSummary;
    private List<AccountActivityReportRow> lastAccountActivityRows = List.of();
    private List<BankTransaction> lastReportTransactions = List.of();

    @FXML
    public void initialize() {
        User current = SessionManager.getCurrentUser();
        String currency = settingsService.getSettings().getCurrencyDisplay();
        if (current != null) {
            sidebarUserLabel.setText("Signed in: " + current.getUsername());
            headerInfoLabel.setText("Role: " + current.getRole().getDisplayName() + " (Read-Only)  |  Currency: " + currency);
        }
        txTypeFilter.setItems(FXCollections.observableArrayList("ALL", "DEPOSIT", "WITHDRAWAL", "TRANSFER"));
        txTypeFilter.setValue("ALL");
        txStatusFilter.setItems(FXCollections.observableArrayList("ALL", "SUCCESSFUL", "REVERSED", "FAILED"));
        txStatusFilter.setValue("ALL");
        auditEntityFilter.setItems(FXCollections.observableArrayList("ALL", "USER", "CUSTOMER", "ACCOUNT", "TRANSACTION"));
        auditEntityFilter.setValue("ALL");

        ovAcctNumCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountNumber()));
        ovAcctCustCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCustomerNumber() + " - " + d.getValue().getCustomerName()));
        ovAcctTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountType().name()));
        ovAcctBalanceCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getBalance()));
        TableFormatUtil.formatMoneyColumn(ovAcctBalanceCol);
        ovAcctStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(ovAcctStatusCol);

        TableFormatUtil.configureTransactionColumns(
                repTxRefCol, repTxTypeCol, repTxSourceCol, repTxDestCol, repTxAmountCol, repTxStatusCol, repTxActorCol, repTxTimeCol);
        TableFormatUtil.configureTransactionColumns(
                txRefCol, txTypeCol, txSourceCol, txDestCol, txAmountCol, txStatusCol, txActorCol, txTimeCol);

        repAcctNumCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountNumber()));
        repAcctCustCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCustomerNumber() + " - " + d.getValue().getCustomerName()));
        repAcctTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAccountType().name()));
        repAcctStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        TableFormatUtil.formatStatusBadgeColumn(repAcctStatusCol);
        repAcctBalanceCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCurrentBalance()));
        TableFormatUtil.formatMoneyColumn(repAcctBalanceCol);
        repAcctTxCountCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getTransactionCount()));
        repAcctVolumeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getPeriodVolume()));
        TableFormatUtil.formatMoneyColumn(repAcctVolumeCol);

        FeatureDialogs.updateNotificationBadge(navNotifications, notificationService);

        auditTimeCol.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        TableFormatUtil.formatDateTimeColumn(auditTimeCol);
        auditUserCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getUsername() == null ? "SYSTEM" : d.getValue().getUsername()));
        auditActionCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAction()));
        auditEntityCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getEntityType()));
        auditEntityIdCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEntityId() == null ? "-" : String.valueOf(d.getValue().getEntityId())));
        auditDetailsCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDetails()));

        TableFormatUtil.polishTable(overviewAccountsTable, "No accounts to display.");
        TableFormatUtil.polishTable(reportTxTable, "No transactions in the selected report period.");
        TableFormatUtil.polishTable(reportAccountActivityTable, "No account activity in the selected period.");
        TableFormatUtil.polishTable(transactionsTable, "No transactions match the current filter.");
        TableFormatUtil.polishTable(auditTable, "No audit trail records match the filter.");

        showOverview();
    }

    private void switchPane(Node target, Button activeButton, String title) {
        for (Node pane : List.of(overviewPane, reportsPane, transactionsPane, auditPane)) {
            boolean show = pane == target;
            pane.setVisible(show);
            pane.setManaged(show);
        }
        for (Button btn : List.of(navOverview, navReports, navTransactions, navAudit)) {
            btn.getStyleClass().remove("nav-button-active");
        }
        activeButton.getStyleClass().add("nav-button-active");
        headerTitleLabel.setText(title);
    }

    @FXML
    private void showOverview() {
        switchPane(overviewPane, navOverview, "Manager Operational Overview");
        refreshOverview();
    }

    @FXML
    private void refreshOverview() {
        try {
            statCustomersLabel.setText(reportService.getTotalCustomers() + " / " + reportService.getActiveCustomers());
            statAccountsLabel.setText(reportService.getTotalAccounts() + " / " + reportService.getActiveAccounts());
            statTotalBalanceLabel.setText(MoneyUtil.formatEtb(reportService.getTotalSystemBalance()));
            overviewAccountsTable.setItems(FXCollections.observableArrayList(
                    accountService.searchAccounts(null, null)));
        } catch (Exception ex) {
            UiUtil.showError("Refresh Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void showReports() {
        switchPane(reportsPane, navReports, "Operational Financial Reports");
        loadDailyReport();
    }

    @FXML
    private void loadDailyReport() {
        LocalDate today = LocalDate.now();
        repStartDate.setValue(today);
        repEndDate.setValue(today);
        applySummary(reportService.getDailyReport(today));
    }

    @FXML
    private void loadWeeklyReport() {
        LocalDate today = LocalDate.now();
        repStartDate.setValue(today.minusDays(6));
        repEndDate.setValue(today);
        applySummary(reportService.getWeeklyReport(today));
    }

    @FXML
    private void loadMonthlyReport() {
        YearMonth ym = YearMonth.now();
        repStartDate.setValue(ym.atDay(1));
        repEndDate.setValue(ym.atEndOfMonth());
        applySummary(reportService.getMonthlyReport(ym));
    }

    @FXML
    private void loadCustomReport() {
        try {
            applySummary(reportService.getCustomReport(repStartDate.getValue(), repEndDate.getValue()));
        } catch (Exception ex) {
            UiUtil.showError("Report Error", UiUtil.friendlyErrorMessage(ex));
        }
    }

    private void applySummary(TransactionReportSummary summary) {
        this.lastSummary = summary;
        repDepositTotalLabel.setText(MoneyUtil.formatEtb(summary.getDepositTotal()));
        repWithdrawalTotalLabel.setText(MoneyUtil.formatEtb(summary.getWithdrawalTotal()));
        repTransferTotalLabel.setText(MoneyUtil.formatEtb(summary.getTransferTotal()));
        repReversedTotalLabel.setText(MoneyUtil.formatEtb(summary.getReversedTotal()));
        repNetFlowLabel.setText(MoneyUtil.formatEtb(summary.getNetCashFlow()));
        repCountsLabel.setText(String.format("Period %s to %s  |  Total: %d  |  Successful: %d  |  Reversed: %d  |  Failed: %d",
                summary.getStartDate(), summary.getEndDate(),
                summary.getTotalTransactions(), summary.getSuccessfulCount(),
                summary.getReversedCount(), summary.getFailedCount()));
        repStatusTotalsLabel.setText(String.format("Status Totals: Successful=%s | Reversed=%s | Failed=%s",
                MoneyUtil.formatEtb(summary.getSuccessfulTotal()),
                MoneyUtil.formatEtb(summary.getReversedTotal()),
                MoneyUtil.formatEtb(summary.getFailedTotal())));

        this.lastReportTransactions = transactionService.searchTransactions(
                null, null, null, summary.getStartDate(), summary.getEndDate());
        reportTxTable.setItems(FXCollections.observableArrayList(lastReportTransactions));

        this.lastAccountActivityRows = reportService.getAccountActivityReport(
                summary.getStartDate(), summary.getEndDate());
        reportAccountActivityTable.setItems(FXCollections.observableArrayList(lastAccountActivityRows));
    }

    @FXML
    private void handleExportCsv() {
        exportReport("CSV Files (*.csv)", "*.csv", "bms_report_" + LocalDate.now() + ".csv", true);
    }

    @FXML
    private void handleExportPdf() {
        exportReport("PDF Documents (*.pdf)", "*.pdf", "bms_report_" + LocalDate.now() + ".pdf", false);
    }

    private void exportReport(String filterDesc, String extensionPattern, String defaultFileName, boolean csv) {
        if (lastSummary == null) {
            UiUtil.showError("No Report", "Run a report before exporting.");
            return;
        }
        try {
            Path reportsDir = Path.of("reports");
            Files.createDirectories(reportsDir);
            FileChooser chooser = new FileChooser();
            chooser.setTitle(csv ? "Export Financial Report (CSV)" : "Export Financial Report (PDF)");
            chooser.setInitialDirectory(reportsDir.toFile());
            chooser.setInitialFileName(defaultFileName);
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(filterDesc, extensionPattern));
            File selected = chooser.showSaveDialog(MainApp.getPrimaryStage());
            if (selected == null) {
                return;
            }
            if (csv) {
                ReportExporter.exportToCsv(selected.toPath(), settingsService.getSettings(),
                        lastSummary, lastAccountActivityRows, lastReportTransactions);
            } else {
                ReportExporter.exportToPdf(selected.toPath(), settingsService.getSettings(),
                        lastSummary, lastAccountActivityRows, lastReportTransactions);
            }
            UiUtil.showInfo("Report Exported", "Saved report successfully to:\n" + selected.getAbsolutePath());
        } catch (Exception ex) {
            UiUtil.showError("Export Failed", UiUtil.friendlyErrorMessage(ex));
        }
    }

    @FXML
    private void showTransactions() {
        switchPane(transactionsPane, navTransactions, "Transaction Activity Monitor");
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
    private void showAuditLogs() {
        switchPane(auditPane, navAudit, "Audit Trail Review");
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
