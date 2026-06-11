package com.mpesa;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * HTTP server that handles:
 *  POST /mpesa/callback   — M-Pesa STK push result (with HMAC verification)
 *  GET  /health           — Docker health check
 *  GET  /api/transactions — Recent transactions (JSON)
 *  GET  /api/analytics    — Summary metrics (JSON)
 *  GET  /api/services     — Service catalogue (JSON)
 *  POST /api/payment      — Initiate STK push
 *  GET  /api/pending      — Pending transactions count
 */
public class CallbackServer {

    private static HttpServer server;
    private static final ObjectMapper mapper = new ObjectMapper();

    // Safaricom sends a security credential in the callback header.
    // Set MPESA_CALLBACK_SECRET to the value Safaricom gives you.
    // If not set, signature check is skipped (dev mode).
    private static final String CALLBACK_SECRET = System.getenv("MPESA_CALLBACK_SECRET");

    public static void startServer(int port) throws IOException {
        // Ensure pending_transactions table exists
        PendingTransactionStore.createTable();

        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(10));

        server.createContext("/mpesa/callback", new CallbackHandler());
        server.createContext("/health",          new HealthHandler());
        server.createContext("/api/transactions",new TransactionsHandler());
        server.createContext("/api/analytics",   new AnalyticsHandler());
        server.createContext("/api/services",    new ServicesHandler());
        server.createContext("/api/payment",     new PaymentHandler());
        server.createContext("/api/pending",     new PendingHandler());

        server.start();
        System.out.println("✅ HTTP server started on port " + port);
        System.out.println("   Callback : http://localhost:" + port + "/mpesa/callback");
        System.out.println("   Health   : http://localhost:" + port + "/health");
        System.out.println("   API      : http://localhost:" + port + "/api/...");
    }

    public static void stopServer() {
        if (server != null) {
            server.stop(2);
            System.out.println("HTTP server stopped");
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    // ── /mpesa/callback ───────────────────────────────────────────────────────

    static class CallbackHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            try {
                String body = readBody(ex);

                // HMAC signature verification
                if (CALLBACK_SECRET != null && !CALLBACK_SECRET.isEmpty()) {
                    String sig = ex.getRequestHeaders().getFirst("X-Safaricom-Signature");
                    if (!verifySignature(body, sig)) {
                        System.err.println("⚠️  Callback signature mismatch — rejected");
                        sendJson(ex, 401, "{\"ResultCode\":1,\"ResultDesc\":\"Unauthorized\"}");
                        return;
                    }
                }

                processCallback(body);
                sendJson(ex, 200, "{\"ResultCode\":0,\"ResultDesc\":\"Success\"}");

            } catch (Exception e) {
                System.err.println("❌ Callback error: " + e.getMessage());
                sendJson(ex, 500, "{\"ResultCode\":1,\"ResultDesc\":\"Error\"}");
            }
        }
    }

    private static void processCallback(String body) throws Exception {
        JsonNode root = mapper.readTree(body);
        JsonNode stk  = root.path("Body").path("stkCallback");

        String checkoutRequestId = stk.path("CheckoutRequestID").asText();
        String merchantRequestId = stk.path("MerchantRequestID").asText();
        int    resultCode        = stk.path("ResultCode").asInt(-1);
        String resultDesc        = stk.path("ResultDesc").asText();

        System.out.println("=== M-PESA CALLBACK ===");
        System.out.println("CheckoutRequestID : " + checkoutRequestId);
        System.out.println("ResultCode        : " + resultCode + " (" + resultDesc + ")");

        if (resultCode == 0) {
            // Extract metadata
            String mpesaReceipt = null;
            double amount       = 0;
            String phone        = null;

            JsonNode items = stk.path("CallbackMetadata").path("Item");
            if (items.isArray()) {
                for (JsonNode item : items) {
                    String name  = item.path("Name").asText();
                    String value = item.path("Value").asText();
                    switch (name) {
                        case "MpesaReceiptNumber": mpesaReceipt = value; break;
                        case "Amount":             amount = Double.parseDouble(value); break;
                        case "PhoneNumber":        phone  = value; break;
                    }
                }
            }

            System.out.println("✅ PAYMENT CONFIRMED — Receipt: " + mpesaReceipt +
                    " | Amount: KES " + amount + " | Phone: " + phone);

            ServiceDelivery.deliverFromCallback(checkoutRequestId, mpesaReceipt, amount);

        } else {
            System.out.println("❌ PAYMENT FAILED: " + resultDesc);

            // Look up pending to notify customer
            PendingTransaction pt = PendingTransactionStore.find(checkoutRequestId);
            if (pt != null) {
                SMSService.sendFailedPaymentNotification(
                        pt.getPhoneNumber(), pt.getAmount(), resultDesc);
                ProductionDatabase.saveTransaction(
                        "FAILED_" + checkoutRequestId, pt.getPhoneNumber(),
                        Double.parseDouble(pt.getAmount()),
                        pt.getServiceDescription(), pt.getServiceCategory(), "FAILED");
                PendingTransactionStore.delete(checkoutRequestId);
            }
        }
        System.out.println("=======================");
    }

    private static boolean verifySignature(String body, String signature) {
        if (signature == null) return false;
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(
                    CALLBACK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            String expected = Base64.getEncoder().encodeToString(hash);
            return expected.equals(signature);
        } catch (Exception e) {
            return false;
        }
    }

    // ── /health ───────────────────────────────────────────────────────────────

    static class HealthHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            boolean dbOk = false;
            try (Connection conn = ProductionDatabase.getConnection();
                 ResultSet rs = conn.createStatement().executeQuery("SELECT 1")) {
                dbOk = rs.next();
            } catch (Exception ignored) {}

            String status = dbOk ? "ok" : "degraded";
            int    code   = dbOk ? 200  : 503;
            sendJson(ex, code,
                    "{\"status\":\"" + status + "\",\"db\":\"" + (dbOk ? "ok" : "error") + "\"}");
        }
    }

    // ── /api/transactions ─────────────────────────────────────────────────────

    static class TransactionsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"GET".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}"); return;
            }
            try (Connection conn = ProductionDatabase.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT transaction_id, phone_number, amount, service_name, " +
                         "service_type, status, mpesa_receipt, created_at " +
                         "FROM transactions ORDER BY created_at DESC LIMIT 50");
                 ResultSet rs = stmt.executeQuery()) {

                StringBuilder sb = new StringBuilder("[");
                boolean first = true;
                while (rs.next()) {
                    if (!first) sb.append(",");
                    first = false;
                    sb.append("{")
                      .append("\"id\":\"").append(esc(rs.getString("transaction_id"))).append("\",")
                      .append("\"phone\":\"").append(esc(rs.getString("phone_number"))).append("\",")
                      .append("\"amount\":").append(rs.getDouble("amount")).append(",")
                      .append("\"service\":\"").append(esc(rs.getString("service_name"))).append("\",")
                      .append("\"type\":\"").append(esc(rs.getString("service_type"))).append("\",")
                      .append("\"status\":\"").append(esc(rs.getString("status"))).append("\",")
                      .append("\"receipt\":\"").append(esc(rs.getString("mpesa_receipt"))).append("\",")
                      .append("\"time\":\"").append(esc(rs.getString("created_at"))).append("\"")
                      .append("}");
                }
                sb.append("]");
                sendJson(ex, 200, sb.toString());

            } catch (SQLException e) {
                sendJson(ex, 500, "{\"error\":\"" + esc(e.getMessage()) + "\"}");
            }
        }
    }

    // ── /api/analytics ────────────────────────────────────────────────────────

    static class AnalyticsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"GET".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}"); return;
            }
            try (Connection conn = ProductionDatabase.getConnection()) {
                // Today's stats
                double todayRevenue = 0; int todayTx = 0; int todaySuccess = 0;
                try (PreparedStatement s = conn.prepareStatement(
                        "SELECT COUNT(*) as cnt, " +
                        "COALESCE(SUM(CASE WHEN status='COMPLETED' THEN amount ELSE 0 END),0) as rev, " +
                        "SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) as succ " +
                        "FROM transactions WHERE DATE(created_at)=DATE('now')");
                     ResultSet rs = s.executeQuery()) {
                    if (rs.next()) {
                        todayTx      = rs.getInt("cnt");
                        todayRevenue = rs.getDouble("rev");
                        todaySuccess = rs.getInt("succ");
                    }
                }

                // Total customers
                int customers = 0;
                try (ResultSet rs = conn.createStatement().executeQuery(
                        "SELECT COUNT(DISTINCT phone_number) FROM transactions")) {
                    if (rs.next()) customers = rs.getInt(1);
                }

                // Pending count
                int pending = 0;
                try (ResultSet rs = conn.createStatement().executeQuery(
                        "SELECT COUNT(*) FROM pending_transactions")) {
                    if (rs.next()) pending = rs.getInt(1);
                }

                double rate = todayTx > 0 ? (double) todaySuccess / todayTx * 100 : 0;

                String json = String.format(
                        "{\"todayRevenue\":%.2f,\"todayTransactions\":%d," +
                        "\"todaySuccess\":%d,\"successRate\":%.1f," +
                        "\"totalCustomers\":%d,\"pendingPayments\":%d}",
                        todayRevenue, todayTx, todaySuccess, rate, customers, pending);

                sendJson(ex, 200, json);

            } catch (SQLException e) {
                sendJson(ex, 500, "{\"error\":\"" + esc(e.getMessage()) + "\"}");
            }
        }
    }

    // ── /api/services ─────────────────────────────────────────────────────────

    static class ServicesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"GET".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}"); return;
            }
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (ServiceManager.ServicePackage svc : ServiceManager.getAllServicesList()) {
                if (!first) sb.append(",");
                first = false;
                sb.append("{")
                  .append("\"amount\":\"").append(esc(svc.getAmount())).append("\",")
                  .append("\"type\":\"").append(esc(svc.getType())).append("\",")
                  .append("\"description\":\"").append(esc(svc.getDescription())).append("\",")
                  .append("\"category\":\"").append(esc(svc.getCategory())).append("\"")
                  .append("}");
            }
            sb.append("]");
            sendJson(ex, 200, sb.toString());
        }
    }

    // ── /api/payment ──────────────────────────────────────────────────────────

    static class PaymentHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}"); return;
            }
            try {
                String body = readBody(ex);
                JsonNode req = mapper.readTree(body);

                String phone    = req.path("phone").asText();
                String amount   = req.path("amount").asText();
                String tillNo   = req.path("tillNumber").asText(MpesaConfig.getBusinessShortCode());
                String service  = req.path("service").asText("Service");
                String category = req.path("category").asText("DATA");

                if (phone.isEmpty() || amount.isEmpty()) {
                    sendJson(ex, 400, "{\"error\":\"phone and amount are required\"}");
                    return;
                }

                // Validate and parse amount
                double amountVal;
                try {
                    amountVal = Double.parseDouble(amount);
                } catch (NumberFormatException nfe) {
                    sendJson(ex, 400, "{\"error\":\"Invalid amount — must be a number\"}");
                    return;
                }

                // Rate limit check
                String limitError = RateLimiter.check(phone, amountVal);
                if (limitError != null) {
                    sendJson(ex, 429, "{\"error\":\"" + esc(limitError) + "\"}");
                    return;
                }

                // Initiate STK push
                String accessToken = App.getAccessToken();
                PaymentRequest pr  = new PaymentRequest(amount, phone, tillNo, service);
                String result      = App.processStkPushForPayment(accessToken, pr);

                // Parse checkoutRequestId from result
                JsonNode resultNode = mapper.readTree(result);
                String checkoutId   = resultNode.path("CheckoutRequestID").asText();
                String merchantId   = resultNode.path("MerchantRequestID").asText();

                if (!checkoutId.isEmpty()) {
                    // Store pending transaction so callback can deliver the service
                    PendingTransactionStore.save(new PendingTransaction(
                            checkoutId, merchantId, phone, amount, service, category));
                    sendJson(ex, 200,
                            "{\"success\":true,\"checkoutRequestId\":\"" + esc(checkoutId) + "\"," +
                            "\"message\":\"STK push sent to " + esc(phone) + "\"}");
                } else {
                    sendJson(ex, 500, "{\"success\":false,\"error\":\"" + esc(result) + "\"}");
                }

            } catch (Exception e) {
                sendJson(ex, 500, "{\"error\":\"" + esc(e.getMessage()) + "\"}");
            }
        }
    }

    // ── /api/pending ──────────────────────────────────────────────────────────

    static class PendingHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            PendingTransactionStore.purgeExpired();
            try (Connection conn = ProductionDatabase.getConnection();
                 ResultSet rs = conn.createStatement().executeQuery(
                         "SELECT checkout_request_id, phone_number, amount, " +
                         "service_description, initiated_at FROM pending_transactions " +
                         "ORDER BY initiated_at DESC")) {

                StringBuilder sb = new StringBuilder("[");
                boolean first = true;
                while (rs.next()) {
                    if (!first) sb.append(",");
                    first = false;
                    sb.append("{")
                      .append("\"checkoutId\":\"").append(esc(rs.getString("checkout_request_id"))).append("\",")
                      .append("\"phone\":\"").append(esc(rs.getString("phone_number"))).append("\",")
                      .append("\"amount\":").append(rs.getDouble("amount")).append(",")
                      .append("\"service\":\"").append(esc(rs.getString("service_description"))).append("\",")
                      .append("\"initiatedAt\":\"").append(esc(rs.getString("initiated_at"))).append("\"")
                      .append("}");
                }
                sb.append("]");
                sendJson(ex, 200, sb.toString());

            } catch (SQLException e) {
                sendJson(ex, 500, "{\"error\":\"" + esc(e.getMessage()) + "\"}");
            }
        }
    }

    // ── Utility ───────────────────────────────────────────────────────────────

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    public static TransactionCallback getCallback(String checkoutRequestID) {
        return null; // Legacy — use PendingTransactionStore instead
    }
}
