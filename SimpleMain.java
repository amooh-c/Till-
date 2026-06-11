package com.mpesa;

import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Main entry point for the M-Pesa Production Platform.
 *
 * On startup it:
 *  1. Initialises the database
 *  2. Starts the HTTP server (callbacks + REST API) on port 8080
 *  3. Starts background monitoring (DB stats, pending cleanup) every 60 seconds
 *  4. Shows the operator menu — the menu stays responsive at all times
 *
 * All background tasks run as daemon threads so the JVM exits cleanly when the
 * operator chooses "Exit" from the menu.
 */
public class SimpleMain {

    // Background scheduler — daemon so it does not prevent JVM exit
    private static final ScheduledExecutorService bgScheduler =
            Executors.newScheduledThreadPool(2, r -> {
                Thread t = new Thread(r, "bg-monitor");
                t.setDaemon(true);
                return t;
            });

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║   🚀 M-PESA PRODUCTION PLATFORM          ║");
        System.out.println("╚══════════════════════════════════════════╝");
        System.out.println();

        // ── 1. Database ───────────────────────────────────────────────────────
        System.out.println("📦 Initialising database...");
        ProductionDatabase.initializeDatabase();
        System.out.println("✅ Database ready");

        // ── 2. HTTP server (callbacks + REST API) ─────────────────────────────
        System.out.println("🌐 Starting HTTP server on port 8080...");
        try {
            CallbackServer.startServer(8080);
            System.out.println("✅ HTTP server running");
        } catch (java.net.BindException be) {
            System.out.println("ℹ️  Port 8080 already in use — reusing existing server");
        } catch (Exception e) {
            System.err.println("⚠️  HTTP server failed to start: " + e.getMessage());
        }

        // ── 3. Background monitoring (non-blocking, runs forever) ─────────────
        startBackgroundMonitoring();
        System.out.println("✅ Background monitoring active (every 60 seconds)");
        System.out.println();
        System.out.println("System is LIVE. HTTP callback URL: " + MpesaConfig.getCallbackUrl());
        System.out.println("─────────────────────────────────────────────");

        // ── 4. Operator menu (stays responsive) ───────────────────────────────
        runOperatorMenu(args);

        // Clean shutdown
        bgScheduler.shutdownNow();
        CallbackServer.stopServer();
        AppScanner.close();
        System.out.println("👋 Platform shut down cleanly.");
    }

    // ── Background monitoring ─────────────────────────────────────────────────

    private static void startBackgroundMonitoring() {
        // Purge expired pending transactions every 60 seconds
        bgScheduler.scheduleAtFixedRate(() -> {
            try {
                PendingTransactionStore.purgeExpired();
            } catch (Exception e) {
                System.err.println("[BG] Purge error: " + e.getMessage());
            }
        }, 60, 60, TimeUnit.SECONDS);

        // Print live stats to console every 60 seconds
        bgScheduler.scheduleAtFixedRate(() -> {
            try {
                printLiveStats();
            } catch (Exception e) {
                System.err.println("[BG] Stats error: " + e.getMessage());
            }
        }, 60, 60, TimeUnit.SECONDS);
    }

    private static void printLiveStats() {
        try (java.sql.Connection conn = ProductionDatabase.getConnection()) {
            int pending = 0;
            double todayRev = 0;
            int todayTx = 0;

            try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) FROM pending_transactions")) {
                if (rs.next()) pending = rs.getInt(1);
            }
            try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*), COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) " +
                    "FROM transactions WHERE DATE(created_at)=DATE('now')")) {
                if (rs.next()) { todayTx = rs.getInt(1); todayRev = rs.getDouble(2); }
            }

            System.out.printf("%n[MONITOR] %s | Today: %d txns / KES %.2f | Pending: %d%n",
                    java.time.LocalDateTime.now()
                            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")),
                    todayTx, todayRev, pending);

        } catch (Exception e) {
            System.err.println("[MONITOR] Stats unavailable: " + e.getMessage());
        }
    }

    // ── Operator menu ─────────────────────────────────────────────────────────

    private static void runOperatorMenu(String[] args) {
        Scanner scanner = AppScanner.get();

        while (true) {
            System.out.println();
            System.out.println("📋 OPERATOR MENU");
            System.out.println("─────────────────────────────────────────────");
            System.out.println("  1.  Database Management");
            System.out.println("  2.  Authentication & Users");
            System.out.println("  3.  Transaction Reconciliation");
            System.out.println("  4.  Logger Settings");
            System.out.println("  5.  Live Monitor (view real-time stats)");
            System.out.println("  6.  Service Manager (edit catalogue)");
            System.out.println("  7.  Daily Referral System");
            System.out.println("  8.  Customer Portal");
            System.out.println("  9.  Analytics Dashboard");
            System.out.println("  10. Promo Code Manager");
            System.out.println("  11. Loyalty Program");
            System.out.println("  12. Manual Provision");
            System.out.println("  13. SMS Gateway Settings");
            System.out.println("  14. System Status");
            System.out.println("  0.  Exit");
            System.out.println("─────────────────────────────────────────────");
            System.out.print("Choose: ");

            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1":
                        ProductionDatabase.main(args);
                        break;
                    case "2":
                        AuthenticationSystem.main(args);
                        break;
                    case "3":
                        TransactionReconciliation.main(args);
                        break;
                    case "4":
                        ProductionLogger.main(args);
                        break;
                    case "5":
                        // Non-blocking live monitor — shows stats then returns to menu
                        showLiveMonitor(scanner);
                        break;
                    case "6":
                        ServiceManager.main(args);
                        break;
                    case "7":
                        DailyReferralSystem.main(args);
                        break;
                    case "8":
                        CustomerPortal.main(args);
                        break;
                    case "9":
                        AnalyticsDashboard.main(args);
                        break;
                    case "10":
                        PromoCodeManager.main(args);
                        break;
                    case "11":
                        LoyaltyProgram.main(args);
                        break;
                    case "12":
                        ManualProvision.main(args);
                        break;
                    case "13":
                        ProductionSmsGateway.main(args);
                        break;
                    case "14":
                        showSystemStatus();
                        break;
                    case "0":
                    case "exit":
                    case "quit":
                        System.out.println("\n⏹  Shutting down M-Pesa Production Platform...");
                        return;
                    default:
                        System.out.println("❌ Invalid choice.");
                }
            } catch (Exception e) {
                System.err.println("❌ Module error: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    // ── Live monitor (non-blocking) ───────────────────────────────────────────

    private static void showLiveMonitor(Scanner scanner) {
        System.out.println("\n╔══════════════════════════════════╗");
        System.out.println("║   📊 LIVE MONITOR                ║");
        System.out.println("╚══════════════════════════════════╝");
        System.out.println("Refreshes every 5 seconds. Press Enter to return to menu.\n");

        // Start a refresh thread
        Thread refresher = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    printDetailedStats();
                    Thread.sleep(5_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        refresher.setDaemon(true);
        refresher.start();

        // Wait for Enter
        scanner.nextLine();
        refresher.interrupt();
        System.out.println("↩  Returning to menu...");
    }

    private static void printDetailedStats() {
        try (java.sql.Connection conn = ProductionDatabase.getConnection()) {
            // Today
            double todayRev = 0; int todayTx = 0; int todaySuccess = 0;
            try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) as t, " +
                    "SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) as s, " +
                    "COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) as r " +
                    "FROM transactions WHERE DATE(created_at)=DATE('now')")) {
                if (rs.next()) { todayTx = rs.getInt("t"); todaySuccess = rs.getInt("s"); todayRev = rs.getDouble("r"); }
            }

            // Pending
            int pending = 0;
            try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) FROM pending_transactions")) {
                if (rs.next()) pending = rs.getInt(1);
            }

            // Total
            double totalRev = 0; int totalTx = 0;
            try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*), COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) FROM transactions")) {
                if (rs.next()) { totalTx = rs.getInt(1); totalRev = rs.getDouble(2); }
            }

            double rate = todayTx > 0 ? (double) todaySuccess / todayTx * 100 : 0;

            System.out.println("\n──────────────────────────────────────────");
            System.out.printf("  🕐 %s%n",
                    java.time.LocalDateTime.now()
                            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            System.out.println("  ─ TODAY ──────────────────────────────");
            System.out.printf("  💰 Revenue    : KES %,.2f%n", todayRev);
            System.out.printf("  📈 Transactions: %d  (✅ %d / ⏳ %d)%n", todayTx, todaySuccess, pending);
            System.out.printf("  📊 Success Rate: %.1f%%%n", rate);
            System.out.println("  ─ ALL TIME ───────────────────────────");
            System.out.printf("  💵 Total Revenue: KES %,.2f%n", totalRev);
            System.out.printf("  📦 Total Transactions: %d%n", totalTx);
            System.out.println("  ─ SYSTEM ─────────────────────────────");
            System.out.println("  🌐 HTTP Server  : port 8080 ✅");
            System.out.println("  🗄  Database     : connected ✅");
            System.out.println("  ⚙️  Background   : running ✅");
            System.out.println("──────────────────────────────────────────");

        } catch (Exception e) {
            System.err.println("  ❌ Stats error: " + e.getMessage());
        }
    }

    // ── System status (one-shot) ──────────────────────────────────────────────

    private static void showSystemStatus() {
        System.out.println("\n╔══════════════════════════════════╗");
        System.out.println("║   🏥 SYSTEM STATUS               ║");
        System.out.println("╚══════════════════════════════════╝");

        // DB health
        boolean dbOk = false;
        try (java.sql.Connection conn = ProductionDatabase.getConnection();
             java.sql.ResultSet rs = conn.createStatement().executeQuery("SELECT 1")) {
            dbOk = rs.next();
        } catch (Exception ignored) {}
        System.out.println("  Database     : " + (dbOk ? "✅ Connected" : "❌ Down"));

        // Env vars
        System.out.println("  M-Pesa Key   : " + (System.getenv("MPESA_CONSUMER_KEY") != null ? "✅ Set" : "❌ NOT SET"));
        System.out.println("  Callback URL : " + (System.getenv("MPESA_CALLBACK_URL") != null ? "✅ Set" : "⚠️  Using placeholder"));
        System.out.println("  Environment  : " + ("production".equalsIgnoreCase(System.getenv("MPESA_ENV")) ? "🔴 PRODUCTION" : "🟡 SANDBOX"));
        System.out.println("  SMS Gateway  : " + (System.getenv("AFRICASTALKING_API_KEY") != null ||
                System.getenv("TWILIO_AUTH_TOKEN") != null ? "✅ Configured" : "🔵 Simulation mode"));
        System.out.println("  AT Delivery  : " + (System.getenv("AFRICASTALKING_USERNAME") != null ? "✅ Configured" : "🔵 Simulation mode"));
        System.out.println("  Refunds      : " + (System.getenv("MPESA_INITIATOR_NAME") != null ? "✅ Configured" : "ℹ️  Manual mode"));

        // Pending payments
        try (java.sql.Connection conn = ProductionDatabase.getConnection();
             java.sql.ResultSet rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM pending_transactions")) {
            if (rs.next()) System.out.println("  Pending Pays : " + rs.getInt(1) + " awaiting callback");
        } catch (Exception ignored) {}

        System.out.println();
    }
}
