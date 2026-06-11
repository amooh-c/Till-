package com.mpesa;

import okhttp3.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Handles refunds via M-Pesa Reversal API.
 * All refunds are persisted to the transactions table with status REFUNDED.
 */
public class RefundService {

    private static final ObjectMapper mapper = new ObjectMapper();
    private static final OkHttpClient http = new OkHttpClient();
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Processes a refund:
     * 1. Validates the original transaction exists in DB
     * 2. Calls M-Pesa Reversal API (or simulates if credentials not set)
     * 3. Saves refund record to DB
     * 4. Sends SMS confirmation to customer
     */
    public static String processRefund(String transactionID, String amount,
                                       String phoneNumber, String reason) {
        String refundID = "REF_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        System.out.println("\n=== PROCESSING REFUND ===");
        System.out.println("Refund ID           : " + refundID);
        System.out.println("Original Transaction: " + transactionID);
        System.out.printf ("Amount              : KES %s%n", amount);
        System.out.println("Phone               : " + phoneNumber);
        System.out.println("Reason              : " + reason);

        try {
            // Validate
            if (!validateRefundRequest(transactionID, amount)) {
                System.err.println("❌ Refund validation failed — aborting.");
                return null;
            }

            // Call M-Pesa Reversal API
            boolean reversed = callMpesaReversalApi(transactionID, amount, phoneNumber, reason);

            // Persist to DB regardless of API result (manual follow-up if needed)
            String status = reversed ? "REFUNDED" : "REFUND_PENDING";
            saveRefundRecord(refundID, transactionID, amount, phoneNumber, reason, status);

            // Update original transaction status
            updateTransactionStatus(transactionID, status);

            // Notify customer
            SMSService.sendRefundConfirmation(phoneNumber, amount, refundID);

            System.out.println("✅ Refund " + (reversed ? "processed" : "queued for manual processing") +
                    " — ID: " + refundID);
            System.out.println("========================\n");
            return refundID;

        } catch (Exception e) {
            System.err.println("❌ Refund error: " + e.getMessage());
            return null;
        }
    }

    /**
     * Validates refund eligibility against the DB.
     */
    public static boolean validateRefundRequest(String transactionID, String amount) {
        if (transactionID == null || transactionID.isEmpty() ||
                amount == null || amount.isEmpty()) {
            System.out.println("❌ Transaction ID and amount are required");
            return false;
        }

        try {
            double requestedAmount = Double.parseDouble(amount);
            if (requestedAmount <= 0) {
                System.out.println("❌ Refund amount must be positive");
                return false;
            }
        } catch (NumberFormatException e) {
            System.out.println("❌ Invalid amount: " + amount);
            return false;
        }

        // Check transaction exists and is COMPLETED
        String sql = "SELECT status, amount, created_at FROM transactions WHERE transaction_id = ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, transactionID);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    System.out.println("❌ Transaction not found: " + transactionID);
                    return false;
                }
                String status = rs.getString("status");
                double txAmount = rs.getDouble("amount");
                String createdAt = rs.getString("created_at");

                if (!"COMPLETED".equals(status) && !"MANUAL_PROVISION".equals(status)) {
                    System.out.println("❌ Cannot refund transaction with status: " + status);
                    return false;
                }

                if (Double.parseDouble(amount) > txAmount) {
                    System.out.printf("❌ Refund amount KES %.2f exceeds transaction amount KES %.2f%n",
                            Double.parseDouble(amount), txAmount);
                    return false;
                }

                // Check 7-day limit
                LocalDateTime created = LocalDateTime.parse(createdAt, FMT);
                if (created.isBefore(LocalDateTime.now().minusDays(7))) {
                    System.out.println("❌ Refund window expired (7 days). Transaction: " + createdAt);
                    return false;
                }
            }
        } catch (SQLException e) {
            System.err.println("❌ Validation DB error: " + e.getMessage());
            return false;
        }

        // Check not already refunded
        String refundCheck = "SELECT COUNT(*) FROM transactions WHERE transaction_id = ? AND status='REFUNDED'";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(refundCheck)) {
            stmt.setString(1, transactionID);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    System.out.println("❌ Transaction already refunded: " + transactionID);
                    return false;
                }
            }
        } catch (SQLException e) {
            System.err.println("❌ Refund check error: " + e.getMessage());
        }

        System.out.println("✅ Refund request validated");
        return true;
    }

    public static void checkRefundStatus(String refundID) {
        System.out.println("\n=== REFUND STATUS ===");
        String sql = "SELECT transaction_id, amount, phone_number, status, created_at " +
                "FROM transactions WHERE transaction_id = ?";
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, refundID);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    System.out.println("Refund ID    : " + refundID);
                    System.out.println("Status       : " + rs.getString("status"));
                    System.out.printf ("Amount       : KES %.2f%n", rs.getDouble("amount"));
                    System.out.println("Phone        : " + rs.getString("phone_number"));
                    System.out.println("Processed At : " + rs.getString("created_at"));
                } else {
                    System.out.println("❌ Refund not found: " + refundID);
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Status check error: " + e.getMessage());
        }
        System.out.println("===================\n");
    }

    // ── M-Pesa Reversal API ───────────────────────────────────────────────────

    private static boolean callMpesaReversalApi(String transactionID, String amount,
                                                 String phoneNumber, String reason) {
        try {
            String initiator = System.getenv("MPESA_INITIATOR_NAME");
            String securityCred = System.getenv("MPESA_SECURITY_CREDENTIAL");

            if (initiator == null || initiator.isEmpty() ||
                    securityCred == null || securityCred.isEmpty()) {
                System.out.println("ℹ️  MPESA_INITIATOR_NAME / MPESA_SECURITY_CREDENTIAL not set.");
                System.out.println("   Refund queued as REFUND_PENDING for manual processing.");
                return false;
            }

            String accessToken = App.getAccessToken();
            String resultUrl   = MpesaConfig.getCallbackUrl().replace("/mpesa/callback", "/mpesa/reversal/result");
            String timeoutUrl  = MpesaConfig.getCallbackUrl().replace("/mpesa/callback", "/mpesa/reversal/timeout");

            RefundRequest req = new RefundRequest(
                    initiator, securityCred, transactionID,
                    amount, phoneNumber, resultUrl, timeoutUrl,
                    reason, "Refund");

            String json = mapper.writeValueAsString(req);
            RequestBody body = RequestBody.create(json,
                    MediaType.parse("application/json; charset=utf-8"));

            String url = App.BASE_URL + "/mpesa/reversal/v1/request";
            Request httpReq = new Request.Builder()
                    .url(url)
                    .post(body)
                    .addHeader("Authorization", "Bearer " + accessToken)
                    .addHeader("Content-Type", "application/json")
                    .build();

            try (Response resp = http.newCall(httpReq).execute()) {
                String result = resp.body().string();
                System.out.println("M-Pesa Reversal Response: " + result);
                // ResponseCode 0 = accepted
                return result.contains("\"ResponseCode\":\"0\"");
            }

        } catch (Exception e) {
            System.err.println("❌ M-Pesa Reversal API error: " + e.getMessage());
            return false;
        }
    }

    // ── DB helpers ────────────────────────────────────────────────────────────

    private static void saveRefundRecord(String refundID, String originalTxID,
                                         String amount, String phoneNumber,
                                         String reason, String status) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT OR IGNORE INTO transactions " +
                     "(transaction_id, phone_number, amount, service_name, service_type, status) " +
                     "VALUES (?, ?, ?, ?, 'REFUND', ?)")) {
            stmt.setString(1, refundID);
            stmt.setString(2, phoneNumber);
            stmt.setDouble(3, Double.parseDouble(amount));
            stmt.setString(4, "Refund for " + originalTxID + ": " + reason);
            stmt.setString(5, status);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ Failed to save refund record: " + e.getMessage());
        }
    }

    private static void updateTransactionStatus(String transactionID, String status) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE transactions SET status = ? WHERE transaction_id = ?")) {
            stmt.setString(1, status);
            stmt.setString(2, transactionID);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ Failed to update transaction status: " + e.getMessage());
        }
    }
}
