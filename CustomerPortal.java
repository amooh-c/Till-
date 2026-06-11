package com.mpesa;

import java.util.Scanner;
public class CustomerPortal {
    private static final Scanner scanner = AppScanner.get();
    
    public static void main(String[] args) {
        System.out.println("=====================================");
        System.out.println("    🌟 CUSTOMER SERVICE PORTAL 🌟");
        System.out.println("=====================================");
        System.out.println("Get instant service by paying with M-Pesa!");
        System.out.println();
        
        try {
            // Initialize database
            System.out.println("📊 Initializing database...");
            ProductionDatabase.initializeDatabase();

            // Start callback server only if not already running
            try {
                CallbackServer.startServer(8080);
            } catch (java.net.BindException be) {
                System.out.println("ℹ️  Callback server already running on port 8080 — reusing it.");
            }
            
            // Get customer order
            CustomerOrder order = getCustomerOrder();
            
            // Process service order
            processServiceOrder(order);
            
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("CustomerPortal validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("CustomerPortal system error", null, null, e);
        } finally {
            try {
                CallbackServer.stopServer();
            } catch (Exception e) {
                System.err.println("❌ Error stopping callback server: " + e.getMessage());
            }
        }
    }
    
    private static CustomerOrder getCustomerOrder() {
        System.out.println("=== SERVICE ORDER ===");
        
        System.out.print("Enter Till Number: ");
        String tillNumber = scanner.nextLine().trim();
        validateTillNumber(tillNumber);
        
        System.out.print("Enter Amount (KES): ");
        String amount = scanner.nextLine().trim();
        validateAmount(amount);
        
        System.out.print("Enter Your Phone Number: ");
        String phoneNumber = scanner.nextLine().trim();
        validatePhoneNumber(phoneNumber);
        
        // Show service options based on amount
        showServiceOptions(amount);
        
        System.out.print("Select Service (1-5): ");
        int serviceChoice = Integer.parseInt(scanner.nextLine().trim());
        validateServiceChoice(serviceChoice);
        
        String service = getServiceChoice(serviceChoice);
        
        // Validate inputs and normalize phone number
        validateOrder(tillNumber, amount, phoneNumber);
        String normalizedPhone = normalizePhoneNumber(phoneNumber);
        
        return new CustomerOrder(tillNumber, amount, normalizedPhone, service);
    }
    
    private static void showServiceOptions(String amount) {
        double amountValue = Double.parseDouble(amount);
        
        System.out.println("\n=== AVAILABLE SERVICES FOR KES " + amount + " ===");
        
        if (amountValue >= 10 && amountValue < 20) {
            System.out.println("1. Data Bundle - 500MB for 1 day");
            System.out.println("2. Voice Minutes - 50 minutes");
            System.out.println("3. SMS Bundle - 100 SMS");
            System.out.println("4. Mixed Bundle - 200MB + 20 minutes");
            System.out.println("5. Wallet Top-up - Add to account balance");
        } else if (amountValue >= 20 && amountValue < 50) {
            System.out.println("1. Data Bundle - 1GB for 7 days");
            System.out.println("2. Voice Minutes - 150 minutes");
            System.out.println("3. SMS Bundle - 300 SMS");
            System.out.println("4. Mixed Bundle - 500MB + 75 minutes");
            System.out.println("5. Wallet Top-up - Add to account balance");
        } else if (amountValue >= 50 && amountValue < 100) {
            System.out.println("1. Data Bundle - 2.5GB for 30 days");
            System.out.println("2. Voice Minutes - 400 minutes");
            System.out.println("3. SMS Bundle - 1000 SMS");
            System.out.println("4. Mixed Bundle - 1GB + 200 minutes");
            System.out.println("5. Wallet Top-up - Add to account balance");
        } else if (amountValue >= 100) {
            System.out.println("1. Data Bundle - 5GB for 30 days");
            System.out.println("2. Voice Minutes - 1000 minutes");
            System.out.println("3. SMS Bundle - 2000 SMS");
            System.out.println("4. Premium Bundle - 2GB + 500 minutes + 500 SMS");
            System.out.println("5. Wallet Top-up - Add to account balance");
        } else {
            System.out.println("1. Data Bundle - 100MB for 1 day");
            System.out.println("2. Voice Minutes - 15 minutes");
            System.out.println("3. SMS Bundle - 30 SMS");
            System.out.println("4. Mixed Bundle - 50MB + 10 minutes");
            System.out.println("5. Wallet Top-up - Add to account balance");
        }
        System.out.println("========================\n");
    }
    
    private static String getServiceChoice(int choice) {
        switch (choice) {
            case 1: return "DATA_BUNDLE";
            case 2: return "VOICE_MINUTES";
            case 3: return "SMS_BUNDLE";
            case 4: return "MIXED_BUNDLE";
            case 5: return "WALLET_TOPUP";
            default: return "DATA_BUNDLE";
        }
    }
    
    private static void validateOrder(String tillNumber, String amount, String phoneNumber) {
        if (tillNumber.isEmpty() || tillNumber.length() < 3) {
            throw new IllegalArgumentException("Invalid till number");
        }
        
        if (amount.isEmpty() || Double.parseDouble(amount) <= 0) {
            throw new IllegalArgumentException("Invalid amount");
        }
        
        // Normalize phone number
        String normalizedPhone = normalizePhoneNumber(phoneNumber);
        if (!normalizedPhone.matches("^254[17][0-9]{8}$")) {
            throw new IllegalArgumentException("Invalid phone number format. Use: 254XXXXXXXXX, 07XXXXXXXXX, or +254XXXXXXXXX");
        }
    }
    
    private static String normalizePhoneNumber(String phone) {
        String cleanPhone = phone.replaceAll("[^0-9]", "");
        
        if (cleanPhone.startsWith("254")) {
            return cleanPhone;
        } else if (cleanPhone.startsWith("0")) {
            return "254" + cleanPhone.substring(1);
        } else if (cleanPhone.length() == 9 && cleanPhone.matches("[17][0-9]{8}")) {
            return "254" + cleanPhone;
        }
        
        return phone;
    }
    
    private static void processServiceOrder(CustomerOrder order) throws Exception {
        System.out.println("\n=== PROCESSING YOUR ORDER ===");
        System.out.println("Till: " + order.getTillNumber());
        System.out.println("Amount: KES " + order.getAmount());
        System.out.println("Phone: " + order.getPhoneNumber());
        System.out.println("Service: " + getServiceDescription(order.getService()));
        System.out.println();
        
        // Create payment request
        PaymentRequest paymentRequest = new PaymentRequest(
            order.getAmount(), 
            order.getPhoneNumber(), 
            order.getTillNumber(), 
            order.getService()
        );
        
        // Process M-Pesa payment
        String accessToken = App.getAccessToken();
        String result = App.processStkPushForPayment(accessToken, paymentRequest);

        // Parse and store pending transaction for callback delivery
        try {
            org.json.JSONObject resp = new org.json.JSONObject(result);
            String checkoutId  = resp.optString("CheckoutRequestID", "");
            String merchantId  = resp.optString("MerchantRequestID", "");
            if (!checkoutId.isEmpty()) {
                PendingTransactionStore.save(new PendingTransaction(
                        checkoutId, merchantId,
                        order.getPhoneNumber(), order.getAmount(),
                        getServiceDescription(order.getService()), "DATA"));
                System.out.println("🔖 Payment tracked — ID: " + checkoutId);
            }
        } catch (Exception ignored) {}
        
        System.out.println(" Payment initiated successfully!");
        System.out.println(" Check your phone for M-Pesa prompt");
        System.out.println(" Enter your M-Pesa PIN to complete payment");
        System.out.println("1. Make a purchase");
        System.out.println("2. Check balance");
        System.out.println("3. Refer friends for discounts");
        System.out.println("4. View purchase history");
        System.out.println("5. Exit");
        System.out.println();
        System.out.println(" Transaction Details:");
        System.out.println("   - Amount: KES " + order.getAmount());
        System.out.println("   - Service: " + getServiceDescription(order.getService()));
        System.out.println("   - Delivery: Instant to " + order.getPhoneNumber());
        System.out.println("   - Response: " + result);
        System.out.println("=====================================\n");
        
        // Log the order
        logCustomerOrder(order);
    }
    
    private static String getServiceDescription(String service) {
        switch (service) {
            case "DATA_BUNDLE": return "Data Bundle";
            case "VOICE_MINUTES": return "Voice Minutes";
            case "SMS_BUNDLE": return "SMS Bundle";
            case "MIXED_BUNDLE": return "Mixed Bundle";
            case "WALLET_TOPUP": return "Wallet Top-up";
            default: return "Service";
        }
    }
    
    private static void logCustomerOrder(CustomerOrder order) {
        System.out.println("📝 Order logged for customer: " + order.getPhoneNumber());
        System.out.println("   Service: " + order.getService() + " | Amount: KES " + order.getAmount());
    }
    
    // Validation methods
    private static void validateTillNumber(String tillNumber) {
        if (tillNumber == null || tillNumber.isEmpty()) {
            throw new IllegalArgumentException("Till number cannot be empty");
        }
        if (!tillNumber.matches("\\d+")) {
            throw new IllegalArgumentException("Till number must contain only digits");
        }
        if (tillNumber.length() < 5 || tillNumber.length() > 10) {
            throw new IllegalArgumentException("Till number must be 5-10 digits");
        }
    }
    
    private static void validateAmount(String amount) {
        if (amount == null || amount.isEmpty()) {
            throw new IllegalArgumentException("Amount cannot be empty");
        }
        try {
            double amountValue = Double.parseDouble(amount);
            if (amountValue <= 0) {
                throw new IllegalArgumentException("Amount must be greater than 0");
            }
            if (amountValue > 100000) {
                throw new IllegalArgumentException("Amount cannot exceed KES 100,000");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Amount must be a valid number");
        }
    }
    
    private static void validatePhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            throw new IllegalArgumentException("Phone number cannot be empty");
        }
        String normalized = phoneNumber.replaceAll("[^0-9]", "");
        if (normalized.length() < 10 || normalized.length() > 12) {
            throw new IllegalArgumentException("Phone number must be 10-12 digits");
        }
    }
    
    private static void validateServiceChoice(int choice) {
        if (choice < 1 || choice > 5) {
            throw new IllegalArgumentException("Service choice must be between 1 and 5");
        }
    }
    
    private static void validateOrder(String tillNumber, String amount, String phoneNumber) {
        validateTillNumber(tillNumber);
        validateAmount(amount);
        validatePhoneNumber(phoneNumber);
    }
    
    private static String normalizePhoneNumber(String phoneNumber) {
        String normalized = phoneNumber.replaceAll("[^0-9]", "");
        if (normalized.startsWith("0") && normalized.length() == 10) {
            return "254" + normalized.substring(1);
        }
        if (normalized.startsWith("254") && normalized.length() == 12) {
            return normalized;
        }
        if (normalized.length() == 10) {
            return "254" + normalized;
        }
        return normalized;
    }
}
