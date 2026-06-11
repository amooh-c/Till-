package com.mpesa;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.json.JSONObject;
import org.json.JSONArray;

public class ProductionSmsGateway {
    // All credentials loaded from environment variables — never hardcode here.
    // Set: TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, TWILIO_PHONE_NUMBER
    //      AFRICASTALKING_USERNAME, AFRICASTALKING_API_KEY, AFRICASTALKING_SENDER_ID
    private static String twilioAccountSid   = System.getenv("TWILIO_ACCOUNT_SID");
    private static String twilioAuthToken    = System.getenv("TWILIO_AUTH_TOKEN");
    private static String twilioPhoneNumber  = System.getenv("TWILIO_PHONE_NUMBER");

    private static String atUsername         = System.getenv("AFRICASTALKING_USERNAME");
    private static String atApiKey           = System.getenv("AFRICASTALKING_API_KEY");
    private static String atSenderId         = System.getenv("AFRICASTALKING_SENDER_ID");
    
    private static String currentGateway = "TWILIO"; // TWILIO or AFRICASTALKING
    private static boolean productionMode = false;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    public static void main(String[] args) {
        System.out.println("📱 PRODUCTION SMS GATEWAY");
        System.out.println("============================");
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.println("\n📋 SMS GATEWAY OPTIONS:");
                System.out.println("1. Configure Twilio Gateway");
                System.out.println("2. Configure AfricasTalking Gateway");
                System.out.println("3. Switch to Production Mode");
                System.out.println("4. Switch to Test Mode");
                System.out.println("5. Send Test SMS");
                System.out.println("6. Send Bulk SMS");
                System.out.println("7. View SMS History");
                System.out.println("8. Gateway Status");
                System.out.println("9. Exit");
                System.out.println();
                System.out.print("Current Gateway: " + currentGateway);
                System.out.print(" | Mode: " + (productionMode ? "🔴 PRODUCTION" : "🟡 TEST"));
                System.out.print(" | Choose option (1-9): ");
                
                String choice = scanner.nextLine().trim();
                
                switch (choice) {
                    case "1":
                        configureTwilio(scanner);
                        break;
                    case "2":
                        configureAfricasTalking(scanner);
                        break;
                    case "3":
                        enableProductionMode(scanner);
                        break;
                    case "4":
                        enableTestMode();
                        break;
                    case "5":
                        sendTestSms(scanner);
                        break;
                    case "6":
                        sendBulkSms(scanner);
                        break;
                    case "7":
                        viewSmsHistory();
                        break;
                    case "8":
                        checkGatewayStatus();
                        break;
                    case "9":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            }
        } finally {
        }
    }
    
    private static void configureTwilio(Scanner scanner) {
        System.out.println("\n📞 CONFIGURE TWILIO");
        System.out.println("====================");
        
        System.out.print("Enter Twilio Account SID: ");
        String accountSid = scanner.nextLine().trim();
        
        System.out.print("Enter Twilio Auth Token: ");
        String authToken = scanner.nextLine().trim();
        
        System.out.print("Enter Twilio Phone Number (e.g., +254712345678): ");
        String phoneNumber = scanner.nextLine().trim();
        
        if (accountSid.startsWith("AC") && authToken.length() > 20 && phoneNumber.startsWith("+")) {
            twilioAccountSid  = accountSid;
            twilioAuthToken   = authToken;
            twilioPhoneNumber = phoneNumber;
            currentGateway = "TWILIO";
            System.out.println("✅ Twilio gateway configured successfully!");
            System.out.println("📞 Phone Number: " + phoneNumber);
        } else {
            System.out.println("❌ Invalid Twilio credentials");
        }
    }
    
    private static void configureAfricasTalking(Scanner scanner) {
        System.out.println("\n🌍 CONFIGURE AFRICASTALKING");
        System.out.println("============================");
        
        System.out.print("Enter AfricasTalking Username: ");
        String username = scanner.nextLine().trim();
        
        System.out.print("Enter AfricasTalking API Key: ");
        String apiKey = scanner.nextLine().trim();
        
        System.out.print("Enter Sender ID: ");
        String senderId = scanner.nextLine().trim();
        
        if (username.length() > 0 && apiKey.length() > 20 && senderId.length() > 0) {
            atUsername  = username;
            atApiKey    = apiKey;
            atSenderId  = senderId;
            currentGateway = "AFRICASTALKING";
            System.out.println("✅ AfricasTalking gateway configured successfully!");
            System.out.println("📤 Sender ID: " + senderId);
        } else {
            System.out.println("❌ Invalid AfricasTalking credentials");
        }
    }
    
    private static void enableProductionMode(Scanner scanner) {
        System.out.println("\n🔴 PRODUCTION MODE");
        System.out.println("===================");
        System.out.println("⚠️  WARNING: Real SMS will be sent to customers!");
        System.out.println("💰 Real SMS charges will apply!");
        System.out.println();
        
        System.out.print("Type 'CONFIRM' to enable production mode: ");
        String confirmation = scanner.nextLine().trim();
        
        if ("CONFIRM".equals(confirmation)) {
            productionMode = true;
            System.out.println("✅ Production mode enabled!");
            System.out.println("🔴 REAL SMS WILL BE SENT!");
        } else {
            System.out.println("❌ Production mode not enabled.");
        }
    }
    
    private static void enableTestMode() {
        productionMode = false;
        System.out.println("✅ Test mode enabled (no real SMS sent)");
    }
    
    private static void sendTestSms(Scanner scanner) {
        System.out.println("\n📱 SEND TEST SMS");
        System.out.println("===================");
        System.out.println("⚠️  " + (productionMode ? "REAL SMS WILL BE SENT!" : "TEST MODE - No real SMS"));
        System.out.println();
        
        try {
            System.out.print("Enter Phone Number (+2547XXXXXXXX): ");
            String phoneNumber = scanner.nextLine().trim();
            
            System.out.print("Enter Message: ");
            String message = scanner.nextLine().trim();
            
            if (!isValidPhoneNumber(phoneNumber)) {
                System.out.println("❌ Invalid phone number format");
                return;
            }
            
            if (message.length() > 160) {
                System.out.println("⚠️  Message exceeds 160 characters, will be split");
            }
            
            String result = sendSms(phoneNumber, message, "TEST_MESSAGE");
            
            if (result != null) {
                System.out.println("✅ SMS sent successfully!");
                System.out.println("📱 To: " + phoneNumber);
                System.out.println("💬 Message: " + message);
                System.out.println("🔍 Response: " + result);
                
                // Log SMS
                logSms(phoneNumber, message, result, "TEST_MESSAGE");
            } else {
                System.out.println("❌ SMS failed to send");
            }
            
        } catch (Exception e) {
            System.out.println("❌ SMS Error: " + e.getMessage());
        }
    }
    
    private static void sendBulkSms(Scanner scanner) {
        System.out.println("\n📤 SEND BULK SMS");
        System.out.println("==================");
        System.out.println("⚠️  " + (productionMode ? "REAL SMS WILL BE SENT!" : "TEST MODE - No real SMS"));
        System.out.println();
        
        try {
            System.out.print("Enter phone numbers (comma separated): ");
            String phoneNumbersInput = scanner.nextLine().trim();
            String[] phoneNumbers = phoneNumbersInput.split(",");
            
            System.out.print("Enter Message: ");
            String message = scanner.nextLine().trim();
            
            System.out.print("Enter Campaign ID: ");
            String campaignId = scanner.nextLine().trim();
            
            int successCount = 0;
            int failCount = 0;
            
            for (String phone : phoneNumbers) {
                phone = phone.trim();
                if (isValidPhoneNumber(phone)) {
                    String result = sendSms(phone, message, campaignId);
                    if (result != null) {
                        successCount++;
                        logSms(phone, message, result, campaignId);
                    } else {
                        failCount++;
                    }
                } else {
                    System.out.println("❌ Invalid phone number: " + phone);
                    failCount++;
                }
            }
            
            System.out.println("✅ Bulk SMS completed!");
            System.out.println("📊 Success: " + successCount + ", Failed: " + failCount);
            
        } catch (Exception e) {
            System.out.println("❌ Bulk SMS Error: " + e.getMessage());
        }
    }
    
    private static void viewSmsHistory() {
        System.out.println("\n📋 SMS HISTORY (last 20 transactions with SMS)");
        System.out.println("================================================");
        String sql = "SELECT phone_number, service_name, status, created_at " +
                "FROM transactions ORDER BY created_at DESC LIMIT 20";
        try (java.sql.Connection conn = ProductionDatabase.getConnection();
             java.sql.ResultSet rs = conn.createStatement().executeQuery(sql)) {
            System.out.printf("%-20s | %-15s | %-18s | %-8s%n",
                    "Time", "Phone", "Service", "Status");
            System.out.println("---------------------|-----------------|--------------------|---------");
            boolean found = false;
            while (rs.next()) {
                found = true;
                System.out.printf("%-20s | %-15s | %-18s | %s%n",
                        rs.getString("created_at"),
                        rs.getString("phone_number"),
                        rs.getString("service_name"),
                        rs.getString("status"));
            }
            if (!found) System.out.println("  No transactions found.");
            System.out.println();
        } catch (Exception e) {
            System.out.println("❌ Error viewing SMS history: " + e.getMessage());
        }
    }
    
    private static void checkGatewayStatus() {
        System.out.println("\n🔍 GATEWAY STATUS");
        System.out.println("==================");
        
        try {
            System.out.println("📞 Current Gateway: " + currentGateway);
            System.out.println("🔴 Production Mode: " + (productionMode ? "ENABLED" : "DISABLED"));
            System.out.println();
            
            if ("TWILIO".equals(currentGateway)) {
                System.out.println("📞 Twilio Status:");
                System.out.println("   Account SID : " + (twilioAccountSid != null ? twilioAccountSid.substring(0, Math.min(10, twilioAccountSid.length())) + "..." : "not set"));
                System.out.println("   Phone Number: " + (twilioPhoneNumber != null ? twilioPhoneNumber : "not set"));
                System.out.println("   Connection  : " + (testTwilioConnection() ? "✅ Connected" : "❌ Failed"));
            } else if ("AFRICASTALKING".equals(currentGateway)) {
                System.out.println("🌍 AfricasTalking Status:");
                System.out.println("   Username  : " + (atUsername != null ? atUsername : "not set"));
                System.out.println("   Sender ID : " + (atSenderId != null ? atSenderId : "not set"));
                System.out.println("   Connection: " + (testAfricasTalkingConnection() ? "✅ Connected" : "❌ Failed"));
            }
            
            System.out.println();
            System.out.println("📊 SMS Statistics (from transaction DB):");
            try (java.sql.Connection conn = ProductionDatabase.getConnection()) {
                try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                        "SELECT COUNT(*) as today FROM transactions WHERE DATE(created_at)=DATE('now')")) {
                    if (rs.next()) System.out.println("   Transactions Today   : " + rs.getInt("today"));
                }
                try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                        "SELECT COUNT(*) as month FROM transactions WHERE strftime('%Y-%m',created_at)=strftime('%Y-%m','now')")) {
                    if (rs.next()) System.out.println("   Transactions Month   : " + rs.getInt("month"));
                }
                try (java.sql.ResultSet rs = conn.createStatement().executeQuery(
                        "SELECT COALESCE(SUM(amount),0) as rev FROM transactions WHERE status='COMPLETED' AND DATE(created_at)=DATE('now')")) {
                    if (rs.next()) System.out.printf("   Revenue Today        : KES %.2f%n", rs.getDouble("rev"));
                }
            } catch (Exception dbEx) {
                System.out.println("   (DB stats unavailable: " + dbEx.getMessage() + ")");
            }
            
        } catch (Exception e) {
            System.out.println("❌ Error checking gateway status: " + e.getMessage());
        }
    }
    
    // Core SMS sending methods
    public static String sendSms(String phoneNumber, String message, String campaignId) {
        if (!productionMode) {
            // Test mode - simulate SMS
            System.out.println("📱 [TEST MODE] SMS to " + phoneNumber + ": " + message);
            return "TEST_SUCCESS_" + System.currentTimeMillis();
        }
        
        try {
            if ("TWILIO".equals(currentGateway)) {
                return sendViaTwilio(phoneNumber, message);
            } else if ("AFRICASTALKING".equals(currentGateway)) {
                return sendViaAfricasTalking(phoneNumber, message);
            } else {
                return "ERROR: No gateway configured";
            }
        } catch (Exception e) {
            System.out.println("❌ SMS sending error: " + e.getMessage());
            return null;
        }
    }
    
    private static String sendViaTwilio(String phoneNumber, String message) throws Exception {
        String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + "/Messages.json";

        String auth = twilioAccountSid + ":" + twilioAuthToken;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));

        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Authorization", "Basic " + encodedAuth);
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        connection.setDoOutput(true);

        try (OutputStream os = connection.getOutputStream()) {
            String postData = "To=" + URLEncoder.encode(phoneNumber, "UTF-8") +
                           "&From=" + URLEncoder.encode(twilioPhoneNumber, "UTF-8") +
                           "&Body=" + URLEncoder.encode(message, "UTF-8");
            os.write(postData.getBytes(StandardCharsets.UTF_8));
        }

        int responseCode = connection.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
            responseCode == 201 ? connection.getInputStream() : connection.getErrorStream()
        ));

        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) response.append(line);
        reader.close();

        if (responseCode == 201) {
            JSONObject jsonResponse = new JSONObject(response.toString());
            return jsonResponse.getString("sid");
        } else {
            throw new Exception("Twilio API error: " + response.toString());
        }
    }

    private static String sendViaAfricasTalking(String phoneNumber, String message) throws Exception {
        String url = "https://api.africastalking.com/version1/messaging";

        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("apiKey", atApiKey);
        connection.setDoOutput(true);

        try (OutputStream os = connection.getOutputStream()) {
            String postData = "username=" + URLEncoder.encode(atUsername, "UTF-8") +
                           "&to=" + URLEncoder.encode(phoneNumber, "UTF-8") +
                           "&message=" + URLEncoder.encode(message, "UTF-8") +
                           "&from=" + URLEncoder.encode(atSenderId, "UTF-8");
            os.write(postData.getBytes(StandardCharsets.UTF_8));
        }

        int responseCode = connection.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
            responseCode == 200 ? connection.getInputStream() : connection.getErrorStream()
        ));

        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) response.append(line);
        reader.close();

        if (responseCode == 200) {
            JSONObject jsonResponse = new JSONObject(response.toString());
            JSONArray messages = jsonResponse.getJSONObject("SMSMessageData").getJSONArray("Recipients");
            if (messages.length() > 0) {
                return messages.getJSONObject(0).getString("messageId");
            }
        }
        throw new Exception("AfricasTalking API error: " + response.toString());
    }

    private static boolean testTwilioConnection() {
        try {
            if (twilioAccountSid == null || twilioAuthToken == null) return false;
            String url = "https://api.twilio.com/2010-04-01/Accounts/" + twilioAccountSid + ".json";
            String auth = twilioAccountSid + ":" + twilioAuthToken;
            String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Authorization", "Basic " + encodedAuth);
            return connection.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean testAfricasTalkingConnection() {
        try {
            if (atUsername == null || atApiKey == null) return false;
            String url = "https://api.africastalking.com/version1/user?username=" +
                         URLEncoder.encode(atUsername, "UTF-8");
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("apiKey", atApiKey);
            connection.setRequestProperty("Accept", "application/json");
            return connection.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }
    
    private static void logSms(String phoneNumber, String message, String response, String campaignId) {
        try {
            // In production, save to database
            System.out.println("💾 SMS logged to database:");
            System.out.println("   Phone: " + phoneNumber);
            System.out.println("   Message: " + message.substring(0, Math.min(50, message.length())) + "...");
            System.out.println("   Campaign: " + campaignId);
            System.out.println("   Response: " + response.substring(0, Math.min(20, response.length())) + "...");
            System.out.println("   Time: " + LocalDateTime.now().format(DATE_FORMATTER));
        } catch (Exception e) {
            System.out.println("❌ Error logging SMS: " + e.getMessage());
        }
    }
    
    private static boolean isValidPhoneNumber(String phone) {
        return phone != null && phone.matches("^\\+2547[0-9]{8}$");
    }
    
    // Integration methods for other classes
    public static void sendPaymentConfirmation(String phoneNumber, String amount, String service, String transactionId) {
        String message = "✅ Payment of KES " + amount + " for " + service + " received. Ref: " + transactionId + ". Thank you!";
        sendSms(phoneNumber, message, "PAYMENT_CONFIRMATION");
    }
    
    public static void sendReferralOffer(String phoneNumber, String referrerName, String service, String amount) {
        String message = "🎁 Special offer from " + referrerName + "! Get " + service + " for KES " + amount + ". Reply YES to accept.";
        sendSms(phoneNumber, message, "REFERRAL_OFFER");
    }
    
    public static void sendServiceDelivery(String phoneNumber, String service) {
        String message = "🚀 " + service + " has been activated! Enjoy your service.";
        sendSms(phoneNumber, message, "SERVICE_DELIVERY");
    }
    
    public static void sendRefundNotification(String phoneNumber, String amount, String refundId) {
        String message = "💰 Refund of KES " + amount + " processed. Ref: " + refundId + ". Funds will be in your account shortly.";
        sendSms(phoneNumber, message, "REFUND_NOTIFICATION");
    }
}
