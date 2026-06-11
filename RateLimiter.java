package com.mpesa;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Rate limiting and fraud detection for payment requests.
 *
 * Rules (all configurable via env vars):
 *   RATE_MAX_PER_HOUR   — max STK pushes per phone per hour  (default 5)
 *   RATE_MAX_PER_DAY    — max STK pushes per phone per day   (default 20)
 *   RATE_MAX_AMOUNT     — max single transaction amount KES  (default 150000)
 *   RATE_BLOCK_MINUTES  — lockout duration after violation   (default 60)
 */
public class RateLimiter {

    private static final int MAX_PER_HOUR  = intEnv("RATE_MAX_PER_HOUR",  5);
    private static final int MAX_PER_DAY   = intEnv("RATE_MAX_PER_DAY",   20);
    private static final double MAX_AMOUNT = doubleEnv("RATE_MAX_AMOUNT", 150_000);
    private static final int BLOCK_MINUTES = intEnv("RATE_BLOCK_MINUTES", 60);

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ── Table setup ───────────────────────────────────────────────────────────

    public static void createTable() {
        String attempts = "CREATE TABLE IF NOT EXISTS rate_limit_attempts (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "phone_number TEXT NOT NULL, " +
                "attempted_at TEXT NOT NULL" +
                ")";
        String blocks = "CREATE TABLE IF NOT EXISTS rate_limit_blocks (" +
                "phone_number TEXT PRIMARY KEY, " +
                "blocked_until TEXT NOT NULL, " +
                "reason TEXT" +
                ")";
        try (Connection conn = ProductionDatabase.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(attempts);
            stmt.executeUpdate(blocks);
        } catch (SQLException e) {
            System.err.println("❌ Failed to create rate limit tables: " + e.getMessage());
        }
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Returns null if the request is allowed, or an error message if blocked.
     */
    public static String check(String phoneNumber, double amount) {
        // 1. Amount check
        if (amount > MAX_AMOUNT) {
            return "Amount KES " + amount + " exceeds maximum allowed KES " + MAX_AMOUNT;
        }
        if (amount <= 0) {
            return "Invalid amount: " + amount;
        }

        // 2. Block list check
        String blockReason = isBlocked(phoneNumber);
        if (blockReason != null) {
            return "Phone " + phoneNumber + " is temporarily blocked: " + blockReason;
        }

        // 3. Hourly rate check
        int hourlyCount = countAttempts(phoneNumber, 60);
        if (hourlyCount >= MAX_PER_HOUR) {
            block(phoneNumber, "Exceeded " + MAX_PER_HOUR + " requests per hour");
            return "Too many payment attempts. Please wait " + BLOCK_MINUTES + " minutes.";
        }

        // 4. Daily rate check
        int dailyCount = countAttempts(phoneNumber, 60 * 24);
        if (dailyCount >= MAX_PER_DAY) {
            block(phoneNumber, "Exceeded " + MAX_PER_DAY + " requests per day");
            return "Daily payment limit reached. Please try again tomorrow.";
        }

        // 5. Record this attempt
        recordAttempt(phoneNumber);
        return null; // allowed
    }

    public static void recordSuccess(String phoneNumber) {
        // On success, clear any soft blocks
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "DELETE FROM rate_limit_blocks WHERE phone_number = ?")) {
            stmt.setString(1, phoneNumber);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ Rate limiter error: " + e.getMessage());
        }
    }

    public static boolean isPhoneBlocked(String phoneNumber) {
        return isBlocked(phoneNumber) != null;
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private static String isBlocked(String phoneNumber) {
        String sql = "SELECT blocked_until, reason FROM rate_limit_blocks " +
                "WHERE phone_number = ? AND blocked_until > ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phoneNumber);
            stmt.setString(2, LocalDateTime.now().format(FMT));
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getString("reason");
            }
        } catch (SQLException e) {
            System.err.println("❌ isBlocked error: " + e.getMessage());
        }
        return null;
    }

    private static int countAttempts(String phoneNumber, int withinMinutes) {
        String sql = "SELECT COUNT(*) FROM rate_limit_attempts " +
                "WHERE phone_number = ? AND attempted_at > ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phoneNumber);
            stmt.setString(2, LocalDateTime.now().minusMinutes(withinMinutes).format(FMT));
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            System.err.println("❌ countAttempts error: " + e.getMessage());
        }
        return 0;
    }

    private static void recordAttempt(String phoneNumber) {
        String sql = "INSERT INTO rate_limit_attempts (phone_number, attempted_at) VALUES (?, ?)";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phoneNumber);
            stmt.setString(2, LocalDateTime.now().format(FMT));
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ recordAttempt error: " + e.getMessage());
        }
    }

    private static void block(String phoneNumber, String reason) {
        String sql = "INSERT OR REPLACE INTO rate_limit_blocks (phone_number, blocked_until, reason) " +
                "VALUES (?, ?, ?)";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phoneNumber);
            stmt.setString(2, LocalDateTime.now().plusMinutes(BLOCK_MINUTES).format(FMT));
            stmt.setString(3, reason);
            stmt.executeUpdate();
            System.out.println("🚫 Rate limit block: " + phoneNumber + " — " + reason);
        } catch (SQLException e) {
            System.err.println("❌ block error: " + e.getMessage());
        }
    }

    private static int intEnv(String key, int def) {
        try { return Integer.parseInt(System.getenv(key)); } catch (Exception e) { return def; }
    }

    private static double doubleEnv(String key, double def) {
        try { return Double.parseDouble(System.getenv(key)); } catch (Exception e) { return def; }
    }
}
