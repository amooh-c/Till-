package com.mpesa;

import java.io.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Transaction reconciliation — uses the shared HikariCP pool from ProductionDatabase.
 * No raw DriverManager connections.
 */
public class TransactionReconciliation {
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_ONLY =
            DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static void main(String[] args) {
        System.out.println("📊 TRANSACTION RECONCILIATION SYSTEM");
        System.out.println("=====================================");

        ProductionDatabase.initializeDatabase();
        Scanner scanner = AppScanner.get();

        try {
            while (true) {
                System.out.println("\n📋 RECONCILIATION OPTIONS:");
                System.out.println("1.  Daily Reconciliation");
                System.out.println("2.  Weekly Reconciliation");
                System.out.println("3.  Monthly Reconciliation");
                System.out.println("4.  Custom Period Reconciliation");
                System.out.println("5.  Transaction Matching");
                System.out.println("6.  Dispute Resolution");
                System.out.println("7.  Generate Reconciliation Report");
                System.out.println("8.  Export Financial Data (CSV)");
                System.out.println("9.  View Reconciliation History");
                System.out.println("10. Exit");
                System.out.println();
                System.out.print("Choose option (1-10): ");

                String choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1":  performDailyReconciliation(scanner);   break;
                    case "2":  performWeeklyReconciliation();          break;
                    case "3":  performMonthlyReconciliation(scanner);  break;
                    case "4":  performCustomReconciliation(scanner);   break;
                    case "5":  performTransactionMatching(scanner);    break;
                    case "6":  resolveDisputes(scanner);               break;
                    case "7":  generateReconciliationReport(scanner);  break;
                    case "8":  exportFinancialData(scanner);           break;
                    case "9":  viewReconciliationHistory();            break;
                    case "10":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            }
        } catch (Exception e) {
            System.out.println("❌ Reconciliation error: " + e.getMessage());
        } finally {
        }
    }

    // ── Reconciliation helpers ────────────────────────────────────────────────

    private static void printReconciliationSummary(String label, String period,
            double revenue, int total, int success, int failed, int refunded) {
        System.out.println("\n📊 " + label + " RESULTS:");
        System.out.println("=================================");
        System.out.println("📅 Period    : " + period);
        System.out.printf ("💰 Revenue   : KES %,.2f%n", revenue);
        System.out.println("📈 Total     : " + total);
        System.out.println("✅ Successful: " + success);
        System.out.println("❌ Failed    : " + failed);
        System.out.println("💸 Refunded  : " + refunded);
        System.out.printf ("📊 Success %%  : %.1f%%%n",
                total > 0 ? (double) success / total * 100 : 0);
    }

    private static int[] runReconciliation(Connection conn, String start, String end)
            throws SQLException {
        // [totalTx, success, failed, refunded]
        int[] counts = new int[4];
        double[] revenue = {0};

        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT amount, status FROM transactions " +
                "WHERE created_at BETWEEN ? AND ? ORDER BY created_at")) {
            stmt.setString(1, start);
            stmt.setString(2, end);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    revenue[0] += rs.getDouble("amount");
                    counts[0]++;
                    switch (rs.getString("status")) {
                        case "COMPLETED":         counts[1]++; break;
                        case "FAILED":            counts[2]++; break;
                        case "REFUNDED":          counts[3]++; break;
                        case "MANUAL_PROVISION":  counts[1]++; break;
                    }
                }
            }
        }
        // Pack revenue into a thread-local — simple approach: return as int array scaled
        // We'll just print inline for now
        System.out.printf("💰 Revenue   : KES %,.2f%n", revenue[0]);
        return counts;
    }

    // ── Menu actions ──────────────────────────────────────────────────────────

    private static void performDailyReconciliation(Scanner scanner) {
        System.out.println("\n📅 DAILY RECONCILIATION");
        System.out.println("==========================");
        try {
            System.out.print("Enter date (YYYY-MM-DD) or Enter for today: ");
            String input = scanner.nextLine().trim();
            String date = input.isEmpty()
                    ? LocalDateTime.now().format(DATE_ONLY)
                    : input;

            String start = date + " 00:00:00";
            String end   = date + " 23:59:59";

            System.out.println("🔍 Reconciling: " + date);
            try (Connection conn = ProductionDatabase.getConnection()) {
                int[] c = runReconciliation(conn, start, end);
                System.out.println("📈 Total     : " + c[0]);
                System.out.println("✅ Successful: " + c[1]);
                System.out.println("❌ Failed    : " + c[2]);
                System.out.println("💸 Refunded  : " + c[3]);
                System.out.printf ("📊 Success %%  : %.1f%%%n",
                        c[0] > 0 ? (double) c[1] / c[0] * 100 : 0);
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    private static void performWeeklyReconciliation() {
        System.out.println("\n📅 WEEKLY RECONCILIATION");
        System.out.println("===========================");
        try {
            LocalDateTime end   = LocalDateTime.now();
            LocalDateTime start = end.minusDays(7);
            String s = start.format(DATE_FORMATTER);
            String e = end.format(DATE_FORMATTER);
            System.out.println("🔍 Period: " + start.format(DATE_ONLY) + " → " + end.format(DATE_ONLY));
            try (Connection conn = ProductionDatabase.getConnection()) {
                int[] c = runReconciliation(conn, s, e);
                System.out.println("📈 Total     : " + c[0]);
                System.out.println("✅ Successful: " + c[1]);
                System.out.println("❌ Failed    : " + c[2]);
                System.out.println("💸 Refunded  : " + c[3]);
            }
        } catch (Exception ex) {
            System.out.println("❌ Error: " + ex.getMessage());
        }
    }

    private static void performMonthlyReconciliation(Scanner scanner) {
        System.out.println("\n📅 MONTHLY RECONCILIATION");
        System.out.println("============================");
        try {
            System.out.print("Enter month (YYYY-MM) or Enter for current: ");
            String input = scanner.nextLine().trim();
            LocalDateTime now = LocalDateTime.now();
            int year  = now.getYear();
            int month = now.getMonthValue();
            if (!input.isEmpty()) {
                String[] parts = input.split("-");
                year  = Integer.parseInt(parts[0]);
                month = Integer.parseInt(parts[1]);
            }
            LocalDateTime start = LocalDateTime.of(year, month, 1, 0, 0);
            LocalDateTime end   = start.plusMonths(1).minusSeconds(1);
            System.out.println("🔍 Month: " + start.format(DateTimeFormatter.ofPattern("yyyy-MM")));
            try (Connection conn = ProductionDatabase.getConnection()) {
                int[] c = runReconciliation(conn, start.format(DATE_FORMATTER), end.format(DATE_FORMATTER));
                System.out.println("📈 Total     : " + c[0]);
                System.out.println("✅ Successful: " + c[1]);
                System.out.println("❌ Failed    : " + c[2]);
                System.out.println("💸 Refunded  : " + c[3]);
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    private static void performCustomReconciliation(Scanner scanner) {
        System.out.println("\n📅 CUSTOM PERIOD RECONCILIATION");
        System.out.println("=================================");
        try {
            System.out.print("Start Date (YYYY-MM-DD): ");
            String startStr = scanner.nextLine().trim();
            System.out.print("End Date   (YYYY-MM-DD): ");
            String endStr = scanner.nextLine().trim();

            try (Connection conn = ProductionDatabase.getConnection()) {
                int[] c = runReconciliation(conn,
                        startStr + " 00:00:00", endStr + " 23:59:59");
                System.out.println("📈 Total     : " + c[0]);
                System.out.println("✅ Successful: " + c[1]);
                System.out.println("❌ Failed    : " + c[2]);
                System.out.println("💸 Refunded  : " + c[3]);
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    private static void performTransactionMatching(Scanner scanner) {
        System.out.println("\n🔍 TRANSACTION MATCHING");
        System.out.println("==========================");
        try {
            System.out.print("Enter Transaction ID: ");
            String txId = scanner.nextLine().trim();

            try (Connection conn = ProductionDatabase.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT * FROM transactions WHERE transaction_id = ?")) {
                stmt.setString(1, txId);
                try (ResultSet rs = stmt.executeQuery()) {
                    System.out.println("\n📱 LOCAL DATABASE:");
                    if (rs.next()) {
                        System.out.println("   Found    : ✅ Yes");
                        System.out.printf ("   Amount   : KES %.2f%n", rs.getDouble("amount"));
                        System.out.println("   Status   : " + rs.getString("status"));
                        System.out.println("   Service  : " + rs.getString("service_name"));
                        System.out.println("   Phone    : " + rs.getString("phone_number"));
                        System.out.println("   Created  : " + rs.getString("created_at"));
                    } else {
                        System.out.println("   Found    : ❌ Not found in local DB");
                    }
                }
            }
            System.out.println("\n🌐 M-PESA API: Live status check requires MPESA_CONSUMER_KEY to be set.");
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    private static void resolveDisputes(Scanner scanner) {
        System.out.println("\n⚖️  DISPUTE RESOLUTION");
        System.out.println("========================");
        try {
            System.out.print("Enter Transaction ID to dispute: ");
            String txId = scanner.nextLine().trim();

            System.out.println("1. Mark as REFUNDED");
            System.out.println("2. Mark as COMPLETED");
            System.out.println("3. Mark as FAILED");
            System.out.print("Choose action (1-3): ");
            String action = scanner.nextLine().trim();

            String newStatus;
            switch (action) {
                case "1": newStatus = "REFUNDED";  break;
                case "2": newStatus = "COMPLETED"; break;
                case "3": newStatus = "FAILED";    break;
                default:  System.out.println("Invalid choice."); return;
            }

            try (Connection conn = ProductionDatabase.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "UPDATE transactions SET status = ? WHERE transaction_id = ?")) {
                stmt.setString(1, newStatus);
                stmt.setString(2, txId);
                int rows = stmt.executeUpdate();
                System.out.println(rows > 0
                        ? "✅ Transaction " + txId + " updated to " + newStatus
                        : "❌ Transaction not found: " + txId);
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    private static void generateReconciliationReport(Scanner scanner) {
        System.out.println("\n📊 RECONCILIATION REPORT");
        System.out.println("=========================");
        try {
            System.out.print("Start Date (YYYY-MM-DD): ");
            String startStr = scanner.nextLine().trim();
            System.out.print("End Date   (YYYY-MM-DD): ");
            String endStr = scanner.nextLine().trim();

            try (Connection conn = ProductionDatabase.getConnection()) {
                // Summary by status
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT status, COUNT(*) as cnt, COALESCE(SUM(amount),0) as total " +
                        "FROM transactions WHERE created_at BETWEEN ? AND ? GROUP BY status")) {
                    stmt.setString(1, startStr + " 00:00:00");
                    stmt.setString(2, endStr + " 23:59:59");
                    try (ResultSet rs = stmt.executeQuery()) {
                        System.out.printf("%-20s | %-8s | %s%n", "Status", "Count", "Revenue");
                        System.out.println("---------------------|----------|------------------");
                        while (rs.next()) {
                            System.out.printf("%-20s | %-8d | KES %,.2f%n",
                                    rs.getString("status"),
                                    rs.getInt("cnt"),
                                    rs.getDouble("total"));
                        }
                    }
                }

                System.out.println();

                // Top services
                System.out.println("Top 5 Services:");
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT service_name, COUNT(*) as cnt, COALESCE(SUM(amount),0) as total " +
                        "FROM transactions WHERE created_at BETWEEN ? AND ? AND status='COMPLETED' " +
                        "GROUP BY service_name ORDER BY cnt DESC LIMIT 5")) {
                    stmt.setString(1, startStr + " 00:00:00");
                    stmt.setString(2, endStr + " 23:59:59");
                    try (ResultSet rs = stmt.executeQuery()) {
                        int rank = 1;
                        while (rs.next()) {
                            System.out.printf("  %d. %-30s %d txns  KES %,.2f%n",
                                    rank++, rs.getString("service_name"),
                                    rs.getInt("cnt"), rs.getDouble("total"));
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    private static void exportFinancialData(Scanner scanner) {
        System.out.println("\n📤 EXPORT FINANCIAL DATA (CSV)");
        System.out.println("================================");
        try {
            System.out.print("Start Date (YYYY-MM-DD): ");
            String startStr = scanner.nextLine().trim();
            System.out.print("End Date   (YYYY-MM-DD): ");
            String endStr = scanner.nextLine().trim();

            String filename = "export_" + startStr + "_to_" + endStr + ".csv";

            try (Connection conn = ProductionDatabase.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT transaction_id, phone_number, amount, service_name, " +
                         "service_type, status, mpesa_receipt, created_at " +
                         "FROM transactions WHERE created_at BETWEEN ? AND ? ORDER BY created_at");
                 PrintWriter writer = new PrintWriter(new FileWriter(filename))) {

                stmt.setString(1, startStr + " 00:00:00");
                stmt.setString(2, endStr + " 23:59:59");

                writer.println("transaction_id,phone_number,amount,service_name,service_type,status,mpesa_receipt,created_at");

                try (ResultSet rs = stmt.executeQuery()) {
                    int rows = 0;
                    while (rs.next()) {
                        writer.printf("%s,%s,%.2f,%s,%s,%s,%s,%s%n",
                                rs.getString("transaction_id"),
                                rs.getString("phone_number"),
                                rs.getDouble("amount"),
                                rs.getString("service_name"),
                                rs.getString("service_type"),
                                rs.getString("status"),
                                rs.getString("mpesa_receipt") != null ? rs.getString("mpesa_receipt") : "",
                                rs.getString("created_at"));
                        rows++;
                    }
                    System.out.println("✅ Exported " + rows + " rows to: " + filename);
                }
            }
        } catch (Exception e) {
            System.out.println("❌ Export error: " + e.getMessage());
        }
    }

    private static void viewReconciliationHistory() {
        System.out.println("\n📋 RECONCILIATION HISTORY (last 30 days by day)");
        System.out.println("=================================================");
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT DATE(created_at) as day, COUNT(*) as total, " +
                     "SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) as success, " +
                     "COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) as revenue " +
                     "FROM transactions " +
                     "WHERE created_at >= DATE('now','-30 days') " +
                     "GROUP BY DATE(created_at) ORDER BY day DESC");
             ResultSet rs = stmt.executeQuery()) {

            System.out.printf("%-12s | %-8s | %-8s | %s%n", "Date", "Total", "Success", "Revenue");
            System.out.println("-------------|----------|----------|------------------");
            while (rs.next()) {
                System.out.printf("%-12s | %-8d | %-8d | KES %,.2f%n",
                        rs.getString("day"),
                        rs.getInt("total"),
                        rs.getInt("success"),
                        rs.getDouble("revenue"));
            }
        } catch (Exception e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }
}
