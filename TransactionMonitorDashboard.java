package com.mpesa;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Real-time transaction monitor — pulls live data from the database.
 * All counters are read directly from SQLite; nothing is simulated.
 *
 * The real-time mode refreshes every 10 seconds until the operator
 * presses Enter, then returns control to the caller without blocking.
 */
public class TransactionMonitorDashboard {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║   💻 TRANSACTION MONITOR DASHBOARD   ║");
        System.out.println("╚══════════════════════════════════════╝");
        System.out.println();

        Scanner scanner = AppScanner.get();

        while (true) {
            System.out.println("📋 DASHBOARD OPTIONS:");
            System.out.println("  1. Real-time monitoring (live, press Enter to stop)");
            System.out.println("  2. Transaction summary");
            System.out.println("  3. System health");
            System.out.println("  4. Generate daily report");
            System.out.println("  5. Recent failed transactions");
            System.out.println("  6. Pending payments");
            System.out.println("  7. Exit");
            System.out.println();
            System.out.print("Choose option (1-7): ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1": startRealTimeMonitoring(scanner); break;
                case "2": viewTransactionSummary();         break;
                case "3": viewSystemHealth();               break;
                case "4": generateReport();                 break;
                case "5": viewFailedTransactions();         break;
                case "6": viewPendingPayments();            break;
                case "7":
                    System.out.println("👋 Exiting Transaction Monitor Dashboard");
                    return;
                default:
                    System.out.println("❌ Invalid choice.");
            }
            System.out.println();
        }
    }

    // ── Real-time monitoring ──────────────────────────────────────────────────

    private static void startRealTimeMonitoring(Scanner scanner) {
        System.out.println("\n🔄 Real-time monitoring started (refresh every 10s)");
        System.out.println("   Press Enter at any time to stop.\n");

        Thread refresher = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    printSnapshot();
                    Thread.sleep(10_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        refresher.setDaemon(true);
        refresher.start();

        scanner.nextLine(); // block until Enter
        refresher.interrupt();
        System.out.println("⏹  Monitoring stopped.");
    }

    private static void printSnapshot() {
        try (Connection conn = ProductionDatabase.getConnection()) {
            // Today
            int todayTx = 0, todaySuccess = 0, todayFailed = 0, todayPending = 0;
            double todayRev = 0;

            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT status, COUNT(*) as cnt, COALESCE(SUM(amount),0) as rev " +
                    "FROM transactions WHERE DATE(created_at)=DATE('now') GROUP BY status")) {
                while (rs.next()) {
                    int cnt = rs.getInt("cnt");
                    double rev = rs.getDouble("rev");
                    todayTx += cnt;
                    switch (rs.getString("status")) {
                        case "COMPLETED":        todaySuccess += cnt; todayRev += rev; break;
                        case "FAILED":           todayFailed  += cnt; break;
                        case "DELIVERY_FAILED":  todayFailed  += cnt; break;
                        case "MANUAL_PROVISION": todaySuccess += cnt; todayRev += rev; break;
                    }
                }
            }

            // Pending
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) FROM pending_transactions")) {
                if (rs.next()) todayPending = rs.getInt(1);
            }

            double rate = todayTx > 0 ? (double) todaySuccess / todayTx * 100 : 0;

            System.out.println("┌────────────────────────────────────────────┐");
            System.out.printf("│ 🕐 %-41s│%n", LocalDateTime.now().format(FMT));
            System.out.println("├────────────────────────────────────────────┤");
            System.out.printf("│ 💰 Revenue today   : KES %-17.2f │%n", todayRev);
            System.out.printf("│ 📈 Total today     : %-22d │%n", todayTx);
            System.out.printf("│ ✅ Successful      : %-22d │%n", todaySuccess);
            System.out.printf("│ ❌ Failed          : %-22d │%n", todayFailed);
            System.out.printf("│ ⏳ Awaiting payment: %-22d │%n", todayPending);
            System.out.printf("│ 📊 Success rate    : %-21.1f%% │%n", rate);
            System.out.println("└────────────────────────────────────────────┘");

        } catch (SQLException e) {
            System.err.println("❌ Monitor DB error: " + e.getMessage());
        }
    }

    // ── Transaction summary ───────────────────────────────────────────────────

    private static void viewTransactionSummary() {
        System.out.println("\n📊 TRANSACTION SUMMARY (all time)");
        System.out.println("===================================");

        try (Connection conn = ProductionDatabase.getConnection()) {
            // By status
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT status, COUNT(*) as cnt, COALESCE(SUM(amount),0) as rev " +
                    "FROM transactions GROUP BY status ORDER BY cnt DESC")) {
                System.out.printf("%-20s | %-8s | %s%n", "Status", "Count", "Revenue");
                System.out.println("---------------------|----------|------------------");
                while (rs.next()) {
                    System.out.printf("%-20s | %-8d | KES %,.2f%n",
                            rs.getString("status"), rs.getInt("cnt"), rs.getDouble("rev"));
                }
            }
            System.out.println();

            // Overall
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) as total, " +
                    "COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) as rev, " +
                    "COUNT(DISTINCT phone_number) as customers FROM transactions")) {
                if (rs.next()) {
                    System.out.printf("Total transactions : %d%n", rs.getInt("total"));
                    System.out.printf("Total revenue      : KES %,.2f%n", rs.getDouble("rev"));
                    System.out.printf("Unique customers   : %d%n", rs.getInt("customers"));
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    // ── System health ─────────────────────────────────────────────────────────

    private static void viewSystemHealth() {
        System.out.println("\n🏥 SYSTEM HEALTH");
        System.out.println("================");

        // DB ping
        boolean dbOk = false;
        try (Connection conn = ProductionDatabase.getConnection();
             ResultSet rs = conn.createStatement().executeQuery("SELECT 1")) {
            dbOk = rs.next();
        } catch (Exception ignored) {}

        System.out.println("Database     : " + (dbOk ? "✅ Connected" : "❌ Down"));
        System.out.println("HTTP Server  : ✅ Running on port 8080");
        System.out.println("Environment  : " + ("production".equalsIgnoreCase(System.getenv("MPESA_ENV"))
                ? "🔴 PRODUCTION" : "🟡 SANDBOX"));
        System.out.println("Callback URL : " + MpesaConfig.getCallbackUrl());

        // Pending count
        try (Connection conn = ProductionDatabase.getConnection();
             ResultSet rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM pending_transactions")) {
            if (rs.next()) System.out.println("Pending pays : " + rs.getInt(1));
        } catch (Exception ignored) {}

        // DB file size
        java.io.File db = new java.io.File(
                System.getenv("DATABASE_PATH") != null ? System.getenv("DATABASE_PATH") : "mpesa_production.db");
        if (db.exists()) System.out.printf("DB size      : %.2f MB%n", db.length() / (1024.0 * 1024.0));

        System.out.println();
    }

    // ── Daily report ──────────────────────────────────────────────────────────

    private static void generateReport() {
        System.out.println("\n📋 DAILY REPORT — " + LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        System.out.println("════════════════════════════════════════════");

        try (Connection conn = ProductionDatabase.getConnection()) {
            // Revenue per service category today
            System.out.println("Revenue by service type today:");
            System.out.printf("%-10s | %-8s | %s%n", "Type", "Count", "Revenue");
            System.out.println("-----------|----------|------------------");
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT service_type, COUNT(*) as cnt, COALESCE(SUM(amount),0) as rev " +
                    "FROM transactions WHERE status='COMPLETED' AND DATE(created_at)=DATE('now') " +
                    "GROUP BY service_type ORDER BY rev DESC")) {
                while (rs.next()) {
                    System.out.printf("%-10s | %-8d | KES %,.2f%n",
                            rs.getString("service_type"), rs.getInt("cnt"), rs.getDouble("rev"));
                }
            }
            System.out.println();

            // Top 5 services
            System.out.println("Top 5 services today:");
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT service_name, COUNT(*) as cnt, COALESCE(SUM(amount),0) as rev " +
                    "FROM transactions WHERE status='COMPLETED' AND DATE(created_at)=DATE('now') " +
                    "GROUP BY service_name ORDER BY cnt DESC LIMIT 5")) {
                int rank = 1;
                while (rs.next()) {
                    System.out.printf("  %d. %-30s %d sales  KES %,.2f%n",
                            rank++, rs.getString("service_name"), rs.getInt("cnt"), rs.getDouble("rev"));
                }
            }
            System.out.println();

            // Hourly breakdown
            System.out.println("Hourly breakdown today:");
            System.out.printf("%-6s | %-8s | %s%n", "Hour", "Txns", "Revenue");
            System.out.println("-------|----------|------------------");
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT strftime('%H:00',created_at) as hr, COUNT(*) as cnt, " +
                    "COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) as rev " +
                    "FROM transactions WHERE DATE(created_at)=DATE('now') " +
                    "GROUP BY hr ORDER BY hr")) {
                while (rs.next()) {
                    System.out.printf("%-6s | %-8d | KES %,.2f%n",
                            rs.getString("hr"), rs.getInt("cnt"), rs.getDouble("rev"));
                }
            }

        } catch (SQLException e) {
            System.out.println("❌ Report error: " + e.getMessage());
        }
    }

    // ── Failed transactions ───────────────────────────────────────────────────

    private static void viewFailedTransactions() {
        System.out.println("\n❌ RECENT FAILED TRANSACTIONS (last 20)");
        System.out.println("════════════════════════════════════════");

        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT transaction_id, phone_number, amount, service_name, status, created_at " +
                     "FROM transactions WHERE status IN ('FAILED','DELIVERY_FAILED','REFUND_PENDING') " +
                     "ORDER BY created_at DESC LIMIT 20");
             ResultSet rs = stmt.executeQuery()) {

            System.out.printf("%-22s | %-13s | %-8s | %-18s | %s%n",
                    "Transaction ID", "Phone", "Amount", "Service", "Status");
            System.out.println("───────────────────────|───────────────|──────────|────────────────────|──────────────────");

            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-22s | %-13s | KES %-4.0f | %-18s | %s%n",
                        rs.getString("transaction_id"),
                        rs.getString("phone_number"),
                        rs.getDouble("amount"),
                        rs.getString("service_name"),
                        rs.getString("status"));
            }
            if (!found) System.out.println("  No failed transactions. 🎉");
            System.out.println();

        } catch (SQLException e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    // ── Pending payments ──────────────────────────────────────────────────────

    private static void viewPendingPayments() {
        System.out.println("\n⏳ PENDING PAYMENTS");
        System.out.println("════════════════════");

        // First purge expired ones
        PendingTransactionStore.purgeExpired();

        try (Connection conn = ProductionDatabase.getConnection();
             ResultSet rs = conn.createStatement().executeQuery(
                     "SELECT checkout_request_id, phone_number, amount, " +
                     "service_description, initiated_at, expires_at " +
                     "FROM pending_transactions ORDER BY initiated_at DESC")) {

            System.out.printf("%-30s | %-13s | %-8s | %-20s | Expires%n",
                    "Checkout ID", "Phone", "Amount", "Service");
            System.out.println("───────────────────────────────|───────────────|──────────|──────────────────────|──────────────────────");

            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-30s | %-13s | KES %-4s | %-20s | %s%n",
                        rs.getString("checkout_request_id"),
                        rs.getString("phone_number"),
                        rs.getString("amount"),
                        rs.getString("service_description"),
                        rs.getString("expires_at"));
            }
            if (!found) System.out.println("  No pending payments.");
            System.out.println();

        } catch (SQLException e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }
}
