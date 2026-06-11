package com.mpesa;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ManualProvision — operator tool to manually provision data, SMS, or minutes
 * to a client phone number without going through M-Pesa payment.
 *
 * Usage:
 *   mvn exec:java -Dexec.mainClass="com.mpesa.ManualProvision"
 *
 * Every provision is logged to the transactions table with status MANUAL_PROVISION
 * so it appears in reports and the dashboard.
 */
public class ManualProvision {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║   📦 MANUAL SERVICE PROVISIONING     ║");
        System.out.println("╚══════════════════════════════════════╝");
        System.out.println("Provision data, SMS, or minutes to any");
        System.out.println("client phone number directly.\n");

        ProductionDatabase.initializeDatabase();

        Scanner scanner = AppScanner.get();

        try {
            while (true) {
                System.out.println("─────────────────────────────────────");
                System.out.println("  1. Provision service to a client");
                System.out.println("  2. View recent manual provisions");
                System.out.println("  3. Search client history");
                System.out.println("  4. Exit");
                System.out.println("─────────────────────────────────────");
                System.out.print("Choose option (1-4): ");

                String choice = scanner.nextLine().trim();
                System.out.println();

                switch (choice) {
                    case "1": provisionToClient(scanner); break;
                    case "2": viewRecentProvisions(); break;
                    case "3": searchClientHistory(scanner); break;
                    case "4":
                        System.out.println("👋 Exiting Manual Provision tool.");
                        return;
                    default:
                        System.out.println("❌ Invalid choice.\n");
                }
            }
        } finally {
            // Do NOT close — AppScanner.get() is shared
        }
    }

    // ── Main provision flow ───────────────────────────────────────────────────

    private static void provisionToClient(Scanner scanner) {
        System.out.println("📱 PROVISION SERVICE TO CLIENT");
        System.out.println("══════════════════════════════");

        // Step 1 — phone number
        String phone = promptPhone(scanner);
        if (phone == null) return;

        // Step 2 — show existing client info if known
        showClientSummary(phone);

        // Step 3 — pick service category
        System.out.println("\nService category:");
        System.out.println("  1. 📶 Data");
        System.out.println("  2. 📞 Minutes");
        System.out.println("  3. 💬 SMS");
        System.out.println("  4. 📦 Bundle (Data + Minutes + SMS)");
        System.out.print("Choose category (1-4): ");
        String catChoice = scanner.nextLine().trim();

        String category = categoryFromChoice(catChoice);
        if (category == null) { System.out.println("❌ Invalid category.\n"); return; }

        // Step 4 — list services in that category and let operator pick
        List<ServiceManager.ServicePackage> options = getServicesByCategory(category);
        if (options.isEmpty()) {
            System.out.println("❌ No services found for category: " + category + "\n");
            return;
        }

        System.out.println("\nAvailable " + category + " services:");
        System.out.println("──────────────────────────────────────────");
        for (int i = 0; i < options.size(); i++) {
            ServiceManager.ServicePackage svc = options.get(i);
            System.out.printf("  %2d. %-30s  KES %s%n",
                    i + 1, svc.getDescription(), svc.getAmount());
        }
        System.out.println("──────────────────────────────────────────");
        System.out.print("Select service number: ");

        int serviceIdx;
        try {
            serviceIdx = Integer.parseInt(scanner.nextLine().trim()) - 1;
            if (serviceIdx < 0 || serviceIdx >= options.size()) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            System.out.println("❌ Invalid selection.\n");
            return;
        }

        ServiceManager.ServicePackage selected = options.get(serviceIdx);

        // Step 5 — optional note
        System.out.print("Reason / note (optional, press Enter to skip): ");
        String note = scanner.nextLine().trim();
        if (note.isEmpty()) note = "Manual provision by operator";

        // Step 6 — confirm
        System.out.println("\n┌─────────────────────────────────────┐");
        System.out.println("│         CONFIRM PROVISION            │");
        System.out.println("├─────────────────────────────────────┤");
        System.out.printf("│  Phone   : %-26s│%n", phone);
        System.out.printf("│  Service : %-26s│%n", selected.getDescription());
        System.out.printf("│  Amount  : KES %-23s│%n", selected.getAmount());
        System.out.printf("│  Note    : %-26s│%n", truncate(note, 26));
        System.out.println("└─────────────────────────────────────┘");
        System.out.print("Confirm? (y/n): ");

        if (!scanner.nextLine().trim().equalsIgnoreCase("y")) {
            System.out.println("❌ Provision cancelled.\n");
            return;
        }

        // Step 7 — deliver and log
        deliver(phone, selected, note);
    }

    private static void deliver(String phone, ServiceManager.ServicePackage svc, String note) {
        System.out.println("\n⚙️  Provisioning...");

        // Call the appropriate delivery method
        switch (svc.getCategory().toUpperCase()) {
            case "DATA":
                ServiceDelivery.deliverData(phone, svc.getAmount());
                break;
            case "MINUTES":
                ServiceDelivery.deliverMinutes(phone, svc.getAmount());
                break;
            case "SMS":
                System.out.println("💬 Delivering SMS bundle: " + svc.getDescription() + " to " + phone);
                System.out.println("✅ SMS bundle activated!");
                break;
            case "BUNDLE":
                ServiceDelivery.deliverBundle(phone, svc.getAmount());
                break;
            default:
                System.out.println("⚠️  Unknown category — logging only.");
        }

        // Log to database
        String txId = "MANUAL_" + System.currentTimeMillis();
        ProductionDatabase.saveTransaction(
                txId, phone,
                Double.parseDouble(svc.getAmount()),
                svc.getDescription(),
                svc.getCategory(),
                "MANUAL_PROVISION"
        );

        // Send SMS confirmation to client
        SMSService.sendPaymentConfirmation(phone, svc.getAmount(), svc.getDescription(), txId);

        System.out.println("\n✅ PROVISION COMPLETE");
        System.out.println("   Transaction ID : " + txId);
        System.out.println("   Phone          : " + phone);
        System.out.println("   Service        : " + svc.getDescription());
        System.out.println("   Time           : " + LocalDateTime.now().format(FMT));
        System.out.println("   Note           : " + note + "\n");
    }

    // ── View recent provisions ────────────────────────────────────────────────

    private static void viewRecentProvisions() {
        System.out.println("📋 RECENT MANUAL PROVISIONS (last 20)");
        System.out.println("══════════════════════════════════════");

        String sql = "SELECT transaction_id, phone_number, amount, service_name, created_at " +
                     "FROM transactions WHERE status = 'MANUAL_PROVISION' " +
                     "ORDER BY created_at DESC LIMIT 20";

        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            System.out.printf("%-22s | %-14s | %-8s | %-28s | %s%n",
                    "Transaction ID", "Phone", "Amount", "Service", "Time");
            System.out.println("───────────────────────|────────────────|──────────|──────────────────────────────|────────────────────");

            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-22s | %-14s | KES %-4.0f | %-28s | %s%n",
                        rs.getString("transaction_id"),
                        rs.getString("phone_number"),
                        rs.getDouble("amount"),
                        rs.getString("service_name"),
                        rs.getString("created_at"));
            }
            if (!found) System.out.println("  No manual provisions found.");
            System.out.println();

        } catch (SQLException e) {
            System.out.println("❌ Error: " + e.getMessage() + "\n");
        }
    }

    // ── Search client history ─────────────────────────────────────────────────

    private static void searchClientHistory(Scanner scanner) {
        System.out.println("🔍 CLIENT HISTORY");
        System.out.println("══════════════════");

        String phone = promptPhone(scanner);
        if (phone == null) return;

        showClientSummary(phone);

        String sql = "SELECT transaction_id, amount, service_name, status, created_at " +
                     "FROM transactions WHERE phone_number = ? " +
                     "ORDER BY created_at DESC LIMIT 30";

        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, phone);
            try (ResultSet rs = stmt.executeQuery()) {
                System.out.println("\nTransaction history:");
                System.out.printf("%-22s | %-8s | %-28s | %-18s | %s%n",
                        "Transaction ID", "Amount", "Service", "Status", "Time");
                System.out.println("───────────────────────|──────────|──────────────────────────────|────────────────────|────────────────────");

                boolean found = false;
                while (rs.next()) {
                    found = true;
                    System.out.printf("%-22s | KES %-4.0f | %-28s | %-18s | %s%n",
                            rs.getString("transaction_id"),
                            rs.getDouble("amount"),
                            rs.getString("service_name"),
                            rs.getString("status"),
                            rs.getString("created_at"));
                }
                if (!found) System.out.println("  No transactions found for " + phone);
                System.out.println();
            }

        } catch (SQLException e) {
            System.out.println("❌ Error: " + e.getMessage() + "\n");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String promptPhone(Scanner scanner) {
        System.out.print("Client phone number (e.g. 254712345678 or 0712345678): ");
        String raw = scanner.nextLine().trim();
        String phone = normalizePhone(raw);

        if (!phone.matches("^254[17][0-9]{8}$")) {
            System.out.println("❌ Invalid phone number format. Use 254XXXXXXXXX or 07XXXXXXXXX\n");
            return null;
        }
        return phone;
    }

    private static String normalizePhone(String phone) {
        String clean = phone.replaceAll("[^0-9]", "");
        if (clean.startsWith("254"))  return clean;
        if (clean.startsWith("0"))    return "254" + clean.substring(1);
        if (clean.length() == 9)      return "254" + clean;
        return clean;
    }

    private static void showClientSummary(String phone) {
        String sql = "SELECT full_name, loyalty_tier, total_purchases, total_transactions " +
                     "FROM customers WHERE phone_number = ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phone);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    System.out.println("\n  Client on record:");
                    System.out.println("  Name       : " + rs.getString("full_name"));
                    System.out.println("  Tier       : " + rs.getString("loyalty_tier"));
                    System.out.printf ("  Total spent: KES %.2f (%d transactions)%n",
                            rs.getDouble("total_purchases"), rs.getInt("total_transactions"));
                } else {
                    System.out.println("  ℹ️  New client — not yet in database.");
                }
            }
        } catch (SQLException e) {
            // Non-fatal — just skip the summary
        }
    }

    private static String categoryFromChoice(String choice) {
        switch (choice) {
            case "1": return "DATA";
            case "2": return "MINUTES";
            case "3": return "SMS";
            case "4": return "BUNDLE";
            default:  return null;
        }
    }

    private static List<ServiceManager.ServicePackage> getServicesByCategory(String category) {
        List<ServiceManager.ServicePackage> result = new ArrayList<>();
        for (ServiceManager.ServicePackage svc : ServiceManager.getAllServicesList()) {
            if (svc.getCategory().equalsIgnoreCase(category)) {
                result.add(svc);
            }
        }
        return result;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
