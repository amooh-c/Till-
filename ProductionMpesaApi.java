package com.mpesa;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import org.json.JSONObject;
import org.json.JSONArray;

public class ProductionMpesaApi {
    private static final String PRODUCTION_BASE_URL = "https://api.safaricom.co.ke";
    private static final String SANDBOX_BASE_URL = "https://sandbox.safaricom.co.ke";
    
    // All credentials are loaded from environment variables — never hardcode them here.
    // Production: set MPESA_PROD_CONSUMER_KEY, MPESA_PROD_CONSUMER_SECRET,
    //             MPESA_PROD_PASSKEY, MPESA_PROD_SHORTCODE
    // Sandbox:    set MPESA_CONSUMER_KEY, MPESA_CONSUMER_SECRET,
    //             MPESA_PASSKEY, MPESA_BUSINESS_SHORT_CODE
    private static final String PRODUCTION_CONSUMER_KEY    = System.getenv("MPESA_PROD_CONSUMER_KEY");
    private static final String PRODUCTION_CONSUMER_SECRET = System.getenv("MPESA_PROD_CONSUMER_SECRET");
    private static final String PRODUCTION_PASSKEY         = System.getenv("MPESA_PROD_PASSKEY");
    private static final String PRODUCTION_SHORTCODE       = System.getenv("MPESA_PROD_SHORTCODE");

    private static final String SANDBOX_CONSUMER_KEY    = System.getenv("MPESA_CONSUMER_KEY");
    private static final String SANDBOX_CONSUMER_SECRET = System.getenv("MPESA_CONSUMER_SECRET");
    private static final String SANDBOX_PASSKEY         = System.getenv("MPESA_PASSKEY");
    private static final String SANDBOX_SHORTCODE       =
            System.getenv("MPESA_BUSINESS_SHORT_CODE") != null ? System.getenv("MPESA_BUSINESS_SHORT_CODE") : "174379";
    
    private static final DateTimeFormatter MPESA_TIMESTAMP_FMT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneId.systemDefault());

    private static String generateMpesaTimestamp() {
        return MPESA_TIMESTAMP_FMT.format(Instant.now());
    }

    private static boolean productionMode = false;
    private static String accessToken = null;
    private static long tokenExpiryTime = 0;
    
    public static void main(String[] args) {
        System.out.println("🚀 PRODUCTION M-PESA API SYSTEM");
        System.out.println("================================");
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.println("\n📋 PRODUCTION OPTIONS:");
                System.out.println("1. Switch to Production Mode");
                System.out.println("2. Switch to Sandbox Mode");
                System.out.println("3. Test API Connection");
                System.out.println("4. Process Real Payment");
                System.out.println("5. Check Transaction Status");
                System.out.println("6. View Account Balance");
                System.out.println("7. Generate Transaction Report");
                System.out.println("8. Exit");
                System.out.println();
                System.out.print("Current Mode: " + (productionMode ? "🔴 PRODUCTION" : "🟡 SANDBOX"));
                System.out.print("Choose option (1-8): ");
                
                String choice = scanner.nextLine().trim();
                
                switch (choice) {
                    case "1":
                        enableProductionMode(scanner);
                        break;
                    case "2":
                        enableSandboxMode();
                        break;
                    case "3":
                        testApiConnection();
                        break;
                    case "4":
                        processRealPayment(scanner);
                        break;
                    case "5":
                        checkTransactionStatus(scanner);
                        break;
                    case "6":
                        checkAccountBalance();
                        break;
                    case "7":
                        generateTransactionReport();
                        break;
                    case "8":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            }
        } finally {
        }
    }
    
    private static void enableProductionMode(Scanner scanner) {
        System.out.println("\n🔴 PRODUCTION MODE SETUP");
        System.out.println("==========================");
        System.out.println("⚠️  WARNING: This will use REAL M-Pesa transactions!");
        System.out.println("💰 Real money will be charged to customers!");
        System.out.println();
        
        System.out.print("Type 'CONFIRM' to enable production mode: ");
        String confirmation = scanner.nextLine().trim();
        
        if ("CONFIRM".equals(confirmation)) {
            System.out.print("Enter Production Consumer Key: ");
            String consumerKey = scanner.nextLine().trim();
            
            System.out.print("Enter Production Consumer Secret: ");
            String consumerSecret = scanner.nextLine().trim();
            
            System.out.print("Enter Production Passkey: ");
            String passkey = scanner.nextLine().trim();
            
            System.out.print("Enter Production Shortcode: ");
            String shortcode = scanner.nextLine().trim();
            
            // Validate credentials (basic validation)
            if (consumerKey.length() > 10 && consumerSecret.length() > 10 && passkey.length() > 10) {
                productionMode = true;
                System.out.println("✅ Production mode enabled!");
                System.out.println("🔴 REAL TRANSACTIONS WILL BE PROCESSED!");
            } else {
                System.out.println("❌ Invalid credentials. Production mode not enabled.");
            }
        } else {
            System.out.println("❌ Production mode not enabled.");
        }
    }
    
    private static void enableSandboxMode() {
        productionMode = false;
        accessToken = null;
        tokenExpiryTime = 0;
        System.out.println("✅ Sandbox mode enabled (for testing)");
    }
    
    private static void testApiConnection() {
        System.out.println("\n🔍 TESTING API CONNECTION");
        System.out.println("==========================");
        
        try {
            String token = getAccessToken();
            if (token != null) {
                System.out.println("✅ API Connection Successful!");
                System.out.println("🔑 Access Token: " + token.substring(0, 20) + "...");
                System.out.println("🌐 Base URL: " + (productionMode ? PRODUCTION_BASE_URL : SANDBOX_BASE_URL));
            } else {
                System.out.println("❌ API Connection Failed!");
            }
        } catch (Exception e) {
            System.out.println("❌ Connection Error: " + e.getMessage());
        }
    }
    
    private static void processRealPayment(Scanner scanner) {
        System.out.println("\n💰 PROCESS REAL PAYMENT");
        System.out.println("=========================");
        System.out.println("⚠️  " + (productionMode ? "REAL MONEY WILL BE CHARGED!" : "SANDBOX MODE - No real charges"));
        System.out.println();
        
        try {
            System.out.print("Enter Customer Phone Number (2547XXXXXXXX): ");
            String phoneNumber = scanner.nextLine().trim();
            
            System.out.print("Enter Amount (KES): ");
            String amount = scanner.nextLine().trim();
            
            System.out.print("Enter Account Reference: ");
            String accountReference = scanner.nextLine().trim();
            
            System.out.print("Enter Transaction Description: ");
            String description = scanner.nextLine().trim();
            
            // Validate inputs
            if (!isValidPhoneNumber(phoneNumber)) {
                System.out.println("❌ Invalid phone number format");
                return;
            }
            
            if (!isValidAmount(amount)) {
                System.out.println("❌ Invalid amount");
                return;
            }
            
            // Process payment
            String response = initiateStkPush(phoneNumber, amount, accountReference, description);
            
            if (response != null) {
                System.out.println("✅ Payment Request Sent!");
                System.out.println("📱 Customer should receive M-Pesa prompt");
                System.out.println("🔍 Response: " + response);
                
                // Save transaction for tracking
                saveTransaction(phoneNumber, amount, accountReference, description, response);
            } else {
                System.out.println("❌ Payment Request Failed!");
            }
            
        } catch (Exception e) {
            System.out.println("❌ Payment Error: " + e.getMessage());
        }
    }
    
    private static void checkTransactionStatus(Scanner scanner) {
        System.out.println("\n🔍 CHECK TRANSACTION STATUS");
        System.out.println("============================");
        
        System.out.print("Enter Checkout Request ID: ");
        String checkoutRequestId = scanner.nextLine().trim();
        
        try {
            String status = queryTransactionStatus(checkoutRequestId);
            if (status != null) {
                System.out.println("✅ Transaction Status Retrieved:");
                System.out.println(status);
            } else {
                System.out.println("❌ Failed to retrieve transaction status");
            }
        } catch (Exception e) {
            System.out.println("❌ Status Check Error: " + e.getMessage());
        }
    }
    
    private static void checkAccountBalance() {
        System.out.println("\n💳 CHECK ACCOUNT BALANCE");
        System.out.println("========================");
        
        try {
            String balance = getAccountBalance();
            if (balance != null) {
                System.out.println("✅ Account Balance Retrieved:");
                System.out.println(balance);
            } else {
                System.out.println("❌ Failed to retrieve account balance");
            }
        } catch (Exception e) {
            System.out.println("❌ Balance Check Error: " + e.getMessage());
        }
    }
    
    private static void generateTransactionReport() {
        System.out.println("\n📊 TRANSACTION REPORT");
        System.out.println("====================");

        try (java.sql.Connection conn = ProductionDatabase.getConnection()) {
            try (java.sql.PreparedStatement stmt = conn.prepareStatement(
                    "SELECT COUNT(*) AS total, COALESCE(SUM(amount),0) AS revenue FROM transactions WHERE status='COMPLETED'");
                 java.sql.ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    System.out.println("💰 Total Transactions: " + rs.getInt("total"));
                    System.out.printf("💵 Total Revenue: KES %.2f%n", rs.getDouble("revenue"));
                }
            }
            try (java.sql.PreparedStatement stmt = conn.prepareStatement(
                    "SELECT COUNT(*) AS total, SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) AS success FROM transactions");
                 java.sql.ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int total = rs.getInt("total");
                    int success = rs.getInt("success");
                    System.out.printf("✅ Success Rate: %.1f%%%n",
                            total > 0 ? (success * 100.0 / total) : 0);
                }
            }
            try (java.sql.PreparedStatement stmt = conn.prepareStatement(
                    "SELECT COUNT(*) AS refunds FROM transactions WHERE status='REFUNDED'");
                 java.sql.ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) System.out.println("🔄 Refunds: " + rs.getInt("refunds"));
            }
            try (java.sql.PreparedStatement stmt = conn.prepareStatement(
                    "SELECT COUNT(DISTINCT phone_number) AS customers FROM transactions");
                 java.sql.ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) System.out.println("📱 Unique Customers: " + rs.getInt("customers"));
            }
            System.out.println("\n📈 Top Services:");
            try (java.sql.PreparedStatement stmt = conn.prepareStatement(
                    "SELECT service_name, COUNT(*) AS cnt FROM transactions WHERE status='COMPLETED' " +
                    "GROUP BY service_name ORDER BY cnt DESC LIMIT 5");
                 java.sql.ResultSet rs = stmt.executeQuery()) {
                int rank = 1;
                while (rs.next()) {
                    System.out.println(rank++ + ". " + rs.getString("service_name") +
                            " - " + rs.getInt("cnt") + " transactions");
                }
            }
        } catch (java.sql.SQLException e) {
            System.out.println("❌ Report Error: " + e.getMessage());
        }
    }
    
    // Core API Methods
    private static String getAccessToken() throws Exception {
        // Check if token is still valid
        if (accessToken != null && System.currentTimeMillis() < tokenExpiryTime) {
            return accessToken;
        }
        
        String baseUrl = productionMode ? PRODUCTION_BASE_URL : SANDBOX_BASE_URL;
        String consumerKey = productionMode ? PRODUCTION_CONSUMER_KEY : SANDBOX_CONSUMER_KEY;
        String consumerSecret = productionMode ? PRODUCTION_CONSUMER_SECRET : SANDBOX_CONSUMER_SECRET;
        
        String url = baseUrl + "/oauth/v1/generate?grant_type=client_credentials";
        String auth = Base64.getEncoder().encodeToString((consumerKey + ":" + consumerSecret).getBytes());
        
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Authorization", "Basic " + auth);
        
        int responseCode = connection.getResponseCode();
        if (responseCode == 200) {
            BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();
            
            // Parse JSON response
            JSONObject json = new JSONObject(response.toString());
            accessToken = json.getString("access_token");
            tokenExpiryTime = System.currentTimeMillis() + (json.getLong("expires_in") * 1000) - 60000; // Refresh 1 minute early
            
            return accessToken;
        } else {
            throw new Exception("Failed to get access token. Response code: " + responseCode);
        }
    }
    
    private static String initiateStkPush(String phoneNumber, String amount, String accountRef, String description) throws Exception {
        String baseUrl = productionMode ? PRODUCTION_BASE_URL : SANDBOX_BASE_URL;
        String shortcode = productionMode ? PRODUCTION_SHORTCODE : SANDBOX_SHORTCODE;
        String passkey = productionMode ? PRODUCTION_PASSKEY : SANDBOX_PASSKEY;
        
        String url = baseUrl + "/mpesa/stkpush/v1/processrequest";
        String token = getAccessToken();
        
        // Generate timestamp and password (Safaricom requires yyyyMMddHHmmss format)
        String timestamp = generateMpesaTimestamp();
        String password = Base64.getEncoder().encodeToString(
            (shortcode + passkey + timestamp).getBytes(StandardCharsets.UTF_8)
        );
        
        // Create request body
        JSONObject requestBody = new JSONObject();
        requestBody.put("BusinessShortCode", shortcode);
        requestBody.put("Password", password);
        requestBody.put("Timestamp", timestamp);
        requestBody.put("TransactionType", "CustomerPayBillOnline");
        requestBody.put("Amount", amount);
        requestBody.put("PartyA", phoneNumber);
        requestBody.put("PartyB", shortcode);
        requestBody.put("PhoneNumber", phoneNumber);
        requestBody.put("CallBackURL", MpesaConfig.getCallbackUrl());
        requestBody.put("AccountReference", accountRef);
        requestBody.put("TransactionDesc", description);
        
        // Send request
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setDoOutput(true);
        
        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
            os.write(input, 0, input.length);
        }
        
        int responseCode = connection.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
            responseCode == 200 ? connection.getInputStream() : connection.getErrorStream()
        ));
        
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();
        
        if (responseCode == 200) {
            return response.toString();
        } else {
            throw new Exception("STK Push failed. Response: " + response.toString());
        }
    }
    
    private static String queryTransactionStatus(String checkoutRequestId) throws Exception {
        String baseUrl = productionMode ? PRODUCTION_BASE_URL : SANDBOX_BASE_URL;
        String shortcode = productionMode ? PRODUCTION_SHORTCODE : SANDBOX_SHORTCODE;
        String passkey = productionMode ? PRODUCTION_PASSKEY : SANDBOX_PASSKEY;
        
        String url = baseUrl + "/mpesa/stkpushquery/v1/query";
        String token = getAccessToken();
        
        String timestamp = generateMpesaTimestamp();
        String password = Base64.getEncoder().encodeToString(
            (shortcode + passkey + timestamp).getBytes(StandardCharsets.UTF_8)
        );
        
        JSONObject requestBody = new JSONObject();
        requestBody.put("BusinessShortCode", shortcode);
        requestBody.put("Password", password);
        requestBody.put("Timestamp", timestamp);
        requestBody.put("CheckoutRequestID", checkoutRequestId);
        
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setDoOutput(true);
        
        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
            os.write(input, 0, input.length);
        }
        
        int responseCode = connection.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
            responseCode == 200 ? connection.getInputStream() : connection.getErrorStream()
        ));
        
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();
        
        if (responseCode == 200) {
            return response.toString();
        } else {
            throw new Exception("Transaction status query failed. Response: " + response.toString());
        }
    }
    
    private static String getAccountBalance() throws Exception {
        String initiator    = System.getenv("MPESA_INITIATOR_NAME");
        String securityCred = System.getenv("MPESA_SECURITY_CREDENTIAL");
        String callbackBase = MpesaConfig.getCallbackUrl()
                .replace("/mpesa/callback", "");

        if (initiator == null || initiator.isEmpty() ||
                securityCred == null || securityCred.isEmpty()) {
            return "{\"error\":\"MPESA_INITIATOR_NAME and MPESA_SECURITY_CREDENTIAL must be set\"}";
        }

        String baseUrl = productionMode ? PRODUCTION_BASE_URL : SANDBOX_BASE_URL;
        String token   = getAccessToken();
        String url     = baseUrl + "/mpesa/accountbalance/v1/query";

        JSONObject requestBody = new JSONObject();
        requestBody.put("Initiator",          initiator);
        requestBody.put("SecurityCredential", securityCred);
        requestBody.put("CommandID",          "AccountBalance");
        requestBody.put("PartyA",             productionMode ? PRODUCTION_SHORTCODE : SANDBOX_SHORTCODE);
        requestBody.put("IdentifierType",     "4");
        requestBody.put("Remarks",            "Account balance check");
        requestBody.put("QueueTimeOutURL",    callbackBase + "/mpesa/balance/timeout");
        requestBody.put("ResultURL",          callbackBase + "/mpesa/balance/result");
        
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setDoOutput(true);
        
        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
            os.write(input, 0, input.length);
        }
        
        int responseCode = connection.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
            responseCode == 200 ? connection.getInputStream() : connection.getErrorStream()
        ));
        
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            response.append(line);
        }
        reader.close();
        
        if (responseCode == 200) {
            return response.toString();
        } else {
            throw new Exception("Account balance query failed. Response: " + response.toString());
        }
    }
    
    // Utility Methods
    private static boolean isValidPhoneNumber(String phone) {
        return phone != null && phone.matches("^2547[0-9]{8}$");
    }
    
    private static boolean isValidAmount(String amount) {
        try {
            double amt = Double.parseDouble(amount);
            return amt > 0 && amt <= 150000; // M-Pesa limit
        } catch (NumberFormatException e) {
            return false;
        }
    }
    
    private static void saveTransaction(String phone, String amount, String accountRef,
                                        String description, String response) {
        try {
            // Parse CheckoutRequestID from STK push response for tracking
            String txId = "PMAPI_" + System.currentTimeMillis();
            try {
                org.json.JSONObject resp = new org.json.JSONObject(response);
                String checkoutId = resp.optString("CheckoutRequestID", txId);
                if (!checkoutId.isEmpty()) txId = checkoutId;
            } catch (Exception ignored) {}

            ProductionDatabase.saveTransaction(
                    txId, phone,
                    Double.parseDouble(amount),
                    description, "MPESA", "PENDING");

            System.out.println("💾 Transaction saved: " + txId);
        } catch (Exception e) {
            System.err.println("❌ Failed to save transaction: " + e.getMessage());
        }
    }
}
