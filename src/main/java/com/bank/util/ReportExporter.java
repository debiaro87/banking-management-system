package com.bank.util;

import com.bank.model.AccountActivityReportRow;
import com.bank.model.BankTransaction;
import com.bank.model.SystemSettings;
import com.bank.model.TransactionReportSummary;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Exports financial operational reports to CSV and valid multi-page PDF 1.4 documents
 * without introducing external third-party reporting libraries.
 */
public final class ReportExporter {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int LINES_PER_PAGE = 44;

    private ReportExporter() {
    }

    public static void exportToCsv(Path targetFile,
                                   SystemSettings settings,
                                   TransactionReportSummary summary,
                                   List<AccountActivityReportRow> accountRows,
                                   List<BankTransaction> transactions) throws IOException {
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Bank Name,").append(csvEscape(settings.getBankName())).append("\n");
        sb.append("Application,").append(csvEscape(settings.getAppName() + " v" + settings.getAppVersion())).append("\n");
        sb.append("Generated At,").append(csvEscape(LocalDateTime.now().format(TS_FMT))).append("\n");
        sb.append("Report Period,").append(csvEscape(summary.getStartDate() + " to " + summary.getEndDate())).append("\n");
        sb.append("Currency,").append(csvEscape(settings.getCurrencyDisplay())).append("\n\n");

        sb.append("FINANCIAL SUMMARY\n");
        sb.append("Metric,Count,Amount\n");
        sb.append("Deposits,-,").append(csvEscape(MoneyUtil.formatEtb(summary.getDepositTotal()))).append("\n");
        sb.append("Withdrawals,-,").append(csvEscape(MoneyUtil.formatEtb(summary.getWithdrawalTotal()))).append("\n");
        sb.append("Transfers,-,").append(csvEscape(MoneyUtil.formatEtb(summary.getTransferTotal()))).append("\n");
        sb.append("Net Cash Flow,-,").append(csvEscape(MoneyUtil.formatEtb(summary.getNetCashFlow()))).append("\n");
        sb.append("Successful Transactions,").append(summary.getSuccessfulCount()).append(",")
          .append(csvEscape(MoneyUtil.formatEtb(summary.getSuccessfulTotal()))).append("\n");
        sb.append("Reversed Originals,").append(summary.getReversedCount()).append(",")
          .append(csvEscape(MoneyUtil.formatEtb(summary.getReversedTotal()))).append("\n");
        sb.append("Failed Transactions,").append(summary.getFailedCount()).append(",")
          .append(csvEscape(MoneyUtil.formatEtb(summary.getFailedTotal()))).append("\n\n");

        sb.append("ACCOUNT ACTIVITY SUMMARY\n");
        sb.append("Account Number,Customer Number,Customer Name,Type,Status,Current Balance,Period Tx Count,Period Volume\n");
        for (AccountActivityReportRow row : accountRows) {
            sb.append(csvEscape(row.getAccountNumber())).append(",")
              .append(csvEscape(row.getCustomerNumber())).append(",")
              .append(csvEscape(row.getCustomerName())).append(",")
              .append(csvEscape(row.getAccountType().name())).append(",")
              .append(csvEscape(row.getStatus().name())).append(",")
              .append(csvEscape(MoneyUtil.formatEtb(row.getCurrentBalance()))).append(",")
              .append(row.getTransactionCount()).append(",")
              .append(csvEscape(MoneyUtil.formatEtb(row.getPeriodVolume()))).append("\n");
        }

        sb.append("\nTRANSACTION RECORDS\n");
        sb.append("Reference,Type,Source Account,Destination Account,Amount,Status,Operator,Timestamp\n");
        for (BankTransaction tx : transactions) {
            sb.append(csvEscape(tx.getReferenceNumber())).append(",")
              .append(csvEscape(tx.getTransactionType().name())).append(",")
              .append(csvEscape(tx.getSourceAccountNumber() == null ? "-" : tx.getSourceAccountNumber())).append(",")
              .append(csvEscape(tx.getDestinationAccountNumber() == null ? "-" : tx.getDestinationAccountNumber())).append(",")
              .append(csvEscape(MoneyUtil.formatEtb(tx.getAmount()))).append(",")
              .append(csvEscape(tx.getStatus().name())).append(",")
              .append(csvEscape(tx.getPerformedByUsername() == null ? String.valueOf(tx.getPerformedBy()) : tx.getPerformedByUsername())).append(",")
              .append(csvEscape(tx.getCreatedAt() == null ? "-" : tx.getCreatedAt().format(TS_FMT))).append("\n");
        }

        Files.writeString(targetFile, sb.toString(), StandardCharsets.UTF_8);
    }

    public static void exportToPdf(Path targetFile,
                                   SystemSettings settings,
                                   TransactionReportSummary summary,
                                   List<AccountActivityReportRow> accountRows,
                                   List<BankTransaction> transactions) throws IOException {
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }

        List<String> lines = new ArrayList<>();
        lines.add(settings.getBankName() + " - FINANCIAL OPERATIONAL REPORT");
        lines.add("App: " + settings.getAppName() + " v" + settings.getAppVersion() + " | Currency: " + settings.getCurrencyDisplay());
        lines.add("Generated: " + LocalDateTime.now().format(TS_FMT) + " | Period: " + summary.getStartDate() + " to " + summary.getEndDate());
        lines.add("--------------------------------------------------------------------------------");
        lines.add("FINANCIAL SUMMARY:");
        lines.add("  Deposits (Active) : " + MoneyUtil.formatEtb(summary.getDepositTotal()));
        lines.add("  Withdrawals       : " + MoneyUtil.formatEtb(summary.getWithdrawalTotal()));
        lines.add("  Transfers         : " + MoneyUtil.formatEtb(summary.getTransferTotal()));
        lines.add("  Net Cash Flow     : " + MoneyUtil.formatEtb(summary.getNetCashFlow()));
        lines.add("STATUS BREAKDOWN:");
        lines.add(String.format("  SUCCESSFUL: %d (%s) | REVERSED: %d (%s) | FAILED: %d (%s)",
                summary.getSuccessfulCount(), MoneyUtil.formatEtb(summary.getSuccessfulTotal()),
                summary.getReversedCount(), MoneyUtil.formatEtb(summary.getReversedTotal()),
                summary.getFailedCount(), MoneyUtil.formatEtb(summary.getFailedTotal())));
        lines.add("--------------------------------------------------------------------------------");
        lines.add("ACCOUNT ACTIVITY SUMMARY (" + accountRows.size() + " accounts):");
        for (AccountActivityReportRow row : accountRows) {
            lines.add(String.format("  %-13s %-18s %-7s %-9s Bal:%-14s Tx:%d Vol:%s",
                    row.getAccountNumber(),
                    truncate(row.getCustomerName(), 18),
                    row.getAccountType(),
                    row.getStatus(),
                    MoneyUtil.formatEtb(row.getCurrentBalance()),
                    row.getTransactionCount(),
                    MoneyUtil.formatEtb(row.getPeriodVolume())));
        }
        lines.add("--------------------------------------------------------------------------------");
        lines.add("TRANSACTION RECORDS (" + transactions.size() + " rows):");
        for (BankTransaction tx : transactions) {
            lines.add(String.format("  %-24s %-10s %-10s %-15s %s",
                    tx.getReferenceNumber(),
                    tx.getTransactionType(),
                    tx.getStatus(),
                    MoneyUtil.formatEtb(tx.getAmount()),
                    tx.getCreatedAt() == null ? "-" : tx.getCreatedAt().format(TS_FMT)));
        }

        byte[] pdfBytes = buildSimplePdf(lines);
        Files.write(targetFile, pdfBytes);
    }

    private static byte[] buildSimplePdf(List<String> allLines) throws IOException {
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < allLines.size(); i += LINES_PER_PAGE) {
            pages.add(allLines.subList(i, Math.min(allLines.size(), i + LINES_PER_PAGE)));
        }
        if (pages.isEmpty()) {
            pages.add(List.of("Empty Report"));
        }

        List<byte[]> objects = new ArrayList<>();
        // Obj 1: Catalog, Obj 2: Pages, Obj 3: Font (Courier)
        objects.add("<< /Type /Catalog /Pages 2 0 R >>".getBytes(StandardCharsets.US_ASCII));

        StringBuilder kids = new StringBuilder();
        int firstPageObjNum = 4;
        for (int p = 0; p < pages.size(); p++) {
            int pageObjNum = firstPageObjNum + (p * 2);
            kids.append(pageObjNum).append(" 0 R ");
        }
        objects.add(("<< /Type /Pages /Kids [ " + kids + "] /Count " + pages.size() + " >>")
                .getBytes(StandardCharsets.US_ASCII));
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>".getBytes(StandardCharsets.US_ASCII));

        for (int p = 0; p < pages.size(); p++) {
            int pageObjNum = firstPageObjNum + (p * 2);
            int contentObjNum = pageObjNum + 1;

            StringBuilder stream = new StringBuilder();
            stream.append("BT\n/F1 9 Tf\n40 780 Td\n15 TL\n");
            for (String line : pages.get(p)) {
                stream.append("(").append(escapePdfText(line)).append(") Tj T*\n");
            }
            stream.append("ET\n");
            byte[] streamBytes = stream.toString().getBytes(StandardCharsets.US_ASCII);

            String pageDict = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R >> >> /Contents " + contentObjNum + " 0 R >>";
            objects.add(pageDict.getBytes(StandardCharsets.US_ASCII));

            String contentHeader = "<< /Length " + streamBytes.length + " >>\nstream\n";
            ByteArrayOutputStream contentObj = new ByteArrayOutputStream();
            contentObj.write(contentHeader.getBytes(StandardCharsets.US_ASCII));
            contentObj.write(streamBytes);
            contentObj.write("\nendstream".getBytes(StandardCharsets.US_ASCII));
            objects.add(contentObj.toByteArray());
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            out.write(((i + 1) + " 0 obj\n").getBytes(StandardCharsets.US_ASCII));
            out.write(objects.get(i));
            out.write("\nendobj\n".getBytes(StandardCharsets.US_ASCII));
        }

        int xrefOffset = out.size();
        out.write(("xref\n0 " + (objects.size() + 1) + "\n").getBytes(StandardCharsets.US_ASCII));
        out.write("0000000000 65535 f \n".getBytes(StandardCharsets.US_ASCII));
        for (int offset : offsets) {
            out.write(String.format("%010d 00000 n \n", offset).getBytes(StandardCharsets.US_ASCII));
        }
        out.write(("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n"
                + xrefOffset + "\n%%EOF\n").getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }

    private static String escapePdfText(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            char ascii = (c >= 32 && c <= 126) ? c : '?';
            if (ascii == '\\' || ascii == '(' || ascii == ')') {
                sb.append('\\');
            }
            sb.append(ascii);
        }
        return sb.toString();
    }

    private static String csvEscape(String raw) {
        String val = raw == null ? "" : raw;
        if (val.contains(",") || val.contains("\"") || val.contains("\n") || val.contains("\r")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "-";
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }
}
