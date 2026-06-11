package com.mpesa;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Persists pending STK-push transactions to SQLite so they survive restarts
 * and can be looked up when the M-Pesa callback arrives.
 */
public class PendingTransactionStore {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void createTable() {
        String sql = "CREATE TABLE IF NOT EXISTS pending_transactions (" +
                "checkout_request_id TEXT PRIMARY KEY, " +
                "merchant_request_id TEXT, " +
                "phone_number TEXT NOT NULL, " +
                "amount TEXT NOT NULL, " +
                "service_description TEXT NOT NULL, " +
                "service_category TEXT NOT NULL, " +
                "initiated_at TEXT NOT NULL, " +
                "expires_at TEXT NOT NULL" +
                ")";
        try (Connection conn = ProductionDatabase.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        } catch (SQLException e) {
            System.err.println("❌ Failed to create pending_transactions table: " + e.getMessage());
        }
    }

    public static void save(PendingTransaction pt) {
        String sql = "INSERT OR REPLACE INTO pending_transactions " +
                "(checkout_request_id, merchant_request_id, phone_number, amount, " +
                "service_description, service_category, initiated_at, expires_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, pt.getCheckoutRequestId());
            stmt.setString(2, pt.getMerchantRequestId());
            stmt.setString(3, pt.getPhoneNumber());
            stmt.setString(4, pt.getAmount());
            stmt.setString(5, pt.getServiceDescription());
            stmt.setString(6, pt.getServiceCategory());
            stmt.setString(7, LocalDateTime.now().format(FMT));
            // Expire after 5 minutes — M-Pesa STK push timeout
            stmt.setString(8, LocalDateTime.now().plusMinutes(5).format(FMT));
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ Failed to save pending transaction: " + e.getMessage());
        }
    }

    public static PendingTransaction find(String checkoutRequestId) {
        String sql = "SELECT * FROM pending_transactions WHERE checkout_request_id = ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, checkoutRequestId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new PendingTransaction(
                            rs.getString("checkout_request_id"),
                            rs.getString("merchant_request_id"),
                            rs.getString("phone_number"),
                            rs.getString("amount"),
                            rs.getString("service_description"),
                            rs.getString("service_category")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("❌ Failed to find pending transaction: " + e.getMessage());
        }
        return null;
    }

    public static void delete(String checkoutRequestId) {
        String sql = "DELETE FROM pending_transactions WHERE checkout_request_id = ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, checkoutRequestId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ Failed to delete pending transaction: " + e.getMessage());
        }
    }

    /** Remove expired entries (older than 5 minutes) */
    public static void purgeExpired() {
        String sql = "DELETE FROM pending_transactions WHERE expires_at < ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, LocalDateTime.now().format(FMT));
            int deleted = stmt.executeUpdate();
            if (deleted > 0) {
                System.out.println("🧹 Purged " + deleted + " expired pending transaction(s)");
            }
        } catch (SQLException e) {
            System.err.println("❌ Failed to purge expired transactions: " + e.getMessage());
        }
    }
}
