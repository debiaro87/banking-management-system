package com.bank.controller;

import com.bank.model.BankTransaction;
import com.bank.util.MoneyUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Shared JavaFX TableColumn formatting helpers for ETB currency and timestamps.
 */
public final class TableFormatUtil {

    private TableFormatUtil() {
    }

    public static <T> void formatMoneyColumn(TableColumn<T, BigDecimal> column) {
        column.setCellFactory(col -> new TableCell<>() {
            {
                getStyleClass().add("table-cell-money");
            }

            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : MoneyUtil.formatEtb(item));
            }
        });
    }

    /**
     * Renders status values as compact semantic pill badges.
     */
    public static <T> void formatStatusBadgeColumn(TableColumn<T, String> column) {
        column.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();

            {
                badge.getStyleClass().add("status-badge");
                getStyleClass().add("table-cell-center");
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isBlank()) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                badge.getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger", "badge-info", "badge-neutral");
                badge.getStyleClass().add(resolveBadgeStyle(item));
                badge.setText(item);
                setText(null);
                setGraphic(badge);
            }
        });
    }

    private static String resolveBadgeStyle(String raw) {
        String s = raw.trim().toUpperCase();
        return switch (s) {
            case "ACTIVE", "SUCCESSFUL", "SUCCESS", "VALID", "COMPLETED" -> "badge-success";
            case "REVERSED", "INACTIVE", "SUSPENDED", "UNREAD", "PENDING" -> "badge-warning";
            case "FAILED", "BLOCKED", "CLOSED", "INVALID", "DISABLED" -> "badge-danger";
            case "DEPOSIT", "TRANSFER", "MANUAL", "RESTORE", "ADMIN" -> "badge-info";
            default -> "badge-neutral";
        };
    }

    /**
     * Applies constrained resize policy and a friendly empty-state placeholder to a TableView.
     */
    public static void polishTable(TableView<?> table, String emptyMessage) {
        if (table == null) {
            return;
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Label placeholder = new Label(emptyMessage);
        placeholder.getStyleClass().add("muted-text");
        table.setPlaceholder(placeholder);
    }

    public static <T> void formatDateTimeColumn(TableColumn<T, LocalDateTime> column) {
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDateTime item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.format(UiUtil.DATE_TIME_FMT));
            }
        });
    }

    public static void configureTransactionColumns(
            TableColumn<BankTransaction, String> refCol,
            TableColumn<BankTransaction, String> typeCol,
            TableColumn<BankTransaction, String> sourceCol,
            TableColumn<BankTransaction, String> destCol,
            TableColumn<BankTransaction, BigDecimal> amountCol,
            TableColumn<BankTransaction, String> statusCol,
            TableColumn<BankTransaction, String> actorCol,
            TableColumn<BankTransaction, LocalDateTime> timeCol) {
        refCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getReferenceNumber()));
        typeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTransactionType().name()));
        sourceCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getSourceAccountNumber() == null ? "-" : d.getValue().getSourceAccountNumber()));
        destCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getDestinationAccountNumber() == null ? "-" : d.getValue().getDestinationAccountNumber()));
        amountCol.setCellValueFactory(d -> new javafx.beans.property.SimpleObjectProperty<>(d.getValue().getAmount()));
        formatMoneyColumn(amountCol);
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus().name()));
        formatStatusBadgeColumn(statusCol);
        actorCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getPerformedByUsername() == null ? "-" : d.getValue().getPerformedByUsername()));
        timeCol.setCellValueFactory(d -> new javafx.beans.property.SimpleObjectProperty<>(d.getValue().getCreatedAt()));
        formatDateTimeColumn(timeCol);
    }

    /**
     * Resets all transaction history filter controls back to default unfiltered state.
     */
    public static void resetTransactionFilterControls(TextField searchField,
                                                    ComboBox<String> typeFilter,
                                                    ComboBox<String> statusFilter,
                                                    DatePicker startDate,
                                                    DatePicker endDate) {
        if (searchField != null) {
            searchField.clear();
        }
        if (typeFilter != null) {
            typeFilter.setValue("ALL");
        }
        if (statusFilter != null) {
            statusFilter.setValue("ALL");
        }
        if (startDate != null) {
            startDate.setValue(null);
            startDate.getEditor().clear();
        }
        if (endDate != null) {
            endDate.setValue(null);
            endDate.getEditor().clear();
        }
    }
}
