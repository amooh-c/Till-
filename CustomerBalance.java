package com.mpesa;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Customer wallet, data, and minutes balances — persisted to SQLite.
 */
public class CustomerBalance {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ── Table setup ───────────────────────────────────────────────────────────

    public static void createTable() {
        String sql = "CREATE TABLE IF NOT EXISTS customer_balances (" +
                "phone_number TEXT PRIMARY KEY, " +
                "wallet_balance REAL DEFAULT 0.0, " +
                "data_mb INTEGER DEFAULT 0, " +
                "voice_minutes INTEGER DEFAULT 0, " +
                "updated_at TEXT NOT NULL" +
                ")";
        try (Connection conn = ProductionDatabase.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        } catch (SQLException e) {
            System.err.println("❌ Failed to create customer_balances table: " + e.getMessage());
        }
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public static void checkBalance(String phoneNumber) {
        System.out.println("\n=== CUSTOMER BALANCE ===");
        System.out.println("Phone : " + phoneNumber);
        System.out.println("Time  : " + LocalDateTime.now().format(FMT));

        double[] bal = getBalance(phoneNumber);
        System.out.printf("Wallet  : KES %.2f%n", bal[0]);
        System.out.println("Data    : " + (int) bal[1] + " MB");
        System.out.println("Minutes : " + (int) bal[2]);
        System.out.println("========================\n");
    }

    public static boolean deductFromBalance(String phoneNumber, double amount) {
        double[] bal = getBalance(phoneNumber);
        if (bal[0] < amount) {
            System.out.println("❌ Insufficient balance. Have: KES " + bal[0] + ", Need: KES " + amount);
            return false;
        }
        updateWallet(phoneNumber, bal[0] - amount);
        System.out.printf("💳 Deducted KES %.2f from %s. New balance: KES %.2f%n",
                amount, phoneNumber, bal[0] - amount);
        return true;
    }

    public static void topUpBalance(String phoneNumber, double amount) {
        double[] bal = getBalance(phoneNumber);
        double newBal = bal[0] + amount;
        updateWallet(phoneNumber, newBal);
        System.out.printf("💰 Topped up KES %.2f to %s. New balance: KES %.2f%n",
                amount, phoneNumber, newBal);
        SMSService.sendBalanceUpdate(phoneNumber, String.format("%.2f", newBal));
    }

    public static void addData(String phoneNumber, int megabytes) {
        double[] bal = getBalance(phoneNumber);
        int newMb = (int) bal[1] + megabytes;
        updateData(phoneNumber, newMb);
        System.out.println("📶 Added " + megabytes + "MB to " + phoneNumber +
                ". New data: " + newMb + "MB");
    }

    public static void addMinutes(String phoneNumber, int minutes) {
        double[] bal = getBalance(phoneNumber);
        int newMin = (int) bal[2] + minutes;
        updateMinutes(phoneNumber, newMin);
        System.out.println("📞 Added " + minutes + " minutes to " + phoneNumber +
                ". New total: " + newMin);
    }

    public static boolean hasSufficientBalance(String phoneNumber, double amount) {
        return getBalance(phoneNumber)[0] >= amount;
    }

    public static String getBalanceSummary(String phoneNumber) {
        double[] bal = getBalance(phoneNumber);
        return String.format("Wallet: KES %.2f | Data: %dMB | Minutes: %d",
                bal[0], (int) bal[1], (int) bal[2]);
    }

    public static void displayAllBalances() {
        System.out.println("\n=== ALL CUSTOMER BALANCES ===");
        String sql = "SELECT phone_number, wallet_balance, data_mb, voice_minutes FROM customer_balances ORDER BY wallet_balance DESC";
        try (Connection conn = ProductionDatabase.getConnection();
             ResultSet rs = conn.createStatement().executeQuery(sql)) {
            System.out.printf("%-15s | %-12s | %-8s | %s%n", "Phone", "Wallet", "Data", "Minutes");
            System.out.println("----------------|--------------|----------|--------");
            double total = 0;
            while (rs.next()) {
                double w = rs.getDouble("wallet_balance");
                total += w;
                System.out.printf("%-15s | KES %-8.2f | %-5dMB | %d%n",
                        rs.getString("phone_number"), w,
                        rs.getInt("data_mb"), rs.getInt("voice_minutes"));
            }
            System.out.printf("%nTotal Wallet: KES %.2f%n%n", total);
        } catch (SQLException e) {
            System.out.println("❌ Error: " + e.getMessage());
        }
    }

    // ── Internal DB helpers ───────────────────────────────────────────────────

    /** Returns [walletBalance, dataMb, voiceMinutes] */
    private static double[] getBalance(String phoneNumber) {
        String sql = "SELECT wallet_balance, data_mb, voice_minutes FROM customer_balances WHERE phone_number = ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phoneNumber);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new double[]{rs.getDouble(1), rs.getDouble(2), rs.getDouble(3)};
                }
            }
        } catch (SQLException e) {
            System.err.println("❌ getBalance error: " + e.getMessage());
        }
        return new double[]{0, 0, 0};
    }

    private static void upsert(String phone, double wallet, int dataMb, int minutes) {
        String sql = "INSERT INTO customer_balances (phone_number, wallet_balance, data_mb, voice_minutes, updated_at) " +
                "VALUES (?, ?, ?, ?, ?) ON CONFLICT(phone_number) DO UPDATE SET " +
                "wallet_balance=excluded.wallet_balance, data_mb=excluded.data_mb, " +
                "voice_minutes=excluded.voice_minutes, updated_at=excluded.updated_at";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phone);
            stmt.setDouble(2, wallet);
            stmt.setInt(3, dataMb);
            stmt.setInt(4, minutes);
            stmt.setString(5, LocalDateTime.now().format(FMT));
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ upsert balance error: " + e.getMessage());
        }
    }

    private static void updateWallet(String phone, double wallet) {
        double[] cur = getBalance(phone);
        upsert(phone, wallet, (int) cur[1], (int) cur[2]);
    }

    private static void updateData(String phone, int dataMb) {
        double[] cur = getBalance(phone);
        upsert(phone, cur[0], dataMb, (int) cur[2]);
    }

    private static void updateMinutes(String phone, int minutes) {
        double[] cur = getBalance(phone);
        upsert(phone, cur[0], (int) cur[1], minutes);
    }
}
