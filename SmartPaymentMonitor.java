package com.mpesa;

import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SmartPaymentMonitor {
    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private static List<PaymentTransaction> recentTransactions = new ArrayList<>();
    
    static class PaymentTransaction {
        private String phoneNumber;
        private String amount;
        private String transactionId;
        private Date timestamp;
        
        public PaymentTransaction(String phoneNumber, String amount, String transactionId, Date timestamp) {
            this.phoneNumber = phoneNumber;
            this.amount = amount;
            this.transactionId = transactionId;
            this.timestamp = timestamp;
        }
        
        // Getters
        public String getPhoneNumber() { return phoneNumber; }
        public String getAmount() { return amount; }
        public String getTransactionId() { return transactionId; }
        public Date getTimestamp() { return timestamp; }
    }
    
    public static void main(String[] args) {
        System.out.println("=====================================");
        System.out.println("🧠 SMART PAYMENT MONITOR 🧠");
        System.out.println("=====================================");
        System.out.println("Intelligent payment processing system!");
        System.out.println();
        
        try {
            // Initialize database
            System.out.println("📊 Database initialized");
            
            // Show available services
            displayAvailableServices();
            
            // Start monitoring
            startSmartMonitoring();
            
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("SmartPaymentMonitor validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("SmartPaymentMonitor system error", null, null, e);
        } finally {
            try {
                scheduler.shutdown();
            } catch (Exception e) {
                System.err.println("❌ Error shutting down scheduler: " + e.getMessage());
            }
        }
    }
    
    private static void displayAvailableServices() {
        ServiceManager.displayAllServices();
        OkoaProtectionService.displayProtectionStatus();
    }
    
    private static void startSmartMonitoring() {
        System.out.println("🧠 Smart monitoring started...");
        System.out.println("📱 Customers can now pay ANY amount to your till!");
        System.out.println("💡 System will automatically match and deliver services");
        System.out.println("🔄 Invalid amounts will be auto-refunded with guidance");
        System.out.println("⏳ Monitoring for payments...\n");
        System.out.println("Press Ctrl+C to stop monitoring\n");
        
        // Monitor for payments every 5 seconds
        scheduler.scheduleAtFixedRate(() -> {
            try {
                checkAndProcessPayments();
            } catch (Exception e) {
                System.err.println("Error processing payments: " + e.getMessage());
            }
        }, 0, 5, TimeUnit.SECONDS);
        
        // Keep the program running
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            System.out.println("\n🛑 Smart monitoring stopped");
        }
    }
    
    private static void checkAndProcessPayments() {
        // Simulate receiving payments (in real implementation, this would query M-Pesa API)
        simulateIncomingPayments();
        
        // Process any pending transactions
        processPendingTransactions();
    }
    
    private static void simulateIncomingPayments() {
        // Simulate random incoming payments
        if (Math.random() < 0.15) { // 15% chance every 5 seconds
            Map<String, ServiceManager.ServicePackage> services = ServiceManager.getAllServices();
            List<String> amounts = new ArrayList<>(services.keySet());
            String randomAmount = amounts.get((int)(Math.random() * amounts.size()));
            
            // Also add some invalid amounts for testing refunds
            if (Math.random() < 0.3) { // 30% chance of invalid amount
                String[] invalidAmounts = {"35", "55", "12", "85", "3"};
                randomAmount = invalidAmounts[(int)(Math.random() * invalidAmounts.length)];
            }
            
            String[] phones = {"254721507434", "254711234567", "254798765432", "254712345678"};
            String randomPhone = phones[(int)(Math.random() * phones.length)];
            
            PaymentTransaction transaction = new PaymentTransaction(
                randomPhone, 
                randomAmount, 
                "MPESA_" + System.currentTimeMillis(),
                new Date()
            );
            
            recentTransactions.add(transaction);
            System.out.println("\n💰 PAYMENT RECEIVED:");
            System.out.println("From: " + transaction.getPhoneNumber());
            System.out.println("Amount: KES " + transaction.getAmount());
            System.out.println("Time: " + transaction.getTimestamp());
        }
    }
    
    private static void processPendingTransactions() {
        if (!recentTransactions.isEmpty()) {
            for (PaymentTransaction transaction : new ArrayList<>(recentTransactions)) {
                processTransaction(transaction);
                recentTransactions.remove(transaction);
            }
        } else {
            System.out.print(".");
        }
    }
    
    private static void processTransaction(PaymentTransaction transaction) {
        System.out.println("\n🧠 PROCESSING PAYMENT:");
        System.out.println("========================");
        
        String amount = transaction.getAmount();
        String phoneNumber = transaction.getPhoneNumber();
        
        // Check if amount matches available service
        ServiceManager.ServicePackage matchingService = ServiceManager.getService(amount);
        
        if (matchingService != null) {
            // ✅ Perfect match - Check daily limits first
            System.out.println("✅ AMOUNT MATCHES SERVICE!");
            System.out.println("Service: " + matchingService.getDescription());
            System.out.println("Checking daily purchase limits...");
            
            // Check if this is a daily limited service
            if (DailyReferralSystem.isDailyLimitedService(amount)) {
                if (DailyReferralSystem.canPurchaseDailyService(phoneNumber, amount)) {
                    // Can purchase normally
                    System.out.println("✅ Daily limit not reached - Processing normally");
                    System.out.println("Checking Okoa protection...");
                    
                    // Process with Okoa protection
                    OkoaProtectionService.processProtectedService(phoneNumber, amount, matchingService.getType());
                    
                    // Record the daily purchase
                    DailyReferralSystem.recordDailyPurchase(phoneNumber, amount, matchingService.getDescription());
                    
                    // Collect customer details
                    collectCustomerDetails(phoneNumber, matchingService.getDescription(), amount);
                    
                } else {
                    // Daily limit reached - offer referral option
                    System.out.println(" Daily purchase limit reached");
                    DailyReferralSystem.processReferralRequest(phoneNumber, amount, matchingService.getDescription());
                }
            } else {
                // Not a daily limited service - process normally
                System.out.println(" Unlimited purchase service - Processing normally");
                System.out.println("Checking Okoa protection...");
                
                // Process with Okoa protection
                OkoaProtectionService.processProtectedService(phoneNumber, amount, matchingService.getType());
            }
            
        } else {
            // ❌ No match - Process refund and guidance
            System.out.println("❌ NO SERVICE MATCH FOR KES " + amount);
            System.out.println("Initiating refund and customer guidance...");
            
            processRefundAndGuidance(phoneNumber, amount, transaction.getTransactionId());
        }
        
        System.out.println("=====================================\n");
    }
    
    private static void deliverService(String phoneNumber, ServiceManager.ServicePackage service) {
        System.out.println("🚀 Delivering service: " + service.getDescription());
        
        switch (service.getCategory()) {
            case "DATA":
                ServiceDelivery.deliverData(phoneNumber, service.getAmount());
                break;
            case "MINUTES":
                ServiceDelivery.deliverMinutes(phoneNumber, service.getAmount());
                break;
            case "SMS":
                System.out.println("📨 Delivering SMS bundle: " + service.getDescription());
                break;
            case "BUNDLE":
                ServiceDelivery.deliverBundle(phoneNumber, service.getAmount());
                break;
        }
        
        // Update customer balance
        CustomerBalance.checkBalance(phoneNumber);
    }
    
    private static void sendServiceConfirmation(String phoneNumber, ServiceManager.ServicePackage service, String transactionId) {
        System.out.println("📱 Sending service confirmation to " + phoneNumber);
        SMSService.sendPaymentConfirmation(phoneNumber, service.getAmount(), service.getType(), transactionId);
        
        // Generate receipt
        String receipt = ReceiptGenerator.generateServiceReceipt(phoneNumber, service.getType(), service.getAmount(), service.getDescription());
        ReceiptGenerator.saveReceiptToFile(receipt, "service_" + transactionId);
        
        System.out.println("📧 Receipt generated and saved");
    }
    
    private static void processRefundAndGuidance(String phoneNumber, String amount, String transactionId) {
        // Process refund
        String refundId = RefundService.processRefund(transactionId, amount, phoneNumber, "Invalid service amount");
        
        // Send guidance message
        sendGuidanceMessage(phoneNumber, amount);
        
        // Send refund confirmation
        SMSService.sendRefundConfirmation(phoneNumber, amount, refundId);
        
        System.out.println("💰 Refund processed: " + refundId);
        System.out.println("📱 Guidance message sent to customer");
    }
    
    private static void collectCustomerDetails(String phoneNumber, String serviceName, String amount) {
        // NOTE: This runs in the scheduler thread — we log the details but do NOT
        // create a new Scanner(System.in) here as closing it would break the whole JVM.
        // Customer detail collection is handled via the web API (/api/payment) instead.
        System.out.println("\n👤 CUSTOMER DETAILS NOTED:");
        System.out.println("   Phone   : " + phoneNumber);
        System.out.println("   Service : " + serviceName);
        System.out.println("   Amount  : KES " + amount);
        System.out.println("   (Full registration happens at next purchase via portal)");
        ProductionDatabase.saveCustomer(phoneNumber, "Customer-" + phoneNumber, "", "");
    }
    
    private static void sendGuidanceMessage(String phoneNumber, String invalidAmount) {
        System.out.println("📱 Sending guidance message to " + phoneNumber);
        
        String guidance = "❌ KES " + invalidAmount + " doesn't match any service. Available amounts: ";
        
        Map<String, ServiceManager.ServicePackage> services = ServiceManager.getAllServices();
        List<String> sortedAmounts = new ArrayList<>(services.keySet());
        Collections.sort(sortedAmounts);
        
        for (int i = 0; i < sortedAmounts.size(); i++) {
            if (i > 0) guidance += ", ";
            guidance += "KES " + sortedAmounts.get(i);
        }
        
        guidance += ". Enter the exact amount of the service you wish to purchase. Your payment has been refunded. Please try again with a valid amount.";
        
        SMSService.sendFailedPaymentNotification(phoneNumber, invalidAmount, "Invalid service amount");
        System.out.println("📨 Guidance: " + guidance);
    }
}
